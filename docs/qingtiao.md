# 轻跳 0.2.1

Android 13+ 个人开屏助手，包名 `dev.qingtiao.app`。首页显示无障碍实际状态、暂停开关、订阅准备状态、累计动作与最近记录；应用页按包名加入白名单；设置页确认来源、更新订阅、跟随系统主题和查看后台指引。无需账号、Root、Shizuku 或悬浮窗。

微信小程序专用开屏规则的动作等待上限为 100ms、冷却上限为 300ms，保留更短的订阅值。早点击可能被微信忽略，因此冷却后重新查询仍存在的广告与跳过控件；沿用无障碍事件与原有 300ms 查询节奏，不增加后台轮询，10 秒窗口、应用白名单、次数和版本限制仍有效。其他规则使用订阅原值。

设置页「微信小程序广告跳过」默认开启，单独持久化。关闭后，识别为微信小程序的页面内专用、普通与全局规则均不执行，已排队的延迟动作也必须重查该开关；其他应用及普通微信页面不受影响。重新开启不会延长原有 10 秒窗口。

## 构建

使用 PowerShell 7、JDK 21、Android SDK Platform 37 与 Build Tools 37.0.0。先 `git submodule update --init --recursive`，确认 coui17 为 `095be5de`；GKD 基础为 `fe6736fb`。

若使用工程内 SDK：

```powershell
$env:JAVA_HOME = 'D:\Java\jdk-21' # 换成自己的 JDK 21
$sdk = Join-Path (Get-Location).Path '.local/android-sdk'
# Android CLI 23 的安装名称使用斜杠：
& "$sdk/cmdline-tools/latest/bin/android.exe" "--sdk=$sdk" sdk install 'platforms/android-37.0' 'build-tools/37.0.0'
"sdk.dir=$sdk" | Set-Content local.properties
"sdk.dir=$sdk" | Set-Content third_party/coui17/local.properties
./scripts/build-qingtiao.ps1
```

脚本从固定子模块源码本地发布 COUI 1.2.0 的 Android、Desktop 和 KMP 元数据，然后生成经过 R8 与资源压缩的 arm64 Release APK，输出 `.local/releases/`。不使用 GitHub Packages 令牌，不上传构建产物。首次构建会生成独立签名，保存在忽略目录 `.local/keystore/`。请备份该目录；丢失签名后无法直接覆盖安装旧版本。源码不含签名秘密。

`./scripts/build-qingtiao.ps1 -Abi x86_64 -TestApks` 另生成模拟器 Release、Debug、测试 APK 和独立开屏夹具 APK。夹具不属于产品安装包。

`scripts/coui-host.init.gradle.kts` 让固定 coui17 源码按主工程版本目录中的 Compose 版本编译，以避免 Desktop 的 Skia ABI 冲突；子模块固定提交保持不变；0.2.0 仅在本地为浮岛组件增加可选材质透明度参数，源码归档包含该补丁。

## 策略与存储

共享 `RuleGroupSummaryBuilder` 仅纳入组名以「开屏广告」开头的应用和全局组。下载及每次更新都会通过同一摘要链路；JSON5 原始格式保持兼容。执行层在应用进入后 10 秒整关闭窗口。普通 Activity 切换不重开窗口；微信从普通页面进入 AppBrand 小程序时，仅给「开屏广告-微信小程序」专用应用规则独立开启 10 秒窗口。小程序内部 Activity 切换不延长，退出或切走微信立即失效，全局与普通微信规则不会因此重新开启。原有更短的超时、冷却、版本条件和次数上限继续生效。查询前和实际点击前重新检查有效性；暂停、白名单与切换应用会阻止后续动作。

订阅首次确认后联网下载，默认地址 `https://gkd667.vv.ax/gkd.json5`，项目页为 <https://github.com/Lin-arm/GKD_subscription>。更换来源会先下载并解析，再在同一文件恢复/数据库事务机制下保存并独占启用远程源。失败保留上次有效规则及 URL；每天检查更新，也可手动重试。APK 不携带社区规则。

主界面复用固定 coui17 的 `BottomFloatingAccessoryNavigationBar` / `BottomFloatingNavigationBarItem`，使用圆胶囊轮廓与 0.55 材质填色透明度，包含文字与图标、跟手形变、松手回弹和玻璃高光。导航作为独立浮层绘制，页面延伸至手势区，不铺整条底色；切换标签只保存页面内容，导航自身不会因切页重建。

应用页使用 COUI `AppBarBlurOverlay` 与 `InputField`，复用 demo 的 180ms 折叠节奏与减速曲线：标题直接复用首页/设置页的 `Heading`，字号、字重和顶部留白一致；离开列表顶部后按实测标题高度整体收起，列表中途反向滑动保持折叠和模糊，只有回到顶部才展开。列表保留展开态内容留白，并随标题位移延展底部，避免折叠高度反过来影响回顶判断。胶囊复用 demo 的 40dp 高度、材质边缘、滚动阴影及编辑高光，搜索继续经过原 ViewModel；提交搜索只收起键盘，保留筛选文字。顶栏采样滚动列表，底部导航采样页面，主卡与弹层采样独立静态背景，均排除自身。其他按钮、开关、设置行、输入框及窗口弹层使用现有 COUI 组件。无无限动画或界面定时刷新；长应用列表保持静态材质，界面状态按生命周期收集。

视觉参照为 coui17 在线示例 <https://costben.github.io/coui17/example/> 和 ColorOS 17 官方介绍 <https://www.coloros.com/version/coloros17/> 中的流体动效、柔性反馈与通透材质。coui17 是社区实现，不是 OPPO 官方 SDK，也不保证与系统第一方应用的每一帧、触觉反馈或像素完全一致。

原应用更新、通用自动化/特权启动、快照、HTTP 调试、外部 scheme/文件入口及相应 Android Service/Tile 注册已关闭或移除。Shizuku 外部启动器与专属 AIDL 协议已从轻跳移除；继承的状态读取仍需要 PrivilegeHandshakeProvider 初始化，但不会启用或启动特权服务。

设置页的「隐藏最近任务卡片」复用既有 `excludeFromRecents` 设置与 Android `AppTask.setExcludeFromRecents`，默认关闭。开启前先在系统最近任务中锁定轻跳，再回应用确认「已锁定，确认隐藏」；普通应用没有本项目已验证的 ColorOS 后台锁定读取接口，因此这是用户手动确认，不宣称自动检测。取消不改变设置；关闭开关恢复卡片。隐藏后仍可从桌面图标打开，想重新加锁时应先恢复卡片。

该功能只控制最近任务卡片，不隐藏系统进程/运行记录、不自动开启或关闭无障碍服务，也不保证进程永不被系统回收。后台工作依赖已授权且运行中的无障碍服务及系统后台策略；不以隐藏卡片作为保活机制。

## 验证

```powershell
./gradlew.bat :gkd-app:jvmTest --max-workers=2
adb install -r -t gkd-splash-fixture/build/outputs/apk/debug/gkd-splash-fixture-debug.apk
adb install -r gkd-android/build/outputs/apk/gkd/debug/gkd-android-gkd-debug.apk
adb install -r -t gkd-android/build/outputs/apk/androidTest/gkd/debug/gkd-android-gkd-debug-androidTest.apk
# 不需要无障碍权限的启动回归：配置重建保留根 VM、连续清任务重启释放旧 VM。
adb shell am instrument -w -e scenario startup dev.qingtiao.app.debug.test/dev.qingtiao.test.SplashHarness
# 仅隔离模拟器：先在系统设置启用轻跳 Debug 无障碍，再运行：
adb shell am instrument -w dev.qingtiao.app.debug.test/dev.qingtiao.test.SplashHarness
```

夹具验证真实无障碍点击、正常浏览、暂停、白名单、10 秒边界、Activity 切换、超时延迟及切换应用。测试仅写隔离 Debug 数据，并恢复其变更的匹配/模式/白名单/订阅开关。普通 UI 检查前保持匹配暂停；只有功能测试期间启用。

2026-10-25 已在一加 13T（Android 17 / API 37、ColorOS 17.0.0.10417）完成启动修复验证：恢复状态读取需要的初始化 Provider，并在清任务重建时先释放已结束宿主的 Compose 和 ViewModelStore，避免新旧根实例交叠。配置重建继续使用原 ViewModelStore，不替换全局根实例。

实际完成项、版本、截图、构建校验值和未验证限制见 `.local/releases/validation.md`。启动验证不能证明酷安、哔哩哔哩或高德真实跳过成功。高德无广告应记录“本轮未出现”，不能计为成功或失败。

0.2.0 的规则来源、后台指引、隐藏确认、关于四类二级弹层统一为 demo 的 WindowDialog + DialogButtonBar；主操作使用 recommended 按钮，长文案自动纵向排列，关于仅保留一个关闭操作。微信小程序支持继续依赖订阅中的可识别选择器；不做 OCR、固定坐标盲点或任意应用内广告匹配。小程序之间不经过普通微信页面的直接切换暂不重新开窗，避免内部页面切换扩大匹配范围。
