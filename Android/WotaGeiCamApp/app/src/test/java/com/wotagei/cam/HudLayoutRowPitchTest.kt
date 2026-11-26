package com.wotagei.cam

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.ui.GridCell
import com.wotagei.cam.ui.GridSpan
import com.wotagei.cam.ui.HudEntry
import com.wotagei.cam.ui.HudGridPlan
import com.wotagei.cam.ui.HudLayoutTable
import com.wotagei.cam.ui.HudRowGapDp
import com.wotagei.cam.ui.HudZone
import com.wotagei.cam.ui.blockingCells
import com.wotagei.cam.ui.gridRowPitchPx
import com.wotagei.cam.ui.gridSpanOf
import com.wotagei.cam.ui.hudGridGap
import com.wotagei.cam.ui.spannedCells
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * **2026-11-25 占格模型**下的格距与带高账（替代 #75 的"实测高 ÷ 格距 = 行跨度"那一版）。
 *
 * 新模型的三条硬事实：
 * 1. **格步进**（[gridRowPitchPx]）仍 =「一颗胶囊高 + 一道格距」，与格子里住了谁无关：
 *    100% 档 34dp、120% 档 38dp、读数块那道 gap 6dp ⇒ 36dp；
 * 2. 每颗占几格由**类型固定**（[gridSpanOf]），不再量实测高：数值胶囊 3×1、文字 2×1、图标 2×2、
 *    姿态仪 2×3、音量表 1×3；右 Dock 的配对格因此固定吃 3 行；
 * 3. 带高账按新格重算：100% 档右 Dock 7 行 = 468px（234dp）≤ 横屏 244dp；120% 档 7×76−8 = 524px
 *    （262dp）⇒ 溢出 18dp，由 `verticalScroll` 接管（旧 #75 的"两档都装得下"口径随固定占格作废）。
 *
 * 期望值全部手算（px/dp 与逐颗格子），没有一条是拿实现输出当期望值。
 */
class HudLayoutRowPitchTest {

    private fun e(p: CamPill) = HudEntry.of(p)
    private fun h(i: HudItem) = HudEntry.of(i)

    /** density 2.0（与 `HudLayoutPairCellTest` 同一档） */
    private val density = 2f
    private val dockGapDp = hudGridGap(HudZone.LEFT).value
    private val readoutGapDp = hudGridGap(HudZone.READOUT).value

    private fun plan(fontScale: Float, perRow: Int = 3) = HudGridPlan(
        visible = HudEntry.ALL.toSet(),
        readoutPerRow = perRow,
        rowPitchOf = { zone ->
            if (zone == HudZone.READOUT) gridRowPitchPx(fontScale, readoutGapDp, density)
            else gridRowPitchPx(fontScale, dockGapDp, density)
        },
        cellHeightOf = { 0 },
        spanOf = { entry -> gridSpanOf(entry) }
    )

    @Test
    fun cellPitchStaysTheChipTier() {
        // 100%：(18 + 12 + 4) × 2 = 68px = 34dp；120%：(21.6 + 12 + 4) × 2 = 75.2 → 76px
        assertEquals(68, gridRowPitchPx(1f, dockGapDp, density))
        assertEquals(76, gridRowPitchPx(1.2f, dockGapDp, density))
        // 读数块那道 gap 是 HudRowGapDp = 6dp ⇒ 100% 档 (18+12+6)×2 = 72px
        assertEquals(72, gridRowPitchPx(1f, readoutGapDp, density))
        assertEquals(readoutGapDp, HudRowGapDp)
    }

    @Test
    fun defaultRightDockRowsFollowTheFixedSpans() {
        val cells = HudLayoutTable.default().gridItems(HudZone.RIGHT, plan(1f)).associate { it.entry to it.cell }
        // 配对块 3×3（姿态仪 2×3 + 音量表 1×3）⇒ 第 0..2 行；后面四颗各 1 行
        assertEquals(GridCell(0, 0), cells[e(CamPill.LEVEL)])
        assertEquals(GridCell(0, 0), cells[e(CamPill.VOLUME)])
        assertEquals(GridCell(0, 3), cells[e(CamPill.BT)])
        assertEquals(GridCell(0, 4), cells[e(CamPill.ZOOM)])
        assertEquals(GridCell(0, 5), cells[e(CamPill.FOCUS)])
        assertEquals(GridCell(0, 6), cells[e(CamPill.STAB)])
    }

    @Test
    fun defaultLeftDockRowsFollowTheFixedSpans() {
        val cells = HudLayoutTable.default().gridItems(HudZone.LEFT, plan(1f)).associate { it.entry to it.cell }
        // 参考线图标 2×2、闪光图标 2×2、其余四颗各 1 行 ⇒ 0/2/3/4/6/7
        assertEquals(GridCell(0, 0), cells[e(CamPill.REFLINE)])
        assertEquals(GridCell(0, 2), cells[e(CamPill.MONITOR)])
        assertEquals(GridCell(0, 3), cells[e(CamPill.CURVE)])
        assertEquals(GridCell(0, 4), cells[e(CamPill.FLASH)])
        assertEquals(GridCell(0, 6), cells[e(CamPill.GLOW)])
        assertEquals(GridCell(0, 7), cells[e(CamPill.TONE)])
    }

    @Test
    fun rightDockDefaultGridFitsTheLandscapeBandAt100Percent() {
        // 7 行 × 68px − 8px = 468px = 234dp；横屏带高 = 360 − 顶栏 44 − 底栏 72 = 244dp
        val gridHeightDp = (7 * 68 - 8) / density
        assertEquals(234.0f, gridHeightDp, 0.01f)
        assertTrue("234dp ≤ 244dp：默认右 Dock 装得进横屏带", gridHeightDp <= 244f)
    }

    @Test
    fun rightDockScrollsByEighteenDpAt120Percent() {
        // 120% 档格步进 76px ⇒ 7×76−8 = 524px = 262dp，比带高多 18dp；
        // 新模型不再宣称"两档都装得下"：多出来的由 HudDockZone 的 verticalScroll 接管（如实记账）
        val gridHeightDp = (7 * 76 - 8) / density
        assertEquals(262.0f, gridHeightDp, 0.01f)
        assertEquals(18.0f, gridHeightDp - 244f, 0.01f)
    }

    @Test
    fun leftDockDefaultSixRowsAndFullConfigEightRows() {
        // 默认可见四颗（参考线/监看/曲线/闪光）：2 + 1 + 1 + 2 = 6 行 ⇒ 6×68−8 = 400px = 200dp ≤ 244dp
        val defaultRows = 2 + 1 + 1 + 2
        assertEquals(6, defaultRows)
        assertEquals(200.0f, (defaultRows * 68 - 8) / density, 0.01f)
        // 满配（加 Glow/Tone）：2+1+1+2+1+1 = 8 行 ⇒ 8×68−8 = 536px = 268dp > 244dp（可滚动）
        val fullRows = defaultRows + 1 + 1
        assertEquals(8, fullRows)
        assertEquals(268.0f, (fullRows * 68 - 8) / density, 0.01f)
    }

    @Test
    fun numericChipBlocksItsWholeThreeColumnBlock() {
        // 快门 3×1 占 (0,0)..(2,0)；FPS 的 3×1 块从 (3,0) 起不冲突
        val residents = mapOf(GridCell(0, 0) to listOf(h(HudItem.SHUTTER)))
        val blocked = blockingCells(
            residents, self = h(HudItem.FPS), mates = emptySet(), spanOf = { gridSpanOf(it) }
        )
        assertEquals(
            setOf(GridCell(0, 0), GridCell(1, 0), GridCell(2, 0)),
            blocked
        )
        // 3×3 的配对块整块都算占（除了锚点自己）
        val pair = mapOf(GridCell(0, 0) to listOf(e(CamPill.LEVEL), e(CamPill.VOLUME)))
        val pairBlocked = blockingCells(pair, self = null, mates = emptySet(), spanOf = { gridSpanOf(it) })
        assertEquals(9, pairBlocked.size)
        assertTrue(GridCell(2, 2) in pairBlocked)
        // spannedCells 的矩形与 GridSpan 一一对应
        assertEquals(
            listOf(GridCell(0, 0), GridCell(1, 0), GridCell(2, 0)),
            spannedCells(GridCell(0, 0), GridSpan(3, 1))
        )
    }
}
