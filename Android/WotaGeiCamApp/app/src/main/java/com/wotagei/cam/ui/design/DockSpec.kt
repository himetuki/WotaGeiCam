package com.wotagei.cam.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 录制页 Dock 与星环几何（三端共用，2026-12-21 全界面改造 P0）。
 *
 * 口径来源：画布 05 / 11（v2.3）+ CROSS_PLATFORM_SPEC §2 + 手册 §8.2：
 * - Dock：334×88，圆角 45，内边距 22，侧槽 64×48（圆角 24），三段间距 37；
 *   左镜头 / 中录制 / 右相册；底板 #1A1A1A 55% + 描边白 49%（Dock 专属档，不是通用 glassThick 20% 描边）。
 * - 星环：行星直径默认 56（画布 11 + 设计侧 GlassTokens.RingSpec；xplat §2 的 52 是旧稿，按待确认可配置）、
 *   环 88 / 环宽 3 / 缺口 24° / 最多 2 层 / 起录扩散只播 1 次 420ms。
 *
 * 所有数值均为可配置默认值；`PlatformTokens.kt` 的 DockMetrics(420/32/14/88) 是旧稿，不采用。
 */
@Immutable
data class DockMetrics(
    val width: Dp = 334.dp,
    val height: Dp = 88.dp,
    val corner: Dp = 45.dp,
    val padding: Dp = 22.dp,
    val sideSlotWidth: Dp = 64.dp,
    val sideSlotHeight: Dp = 48.dp,
    val sideSlotCorner: Dp = 24.dp,
    val slotGap: Dp = 37.dp,
    val bodyAlpha: Float = 0.32f,
    val borderAlpha: Float = 0.49f,
    val ring: RingSpec = RingSpec(),
)

@Immutable
data class RingSpec(
    val planetDiameter: Dp = 56.dp,
    val ringDiameter: Dp = 88.dp,
    val ringStroke: Dp = 3.dp,
    val gapDegrees: Float = 24f,
    val maxLayers: Int = 2,
    val burstDurationMs: Int = 420,
    val orbitWidth: Dp = 112.dp,
    val orbitHeight: Dp = 30.dp,
    val haloDiameter: Dp = 90.dp,
)

object WotaDock {
    val metrics = DockMetrics()
}

object WotaStarRing {
    val spec = RingSpec()
}
