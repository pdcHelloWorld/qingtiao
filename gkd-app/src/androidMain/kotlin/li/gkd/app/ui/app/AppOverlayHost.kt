package li.gkd.app.ui.app

import androidx.compose.runtime.getValue
import li.gkd.app.util.copyText
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import li.gkd.app.resources.*
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.window.WindowAlertDialog
import li.gkd.app.ui.platform.openAppDetails
import org.jetbrains.compose.resources.stringResource

@Composable
@OptIn(ExperimentalCOUIApi::class)
fun AppOverlayHost() {
    val activity = LocalActivity.current as li.gkd.app.MainActivity
    val mainVm = activity.mainVm
    mainVm.dialogRequests.Render()
    mainVm.textDialog.Render(onCopy = ::copyText)
    val restricted by accessRestrictedSettingsShowFlow.collectAsStateWithLifecycle()
    if (restricted) WindowAlertDialog(
        show = true,
        onConfirm = { dismissAccessRestrictedSettingsDialog(); openAppDetails() },
        onCancel = ::dismissAccessRestrictedSettingsDialog,
        title = stringResource(Res.string.qt_grant_a11y),
        summary = stringResource(Res.string.qt_background_guide),
        confirmText = stringResource(Res.string.qt_app_settings),
        cancelText = stringResource(Res.string.qt_close),
    )
}

private val accessRestrictedSettingsShowFlow = MutableStateFlow(false)

fun showAccessRestrictedSettingsDialog() {
    accessRestrictedSettingsShowFlow.value = true
}

private fun dismissAccessRestrictedSettingsDialog() {
    accessRestrictedSettingsShowFlow.value = false
}
