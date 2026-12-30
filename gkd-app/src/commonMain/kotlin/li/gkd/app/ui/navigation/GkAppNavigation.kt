package li.gkd.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import li.gkd.app.ui.MainViewModel
import li.gkd.app.ui.crash.CrashReportPage
import li.gkd.app.ui.home.HomePage
import li.gkd.app.ui.home.QingtiaoRecordsPage
import li.gkd.app.ui.platform.UiHost

/** Only the splash assistant's product routes are reachable. */
@Composable
fun GkAppNavigation(host: UiHost) {
    val mainVm = MainViewModel.requireCurrent()
    GkNavigation(mainVm.navigator.backStack, mainVm.navigator::pop) { entry ->
        NavEntry(entry, contentKey = entry.id, metadata = entry.route.transition.toMetadata()) {
            when (val route = entry.route) {
                is ActionLogRoute -> QingtiaoRecordsPage(route)
                CrashReportRoute -> CrashReportPage()
                else -> HomePage(host)
            }
        }
    }
}