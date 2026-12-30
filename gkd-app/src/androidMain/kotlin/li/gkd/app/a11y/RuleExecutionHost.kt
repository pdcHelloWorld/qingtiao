package li.gkd.app.a11y

import li.gkd.app.app.AppInfoRepository
import li.gkd.app.rule.RuleDelayScheduler
import li.gkd.app.rule.RuleMatchEnvironment
import li.gkd.app.rule.RuleRuntime
import li.gkd.app.settings.SettingsRepository

object RuleExecutionHost {
    val delays = RuleDelayScheduler()
    val runtime = RuleRuntime(
        environment = {
            RuleMatchEnvironment(
                launcherAppId,
                AppInfoRepository.snapshot?.systemApps.orEmpty(),
                enableWechatMiniProgramSkip = SettingsRepository.settings.value.enableWechatMiniProgramSkip,
            )
        },
        cancelPending = delays::cancel,
    )
}
