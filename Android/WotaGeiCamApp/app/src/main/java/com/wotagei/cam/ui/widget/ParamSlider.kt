package com.wotagei.cam.ui.widget

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.R
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.design.EmberSlider
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaHit
import com.wotagei.cam.ui.design.WotaPillPopup
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.pillAnchor
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.theme.MonoStyle
import kotlin.math.roundToInt

/**
 * 一档药丸：[value] 是写回参数总线的原始值，[label] 是展示文案，[supported]=false 即本机不支持（灰显）。
 *
 * 【`supported` 的灰化目前是死路，别误当成在用】没有任何 [TierPicker] 调用点传 `supported=false`
 * （SettingsScreen 各档全是默认 true，唯一显式传参的 TEXT_SCALE_PCTS 也传 `true`），所以本控件里
 * 吃它的 [TierPill] 灰化分支尚无活消费方、`tierAlpha` 恒 1f。注意：`shutterItems` 也会构造
 * `supported=false` 的 [TierItem]，但那份列表的消费方是 `CameraPills.ShutterPill` 转成 `PillOption`
 * 走 `PillChoices`/`WotaChip`，**不经过本控件**——带 supported 语义的快门档是那条路，不是这条。
 */
data class TierItem(val value: Int, val label: String, val supported: Boolean = true)

/** 长按药丸后出现的连续滑杆域；[max] <= [min] 表示该参数没有连续域 */
data class SliderDomain(val min: Int, val max: Int, val step: Int = 1) {
    val usable: Boolean get() = max > min
}

/**
 * 离散档位药丸 + 长按切连续滑杆（06 文档 §4 的 `ParamSlider`）。
 *
 * 灰显档点击回调 [onUnsupported]（上层弹「本机不支持」提示）；[zeroValue] 非空时双击数值文本归零。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TierPicker(
    label: String,
    selected: Int,
    items: List<TierItem>,
    format: (Int) -> String,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    slider: SliderDomain? = null,
    enabled: Boolean = true,
    zeroValue: Int? = null,
    onUnsupported: () -> Unit = {},
    note: String? = null,
    /** 设置页模式：收成「label | 值胶囊 | ›」单行，点击锚定弹出光学玻璃小弹窗（跟随动画风格）；弹窗内保持 inline。 */
    collapsedRow: Boolean = false,
    /** 标题右侧可选附加控件（如设置页矢量 Info 预览图标），点击独立不触发档位弹窗。 */
    labelTrailing: (@Composable () -> Unit)? = null
) {
    val continuousDomain = slider?.takeIf { it.usable }
    var continuous by remember(label) { mutableStateOf(false) }
    val showSlider = continuous && continuousDomain != null
    var expanded by remember(label) { mutableStateOf(false) }
    var rowAnchor by remember(label) { mutableStateOf(IntRect.Zero) }
    val rowMotion = LocalMotion.current
    val rowInteraction = remember(label) { MutableInteractionSource() }
    val rowPressed by rowInteraction.collectIsPressedAsState()
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(rowPressed) {
        sweep.animateTo(if (rowPressed) 1f else 0f, rowMotion.float)
    }
    val arrowShift by animateFloatAsState(
        targetValue = if (rowPressed) 1f else 0f,
        animationSpec = rowMotion.float,
        label = "tierRowArrow"
    )
    Column(modifier.fillMaxWidth()) {
        if (collapsedRow) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .pillAnchor { rowAnchor = it }
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            scaleX = sweep.value.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(
                            Color.White.copy(alpha = 0.05f),
                            RoundedCornerShape(8.dp)
                        )
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = null,
                            enabled = enabled
                        ) { expanded = !expanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (enabled) Color(0xFFF1F5F9) else WotaColor.textMid,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (labelTrailing != null) {
                            Spacer(Modifier.width(2.dp))
                            labelTrailing()
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    val badgeShape = RoundedCornerShape(7.dp)
                    Box(
                        Modifier
                            .clip(badgeShape)
                            .background(
                                if (expanded) Color(0xFF2563EB).copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (expanded) Color(0xFF60A5FA).copy(alpha = 0.80f)
                                else Color.White.copy(alpha = 0.12f),
                                shape = badgeShape
                            )
                            .then(
                                if (zeroValue == null) Modifier
                                else Modifier.pointerInput(zeroValue) {
                                    detectTapGestures(onDoubleTap = { onPick(zeroValue) })
                                }
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = format(selected),
                            style = MonoStyle.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = when {
                                !enabled -> WotaColor.textLo
                                expanded -> Color(0xFF93C5FD)
                                else -> Color(0xFFDCE7F7)
                            },
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (expanded) Color(0xFF93C5FD) else Color(0xFF8B95A5),
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                translationX = arrowShift * 3.dp.toPx()
                            }
                    )
                }
            }
            if (expanded) {
                WotaPillPopup(
                    anchor = rowAnchor,
                    onDismiss = { expanded = false },
                    title = label,
                    valueText = format(selected),
                    maxWidth = 300.dp,
                    contentPadding = 14.dp,
                    verticalPadding = 10.dp,
                    showDismiss = false,
                    adjacentSettings = true
                ) {
                    val domain = continuousDomain
                    if (showSlider && domain != null) {
                        ContinuousSlider(
                            label = label,
                            value = selected.toFloat(),
                            valueRange = domain.min.toFloat()..domain.max.toFloat(),
                            onValueChange = { onPick(it.roundToInt()) },
                            quantize = domain.step.toFloat(),
                            enabled = enabled,
                            zeroValue = zeroValue?.toFloat(),
                            format = { format(it.roundToInt()) },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items.forEach { item ->
                                TierPill(
                                    text = item.label,
                                    selected = item.value == selected,
                                    supported = item.supported,
                                    enabled = enabled,
                                    onClick = {
                                        if (item.supported) {
                                            onPick(item.value)
                                            expanded = false
                                        } else {
                                            onUnsupported()
                                        }
                                    },
                                    onLongPress = { if (domain != null && enabled) continuous = true }
                                )
                            }
                        }
                    }
                    if (!note.isNullOrBlank()) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            ),
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        } else {
            ValueHeader(
                label = label,
                valueText = format(selected),
                onDoubleTapZero = zeroValue?.let { z -> { onPick(z) } },
                sliderMode = if (continuousDomain == null) null else showSlider,
                onToggleSlider = { continuous = !continuous },
                enabled = enabled
            )
            val domain = continuousDomain
            if (showSlider && domain != null) {
                ContinuousSlider(
                    label = label,
                    value = selected.toFloat(),
                    valueRange = domain.min.toFloat()..domain.max.toFloat(),
                    onValueChange = { onPick(it.roundToInt()) },
                    quantize = domain.step.toFloat(),
                    enabled = enabled,
                    zeroValue = zeroValue?.toFloat(),
                    format = { format(it.roundToInt()) },
                    modifier = Modifier.padding(top = 2.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        TierPill(
                            text = item.label,
                            selected = item.value == selected,
                            supported = item.supported,
                            enabled = enabled,
                            onClick = {
                                if (item.supported) {
                                    onPick(item.value)
                                } else {
                                    onUnsupported()
                                }
                            },
                            onLongPress = { if (domain != null && enabled) continuous = true }
                        )
                    }
                }
            }
        }
        note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 13.5.sp),
                color = Color(0xFF8B95A5),
                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
            )
        }
    }
}

/**
 * 纯连续滑杆：越界钳制 + 可选量化步进（复用已单测的 [snap]）+ 双击数值文本归零。
 * 值落在域外（换挡后本机能力收窄是常态）时数值转红，避免看着合法其实做不到。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinuousSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    quantize: Float = 0f,
    zeroValue: Float? = null,
    enabled: Boolean = true,
    unavailableText: String? = null,
    format: (Float) -> String = { it.toString() }
) {
    val usable = valueRange.endInclusive > valueRange.start
    if (!usable && unavailableText != null) {
        Text(
            text = unavailableText,
            style = MaterialTheme.typography.bodyMedium,
            color = WotaColor.textMid,
            modifier = modifier.padding(vertical = 6.dp)
        )
        return
    }
    val latest by rememberUpdatedState(onValueChange)
    val outOfRange = value < valueRange.start || value > valueRange.endInclusive
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = if (enabled) WotaColor.textHi else WotaColor.textMid,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = format(value),
                style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Normal),
                color = when {
                    !enabled -> WotaColor.textLo
                    outOfRange -> WotaColor.warning
                    else -> WotaColor.textMid
                },
                maxLines = 1,
                modifier = Modifier
                    .widthIn(min = 56.dp)
                    .clip(WotaShape.small)
                    .combinedClickable(
                        enabled = zeroValue != null,
                        onClick = { },
                        onDoubleClick = { zeroValue?.let(latest::invoke) }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        EmberSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { latest(snap(it, quantize, valueRange.start, valueRange.endInclusive)) },
            valueRange = valueRange,
            enabled = enabled && usable,
            modifier = Modifier.padding(top = 4.dp),
            boxHeightDp = 36.dp,
            trackHeightDp = 4.dp,
            thumbRadiusDp = 7.dp,
            idleTrackColor = WotaColor.divider
        )
    }
}

/**
 * 量化到步长栅格。两个易错点都在这里修掉（`internal` 供 JVM 单测直接打）：
 * - 栅格必须锚在范围下限而不是 0：快门域的上下限直接来自 HAL，常见 390625ns（1/2556s）
 *   这类非步长整数倍的值，锚在 0 会让「下限那一档」根本拖不到；
 * - 量化后必须再回钳：四舍五入会把值顶出上限（lo=0、hi=2399、step=50 时 2399→2400），
 *   请求层虽有 clamp 兜底，但参数总线和 HUD 会显示一个本机做不到的数，换挡时还会被悄悄改回去。
 */
internal fun snap(value: Float, step: Float, lo: Float, hi: Float): Float {
    if (step <= 0f) return value
    val q = lo + ((value - lo) / step).roundToInt() * step
    return q.coerceIn(lo, hi)
}

// ------------------------------------------------------------------ 内部件

/**
 * 一枚档位药丸。两个禁用维度**必须分开消费**（B11）：
 * - [supported] = 本机不支持：仍可点（点了走上层"本机不支持"提示），但灰显；
 * - [enabled] = 控件整体禁用：连点击都不许发生（`combinedClickable(enabled = ...)`），一并灰显。
 *
 * 早先调用方把 `enabled` 折进 `supported`，但 `combinedClickable` 没有 `enabled` 消费者，
 * 外层禁用时点一下仍会 `onPick`——灰着却能改值，比不灰更糟。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TierPill(
    text: String,
    selected: Boolean,
    supported: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val motion = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = motion.press
    )
    // 专业摄影光学黑玻璃档位键：电影蓝微光激活态 + 利落 r8 圆角。
    // 严格保留修饰符顺序：.alpha(tierAlpha) 排在 .background(tierFill) 之前（TierPillAlphaGuardTest）。
    val tierShape = RoundedCornerShape(9.dp)
    val tierFill = if (selected) Color(0xFF2563EB).copy(alpha = 0.26f) else Color.Transparent
    val tierAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (supported && enabled) 1f else 0.35f,
        animationSpec = motion.float
    )
    val tierTextColor = when {
        !enabled -> WotaColor.textLo
        selected -> Color(0xFFF8FAFC)
        else -> Color(0xFFCBD5E1)
    }
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(tierAlpha)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = tierShape,
                tint = Color(0xFF1A202C),
                tintAlpha = if (selected) 0.35f else 0.72f,
                borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (selected) 0.85f else 0.14f,
            )
            .clip(tierShape)
            .background(tierFill)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongPress,
                interactionSource = interaction,
                indication = null
            )
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tierTextColor
        )
    }
}

/** 左标签 + 右当前值（双击归零）+ 药丸/滑杆输入方式切换按钮 */
@Composable
private fun ValueHeader(
    label: String,
    valueText: String,
    onDoubleTapZero: (() -> Unit)?,
    sliderMode: Boolean?,
    onToggleSlider: (() -> Unit)?,
    enabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = WotaHit.min).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = if (enabled) WotaColor.textHi else WotaColor.textMid,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = valueText,
            style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Normal),
            color = if (enabled) WotaColor.textMid else WotaColor.textLo,
            modifier = if (onDoubleTapZero == null) Modifier
            else Modifier
                // 双击归零要有可点的命中区，同时不裁掉长数值
                .widthIn(min = 56.dp, max = 110.dp)
                .height(26.dp)
                .pointerInput(onDoubleTapZero) {
                    detectTapGestures(onDoubleTap = { onDoubleTapZero.invoke() })
                }
        )
        if (sliderMode != null && onToggleSlider != null) {
            // B11：整体禁用时"药丸/滑杆"入口也不许切换（否则灰着还能改输入方式）
            IconButton(onClick = onToggleSlider, modifier = Modifier.size(28.dp), enabled = enabled) {
                Icon(
                    imageVector = if (sliderMode) Icons.Filled.Tune else Icons.Filled.ExpandMore,
                    contentDescription = stringResource(R.string.cam_switch_input_mode),
                    tint = WotaColor.textMid,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
