package com.wotagei.cam

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 96/§9.2 Toast/提示浮层：液态 8vp spring、流畅 4vp 415、无动画/reduced 0 + 120 线性。 */
class ToastRiseSpecTest {
    @Test
    fun toastRiseMatchesModeTable() {
        val liquid = MotionSpec(MotionMode.LIQUID, 1f)
        assertEquals(8f, liquid.toastRiseDp, 0f)
        assertTrue(liquid.toastRiseOffset is SpringSpec<*>)
        val fluent = MotionSpec(MotionMode.FLUENT, 1f)
        assertEquals(4f, fluent.toastRiseDp, 0f)
        assertTrue(fluent.toastRiseOffset is TweenSpec<*>)
        val plain = MotionSpec(MotionMode.PLAIN, 1f)
        assertEquals(0f, plain.toastRiseDp, 0f)
        assertTrue(plain.toastRiseOffset is TweenSpec<*>)
        val reduced = MotionSpec(MotionMode.LIQUID, 1f, reduced = true)
        assertEquals(0f, reduced.toastRiseDp, 0f)
        assertTrue(reduced.toastRiseOffset is TweenSpec<*>)
    }
}
