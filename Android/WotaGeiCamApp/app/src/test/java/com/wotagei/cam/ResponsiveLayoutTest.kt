package com.wotagei.cam

import com.wotagei.cam.ui.design.clampPopupWidthDp
import com.wotagei.cam.ui.design.galleryAutoColumns
import com.wotagei.cam.ui.design.isNarrowPlayerWidth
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
    fun `播放器窄屏分档`() {
        assertTrue(isNarrowPlayerWidth(360f))
        assertTrue(isNarrowPlayerWidth(411f))
        assertTrue(isNarrowPlayerWidth(559f))
        assertFalse(isNarrowPlayerWidth(560f))
        assertFalse(isNarrowPlayerWidth(800f))
        assertFalse(isNarrowPlayerWidth(1600f))
    }
}
