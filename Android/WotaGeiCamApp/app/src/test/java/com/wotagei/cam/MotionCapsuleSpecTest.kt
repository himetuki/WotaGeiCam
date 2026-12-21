package com.wotagei.cam

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.wotagei.cam.ui.anim.MotionMode
import com.wotagei.cam.ui.anim.MotionSpec
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 画布 95：设置页三选项的选中胶囊「过渡由被点选项自身风格决定」。
 *
 * 源码只做类型路由守卫：液态被点 → 弹簧；流畅/无动画被点 → 补间；reduced → 液态也直达补间。
 * 具体视觉回弹倍数/时长由 MotionSpec 常量与真机画面验收，不在 JVM 假测。
 */
class MotionCapsuleSpecTest {
    @Test
    fun clickedOptionGovernsCapsuleSpec() {
        val liquid = MotionSpec(MotionMode.LIQUID, 1f)
        assertTrue(
            "被点液态档必须用弹簧迁格",
            liquid.capsuleSpec(MotionMode.LIQUID) is SpringSpec<*>
        )
        assertTrue(
            "被点流畅档必须用补间（415ms WotaEasing）而非继续液态弹簧",
            liquid.capsuleSpec(MotionMode.FLUENT) is TweenSpec<*>
        )
        assertTrue(
            "被点无动画档必须用补间（120ms 线性）",
            liquid.capsuleSpec(MotionMode.PLAIN) is TweenSpec<*>
        )
        val reduced = MotionSpec(MotionMode.LIQUID, 1f, reduced = true)
        assertTrue(
            "系统减少动效时被点液态也必须 0ms 直达（不许弹簧）",
            reduced.capsuleSpec(MotionMode.LIQUID) is TweenSpec<*>
        )
    }
}
