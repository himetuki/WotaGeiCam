package com.wotagei.cam.ui.anim.hos

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * HarmonyOS springMotion 映射。
 *
 * 官方参数是 response / dampingFraction / overlapDuration；
 * Compose 的 spring() 用 stiffness / dampingRatio 表达，换算公式见 [of]。
 *
 * 这里只提供参数，不改变任何既有动画的调用点。
 */
object WotaSpring {

    /** 按压回弹 */
    val press = SpringSpec<Float>(
        stiffness = 900f,
        dampingRatio = 0.90f,
    )

    /** 弹窗进入 / 退出 */
    val popup = SpringSpec<Float>(
        stiffness = 420f,
        dampingRatio = 0.82f,
    )

    /** 半模态上滑与回弹 */
    val sheet = SpringSpec<Float>(
        stiffness = 320f,
        dampingRatio = 0.86f,
    )

    /** Dock 展开、星环扩散 */
    val dock = SpringSpec<Float>(
        stiffness = 260f,
        dampingRatio = 0.88f,
    )

    /**
     * 官方 (response, dampingFraction) → Compose spring。
     *
     * response 是完成一次振荡的期望时长（秒），stiffness 与 1/response² 成正比。
     * 常量 [K] 是可配置默认值，按设备刷新率与体感标定。
     */
    fun of(responseSeconds: Float, dampingFraction: Float, k: Float = K): SpringSpec<Float> {
        val stiffness = k / (responseSeconds * responseSeconds)
        return spring(stiffness = stiffness, dampingRatio = dampingFraction)
    }

    const val K = 34f
}

/**
 * 弹窗自身动效：进入可跟手，退出更快。
 *
 * 与画布「动效规范」一致：
 * - 进入 0.32s，缩放 0.98→1，上移 8vp，透明度 0→1
 * - 退出 0.24s，缩放 1→0.99，下移 6vp，透明度 1→0
 */
object PopupMotion {
    const val ENTER_RESPONSE = 0.32f
    const val EXIT_RESPONSE = 0.24f
    const val ENTER_SCALE_FROM = 0.98f
    const val ENTER_TRANSLATE_DP = 8
    const val EXIT_TRANSLATE_DP = 6

    /** 内容错峰：每行 +20ms，单行 180ms */
    const val STAGGER_STEP_MS = 20
    const val STAGGER_ITEM_MS = 180
    const val STAGGER_TOTAL_CAP_MS = 240

    /** 减少动效开关：全部归零，只保留状态切换 */
    fun scaled(enabled: Boolean): Float = if (enabled) 1f else 0f
}

/**
 * 录制键「行星环」动画参数（画布：录制键 · 行星环动画帧）。
 *
 * 只描述外观运动：环的旋转、卫星取点、行星呼吸与起录扩散。
 * 不涉及录制状态机；周期与倾角均为可配置默认值。
 */
object RingMotion {
    /** 待机一圈时长 */
    const val IDLE_PERIOD_MS = 12_000
    /** 录制中一圈时长（更快） */
    const val RECORDING_PERIOD_MS = 4_000
    /** 环倾角（两层椭圆共用） */
    const val TILT_DEGREES = 24f
    /** 两层环的半轴：外层 48×13，内层 44×10（视角像素，可缩放） */
    const val OUTER_RX = 48f
    const val OUTER_RY = 13f
    const val INNER_RX = 44f
    const val INNER_RY = 10f
    /** 环上卫星直径 */
    const val SATELLITE_DIAMETER = 6.8f
    /** 行星呼吸幅度与周期 */
    const val BREATH_SCALE = 0.02f
    const val BREATH_PERIOD_MS = 4_000
    /** 起录扩散：只播一次 */
    const val BURST_MS = 420
    /** 停录后环速归零 */
    const val STOP_SETTLE_MS = 160
    /** 减少动效：只保留呼吸 */
    const val REDUCED_MOTION_KEEPS_BREATH = true

    /**
     * 按压一次性动画（画布 GIF：planet-ring.gif，60 帧）。
     *
     * 只在按下录制键时触发一次，不循环：
     * 缩放 1.0 → 1.12 → 1.0（正弦），环旋转 0° → 360°（smoothstep），
     * 卫星同走一圈；首末帧姿态一致，可干净重触发。
     */
    /** 60 fps × 600 ms = 36 帧；比上一版 1.2 s 快一倍 */
    const val PRESS_ANIM_FPS = 60
    const val PRESS_ANIM_MS = 600
    const val PRESS_ANIM_FRAMES = 36
    const val PRESS_SCALE_PEAK = 0.12f
    const val PRESS_ANIM_LOOPS = false
    /** 环旋转：ease-out-back，末段轻微过冲后回稳（鸿蒙弹性阻尼感） */
    const val RING_EASE_OVERSHOOT = 1.2f
    /**
     * 图层：星环拆成两半——
     * 远半圈（180°–360°）画在行星之下，近半圈（0°–180°）画在行星之上；
     * 星点跟随所属半圈：近半圈压在行星上（全饱和），远半圈被行星遮挡。
     *
     * 星点：整圈只走一圈（屏幕角 360°），**只被遮挡一次**（自检 hidden runs = 1）。
     * 约束：环自转 360° 会让星点必须走 2 圈参数，遮挡两次；因此环改为 ±8° 轻摆。
     */
    const val SATELLITE_RELATIVE_LAPS = 1f
    const val RING_SWAY_DEG = 8f
    const val SATELLITE_FAR_ALPHA = 1f
    /** 缓动：时间轴对称 smootherstep（非贝塞尔，末尾减速更短） */
    fun smootherstep(t: Float): Float = t * t * t * (t * (6 * t - 15) + 10)
}

/** 控件内部动效时长（毫秒）。 */
object ControlMotion {

    const val PRESS_MS = 90
    const val STATE_MS = 120
    const val SWITCH_KNOB_MS = 180
    const val CHECK_SCALE_MS = 140
    const val SLIDER_SETTLE_MS = 160
    const val SWATCH_RING_MS = 120
    const val SWATCH_RIPPLE_MS = 200
    const val WHEEL_RESET_MS = 220
    const val CURVE_SETTLE_MS = 120
}
