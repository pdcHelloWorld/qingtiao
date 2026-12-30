package li.gkd.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.suqi8.coui.kmp.basic.Button as CouiButton
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlay
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SearchBarDefaults
import io.github.suqi8.coui.kmp.basic.InputField as CouiSearchField
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import io.github.suqi8.coui.kmp.basic.TextButton as CouiTextButton
import io.github.suqi8.coui.kmp.basic.Switch as CouiSwitch
import io.github.suqi8.coui.kmp.basic.Text as CouiText
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.window.WindowDialog
import li.gkd.app.app.AppInfoRepository
import li.gkd.app.resources.*
import li.gkd.app.rule.ruleGroupState
import li.gkd.app.settings.SettingsRepository
import li.gkd.app.state.Loadable
import li.gkd.app.ui.MainViewModel
import li.gkd.app.ui.component.*
import li.gkd.app.ui.image.GkAppIcon
import li.gkd.app.ui.navigation.ActionLogRoute
import li.gkd.app.ui.platform.SystemActionFeedback
import li.gkd.app.ui.platform.openA11ySettings
import li.gkd.app.ui.platform.openAppDetails
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun qingtiaoDashboard(vm: HomeViewModel): ScaffoldExt {
    val platform = dashboardPlatformState()
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    val subscriptions by vm.subscriptionsState.collectAsStateWithLifecycle()
    val count by SettingsRepository.actionCount.collectAsStateWithLifecycle()
    val latest by vm.latestState.collectAsStateWithLifecycle()
    val catalog by AppInfoRepository.state.collectAsStateWithLifecycle()
    val groups by ruleGroupState.collectAsStateWithLifecycle()
    val hasSource = subscriptions.value?.let { state ->
        state.subItems.any { it.enable && !it.isLocal && state.subscriptions[it.id] != null }
    } == true
    val ready = hasSource && groups.value?.groups?.let { it.globalGroups.isNotEmpty() || it.appGroupSize > 0 } == true
    val running = platform.a11yRunning && settings.enableMatch && ready
    val status = when {
        !platform.a11yRunning -> if (platform.a11yEnabled) Res.string.qt_service_interrupted else Res.string.qt_service_needed
        groups is Loadable.Failure -> Res.string.qt_load_failed
        !hasSource -> Res.string.qt_rules_needed
        !ready -> Res.string.qt_no_splash_rules
        !settings.enableMatch -> Res.string.qt_paused
        else -> Res.string.qt_running
    }
    val mainVm = MainViewModel.requireCurrent()
    return ScaffoldExt(BottomNavItem.Dashboard, topBar = {}) { padding ->
        val scroll = rememberLazyListState()
        ResetPageScrollOnRequest(vm.homeState, BottomNavItem.Dashboard) { scroll.animateScrollToItem(0) }
        LazyColumn(Modifier.fillMaxSize().padding(padding), scroll,
            contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item { Heading(stringResource(Res.string.qt_name), stringResource(Res.string.qt_tagline)) }
            item {
                Column(Modifier.fillMaxWidth().gkGlassSurface().padding(26.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(Res.string.qt_splash_only), color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(status), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(if (running) Res.string.qt_running_detail else Res.string.qt_setup_detail),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CouiButton(onClick = {
                        when {
                            !ready -> vm.showQingtiaoDialog(QingtiaoDialog.Source)
                            !platform.a11yRunning -> openA11ySettings()
                            else -> vm.toggleMatching()
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        CouiText(stringResource(when {
                            !ready -> Res.string.qt_confirm_source
                            !platform.a11yRunning -> Res.string.qt_grant_a11y
                            settings.enableMatch -> Res.string.qt_pause
                            else -> Res.string.qt_resume
                        }))
                    }
                }
            }
            item {
                StaticCard {
                    Text(stringResource(Res.string.qt_skipped), style = MaterialTheme.typography.labelLarge)
                    Text(count.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(Res.string.qt_count_note), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                ActionRow(stringResource(Res.string.qt_recent), when (latest) {
                    Loadable.Loading -> stringResource(Res.string.qt_loading)
                    is Loadable.Failure -> stringResource(Res.string.qt_load_failed)
                    is Loadable.Ready -> latest.value?.record?.let { catalog.snapshot?.apps?.get(it.appId)?.name ?: it.appId }
                        ?: stringResource(Res.string.qt_no_records)
                }) { mainVm.navigator.navigate(ActionLogRoute()) }
            }
            if (!platform.a11yRunning || !ready) item {
                ActionRow(stringResource(Res.string.qt_setup_title), stringResource(Res.string.qt_setup_steps)) {
                    if (!ready) vm.showQingtiaoDialog(QingtiaoDialog.Source) else openA11ySettings()
                }
            }
            gkPageBottomSpace()
        }
    }
}

@Composable
fun qingtiaoApps(vm: HomeViewModel): ScaffoldExt {
    val apps by vm.appsState.collectAsStateWithLifecycle()
    val search by vm.appListState.collectAsStateWithLifecycle()
    val blocked by SettingsRepository.blockMatchAppList.collectAsStateWithLifecycle()
    return ScaffoldExt(BottomNavItem.AppList, topBar = {}) { padding ->
        val scroll = rememberLazyListState()
        val atTop by remember { derivedStateOf { !scroll.canScrollBackward } }
        // Match the demo: reverse scrolling keeps the header collapsed until the list is at its top.
        val collapseFraction = animateFloatAsState(
            if (atTop) 0f else 1f,
            tween(180, easing = Easing { 1f - (1f - it) * (1f - it) }),
        )
        var headingHeight by remember { mutableIntStateOf(0) }
        var searchFocused by remember { mutableStateOf(false) }
        val focus = LocalFocusManager.current
        val direction = LocalLayoutDirection.current
        val density = LocalDensity.current
        val background = gkGlassBackgroundBrush()
        val backdrop = rememberLayerBackdrop {
            drawRect(background)
            drawContent()
        }
        ResetPageScrollOnRequest(vm.homeState, BottomNavItem.AppList) {
            scroll.animateScrollToItem(0)
        }
        CompositionLocalProvider(LocalBackdrop provides backdrop, LocalEdgeToEdge provides true) {
            GkScaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                topBar = {
                    AppBarBlurOverlay(
                        modifier = Modifier.fillMaxWidth(),
                        scrollFraction = { if (atTop) collapseFraction.value else 1f },
                    ) {
                        Column(Modifier.fillMaxWidth().padding(
                            start = padding.calculateStartPadding(direction),
                            top = padding.calculateTopPadding(),
                            end = padding.calculateEndPadding(direction),
                        )) {
                            Box(Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                                val heading = measurable.measure(constraints.copy(minHeight = 0))
                                headingHeight = heading.height
                                val offset = -(heading.height * collapseFraction.value).roundToInt()
                                layout(heading.width, (heading.height + offset).coerceAtLeast(0)) {
                                    heading.placeRelative(0, offset)
                                }
                            }) {
                                Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp)) {
                                    Heading(stringResource(Res.string.apps_title), stringResource(Res.string.qt_apps_hint))
                                }
                            }
                            val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                            val shadowFraction = if (searchFocused || !atTop) 1f else collapseFraction.value
                            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
                                // Same outside-only shadow as coui17's example search capsule.
                                Box(Modifier.matchParentSize().drawWithContent {
                                    val radius = size.height / 2f
                                    val capsule = Path().apply {
                                        addRoundRect(RoundRect(0f, 0f, size.width, size.height, radius, radius))
                                    }
                                    clipPath(capsule, ClipOp.Difference) { this@drawWithContent.drawContent() }
                                }.dropShadow(CircleShape, Shadow(
                                    radius = 20.20.dp,
                                    color = Color.Black.copy(alpha = (if (dark) 68f else 34f) / 255f * shadowFraction),
                                    offset = DpOffset(0.dp, 2.02.dp),
                                )))
                                CouiSearchField(
                                    query = search.search, onQueryChange = vm::setAppSearchText,
                                    // This is an inline field, not the demo's dismissible search page.
                                    onSearch = { focus.clearFocus() }, expanded = false,
                                    onExpandedChange = {},
                                    modifier = Modifier.fillMaxWidth().height(40.dp)
                                        .onFocusChanged { searchFocused = it.hasFocus },
                                    label = stringResource(Res.string.qt_search_apps),
                                    glowColor = if (searchFocused) SearchBarDefaults.causticGlowColor() else null,
                                )
                            }
                        }
                    }
                },
            ) { barPadding ->
                val collapsedHeight = (headingHeight * collapseFraction.value).roundToInt()
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    LazyColumn(Modifier.fillMaxSize().layout { measurable, constraints ->
                        val list = measurable.measure(constraints.copy(
                            minHeight = constraints.minHeight + collapsedHeight,
                            maxHeight = constraints.maxHeight + collapsedHeight,
                        ))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            list.placeRelative(0, -collapsedHeight)
                        }
                    }, scroll,
                        contentPadding = PaddingValues(
                            start = 24.dp + padding.calculateStartPadding(direction),
                            top = barPadding.calculateTopPadding() + with(density) { collapsedHeight.toDp() } + 12.dp,
                            end = 24.dp + padding.calculateEndPadding(direction),
                            bottom = 24.dp,
                        ), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (val loaded = apps) {
                            Loadable.Loading -> item { Text(stringResource(Res.string.qt_loading)) }
                            is Loadable.Failure -> item { Text(stringResource(Res.string.qt_load_failed)) }
                            is Loadable.Ready -> {
                                val source = loaded.value
                                if (!source.canQueryPackages || source.queryPackagesAbnormal) item {
                                    Text(stringResource(Res.string.qt_apps_visibility), color = MaterialTheme.colorScheme.error)
                                }
                                val filtered = source.apps.filter {
                                    it.name.contains(search.query, true) || it.id.contains(search.query, true)
                                }
                                if (filtered.isEmpty()) item { Text(stringResource(Res.string.qt_apps_empty)) }
                                items(filtered, key = { it.id }, contentType = { "app" }) { info ->
                                    BasicComponent(
                                        modifier = Modifier.clip(RoundedCornerShape(22.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow),
                                        startAction = { GkAppIcon(info.id, 36.dp) },
                                        endActions = {
                                            CouiSwitch(checked = info.id !in blocked, onCheckedChange = { enabled ->
                                                SettingsRepository.updateBlockMatchAppList { if (enabled) it - info.id else it + info.id }
                                            }, modifier = Modifier.semantics { contentDescription = info.name })
                                        },
                                    ) {
                                        Text(info.name, style = MaterialTheme.typography.titleMedium)
                                        Text(stringResource(when {
                                            info.id in blocked -> Res.string.qt_app_disabled
                                            source.ruleStats[info.id]?.hasRules == true -> Res.string.qt_app_covered
                                            source.ruleStatsFailed -> Res.string.qt_load_failed
                                            else -> Res.string.qt_app_uncovered
                                        }), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        gkPageBottomSpace()
                    }
                }
            }
        }
    }
}

@Composable
fun qingtiaoSettings(vm: HomeViewModel): ScaffoldExt {
    val hideRecentsLabel = stringResource(Res.string.qt_hide_recents)
    val miniProgramLabel = stringResource(Res.string.qt_wechat_mini_program_skip)
    val subscriptions by vm.subscriptionsState.collectAsStateWithLifecycle()
    val busy by vm.sourceBusy.collectAsStateWithLifecycle()
    val message by vm.sourceMessage.collectAsStateWithLifecycle()
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    val state = subscriptions.value
    val item = state?.subItems?.firstOrNull { !it.isLocal && it.enable }
    val raw = item?.let { state.subscriptions[it.id] }
    return ScaffoldExt(BottomNavItem.Settings, topBar = {}) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { Heading(stringResource(Res.string.settings_title), stringResource(Res.string.qt_settings_hint)) }
            item {
                StaticCard {
                    Text(stringResource(Res.string.qt_rule_source), style = MaterialTheme.typography.titleLarge)
                    Text(raw?.name ?: stringResource(Res.string.qt_source_recommended))
                    if (raw != null) Text(stringResource(Res.string.qt_source_version, raw.version.toString()),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item?.updateUrl ?: DEFAULT_SPLASH_SOURCE, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CouiButton(onClick = { vm.showQingtiaoDialog(QingtiaoDialog.Source) }) {
                            CouiText(stringResource(if (raw == null) Res.string.qt_confirm_source else Res.string.qt_change_source))
                        }
                        if (raw != null) CouiTextButton(
                            text = stringResource(if (busy) Res.string.qt_updating else Res.string.qt_update_now),
                            onClick = vm::updateSplashSource, enabled = !busy)
                    }
                    if (state?.refreshErrors?.isNotEmpty() == true || state?.loadErrors?.isNotEmpty() == true) {
                        Text(stringResource(Res.string.qt_update_failed), color = MaterialTheme.colorScheme.error)
                    }
                    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
            item {
                BasicComponent(
                    modifier = Modifier.clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    endActions = {
                        CouiSwitch(
                            checked = settings.enableWechatMiniProgramSkip,
                            onCheckedChange = { enabled ->
                                SettingsRepository.updateSettings { it.copy(enableWechatMiniProgramSkip = enabled) }
                            },
                            modifier = Modifier.semantics { contentDescription = miniProgramLabel },
                        )
                    },
                ) {
                    Text(miniProgramLabel, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(Res.string.qt_wechat_mini_program_skip_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                BasicComponent(
                    modifier = Modifier.clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    endActions = {
                        CouiSwitch(checked = settings.enableDarkTheme == null, onCheckedChange = { follow ->
                            SettingsRepository.updateSettings { it.copy(enableDarkTheme = if (follow) null else false) }
                        })
                    },
                ) {
                        Text(stringResource(Res.string.qt_system_theme), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(Res.string.qt_system_theme_detail), style = MaterialTheme.typography.bodySmall)
                }
            }
            item { ActionRow(stringResource(Res.string.qt_background), stringResource(Res.string.qt_background_summary)) {
                vm.showQingtiaoDialog(QingtiaoDialog.Background)
            } }
            item {
                BasicComponent(
                    modifier = Modifier.clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    endActions = {
                        CouiSwitch(
                            checked = settings.excludeFromRecents,
                            onCheckedChange = vm::requestHideFromRecents,
                            modifier = Modifier.semantics {
                                contentDescription = hideRecentsLabel
                            },
                        )
                    },
                ) {
                    Text(stringResource(Res.string.qt_hide_recents), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(Res.string.qt_hide_recents_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { ActionRow(stringResource(Res.string.qt_about), stringResource(Res.string.qt_about_summary)) {
                vm.showQingtiaoDialog(QingtiaoDialog.About)
            } }
            gkPageBottomSpace()
        }
    }
}

@Composable
fun QingtiaoDialogs(vm: HomeViewModel) {
    val dialog by vm.qingtiaoDialog.collectAsStateWithLifecycle()
    val draft by vm.sourceDraft.collectAsStateWithLifecycle()
    val busy by vm.sourceBusy.collectAsStateWithLifecycle()
    val message by vm.sourceMessage.collectAsStateWithLifecycle()
    val active = dialog ?: return
    val dismiss = { vm.showQingtiaoDialog(null) }
    val title = when (active) {
        QingtiaoDialog.Source -> Res.string.qt_rule_source
        QingtiaoDialog.Background -> Res.string.qt_background
        QingtiaoDialog.HideFromRecents -> Res.string.qt_hide_recents
        QingtiaoDialog.About -> Res.string.qt_about
    }
    val summary = when (active) {
        QingtiaoDialog.Source -> Res.string.qt_source_consent
        QingtiaoDialog.Background -> Res.string.qt_background_guide
        QingtiaoDialog.HideFromRecents -> Res.string.qt_hide_recents_confirm
        QingtiaoDialog.About -> Res.string.qt_credits
    }
    val confirm = when (active) {
        QingtiaoDialog.Source -> if (busy) Res.string.qt_updating else Res.string.qt_download_confirm
        QingtiaoDialog.Background -> Res.string.qt_app_settings
        QingtiaoDialog.HideFromRecents -> Res.string.qt_hide_recents_locked
        QingtiaoDialog.About -> Res.string.qt_close
    }
    WindowDialog(
        show = true, onDismissRequest = dismiss,
        title = stringResource(title), summary = stringResource(summary),
        modifier = Modifier.gkGlassSurface(), backgroundColor = Color.Transparent,
    ) {
        when (active) {
            QingtiaoDialog.Source -> Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CouiTextField(draft, vm::setSourceDraft, Modifier.fillMaxWidth(), singleLine = true,
                    label = stringResource(Res.string.qt_source_url), showClearButton = true)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                CouiTextButton(text = stringResource(Res.string.qt_source_home),
                    onClick = { SystemActionFeedback.openExternal("https://github.com/Lin-arm/GKD_subscription") })
            }
            QingtiaoDialog.About -> Column(Modifier.padding(horizontal = 24.dp)) {
                CouiTextButton(text = stringResource(Res.string.qt_gkd_source),
                    onClick = { SystemActionFeedback.openExternal("https://github.com/gkd-kit/gkd/tree/fe6736fb") })
                CouiTextButton(text = stringResource(Res.string.qt_coui_source),
                    onClick = { SystemActionFeedback.openExternal("https://github.com/Costben/coui17/tree/095be5de") })
            }
            else -> Unit
        }
        DialogButtonBar(
            modifier = Modifier.padding(top = 8.dp),
            negative = if (active == QingtiaoDialog.About) null else DialogButtonBarAction(
                text = stringResource(if (active == QingtiaoDialog.Background) Res.string.qt_close else Res.string.qt_cancel),
                onClick = dismiss,
            ),
            positive = DialogButtonBarAction(
                text = stringResource(confirm), recommended = true,
                enabled = active != QingtiaoDialog.Source || !busy,
                onClick = {
                    when (active) {
                        QingtiaoDialog.Source -> vm.saveSplashSource()
                        QingtiaoDialog.Background -> { dismiss(); openAppDetails() }
                        QingtiaoDialog.HideFromRecents -> vm.confirmHideFromRecents()
                        QingtiaoDialog.About -> dismiss()
                    }
                },
            ),
        )
    }
}

@Composable
private fun Heading(title: String, subtitle: String) {
    Column(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StaticCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun ActionRow(title: String, detail: String, onClick: () -> Unit) {
    BasicComponent(
        modifier = Modifier.clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        onClick = onClick,
        endActions = { GkIcon(GkIcons.KeyboardArrowRight, contentDescription = null) },
    ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
