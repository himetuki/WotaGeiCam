package com.wotagei.cam.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.anim.MotionSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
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

    // 短焰尾拉丝尾端焦暗红与前端亮金白芯（确保在深黑底与橙红已填充轨上均清晰可辨）
    const val TAIL_END_DARK = 0xFFB91C1C.toInt()
    const val TAIL_HEAD_BRIGHT = 0xFFFFF4CC.toInt()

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

/** 滑块燃薪特效总闸（单一真源）：PLAIN（无动画）与系统减少动效下返回 false，全站恢复原滑块。 */
internal fun shouldUseEmberSlider(motion: MotionSpec): Boolean = motion.emberSliderEnabled

@Composable
internal fun isEmberSliderEnabled(): Boolean = shouldUseEmberSlider(LocalMotion.current)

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

/** 拖动方向尾部的单颗短细拉丝焰粒（相对推子中心的 dp 偏移；start 靠近推子，end 指向拖动反方向尾部）。 */
internal data class EmberTailStreak(
    val startDxDp: Float,
    val startDyDp: Float,
    val endDxDp: Float,
    val endDyDp: Float,
    val strokeDp: Float,
    val alpha: Float,
    val colorTier: Int
)

/** 短焰尾整体几何：极淡短热尾晕 + 4 颗短细拉丝焰粒（仅在横向拖动产生位移时出现）。 */
internal data class EmberFlameTail(
    val dirSign: Float,
    val glowLengthDp: Float,
    val glowAlpha: Float,
    val streaks: List<EmberTailStreak>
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
 * 短焰尾动能单步演化（纯函数）：
 * - 有横向位移（[targetEnergy] > [currentEnergy]）时约 38ms 迅速跟手拉出；
 * - 拖动中停手约 140~180ms 迅速收短归零（按住不动不出尾巴）；
 * - 松手后约 120~160ms 更干脆地收拢熄灭。
 */
internal fun stepEmberTailEnergy(
    currentEnergy: Float,
    targetEnergy: Float,
    active: Boolean,
    dtMs: Long
): Float {
    val dt = dtMs.coerceIn(1L, 48L)
    val cur = currentEnergy.coerceIn(0f, 1f)
    val target = if (active) targetEnergy.coerceIn(0f, 1f) else 0f
    return if (target > cur) {
        val k = 1f - exp(-dt / 36f)
        (cur + (target - cur) * k).coerceIn(0f, 1f)
    } else {
        val tau = if (active) 66f else 46f
        val k = 1f - exp(-dt / tau)
        val next = cur + (target - cur) * k
        if (next < 0.01f && target <= 0.001f) 0f else next.coerceIn(0f, 1f)
    }
}

/**
 * 计算拖动方向尾部的「短焰尾」（极淡短热尾晕 + 4 颗短细拉丝焰粒）。
 *
 * - 静止或按住不动（[tailEnergy] <= 0.03f 或无明确方向 [dragDir]）严格返回 null，不长假尾巴；
 * - 拖动方向 [dragDir] > 0（向右拖）时尾巴严格落在推子左后方（dx < 0），反之落在右后方（dx > 0）；
 * - 贴近轨道中心窄带（|dy| <= 3.6dp），与上方飘散的点状炭烬火星分层，不遮挡刻度与文字。
 */
internal fun computeEmberFlameTail(
    phase: Float,
    heat: Float,
    tailEnergy: Float,
    dragDir: Float,
    wideSpread: Boolean = false
): EmberFlameTail? {
    val h = heat.coerceIn(0f, 1f)
    val e = tailEnergy.coerceIn(0f, 1f)
    if (h <= 0.02f || e <= 0.03f || abs(dragDir) <= 0.08f) return null

    val strength = (h * e).coerceIn(0f, 1f)
    if (strength <= 0.025f) return null

    val dirSign = if (dragDir >= 0f) 1f else -1f
    val tailSide = -dirSign
    val p = ((phase % 1f) + 1f) % 1f
    val twoPi = (2.0 * PI).toFloat()
    val xScale = if (wideSpread) 1.12f else 1.0f

    // 极淡短热尾晕：明确越出推子同心余热晕之外，向拖动反方向拉出 14~26dp 的短锥形余焰
    val glowLengthDp = (13.5f + 12.5f * strength) * xScale
    val glowAlpha = (0.24f + 0.22f * strength).coerceIn(0f, 0.46f)

    // 4 颗沿轨道窄带排布的短细拉丝焰粒，明确生于推子白环外缘（>=6.2dp），避免被推子与同心晕吃掉
    val phaseOff = floatArrayOf(0.00f, 0.26f, 0.52f, 0.77f)
    val baseY = floatArrayOf(-2.25f, 1.35f, -0.85f, 2.55f)
    val lenFactor = floatArrayOf(1.08f, 0.86f, 1.00f, 0.78f)
    val strokeBase = floatArrayOf(1.48f, 1.18f, 1.34f, 1.08f)
    val tiers = intArrayOf(0, 1, 0, 2)
    val maxDist = if (wideSpread) 32.0f else 28.0f
    val maxY = if (wideSpread) 4.0f else 3.8f

    val streaks = List(4) { i ->
        val life = ((p * 1.65f + phaseOff[i]) % 1f)
        val fadeIn = (life / 0.12f).coerceIn(0f, 1f)
        val fadeOut = ((1f - life) / 0.58f).coerceIn(0f, 1f)
        val envelope = (fadeIn * fadeOut).coerceIn(0f, 1f)

        // 从推子外缘（6.2dp）顺反方向短促拉出至 28~32dp 边界内自然收散
        val travel = (6.2f + (6.8f + 10.5f * strength) * life) * xScale
        val streakLen = ((4.8f + 5.2f * strength) * lenFactor[i] * (0.72f + 0.28f * envelope) * xScale)
            .coerceIn(4.2f, 10.8f)

        val headDist = travel.coerceAtMost(maxDist - streakLen)
        val tailDist = (headDist + streakLen).coerceAtMost(maxDist)

        val sway = sin(twoPi * (life + i * 0.23f)) * 0.45f
        val startDy = (baseY[i] + sway).coerceIn(-maxY, maxY)
        // 尾端略向气流上方轻扬 0.42dp，增强微焰拉丝灵动感
        val endDy = (startDy - 0.42f * (0.5f + 0.5f * life)).coerceIn(-maxY, maxY)

        val alpha = (envelope * (0.52f + 0.42f * strength) * (1f - 0.16f * life)).coerceIn(0f, 0.92f)
        val stroke = (strokeBase[i] * (0.92f + 0.16f * strength)).coerceIn(1.05f, 1.68f)

        EmberTailStreak(
            startDxDp = tailSide * headDist,
            startDyDp = startDy,
            endDxDp = tailSide * tailDist,
            endDyDp = endDy,
            strokeDp = stroke,
            alpha = alpha,
            colorTier = tiers[i]
        )
    }

    return EmberFlameTail(
        dirSign = dirSign,
        glowLengthDp = glowLengthDp,
        glowAlpha = glowAlpha,
        streaks = streaks
    )
}

/**
 * 单个滑块的燃薪状态机（轻量、无禁用动画 API，静止零帧循环）。
 * 动画风格为「无动画（PLAIN）」或系统开启「减少动效」时自动熄火归零，交由调用方渲染原滑块。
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
    var tailEnergy by mutableFloatStateOf(0f)
        internal set
    var tailDir by mutableFloatStateOf(0f)
        internal set
    internal var speed = 0f
    internal var tailImpulse = 0f
    internal var tailHoldMs = 0f
    private var lastFrac = Float.NaN

    fun onDragStart() {
        if (!active) {
            active = true
            lastFrac = Float.NaN
            speed = 0f
            // 按住不动不产生假尾巴，等待真实横向位移再拉出短焰尾
            tailImpulse = 0f
            tailHoldMs = 0f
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
            applyMotionDelta(f - lastFrac)
        }
        lastFrac = f
    }

    /** 直接由只读触控观察器喂入归一化水平位移（让离散刻度滑块也能 60fps 丝滑拉出短焰尾）。 */
    fun onPointerDeltaFraction(deltaFrac: Float) {
        if (!active) {
            active = true
            speed = 0f
        }
        applyMotionDelta(deltaFrac)
    }

    private fun applyMotionDelta(delta: Float) {
        if (abs(delta) <= 0.0008f) return
        val sample = if (delta > 0f) 1f else -1f
        // 快速折返换向时先折减旧方向焰尾动能，避免生硬瞬间倒转
        if (tailDir * sample < -0.15f) {
            tailEnergy *= 0.35f
            tailImpulse *= 0.35f
        }
        dragDir = (dragDir * 0.55f + sample * 0.45f).coerceIn(-1f, 1f)
        tailDir = (tailDir * 0.25f + sample * 0.75f).coerceIn(-1f, 1f)
        speed = (speed + abs(delta) * 9f).coerceIn(0f, 1f)
        // 对单步位移做温和限幅：兼顾连续微调与离散刻度跳档的短促甩尾感
        val burst = (abs(delta) * 20f).coerceIn(0.48f, 1.0f)
        tailImpulse = max(tailImpulse, burst)
        // 离散刻度跳档间给 75ms 短保持窗，防止拖动连贯过程中尾巴中途闪灭
        tailHoldMs = 75f
    }

    fun onDragEnd() {
        active = false
        lastFrac = Float.NaN
        speed = 0f
        tailImpulse = 0f
        tailHoldMs = 0f
    }

    fun resetImmediate() {
        active = false
        heat = 0f
        phase = 0f
        dragDir = 0f
        tailEnergy = 0f
        tailDir = 0f
        speed = 0f
        tailImpulse = 0f
        tailHoldMs = 0f
        lastFrac = Float.NaN
    }
}

@Composable
internal fun rememberEmberSliderState(): EmberSliderState {
    val state = remember { EmberSliderState() }
    val motion = LocalMotion.current
    val enabledByMotion = shouldUseEmberSlider(motion)
    LaunchedEffect(state.active, enabledByMotion) {
        if (!enabledByMotion) {
            state.resetImmediate()
            return@LaunchedEffect
        }
        if (!state.active && state.heat <= 0.005f && state.tailEnergy <= 0.005f) {
            state.resetImmediate()
            return@LaunchedEffect
        }
        var lastMs = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val dtMs = (now - lastMs).coerceIn(1L, 48L)
            lastMs = now
            state.speed = (state.speed * exp(-dtMs / 130f)).coerceIn(0f, 1f)
            if (state.active && state.tailHoldMs > 0f) {
                state.tailHoldMs = (state.tailHoldMs - dtMs).coerceAtLeast(0f)
            } else {
                state.tailImpulse = (state.tailImpulse * exp(-dtMs / 115f)).coerceIn(0f, 1f)
                if (state.tailImpulse < 0.01f) state.tailImpulse = 0f
            }
            if (!state.active) {
                state.dragDir = (state.dragDir * exp(-dtMs / 170f)).coerceIn(-1f, 1f)
            }
            state.heat = stepEmberHeat(state.heat, state.active, state.speed, dtMs)
            state.tailEnergy = stepEmberTailEnergy(
                currentEnergy = state.tailEnergy,
                targetEnergy = state.tailImpulse,
                active = state.active,
                dtMs = dtMs
            )
            if (state.tailEnergy <= 0f && !state.active) {
                state.tailDir = 0f
            }
            val periodSec = if (state.active) 1.85f else 1.30f
            val nextPhase = state.phase + (dtMs / 1000f) / periodSec
            state.phase = ((nextPhase % 1f) + 1f) % 1f
            if (!state.active && state.heat <= 0f && state.tailEnergy <= 0f) {
                state.phase = 0f
                state.dragDir = 0f
                state.tailDir = 0f
                break
            }
        }
    }
    return state
}

/**
 * 在 Canvas 中绘制单条带「燃薪拖动 + 短焰尾」视觉的滑块轨道、刻度、推子与极微弱炭烬火星。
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
    wideSparkSpread: Boolean = false,
    tailEnergy: Float = 0f,
    tailDir: Float = dragDir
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

    // 4. 短焰尾的极淡短热尾晕（画在推子本体之下，保持推子亮白圆环纯净通透）
    val thumbCenter = Offset(clampedThumbX, cy)
    if (activeEnabled && h > 0.02f && tailEnergy > 0.03f) {
        drawEmberFlameTailGlow(
            thumbCenter = thumbCenter,
            startX = startX,
            endX = endX,
            trackHeightPx = trackHeightPx,
            thumbRadiusPx = thumbRadiusPx,
            heat = h,
            tailEnergy = tailEnergy,
            phase = phase,
            dragDir = tailDir,
            wideSpread = wideSparkSpread
        )
    }

    // 5. 推子余热晕与本体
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

    // 推子外圈柔晕：静止柔和白/暖白，拖动时泛克制暖橙余热晕（略收紧半径，把空间让给方向性短焰尾）
    if (h > 0.015f) {
        drawCircle(
            color = EmberPalette.glowColor(alpha = 0.28f * h),
            radius = thumbRadiusPx * (1.38f + 0.14f * h),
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

    // 6. 燃薪短细拉丝焰粒 + 上飘炭烬火星微粒（仅拖动/余温时渲染，极微弱克制）
    if (h > 0.02f) {
        if (tailEnergy > 0.03f) {
            drawEmberFlameTailStreaks(
                thumbCenter = thumbCenter,
                startX = startX,
                endX = endX,
                heat = h,
                tailEnergy = tailEnergy,
                phase = phase,
                dragDir = tailDir,
                wideSpread = wideSparkSpread
            )
        }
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

/**
 * 原版电影蓝→冰蓝光学胶囊滑杆绘制（用于动画风格为「无动画（PLAIN）」或系统减少动效时恢复原滑块）。
 */
internal fun DrawScope.drawLegacyPillSliderTrackAndThumb(
    startX: Float,
    endX: Float,
    thumbX: Float,
    cy: Float,
    trackHeightPx: Float,
    thumbRadiusPx: Float,
    idleTrackColor: Color,
    activeEnabled: Boolean,
    tickFractions: List<Float>? = null
) {
    val span = (endX - startX).coerceAtLeast(1f)
    val clampedThumbX = thumbX.coerceIn(startX, endX)
    drawRoundRect(
        color = if (activeEnabled) idleTrackColor else idleTrackColor.copy(alpha = 0.50f),
        topLeft = Offset(startX, cy - trackHeightPx / 2f),
        size = Size(span, trackHeightPx),
        cornerRadius = CornerRadius(trackHeightPx / 2f)
    )
    val activeLen = (clampedThumbX - startX).coerceAtLeast(0f)
    if (activeLen > 0.5f) {
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = if (activeEnabled) {
                    listOf(Color(0xFF2563EB), Color(0xFF60A5FA))
                } else {
                    listOf(WotaColor.textLo.copy(alpha = 0.38f), WotaColor.textLo.copy(alpha = 0.38f))
                },
                startX = startX,
                endX = (startX + activeLen).coerceAtLeast(startX + 1f)
            ),
            topLeft = Offset(startX, cy - trackHeightPx / 2f),
            size = Size(activeLen, trackHeightPx),
            cornerRadius = CornerRadius(trackHeightPx / 2f)
        )
    }
    if (tickFractions != null && tickFractions.size >= 2) {
        val dotR = 1.1.dp.toPx()
        for (tf in tickFractions) {
            val tx = startX + span * tf.coerceIn(0f, 1f)
            drawCircle(
                color = if (activeEnabled) {
                    Color.White.copy(alpha = if (tx <= clampedThumbX + 0.5f) 0.58f else 0.30f)
                } else WotaColor.textLo.copy(alpha = 0.28f),
                radius = dotR,
                center = Offset(tx, cy)
            )
        }
    }
    val thumbCenter = Offset(clampedThumbX, cy)
    drawCircle(
        color = if (activeEnabled) Color(0xFFF8FAFC) else WotaColor.textLo.copy(alpha = 0.65f),
        radius = thumbRadiusPx,
        center = thumbCenter
    )
    drawCircle(
        color = if (activeEnabled) Color(0xFF2563EB) else Color(0xFF475569),
        radius = 2.2.dp.toPx(),
        center = thumbCenter
    )
}

/** 绘制短焰尾的极淡短热尾晕（须在推子本体之前调用，避免盖脏白环）。 */
internal fun DrawScope.drawEmberFlameTailGlow(
    thumbCenter: Offset,
    startX: Float,
    endX: Float,
    trackHeightPx: Float,
    thumbRadiusPx: Float,
    heat: Float,
    tailEnergy: Float,
    phase: Float,
    dragDir: Float,
    wideSpread: Boolean = false
) {
    val tail = computeEmberFlameTail(
        phase = phase,
        heat = heat,
        tailEnergy = tailEnergy,
        dragDir = dragDir,
        wideSpread = wideSpread
    ) ?: return

    val tailSide = -tail.dirSign
    val minX = startX - 3.dp.toPx()
    val maxX = endX + 3.dp.toPx()
    val headX = (thumbCenter.x + tailSide * (thumbRadiusPx * 0.72f)).coerceIn(minX, maxX)
    val endTailX = (headX + tailSide * tail.glowLengthDp.dp.toPx()).coerceIn(minX, maxX)
    if (abs(endTailX - headX) < 1.5f) return

    val tailBrush = Brush.linearGradient(
        colors = listOf(
            Color(EmberPalette.TAIL_HEAD_BRIGHT).copy(alpha = tail.glowAlpha * 0.92f),
            EmberPalette.glowColor(alpha = tail.glowAlpha),
            Color(EmberPalette.TAIL_END_DARK).copy(alpha = tail.glowAlpha * 0.45f),
            Color.Transparent
        ),
        start = Offset(headX, thumbCenter.y),
        end = Offset(endTailX, thumbCenter.y)
    )
    // 外层短促热气薄拖尾（越出同心余热晕之外） + 内层亮暖金细核
    drawLine(
        brush = tailBrush,
        start = Offset(headX, thumbCenter.y),
        end = Offset(endTailX, thumbCenter.y),
        strokeWidth = (trackHeightPx * 2.35f).coerceAtMost(thumbRadiusPx * 1.38f),
        cap = StrokeCap.Round
    )
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(EmberPalette.TAIL_HEAD_BRIGHT).copy(alpha = (tail.glowAlpha * 1.15f).coerceAtMost(0.62f)),
                EmberPalette.glowColor(alpha = tail.glowAlpha * 0.65f),
                Color.Transparent
            ),
            start = Offset(headX, thumbCenter.y),
            end = Offset(headX + (endTailX - headX) * 0.72f, thumbCenter.y)
        ),
        start = Offset(headX, thumbCenter.y),
        end = Offset(headX + (endTailX - headX) * 0.72f, thumbCenter.y),
        strokeWidth = (trackHeightPx * 1.05f).coerceAtLeast(1.4.dp.toPx()),
        cap = StrokeCap.Round
    )
}

/** 绘制拖动方向尾部的 4 颗短细拉丝焰粒（在推子本体之后绘制，严格落在推子后外缘）。 */
internal fun DrawScope.drawEmberFlameTailStreaks(
    thumbCenter: Offset,
    startX: Float,
    endX: Float,
    heat: Float,
    tailEnergy: Float,
    phase: Float,
    dragDir: Float,
    wideSpread: Boolean = false
) {
    val tail = computeEmberFlameTail(
        phase = phase,
        heat = heat,
        tailEnergy = tailEnergy,
        dragDir = dragDir,
        wideSpread = wideSpread
    ) ?: return

    val density = this.density
    val minX = startX - 4.dp.toPx()
    val maxX = endX + 4.dp.toPx()
    for (s in tail.streaks) {
        if (s.alpha <= 0.02f) continue
        val sx = (thumbCenter.x + s.startDxDp * density).coerceIn(minX, maxX)
        val sy = thumbCenter.y + s.startDyDp * density
        val ex = (thumbCenter.x + s.endDxDp * density).coerceIn(minX, maxX)
        val ey = thumbCenter.y + s.endDyDp * density
        if (abs(ex - sx) < 0.8f) continue

        val startPt = Offset(sx, sy)
        val endPt = Offset(ex, ey)
        val strokePx = (s.strokeDp * density).coerceAtLeast(1.2f)
        val headColor = if (s.colorTier == 0) Color(EmberPalette.TAIL_HEAD_BRIGHT) else EmberPalette.sparkColor(s.colorTier)

        // 极淡暖橙柔晕（凸显短细拉丝的炽热轮廓）
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    EmberPalette.glowColor(alpha = s.alpha * 0.36f),
                    Color(EmberPalette.TAIL_END_DARK).copy(alpha = s.alpha * 0.14f),
                    Color.Transparent
                ),
                start = startPt,
                end = endPt
            ),
            start = startPt,
            end = endPt,
            strokeWidth = strokePx * 2.2f,
            cap = StrokeCap.Round
        )
        // 清晰短细焰丝本体：前端亮金白芯 → 中段暖橙 → 尾端焦暗红渐隐
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    headColor.copy(alpha = s.alpha),
                    EmberPalette.glowColor(alpha = s.alpha * 0.68f),
                    Color(EmberPalette.TAIL_END_DARK).copy(alpha = s.alpha * 0.22f),
                    Color.Transparent
                ),
                start = startPt,
                end = endPt
            ),
            start = startPt,
            end = endPt,
            strokeWidth = strokePx,
            cap = StrokeCap.Round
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
 * [MutableInteractionSource]（按下起燃、拖动追踪、松手快速熄灭，禁用态自动熄火）。
 */
@Composable
internal fun rememberEmberSliderInteraction(
    enabled: Boolean = true
): Pair<EmberSliderState, MutableInteractionSource> {
    val state = rememberEmberSliderState()
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction, enabled) {
        var dragging = false
        var pressing = false
        interaction.interactions.collect { ev ->
            when (ev) {
                is PressInteraction.Press -> {
                    pressing = true
                    if (enabled) state.onDragStart()
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    pressing = false
                    if (!dragging) state.onDragEnd()
                }
                is DragInteraction.Start -> {
                    dragging = true
                    if (enabled) state.onDragStart()
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    dragging = false
                    if (!pressing) state.onDragEnd()
                }
            }
        }
    }
    LaunchedEffect(enabled) {
        if (!enabled) state.onDragEnd()
    }
    return state to interaction
}

/**
 * 非拦截式只读触控观察器（[PointerEventPass.Initial]，绝不 consume 事件）：
 * - 按下即起燃（按住不动维持暖晕与上飘火星、不出假尾巴）；
 * - 横向拖动时以原生触控帧率实时喂入归一化位移，解决离散刻度滑块跳档间隙短焰尾断档问题；
 * - 全部触点抬起后立即触发收尾熄灭。
 */
internal fun Modifier.observeEmberDragPointer(
    enabled: Boolean,
    state: EmberSliderState
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(state) {
        awaitPointerEventScope {
            var lastX = Float.NaN
            var tracking = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.firstOrNull { it.pressed }
                if (pressed != null) {
                    val x = pressed.position.x
                    if (!tracking) {
                        tracking = true
                        lastX = x
                        state.onDragStart()
                    } else if (lastX.isFinite()) {
                        val dx = x - lastX
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        if (abs(dx) >= 0.8f) {
                            state.onPointerDeltaFraction(dx / w)
                            lastX = x
                        }
                    }
                } else if (tracking) {
                    tracking = false
                    lastX = Float.NaN
                    state.onDragEnd()
                }
            }
        }
    }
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
    val emberEnabled = isEmberSliderEnabled()
    val span = valueRange.endInclusive - valueRange.start
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)

    // 动画风格为「无动画（PLAIN）」或系统减少动效时，恢复原版 Material3 滑块，不建燃薪态也不画粒子
    if (!emberEnabled) {
        Slider(
            value = clamped,
            onValueChange = { raw ->
                onValueChange(raw.coerceIn(valueRange.start, valueRange.endInclusive))
            },
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            modifier = modifier.fillMaxWidth()
        )
        return
    }

    val (state, interaction) = rememberEmberSliderInteraction(enabled = enabled)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)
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
            .height(boxHeightDp)
            .observeEmberDragPointer(enabled = enabled, state = state),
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
                tickFractions = tickFractions,
                tailEnergy = if (enabled) state.tailEnergy else 0f,
                tailDir = state.tailDir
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
