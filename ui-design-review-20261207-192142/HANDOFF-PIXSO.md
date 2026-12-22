# Pixso 设计工作 · 上下文交接（2026-12-08）

> 交接范围仅限 Pixso 相关工作。后续清理整理类事项不在本文档范围内，也未写入。

## 1. 背景
WotaGeiCam 是面向 WOTA 艺练习与临时录制的应用（Android / HarmonyOS / iOS 三端）。本设计稿用于把界面统一到 **HarmonyOS Next 设计语言**，并逐个画布评审落地。

演进过程：
1. 从「界面过于简单、缺视觉对齐」开始，建立统一设计系统（液态玻璃、圆角、间距、色板、动效）。
2. 录制键从胶囊改为「行星 + 星环」表达，产出可播放的按压动效。
3. 全量页面与弹窗重建：录制页、设置页及其二级页、相册、播放器、27 类弹窗。
4. 27 类弹窗逐条对照 Android 源码语义修订（文案、选项、状态、门控）。
5. 新增 5 块异常态画布（播放、内录/导出/更新/相册/录制、设置与能力、相机中断、音轨与进行中）。

## 2. 设计系统（改稿时的唯一依据）
| 主题 | 文件 |
|---|---|
| 总规范（玻璃/圆角/弹窗/色板/动效） | `harmonyos/HARMONYOS_SPEC.md` |
| 令牌与组件参数 | `harmonyos/kt/`：`GlassTokens.kt`、`MotionSpec.kt`（含 `RingMotion`）、`HudDock.kt`、`PopupScaffold.kt`、`RecordingPopupCatalog.kt`、`PlayerPopupCatalog.kt`、`ColorWheel.kt`、`HudHints.kt`、`RefLineCatalog.kt`、`PaperScreens.kt`、`SourceEnums.kt`、`HosPalette.kt`、`RingPalette.kt` |
| 三端差异 | `xplat/CROSS_PLATFORM_SPEC.md` + `xplat/kt`、`xplat/arkts`、`xplat/swift` 骨架 |

关键数值（改稿请勿另造）：
- 色板：强调 `#1F71FF`、警示 `#E84026`、次级警示 `#ED6F21`、确认 `#64BB5C`、底色 `#000000`、卡片 `#1A1A1A` / `#262626` / `#2E2E2E`、文本白 / 66% / 40%
- 玻璃：thin .28/20vp、regular .42/32vp、thick .58/40vp、ultra .72/48vp；弹窗圆角 32
- 动效：缩放/旋转/星点共用同一条对称 smootherstep；行星环按压 600ms、60fps、缩放 1.0→1.12→1.0、星点一圈、仅遮挡一次；弹簧参数见 `MotionSpec`/`RingPalette`

## 3. 当前状态（只读核对，2026-12-08）
核对方式：仅读取 Pixso 文档结构（未修改任何画布）。文档：**「页面 1」**（具体文件名 MCP 未暴露，需在客户端确认）。

| 项 | 实测 | 与既有记录 |
|---|---|---|
| 画布总数 | **85** | 一致 |
| 分组 | 内置 2、设置 4、规范 2、录制 5、HO弹窗 45、HP弹窗 14、异常态 5、其他 8 | 一致 |
| 弹窗类型 | HO 21 类、HP 6 类 | 一致 |
| 非 2 态的画布 | 屏幕监看 / 光晕 / 残影 各 3 态；剪辑导出 4 态 | 一致（属有意补充分支态） |
| 越界 | **0** | 一致 |
| 临时容器（`__band__` 等） | 无 | 一致 |
| 异常态画布 | 5 块齐全 | 一致 |

差异点：**无**。记录与实测一致，无需以实测覆盖旧记录。

各画布逐项索引（序号、名称、导出尺寸、是否有 SVG）：`exports/backup/index.json`（85 条）。

## 4. 文件与备份
| 位置 | 内容 |
|---|---|
| `exports/canvases/` | 85 块画布 2× PNG（3200×1800 等） |
| `exports/backup-svg/` | 80 块可编辑 SVG；缺 5 块（内置相册、内置播放器、提示规范、播放器状态、设置·更新），这几块 SVG 导出不受支持，只有 PNG |
| `exports/backup/` | `README.md`（限制说明）、`index.json`（索引） |
| `exports/WotaGeiCam-canvases-2x.zip` | 85 张 PNG 打包 |
| `exports/WotaGeiCam-design-backup.zip` | 80 SVG + 索引 + 说明打包 |
| `audit/AUDIT-pages-popups.md` | 15 节审计：逐页面/逐弹窗「原状 / 源码事实 / 处理」 |
| 脚本 | `make_planet_gif.py`、`make_planet_apng.py`（行星环动效）、`stitch_board.py`、`build_board_pdf.py` |

## 5. 待办
**P0（需与您逐画布过一遍）**
- 按「逐画布人/智协作修改」从头过 85 块画布，您指出问题、我改这一块，不做整批重排。
- 剪辑导出 4 态、音轨与光弧修复的字段密度需在实机上再核一次是否需要精简。

**P1**
- 光晕「停用/纹理夹取」、残影「停用」三个运行期异常分支目前只有规范文字，尚未单独出帧；要出的话各自补第 4 态。
- 5 块缺 SVG 的画布：若必须矢量，需要改用逐层重建或接受 PNG。

**P2**
- 整板 1× PNG/PDF 仍是 80 帧版本，与当前 85 帧不一致，需要重出。
- 三端 ArkTS/Swift 的完整样例（目前只有骨架与差异说明）：安排在**安卓端人机协作优化完成后**，由主上指令执行，不主动发起。

## 6. 后续工作方式（统一约定，默认不变）
**逐画布人/智协作修改**：按画布逐个推进——由人指定当前要改的画布与目标，智能体只改这一块并回报改动点与校验结果；未点到画布不动，不做跨画布的批量重构。该约定作为后续 Pixso 相关工作的默认方式，除您明确要求变更外一直有效。

## 7. 改稿注意
- 文案与选项以 `audit/AUDIT-pages-popups.md` 记录的源码事实为准，不要凭印象新增。
- 颜色、圆角、玻璃、动效取值一律引用 `harmonyos/kt/` 与 `HARMONYOS_SPEC.md`，不新造数值。
- 每次改完画布，跑一次越界检查（递归比对绝对坐标与画布尺寸），并在回报中给出「0 越界」或具体越界项。
- 导出：单块用 Pixso MCP `get_export_image`（PNG scale=2；SVG 逐块，部分画布会失败）；整板导出受 123.5MP 上限约束，需要分段拼接。
