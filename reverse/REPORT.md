# Timelog 逆向分析记录（供 LifeLog 设计参考）

本报告记录 LifeLog 开发前对 Timelog 的静态研究。它是为了理解功能、交互和数据组织方式，然后用独立实现做一个更适合个人使用的 App；没有复制 Timelog 的 Dart 代码、UI 资源或私有素材。

## 1. 研究对象与来源

| 项目 | 值 |
| --- | --- |
| 应用 | Timelog – Goal & Time Tracker |
| 包名 | `dev.giall.timelog` |
| 研究版本 | 3.3.0（versionCode 286） |
| minSdk / targetSdk | 24 / 36 |
| APK 大小 | 10,429,913 bytes（base）+ arm64 native split 12,583,791 bytes |
| base SHA-256 | `3dadf7c2fc61755c1a33187b776171542a2b8da3203e016788b9369cf4c0fc70` |
| arm64 split SHA-256 | `aeedfe1f5149d4d74d0f0fae6132dc92cebd96430ef464adcc290873fe3b2b2c` |
| 来源 | Cafe Bazaar 的公开应用页及其下载接口（版本 3.3.0）；Google Play 商店页用于功能描述与营销截图 |
| 分析工具 | REA 7.2.0；REA 的 JADX headless 引擎 0.8.0（JAR SHA-256 `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372`） |

参考页面：

- [Google Play – Timelog](https://play.google.com/store/apps/details?id=dev.giall.timelog&hl=en&gl=us)
- [Cafe Bazaar – Timelog](https://cafebazaar.ir/app/dev.giall.timelog?l=en)

本地证据文件：

- `reverse/timelog-package-evidence.json`：REA 对 base APK 的 manifest / 组件 / 权限证据。
- `reverse/timelog-signature.json`：REA 的 APK 签名结构读取结果（v2、v3 存在；证书 SHA-256 `d52c7417b60d54dc2f5ce599fc791408aaff0eae2555cb67f48e31b8c7557a48`）。证书主体显示为 Google Inc. / Android；REA 同时标记“未验证签名真实性”，因此这里只把它当作结构观察，不把它当作官方来源证明。
- `reverse/flutter-build.json`：REA 对 native split 的 Flutter 构建识别结果。
- `reverse/apk/`、`reverse/lib/`、`reverse/screenshots/`、`reverse/play-screenshots/`：研究用的 Timelog 二进制、从 APK 提取的 `libapp.so` 与截屏素材；它们是分析输入，不会提交 / 分发。

## 2. REA 做了什么

实际执行的核心命令：

```bash
REA_JADX_MCP_JAR=$HOME/.local/share/rea/android/jadx-headless-mcp-0.8.0-all.jar \
  rea inspect-android-package reverse/apk/timelog-bazaar.apk --detail summary \
      --evidence_output reverse/timelog-package-evidence.json

rea inspect-apk-signature reverse/apk/timelog-bazaar.apk > reverse/timelog-signature.json
rea identify-flutter-build reverse/apk/timelog-bazaar.apk
rea identify-flutter-build reverse/apk/splits/native-arm64.apk > reverse/flutter-build.json
rea search-android-classes reverse/apk/timelog-bazaar.apk MainActivity
```

关键观察：

1. **base APK 本身没有 `lib/*/libapp.so`**。REA 的 `identify-flutter-build` 对 base 返回 `flutter_detected: false`，因此一开始容易把它当成普通 Kotlin/Compose 应用。实际上 manifest 里有大量 `io.flutter` / `dev.fluttercommunity` 组件，`assets/flutter_assets` 也完整存在——这是一个 Android App Bundle 的 base，需要和 ABI split 一起使用。
2. **下载 ABI split 后**，REA 对 `native-arm64.apk` 返回 `flutter_detected: true`：`libapp.so` 15,664,008 bytes，snapshot hash `0451907c2eaa8467e848c0067bfe8ed4`，Dart `3.13.3 (stable) ... android_arm64`，引擎 build id `1164bae6165f15f0ecdcba31ceb73ad2ea73038d`。
3. **JADX 层看到的是 Flutter 宿主和插件**（约 10,048 个类、1,431 个资源），业务 UI 与大部分状态逻辑在 Dart AOT 快照里。JADX 的类清单、manifest 和签名证据仍然有价值，但不能等同于 Dart 业务代码。
4. 为了补足“Dart AOT 未被 JADX 反编译”的限制，我从 `libapp.so` 中提取了可读字符串（`strings -n 5`，约 4 万行），结合 Play 商品页、27 张功能截图和用户提供的 1 张实际界面截图来还原功能与文案。没有使用 Blutter、Frida 或运行时抓包。

## 3. 应用结构与技术栈（静态观察）

- 宿主：Flutter；Dart 3.13.3；`dev.fluttercommunity.plus`、`flutter_local_notifications`、`home_widget`、`sqflite`、`shared_preferences`、`alarm`、`url_launcher`、`google_sign_in`、`share_plus` 等插件出现在宿主 DEX/manifest 中。
- 持久化：字符串中出现 `SqfliteDatabaseFactory`、`CREATE TABLE`、`ALTER TABLE`、索引和数据库迁移描述，说明本地数据使用 SQLite；设置可能放在 SharedPreferences。
- 计费与远端能力：`com.android.vending.BILLING`、RevenueCat、Amazon IAP、Sentry、Firebase/Play Services 组件存在；应用申请了 `INTERNET`、`ACCESS_NETWORK_STATE` 等权限。换言之，Timelog 并不是纯离线应用。
- Android 组件：多个 AppWidget receiver（Activity、Timer、Total、ActivityPicker、GoalsToday）、`TimerOverlayService`（悬浮计时）、`WearActionListenerService`（Wear OS）、通知 / 闹钟 receiver 和 service。
- 首屏是 `dev.giall.timelog.MainActivity`，有 MAIN/LAUNCHER intent filter；实际页面由 Flutter engine 绘制。

## 4. 从字符串和截图中还原的功能地图

### 4.1 活动与分类

- 活动有名称、图标、颜色、排序、归档状态，并可设置任务 / 心情开关。
- 活动按分类分组；分类也有颜色、排序、归档状态。
- 用户提供的真实截图显示「编辑活动」页面上的「选择图标」底部弹层：标题、搜索框、分类筛选 chips（全部 / 工作 / 学习 / 健康与健身 / 饮食…）、5 列图标网格，选中项有描边和右下角对勾。
- 字符串还确认了批量归档 / 恢复、分类归档、图标搜索无结果、活动上限（免费版提示升级 Plus）等状态。

### 4.2 计时

- 三种模式：Stopwatch（正计时）、Countdown（倒计时）、Pomodoro（番茄钟）。
- Android 端有全屏计时页：大圆形进度环、暂停 / 继续、结束 / 勾选，以及可配置的倒计时长度；倒计时可以以“结束于现在”的方式直接补记。
- 计时通过前台服务 / 通知保持；Play 描述明确提到无需拿出手机也能暂停、继续和保存正在运行的计时器。
- `TimerOverlayService` 与字符串 `floating` / `Floating timer` 表明存在悬浮计时能力。

### 4.3 目标、连续天数与洞察

- 目标支持每日 / 每周 / 每月；字符串中还有 `goal weekdays`（按星期选择目标日）和 `goal remaining`。
- 目标类型包括 target 与 limit；“达成目标”和“不超过上限”在文案与截图里都有体现。
- 活动页 / 洞察页会展示当前连续天数、最长连续天数、完成率、目标进度等；截图里能看到 “Current streak / Longest streak / Completion rate”。
- 洞察支持日 / 周 / 月汇总；字符串和 Plus 说明里还有 “Custom date intervals”“Complete report history”“Weekly report”“Monthly report”。
- 时间线按天列出记录，记录可以有备注、任务和心情。
- 图表包括：环形分布图、按活动拆分的统计、柱状趋势、心情曲线。

### 4.4 其他 Plus / 生态功能

- 桌面小组件：计时器、目标、图表、活动快速开始。
- Wear OS：今天 / 本周 / 目标页面和手表端开始 / 停止。
- 专注环境音：雨、白噪音、森林、海洋。
- 提醒：应用内提醒与通知提醒。
- 备份 / 导入（字符串里能读到备份 JSON 的操作说明）。
- Plus 订阅 / 买断、Amazon IAP 等商业化路径。

### 4.5 推断的数据模型

以下不是官方 schema，只是从 SQL 迁移描述和 UI 文案反推的字段清单：

- `activities`：名称、图标、颜色、分类、排序、归档、goal type、goal weekdays、任务开关、心情开关等。
- `logs`：activity、开始 / 结束时间（或日期 + 时钟时间 + 时区偏移）、duration、note、task、mood。
- `timers`：当前活动、模式、暂停状态、剩余 / 已用时间、mood 等。
- `tasks`：活动下的子任务；`logs.task_id` 与任务关联。
- `categories`：名称、颜色、排序、归档。
- `settings`：主题、时间格式、提醒、备份等偏好。

LifeLog 第一版有意收敛到：活动 / 图标 / 分类、目标（每日 / 每周 / 每月，target / limit）、正计时 / 倒计时、时间线、洞察、日历、备份。后续版本已补上活动抽屉、按活动统计、年洞察图表、首页活动拖拽排序、心情、番茄钟、专注模式；任务、提醒、小组件、Wear OS、环境音、悬浮计时和订阅仍未纳入。

## 5. LifeLog 的对应实现

| Timelog 中观察到的能力 | LifeLog 第一版的做法 |
| --- | --- |
| Flutter + Dart AOT | 原生 Kotlin + Jetpack Compose；不携带 Flutter 引擎 |
| SQLite + 本地设置 | 自建 `SQLiteOpenHelper`（activities / categories / logs）+ SharedPreferences（设置与当前计时） |
| 活动图标与分类 | 56 个 Material 图标、中文搜索与 8 个分组；5 列网格、选中描边与对勾；分类可新建 |
| 正计时 / 倒计时 / 番茄钟 | 秒表、倒计时 5–180 分钟、番茄钟（4 轮专注 / 休息，含自动阶段切换）；前台服务 + 常驻通知 + 结束通知；计时页可放弃 / 暂停 / 完成 |
| 目标、上限、连续天数 | 每日 / 每周 / 每月目标，达成 / 上限两种类型；连续天数显示在活动卡片和洞察里；周起始可设为周一或周日 |
| 多日时间线 | 「今天」页 + 月历选择任意日期查看 |
| 日 / 周 / 月 / 年洞察 | 年视图提供活动时间分布、每月合计、圆环、时段四种图表，支持左右滑动、圆点或标题下拉切换；日 / 周 / 月保留环形占比、日均 / 记录数 / 活跃天数、近 7 天 / 本周每日 / 本月每周柱状图、活动分布、当前目标 |
| 报告历史 / 自定义区间 | 支持日 / 周 / 月前后翻页；没有任意日期区间和高级过滤 |
| 补记 / 编辑 | 选择活动、日期、时间，快捷 +15m…+4h，备注与心情；可编辑删除 |
| 备份 | 导出 / 导入完整 JSON；导入前二次确认 |
| 任务 / 心情 / 提醒 / 小组件 / Wear / 环境音 / 悬浮计时 | 心情、番茄钟、活动抽屉、按活动统计与专注模式已支持；任务、提醒、小组件、Wear、环境音、悬浮计时仍未实现 |
| 网络、账号、订阅、广告 / 分析 SDK | 不实现；无 INTERNET 权限，无账号，无任何付费墙 |

### 5.1 交互对应关系

- **图标选择**：按用户截图还原为「活动编辑底部弹层 → 选择图标底部弹层」，标题「选择图标」、搜索框「搜索图标」、分组 chips、5 列网格、红色/主题色描边与右下角对勾。图标来自开源 Material Icons，而非 Timelog 的资源。
- **计时页**：跟随浅色 / 深色主题；活动名、大圆形计时环、目标卡片、心情与专注模式入口，以及放弃 / 暂停 / 完成底部悬浮栏。可从活动抽屉选择秒表、倒计时或番茄钟进入对应准备页。
- **信息架构**：底部四个 tab：今天、活动、洞察、日历；设置从各页右上角进入。

## 6. 验证方法

- REA 静态证据：见上文文件；所有 manifest / 组件 / 权限数据来自 REA。
- 编译与单元测试：
  ```bash
  ./gradlew :app:assembleDebug
  ./gradlew :app:testDebugUnitTest
  ```
  单元测试覆盖：本地日界线、周起始（周一 / 周日）、按开始日归属、显式 duration、target / limit 进度、运行中计时的归类、跨周边界、连续天数、时长格式化。
- Android 15 / API 35 模拟器（Pixel 6）上的 release 包验证：
  - 首启预置 5 个分类、4 个活动；今天 / 活动 / 洞察 / 日历四个 tab 均可进入；
  - 正计时运行，通知栏常驻；暂停后通知显示“已暂停 · mm:ss”；继续后恢复；
  - 从通知栏的“暂停 / 继续 / 结束”三个 action 直接操作成功；结束后服务停止、日志写入、通知消失；
  - 用“把倒计时开始时间改写为 6 分钟前”的方式模拟倒计时期满，重启页面后服务自动写入 5 分钟日志、停止前台服务并发出“倒计时完成”通知；
  - 手动补记 30 分钟、生成备注；编辑活动图标、搜索“coffee”后选中“咖啡”；嵌套图标弹层关闭后父编辑器保持原状态；
  - 备份导出为 Downloads 下的 JSON（2,157 bytes，包含 5 个分类、4 个活动、2 条日志），再通过系统文件选择器导入并确认覆盖，数据恢复成功；
  - release 包可安装、启动，且 debug -> release 升级后数据保留。
  - 以上验证使用模拟器测试数据，截图位于 `docs/screenshots/`。
- 真机（小米 17 Pro，型号 25098PN5AC，Android 17 / SDK 37，1220×2656）安装：`dist/LifeLog-1.0.0.apk` 经 USB 安装成功；启动后验证了首页、个人活动预置数据、计时页、前台计时服务与常驻通知。第一轮安装返回 `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`，在开发者选项打开“USB安装”后重试成功。测试完成后已清除 App 数据并保持在前台的新手状态。
- 真机自动化：`scripts/device_e2e.py` 通过 ADB + UIAutomator 驱动 release 包，18 / 18 步、384.6 秒通过（2026-12-31，Asia/Shanghai）。覆盖预置数据、活动抽屉、秒表 / 倒计时 / 番茄钟入口、计时中记录心情并进入纯黑全屏专注模式（隐藏系统栏）、通知与前台服务、暂停 / 继续、结束写入与从底部悬浮栏完成、放弃不写记录、手动补记 45 分钟、活动统计与心情、活动图标搜索、年度图表滑动与下拉切换、月份点选、首页活动拖拽排序与首页顺序验证、洞察、日历、设置、清理并回到干净首页。原始结果在 `docs/test-reports/xiaomi-device-e2e.json`，摘要见 `docs/test-reports/xiaomi-device-e2e.md`。

## 7. 限制与未验证项

- Timelog 的 Dart AOT 业务方法没有被反编译；功能列表来自字符串、manifest、商品页描述和截图的交叉印证，不是对每个页面逻辑的逐行还原。
- 没有对 Timelog 做运行时抓包、内存分析或 Frida hook；因此云端接口、精确的计时持久化细节、收费边界都未验证。
- APK 来源是 Cafe Bazaar 而非 Google Play 账号下载；版本与 Play 可能不同，签名真实性未由 REA 验证。
- 用户提供的截图只有「选择图标」这一张；其余页面依据 Play 商品页的 27 张功能图和文案推断。因此 LifeLog 的布局是有意重新设计，而非像素级复刻。
- 本报告只用于个人互操作研究和功能设计，不构成对 Timelog 商标、代码或素材的任何授权。
