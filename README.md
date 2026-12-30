# 轻跳 / Qingtiao

基于 GKD 与 coui17 的 Android 13+ 个人开屏广告助手，包名 `dev.qingtiao.app`。面向一加 13T，首轮目标应用为酷安、哔哩哔哩与高德地图。

- 只采用名称以「开屏广告」开头的规则；每次进入应用最多匹配 10 秒。
- 暂停、逐应用白名单、订阅更新与最近记录，三个页面完成常用操作。
- 浮岛导航、状态卡与弹层采用 coui17 凝光材质；列表保持静态背景。
- 普通无障碍运行，无需账号、Root、Shizuku 或悬浮窗权限。
- 首次确认后下载社区订阅；下载或更新失败保留上次有效规则，APK 不内置社区规则。

## 构建与安装

使用 PowerShell 7、JDK 21 和 Android SDK 37，初始化固定子模块后执行：

```powershell
./scripts/build-qingtiao.ps1
```

arm64 签名 Release 输出至 `.local/releases/`，私钥仅保存在本地忽略目录 `.local/keystore/`。完整环境、测试命令与行为约束见 [开发与验证说明](docs/qingtiao.md)。本地交付验证记录为 `.local/releases/validation.md`。
使用 `./scripts/package-qingtiao-source.ps1` 可生成包含固定 coui17 源码、但不含签名与构建产物的完整源码 ZIP。

已在一加 13T（Android 17 / API 37）修复并验证启动、页面切换与主界面重建；三个目标 App 的跳过成功率和性能仍须另行真机验证。Desktop 截图仅证明共享界面渲染；测试夹具不计为目标 App 实测。

## 来源与许可

GKD 固定提交 `fe6736fb083ba90d7bace124e30b61ff6e5701f2`，coui17 固定提交 `095be5decb9bbfde24e087ea3a9002b1307a93a2`。保留上游署名及许可证，见 [NOTICE](NOTICE-QINGTIAO.md)、[GPL-3.0](LICENSE) 与 [coui17](third_party/coui17/LICENSE)。凝光组件来自社区，本应用与 OPPO / 一加无官方关联。
