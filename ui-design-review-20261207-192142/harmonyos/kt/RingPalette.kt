package com.wotagei.cam.ui.design.hos

import androidx.compose.ui.graphics.Color

/**
 * 录制键「行星」配色的 HarmonyOS 官方语义色映射。
 *
 * 来源（官方 design-guides/color 与 dark-mode 规范）：
 * - warning 一级警示色 #E84026 / 深色 #D94838
 * - alert   二级警示色 #ED6F21
 * - confirm 确认色 #64BB5C（本动画未使用）
 * - 深色模式：同一色相下只调明度，语义色色相保持不变
 * - 深色层级用明度差表达，不用投影
 *
 * 因此：恒星用一级警示色（录制语义），星环用二级警示色，
 * 星点在**同色相**上提亮，保证黑底可读 —— 不是另造一个新色。
 */
object RingPalette {
    /** 恒星（录制键本体） */
    val planet = Color(0xFFE84026)

    /** 星环主线 */
    val ring = Color(0xFFED6F21)

    /** 星点：alert 同色相、提高明度 */
    val star = Color(0xFFFF9F45)

    /** 深色底 */
    val background = Color(0xFF000000)

    /** 星环远半圈（在恒星之后）的不透明度 */
    const val RING_FAR_ALPHA = 0.42f

    /** 星环近半圈（在恒星之前）的不透明度 */
    const val RING_NEAR_ALPHA = 0.78f

    /** 行星左上高光 */
    const val HIGHLIGHT_ALPHA = 0.28f

    /** 暖色辉光（warning 低透明度） */
    const val GLOW_ALPHA = 0.16f
}

/**
 * 按压动画的时间轴：**缩放、星环旋转、星点绕行共用同一个缓动参数 e(t)**，
 * 三者严格同相位（e=0.5 时缩放最大、环转到 180°、星点到对面）。
 *
 * e(t) = smootherstep(t)：时间轴对称、加速/减速等长、末尾不拖尾。
 * 弹簧参数仅在需要“按住回弹”时使用，不参与这条一次性时间轴，
 * 否则弹簧前快后拖会与对称要求冲突、也会让三通道错相。
 */
object RingSpring {
    const val RESPONSE = 0.35f
    const val DAMPING_FRACTION = 0.85f
    const val OVERLAP_DURATION = 0.25f   // 官方默认，连续触发时衔接用

    /** 三通道共用的缓动（唯一时间轴） */
    fun sharedEase(t: Float): Float = t * t * t * (t * (6 * t - 15) + 10)
}
