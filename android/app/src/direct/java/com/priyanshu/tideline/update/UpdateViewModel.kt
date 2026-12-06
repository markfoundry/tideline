package com.priyanshu.tideline.update

import android.app.Application
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.priyanshu.tideline.BuildConfig
import com.priyanshu.tideline.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The outcome of the last "Check for updates" press. */
enum class CheckUi { IDLE, CHECKING, UP_TO_DATE, FAILED }

/** Where an update download is. [Ready] means the APK is verified and waiting for the system installer. */
sealed interface DownloadUi {
    data object None : DownloadUi
    data object Preparing : DownloadUi

    /** [percent] is -1 while the size is not known yet. */
    data class Downloading(val percent: Int) : DownloadUi
    data object Verifying : DownloadUi
    data class Ready(val needsInstallPermission: Boolean) : DownloadUi
    data class Failed(val message: String) : DownloadUi
}

/**
 * Checks GitHub for a newer release and, on request, downloads the APK with DownloadManager, checks it against the
 * release's SHA256SUMS.txt and hands it to the system installer. The check is mandatory ([UpdateVerifier]): without
 * a hash to compare with, nothing is installed. A download that fails, stalls or takes too long is cancelled and
 * its partial file removed ([ApkDownload]), and the release page opens in the browser instead. It lives in a
 * ViewModel so a screen rotation does not cancel a download.
 */
class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val fetcher = GithubReleaseFetcher(BuildConfig.VERSION_NAME)
    private val checker = UpdateChecker(BuildConfig.VERSION_NAME, PrefsUpdateStore(app), fetcher)
    private val context: Context get() = getApplication<Application>().applicationContext

    var check by mutableStateOf(CheckUi.IDLE)
        private set
    var available by mutableStateOf<UpdateStatus.Available?>(null)
        private set
    var download by mutableStateOf<DownloadUi>(DownloadUi.None)
        private set

    private var job: Job? = null
    private var verifiedApk: File? = null

    /** Android blocks starting the installer from the background, so it only starts while the app is on screen. */
    private var onScreen = false

    /** At most once a day, and only with the switch on. Shows an update found earlier, and stays quiet otherwise. */
    fun checkOnOpen() {
        if (!UpdatePrefs.checkForUpdates(context)) return
        viewModelScope.launch {
            (checker.cachedStatus() as? UpdateStatus.Available)?.let { available = it }
            val result = withContext(Dispatchers.IO) { runCatching { checker.checkIfDue(enabled = true) }.getOrNull() }
            if (result is UpdateStatus.Available) available = result
        }
    }

    /** "Check for updates": always asks, and shows every outcome. */
    fun checkNow() {
        if (check == CheckUi.CHECKING) return
        check = CheckUi.CHECKING
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { checker.check() }.getOrDefault(UpdateStatus.Unknown) }
            when (result) {
                is UpdateStatus.Available -> {
                    available = result
                    check = CheckUi.IDLE
                }
                UpdateStatus.UpToDate -> {
                    available = null
                    check = CheckUi.UP_TO_DATE
                }
                UpdateStatus.Unknown -> check = CheckUi.FAILED
            }
        }
    }

    fun startDownload() {
        val target = available ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch { downloadAndInstall(target) }
    }

    /** The Install button: tries the installer again (it may send you to the "install unknown apps" setting first). */
    fun continueInstall() {
        val apk = verifiedApk ?: return
        install(apk, available ?: return)
    }

    fun openReleasePage() {
        available?.let { open(Intent(Intent.ACTION_VIEW, Uri.parse(it.notesUrl))) }
    }

    /** The screen is visible again: finish an install that waited for the screen or for the permission. */
    fun onScreenChanged(visible: Boolean) {
        onScreen = visible
        val apk = verifiedApk ?: return
        if (visible && download is DownloadUi.Ready && context.packageManager.canRequestPackageInstalls()) {
            install(apk, available ?: return)
        }
    }

    private suspend fun downloadAndInstall(target: UpdateStatus.Available) {
        try {
            download = DownloadUi.Preparing
            val expected = withContext(Dispatchers.IO) {
                UpdateVerifier.expected(target.checksumsUrl, target.apkName, fetcher::fetchText)
            }
            if (expected !is Checksum.Known) {
                Log.e(TAG, "UpdateViewModel.downloadAndInstall: no checksum for ${target.apkName}, refusing to install")
                download = DownloadUi.Failed(
                    context.getString(
                        when ((expected as Checksum.Unavailable).problem) {
                            ChecksumProblem.NO_CHECKSUM_FILE -> R.string.update_no_checksums
                            ChecksumProblem.FETCH_FAILED -> R.string.update_checksum_fetch_failed
                            ChecksumProblem.NOT_LISTED -> R.string.update_checksum_not_listed
                        },
                    ),
                )
                return
            }
            val manager = context.getSystemService(DownloadManager::class.java)
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (manager == null || dir == null) return fallBack(target, R.string.update_cannot_download_here)
            dir.listFiles { file -> file.name.endsWith(".apk") }?.forEach { it.delete() }
            val file = File(dir, target.apkName)

            download = DownloadUi.Downloading(-1)
            val outcome = ApkDownload(SystemDownloads(manager, target), file, SystemClock::elapsedRealtime)
                .run { percent -> download = DownloadUi.Downloading(percent) }
            when (outcome) {
                DownloadOutcome.DONE -> Unit
                DownloadOutcome.FAILED -> return fallBack(target, R.string.update_download_failed)
                DownloadOutcome.STALLED -> return fallBack(target, R.string.update_download_stalled)
                DownloadOutcome.TIMED_OUT -> return fallBack(target, R.string.update_download_timed_out)
            }

            download = DownloadUi.Verifying
            if (!withContext(Dispatchers.IO) { UpdateVerifier.accept(file, expected) }) {
                download = DownloadUi.Failed(context.getString(R.string.update_checksum_mismatch))
                return
            }
            verifiedApk = file
            if (onScreen) install(file, target) else download = DownloadUi.Ready(needsInstallPermission = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "UpdateViewModel.downloadAndInstall: ${e.message}")
            fallBack(target, R.string.update_download_error)
        }
    }

    /** The real DownloadManager behind [DownloadQueue]. */
    private inner class SystemDownloads(private val manager: DownloadManager, private val target: UpdateStatus.Available) : DownloadQueue {
        override fun enqueue(): Long = manager.enqueue(
            DownloadManager.Request(Uri.parse(target.apkUrl))
                .setTitle(context.getString(R.string.update_download_title, target.version))
                .setMimeType(APK_MIME)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, target.apkName),
        )

        override suspend fun query(id: Long): DownloadProgress? = withContext(Dispatchers.IO) {
            manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val state = when (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadState.DONE
                    DownloadManager.STATUS_FAILED -> DownloadState.FAILED
                    DownloadManager.STATUS_RUNNING -> DownloadState.RUNNING
                    else -> DownloadState.WAITING
                }
                DownloadProgress(
                    state,
                    cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                )
            }
        }

        override fun remove(id: Long) {
            manager.remove(id)
        }
    }

    private fun install(apk: File, target: UpdateStatus.Available) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            download = DownloadUi.Ready(needsInstallPermission = true)
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            if (!open(settings)) fallBack(target, R.string.update_allow_installs)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val installer = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (open(installer)) {
            verifiedApk = null
            download = DownloadUi.None
        } else {
            fallBack(target, R.string.update_no_installer)
        }
    }

    private fun fallBack(target: UpdateStatus.Available, @StringRes message: Int) {
        download = DownloadUi.Failed(context.getString(R.string.update_release_page_opened, context.getString(message)))
        open(Intent(Intent.ACTION_VIEW, Uri.parse(target.notesUrl)))
    }

    private fun open(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.e(TAG, "UpdateViewModel.open: ${e.message}")
        false
    } catch (e: SecurityException) {
        Log.e(TAG, "UpdateViewModel.open: ${e.message}")
        false
    }

    private companion object {
        const val TAG = "Tideline"
        const val APK_MIME = "application/vnd.android.package-archive"
    }
}
