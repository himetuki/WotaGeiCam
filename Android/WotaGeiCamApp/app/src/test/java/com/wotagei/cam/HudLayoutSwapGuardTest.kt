package com.wotagei.cam

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.source.KotlinSourceScan
import com.wotagei.cam.ui.GridCell
import com.wotagei.cam.ui.HudEntry
import com.wotagei.cam.ui.HudGridPlan
import com.wotagei.cam.ui.HudLayoutTable
import com.wotagei.cam.ui.HudZone
import com.wotagei.cam.ui.cellDropOf
import com.wotagei.cam.ui.freeCellNear
import com.wotagei.cam.ui.gridColsCapOf
import com.wotagei.cam.ui.gridSpanOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「编辑控件位置」落点守门 —— **2026-11-25 用户定版：取消控件间吸附，只保留吸附到容器格网**。
 *
 * 旧版（#74 后果修复那套「同格交换 + 判据 A/B + 搭档豁免」）随需求作废：现在拖到任何已被别人占的
 * **块**上都不交换、不推挤，被拖那颗就近落到空格，住户原地不动。
 *
 * 本文件钉三件事（每条都写明"退回旧实现时这条会红"）：
 * 1. **取消交换**：目标块被占 ⇒ `dropped` 是最近空格、`moved` 恒空、住户存储格不变；
 * 2. **宽块整块占**：3×1 的数值胶囊挡住它右边两格，拖到块中间也会被让开；
 * 3. **预览与写表同 caps**：`snapOf` 的 `cellDropOf` 喂 `gridColsCapOf(zone)` + `GridRowHardCap`，
 *    与 `placeEntryAt` 逐字同源（r2_rootcause §二 同类隐患 4 的那条老账，占格模型下继续钉）。
 */
class HudLayoutSwapGuardTest {

    private fun e(p: CamPill) = HudEntry.of(p)
    private fun h(i: HudItem) = HudEntry.of(i)

    /** 与生产同一个 span 分类表（数值胶囊 3×1、姿态仪 2×3、音量表 1×3、图标 2×2、文字 2×1） */
    private fun planOf(vararg visible: HudEntry) = HudGridPlan(
        visible = visible.toSet(),
        readoutPerRow = 3,
        rowPitchOf = { 30 },
        cellHeightOf = { 0 },
        spanOf = { gridSpanOf(it) }
    )

    /** 写表之后：渲染解析（`gridItems`）逐颗 == 存储格（`cellsOf`）。"渲染格 == 存储格"的桥。 */
    private fun assertBridge(zone: HudZone, table: HudLayoutTable, plan: HudGridPlan, label: String) {
        val stored = table.cellsOf(zone)
        val rendered = table.gridItems(zone, plan).associate { it.entry to it.cell }
        for ((entry, cell) in rendered) {
            assertEquals("$label：$entry 渲染格 != 存储格（自相矛盾的表又回来了）", stored[entry], cell)
        }
    }

    // ---------------------------------------------------------------- 一、取消交换

    @Test
    fun dropOnOccupiedCellFallsToNearestFreeCellAndKeepsOccupant() {
        // 监看占 (0,2) 的 2×1 块；把参考线（2×2）拖到 (0,2)。
        // 旧实现会"交换"（监看挪到参考线原格）；新实现：监看原地不动，参考线落到最近的整块空格。
        val residents = mapOf(
            GridCell(0, 0) to listOf(e(CamPill.REFLINE)),
            GridCell(0, 2) to listOf(e(CamPill.MONITOR))
        )
        val drop = cellDropOf(
            wanted = GridCell(0, 2),
            residents = residents,
            self = e(CamPill.REFLINE),
            spanOf = { gridSpanOf(it) },
            cols = gridColsCapOf(HudZone.LEFT),
            rows = HudEntry.ALL.size
        )
        assertTrue("取消交换后 moved 必须为空", drop.moved.isEmpty())
        assertEquals(
            "参考线（2×2）最近的可落块：d=1 里 (0,3) 的整块空着（(0,1) 被 (0,2) 的块挡住）",
            GridCell(0, 3), drop.dropped
        )
        // 写表侧同一条裁决 + 住户不动
        val plan = planOf(e(CamPill.REFLINE), e(CamPill.MONITOR))
        val written = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.MONITOR), HudZone.LEFT, 1, GridCell(0, 2), plan)
            .placeEntryAt(e(CamPill.REFLINE), HudZone.LEFT, 0, GridCell(0, 2), plan)
        assertEquals("监看原地不动", GridCell(0, 2), written.cellsOf(HudZone.LEFT).getValue(e(CamPill.MONITOR)))
        assertBridge(HudZone.LEFT, written, plan, "取消交换")
    }

    @Test
    fun dropOnOwnPartnerCellNoLongerReformsThePair() {
        // 默认配对（姿态仪 + 音量表 共格 (0,0)，整块 3×3）在；把音量表拆出去后再拖回 (0,0)。
        // 旧实现"搭档豁免"会让它合回去；新实现：搭档也是"别人"，那一块被占 ⇒ 就近落空格。
        val residents = mapOf(GridCell(0, 0) to listOf(e(CamPill.LEVEL)))
        val drop = cellDropOf(
            wanted = GridCell(0, 0),
            residents = residents,
            self = e(CamPill.VOLUME),
            spanOf = { gridSpanOf(it) },
            cols = gridColsCapOf(HudZone.RIGHT),
            rows = HudEntry.ALL.size
        )
        assertTrue("不再有搭档豁免", drop.dropped != GridCell(0, 0))
        assertTrue("moved 恒空", drop.moved.isEmpty())
    }

    @Test
    fun wideNumericChipBlocksItsWholeThreeColumnBlock() {
        // 快门（3×1）占 (0,0)..(2,0)；FPS（3×1）拖到 (1,0)（压在快门块中间）⇒ 不能落 (1,0)
        val residents = mapOf(GridCell(0, 0) to listOf(h(HudItem.SHUTTER)))
        val drop = cellDropOf(
            wanted = GridCell(1, 0),
            residents = residents,
            self = h(HudItem.FPS),
            spanOf = { gridSpanOf(it) },
            cols = gridColsCapOf(HudZone.READOUT),
            rows = HudEntry.ALL.size
        )
        assertTrue("3 格宽块的中间格必须算占", drop.dropped != GridCell(1, 0))
        assertEquals("最近空格是下一行靠左那格 (1,1)（d=1 行主序首个整块不撞的候选）", GridCell(1, 1), drop.dropped)
    }

    // ---------------------------------------------------------------- 二、带边界：预览与写表同 caps

    @Test
    fun previewAndWritePathReadTheSameCaps() {
        // 行为证据：同一组占位用"存储层上限"与"带盒档数"会给出不同落点 ⇒ 两页必须喂同一个源。
        // 参考线 2×2、目标 (0,2) 被监看的 2×1 挡着：
        val residents = mapOf(GridCell(0, 2) to listOf(e(CamPill.MONITOR)))
        fun dropWith(rows: Int) = cellDropOf(
            wanted = GridCell(0, 2),
            residents = residents,
            self = e(CamPill.REFLINE),
            spanOf = { gridSpanOf(it) },
            cols = gridColsCapOf(HudZone.LEFT),
            rows = rows
        )
        assertEquals("写表侧（20 行）落 (0,3)", GridCell(0, 3), dropWith(HudEntry.ALL.size).dropped)
        // 带盒只有 1 行：2×2 的块根本放不下，freeCellNear 把钳回带内的 wanted 原样还回（(0,0)）
        assertEquals("带盒侧（1 行）只能还回 (0,0)", GridCell(0, 0), dropWith(1).dropped)
        assertTrue(
            "两个 rows 源在带边界上必须分叉（若哪天上限被改得与带盒一样，本条自己红）",
            dropWith(HudEntry.ALL.size).dropped != dropWith(1).dropped
        )

        // 源码钉扎：预览侧（snapOf）与写表侧（placeEntryAt）必须喂同一对 caps
        val masked = KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("ui/HudLayoutEditor.kt"))
        val sameZoneCall = callArgsOf(KotlinSourceScan.bodyOf(masked, "snapOf"), "cellDropOf")
        assertTrue(
            "snapOf 的 cellDropOf 必须喂 cols = gridColsCapOf(zone)（与写表侧同一个函数）",
            sameZoneCall.contains("cols = gridColsCapOf(zone)")
        )
        assertTrue(
            "snapOf 的 cellDropOf 必须喂 rows = GridRowHardCap（与写表侧同一个常量）",
            sameZoneCall.contains("rows = GridRowHardCap")
        )
        assertFalse(
            "snapOf 的 cellDropOf 不许喂 box.cols / box.rows——那就是 T9 抓到的不同源",
            sameZoneCall.contains("box.cols") || sameZoneCall.contains("box.rows")
        )
        val writeMasked = KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("ui/HudLayout.kt"))
        val writeCall = callArgsOf(KotlinSourceScan.bodyOf(writeMasked, "placeEntryAt"), "cellDropOf")
        assertTrue(
            "写表侧必须仍喂 gridColsCapOf(target)",
            writeCall.contains("gridColsCapOf(target)")
        )
        assertTrue("写表侧必须仍喂 GridRowHardCap", writeCall.contains("GridRowHardCap"))
    }

    @Test
    fun freeCellNearNeverReturnsABlockThatCoversAnOccupant() {
        // 纯算术守门：3×1 的块在 (2,0) 被占时，2×1 的候选整块不许与它相交
        val occupied = setOf(GridCell(2, 0))
        val near = freeCellNear(
            wanted = GridCell(2, 0),
            occupied = occupied,
            cols = 6,
            rows = 6,
            span = gridSpanOf(e(CamPill.MONITOR))
        )
        val block = (0 until 2).map { GridCell(near.col + it, near.row) }
        assertTrue("落点 $near 的整块 $block 不许压在 (2,0) 上", GridCell(2, 0) !in block)
    }

    // ---------------------------------------------------------------- 辅助

    /**
     * 取某次调用的整个参数表（按圆括号配平）。入参先用 [KotlinSourceScan.codeOnly] 遮蔽过，
     * 串与注释里不会有没配平的圆括号，所以这里的计数是安全的。
     */
    private fun callArgsOf(text: String, call: String): String {
        val at = text.indexOf(call)
        assertTrue("源码里找不到 $call 调用", at >= 0)
        var i = text.indexOf('(', at)
        assertTrue("$call 之后没有参数表", i >= 0)
        var depth = 0
        while (i < text.length) {
            when (text[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return text.substring(at, i + 1)
                }
            }
            i++
        }
        throw AssertionError("$call 的参数表没有配平——守卫不能在没有输入的情况下算通过")
    }
}
