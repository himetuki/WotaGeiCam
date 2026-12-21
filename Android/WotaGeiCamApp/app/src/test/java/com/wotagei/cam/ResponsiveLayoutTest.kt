package com.wotagei.cam

import com.wotagei.cam.ui.design.clampPopupWidthDp
import com.wotagei.cam.ui.design.galleryAutoColumns
import com.wotagei.cam.ui.design.galleryEffectiveColumns
import com.wotagei.cam.ui.design.galleryGridMetrics
import com.wotagei.cam.ui.design.galleryMaxColumns
import com.wotagei.cam.ui.design.isNarrowPlayerWidth
import com.wotagei.cam.ui.design.nextGalleryColumnsWithin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 统一响应式基础纯函数守卫（2026-12-21 全界面适配）：
 * 弹窗设计宽必须按实际窗口宽钳制并留 6dp 边缝；播放器窄屏分档覆盖 320/360/411，不影响 800 横屏。
 */
class ResponsiveLayoutTest {

    @Test
    fun `360dp竖屏下380和400和420弹窗都被钳到348`() {
        // 720px / density 2 = 360dp，左右各让 6dp → 348dp
        assertEquals(348f, clampPopupWidthDp(380f, 720, 2f), 0.01f)
        assertEquals(348f, clampPopupWidthDp(400f, 720, 2f), 0.01f)
        assertEquals(348f, clampPopupWidthDp(420f, 720, 2f), 0.01f)
        // 原本就比可用宽窄的弹窗保持设计宽（200dp 速度弹窗）
        assertEquals(200f, clampPopupWidthDp(200f, 720, 2f), 0.01f)
    }

    @Test
    fun `320dp小屏360和380钳到308`() {
        assertEquals(308f, clampPopupWidthDp(360f, 640, 2f), 0.01f)
        assertEquals(308f, clampPopupWidthDp(380f, 640, 2f), 0.01f)
    }

    @Test
    fun `800x360横屏弹窗保持设计宽不误缩`() {
        // 1600px / density 2 = 800dp；380/400/420 都能放下
        assertEquals(380f, clampPopupWidthDp(380f, 1600, 2f), 0.01f)
        assertEquals(400f, clampPopupWidthDp(400f, 1600, 2f), 0.01f)
        assertEquals(420f, clampPopupWidthDp(420f, 1600, 2f), 0.01f)
    }

    @Test
    fun `不同密度按dp换算一致`() {
        // 1080px / density 3 = 360dp → 348
        assertEquals(348f, clampPopupWidthDp(400f, 1080, 3f), 0.01f)
        // 1440px / density 2.75? 实际用 2.0 换算：720dp，保持 400
        assertEquals(400f, clampPopupWidthDp(400f, 1440, 2f), 0.01f)
    }

    @Test
    fun `首帧未量到宽或异常密度时回退设计宽`() {
        assertEquals(400f, clampPopupWidthDp(400f, 0, 2f), 0.01f)
        assertEquals(400f, clampPopupWidthDp(400f, 1, 2f), 0.01f)
        assertEquals(400f, clampPopupWidthDp(400f, 720, 0f), 0.01f)
    }

    @Test
    fun `容器极窄仍保留最小可用宽以免负值`() {
        assertTrue(clampPopupWidthDp(400f, 100, 2f) >= 120f)
    }

    @Test
    fun `相册自适应列数随屏宽变化`() {
        assertEquals(2, galleryAutoColumns(360f))
        assertEquals(2, galleryAutoColumns(411f))
        assertEquals(3, galleryAutoColumns(600f))
        assertEquals(3, galleryAutoColumns(719f))
        assertEquals(4, galleryAutoColumns(720f))
        assertEquals(4, galleryAutoColumns(800f))
        assertEquals(4, galleryAutoColumns(1600f))
    }

    @Test
    fun `竖屏360dp即使偏好4列也收窄到2列且卡片清晰可读`() {
        // 360dp + 显式偏好 4 列 → 只能显示 2 列
        assertEquals(2, galleryEffectiveColumns(4, 360f))
        val m = galleryGridMetrics(360f, 4)
        assertEquals(2, m.columns)
        assertEquals(16f, m.pageMarginDp, 0.01f)
        assertEquals(12f, m.columnGapDp, 0.01f)
        assertEquals(158f, m.cardWidthDp, 0.01f)
        assertEquals(158f * 9f / 16f, m.thumbHeightDp, 0.01f)
        assertTrue("竖屏小卡圆角必须收窄而不是 r16 胶囊", m.cornerDp <= 10.5f)
        assertTrue("竖屏底遮罩不能占满缩略图", m.scrimHeightDp <= 30f)
        assertTrue(m.compact)
    }

    @Test
    fun `相册不同屏宽动态列数与几何`() {
        assertEquals(2, galleryEffectiveColumns(5, 320f))
        val m320 = galleryGridMetrics(320f, 5)
        assertEquals(2, m320.columns)
        assertEquals(138f, m320.cardWidthDp, 0.01f)

        // 411dp 竖屏仍 2 列，卡片更宽
        val m411 = galleryGridMetrics(411f, 4)
        assertEquals(2, m411.columns)
        assertTrue(m411.cardWidthDp > 180f)

        // 480dp 3 列；600dp 3 列；720/800dp 4 列
        assertEquals(3, galleryEffectiveColumns(4, 480f))
        assertEquals(3, galleryEffectiveColumns(4, 600f))
        assertEquals(4, galleryEffectiveColumns(4, 720f))
        assertEquals(4, galleryEffectiveColumns(4, 800f))

        // 1600dp 设计基准：4 列卡片 368×207、r16、遮罩 46（逐值对齐 Pixso 01）
        val m1600 = galleryGridMetrics(1600f, 4)
        assertEquals(4, m1600.columns)
        assertEquals(368f, m1600.cardWidthDp, 0.01f)
        assertEquals(207f, m1600.thumbHeightDp, 0.01f)
        assertEquals(16f, m1600.cornerDp, 0.01f)
        assertEquals(46f, m1600.scrimHeightDp, 0.01f)
        assertEquals(false, m1600.compact)
    }

    @Test
    fun `相册列数chip在可用列数内循环不卡死`() {
        // 360dp 最大 2 列：固定 2，不出现“点不动”
        assertEquals(2, galleryMaxColumns(360f))
        assertEquals(2, nextGalleryColumnsWithin(2, 2))
        // 600dp 最大 3 列：2→3→2
        assertEquals(3, nextGalleryColumnsWithin(2, 3))
        assertEquals(2, nextGalleryColumnsWithin(3, 3))
        // 800dp 最大 5 列：2→3→4→5→2
        assertEquals(5, nextGalleryColumnsWithin(4, 5))
        assertEquals(2, nextGalleryColumnsWithin(5, 5))
        // 字体放大时最小卡宽增大，列数不强行增加
        assertTrue(galleryMaxColumns(360f, 1.5f) <= 2)
    }

    @Test
    fun `播放器窄屏分档`() {
        assertTrue(isNarrowPlayerWidth(360f))
        assertTrue(isNarrowPlayerWidth(411f))
        assertTrue(isNarrowPlayerWidth(559f))
        assertFalse(isNarrowPlayerWidth(560f))
        assertFalse(isNarrowPlayerWidth(800f))
        assertFalse(isNarrowPlayerWidth(1600f))
    }
}
