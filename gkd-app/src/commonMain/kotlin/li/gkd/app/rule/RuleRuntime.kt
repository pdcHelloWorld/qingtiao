package li.gkd.app.rule

import kotlinx.atomicfu.atomic

data class RuleMatchEnvironment(
    val launcherAppId: String = "",
    val systemAppIds: Set<String> = emptySet(),
    val enableWechatMiniProgramSkip: Boolean = true,
)

/** Owned by the execution host; shared across its rule snapshots, never a global service. */
class RuleRuntime(
    val now: () -> Long = System::currentTimeMillis,
    val environment: () -> RuleMatchEnvironment = { RuleMatchEnvironment() },
    private val cancelPending: (ResolvedRule) -> Unit = {},
) {
    private data class Trigger(val rule: ResolvedRule?, val time: Long)

    private val trigger = atomic(Trigger(null, 0L))
    private val changedAt = atomic(0L)
    private val miniProgramOpenedAt = atomic<Long?>(null)
    val lastTriggerRule: ResolvedRule? get() = trigger.value.rule
    val lastTriggerTime: Long get() = trigger.value.time
    val appChangeTime: Long get() = changedAt.value
    val splashWindowOpen: Boolean get() = now() - appChangeTime in 0L until 10_000L

    fun onAppChanged(time: Long) {
        changedAt.value = time
        miniProgramOpenedAt.value = null
    }

    fun onActivityChanged(previous: TopActivity, current: TopActivity, time: Long) {
        if (!current.isWechatMiniProgram()) {
            miniProgramOpenedAt.value = null
        } else if (!previous.isWechatMiniProgram()) {
            miniProgramOpenedAt.value = time
        }
    }

    fun matchWindowOpen(rule: ResolvedRule): Boolean {
        val openedAt = miniProgramOpenedAt.value
        if (openedAt != null && !environment().enableWechatMiniProgramSkip) return false
        if (rule !is AppRule || !rule.isWechatMiniProgramSplash) return splashWindowOpen
        if (openedAt == null) return false
        return now() - openedAt in 0L until 10_000L
    }

    fun onTriggered(rule: ResolvedRule, time: Long) {
        trigger.value = Trigger(rule, time)
    }

    fun onReset(rule: ResolvedRule) = cancelPending(rule)
}

private fun TopActivity.isWechatMiniProgram(): Boolean {
    if (appId != "com.tencent.mm") return false
    val activity = activityId ?: return false
    val prefix = "com.tencent.mm.plugin.appbrand.ui.AppBrandUI"
    return (activity.startsWith(prefix) && activity.removePrefix(prefix).all(Char::isDigit)) ||
        activity == "com.tencent.mm.plugin.appbrand.ui.AppBrandPluginUI" ||
        activity == "com.tencent.mm.plugin.appbrand.launching.AppBrandLaunchProxyUI"
}
