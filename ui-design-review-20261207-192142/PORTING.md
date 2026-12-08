# AI 移植说明：HTML 设计 → Jetpack Compose

## 1. 只移植应用界面

每个 HTML 文件中：

- `.review-header`、`.review-footer`、`.spec-drawer` 不属于 App；
- `.viewport` 是审阅画框；
- `.app-ui` 才是需要移植的界面根；
- `.safe-guides` 仅用于审阅，不移植。

## 2. 令牌与变体映射

| HTML / JSON | Compose |
|---|---|
| `tokens.colorArgb` | `WotaColor` |
| `tokens.spacingDp` | `WotaSpace` |
| `tokens.radiusDp` | `WotaShape` |
| `tokens.typography` | `WotaType` / `MonoStyle` |
| `tokens.motionMs` | `MotionSpec` / `tween` 时长 |
| `layout.safeAreaDp` | `safeDrawingPadding()` 内的设计留白 |
| `layout.gridUnitDp` | 8dp 栅格 |
| `layout.bottomDockLayout` | 底栏 `Row` / `Grid` 布局分支 |
| `layout.topBarLayout` | 顶栏 `Row` / `Column` / `Grid` 分支 |
| `layout.readoutArrangement` | 读数 `Column` / `Grid` / `Row` 分支 |
| `layout.railSide` / `layout.readoutSide` | 工具栏与仪表簇的左右布局分支 |
| `layout.parameterPanelPlacement` | 电影机参数面板左/右/底部预留布局 |
| `layout.parameterPanelSizeDp` | 参数面板固定尺寸 |
| `layout.viewfinderStageRectPct` | 取景器舞台实际占比 |
| `components.actionButton.hitHeightDp` | `Modifier.sizeIn(minHeight = 48.dp)` |
| `components.actionButton.surface` | `flat` / `outline` / `raised` / `inset` 绘制分支 |
| `components.actionButton.selectedExpression` | 选中态颜色/填充/描边/指示线分支 |
| `components.actionButton.pressedExpression` | 按压缩放/位移/透明度分支 |
| `components.readout` | `Column { Text(label); Text(value) }` + arrangement |
| `components.status` | `Row { Box(8.dp dot); Text(status) }` |
| `interfaceStyle` | 纹理、暗衬、场景滤镜、字体族 |
| `languageVariant` | 各设计语言专属布局分支 |
| `seedImpact` | 种子实际影响的维度与选中值，用于验收 |
| `variantId` | 当前变体的稳定标识 |

## 3. 种子变体必须一起移植

不要只移植 `tokens.color`。每套设计的身份由以下部分共同决定：

```text
variantId = hash(seed + language + layout + controlStyle + interfaceStyle + languageVariant)
```

AI 移植时应逐项读取：

1. `layout`：安全区、密度、左右位置、底栏、顶栏、读数、工具网格；
2. `components.actionButton`：高度、圆角、表面、选中、按压、标签、图标；
3. `interfaceStyle`：纹理、暗衬、光晕、字体、场景氛围；
4. `languageVariant`：三套语言各自的专属变体；
5. `seedImpact.selected`：用于核对是否完整实现种子维度。

`manifest.json` 顶层的 `variantRules` 是选项池真源；HTML 内嵌规格是单套设计的最终值。

## 4. 三套语言的组件语义

### 电影机监视器

- 操作按钮无胶囊外壳；
- `railMode` 决定图标+文字、纯图标或纯文字；
- `scrimMode` 决定上下、左右或全屏暗衬；
- `panelPlacement` 决定参数面板位于左侧、右侧或底部；
- `panelSizeDp` 与 `panelStyle` 决定参数面板尺寸和表面风格；
- 参数面板必须位于取景器舞台之外，不能覆盖画面；
- 读数按 `readoutArrangement` 在独立面板内排布；
- 图标轨道保持至少 48dp 命中区；
- 只保留中央快门为强容器。

### 实体相机硬件

- `layout.railSide` 决定实体键位于左侧还是右侧；
- `layout.readoutSide` 决定仪表簇位于另一侧；
- `deckColumns` 决定实体键列数；
- `dialPlacement` 决定拨盘位于上、侧或下；
- `keyStyle` 决定凸起、低矮或金属键帽；
- `lcdTint` 决定绿、琥珀或冰蓝 LCD；
- 镜头选择使用分段 rocker；
- 选中与按压表达来自 `components.actionButton`。

### 工业仪表

- `layout.railSide` 决定工具格位于左侧还是右侧；
- `layout.readoutSide` 决定仪表区位于另一侧；
- `gridColumns` 决定工具格列数；
- `meterStyle` 决定条形、分段或指针仪表；
- `topBarCells` 决定顶栏状态格数量；
- `meterLayout` 决定仪表区堆叠、拆分或横向展开；
- 单元格使用细线分隔，不使用胶囊；
- 录制主操作使用红色实底矩形格。

## 5. 取景器净空与遮挡验收

每套 JSON 都包含 `viewfinderPolicy`，Compose 移植必须实现同样的空间约束：

- 中央净空矩形：横向 `22%..78%`，纵向 `12%..82%`；
- 电影机参数面板必须位于 `viewfinderStageRectPct` 定义的舞台之外；
- 控件只能位于顶部、左侧、右侧、底部边缘分区；
- 任何交互控件不得侵入中央净空矩形；
- 展开底栏使用四列网格，四个控件各占一列，禁止换行；
- 录制主操作必须完整可见、无遮挡；
- 目标 UI 遮挡面积不超过画面 30%。

建议在 Compose 中用 `BoxWithConstraints` 计算中央净空矩形，并在布局阶段拒绝把交互控件移入该区域。HUD 自定义拖动时，中央净空区应成为不可放置区。

## 6. 结构对比验收

每套 JSON 的 `comparisonPolicy` 定义了颜色无关的结构对比方法：

- `edgeMean`：边缘结构平均差异；
- `edgeXor`：边缘占位差异；
- `regionOccupancyL1`：分区占用向量差异；
- `structuralFieldCount`：布局、控件、界面与语言变体字段差异。

默认阈值为 `edgeMean ≥ 0.005`、`edgeXor ≥ 0.010`，或结构字段差异 ≥ 3。低于阈值且规格结构字段也一致时，判定为“仅换色”，必须加强布局或控件变体。

分组截图与脚本结果位于 `audit/`。Compose 移植验收必须同时满足视觉结构差异和 `seedImpact` 维度，不得只复刻颜色。

## 7. 状态矩阵

每套设计都必须实现：

- `default`
- `selected`
- `pressed`
- `disabled`
- `recording`

不要只移植静态颜色。选中、按压、禁用、录制态必须来自 JSON 中的组件规格与 `interfaceStyle`。

## 8. 验收标准

- 画面中不存在胶囊式操作按钮；
- 所有可点击区域至少 48dp；
- 读数与操作控件在语义上分离；
- 颜色、间距、圆角、字号、动效全部来自设计规格；
- `layout`、`controlStyle`、`interfaceStyle`、`languageVariant` 全部实现；
- `viewfinderPolicy` 的中央净空、边缘分区、四列底栏和遮挡预算全部满足；
- `comparisonPolicy` 的结构对比通过，ABC 之间不能仅存在色调差异；
- 同一 `variantId` 的重复生成结果一致；
- 横竖屏、挖孔、手势区均使用安全区实测；
- 不引入 HTML 审阅框架中的任何元素。
