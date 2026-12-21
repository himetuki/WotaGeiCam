package com.wotagei.cam

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 106 / §9.20 权限状态呼吸的三档口径：
 * - 液态：弹簧节奏（SpringSpec，response 0.32/ damping 0.65，与 float 同源参数）；
 * - 流畅：1.6s 循环（半程 800ms TweenSpec）；
 * - 无动画 / reduced：静态（permBreathEnabled=false，半程 tween 0）。
 */
class PermissionBreathSpecTest {
    @Test
    fun liquidUsesSpringAndFluentUsesTween() {
        val liquid = MotionSpec(MotionMode.LIQUID, 1f)
        assertTrue(liquid.permBreathEnabled)
        assertTrue("液态呼吸必须是弹簧节奏", liquid.permBreathHalf is SpringSpec<*>)

        val fluent = MotionSpec(MotionMode.FLUENT, 1f)
        assertTrue(fluent.permBreathEnabled)
        assertTrue("流畅呼吸必须是 1.6s 循环 tween（半程）", fluent.permBreathHalf is TweenSpec<*>)
    }

    @Test
    fun plainAndReducedStayStatic() {
        assertFalse("无动画档权限点必须静态常亮", MotionSpec(MotionMode.PLAIN, 1f).permBreathEnabled)
        assertFalse("reduced 下权限点必须静态常亮", MotionSpec(MotionMode.LIQUID, 1f, reduced = true).permBreathEnabled)
        assertFalse("reduced 下流畅也静态", MotionSpec(MotionMode.FLUENT, 1f, reduced = true).permBreathEnabled)
        assertEquals(1f, MotionSpec(MotionMode.LIQUID, 1f, reduced = true).pressScale, 0f)
    }
}
