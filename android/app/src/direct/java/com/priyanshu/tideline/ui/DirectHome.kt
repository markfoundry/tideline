package com.priyanshu.tideline.ui

import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.BuildConfig
import com.priyanshu.tideline.R
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.UpdatePrefs
import com.priyanshu.tideline.update.UpdateViewModel

/** What the update banner and the Updates group can do. */
class UpdateActions(
    val onAutoCheck: (Boolean) -> Unit,
    val onCheck: () -> Unit,
    val onDownload: () -> Unit,
    val onInstall: () -> Unit,
    val onOpenReleasePage: () -> Unit,
)

/** The direct build: a banner for a newer GitHub release and the Updates group. */
fun createHomeFlavor(activity: ComponentActivity): HomeFlavor = DirectHomeFlavor(activity)

private class DirectHomeFlavor(private val activity: ComponentActivity) : HomeFlavor {
    private val updates: UpdateViewModel by activity.viewModels()
    private var autoCheck by mutableStateOf(UpdatePrefs.checkForUpdates(activity))
    private val actions = UpdateActions(
        onAutoCheck = { value ->
            autoCheck = value
            UpdatePrefs.setCheckForUpdates(activity, value)
        },
        onCheck = updates::checkNow,
        onDownload = updates::startDownload,
        onInstall = updates::continueInstall,
        onOpenReleasePage = updates::openReleasePage,
    )

    override fun onCreate() = updates.checkOnOpen()

    override fun onScreenChanged(visible: Boolean) = updates.onScreenChanged(visible)

    @Composable
    override fun Banner(dark: Boolean) {
        updates.available?.let { UpdateBanner(it, updates.download, actions, dark) }
    }

    @Composable
    override fun LastGroup(dark: Boolean) = UpdatesGroup(BuildConfig.VERSION_NAME, autoCheck, updates.check, actions, dark)
}

@Composable
internal fun UpdatesGroup(versionName: String, autoCheck: Boolean, check: CheckUi, actions: UpdateActions, dark: Boolean) =
    SettingsGroup(stringResource(R.string.group_updates), dark) {
        SwitchRow(stringResource(R.string.check_automatically), stringResource(R.string.check_automatically_summary), autoCheck, actions.onAutoCheck, dark)
        RowDivider(dark)
        val checking = check == CheckUi.CHECKING
        ActionRow(
            stringResource(R.string.check_for_updates), stringResource(checkMessage(check) ?: R.string.check_for_updates_summary), dark,
            actions.onCheck, enabled = !checking,
            trailing = {
                if (checking) CircularProgressIndicator(Modifier.size(20.dp), color = Glass.accent(dark), strokeWidth = 2.dp)
                else Chevron(dark)
            },
        )
        RowDivider(dark)
        ActionRow(stringResource(R.string.version), null, dark, onClick = null, trailing = {
            Text(versionName, color = Glass.fg2(dark), fontSize = 15.sp)
        })
    }
