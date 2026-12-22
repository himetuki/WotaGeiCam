# WotaGeiCam · HarmonyOS Next 视觉与动效规范

> 本设计面向 **Android / HarmonyOS / iOS 三端**，本文件是鸿蒙端的细化参考实现。
> 三端共用几何、材质分层与动效参数，平台差异与统一口径见 `../xplat/CROSS_PLATFORM_SPEC.md`。

本目录只描述**画面、动效与 Compose 规范**，不改变录制 / 播放 / 相册的业务逻辑与数据接口。

> 📌 **全界面改造交接（新会话入口）**：`E:\22600\Agent\ZCode\WotaGeiCam\handoff\2026-12-21-1415-pixso-ui-redesign.md`（设计意图 + 108 画布总目录 + 源码落点 + 顺序/验收 + 可复制提示词；**本设计 108 画布全部要落到界面改造**）。本文件 §9 是动效数值唯一真源；§9.15 的动效源码变更清单已由 commit `fc4423b5` 落地（记录见 `handoff\2026-12-21-1245-motion-v23-source-sync.md` 附录）；§9.19 是交付检查与复核记录。

## 0. 全局视觉规范（适用于全部控件、界面、元素）

> 本节是全应用的设计与实现统一口径，**优先级高于本文件其它章节与任何单张画布的局部标注**。后续所有设计稿与代码都按本节对齐；未获明确要求时，本节只统一口径，不改动既有界面的功能与交互逻辑。

### 0.1 术语与口径

- 只用 HarmonyOS 规范术语：圆角 `corner_radius_levelN`、间距 `4vp` 栅格、材质 `backgroundBlurStyle` / `BlurStyle`、动效 `springMotion`（response / dampingFraction / overlapDuration）。
- **不另立命名**：不自造「卡片圆角 20」「大圆角 26」这类临时值；画布标注与代码常量必须落在同一套 token 上（圆角见 §1，间距见 §3）。

### 0.2 液态玻璃默认策略：能上则上

| 层级 | 档位 | 规则 |
|---|---|---|
| 容器（弹窗 / 半模态 / 浮层 / 卡片 / Dock / 工具轨） | `glassRegular` 及以上 | **必须玻璃** |
| 容器内控件（chip / 按钮 / 分段 / 开关轨道 / 滑杆轨道） | `glassThin` | 与容器**同一材质族**，不得混用实心填充 |
| 更深一层 | — | **不再叠玻璃**，改用描边或明度差表达 |

- 玻璃之间最多 2 层（容器 + 内部控件），见 §2。
- 每块玻璃必须有 **1vp 顶部高光（白 30%）** 与 **1vp 描边（白 20%）**。
- 承载辅助说明（`textLo`）的玻璃须 `glassThick` 以上。

### 0.3 不适用液态玻璃的局部（一律按 HarmonyOS 原生规范）

- 主按钮 / 危险按钮：强调色或语义色**实心 + 白字**，不上玻璃。
- 遮罩、分隔线、进度轨道、纯文本：不上玻璃。
- 相机 / 播放画面本身及其上的读数文字：不上玻璃（二次模糊会影响判读）。

### 0.4 落地前自检（每条都能一眼判定）

1. 圆角是否落在 token 上（2 / 4 / 6 / 8 / 12 / 16 / 24 / 32vp）？
2. 间距是否 4vp 栅格？内边距 / 分区间距是否用 §3 口径？
3. 玻璃层数是否 ≤ 2？是否都有 1vp 高光 + 1vp 描边？
4. 容器与内部控件是否同一材质族（有没有实心混入）？
5. 辅助说明文字是否落在 `glassThick` 以上？

### 0.5 与源码的关系

源码里没有玻璃实现的部分（如设置页卡片、HUD 工具胶囊当前为实色），**以本节为目标口径**；迁移时按 §0.2 换材质，不改业务逻辑与交互。

## 1. 官方口径来源

| 主题 | 依据 |
|---|---|
| 圆角 Token | `corner_radius_level1..level16`：2 / 4 / 6 / 8 / 12 / 16 / 24 / 32vp；弹窗与半模态用 **32vp 超大圆角** |
| 半模态 | `bindSheet`：最小高度 **320vp**，最大 **屏幕短边 90%**；大屏可退化为 Popup 容器，默认宽 **400vp**；尖角距目标 **8vp** |
| 材质 | `backgroundBlurStyle` / `BlurStyle`：默认 `COMPONENT_ULTRA_THICK`；关闭虚化用 `NONE`；开启模糊后不要再叠 `backgroundColor` |
| 动效 | `springMotion` / `responsiveSpringMotion`：由 response（响应）、dampingFraction（阻尼比）、overlapDuration 决定；跟手阶段用响应式弹簧，离手自动继承速度 |
| 动效体系 | 引力体系：天体运动的「力」、转场的秩序感、手势的跟手控制感 |
| 图标 | Symbol 动效策略：出现 / 消失 / 弹跳 / 缩放 / 替换 / 快速替换 / 脉冲 / 可变颜色 / 禁用 |

## 2. 液态玻璃分层

> **液态玻璃是全界面的语义基准**（口径取自 HarmonyOS Next 与 iOS 的 Liquid Glass）：Dock、弹窗、浮层、卡片、工具轨一律使用同一套玻璃语义——半透明材质 + 背景模糊 + 1vp 高光 / 描边，最多叠 2 层；**外观一致，差异只在落地 API**（Android `Modifier.blur`、HarmonyOS `backgroundBlurStyle`、iOS `glassEffect`）。

### 2.0 全局色板（2026-12-08 定案）

| 语义 | 值 | 用途 |
|---|---|---|
| brand（深色） | `#1F71FF` | 选中、开关、滑块、焦点 |
| warning | `#E84026` | 录制键、录制中、危险 |
| alert | `#ED6F21` | 次级警示、星环 |
| confirm | `#64BB5C` | 已授予、已回正 |
| bg | `#000000` | 深色底 |
| surface | `#1A1A1A` / `#262626` / `#2E2E2E` | 卡片明度阶梯 |
| divider | `#3A3A3A` | 分隔线 |
| text primary | `#FFFFFF` | 主文本 |
| text secondary | 白 66% | 说明文字 |
| text tertiary | 白 40% | 禁用/占位 |

规则：深色层级用明度差表达，不用投影；同一语义色在深浅模式只调明度、不改色相；
彩色只用于语义（录制/警示/确认/强调），大面积保持中性。


| 层 | alpha | blur | 用途 |
|---|---|---|---|
| `glassThin` | 0.28 | 20vp | 边缘读数底衬、工具胶囊 |
| `glassRegular` | 0.42 | 32vp | 控件弹窗、半模态 |
| `glassThick` | 0.58 | 40vp | 录制 Dock、长文弹窗 |
| `glassUltra` | 0.72 | 48vp | 设置页卡片、强对比文本 |

规则：

1. 玻璃必须有一道 **1vp 顶部高光**（白 30%）与 **1vp 描边**（白 20%）。
2. 玻璃之间不叠加超过 2 层，否则文字对比度不可控。
3. 画布审阅稿用 0.94 实底等效，落地时换成 `backgroundBlurStyle` + 0.42 透明。
4. 承载 `textLo` 级文字（辅助说明）的玻璃必须用 `glassThick` 以上。

## 3. 弹窗尺寸

| 场景 | 宽度 | 高度 | 说明 |
|---|---|---|---|
| 录制页弹窗 | 320–380vp | 内容自适应，≥ 320vp | 尽量窄，避免遮挡取景器中央 |
| 播放页弹窗 | 360–420vp | 内容自适应 | 避开画面中心，贴边弹出 |
| 相册/设置弹窗 | 400–560vp | 内容自适应 | 无取景器遮挡顾虑 |

统一：内边距 20vp、分区间距 24vp、行高 48vp（紧凑行 40vp）、圆角 32vp、尖角距触发控件 8vp。

## 4. 星环视觉

- Dock 横向 420vp（原 520vp，收窄 19%），横向内边距 14vp、侧槽 64×48、段间距 88vp；高度 88vp 不变。
- 录制键 = 行星：内圆 `rec` 红，外环 `accent` 橙，环与键同心。
- 环 = 录制进度 / 缓冲：环缺口表示分段剩余，85% 与顶栏预提示同源。
- 环外扩散 = 起录确认，只播 1 次（420ms），不循环。
- 环与环叠加不超过 2 层。

## 5. 动效

> ⚠ 2026-12-20 v2 起：动效数值以 **§9《动效三模式规范（v2）》** 为唯一真源；下表为 v2 前的旧口径，仅作历史/语义参考（数值已作废）。

| 场景 | response | dampingFraction | 说明 |
|---|---|---|---|
| 按压 | 0.18 s | 0.90 | 按钮 / 胶囊回弹 |
| 弹窗进出 | 0.32 s | 0.82 | 进入可跟手，退出更快 |
| 半模态 | 0.38 s | 0.86 | 上滑与回弹 |
| Dock / 星环 | 0.42 s | 0.88 | 展开、扩散 |

- 内容错峰：每行 +20ms，单行 180ms 淡入 + 4vp 上移，总时长 ≤ 240ms。
- 拖动滑杆、编辑曲线时不重放错峰。
- 开启「减少动效」：时长归零，只保留状态切换。

## 6. 弹窗内控件

> ⚠ 2026-12-20 v2 起：表内「动效」列数值以 **§9** 为唯一真源（本表旧值仅作视觉/语义参考）；「开关」的液态档形态见 §9.7 / 103 号画布。

| 控件 | 视觉 | 动效 |
|---|---|---|
| 分段 | 圆角 8vp，选中 `accent` 18% 底 + 描边 60% | 底 120ms 淡入，文字即时换色 |
| 开关 | 轨道 40×22，圆角 11 | 旋钮 180ms 位移，轨道 120ms 换色 |
| 滑杆 | 轨道 3vp，旋钮 12vp | 拖动跟手，松手回弹 160ms |
| 复选 | 13×13，圆角 3 | 勾缩放 0.6→1，140ms |
| 色环 | 24 段色相环 + 饱和度盘 | 选中环 120ms，双击复位 220ms |

## 6. 提示类控件（Toast / AI 站位）

两者都是提示层，不是可拖控件；层级：HUD(1) < 提示(2) < 弹窗(3) < 系统(4)。

### Toast

| 项 | 值（可配置） |
|---|---|
| 材质 / 形状 | glassRegular，圆角 16，高 40，左右内距 14 |
| 位置 | 顶部安全区内水平居中，最多 2 条，间距 8 |
| 宽度 | 自适应，上限 420 |
| 出现 / 消失 | 0.18s spring（上移 8 + 淡入）/ 0.16s 淡出 |
| 时长 | 2600ms |
| 覆盖 | 实测快门偏离、帧率过低、直连渲染、相机中断/恢复、存储不足 |

### AI 站位提示（按源码语义重写）

源码依据：`stance/StancePopup.kt`、`stance/StanceOverlay.kt`、`stance/StanceTypes.kt`（`Verdict`）、`StanceSpec`。

**控件定位**：顶栏圆钮「站位提示」，位于「站位线」圆钮左侧；与站位线是两个独立控件，不共用浮层。

**号位叠加（判定输出）**

| 项 | 值 |
|---|---|
| 形态 | 每号位一个圆角外框（描边 3）+ 标签「N号 往左/往右/完成」 |
| 颜色 | 完成 `#22CC66` · 往左/往右 `#FF5555` · 其余 `#55AAFF` · 缺人 `#66CCCCCC` |
| 缺人 | 淡灰人形外廓 + 「N号缺」 |
| 通道 | 与站位线同一预览叠加层，**不进成片**；几何缺失时不绘制 |

**弹窗内容（逐项对应源码）**

| 分组 | 内容 |
|---|---|
| 总开关 | 站位提示 +「预览态专属 · 仅后置镜头 · 录制中自动暂停，停录恢复」 |
| 精确度 | β 滑杆（0.05–0.95，默认 0.30，可重置）+ 说明「β 越小越严格」 |
| 人数 | 自动 / 手动；手动 1–5 步进（自动时隐藏） |
| 轮询间隔 | 轮询内间隔（默认 2.0s）、轮询间间隔（默认 4.0s）；0.5s 步进，500–10000ms |
| GPU/NPU | 自动 / 强制 / 关 + 当前后端 + 说明（自动=白名单；强制=跳白名单，失败回退） |
| 预处理提亮 | 开关 +「夜间识别用；只进检测输入」 |
| 模型目录 | 扫描目录导入 + 目录路径文本 |
| 版本与更新 | 模型/判定头/安全区版本 + 更新说明（单模型 ≤64MiB、整包 ≤128MiB，失败保留原模型组） |
| fallbackTip | 橙色提示行 |

> 若某参数源码未给出（如弹窗宽度上限的视觉值），以「如无特别说明 / 默认」标注并列入待办，不写死。


## 7. 参考线与水平仪的能力分工

- 参考线共 **10 个可选状态**：三分法网格、对角线、十字准线、广播安全框、安全区域、网格、中心标记、上红线、中红线、下红线。
- **动态水平线不列入参考线**：该能力由「水平俯仰指示仪」承载。
- **站位线不列入参考线**：由顶栏独立控件承载。
- 水平俯仰指示仪有两种呈现：图形态（圆形气泡 + 俯仰刻度带）与数值态（水平/俯仰两行等宽数值），共用同一读数。

## 8. 与既有实现的对应

### 纸面三屏（设置 / 相册 / 播放器）

| 屏 | 结构 | 关键尺寸 |
|---|---|---|
| 设置页 | 两栏卡片，左 7 组 / 右 6 组 | 卡片圆角 20，行高 48，开关 44×24，复选 13 |
| 相册 | 顶栏玻璃 + 页签下划线 + 4 列网格 + 多选条 | 卡片 16，缩略图 16:9，多选条高 60、圆角 20 |
| 播放器 | 顶栏玻璃 64 + 浮动控制卡 | 控制卡高 140、圆角 24、左右内缩 100，进度条 4 |

三屏的玻璃透明度、描边与录制页一致；参考线默认在设置页按 **10 项** 呈现。

- 颜色：沿用 `WotaColor` 语义名，新增 `glass*` 材质层，不改既有色值语义。
- 间距：沿用 `WotaSpace`（4vp 栅格）。
- 形状：`WotaShape` 增加 `sheet = 32.dp`、`chip = 8.dp`。
- 动效：新增 `WotaSpring`，既有 `WotaMotion` 保留。
- 弹窗宽度：`PopupMetrics.widthDp` 可配置，默认按场景取值。

所有未给出的数值都以 `kt/GlassTokens.kt` 中的可配置默认值标注，不在代码里写死。

## 9. 动效三模式规范（v2 · 2026-12-20 修订 · 唯一真源）

> 源码依据：`Android/.../ui/anim/Motion.kt`（MotionMode / MotionSpec / LiquidSpring）、`ui/design/Tokens.kt`（WotaMotion / WotaEasing）、`ui/design/WotaSwitch.kt`、`media/GalleryScreen.kt`、`ui/dialog/CurvePopup.kt`、`ui/design/LikeHeart.kt`、`ui/anim/LiquidMerge.kt`、`ui/SettingsScreen.kt`。
> 本节是三档数值与语义的**唯一真源**：96 号《全画布控件交互动效规范》参数列的旧值（0.18s/0.90 等）作废（控件/交互语义仍有效）；98 号《设置页 · 三模式动效对照清单》已按本节重写为 v2。

### 9.1 三档语义

| 档位 | 枚举 | 语义 | 关键参数 | 适用 |
|---|---|---|---|---|
| 液态 Q 弹 | LIQUID | 弹簧驱动；可继承速度、可打断；欠阻尼回弹 + 拉伸/挤压形变 | float spring 0.32s/0.65 · offset 0.42s/0.80 · press 0.20s/0.90 · durationMs 260 · pressScale 0.97 | 强调 Q 弹的交互反馈（非默认档） |
| 流畅 | FLUENT（默认） | 补间 + 全工程唯一 S 型缓动 WotaEasing；无过冲 | float/offset tween 415ms · press 240ms · enter 750 / interact 240 / exit 180 · durationMs 415 · pressScale 0.97 | 默认档；常规状态切换 |
| 无动画 | PLAIN | 线性降级；不做弹性/缓动，仅保留最小状态切换 | float/offset tween 120ms Linear · press 240ms WotaEasing · durationMs 120 · pressScale 0.98 | 降级档 / 省电 / 低端设备 / 用户偏好 |
| （系统）减少动效 | reduced | 系统无障碍偏好开启；一切 0ms 直达、按压形变停用 | 全部 0ms · pressScale 1.0 | 覆盖三档，优先级最高 |

- WotaEasing = CubicBezier(0.65, 0, 0.35, 1)（全工程唯一缓动，禁自写 easing）。
- 液态合法域：response 0.2–0.5s、dampingFraction 0.6–0.9（越界夹进域内）；Compose 换算 `stiffness = (2π / response)²`（`LiquidSpring.stiffnessOf` 为唯一实现）。
- 默认档 = FLUENT；`WotaSettings.motionMode(prefs)` 缺省/坏值回 FLUENT。
- **无动画的边界**：PLAIN = 120ms 线性（`MotionSpec.PLAIN`），**不是 0ms**；0ms 只属于系统「减少动效」(reduced)。液态专属效果在 PLAIN 直接禁用：`LiquidMerge`（animated=false, durationMs=0）、`LikeHeart`（playEffect=false）。

### 9.2 槽位 → 三档取值表（唯一真源）

| 槽位 | 液态 Q 弹 | 流畅（默认） | 无动画 | reduced | 源码 |
|---|---|---|---|---|---|
| float（alpha / scale / 归一化位移） | spring 0.32s / 0.65 | tween 415ms · WotaEasing | tween 120ms · Linear | 0ms | MotionSpec.float |
| offset（位移） | spring 0.42s / 0.80 | tween 415ms · WotaEasing | tween 120ms · Linear | 0ms | MotionSpec.offset |
| press（按压） | spring 0.20s / 0.90 | tween 240ms · WotaEasing | tween 240ms · WotaEasing | 0ms | MotionSpec.press |
| pressScale | 0.97 | 0.97 | 0.98 | 1.0 | MotionSpec.pressScale |
| durationMs | 260 | 415 | 120 | 0 | MotionSpec.durationMs |
| enter / interact / exit | 750 / 240 / 180ms · WotaEasing（三档一致） | 同左 | 同左 | 0ms | MotionSpec.enter/interact/exit |
| intSize（Dock 宽高 · 例外 #2） | 240ms · WotaEasing（三档一致） | 同左 | 同左 | 0ms | MotionSpec.intSize |

### 9.3 旧值 → 新值 对照（96/98 旧数值作废）

| 旧值（96/98） | 新值 / 归属 |
|---|---|
| 0.18s / 0.90（按压 / 行交互） | press 槽：液态 0.20s/0.90 · 流畅 240ms · 无动画 240ms |
| 0.20s / 0.88（页面级） | float 槽：液态 0.32s/0.65 · 流畅 415ms · 无动画 120ms |
| 0.42s / 0.55（三选项 液态） | 0.42s / 0.65（damping 合法域 ≥ 0.6） |
| 0.30s / 0.90（三选项 流畅） | tween 415ms · WotaEasing |
| 0ms（无动画） | tween 120ms · Linear；0ms 只属 reduced；液态专属效果 PLAIN 禁用 |
| 0.24s/0.55、0.22s/0.80、0.16s/0.86、0.14s spring 等 | 按槽位重算，见 98 v2 |
| pressScale 0.97 / 0.98 | 与源码一致（液态 0.97 / 流畅 0.97 / 无动画 0.98 / reduced 1.0） |

### 9.4 液态 Q 弹派生规则 + 形变 token

- 统一规则：**液态 Q 弹 = 同一动作骨架，改用 LIQUID 槽位 spring + 形变**（不另起一套数值）。
  - 标量/位移：按 9.2 的 float / offset 槽；
  - 形变 token：胶囊拉伸 1.5×、滑块拉伸 1.25×、字弹 1.18、按压缩放 0.97、整行挤压 0.94→1.04→1、文字上浮 8vp / 4vp。
- 逐控件「液态Q弹」取值见 98 v2（23 行，含原先缺值的 5 行）。

### 9.5 设置页「动画风格」三选项：顺序 / 文案 / 时序 / 存储

- 顺序（设计稿为准）：**液态 Q 弹 → 流畅 → 无动画**；源码 `SettingsScreen` 的 `MotionMode.values()` 顺序（PLAIN, FLUENT, LIQUID）需改为 [LIQUID, FLUENT, PLAIN]。
- 文案：`set_motion_liquid` = 液态 Q 弹；`set_motion_fluent` = **流畅（默认）**（原「Fluent（默认）」）；`set_motion_plain` = 无动画。
- 切换时序：点选某档 → **该次切换用被点选项的新档动画**（点 液态Q弹 = Jelly；点 流畅 = FLUENT；点 无动画 = PLAIN）；与 95 号「按被点选项自身风格」一致。
- 存储：`WotaSettings.KEY_MOTION = "motion_mode"`，值 `"PLAIN" | "FLUENT" | "LIQUID"`；默认 `FLUENT`；坏值回 `FLUENT`。iOS / HarmonyOS 用同一枚举字符串与默认值。
- 生效：prefs 监听，立即生效（无需重启）。

### 9.6 整应用控件三档表（99 里「是」但 98 未覆盖的）

| 控件 / 操作 | 液态 Q 弹 | 流畅（默认） | 无动画 |
|---|---|---|---|
| 弹窗展开 / 收起（HO 弹窗 · PillPopup · CurvePopup · CameraDialogs） | offset spring 0.42s/0.80 + 淡入 | tween 415ms | tween 120ms 线性 |
| 面板 / 底部 Dock 显隐、折叠展开 | offset spring 0.42s/0.80 | tween 415ms | tween 120ms 线性 |
| 录制键 / 星环 / 录制态视觉反馈 | float spring 0.32s/0.65 | tween 415ms | tween 120ms 线性 |
| 扇形工具展开（CurvePopup） | spring float 0.32s/0.65（motion.float） | FanSpring（既有） | 0ms 直切（durationMs=0） |
| Toast / 提示浮层 | float spring 0.32s/0.65 + 上移 8vp | tween 415ms + 上移 4vp | tween 120ms 线性 |
| 内容错峰入场 | float spring 0.32s/0.65 · 每行 +20ms | tween 415ms · 每行 +20ms | tween 120ms 线性 · 无错峰 |
| 按钮按压（pressScale） | 0.97 · spring 0.20s/0.90 | 0.97 · tween 240ms | 0.98 · tween 240ms |
| 相册 Pager 吸附（手势） | spring（motion.float） | PagerDefaults 默认 | PagerDefaults 默认 |
| 相册点赞（LikeHeart） | 播效果（spring float） | 播效果 | 不播（playEffect=false） |
| 液态融合（LiquidMerge） | spring（motion.float） | 415ms 预算（COMMIT_MS） | 禁用（animated=false · 0ms） |

### 9.7 档位 → 组件形态 / 手势差异（源码事实）

- `WotaSwitch`：LIQUID = 液态手势开关（轨道 64×32dp、拇指 25dp、拖动过中点即翻转、速度拉伸 ≤0.4、落位 ζ≈0.87 / stiffness 189）；FLUENT / PLAIN = Material3 Switch 原样。96 里的「开关 40×22 · r11 · 旋钮 180ms」是 Material3 设计尺寸，**不是**液态手势开关。
- `GalleryScreen`：LIQUID = Pager 吸附用 `motion.float`；其余 = `PagerDefaults` 默认。
- `CurvePopup` 扇形：LIQUID = `motion.float`；其余 = `FanSpring`。
- `LikeHeart`：PLAIN = 不播效果（`playEffect=false`）。
- `LiquidMerge`：PLAIN = `animated=false, drawWaist=false, travel=false, durationMs=0`。

### 9.8 平台语义映射总表（语义级，非实现代码）

| 原语 | 安卓（Compose） | 鸿蒙（ArkUI） | iOS（SwiftUI） |
|---|---|---|---|
| 弹簧 | `spring(dampingRatio, stiffness = (2π/response)²)` | `springMotion(response, dampingFraction, overlapDuration = 0)` | `.spring(response:dampingFraction:blendDuration: 0)` |
| 补间 + S 型缓动 | `tween(ms, CubicBezierEasing(0.65, 0, 0.35, 1))` | `animateTo({ duration: ms, curve: cubicBezierCurve(0.65, 0, 0.35, 1) })` | `.timingCurve(0.65, 0, 0.35, 1, duration: s)` |
| 线性 | `tween(ms, LinearEasing)` | `animateTo({ duration: ms, curve: Curve.Linear })` | `.linear(duration:)` |
| 无动画（PLAIN） | 直接改状态 / `tween(0)` | `animateTo({ duration: 0 })` | `withAnimation(nil)` / `UIView.performWithoutAnimation` |
| 减少动效读取 | `Settings.Global.ANIMATOR_DURATION_SCALE` 或 `TRANSITION_ANIMATION_SCALE` == 0 | 系统无障碍偏好（目标版本无对应 API 时按未开启处理） | `UIAccessibility.isReduceMotionEnabled` |
| 无限循环 | `rememberInfiniteTransition` | `animateTo({ iterations: -1, playMode: Alternate })` | `.repeatForever(autoreverses: true)` |
| 错峰 | `delay(index × 20ms)` | 逐项延时（setTimeout / 延时） | `Task.sleep` / `DispatchQueue.main.asyncAfter` |
| 数值滚动 | `AnimatedContent` | 数字 translate 动画 | `.contentTransition(.numericText())` |
| 翻牌 | `graphicsLayer { rotationX }` | `rotate` + `animateTo` | `.rotation3DEffect` |
| 描画 | `Path` + trim / PathMeasure | `Path` + `strokeDashArray` 动画 | `.trim(from:to:)` |
| 长按 | `pointerInput` + 计时 | `LongPressGesture` | `.onLongPressGesture(minimumDuration:)` |
| 磁吸 | `pointerInput` + offset spring | `onTouch` + translate | `.onHover` + `.offset` |

- 三档 → 平台：液态 = 弹簧 API；流畅 = tween + WotaEasing；无动画 = PLAIN（tween 120ms 线性 / 跳过动画）；reduced = 0ms。
- 参数换算：Compose `stiffness = (2π/response)²`；`visibilityThreshold = IntOffset.Zero`（offset 离散类型）；HarmonyOS `overlapDuration` 取 0；iOS `blendDuration` 取 0。
- 14 个代表示例逐卡映射见 `exports/anim/anim-demo.html`（每卡底部 3 行）。

### 9.9 适用边界（三档共用）

- 只作用于「位移 / 缩放 / 透明度」三类变换；不做布局参数动画（具名例外 #2：Dock 宽高 intSize，三档统一 240ms + WotaEasing，reduced → 0）。
- 颜色即时切换（#81 第 1 条：只动画 alpha 与 scale，禁动画颜色）。
- 编辑控件位置格子坐标一律不做动画（HudLayoutEditor 红线）；播放器画面放大走 if 跳变。
- 系统「减少动效」：一切 0ms 直达、按压形变停用（pressScale 1.0）。
- 源码 string note 现为「只作用于面板与按钮的位移、缩放与淡入淡出」——过窄，**需同步改为「只作用于位移、缩放与淡入淡出」**（与 99 的「是」清单一致）。
- 未提供 Provider 时按「无动画」降级（LocalMotion 默认 PLAIN）；改动画风格立即生效（prefs 监听，无需重启）。

### 9.10 无动画的按压反馈

- PLAIN 仍保留按压缩放：pressScale 0.98（`MotionSpec.pressScale`），press 动效 tween 240ms WotaEasing（不是 0ms）。
- 「无变形」仅指该控件的位移动效/形变（如 界面方向挤压、编辑控件位置整行挤压）不做，不等于按压反馈也停。
- reduced（系统减少动效）才停按压形变：pressScale 1.0、press 0ms。

### 9.11 「切换 / 操作 → 是否应用」确认状态

- 用户示例（已确认）：相册 → 播放器 打开视频 = 否（直接打开）。
- 源码依据：页面导航（NavHost 默认过渡）、参数跟手、颜色、落格、播放器放大、BrightnessRamp、intSize、系统权限、减少动效、加载转圈。
- 规范新增：弹窗展开/收起、面板/Dock、按钮按压、开关/复选/分段/文字选项、导航行/卡片、顶栏返回/标题、Toast、录制键/星环、内容错峰入场 = 是。
- 未列出的切换 / 操作默认应用当前选定模式；例外项单独标注原因。

### 9.12 验收清单（建议）

- 设置页三选项：点「液态 Q 弹」→ 胶囊 spring 0.42s/0.65 + 拉伸 1.5×；点「流畅」→ tween 415ms WotaEasing；点「无动画」→ tween 120ms Linear。
- 开关：LIQUID 档为液态手势开关（64×32、ζ≈0.87）；FLUENT/PLAIN 为 Material3 开关。
- 任一控件在 PLAIN 档无 spring/缓动（线性 120ms）；reduced 下一切 0ms、pressScale 1.0。
- 颜色不做动画；格子坐标不动画；Dock intSize 三档一致 240ms。
- 动画风格切换立即生效（prefs 监听），切换动画用「被点选项」的新档。

### 9.13 术语

- 三模式 = 液态 Q 弹（LIQUID）/ 流畅（FLUENT，默认）/ 无动画（PLAIN）。
- 源码文案「Fluent（默认）」→ 统一为「流畅（默认）」；「液态 Q 弹」统一带空格写法。
- 枚举 ↔ 中文：LIQUID ↔ 液态 Q 弹；FLUENT ↔ 流畅；PLAIN ↔ 无动画。

### 9.14 变更记录

- 2026-12-20 v2：新增本节；三档数值统一到 Motion.kt（float 0.32/0.65、offset 0.42/0.80、press 0.20/0.90、durationMs 260/415/120、pressScale 0.97/0.97/0.98、reduced 0）；「无动画」改为 120ms 线性（0ms 只属 reduced）；液态 damping 0.55 → 0.65；补 5 行液态缺值、内容错峰 / Toast 三档、整应用控件表、档位形态差异、平台映射总表、确认状态、验收清单；96/98/95 旧数值标注作废。
- 2026-12-20 v2.1：**流畅 `durationMs` 750 → 450**（float/offset tween 450ms · durationMs 450；三档一致的 enter 750 / interact 240 / exit 180 不变；液态/无动画参数与控件效果分配不变；平台映射引用同步 450）。
- 2026-12-21 v2.2：**流畅 `durationMs` 450 → 415**（float/offset tween 415ms · durationMs 415 · LiquidMerge 预算 415ms；三档一致的 enter 750 / interact 240 / exit 180 不变；液态/无动画参数与控件效果分配不变）。

### 9.15 设计 → 源码变更清单（已落地 · Android · commit `fc4423b5` · 2026-12-21）

> 状态：下表 1–8 项已由 `fc4423b5` 落地（COMMIT_MS/offset/BlockMotion/strings/注释测试；7–8 为核对项）；记录与细节见 `handoff\2026-12-21-1245-motion-v23-source-sync.md`（附录）。整界面改造另见 `handoff\2026-12-21-1415-pixso-ui-redesign.md`。

| # | 文件 / 符号 | 现状 | 目标（以 §9 为准） |
|---|---|---|---|
| 1 | `ui/anim/Motion.kt` · `MotionSpec.durationMs`（FLUENT = `WotaMotion.COMMIT_MS`） | 750 | 415 |
| 2 | `Motion.kt` · `MotionSpec.float` FLUENT（`tween(COMMIT_MS)`） | 750ms | 415ms |
| 3 | `Motion.kt` · `MotionSpec.offset` FLUENT（`tween(WotaMotion.ENTER_MS)`） | 750ms | 415ms（新增/改用 415 常量；`enter` 三档一致 750 / interact 240 / exit 180 保持不变） |
| 4 | `SettingsScreen.kt` · `BlockMotion`（L916–946）：`modes = MotionMode.values()` | 顺序 [PLAIN, FLUENT, LIQUID] | [LIQUID, FLUENT, PLAIN]（液态 Q 弹 → 流畅 → 无动画） |
| 5 | `res/values/strings_settings.xml` · `set_motion_fluent` | 「Fluent（默认）」 | 「流畅（默认）」 |
| 6 | `strings_settings.xml` · `set_motion_note` | 「只作用于面板与按钮的位移、缩放与淡入淡出」 | 「只作用于位移、缩放与淡入淡出」 |
| 7 | （核对）`WotaSwitch.kt` L82：仅 LIQUID 走 `LiquidGestureSwitch`（64×32、ζ≈0.87、stiffness 189）；FLUENT/PLAIN 为 Material3 | 与 §9.7 一致 | 无需改（设计侧补 103 号视觉稿） |
| 8 | （核对）`LiquidSpring` float 0.32/0.65、offset 0.42/0.80、press 0.20/0.90、PLAIN 120ms linear、pressScale 0.97/0.97/0.98、reduced 0 | 与 §9 一致 | 无需改 |

> 本清单只列「设计已定、源码待改」；按本轮边界不直接改源码，由实现方逐项落实并跑 `MotionHygieneTest` / `LiquidSpringMotionTest` / `LiquidSwitchWiringTest`。

### 9.16 规范 ↔ 画布 ↔ 源码索引

| 主题 | 规范条款 | 画布 | 源码 / 文件 |
|---|---|---|---|
| 三档 token 唯一真源 | §9.1–9.2 | 100 | `ui/anim/Motion.kt`（MotionMode · MotionSpec · LiquidSpring） |
| 旧值 → 新值对照 | §9.3 | 100 B | — |
| 三选项顺序 / 文案 / 时序 / 存储 | §9.5 | 100 C · 99 | `SettingsScreen.kt` L139（`KEY_MOTION="motion_mode"`）、L380–385、L916–946；`strings_settings.xml` |
| 液态派生 + 形变 token | §9.4 | 100 D · 98 | `WotaSwitch.kt`、`Motion.kt` |
| 逐控件三档 | §9.6 | 98 v2 · 102 | — |
| 平台语义映射 | §9.8 | 101 · anim-demo.html | — |
| 边界（位移/缩放/透明度、颜色即时、格子、reduced） | §9.9 | 99 二 · 100 E | `Motion.kt`、`HudLayoutEditor.kt`、#81 第 1 条 |
| 使用场景 / 例外 / 确认状态 | §9.11 | 99 | `MainActivity.kt`（NavHost）、`BrightnessRamp.kt`、`GalleryScreen.kt`、`PlayerScreen.kt`、`LiquidMerge.kt`、`LikeHeart.kt`、`WotaSwitch.kt`、`CurvePopup.kt` |
| 无动画按压反馈 | §9.10 | 98 v2 | `MotionSpec.pressScale` / `press` |
| 验收清单与基准 | §9.12 · §9.21 | 102 C · 106 | — |
| 打断 / 循环规则 | §9.20 | 106 | `Motion.kt`（`Animatable.animateTo` initialVelocity） |
| 状态 / 可及性 / 适配 | §9.22 | 105 | `Tokens.kt`（`WotaHit.min 48.dp` 等） |
| 液态手势开关形态 | §9.7 | 103 | `WotaSwitch.kt` L99+ |
| 画布总览 / 索引 / 记录 | §9.18–9.19 · §9.25 | 107 · 108 | — |
| 示例页（3+14+6 例） | §9.8 · §9.23 | `exports/anim/anim-demo.html` | — |

- 源码符号：`Motion.kt`（LiquidSpring L46–93、MotionSpec L124–234、WotaMotionProvider L257）、`Tokens.kt`（WotaMotion L283–298、WotaEasing L304）、`SettingsScreen.kt`、`WotaSwitch.kt`、`GalleryScreen.kt` L1319–1327、`CurvePopup.kt` L663、`LikeHeart.kt` L176、`LiquidMerge.kt` L87–93、`AudioSourcePanel.kt` L100。
- 动画画布 artifact：`http://127.0.0.1:3425/a/jvocrnx32f473kbs4qapykttwe/`；本地 `exports/anim/anim-demo.html`；预览 `exports/anim/anim-demo-preview.png`；GIF `exports/anim/anim-three-style.gif`。

### 9.17 变更影响矩阵（token → 受影响交付物）

| token 变更 | 要同步的位置 |
|---|---|
| 流畅 `durationMs` / float·offset tween | §9.1–9.3、§9.6、§9.12、§9.14；100、98、99、102、95、97；`anim-demo.html`（三选项 + 卡片 + 说明）；`anim-three-style.gif`；97 预览；index size |
| 液态 Q 弹 damping / float / offset / press | §9.1–9.2、§9.4；100、98、95、103；`anim-demo.html` |
| 无动画 PLAIN（120ms / pressScale 0.98） | §9.1–9.2；100、98、99、106 |
| 三选项顺序 / 文案 / KEY | §9.5；100 C、99；设置页画布（顺序已为 液态Q弹→流畅→无动画）；源码 `SettingsScreen.kt`、`strings_settings.xml`（§9.15） |
| 三档 → 平台映射 / reduced API | 101；`anim-demo.html` 卡片映射；§9.8 |
| 边界（颜色/格子/intSize） | 99 二；104/106 |

### 9.18 评审记录与变更审批

| 日期 | 版本 | 内容 | 拍板 | 执行 | 状态 |
|---|---|---|---|---|---|
| 2026-12-20 | v2 | 评审清单（K1–K5 / O / C / D / T / W）落地：数值统一 Motion.kt token；98 v2、99 确认列、100–102、§9 | 主上指示「按推荐处理」 | DSH lead | 已交付 |
| 2026-12-20 | v2.1 | 流畅 `durationMs` 750 → 450（全量同步） | 主上 | DSH lead | 已交付 |
| 2026-12-21 | v2.2 | 流畅 `durationMs` 450 → 415（全量同步；仅流畅，其余不变） | 主上 | DSH lead | 已交付 |
| 2026-12-21 | v2.3 | 本轮推荐项全量落地：§5/§6 标注取代、源码变更清单、索引、影响矩阵、打断/循环、验收基准、状态/可及性、106–108 新画布、旧画布批注、SVG 补齐、校验脚本、artifact v6 | 主上（本轮指令） | DSH lead | 已交付 |

### 9.19 交付前检查清单与复核记录

交付前逐项勾选（每次改 token 均跑）：

- [ ] 改 §9 相关条款 + 9.14 变更记录（含 owner / 生效日）
- [ ] 同步 100（token 表 / 旧新对照）与 98 / 99 / 102
- [ ] 同步 95 帧 + 97 预览 + `anim-three-style.gif` + `anim-demo.html`（三选项 / 卡面 / 映射 / ③整应用示例）
- [ ] 旧画布批注（§5/§6 已取代；9 张旧画布挂「见 §9/100」）
- [ ] 重出受影响画布 PNG 到 `exports/canvases/`，index `size` = PNG 实际尺寸
- [ ] 新画布加入 index（连续编号）+ 补 SVG
- [ ] 运行校验：`exports/tools/validate.py`（index↔PNG↔bounds）+ Pixso 端 `exports/tools/pixso_check.js`（OOB / 重叠 / 旧值扫描）
- [ ] 旧值扫描：450 / 750 / 0.55 / 0ms 等旧值仅允许出现在「历史记录 / 批注 / 对照」语境
- [ ] 重新发布 artifact 并 `open_artifact`
- [ ] 更新 9.18 评审记录 + 9.19 复核记录

复核记录：2026-12-21（v2.3）——校验脚本 PASS；OOB 0 / 重叠 0；画布帧数 108；index 108（`with_svg` 104，raster-only 4：01/13/18/23）；旧值扫描：见 §9.14 与批注语境；浏览器实测：流畅 415ms（100ms 仍在动，500ms 落位）；③ 段点「流畅」再点 Toast：100ms 中途 → 500ms 落位。

### 9.20 打断 / 连点 / 切档 / 循环规则

| 场景 | 规则 | 依据 |
|---|---|---|
| 连点同一控件 | 从当前动画状态续跑（继承速度），不重启、不排队 | `Motion.kt` L40–44；`Animatable.animateTo` 默认 `initialVelocity` |
| 动画中反向 / 换目标 | 从当前位移与速度改向（不先 `snapTo`）；液态档按当前速度续跑 | 同上 |
| 拖动中改档（设置页） | 设置即时生效；进行中的手势/拖动不中断、不换档；下一次起跑用新档 | `SettingsScreen.kt` prefs 监听 |
| 快速连续切档 | 每次点选以「被点选项」的新档起跑；上一段速度按新档参数继承（液态→流畅为 tween；流畅→液态为 spring） | §9.5 · 95 号 |
| 液态档参数域 | response 0.2–0.5s · damping 0.6–0.9；越界/NaN 夹入域内 | `LiquidSpring` L48–77 |
| 打断时颜色 | 颜色仍即时切换（不参与动画） | #81 第 1 条 |
| reduced 时 | 一切 0ms、直接渲染终态，无中间帧 | `MotionSpec.reduced` |

| 循环类 | 液态 Q 弹 | 流畅 | 无动画 | reduced |
|---|---|---|---|---|
| 权限状态呼吸 | 振幅 1.5× · 弹簧节奏 | 1.6s 循环 | 静态常亮 | 静态常亮 |
| 加载 / 缓冲转圈 | 不随档（确定性进度/循环；见 99） | 同左 | 同左 | 同左 |
| 录制态脉冲 | 弹簧节奏（float 0.32s/0.65） | tween 415ms 循环 | 静态 | 静态 |
| Toast 停留 | 2600ms 停留（其余档同；出现/消失走 §9.6） | 同左 | 同左 | 同左 |

### 9.21 验收基准与低端降级

**验收基准（流畅 tween 415ms · WotaEasing (0.65,0,0.35,1)）**：t=0 → 0.00；t=0.104s（25%）→ ≈0.07；t=0.208s（50%）→ 0.50；t=0.312s（75%）→ ≈0.93；t=0.415s → 1.00。
**液态 spring 0.32s/0.65**：峰值过冲 ≈6.8%（t≈0.21s），t=0.32s 收敛（残余 <1%）；**无动画 120ms 线性**：t=0.03 → 0.25，0.06 → 0.50，0.09 → 0.75，0.12 → 1.00；**reduced**：0ms → 终态。
- golden frames 建议：每个验收控件取上列 5 个时戳截图比对（允许 ±1 帧/±1px 抗锯齿差）。

**低端 / 省电降级（建议）**：满足任一（可用内存 ≤2GB / 系统动画缩放 ≤0.5 / 省电模式开启）且用户未显式改过动画风格（`motion_mode` 缺省）→ 自动按无动画（PLAIN）运行并关闭液态形变；用户显式选择则保留用户选择。系统「减少动效」始终最高优先（0ms / pressScale 1.0）。

### 9.22 控件状态 / 可及性 / 适配

- **状态矩阵（三档通用）**：正常 / 禁用 / 加载 / 错误 / 无权限 / 空态 —— 状态切换同样走 `float`/`alpha` 槽；`disabled` 不响应按压、不播 pressScale；错误/空态文字即时切换（颜色即时）。加载中不阻断整体，按控件级禁用按压。详见 105 号画布。
- **可及性**：命中区 ≥48vp（`WotaHit.min`）；文本对比度 ≥4.5:1（accent 文字对深底以最终合成色校验）；焦点顺序 = 返回 → 标题 → 卡片控件（左→右、上→下）→ 底部操作；TalkBack 朗读控件名 + 状态（「已授予/未授予」）；状态不单靠颜色（配文字/图标）。详见 105 号画布。
- **适配**：横屏为基准；竖屏/窄屏卡片单列；textScale ≥1.3 时行高自适应、三选项分段可换行；英文长文案允许 2 行省略。详见 105 号画布。

### 9.23 其它页面示例与换档预览

- `anim-demo.html` 新增 **③ 整应用其他页面示例**：顶部档位切换（液态 Q 弹 / 流畅 / 无动画），点卡片播放 6 例——弹窗展开（offset spring 0.42/0.80）、面板 / Dock 显隐、录制键 / 星环、Toast、内容错峰（每行 +20ms）、扇形工具展开。取值：液态 = spring（float 0.32/0.65；offset 0.42/0.80），流畅 = tween 415ms WotaEasing，无动画 = tween 120ms 线性。
- **D6 换档预览反馈评估**：不新增「点选三选项即自动播示例动画」——会干扰快速比较与误触，且属交互行为变更；保持「点选即切换、选中态迁移用新档动画」。

### 9.24 术语画布与 artifact

- 术语对照表（含 `MotionMode` 枚举 ↔ 中文名）已落 108 号画布 + §9.13；旧画布中的「Fluent」旧称已统一以「流畅」表示（枚举名 `FLUENT` 仅在代码/规范说明中出现）。
- artifact：`http://127.0.0.1:3425/a/jvocrnx32f473kbs4qapykttwe/`（动画画布，v6）；预览路径/复现命令见 §9.16。

### 9.25 画布组织（本轮落地）

- **总览导航**：107 号「画布总览 · 分区导航」（分区 A–F 与关键规范索引）。
- **命名/版本戳**：99–102 等规范画布统一加「v2.3 · 2026-12-21」版本戳；index 增 `canvasName` / `version` 字段（见 index.json）。
- **坐标网格**：95–108 统一在 x=10474 列、行距 40（见 107 说明）。
- **SVG 覆盖**：**104 / 108** 含 SVG；4 张 raster-only（01 内置相册、13 规范·提示与站位提示、18 播放器状态4态、23 设置·更新3态——Pixso 对这几张 SVG 导出返回 `Failed to get exportImage: undefined`，重试仍失败）→ index 中 `svg: null` 并列入 raster-only。
- **校验脚本**：`exports/tools/validate.py`（index ↔ PNG 尺寸 ↔ bounds）与 `exports/tools/pixso_check.js`（Pixso 端 OOB / 重叠 / 旧值扫描）。
- **过期批注**：9 张旧数值画布已加「数值已由 §9 / 100 取代」注；96 参数列已改写为槽位值；97 的 8 条新增项已改 v2 值；95 帧已按 415ms 重算重画。
