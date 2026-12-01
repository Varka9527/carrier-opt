# 类原生运营商信息优化（carrier-opt）

给类原生系统（PixelOS / PixelExperience 等）用的**无界面** LSPosed 模块：把运营商名换成中文、LTE 显示成 4G、
锁屏双卡之间用细竖线、去掉网络感叹号、搜网加速，并把「图标管理」直接交给系统自带的「系统界面调节工具」。

没有桌面图标，也没有模块自己的设置页——所有开关都嵌在 **设置 → 显示** 页最底部，改完点一次「重启系统界面」统一生效。

当前版本：**3.0**（versionCode 27）· 实测环境 PixelOS 14（Redmi K30 Pro Zoom / lmi）· 支持 Android 12+（API 31+）

---

## 已实现

| 面板项 | 说明 | 实现 |
|---|---|---|
| 显示 4G | LTE 显示成 4G，载波聚合显示 4G+ | `NetworkLabelHook` hook `TelephonyManager#getNetworkTypeName`，状态栏 / 锁屏 / 快捷设置同步 |
| 运营商中文化 | 换成中国移动、联通、电信、广电；虚拟运营商单独成表（小米移动 / 蜗牛移动 / 阿里通信 / 京东通信 / 天音移动 / 分享通信） | `CarrierNameHook` hook `SubscriptionInfo#getCarrierName`、`ServiceState#getOperatorAlphaLong` 等；优先用 `gsm.operator.alpha` 按卡槽取网络名，避免 SIM 卡自带的香港 `Club` 之类覆盖真实接入网 |
| 锁屏双卡简化 | 锁屏上两个运营商名之间用细竖线 | `CarrierTextHook`，`ReplacementSpan` 画 1dp 竖线（高度 60% 字高），深浅色主题跟随 |
| 修改分隔符 | 分隔符改用字符 `\|` | 同上，切换成纯文本竖线 |
| 数据网络图标优化 | 信号图标不再显示感叹号；公共 WiFi 登录页也不再自动提示 | `NetworkIconHook` 抹掉 `SignalDrawable` 的 cut 状态位 + 系统侧 `captive_portal_mode` 置 0、检测端点换国内 |
| 搜网加速 | 手动搜网边扫边出结果 | `ScanHook` |
| 重启系统界面 | 应用上面的开关（发 `com.aosp.carrier.RESTART` 广播，只重启 SystemUI，不重启整机） | `Inject` |
| 图标管理 | 前往「系统界面调节工具」隐藏状态栏图标 | 点击后 `startActivity(com.android.systemui/.DemoMode)`，进系统原生 Tuner，点第一项「状态栏」即开关列表 |

分隔符兼容：`" — "` / `" – "` / `" | "` 会被分段翻译，虚拟运营商单卡带后缀的串会截断前半段，
所以联通 MVNO 卡不会再出现「中国联通 — Club」这种半中半英的名字。

## 安装

1. 安装 `carrier-opt-3.0.apk`（不打包 Magisk 刷入包，纯 APK）
2. LSPosed 里启用模块，作用域勾 **两个**：
   - `com.android.systemui`
   - `com.android.settings`
3. 重启一次系统界面（或在设置 → 显示 页底部点「重启系统界面」）
4. 进 **设置 → 显示**，滑到最底部就是模块面板

> 换过包名的老版本（`com.pe.l10n`）先卸掉重启，再装这个，否则 LSPosed 里会有两份作用域。

## 验证是否生效

面板是注入进设置页的，如果完全看不到面板，先确认 LSPosed 里模块已勾选并重启过。

```bash
adb shell am broadcast -a com.aosp.carrier.PING -p com.android.systemui
adb logcat | grep -E "CARRIER-OPT"
```

日志里 `hook systemui` / `hook settings` 后面会跟着各 hook 的状态：`4g,name,sep,icon,hide` 是正常，
带 `!` 表示那个 hook 抛异常（只记日志，不拖垮进程）。

## 已知限制

- 只在 PixelOS 14 上完整验证过，换别的类原生 ROM 要看注入点是否同名：面板挂在 `com.android.settings.DisplaySettings`，不是 PixelExperience 13 那个 `custom.statusbar.StatusBarSettings`。
- 「图标管理」落的是原生「系统界面调节工具」首页，不是直接落状态栏开关页——TunerActivity 不认 `:settings:show_fragment` 参数，硬往它的 fragment 容器里插子页会让 tuner 进程黑屏，这条已放弃，所以保留了首页这一层（点「状态栏」进去即可）。
- 原生 Tuner 的图标开关写的是它自己的 tuner 配置，模块侧另有一套 `pe_l10n_hide_icons`（`IconHideHook`），两套并存不冲突，但同一个图标不要两边都设。
- 运营商汉化会替换 `ServiceState` 读到的英文名，个别按英文名判断的三方 App 可能受影响（可单独关掉）。

## 免责声明

本模块通过 LSPosed 修改 `com.android.systemui` 与 `com.android.settings` 的运行时行为，属于非官方改动。
使用前请确认自己能接受「系统界面可能 ANR / 需要手动恢复」的代价：

- 出问题先看 `adb logcat` 里的 `CARRIER-OPT`，多数是某个 hook 抛异常，关掉对应开关即可。
- **不要用 `am crash com.android.systemui` 之类的方式强杀**，会触发 LSPosed 安全模式（模块自动停用，需要进管理器手动恢复）。
- SystemUI 卡死时用 `adb shell am force-stop com.android.systemui`，等 8–10 秒会自己拉起来。
- 作者不对刷机、变砖、数据丢失负责；请自行备份，风险自担。

## 代码结构

```
app/src/main/java/com/aosp/carrier/
├── MainHook.java              # 入口，按包名分发 SystemUI / Settings
├── Prefs.java                 # 配置读取（Settings.System 优先，XSharedPreferences 兜底）
├── Sys.java                   # Settings.System 跨进程配置通道（前缀 pe_l10n_）
├── Inject.java                # RESTART / PING / PONG / REFRESH 广播
├── CarrierNames.java          # 运营商名 + 虚拟运营商映射表
└── hooks/
    ├── NetworkLabelHook.java  # LTE → 4G / 4G+
    ├── CarrierNameHook.java   # 运营商名汉化、卡槽取值、分段翻译
    ├── CarrierTextHook.java   # 锁屏双卡竖线 / 字符分隔符
    ├── NetworkIconHook.java   # 去感叹号、captive portal
    ├── ScanHook.java          # 搜网加速
    ├── IconHideHook.java      # 隐藏状态栏图标（读 pe_l10n_hide_icons）
    └── SettingsPanelHook.java # 设置 → 显示 页底部的开关面板
```

`ui/` 下（`IconPanelFragment` / `IconPanelView` / `ToggleView`）是早期「模块自造图标管理页」的试验代码，
3.0 起不再被调用，仅作留档。

## 本地构建

```bash
export JAVA_HOME=/path/to/jdk17          # AGP 7.4.2 需要 JDK 17
export ANDROID_HOME=/path/to/android-sdk # 需要 platform 33 + build-tools
./gradlew :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk（release 走 debug 签名）
```

## 版本记录

| 版本 | 内容 |
|---|---|
| 3.0 | 版本号归整，面板文案定稿 |
| 2.22 | 图标管理改文案：前往「系统界面调节工具」隐藏状态栏图标 |
| 2.21 | 删除模块自造图标页入口，点击直达系统原生 Tuner 首页 |
| 2.1 – 2.20 | 注入点改到 `DisplaySettings`；运营商汉化按卡槽取 `gsm.operator.alpha`；锁屏双卡竖线；虚拟运营商表 |
| 2.0 | 无界面化：删桌面图标与模块设置页，开关嵌进设置页 |
| 1.0 | 首个版本，带模块设置页与快捷设置磁贴 |
