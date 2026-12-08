# WotaGeiCam Android UI 语言审阅

本目录是**独立设计审阅产物**，没有读取或修改 Android App 源码，不会与另一编程会话冲突。

## 前端选择

采用无依赖原生 **HTML/CSS/JavaScript**：

- 人类可直接用浏览器打开，无需安装依赖或构建；
- 每套文件自包含，颜色、间距、圆角、字号、控件高度均为 CSS 变量；
- 每套文件内嵌 `application/json` 设计规格，包含 ARGB、dp、状态与 Compose 映射；
- 审阅页支持安全区标注与 AI 规格抽屉；
- `index.html` 提供 9 套并排缩略审阅。

## 三个 SHA-256 种子

种子只由时间戳决定；三套语言共享同一时间戳对应的种子。

- **A**：`2026-12-07T19:21:42+08:00` → `8e55a631a3597a99ed8a8b9a9fc6271b9e198aeb513c1fc5871a4e4ce3f7d1dc`
- **B**：`2026-12-06T19:21:42+08:00` → `9743ab8618199a9a1dd531cdb1bc3ef514be197732f9be11185bc5c374190be4`
- **C**：`2026-12-05T19:21:42+08:00` → `d65cdf95638b309dd17a1d21bfad4ae6cd35a8eed7a6c2fb4642e63cac76e9f8`

种子生成式保持不变：

```text
sha256("WotaGeiCam-UI-Design|" + timestamp + "|v1")
```

## 种子实际影响的设计维度

种子不再只用于随机颜色。生成器通过 `SeededChooser` 为每个维度独立选择变体：

```text
sha256(seed | language | dimension | option_count) → option index
```

| 维度 | 种子驱动内容 |
|---|---|
| `palette` | 强调色相/饱和度/亮度、辅助色相、背景中性色温度、表面明度 |
| `layout` | 密度、安全区、间距、工具栏左右位置、底栏布局、顶栏布局、读数排列、工具数量/列数、仪表布局 |
| `controlStyle` | 控件视觉高度、圆角、表面样式、选中表达、按压表达、标签位置、图标风格、动效时长 |
| `interfaceStyle` | 纹理、暗衬强度、光晕、字体族、字号缩放、描边强度、场景氛围 |
| `typography` | 标签/读数/图标尺寸 |
| `motion` | 按压、状态、进场时长 |
| `scene` | 拨盘值、场景光位、氛围滤镜 |
| `languageVariant` | 电影机轨道/暗衬/参数面板位置与尺寸；硬件键列数/拨盘位置/键帽/LCD；工业网格/仪表/顶栏格数 |

所有选项池集中在生成器的 `DEFAULT_VARIANT_RULES` 中，属于**可配置默认值**。修改选项池即可改变变体空间，不需要改渲染逻辑。触控高度在变体选择后强制钳制到至少 48dp；控件圆角池不包含胶囊半径。

## 9 套实际变体

| 设计 | 布局 | 控件 | 界面 | 语言专属 |
|---|---|---|---|---|
| 电影机监视器 · A | `balanced` / `left` / `compact` / `inline` / panel `right` | `flat` / `color+indicator` / `scale+translate` | `grain` / `stage` / `system` | `{"panelPlacement": "right", "panelSizeDp": 320, "panelStyle": "solid", "railMode": "icon-only", "scrimMode": "left-right"}` |
| 实体相机硬件 · A | `compact` / `right` / `classic` / `inline` / panel `-` | `raised` / `fill` / `dim` | `grain` / `abstract` / `system` | `{"deckColumns": 2, "dialPlacement": "bottom", "keyStyle": "raised", "lcdTint": "amber"}` |
| 工业仪表 · A | `balanced` / `right` / `compact` / `inline` / panel `-` | `inset` / `underline` / `scale+translate` | `grid` / `stage` / `system` | `{"gridColumns": 3, "meterStyle": "needle", "topBarCells": 4}` |
| 电影机监视器 · B | `airy` / `right` / `expanded` / `inline` / panel `left` | `outline` / `color+indicator` / `dim` | `grid` / `stage` / `humanist` | `{"panelPlacement": "left", "panelSizeDp": 280, "panelStyle": "inset", "railMode": "icon-label", "scrimMode": "top-bottom"}` |
| 实体相机硬件 · B | `airy` / `right` / `expanded` / `stacked` / panel `-` | `inset` / `fill` / `translate` | `scanline` / `studio` / `humanist` | `{"deckColumns": 2, "dialPlacement": "top", "keyStyle": "raised", "lcdTint": "ice"}` |
| 工业仪表 · B | `compact` / `right` / `compact` / `two-column` / panel `-` | `outline` / `fill` / `dim` | `none` / `abstract` / `mono` | `{"gridColumns": 4, "meterStyle": "bar", "topBarCells": 4}` |
| 电影机监视器 · C | `balanced` / `right` / `classic` / `stacked` / panel `bottom` | `raised` / `color` / `translate` | `scanline` / `studio` / `system` | `{"panelPlacement": "bottom", "panelSizeDp": 144, "panelStyle": "separated", "railMode": "text-only", "scrimMode": "top-bottom"}` |
| 实体相机硬件 · C | `compact` / `right` / `expanded` / `two-column` / panel `-` | `flat` / `fill` / `translate` | `none` / `abstract` / `humanist` | `{"deckColumns": 2, "dialPlacement": "side", "keyStyle": "low-profile", "lcdTint": "green"}` |
| 工业仪表 · C | `balanced` / `left` / `expanded` / `two-column` / panel `-` | `inset` / `underline` / `scale+translate` | `grain` / `studio` / `mono` | `{"gridColumns": 2, "meterStyle": "needle", "topBarCells": 3}` |

## 9 套设计文件

- `cinema-seed-a.html` — 电影机监视器 / Seed A
- `hardware-seed-a.html` — 实体相机硬件 / Seed A
- `industrial-seed-a.html` — 工业仪表 / Seed A
- `cinema-seed-b.html` — 电影机监视器 / Seed B
- `hardware-seed-b.html` — 实体相机硬件 / Seed B
- `industrial-seed-b.html` — 工业仪表 / Seed B
- `cinema-seed-c.html` — 电影机监视器 / Seed C
- `hardware-seed-c.html` — 实体相机硬件 / Seed C
- `industrial-seed-c.html` — 工业仪表 / Seed C

## 审阅建议

1. 先看 `index.html`，筛选你喜欢的设计语言。
2. 单独打开文件，开启“显示标注”检查安全区与对齐。
3. 打开“AI 移植规格”查看机器可读令牌与 `seedImpact`。
4. 最终只移植 `.app-ui` 内的界面，不移植审阅页头、抽屉和外层背景。

## 视觉验收

9 套界面的逐套截图位于 `audit/`，验收标准同时写入每套 JSON 的 `viewfinderPolicy`：

- 中央净空矩形为画面 `22%..78%` 横向、`12%..82%` 纵向；
- 电影机参数面板必须位于取景器舞台之外，实际舞台占比记录在 `layout.viewfinderStageRectPct`；
- 控件只允许出现在顶部、左侧、右侧、底部边缘分区；
- 交互控件不得侵入中央净空区；
- 展开底栏必须使用四列网格，禁止控件换行；
- 录制主操作必须完整可见、无遮挡；
- 目标 UI 遮挡面积不超过画面 30%。

## 结构对比

`audit/compare_designs.py` 使用颜色无关的边缘结构、区域占用向量和设计规格字段差异比较 ABC 三套界面，避免把换色误判为布局变化。

- [电影机监视器 A|B|C](<audit/compare-cinema-abc.png>)
- [实体相机硬件 A|B|C](<audit/compare-hardware-abc.png>)
- [工业仪表 A|B|C](<audit/compare-industrial-abc.png>)
- [脚本对比报告](<audit/COMPARISON.md>)
- [机器可读对比结果](<audit/comparison.json>)

每套 JSON 与 `manifest.json` 均包含 `comparisonPolicy`，记录阈值、脚本和结构维度。

## 确定性

同一 `seed + language + DEFAULT_VARIANT_RULES` 重复生成时，所有维度、HTML、JSON 与文档保持一致。生成过程不使用系统时间、全局随机数或进程状态。

## 重新生成

```powershell
python generate_ui_designs.py --base-time "2026-12-07T19:21:42+08:00"
```

默认输出到脚本所在目录。所有产物均位于 E 盘项目目录内。
