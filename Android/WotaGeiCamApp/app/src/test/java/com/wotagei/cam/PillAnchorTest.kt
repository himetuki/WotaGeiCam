package com.wotagei.cam

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.wotagei.cam.ui.design.PillAnchor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 就近胶囊浮层定位的单测（JVM）。
 *
 * 弹窗摆偏一格就是"压住被点的控件"或"跑出屏幕点不到"，这类问题真机上只能一张张肉眼看，
 * 所以先把纯几何锁住：贴边、贴角、上下都放不下、弹窗比可视区还大、横屏。
 */
class PillAnchorTest {

    private val area = IntSize(720, 1600)
    private val popup = IntSize(400, 300)
    private val gap = 8
    private val margin = 10

    private fun place(anchor: IntRect) = PillAnchor.place(anchor, popup, area, gap, margin)

    @Test
    fun `空间够时放在锚点上方并收回左边距`() {
        // 锚点靠左，居中后会顶出左边界 → 应被夹回 margin
        val at = place(IntRect(100, 1200, 200, 1260))
        assertEquals(1200 - gap - 300, at.y)
        assertEquals(margin, at.x)
    }

    @Test
    fun `居中放得下时就按锚点中心对齐`() {
        val at = place(IntRect(300, 1200, 380, 1260))
        assertEquals((300 + 380) / 2 - 200, at.x)
        assertEquals(892, at.y)
    }

    @Test
    fun `上方放不下就退到锚点下方`() {
        val at = place(IntRect(100, 100, 200, 160))
        assertEquals(160 + gap, at.y)
    }

    @Test
    fun `上下都放不下时贴可视区底边`() {
        val at = place(IntRect(100, 100, 200, 1300))
        assertEquals(area.height - margin - popup.height, at.y)
    }

    @Test
    fun `锚点贴左贴右都不越界`() {
        assertEquals(margin, place(IntRect(0, 1200, 60, 1260)).x)
        assertEquals(area.width - margin - popup.width, place(IntRect(660, 1200, 720, 1260)).x)
    }

    @Test
    fun `弹窗比可视区还宽时停在左边距不倒负`() {
        val at = PillAnchor.place(IntRect(0, 100, 10, 160), IntSize(5000, 300), area, gap, margin)
        assertEquals(margin, at.x)
        assertEquals(160 + gap, at.y)
    }

    @Test
    fun `横屏面积下任意锚点都落在合法矩形内`() {
        val wide = IntSize(1600, 720)
        val maxX = wide.width - margin - popup.width
        val maxY = wide.height - margin - popup.height
        var top = 0
        while (top < wide.height) {
            val at = PillAnchor.place(IntRect(200, top, 260, top + 48), popup, wide, gap, margin)
            assertTrue("x 越界: ${at.x}", at.x in margin..maxX)
            assertTrue("y 越界: ${at.y}", at.y in margin..maxY)
            top += 57
        }
    }

    @Test
    fun `设置页就近定位优先贴下方且右缘对齐当前值_不遮挡控件行也不超屏`() {
        val row = IntRect(40, 200, 680, 260)
        val at = PillAnchor.placeAdjacent(row, IntSize(300, 180), area, gap = 6, margin = 12)
        assertEquals("应贴在控件行下方 gap 处", row.bottom + 6, at.y)
        assertEquals("右缘应对齐行右缘（紧贴右侧当前值胶囊）", row.right - 300, at.x)
        assertTrue("绝不挡住控件行", at.y >= row.bottom)
    }

    @Test
    fun `设置页靠底行下方放不下时翻转至控件行上方_绝不盖住当前值`() {
        val bottomRow = IntRect(40, 1460, 680, 1520)
        val at = PillAnchor.placeAdjacent(bottomRow, IntSize(300, 200), area, gap = 6, margin = 12)
        assertEquals("应翻转到控件行正上方", bottomRow.top - 6 - 200, at.y)
        assertTrue("弹窗底缘不得压到控件行顶缘", at.y + 200 <= bottomRow.top)
        assertTrue("水平不得越界", at.x in 12..(area.width - 12 - 300))
    }

    @Test
    fun `设置页横屏矮窗上下放不下时自动侧边展开且永不越界`() {
        val landscape = IntSize(1600, 720)
        val leftColRow = IntRect(30, 310, 760, 370)
        val popSize = IntSize(360, 420)
        val at = PillAnchor.placeAdjacent(leftColRow, popSize, landscape, gap = 6, margin = 12)
        assertEquals("左列行上下放不下应贴右侧空区展开", leftColRow.right + 6, at.x)
        assertTrue("不得超出屏幕边界", at.x in 12..(landscape.width - 12 - popSize.width))
        assertTrue("垂直不得超出屏幕边界", at.y in 12..(landscape.height - 12 - popSize.height))
    }
}
