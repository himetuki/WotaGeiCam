package com.wotagei.cam

import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import org.junit.Assert.assertEquals
import org.junit.Test

/** 96 标题文字上浮：液态 8vp / 流畅 4vp / 无动画与 reduced 0（配合 motion.float）。 */
class TitleRiseSpecTest {
    @Test
    fun titleRiseDistancesFollowMode() {
        assertEquals(8f, MotionSpec(MotionMode.LIQUID, 1f).titleRiseDp, 0f)
        assertEquals(4f, MotionSpec(MotionMode.FLUENT, 1f).titleRiseDp, 0f)
        assertEquals(0f, MotionSpec(MotionMode.PLAIN, 1f).titleRiseDp, 0f)
        assertEquals(0f, MotionSpec(MotionMode.LIQUID, 1f, reduced = true).titleRiseDp, 0f)
        assertEquals(0f, MotionSpec(MotionMode.FLUENT, 1f, reduced = true).titleRiseDp, 0f)
    }
}
