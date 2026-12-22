# WotaGeiCam · 三端视觉与动效规范

本设计面向 **Android / HarmonyOS / iOS** 三端，不是鸿蒙单端方案。
共用一套几何、材质分层与动效参数；材质 API、弹窗容器、模糊回退按平台落地。

**液态玻璃是全界面的语义基准**（口径取自 HarmonyOS Next 与 iOS 的 Liquid Glass）：外观按同一套玻璃语义绘制（半透明材质 + 背景模糊 + 1vp 高光 / 描边，最多叠 2 层），三端差异只体现在落地 API，不体现在外观。

只描述画面、动效与代码规范，**不改动录制 / 播放 / 相册的业务逻辑与数据接口**。

## 1. 三端映射总表

| 维度 | Android（Material 3） | HarmonyOS Next | iOS 26（Liquid Glass） |
|---|---|---|---|
| 玻璃材质 | `Modifier.blur(32.dp)`（API 31+） | `backgroundBlurStyle(COMPONENT_THICK)` | `.glassEffect(.regular)` / `.ultraThinMaterial` |
| 模糊回退 | API < 31 用 0.72 实底 scrim | `BlurStyle.NONE` + 0.58 实底 | 开启 Reduce Transparency 时用 `.regularMaterial` |
| 弹窗容器 | `Dialog` / `ModalBottomSheet` | `bindSheet`（最小 320vp，默认宽 400vp） | `.sheet` + `.presentationDetents` |
| 圆角 | 28–32dp | 32vp | 32pt（系统 34） |
| 动效 | `spring(stiffness, dampingRatio)` | `springMotion(response, dampingFraction)` | `.spring(response:dampingFraction:)` |
| 返回 | 系统返回 / 预测性返回 | 侧滑返回 | 边缘滑动返回 |
| 安全区 | `WindowInsets.systemBars` | `safeAreaPadding` | `safeAreaInset` |

## 2. 共用（三端一致，不得各自发挥）

| 项 | 值 |
|---|---|
| Dock | **334×88**，圆角 **45**（胶囊按观感取值，不随各平台 28–32 / 32 / 34 的区间），内边距 22，侧槽 64×48，三段间距 37；左镜头 / 中录制 / 右相册；材质 = 液态玻璃 |
| 弹窗宽度 | 录制页 320–380；播放页 360–420；相册/设置 400–560 |
| 弹窗内距 | padding 20，分区 24，行高 48（紧凑 40） |
| 玻璃 alpha | 0.28 / 0.42 / 0.58 / 0.72 四档；Dock 底板 0.55 + 描边白 49% |
| 玻璃描边 | 顶部 1vp 白 30% 高光 + 1vp 白 20% 描边，最多叠 2 层（Dock 以 49% 描边承担高光） |
| 动效 | 按压 0.18s · 弹窗 0.32s · 半模态 0.38s · Dock 0.42s，阻尼 0.82–0.90 |
| 内容错峰 | 每行 +20ms，单行 180ms，总时长 ≤240ms |
| 星环 | 行星 **52** · 环 88 · 环宽 3 · 缺口 24°，环最多 2 层；轨道 112×30 / 2vp 橙 50%，光晕 90 / 蓝 14%，行星高光点 14 / 白 25%；扩散只播 1 次 420ms |
| 色盘 | 24 段色相环 + 饱和度盘 + 中心中性，双击复位 220ms |

## 3. 平台差异（允许不同，需在实现处注明）

### Android

- 材质：`Modifier.blur` 需要 API 31+；低版本必须回退到 0.72 实底，**不允许**用假透明。
- 弹窗：优先 `ModalBottomSheet`，宽度按 `PopupMetrics.widthDp`，不用全屏 Dialog。
- 动效：`spring(stiffness = K / response², dampingRatio = dampingFraction)`，K 为可配置默认值。

### HarmonyOS Next

- 材质：`BlurStyle.COMPONENT_THICK`；设置模糊后不要再叠 `backgroundColor`。
- 弹窗：`bindSheet`，尖角距目标 8vp，最大高度 90% 短边。
- 动效：直接用 `springMotion` 的 response / dampingFraction。

### iOS

- 材质：`.glassEffect(.regular)`；低层级用 `.ultraThinMaterial`。
- 弹窗：`.sheet` + `.presentationDetents([.fraction(0.6), .large])`。
- 动效：`.spring(response: 0.32, dampingFraction: 0.82)`。
- 星环用 `Canvas` 绘制，避免阴影叠加导致模糊。

## 4. 交付物

| 文件 | 内容 |
|---|---|
| `xplat/kt/PlatformTokens.kt` | 三端共用令牌 + 平台差异枚举 |
| `xplat/kt/GlassSurface.kt` | Android Compose 玻璃实现（含模糊回退） |
| `xplat/arkts/GlassDock.ets` | HarmonyOS ArkUI 骨架 |
| `xplat/swift/GlassDock.swift` | iOS SwiftUI 骨架 |
| `harmonyos/HARMONYOS_SPEC.md` | 鸿蒙端细化（作为参考实现之一） |

所有未给出的数值均以可配置默认值标注，不写死在组件内。
