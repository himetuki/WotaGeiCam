package com.wotagei.cam

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.ui.GridAnchor
import com.wotagei.cam.ui.GridCell
import com.wotagei.cam.ui.GridRowGrowthRows
import com.wotagei.cam.ui.HudAreaDp
import com.wotagei.cam.ui.HudEntry
import com.wotagei.cam.ui.HudGridPlan
import com.wotagei.cam.ui.HudLayoutTable
import com.wotagei.cam.ui.HudPointDp
import com.wotagei.cam.ui.HudPointPx
import com.wotagei.cam.ui.HudRectDp
import com.wotagei.cam.ui.HudSizePx
import com.wotagei.cam.ui.HudZone
import com.wotagei.cam.ui.cellAtPointer
import com.wotagei.cam.ui.cellDropOf
import com.wotagei.cam.ui.cellGroupMatesOf
import com.wotagei.cam.ui.cellOffsetPx
import com.wotagei.cam.ui.cellSlotLeftPx
import com.wotagei.cam.ui.cellPlaceOffsetPx
import com.wotagei.cam.ui.clampCellToBox
import com.wotagei.cam.ui.clampStoredCell
import com.wotagei.cam.ui.defaultCellsOf
import com.wotagei.cam.ui.dropZoneOf
import com.wotagei.cam.ui.editableGridRowsOf
import com.wotagei.cam.ui.freeCellNear
import com.wotagei.cam.ui.gridBoxOf
import com.wotagei.cam.ui.gridColFromEndOf
import com.wotagei.cam.ui.gridColsCapOf
import com.wotagei.cam.ui.gridSpanOf
import com.wotagei.cam.ui.gridPitchOf
import com.wotagei.cam.ui.gridPlacementOf
import com.wotagei.cam.ui.gridSizePx
import com.wotagei.cam.ui.hudRowGroups
import com.wotagei.cam.ui.reservedGridColsOf
import com.wotagei.cam.ui.reservedGridRowsOf
import com.wotagei.cam.ui.resolveCells
import com.wotagei.cam.ui.zoneBandYRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 任务 #74：把「编辑控件」的容器内位置模型从**有序列表**改成**固定格子**。
 *
 * 用户原话是「移到一项其他项也会同时移动，这是极大的限制」，所以本文件的**主用例不是"逻辑上不会动"，
 * 而是逐颗列出格子与屏幕坐标**，证明它们一字未变。
 *
 * 恒等式与真断言的分工（AGENTS.md 明写那条）：
 * - 屏幕坐标一律用**手摆的格长**（50×30、90×42 这种）喂进 [cellOffsetPx]，期望值是人能口算出来的数，
 *   不是"由实现自己算出来再与自己比"；
 * - [gridPitchOfInvertsGridSizePx] 那对正反算式必须互逆，且**改坏任何一侧都会红**；
 * - 默认格子逐颗点名（(0,0)/(1,0)/(0,1)…），所以把 `defaultCellsOf` 换成任何手抄坐标表都会红。
 */
class HudLayoutGridTest {

    /**
     * 手摆的一帧网格输入：行距与 [pitch] 的纵向同值（30px），**实测高一律 0**。
     *
     * 0 = "这一帧还没量到" ⇒ [com.wotagei.cam.ui.cellRowSpan] 恒为 1 ⇒ 本文件那些逐颗点名的行号
     * 与 #74 那一版**一字不动**。跨度本身的行为在 `HudLayoutRowPitchTest` 里喂真实高度另开一组，
     * 这样"改了跨度算式会不会悄悄动到独立性/钳制的老账"在本文件就红不了——它红只可能是有人动了
     * 独立性那条路，测的各自是各自的事。
     */
    private fun planPerRow(perRow: Int) = HudGridPlan(
        visible = HudEntry.ALL.toSet(),
        readoutPerRow = perRow,
        rowPitchOf = { 30 },
        cellHeightOf = { 0 },
        spanOf = { gridSpanOf(it) }
    )

    private val planAll = planPerRow(3)
    private fun e(p: CamPill) = HudEntry.of(p)
    private fun h(i: HudItem) = HudEntry.of(i)

    /** 手摆的格长（dp 无关，纯 px）：证明"格子 → 坐标"这条算式与容器里有几颗、谁在前都无关 */
    private val pitch = HudSizePx(50, 30)

    /**
     * #80 之后 [cellAtPointer] 多了三个形参（[gridWidthPx]/[gapPx]/[colFromEnd]），只有"从右往里数"
     * 那一支读前两个。这里给一个够宽的名义格网与 0 行距：fromStart 那一支的结果与改前逐字同值，
     * 本文件的逆算用例都测 fromStart（"从右往里数"那一支在 #80 那组新用例里单独打）。
     */
    private fun cellAt(pointer: HudPointPx, origin: HudPointPx, size: HudSizePx) =
        cellAtPointer(pointer, origin, size, gridWidthPx = 5 * size.width, gapPx = 0, colFromEnd = false)

    private fun cells(zone: HudZone, table: HudLayoutTable = HudLayoutTable.default()) =
        table.gridItems(zone, planAll).associate { it.entry to it.cell }

    // ---------- 一、默认表结构性等于今天的排布 ----------

    @Test
    fun defaultLatticeIsTheTodayRowGroups() {
        // 左 Dock：单列，按各颗固定占格推进（参考线图标 2×2、闪光图标 2×2）
        val left = cells(HudZone.LEFT)
        assertEquals(GridCell(0, 0), left[e(CamPill.REFLINE)])
        assertEquals(GridCell(0, 2), left[e(CamPill.MONITOR)])
        assertEquals(GridCell(0, 3), left[e(CamPill.CURVE)])
        assertEquals(GridCell(0, 4), left[e(CamPill.FLASH)])
        // 右 Dock：姿态仪 + 音量表并排共格 (0,0)（配对块 3×3），后面每颗 1 行
        val right = cells(HudZone.RIGHT)
        assertEquals(GridCell(0, 0), right[e(CamPill.LEVEL)])
        assertEquals("音量表与姿态仪**共用第 0 行第 0 列**（配对同格 ⇒ 单列网格）", GridCell(0, 0), right[e(CamPill.VOLUME)])
        assertEquals(GridCell(0, 3), right[e(CamPill.BT)])
        assertEquals(GridCell(0, 4), right[e(CamPill.ZOOM)])
        assertEquals(GridCell(0, 5), right[e(CamPill.FOCUS)])
        assertEquals(GridCell(0, 6), right[e(CamPill.STAB)])
        // 这一枚容器的默认形态**只有一列**：任何一颗都不许落在第 1 列
        assertEquals("右 Dock 默认是单列网格（有第二列就是把宽度账做反的那一步）", setOf(0), right.values.map { it.col }.toSet())
        // 读数块：一行 3 颗、每颗 3 格宽 ⇒ 列 0 / 3 / 6
        val readout = cells(HudZone.READOUT)
        assertEquals(GridCell(0, 0), readout[h(HudItem.SHUTTER)])
        assertEquals(GridCell(6, 0), readout[h(HudItem.BITRATE)])
        assertEquals(GridCell(0, 1), readout[h(HudItem.ISO)])
        assertEquals(GridCell(6, 1), readout[h(HudItem.WB)])
        assertEquals(GridCell(0, 2), readout[h(HudItem.ZOOM)])
        // 默认表里**一个显式格子都不许有**：默认值走推导，手抄就会与实现分叉
        for (z in HudZone.ALL) assertTrue("${z.key} 段默认表不该有显式格子", HudLayoutTable.default().cellsOf(z).isEmpty())
    }

    @Test
    fun readoutLatticeFollowsThePerRowTier() {
        // 同一张默认表、只换分行档：1 颗一列时 7 颗 7 行；3 颗一列时 3 行。
        // 这条钉的是"推导读的是 hudRowGroups 的档"，把 perRow 写死成常量的实现会当场红
        val order = HudLayoutTable.defaultOrderOf(HudZone.READOUT)
        assertEquals(GridCell(0, 6), defaultCellsOf(HudZone.READOUT, order, planPerRow(1))[h(HudItem.ZOOM)])
        assertEquals(GridCell(0, 2), defaultCellsOf(HudZone.READOUT, order, planPerRow(3))[h(HudItem.ZOOM)])
        // 与 hudRowGroups 逐行对齐（推导尺子只有一把）；列号按每颗自己的占格宽累加（数值胶囊 3 格）
        val two = defaultCellsOf(HudZone.READOUT, order, planPerRow(2))
        val groups = hudRowGroups(HudZone.READOUT, order, perRow = 2)
        groups.forEachIndexed { row, group ->
            var col = 0
            group.forEachIndexed { index, entry ->
                assertEquals("第 $row 行第 $index 颗的列号", GridCell(col, row), two[entry])
                col += gridSpanOf(entry).cols
            }
        }
    }

    @Test
    fun nonGridZonesNeverGetCells() {
        // 顶栏与底栏**本批不上网格**（W/2 居中不变量与容量段三档取位，理由见 HudZone.isGrid 的枚举头）：
        // 它们拿到的格子必须恒为哨兵，渲染那一路才不会误读
        assertTrue(HudLayoutTable.default().gridItems(HudZone.TOP, planAll).all { it.cell.isDefault })
        assertTrue(HudLayoutTable.default().gridItems(HudZone.BOTTOM, planAll).all { it.cell.isDefault })
        assertEquals(1, gridColsCapOf(HudZone.TOP))
        assertEquals(emptySet<GridCell>(), HudLayoutTable.default().occupiedCells(HudZone.TOP, planAll))
    }

    // ---------- 二、独立性：本任务唯一的验收口径 ----------

    @Test
    fun movingLeftDockSecondEntryLeavesEveryOtherCellAndOffsetUntouched() {
        // 场景一：「把左 Dock 第 2 颗（屏幕监看）拖到第 4 行」。
        // 逐颗列出改前/改后的格子与屏幕坐标（格长按手摆的 50×30 px，与实现无关）。
        val before = cells(HudZone.LEFT)
        val beforePx = before.mapValues { (_, c) -> c to cellOffsetPx(c, pitch) }
        val after = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.MONITOR), HudZone.LEFT, 3, GridCell(0, 4), planAll)
            .let { cells(HudZone.LEFT, it) }
        val afterPx = after.mapValues { (_, c) -> c to cellOffsetPx(c, pitch) }
        // 被拖的那颗确实"收到"了落点裁决（目标 (0,4) 被闪光 2×2 的块占着 ⇒ 就近落回自己的旧格 (0,2)）
        assertEquals("监看的目标块被占 ⇒ 取消交换后落回最近空格 (0,2)", GridCell(0, 2), after[e(CamPill.MONITOR)])
        // 其余三颗逐颗点名：格子与屏幕坐标**一字未变**
        for (key in listOf(e(CamPill.REFLINE), e(CamPill.CURVE), e(CamPill.FLASH))) {
            assertEquals("$key 的格子不许被牵连", beforePx[key], afterPx[key])
        }
        // 手写的期望值（不是"与实现比"）：这样实现退化成"按顺序重排"时这里会红
        assertEquals(GridCell(0, 0) to HudPointPx(0, 0), afterPx[e(CamPill.REFLINE)])
        assertEquals(GridCell(0, 3) to HudPointPx(0, 90), afterPx[e(CamPill.CURVE)])
        assertEquals(GridCell(0, 4) to HudPointPx(0, 120), afterPx[e(CamPill.FLASH)])
        // 顺带钉住"顺序变了但位置没变"：监看被抽出来插到 order 末尾（第 3 位），
        // 曲线与闪光灯在顺序里都前移了一位，**格子却一格没动** —— 这就是旧模型做不到的那件事
        val movedTable = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.MONITOR), HudZone.LEFT, 3, GridCell(0, 4), planAll)
        // 2026-10-27：左 Dock 第 5 颗 = Glow（被拖的监看插到第 4 位，Glow 顺延到末位）。
        // 监看的目标格 (0,4) 正是 Glow 的默认格 ⇒ Glow 被换到监看原格 (0,1)：那是
        // `droppingIntoOccupiedCellSwapsTheTwo` 的既有语义，不是本用例的断言对象。
        assertEquals(
            listOf(
                e(CamPill.REFLINE), e(CamPill.CURVE), e(CamPill.FLASH),
                e(CamPill.MONITOR), e(CamPill.GLOW), e(CamPill.TONE)
            ),
            movedTable.orderOf(HudZone.LEFT)
        )
        assertEquals("顺序第 2 位的闪光仍在第 4 行（旧模型会让它上移）",
            GridCell(0, 4), movedTable.gridItems(HudZone.LEFT, planAll)[2].cell)
        assertEquals("曲线一颗都没动", GridCell(0, 3), movedTable.gridItems(HudZone.LEFT, planAll)[1].cell)
    }

    @Test
    fun movingOneEntryOutOfRightDockLeavesTheOtherFiveCellsFrozen() {
        // 场景二：「把右 Dock 第 3 颗（蓝牙）挪到顶栏」。剩下的五颗在**有序列表模型**里会集体上移：
        // 变焦从第 2 行到第 1 行、对焦从第 3 行到第 2 行、防抖从第 4 行到第 3 行——
        // 这正是用户抱怨的那个耦合，所以这一条是把"旧写法"钉死的桥函数用例
        val before = cells(HudZone.RIGHT)
        val after = cells(HudZone.RIGHT, HudLayoutTable.default().moveEntryTo(e(CamPill.BT), HudZone.TOP, 1, planAll))
        assertEquals(
            listOf(e(CamPill.LEVEL), e(CamPill.VOLUME), e(CamPill.ZOOM), e(CamPill.FOCUS), e(CamPill.STAB)),
            HudLayoutTable.default().moveEntryTo(e(CamPill.BT), HudZone.TOP, 1, planAll).orderOf(HudZone.RIGHT)
        )
        // 逐颗点名（手抄期望值，删掉 placeEntryAt 里那一步 pinned 就会红）
        // ⚠ 期望值按 #74 后果修复后的新默认**重算**过：配对那两颗现在共用 (0,0)（上一批是 (0,0)+(1,0)），
        // 行号仍是钉住之前那一档（蓝牙占第 1 行，抽走之后第 1 行留空）——断言一条没放松
        assertEquals(GridCell(0, 0), after[e(CamPill.LEVEL)])
        assertEquals("音量表与姿态仪仍在同一格（抽走蓝牙不该把配对拆开）", GridCell(0, 0), after[e(CamPill.VOLUME)])
        assertEquals("变焦不许因为蓝牙被抽走而上移", GridCell(0, 4), after[e(CamPill.ZOOM)])
        assertEquals("对焦不许上移", GridCell(0, 5), after[e(CamPill.FOCUS)])
        assertEquals("防抖不许上移", GridCell(0, 6), after[e(CamPill.STAB)])
        // 屏幕坐标同样不变，且期望值是**手算**的 px（格长按 50×30 px 手摆）：
        // 只写"改前与改后相等"是同源自比，写出坐标本身才测得出"格子被重排了但两边一起错"
        // 配对两颗同一格 ⇒ 屏幕坐标也是同一个点（格内的左右偏移由渲染层按实测宽算，不进这张表）
        assertEquals(HudPointPx(0, 0), cellOffsetPx(after.getValue(e(CamPill.LEVEL)), pitch))
        assertEquals(HudPointPx(0, 0), cellOffsetPx(after.getValue(e(CamPill.VOLUME)), pitch))
        assertEquals(HudPointPx(0, 120), cellOffsetPx(after.getValue(e(CamPill.ZOOM)), pitch))
        assertEquals(HudPointPx(0, 150), cellOffsetPx(after.getValue(e(CamPill.FOCUS)), pitch))
        assertEquals(HudPointPx(0, 180), cellOffsetPx(after.getValue(e(CamPill.STAB)), pitch))
        // 差分断言（与上面的手算值互补）：五颗的格子在"抽走蓝牙"前后必须**完全相同**
        assertEquals(
            before.filterKeys { it != e(CamPill.BT) },
            after.filterKeys { it != e(CamPill.BT) }
        )
        // 顶栏不是网格容器：那颗进去之后格子回哨兵，由顶栏的顺序排
        assertEquals(HudZone.TOP, HudLayoutTable.default().moveEntryTo(e(CamPill.BT), HudZone.TOP, 1, planAll).sourceZoneOf(e(CamPill.BT)))
        assertTrue(
            cells(HudZone.TOP, HudLayoutTable.default().moveEntryTo(e(CamPill.BT), HudZone.TOP, 1, planAll)).values.all { it.isDefault }
        )
        // 钉格子的证据：来源容器的五颗现在都带**显式**格子（没钉的话它们仍是哨兵，
        // 下一次顺序一变就会集体重排——那正是旧模型的行为）
        val moved = HudLayoutTable.default().moveEntryTo(e(CamPill.BT), HudZone.TOP, 1, planAll)
        assertEquals(5, moved.cellsOf(HudZone.RIGHT).size)
    }

    @Test
    fun pinningScopeIsExactlyTheTwoAffectedZones() {
        // 钉格子的范围只该是"来源 + 目标"两枚容器：把全表一起钉死会让默认推导再也回不来，
        // 而漏钉一枚就是"拖一颗动一片"
        val t = HudLayoutTable.default().moveEntryTo(e(CamPill.CURVE), HudZone.READOUT, 0, planAll)
        assertTrue("来源（左 Dock）要钉", t.cellsOf(HudZone.LEFT).isNotEmpty())
        assertTrue("目标（读数块）要钉", t.cellsOf(HudZone.READOUT).isNotEmpty())
        assertTrue("没牵连的右 Dock 不许钉", t.cellsOf(HudZone.RIGHT).isEmpty())
        assertTrue("没牵连的底栏不许写格子", t.cellsOf(HudZone.BOTTOM).isEmpty())
    }

    // ---------- 三、落点钳制：不许把两颗钳进同一格 ----------

    @Test
    fun freeCellNearNeverReturnsAnOccupiedCell() {
        // 手摆：2 列 3 行，(0,0)/(1,0)/(0,1) 已占。指针落在 (0,0) 那颗身上
        // 入参里那颗高 0（跨度 1）⇒ 这一组期望值与 #74 逐字相同；跨度那一档单独在
        // HudLayoutRowPitchTest 里喂真实高度打（"块尾不许出带"），两条不许混着写
        val occupied = setOf(GridCell(0, 0), GridCell(1, 0), GridCell(0, 1))
        // 期望值是口算出来的最近空格 (1,1)（距离 2；同距离按"先上后下、先左后右"定序）
        assertEquals(GridCell(1, 1), freeCellNear(GridCell(0, 0), occupied, cols = 2, rows = 3, contentHeightPx = 0, rowPitchPx = 30))
        // 空格就在旁边一步时不许跳到远处
        assertEquals(GridCell(1, 0), freeCellNear(GridCell(0, 0), setOf(GridCell(0, 0)), 2, 3, 0, 30))
        // 拖出带外的落点先钳进带内（负列 → 0 列，99 行 → 最后一行），再找空位
        assertEquals(GridCell(0, 2), freeCellNear(GridCell(-9, 99), emptySet(), 2, 3, 0, 30))
        // 整带占满时不许抛，也不许返回被占格以外的野值（这一支编辑页走不到，但模型必须自洽）
        val full = (0 until 2).flatMap { c -> (0 until 3).map { r -> GridCell(c, r) } }.toSet()
        assertEquals(GridCell(0, 0), freeCellNear(GridCell(0, 0), full, 2, 3, 0, 30))
    }

    @Test
    fun droppingIntoOccupiedCellNeverSwaps() {
        // 2026-11-25 用户定版：**取消控件间吸附**。闪光灯拖到曲线占着的 (0,3) 时不再交换——
        // 曲线原地不动，闪光（2×2 的块）就近落回自己的旧格 (0,4)，其余两颗一颗不动。
        // 退回旧实现（交换）时曲线会被挪到 (0,4)、闪光拿到 (0,3)，本用例当场红。
        val placed = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.FLASH), HudZone.LEFT, 2, GridCell(0, 3), planAll)
        val after = placed.gridItems(HudZone.LEFT, planAll).associate { it.entry to it.cell }
        assertEquals("被拖那颗落到最近的整块空格 (0,4)", GridCell(0, 4), after[e(CamPill.FLASH)])
        assertEquals("占位者（曲线）原地不动", GridCell(0, 3), after[e(CamPill.CURVE)])
        // 其余两颗逐颗点名：一个都不许动
        assertEquals("参考线不动", GridCell(0, 0), after[e(CamPill.REFLINE)])
        assertEquals("监看不动", GridCell(0, 2), after[e(CamPill.MONITOR)])
        // 被挤出的住户不会被写进表（moved 恒空）；曲线仍钉在自己的 (0,3)
        assertEquals("曲线仍显式钉在 (0,3)", GridCell(0, 3), placed.cellsOf(HudZone.LEFT)[e(CamPill.CURVE)])
        assertEquals("六颗仍各占一格（叠格就是又一颗摞在另一颗上）", 6, after.values.toSet().size)
    }

    @Test
    fun dropNextToThePairKeepsThePairCellIntact() {
        // 右 Dock：姿态仪 + 音量表共格 (0,0)。把音量表拖到蓝牙那一格 (0,3)：
        // 不再有任何"搭档豁免/原格承接"分支——音量表（1×3）就近落 (0,4)，蓝牙与姿态仪一格不动。
        val placed = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.VOLUME), HudZone.RIGHT, 1, GridCell(0, 3), planAll)
        val after = placed.gridItems(HudZone.RIGHT, planAll).associate { it.entry to it.cell }
        // 音量表是 1×3 的竖块：(0,3) 那块被蓝牙 + 变焦/对焦/防抖层层挡住 ⇒ 就近落 (2,3)
        assertEquals("音量表就近落 (2,3)", GridCell(2, 3), after[e(CamPill.VOLUME)])
        assertEquals("蓝牙原地不动", GridCell(0, 3), after[e(CamPill.BT)])
        assertEquals("姿态仪一格不动", GridCell(0, 0), after[e(CamPill.LEVEL)])
        assertEquals(GridCell(0, 0), placed.cellsOf(HudZone.RIGHT)[e(CamPill.LEVEL)])
        assertEquals(GridCell(0, 3), placed.cellsOf(HudZone.RIGHT)[e(CamPill.BT)])
        // 其余三颗（变焦/对焦/防抖）也不许被牵连
        assertEquals(GridCell(0, 4), after[e(CamPill.ZOOM)])
        assertEquals(GridCell(0, 5), after[e(CamPill.FOCUS)])
        assertEquals(GridCell(0, 6), after[e(CamPill.STAB)])
    }

    @Test
    fun crossContainerDropOntoAnOccupiedCellNeverSwaps() {
        // 跨容器同样"只落空格"：把左 Dock 的参考线（2×2）拖到右 Dock 蓝牙占着的 (0,3)，
        // 蓝牙原地不动；参考线按曼哈顿距离落到最近的整块空格 (0,4)。
        val placed = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.REFLINE), HudZone.RIGHT, 1, GridCell(0, 3), planAll)
        val after = placed.gridItems(HudZone.RIGHT, planAll).associate { it.entry to it.cell }
        assertEquals("跨容器落点 = 曼哈顿距离最近的整块空格 (2,3)", GridCell(2, 3), after[e(CamPill.REFLINE)])
        assertEquals("目标容器里那颗原地不动", GridCell(0, 3), after[e(CamPill.BT)])
        assertEquals("姿态仪仍在配对格 (0,0)", GridCell(0, 0), after[e(CamPill.LEVEL)])
        assertEquals("配对格在存储层没丢：姿态仪钉 (0,0)", GridCell(0, 0), placed.cellsOf(HudZone.RIGHT)[e(CamPill.LEVEL)])
        assertEquals("配对格在存储层没丢：音量表也钉 (0,0)", GridCell(0, 0), placed.cellsOf(HudZone.RIGHT)[e(CamPill.VOLUME)])
        // 不写出越区格：列不超过右 Dock 的列上限（6 格列）
        assertTrue("越区格：$after", after.values.all { it.col in 0 until gridColsCapOf(HudZone.RIGHT) })
        // 来源容器不再有它，且来源剩下的几颗位置不变（钉格那一步的效力）
        assertEquals(HudZone.RIGHT, placed.sourceZoneOf(e(CamPill.REFLINE)))
        val left = placed.gridItems(HudZone.LEFT, planAll).associate { it.entry to it.cell }
        // 钉格的效力：抽走参考线之后，剩下几颗仍是原来的 (0,2)/(0,3)/(0,4)。
        // 少了钉格这一步，它们会按新 order 集体上移——正是 #74 要禁的耦合
        assertEquals("监看留在原格（没被上移）", GridCell(0, 2), left[e(CamPill.MONITOR)])
        assertEquals(GridCell(0, 3), left[e(CamPill.CURVE)])
        assertEquals(GridCell(0, 4), left[e(CamPill.FLASH)])
    }

    @Test
    fun cellDropOfAndPlaceEntryAtReadTheSameRuler() {
        // 桥测：同一组入参分别喂 cellDropOf 与 placeEntryAt，落点必须一致（预览与写表同源）。
        // 预览侧读 cellDropOf(...).dropped；写表侧 placeEntryAt 内部也走 cellDropOf。
        // 2026-11-25 取消交换：闪光灯拖到曲线那一格 ⇒ 曲线原地不动，闪光就近落回自己的旧格 (0,4)。
        val table = HudLayoutTable.default()
        val plan = planAll
        val wanted = GridCell(0, 3)                     // 曲线那一格
        val expected = cellDropOf(
            wanted = wanted,
            residents = table.residentsOf(HudZone.LEFT, plan),
            self = e(CamPill.FLASH),
            spanOf = { gridSpanOf(it) },
            cols = gridColsCapOf(HudZone.LEFT),
            rows = HudEntry.ALL.size                    // 与 placeEntryAt 内部的 GridRowHardCap 同值
        )
        assertEquals(GridCell(0, 4), expected.dropped)
        assertTrue("取消交换后 moved 恒空", expected.moved.isEmpty())
        val written = table.placeEntryAt(e(CamPill.FLASH), HudZone.LEFT, 2, wanted, plan)
        val after = written.gridItems(HudZone.LEFT, plan).associate { it.entry to it.cell }
        assertEquals("预览落点必须等于写表落点", expected.dropped, after[e(CamPill.FLASH)])
        assertEquals("被占那颗原地不动", GridCell(0, 3), after[e(CamPill.CURVE)])
    }

    @Test
    fun editableGridRowsGrowByOneOverTheReservation() {
        // 用户 10-01 明示放宽的那一格：可编辑行档 = 预留 + 1，再夹进带内实际档数。
        // 手算：左 Dock 横屏带 308dp ÷ 34dp ≈ 9 档、预留 4 ⇒ 可编辑 5（+1 生效）
        assertEquals(5, editableGridRowsOf(4, 9))
        // 带高只够预留那么多 ⇒ 生长被带高吃光，结果就是带内档数（不是没做）
        assertEquals(4, editableGridRowsOf(4, 4))
        // 右 Dock 横屏那一档：带 266dp ÷ 34dp ≈ 7 档、预留 7 ⇒ 可编辑 7（生长被带高吃光）
        assertEquals(7, editableGridRowsOf(7, 7))
    }

    @Test
    fun editableGridRowsWithoutReservationStayByteIdentical() {
        // reservedRows <= 0（读数块那一支）：结果必须与改前逐字同值 = 带内实际档数，与生长量无关。
        // 改错（比如把 0 那一支也加生长量 / 给了空区间）这里红
        assertEquals(9, editableGridRowsOf(0, 9))
        assertEquals(1, editableGridRowsOf(0, 0))        // 带连一档都没有也只给 1，不许 0 档
        assertEquals(1, editableGridRowsOf(-3, 0))
        // 生长量显式传别的值：只影响"有预留"的那一支，且夹子仍然生效
        assertEquals(7, editableGridRowsOf(7, 9, growthRows = 0))
        assertEquals(9, editableGridRowsOf(7, 9, growthRows = 5))
    }

    @Test
    fun gridBoxClampsToTheGrownRowLimit() {
        // 桥：gridBoxOf 真按生长后的上限夹。带 10 档、预留 4：传 growth=1 ⇒ 5 档（编辑页那一档）
        val grown = gridBoxOf(
            HudZone.LEFT, pitchXDp = 34, pitchYDp = 30, bandHeightDp = 300, roomWidthDp = 0,
            reservedRows = 4, reservedCols = 0, rowGrowth = GridRowGrowthRows, colGrowth = 0
        )
        assertEquals(5, grown.rows)
        // GridCell(0,99) 落在**生长后的最后一档** (0,4)，而不是预留那一档 (0,3)
        assertEquals(GridCell(0, 4), clampCellToBox(GridCell(0, 99), grown, contentHeightPx = 0, rowPitchPx = 30))
        // 同一入参 growth=0 ⇒ 逐字退回预留那一档（与既有的 rowOverflowBelowReservation 那条互补）
        val reservedOnly = gridBoxOf(
            HudZone.LEFT, pitchXDp = 34, pitchYDp = 30, bandHeightDp = 300, roomWidthDp = 0,
            reservedRows = 4, reservedCols = 0, rowGrowth = 0, colGrowth = 0
        )
        assertEquals(4, reservedOnly.rows)
        assertEquals(GridCell(0, 3), clampCellToBox(GridCell(0, 99), reservedOnly, 0, 30))
        // 带高不够时生长被吃光：带 4 档、预留 4、growth=1 ⇒ 仍是 4（不抛、不给空区间）
        assertEquals(
            4,
            gridBoxOf(
                HudZone.LEFT, pitchXDp = 34, pitchYDp = 30, bandHeightDp = 120, roomWidthDp = 0,
                reservedRows = 4, reservedCols = 0, rowGrowth = GridRowGrowthRows, colGrowth = 0
            ).rows
        )
    }

    @Test
    fun resolveCellsGivesExplicitPlacementsPriorityAndKeepsThemDistinct() {
        // 直接打解析函数本身：手改 prefs 能把两颗写成同一格，解析必须拆开
        val order = listOf(e(CamPill.REFLINE), e(CamPill.MONITOR), e(CamPill.CURVE))
        val derived = mapOf(
            e(CamPill.REFLINE) to GridCell(0, 0),
            e(CamPill.MONITOR) to GridCell(0, 1),
            e(CamPill.CURVE) to GridCell(0, 2)
        )
        // ① 两颗显式同格 ⇒ 顺序在前的保留，后者就近让位（这就是 [order] 降级后剩下的用途①）
        // 2026-11-25 占格模型：参考线 2×2、监看/曲线 2×1；列上限取存储层真实值（左 Dock = 6 格列）
        val noSpan = { entry: HudEntry -> gridSpanOf(entry) }
        val collided = resolveCells(
            order,
            mapOf(e(CamPill.REFLINE) to GridCell(0, 0), e(CamPill.MONITOR) to GridCell(0, 0)),
            derived, cols = gridColsCapOf(HudZone.LEFT), rows = 20, spanOf = noSpan
        )
        assertEquals(
            listOf(GridCell(0, 0), GridCell(2, 0), GridCell(0, 2)),
            collided.map { it.cell }
        )
        // ② 显式格正好压在别颗的**推导格**上 ⇒ 摆过的那颗赢、没摆过的那颗让
        val override = resolveCells(
            order, mapOf(e(CamPill.CURVE) to GridCell(0, 1)), derived,
            cols = gridColsCapOf(HudZone.LEFT), rows = 20, spanOf = noSpan
        )
        assertEquals(GridCell(2, 0), override[0].cell)
        assertEquals("推导那颗让位", GridCell(0, 0), override[1].cell)
        assertEquals("摆过那颗拿到它要的那格", GridCell(0, 1), override[2].cell)
        assertEquals(3, override.map { it.cell }.toSet().size)
    }

    @Test
    fun hiddenEntriesStillHoldTheirCells() {
        // 隐藏的条目不画，但格子还是它的：不算进来就会两颗挤在同一格。
        // 2026-11-25 取消交换：隐藏条目仍算占用 ⇒ 别人拖上来时**它原地不动**，被拖那颗绕开。
        val placed = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.BT), HudZone.RIGHT, 2, GridCell(1, 3), planAll)
        val visibleOnly = HudGridPlan(
            visible = HudEntry.ALL.toSet() - e(CamPill.BT),
            readoutPerRow = 3,
            rowPitchOf = { 30 },
            cellHeightOf = { 0 },
            spanOf = { gridSpanOf(it) }
        )
        assertTrue("隐藏那颗的格子必须算占用", placed.occupiedCells(HudZone.RIGHT, visibleOnly).contains(GridCell(1, 3)))
        // 防抖（可见）拖到蓝牙（隐藏）那一块 (1,3)：不交换，防抖就近落 (3,3)
        val dropped = placed.placeEntryAt(e(CamPill.STAB), HudZone.RIGHT, 4, GridCell(1, 3), visibleOnly)
        val cells = dropped.gridItems(HudZone.RIGHT, visibleOnly).associate { it.entry to it.cell }
        assertEquals("被拖那颗落到最近空格 (3,3)", GridCell(3, 3), cells.getValue(e(CamPill.STAB)))
        assertEquals(
            "隐藏条目原地不动（不再被显式挤走）",
            GridCell(1, 3), dropped.cellsOf(HudZone.RIGHT)[e(CamPill.BT)]
        )
        assertEquals(
            "蓝牙重新可见后仍在 (1,3)", GridCell(1, 3),
            dropped.gridItems(HudZone.RIGHT, planAll).associate { it.entry to it.cell }[e(CamPill.BT)]
        )
    }

    // ---------- 四、格子 ↔ 像素（渲染与编辑页共用的那一把尺子） ----------

    @Test
    fun gridPitchOfInvertsGridSizePx() {
        // 正算：读数块 3 列 2 行、格长 90×42、行距 6 ⇒ 宽 = 3×90−6 = 264、高 = 2×42−6 = 78
        val p = HudSizePx(90, 42)
        val g = HudSizePx(6, 6)
        assertEquals(HudSizePx(264, 78), gridSizePx(3, 2, p, g))
        // 逆算必须回到同一把格长（编辑页就是这么把格长从实测矩形里除回来的）——
        // 两侧任何一边改了"要不要减那道行距"，这里立刻红
        assertEquals(
            p,
            gridPitchOf(
                gridWidthPx = 264, gridHeightPx = 78, cols = 3, rows = 2, gapPx = 6,
                fallbackChildWidthPx = 999, fallbackChildHeightPx = 999
            )
        )
        // 一列一行时 = 最宽那颗 + 行距，与今天 spacedBy 的紧凑排布同宽同高（"默认表结构性等于今天"这条）
        // 一列一行时 = 90−6 = 84（**最宽那颗本身**），与今天 Column 的 wrap 宽同值
        assertEquals(HudSizePx(84, 36), gridSizePx(1, 1, p, g))
        assertEquals(HudSizePx(174, 78), gridSizePx(2, 2, p, g))
        // 空容器 ⇒ 退回"被拖那颗的尺寸 + 行距"，不许给 0（0 会让吸附算式除零）
        assertEquals(
            HudSizePx(71, 42),
            gridPitchOf(0, 0, cols = 0, rows = 0, gapPx = 5, fallbackChildWidthPx = 66, fallbackChildHeightPx = 37)
        )
        assertEquals(HudSizePx(0, 0), gridSizePx(0, 3, p, g))
    }

    @Test
    fun cellOffsetAndPointerRoundTrip() {
        // 手摆：格长 50×30，网格原点在 (10,20)
        val origin = HudPointPx(10, 20)
        assertEquals(HudPointPx(0, 0), cellOffsetPx(GridCell(0, 0), pitch))
        assertEquals(HudPointPx(100, 90), cellOffsetPx(GridCell(2, 3), pitch))
        // 正算出来的格网左上角再逆算回同一格（编辑页的吸附与渲染层的定位是同一条尺子）
        for (cell in listOf(GridCell(0, 0), GridCell(1, 2), GridCell(2, 4))) {
            val at = cellOffsetPx(cell, pitch)
            assertEquals(cell, cellAt(HudPointPx(origin.x + at.x + 1, origin.y + at.y + 1), origin, pitch))
        }
        // 指针跑到网格左上方之外：floor 给负数，必须钳成 0 而不是 -1
        assertEquals(GridCell(0, 0), cellAt(HudPointPx(0, 0), origin, pitch))
        // 格长 0（还没量到）时不许抛
        assertEquals(GridCell(0, 0), cellAt(HudPointPx(99, 99), origin, HudSizePx(0, 0)))
        // 格内居中：30×10 的小颗放进 50×30 的格子里，左上角补 (10,10)
        // 最后一形参是行跨度（#75）——1 档时与 #74 逐字同值，跨几档的那一档在 HudLayoutRowPitchTest 打
        assertEquals(HudPointPx(110, 100), cellPlaceOffsetPx(GridCell(2, 3), pitch, HudSizePx(30, 10), 1))
    }

    @Test
    fun cellClampUsesTheContainerBandNotAScreenGuess() {
        // 手摆：格长 50×30 dp、带高 120dp ⇒ 只放得下 4 行；拖到第 9 行必须钳回第 3 行
        // 后两形参（实测高、格距）#75 新加：这里一律喂"跨度 1"（高 0），钳制结果与 #74 逐字相同；
        // "跨度 > 1 时钳的是整块"那一档在 HudLayoutRowPitchTest 里喂真实高度另打
        val box = gridBoxOf(
            HudZone.LEFT, pitchXDp = 50, pitchYDp = 30, bandHeightDp = 120, roomWidthDp = 0,
            // #80 的预留夹档：0 = 不预留（与改前逐字同值），预留那一档在下面的 #80 那组用例里单独打。
            // 生长档本批是编辑页专用的那一档，这里显式传 0 ⇒ 期望值与改前一字不变
            reservedRows = 0, reservedCols = 0, rowGrowth = 0, colGrowth = 0
        )
        assertEquals(6, box.cols)
        assertEquals(4, box.rows)
        assertEquals(GridCell(5, 3), clampCellToBox(GridCell(7, 99), box, contentHeightPx = 0, rowPitchPx = 30))
        assertEquals(GridCell(0, 1), clampCellToBox(GridCell(-3, 1), box, 0, 30))
        // 哨兵不参与钳制（"没摆过"不是越界值，钳成 (0,0) 等于凭空造一个位置）
        assertEquals(GridCell.DEFAULT, clampCellToBox(GridCell.DEFAULT, box, 0, 30))
        // 读数块的列数由**可用内宽**说话：200dp ÷ 90dp 格长 = 2 列（够不到 3 列的上限）
        assertEquals(
            2,
            gridBoxOf(
                HudZone.READOUT, pitchXDp = 90, pitchYDp = 42, bandHeightDp = 300, roomWidthDp = 200,
                reservedRows = 0, reservedCols = 0, rowGrowth = 0, colGrowth = 0   // #80 预留那一档在下面的用例里单独打
            ).cols
        )
        // 带高不够（极矮窗口）也只给 1 行，不许 0 行让 coerceIn 抛
        assertEquals(1, gridBoxOf(HudZone.READOUT, 0, 0, 300, 200, reservedRows = 0, reservedCols = 0, rowGrowth = 0, colGrowth = 0).rows)
        // 存储层硬上限都从既有真源推出来：竖 Dock 单列最宽 = 配对格 3 格（留一倍余量 6）、
        // 读数块一行三颗 × 每颗 3 格 = 9，行数 = 条目总数
        assertEquals(6, gridColsCapOf(HudZone.LEFT))
        assertEquals(6, gridColsCapOf(HudZone.RIGHT))
        assertEquals(9, gridColsCapOf(HudZone.READOUT))
        assertEquals(1, gridColsCapOf(HudZone.TOP))
        // 2026-10-26 降噪 / 2026-10-27 Glow / 2026-10-28 TONE / 2026-11-05 ECHO（R2）各 +1
        // ⇒ 行上限随条目总数 19→20→21→22→23
        assertEquals(GridCell(5, 23), clampStoredCell(HudZone.LEFT, GridCell(99, 999)))
        assertEquals(GridCell.DEFAULT, clampStoredCell(HudZone.LEFT, GridCell.DEFAULT))
    }

    // ---------- 五、格子也要落盘与重置 ----------

    @Test
    fun cellsRoundTripThroughThePersistedString() {
        val t = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.REFLINE), HudZone.LEFT, 0, GridCell(1, 5), planAll)
            .placeEntryAt(h(HudItem.EV), HudZone.READOUT, 3, GridCell(2, 4), planAll)
        val back = HudLayoutTable.decode(t.encode())
        assertEquals("整张表必须无损", t, back)
        assertEquals(GridCell(2, 5), back.cellsOf(HudZone.LEFT)[e(CamPill.REFLINE)])
        assertEquals(GridCell(2, 4), back.cellsOf(HudZone.READOUT)[h(HudItem.EV)])
        // 编码→解码→编码同串（幂等）：落盘的那份与内存里读回来的必须是同一张表
        assertEquals(t.encode(), back.encode())
    }

    @Test
    fun resetClearsEveryCell() {
        // 重置按钮走"删键 ⇒ 默认表"，格子必须一起回默认（不许留任何显式格）
        val edited = HudLayoutTable.default()
            .placeEntryAt(e(CamPill.VOLUME), HudZone.RIGHT, 5, GridCell(1, 7), planAll)
        assertFalse("编辑后该有显式格子", edited.cellsOf(HudZone.RIGHT).isEmpty())
        for (z in HudZone.ALL) {
            assertTrue("${z.key} 段重置后不许留格子", HudLayoutTable.default().cellsOf(z).isEmpty())
        }
        assertEquals(
            "重置后音量表回到**配对那一格** (0,0)（#74 后果修复：上一批的默认是 (1,0)，那一档把底板撑到 120dp）",
            GridCell(0, 0),
            HudLayoutTable.default().gridItems(HudZone.RIGHT, planAll).associate { it.entry to it.cell }[e(CamPill.VOLUME)]
        )
    }

    // ---------- 六、#80：拖一颗不许动别颗（锚定与预留） ----------
    //
    // 硬判据（用户原话「移到一项其他项也会同时移动，这是极大的限制」的正解）：
    // **每颗的屏幕坐标 = f(它自己的 col,row) + 固定原点 + 固定格长**，式子里不许出现任何其他颗的信息。
    // 下面六条各自钉住那条式子的一个零件，期望值全部手算（写死常数），没有一条是"拿实现输出当期望值"：
    // 手摆尺寸一律 60×20 / 100×20 / 40×20 这一档小整数，行距 30、行距 gap 8，
    // 于是"居中补 (pitch − 内容)/2"与"每档 +30"都能口算。

    private val gap8 = HudSizePx(8, 8)

    /** 手摆实测尺寸（px）：左 Dock 四颗一样宽，右 Dock 让配对那两颗不一样宽（就是要考格长归属） */
    private fun uniformLeftWidths(entries: List<com.wotagei.cam.ui.HudGridItem>) =
        entries.map { HudSizePx(60, 20) }

    private fun rightWidths(entries: List<com.wotagei.cam.ui.HudGridItem>) = entries.map {
        when (it.entry.pill) {
            CamPill.LEVEL -> HudSizePx(100, 20)
            CamPill.VOLUME -> HudSizePx(60, 20)
            else -> HudSizePx(40, 20)
        }
    }

    private fun placedOf(zone: HudZone, items: List<com.wotagei.cam.ui.HudGridItem>) = gridPlacementOf(
        items,
        items.map { HudSizePx(20, 20) },   // 手摆内容尺寸（比任一 span 块都窄 ⇒ 每颗都能看清"块内居中"）
        gap8,
        30,                                 // 格步进固定 30px（2026-11-25 占格模型）
        GridAnchor(zone, HudLayoutTable.default().defaultGridOf(zone, planAll)),
        spanOf = { entry -> gridSpanOf(entry) }
    )

    @Test
    fun placementUsesFixedCellPitchAndSpanBlocks() {
        // 2026-11-25 占格模型：格步进固定（30px），每颗在自己的 span 块里居中；
        // 底板尺寸 = 默认表预留的格数（不再由"最宽那格的内容"撑）。
        // 手算（右 Dock）：配对块 3 格宽 × 3 格高、后面 4 颗各 1 行 ⇒ 3 列 × 7 行
        val table = HudLayoutTable.default()
        val before = table.gridItems(HudZone.RIGHT, planAll)
        val placedBefore = placedOf(HudZone.RIGHT, before)
        assertEquals(HudSizePx(30, 30), placedBefore.pitch)
        assertEquals("3×30−8 = 82 宽、7×30−8 = 202 高", HudSizePx(82, 202), placedBefore.size)
        // 配对块（姿态仪 2×3 + 音量表 1×3 = 3×3）内横排居中：内容 20+8+20 = 48 ⇒ (82−48)/2 = 17
        assertEquals(HudPointPx(17, 31), placedBefore.offsets[0])
        assertEquals("音量表跟在姿态仪右侧：17 + 20 + 8 = 45", HudPointPx(45, 31), placedBefore.offsets[1])
        // 蓝牙 (0,3) 的 2×1 块：右缘锚定 ⇒ 块左 = 82 − 2×30 + 8 = 30；x = 30 + (52−20)/2 = 46
        assertEquals(HudPointPx(46, 91), placedBefore.offsets[2])

        // 把蓝牙摆到第 1 格列（原格 (0,3) → (1,3)）：右缘锚定 ⇒ 第 0 列的颗离带右缘的距离不变
        val moved = table.placeEntryAt(e(CamPill.BT), HudZone.RIGHT, 2, GridCell(1, 3), planAll)
            .gridItems(HudZone.RIGHT, planAll)
        val placedAfter = placedOf(HudZone.RIGHT, moved)
        assertEquals("格步进与底板宽都不随用户摆位变：列数仍由默认表预留（3 列）", HudSizePx(82, 202), placedAfter.size)
        val byEntry = moved.mapIndexed { i, it -> it.entry to placedAfter.offsets[i] }.toMap()
        assertEquals("姿态仪离右缘的距离不变", 82 - 17, 82 - byEntry.getValue(e(CamPill.LEVEL)).x)
        assertEquals("音量表离右缘的距离不变", 82 - 45, 82 - byEntry.getValue(e(CamPill.VOLUME)).x)
        assertEquals("对焦仍在第 5 档同一位置（2×1 块内居中 x=46）", HudPointPx(46, 151), byEntry.getValue(e(CamPill.FOCUS)))
        // 蓝牙的落点由它自己的 (1,3) 决定：块左 = 82 − (1+2)×30 + 8 = 0；x = (52−20)/2 = 16
        assertEquals(HudPointPx(16, 91), byEntry.getValue(e(CamPill.BT)))
    }

    @Test
    fun rowOverflowIsClampedAndEvenBadDataNeverTranslatesOthers() {
        // ① 编辑页的钳制带：带高 300dp ÷ 档 30dp = 10 档，但默认表只预留 4 档 ⇒ 落点最多第 3 档
        val box = gridBoxOf(
            HudZone.LEFT, pitchXDp = 34, pitchYDp = 30, bandHeightDp = 300, roomWidthDp = 0,
            reservedRows = 4, reservedCols = 0, rowGrowth = 0, colGrowth = 0
        )
        assertEquals(6, box.cols)
        assertEquals("预留 4 档 ⇒ 带内 10 档也只许用 4 档（growth 传 0 = 拖不出预留）", 4, box.rows)
        assertEquals(GridCell(0, 3), clampCellToBox(GridCell(0, 99), box, contentHeightPx = 0, rowPitchPx = 30))
        // ② 坏数据那一档（手改 prefs / 预留之后又藏了一颗）：格网**会长高**，但别人的左上角照旧
        val over = listOf(
            com.wotagei.cam.ui.HudGridItem(e(CamPill.REFLINE), GridCell(0, 0)),
            com.wotagei.cam.ui.HudGridItem(e(CamPill.MONITOR), GridCell(0, 1)),
            com.wotagei.cam.ui.HudGridItem(e(CamPill.CURVE), GridCell(0, 2)),
            com.wotagei.cam.ui.HudGridItem(e(CamPill.FLASH), GridCell(0, 5))
        )
        val placed = placedOf(HudZone.LEFT, over)
        // 默认表预留 8 行（参考线 2 + 监看 1 + 曲线 1 + 闪光 2 + Glow 1 + Tone 1）⇒ 8×30−8 = 232
        assertEquals("板子仍按默认表预留的 8 行高（拖动撑不大）", 232, placed.size.height)
        val byEntry = over.mapIndexed { i, it -> it.entry to placed.offsets[i] }.toMap()
        assertEquals("参考线在自己 2×2 块里居中", HudPointPx(16, 16), byEntry[e(CamPill.REFLINE)])
        assertEquals("监看在自己 2×1 块里居中", HudPointPx(16, 31), byEntry[e(CamPill.MONITOR)])
        assertEquals("曲线不动", HudPointPx(16, 61), byEntry[e(CamPill.CURVE)])
    }

    @Test
    fun rightDockAnchorsFromTheRightEdge() {
        // 右 Dock 贴右缘钉住：col 0 的块从右边数，多出来的格列只向左生长。
        val pitch = HudSizePx(30, 30)
        // 3 列格网（82 宽）：col 0 的 3 格宽块正好贴满
        assertEquals(0, cellSlotLeftPx(0, 3, pitch, 82, 8, true))
        // 5 列格网（142 宽）：col 0 的块从右边数 ⇒ 左缘 = 142 − 90 + 8 = 60（新列只向左长）
        assertEquals(60, cellSlotLeftPx(0, 3, pitch, 142, 8, true))
        assertTrue(gridColFromEndOf(HudZone.RIGHT))
        assertFalse(gridColFromEndOf(HudZone.LEFT))
        assertFalse(gridColFromEndOf(HudZone.READOUT))
    }

    @Test
    fun readoutReservesColumnsOnlyAndSaysSoAboutRows() {
        val table = HudLayoutTable.default()
        val spanOf = { entry: HudEntry -> gridSpanOf(entry) }
        val anchor = GridAnchor(HudZone.READOUT, table.defaultGridOf(HudZone.READOUT, planAll))
        // 默认表（planAll 的 perRow = 3、七颗读数、每颗 3 格宽）⇒ 一行三颗占 col 0/3/6，
        // 预留列数 = 最大 col + 3 = 9（不是"颗数 3"）
        assertEquals(
            "读数块预留列数 = 默认表用到的格列数", 9, reservedGridColsOf(anchor, spanOf)
        )
        assertEquals(
            "读数块**故意不预留行档**（要贴住 #70 A 那条基线，预留与允许多摆一档不能同时成立）",
            0,
            reservedGridRowsOf(anchor, spanOf)
        )
        // 两枚竖 Dock：列也预留（固定列宽下再让用户撑宽就会平移所有已落位的颗）
        val rightAnchor = GridAnchor(HudZone.RIGHT, table.defaultGridOf(HudZone.RIGHT, planAll))
        assertEquals("右 Dock 默认配对块 3 格宽", 3, reservedGridColsOf(rightAnchor, spanOf))
        assertEquals("右 Dock 默认表用到 7 行（配对 3 + 四颗各 1）", 7, reservedGridRowsOf(rightAnchor, spanOf))
        val leftAnchor = GridAnchor(HudZone.LEFT, table.defaultGridOf(HudZone.LEFT, planAll))
        assertEquals("左 Dock 默认表用到 8 行（图标 2×2 两颗 + 四颗各 1）", 8, reservedGridRowsOf(leftAnchor, spanOf))
        assertEquals("左 Dock 最宽是 2 格（文字胶囊 / 图标）", 2, reservedGridColsOf(leftAnchor, spanOf))
        // 钳制带：读数块可用宽 500dp ÷ 90dp = 5 列，但预留 2 ⇒ 夹到 2（#70 A「横屏一行两颗」定版）
        assertEquals(
            2,
            gridBoxOf(
                HudZone.READOUT, pitchXDp = 90, pitchYDp = 36, bandHeightDp = 300, roomWidthDp = 500,
                reservedRows = 0, reservedCols = 2, rowGrowth = 0, colGrowth = 0
            ).cols
        )
        // 贴右缘生长的只有右 Dock（顶栏/底栏不上网格，读数块要保持"快门 | 帧率"那一对的左右序）
        assertTrue(gridColFromEndOf(HudZone.RIGHT))
        assertFalse(gridColFromEndOf(HudZone.LEFT))
        assertFalse(gridColFromEndOf(HudZone.READOUT))
    }

    @Test
    fun dropInsideTheSourceBandNeverReAssignsTheZone() {
        // 横屏那一份实测带：360 − 顶栏 44 − 底栏 72 ⇒ 右 Dock 的带是 44..288
        val land = HudAreaDp(width = 766, height = 360, topAvoidDp = 44, bottomAvoidDp = 72)
        assertEquals(44, zoneBandYRange(HudZone.RIGHT, land, topZoneMinYDp = 0).first)
        assertEquals(288, zoneBandYRange(HudZone.RIGHT, land, topZoneMinYDp = 0).last)
        // 顶栏与底栏吃整条安全区（topZoneMinYDp = 0 那一档 = 改前；本批新增的 TOP 下限在 HudLayoutClampTest 打）
        assertEquals(0..360, zoneBandYRange(HudZone.TOP, land, topZoneMinYDp = 0))
        // 带高不够（极矮窗口）时退成整条安全区，不许给空区间
        assertEquals(44..44, zoneBandYRange(HudZone.RIGHT, HudAreaDp(766, 50, 44, 72), topZoneMinYDp = 0))
        val rightCard = HudRectDp(660, 60, 758, 260)
        val band = zoneBandYRange(HudZone.RIGHT, land, topZoneMinYDp = 0)
        // ① 真机那条：指针拖出底板矩形（y=270 > 260）却还在带里 ⇒ 归属**不许**改给读数块
        assertEquals(
            HudZone.RIGHT,
            dropZoneOf(HudPointDp(700, 270), HudZone.RIGHT, rightCard, band, hitAtPointer = HudZone.READOUT)
        )
        // ② 指针拖出带外（y=300 > 288）⇒ 这是明显的跨容器动作，照读数块落
        assertEquals(
            HudZone.READOUT,
            dropZoneOf(HudPointDp(700, 300), HudZone.RIGHT, rightCard, band, hitAtPointer = HudZone.READOUT)
        )
        // ③ 横向拖离了底板那一列（x=620 < 660）⇒ 也是"往外搬"，允许改归属
        assertEquals(
            HudZone.READOUT,
            dropZoneOf(HudPointDp(620, 270), HudZone.RIGHT, rightCard, band, hitAtPointer = HudZone.READOUT)
        )
        // ④ 指针谁都没压住 / 压住的正是来源 ⇒ 一律留在来源
        assertEquals(HudZone.RIGHT, dropZoneOf(HudPointDp(700, 270), HudZone.RIGHT, rightCard, band, null))
        assertEquals(HudZone.RIGHT, dropZoneOf(HudPointDp(700, 100), HudZone.RIGHT, rightCard, band, HudZone.RIGHT))
        // ⑤ 首帧量不到底板矩形 ⇒ 退回改前那条算式（hit 说了算），两轮收敛手法
        assertEquals(HudZone.READOUT, dropZoneOf(HudPointDp(700, 270), HudZone.RIGHT, null, band, HudZone.READOUT))
    }
}
