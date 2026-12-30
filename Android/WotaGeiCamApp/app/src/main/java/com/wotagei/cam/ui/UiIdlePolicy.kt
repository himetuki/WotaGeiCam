package com.wotagei.cam.ui

import android.app.Activity
import android.os.Build
import kotlin.math.abs

/**
 * 无操作 UI 低刷新率策略：
 * - 无触摸且无弹窗/拖拽/分屏动画超过 [UI_IDLE_TIMEOUT_MS] 后切入空闲节能态；
 * - 空闲态下水平俯仰仪降频到 10Hz（[LEVEL_IDLE_MIN_INTERVAL_MS]）且过滤微抖，
 *   同时大幅转动（>= [LEVEL_WAKE_JUMP_DEG]）即时直通不卡手；
 * - 滑动/交互态恢复高刷（[LEVEL_ACTIVE_MIN_STEP_DEG] / [LUMA_ACTIVE_PERIOD_MS]）。
 */
const val UI_IDLE_TIMEOUT_MS = 3_000L
const val LEVEL_IDLE_MIN_INTERVAL_MS = 100L
const val LEVEL_IDLE_MIN_STEP_DEG = 0.25f
const val LEVEL_WAKE_JUMP_DEG = 1.5f
const val LEVEL_ACTIVE_MIN_STEP_DEG = 0.05f
const val LUMA_ACTIVE_PERIOD_MS = 250L
const val LUMA_IDLE_PERIOD_MS = 1_000L

/**
 * 为支持多刷新率档位的屏幕挑选空闲低刷新率目标（Hz）。
 *
 * 返回 null 表示单档屏（如仅 60Hz）或不存在满足预览帧率下限的低刷档，此时调用方不改写窗口刷新率。
 */
fun selectIdleRefreshRateHz(supportedRatesHz: List<Float>, previewFps: Int): Float? {
    val distinct = supportedRatesHz
        .filter { it.isFinite() && it > 0f }
        .distinct()
        .sorted()
    if (distinct.size < 2) return null
    val maxRate = distinct.last()
    val floorHz = maxOf(30f, previewFps.toFloat())
    val candidates = distinct.filter { it < maxRate - 1f && it >= floorHz }
    if (candidates.isEmpty()) return null
    return candidates.firstOrNull { it <= 60.5f } ?: candidates.first()
}

/**
 * 水平仪/俯仰仪单个通道是否应发布本次采样给 Compose：
 * - 活跃态：变化 >= [LEVEL_ACTIVE_MIN_STEP_DEG] 即放行；
 * - 空闲态：大幅转动（>= [LEVEL_WAKE_JUMP_DEG]）即时放行；其余需满足
 *   距上次发布 >= [LEVEL_IDLE_MIN_INTERVAL_MS] 且变化 >= [LEVEL_IDLE_MIN_STEP_DEG]。
 */
fun shouldEmitLevelSample(
    prevValue: Float,
    nextValue: Float,
    elapsedSinceEmitMs: Long,
    idleLowRate: Boolean
): Boolean {
    val delta = abs(nextValue - prevValue)
    if (!idleLowRate) return delta >= LEVEL_ACTIVE_MIN_STEP_DEG
    if (delta >= LEVEL_WAKE_JUMP_DEG) return true
    return elapsedSinceEmitMs >= LEVEL_IDLE_MIN_INTERVAL_MS && delta >= LEVEL_IDLE_MIN_STEP_DEG
}

/** 仅当显示模式支持多刷新率档位时，在空闲/活跃间切换窗口刷新率提示，避免单档屏产生多余窗口更新。 */
fun applyWindowIdleRefreshRate(activity: Activity?, idleLowRate: Boolean, previewFps: Int) {
    val act = activity ?: return
    val window = act.window ?: return
    @Suppress("DEPRECATION")
    val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        act.display
    } else {
        act.windowManager.defaultDisplay
    }
    val modes = display?.supportedModes
    val rates = if (modes != null && modes.isNotEmpty()) {
        modes.map { it.refreshRate }
    } else {
        listOfNotNull(display?.refreshRate)
    }
    val targetHz = if (idleLowRate) {
        selectIdleRefreshRateHz(rates, previewFps) ?: 0f
    } else {
        0f
    }
    val lp = window.attributes
    if (abs(lp.preferredRefreshRate - targetHz) > 0.5f) {
        lp.preferredRefreshRate = targetHz
        window.attributes = lp
    }
}
