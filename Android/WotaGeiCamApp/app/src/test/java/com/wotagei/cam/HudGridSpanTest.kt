package com.wotagei.cam

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.ui.GridCell
import com.wotagei.cam.ui.GridSpan
import com.wotagei.cam.ui.HudEntry
import com.wotagei.cam.ui.HudGridPlan
import com.wotagei.cam.ui.HudLayoutTable
import com.wotagei.cam.ui.HudZone
import com.wotagei.cam.ui.cellDropOf
import com.wotagei.cam.ui.combinedGridSpan
import com.wotagei.cam.ui.defaultCellsOf
import com.wotagei.cam.ui.gridSpanOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2026-11-25 用户定版：**可变占格布局 + 取消控件间吸附**。
 *
 * 三条硬要求各有一组用例钉着：
 * 1. **格 = 数值胶囊高**，数值胶囊统一 **3 单位宽 × 1 单位高**（用户原话）；
 * 2. 所有控件分类成几种固定占格（[gridSpanOf]），不再按实测宽高现算；
 * 3. 拖到已占格**不交换**，只就近落到空格（[cellDropOf]），别颗一颗不动。
 *
 * 期望值全部手算，不拿实现自己的输出互相比（AGENTS 那条"恒等式不算证明"）。
 */
class HudGridSpanTest {

    private fun plan(visible: Set<HudEntry> = HudEntry.ALL.toSet(), perRow: Int = 3) = HudGridPlan(
        visible = visible,
        readoutPerRow = perRow,
        rowPitchOf = { 30 },
        cellHeightOf = { 0 },
        spanOf = { entry -> gridSpanOf(entry) }
    )

    private fun e(p: CamPill) = HudEntry.of(p)
    private fun h(i: HudItem) = HudEntry.of(i)

    // ---------------------------------------------------------------- 占格分类表

    @Test
    fun numericReadoutChipsAreThreeWideByOneHigh() {
        for (item in HudItem.ALL) {
            assertEquals(
                "数值胶囊「${item.name}」必须统一 3×1（3 单位宽 × 1 单位高）",
                GridSpan(3, 1),
                gridSpanOf(h(item))
            )
        }
    }

    @Test
    fun levelAndVolumeKeepTheirTallContentSpans() {
        // 姿态仪 54×72dp 自绘件：宽 2 格、高 3 格；音量表 28×71dp：宽 1 格、高 3 格
        assertEquals(GridSpan(2, 3), gridSpanOf(e(CamPill.LEVEL)))
        assertEquals(GridSpan(1, 3), gridSpanOf(e(CamPill.VOLUME)))
    }

    @Test
    fun iconButtonsAreTwoByTwo() {
        // WotaIconButton 38dp 见方 > 一格 30dp ⇒ 2×2
        assertEquals(GridSpan(2, 2), gridSpanOf(e(CamPill.REFLINE)))
        assertEquals(GridSpan(2, 2), gridSpanOf(e(CamPill.FLASH)))
    }

    @Test
    fun textPillsAreTwoWideByOneHigh() {
        for (pill in listOf(
            CamPill.MONITOR, CamPill.CURVE, CamPill.GLOW, CamPill.TONE,
            CamPill.BT, CamPill.ZOOM, CamPill.FOCUS, CamPill.STAB
        )) {
            assertEquals("文字胶囊「${pill.name}」按 2×1", GridSpan(2, 1), gridSpanOf(e(pill)))
        }
    }

    @Test
    fun pairCellAddsWidthsAndTakesMaxHeight() {
        // 姿态仪 2×3 与音量表 1×3 并排：宽 2+1=3、高 max(3,3)=3
        assertEquals(
            GridSpan(3, 3),
            combinedGridSpan(listOf(gridSpanOf(e(CamPill.LEVEL)), gridSpanOf(e(CamPill.VOLUME))))
        )
        // 高取最大、不是求和：2×3 + 1×1 = 3×3
        assertEquals(GridSpan(3, 3), combinedGridSpan(listOf(GridSpan(2, 3), GridSpan(1, 1))))
    }

    // ---------------------------------------------------------------- 默认表按占格推进

    @Test
    fun readoutDefaultCellsAdvanceByThreeColumns() {
        val order = HudItem.ALL.map { h(it) }
        val cells = defaultCellsOf(HudZone.READOUT, order, plan(perRow = 3))
        // 一行 3 颗：col 0 / 3 / 6，row 0；第二行 row 1
        assertEquals(GridCell(0, 0), cells[h(HudItem.SHUTTER)])
        assertEquals(GridCell(3, 0), cells[h(HudItem.FPS)])
        assertEquals(GridCell(6, 0), cells[h(HudItem.BITRATE)])
        assertEquals(GridCell(0, 1), cells[h(HudItem.ISO)])
        assertEquals(GridCell(3, 1), cells[h(HudItem.EV)])
        assertEquals(GridCell(6, 1), cells[h(HudItem.WB)])
        assertEquals(GridCell(0, 2), cells[h(HudItem.ZOOM)])
    }

    @Test
    fun rightDockDefaultCellsPairTakesThreeRowsThenChipsOneRowEach() {
        val order = listOf(
            e(CamPill.LEVEL), e(CamPill.VOLUME), e(CamPill.BT),
            e(CamPill.ZOOM), e(CamPill.FOCUS), e(CamPill.STAB)
        )
        val cells = defaultCellsOf(HudZone.RIGHT, order, plan())
        // 配对格占 3 行（高 3 格）：两颗共用 (0,0)
        assertEquals(GridCell(0, 0), cells[e(CamPill.LEVEL)])
        assertEquals(GridCell(0, 0), cells[e(CamPill.VOLUME)])
        // 后续每颗 1 行：BT 从第 3 行起
        assertEquals(GridCell(0, 3), cells[e(CamPill.BT)])
        assertEquals(GridCell(0, 4), cells[e(CamPill.ZOOM)])
        assertEquals(GridCell(0, 5), cells[e(CamPill.FOCUS)])
        assertEquals(GridCell(0, 6), cells[e(CamPill.STAB)])
    }

    @Test
    fun leftDockDefaultCellsUseEachItemsOwnHeight() {
        val order = listOf(
            e(CamPill.REFLINE), e(CamPill.MONITOR), e(CamPill.CURVE), e(CamPill.FLASH)
        )
        val cells = defaultCellsOf(HudZone.LEFT, order, plan())
        // 参考线图标 2 行 ⇒ 监看从第 2 行起；闪光 2 行 ⇒ 它自己占第 4、5 行
        assertEquals(GridCell(0, 0), cells[e(CamPill.REFLINE)])
        assertEquals(GridCell(0, 2), cells[e(CamPill.MONITOR)])
        assertEquals(GridCell(0, 3), cells[e(CamPill.CURVE)])
        assertEquals(GridCell(0, 4), cells[e(CamPill.FLASH)])
    }

    // ---------------------------------------------------------------- 取消控件间吸附

    @Test
    fun dropOnOccupiedCellFallsToNearestFreeCellWithoutMovingTheOccupant() {
        val bt = e(CamPill.BT)
        val zoom = e(CamPill.ZOOM)
        // 住户：BT 在 (0,3)，占 2×1（宽 2、高 1）
        val residents = mapOf(GridCell(0, 3) to listOf(bt))
        val drop = cellDropOf(
            wanted = GridCell(0, 3),
            residents = residents,
            self = zoom,
            spanOf = { entry -> gridSpanOf(entry) },
            cols = 6,
            rows = 20
        )
        // 不交换：BT 的格子不在 moved 里（moved 恒空），ZOOM 落到最近空格 (0,2)
        //（曼哈顿 d=1 的行主序：row 0 的 (0,0)/(1,0) 被 BT 块挡住；row 1 的 (0,2) 先于 (0,4)）
        assertTrue("取消交换后 moved 必须为空", drop.moved.isEmpty())
        assertEquals(GridCell(0, 2), drop.dropped)
    }

    @Test
    fun dropOnFreeCellLandsExactlyThere() {
        val zoom = e(CamPill.ZOOM)
        val drop = cellDropOf(
            wanted = GridCell(0, 5),
            residents = mapOf(GridCell(0, 3) to listOf(e(CamPill.BT))),
            self = zoom,
            spanOf = { entry -> gridSpanOf(entry) },
            cols = 6,
            rows = 20
        )
        assertEquals(GridCell(0, 5), drop.dropped)
        assertTrue(drop.moved.isEmpty())
    }

    @Test
    fun dropOntoOwnPartnerCellIsNotASpecialCaseAnymore() {
        val level = e(CamPill.LEVEL)
        val volume = e(CamPill.VOLUME)
        // 默认配对格 (0,0) 被音量表占着：把姿态仪拖过去 ⇒ 不再"合回配对"，而是就近空格
        val residents = mapOf(GridCell(0, 0) to listOf(volume))
        val drop = cellDropOf(
            wanted = GridCell(0, 0),
            residents = residents,
            self = level,
            spanOf = { entry -> gridSpanOf(entry) },
            cols = 6,
            rows = 20
        )
        assertTrue("取消控件间吸附后不再有搭档豁免", drop.dropped != GridCell(0, 0))
        assertTrue(drop.moved.isEmpty())
    }

    @Test
    fun wideChipBlocksItsWholeThreeColumnBlock() {
        val shutter = h(HudItem.SHUTTER)   // 3×1
        val fps = h(HudItem.FPS)           // 3×1
        // 快门占 (0,0) 的 3 格宽块；FPS 拖到 (1,0)（压在快门块中间）⇒ 不能落 (1,0)
        val residents = mapOf(GridCell(0, 0) to listOf(shutter))
        val drop = cellDropOf(
            wanted = GridCell(1, 0),
            residents = residents,
            self = fps,
            spanOf = { entry -> gridSpanOf(entry) },
            cols = 9,
            rows = 20
        )
        assertTrue("3 格宽块的中间格必须算占", drop.dropped != GridCell(1, 0))
    }

    // ---------------------------------------------------------------- v2 → v3 迁移

    @Test
    fun v2ColumnsAreScaledByThreeOnDecode() {
        // v2：BT 被摆在旧第 1 列第 0 行；v3 的格列 = 3
        val table = HudLayoutTable.decode("v2;R,-1,-1,P0,P1,P2:1.0")
        assertEquals(GridCell(3, 0), table.cellsOf(HudZone.RIGHT)[e(CamPill.BT)])
    }

    @Test
    fun v2RowIsKeptUnchanged() {
        // 行不换算；列 2×3=6 被存储层上限（右 Dock 6 格列 ⇒ 0..5）钳到 5
        val table = HudLayoutTable.decode("v2;R,-1,-1,P0,P1,P2:2.3")
        assertEquals(GridCell(5, 3), table.cellsOf(HudZone.RIGHT)[e(CamPill.BT)])
    }

    @Test
    fun encodeWritesV3() {
        val table = HudLayoutTable.default()
            .placeEntryAt(
                e(CamPill.BT), HudZone.RIGHT, 2, GridCell(0, 5), plan()
            )
        assertTrue("保存串必须抬到 v3", table.encode().startsWith("v3;"))
    }
}
