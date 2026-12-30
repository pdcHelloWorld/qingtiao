package li.gkd.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import li.gkd.app.app.AppInfoRepository
import li.gkd.app.resources.*
import li.gkd.app.state.Loadable
import li.gkd.app.ui.MainViewModel
import li.gkd.app.ui.component.*
import li.gkd.app.ui.navigation.ActionLogRoute
import li.gkd.app.ui.state.BaseViewModel
import li.gkd.db.ActionLog
import li.gkd.db.Db
import org.jetbrains.compose.resources.stringResource

class QingtiaoRecordsViewModel : BaseViewModel() {
    val records = Db.actionLogDao.query()
        .map<List<ActionLog>, Loadable<List<ActionLog>>> { Loadable.Ready(it) }
        .catch { emit(Loadable.Failure(it)) }.stateInit(Loadable.Loading)
}

@Composable
fun QingtiaoRecordsPage(route: ActionLogRoute) {
    val mainVm = MainViewModel.requireCurrent()
    val vm = viewModel { QingtiaoRecordsViewModel() }
    val records by vm.records.collectAsStateWithLifecycle()
    val catalog by AppInfoRepository.state.collectAsStateWithLifecycle()
    GkScaffold(topBar = {
        GkTopAppBar(title = { Text(stringResource(Res.string.qt_recent)) }, navigationIcon = {
            GkIconButton(imageVector = GkIcons.ArrowBack, onClick = { mainVm.navigator.pop() })
        })
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            when (val state = records) {
                Loadable.Loading -> item { Text(stringResource(Res.string.qt_loading)) }
                is Loadable.Failure -> item { Text(stringResource(Res.string.qt_load_failed)) }
                is Loadable.Ready -> {
                    val filtered = state.value.filter {
                        (route.appId == null || route.appId == it.appId) &&
                            (route.subsId == null || route.subsId == it.subsId)
                    }
                    if (filtered.isEmpty()) item { Text(stringResource(Res.string.qt_no_records)) }
                    items(filtered, key = { it.id }) { record ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(catalog.snapshot?.apps?.get(record.appId)?.name ?: record.appId,
                                style = MaterialTheme.typography.titleMedium)
                            GkLogTimeText(record.ctime)
                            Text(stringResource(Res.string.qt_record_version, record.subsVersion.toString()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            gkPageBottomSpace()
        }
    }
}
