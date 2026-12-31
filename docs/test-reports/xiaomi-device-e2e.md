# LifeLog 小米真机自动化测试报告

- 运行时间：2026-12-31 15:41–15:47（Asia/Shanghai）
- 设备：Xiaomi 25098PN5AC（小米 17 Pro），Android 17 / SDK 37，arm64-v8a，1220×2656
- 被测包：<code>dist/LifeLog-1.0.0.apk</code>
- APK SHA-256：<code>d5162bc6a250d48e1f468a0612b4f4e0bc6581124767e9d96726c5056e086987</code>
- 方式：ADB + UIAutomator 驱动已安装的 release 包，不依赖 debuggable 构建
- 命令：python3 scripts/device_e2e.py --serial 10968454 --apk dist/LifeLog-1.0.0.apk
- 结果：**17 / 17 步通过，349.1 秒**
- 机器可读结果：<code>docs/test-reports/xiaomi-device-e2e.json</code>
- 被测构建：活动抽屉、按活动统计页、年洞察（活动时间分布 / 每月合计 / 圆环 / 时段，支持左右滑动、圆点和标题下拉切换）、心情选择、纯黑全屏专注模式（隐藏系统栏）、番茄钟阶段切换、计时页放弃 / 暂停 / 完成悬浮栏与放弃确认弹窗

| # | 步骤 | 结果 | 用时 |
| --- | --- | --- | --- |
| 1 | Fresh install starts on Today with seeded activities | 通过 | 4.3s |
| 2 | Open reading timer setup | 通过 | 12.1s |
| 3 | Start stopwatch, foreground service and notification | 通过 | 7.3s |
| 4 | Record mood and enter full-screen focus mode | 通过 | 17.9s |
| 5 | Pause and resume from the timer screen | 通过 | 10.2s |
| 6 | Leave timer running, finish from Today, save one log | 通过 | 8.0s |
| 7 | Add a 45-minute manual log for another activity | 通过 | 26.0s |
| 8 | Open activity statistics and verify the saved mood | 通过 | 26.3s |
| 9 | Abandon a short stopwatch session without logging | 通过 | 29.1s |
| 10 | Countdown and Pomodoro modes appear in the timer setup | 通过 | 30.2s |
| 11 | Finish a stopwatch from the new bottom bar | 通过 | 23.3s |
| 12 | Edit activity and search/select a coffee icon, then discard | 通过 | 35.8s |
| 13 | Open Insights and find the activity distribution | 通过 | 14.5s |
| 14 | Switch year chart views and select a month | 通过 | 75.4s |
| 15 | Open Calendar and find the selected day | 通过 | 9.3s |
| 16 | Open Settings and close it | 通过 | 14.3s |
| 17 | Clear test data and leave a clean Today screen | 通过 | 4.9s |

测试结束后 App 数据已清空、通知权限保持授权，设备停留在 LifeLog 的“今天”页面。

## 覆盖说明

这个真机脚本覆盖核心使用链路：预置内容、活动抽屉、秒表 / 倒计时 / 番茄钟入口、计时中记录心情与进入全屏专注模式（按返回退出）、前台服务、通知、暂停 / 继续、结束写入、从新底部悬浮栏完成、放弃确认弹窗并确认不写记录、手动补记、活动统计页与已保存心情、活动图标搜索、年度洞察的四种图表切换（左右滑动、圆点、标题下拉）、月份点选、洞察、日历、设置页打开关闭，以及测试后的数据清理。番茄钟的自动阶段切换在开发过程中用缩短目标时长的设备测试单独验证；年图表的扇区 / 圆环 / 小时点选、选中活动后其余活动行的浅白遮罩，以及活动明细进度条的圆头效果也做了真机手工验证；倒计时自动结束、备份导出 / 导入、深色模式切换在模拟器阶段做过更细的验证。
