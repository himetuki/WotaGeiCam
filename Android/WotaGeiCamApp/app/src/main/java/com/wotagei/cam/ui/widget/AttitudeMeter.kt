package com.wotagei.cam.ui.widget

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.wotagei.cam.R
import com.wotagei.cam.camera.LevelSensor
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.design.HudAdaptive
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.rememberLocalHudBright
import com.wotagei.cam.ui.design.trackHudBounds
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.theme.MonoStyle
import com.wotagei.cam.ui.theme.WotaAccent
import com.wotagei.cam.ui.theme.WotaDivider
import com.wotagei.cam.ui.theme.WotaText
import com.wotagei.cam.ui.shouldEmitLevelSample
import com.wotagei.cam.ui.theme.WotaTextDim
import com.wotagei.cam.ui.theme.WotaWarn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/** 横滚/俯仰画到地平仪上时的满量程（超出即钳边，不让天地线转出圆外） */
private const val ROLL_FULL_SCALE_DEG = 30f
private const val PITCH_FULL_SCALE_DEG = 45f

private const val HORIZON_SIZE = 46

/**
 * 圆形人工地平仪（用户 2026-09-28 鸿蒙化第 3 条）：天地线随横滚旋转、随俯仰平移，
 * 中心那枚机标固定不动 —— 读的是"机体相对水平面偏了多少"，不是数字本身。
 *
 * 只画不判：容差带、到水平震动等判定仍在 `LevelSensor` 与上层开关里。
 *
 * **直接画、不叠动画**（2026-10-04「仪表更新延迟过高」修复）：数据源已是 50Hz+低通的平滑流，
 * 原来在之上再套 animateFloatAsState（FLUENT 档 415ms tween / LIQUID 档低刚度弹簧）——
 * 每次数值更新都重启一枚长缓动，仪表永远在"追"，叠加传感器低通后视觉滞后超过半秒。
 * 实时仪表的数据链自带平滑，交互动画档只该管界面过渡，不该管数据跟随。
 */
@Composable
fun ArtificialHorizon(roll: Float, pitch: Float, modifier: Modifier = Modifier) {
    // 保留原变量名：调用点无感，去掉的只是动画层
    val smoothRoll = roll.coerceIn(-ROLL_FULL_SCALE_DEG, ROLL_FULL_SCALE_DEG)
    val smoothPitch = pitch.coerceIn(-PITCH_FULL_SCALE_DEG, PITCH_FULL_SCALE_DEG)
    Canvas(modifier.size(HORIZON_SIZE.dp)) {
        val radius = size.minDimension / 2f
        val center = Offset(radius, radius)
        val inner = radius - 1.6.dp.toPx()
        // 环底：1.x 版 DrawScope 的描边要 Stroke，这里直接铺一枚实心圆、内容只画到内半径，
        // 露出来的那一圈就是边框，省掉一个 import 也少一处版本差异
        drawCircle(WotaDivider, radius = radius - 0.8.dp.toPx(), center = center)
        clipPath(Path().apply { addOval(Rect(center.x - inner, center.y - inner, center.x + inner, center.y + inner)) }) {
            rotate(-smoothRoll, pivot = center) {
                val shift = smoothPitch * (inner / PITCH_FULL_SCALE_DEG)
                val y = center.y + shift
                drawRect(
                    WotaAccent.copy(alpha = 0.16f),
                    Offset(center.x - inner * 2f, y - inner * 2f),
                    Size(inner * 4f, inner * 2f)
                )
                drawRect(
                    WotaWarn.copy(alpha = 0.16f),
                    Offset(center.x - inner * 2f, y),
                    Size(inner * 4f, inner * 2f)
                )
                drawLine(WotaText, Offset(center.x - inner, y), Offset(center.x + inner, y), 1.4.dp.toPx())
                listOf(-20f, -10f, 10f, 20f).forEach { deg ->
                    val tick = y + deg * (inner / PITCH_FULL_SCALE_DEG)
                    val half = if (deg % 20f == 0f) inner * 0.28f else inner * 0.16f
                    drawLine(WotaTextDim, Offset(center.x - half, tick), Offset(center.x + half, tick), 1.dp.toPx())
                }
            }
        }
        // 固定机标：左右两翼 + 中心竖线，代表"我"，永远不随地平线转
        drawLine(WotaAccent, Offset(center.x - inner * 0.44f, center.y), Offset(center.x - inner * 0.14f, center.y), 2.2.dp.toPx())
        drawLine(WotaAccent, Offset(center.x + inner * 0.14f, center.y), Offset(center.x + inner * 0.44f, center.y), 2.2.dp.toPx())
        drawLine(WotaAccent, Offset(center.x, center.y - inner * 0.14f), Offset(center.x, center.y + inner * 0.10f), 2.2.dp.toPx())
    }
}

/**
 * 局部订阅版姿态仪：直接消费 `LevelSensor` 的 StateFlow，将订阅隔离在本组件内，
 * 避免把水平/俯仰角上拉到 `CameraScreen` 顶层导致整页重组；支持无操作低刷新率节流。
 */
@Composable
fun LiveAttitudeCard(
    rollFlow: StateFlow<Float>,
    pitchFlow: StateFlow<Float>,
    enabled: Boolean,
    idleLowRate: Boolean = false,
    card: Boolean = true
) {
    if (!enabled) return
    var roll by remember(rollFlow) { mutableFloatStateOf(rollFlow.value) }
    var pitch by remember(pitchFlow) { mutableFloatStateOf(pitchFlow.value) }
    val idleNow by rememberUpdatedState(idleLowRate)
    LaunchedEffect(rollFlow, pitchFlow) {
        var lastEmitMs = SystemClock.elapsedRealtime()
        combine(rollFlow, pitchFlow) { r, p -> r to p }.collect { (r, p) ->
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastEmitMs
            if (shouldEmitLevelSample(roll, r, elapsed, idleNow) ||
                shouldEmitLevelSample(pitch, p, elapsed, idleNow)
            ) {
                roll = r
                pitch = p
                lastEmitMs = now
            }
        }
    }
    LaunchedEffect(idleLowRate, rollFlow, pitchFlow) {
        if (!idleLowRate) {
            val latestRoll = rollFlow.value
            val latestPitch = pitchFlow.value
            if (roll != latestRoll) roll = latestRoll
            if (pitch != latestPitch) pitch = latestPitch
        }
    }
    AttitudeCard(roll = roll, pitch = pitch, enabled = true, card = card)
}

/**
 * 姿态仪卡片，两种显示模式（画布 05 §1.3 / 15 / 90，点击整卡切换，会话态不持久化）：
 * - 图示态（默认）：64×64 玻璃卡（画布 05：r16 / `#1a1a1a@0.42` + 白 14% 边），内绘外圈 50、内圈 30、
 *   十字线 50、回正圈 24、气泡 10（`#1f71ff@0.95`）；不再附「偏斜中/已回正」文字，状态由回正圈/数值色表达。
 * - 数值态：61×83（画布 90：内容 61×83 r16），两行「水平 / 俯仰」8sp 标签 + 13sp 等宽值（`%+.1f°`），
 *   超过 15° 时数值转 warn 色；不显示第三行状态文字。
 *
 * [enabled] 为 false 时整块不组合，与 #54 的 `CamPill.LEVEL` 一起决定显隐。
 * [card] 决定是否自绘玻璃底板（S3-4）：单独摆在画面上传 true；放进左右竖 Dock 时由调用方传 false，
 * 避免在 Dock 底板内再叠第二层玻璃。
 */
@Composable
fun AttitudeCard(roll: Float, pitch: Float, enabled: Boolean, card: Boolean = true) {
    if (!enabled) return
    val level = kotlin.math.abs(roll) <= LevelSensor.LEVEL_TOLERANCE_DEG &&
        kotlin.math.abs(pitch) <= LevelSensor.LEVEL_TOLERANCE_DEG
    // 会话态：点击整卡在图示/数值两种形态间切换，不持久化，退出页面即重置
    var numeric by remember { mutableStateOf(false) }
    var hudBounds by remember { mutableStateOf<Rect?>(null) }
    val bright = rememberLocalHudBright(hudBounds)
    val baseDensity = LocalDensity.current
    val clampedDensity = Density(baseDensity.density, baseDensity.fontScale.coerceAtMost(1.04f))
    val shape = RoundedCornerShape(WotaShape.level5)
    val surfaceModifier = if (card) {
        // 黑色背景板拉高至极高透明（不达 100%：图示态 92% 透明 / 数值态 86% 透明），
        // 保留微弱深底轮廓感，中心点、水平垂直线与同心圆环维持原样不改。
        Modifier.wotaGlass(
            tier = WotaGlass.regular,
            shape = shape,
            tint = Color.Black,
            tintAlpha = if (numeric) 0.14f else 0.08f,
            borderColor = HudAdaptive.borderColor(bright),
            borderAlpha = if (bright) 0.18f else 0.14f,
        )
    } else {
        Modifier
    }
    val sizeModifier = if (numeric) {
        // 数值态改为水平单行双列摆放：高度锁定 42dp 与图示态完全齐平，向左自然伸展，彻底杜绝向下侵入右轨顶部
        Modifier.heightIn(min = 42.dp).wrapContentWidth()
    } else {
        // 42×42dp 与右轨圆钮严格垂直同轴居中，紧凑贴边不歪斜
        Modifier.size(42.dp)
    }
    @Suppress("DEPRECATION")
    val noFontPad = PlatformTextStyle(includeFontPadding = false)
    CompositionLocalProvider(LocalDensity provides clampedDensity) {
    Box(
        modifier = Modifier
            .trackHudBounds({ hudBounds }) { hudBounds = it }
            .then(surfaceModifier)
            .then(sizeModifier)
            .clip(shape)
            .clickable(
                onClickLabel = stringResource(R.string.level_mode_toggle),
                role = Role.Button
            ) { numeric = !numeric },
        contentAlignment = Alignment.Center
    ) {
        if (numeric) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.level_tag_roll),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                            platformStyle = noFontPad
                        ),
                        color = WotaColor.textMid,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = stringResource(R.string.level_angle_value, roll),
                        style = MonoStyle.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            platformStyle = noFontPad
                        ),
                        color = if (kotlin.math.abs(roll) > 15f) WotaColor.warn else WotaColor.textHi,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    Modifier
                        .width(0.75.dp)
                        .height(22.dp)
                        .background(Color.White.copy(alpha = 0.18f))
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.level_tag_pitch),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                            platformStyle = noFontPad
                        ),
                        color = WotaColor.textMid,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = stringResource(R.string.level_angle_value, pitch),
                        style = MonoStyle.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            platformStyle = noFontPad
                        ),
                        color = if (kotlin.math.abs(pitch) > 15f) WotaColor.warn else WotaColor.textHi,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            HorizonBadge(roll, pitch, level)
        }
    }
    }
}

/** 俯仰仪图示态中心气泡色：回正标准 → confirm 绿；偏斜 → accent 蓝。 */
internal fun horizonBubbleColor(level: Boolean): androidx.compose.ui.graphics.Color =
    if (level) WotaColor.confirm else WotaColor.accent

/** 精密光学水平俯仰仪图示态：0.75dp 超细刻度圆环 + 中央微缺口十字准星 + 柔和气泡光晕。 */
@Composable
private fun HorizonBadge(roll: Float, pitch: Float, level: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val unit = size.minDimension / 64f
        val c = Offset(size.width / 2f, size.height / 2f)
        val hair = 0.75.dp.toPx()
        val innerGap = 6f * unit
        drawCircle(
            color = WotaColor.textHi.copy(alpha = 0.16f),
            radius = 25f * unit,
            center = c,
            style = Stroke(width = hair)
        )
        drawCircle(
            color = WotaColor.textHi.copy(alpha = 0.09f),
            radius = 15f * unit,
            center = c,
            style = Stroke(width = hair)
        )
        // 带中央微缺口的精密光学十字准星
        drawLine(WotaColor.textHi.copy(alpha = 0.14f), Offset(c.x - 25f * unit, c.y), Offset(c.x - innerGap, c.y), hair)
        drawLine(WotaColor.textHi.copy(alpha = 0.14f), Offset(c.x + innerGap, c.y), Offset(c.x + 25f * unit, c.y), hair)
        drawLine(WotaColor.textHi.copy(alpha = 0.14f), Offset(c.x, c.y - 25f * unit), Offset(c.x, c.y - innerGap), hair)
        drawLine(WotaColor.textHi.copy(alpha = 0.14f), Offset(c.x, c.y + innerGap), Offset(c.x, c.y + 25f * unit), hair)
        // 回正圈：回正时翡翠绿，偏斜时低亮细白
        drawCircle(
            color = if (level) WotaColor.confirm.copy(alpha = 0.70f)
            else WotaColor.textHi.copy(alpha = 0.18f),
            radius = 11f * unit,
            center = c,
            style = Stroke(width = if (level) 1.dp.toPx() else hair)
        )
        val dx = (roll / ROLL_FULL_SCALE_DEG).coerceIn(-1f, 1f) * 10f * unit
        val dy = (-pitch / PITCH_FULL_SCALE_DEG).coerceIn(-1f, 1f) * 10f * unit
        val bubbleCenter = Offset(c.x + dx, c.y + dy)
        val bubbleColor = horizonBubbleColor(level)
        // 柔和光学外光晕 + 精密中心点
        drawCircle(color = bubbleColor.copy(alpha = 0.25f), radius = 8.5f * unit, center = bubbleCenter)
        drawCircle(color = bubbleColor, radius = 4.6f * unit, center = bubbleCenter)
    }
}
