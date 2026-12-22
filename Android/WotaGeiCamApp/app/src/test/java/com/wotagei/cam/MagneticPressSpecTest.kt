package com.wotagei.cam

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 96 顶栏返回磁吸：offset .42/.80 · 415 / 120ms 线性 · reduced 0。 */
class MagneticPressSpecTest {
    @Test
    fun magneticUsesOffsetSpringAndTweenByMode() {
        val liquid = MotionSpec(MotionMode.LIQUID, 1f)
        assertTrue(liquid.magnetic is SpringSpec<*>)
        assertTrue(liquid.magneticEnabled)
        val fluent = MotionSpec(MotionMode.FLUENT, 1f)
        assertTrue(fluent.magnetic is TweenSpec<*>)
        assertTrue(fluent.magneticEnabled)
        val plain = MotionSpec(MotionMode.PLAIN, 1f)
        assertTrue(plain.magnetic is TweenSpec<*>)
        assertTrue(plain.magneticEnabled)
    }

    @Test
    fun reducedMagneticDoesNotMove() {
        val reduced = MotionSpec(MotionMode.LIQUID, 1f, reduced = true)
        assertFalse(reduced.magneticEnabled)
        assertTrue(reduced.magnetic is TweenSpec<*>)
    }
}
