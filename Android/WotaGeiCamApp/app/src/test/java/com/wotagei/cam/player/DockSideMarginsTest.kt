package com.wotagei.cam.player

import android.view.Surface
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放器与对比页左右 Dock 横屏摆放方向自适应贴边纯函数单测：
 * - ROTATION_90（左上右下，机身顶部/刘海在左）→ 左远离边缘、右贴边；
 * - ROTATION_270（左下右上，机身顶部/刘海在右）→ 右远离边缘、左贴边；
 * - 远离侧按实测刘海深度收缩，较旧版 38dp 大幅收紧。
 */
class DockSideMarginsTest {

    @Test
    fun `左上右下ROTATION_90时左Dock远离边缘右Dock贴边`() {
        val m = dockSideMarginsFor(Surface.ROTATION_90, cutoutLeftDp = 24.dp, cutoutRightDp = 0.dp)
        assertEquals(28.dp, m.leftMargin)
        assertEquals(0.dp, m.rightMargin)
        assertFalse(m.leftFlush)
        assertTrue(m.rightFlush)
    }

    @Test
    fun `左下右上ROTATION_270时右Dock远离边缘左Dock贴边`() {
        val m = dockSideMarginsFor(Surface.ROTATION_270, cutoutLeftDp = 0.dp, cutoutRightDp = 22.dp)
        assertEquals(0.dp, m.leftMargin)
        assertEquals(26.dp, m.rightMargin)
        assertTrue(m.leftFlush)
        assertFalse(m.rightFlush)
    }

    @Test
    fun `无刘海报告时远离侧保持紧凑18dp兜底且绝不偏大`() {
        val m90 = dockSideMarginsFor(Surface.ROTATION_90, cutoutLeftDp = 0.dp, cutoutRightDp = 0.dp)
        assertEquals(18.dp, m90.leftMargin)
        assertEquals(0.dp, m90.rightMargin)

        val m270 = dockSideMarginsFor(Surface.ROTATION_270, cutoutLeftDp = 0.dp, cutoutRightDp = 0.dp)
        assertEquals(0.dp, m270.leftMargin)
        assertEquals(18.dp, m270.rightMargin)
    }
}
