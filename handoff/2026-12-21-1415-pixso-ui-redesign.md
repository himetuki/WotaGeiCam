# Handoff：WotaGeiCam 全界面按 Pixso 最新设计改造（新会话执行手册）

- 更新时间：2026-12-21（设计规范 v2.3）
- 工作区：`E:\22600\Agent\ZCode\WotaGeiCam`
- 设计目录：`E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142`
- 当前状态：**设计侧全部就绪并冻结（Pixso 108 画布，v2.3）；源码只完成了「动效三模式 v2.3」这一项（commit `fc4423b5`）；其余整个界面改造尚未开始**。本手册就是新会话的「全界面改造任务书」。
- 阅读方式：**先读本手册**（自包含）→ 再按 §2 看规范/画布 → 再按 §4 落到源码。**不需要再追问**：§8 给出全部「待确认」项的默认处理；按默认执行即可。
- 本手册取代 2026-12-21 的《交互动效三模式 v2.3 源码同步》手册（后者已完成、降为附录：`handoff/2026-12-21-1245-motion-v23-source-sync.md`）。

> ⚠ 提醒：**本次要的是「整份 Pixso 设计（108 画布）→ 改造原有界面」，不是只做动效**。动效 v2.3 已完成，不要重做。

## 0. 一页速览（先记这 12 条）

1. **任务**：用整份 Pixso 设计（108 画布）改造现有界面——**全部画布都要用到**（主界面、27 类弹窗、状态/组件/规范、异常态、动效规范），不是只挑几张。
2. **设计真源与优先级**：`HARMONYOS_SPEC.md` **§9 动效（唯一真源）** ＞ **§0 全局视觉**（自述「优先级高于本文件其它章节与任何单张画布的局部标注」）＞ **Pixso 画布**（最具体的界面/状态/标注）＞ 规范其它章节（§1–§4/§6–§8）＞ `xplat/CROSS_PLATFORM_SPEC.md`（三端差异）＞ 旧资料（README / PORTING.md / 9 套种子 HTML / HANDOFF-PIXSO.md / `docs/ui-redesign/PHASE-0-AUDIT.md` 仅作背景）。
3. **108 画布 = 5 主界面 + 61 弹窗帧（27 类）+ 23 状态/组件/规范 + 5 异常态 + 14 动效**（§3 有逐号目录）。
4. **设计语言 = HarmonyOS Next「液态玻璃」**：玻璃 4 档（alpha/blur）+ 1vp 顶高光 + 1vp 描边、叠层 ≤2、例外清单；色板；圆角 token（2/4/6/8/12/16/24/32vp）；4vp 栅格；弹窗尺寸/内距规则；星环 / Dock（334×88）。详见 §1.3。
5. **默认目标端 = Android 主工程**（`Android/WotaGeiCamApp`；xplat 有平台差异映射）。HarmonyOS / iOS 端是否同步改造 = 待确认（默认本轮不做，§8）。
6. **已完成（不要重做）**：设计侧全部画布与规范；动效 v2.3 源码同步（`fc4423b5`：`COMMIT_MS`→415、`offset` 走 `COMMIT_MS`、`BlockMotion` 顺序、strings、注释/测试）。
7. **待完成**：除动效同步外的全部界面改造：token/玻璃/组件统一 → 4 主屏 + 录制页 → 27 类弹窗 → 状态/异常态 → 逐画布验收。事实依据：当前 Android 源码 grep 不到 `glass*` / `GlassSurface` / `WotaSpring` / `PopupMetrics` / `Modifier.blur(`（说明玻璃与新 token 尚未落地）。
8. **不改的东西**：业务逻辑 / 数据接口 / 持久化键 / 枚举串 / 位掩码 / 备份白名单；动效 §9 结论（三档语义、415ms、设置项顺序文案）；`ui-design-review-20261207-192142/` 设计侧本身。
9. **逐画布实现、逐画布验收**：每块对照画布 PNG + §0.4 五条自检；建议顺序 P0→P4（§4.3；可按主上指示调整）。
10. **待确认与默认处理**见 §8：平台范围；文档冲突（Dock 420 vs 334×88 等）；未给视觉值；未出帧状态。
11. **文档冲突已知 4 处**（§8.2）：一律以画布/§0/§9 为准并在汇报里记录，不阻塞继续做其它画布。
12. **推荐阅读顺序**：本手册 → `HARMONYOS_SPEC.md` §0/§2/§3/§9 → `xplat/CROSS_PLATFORM_SPEC.md` → `exports/canvases/` 对应画布 → 对应源码。

---

## 1. 设计意图

### 1.1 背景

- WotaGeiCam 是面向 WOTA 艺练习与临时录制的三端应用（Android / HarmonyOS / iOS）。本仓库主工程是 **Android**（`Android/WotaGeiCamApp`），另有 `HarmonyOS/WotaGeiCamOHOS`、`iOS/` 工程。
- **原有界面是旧视觉/旧组件体系**。`docs/ui-redesign/PHASE-0-AUDIT.md`（2026-12-01 审计）的结论：不是没有设计，而是「设计被复制了七遍」——同一视觉件 7 套胶囊 / 5 套图标钮 / 7 套提示条 / 5 套弹层容器，圆角两套并行标尺、50% 字面量。因此重设计方向是「先收敛成一套组件，再换皮肤」。
- 2026-12-07 ~ 12-08：设计侧完成 **WotaGeiCam 全量设计稿**（Pixso 文件；`design(review)` 提交 `a5f3169e`；后续迭代到 **108 画布**）。设计语言取自 **HarmonyOS Next 的「液态玻璃」**；画布内容逐条对照源码事实核对过（见 `audit/AUDIT-pages-popups.md`：27 类弹窗的文案/选项/状态、异常态 5 块、提示、站位、参考线、Dock、星环等）。
- 2026-12-20/21：设计侧把「交互动画三模式」规范化为 **v2.3**（`HARMONYOS_SPEC.md` §9），并同步到源码（`fc4423b5`）；同时补齐了 103–108 等规范/对照画布。
- **尚未发生的**：把这份 108 画布的设计落到 **界面实现** —— 这就是本任务（「改造原有界面」）。

### 1.2 目标

1. **把现有界面按 Pixso 设计改成最新设计**：4 个主屏（内置相册 / 内置播放器 / 设置页 / 录制页）+ 录制页 29 控件 + **27 类弹窗** + 全部状态/组件/规范 + 5 块异常态 + 动效规范（§9 已落源码，按画布验收）。
2. **全部 108 画布都要用到**：每张画布要么是「某界面/状态的视觉目标」，要么是「规范/对照/验收依据」；不能只做几张或只做动效。
3. **行为不变**：只改画面、布局、材质、控件外观与呈现；**不改**录制/播放/相册/设置/权限/站位等业务逻辑，不改数据接口、持久化键、枚举串、备份白名单。

### 1.3 关键设计决策（做实现前必须理解；理由/依据）

| # | 决策（当前真值） | 理由 / 依据 |
|---|---|---|
| U-1 | **设计语言 = 液态玻璃（Liquid Glass）**：容器（弹窗/半模态/浮层/卡片/Dock/工具轨）用玻璃；容器内控件（chip/按钮/分段/开关轨道/滑杆轨道）用同族 `glassThin`、**不得混实心填充**；更深一层不再叠玻璃（用描边/明度差） | `HARMONYOS_SPEC §0.2`、`视觉规范 · 统一口径`、`xplat/CROSS_PLATFORM_SPEC` §「液态玻璃是全界面的语义基准」 |
| U-2 | **玻璃 4 档**：`glassThin` 0.28/20vp（边缘读数底衬、工具胶囊）· `glassRegular` 0.42/32vp（控件弹窗、半模态）· `glassThick` 0.58/40vp（Dock、长文弹窗）· `glassUltra` 0.72/48vp（设置页卡片、强对比文本）。每块玻璃：**1vp 顶部高光（白 30%）+ 1vp 描边（白 20%）**；**叠层 ≤ 2**；承载 `textLo`（辅助说明）须 `glassThick` 以上；开模糊后不再叠 `backgroundColor` | `§0.2`、`§2`、`§0.4` 五条自检；画布 `规范 · HarmonyOS Tokens` / `视觉规范 · 统一口径` |
| U-3 | **不适用液态玻璃（按 HarmonyOS 原生）**：主按钮/危险按钮（强调或语义色实心 + 白字）、遮罩/分隔线/进度轨道/纯文本、相机/播放画面本身及其上的读数文字（二次模糊影响判读） | `§0.3` |
| U-4 | **色板**：brand `#1F71FF`、warning `#E84026`、alert `#ED6F21`、confirm `#64BB5C`、bg `#000000`、surface `#1A1A1A/#262626/#2E2E2E`、divider `#3A3A3A`、文本白/66%/40%；深色层级用明度差，不用投影；彩色只用于语义 | `§2.0`；宽色板只用于语义（录制/警示/确认/强调），大面积中性 |
| U-5 | **圆角 token** `2/4/6/8/12/16/24/32vp`（即 2/4/6/8/12/16/24/32vp）；弹窗与半模态用 **32vp**；**间距 4vp 栅格**；弹窗内边距 20vp、分区间距 24vp、行高 48vp（紧凑 40vp）、尖角距触发控件 8vp | `§0.1`、`§1`、`§3`、`§0.4`；**不另立命名**（不自造「卡片圆角 20」等） |
| U-6 | **弹窗尺寸**：录制页弹窗 320–380vp（尽量窄、少遮取景器）；播放页 360–420vp（避开画面中心）；相册/设置 400–560vp；半模态最小 320vp、最大屏短边 90%；大屏可退化 Popup，默认宽 400vp | `§3`、`§1`、`xplat` §2；具体每类弹窗的 宽×高 见各自画布 |
| U-7 | **星环 / 录制键**：录制键 = 行星（内圆 rec 红、外环 accent 橙）；环 = 录制进度/缓冲；环外扩散 = 起录确认只播 1 次 420ms、不循环；环最多 2 层；画布 `22 录制键 · 行星环动画帧` 有逐帧；**Dock = 334×88**、圆角 45、内边距 22、侧槽 64×48、三段间距 37、材质玻璃、底 0.55 + 描边白 49%（**以画布 & xplat 为准；§4 的 420 是旧稿，见 §8.2**） | `§4`、`§0`、`录制页 · HarmonyOS 液态玻璃` 画布、`三端适配` 画布、`xplat` §2 |
| U-8 | **动效三模式 v2.3 已定并已落源码（`fc4423b5`）**：液态 Q 弹 / 流畅（默认）/ 无动画；`流畅 durationMs = 415ms`；三选项顺序/文案/存储已改。**本轮不改动效结论、不重做该提交**；只需按画布/§9 核对验收 | `§9`（唯一真源）；`handoff/2026-12-21-1245-motion-v23-source-sync.md`（附录：已完成记录） |
| U-9 | **画布内容 = 逐条对照源码核对过的界面事实**（27 类弹窗的选项/文案/状态、异常态 5 块、提示 6 种、站位 4 色、参考线 11 项含水平线、Dock 等）；实现按画布，**不要凭印象新增/改写文案**；画布文案取自 `strings_*` 原意 | `audit/AUDIT-pages-popups.md`（十五~十七节逐轮核对）；`HARMONYOS_SPEC §6/§7/§8` |
| U-10 | **三端共用、平台差异按 xplat**；本轮**默认只改 Android**（原因：主工程 + PHASE-0 审计/设计均为 Android；`HANDOFF-PIXSO.md` 把三端样例排在安卓端之后，待主上指令） | `xplat/CROSS_PLATFORM_SPEC.md`（三端映射表：Android `Modifier.blur` API31+ 否则 0.72 实底回退；HarmonyOS `backgroundBlurStyle`；iOS `.glassEffect`） |
| U-11 | **可配置默认值**：规范/画布未给出的数值（如弹窗宽度上限、β 滑杆视觉刻度、模型目录文本样式、全屏档排位）以「可配置默认值」标注，不写死；参考设计侧 `harmonyos/kt/GlassTokens.kt`、`xplat/kt/PlatformTokens.kt`、`xplat/kt/GlassSurface.kt`（参考实现，不在构建内） | `§1` 末、`§6` 末、`audit` §六/§七「未明确处」 |
| U-12 | **逐画布实现与验收**（按画布为单位推进；完成一块对照一块）；推荐先收敛组件再换皮肤（PHASE-0 结论），不要在世界各处散改颜色 | `PHASE-0-AUDIT` §6.1「先合组件，再换皮肤」；本手册 §4.3 |

---

## 2. 怎么看设计（入口与规范结构，只读）

| 入口 | 路径 / 方式 | 说明 |
|---|---|---|
| **总规范** | `ui-design-review-20261207-192142\harmonyos\HARMONYOS_SPEC.md`（约 485 行） | §0 全局视觉（最高优先）· §1 官方口径 · §2 液态玻璃分层/色板 · §3 弹窗尺寸 · §4 星环 · §5/§6 动效旧表与弹窗内控件（旧动效值已标作废）· §6 提示类控件（Toast / AI 站位）· §7 参考线能力分工 · §8 与既有实现对应（历史口径）· **§9 动效三模式 v2.3（唯一真源）** |
| **三端差异** | `ui-design-review-20261207-192142\xplat\CROSS_PLATFORM_SPEC.md` | 三端映射总表、共用数值（Dock 334×88 等）、平台差异（Android 模糊回退等）；**其 §2 动效与错峰为旧数值，以 §9 为准** |
| **画布 PNG（108 张，2×）** | `ui-design-review-20261207-192142\exports\canvases\<name>.png` | 文件名 = `index.json` 的 `name` + `.png`；2× 导出 |
| **画布索引** | `ui-design-review-20261207-192142\exports\backup\index.json` | 108 条：`order / name / png / svg / size / canvasName / version / updated`；`count 108`、`with_svg 104` |
| **Pixso 实时画布（只读）** | Pixso MCP：先 `mcp__Pixso-MCP__get_mcp_server_info`；再 `eval_script` 读 `pixso.currentPage.children`（108 个 `FRAME`，按 `f.name` 找，**id 可能变**）；`get_screenshot(guid)` / `get_export_image` 看单张 | 规范列 x=10474、y 10205 起行距 40（§9 系列 14 张）；其余画布在 A–F 区（总览见画布 `107`）；**不要改 Pixso 画布**（设计侧冻结） |
| **规范参考 token 代码** | `ui-design-review-20261207-192142\harmonyos\kt\*.kt`（13 个：GlassTokens / PopupScaffold / HudDock / HudHints / RefLineCatalog / RecordingPopupCatalog / PlayerPopupCatalog / MotionSpec / RingPalette / HosPalette / ColorWheel / SourceEnums / PaperScreens）· `xplat\kt\PlatformTokens.kt`、`xplat\kt\GlassSurface.kt`（Android Compose 玻璃实现，含模糊回退） | 设计侧可配置默认值/参考实现；**不在构建内**，不直接编译；Android 实际 token 落 `ui/design/Tokens.kt` 等 |
| **审计（源码事实核对）** | `ui-design-review-20261207-192142\audit\AUDIT-pages-popups.md` | 17 节：逐弹窗/页面「原状 / 源码事实 / 处理」、异常态 5 块覆盖、源码未明确处（待办）——实现前必查约对应画布 |
| **旧界面审计（背景）** | `docs\ui-redesign\PHASE-0-AUDIT.md`（2026-12-01，main@ef05e6e；非当前基线） | 旧界面问题与六屏结构、「先合组件再换皮肤」建议；只作背景，不保证与当前源码/设计一致 |
| **动效示例页** | `exports\anim\anim-demo.html`；artifact `http://127.0.0.1:3425/a/jvocrnx32f473kbs4qapykttwe/` | 只读参考（三选项 + 14 卡 + ③ 6 例） |
| **旧资料（不要按它实现）** | 设计目录 `README.md`、`PORTING.md`、`cinema/hardware/industrial-seed-*.html`（9 套种子语言）、`HANDOFF-PIXSO.md`（2026-12-08，85 画布时点） | 早期「9 套语言审阅」/旧交接；已被 Pixso 108 画布 + HARMONYOS_SPEC 取代（仅背景） |

> 注：设计目录里 `WotaGeiCam-Pixso设计文件202612082323.pix` 是 2026-12-08 的旧快照，**不是 v2.3**；看设计以 Pixso 实时画布 / `exports/` / `HARMONYOS_SPEC.md` 为准。

---

## 3. 108 画布总目录（全部都要用）

编号 = `exports/backup/index.json` 的 `order`（01–108）。`→` 后是实现落点的源码线索（详见 §4.1）。

### 3.1 主界面（5 张）

| 号 | 画布 | 内容/要点 | 源码落点（线索） |
|---|---|---|---|
| 01 | 内置相册 · HarmonyOS | 相册主界面：顶栏玻璃 + 页签下划线 + 4 列网格 + 多选条（状态 4 态见 17；标签见 25；折叠 Dock 见 88/89） | `media/GalleryScreen.kt` |
| 02 | 内置播放器 · HarmonyOS | 播放器主界面：顶栏玻璃 64 + 浮动控制卡 + 底部控制行（帧后退/播放/帧步进/fps/A/B/循环/清除/单视频循环/倍速/镜像/音轨/剪辑/光弧修复；状态 18；Dock 见 88/89） | `player/PlayerScreen.kt`、`player/PlayerChrome.kt`、`player/CompareScreen.kt` |
| 03 | 设置页 · HarmonyOS | 设置页：两栏卡片（左 7 组 / 右 6 组）+ 分区 + 控件（含动画风格三选项；拖拽编辑 91/92；更新 23、诊断 24、标签 25） | `ui/SettingsScreen.kt`、`ui/SettingsLayout.kt`、`ui/HudLayoutEditor.kt`、`ui/dialog/BtSpeakerPanel.kt` |
| 05 | 录制页 · HarmonyOS 液态玻璃 | 录制主界面（HUD）：顶栏 6 / 左轨 7 / 右轨 7 / 读数 6 / Dock 3 = **29 控件**（见 06）；**Dock 334×88**；含取景、参考线、水平仪、站位线、提示、星环等 | `ui/CameraScreen.kt`、`ui/HudLayer.kt`、`ui/HudLayout.kt`、`ui/CameraPills.kt`、`ui/widget/CameraSurface.kt`、`ui/widget/RefLineOverlay.kt`、`ui/widget/AttitudeMeter.kt`、`ui/widget/MarkerLineOverlay.kt` |
| 06 | 录制页控件总表 | 29 控件清单/定位/规格总表（顶栏 6 / 左轨 7 / 右轨 7 / 读数 6 / Dock 3） | 同上（对照一页） |

### 3.2 弹窗：27 类（61 帧；HO = 录制页侧 21 类，HP = 相册/播放侧 6 类）

**HP（相册/播放侧 6 类，14 帧）**

| 号 | 弹窗 | 状态帧 | 备注 |
|---|---|---|---|
| 07,08 | HP · 分类标签 | 状态 0 / 1 | 标签是用户数据（空态「还没有自定义标签」）；`media/` `MediaTagDialog` |
| 09,10 | HP · 彻底删除 | 状态 0 / 1 | 标题/正文按 `gallery_purge_*` 原文 |
| 28,29 | HP · 选择音轨 | 状态 0 / 1 | 环境音/内录、同步音轨状态、自动校准/手动同步、偏移、导出音轨 |
| 30,31 | HP · 光弧修复 | 状态 0 / 1 | 目标帧率/取亮/门槛/GPU/CPU；L5 合成弧；按钮「开始修复」 |
| 66,67 | HP · 播放倍速 | 状态 0 / 1 | 纵向档位列表，点选即生效 |
| 72,73,74,75 | HP · 剪辑导出 | 状态 0 / 1 / 2 / 3 | 4 态：未圈 A/B、无损、后渲染、导出中；按钮「导出到媒体库」 |

**HO（录制页侧 21 类，47 帧）**

| 号 | 弹窗 | 状态帧 | 备注 |
|---|---|---|---|
| 20,21,94 | HO · 站位提示 | 状态 0 / 1 / 2 | AI 站位（full 专属；lite 走 StanceFeature 桩）；顶栏圆钮「站位提示」与「站位线」独立 |
| 32,33 | HO · 感光度 | 0 / 1 | 曝光模式三档 + ISO 刻度滑杆（自动档置灰） |
| 34,35 | HO · 曝光补偿 | 0 / 1 | 曝光模式 + EV 滑杆（仅自动曝光可调） |
| 36,37 | HO · 白平衡 | 0 / 1 | 9 档预设 + 色温/色调 + 兜底说明 |
| 38,39 | HO · 变焦 | 0 / 1 | 单滑杆 + 双指说明（无快捷 chip） |
| 40,41 | HO · 码率 | 0 / 1 | 5 档 3 列 + 只读说明 |
| 42,43 | HO · 存储空间 | 0 / 1 | 可用空间 + 当前码率可录时长 + 5 档码率 + 估算说明 |
| 44,45 | HO · 参考线 | 0 / 1 | 全选/清空 + **11 项**多选（含水平线；与设置页参考线 10 项不同：弹窗不剔 `HORIZON_LINE`） |
| 46,47 | HO · 对焦 | 0 / 1 | 4 档 + 屈光度（仅手动）+ 两枚底部选项（中心点按对焦/锁定对焦）+ 三条说明 |
| 48,49 | HO · 色调 | 0 / 1 | 4 滑杆 + 归零 + DIRECT 不可用说明 |
| 50,51 | HO · 闪光灯 | 0 / 1 | 4 档 + 录制只读 / 能力不可选说明 |
| 52,53 | HO · 防抖 | 0 / 1 | 4 档 + 说明 |
| 54,55 | HO · 降噪 | 0 / 1 | 音频（关/系统）先、画面（关/HAL 快/HAL 高/GPU 双边）后 + 三条说明 |
| 56,57 | HO · 镜头 | 0 / 1 | 候选行（等效焦距 + 视场角、使用中、录制只读） |
| 58,59 | HO · 快门速度 | 0 / 1 | 曝光模式三档 + 刻度滑杆 + 微调；仅强制档露自动微调 |
| 60,61 + 78 | HO · 屏幕监看 | 0 / 1 + DIRECT | 斑马纹（阈值+密度）与峰值（强度+颜色 5 色 chips）互斥；含「只上屏/需 GPU」说明 |
| 62,63 | HO · 音频（音源管理） | 0 / 1 | 页签：音源（捕获设备内音频/默认环境音/采集状态）· 蓝牙；失败回退环境音；`AudioSourcePanel`/`BtSpeakerPanel` |
| 64,65 | HO · RGB 曲线 | 0 / 1 | 通道 白/红/绿/蓝 + 画布 + 读出行「入 N · 出 N」+ 全部复位 |
| 68,69 + 76 + 86 | HO · 光晕 | 0 / 1 + DIRECT + 状态3（纹理夹取） | 录制只读→说明→开关→阈值→软边/宽度/增益/叠加/频率/混合→颜色→色盘→状态行；状态3 用 `cam_glow_clamped` 原文 |
| 70,71 + 77 | HO · 残影 | 0 / 1 + DIRECT | 开关→进成片→合成模式/说明→光弧倍数 2/3/4/6/8/10→拖尾颜色五模式→色盘→容差→阈值→强度→状态行 |
| 79,80 | HO · 分辨率 & 帧率 | 0 / 1 | 分辨率 2 列（含运行时推导全屏档）+ 本机支持范围 + 帧率 FpsChoices（※ 近似档）+ 抽帧转换 + 并入门槛 + 预览分辨率 `DisplayScale.ALL` 整段 + 两行说明 |

> 弹窗专项：**3 个运行期异常态未单独出帧**（`cam_glow_broken`「Glow 已停用」、`cam_glow_clamped` 已进 86、`cam_echo_broken`「残影已停用」——文案在 `audit` §十六/十七；其中 glow_broken/echo_broken 已含在 `83 异常态 · 设置/能力缺失/运行期停用` 画布）；**逐选项展开状态只画了每类 2 态（部分 3–4 态）**；`audit` §十/§十二 提到若要每选项单列需再扩 50–70 帧（未做）。

### 3.3 状态 / 组件 / 规范（23 张）

| 号 | 画布 | 内容/用途 | 源码落点（线索） |
|---|---|---|---|
| 04 | 规范 · HarmonyOS Tokens | 材质 4 档/圆角 9 档/字阶/间距/弹窗尺寸/星环（**其中动效旧值已标「由 §9 取代」**） | `ui/design/Tokens.kt` |
| 11 | 三端适配 · Cross-platform | 三端映射（玻璃/弹窗/圆角/动效/返回/安全区）+ 共用数值 | `xplat/CROSS_PLATFORM_SPEC.md` |
| 12 | 参考线参数 | 参考线 10 项参数/默认（设置页口径） | `ui/widget/RefLineOverlay.kt` / `SettingsScreen` |
| 13 | 规范 · 提示与站位提示 | Toast 规格 + AI 站位提示内容逐项（总开关/β/人数/轮询/GPU-NPU/预处理/模型目录/版本/fallbackTip） | `ui/design/Widgets.kt`（Toast）、`stance/StancePopup.kt`、`stance/StanceUi.kt` |
| 14 | 提示态 · 录制页 6 种 | 6 条 Toast 原文（近似帧率/能力受限/直连渲染/相机被收回/环境音中断/存储已满） | `ui/HudLayer.kt` / `CameraScreen.kt` / `ui/design/Widgets.kt` |
| 15 | 水平俯仰指示仪 · 图形态 / 数值态 | 水平仪：图形态（圆形气泡+俯仰刻度带）与数值态两行等宽数值 | `ui/widget/AttitudeMeter.kt`、`ui/HudLayer.kt` |
| 16 | 参考线 · 10 选项全态 | 参考线 10 项（剔除水平线）全态/图标 | `ui/widget/RefLineOverlay.kt` |
| 17 | 相册状态 · 4 态 | 空态 / 回收站空 / 读取失败 / 权限受限横幅 | `media/GalleryScreen.kt` |
| 18 | 播放器状态 · 4 态 | 顶栏收起后拉出钮、播放失败、导出/修复中进度等 | `player/PlayerScreen.kt`、`player/PlayerChrome.kt` |
| 19 | 号位叠加 · 4 态 | AI 站位判定输出（框 +「N号 往左/往右/完成」/缺人外廓；绿/红/蓝/灰） | `stance/StanceOverlay.kt`（full）、`stance/StanceUi.kt` |
| 22 | 录制键 · 行星环动画帧 | 行星环逐帧（环 88/行星 52/环宽 3/缺口 24°；扩散 1 次 420ms） | `ui/CameraScreen.kt` / `HudLayer.kt`（录制键绘制） |
| 23 | 设置 · 更新（3 态） | 更新检查 3 态（宽 360·圆角 32·玻璃底；含 5 类异常 + 7 类安装拒绝原因见 82） | `ui/SettingsScreen.kt`（更新分区） |
| 24 | 设置 · 诊断日志 | 日志开关/详细/占用/清除等（与 `diag_*` 文案一致） | `ui/SettingsScreen.kt` |
| 25 | 设置 · 标签管理 | 分类标签管理 | `media/MediaTagDialog` / `SettingsScreen`（标签管理） |
| 26 | 录制页 · 分屏对照 | 分屏对比入口/状态（实验功能门控） | `ui/CameraScreen.kt` / `HudLayer.kt` |
| 27 | 录制页 · 站位线浮层 | 站位线浮层（线数/间距/颜色；线数不持久化） | `ui/widget/MarkerLineOverlay.kt`、`HudLayer.kt` |
| 87 | 工具胶囊 · 三种主题 | 胶囊统一 96×40 / 圆角 20 / 描边 1vp；三种主题只改效果不改布局 | `ui/HudLayer.kt`（工具胶囊） |
| 88 | 内置播放器 · 折叠 Dock 设计规范 | 播放页折叠 Dock 规范 | `player/PlayerScreen.kt` / `PlayerChrome.kt` |
| 89 | 内置播放器 · 折叠 Dock 动效帧 | 折叠/展开动效帧 | 同上 |
| 90 | 水平俯仰仪-数值版 | 数值态（101×123 小画布） | `ui/widget/AttitudeMeter.kt` |
| 91 | 设置页 · 拖拽控件 | 设置页/编辑控件位置拖拽态 | `ui/HudLayoutEditor.kt` |
| 92 | 设置页 · 拖拽控件设计规范 | 拖拽规范 | `ui/HudLayoutEditor.kt` |
| 93 | 视觉规范 · 统一口径 | 全局视觉口径（圆角/间距/玻璃/例外/自检） | 对应 `HARMONYOS_SPEC §0` |

### 3.4 异常态（5 张）

| 号 | 画布 | 覆盖 |
|---|---|---|
| 81 | 异常态 · 规范与播放器 | 四级承载规格（Toast/Banner/InlineNote/FullState）；播放失败/视频不存在/修复失败/无需修复/已在跑/待发布/同步三类 |
| 82 | 异常态 · 内录/导出/更新/相册/录制 | 内录 5 态；剪辑导出异常；更新 5 异常 + 7 类安装拒绝；相册权限/空回收站/两项失败；录制 6 条 Toast |
| 83 | 异常态 · 设置/能力缺失/运行期停用 | 日志 5 条失败回执；7 项能力缺失；6 项运行期停用与降级；站位 fallbackTip |
| 84 | 异常态 · 相机与录制中断 | 无相机权限整页；6 条中断/降级 Toast |
| 85 | 异常态 · 音轨缺失与进行中 | 4 条音轨缺失 Toast；3 个进行中 Banner |

> 设计规则（各异常态画布页脚）：红色只给失败/中断，橙色给缺失与降级，蓝色给进行中与信息；置灰≠消失；每条异常回答「发生了什么 + 下一步」。

### 3.5 动效规范与对照（14 张，95–108）

| 号 | 画布 | 用途 |
|---|---|---|
| 95 | 设置页 · 动画风格三选项 · 交互触发帧 | 三选项触发帧（已按 v2.2 重算：液态 spring 0.42/0.65 · 流畅 415ms WotaEasing · 无动画 120ms 线性） |
| 96 | 设置页 · 全画布控件交互动效规范 | 21 行控件交互语义（参数列已槽位化） |
| 97 | 设置页 · 动画画布（带动画的 canvas 展示） | 14 卡预览 + 操作说明 + artifact 地址 |
| 98 | 设置页 · 三模式动效对照清单 | 23 行 × 三档（21 控件 + 内容错峰 + Toast），逐控件效果分配 |
| 99 | 整应用 · 动画风格三模式规范 | 三档定义/边界 + 21 行「是否应用」+ 确认列 |
| 100 | 动效 · 三档 Token 唯一真源 | 槽位→三档 token 表、旧→新对照、三选项规则、液态派生、无动画边界 |
| 101 | 动效 · 平台语义映射总表 | 12 原语 × 三端 + 换算 + reduced API |
| 102 | 动效 · 整应用控件三档表 + 档位形态差异 | 整应用控件 10 行 + 形态差异 6 条 + 验收 5 条 |
| 103 | 开关 · 液态手势开关（LIQUID）与档位形态差异 | 液态手势开关几何/两态/手势物理；三档开关对照 |
| 104 | 动效 · 三档静态对照板 | 开关/复选/分段/导航行 × 三档 × 4 帧 |
| 105 | 控件状态矩阵 + 可及性 / 适配标注 | 6 状态 + 可及性 6 条 + 适配 4 条 + 48vp 图示 |
| 106 | 动效 · 打断 / 循环 / 验收基准 / 降级 | 打断 7 条、循环 4 行、验收基准、低端降级建议、D6 评估 |
| 107 | 画布总览 · 分区导航 | 分区表 + 规范列目录 |
| 108 | 规范索引 · 评审记录 · 交付检查 | 规范↔画布↔源码索引、源码清单、评审记录、检查/复核、术语 |

> 动效 v2.3 的源码结论**已完成**（`fc4423b5`，见附录）；本轮对这些画布只做「按画布核对/验收」，**不改结论**。

**计数核对**：主界面 5（01/02/03/05/06）＋ 弹窗 61 帧（HP 14 + HO 47，27 类）＋ 状态/组件/规范 23 ＋ 异常态 5 ＋ 动效 14 ＝ **108**。

---

## 4. 界面改造任务（范围、落点、顺序、验收）

### 4.1 源码落点（按画布组；均为 `Android/WotaGeiCamApp/app/src/main/java/com/wotagei/cam/` 下）

| 画布组 | 主要源码文件 |
|---|---|
| 设计 token / 玻璃 / 通用组件 | `ui/design/Tokens.kt`（`WotaColor/WotaType/WotaSpace/WotaShape/WotaStroke/WotaMotion/WotaHit/WotaEasing`；**当前无 glass* 层**）· `ui/design/Widgets.kt`（通用组件，40KB）· `ui/design/PillPopup.kt`（弹层）· `ui/design/SheetSpec.kt`（弹窗规格）· `ui/design/WotaSwitch.kt` · `ui/design/LikeHeart.kt` · `ui/design/SwitchGestureState.kt` · `ui/widget/ParamSlider.kt`（`TierPicker`/滑杆）· `ui/widget/SliderLadder.kt` · `ui/widget/SliderSnap.kt` · `ui/widget/AudioChip.kt` |
| 录制页 + HUD（05/06 + 14/15/16/19/22/26/27/87 + 全部 HO 弹窗宿主） | `ui/CameraScreen.kt`（约 300KB，最大文件）· `ui/HudLayer.kt`（约 142KB，HUD）· `ui/HudLayout.kt` · `ui/HudMetrics.kt` · `ui/HudPageGrid.kt` · `ui/CameraPills.kt`（约 99KB；**19 个参数浮层经 `PillHost` 单一宿主**）· `ui/widget/CameraSurface.kt` · `ui/widget/RefLineOverlay.kt` · `ui/widget/AttitudeMeter.kt` · `ui/widget/MarkerLineOverlay.kt` |
| 设置页（03 + 23/24/25/91/92 + 95–108 对应项） | `ui/SettingsScreen.kt`（约 126KB）· `ui/SettingsLayout.kt` · `ui/HudLayoutEditor.kt`（约 80KB，编辑控件位置/拖拽）· `ui/dialog/BtSpeakerPanel.kt`（蓝牙音箱） |
| 相册（01 + 17 + 07/08/09/10 + 25） | `media/GalleryScreen.kt`（另 `media/MediaTag.kt`、`MediaActions.kt` 等） |
| 播放器 / 对比（02 + 18 + 28–31/66/67/72–75 + 88/89） | `player/PlayerScreen.kt` · `player/PlayerChrome.kt` · `player/CompareScreen.kt` |
| 弹窗（27 类） | `ui/dialog/CameraDialogs.kt` · `ui/dialog/CurvePopup.kt`（约 50KB）· `ui/dialog/AudioSourcePanel.kt` · `ui/dialog/BtSpeakerPanel.kt` · `ui/dialog/MediaAccessDialog.kt` · `ui/CameraPills.kt`（各参数浮层）· `ui/design/PillPopup.kt` · `ui/design/SheetSpec.kt` · `player/PlayerScreen.kt`（播放侧弹窗） |
| 站位（20/21/94/19 + 13/27） | `stance/StanceUi.kt`（main；lite 桩 `stance/StanceFeature.kt`）· `src/full/java/.../stance/StancePopup.kt` · `StanceOverlay.kt` |
| 提示 / 异常态（81–85 + 14） | `ui/RecordResultNotice.kt` · `ui/design/Widgets.kt`（Toast 等）· `ui/HudLayer.kt` · `player/PlayerChrome.kt` / `PlayerScreen.kt` · `ui/SettingsScreen.kt`（更新/诊断回执）· `ui/CameraScreen.kt`（录制 Toast）等（**具体页面状态块，按画布文案在源码 grep 文案资源定位**） |
| 动效（95–108） | `ui/anim/Motion.kt`（`MotionMode`/`MotionSpec`/`LiquidSpring`）· `ui/design/Tokens.kt`（`WotaMotion`/`WotaEasing`）· `ui/design/WotaSwitch.kt` · `ui/anim/LiquidMerge.kt` · `ui/design/LikeHeart.kt` · `media/GalleryScreen.kt` · `ui/dialog/CurvePopup.kt` · `ui/SettingsScreen.kt` |

补充：**资源文案在 `app/src/main/res/values/strings_*.xml`**（`strings_settings` / `strings_camera` / `strings_player` / `strings_gallery` …）；设计文案多为源码原文，实现时按画布对应资源。

### 4.2 当前源码基础与缺口（改造的起点）

- **已有**：`ui/design/Tokens.kt` 的 `WotaColor` / `WotaType` / `WotaSpace` / `WotaShape` / `WotaStroke` / `WotaMotion` / `WotaHit` / `WotaEasing`；`ui/anim/Motion.kt` 三档动效（v2.3 已同步）；`ui/design/` 的 `PillPopup` / `SheetSpec` / `Widgets` / `WotaSwitch` / `LikeHeart`；19 个参数浮层统一 `PillHost`（`CameraPills.kt`）；6 屏文件见 §4.1。
- **缺口（grep 证据，2026-12-21）**：源码中**没有** `glassThin/glassRegular/glassThick/glassUltra`、`GlassSurface`、`WotaSpring`、`PopupMetrics`、`Modifier.blur(` 等；即**液态玻璃材质层、glass 色板/alpha/blur token、统一弹窗宽度/内距常量都还没落**。
- **旧界面结构问题（PHASE-0 审计，作背景）**：同一视觉件多套实现（胶囊 7 套 / 图标钮 5 套 / 提示条 7 套 / 弹层容器 5 套）、两套圆角标尺且 50% 字面量、层级只有半透明+1dp 高光。→ 先合组件、再换皮肤。
- **设计侧参考实现**（只读参考，**不在构建路径**，不要原样当已编译文件塞进 main）：`harmonyos/kt/GlassTokens.kt`（`Glass` 四档 alpha/blur、`HosRadius` 9 档、`PopupMetrics`/`Popups` 尺寸与内距、`RingSpec`、`HosType`、`HosInk`；package `com.wotagei.cam.ui.design.hos`）、`PopupScaffold.kt`、`HudDock.kt`、`HudHints.kt`、`RefLineCatalog.kt`、`RecordingPopupCatalog.kt`、`PlayerPopupCatalog.kt`、`MotionSpec.kt`、`RingPalette.kt`、`HosPalette.kt`、`ColorWheel.kt`、`SourceEnums.kt`、`PaperScreens.kt`；`xplat/kt/PlatformTokens.kt`（`XGlass`/`XRadius` 等三端共用令牌）、`xplat/kt/GlassSurface.kt`（`Modifier.xGlassSurface`：API31+ `Modifier.blur`、否则 `fallbackAlpha` 实底 + 1dp 边 + 顶部 1dp 高光；`xGlassShouldDegrade(layer)` 叠层守卫；package `...design.xplat`）、`xplat/arkts/GlassDock.ets`、`xplat/swift/GlassDock.swift`。可借鉴其 token 命名/默认值与实现思路，**落点仍是 main 的 `ui/design/Tokens.kt`（或新建同包文件）**；个别值以规范/画布为准（见 §8.2）。

### 4.3 建议落地顺序（P0 → P4；可按主上指示/按画布调整）

> 原则：**逐画布实现 → 逐画布验收**；先收敛组件再换皮肤；每阶段结束跑回归测试并汇报（证据分级：源码 / JVM 测试 / 编译 / 真机）。

- **P0 基础（设计系统）**：落 `Tokens.kt` 液态玻璃（4 档 alpha/blur、1vp 高光/描边、玻璃层数上限、玻璃例外）、色板、圆角 token（对齐 §0）、间距、弹窗尺寸/内距常量；实现 Android 玻璃（`Modifier.blur` API 31+ / 低版本 0.72 实底回退，见 xplat）；收敛重复组件（胶囊/图标钮/提示条/弹层容器/开关/滑杆/复选/分段/色环/Toast/弹窗壳）；对照画布 `04`、`11`、`93`、`13`、`87`。
- **P1 主界面**：`05` 录制页（HUD 29 控件 + Dock + 星环 + 参考线 + 水平仪 + 站位线 + 工具胶囊等）→ `06` 控件总表；`03` 设置页（两栏卡片、控件、拖拽 91/92、二级 23/24/25）；`01` 相册；`02` 播放器（含折叠 Dock 88/89）；对照 `14/15/16/19/22/26/27/87/88/89/90`。
- **P2 弹窗（27 类）**：HP 6 类 → HO 21 类（逐类对照 `07–10, 20/21/94, 28–80, 83/86, 94` 等），落实 §3.2 表中的要点（选项/文案/状态/宽高/玻璃/圆角 32）。
- **P3 状态与异常态**：`17`（相册 4 态）、`18`（播放器 4 态）、`23/24/25`、`81–85` 异常态 5 块、`13/14` 提示类、`19` 号位叠加。
- **P4 动效验收**：对照 `95–108` 验收三档动效（含 `103` 液态手势开关、`104` 静态对照板、`105` 状态/可及性/适配、`106` 打断/循环/验收基准）；**`fc4423b5` 已完成的部分不要改**；未拍板项（D4 低端降级、golden frames、自动预览）不做。

### 4.4 验收标准（逐画布 + 全局）

**逐画布验收（每张界面/状态画布）**
- [ ] 该画布上的**文案、选项、状态、数值、颜色、圆角、尺寸、间距、玻璃层级**与实现的界面一致（对照 2× PNG；可用截图对照）
- [ ] 画布中列出的全部状态（状态 0/1/2/3、DIRECT、4 态、6 种等）在实现里可达并有对应 UI
- [ ] 画布上「不适用玻璃」/材料/例外符合 §0.3、§0.4 五条自检
- [ ] 对应的内容/选项/文案与 `audit/AUDIT-pages-popups.md`（源码事实）不矛盾；未新增画布之外的自造文案

**全局**
- [ ] 108 画布全部被覆盖（实现或已验收的规范对照）；给出逐画布状态表（已完成/待确认）
- [ ] §0.4 五条自检全过：圆角 token / 4vp 栅格 / 玻璃 ≤2 层+高光描边 / 容器内控件同材质族 / textLo ≥ glassThick
- [ ] 触控 ≥48vp（`WotaHit.min`）；文本对比度按既有审计（≥4.5:1 正文）不降
- [ ] 行为不变：录制/播放/相册/设置/权限/站位逻辑与数据接口、键名、枚举串、位掩码、备份白名单未改（`Android/AGENT_GUIDE.md` 铁律）
- [ ] 动效三模式 v2.3 保持：三选项顺序/文案/415ms/三档语义/边界；`enter/interact/exit` 750/240/180、intSize 240 三档一致
- [ ] 构建与测试：`Android/WotaGeiCamApp` 下 `bash ./gradlew :app:testFullDebugUnitTest :app:testLiteDebugUnitTest` 全绿；`bash ./gradlew :app:assembleFullDebug :app:assembleLiteDebug` 成功（PowerShell 用 `./gradlew.bat`；命令见 `Android/AGENT_GUIDE.md` §5.1）
- [ ] 回归守卫（`*GuardTest`、`MotionHygieneTest`、`LiquidSwitchWiringTest`、`LikeBurstTest` 等）不删判据、通过
- [ ] 证据分级如实汇报（源码证明 / JVM / 编译 / 真机未验就写未验）

---

## 5. 已完成 vs 待完成

| 项 | 状态 |
|---|---|
| 设计侧 108 画布 + `HARMONYOS_SPEC.md`（v2.3）+ 规范参考 kt（`harmonyos/kt`、`xplat`） | **已完成并冻结**（不改） |
| 设计画布导出/索引：`exports/canvases` 108 PNG、`backup-svg` 104（raster-only 01/13/18/23）、`index.json`（108 条、v2.3）、`exports/tools/` | **已完成** |
| 动效三模式 v2.3 源码同步（commit `fc4423b5`） | **已完成**（见附录；不要重做） |
| 全界面视觉改造：token/玻璃/组件 → 主屏 → 弹窗 → 状态/异常态 → 动效核对 | **未开始 ← 本任务** |
| 动效里未拍板项（D4 低端/省电自动降级、golden frames、换档自动预览） | **未拍板，不做** |
| iOS / HarmonyOS 端界面同步 | **待确认**（默认不做，§8） |

---

## 6. 约束条件

1. **只改界面呈现**：不改业务逻辑 / 数据接口 / 持久化键 / 枚举串 / `P<n>`/`H<n>` ordinal / 位掩码 / Room schema / 备份白名单（`Android/AGENT_GUIDE.md` §1.3 铁律 6、§7 命名空间纪律）。**不删既有功能**；编码/录制/播放/导出的行为与结果不能因 UI 改造改变。
2. **不改设计侧**：`ui-design-review-20261207-192142/` 冻结，只读；`HARMONYOS_SPEC.md` 不改（除非主上另派）。
3. **不改动效结论**（§9/`fc4423b5`）；不把已完成的 415/顺序/文案改回去。
4. **不改 `TierPicker` 等公共组件的语义契约**（只可改其视觉样式；key 语义见附录）。
5. **模板/资源纪律**：用户可见文案可改**值**、不改**资源名**（`strings_*` id 不改）；不新增无来源文案（文案以画布/`strings_*` 为准）。
6. **范围纪律**：只改 `Android/` 主工作区（别碰 `.worktrees/` 副本）；不动 `iOS/`、`HarmonyOS/`（待确认）；full/lite 两个 flavor 都要能编（`stance` full 专属代码别引入 main；lite 走 `StanceFeature` 桩）。
7. **提交**：小步本地 commit（只本地、**绝不 push**、不打 tag、不发版）；只 `git add` 自己改的文件（工作树可能有历史未提交改动：不要 `git add -A` / `reset --hard` / `clean -fd`）。
8. **临时文件**：只放工作区 `tmp/`（或 `Android/WotaGeiCamApp/.tmp/`），不写 C 盘/`%TEMP%`；不读 `.env`/`keystore.properties`。
9. **真机/设备**：需要设备验证先确认设备与授权，不卸载已安装应用（签名冲突会清数据）；不强占用户前台/鼠标（若用桌面自动化，按本机约定走 UIA 后台/内置浏览器）。
10. **可配置默认值**：规范未给的数值不写死（放可配置默认值/常量），并记录到待确认。

---

## 7. 新会话执行须知（注意事项 / 易错点 / 既有约定）

**必读顺序**：本手册 §0–§1 → `HARMONYOS_SPEC.md` §0 / §2 / §3 / §9 → `xplat/CROSS_PLATFORM_SPEC.md` → §3 画布目录（按组看画布 PNG）→ `audit/AUDIT-pages-popups.md` 对应节 → 源码（先 `Android/AGENT_GUIDE.md` §1.3 铁律 / §5 测试命令 / §7 键名；再对应文件）。

**易错点（重要）**
1. **只做动效 = 做错范围**：动效 v2.3 已由 `fc4423b5` 完成；本次是**全界面**改造。
2. **别直接照 `HARMONYOS_SPEC.md` 的旧章节数值做**：§5/§6/§8 与 §4 里部分数字是**旧稿/旧实现对应**（动效已标作废；§4 Dock 420 与画布/xplat 334×88 冲突；§8「卡片圆角 20 / 开关 44×24」与 §0 圆角 token / §6 开关 40×22 冲突）。**以 §9、§0、画布 为准**（见 §8.2）。
3. **`xplat` 的动效/错峰数值也是旧的**（按压 0.18s、错峰 180ms 等）→ 动效按 §9；xplat 只作平台映射/共用几何参考。
4. **别用早期 9 套种子设计**（`README.md` / `PORTING.md` / `cinema|hardware|industrial-seed-*.html`）来实现——那是旧阶段产物，已被 Pixso 108 画布取代。其「状态矩阵/48dp」等通用原则与现规范不冲突时可参考。
5. **文案/选项以画布 + `strings_*` + `audit` 为准**，不要凭印象改字/改选项/新增；画布本身是按源码核对过的（例：参考线弹窗 11 项含水平线、设置页参考线 10 项剔除水平线；快门/对焦/监看等处的原文）。若实现与画布矛盾：先查 `audit` 的「源码事实」，两者仍矛盾 → 记录待确认。
6. **`stringResource` 资源名不要改**（改名会断翻译/测试/文档）；改值即可。
7. **玻璃不是纯色半透明**：必须按 §0.2/§2 的 alpha/blur + 高光/描边 + 层数/例外；Android 低版本（<API31）按 xplat 回退 0.72 实底；开模糊后不要叠 `backgroundColor`。
8. **不要在世界各处散改颜色**：先收敛到 token/公共组件再换皮肤（PHASE-0 结论）；否则「七套胶囊」会原样保留。
9. **大文件**：`CameraScreen.kt`（~300KB）、`HudLayer.kt`（142KB）、`SettingsScreen.kt`（126KB）、`CameraPills.kt`（99KB）、`CurvePopup.kt`（50KB）——不要整文件重格式化/重排，按画布定位最小改动。
10. **弹窗只有部分状态帧**：每类 2 态（少数 3–4 态）、逐选项展开未画；实现覆盖画布上的状态即可，其它状态沿用源码逻辑/可配置，不臆造新画布。
11. **「逐选项/逐状态」与运行期异常态**：`audit` §十/§十二/十七 已说明哪些未出帧（`cam_glow_broken`/`cam_echo_broken` 已在 83 画布；逐选项展开、L5 独立状态等未出帧）——按现有画布/文案实现，别为此新增设计。
12. **平台**：默认 Android only；别顺手改 iOS/HarmonyOS。
13. **`MotionMode` / `motion_mode` 别动**（枚举串 `PLAIN/FLUENT/LIQUID`、默认 `FLUENT`、`KEY_MOTION` 不变）；设置项顺序/文案/415ms 已改，不要回退。
14. **验收必须真跑**，不要只凭「看代码像」；只报实际跑过的测试/构建结果与证据等级；不要抄历史数字。
15. **构建/测试命令**（`Android/WotaGeiCamApp/`）：`bash ./gradlew :app:testFullDebugUnitTest :app:testLiteDebugUnitTest`、`bash ./gradlew :app:assembleFullDebug :app:assembleLiteDebug`（PowerShell：`./gradlew.bat …`）；首次/离线注意（AGENT_GUIDE §2.2/§5.1）。`--offline` 只在缓存完整时用。结束后按既有约定 `gradlew --stop` 清 daemon、按 PID 清残留 java（不按进程名批量杀）。
16. **证据等级**：源码证明 / JVM 测试 / 编译 / 真机分别报；Pixso 画布不可改（只读）。
17. **不要删守卫测试判据**（`*GuardTest` 等）；如改名字/布局导致守卫失败，按判据同步（AGENT_GUIDE §5.2）。
18. **设计冲突登记**：遇到文档/画布/源码矛盾，不阻塞——按 §8.2 优先级取值实现，并在汇报里「待确认」列出（含出处行/画布号）。

**既有约定（要遵循）**
- `Android/AGENT_GUIDE.md`：§1.3 十条铁律；§5 验证（JVM/编译/证据等级）；§7 键名/枚举/位掩码/文案命名空间纪律；§9 界面/控件/多语言（换行、字号缩放、文案资源）；§11/§12 相关约定。
- 设计侧 `HARMONYOS_SPEC §0.4` 落地自检 5 条 + `§0.5` 与源码关系（源码未玻璃处以此为目标，不改业务逻辑/交互）。
- `audit/AUDIT-pages-popups.md`：逐弹窗/页面的「源码事实」= 文案与选项真源。
- 设计过程约定（供了解，不再执行）：设计侧「逐画布人/智协作修改」（`HANDOFF-PIXSO.md` §6）只是改稿方式；设计已冻结，本任务不再改设计稿。

---

## 8. 待确认（未定项）与默认处理（无需追问）

### 8.1 待确认清单

| # | 项 | 状态 | 默认处理（按此执行，不必再问） |
|---|---|---|---|
| Q-1 | 目标平台范围：本轮只 Android，还是三端一起改造 | **待确认** | **只做 Android 主工程**（`Android/WotaGeiCamApp`）；`HarmonyOS/`、`iOS/` 不动。若主上要三端：按 `xplat/CROSS_PLATFORM_SPEC.md` 平台差异表（Android blur API31+ 回退 / HarmonyOS backgroundBlurStyle / iOS glassEffect）另议 |
| Q-2 | 文档冲突：`§4` Dock 420vp vs 画布 & `xplat` Dock 334×88（padding 22 / 间距 37） | **待确认**（文档内已见冲突） | **按画布 & xplat：334×88 / padding 22 / 侧槽 64×48 / 间距 37 / 圆角 45** 实现，并记录 §4 过时 |
| Q-3 | 文档冲突：`xplat §2` 动效旧数值（按压 0.18s、错峰 180ms 等）与 `§9` v2.3 | **待确认** | **动效以 §9 为准**（三档 token/415ms/三档一致 750/240/180）；xplat 只作平台映射 |
| Q-4 | 文档冲突：`§8` 「设置页卡片圆角 20 / 开关 44×24」与 `§0` 圆角 token（无 20）/`§6` 开关 40×22 | **待确认** | 以 **§0 + 画布** 为准；遇到具体页面尺寸，按对应画布标注；无法判定的记待确认（不写死） |
| Q-5 | 规范/审计标注的「源码未明确的视觉值」：弹窗宽度上限（旧实现 264–320dp）、β 滑杆刻度视觉、模型目录文本样式、全屏档在列表中的排位 | **待确认** | 用可配置默认值（参照画布/`kt/GlassTokens.kt` 的默认）实现并标注；记录待确认 |
| Q-6 | 未出帧状态：每类弹窗仅 2 态（少数 3–4 态）；逐选项展开未画（audit §十/§十二：再扩 50–70 帧未做）；运行期 `cam_glow_broken`/`cam_echo_broken` 已含在 83 画布 | **待确认** | 按画布已列状态实现 + 源码逻辑兜底；不新增画布外状态/文案 |
| Q-7 | 动效遗留未拍板：D4 低端/省电自动降级（§9.21 建议）、golden frames、换档自动预览（D6 评估=不做） | 未拍板/已评估 | **均不做**（不改代码）；只按 §9 核对既有行为 |
| Q-8 | 设计侧是否在源码改造后回写（§9.14/§9.18/画布 108 检查单） | **待确认** | 默认**不改设计侧**；由主上另派 |
| Q-9 | Pixso 实时文档是否另存 `.pix` 快照 | **待确认** | 不做；设计以 Pixso 实时 + 本地 `exports/` + `HARMONYOS_SPEC.md` 固定 |
| Q-10 | 是否先在某一小范围试点（例如只先做 4 屏或只先做 1 类弹窗）再全面铺开 | **待确认** | 按 §4.3 的 P0→P4 推进（逐画布实现+验收）；若主上在同一会话指定优先画布，则按主上指定顺序 |
| Q-11 | 老 `docs/ui-redesign/PHASE-0-AUDIT.md` 与更早的 `HANDOFF-PIXSO.md` / `README` / `PORTING` 是否还作准 | 已过时（背景） | 只读作背景，**不作实现依据**（实现以 §1–§4 指明的真源为准） |
| Q-12 | 设计参考 kt 默认值与规范/画布细差（例：`RingSpec.planetDiameter` 56dp vs xplat「行星 52」；`Popups` 默认宽 340/380/440/320 只是档位默认） | **待确认**（参考值） | 以规范/画布为准；参考 kt 只作可配置默认值来源；按画布实际标注实现并记录 |

### 8.2 已知文档口径冲突（实现时一律按「画布/§0/§9 优先」并登记）

| 冲突点 | 旧/错误出处 | 正确依据 |
|---|---|---|
| Dock 尺寸：420vp vs **334×88** | `HARMONYOS_SPEC §4`「Dock 横向 420vp…段间距 88vp」 | 画布 `录制页 · HarmonyOS 液态玻璃` 与 `三端适配 · Cross-platform`：**334×88 · padding 22 · slot 64×48 · 三段间距 37**；`xplat §2` 同 |
| 动效旧数值（0.18/0.90、弹窗 0.32/0.82、半模态 0.38/0.86、Dock 0.42/0.88、错峰 180ms/≤240ms） | `§5`、`§6 表`、`§9.3`（旧值）、`xplat §2`、画布 `规范 · HarmonyOS Tokens` 的 C 段与 `视觉规范 · 统一口径` 页脚（旧值已批注作废） | **`§9` v2.3**（三档 token：液态 spring 0.32/0.65 等；流畅 415ms；无动画 120ms；press 240；三档一致 enter/interact/exit 750/240/180；intSize 240；reduced 0） |
| 设置页尺寸：`§8` 写「卡片圆角 20 / 开关 44×24」 | `§8`（「与既有实现对应」旧描述） | `§0` 圆角 token（2/4/6/8/12/16/24/32）、`§6` 开关 40×22、画布 `设置页 · HarmonyOS` 的实际标注 |
| `xplat` 动效/错峰（按压 0.18s…） | `xplat §2` | `§9`（同上） |
| 旧 9 套种子 HTML/PORTING（三大语言 × 3 种） | 设计目录 `README.md`/`PORTING.md`/`*.html` | 已被 Pixso 108 画布取代，不作实现依据 |
| 参考 kt 与规范的细节差：`GlassTokens.kt` 的 `RingSpec.planetDiameter = 56dp` vs `xplat §2` 写「行星 52」 | 参考 kt 默认值（可配置） | 以规范/画布为准（画布 `22 录制键 · 行星环动画帧`/`04 Tokens` 的标注）；有疑义记录待确认（Q-12） |
| `MOTION` 旧注释/旧测试注释（750/0.75 秒） | —（已在 `fc4423b5` 同步） | 已改完，不要回退 |

> 规则：**§9 动效 > §0 全局视觉 > Pixso 画布（具体） > 规范其它章节 > xplat > 旧资料**。遇到矛盾：按上表取值 + 写入汇报「待确认」，**不阻塞**其它画布。

---

## 9. 关键文件清单（均核对存在）

| 路径 | 作用 |
|---|---|
| `E:\22600\Agent\ZCode\WotaGeiCam\handoff\2026-12-21-1415-pixso-ui-redesign.md` | 本手册（主） |
| `E:\22600\Agent\ZCode\WotaGeiCam\handoff\2026-12-21-1245-motion-v23-source-sync.md` | 附录：动效 v2.3 源码同步**已完成记录**（fc4423b5） |
| `E:\22600\Agent\ZCode\WotaGeiCam\handoff\README.md` | 交接目录入口 |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\harmonyos\HARMONYOS_SPEC.md` | 设计总规范（§0 全局视觉 / §2 玻璃 / §3 弹窗 / §9 动效 v2.3；约 485 行） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\xplat\CROSS_PLATFORM_SPEC.md` | 三端视觉动效规范/平台差异（旧动效数值见 §8.2） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\audit\AUDIT-pages-popups.md` | 源码事实审计（弹窗/页面/异常态逐条「源码事实」） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\exports\backup\index.json` | 108 画布索引（`order/name/png/svg/size/canvasName/version`） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\exports\canvases\*.png` | 108 画布 2× PNG（文件名 = `name`+`.png`） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\exports\backup-svg\*.svg` | 104 SVG（raster-only 01/13/18/23） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\harmonyos\kt\*.kt` | 设计侧 token/参考实现（GlassTokens/PopupScaffold/HudDock/HudHints/RefLineCatalog/RecordingPopupCatalog/PlayerPopupCatalog/MotionSpec/RingPalette/HosPalette/ColorWheel/SourceEnums/PaperScreens） |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\xplat\kt\{PlatformTokens.kt, GlassSurface.kt}` | 三端 token + Android 玻璃实现参考 |
| `E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\HANDOFF-PIXSO.md` | 2026-12-08 旧交接（85 画布时点；仅背景，已过时） |
| `E:\22600\Agent\ZCode\WotaGeiCam\docs\ui-redesign\PHASE-0-AUDIT.md` | 旧界面审计（背景；2026-12-01） |
| `E:\22600\Agent\ZCode\WotaGeiCam\Android\AGENT_GUIDE.md` | Android 开发指南（铁律、命令、键名/文案纪律、证据等级） |
| `E:\22600\Agent\ZCode\WotaGeiCam\Android\WotaGeiCamApp\gradlew.bat` / `gradlew` | Gradle 入口（根目录 `Android/WotaGeiCamApp`） |
| `E:\22600\Agent\ZCode\WotaGeiCam\Android\WotaGeiCamApp\app\src\main\java\com\wotagei\cam\ui\design\Tokens.kt` | 现令牌（无 glass*） |
| `...\ui\anim\Motion.kt` | 动效三档（v2.3 已同步） |
| `...\ui\SettingsScreen.kt` / `...\ui\CameraScreen.kt` / `...\ui\HudLayer.kt` / `...\ui\HudLayout.kt` / `...\ui\HudLayoutEditor.kt` / `...\ui\CameraPills.kt` / `...\ui\design\Widgets.kt` / `...\ui\design\PillPopup.kt` / `...\ui\design\SheetSpec.kt` / `...\ui\design\WotaSwitch.kt` / `...\ui\widget\ParamSlider.kt` / `...\ui\dialog\*.kt` / `...\media\GalleryScreen.kt` / `...\player\PlayerScreen.kt` / `...\player\PlayerChrome.kt` / `...\player\CompareScreen.kt` / `...\stance\StanceUi.kt`（+ `src\full\...\stance\StancePopup.kt`、`StanceOverlay.kt`） | 见 §4.1 |
| `...\app\src\main\res\values\strings_*.xml` | 文案资源（`strings_settings`/`strings_camera`/`strings_player`/`strings_gallery` 等） |
| 设计侧 `.pix`（2026-12-08 旧快照） | **不要用**；设计见 Pixso MCP / `exports/` |

---

## 10. 交接提示词（可直接复制到新会话）

```text
你在 WotaGeiCam 仓库继续一项「按 Pixso 最新设计改造整个界面」的任务。

【先读（自包含手册，先读它）】
E:\22600\Agent\ZCode\WotaGeiCam\handoff\2026-12-21-1415-pixso-ui-redesign.md
它包含：设计意图与理由、108 张画布的总目录（全部都要用到）、源码落点、建议顺序 P0→P4、验收标准、易错点、待确认默认处理。
再读：E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\harmonyos\HARMONYOS_SPEC.md 的 §0、§2、§3、§9；xplat/CROSS_PLATFORM_SPEC.md；audit/AUDIT-pages-popups.md 的对应小节；Android/AGENT_GUIDE.md 的 §1.3/§5/§7。

【任务（范围是“全界面”，不是只做动效）】
用整份 Pixso 设计（108 画布：5 主界面 + 27 类弹窗 61 帧 + 23 状态/组件/规范 + 5 异常态 + 14 动效）改造 Android 主工程（Android/WotaGeiCamApp）的现有界面：
- P0 基础：Tokens/液态玻璃（4 档 alpha/blur + 1vp 高光/描边 + 叠层≤2 + 例外）/色板/圆角 token/间距/弹窗尺寸与内距；把重复的组件收敛（胶囊/图标钮/提示条/弹层容器…）；先合组件再换皮肤。
- P1 主屏：录制页（HUD 29 控件+Dock+星环+参考线+水平仪+站位线+工具胶囊）、设置页（两栏卡片/控件/拖拽/二级）、相册、播放器（含折叠 Dock）。
- P2 27 类弹窗（HP 6 类 + HO 21 类；逐类对照画布的状态/文案/选项/宽高/玻璃/圆角 32）。
- P3 状态/组件/异常态（相册 4 态、播放器 4 态、更新/诊断/标签、异常态 5 块、提示类、号位叠加…）。
- P4 动效验收（95–108 画布，按 §9 核对；不改动效结论）。
每块都“逐画布实现 → 逐画布对照画布 PNG 验收”。

【已完成、不要重做】
- 设计侧 108 画布 + 规范 v2.3 已冻结（不要改 ui-design-review-20261207-192142/）。
- 动效三模式 v2.3 的源码同步已完成（commit fc4423b5）：COMMIT_MS=415、offset 走 COMMIT_MS、SettingsScreen BlockMotion 顺序 [液态Q弹,流畅,无动画]（展示索引 key）、strings 已改、注释/测试已同步。不要回退/重做。
- 当前源码 grep 不到 glass*/GlassSurface/WotaSpring/PopupMetrics/Modifier.blur( → 说明玻璃/新 token 尚未落地；这就是你要做的。

【约束（必须遵守）】
- 只改 Android 主工程 Android/ 下；不要碰 .worktrees/ 副本；不改 iOS/ 与 HarmonyOS/（待确认，默认不做）；不改设计侧。
- 只改界面呈现（视觉/布局/组件/文案值）；不改业务逻辑/数据接口/持久化键/枚举串（PLAIN/FLUENT/LIQUID、motion_mode）/位掩码/备份白名单/Room。
- 文案/选项以画布 + res/values/strings_*.xml + audit/AUDIT-pages-popups.md 的源码事实为准；不要自造文案；改文案值不改资源名。
- 不改动效三模式结论（§9：液态/流畅/无动画、415ms、enter 750 等）。
- 提交 = 仅本地 commit，绝不 push / 打 tag / 发布；只 git add 自己的文件（不要 add -A/reset --hard）；临时文件只放工作区 tmp/；不写 C 盘。
- 遇到文档冲突或未定项：按手册 §8 的默认处理执行（§9 动效 > §0 全局 > 画布 > 其它章节 > xplat > 旧资料；平台默认 Android；D4 降级/自动预览/golden frames 不做），并在汇报里写“按默认处理”+ 列出待确认项。无需向用户追问。

【验收（必须真跑并报告，注明证据等级）】
- 在 Android/WotaGeiCamApp/ 下：bash ./gradlew :app:testFullDebugUnitTest :app:testLiteDebugUnitTest 全绿；bash ./gradlew :app:assembleFullDebug :app:assembleLiteDebug 成功（PowerShell 用 ./gradlew.bat）。
- 全局：§0.4 五条自检；48vp 触控；逐画布对照（108 画布全被覆盖/验收）；动效三模式 v2.3 不回退；行为/数据不变；守卫测试通过。
- 汇报：按“阶段/画布组”列 改动文件与 diff 摘要 · 对照验收结果（哪些画布已过、哪些待确认）· 测试/编译命令结果（flavor/通过数/失败）· 待确认项（默认处理）· 额外风险。先给计划再动手（可按主上指示调整顺序/先做某一块）。
```

> 若新会话与当前同一工作区：直接在该工作区开新会话并粘贴上面提示词；若换了工作区，保留绝对路径（上面都是绝对路径/相对仓库根）。

---

## 11. 备注（未验证 / 已知范围）

- 本手册的源码事实（文件清单、grep 结果、行号、`fc4423b5`）核对时间：2026-12-21。画布数/名称来自 `exports/backup/index.json`（108 条）与 Pixso `currentPage.children`（108 FRAME）。
- **未验证**：本轮没有运行 Android 构建/单测、没有改任何界面源码、没有做截图对照（本轮仅改文档）；新会话须按 §4.4 真跑验收。
- 画布 `01/02/03/05` 与全部弹窗的具体视觉细节以 PNG 为准（本手册只做索引与要点摘要）；每个弹窗画布的细项（选项/文案）请读画布与 `audit` 对应节。
- 画布内容与规范文字的历史（2026-12-07/08 设计 → 12-20/21 动效 v2.3）见 `HARMONYOS_SPEC.md` §9.14 变更记录与 `handoff/…-motion-v23…md` 附录；此前一轮的「30 项设计推荐」已全部落地（设计侧）。
- 若要给主上看进度：`exports/tools/validate.py` 可校验设计导出完整性（与实现无关）；`exports/tools/pixso_check.js` 可查画布 OOB/旧值（只读）。
- 本手册不涉及新增需求；未定项均列 §8。
