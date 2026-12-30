package com.wotagei.cam.ui

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.HudItem
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * **整页网格**的坐标数学（docs/plan/17 §六 P1 落地，纯函数层，全部能在 JVM 单测里真跑）。
 *
 * ## 页格与 Dock 内格**同源同尺**（拍板①甲案，plan/17 §七.1）
 * 用户 2026-10-02 的需求是「整个录制页画面网格化，每个控件占固定宽高的格子」。格子尺寸不新造公式：
 * 页格边长 = [pageCellPx] = **数值胶囊的高度**（[hudChipHeightDp]，100% 档 30dp、随系统字号档一起涨），
 * 与两枚竖 Dock / 读数块的**格边长**是同一档——2026-11-25 起格宽与格高同值，格与格之间的缝才是
 * 该容器的 [com.wotagei.cam.ui.hudGridGap]（竖 Dock 4dp / 读数块 6dp）。选甲案不选乙案（全页统一格、
 * Dock 内也按页格 + 跨度排）的理由是 Dock 宽度三条基线不许被动。
 * 代价照实写：页格与 Dock 内格大小相同但**坐标空间不同**（页格原点 = 安全区左上角，Dock 内格原点 =
 * 那枚底板），所以这一层用独立的 [HudPageCell] 而不是复用 [GridCell]——两个坐标空间混型正是
 * 「渲染格 ≠ 存储格」那一族自相矛盾表的入口。
 *
 * ## 本文件与 [HudLayout] 的分工
 * [HudLayout] 管五枚容器内的格；本文件管**整页**那一层。行跨度、占用判据、就近让位这些已有件
 * 一律复用（[blockingCells] / [cellRowSpan]），不在这里造第二份算式——两份算式迟早分叉，
 * 那就是 r2_rootcause §二 同类隐患 4「预览画一格、松手落另一格」。
 *
 * ## 唯一的 `Dp` 引用
 * [pageCellPx] 要按拍板①的口径直接吃令牌 `WotaSpace.xs`（plan/17 §六 P1 原文），所以本文件引了一处
 * `com.wotagei.cam.ui.design.WotaSpace`。`Dp` 是 compose-ui-unit 的纯 Kotlin 值类、JVM 单测得跑得到
 * （不引任何 Android/渲染件），这也是"直接复用、不手抄一份 4f"与"纯函数层不 import 设计令牌"两条纪律
 * 之间的取舍：**手抄一份间距值迟早与令牌分叉**，那比多一处类型依赖贵得多。
 */

/**
 * 一颗条目在**页格**里的坐标（列 / 行，都从 0 起；页格原点 = 安全区左上角）。
 *
 * 与 [GridCell] **不是同一个类型**，尽管字段一模一样：Dock 内格与页格是两个坐标空间（前者原点在
 * 那枚底板、列还可能贴右缘从右数；后者原点恒在安全区左上角、从左往右数）。让两者混型，
 * P3 之后就会出现"把 Dock 内格当页格写"或反过来——那种表自相矛盾且编译一声不响。
 * 需要复用 [blockingCells] 那族吃 [GridCell] 的算式时，走 [toGridCell] / [toPageCell] 这一座显式的桥。
 *
 * [DEFAULT] 是哨兵，语义与 [GridCell.DEFAULT] 同源："这颗从没在页格上被摆过"。
 * [token] 给 P2 的 v3 `G` 段用（`<col>.<row>`，哨兵写 `-`，与 [GridCell.token] 同语法）。
 */
data class HudPageCell(val col: Int, val row: Int) {

    /** 两轴都是哨兵 = 没被摆过 */
    val isDefault: Boolean get() = col < 0 && row < 0

    /** 持久化 token（`0.2`）；哨兵写成 `-`（与 [GridCell.token] 同语法，P2 的 G 段直接复读） */
    val token: String get() = if (isDefault) "-" else "$col.$row"

    companion object {
        val DEFAULT = HudPageCell(-1, -1)
    }
}

/** 页格坐标 → Dock 内格坐标的桥（同一对整数、两个坐标空间；**只在复用既有算式时用**） */
internal fun HudPageCell.toGridCell(): GridCell = GridCell(col, row)

/** Dock 内格坐标 → 页格坐标的桥（[toGridCell] 的逆） */
internal fun GridCell.toPageCell(): HudPageCell = HudPageCell(col, row)

/**
 * **页格边长**（px）= 数值胶囊的高度（2026-11-25 用户定版：格 = 胶囊高，宽高同一档）。
 *
 * 直接复用 [hudChipHeightDp]（100% 档 30dp、120% 档随字号一起涨），不再用"胶囊高 + 一道行距"：
 * 行距是格与格之间的缝（[com.wotagei.cam.ui.hudGridGap]），不是格本身。编辑页背景网格画的是**格**，
 * 控件落点块画的是 `span.cols × span.rows` 个格 + 中间的缝，两者用同一把尺子。
 *
 * 为什么不复读一份 30：手抄的格长会在任何一次令牌调整后与渲染层分叉，而那正是 AGENTS 那条
 * "手抄的默认值会和实现分叉"。三个消费方（编辑页画线、落点块、渲染层）必须读这一个函数。
 */
fun pageCellPx(fontScale: Float, density: Float): Int =
    ceil(hudChipHeightDp(fontScale) * density.toDouble()).toInt().coerceAtLeast(1)

/**
 * 安全区 → 页格盒（**列数 / 行数**，floor）。
 *
 * 末格不足一格的部分**弃掉，不补一个窄格**：格子是"固定宽高的定位单位"，落点算式（[pageCellAtPointer]）
 * 与渲染格必须逐一对上。补一个窄格会让最后一格的宽度不等于 `cellPx`，于是"指针在这半格里"这件事
 * 在逆算式里给不出一个正确的列号——要么把格长按最小格算（整页格长全变），要么给窄格单独一棵分支
 * （两套格长，正是要拆掉的那种分叉）。弃掉的那 ≤1 格在安全区边缘留成空白，与 [gridBoxOf] 里
 * "行由带高 ÷ 格距、不向上取整"是同一条纪律。
 *
 * `cellPx <= 0`（格长没算出来）时给 1×1：那是"这一帧还不能画/还不能落点"的退化态，
 * 与 [cellAtPointer] 在 `pitch <= 0` 时返回 (0,0) 同族，不抛、不除零。
 */
fun pageGridBoxOf(safeWPx: Int, safeHPx: Int, cellPx: Int): GridBox {
    if (cellPx <= 0) return GridBox(1, 1)
    val cols = (safeWPx / cellPx).coerceAtLeast(1)
    val rows = (safeHPx / cellPx).coerceAtLeast(1)
    return GridBox(cols, rows)
}

/**
 * 指针 → 它**压住的那一个页格**（[pageCellOffsetPx] 的逆，与 [cellAtPointer] 同族写法）。
 *
 * 取"压住"（floor）而不是"中心最近"（round）与 [cellAtPointer] 同一条理由：手指按在控件中心拖，
 * 控件中心落在哪一格就该是哪一格；round 会让指针对在格子左缘那一瞬跳到左边一格，看着像吸附迟滞。
 * **没有 `colFromEnd` 支**：页格不钉列锚定（左缘恒贴安全区左边、列从左往右数），而贴右缘那枚 Dock
 * 必须从右数（[gridColFromEndOf]）——少一支不是因为懒，是页格没有锚定边。
 *
 * 越界钳制与 [cellAtPointer] **逐字同构**：负的局部坐标钳到 0（负数那一档在 floor 与截断两条
 * 算式里给出同一个答案，因为紧跟一个 `coerceAtLeast(0)`，所以这里不把 [HudLayout] 那个私有
 * `floorDiv` 也搬一份）；上界**不钳**——越出安全区的列号由调用方拿 [pageGridBoxOf] 的盒子钳，
 * 与 Dock 那一侧"索引函数不钳带、钳制是 [clampCellToBox] 的事"是同一条分工。
 */
fun pageCellAtPointer(pointerX: Int, pointerY: Int, originX: Int, originY: Int, cellPx: Int): HudPageCell =
    if (cellPx <= 0) HudPageCell(0, 0) else HudPageCell(
        col = ((pointerX - originX) / cellPx).coerceAtLeast(0),
        row = ((pointerY - originY) / cellPx).coerceAtLeast(0)
    )

/**
 * 将控件块左上角像素坐标四舍五入吸附到最近的细网格格位（±0.5 格对称容差，
 * 消除 floor 整除造成的 -0.5 格向左上偏移）。
 */
fun fineNearestCellForTopLeftPx(
    topLeftX: Float,
    topLeftY: Float,
    originX: Int,
    originY: Int,
    cellPx: Int
): HudPageCell =
    if (cellPx <= 0) HudPageCell(0, 0) else HudPageCell(
        col = ((topLeftX - originX) / cellPx.toFloat()).roundToInt().coerceAtLeast(0),
        row = ((topLeftY - originY) / cellPx.toFloat()).roundToInt().coerceAtLeast(0)
    )

/** 一个页格的左上角相对**页格原点**（px，[pageCellAtPointer] 的正算式；与 [cellOffsetPx] 同族） */
fun pageCellOffsetPx(cell: HudPageCell, cellPx: Int): HudPointPx =
    HudPointPx(cell.col.coerceAtLeast(0) * cellPx, cell.row.coerceAtLeast(0) * cellPx)

/**
 * 基于默认控件基准原点 [origin] 的安全区可用网格盒（只限制控件本身不出画面，网格线本身自由横跨画面内外）：
 * 因为 `origin.x ∈ [0, cellPx)` 且 `origin.y ∈ [0, cellPx)`，任意落入 `[0..cols-span.cols, 0..rows-span.rows]`
 * 的控件，其左上角 `origin + cell * cellPx >= 0` 且右下角 `<= safeWPx / safeHPx`，严格保证控件不出画面。
 */
fun pageGridBoxOf(safeWPx: Int, safeHPx: Int, cellPx: Int, originX: Int, originY: Int): GridBox {
    if (cellPx <= 0) return GridBox(1, 1)
    val ox = originX.coerceIn(0, (cellPx - 1).coerceAtLeast(0))
    val oy = originY.coerceIn(0, (cellPx - 1).coerceAtLeast(0))
    val cols = ((safeWPx - ox).coerceAtLeast(0) / cellPx).coerceAtLeast(1)
    val rows = ((safeHPx - oy).coerceAtLeast(0) / cellPx).coerceAtLeast(1)
    return GridBox(cols, rows)
}

/** 带默认控件基准原点 [origin] 的页格左上角像素坐标（编辑页画框/渲染与录制页渲染共用）。 */
fun pageCellOffsetPx(cell: HudPageCell, cellPx: Int, origin: HudPointPx): HudPointPx =
    HudPointPx(
        origin.x + cell.col.coerceAtLeast(0) * cellPx,
        origin.y + cell.row.coerceAtLeast(0) * cellPx
    )

// ------------------------------------------------------------------ 基于默认控件尺寸 GCD 的细网格模型

/** 单颗 HUD 控件在自由网格中的标准组合宽高（dp），全部为 GCD 单元格的精确整数倍。 */
data class HudControlSizeDp(val widthDp: Int, val heightDp: Int)

/** 欧几里得最大公因数（非负整数；任一为 0 返回另一方，全 0 返回 1）。 */
fun gcdInt(a: Int, b: Int): Int {
    var x = kotlin.math.abs(a)
    var y = kotlin.math.abs(b)
    if (x == 0 && y == 0) return 1
    while (y != 0) {
        val t = x % y
        x = y
        y = t
    }
    return x.coerceAtLeast(1)
}

/** 计算一组控件所有宽与高的最大公因数（dp）：细网格单元格尺寸的数学真源。 */
fun gcdOfControlDimensionsDp(sizes: Collection<HudControlSizeDp>): Int {
    var g = 0
    for (s in sizes) {
        if (s.widthDp > 0) g = gcdInt(g, s.widthDp)
        if (s.heightDp > 0) g = gcdInt(g, s.heightDp)
    }
    return g.coerceAtLeast(1)
}

/**
 * 全站所有 HUD 控件的标准组合尺寸（dp）：
 * - 手机横屏（[tallScreen] = false）：
 *   圆钮/俯仰仪 42×42、音量表 28×70、读数项 56×28、镜头槽 56×56、顶栏容量 112×28、顶栏画幅 168×28
 *   → 全体高宽最大公因数 GCD = 14dp；
 * - 平板大屏（[tallScreen] = true，1.5× 等比）：
 *   圆钮/俯仰仪 63×63、音量表 42×105、读数项 84×42、镜头槽 84×84、顶栏容量 168×42、顶栏画幅 252×42
 *   → 全体高宽最大公因数 GCD = 21dp。
 */
fun hudControlSizeDp(entry: HudEntry, tallScreen: Boolean = false): HudControlSizeDp {
    val scale2 = if (tallScreen) 3 else 2 // 平板 = 手机 × 3/2（保持全整数运算）
    fun sc(phoneDp: Int): Int = phoneDp * scale2 / 2
    return when (entry.kind) {
        HudEntryKind.READOUT -> HudControlSizeDp(sc(56), sc(28))
        HudEntryKind.PILL -> when (entry.pill) {
            CamPill.SIZE -> HudControlSizeDp(sc(168), sc(28))
            CamPill.STORAGE -> HudControlSizeDp(sc(112), sc(28))
            CamPill.VOLUME -> HudControlSizeDp(sc(28), sc(70))
            CamPill.LENS -> HudControlSizeDp(sc(56), sc(56))
            CamPill.LEVEL -> HudControlSizeDp(sc(42), sc(42))
            else -> HudControlSizeDp(sc(42), sc(42))
        }
    }
}

/** 细网格单一单元格尺寸（dp）= 全站所有控件高宽的最大公因数（手机 14dp / 平板 21dp）。 */
fun finePageUnitDp(tallScreen: Boolean = false): Int =
    gcdOfControlDimensionsDp(HudEntry.ALL.map { hudControlSizeDp(it, tallScreen) })

/** 细网格单一单元格像素边长（px）。 */
fun finePageCellPx(tallScreen: Boolean, density: Float): Int =
    ceil(finePageUnitDp(tallScreen) * density.toDouble()).toInt().coerceAtLeast(1)

/** 每颗控件在 GCD 细网格中的精确整数占格（`span.cols * unitDp == widthDp`、`span.rows * unitDp == heightDp`）。 */
fun finePageSpanOf(entry: HudEntry, tallScreen: Boolean = false): GridSpan {
    val unit = finePageUnitDp(tallScreen).coerceAtLeast(1)
    val sz = hudControlSizeDp(entry, tallScreen)
    return GridSpan(
        cols = (sz.widthDp / unit).coerceAtLeast(1),
        rows = (sz.heightDp / unit).coerceAtLeast(1)
    )
}

/** 细网格主辅线步进（3 细格 = 1 颗默认轨道圆钮 / 俯仰仪的精确步距 42dp / 63dp）。 */
const val FineGridMajorStepCells: Int = 3

/** 细网格持久化列/行护栏（足以容纳超宽屏 240×14dp = 3360dp、160×14dp = 2240dp）。 */
fun finePageGridColCap(): Int = 240
fun finePageGridRowCap(): Int = 160

private fun floorModInt(a: Int, m: Int): Int {
    if (m <= 0) return 0
    val r = a % m
    return if (r < 0) r + m else r
}

/**
 * 以当前默认左轨首颗控件位置为基准锚点，推导细网格在安全区内的相位原点（∈ `[0, cellPx)`）：
 * - 网格主线精确对齐默认左轨 6 颗圆钮（步距 = 3 细格），零像素偏移；
 * - 网格线本身按 `origin + k * cellPx`（`k` 可正可负）自由向四周延展横跨画面内外，不强行对齐屏幕边缘；
 * - 仅用于编辑页与录制页共享基准原点，不依赖可变容器状态（拖走或隐藏某颗控件不会导致基准网格漂移）。
 */
fun finePageGridOriginPx(
    safeHPx: Int,
    topAvoidPx: Int,
    bottomAvoidPx: Int,
    defaultLeftInsetPx: Int,
    railItemCount: Int,
    railItemHeightPx: Int,
    railItemGapPx: Int,
    cellPx: Int,
    railVerticalPadPx: Int = 0
): HudPointPx {
    if (cellPx <= 0) return HudPointPx(0, 0)
    val n = railItemCount.coerceAtLeast(1)
    val colH = n * railItemHeightPx + (n - 1) * railItemGapPx + railVerticalPadPx * 2
    val bandH = (safeHPx - topAvoidPx - bottomAvoidPx).coerceAtLeast(0)
    val anchorY = topAvoidPx + ((bandH - colH) / 2).coerceAtLeast(0) + railVerticalPadPx
    val anchorX = defaultLeftInsetPx
    return HudPointPx(
        x = floorModInt(anchorX, cellPx),
        y = floorModInt(anchorY, cellPx)
    )
}

/**
 * 确定性细网格相位原点（∈ `[0, cellPx)`）：
 * - 横轴按左右对称安全留白（优先保障两侧各留至少 [defaultLeftInsetPx]）均分余量，确保左轨与右轨
 *   距屏幕左右边缘误差 ≤ 1px 绝对对称，彻底消除右轨贴边偏紧；
 * - 纵轴按整格最大容纳高度垂直居中取相位 `((safeHPx % cellPx) / 2)`，保证屏幕上下留白均衡，
 *   网格线本身按 `origin + k * cellPx`（`k` 可正可负）自由横跨画面内外，无需对齐画面边缘；
 * - 完全不依赖可变控件数，拖走或显隐任何控件绝不导致基准网格漂移。
 */
fun finePageGridOriginPx(
    safeWPx: Int,
    safeHPx: Int,
    defaultLeftInsetPx: Int,
    cellPx: Int
): HudPointPx {
    if (cellPx <= 0) return HudPointPx(0, 0)
    val ox = if (safeWPx > cellPx) {
        val usableW = (safeWPx - defaultLeftInsetPx * 2).coerceAtLeast(cellPx)
        val cols = (usableW / cellPx).coerceAtLeast(1)
        val remX = (safeWPx - cols * cellPx).coerceAtLeast(0)
        (remX / 2).coerceIn(0, (cellPx - 1).coerceAtLeast(0))
    } else {
        floorModInt(defaultLeftInsetPx, cellPx)
    }
    val remY = floorModInt(safeHPx, cellPx)
    return HudPointPx(
        x = ox,
        y = (remY / 2).coerceIn(0, (cellPx - 1).coerceAtLeast(0))
    )
}

/** 兼容三参重载（不指定安全区宽时以 [defaultLeftInsetPx] 对齐左轨相位）。 */
fun finePageGridOriginPx(
    safeHPx: Int,
    defaultLeftInsetPx: Int,
    cellPx: Int
): HudPointPx = finePageGridOriginPx(0, safeHPx, defaultLeftInsetPx, cellPx)

/**
 * 细网格落点吸附：严格将控件整块钳制在画面安全区 [box] 内（绝不出画面），
 * 避开已有落位控件与保留禁区，冲突时就近吸附到最近空细格块，绝不推挤已有控件。
 */
fun finePageDropOf(
    wanted: HudPageCell,
    pageCells: Map<HudEntry, HudPageCell>,
    self: HudEntry,
    box: GridBox,
    reservedCells: Set<HudPageCell> = emptySet(),
    tallScreen: Boolean = false
): HudPageCell {
    val span = finePageSpanOf(self, tallScreen)
    val maxCol = (box.cols - span.cols).coerceAtLeast(0)
    val maxRow = (box.rows - span.rows).coerceAtLeast(0)
    val targetCol = wanted.col.coerceIn(0, maxCol)
    val targetRow = wanted.row.coerceIn(0, maxRow)
    val occupied = HashSet<HudPageCell>(reservedCells.size + pageCells.size * 12)
    for (rc in reservedCells) {
        if (!rc.isDefault) occupied.add(rc)
    }
    pageCells.forEach { (e, c) ->
        if (e != self && !c.isDefault) {
            val sp = finePageSpanOf(e, tallScreen)
            for (dc in 0 until sp.cols) {
                for (dr in 0 until sp.rows) {
                    occupied.add(HudPageCell(c.col + dc, c.row + dr))
                }
            }
        }
    }
    fun fits(col: Int, row: Int): Boolean {
        for (dc in 0 until span.cols) {
            for (dr in 0 until span.rows) {
                if (HudPageCell(col + dc, row + dr) in occupied) return false
            }
        }
        return true
    }
    if (fits(targetCol, targetRow)) return HudPageCell(targetCol, targetRow)
    var bestCol = targetCol
    var bestRow = targetRow
    var bestDistSq = Int.MAX_VALUE
    for (r in 0..maxRow) {
        val dr = r - targetRow
        val drSq = dr * dr
        if (drSq > bestDistSq) continue
        for (c in 0..maxCol) {
            val dc = c - targetCol
            val dSq = dc * dc + drSq
            if (dSq < bestDistSq && fits(c, r)) {
                bestDistSq = dSq
                bestCol = c
                bestRow = r
            }
        }
    }
    return HudPageCell(bestCol, bestRow)
}

/** 将给定的页格块展开成所覆盖的全部细格集合（哨兵返回空集）。 */
fun fineSpannedPageCells(cell: HudPageCell, span: GridSpan): List<HudPageCell> =
    if (cell.isDefault) emptyList()
    else (0 until span.rows).flatMap { dr ->
        (0 until span.cols).map { dc -> HudPageCell(cell.col + dc, cell.row + dr) }
    }

/** 右上角可编辑功能按钮（AI站位提示/站位线/分屏）在细网格中的固定 3×3 占格。 */
fun fineTopActionSpan(tallScreen: Boolean = false): GridSpan = GridSpan(3, 3)

/** 右上角固定设置按钮在细网格中的占格（不可拖动，常驻右上角 3×3）。 */
fun fixedSettingsCellOf(box: GridBox, tallScreen: Boolean = false): HudPageCell {
    if (box.cols <= 0 || box.rows <= 0) return HudPageCell(0, 0)
    return HudPageCell((box.cols - 3).coerceAtLeast(0), 0)
}

/** 右上角固定设置按钮占用的禁止覆盖细格（任何其他控件不得压入此区域）。 */
fun fineSettingsReservedCells(box: GridBox, tallScreen: Boolean = false): Set<HudPageCell> {
    if (box.cols <= 0 || box.rows <= 0) return emptySet()
    val s = fineTopActionSpan(tallScreen)
    val cell = fixedSettingsCellOf(box, tallScreen)
    return fineSpannedPageCells(cell, s).toSet()
}

/** 右上角 4 颗可编辑顶部功能按钮（选择技 / AI站位提示 / 站位线 / 分屏，实验关时不含分屏）的默认细网格落位。 */
fun defaultTopActionCellsOf(
    box: GridBox,
    experimentalOn: Boolean,
    tallScreen: Boolean = false
): Map<HudTopAction, HudPageCell> {
    if (box.cols <= 0 || box.rows <= 0) return emptyMap()
    val step = fineTopActionSpan(tallScreen).cols
    val out = LinkedHashMap<HudTopAction, HudPageCell>()
    if (experimentalOn) {
        out[HudTopAction.SPLIT] = HudPageCell((box.cols - step * 2).coerceAtLeast(0), 0)
        out[HudTopAction.MARKER] = HudPageCell((box.cols - step * 3).coerceAtLeast(0), 0)
        out[HudTopAction.STANCE] = HudPageCell((box.cols - step * 4).coerceAtLeast(0), 0)
        out[HudTopAction.SKILL] = HudPageCell((box.cols - step * 5).coerceAtLeast(0), 0)
    } else {
        out[HudTopAction.MARKER] = HudPageCell((box.cols - step * 2).coerceAtLeast(0), 0)
        out[HudTopAction.STANCE] = HudPageCell((box.cols - step * 3).coerceAtLeast(0), 0)
        out[HudTopAction.SKILL] = HudPageCell((box.cols - step * 4).coerceAtLeast(0), 0)
    }
    return out
}

/** 右上角可编辑顶部功能按钮的有效细网格落位（自定义优先，严格钳入 box 且避让固定设置禁区）。 */
fun effectiveTopActionCells(
    layout: HudLayoutTable,
    box: GridBox,
    experimentalOn: Boolean,
    tallScreen: Boolean = false
): Map<HudTopAction, HudPageCell> {
    if (box.cols <= 0 || box.rows <= 0) return emptyMap()
    val defaults = defaultTopActionCellsOf(box, experimentalOn, tallScreen)
    val span = fineTopActionSpan(tallScreen)
    val occupied = fineSettingsReservedCells(box, tallScreen).toMutableSet()
    val out = LinkedHashMap<HudTopAction, HudPageCell>()
    for (action in HudTopAction.ALL) {
        if (!experimentalOn && action == HudTopAction.SPLIT) continue
        val defCell = defaults[action] ?: continue
        val raw = layout.topActionCellOf(action) ?: defCell
        val clamped = clampCellToBox(raw.toGridCell(), box, span).toPageCell()
        val landed = if (fineSpannedPageCells(clamped, span).any { it in occupied }) {
            fineBlockDropOf(clamped, span, occupied, box)
        } else {
            clamped
        }
        out[action] = landed
        occupied.addAll(fineSpannedPageCells(landed, span))
    }
    return out
}

/** 底 Dock 在当前旋转态下的细网格占格（横向 3 槽 13×4 / 2 槽 9×4；90°/270° 时宽高互换）。 */
fun fineDockSpanOf(showLens: Boolean, rotationDeg: Int, tallScreen: Boolean = false): GridSpan {
    val norm = (((rotationDeg % 360) + 360) % 360 + 45) / 90 * 90 % 360
    val baseCols = if (showLens) 13 else 9
    val baseRows = 4
    return if (norm == 90 || norm == 270) GridSpan(baseRows, baseCols) else GridSpan(baseCols, baseRows)
}

/** 底 Dock 默认细网格落位（水平居中、贴底留窄空隙、不出画面）。 */
fun defaultDockFineCellOf(
    box: GridBox,
    showLens: Boolean,
    rotationDeg: Int = 0,
    tallScreen: Boolean = false
): HudPageCell {
    if (box.cols <= 0 || box.rows <= 0) return HudPageCell(0, 0)
    val span = fineDockSpanOf(showLens, rotationDeg, tallScreen)
    val col = ((box.cols - span.cols) / 2).coerceAtLeast(0)
    val bottomMargin = if (box.rows >= 23) 1 else 0
    val row = (box.rows - span.rows - bottomMargin).coerceAtLeast(0)
    return clampCellToBox(HudPageCell(col, row).toGridCell(), box, span).toPageCell()
}

/** 底 Dock 的有效细网格落位（自定义优先，按当前旋转态占格钳入 box，不出画面）。 */
fun effectiveDockFineCell(
    layout: HudLayoutTable,
    box: GridBox,
    showLens: Boolean,
    tallScreen: Boolean = false
): HudPageCell {
    if (box.cols <= 0 || box.rows <= 0) return HudPageCell(0, 0)
    val span = fineDockSpanOf(showLens, layout.dockRotationDeg, tallScreen)
    val raw = layout.dockPageCellOf()
        ?: defaultDockFineCellOf(box, showLens, layout.dockRotationDeg, tallScreen)
    return clampCellToBox(raw.toGridCell(), box, span).toPageCell()
}

/** 通用细网格整块落点：优先目标块，若被占则就近吸附到最近不重叠空位，绝不出画面。 */
fun fineBlockDropOf(
    wanted: HudPageCell,
    span: GridSpan,
    occupiedCells: Set<HudPageCell>,
    box: GridBox
): HudPageCell {
    if (box.cols <= 0 || box.rows <= 0) return HudPageCell(0, 0)
    val maxCol = (box.cols - span.cols).coerceAtLeast(0)
    val maxRow = (box.rows - span.rows).coerceAtLeast(0)
    val targetCol = wanted.col.coerceIn(0, maxCol)
    val targetRow = wanted.row.coerceIn(0, maxRow)
    fun fits(col: Int, row: Int): Boolean {
        for (dc in 0 until span.cols) {
            for (dr in 0 until span.rows) {
                if (HudPageCell(col + dc, row + dr) in occupiedCells) return false
            }
        }
        return true
    }
    if (fits(targetCol, targetRow)) return HudPageCell(targetCol, targetRow)
    var bestCol = targetCol
    var bestRow = targetRow
    var bestDistSq = Int.MAX_VALUE
    for (r in 0..maxRow) {
        val dr = r - targetRow
        val drSq = dr * dr
        if (drSq > bestDistSq) continue
        for (c in 0..maxCol) {
            val dc = c - targetCol
            val dSq = dc * dc + drSq
            if (dSq < bestDistSq && fits(c, r)) {
                bestDistSq = dSq
                bestCol = c
                bestRow = r
            }
        }
    }
    return HudPageCell(bestCol, bestRow)
}

/** 计算全页联合占格集合（普通控件 + 顶栏 3 钮 + 底 Dock + 固定设置禁区），支持按对象排除自身。 */
fun fineOccupiedPageCells(
    effectiveEntryCells: Map<HudEntry, HudPageCell>,
    topActionCells: Map<HudTopAction, HudPageCell> = emptyMap(),
    dockCell: HudPageCell? = null,
    dockSpan: GridSpan? = null,
    settingsReserved: Set<HudPageCell> = emptySet(),
    excludeEntry: HudEntry? = null,
    excludeTopAction: HudTopAction? = null,
    excludeDock: Boolean = false,
    tallScreen: Boolean = false
): Set<HudPageCell> {
    val out = HashSet<HudPageCell>()
    out.addAll(settingsReserved)
    for ((entry, cell) in effectiveEntryCells) {
        if (entry == excludeEntry || cell.isDefault) continue
        out.addAll(fineSpannedPageCells(cell, finePageSpanOf(entry, tallScreen)))
    }
    val actionSpan = fineTopActionSpan(tallScreen)
    for ((action, cell) in topActionCells) {
        if (action == excludeTopAction || cell.isDefault) continue
        out.addAll(fineSpannedPageCells(cell, actionSpan))
    }
    if (!excludeDock && dockCell != null && !dockCell.isDefault && dockSpan != null) {
        out.addAll(fineSpannedPageCells(dockCell, dockSpan))
    }
    return out
}

/**
 * 镜头控件与底 Dock 的双向磁滞吸附判定：
 * - 当前已在 Dock 内：指针离开 Dock 外扩 [detachPadPx] 才判定脱离；
 * - 当前在 Dock 外：指针进入 Dock 外扩 [attachPadPx] 即判定可重新吸附回 Dock。
 */
fun isLensInDockMagnet(
    pointerX: Float,
    pointerY: Float,
    dockL: Float,
    dockT: Float,
    dockR: Float,
    dockB: Float,
    currentlyInDock: Boolean,
    detachPadPx: Float,
    attachPadPx: Float
): Boolean {
    val pad = if (currentlyInDock) detachPadPx.coerceAtLeast(0f) else attachPadPx.coerceAtLeast(0f)
    return pointerX >= dockL - pad && pointerX <= dockR + pad &&
        pointerY >= dockT - pad && pointerY <= dockB + pad
}

/** 固定系统件（右上按钮带 + 底部居中快门胶囊）在细网格中对应的参考保留区（用于默认落位与自动部署避让）。 */
fun finePageReservedChromeCells(
    box: GridBox,
    tallScreen: Boolean = false,
    topButtonsCount: Int = 5
): Set<HudPageCell> {
    if (box.cols <= 0 || box.rows <= 0) return emptySet()
    return buildSet {
        // 顶部右侧固定按钮带：按真实 3×3 细格占格精算，不使用经验浮点系数
        val topCols = minOf(topButtonsCount.coerceAtLeast(1) * fineTopActionSpan(tallScreen).cols, box.cols)
        val topRows = minOf(3, box.rows)
        for (c in (box.cols - topCols).coerceAtLeast(0) until box.cols) {
            for (r in 0 until topRows) add(HudPageCell(c, r))
        }
        // 底部居中录制键胶囊：底部中段左右各 7~8 细格 × 底部 5 细格
        val mid = box.cols / 2
        val botHalfW = minOf(if (tallScreen) 7 else 8, box.cols / 4)
        val botRows = minOf(5, box.rows)
        for (c in (mid - botHalfW).coerceAtLeast(0)..(mid + botHalfW).coerceAtMost(box.cols - 1)) {
            for (r in (box.rows - botRows).coerceAtLeast(0) until box.rows) add(HudPageCell(c, r))
        }
    }
}

/**
 * 默认状态下全站所有独立 HUD 控件在 GCD 细网格中的确定性初始格位：
 * - 每颗默认控件从初始态起就已经严丝合缝落在细网格格位内，与默认录制页视觉布局同源一致；
 * - 水平俯仰仪默认位于顶栏「AI站位提示」按钮正左侧、与右上固定按钮成同一水平行，
 *   将原右轨上方空间完全还给右栏控件，左右轨垂直对称居中；
 * - 所有控件位置彼此完全解耦：任意一颗控件被拖走进入 `pageCells` 时，其余未动控件仍读各自的
 *   固定默认细格位，绝不会触发自动补位或整体居中位移；
 * - 任意两颗默认控件占格矩形互不重叠，且整块严格位于安全区 [box] 内（绝不出画面）。
 */
fun defaultFinePageCellsOf(
    visibleEntries: Set<HudEntry>,
    box: GridBox,
    tallScreen: Boolean = false,
    isLandscape: Boolean = true,
    includeLens: Boolean = false,
    topButtonsCount: Int = 5
): Map<HudEntry, HudPageCell> {
    if (box.cols <= 0 || box.rows <= 0) return emptyMap()
    val reserved = finePageReservedChromeCells(box, tallScreen, topButtonsCount)
    val placed = LinkedHashMap<HudEntry, HudPageCell>()

    fun place(entry: HudEntry, wantedCol: Int, wantedRow: Int, honorReserved: Boolean = true) {
        if (entry !in visibleEntries || entry in placed) return
        val cell = finePageDropOf(
            wanted = HudPageCell(wantedCol, wantedRow),
            pageCells = placed,
            self = entry,
            box = box,
            reservedCells = if (honorReserved) reserved else emptySet(),
            tallScreen = tallScreen
        )
        placed[entry] = cell
    }

    // 1. 顶栏信息段（左上：保留 1 细格左距防大 R 曲面圆角裁切）
    val topStartCol = if (box.cols >= 16) 1 else 0
    place(HudEntry.of(CamPill.SIZE), topStartCol, 0)
    place(HudEntry.of(CamPill.STORAGE), topStartCol, 2)

    // 2. 水平俯仰仪（3×3）：位于顶栏「选择技」正左侧同行（row = 0），随实验钮数量（5 钮/4 钮）严格紧邻
    val levelEntry = HudEntry.of(CamPill.LEVEL)
    if (levelEntry in visibleEntries) {
        val experiment = topButtonsCount >= 5
        val skillCell = defaultTopActionCellsOf(box, experimentalOn = experiment, tallScreen = tallScreen)[HudTopAction.SKILL]
        val skillCol = skillCell?.col ?: (box.cols - (if (experiment) 15 else 12))
        val levelCol = (skillCol - 3).coerceAtLeast(0)
        place(levelEntry, levelCol, 0)
    }

    // 3. 左轨 6 颗工具圆钮（每颗 3×3，列 0 紧贴默认左缘）
    val leftOrder = listOf(
        CamPill.DENOISE, CamPill.STAB, CamPill.ECHO,
        CamPill.TONE, CamPill.GLOW, CamPill.CURVE
    ).map { HudEntry.of(it) }.filter { it in visibleEntries }
    val leftTotalRows = leftOrder.size * 3
    val topFloor = if (HudEntry.of(CamPill.STORAGE) in visibleEntries || HudEntry.of(CamPill.SIZE) in visibleEntries) 4 else 3
    val leftStartRow = if (tallScreen) {
        ((box.rows - leftTotalRows) / 2).coerceAtLeast(4)
    } else {
        val usable = (box.rows - topFloor).coerceAtLeast(0)
        val centered = topFloor + (usable - leftTotalRows) / 2
        // 解放右轨顶部空间后，左右轨整体上移留出舒适底边距（26行→row=5..22；24行→row=5..22）
        val maxRow = (box.rows - leftTotalRows - 1).coerceAtLeast(topFloor).coerceAtMost((box.rows - leftTotalRows).coerceAtLeast(0))
        centered.coerceIn(topFloor.coerceAtMost((box.rows - leftTotalRows).coerceAtLeast(0)), maxRow)
    }
    leftOrder.forEachIndexed { idx, entry ->
        place(entry, 0, leftStartRow + idx * 3)
    }

    // 4. 右轨 6 颗工具圆钮（3×3，贴右缘；原俯仰仪空间已全部让给右栏，与左轨严格水平对称居中）
    val rightCol = (box.cols - 3).coerceAtLeast(0)
    val rightOrder = listOf(
        CamPill.FOCUS, CamPill.ZOOM, CamPill.FLASH,
        CamPill.REFLINE, CamPill.MONITOR, CamPill.BT
    ).map { HudEntry.of(it) }.filter { it in visibleEntries }
    val rightTotalRows = rightOrder.size * 3
    val rightStartRow = if (tallScreen) {
        ((box.rows - rightTotalRows) / 2).coerceAtLeast(4)
    } else {
        val rightMax = (box.rows - rightTotalRows).coerceAtLeast(0)
        leftStartRow.coerceIn(3.coerceAtMost(rightMax), rightMax)
    }
    rightOrder.forEachIndexed { idx, entry ->
        place(entry, rightCol, rightStartRow + idx * 3)
    }

    // 4. 右下参数读数（每颗 4×2；横屏默认 3 列 × 2 行，与右轨留 1 细格呼吸缝）
    val readoutOrder = listOf(
        HudItem.SHUTTER, HudItem.ISO, HudItem.EV,
        HudItem.WB, HudItem.BITRATE, HudItem.FPS
    ).map { HudEntry.of(it) }.filter { it in visibleEntries }
    if (readoutOrder.isNotEmpty()) {
        val perRow = if (isLandscape && box.cols >= 32) 3 else 2
        val rowCount = (readoutOrder.size + perRow - 1) / perRow
        val totalCols = perRow * 4
        val startCol = (rightCol - 1 - totalCols).coerceAtLeast(0)
        val bottomMargin = if (box.rows >= 23) 1 else 0
        val startRow = (box.rows - bottomMargin - rowCount * 2).coerceAtLeast(0)
        readoutOrder.forEachIndexed { idx, entry ->
            val c = startCol + (idx % perRow) * 4
            val r = startRow + (idx / perRow) * 2
            place(entry, c, r)
        }
    }

    // 5. 音量表（录制且开音频时显示，2×5，左轨右侧留 1 细格呼吸缝）
    val volEntry = HudEntry.of(CamPill.VOLUME)
    if (volEntry in visibleEntries) {
        place(volEntry, 4.coerceAtMost((box.cols - 2).coerceAtLeast(0)), leftStartRow)
    }

    // 6. 可选镜头槽（默认保留在居中底栏快门胶囊内；仅在显式请求独立网格时分配）
    val lensEntry = HudEntry.of(CamPill.LENS)
    if (includeLens && lensEntry in visibleEntries) {
        val mid = box.cols / 2
        place(lensEntry, (mid - 12).coerceAtLeast(4), (box.rows - 4).coerceAtLeast(0))
    }

    // 7. 兜底：若可见集中有其他尚未映射的独立条目（排除默认归底栏的 LENS），自动寻空格落定
    for (entry in visibleEntries) {
        if (entry in placed) continue
        if (!includeLens && entry == lensEntry) continue
        place(entry, 4, 4)
    }

    return placed
}

/**
 * 解析当前所有独立控件在 GCD 细网格中的有效格位：
 * - 用户拖动过的控件（位于 `layout.pageCells`）使用其保存格位并严格钳制在画面 [box] 内；
 * - 未拖动过的控件始终保持各自的独立默认格位 [defaultCells]（拖走任何一颗，其余所有控件坐标 100% 不变）。
 */
fun effectiveFinePageCells(
    layout: HudLayoutTable,
    defaultCells: Map<HudEntry, HudPageCell>,
    visibleEntries: Set<HudEntry>,
    box: GridBox,
    tallScreen: Boolean = false
): Map<HudEntry, HudPageCell> {
    if (box.cols <= 0 || box.rows <= 0) return emptyMap()
    val result = LinkedHashMap<HudEntry, HudPageCell>()
    // 先铺入所有默认独立控件（若已有自定义格位则被用户格位覆盖）
    for ((entry, defCell) in defaultCells) {
        if (entry !in visibleEntries) continue
        val custom = layout.pageCellOf(entry)
        val raw = custom ?: defCell
        val span = finePageSpanOf(entry, tallScreen)
        result[entry] = clampCellToBox(raw.toGridCell(), box, span).toPageCell()
    }
    // 再补入原本在底栏（如 LENS）但被用户手动拖到细网格里的自定义控件
    for ((entry, customCell) in layout.pageCells) {
        if (entry !in visibleEntries || entry in result || customCell.isDefault) continue
        val span = finePageSpanOf(entry, tallScreen)
        result[entry] = clampCellToBox(customCell.toGridCell(), box, span).toPageCell()
    }
    return result
}

/** 分屏模式参与上下横轨归类的全站轨工具圆钮集合（默认左 6 + 右 6，共 12 颗）。 */
val SPLIT_RAIL_PILLS: Set<CamPill> = setOf(
    CamPill.DENOISE, CamPill.STAB, CamPill.ECHO,
    CamPill.TONE, CamPill.GLOW, CamPill.CURVE,
    CamPill.FOCUS, CamPill.ZOOM, CamPill.FLASH,
    CamPill.REFLINE, CamPill.MONITOR, CamPill.BT
)

/** 分屏录制页左半屏上下横向 Dock 的控件清单。 */
data class SplitHorizontalRails(
    val top: List<HudEntry>,
    val bottom: List<HudEntry>
)

/**
 * 按屏幕垂直中线将当前所有可见轨工具控件划分为分屏上下栏：
 * - 控件水平中心 `< 屏幕中线`（左半屏）→ 归入上栏 [SplitHorizontalRails.top]；
 * - 控件水平中心 `>= 屏幕中线`（右半屏）→ 归入下栏 [SplitHorizontalRails.bottom]；
 * - 每栏内部按 `(row, col)` 从上到下、从左到右排列：
 *   默认布局下自然保持左 6 入上栏、右 6 入下栏；用户在编辑页自由拖拽跨中线后，
 *   分屏上下栏实时跟随控件最新左右归属且一颗不丢。
 */
fun splitHorizontalRailsByMidline(
    effectiveCells: Map<HudEntry, HudPageCell>,
    box: GridBox,
    tallScreen: Boolean = false
): SplitHorizontalRails {
    if (box.cols <= 0 || effectiveCells.isEmpty()) return SplitHorizontalRails(emptyList(), emptyList())
    val leftHalf = ArrayList<Pair<HudEntry, HudPageCell>>()
    val rightHalf = ArrayList<Pair<HudEntry, HudPageCell>>()
    for ((entry, cell) in effectiveCells) {
        if (cell.isDefault) continue
        val pill = entry.pill ?: continue
        if (pill !in SPLIT_RAIL_PILLS) continue
        val span = finePageSpanOf(entry, tallScreen)
        // 用 2 倍整数坐标比较中心与中线（cell.col + span.cols/2f < box.cols/2f ⇔ cell.col*2 + span.cols < box.cols）
        val centerCol2 = cell.col * 2 + span.cols
        if (centerCol2 < box.cols) {
            leftHalf.add(entry to cell)
        } else {
            rightHalf.add(entry to cell)
        }
    }
    val comparator = compareBy<Pair<HudEntry, HudPageCell>>({ it.second.row }, { it.second.col })
    leftHalf.sortWith(comparator)
    rightHalf.sortWith(comparator)
    return SplitHorizontalRails(
        top = leftHalf.map { it.first },
        bottom = rightHalf.map { it.first }
    )
}

/** 新勾选控件在 GCD 细网格下的自动部署（与默认解耦格位联合避让，绝不覆盖或推挤已有控件）。 */
fun autoDeployNewHudEntryFine(
    table: HudLayoutTable,
    entry: HudEntry,
    visibleEntries: Set<HudEntry>,
    box: GridBox,
    tallScreen: Boolean = false,
    isLandscape: Boolean = true
): HudLayoutTable {
    if (table.pageCells.isEmpty() || box.cols <= 0 || box.rows <= 0) return table
    val span = finePageSpanOf(entry, tallScreen)
    val defaultCells = defaultFinePageCellsOf(visibleEntries, box, tallScreen, isLandscape)
    val effectiveOthers = effectiveFinePageCells(table, defaultCells, visibleEntries - entry, box, tallScreen)
    val reserved = finePageReservedChromeCells(box, tallScreen)
    val existing = table.pageCellOf(entry)
    if (existing != null) {
        val clamped = clampCellToBox(existing.toGridCell(), box, span).toPageCell()
        val test = finePageDropOf(clamped, effectiveOthers, entry, box, reserved, tallScreen)
        if (test == clamped) return table
    }
    val preferred = defaultCells[entry] ?: HudPageCell(0, 0)
    val landed = finePageDropOf(preferred, effectiveOthers, entry, box, reserved, tallScreen)
    return table.withPageCell(entry, landed)
}

/**
 * 页格占用判据：**哪些档被占**（挡不挡 [self] 的路），判据整块不相交。
 *
 * 就是 [blockingCells] 的页格版：行人复用 [blockingCells]（2026-11-25 起是**宽高占格矩形**：
 * 数值胶囊 3×1、姿态仪 2×3，整块都算占），只在两侧过 [toGridCell] / [toPageCell]
 * 这一座桥。**不在本文件另写一份占用逻辑**——两套判据分叉时，编辑页预览说"这格有人"而 P3 写表说
 * "没人"，正是 r2_rootcause §二 同类隐患 4 的形状。
 *
 * [residents] 的键是**锚点格**（与 [HudLayoutTable.residentsOf] 同义），[self] 为 null 是
 * "有人就算占"的旧口径（编辑页判"这一格能不能落"之外的用途），[mates] 是同组搭档（合对那一支）。
 *
 * ⚠ [cellHeightPx] / [rowPitchPx] 两个旧形参**保留只为过渡**：占格改由类型固定（[gridSpanOf]）之后
 * 它们不再参与判据；迁完旧用例后这一对形参应删除。
 */
@Suppress("UNUSED_PARAMETER")
fun pageCellsBlocked(
    residents: Map<HudPageCell, Collection<HudEntry>>,
    self: HudEntry?,
    mates: Set<HudEntry>,
    cellHeightPx: (HudEntry) -> Int,
    rowPitchPx: Int
): Set<HudPageCell> {
    val asGrid: Map<GridCell, Collection<HudEntry>> = residents.mapKeys { it.key.toGridCell() }
    return blockingCells(asGrid, self, mates, ::gridSpanOf).map { it.toPageCell() }.toSet()
}

/**
 * 页格**列**的存储层上限（P2 的 `G` 段钳制用）。
 *
 * 取"条目数 × 2"而不是手写一个魔法数：20 颗条目是这张表的物理上限，"每颗独占一列"的极端表也只要
 * 20 列，再留一倍余量给手改 prefs 造出的离谱列号。真正的"越区格"拦截在**运行时的**
 * [pageGridBoxOf]（安全区 ÷ 格长现算）——那一层才是权威，这一档只是存储层的宽容护栏，
 * 与 [gridColsCapOf] / [GridRowHardCap] 在 Dock 那一侧的分工同构（一个护栏一个上限，
 * 都不许变成"内容的函数"）。
 */
fun pageGridColCap(): Int = GridRowHardCap * 2

/**
 * 整页自由网格的统一占格表（类似 Windows 桌面「图标与网格对齐」）：
 * - 常规工具圆钮（含参考线/闪光灯/监看/曲线/光晕/色调/残影/降噪/音频/变焦/对焦/防抖/镜头）统一 2×2 格，
 *   确保所有工具控件尺寸与间距视觉完全等距一致；
 * - 水平俯仰仪 2×2 格、音量表 1×2 格；
 * - 参数读数项 2×1 格；顶栏信息段 4×1 格。
 */
fun pageSpanOf(entry: HudEntry): GridSpan = when (entry.kind) {
    HudEntryKind.READOUT -> GridSpan(2, 1)
    HudEntryKind.PILL -> when (entry.pill) {
        CamPill.SIZE, CamPill.STORAGE -> GridSpan(4, 1)
        CamPill.VOLUME -> GridSpan(1, 2)
        else -> GridSpan(2, 2)
    }
}

/**
 * 整页自由网格的落点吸附（类似 Windows 桌面「图标与网格对齐」）：
 * 将目标格钳入整屏网格盒 [box]，若目标格块未被其他已落位控件占用则精准落定，
 * 若被占用则自动就近吸附到最近空网格格位，绝不推挤或交换其他控件。
 */
fun pageDropOf(
    wanted: HudPageCell,
    pageCells: Map<HudEntry, HudPageCell>,
    self: HudEntry,
    box: GridBox
): HudPageCell {
    val span = pageSpanOf(self)
    val clamped = clampCellToBox(wanted.toGridCell(), box, span)
    val residents: Map<GridCell, Collection<HudEntry>> = buildMap {
        pageCells.forEach { (e, c) ->
            if (e != self && !c.isDefault) {
                val gc = c.toGridCell()
                val cur = this[gc]
                put(gc, if (cur == null) listOf(e) else cur + e)
            }
        }
    }
    val drop = cellDropOf(
        wanted = clamped,
        residents = residents,
        self = self,
        spanOf = ::pageSpanOf,
        cols = box.cols.coerceAtLeast(span.cols),
        rows = box.rows.coerceAtLeast(span.rows)
    )
    return drop.dropped.toPageCell()
}

/**
 * 页格**行**的存储层上限（P2 的 `G` 段钳制用）：沿用 [GridRowHardCap] 的量级（= 条目总数）。
 * 本机横屏运行时只有 10 行（见 `HudPageGridTest` 的手算档），所以 20 行这个上限从来没被合法数据
 * 碰到过——它只管手改 prefs。值本身一个字不改（改它等于改 Dock 那一侧的同一道闸）。
 */
fun pageGridRowCap(): Int = GridRowHardCap

/**
 * 录制页与编辑页共享的真实轨距网格边长（px）：以默认状态下左右轨相邻控件步距（[pitchDp]，
 * 手机横屏 54dp / 平板大屏 63dp）为标准，使一格精准对应一颗默认轨道控件的真实占距。
 */
fun railGridCellPx(pitchDp: Float, density: Float): Int =
    ceil(pitchDp * density.toDouble()).toInt().coerceAtLeast(1)

/**
 * 真实轨距全屏网格的占格表（以默认左右控件步距为 1 格基准）：
 * - 所有工具圆钮、俯仰仪、音量表、单个参数读数统一占 1×1 格（54×54dp / 63×63dp）；
 * - 顶栏宽幅信息段（分辨率/容量）占 4×1 格。
 */
fun railPageSpanOf(entry: HudEntry): GridSpan = when (entry.kind) {
    HudEntryKind.READOUT -> GridSpan(1, 1)
    HudEntryKind.PILL -> when (entry.pill) {
        CamPill.SIZE, CamPill.STORAGE -> GridSpan(4, 1)
        else -> GridSpan(1, 1)
    }
}

/**
 * 真实轨距全屏网格落点吸附：将目标格钳入整屏网格盒 [box]，避让已有控件与可选保留格，
 * 若被占用则自动就近吸附到最近空网格位，绝不推挤或交换已有控件。
 */
fun railPageDropOf(
    wanted: HudPageCell,
    pageCells: Map<HudEntry, HudPageCell>,
    self: HudEntry,
    box: GridBox,
    reservedCells: Set<HudPageCell> = emptySet()
): HudPageCell {
    val span = railPageSpanOf(self)
    val clamped = clampCellToBox(wanted.toGridCell(), box, span)
    val residents: Map<GridCell, Collection<HudEntry>> = buildMap {
        pageCells.forEach { (e, c) ->
            if (e != self && !c.isDefault) {
                val gc = c.toGridCell()
                val cur = this[gc]
                put(gc, if (cur == null) listOf(e) else cur + e)
            }
        }
        // 保留禁区（如底栏录制键 / 右上固定按钮）用占位哨兵写入居民表，使寻空位自动绕开
        reservedCells.forEach { rc ->
            if (!rc.isDefault) {
                val gc = rc.toGridCell()
                if (gc !in this) put(gc, listOf(HudEntry.of(HudItem.BITRATE)))
            }
        }
    }
    val effectiveSpanOf: (HudEntry) -> GridSpan = { e ->
        if (e == HudEntry.of(HudItem.BITRATE) && reservedCells.isNotEmpty() && e != self) GridSpan(1, 1)
        else railPageSpanOf(e)
    }
    val drop = cellDropOf(
        wanted = clamped,
        residents = residents,
        self = self,
        spanOf = effectiveSpanOf,
        cols = box.cols.coerceAtLeast(span.cols),
        rows = box.rows.coerceAtLeast(span.rows)
    )
    return drop.dropped.toPageCell()
}

/** 录制页、编辑页与自动布位引擎共享的「取景器常驻可见集」真源：未勾选的控件一律不出现。 */
fun hudVisibleEntriesFor(
    pillMask: Int,
    hudMask: Int,
    levelEnabled: Boolean,
    advancedOn: Boolean,
    isDefaultLayout: Boolean,
    recording: Boolean = false,
    audioEnabled: Boolean = false
): Set<HudEntry> {
    val hiddenPills = CamPill.hiddenOf(pillMask)
    val legacyProfile = hiddenPills == CamPill.hiddenOf(CamPill.DEFAULT_MASK)
    val advancedPills = setOf(CamPill.CURVE, CamPill.GLOW, CamPill.TONE, CamPill.ECHO)
    return buildSet {
        CamPill.ALL.filter { it !in hiddenPills }.filter { p ->
            when (p) {
                CamPill.LEVEL -> levelEnabled
                CamPill.VOLUME -> recording && audioEnabled
                else -> advancedOn || p !in advancedPills
            }
        }.forEach { add(HudEntry.of(it)) }
        if (isDefaultLayout && legacyProfile) {
            add(HudEntry.of(CamPill.TONE))
            add(HudEntry.of(CamPill.ECHO))
        }
        // 严格遵循设置页「取景器常驻功能 -> 显示项」勾选状态；默认 profile 下与画布 05 对齐补显 EV 与白平衡（3×2 六项）
        HudItem.typesOf(hudMask).forEach { add(HudEntry.of(it)) }
        if (isDefaultLayout && hudMask == HudItem.DEFAULT_MASK) {
            add(HudEntry.of(HudItem.EV))
            add(HudEntry.of(HudItem.WB))
        }
    }
}

/**
 * 新勾选控件的自动部署方案（当用户在「取景器常驻功能」中新勾选一个控件时调用）：
 * 1. 若用户从未在自由网格中摆放过控件（`pageCells.isEmpty()`），新控件自动按默认真实轨道呈现，
 *    保持自然对称排布，不强行写入 pageCells；
 * 2. 若用户已进入自由网格自定义排布（`pageCells.isNotEmpty()`）：
 *    - 优先复用该控件此前的历史格位（只要合法且不与当前已勾选控件冲突）；
 *    - 否则按该控件的语义归属区域计算首选锚格（左轨贴左、右轨贴右、俯仰仪右上、读数右下、
 *      顶栏左上、镜头底栏左），避开右上固定功能键与底栏居中录制键，沿最近空网格位自动落定，
 *      绝不覆盖或推挤用户已摆放好的控件。
 */
fun autoDeployNewHudEntry(
    table: HudLayoutTable,
    entry: HudEntry,
    visibleEntries: Set<HudEntry>,
    box: GridBox
): HudLayoutTable {
    if (table.pageCells.isEmpty() || box.cols <= 0 || box.rows <= 0) return table
    val span = railPageSpanOf(entry)
    val activePageCells = table.pageCells.filterKeys { it in visibleEntries && it != entry }
    // 避让顶部右侧固定按钮带（最后 3 列第 0 行）与底部居中录制键带（底行中段 3 列）
    val reserved = buildSet {
        if (box.cols >= 4 && box.rows >= 2) {
            for (c in (box.cols - 3).coerceAtLeast(0) until box.cols) add(HudPageCell(c, 0))
            val mid = box.cols / 2
            for (c in (mid - 1).coerceAtLeast(0)..(mid + 1).coerceAtMost(box.cols - 1)) {
                add(HudPageCell(c, box.rows - 1))
            }
        }
    }
    val existing = table.pageCellOf(entry)
    if (existing != null) {
        val clamped = clampCellToBox(existing.toGridCell(), box, span).toPageCell()
        val test = railPageDropOf(clamped, activePageCells, entry, box, reserved)
        if (test == clamped) return table
    }
    val leftRailSet = setOf(
        CamPill.DENOISE, CamPill.STAB, CamPill.ECHO,
        CamPill.TONE, CamPill.GLOW, CamPill.CURVE
    )
    val preferred = when (entry.kind) {
        HudEntryKind.READOUT -> HudPageCell(
            col = (box.cols - 3).coerceAtLeast(0),
            row = (box.rows - 2).coerceAtLeast(0)
        )
        HudEntryKind.PILL -> when (entry.pill) {
            CamPill.SIZE, CamPill.STORAGE -> HudPageCell(0, 0)
            CamPill.LEVEL -> HudPageCell((box.cols - 1).coerceAtLeast(0), 1.coerceAtMost(box.rows - 1))
            CamPill.LENS -> HudPageCell((box.cols / 2 - 2).coerceAtLeast(0), (box.rows - 1).coerceAtLeast(0))
            in leftRailSet -> HudPageCell(0, 1.coerceAtMost(box.rows - 1))
            else -> HudPageCell((box.cols - 1).coerceAtLeast(0), 1.coerceAtMost(box.rows - 1))
        }
    }
    val landed = railPageDropOf(preferred, activePageCells, entry, box, reserved)
    return table.withPageCell(entry, landed)
}

/** 安全区局部像素矩形（左/上含，右/下开）；用于编辑页底 Dock 旋转按钮的自适应避让。 */
data class HudRectPx(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2

    fun inflate(pad: Int): HudRectPx =
        if (pad <= 0) this else HudRectPx(left - pad, top - pad, right + pad, bottom + pad)

    fun intersects(other: HudRectPx): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom

    fun intersectionArea(other: HudRectPx): Long {
        val w = (minOf(right, other.right) - maxOf(left, other.left)).toLong()
        val h = (minOf(bottom, other.bottom) - maxOf(top, other.top)).toLong()
        return if (w > 0L && h > 0L) w * h else 0L
    }
}

/**
 * 计算编辑页底 Dock 悬浮旋转按钮的自适应落点（安全区局部 px）。
 *
 * 约束优先级：
 * 1. 严格保持安全区边缘留白 `x in minX..maxX && y in minY..maxY`，绝不触边；
 * 2. 严格不压录制 Dock 自身、不与任何 [obstacles] 相交；
 * 3. 默认优先右侧居中紧贴 Dock，靠右/靠左越界或受阻时依次尝试左侧、上方、下方，
 *    并沿当前合法侧边滑移错位；四周均被围堵时在全安全区网格内就近寻找空位。
 */
fun resolveDockRotateButtonOffsetPx(
    dockRect: HudRectPx,
    obstacles: List<HudRectPx>,
    areaW: Int,
    areaH: Int,
    buttonSizePx: Int,
    gapPx: Int,
    edgePadPx: Int,
    obstaclePadPx: Int = 0,
    stepPx: Int = (buttonSizePx / 3).coerceAtLeast(1)
): HudPointPx {
    if (areaW <= 0 || areaH <= 0) return HudPointPx(0, 0)
    val size = buttonSizePx.coerceAtLeast(1)
    val effPadX = edgePadPx.coerceAtLeast(0).coerceAtMost(((areaW - size) / 2).coerceAtLeast(0))
    val effPadY = edgePadPx.coerceAtLeast(0).coerceAtMost(((areaH - size) / 2).coerceAtLeast(0))
    val minX = effPadX
    val maxX = (areaW - effPadX - size).coerceAtLeast(minX)
    val minY = effPadY
    val maxY = (areaH - effPadY - size).coerceAtLeast(minY)
    val gap = gapPx.coerceAtLeast(0)
    val step = stepPx.coerceAtLeast(1)
    val safeObstacles = obstacles.filter { it.width > 0 && it.height > 0 }

    fun rectAt(x: Int, y: Int): HudRectPx = HudRectPx(x, y, x + size, y + size)

    fun fits(x: Int, y: Int, pad: Int): Boolean {
        if (x < minX || x > maxX || y < minY || y > maxY) return false
        val cand = rectAt(x, y)
        if (cand.intersects(dockRect)) return false
        for (obs in safeObstacles) {
            val blocked = if (pad > 0) obs.inflate(pad) else obs
            if (cand.intersects(blocked)) return false
        }
        return true
    }

    fun addVerticalLine(
        out: MutableList<HudPointPx>,
        x: Int,
        centerY: Int,
        dockTop: Int,
        dockBottom: Int
    ) {
        val anchors = LinkedHashSet<Int>()
        anchors.add(centerY.coerceIn(minY, maxY))
        anchors.add(dockTop.coerceIn(minY, maxY))
        anchors.add((dockBottom - size).coerceIn(minY, maxY))
        val span = maxOf(maxY - minY, (dockBottom - dockTop) + step * 2)
        var k = 1
        while (k * step <= span) {
            val dy = k * step
            anchors.add((centerY - dy).coerceIn(minY, maxY))
            anchors.add((centerY + dy).coerceIn(minY, maxY))
            k++
        }
        for (y in anchors) out.add(HudPointPx(x, y))
    }

    fun addHorizontalLine(
        out: MutableList<HudPointPx>,
        y: Int,
        centerX: Int,
        dockLeft: Int,
        dockRight: Int
    ) {
        val anchors = LinkedHashSet<Int>()
        anchors.add(centerX.coerceIn(minX, maxX))
        anchors.add(dockLeft.coerceIn(minX, maxX))
        anchors.add((dockRight - size).coerceIn(minX, maxX))
        val span = maxOf(maxX - minX, (dockRight - dockLeft) + step * 2)
        var k = 1
        while (k * step <= span) {
            val dx = k * step
            anchors.add((centerX - dx).coerceIn(minX, maxX))
            anchors.add((centerX + dx).coerceIn(minX, maxX))
            k++
        }
        for (x in anchors) out.add(HudPointPx(x, y))
    }

    fun scanSidePass(pad: Int): HudPointPx? {
        val rightX = dockRect.right + gap
        val leftX = dockRect.left - gap - size
        val topY = dockRect.top - gap - size
        val bottomY = dockRect.bottom + gap
        val centerY = (dockRect.centerY - size / 2).coerceIn(minY, maxY)
        val centerX = (dockRect.centerX - size / 2).coerceIn(minX, maxX)

        // Tier 1：四向紧贴正中锚位（右 → 左 → 上 → 下）
        if (rightX in minX..maxX && fits(rightX, centerY, pad)) return HudPointPx(rightX, centerY)
        if (leftX in minX..maxX && fits(leftX, centerY, pad)) return HudPointPx(leftX, centerY)
        if (topY in minY..maxY && fits(centerX, topY, pad)) return HudPointPx(centerX, topY)
        if (bottomY in minY..maxY && fits(centerX, bottomY, pad)) return HudPointPx(centerX, bottomY)

        // Tier 2：四边沿边对称错位扫描 + 四个外角位，取与 Dock 中心距离最近者
        val candidates = ArrayList<HudPointPx>()
        if (rightX in minX..maxX) addVerticalLine(candidates, rightX, centerY, dockRect.top, dockRect.bottom)
        if (leftX in minX..maxX) addVerticalLine(candidates, leftX, centerY, dockRect.top, dockRect.bottom)
        if (topY in minY..maxY) addHorizontalLine(candidates, topY, centerX, dockRect.left, dockRect.right)
        if (bottomY in minY..maxY) addHorizontalLine(candidates, bottomY, centerX, dockRect.left, dockRect.right)

        val topAnchorY = dockRect.top.coerceIn(minY, maxY)
        val bottomAnchorY = (dockRect.bottom - size).coerceIn(minY, maxY)
        val leftAnchorX = dockRect.left.coerceIn(minX, maxX)
        val rightAnchorX = (dockRect.right - size).coerceIn(minX, maxX)
        if (rightX in minX..maxX) {
            candidates.add(HudPointPx(rightX, topAnchorY))
            candidates.add(HudPointPx(rightX, bottomAnchorY))
        }
        if (leftX in minX..maxX) {
            candidates.add(HudPointPx(leftX, topAnchorY))
            candidates.add(HudPointPx(leftX, bottomAnchorY))
        }
        if (topY in minY..maxY) {
            candidates.add(HudPointPx(leftAnchorX, topY))
            candidates.add(HudPointPx(rightAnchorX, topY))
        }
        if (bottomY in minY..maxY) {
            candidates.add(HudPointPx(leftAnchorX, bottomY))
            candidates.add(HudPointPx(rightAnchorX, bottomY))
        }

        var best: HudPointPx? = null
        var bestDistSq = Long.MAX_VALUE
        for (p in candidates) {
            if (!fits(p.x, p.y, pad)) continue
            val dx = (p.x + size / 2L) - dockRect.centerX
            val dy = (p.y + size / 2L) - dockRect.centerY
            val dSq = dx * dx + dy * dy
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = p
            }
        }
        return best
    }

    fun axisSamples(min: Int, max: Int, stride: Int): List<Int> {
        if (min >= max) return listOf(min)
        val list = ArrayList<Int>()
        var v = min
        while (v < max) {
            list.add(v)
            v += stride
        }
        list.add(max)
        return list
    }

    fun scanGlobalPass(pad: Int): HudPointPx? {
        val xs = axisSamples(minX, maxX, step)
        val ys = axisSamples(minY, maxY, step)
        var best: HudPointPx? = null
        var bestDistSq = Long.MAX_VALUE
        for (y in ys) {
            for (x in xs) {
                if (!fits(x, y, pad)) continue
                val dx = (x + size / 2L) - dockRect.centerX
                val dy = (y + size / 2L) - dockRect.centerY
                val dSq = dx * dx + dy * dy
                if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    best = HudPointPx(x, y)
                }
            }
        }
        return best
    }

    val preferredPad = obstaclePadPx.coerceAtLeast(0)
    val passA = scanSidePass(preferredPad) ?: scanGlobalPass(preferredPad)
    if (passA != null) return passA
    val passB = scanSidePass(0) ?: scanGlobalPass(0)
    if (passB != null) return passB

    // Tier 4：极端满屏保底，优先 Dock 重叠最小、其次障碍重叠最小、再次距中心最近；仍严格不触边
    var best = HudPointPx(minX, minY)
    var bestDockOverlap = Long.MAX_VALUE
    var bestObsOverlap = Long.MAX_VALUE
    var bestDistSq = Long.MAX_VALUE
    val xs = axisSamples(minX, maxX, step)
    val ys = axisSamples(minY, maxY, step)
    for (y in ys) {
        for (x in xs) {
            val cand = rectAt(x, y)
            val dOverlap = cand.intersectionArea(dockRect)
            val oOverlap = safeObstacles.sumOf { cand.intersectionArea(it) }
            val dx = (x + size / 2L) - dockRect.centerX
            val dy = (y + size / 2L) - dockRect.centerY
            val dSq = dx * dx + dy * dy
            if (dOverlap < bestDockOverlap ||
                (dOverlap == bestDockOverlap && oOverlap < bestObsOverlap) ||
                (dOverlap == bestDockOverlap && oOverlap == bestObsOverlap && dSq < bestDistSq)
            ) {
                bestDockOverlap = dOverlap
                bestObsOverlap = oOverlap
                bestDistSq = dSq
                best = HudPointPx(x, y)
            }
        }
    }
    return best
}
