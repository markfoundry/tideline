package com.priyanshu.tideline.update

import android.app.Application
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.priyanshu.tideline.BuildConfig
import com.priyanshu.tideline.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
 * release's SHA256SUMS.txt when there is one, and hands it to the system installer. Whatever goes wrong, the release
 * page opens in the browser instead. It lives in a ViewModel so a screen rotation does not cancel a download.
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
        if (!Prefs.checkForUpdates(context)) return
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
        val manager = context.getSystemService(DownloadManager::class.java)
        var id = -1L
        try {
            download = DownloadUi.Preparing
            val expected = target.checksumsUrl?.let { url ->
                withContext(Dispatchers.IO) { runCatching { Sha256Sums.find(fetcher.fetchText(url), target.apkName) }.getOrNull() }
            }
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (manager == null || dir == null) return fallBack(target, "This phone cannot download the update here.")
            dir.listFiles { file -> file.name.endsWith(".apk") }?.forEach { it.delete() }
            val file = File(dir, target.apkName)

            val request = DownloadManager.Request(Uri.parse(target.apkUrl))
                .setTitle("Tideline ${target.version}")
                .setMimeType(APK_MIME)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, target.apkName)
            id = manager.enqueue(request)
            download = DownloadUi.Downloading(-1)
            if (!waitFor(manager, id)) return fallBack(target, "The download did not finish.")

            download = DownloadUi.Verifying
            if (expected != null && !withContext(Dispatchers.IO) { Sha256Sums.hex(file) }.equals(expected, ignoreCase = true)) {
                file.delete()
                download = DownloadUi.Failed("The download did not match its checksum, so it was not installed.")
                return
            }
            verifiedApk = file
            if (onScreen) install(file, target) else download = DownloadUi.Ready(needsInstallPermission = false)
        } catch (e: CancellationException) {
            if (id >= 0) manager?.remove(id)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "UpdateViewModel.downloadAndInstall: ${e.message}")
            fallBack(target, "The update could not be downloaded here.")
        }
    }

    /** Polls DownloadManager. True when the file is complete, false when it failed or stalled for a minute. */
    private suspend fun waitFor(manager: DownloadManager, id: Long): Boolean {
        var waiting = 0
        while (true) {
            val progress = withContext(Dispatchers.IO) { query(manager, id) } ?: return false
            when (progress.status) {
                DownloadManager.STATUS_SUCCESSFUL -> return true
                DownloadManager.STATUS_FAILED -> return false
                DownloadManager.STATUS_RUNNING -> {
                    waiting = 0
                    download = DownloadUi.Downloading(if (progress.total > 0) (progress.done * 100 / progress.total).toInt() else -1)
                }
                else -> if (++waiting > STALL_POLLS) return false
            }
            delay(POLL_MS)
        }
    }

    private class Progress(val status: Int, val done: Long, val total: Long)

    private fun query(manager: DownloadManager, id: Long): Progress? =
        manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            Progress(
                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
            )
        }

    private fun install(apk: File, target: UpdateStatus.Available) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            download = DownloadUi.Ready(needsInstallPermission = true)
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            if (!open(settings)) fallBack(target, "Allow Tideline to install apps in Settings, then try again.")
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
            fallBack(target, "This phone has no installer for the update.")
        }
    }

    private fun fallBack(target: UpdateStatus.Available, message: String) {
        download = DownloadUi.Failed("$message The release page is open in your browser.")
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
        const val POLL_MS = 400L
        const val STALL_POLLS = 150
    }
}
