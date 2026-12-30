package dev.qingtiao.test

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import li.gkd.app.MainActivity
import li.gkd.app.ui.MainViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import li.gkd.app.a11y.A11yRuntime
import li.gkd.app.resources.*
import li.gkd.app.service.A11yService
import li.gkd.app.settings.AutomatorMode
import li.gkd.app.settings.SettingsRepository
import li.gkd.app.subscription.RawSubscription
import li.gkd.app.subscription.SubscriptionRepository
import li.gkd.db.Db
import li.gkd.db.SubsItem

/** Run only against the isolated debuggable installation and the companion fixture APK. */
class SplashHarness : Instrumentation() {
    private var startupOnly = false

    override fun onCreate(arguments: Bundle?) {
        startupOnly = arguments?.getString("scenario") == "startup"
        super.onCreate(arguments)
        start()
    }

    override fun onStart() = runBlocking {
        if (startupOnly) {
            verifyStartupLifecycle()
            return@runBlocking
        }
        val previous = SettingsRepository.settings.value
        val blocked = SettingsRepository.blockMatchAppList.value
        val enabled = mutableMapOf<Long, Boolean>()
        val report = StringBuilder()
        var resultCode = Activity.RESULT_OK
        try {
            check(targetContext.packageName.endsWith(".debug"))
            withTimeout(30_000) { while (!A11yService.isRunning.value) delay(100) }
            SubscriptionRepository.awaitSnapshot()
            Db.subsItemDao.queryAll().forEach { enabled[it.id] = it.enable; Db.subsItemDao.updateEnable(it.id, false) }
            SettingsRepository.updateSettings { it.copy(enableAutomator = false, automatorMode = AutomatorMode.A11y.value, enableMatch = true) }
            SettingsRepository.updateBlockMatchAppList { it - "dev.qingtiao.fixture" }

            suspend fun rules(actionDelay: Long = 0) {
                SubscriptionRepository.saveWithItem(RawSubscription.parse("""{
                  id:770001,name:'Controlled fixture',version:1,
                  apps:[{id:'dev.qingtiao.fixture',groups:[
                    {key:1,name:'开屏广告-测试',rules:[{matches:'[text="SKIP_SPLASH"]',action:'click',actionDelay:$actionDelay,actionCd:0,actionMaximum:1}]},
                    {key:2,name:'局部广告-不可执行',rules:[{matches:'[text="SKIP_BROWSE"]',action:'click'}]}
                  ]}]
                }"""), SubsItem(770001, enable = true, order = 0))
                delay(600)
            }
            fun launch(showAfter: Long = 0, label: String = "SKIP_SPLASH", switchAfter: Long = -1) {
                targetContext.startActivity(Intent().setClassName("dev.qingtiao.fixture", "dev.qingtiao.fixture.SplashActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    .putExtra("showAfter", showAfter).putExtra("label", label).putExtra("switchAfter", switchAfter))
            }
            suspend fun home() {
                targetContext.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                delay(600)
            }
            suspend fun unchanged(wait: Long) {
                val count = SettingsRepository.actionCount.value
                delay(wait)
                check(SettingsRepository.actionCount.value == count) { "Unexpected click" }
            }
            fun passed(name: String) { report.appendLine("PASS $name"); sendStatus(0, Bundle().apply { putString("stream", "PASS $name\n") }) }

            rules(); home()
            val count = SettingsRepository.actionCount.value
            launch()
            withTimeout(8_000) { while (SettingsRepository.actionCount.value == count) delay(100) }
            check(A11yRuntime.getRoot()?.findAccessibilityNodeInfosByText("CONTENT_READY")?.isNotEmpty() == true)
            passed("real accessibility click")

            home(); launch(label = "SKIP_BROWSE"); unchanged(1800); passed("ordinary browsing untouched")
            SettingsRepository.updateSettings { it.copy(enableMatch = false) }
            home(); launch(); unchanged(1800); passed("pause")
            SettingsRepository.updateSettings { it.copy(enableMatch = true) }
            SettingsRepository.updateBlockMatchAppList { it + "dev.qingtiao.fixture" }
            home(); launch(); unchanged(1800); passed("app whitelist")
            SettingsRepository.updateBlockMatchAppList { it - "dev.qingtiao.fixture" }
            home(); launch(showAfter = 10_800); unchanged(13_000); passed("ten second boundary")
            home(); launch(showAfter = 20_000, switchAfter = 8000); unchanged(13_000); passed("activity switch does not extend window")
            rules(1500); home(); launch(showAfter = 9500); unchanged(12_000); passed("delayed action expires")
            rules(2500); home(); launch(); delay(600); home(); unchanged(3000); passed("app switch cancels delayed action")
        } catch (error: Throwable) {
            resultCode = Activity.RESULT_CANCELED
            report.appendLine("FAIL " + error.stackTraceToString())
        } finally {
            SubscriptionRepository.delete(770001)
            enabled.forEach { (id, value) -> Db.subsItemDao.updateEnable(id, value) }
            SettingsRepository.updateBlockMatchAppList { blocked }
            SettingsRepository.updateSettings { it.copy(enableAutomator = previous.enableAutomator, automatorMode = previous.automatorMode, enableMatch = previous.enableMatch) }
            SettingsRepository.awaitPersistence()
        }
        finish(resultCode, Bundle().apply { putString("stream", report.toString()) })
    }

    /** Recreating retains the root; replacing a finishing task clears it before registering another. */
    private suspend fun verifyStartupLifecycle() {
        val previous = SettingsRepository.settings.value
        var resultCode = Activity.RESULT_OK
        val report = StringBuilder()
        try {
            check(targetContext.packageName.endsWith(".debug"))
            SettingsRepository.updateSettings { it.copy(enableAutomator = false, automatorMode = AutomatorMode.A11y.value) }
            val intent = Intent(targetContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            var activity = startActivitySync(intent) as MainActivity
            waitForIdleSync()
            lateinit var retained: MainViewModel
            runOnMainSync { retained = activity.mainVm; check(MainViewModel.requireCurrent() === retained) }
            val monitor = addMonitor(MainActivity::class.java.name, null, false)
            runOnMainSync { activity.recreate() }
            activity = checkNotNull(waitForMonitorWithTimeout(monitor, 10_000)) as MainActivity
            removeMonitor(monitor)
            waitForIdleSync()
            runOnMainSync { check(activity.mainVm === retained); check(MainViewModel.requireCurrent() === retained) }
            report.appendLine("PASS configuration recreation retains root")
            repeat(3) {
                lateinit var oldJob: Job
                runOnMainSync { oldJob = activity.mainVm.scope.coroutineContext[Job]!! }
                activity = startActivitySync(intent) as MainActivity
                waitForIdleSync()
                runOnMainSync {
                    check(oldJob.isCancelled)
                    check(activity.mainVm !== retained)
                    check(MainViewModel.requireCurrent() === activity.mainVm)
                    retained = activity.mainVm
                }
            }
            report.appendLine("PASS three task replacements cancel previous root")
            runOnMainSync { activity.finish() }
            waitForIdleSync()
        } catch (error: Throwable) {
            resultCode = Activity.RESULT_CANCELED
            report.appendLine("FAIL " + error.stackTraceToString())
        } finally {
            SettingsRepository.updateSettings { it.copy(enableAutomator = previous.enableAutomator, automatorMode = previous.automatorMode) }
            SettingsRepository.awaitPersistence()
        }
        finish(resultCode, Bundle().apply { putString("stream", report.toString()) })
    }
}
