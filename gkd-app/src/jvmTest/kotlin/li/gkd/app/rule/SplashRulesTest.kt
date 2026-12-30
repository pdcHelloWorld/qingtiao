package li.gkd.app.rule

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import li.gkd.app.model.AppInfo
import li.gkd.app.subscription.RawSubscription
import li.gkd.app.subscription.UsedSubsEntry
import li.gkd.db.SubsItem

class SplashRulesTest {
    private fun summary(runtime: RuleRuntime, extra: String = ""): RuleSummary {
        val subscription = RawSubscription.parse(
            """{
              id: 1, name: 'Test', version: 1,
              globalGroups: [
                {key: 1, name: '开屏广告-全局', matchAnyApp: true, rules: [{matches: '*', actionCd: 0}]},
                {key: 2, name: '功能类-自动确认', enable: true, rules: [{matches: '*'}]}
              ],
              apps: [{id: 'app.test', groups: [
                {key: 1, name: '开屏广告', $extra rules: [{matches: '*', actionCd: 0}]},
                {key: 2, name: '局部广告', enable: true, rules: [{matches: '*'}]}
              ]}]
            }""".trimIndent(),
        )
        return RuleSummaryBuilder.build(
            runtime,
            listOf(UsedSubsEntry(SubsItem(1, enable = true, order = 0), subscription)),
            mapOf("app.test" to AppInfo("app.test", "Test", 1, "1", false, 0, false, 0)),
            emptyList(), emptyList(), emptyList(),
        )
    }

    @Test
    fun nonSplashGroupsNeverReachExecutionOrDisplayedCounts() {
        val runtime = RuleRuntime(now = { 1_000L })
        runtime.onAppChanged(1_000)
        val summary = summary(runtime)
        assertEquals(listOf("开屏广告-全局"), summary.globalRules.map { it.g.group.name })
        assertEquals(listOf("开屏广告"), summary.appIdToRules.getValue("app.test").map { it.g.group.name })
        assertEquals(1, summary.appIdToAllGroups.getValue("app.test").size)
    }

    @Test
    fun appBlacklistBlocksBothGlobalAndAppSplashRules() {
        val runtime = RuleRuntime(now = { 1_000L })
        runtime.onAppChanged(1_000)
        val summary = summary(runtime)
        val enabled = ActivityRule(TopActivity("app.test", null), false, summary)
        assertEquals(2, enabled.currentRules.size)
        val blocked = ActivityRule(TopActivity("app.test", null), true, summary)
        assertTrue(blocked.currentRules.isEmpty())
        assertTrue(blocked.skipMatch)
    }

    @Test
    fun tenSecondWindowExpiresAtBoundaryAndActivityChangesCannotExtendIt() {
        var now = 1_000L
        val runtime = RuleRuntime(now = { now })
        runtime.onAppChanged(now)
        val rule = summary(runtime).appIdToRules.getValue("app.test").single()
        rule.resetState(now)
        now = 10_999
        rule.onActivityTransition(now, previouslyMatched = true)
        assertEquals(RuleStatus.Ready, rule.status)
        now = 11_000
        assertEquals(RuleStatus.MatchTimeout, rule.status)
        runtime.onAppChanged(now)
        rule.resetState(now)
        assertEquals(RuleStatus.Ready, rule.status)
    }

    @Test
    fun shorterSubscriptionTimeoutRemainsEffective() {
        var now = 1_000L
        val runtime = RuleRuntime(now = { now })
        runtime.onAppChanged(now)
        val rule = summary(runtime, "matchTime: 500,").appIdToRules.getValue("app.test").single()
        rule.resetState(now)
        now += 501
        assertTrue(runtime.splashWindowOpen)
        assertEquals(RuleStatus.MatchTimeout, rule.status)
    }

    @Test
    fun delayedActionCannotBecomeReadyAfterSplashWindowCloses() {
        var now = 10_900L
        val runtime = RuleRuntime(now = { now })
        runtime.onAppChanged(1_000)
        val rule = summary(runtime, "actionDelay: 500,").appIdToRules.getValue("app.test").single()
        rule.resetState(now)
        assertTrue(rule.checkDelay())
        now += 500
        assertFalse(runtime.splashWindowOpen)
        assertEquals(RuleStatus.MatchTimeout, rule.status)
    }

    @Test
    fun miniProgramEntryOpensOnlyItsOwnRulesAndInternalActivitiesDoNotExtendIt() {
        var now = 1_000L
        var miniProgramSkip = true
        val runtime = RuleRuntime(now = { now }, environment = {
            RuleMatchEnvironment(enableWechatMiniProgramSkip = miniProgramSkip)
        })
        runtime.onAppChanged(now)
        val subscription = RawSubscription.parse("""{
          id:2,name:'Mini program fixture',version:1,
          globalGroups:[{key:1,name:'开屏广告-全局',matchAnyApp:true,rules:[{matches:'*',actionCd:0}]}],
          apps:[{id:'com.tencent.mm',groups:[
            {key:10,name:'开屏广告-微信小程序',activityIds:['.plugin.appbrand.ui.AppBrandUI','.plugin.appbrand.launching.AppBrandLaunchProxyUI'],
             matchTime:5000,rules:[{matches:'[text="跳过"]',actionDelay:800,actionCd:0}]},
            {key:11,name:'开屏广告-普通',rules:[{matches:'*',actionCd:0}]}
          ]}]
        }""")
        val summary = RuleSummaryBuilder.build(runtime,
            listOf(UsedSubsEntry(SubsItem(2, enable = true, order = 0), subscription)),
            mapOf("com.tencent.mm" to AppInfo("com.tencent.mm", "WeChat", 3200, "8.0.79", false, 0, false, 0)),
            emptyList(), emptyList(), emptyList())
        val launcher = TopActivity("com.tencent.mm", "com.tencent.mm.ui.LauncherUI")
        val proxy = TopActivity("com.tencent.mm", "com.tencent.mm.plugin.appbrand.launching.AppBrandLaunchProxyUI")
        val mini = TopActivity("com.tencent.mm", "com.tencent.mm.plugin.appbrand.ui.AppBrandUI00")
        val rule = summary.appIdToRules.getValue("com.tencent.mm").first()
        now = 20_000
        runtime.onActivityChanged(launcher, proxy, now)
        rule.resetState(now)
        runtime.onActivityChanged(proxy, mini, now + 100)
        assertFalse(runtime.splashWindowOpen)
        assertEquals(RuleStatus.Ready, rule.status)
        assertEquals(RuleStatus.MatchTimeout, summary.globalRules.single().status)
        assertEquals(RuleStatus.MatchTimeout, summary.appIdToRules.getValue("com.tencent.mm")[1].status)
        assertTrue(ActivityRule(mini, true, summary).currentRules.isEmpty())
        now = 25_001
        assertEquals(RuleStatus.MatchTimeout, rule.status) // The subscription's shorter limit survives.
        rule.onActivityTransition(now, previouslyMatched = true)
        assertEquals(RuleStatus.Ready, rule.status)
        now = 29_950
        assertTrue(rule.checkDelay())
        assertEquals(RuleStatus.ActionDelay, rule.status)
        runtime.onActivityChanged(mini, mini.copy(activityId = "com.tencent.mm.plugin.appbrand.ui.AppBrandUI01"), now)
        now = 30_050
        assertEquals(RuleStatus.MatchTimeout, rule.status)
        runtime.onActivityChanged(mini, launcher, now)
        now = 31_000
        runtime.onActivityChanged(launcher, mini, now)
        rule.resetState(now)
        assertEquals(RuleStatus.Ready, rule.status)
        runtime.onActivityChanged(mini, launcher, now + 1)
        assertEquals(RuleStatus.MatchTimeout, rule.status)
        runtime.onActivityChanged(launcher, mini, now + 2)
        runtime.onAppChanged(now + 3)
        assertEquals(RuleStatus.MatchTimeout, rule.status)
        runtime.onActivityChanged(launcher, launcher.copy(activityId = "com.tencent.mm.ui.chatting.ChattingUI"), now)
        assertEquals(RuleStatus.MatchTimeout, rule.status)
        runtime.onActivityChanged(launcher, mini.copy(appId = "other.app"), now)
        assertEquals(RuleStatus.MatchTimeout, rule.status)
        runtime.onActivityChanged(launcher, mini.copy(activityId = "com.tencent.mm.plugin.appbrand.ui.AppBrandUIFake"), now)
        assertEquals(RuleStatus.MatchTimeout, rule.status)

        now = 40_000
        runtime.onAppChanged(now)
        runtime.onActivityChanged(launcher, mini, now)
        (summary.appIdToRules.getValue("com.tencent.mm") + summary.globalRules).forEach { it.resetState(now) }
        assertTrue(rule.checkDelay())
        val active = ActivityRule(mini, false, summary)
        miniProgramSkip = false
        assertTrue(active.skipConsumeEvent) // Also blocks ordinary/global fallback during app launch.
        assertTrue(active.currentRules.all { it.status == RuleStatus.MatchTimeout })
        now += 100
        assertEquals(RuleStatus.MatchTimeout, rule.status) // A queued action cannot pass the toggle.
        miniProgramSkip = true
        assertEquals(RuleStatus.Ready, rule.status)
        miniProgramSkip = false
        runtime.onActivityChanged(mini, launcher, now)
        assertEquals(RuleStatus.Ready, summary.globalRules.single().status)
        assertEquals(RuleStatus.Ready, summary.appIdToRules.getValue("com.tencent.mm")[1].status)
        runtime.onActivityChanged(launcher, mini, now)
        now = 50_100
        miniProgramSkip = true
        assertEquals(RuleStatus.MatchTimeout, rule.status) // Enabling does not open a new window.
    }
    @Test
    fun miniProgramUsesShortDelayAndBoundedRetryWithoutChangingOtherRules() {
        var now = 20_000L
        val runtime = RuleRuntime(now = { now })
        runtime.onAppChanged(1_000)
        val launcher = TopActivity("com.tencent.mm", "com.tencent.mm.ui.LauncherUI")
        val mini = TopActivity("com.tencent.mm", "com.tencent.mm.plugin.appbrand.ui.AppBrandUI00")
        runtime.onActivityChanged(launcher, mini, now)
        val subscription = RawSubscription.parse("""{id:3,name:'Timing',version:1,apps:[
          {id:'com.tencent.mm',groups:[
            {key:10,name:'开屏广告-微信小程序',rules:[{matches:'[text="跳过"]',actionDelay:800,actionMaximum:2}]},
            {key:11,name:'开屏广告-微信小程序-短延迟',rules:[{matches:'*',actionDelay:50,actionCd:100}]},
            {key:12,name:'开屏广告-普通',rules:[{matches:'*',actionDelay:800}]}
          ]},
          {id:'app.test',groups:[{key:10,name:'开屏广告-微信小程序',rules:[{matches:'*',actionDelay:800}]}]}
        ]}""")
        val summary = RuleSummaryBuilder.build(runtime,
            listOf(UsedSubsEntry(SubsItem(3, enable = true, order = 0), subscription)),
            listOf("com.tencent.mm", "app.test").associateWith {
                AppInfo(it, it, 1, "1", false, 0, false, 0)
            }, emptyList(), emptyList(), emptyList())
        val (rule, short, ordinary) = summary.appIdToRules.getValue("com.tencent.mm")
        val otherApp = summary.appIdToRules.getValue("app.test").single()
        assertEquals(100L, rule.actionDelay)
        assertEquals(50L, short.actionDelay)
        assertEquals(800L, ordinary.actionDelay)
        assertEquals(800L, otherApp.actionDelay)
        rule.resetState(now)
        assertTrue(rule.checkDelay())
        now += 99
        assertEquals(RuleStatus.ActionDelay, rule.status)
        now++
        assertEquals(RuleStatus.Ready, rule.status)
        rule.trigger()
        now += 299
        assertEquals(RuleStatus.Cooldown, rule.status)
        now++
        assertEquals(RuleStatus.Ready, rule.status)
        assertTrue(rule.checkDelay())
        now += 100
        assertEquals(RuleStatus.Ready, rule.status)
        rule.trigger()
        assertEquals(RuleStatus.ActionLimitReached, rule.status)
        short.resetState(now)
        short.trigger()
        now += 99
        assertEquals(RuleStatus.Cooldown, short.status)
        now++
        assertEquals(RuleStatus.Ready, short.status)
        runtime.onAppChanged(now)
        for (normal in listOf(ordinary, otherApp)) {
            normal.resetState(now)
            normal.trigger()
        }
        now += 999
        assertEquals(RuleStatus.Cooldown, ordinary.status)
        assertEquals(RuleStatus.Cooldown, otherApp.status)
        now++
        assertEquals(RuleStatus.Ready, ordinary.status)
        assertEquals(RuleStatus.Ready, otherApp.status)
    }
}
