# LifeLog UI 控件库选项（2026-12 调研）

## 当前用的是什么

LifeLog 的界面是 **Jetpack Compose**，底层组件与主题来自 **Material 3（Compose Material3）**，再用自定义的 Compose 组件做卡片、分组标签、分段控件、底栏、计时环、图表等。

当前工程：

- Kotlin 2.0.21，Compose BOM 2024.12.01（Material3 1.3.1）
- 不是 XML / View 体系的 Material Components
- 默认的 `Button`、`OutlinedButton`、`ModalBottomSheet`、输入框等来自 M3；LifeLog 的颜色、字体、圆角、底栏、分段控件、开关、卡片是自定义的
- 活动排序页的拖拽与位移动画使用 **Reorderable 3.1.0**（Apache-2.0，[GitHub](https://github.com/Calvin-LL/Reorderable)）：基于 `LazyColumn` 的 `animateItem` 与拖拽手柄，支持自动滚动，替代了手写的拖拽坐标逻辑

因此“换一组 UI 控件”有两种规模：**保留 Compose 换设计系统**，或**换整个 UI 技术栈（重写界面）**。

## A. 继续用 Jetpack Compose（改动相对小）

| 选项 | 风格 / 定位 | 热度与状态（2026-12-31 查询） | 官网 / 仓库 |
| --- | --- | --- | --- |
| **Material 3 / Material 3 Expressive** | Google 官方，Android 原生默认；Expressive 强化形状、字体、动效 | 官方；Compose Material3 1.5.0 与 Expressive API 已于 2026-11 进入 stable | [m3.material.io](https://m3.material.io/) · [版本说明](https://developer.android.com/jetpack/androidx/releases/compose-material3) · [Expressive stable 公告](https://m3.material.io/blog/compose-material-3-is-stable) |
| **Miuix** | Xiaomi HyperOS 风格；组件、图标、模糊、squircle 导航等 | GitHub 2,253 stars；2026-12-30 仍在更新；Apache-2.0；README 明确标注 experimental | [官网](https://compose-miuix-ui.github.io/miuix/) · [GitHub](https://github.com/compose-miuix-ui/miuix) |
| **Compose Cupertino** | iOS / Cupertino 风格；提供 iOS 风组件与自适应层 | 1,681 stars；最近 push 2025-10；Apache-2.0；基于 Compose Multiplatform | [GitHub](https://github.com/alexzhirkevich/compose-cupertino) |
| **Calf** | 跨平台“原生观感”适配层：Android 用 M3，iOS 用 Cupertino / Liquid Glass；也提供系统能力封装 | 1,804 stars；2026-12-24 更新；Apache-2.0 | [GitHub](https://github.com/MohamedRejeb/Calf) · [文档](https://mohamedrejeb.github.io/Calf/) |
| **Mochi Compose** | 2026 年的新潮实验：Monet 动态色 + MD3 Expressive 形状 + iOS 26 风格 / 液态玻璃 / 弹簧动效 | 496 stars；2026-12-31 仍有更新；Apache-2.0；0.7.x，较早阶段 | [GitHub](https://github.com/feice11/mochi-compose) · [Maven Central](https://central.sonatype.com/artifact/io.github.feice11/mochi-compose) |
| **shadcn-compose** | 把 shadcn/ui 的设计语言移植到 Jetpack Compose；不依赖 Material | 仓库很新（2026-12 创建，目前 0 stars）；MIT；要求 Kotlin 2.2+、Compose BOM 2025.08+ | [GitHub](https://github.com/can-acar/shadcn-compose) · [shadcn/ui 设计参考](https://ui.shadcn.com) |

另外：**Orbit Compose**（Kiwi.com 的设计系统）原有 Android 仓库已归档（最后提交 2025-05）；新的 Compose Multiplatform 移植还很小（10 stars 左右），目前不建议作为主选。

## B. 换技术栈（等于重写 UI / 可能需要重写整个 App）

| 选项 | 定位 | 热度与状态 | 官网 |
| --- | --- | --- | --- |
| **Compose Multiplatform（JetBrains）** | 继续用 Kotlin / Compose，同时上 Android、iOS、桌面、Web；不是新的视觉风格 | 19,553 stars；2026-12-28 更新；Apache-2.0 | [官网](https://www.jetbrains.com/lp/compose-multiplatform/) |
| **Flutter** | Dart；跨 Android / iOS / Web / Desktop；Material 3、Cupertino 或自绘 | Google 官方，生态最大的一类 | [flutter.dev](https://flutter.dev/) |
| **React Native** | JS / TS；Paper、Tamagui、gluestack-ui、NativeWind 等控件方案 | Paper 14,521 / Tamagui 14,355 / gluestack-ui 5,401 / NativeWind 8,145 stars | [reactnativepaper.com](https://reactnativepaper.com/) · [tamagui.dev](https://tamagui.dev/) · [gluestack.io](https://gluestack.io/) · [nativewind.dev](https://www.nativewind.dev/) |
| **Ionic + Capacitor** | Web 技术栈（HTML/CSS/JS）封装成原生 App | Ionic Framework 52,890 stars | [ionicframework.com](https://ionicframework.com/) |
| **.NET MAUI** | C# / XAML，跨平台 | 23,323 stars | [dotnet.microsoft.com/apps/maui](https://dotnet.microsoft.com/apps/maui) |

## C. 设计语言参考（不是 Android 直接可用的控件库）

[shadcn/ui](https://ui.shadcn.com)、[Fluent 2](https://fluent2.microsoft.design)、[IBM Carbon](https://carbondesignsystem.com) 等是网页或跨端设计系统。它们可以给 LifeLog 提供排版、间距、色彩、控件状态的参考，但不能像 Compose 库一样直接替换 Android 控件；要用它们，需要自己实现 Compose 版本。

## 对 LifeLog 的判断

1. **只是想让现有 App 更“原生 Android”**：Material 3 Expressive 是成本最低的路线，但会把现在这套偏手作、温暖的自定义 UI 拉回更标准的 Material 风格；另外 Expressive 的动效更多，需要再处理“不要渐变动画”的偏好。
2. **想要明显的 Xiaomi / HyperOS 观感**：Miuix 最贴题，也有 2.2k stars 和近期活跃度；但它是实验级 API，且当前工程需要升级 Kotlin / Compose。
3. **想要非 Material 的极简工具感**：可以看 shadcn-compose 的设计语言，但它还很新；更稳妥的是在现有 Compose 自定义组件基础上继续做，而不是换库。
4. **有跨平台打算**：先考虑 Compose Multiplatform（可以继续用现有 Kotlin 和组件思路，也可叠加 Miuix / Calf）；Flutter、React Native、Ionic 都属于重写。

结论：**LifeLog 现在的 UI 是 Compose + Material 3 底座上的自定义设计系统，不是直接套用默认 Material。** 如果只是换控件外观，优先试 Material 3 Expressive、Miuix；如果只是想让当前风格更完整，继续维护现有 Compose 组件反而更省成本。
