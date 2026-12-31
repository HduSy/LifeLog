# LifeLog

LifeLog 是一个只属于你的时间记录 Android App：选一项活动，开始计时；或者补记已经过去的时间。它把「时间花在哪里」变成看得见的数字、目标、趋势和日历，不联网、不需要账号，所有数据都保存在手机本地。

这个仓库里的实现是在研究了 Google Play 上的 [Timelog – Goal & Time Tracker](https://play.google.com/store/apps/details?id=dev.giall.timelog&hl=en) 之后，用原生 Kotlin + Jetpack Compose 重新实现的个人版本。逆向过程、证据和设计取舍记录在 [reverse/REPORT.md](reverse/REPORT.md)。

## 界面预览

| 今天 | 图标选择 | 计时 |
| --- | --- | --- |
| ![今天](docs/screenshots/today.png) | ![选择图标](docs/screenshots/icon-picker.png) | ![计时](docs/screenshots/timer.png) |
| **活动** | **洞察** | **日历** |
| ![活动](docs/screenshots/activities.png) | ![洞察](docs/screenshots/insights.png) | ![日历](docs/screenshots/calendar.png) |
| **活动抽屉** | **活动统计** | **专注模式** |
| ![活动抽屉](docs/screenshots/activity-actions.png) | ![活动统计](docs/screenshots/activity-detail.png) | ![专注模式](docs/screenshots/timer-focus.png) |

截图来自小米 17 Pro 真机上的实际运行，示例数据是为截图临时写入的；当前底栏只保留图标。活动统计还提供 [日志](docs/screenshots/activity-logs.png) 和 [洞察](docs/screenshots/activity-insights.png) 视图；年度洞察的另外三种图表见 [每月合计](docs/screenshots/insights-year-monthly.png)、[圆环](docs/screenshots/insights-year-ring.png)、[时段](docs/screenshots/insights-year-hours.png)，选中活动后的明细见 [活动明细](docs/screenshots/insights-year-detail.png)；首页活动管理的拖拽排序见 [活动管理](docs/screenshots/activity-manager.png)；计时页的放弃确认弹窗见 [放弃弹窗](docs/screenshots/abandon-dialog.png)；深色模式见 [docs/screenshots/dark.png](docs/screenshots/dark.png)，深色计时页见 [docs/screenshots/timer-dark.png](docs/screenshots/timer-dark.png)，干净的初始真机首页见 [docs/screenshots/phone-today.png](docs/screenshots/phone-today.png)。

## UI 控件库选项

当前 UI 的底座是 Jetpack Compose + Material 3，另有一层自定义组件。其他可选的热门控件库与官网入口整理在 [docs/ui-libraries.md](docs/ui-libraries.md)。

## 能做什么

- **活动与分类**：为活动选择图标和颜色，归入分类；没有目标也可以自由记录。
- **三种计时**：秒表、倒计时（5–180 分钟可调）和番茄钟（默认 25 分钟专注 + 5 分钟休息 × 4 轮，专注时长可调）。计时在后台继续，通知栏可以暂停、继续、完成；倒计时 / 番茄钟结束会自动保存并提醒。
- **活动抽屉**：点一项活动会打开秒表 / 倒计时 / 番茄钟 / 新建日志 / 查看活动；也可以直接编辑活动。
- **计时页**：开始后可选心情（开心 / 平静 / 一般 / 疲惫 / 焦虑），以及放弃 / 暂停 / 完成悬浮栏；专注模式会进入纯黑全屏极简界面，隐藏系统栏与多余卡片，只留计时环、活动名和底部操作，按返回键退出。
- **按活动统计**：每个活动有独立页面——目标进度、最近 7 天、最近 8 周、星期与时段分布、一致性热力图、心情分布和全部日志。
- **手动补记 / 编辑**：选择活动，修改开始、结束的日期与时间，填写备注和心情；可删除记录。编辑已有记录时，当前记录的活动排在活动选择行首位。
- **目标**：每日、每周、每月目标，支持「达成目标」或「不超过上限」；上限目标以剩余余额进度显示，使用越少进度条越满，超出后改为红色满条警示；达成目标超出后用绿色满条突出超额，百分比按超出量 / 目标计算；连续达成天数会出现在活动卡片和洞察里。
- **今日**：今日总时长、进行中的计时、快速开始、今日目标进度和今天的时间线。
- **活动管理**：从首页「管理」进入，拖拽右侧手柄调整首页活动顺序，松手自动保存；拖拽时行会轻微抬起，其他行平滑让位。支持新建、编辑活动，右上角「全部活动」进入完整的分类 / 归档列表。
- **洞察**：日 / 周 / 月 / 年切换；年视图提供活动时间分布、每月合计、圆环、时段四种可切换的图表——支持左右滑动、点圆点或打开标题下拉切换，点按扇区、月份、小时会更新下方明细；选中活动时选中行保持原样，其余活动行加浅白遮罩。日 / 周 / 月保留总时长、记录数、日均、占比环图、柱状趋势与活动分布。
- **日历**：按月回看每天有没有记录，点选任意一天查看时间线并补记。
- **外观与动效**：浅色、深色、跟随系统；计时页随主题切换；Quicksand + Rubik 字体；底部导航仅保留图标，可在设置中切换「悬浮 / 固定在底部」，设置入口位于导航最右；返回与关闭统一使用系统返回手势，顶栏与弹层不再重复放置返回箭头或关闭按钮。页面、tab、图表、计时环、进度条和列表使用短时淡入 / 轻微位移 / 数值插值；分段控件、开关和底栏颜色仍即时切换，只保留轻微按压反馈。动效约定见 [docs/motion.md](docs/motion.md)。
- **备份**：导出 / 导入完整的 JSON 备份，换手机时可以把活动和历史一起带走。

## 快速开始

环境要求：

- JDK 17
- Android SDK Platform 35、Build-Tools 35.0.0、Platform-Tools
- 项目自带 Gradle Wrapper（8.11.1），不需要全局安装 Gradle

```bash
# 如果 SDK 不在默认位置，创建 local.properties：
# sdk.dir=/absolute/path/to/Android/sdk

export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/Android/sdk

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

安装到已开启 USB 调试的手机：

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

仓库里还直接放了一份已构建、已签名的个人安装包：[dist/LifeLog-1.0.0.apk](dist/LifeLog-1.0.0.apk)（SHA-256 见同名 `.sha256` 文件）。也可以直接：

```bash
adb install -r dist/LifeLog-1.0.0.apk
```

也可以打一个可直接安装的 release 包：

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

release 构建默认复用了本机 debug 签名，方便个人直接安装；如果要分发给别人，请换成你自己的 keystore。

## 第一次打开

LifeLog 会预置几个容易上手的示例：分类「健康 / 学习 / 工作 / 生活 / 娱乐」，以及「阅读、运动、专注工作、冥想」四项活动。它们只是起点，可以直接编辑、归档或删除。

1. 在「今天」点一项活动，打开抽屉，选择秒表 / 倒计时 / 番茄钟，再按「开始计时」；计时页还能顺手选心情或进入专注模式。
2. 第一次计时会请求通知权限，用来显示可暂停、可结束的常驻通知。
3. 结束以后记录进入「今天」「日历」和「洞察」。
4. 在「设置」里导出一次备份，之后换手机只需导入这个 JSON 文件。

## 数据与隐私

- 本地 SQLite 数据库：`lifelog.db`（活动、分类、时间记录）；偏好设置和当前计时保存在私有 SharedPreferences。
- 不申请网络权限，不集成分析、广告、登录或云同步 SDK。
- 备份是用户主动导出的 JSON 文件，由用户自己保管。
- 删除一个有历史记录的活动会被拒绝，请使用归档，避免误删历史。

## 已验证

以下结果来自本仓库当前代码（2026-12-31）：

- `./gradlew :app:testDebugUnitTest`：全部通过（时段边界、目标进度、连续天数、时长格式等）。
- `./gradlew :app:lintDebug`：通过，无 lint error。
- `./gradlew :app:assembleRelease`：通过，生成可安装的 `app/build/outputs/apk/release/app-release.apk`。
- Android 15 / API 35 模拟器（Pixel 6）上使用 release 包走通：首次启动预置数据 → 正计时 / 倒计时 → 暂停 / 继续 / 结束 → 从通知栏暂停、继续、结束 → 倒计时自动结束并写入日志 → 进程重启后计时续接 → 手动补记 → 活动编辑、归档入口、图标选择（嵌套底部弹层 + 搜索） → 洞察（日 / 周 / 月） → 日历 → 深色模式 → 备份导出与导入。
- **小米 17 Pro 真机安装成功**：`dist/LifeLog-1.0.0.apk` 通过 USB 安装（`INSTALL_FAILED_USER_RESTRICTED` 时在开发者选项打开“USB安装”后通过），在 Android 17 / HyperOS 上启动正常，并确认前台计时服务与常驻通知能正常工作；测试完成后已清除测试记录，App 留在未登录、零记录的新手状态。
- **小米 17 Pro 真机自动化测试 18 / 18 通过**：`scripts/device_e2e.py` 用 ADB + UIAutomator 驱动已安装的 release 包，耗时 389.6 秒，覆盖首页、活动抽屉、秒表 / 倒计时 / 番茄钟入口、心情与全屏专注模式、通知状态、暂停 / 继续、结束写入、底部悬浮栏完成、放弃不写记录、手动补记、活动统计与心情、活动图标搜索、年度图表滑动与下拉切换、月份点选、首页活动拖拽排序与首页顺序验证、洞察、日历、设置与数据清理；本次运行基于新增功能后的 release 构建。报告见 [docs/test-reports/xiaomi-device-e2e.md](docs/test-reports/xiaomi-device-e2e.md)。

这些是自动化执行与手工点按的运行记录。

## 自动化测试

真机端到端脚本在 [scripts/device_e2e.py](scripts/device_e2e.py)，要求手机已解锁、USB 调试已开启，并已安装相同签名的 LifeLog：

```bash
python3 scripts/device_e2e.py --serial <设备序列号> --apk dist/LifeLog-1.0.0.apk
```

脚本会安装包、清理旧数据、依次执行 18 个步骤、生成 JSON 报告，并在最后清空测试数据、把手机留在干净的“今天”页面。它使用 release APK，不需要 debuggable 构建。

### 小米 / HyperOS 安装提示

如果 `adb install` 返回 `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`，请到 设置 → 更多设置 → 开发者选项，确认已打开 **USB调试**、**USB安装** 和 **USB调试（安全设置）**，然后重试，并在手机弹窗出现时点“继续安装 / 允许”。

## 工程结构

```text
app/src/main/java/com/lifelog/app/
  data/             数据模型、SQLite 表、仓库、备份导入导出
  timer/            前台计时服务与通知
  ui/               Compose 根导航、ViewModels、主题、图标目录
  ui/screens/       今天、活动、洞察、日历、计时、编辑器、设置
  ui/components/    共享卡片、按钮、进度条、分段控件等
  util/             时间区间、目标进度、连续天数、格式化
app/src/main/res/   图标、字体、主题、备份规则
app/src/test/       统计与格式化单元测试
reverse/            Timelog 逆向分析与证据
```

## 与 Timelog 的关系

LifeLog 保留了这个使用场景里最有价值的部分：活动 / 图标、分类、目标、计时、时间线、洞察、日历，以及那套「选图标」的交互。它没有复制 Timelog 的 Dart 代码、资源或 UI 布局，而是用 Kotlin / Compose 重写了一套自己的界面和数据层。

Timelog 里与个人核心体验关系不大的部分没有纳入第一版：任务、提醒、桌面小组件、Wear OS、环境音、订阅 / 付费墙，以及多端同步。详细对照见逆向报告。

## 第三方组件

- AndroidX / Jetpack Compose / Material 3（Apache-2.0）
- Material Icons Extended（Apache-2.0）
- Reorderable（Apache-2.0），用于活动排序的拖动与列表位移动画
- Quicksand、Rubik 字体（SIL Open Font License 1.1），许可证原文位于 `app/src/main/assets/licenses/`

见 [NOTICE.md](NOTICE.md)。
