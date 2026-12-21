package com.wotagei.cam.ui.anim

import androidx.compose.animation.core.SpringSpec

/**
 * 弹簧参数令牌（设计规范 §8 要求的 `WotaSpring` 入口）。
 *
 * 数值以 **§9 v2.3 动效唯一真源** 为准（液态 Q 弹槽位），不引入 §5 的旧 spring 预设：
 * - float：response 0.32s / dampingFraction 0.65
 * - offset：0.42s / 0.80
 * - press：0.20s / 0.90
 *
 * 只做 response/dampingFraction → Compose SpringSpec 的薄转发，换算唯一实现仍是
 * [LiquidSpring.stiffnessOf]（stiffness = (2π/response)²）；既有 `MotionSpec` 不动。
 */
data class WotaSpringSpec(val response: Float, val dampingFraction: Float)

object WotaSpring {
    val float = WotaSpringSpec(response = 0.32f, dampingFraction = 0.65f)
    val offset = WotaSpringSpec(response = 0.42f, dampingFraction = 0.80f)
    val press = WotaSpringSpec(response = 0.20f, dampingFraction = 0.90f)

    fun <T> spec(
        spring: WotaSpringSpec,
        timeScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = LiquidSpring.spec(
        responseSeconds = spring.response,
        dampingFraction = spring.dampingFraction,
        timeScale = timeScale,
        visibilityThreshold = visibilityThreshold,
    )
}
