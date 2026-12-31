# LifeLog 小米真机自动化测试报告

- 运行时间：2026-12-31 13:48–13:53（Asia/Shanghai）
- 设备：Xiaomi 25098PN5AC（小米 17 Pro），Android 17 / SDK 37，arm64-v8a，1220×2656
- 被测包：<code>dist/LifeLog-1.0.0.apk</code>
- APK SHA-256：<code>3d810015b2cf17f04c75bdb2a8758f9563bf3984fed7b89d4c886a9cac6ec239</code>
- 方式：ADB + UIAutomator 驱动已安装的 release 包，不依赖 debuggable 构建
- 命令：python3 scripts/device_e2e.py --serial 10968454 --apk dist/LifeLog-1.0.0.apk
- 结果：**16 / 16 步通过，280.0 秒**
- 机器可读结果：<code>docs/test-reports/xiaomi-device-e2e.json</code>
- 被测构建：计时页浅色 / 深色跟随主题、底部导航仅图标、即时切换；新增活动抽屉、按活动统计页、心情选择、专注模式、番茄钟、计时页丢弃 / 完成悬浮栏

| # | 步骤 | 结果 | 用时 |
| --- | --- | --- | --- |
| 1 | Fresh install starts on Today with seeded activities | 通过 | 4.4s |
| 2 | Open reading timer setup | 通过 | 12.2s |
| 3 | Choose mood and focus mode before starting | 通过 | 20.2s |
| 4 | Start stopwatch, foreground service and notification | 通过 | 8.1s |
| 5 | Pause and resume from the timer screen | 通过 | 10.5s |
| 6 | Leave timer running, finish from Today, save one log | 通过 | 8.2s |
| 7 | Add a 45-minute manual log for another activity | 通过 | 26.5s |
| 8 | Open activity statistics and verify the saved mood | 通过 | 26.6s |
| 9 | Discard a short stopwatch session without logging | 通过 | 29.3s |
| 10 | Countdown and Pomodoro modes appear in the timer setup | 通过 | 30.6s |
| 11 | Finish a stopwatch from the new bottom bar | 通过 | 23.6s |
| 12 | Edit activity and search/select a coffee icon, then discard | 通过 | 36.1s |
| 13 | Open Insights and find the activity distribution | 通过 | 14.6s |
| 14 | Open Calendar and find the selected day | 通过 | 9.4s |
| 15 | Open Settings and close it | 通过 | 14.4s |
| 16 | Clear test data and leave a clean Today screen | 通过 | 4.8s |

测试结束后 App 数据已清空、通知权限保持授权，设备停留在 LifeLog 的“今天”页面。

## 覆盖说明

这个真机脚本覆盖核心使用链路：预置内容、活动抽屉、秒表 / 倒计时 / 番茄钟入口、心情与专注模式、前台服务、通知、暂停 / 继续、结束写入、从新底部悬浮栏完成、丢弃不写记录、手动补记、活动统计页与已保存心情、活动图标搜索、洞察、日历、设置页打开关闭，以及测试后的数据清理。番茄钟的自动阶段切换在开发过程中用缩短目标时长的设备测试单独验证；倒计时自动结束、备份导出 / 导入、深色模式切换在模拟器阶段做过更细的验证，真机脚本不重复执行文件选择器和改写系统时间等慢步骤。
