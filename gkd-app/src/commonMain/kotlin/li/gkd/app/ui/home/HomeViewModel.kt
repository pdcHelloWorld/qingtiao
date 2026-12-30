package li.gkd.app.ui.home

import li.gkd.app.ui.component.MultiSelectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import li.gkd.app.app.AppInfoRepository
import li.gkd.app.rule.ruleGroupState
import li.gkd.app.settings.SettingsRepository
import li.gkd.app.state.Loadable
import li.gkd.app.state.MutexState
import li.gkd.app.subscription.SubscriptionRepository
import li.gkd.app.subscription.SubscriptionResult
import li.gkd.app.ui.page.BackupDialog
import li.gkd.app.ui.state.BaseViewModel
import li.gkd.app.ui.subscription.SubsManageUiState
import li.gkd.db.Db
import li.gkd.db.SubscriptionIds
import li.gkd.db.SubsItem
import li.gkd.app.resources.*
import org.jetbrains.compose.resources.getString
import java.net.URI

/** Business state owned by the HomeRoute navigation entry. */
class HomeViewModel : BaseViewModel() {
    val qingtiaoDialog: StateFlow<QingtiaoDialog?>
        field = MutableStateFlow(null)
    val sourceDraft: StateFlow<String>
        field = MutableStateFlow(DEFAULT_SPLASH_SOURCE)
    val sourceBusy: StateFlow<Boolean>
        field = MutableStateFlow(false)
    val sourceMessage: StateFlow<String?>
        field = MutableStateFlow(null)

    fun showQingtiaoDialog(dialog: QingtiaoDialog?) {
        if (dialog == QingtiaoDialog.Source) {
            sourceDraft.value = subscriptionsState.value.value?.subItems
                ?.firstOrNull { !it.isLocal && it.enable }?.updateUrl ?: DEFAULT_SPLASH_SOURCE
            sourceMessage.value = null
        }
        qingtiaoDialog.value = dialog
    }

    fun setSourceDraft(value: String) { sourceDraft.value = value }

    fun requestHideFromRecents(enabled: Boolean) {
        if (enabled) {
            qingtiaoDialog.value = QingtiaoDialog.HideFromRecents
        } else {
            SettingsRepository.updateSettings { it.copy(excludeFromRecents = false) }
        }
    }

    fun confirmHideFromRecents() {
        if (qingtiaoDialog.value != QingtiaoDialog.HideFromRecents) return
        SettingsRepository.updateSettings { it.copy(excludeFromRecents = true) }
        qingtiaoDialog.value = null
    }

    fun saveSplashSource() {
        if (sourceBusy.value) return
        sourceBusy.value = true
        scope.launch {
            try {
                val url = sourceDraft.value.trim()
                val uri = runCatching { URI(url) }.getOrNull()
                if (uri?.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null) {
                    sourceMessage.value = getString(Res.string.qt_source_invalid)
                    return@launch
                }
                val result = SubscriptionRepository.addOrModifyRemote(url, replaceExisting = true)
                sourceMessage.value = result.message()
                if (result is SubscriptionResult.Success) {
                    SettingsRepository.acceptTerms()
                    qingtiaoDialog.value = null
                }
            } finally {
                sourceBusy.value = false
            }
        }
    }

    fun updateSplashSource() {
        if (sourceBusy.value) return
        sourceBusy.value = true
        scope.launch {
            try {
                sourceMessage.value = SubscriptionRepository.refresh().message()
            } finally { sourceBusy.value = false }
        }
    }

    val settingsDialogVisible: StateFlow<Boolean>
        field = MutableStateFlow(false)

    fun setSettingsDialogVisible(value: Boolean) {
        settingsDialogVisible.value = value
    }

    val selection = MultiSelectionState<Long>()

    val backupDialog: StateFlow<BackupDialog?>
        field = MutableStateFlow(null)

    fun setBackupDialog(value: BackupDialog?) {
        backupDialog.value = value
    }

    val showRestrictionDetails: StateFlow<Boolean>
        field = MutableStateFlow(false)

    fun setShowRestrictionDetails(value: Boolean) {
        showRestrictionDetails.value = value
    }

    val appListState: StateFlow<AppListPageState>
        field = MutableStateFlow(AppListPageState())

    init {
        scope.launch {
            appListState.map { it.search }.distinctUntilChanged().debounce(200).collect { query ->
                appListState.update { it.copy(query = query.trim()) }
            }
        }
    }

    fun setAppSearchText(value: String) {
        appListState.update { it.copy(search = value) }
    }

    fun closeAppSearch() {
        appListState.update { it.copy(search = "", searchOpen = false) }
    }

    fun toggleAppSearch() {
        appListState.update {
            if (!it.searchOpen) it.copy(searchOpen = true)
            else if (it.search.isEmpty()) it.copy(searchOpen = false)
            else it.copy(search = "")
        }
    }

    fun toggleAppListEdit(blocked: Set<String>) {
        appListState.update { it.copy(editingFilter = if (it.editingFilter == null) blocked else null) }
    }

    fun closeAppListEdit() {
        appListState.update { it.copy(editingFilter = null) }
    }

    fun leaveAppList() {
        appListState.update {
            it.copy(searchOpen = it.searchOpen && it.search.isNotEmpty(), editingFilter = null)
        }
    }

    val homeState = HomeState(onTabChanged = { tab ->
        if (tab != BottomNavItem.SubsManage) selection.clear()
    })
    val latestState = HomeDataSources.observeLatest().stateInit(Loadable.Loading)

    val appsState = AppListSources.observe(
        AppInfoRepository.state,
        ruleGroupState,
        Db.actionLogDao.queryLatestUniqueAppIds(),
        Db.appLastVisitDao.query(),
        Db.ruleTriggerStatsDao.observe(),
        globalGroupCounts = { it.groups.appIdToGlobalGroupCount },
        appGroups = { it.groups.appIdToAllGroups },
    ).stateInit(Loadable.Loading)

    private val batchMutex = MutexState()
    val batchBusyFlow: StateFlow<Boolean> get() = batchMutex.state

    suspend fun runBatchAction(action: suspend () -> Unit) {
        batchMutex.tryWithStateLock(action)
    }

    val powerWarningItemFlow: StateFlow<SubsItem?>
        field = MutableStateFlow(null)

    val subscriptionsState: StateFlow<Loadable<SubsManageUiState>> =
        SubscriptionRepository.snapshotFlow.flatMapLatest { snapshotState ->
            when (snapshotState) {
                Loadable.Loading -> flowOf(Loadable.Loading)
                is Loadable.Failure -> flowOf(snapshotState)
                is Loadable.Ready -> combine(
                    Db.subsItemDao.query(),
                    Db.ruleTriggerStatsDao.observe(),
                ) { subItems, records ->
                    SubsManageUiState(
                        subItems = subItems,
                        subscriptions = snapshotState.value.subscriptions,
                        loadErrors = snapshotState.value.loadErrors,
                        refreshErrors = snapshotState.value.updateErrors,
                        triggerCounts = records.groupBy { it.subsId }
                            .mapValues { (_, rows) -> rows.sumOf { it.triggerCount } },
                    )
                }.map<SubsManageUiState, Loadable<SubsManageUiState>> { Loadable.Ready(it) }
                    .catch { emit(Loadable.Failure(it)) }
            }
        }.stateIn(scope, SharingStarted.Eagerly, Loadable.Loading)

    fun setUpdateInterval(value: Long) {
        SettingsRepository.updateSettings { it.copy(updateSubsInterval = value) }
    }

    fun setPowerWarningEnabled(enabled: Boolean) {
        SettingsRepository.updateSettings { it.copy(subsPowerWarn = enabled) }
    }

    fun toggleMatching() {
        SettingsRepository.updateSettings { it.copy(enableMatch = !it.enableMatch) }
    }

    fun enableMatching() {
        SettingsRepository.updateSettings { it.copy(enableMatch = true) }
    }

    suspend fun refreshSubscriptions() = SubscriptionRepository.refresh()

    suspend fun deleteSubscriptions(ids: Set<Long>): SubscriptionResult =
        SubscriptionRepository.delete(*(ids - SubscriptionIds.LOCAL).toLongArray())

    suspend fun updateOrder(items: List<SubsItem>) = Db.subsItemDao.batchUpdateOrder(items)

    suspend fun requestSubscriptionEnabled(item: SubsItem, enabled: Boolean) {
        if (!SubscriptionRepository.requestEnabled(item.id, enabled)) {
            powerWarningItemFlow.value = item
        }
    }

    fun dismissPowerWarning() {
        powerWarningItemFlow.value = null
    }

    suspend fun confirmPowerWarning() {
        val item = powerWarningItemFlow.value ?: return
        powerWarningItemFlow.value = null
        SubscriptionRepository.requestEnabled(item.id, true, confirmed = true)
    }

}

enum class QingtiaoDialog { Source, Background, HideFromRecents, About }
const val DEFAULT_SPLASH_SOURCE = "https://gkd667.vv.ax/gkd.json5"
