package li.gkd.app.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import li.gkd.app.ui.MainViewModel
import li.gkd.app.ui.platform.UiHost
import li.gkd.app.ui.component.GkGlassBackground

@Composable
fun HomePage(host: UiHost) {
    val mainVm = MainViewModel.requireCurrent()
    val vm = viewModel { HomeViewModel() }
    DisposableEffect(vm, mainVm.homeNavigation) {
        mainVm.homeNavigation.bind(vm.homeState)
        onDispose { mainVm.homeNavigation.unbind(vm.homeState) }
    }
    GkGlassBackground {
        GkHomeHost(vm.homeState) { tab ->
            when (tab) {
                BottomNavItem.Dashboard -> qingtiaoDashboard(vm)
                BottomNavItem.AppList -> qingtiaoApps(vm)
                BottomNavItem.SubsManage, BottomNavItem.Settings -> qingtiaoSettings(vm)
            }
        }
        QingtiaoDialogs(vm)
    }
}
