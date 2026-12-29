package com.wotagei.cam.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.anim.MotionMode

/**
 * 录制页 HUD 公共组件（2026-12-21 全界面改造 P1-A，只新增不改旧组件）。
 *
 * 动效纪律（MotionHygieneTest 红线）：
 * - 按压形变一律 `LocalMotion.current.press` / `pressScale`（`animateFloatAsState` 只动 scale）；
 * - 无限旋转/呼吸用 `rememberInfiniteTransition` + `keyframes`，起录扩散用 `Animatable` + `keyframes`；
 * - 本文件不出现 tween 直调、颜色动画或布局尺寸动画；时长/节奏取自 [StarRingMotion] 与 [WotaStarRing.spec]。
 * - PLAIN 档或系统减少动效（MotionSpec.durationMs == 0）时星环静态，只保留即时态切换。
 *
 * 命中区：顶栏钮 32 可视 + 48 命中盒；轨道圆钮 40 圆 + 最小 48 宽命中盒（含 9sp 标签）；
 * 录制星环 50（[WotaHit.recordTouch]）命中盒。可视件/命中盒均可配置，具体见各组件 KDoc。
 */

/**
 * 相机精密仪表字号阻尼系数：抵消系统大字号（如 1.35×）把相机 HUD 圆钮标签、顶栏与底栏撑爆的问题，
 * 保留应用内「文本高度」的微调范围，使相机仪表文字始终与图标、圆钮保持专业工业比例。
 */
@Composable
fun hudFontDampening(): Float {
    val sys = LocalDensity.current.fontScale
    return if (sys > 1.04f) 1.04f / sys else 1f
}

/**
 * 由 MaterialTheme.typography 推出 HUD 小字样式：保留当前屏「文本高度」缩放（TextScaleLayer 会把
 * labelSmall 的基准 11sp 按比例缩放），同时经 [hudFontDampening] 阻尼系统大字体膨胀；字体锁等宽。
 */
@Composable
private fun hudTextStyle(
    sizeSp: Float,
    lineHeightSp: Float,
    fontWeight: FontWeight? = null,
): TextStyle {
    val base = MaterialTheme.typography.labelSmall
    val baseSp = base.fontSize.value
    val scale = (if (baseSp > 0f) baseSp / 11f else 1f).coerceIn(0.85f, 1.12f) * hudFontDampening()
    return base.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = (sizeSp * scale).sp,
        lineHeight = (lineHeightSp * scale).sp,
        fontWeight = fontWeight ?: base.fontWeight,
    )
}

/**
 * 顶栏方形图标钮（画布 05 §1.1）：32×32 可视件，圆角走 [HudTopButtonSpec.Default.corner]（level5 = 12vp；
 * 画布 r10 不在官方 8 档内，原值登记在 [HudTopButtonSpec.Default.canvasCorner]）；图标 14dp，常态 tint #A6A6A6；
 * 底白 8% + 白 18% 1vp 边；选中 brand 18% + brand 55% 边。
 *
 * **命中区**：外层 Box 为 [hitSize]（默认 48vp = [WotaHit.min]），32dp 可视件居中；与画布 4 钮
 * 视觉间距 16 正好由 48 命中盒无缝排列得到（48 − 32 = 16）。调用方若自己做绝对坐标定位，
 * 注意 [modifier] 作用在 48dp 命中盒上（可视件在盒内居中）。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun WotaTopIconButton(
    image: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    size: Dp = HudTopButtonSpec.Default.size,
    iconSize: Dp = HudTopButtonSpec.Default.icon,
    hitSize: Dp = WotaHit.min,
    corner: Dp = HudTopButtonSpec.Default.corner,
    enabled: Boolean = true,
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press,
        label = "topIconButtonPress",
    )
    val shape = RoundedCornerShape(corner)
    var hudBounds by remember { mutableStateOf<Rect?>(null) }
    val bright = rememberLocalHudBright(hudBounds)
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    }
    Box(
        modifier = modifier
            .size(hitSize)
            .trackHudBounds({ hudBounds }) { hudBounds = it }
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .alpha(if (enabled) 1f else 0.38f)
                .clip(shape)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = shape,
                    tint = if (selected) Color(0xFF2563EB) else HudAdaptive.darkGlassFillColor(bright, Color(0xFF14171D)),
                    tintAlpha = if (selected) (if (bright) 0.78f else 0.28f)
                    else HudAdaptive.darkGlassFillAlpha(bright, 0.68f),
                    borderColor = if (selected) Color(0xFF60A5FA) else HudAdaptive.borderColor(bright),
                    borderAlpha = if (selected) (if (bright) 0.95f else 0.85f)
                    else HudAdaptive.borderAlpha(bright, 0.18f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = image,
                contentDescription = description,
                tint = if (selected) Color(0xFFDBEAFE) else Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * 左右工具列圆钮（画布 05 §1.2）：40×40 圆形实底 #0A0A0A + 白 18% 1vp 边，18dp 图标（白 92%），
 * 圆下 3dp 起 9sp 标签（#A6A6A6，等宽、随文本高度缩放）。
 * 选中态（画布未画，按 §5 P1-A 默认）：brand 18% 底 + brand 55% 边，图标 accent。
 *
 * **命中区**：外层 Column 宽度至少 [hitSize]（默认 48vp = [WotaHit.min]）、高度 = 圆 + 间隙 + 标签行
 * （≥ 48vp），整个列（含标签）可点；节距由父级按 [HudRailSpec.pitch] 排（40 圆 + 3 + 12 行高 + 8 = 63）。
 * 紧凑档传 `spec = HudRailSpec.Compact`（36 圆 / 8sp / 50 节距）。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun WotaRoundToolButton(
    image: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    spec: HudRailSpec = HudRailSpec.Standard,
    size: Dp = spec.button,
    iconSize: Dp = spec.icon,
    labelStyle: TextStyle? = null,
    hitSize: Dp = WotaHit.min,
    enabled: Boolean = true,
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press,
        label = "roundToolButtonPress",
    )
    val defaultLabelStyle = hudTextStyle(
        sizeSp = spec.label.value,
        lineHeightSp = spec.labelLineHeight.value,
        fontWeight = FontWeight.Normal,
    )
    val resolvedLabelStyle = labelStyle ?: defaultLabelStyle
    var hudBounds by remember { mutableStateOf<Rect?>(null) }
    val bright = rememberLocalHudBright(hudBounds)
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    }
    Column(
        modifier = modifier
            .widthIn(min = hitSize)
            .trackHudBounds({ hudBounds }) { hudBounds = it }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(clickModifier)
            .alpha(if (enabled) 1f else 0.38f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = CircleShape,
                    tint = if (selected) Color(0xFF2563EB) else HudAdaptive.darkGlassFillColor(bright, Color(0xFF12151B)),
                    tintAlpha = if (selected) (if (bright) 0.78f else 0.26f)
                    else HudAdaptive.darkGlassFillAlpha(bright, 0.74f),
                    borderColor = if (selected) Color(0xFF60A5FA) else HudAdaptive.borderColor(bright),
                    borderAlpha = if (selected) (if (bright) 0.95f else 0.85f)
                    else HudAdaptive.borderAlpha(bright, 0.16f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = image,
                contentDescription = null,
                tint = if (selected) Color(0xFFDBEAFE) else Color.White.copy(alpha = 0.90f),
                modifier = Modifier.size(iconSize),
            )
        }
        Spacer(Modifier.height(spec.dotGap))
        Text(
            text = label,
            style = resolvedLabelStyle.copy(
                letterSpacing = 0.3.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                shadow = HudAdaptive.bareTextShadow(bright),
            ),
            color = if (selected) {
                if (bright) Color(0xFF1D4ED8) else Color(0xFF93C5FD)
            } else {
                HudAdaptive.bareText(bright, Color(0xFFB4BAC6))
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 右下读数裸文字（画布 05 §1.4）：**无底板、不上玻璃**（§0.3 / §7 #13）。
 * 标签 9sp #A6A6A6 在上，值 15sp 白等宽在下（可被 [valueColor] 覆盖，例如手动档变 accent / 告警色）；
 * [secondary] 渲染在标签行尾的次标签（9sp textLo，可放单位/后缀/AUTO 等）。
 * 字号/行高来自 [spec] 并经 [hudTextStyle] 随录制屏「文本高度」缩放。
 *
 * 传入 [onClick]/[onLongClick] 时整列可点（裸文字不加底；按压只做 scale 形变）。命中区默认就是文字本身，
 * 6 项排版（3 列 × 2 行）由 P1-B 的读数区负责。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun HudReadoutText(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    secondary: String? = null,
    spec: HudReadoutSpec = HudReadoutSpec(),
    labelStyle: TextStyle? = null,
    valueStyle: TextStyle? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press,
        label = "readoutPress",
    )
    val defaultLabelStyle = hudTextStyle(
        sizeSp = spec.label.value,
        lineHeightSp = spec.labelLineHeight.value,
        fontWeight = FontWeight.Medium,
    ).copy(letterSpacing = 0.4.sp)
    val defaultValueStyle = hudTextStyle(
        sizeSp = spec.value.value,
        lineHeightSp = spec.valueLineHeight.value,
        fontWeight = FontWeight.SemiBold,
    )
    val resolvedLabelStyle = labelStyle ?: defaultLabelStyle
    val resolvedValueStyle = valueStyle ?: defaultValueStyle
    var hudBounds by remember { mutableStateOf<Rect?>(null) }
    val bright = rememberLocalHudBright(hudBounds)
    val clickModifier = when {
        onClick == null -> Modifier
        onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
        else -> Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    }
    val textShadow = HudAdaptive.bareTextShadow(bright)
    Column(
        modifier = modifier
            .trackHudBounds({ hudBounds }) { hudBounds = it }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(clickModifier)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = resolvedLabelStyle.copy(shadow = textShadow),
                color = HudAdaptive.bareText(bright, spec.labelColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!secondary.isNullOrEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = secondary,
                    style = resolvedLabelStyle.copy(shadow = textShadow),
                    color = HudAdaptive.bareSubText(bright, WotaColor.textLo),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(spec.labelToValueGap))
        // 显式 textHi/textMid 也随亮背景转深；accnet/warn 等语义色保留原意
        val effValueColor = when (valueColor) {
            null -> HudAdaptive.bareText(bright, spec.valueColor)
            WotaColor.textHi, WotaColor.textMid, HudP1Colors.textMid ->
                HudAdaptive.bareText(bright, valueColor)
            else -> valueColor
        }
        Text(
            text = value,
            style = resolvedValueStyle.copy(shadow = textShadow),
            color = effValueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 录制键 · 行星星环（画布 05 Dock 中心 + 画布 22 动画帧）。
 *
 * 绘制（全部 Canvas 手绘，无位图资源）：
 * - 光晕：90 圆，brand 14%；
 * - 外轨道：112×30 椭圆，alert 50%，2vp（05 静态尺寸；22 的 96×26 差异登记）；
 * - 内轨道：88×20 椭圆，alert 22%，1vp（22 的第二层，最多 [RingSpec.maxLayers]=2 层）；
 * - 蓝环：88 直径、3vp、brand 90%、24° 缺口（[RingSpec.gapDegrees]）；[segmentRemaining] < 1 时
 *   以淡轨 + 进度弧显示剩余段；[busy] 时行星降到 55% 作为“忙”态，停转停呼吸；
 * - 行星：[WotaStarRing.spec.planetDiameter]（56，可配置）+ 14dp 高光圆（白 25%，左上偏移按 22 画布比例）；
 * - 卫星：6.8dp 橙点，贴在外轨道上随轨道倾角/旋转一起走。
 *
 * 动效：
 * - 旋转：FLUENT / LIQUID 档连续插值，待机 12s/圈、录制 4s/圈（顺时针）；PLAIN 或 reduced
 *   （`motion.durationMs == 0`）静态；busy 时停转；
 * - 呼吸：行星 ±2%、4s 周期（ease-in-out，走统一 WotaEasing），PLAIN/reduced 静态（画布 22 的
 *   “减少动效仅保留呼吸”与 §5 的「PLAIN/reduced 静态」冲突，按 §5 登记）；
 * - 起录扩散：false → true 触发一次 420ms 环外扩散（Animatable + keyframes，不循环；PLAIN/reduced 不播）。
 * - 停录 160ms 环速归零（[StarRingMotion.stopSettleMs]）在 P1-A 仅登记，旋转在录制态切换时直接换周期。
 *
 * **命中区**：[hitSize] 默认 50dp（[WotaHit.recordTouch] ≥ 48）；可视 Canvas 为 120dp 见方
 * （用 requiredSize 居中溢出，不占布局），因此可在 88dp 的 Dock 中心槽内完整显示 88 环/112 轨道。
 * 调用方若需要点击覆盖整圈可视环，可传 `hitSize = WotaStarRing.spec.ringDiameter`。
 *
 * 颜色默认取 05 画布：蓝环 brand 90%、外轨道 alert 50%、行星 rec、高光白 25%。
 * 注意交付 brief 的形参示例写 `ringColor = WotaColor.alert`，与“蓝环 brand 90%”的绘制要求冲突，
 * 这里 [ringColor] 指蓝环（默认 [StarRingMotion.ringColor] = brand 90%），橙轨道单独走 [orbitColor]。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun WotaStarRingButton(
    recording: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    segmentRemaining: Float = 1f,
    enabled: Boolean = true,
    ringColor: Color = StarRingMotion.ringColor,
    planetColor: Color = StarRingMotion.planetColor,
    orbitColor: Color = StarRingMotion.orbitColor,
    satelliteColor: Color = StarRingMotion.satelliteColor,
    haloColor: Color = StarRingMotion.haloColor,
    highlightColor: Color = StarRingMotion.planetHighlightColor,
    onLongClick: (() -> Unit)? = null,
    hitSize: Dp = WotaHit.recordTouch,
    canvasSize: Dp = StarRingMotion.canvasSize,
    description: String? = null,
) {
    val motion = LocalMotion.current
    val animated = motion.mode != MotionMode.PLAIN && motion.durationMs != 0
    val ring = WotaStarRing.spec
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press,
        label = "starRingPress",
    )
    val progress = if (segmentRemaining.isFinite()) segmentRemaining.coerceIn(0f, 1f) else 1f

    // 连续旋转：PLAIN / 减少动效不转，busy 停转；录制 4s/圈、待机 12s/圈（同向顺时针）。
    val spinning = animated && !busy
    val spinState: State<Float>? = if (spinning) {
        val periodMs = if (recording) {
            StarRingMotion.recordingPeriodMs
        } else {
            StarRingMotion.idlePeriodMs
        }
        val transition = rememberInfiniteTransition(label = "starRingSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = periodMs
                    0f at 0
                    360f at periodMs using LinearEasing
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "starRingAngle",
        )
    } else {
        null
    }

    // 行星呼吸：±2%，4s 周期（正反各 2s，ease-in-out）；PLAIN / reduced / busy 时停下。
    val breathing = animated && !busy
    val breathState: State<Float>? = if (breathing) {
        val transition = rememberInfiniteTransition(label = "starRingBreath")
        transition.animateFloat(
            initialValue = 1f - StarRingMotion.breathScale,
            targetValue = 1f + StarRingMotion.breathScale,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = StarRingMotion.breathPeriodMs
                    1f at 0 using WotaEasing
                    (1f + StarRingMotion.breathScale) at StarRingMotion.breathPeriodMs / 2 using WotaEasing
                    1f at StarRingMotion.breathPeriodMs
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "starRingBreath",
        )
    } else {
        null
    }

    // 起录扩散：只播一次（420ms，不循环）；PLAIN / reduced 不播。
    val burst = remember { Animatable(0f) }
    var wasRecording by remember { mutableStateOf(recording) }
    LaunchedEffect(recording, busy, enabled, animated) {
        val starting = recording && !wasRecording
        wasRecording = recording
        if (starting && !busy && enabled && animated) {
            burst.snapTo(0f)
            burst.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = ring.burstDurationMs
                    0f at 0
                    1f at ring.burstDurationMs
                },
            )
        } else {
            burst.snapTo(0f)
        }
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    }
    val semanticsModifier = if (description != null) {
        val desc = description
        Modifier.semantics { this.contentDescription = desc }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(hitSize)
            .then(clickModifier)
            .then(semanticsModifier)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .requiredSize(canvasSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
        ) {
            // 绘制期读动画状态：只重画这一层，不触发重组。
            val spin = spinState?.value ?: 0f
            val breath = breathState?.value ?: 1f
            val burstT = burst.value
            val center = Offset(size.width / 2f, size.height / 2f)
            val ringR = ring.ringDiameter.toPx() / 2f
            val haloR = ring.haloDiameter.toPx() / 2f
            val orbitHalfW = ring.orbitWidth.toPx() / 2f
            val orbitHalfH = ring.orbitHeight.toPx() / 2f
            val innerHalfW = StarRingMotion.innerOrbitWidth.toPx() / 2f
            val innerHalfH = StarRingMotion.innerOrbitHeight.toPx() / 2f
            val planetR = ring.planetDiameter.toPx() / 2f * breath
            val satR = StarRingMotion.satelliteDiameter.dp.toPx() / 2f
            val highlightR = StarRingMotion.highlightDiameter.toPx() / 2f * breath
            val gap = ring.gapDegrees
            val startAngle = -90f + gap / 2f
            val fullSweep = (360f - gap).coerceAtLeast(0f)

            // 1) 起录扩散：环外一次（420ms），不循环；t → 1 时不画。
            if (burstT > 0f && burstT < 1f) {
                val eased = 1f - (1f - burstT) * (1f - burstT)
                drawCircle(
                    color = ringColor.copy(alpha = ringColor.alpha * (1f - burstT) * 0.6f),
                    radius = ringR + (canvasSize.toPx() / 2f - ringR) * eased,
                    center = center,
                    style = Stroke(width = StarRingMotion.orbitStroke.toPx(), cap = StrokeCap.Round),
                )
            }

            // 2) 光晕（05 dock-halo 90 圆 brand 14%）。
            drawCircle(color = haloColor, radius = haloR, center = center)

            // 3) 双层轨道 + 卫星：绕中心倾角 24° + 连续旋转（静态档只剩 24° 倾角）。
            rotate(degrees = StarRingMotion.tiltDeg + spin, pivot = center) {
                drawOval(
                    color = orbitColor,
                    topLeft = Offset(center.x - orbitHalfW, center.y - orbitHalfH),
                    size = Size(orbitHalfW * 2f, orbitHalfH * 2f),
                    style = Stroke(width = StarRingMotion.orbitStroke.toPx()),
                )
                if (ring.maxLayers >= 2) {
                    drawOval(
                        color = StarRingMotion.innerOrbitColor,
                        topLeft = Offset(center.x - innerHalfW, center.y - innerHalfH),
                        size = Size(innerHalfW * 2f, innerHalfH * 2f),
                        style = Stroke(width = StarRingMotion.innerOrbitStroke.toPx()),
                    )
                }
                // 卫星贴在外轨道右端顶点（椭圆参数方程 (a·cos0, b·sin0)），随轨道一起旋转。
                drawCircle(
                    color = satelliteColor,
                    radius = satR,
                    center = Offset(center.x + orbitHalfW, center.y),
                )
            }

            // 4) 蓝环：88 直径 / 3vp / brand 90% / 24° 缺口；segmentRemaining < 1 显示进度。
            val ringTopLeft = Offset(center.x - ringR, center.y - ringR)
            val ringSize = Size(ringR * 2f, ringR * 2f)
            val ringStroke = ring.ringStroke.toPx()
            if (progress < 0.999f) {
                drawArc(
                    color = ringColor.copy(alpha = ringColor.alpha * StarRingMotion.ringTrackAlpha),
                    startAngle = startAngle,
                    sweepAngle = fullSweep,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = ringSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round),
                )
            }
            if (progress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = startAngle,
                    sweepAngle = fullSweep * progress,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = ringSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round),
                )
            }

            // 5) 行星 + 左上高光（高光偏移按 22 画布 (-8,-9) @ 行星半径 26 的比例随直径/呼吸缩放）。
            val planetAlpha = if (busy) 0.55f else 1f
            drawCircle(
                color = planetColor.copy(alpha = planetColor.alpha * planetAlpha),
                radius = planetR,
                center = center,
            )
            drawCircle(
                color = highlightColor,
                radius = highlightR,
                center = Offset(
                    center.x - planetR * (8f / 26f),
                    center.y - planetR * (9f / 26f),
                ),
            )
        }
    }
}

/**
 * 工具胶囊（画布 87《工具胶囊 · 三种主题》，P1-A 只做视觉/参数、**不接 GL / 原生模糊**）。
 *
 * 96×40、圆角 20（画布原值，非官方 8 档，登记）；常态白 7% 填充 + 白 12% 1vp 描边；
 * 选中 brand 18% + brand 55% 1vp 描边；文字 11sp 白、居中。三主题 [WotaToolCapsuleTheme] 只改效果栈：
 * - [WotaToolCapsuleTheme.None]：纯填充 + 描边（无高光；省电档，不启用模糊/玻璃）；
 * - [WotaToolCapsuleTheme.Base] / [WotaToolCapsuleTheme.Quality]：Compose 侧玻璃近似
 *   （`wotaGlass(WotaGlass.thin, …)` 统一 1vp 顶高光与描边；真实 BACKGROUND_BLUR(4) / GLASS(8)
 *   效果栈参数记录在 [WotaToolCapsuleSpec]，留待设置页 / GL 侧接线）。
 *
 * 本块不接到录制页 05 的 40 圆钮（两套控件）；供设置页「工具胶囊主题」项与后续工具胶囊使用。
 * 可选 [onLongClick] 与点按共用同一 interactionSource，按压形变走 LocalMotion.press。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun WotaToolCapsule(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    theme: WotaToolCapsuleTheme = WotaToolCapsuleSpec.defaultTheme,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    width: Dp = WotaToolCapsuleSpec.width,
    height: Dp = WotaToolCapsuleSpec.height,
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press,
        label = "toolCapsulePress",
    )
    val shape = RoundedCornerShape(WotaToolCapsuleSpec.corner)
    val tint = if (selected) WotaColor.brand else Color.White
    val tintAlpha = if (selected) {
        WotaToolCapsuleSpec.SELECTED_FILL_ALPHA
    } else {
        WotaToolCapsuleSpec.REST_FILL_ALPHA
    }
    val borderColor = if (selected) WotaColor.brand else Color.White
    val borderAlpha = if (selected) {
        WotaToolCapsuleSpec.SELECTED_BORDER_ALPHA
    } else {
        WotaToolCapsuleSpec.REST_BORDER_ALPHA
    }
    val glassModifier = Modifier.wotaGlass(
        tier = WotaGlass.thin,
        shape = shape,
        tint = tint,
        tintAlpha = tintAlpha,
        borderColor = borderColor,
        borderAlpha = borderAlpha,
    )
    val surfaceModifier = when (theme) {
        WotaToolCapsuleTheme.None -> Modifier
            .clip(shape)
            .background(tint.copy(alpha = tintAlpha), shape)
            .border(WotaStroke.hairline, borderColor.copy(alpha = borderAlpha), shape)
        WotaToolCapsuleTheme.Base,
        WotaToolCapsuleTheme.Quality -> glassModifier
    }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    }
    val textStyle = hudTextStyle(
        sizeSp = WotaToolCapsuleSpec.textSize.value,
        lineHeightSp = WotaToolCapsuleSpec.textLineHeight.value,
        fontWeight = FontWeight.Medium,
    )
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(clickModifier)
            .alpha(if (enabled) 1f else 0.38f)
            .then(surfaceModifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = textStyle,
            color = WotaColor.textHi,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 完全体液态玻璃主角录制键（Liquid Glass Shutter）：
 * - 逐控件独立适配浅/深背景（[bright]）：
 *   - 暗背景（浅色模式）：高通透清亮液态玻璃外舱 + 45° 双向折射白亮玻璃环；
 *   - 浅色背景（深色模式）：**半透明深墨烟熏液态玻璃外舱**（保持真实透光，不再发黑不透）+
 *     45° 深墨/微银双折射玻璃环与内缘高光；
 * - 内红芯（待机圆珠 ↔ 录制中圆角停止块）：半透明宝石红液态玻璃体 + 上半区弧形液态镜面高光膜 +
 *   45° 折射白亮细边，录制中附柔和呼吸光环。
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun WotaRecordIconButton(
    recording: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    hitSize: Dp = WotaHit.recordTouch,
    outerSize: Dp = 70.dp,
    description: String? = null,
    bright: Boolean = false,
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press,
        label = "recordIconPress",
    )
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    }
    val semanticsModifier = if (description != null) {
        val desc = description
        Modifier.semantics { this.contentDescription = desc }
    } else {
        Modifier
    }
    val innerAlpha = if (busy) 0.42f else 1f
    Box(
        modifier = modifier
            .size(maxOf(hitSize, outerSize))
            .then(clickModifier)
            .then(semanticsModifier)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(outerSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
        ) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val ringW = 2.4.dp.toPx()
            val hairW = 0.8.dp.toPx()

            // 1) 液态玻璃通透外舱底（浅色背景深色模式下保持 24%~32% 高清透深墨玻璃，真正透出背后亮画面）
            val shellBrush = if (bright) {
                Brush.linearGradient(
                    0.0f to Color(0xFF1A1A22).copy(alpha = 0.24f),
                    0.5f to Color(0xFF0A0A0E).copy(alpha = 0.32f),
                    1.0f to Color(0xFF16161E).copy(alpha = 0.26f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            } else {
                Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = 0.18f),
                    0.5f to Color(0xFF16161C).copy(alpha = 0.26f),
                    1.0f to Color.White.copy(alpha = 0.12f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            }
            drawCircle(brush = shellBrush, radius = r - ringW * 0.5f, center = center)

            // 2) 外环：锐利 45° 双向液态折射玻璃圈（录制态转晶莹宝石红光环）
            val ringBrush = when {
                recording -> Brush.linearGradient(
                    0.0f to Color(0xFFFF7A85).copy(alpha = 0.96f),
                    0.45f to Color(0xFFE11D2E).copy(alpha = 0.72f),
                    1.0f to Color(0xFFFF6470).copy(alpha = 0.90f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                bright -> Brush.linearGradient(
                    0.0f to Color(0xFF202028).copy(alpha = 0.76f),
                    0.42f to Color(0xFF08080C).copy(alpha = 0.42f),
                    1.0f to Color(0xFF1A1A22).copy(alpha = 0.68f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                else -> Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = 0.96f),
                    0.42f to Color.White.copy(alpha = 0.34f),
                    1.0f to Color.White.copy(alpha = 0.80f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
            }
            drawCircle(
                brush = ringBrush,
                radius = r - ringW * 0.5f,
                center = center,
                style = Stroke(width = ringW),
            )
            // 外环内侧 0.9dp 液态折射亮边（强化玻璃壁光学折射锐度）
            drawCircle(
                brush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = if (bright) 0.58f else 0.50f),
                    0.42f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = if (bright) 0.30f else 0.24f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                radius = r - ringW - hairW * 0.5f,
                center = center,
                style = Stroke(width = 0.9.dp.toPx()),
            )

            // 3) 完全体宝石红液态玻璃核心（深邃通透 Ruby Glass + 无硬边柔和偏心径向羽化高光 + 锐利 45° 双折射边）
            val coreRimW = 1.05.dp.toPx()
            val rubyBrush = Brush.radialGradient(
                0.0f to Color(0xFFFF4D5A).copy(alpha = 0.84f * innerAlpha),
                0.48f to Color(0xFFE11D2E).copy(alpha = 0.74f * innerAlpha),
                1.0f to Color(0xFF9F1239).copy(alpha = 0.84f * innerAlpha),
                center = Offset(center.x - r * 0.20f, center.y - r * 0.24f),
                radius = r * 1.15f,
            )
            val coreRimBrush = Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.80f * innerAlpha),
                0.38f to Color.White.copy(alpha = 0.10f * innerAlpha),
                0.72f to Color.White.copy(alpha = 0.14f * innerAlpha),
                1.0f to Color.White.copy(alpha = 0.44f * innerAlpha),
                start = Offset(center.x - r * 0.65f, center.y - r * 0.65f),
                end = Offset(center.x + r * 0.65f, center.y + r * 0.65f),
            )
            if (recording) {
                val side = size.minDimension * 0.42f
                val corner = side * 0.30f
                val tl = Offset(center.x - side / 2f, center.y - side / 2f)
                drawRoundRect(
                    brush = rubyBrush,
                    topLeft = tl,
                    size = Size(side, side),
                    cornerRadius = CornerRadius(corner, corner),
                )
                // 柔和羽化偏心径向镜面高光（零硬轮廓线）
                drawRoundRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.44f * innerAlpha),
                        0.55f to Color.White.copy(alpha = 0.08f * innerAlpha),
                        1.0f to Color.Transparent,
                        center = Offset(tl.x + side * 0.34f, tl.y + side * 0.24f),
                        radius = side * 0.68f,
                    ),
                    topLeft = tl,
                    size = Size(side, side),
                    cornerRadius = CornerRadius(corner, corner),
                )
                drawRoundRect(
                    brush = coreRimBrush,
                    topLeft = tl,
                    size = Size(side, side),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = coreRimW),
                )
            } else {
                val dotR = r - ringW - 4.2.dp.toPx()
                drawCircle(brush = rubyBrush, radius = dotR, center = center)
                // 柔和羽化偏心径向镜面折射高光（消除硬月牙片，呈现自然晶莹液态玻璃珠光泽）
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.48f * innerAlpha),
                        0.45f to Color.White.copy(alpha = 0.12f * innerAlpha),
                        0.82f to Color.Transparent,
                        center = Offset(center.x - dotR * 0.26f, center.y - dotR * 0.34f),
                        radius = dotR * 0.82f,
                    ),
                    radius = dotR,
                    center = center,
                )
                drawCircle(
                    brush = coreRimBrush,
                    radius = dotR - coreRimW * 0.5f,
                    center = center,
                    style = Stroke(width = coreRimW),
                )
            }
        }
    }
}
