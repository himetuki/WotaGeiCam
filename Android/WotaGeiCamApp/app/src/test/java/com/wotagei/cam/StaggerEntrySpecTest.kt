package com.wotagei.cam

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 96 / §9 内容错峰入场：
 * - 流体档每行 +20ms 且上限 60ms（+180ms 单行 ≤ 240ms）；
 * - 无动画档无错峰（delay 0）且 120ms 线性；
 * - reduced 0ms 直达。
 */
class StaggerEntrySpecTest {
    @Test
    fun staggerDelayIs20PerIndexCappedAt60() {
        val liquid = MotionSpec(MotionMode.LIQUID, 1f)
        assertEquals(listOf(0, 20, 40, 60, 60, 60), (0..5).map { liquid.staggerDelayMs(it) })
        val fluent = MotionSpec(MotionMode.FLUENT, 1f)
        assertEquals(listOf(0, 20, 40, 60, 60), (0..4).map { fluent.staggerDelayMs(it) })
        assertTrue("液态错峰入场用弹簧规格", liquid.staggerIn is SpringSpec<*>)
        assertTrue("流畅错峰入场用 tween", fluent.staggerIn is TweenSpec<*>)
    }

    @Test
    fun plainAndReducedHaveNoStaggerAndStillAnimateProperly() {
        val plain = MotionSpec(MotionMode.PLAIN, 1f)
        assertEquals(listOf(0, 0, 0), (0..2).map { plain.staggerDelayMs(it) })
        assertTrue(plain.staggerIn is TweenSpec<*>)
        val reduced = MotionSpec(MotionMode.LIQUID, 1f, reduced = true)
        assertEquals(listOf(0, 0, 0), (0..2).map { reduced.staggerDelayMs(it) })
    }
}
