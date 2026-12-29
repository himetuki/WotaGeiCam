package com.wotagei.cam.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.anim.LocalMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 全站滑块统一的「燃薪拖动」视觉色板与尺寸约束。
 *
 * 设计口径：
 * - 激活轨道本身始终带克制的「暗红 → 暖橙」炭火渐变；
 * - 按住/拖动时炭火微炽升温，推子周围泛微弱暖橙余热晕，并飘散 6 颗极微小炭烬火星；
 * - 松手后约 220~260ms 快速柔和熄灭，回归静止态炭火余温；
 * - 静止时零粒子、零帧循环、零额外能耗。
 */
object EmberPalette {
    // 静止态激活轨道：暗炭红 → 焦橙红 → 暖橙
    private const val COOL_START = 0xFF7A161B.toInt()
    private const val COOL_MID = 0xFFBA3A14.toInt()
    private const val COOL_END = 0xFFE4761E.toInt()

    // 拖动升温态：暗红微炽 → 灼橙 → 暖金橙
    private const val HOT_START = 0xFF9A1B1E.toInt()
    private const val HOT_MID = 0xFFE85012.toInt()
    private const val HOT_END = 0xFFFBA42C.toInt()

    // 推子炭芯：静止暗橙红 → 拖动亮暖橙
    private const val CORE_IDLE = 0xFFC2410C.toInt()
    private const val CORE_HOT = 0xFFFB923C.toInt()
    const val CORE_HIGHLIGHT = 0xFFFDE68A.toInt()

    // 轨道外晕与推子余热柔晕
    const val GLOW = 0xFFF97316.toInt()

    // 3 档微小炭烬火星色（亮暖金 / 亮暖橙 / 焦橙）
    val SPARK_TIERS = intArrayOf(
        0xFFFFE0A3.toInt(),
        0xFFFDAA58.toInt(),
        0xFFF97316.toInt()
    )

    fun trackStartArgb(heat: Float): Int = lerpArgb(COOL_START, HOT_START, heat.coerceIn(0f, 1f))
    fun trackMidArgb(heat: Float): Int = lerpArgb(COOL_MID, HOT_MID, heat.coerceIn(0f, 1f))
    fun trackEndArgb(heat: Float): Int = lerpArgb(COOL_END, HOT_END, heat.coerceIn(0f, 1f))
    fun thumbCoreArgb(heat: Float): Int = lerpArgb(CORE_IDLE, CORE_HOT, heat.coerceIn(0f, 1f))
    fun pearlArgb(heat: Float, blend: Float = 0.55f): Int =
        lerpArgb(0xFFFAFAFC.toInt(), 0xFFFFF2E2.toInt(), heat.coerceIn(0f, 1f) * blend.coerceIn(0f, 1f))

    fun trackColors(heat: Float): List<Color> {
        val h = heat.coerceIn(0f, 1f)
        return listOf(
            Color(trackStartArgb(h)),
            Color(trackMidArgb(h)),
            Color(trackEndArgb(h))
        )
    }

    fun thumbCoreColor(heat: Float): Color = Color(thumbCoreArgb(heat))
    fun glowColor(alpha: Float): Color = Color(GLOW).copy(alpha = alpha.coerceIn(0f, 1f))
    fun sparkColor(tier: Int): Color = Color(SPARK_TIERS[tier.coerceIn(0, SPARK_TIERS.lastIndex)])
}

/** 推子视觉形态：双环光学芯（胶囊滑杆） vs 液态银白珠（连续滑杆/原生替代滑杆/进度条）。 */
enum class EmberThumbStyle {
    DUAL_RING,
    LIQUID_PEARL
}

/** 燃薪拖动时围绕推子升腾的一颗极小炭烬微粒（相对推子中心的 dp 偏移）。 */
internal data class EmberSparkParticle(
    val dxDp: Float,
    val dyDp: Float,
    val radiusDp: Float,
    val alpha: Float,
    val colorTier: Int
)

/** 纯 ARGB 线性插值（不依赖 Android/Compose 运行时，JVM 单测可直接断言色值）。 */
internal fun lerpArgb(startArgb: Int, endArgb: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val a0 = (startArgb ushr 24) and 0xFF
    val r0 = (startArgb ushr 16) and 0xFF
    val g0 = (startArgb ushr 8) and 0xFF
    val b0 = startArgb and 0xFF
    val a1 = (endArgb ushr 24) and 0xFF
    val r1 = (endArgb ushr 16) and 0xFF
    val g1 = (endArgb ushr 8) and 0xFF
    val b1 = endArgb and 0xFF
    val a = (a0 + (a1 - a0) * f).toInt().coerceIn(0, 255)
    val r = (r0 + (r1 - r0) * f).toInt().coerceIn(0, 255)
    val g = (g0 + (g1 - g0) * f).toInt().coerceIn(0, 255)
    val b = (b0 + (b1 - b0) * f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * 计算所有滑块微弱的燃薪炭烬微粒（6 颗）。
 *
 * - 静止（[heat] <= 0.02f）严格返回空列表，零绘制零开销；
 * - 微粒极微小（半径 0.50~1.30dp），起点即位于推子外缘上方，避免被推子本体遮挡；
 * `dragDir > 0`（向右拖）时略微偏向推子左后方，`dragDir < 0`（向左拖）时偏向推子右后方；
 * - [wideSpread] = false（胶囊/参数滑杆）：严格收在 dx ±10.5dp、dy [-14.0, 4.0]dp；
 * - [wideSpread] = true（WotaSeekBar 24dp 画布）：严格收在 dx ±12.5dp、dy [-10.5, 4.5]dp，绝不溢出裁切。
 */
internal fun computeEmberRakeSparkles(
    phase: Float,
    heat: Float,
    dragDir: Float,
    wideSpread: Boolean = false
): List<EmberSparkParticle> {
    val h = heat.coerceIn(0f, 1f)
    if (h <= 0.02f) return emptyList()
    val p = ((phase % 1f) + 1f) % 1f
    val dir = dragDir.coerceIn(-1f, 1f)
    val twoPi = (2.0 * PI).toFloat()
    val xScale = if (wideSpread) 1.15f else 1.0f

    val baseDx = floatArrayOf(-5.4f, -1.6f, 2.4f, -3.8f, 0.9f, 4.5f)
    // 基准纵向上抬至推子外缘上方，避免生于白环中心被推子挡住
    val baseDy = if (wideSpread) {
        floatArrayOf(-1.8f, -2.8f, -1.2f, -3.2f, -2.0f, -2.6f)
    } else {
        floatArrayOf(-3.6f, -4.8f, -2.8f, -5.4f, -4.0f, -5.0f)
    }
    val phaseOff = floatArrayOf(0.00f, 0.18f, 0.36f, 0.51f, 0.69f, 0.84f)
    val radii = floatArrayOf(1.20f, 0.78f, 1.02f, 0.72f, 0.90f, 1.10f)
    val tiers = intArrayOf(0, 1, 2, 0, 1, 2)
    val maxDx = if (wideSpread) 12.5f else 10.5f
    val minDy = if (wideSpread) -10.5f else -14.0f
    val maxDy = if (wideSpread) 4.5f else 4.0f
    val riseSpan = if (wideSpread) 7.0f else 9.0f

    return List(6) { i ->
        val life = ((p + phaseOff[i]) % 1f)
        val fadeIn = (life / 0.14f).coerceIn(0f, 1f)
        val fadeOut = ((1f - life) / 0.52f).coerceIn(0f, 1f)
        val envelope = (fadeIn * fadeOut).coerceIn(0f, 1f)
        val riseNorm = life * 0.45f + life * life * 0.55f
        val riseDp = -riseSpan * riseNorm
        val trailDx = -dir * (2.0f + 3.8f * life) * xScale
        val swayDx = sin(twoPi * (life + i * 0.19f) + dir * 0.7f) * 1.45f * xScale
        val dx = (baseDx[i] * xScale) + trailDx * 0.72f + swayDx
        val wobbleDy = cos(twoPi * (life + i * 0.13f)) * 0.40f
        val dy = baseDy[i] + riseDp + wobbleDy

        val clampedDx = dx.coerceIn(-maxDx, maxDx)
        val clampedDy = dy.coerceIn(minDy, maxDy)
        val alpha = (envelope * (0.40f + 0.50f * h) * (1f - 0.30f * life)).coerceIn(0f, 0.88f)
        val radius = (radii[i] * (0.86f + 0.14f * envelope)).coerceIn(0.48f, 1.32f)
        EmberSparkParticle(
            dxDp = clampedDx,
            dyDp = clampedDy,
            radiusDp = radius,
            alpha = alpha,
            colorTier = tiers[i]
        )
    }
}

/** 燃薪热度单步演化（纯函数）：按住约 70ms 起燃，松手后约 240ms 柔和熄灭归零。 */
internal fun stepEmberHeat(currentHeat: Float, active: Boolean, speed01: Float, dtMs: Long): Float {
    val dt = dtMs.coerceIn(1L, 48L)
    val cur = currentHeat.coerceIn(0f, 1f)
    return if (active) {
        val target = 0.84f + 0.16f * speed01.coerceIn(0f, 1f)
        val k = 1f - exp(-dt / 70f)
        (cur + (target - cur) * k).coerceIn(0f, 1f)
    } else {
        val k = 1f - exp(-dt / 56f)
        val next = cur * (1f - k)
        if (next < 0.008f) 0f else next.coerceIn(0f, 1f)
    }
}

/**
 * 单个滑块的燃薪状态机（轻量、无禁用动画 API，静止零帧循环）。
 * 系统开启「减少动效」或用户设为「无动画」档时自动降级为静态不可动热值（轨迹仍有暗红→暖橙渐变）。
 */
@Stable
internal class EmberSliderState {
    var active by mutableStateOf(false)
    var heat by mutableFloatStateOf(0f)
        internal set
    var phase by mutableFloatStateOf(0f)
        internal set
    var dragDir by mutableFloatStateOf(0f)
        internal set
    internal var speed = 0f
    private var lastFrac = Float.NaN

    fun onDragStart() {
        if (!active) {
            active = true
            lastFrac = Float.NaN
            speed = 0f
        }
    }

    fun onValueChanged(fraction: Float) {
        if (!active) {
            active = true
            lastFrac = Float.NaN
            speed = 0f
        }
        val f = fraction.coerceIn(0f, 1f)
        if (lastFrac.isFinite()) {
            val delta = f - lastFrac
            if (abs(delta) > 0.0008f) {
                val sample = if (delta > 0f) 1f else -1f
                dragDir = (dragDir * 0.55f + sample * 0.45f).coerceIn(-1f, 1f)
                speed = (speed + abs(delta) * 9f).coerceIn(0f, 1f)
            }
        }
        lastFrac = f
    }

    fun onDragEnd() {
        active = false
        lastFrac = Float.NaN
        speed = 0f
    }
}

@Composable
internal fun rememberEmberSliderState(): EmberSliderState {
    val state = remember { EmberSliderState() }
    val motion = LocalMotion.current
    val animate = motion.permBreathEnabled
    LaunchedEffect(state.active, animate) {
        if (!animate) {
            state.heat = if (state.active) 1f else 0f
            state.phase = 0f
            state.dragDir = 0f
            return@LaunchedEffect
        }
        if (!state.active && state.heat <= 0.005f) {
            state.heat = 0f
            state.phase = 0f
            state.dragDir = 0f
            return@LaunchedEffect
        }
        var lastMs = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val dtMs = (now - lastMs).coerceIn(1L, 48L)
            lastMs = now
            state.speed = (state.speed * exp(-dtMs / 130f)).coerceIn(0f, 1f)
            if (!state.active) {
                state.dragDir = (state.dragDir * exp(-dtMs / 170f)).coerceIn(-1f, 1f)
            }
            state.heat = stepEmberHeat(state.heat, state.active, state.speed, dtMs)
            val periodSec = if (state.active) 1.85f else 1.30f
            val nextPhase = state.phase + (dtMs / 1000f) / periodSec
            state.phase = ((nextPhase % 1f) + 1f) % 1f
            if (!state.active && state.heat <= 0f) {
                state.phase = 0f
                state.dragDir = 0f
                break
            }
        }
    }
    return state
}

/**
 * 在 Canvas 中绘制单条带「燃薪拖动」视觉的滑块轨道、刻度、推子与极微弱炭烬火星。
 */
internal fun DrawScope.drawEmberTrackAndThumb(
    startX: Float,
    endX: Float,
    thumbX: Float,
    cy: Float,
    trackHeightPx: Float,
    thumbRadiusPx: Float,
    idleTrackColor: Color,
    activeEnabled: Boolean,
    heat: Float,
    phase: Float,
    dragDir: Float,
    thumbStyle: EmberThumbStyle = EmberThumbStyle.LIQUID_PEARL,
    tickFractions: List<Float>? = null,
    idleTickColor: Color = Color.White.copy(alpha = 0.30f),
    activeTickColor: Color = Color.White.copy(alpha = 0.64f),
    wideSparkSpread: Boolean = false
) {
    val span = (endX - startX).coerceAtLeast(1f)
    val clampedThumbX = thumbX.coerceIn(startX, endX)
    val h = if (activeEnabled) heat.coerceIn(0f, 1f) else 0f

    // 1. 未激活槽轨
    drawRoundRect(
        color = if (activeEnabled) idleTrackColor else idleTrackColor.copy(alpha = idleTrackColor.alpha * 0.55f),
        topLeft = Offset(startX, cy - trackHeightPx / 2f),
        size = Size(span, trackHeightPx),
        cornerRadius = CornerRadius(trackHeightPx / 2f)
    )

    // 2. 激活段（暗红 → 暖橙炭火渐变 + 拖动升温柔光晕）
    val activeSpan = (clampedThumbX - startX).coerceAtLeast(0f)
    if (activeSpan > 0.5f && activeEnabled) {
        if (h > 0.02f) {
            // 轨道外柔光晕（克制微弱）
            val glowW = trackHeightPx + 2.8.dp.toPx()
            drawRoundRect(
                color = EmberPalette.glowColor(alpha = 0.24f * h),
                topLeft = Offset(startX, cy - glowW / 2f),
                size = Size(activeSpan, glowW),
                cornerRadius = CornerRadius(glowW / 2f)
            )
            // 推子后方微小热核余温晕
            val coreShift = -dragDir.coerceIn(-1f, 1f) * 2.5.dp.toPx()
            val hotCenter = Offset(
                x = (clampedThumbX + coreShift).coerceIn(startX, endX),
                y = cy
            )
            val hotR = (thumbRadiusPx * 2.45f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        EmberPalette.glowColor(alpha = 0.26f * h),
                        Color.Transparent
                    ),
                    center = hotCenter,
                    radius = hotR
                ),
                radius = hotR,
                center = hotCenter
            )
        }
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = EmberPalette.trackColors(h),
                startX = startX,
                endX = (startX + activeSpan).coerceAtLeast(startX + 1f)
            ),
            topLeft = Offset(startX, cy - trackHeightPx / 2f),
            size = Size(activeSpan, trackHeightPx),
            cornerRadius = CornerRadius(trackHeightPx / 2f)
        )
    }

    // 3. 精密刻度光点
    if (tickFractions != null && tickFractions.size >= 2) {
        val dotR = 1.1.dp.toPx()
        for (tf in tickFractions) {
            val tx = startX + span * tf.coerceIn(0f, 1f)
            val passed = tx <= clampedThumbX + 0.5f
            drawCircle(
                color = when {
                    !activeEnabled -> idleTickColor.copy(alpha = idleTickColor.alpha * 0.75f)
                    passed -> activeTickColor
                    else -> idleTickColor
                },
                radius = dotR,
                center = Offset(tx, cy)
            )
        }
    }

    // 4. 推子余热晕与本体
    val thumbCenter = Offset(clampedThumbX, cy)
    if (!activeEnabled) {
        if (thumbStyle == EmberThumbStyle.DUAL_RING) {
            drawCircle(WotaColor.textLo.copy(alpha = 0.65f), radius = thumbRadiusPx, center = thumbCenter)
            drawCircle(Color(0xFF475569), radius = thumbRadiusPx * 0.37f, center = thumbCenter)
        } else {
            drawCircle(Color.White.copy(alpha = 0.14f), radius = thumbRadiusPx * 1.40f, center = thumbCenter)
            drawCircle(WotaColor.textLo.copy(alpha = 0.62f), radius = thumbRadiusPx * 0.90f, center = thumbCenter)
        }
        return
    }

    // 推子外圈柔晕：静止柔和白/暖白，拖动时泛暖橙余热晕
    if (h > 0.015f) {
        drawCircle(
            color = EmberPalette.glowColor(alpha = 0.30f * h),
            radius = thumbRadiusPx * (1.46f + 0.18f * h),
            center = thumbCenter
        )
    }
    if (h < 0.96f) {
        val idleHaloAlpha = (1f - h) * 0.24f
        drawCircle(
            color = Color.White.copy(alpha = idleHaloAlpha),
            radius = thumbRadiusPx * 1.42f,
            center = thumbCenter
        )
    }

    when (thumbStyle) {
        EmberThumbStyle.DUAL_RING -> {
            drawCircle(
                color = Color(lerpArgb(0xFFF8FAFC.toInt(), 0xFFFFF5E8.toInt(), h * 0.65f)),
                radius = thumbRadiusPx,
                center = thumbCenter
            )
            drawCircle(
                color = EmberPalette.thumbCoreColor(h),
                radius = thumbRadiusPx * 0.37f,
                center = thumbCenter
            )
            if (h > 0.06f) {
                drawCircle(
                    color = Color(EmberPalette.CORE_HIGHLIGHT).copy(alpha = 0.78f * h),
                    radius = thumbRadiusPx * 0.16f,
                    center = thumbCenter
                )
            }
        }
        EmberThumbStyle.LIQUID_PEARL -> {
            val pearlColor = Color(lerpArgb(0xFFFAFAFC.toInt(), 0xFFFFF2E2.toInt(), h * 0.55f))
            drawCircle(
                color = pearlColor,
                radius = thumbRadiusPx * 0.92f,
                center = thumbCenter
            )
            // 极微小暖橙炭芯点：静止低透明暗示余烬，拖动时变亮
            drawCircle(
                color = EmberPalette.thumbCoreColor(h).copy(alpha = 0.48f + 0.34f * h),
                radius = thumbRadiusPx * 0.34f,
                center = thumbCenter
            )
            if (h > 0.06f) {
                drawCircle(
                    color = Color(EmberPalette.CORE_HIGHLIGHT).copy(alpha = 0.72f * h),
                    radius = thumbRadiusPx * 0.15f,
                    center = thumbCenter
                )
            }
        }
    }

    // 5. 燃薪炭烬火星微粒（仅拖动/余温时渲染，极微弱）
    if (h > 0.02f) {
        drawEmberSparkles(
            thumbCenter = thumbCenter,
            startX = startX,
            endX = endX,
            heat = h,
            phase = phase,
            dragDir = dragDir,
            wideSpread = wideSparkSpread
        )
    }
}

/** 在指定推子中心周围绘制极微弱的燃薪炭烬微粒。 */
internal fun DrawScope.drawEmberSparkles(
    thumbCenter: Offset,
    startX: Float,
    endX: Float,
    heat: Float,
    phase: Float,
    dragDir: Float,
    wideSpread: Boolean = false
) {
    val particles = computeEmberRakeSparkles(
        phase = phase,
        heat = heat,
        dragDir = dragDir,
        wideSpread = wideSpread
    )
    if (particles.isEmpty()) return
    val density = this.density
    val minX = startX - 4.dp.toPx()
    val maxX = endX + 4.dp.toPx()
    for (p in particles) {
        if (p.alpha <= 0.015f) continue
        val px = (thumbCenter.x + p.dxDp * density).coerceIn(minX, maxX)
        val py = thumbCenter.y + p.dyDp * density
        val center = Offset(px, py)
        val rPx = (p.radiusDp * density).coerceAtLeast(0.6f)
        val baseColor = EmberPalette.sparkColor(p.colorTier)
        // 极淡暖橙外晕 + 微小亮核
        drawCircle(
            color = EmberPalette.glowColor(alpha = p.alpha * 0.30f),
            radius = rPx * 2.05f,
            center = center
        )
        drawCircle(
            color = baseColor.copy(alpha = p.alpha),
            radius = rPx,
            center = center
        )
    }
}

/**
 * 统一的燃薪拖动交互绑定：同时提供 [EmberSliderState] 与供上层 M3 [Slider] 复用的
 * [MutableInteractionSource]（按下起燃、松手快速熄灭，禁用态自动熄火）。
 */
@Composable
internal fun rememberEmberSliderInteraction(
    enabled: Boolean = true
): Pair<EmberSliderState, MutableInteractionSource> {
    val state = rememberEmberSliderState()
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { ev ->
            when (ev) {
                is DragInteraction.Start -> if (enabled) state.onDragStart()
                is DragInteraction.Stop, is DragInteraction.Cancel -> state.onDragEnd()
            }
        }
    }
    LaunchedEffect(enabled) {
        if (!enabled) state.onDragEnd()
    }
    return state to interaction
}

/**
 * 通用燃薪特效滑块（替代原生 Material Slider，用于设置页弧焊缝、连续滑块与蓝牙音量等）：
 * - 保留原生 M3 Slider 的刻度吸附（[steps]）、无障碍与拖拽手感；
 * - 下层 Canvas 统一绘制暗红→暖橙炭火激活轨道、微弱炭烬火星与液态银白推子。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmberSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    boxHeightDp: Dp = 34.dp,
    trackHeightDp: Dp = 3.5.dp,
    thumbRadiusDp: Dp = 6.5.dp,
    idleTrackColor: Color = Color.White.copy(alpha = 0.22f),
    showTicks: Boolean = steps > 0
) {
    val (state, interaction) = rememberEmberSliderInteraction(enabled = enabled)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)

    val span = valueRange.endInclusive - valueRange.start
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = if (span > 0f) ((clamped - valueRange.start) / span).coerceIn(0f, 1f) else 0f

    val tickFractions = remember(steps, showTicks) {
        if (showTicks && steps >= 0 && steps <= 48) {
            val total = steps + 2
            List(total) { i -> i.toFloat() / (total - 1).toFloat() }
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(boxHeightDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(boxHeightDp)
        ) {
            val inset = (thumbRadiusDp + 3.dp).toPx()
            val startX = inset.coerceAtMost(size.width / 2f)
            val endX = (size.width - inset).coerceAtLeast(startX)
            val thumbX = startX + (endX - startX) * fraction
            val cy = size.height / 2f
            drawEmberTrackAndThumb(
                startX = startX,
                endX = endX,
                thumbX = thumbX,
                cy = cy,
                trackHeightPx = trackHeightDp.toPx(),
                thumbRadiusPx = thumbRadiusDp.toPx(),
                idleTrackColor = idleTrackColor,
                activeEnabled = enabled,
                heat = if (enabled) state.heat else 0f,
                phase = state.phase,
                dragDir = state.dragDir,
                thumbStyle = EmberThumbStyle.LIQUID_PEARL,
                tickFractions = tickFractions
            )
        }
        Slider(
            value = clamped,
            onValueChange = { raw ->
                val next = raw.coerceIn(valueRange.start, valueRange.endInclusive)
                val f = if (span > 0f) ((next - valueRange.start) / span).coerceIn(0f, 1f) else 0f
                state.onValueChanged(f)
                latestOnChange(next)
            },
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            interactionSource = interaction,
            onValueChangeFinished = {
                state.onDragEnd()
                latestOnFinish?.invoke()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(boxHeightDp),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
                disabledThumbColor = Color.Transparent,
                disabledActiveTrackColor = Color.Transparent,
                disabledInactiveTrackColor = Color.Transparent,
                disabledActiveTickColor = Color.Transparent,
                disabledInactiveTickColor = Color.Transparent
            ),
            // 清空 M3 默认 thumb/track 图形，仅保留空白测量占位撑开满宽触控区（避免按下态 StateLayer 灰盘/阴影并防止触控区缩窄）
            thumb = { Box(Modifier.size(thumbRadiusDp * 2f)) },
            track = { Box(Modifier.fillMaxWidth().height(boxHeightDp)) }
        )
    }
}
