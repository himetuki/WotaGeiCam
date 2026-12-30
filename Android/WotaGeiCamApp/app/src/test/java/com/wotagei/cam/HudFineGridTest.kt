package com.wotagei.cam

import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.ui.HudEntry
import com.wotagei.cam.ui.HudLayoutTable
import com.wotagei.cam.ui.HudPointPx
import com.wotagei.cam.ui.HudRectPx
import com.wotagei.cam.ui.resolveDockRotateButtonOffsetPx
import com.wotagei.cam.ui.HudPageCell
import com.wotagei.cam.ui.HudTopAction
import com.wotagei.cam.ui.GridSpan
import com.wotagei.cam.ui.autoDeployNewHudEntryFine
import com.wotagei.cam.ui.defaultDockFineCellOf
import com.wotagei.cam.ui.defaultFinePageCellsOf
import com.wotagei.cam.ui.effectiveDockFineCell
import com.wotagei.cam.ui.effectiveFinePageCells
import com.wotagei.cam.ui.effectiveTopActionCells
import com.wotagei.cam.ui.fineDockSpanOf
import com.wotagei.cam.ui.fineNearestCellForTopLeftPx
import com.wotagei.cam.ui.finePageCellPx
import com.wotagei.cam.ui.finePageDropOf
import com.wotagei.cam.ui.finePageGridOriginPx
import com.wotagei.cam.ui.finePageSpanOf
import com.wotagei.cam.ui.finePageUnitDp
import com.wotagei.cam.ui.fineSettingsReservedCells
import com.wotagei.cam.ui.fineSpannedPageCells
import com.wotagei.cam.ui.fineTopActionSpan
import com.wotagei.cam.ui.fixedSettingsCellOf
import com.wotagei.cam.ui.gcdInt
import com.wotagei.cam.ui.hudControlSizeDp
import com.wotagei.cam.ui.hudVisibleEntriesFor
import com.wotagei.cam.ui.isLensInDockMagnet
import com.wotagei.cam.ui.isP1DefaultRailsAndReadout
import com.wotagei.cam.ui.pageCellOffsetPx
import com.wotagei.cam.ui.pageGridBoxOf
import com.wotagei.cam.ui.splitHorizontalRailsByMidline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GCD 细网格 + 全控件默认精准落位与位置解耦专项单元测试。
 */
class HudFineGridTest {

    @Test
    fun `单格尺寸为全站控件高宽最大公因数且每颗控件严格整除`() {
        assertEquals(14, gcdInt(42, 28))
        assertEquals(14, finePageUnitDp(tallScreen = false))
        assertEquals(21, finePageUnitDp(tallScreen = true))

        for (tall in listOf(false, true)) {
            val unit = finePageUnitDp(tall)
            for (entry in HudEntry.ALL) {
                val sz = hudControlSizeDp(entry, tall)
                assertEquals("$entry 宽度必须整除 GCD=$unit", 0, sz.widthDp % unit)
                assertEquals("$entry 高度必须整除 GCD=$unit", 0, sz.heightDp % unit)
                val span = finePageSpanOf(entry, tall)
                assertEquals(sz.widthDp, span.cols * unit)
                assertEquals(sz.heightDp, span.rows * unit)
            }
        }
    }

    @Test
    fun `跨界网格原点与控件不出画面硬约束`() {
        val density = 2.0f
        val safeWPx = 1552 // 776dp
        val safeHPx = 720  // 360dp
        val cellPx = finePageCellPx(tallScreen = false, density = density)
        assertEquals(28, cellPx)
        val origin = finePageGridOriginPx(safeHPx = safeHPx, defaultLeftInsetPx = 16, cellPx = cellPx)
        assertTrue("origin.x 落在 [0, cellPx)", origin.x in 0 until cellPx)
        assertTrue("origin.y 落在 [0, cellPx)", origin.y in 0 until cellPx)
        assertEquals(16, origin.x) // 8dp 精确落线

        val box = pageGridBoxOf(safeWPx, safeHPx, cellPx, origin.x, origin.y)
        // 把任意控件拖向超远负坐标/超远正坐标，落点像素矩形仍严格位于画面 [0..safeW, 0..safeH] 内
        val probes = listOf(
            HudPageCell(-10, -10),
            HudPageCell(999, 999),
            HudPageCell(999, 0),
            HudPageCell(0, 999)
        )
        for (entry in listOf(
            HudEntry.of(CamPill.TONE),
            HudEntry.of(CamPill.SIZE),
            HudEntry.of(CamPill.VOLUME),
            HudEntry.of(HudItem.SHUTTER)
        )) {
            val span = finePageSpanOf(entry, tallScreen = false)
            for (wanted in probes) {
                val landed = finePageDropOf(wanted, emptyMap(), entry, box, tallScreen = false)
                val topLeft = pageCellOffsetPx(landed, cellPx, origin)
                val right = topLeft.x + span.cols * cellPx
                val bottom = topLeft.y + span.rows * cellPx
                assertTrue("$entry left=${topLeft.x} 不得出左边界", topLeft.x >= 0)
                assertTrue("$entry top=${topLeft.y} 不得出上边界", topLeft.y >= 0)
                assertTrue("$entry right=$right <= $safeWPx", right <= safeWPx)
                assertTrue("$entry bottom=$bottom <= $safeHPx", bottom <= safeHPx)
            }
        }
    }

    @Test
    fun `默认状态下全控件精准落在细网格内_零重叠零越界`() {
        val visible = hudVisibleEntriesFor(
            pillMask = CamPill.DEFAULT_MASK,
            hudMask = HudItem.DEFAULT_MASK,
            levelEnabled = true,
            advancedOn = true,
            isDefaultLayout = true
        )
        for ((tall, wPx, hPx) in listOf(
            Triple(false, 1552, 720), // 手机横屏 776×360dp @2x
            Triple(false, 1600, 720), // 手机横屏 800×360dp @2x
            Triple(true, 3200, 1800)  // 平板大屏 1600×900dp @2x
        )) {
            val cellPx = finePageCellPx(tall, 2.0f)
            val origin = finePageGridOriginPx(hPx, 16, cellPx)
            val box = pageGridBoxOf(wPx, hPx, cellPx, origin.x, origin.y)
            val defaults = defaultFinePageCellsOf(visible, box, tallScreen = tall, isLandscape = true)

            // 除底栏 LENS 外，其余所有默认可见控件皆已精确落入细网格
            val expectedIndependent = visible - HudEntry.of(CamPill.LENS)
            assertEquals("所有独立默认控件均应落入细网格 (tall=$tall)", expectedIndependent, defaults.keys)

            // 校验零越界 + 任意两颗零重叠
            val occupiedBy = HashMap<HudPageCell, HudEntry>()
            for ((entry, cell) in defaults) {
                val span = finePageSpanOf(entry, tall)
                val topLeft = pageCellOffsetPx(cell, cellPx, origin)
                assertTrue(topLeft.x >= 0 && topLeft.y >= 0)
                assertTrue(topLeft.x + span.cols * cellPx <= wPx)
                assertTrue(topLeft.y + span.rows * cellPx <= hPx)
                for (dc in 0 until span.cols) {
                    for (dr in 0 until span.rows) {
                        val sub = HudPageCell(cell.col + dc, cell.row + dr)
                        val prev = occupiedBy.put(sub, entry)
                        assertEquals("细格 $sub 发生重叠：$prev 与 $entry (tall=$tall)", null, prev)
                    }
                }
            }
        }
    }

    @Test
    fun `核心解耦回归_默认状态拖走任意一颗控件其余所有控件坐标纹丝不动`() {
        val visible = hudVisibleEntriesFor(
            pillMask = CamPill.DEFAULT_MASK,
            hudMask = HudItem.DEFAULT_MASK,
            levelEnabled = true,
            advancedOn = true,
            isDefaultLayout = true
        )
        val cellPx = finePageCellPx(false, 2.0f)
        val origin = finePageGridOriginPx(720, 16, cellPx)
        val box = pageGridBoxOf(1552, 720, cellPx, origin.x, origin.y)

        val baseTable = HudLayoutTable.default()
        val defaults = defaultFinePageCellsOf(visible, box, tallScreen = false, isLandscape = true)
        val before = effectiveFinePageCells(baseTable, defaults, visible, box, tallScreen = false)

        // 把左轨「色调 (TONE)」拖到屏幕中上方 (20, 6)
        val tone = HudEntry.of(CamPill.TONE)
        val targetCell = finePageDropOf(HudPageCell(20, 6), before, tone, box, tallScreen = false)
        assertNotEquals("色调应离开原默认格位", before[tone], targetCell)

        val afterTable = baseTable.withPageCell(tone, targetCell)
        // 拖走单颗进入 pageCells 不应导致 isP1DefaultRailsAndReadout 反转而丢失 TONE/ECHO
        assertTrue("细网格单颗拖拽仍应维持默认显隐体系", isP1DefaultRailsAndReadout(afterTable))

        // 持久化往返编解码后细网格大列号/行号不得被旧上限截断
        val decoded = HudLayoutTable.decode(afterTable.encode())
        assertEquals(targetCell, decoded.pageCellOf(tone))

        val after = effectiveFinePageCells(decoded, defaults, visible, box, tallScreen = false)
        assertEquals(targetCell, after[tone])
        for ((entry, oldCell) in before) {
            if (entry == tone) continue
            assertEquals("拖走色调后，未动控件 $entry 不得发生任何位移", oldCell, after[entry])
        }

        // 再把右轨「对焦 (FOCUS)」故意往色调的新位置撞，碰撞算法应自动避开不重叠
        val focus = HudEntry.of(CamPill.FOCUS)
        val focusLanded = finePageDropOf(targetCell, after, focus, box, tallScreen = false)
        assertNotEquals("碰撞避让不得覆盖已落位的色调", targetCell, focusLanded)

        // 再把新勾选控件自动部署，不得覆盖现有任何控件
        val withNew = autoDeployNewHudEntryFine(decoded, HudEntry.of(CamPill.VOLUME), visible + HudEntry.of(CamPill.VOLUME), box)
        val volCell = withNew.pageCellOf(HudEntry.of(CamPill.VOLUME))
        assertTrue("自动部署应给出合法细格位", volCell != null && !volCell.isDefault)
    }

    @Test
    fun `俯仰仪默认位于顶栏AI站位提示左侧同行且左右轨严格对称`() {
        val visible = hudVisibleEntriesFor(
            pillMask = CamPill.DEFAULT_MASK,
            hudMask = HudItem.DEFAULT_MASK,
            levelEnabled = true,
            advancedOn = true,
            isDefaultLayout = true
        )
        val cellPx = finePageCellPx(false, 2.0f)
        val origin = finePageGridOriginPx(1600, 720, 16, cellPx)
        val box = pageGridBoxOf(1600, 720, cellPx, origin.x, origin.y)
        val defaults = defaultFinePageCellsOf(visible, box, tallScreen = false, isLandscape = true, topButtonsCount = 5)

        val levelCell = defaults[HudEntry.of(CamPill.LEVEL)]!!
        val denoiseCell = defaults[HudEntry.of(CamPill.DENOISE)]!!
        val focusCell = defaults[HudEntry.of(CamPill.FOCUS)]!!
        val btCell = defaults[HudEntry.of(CamPill.BT)]!!

        assertEquals("俯仰仪应与顶栏右上 5 钮同一水平行 (row=0)", 0, levelCell.row)
        assertEquals("俯仰仪应紧靠右上 5 钮（15 格）正左侧", box.cols - 18, levelCell.col)
        assertEquals("让出俯仰仪空间后，右轨首颗应与左轨首颗严格水平对齐", denoiseCell.row, focusCell.row)
        assertTrue("右轨末颗音频底边应留出底边距不贴底", btCell.row + 3 < box.rows)
    }

    @Test
    fun `分屏上下栏按屏幕中线划分_左半入上栏右半入下栏且跨中线拖拽实时跟随`() {
        val visible = hudVisibleEntriesFor(
            pillMask = CamPill.DEFAULT_MASK,
            hudMask = HudItem.DEFAULT_MASK,
            levelEnabled = true,
            advancedOn = true,
            isDefaultLayout = true
        )
        val cellPx = finePageCellPx(false, 2.0f)
        val origin = finePageGridOriginPx(1600, 720, 16, cellPx)
        val box = pageGridBoxOf(1600, 720, cellPx, origin.x, origin.y)
        val defaults = defaultFinePageCellsOf(visible, box, tallScreen = false, isLandscape = true, topButtonsCount = 4)

        // 1. 默认态：上栏精准为原左 6 颗、下栏精准为原右 6 颗
        val defRails = splitHorizontalRailsByMidline(defaults, box, tallScreen = false)
        assertEquals(
            listOf(CamPill.DENOISE, CamPill.STAB, CamPill.ECHO, CamPill.TONE, CamPill.GLOW, CamPill.CURVE)
                .map { HudEntry.of(it) },
            defRails.top
        )
        assertEquals(
            listOf(CamPill.FOCUS, CamPill.ZOOM, CamPill.FLASH, CamPill.REFLINE, CamPill.MONITOR, CamPill.BT)
                .map { HudEntry.of(it) },
            defRails.bottom
        )

        // 2. 自定义跨中线拖拽：把「色调 (TONE)」拖到右半屏 (col=40, row=6)，把「对焦 (FOCUS)」拖到左半屏 (col=10, row=4)
        val tone = HudEntry.of(CamPill.TONE)
        val focus = HudEntry.of(CamPill.FOCUS)
        val edited = HudLayoutTable.default()
            .withPageCell(tone, HudPageCell(40, 6))
            .withPageCell(focus, HudPageCell(10, 4))
        val effective = effectiveFinePageCells(edited, defaults, visible, box, tallScreen = false)
        val customRails = splitHorizontalRailsByMidline(effective, box, tallScreen = false)

        assertTrue("拖到左半屏的「对焦」应进入分屏上栏", focus in customRails.top)
        assertTrue("拖到右半屏的「色调」不应再留在分屏上栏", tone !in customRails.top)
        assertTrue("拖到右半屏的「色调」应进入分屏下栏", tone in customRails.bottom)
        assertTrue("拖到左半屏的「对焦」不应再留在分屏下栏", focus !in customRails.bottom)
        assertEquals("上下两栏合计应保留全部 12 颗轨工具，一颗不丢", 12, customRails.top.size + customRails.bottom.size)
        // 验证按 (row, col) 排序：对焦 row=4 应排在降噪 row=5 之前
        assertEquals(focus, customRails.top.first())
    }

    @Test
    fun `顶栏功能钮编解码往返且有效落位严避设置锁定禁区`() {
        val cellPx = finePageCellPx(false, 2.0f)
        val origin = finePageGridOriginPx(1600, 720, 16, cellPx)
        val box = pageGridBoxOf(1600, 720, cellPx, origin.x, origin.y)

        // 1. 自定义顶栏功能钮可以无损编解码往返
        val edited = HudLayoutTable.default()
            .withTopActionCell(HudTopAction.SKILL, HudPageCell(8, 4))
            .withTopActionCell(HudTopAction.STANCE, HudPageCell(5, 10))
            .withTopActionCell(HudTopAction.MARKER, HudPageCell(11, 7))
        val decoded = HudLayoutTable.decode(edited.encode())
        assertEquals(edited, decoded)
        assertEquals(HudPageCell(8, 4), decoded.topActionCellOf(HudTopAction.SKILL))
        assertEquals(HudPageCell(5, 10), decoded.topActionCellOf(HudTopAction.STANCE))
        assertEquals(HudPageCell(11, 7), decoded.topActionCellOf(HudTopAction.MARKER))

        // 1b. 默认顶栏 4 颗可编辑钮紧邻固定设置钮左侧：SKILL → STANCE → MARKER → SPLIT → SETTINGS
        val defExp = effectiveTopActionCells(HudLayoutTable.default(), box, experimentalOn = true, tallScreen = false)
        assertEquals(HudPageCell(box.cols - 15, 0), defExp[HudTopAction.SKILL])
        assertEquals(HudPageCell(box.cols - 12, 0), defExp[HudTopAction.STANCE])
        assertEquals(HudPageCell(box.cols - 9, 0), defExp[HudTopAction.MARKER])
        assertEquals(HudPageCell(box.cols - 6, 0), defExp[HudTopAction.SPLIT])
        val defExpOff = effectiveTopActionCells(HudLayoutTable.default(), box, experimentalOn = false, tallScreen = false)
        assertEquals(HudPageCell(box.cols - 12, 0), defExpOff[HudTopAction.SKILL])
        assertFalse("实验关闭时不应出现分屏钮", defExpOff.containsKey(HudTopAction.SPLIT))

        // 2. 即便手动把顶部功能钮写到固定设置禁区格位，effectiveTopActionCells 也必须避让
        val reserved = fineSettingsReservedCells(box, tallScreen = false)
        assertTrue("固定设置禁区必须非空", reserved.isNotEmpty())
        val hijack = HudLayoutTable.default()
            .withTopActionCell(HudTopAction.SKILL, fixedSettingsCellOf(box, tallScreen = false))
            .withTopActionCell(HudTopAction.MARKER, fixedSettingsCellOf(box, tallScreen = false))
        val landing = effectiveTopActionCells(hijack, box, experimentalOn = true, tallScreen = false)
        val span = fineTopActionSpan(false)
        assertTrue(
            "实验开启时应有 4 颗可编辑顶栏钮（含选择技）",
            landing.keys.containsAll(
                listOf(HudTopAction.SKILL, HudTopAction.STANCE, HudTopAction.MARKER, HudTopAction.SPLIT)
            )
        )
        for ((action, cell) in landing) {
            val spanned = fineSpannedPageCells(cell, span).toSet()
            assertTrue("$action 落位不得与固定设置禁区相交", spanned.intersect(reserved).isEmpty())
        }
        val occupiedList = landing.values.flatMap { fineSpannedPageCells(it, span) }
        assertEquals("各顶部功能钮彼此也不得重叠", occupiedList.size, occupiedList.toSet().size)
    }

    @Test
    fun `底栏逆时针旋转重算占格与编解码往返`() {
        // 3 槽（含镜头）：0/180° 13×4，90/270° 4×13；2 槽（无镜头）：0/180° 9×4，90/270° 4×9
        assertEquals(GridSpan(13, 4), fineDockSpanOf(showLens = true, rotationDeg = 0))
        assertEquals(GridSpan(4, 13), fineDockSpanOf(showLens = true, rotationDeg = 90))
        assertEquals(GridSpan(13, 4), fineDockSpanOf(showLens = true, rotationDeg = 180))
        assertEquals(GridSpan(4, 13), fineDockSpanOf(showLens = true, rotationDeg = 270))
        assertEquals(GridSpan(9, 4), fineDockSpanOf(showLens = false, rotationDeg = 0))
        assertEquals(GridSpan(4, 9), fineDockSpanOf(showLens = false, rotationDeg = 90))

        // 逆时针旋转 90° 循环：0→90→180→270→0，且每次旋转与格位均可持久化往返
        var t = HudLayoutTable.default()
        val moved = HudPageCell(10, 8)
        t = t.withDockPageCell(moved)
        val expectedDegs = listOf(90, 180, 270, 0)
        for (deg in expectedDegs) {
            t = t.rotateDockCcw90()
            assertEquals(deg, t.dockRotationDeg)
            val back = HudLayoutTable.decode(t.encode())
            assertEquals(deg, back.dockRotationDeg)
            assertEquals(moved, back.dockPageCellOf())
        }

        // 旋转后有效落位必须严格钳在画面内（不出画面）
        val cellPx = finePageCellPx(false, 2.0f)
        val origin = finePageGridOriginPx(1600, 720, 16, cellPx)
        val box = pageGridBoxOf(1600, 720, cellPx, origin.x, origin.y)
        val rotated90 = HudLayoutTable.default().withDockPageCell(HudPageCell(25, 12)).rotateDockCcw90()
        val effective = effectiveDockFineCell(rotated90, box, showLens = true, tallScreen = false)
        val span90 = fineDockSpanOf(showLens = true, rotationDeg = 90)
        assertTrue(effective.col >= 0 && effective.col + span90.cols <= box.cols)
        assertTrue(effective.row >= 0 && effective.row + span90.rows <= box.rows)
        val defCell = defaultDockFineCellOf(box, showLens = true, rotationDeg = 90, tallScreen = false)
        assertTrue(defCell.col >= 0 && defCell.col + span90.cols <= box.cols)
        assertTrue(defCell.row >= 0 && defCell.row + span90.rows <= box.rows)
    }

    @Test
    fun `镜头底栏双向磁滞吸附判定严格分段`() {
        val dockL = 400f
        val dockT = 500f
        val dockR = 800f
        val dockB = 580f
        val detachPad = 60f
        val attachPad = 30f

        // 当前已在 Dock 内：小范围离开仍保留，超过 detachPad 才脱离
        assertTrue(isLensInDockMagnet(600f, 540f, dockL, dockT, dockR, dockB, true, detachPad, attachPad))
        assertTrue(isLensInDockMagnet(850f, 540f, dockL, dockT, dockR, dockB, true, detachPad, attachPad))
        assertFalse(isLensInDockMagnet(870f, 540f, dockL, dockT, dockR, dockB, true, detachPad, attachPad))
        assertTrue(isLensInDockMagnet(600f, 460f, dockL, dockT, dockR, dockB, true, detachPad, attachPad))
        assertFalse(isLensInDockMagnet(600f, 430f, dockL, dockT, dockR, dockB, true, detachPad, attachPad))

        // 当前在 Dock 外：进入 attachPad 立即触发吸附回栏，未进入则不误吸
        assertTrue(isLensInDockMagnet(815f, 540f, dockL, dockT, dockR, dockB, false, detachPad, attachPad))
        assertFalse(isLensInDockMagnet(845f, 540f, dockL, dockT, dockR, dockB, false, detachPad, attachPad))
        assertFalse(isLensInDockMagnet(200f, 200f, dockL, dockT, dockR, dockB, false, detachPad, attachPad))

        // 磁滞带：距边缘 45px 落在 (attachPad, detachPad] 内 ⇒ 已在内仍不退，已在外不误吸
        assertTrue(isLensInDockMagnet(845f, 540f, dockL, dockT, dockR, dockB, true, detachPad, attachPad))
        assertFalse(isLensInDockMagnet(845f, 540f, dockL, dockT, dockR, dockB, false, detachPad, attachPad))
    }

    @Test
    fun `默认表编码保持六段无扩展且新增字段不破坏默认体系判定`() {
        val raw = HudLayoutTable.default().encode()
        assertEquals(6, raw.split(';').size)
        assertFalse("默认编码不得写出顶栏自定义段 ;A", raw.contains(";A,"))
        assertFalse("默认编码不得写出底栏自定义段 ;K", raw.contains(";K,"))
        assertTrue(isP1DefaultRailsAndReadout(HudLayoutTable.default()))

        // 写入细网格拖拽、底栏移位旋转、顶栏自定义后，仍应维持默认体系判定（只改这四组新字段时）
        val custom = HudLayoutTable.default()
            .withPageCell(HudEntry.of(CamPill.TONE), HudPageCell(40, 6))
            .withDockPageCell(HudPageCell(4, 6))
            .withDockRotationDeg(90)
            .withTopActionCell(HudTopAction.STANCE, HudPageCell(2, 2))
        assertTrue("仅改细网格/底栏/顶栏自定义字段不应破坏默认体系判定", isP1DefaultRailsAndReadout(custom))
        assertEquals(custom, HudLayoutTable.decode(custom.encode()))
    }

    @Test
    fun `fineNearestCellForTopLeftPx 对称四舍五入无半格偏移`() {
        // WIKO 实测参数：origin=(17,9), cellPx=27，左轨降噪 span=3x3（半宽/半高 40.5f）
        val originX = 17
        val originY = 9
        val cellPx = 27
        val half = 3 * cellPx / 2f

        // 默认降噪视觉文字中心 (58,207) 与几何中心 (57.5,211.5) 均落回默认格 (0,6)，不再因整型截断+floor 偏到 (0,5)
        assertEquals(
            HudPageCell(0, 6),
            fineNearestCellForTopLeftPx(58f - half, 207f - half, originX, originY, cellPx)
        )
        assertEquals(
            HudPageCell(0, 6),
            fineNearestCellForTopLeftPx(57.5f - half, 211.5f - half, originX, originY, cellPx)
        )
        // 右轨列不偏：col=53 格中心左偏 10px 仍留在 col=53（旧 floor 会掉到 52）
        val col = 53
        val centerColX = originX + col * cellPx + half
        assertEquals(
            HudPageCell(col, 3),
            fineNearestCellForTopLeftPx(centerColX - half - 10f, originY + 3 * cellPx + half - half, originX, originY, cellPx)
        )
        // 底栏任意目标格：中心位移 ±10px 保持原格，±14px 对称各退/进 1 格
        val baseCenterX = originX + 33 * cellPx + half
        val baseCenterY = originY + 20 * cellPx + half
        val baseCell = HudPageCell(33, 20)
        assertEquals(baseCell, fineNearestCellForTopLeftPx(baseCenterX - half - 10f, baseCenterY - half - 10f, originX, originY, cellPx))
        assertEquals(baseCell, fineNearestCellForTopLeftPx(baseCenterX - half + 10f, baseCenterY - half + 10f, originX, originY, cellPx))
        assertEquals(HudPageCell(32, 19), fineNearestCellForTopLeftPx(baseCenterX - half - 14f, baseCenterY - half - 14f, originX, originY, cellPx))
        assertEquals(HudPageCell(34, 21), fineNearestCellForTopLeftPx(baseCenterX - half + 14f, baseCenterY - half + 14f, originX, originY, cellPx))
        // 越界负数钳回 0
        assertEquals(HudPageCell(0, 0), fineNearestCellForTopLeftPx(-500f, -500f, originX, originY, cellPx))
        // cellPx<=0 退化安全
        assertEquals(HudPageCell(0, 0), fineNearestCellForTopLeftPx(100f, 100f, originX, originY, 0))
    }

    @Test
    fun `手动调回默认格位归一为DEFAULT后持久化与默认表完全等价`() {
        val denoise = HudEntry.of(CamPill.DENOISE)
        val moved = HudLayoutTable.default()
            .withPageCell(denoise, HudPageCell(12, 3))
            .withTopActionCell(HudTopAction.SKILL, HudPageCell(9, 0))
            .withTopActionCell(HudTopAction.STANCE, HudPageCell(13, 0))
            .withDockPageCell(HudPageCell(29, 20))
            .withDockRotationDeg(90)
        assertTrue("移动后应写非默认细网格段", moved.encode().contains(";G,P13:12.3"))
        assertTrue("移动后应写顶栏功能钮段", moved.encode().contains(";A,SKILL:9.0,STANCE:13.0"))
        assertTrue("移动后应写底栏段", moved.encode().contains(";K,29.20,90"))

        // 全路径拖回/旋转回默认格位后应传 HudPageCell.DEFAULT 归一
        val restored = moved
            .withPageCell(denoise, HudPageCell.DEFAULT)
            .withTopActionCell(HudTopAction.SKILL, HudPageCell.DEFAULT)
            .withTopActionCell(HudTopAction.STANCE, HudPageCell.DEFAULT)
            .withDockRotationDeg(0)
            .withDockPageCell(HudPageCell.DEFAULT)
        val raw = restored.encode()
        assertFalse("恢复默认后不得残留 ;G", raw.contains(";G"))
        assertFalse("恢复默认后不得残留 ;A", raw.contains(";A"))
        assertFalse("恢复默认后不得残留 ;K", raw.contains(";K"))
        assertFalse("默认编码不得含 P13 坐标后缀", raw.contains("P13:"))
        assertEquals(HudLayoutTable.default(), restored)
        assertEquals(HudLayoutTable.default(), HudLayoutTable.decode(raw))
        assertEquals(null, restored.pageCellOf(denoise))
        assertEquals(null, restored.topActionCellOf(HudTopAction.STANCE))
        assertEquals(null, restored.dockPageCellOf())
        assertTrue(isP1DefaultRailsAndReadout(restored))
    }

    @Test
    fun `底Dock旋转按钮默认居中靠右优先且不触边不重叠`() {
        val areaW = 1532
        val areaH = 720
        val size = 81
        val gap = 16
        val edgePad = 24
        val dock = HudRectPx(550, 578, 950, 686)
        val pos = resolveDockRotateButtonOffsetPx(
            dockRect = dock,
            obstacles = emptyList(),
            areaW = areaW,
            areaH = areaH,
            buttonSizePx = size,
            gapPx = gap,
            edgePadPx = edgePad,
            obstaclePadPx = 8,
            stepPx = 27
        )
        assertEquals("默认优先放右侧紧贴 Dock 间距", dock.right + gap, pos.x)
        assertEquals("纵向与 Dock 居中对齐", dock.centerY - size / 2, pos.y)
        assertTrue("不得触右边缘", pos.x + size <= areaW - edgePad)
        assertTrue("不得触左边缘", pos.x >= edgePad)
        assertTrue("不得与 Dock 重叠", !HudRectPx(pos.x, pos.y, pos.x + size, pos.y + size).intersects(dock))
    }

    @Test
    fun `底Dock过度靠右时旋转按钮自动切到左侧且严格留边不压Dock`() {
        val areaW = 1532
        val areaH = 720
        val size = 81
        val gap = 16
        val edgePad = 24
        val dock = HudRectPx(1150, 578, 1520, 686)
        val pos = resolveDockRotateButtonOffsetPx(
            dockRect = dock,
            obstacles = emptyList(),
            areaW = areaW,
            areaH = areaH,
            buttonSizePx = size,
            gapPx = gap,
            edgePadPx = edgePad,
            obstaclePadPx = 8,
            stepPx = 27
        )
        assertEquals("右侧余量不足应切到左侧紧贴 Dock", dock.left - gap - size, pos.x)
        assertTrue("不得触左边缘", pos.x >= edgePad)
        assertTrue("不得触右边缘", pos.x + size <= areaW - edgePad)
        assertTrue("不得压回 Dock 自身", !HudRectPx(pos.x, pos.y, pos.x + size, pos.y + size).intersects(dock))
    }

    @Test
    fun `底Dock过度靠左且右侧被占用时旋转按钮自动避边避障并改道上或下`() {
        val areaW = 1532
        val areaH = 720
        val size = 81
        val gap = 16
        val edgePad = 24
        val dock = HudRectPx(0, 578, 351, 686)
        val rightBlocker = HudRectPx(351 + gap, 560, 351 + gap + size, 690)
        val pos = resolveDockRotateButtonOffsetPx(
            dockRect = dock,
            obstacles = listOf(rightBlocker),
            areaW = areaW,
            areaH = areaH,
            buttonSizePx = size,
            gapPx = gap,
            edgePadPx = edgePad,
            obstaclePadPx = 8,
            stepPx = 27
        )
        val cand = HudRectPx(pos.x, pos.y, pos.x + size, pos.y + size)
        assertTrue("不得触左边缘", pos.x >= edgePad)
        assertTrue("不得触右边缘", pos.x + size <= areaW - edgePad)
        assertTrue("不得触下边缘", pos.y + size <= areaH - edgePad)
        assertTrue("不得与 Dock 重叠", !cand.intersects(dock))
        assertTrue("不得与右侧障碍物重叠", !cand.intersects(rightBlocker))
        assertEquals("左右均不可用时应改道 Dock 上方", dock.top - gap - size, pos.y)
    }

    @Test
    fun `旋转按钮自动避开其他控件与操作栏且保留安全间隙`() {
        val areaW = 1532
        val areaH = 720
        val size = 81
        val gap = 16
        val edgePad = 24
        val obstaclePad = 8
        val dock = HudRectPx(590, 578, 941, 686)
        val readout = HudRectPx(dock.right + gap, 520, dock.right + gap + 220, 700)
        val pos = resolveDockRotateButtonOffsetPx(
            dockRect = dock,
            obstacles = listOf(readout),
            areaW = areaW,
            areaH = areaH,
            buttonSizePx = size,
            gapPx = gap,
            edgePadPx = edgePad,
            obstaclePadPx = obstaclePad,
            stepPx = 27
        )
        val cand = HudRectPx(pos.x, pos.y, pos.x + size, pos.y + size)
        assertTrue("不得与 Dock 重叠", !cand.intersects(dock))
        assertTrue("不得与右下读数块重叠（含安全间隙）", !cand.intersects(readout.inflate(obstaclePad)))
        assertTrue("不得触边", pos.x >= edgePad && pos.x + size <= areaW - edgePad && pos.y >= edgePad && pos.y + size <= areaH - edgePad)
    }

    @Test
    fun `竖向旋转Dock靠右且左侧居中受阻时沿边滑移避障且不触边`() {
        val areaW = 1532
        val areaH = 720
        val size = 81
        val gap = 16
        val edgePad = 24
        val obstaclePad = 8
        val dock = HudRectPx(1305, 345, 1413, 696)
        val actionBar = HudRectPx(900, 440, 1240, 590)
        val topBlocker = HudRectPx(1305, 200, 1425, 320)
        val pos = resolveDockRotateButtonOffsetPx(
            dockRect = dock,
            obstacles = listOf(actionBar, topBlocker),
            areaW = areaW,
            areaH = areaH,
            buttonSizePx = size,
            gapPx = gap,
            edgePadPx = edgePad,
            obstaclePadPx = obstaclePad,
            stepPx = 27
        )
        val cand = HudRectPx(pos.x, pos.y, pos.x + size, pos.y + size)
        assertEquals("右侧越界应转到 Dock 左侧并沿边滑移", dock.left - gap - size, pos.x)
        assertTrue("沿边滑移后不得与操作栏重叠", !cand.intersects(actionBar.inflate(obstaclePad)))
        assertTrue("沿边滑移后不得与顶部障碍重叠", !cand.intersects(topBlocker.inflate(obstaclePad)))
        assertTrue("不得与 Dock 重叠", !cand.intersects(dock))
        assertTrue("不得触边", pos.x >= edgePad && pos.y >= edgePad && pos.y + size <= areaH - edgePad)
    }

    @Test
    fun `四周被控件紧密包围时全局兜底找到最近零重叠安全位`() {
        val areaW = 1532
        val areaH = 720
        val size = 81
        val gap = 16
        val edgePad = 24
        val dock = HudRectPx(600, 560, 900, 660)
        val obstacles = listOf(
            HudRectPx(916, 480, 1100, 720),
            HudRectPx(400, 480, 584, 720),
            HudRectPx(500, 300, 1000, 544),
            HudRectPx(450, 676, 1050, 720)
        )
        val pos = resolveDockRotateButtonOffsetPx(
            dockRect = dock,
            obstacles = obstacles,
            areaW = areaW,
            areaH = areaH,
            buttonSizePx = size,
            gapPx = gap,
            edgePadPx = edgePad,
            obstaclePadPx = 8,
            stepPx = 27
        )
        val cand = HudRectPx(pos.x, pos.y, pos.x + size, pos.y + size)
        assertTrue("兜底位置严格在安全区留白内", pos.x >= edgePad && pos.x + size <= areaW - edgePad && pos.y >= edgePad && pos.y + size <= areaH - edgePad)
        assertTrue("兜底位置不得与 Dock 重叠", !cand.intersects(dock))
        assertTrue("兜底位置不得与任何障碍物重叠", obstacles.none { cand.intersects(it) })
    }
}
