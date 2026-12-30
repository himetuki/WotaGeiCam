package com.wotagei.cam.ui.design

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.wotagei.cam.R
import com.wotagei.cam.ui.WotaSettings
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.widget.SliderKey
import com.wotagei.cam.ui.widget.effectiveLadder
import com.wotagei.cam.ui.widget.nearestLadderIndex
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect

/** 弹窗内容区最多占可视区高度的比例；超了就内部滚，保证「收起」永远在屏内 */
private const val MAX_HEIGHT_RATIO = 0.62f

/**
 * 弹窗内滑杆的最大宽：与弹窗内容内宽对齐，避免滑块右侧留出大片空白。
 */
private val PILL_SLIDER_MAX_WIDTH = 264.dp

/**
 * 就近锚定的胶囊小弹窗（仿 HarmonyOS Next 的控件级浮层）。
 *
 * 三条硬约定，都是为了让"控件即入口"这件事不打断取景：
 * - **同层浮层**，不用系统 `Dialog`/独立 Activity：系统弹层的遮罩会盖住取景器，边改边看就废了
 *   （与 `CameraDialogs` 早就定下的"同层覆盖"同一结论）；
 * - **弹窗只做被点那件事**：点分辨率只改分辨率，不顺手打开一整页参数；
 * - 点外部 / 返回键即关，当前档高亮。
 */
object PillAnchor {

    /**
     * 把弹窗摆到锚点附近：垂直优先放锚点**上方**（录制页控件大多贴在屏幕下沿，往上才不压控件本身），
     * 上方放不下退到下方，两侧都放不下就贴可视区底边；水平以锚点中心对齐并收回边距内。
     *
     * 纯函数、单位全是 px，所以贴边、贴角、弹窗比可视区还高这些情况都能 JVM 单测钉死。
     */
    fun place(anchor: IntRect, popup: IntSize, area: IntSize, gap: Int, margin: Int): IntOffset {
        val right = max(margin, area.width - margin - popup.width)
        val bottom = max(margin, area.height - margin - popup.height)
        val above = anchor.top - gap - popup.height
        val below = anchor.bottom + gap
        val y = when {
            above >= margin -> above
            below + popup.height <= area.height - margin -> below
            else -> bottom
        }
        val x = ((anchor.left + anchor.right) / 2 - popup.width / 2).coerceIn(margin, right)
        return IntOffset(x, y.coerceIn(margin, bottom))
    }

    /**
     * 设置页就近定位（不能挡住当前控件值、不大幅远离控件、不超出可视画面）：
     * 1. 水平方向优先将弹窗右缘对齐 [anchor] 右缘（紧贴行右侧数值胶囊），再温和钳入安全可视区；
     * 2. 垂直方向优先放 [anchor] 正下方（距离 [gap]），下方空间不足则翻转到正上方；
     * 3. 若横屏等矮窗下上下均放不下，优先尝试贴在 [anchor] 左/右相邻空侧（如设置页双列另一侧），
     *    若侧边也放不下则挑上下剩余空间更大的一侧紧贴，绝不直接覆盖在 [anchor] 控件值上。
     */
    fun placeAdjacent(anchor: IntRect, popup: IntSize, area: IntSize, gap: Int, margin: Int): IntOffset {
        val m = margin.coerceAtLeast(0)
        val maxX = max(m, area.width - m - popup.width)
        val maxY = max(m, area.height - m - popup.height)
        val belowY = anchor.bottom + gap
        val aboveY = anchor.top - gap - popup.height
        val alignedX = (anchor.right - popup.width).coerceIn(m, maxX)
        if (belowY + popup.height <= area.height - m) {
            return IntOffset(alignedX, belowY.coerceIn(m, maxY))
        }
        if (aboveY >= m) {
            return IntOffset(alignedX, aboveY.coerceIn(m, maxY))
        }
        // 上下都装不下：优先往左右空侧展开（紧邻控件行且完全不压住控件值）
        val rightSideX = anchor.right + gap
        val leftSideX = anchor.left - gap - popup.width
        val sideY = ((anchor.top + anchor.bottom) / 2 - popup.height / 2).coerceIn(m, maxY)
        if (rightSideX + popup.width <= area.width - m) {
            return IntOffset(rightSideX.coerceIn(m, maxX), sideY)
        }
        if (leftSideX >= m) {
            return IntOffset(leftSideX.coerceIn(m, maxX), sideY)
        }
        // 极端窄矮窗口：挑上下剩余空间较大的一侧贴近，由弹窗自身高度上限+内部滚动兜底不超屏
        val spaceBelow = area.height - m - belowY
        val spaceAbove = anchor.top - gap - m
        val fallbackY = if (spaceBelow >= spaceAbove) belowY else aboveY
        return IntOffset(alignedX, fallbackY.coerceIn(m, maxY))
    }
}

/** 记录控件在窗口里的矩形给上层当锚点（窗口坐标，与 `Popup` 偏移同一坐标系） */
fun Modifier.pillAnchor(onRect: (IntRect) -> Unit): Modifier =
    onGloballyPositioned {
        val r = it.boundsInWindow()
        onRect(
            IntRect(
                r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt()
            )
        )
    }

/** 一档可选项：[value] 是写回参数总线的原始值，[disabledTip] 是灰显档被点时的提示文案 */
data class PillOption(
    val value: Int,
    val label: String,
    val enabled: Boolean = true,
    val disabledTip: String? = null
)

/**
 * 弹窗内的档位行：横向铺开、当前档 accent 实底，与顶栏胶囊同一套视觉。[label] 非空时给一行小标题。
 *
 * [enabled] 是整行总闸（2026-10-17 录制中只读矩阵）：false 时每个 chip 都灰显且点不动，
 * 与单档的 [PillOption.enabled] 取与——能力否决与录制只读各管一段，谁都不许被另一段覆盖。
 */
@Composable
fun PillChoices(
    options: List<PillOption>,
    selected: Int,
    onPick: (PillOption) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3,
    label: String? = null,
    enabled: Boolean = true
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) PillGroupLabel(label)
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { opt ->
                    val on = opt.enabled && enabled
                    PillSegment(
                        label = opt.label,
                        selected = opt.value == selected,
                        enabled = on,
                        onClick = { onPick(opt) },
                        // fill = false（2026-10-05 紧凑化裁决）：weight 的 fill 默认 true 会把整行
                        // 撑满弹窗最大可用宽（400dp），「1/24」三个字符被拉成二十多个字符长的按钮——
                        // 弹窗面积也跟着翻倍。改内容定宽后弹窗宽度由最宽的行决定
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                // 末行补位（不可见）：fill=false 后它量 0 宽、行宽仍由内容决定，作用只剩把末行
                // chip 的 weight 槽位上限钳到与其他行同格（内容超出槽位才被压），不再负责对齐
                repeat(max(0, columns - row.size)) { Box(Modifier.weight(1f, fill = false)) }
            }
        }
    }
}

/**
 * 多选档（参考线那类「同时开好几项」的控件）：与 [PillChoices] 同一套视觉，
 * 但选中态由调用方的 [isOn] 判定而不是比单个 selected 值。
 *
 * [enabled] 与 [PillChoices] 同一条整行总闸（录制中只读弹窗用）。
 */
@Composable
fun PillToggles(
    options: List<PillOption>,
    isOn: (PillOption) -> Boolean,
    onToggle: (PillOption) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    label: String? = null,
    enabled: Boolean = true
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (label != null) PillGroupLabel(label)
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { opt ->
                    // 只读总闸：能力与 editable 取与（守卫钉住本行 token）
                    val on = opt.enabled && enabled
                    val adaptive = LocalHudPopupAdaptive.current
                    val bright = LocalHudBright.current
                    // 紧凑三列/两列多选行：矢量对勾 + 精细 15dp 复选框，缩窄单项宽度使三列齐整填满弹窗。
                    // 仍用 weight(1f, fill = false) 保持弹窗「内容定宽」紧凑口径（不新增裸 weight）。
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(min = if (columns >= 3) 82.dp else 104.dp)
                            .heightIn(min = 32.dp)
                            .clickable(enabled = on) { onToggle(opt) }
                            .padding(vertical = 3.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val checked = isOn(opt)
                        val boxShape = RoundedCornerShape(4.dp)
                        Box(
                            Modifier
                                .size(15.dp)
                                .clip(boxShape)
                                .background(
                                    when {
                                        !on -> WotaColor.textLo.copy(alpha = 0.16f)
                                        checked -> Color(0xFF2563EB)
                                        else -> Color(0xFF0A0D14).copy(alpha = 0.36f)
                                    }
                                )
                                .border(
                                    0.75.dp,
                                    when {
                                        !on -> WotaColor.textLo.copy(alpha = 0.40f)
                                        checked -> Color(0xFF60A5FA)
                                        else -> Color.White.copy(alpha = 0.24f)
                                    },
                                    boxShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = if (on) Color.White else WotaColor.textLo,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                            ),
                            color = if (adaptive) {
                                if (on) HudAdaptive.bareText(bright, Color(0xFFF1F5F9))
                                else HudAdaptive.bareSubText(bright, WotaColor.textMid)
                            } else if (on) Color(0xFFF1F5F9) else WotaColor.textLo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 7.dp),
                        )
                    }
                }
                repeat(max(0, columns - row.size)) { Box(Modifier.weight(1f, fill = false)) }
            }
        }
    }
}

/** 带说明行的一维列表（镜头选择这类"每颗还要给等效焦距/视场角"的档） */
data class PillRow(val key: String, val label: String, val detail: String, val active: Boolean)

@Composable
fun PillRowList(
    rows: List<PillRow>,
    onPick: (PillRow) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) PillGroupLabel(label)
        rows.forEach { row ->
            Column(
                Modifier
                    // 不 fillMaxWidth（2026-10-05 紧凑化）：行宽由「镜头名 + 焦距读数」自身决定，
                    // 撑满弹窗只会把弹窗顶到最大宽、行尾留一大段点不着的空白
                    // 2026-12-21：行底走 glassThin r8 分段样式（选中 brand 18% + 55% 边）。
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(9.dp),
                        tint = if (row.active) Color(0xFF2563EB) else Color(0xFF0A0D14),
                        tintAlpha = if (row.active) 0.34f else 0.38f,
                        borderColor = if (row.active) Color(0xFF60A5FA) else Color.White,
                        borderAlpha = if (row.active) 0.90f else 0.12f,
                    )
                    .clickable(enabled = enabled) { onPick(row) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    if (row.active) {
                        Box(
                            Modifier
                                .padding(end = 6.dp)
                                .size(6.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color(0xFF60A5FA))
                        )
                    }
                    Text(
                        text = row.label,
                        style = WotaType.chip.copy(
                            fontSize = 11.5.sp,
                            fontWeight = if (row.active) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (enabled) Color(0xFFF8FAFC) else WotaColor.textLo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = row.detail,
                    style = WotaType.mono.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = if (row.active) Color(0xFFBAE6FD) else Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PillGroupLabel(text: String) {
    val adaptive = LocalHudPopupAdaptive.current
    val bright = LocalHudBright.current
    Text(
        text = text,
        style = WotaType.label.copy(
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
        ),
        color = if (adaptive) HudAdaptive.bareSubText(bright, Color(0xFF94A3B8)) else Color(0xFF94A3B8),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * 弹窗内精密光学选项格：紧凑 28dp 高 + 8dp 利落圆角；未选为极通透暗凹槽，选中为电影蓝光学微光。
 * 保留调用方传入的 weight(fill=false)（紧凑化守卫要求恰 4 处）。
 */
@Composable
private fun PillSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .widthIn(min = 66.dp)
            .heightIn(min = 28.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (selected) Color(0xFF2563EB) else Color(0xFF0A0D14),
                tintAlpha = if (selected) 0.40f else 0.28f,
                borderColor = if (selected) Color(0xFF60A5FA) else Color.White,
                borderAlpha = if (selected) 0.94f else 0.14f,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = WotaType.chip.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                letterSpacing = 0.15.sp,
            ),
            color = if (!enabled) Color(0xFF64748B) else Color.White.copy(alpha = if (selected) 0.98f else 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 弹窗内的滑杆：量化与上下限回钳复用 `snap`（同一套已单测过的边界规则）。
 * [label] 只在同一个弹窗里出现两根滑杆时才需要（如白平衡的色温 + 色度），否则标题已经说明白了。
 *
 * [ladder] 是 2026-10-17 的刻度梯（升序、已按运行时范围过滤）：有效时滑杆在**索引空间**
 * `0f..(size-1)` 内运行，`steps = size - 2` 让 Material3 画出可见刻度点并吸附；
 * 回调换回梯值，所以写进参数总线的值必为刻度值。梯无效/为空时禁用滑杆（不静默退回连续）。
 *
 * [snapKey] 是 2026-10-21 的「吸附开关」标识（设置页可逐个参数改成连续值）：
 * - **无默认值必传**：新加滑杆时必须明确它属于哪个参数，漏挂编译不过；
 * - `null` = 该参数的取值域本身就是逐格整数（曝光补偿 / 斑马阈值 / 并入门槛），没有可关的吸附；
 * - 非 null 且用户在设置页关掉了它 → 梯失效，滑杆退回 `lo..hi` 连续区间（按 [step] 量化），
 *   读数与写回值都能落在梯档之间（例如变焦 1.2×、1.7×）。
 *
 * [onValueChangeFinished] 是「松手回执」通道（R4/用户反馈第 1 条）：拖动中的每一拍照旧只写
 * 参数总线，松手这一刻才让调用方做落盘等重动作。可选（null = 松手时不通知），
 * 录制页的全部滑杆调用点都补传了 flush——拖着滑杆没关弹窗就被 `am force-stop` 也不丢值。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PillSlider(
    value: Float,
    lo: Float,
    hi: Float,
    onValueChange: (Float) -> Unit,
    snapKey: SliderKey?,
    ladder: List<Float>,
    modifier: Modifier = Modifier,
    step: Float = 0f,
    format: (Float) -> String = { it.toString() },
    enabled: Boolean = true,
    label: String? = null,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val usable = hi > lo
    val shown = if (usable) value.coerceIn(lo, hi) else value
    // 设置页「滑杆吸附」开关（2026-10-21）：关掉吸附 → 梯为 null → 连续滑杆。
    // 弹窗每次打开重新组成，开关改动下一次开窗即生效。
    val continuous = snapKey != null && rememberSliderContinuous(snapKey)
    val ladderInUse = effectiveLadder(ladder, continuous)
    // 传了梯就是"只许在刻度上取值"：梯不足 2 点时**不许静默退回连续滑杆**（否则拖动可写出非刻度值，
    // 违反"拖动必落刻度"的验收口径）——禁用比假连续诚实（审查 P3）
    val ladderOnly = ladderInUse != null
    val ticks = ladderInUse?.takeIf { it.size >= 2 }
    // B11：这一帧到底能不能拖，只由这一枚布尔说了算——Slider 的 enabled 与数值颜色都读它。
    // 原先数值颜色只读外层 enabled：梯不足两点（空梯）时滑杆已经禁拖，读数却还是亮色，
    // 看着像"能调却没反应"。判据抽成纯函数（JVM 用例见 PillSliderDisabledGuardTest）。
    val interactive = pillSliderInteractive(enabled, usable, ticks?.size, ladderOnly)
    val emberEnabled = isEmberSliderEnabled()
    val (emberState, emberInteraction) = rememberEmberSliderInteraction(enabled = interactive && emberEnabled)
    val tickRange = if (ticks != null) 0f..(ticks.size - 1).toFloat() else if (usable) lo..hi else 0f..1f
    // 当前值不在梯上（旧版本持久化恢复）时滑杆停在最近刻度，读数仍显示真实值；首次拖动后落梯
    val sliderValue = if (ticks != null) nearestLadderIndex(shown, ticks).toFloat() else shown
    val adaptive = LocalHudPopupAdaptive.current
    val bright = LocalHudBright.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (label != null) {
            Text(
                text = label,
                style = WotaType.label,
                color = if (adaptive) HudAdaptive.bareSubText(bright, WotaColor.textMid) else WotaColor.textMid,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // 滑杆行铺满弹窗内容宽（上限 PILL_SLIDER_MAX_WIDTH），左右与弹窗标题/按钮严丝合缝视觉对齐，
        // 彻底消除滑杆右侧空白；唯一裸 weight(1f) 仍保留在轨道 Box 上（PopupCompactGuardTest 守卫）。
        Row(
            Modifier
                .fillMaxWidth()
                .widthIn(min = 216.dp, max = PILL_SLIDER_MAX_WIDTH)
                .height(34.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .observeEmberDragPointer(enabled = interactive && emberEnabled, state = emberState),
                contentAlignment = Alignment.Center
            ) {
                val span = tickRange.endInclusive - tickRange.start
                val fraction = if (span > 0f) {
                    ((sliderValue - tickRange.start) / span).coerceIn(0f, 1f)
                } else 0f
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    val inset = 9.dp.toPx()
                    val trackLen = (size.width - inset * 2f).coerceAtLeast(1f)
                    val cy = size.height / 2f
                    val x0 = inset
                    val thumbX = x0 + trackLen * fraction
                    val trackIdle = if (adaptive) {
                        if (bright) Color(0xFF1A1D20).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.34f)
                    } else Color.White.copy(alpha = 0.16f)
                    val tickFractions = if (ticks != null && ticks.size >= 2) {
                        List(ticks.size) { i -> i.toFloat() / (ticks.size - 1).toFloat() }
                    } else null
                    if (emberEnabled) {
                        // 燃薪拖动视觉：暗红→暖橙炭火激活轨 + 暖橙微芯推子 + 短焰尾 + 微弱炭烬火星
                        drawEmberTrackAndThumb(
                            startX = x0,
                            endX = x0 + trackLen,
                            thumbX = thumbX,
                            cy = cy,
                            trackHeightPx = 3.dp.toPx(),
                            thumbRadiusPx = 6.dp.toPx(),
                            idleTrackColor = trackIdle,
                            activeEnabled = interactive,
                            heat = emberState.heat,
                            phase = emberState.phase,
                            dragDir = emberState.dragDir,
                            thumbStyle = EmberThumbStyle.DUAL_RING,
                            tickFractions = tickFractions,
                            idleTickColor = Color.White.copy(alpha = 0.30f),
                            activeTickColor = Color.White.copy(alpha = 0.62f),
                            tailEnergy = emberState.tailEnergy,
                            tailDir = emberState.tailDir
                        )
                    } else {
                        // 无动画模式：恢复原版电影蓝→冰蓝光学条与双环蓝芯推子
                        drawLegacyPillSliderTrackAndThumb(
                            startX = x0,
                            endX = x0 + trackLen,
                            thumbX = thumbX,
                            cy = cy,
                            trackHeightPx = 3.dp.toPx(),
                            thumbRadiusPx = 6.dp.toPx(),
                            idleTrackColor = trackIdle,
                            activeEnabled = interactive,
                            tickFractions = tickFractions
                        )
                    }
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { raw ->
                        if (emberEnabled && span > 0f) {
                            val rawFrac = ((raw.coerceIn(tickRange.start, tickRange.endInclusive) - tickRange.start) / span)
                                .coerceIn(0f, 1f)
                            emberState.onValueChanged(rawFrac)
                        }
                        if (ticks != null) {
                            val i = raw.roundToInt().coerceIn(0, ticks.lastIndex)
                            // 梯值也必须落在参数域内：梯构造一般已按 range 过滤，这里是最后一道闸
                            // （少数镜头的最小屈光度不为 0 这类情形，不能让滑杆造出域外刻度）
                            onValueChange(if (usable) ticks[i].coerceIn(lo, hi) else ticks[i])
                        } else if (usable) {
                            val v = raw.coerceIn(lo, hi)
                            onValueChange(com.wotagei.cam.ui.widget.snap(v, step, lo, hi))
                        }
                    },
                    valueRange = tickRange,
                    steps = if (ticks != null) ticks.size - 2 else 0,
                    enabled = interactive,
                    interactionSource = emberInteraction,
                    onValueChangeFinished = {
                        emberState.onDragEnd()
                        onValueChangeFinished?.invoke()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    colors = SliderDefaults.colors(
                        // 真实视觉全部由下层 Canvas 画；这里让 M3 默认图形透明，仅保留触摸层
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
                    thumb = { Box(Modifier.size(12.dp)) },
                    track = { Box(Modifier.fillMaxWidth().height(34.dp)) }
                )
            }
            Text(
                text = format(shown),
                style = WotaType.mono.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
                color = if (interactive) WotaColor.textHi else WotaColor.textLo,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(min = 42.dp).padding(start = 6.dp)
            )
        }
    }
}

/**
 * [PillSlider] 这一帧是否可交互（B11）：**Slider 的 enabled 与数值颜色共用这一枚判据**，不许两处各判一次。
 *
 * 四条口径与滑杆既有的行为逐条对齐：
 * - 梯存在且至少两点（[tickCount] ≥ 2）→ 只有刻度可拖；
 * - 梯存在但不足两点（[ladderOnly] 且 [tickCount] 为 null）→ 禁用，**不静默退回连续滑杆**；
 * - 无梯（设置页关掉吸附）且域可用 → 连续滑杆可拖；
 * - 域退化（`hi <= lo`）或调用方 [enabled] = false → 禁用。
 *
 * 抽成纯函数是为了让 JVM 用例直接打"空梯 → 禁用"这一条，不必起 Compose 运行时。
 */
internal fun pillSliderInteractive(
    enabled: Boolean,
    usableDomain: Boolean,
    tickCount: Int?,
    ladderOnly: Boolean
): Boolean {
    val hasTicks = tickCount != null && tickCount >= 2
    return enabled && (hasTicks || (usableDomain && !ladderOnly))
}

/**
 * 该滑杆当前是否为「连续值」模式（设置页逐个参数的吸附开关，键 [WotaSettings.KEY_SLIDER_CONTINUOUS]）。
 * `remember(key)` 只在本次组成内缓存：弹窗关闭即释放、下次打开重读 prefs，设置页改动不需要通知机制。
 */
@Composable
private fun rememberSliderContinuous(key: SliderKey): Boolean {
    val context = LocalContext.current
    return remember(key) { WotaSettings.sliderContinuous(WotaSettings.of(context), key) }
}

/**
 * 就近胶囊浮层本体。
 *
 * 第一帧量不到弹窗尺寸，所以先以 `alpha = 0` 存在、量到再定位淡入 ——
 * 否则会看见弹窗从锚点位置"跳"一下，这类浮层最忌讳的就是跳。
 */
@Composable
fun WotaPillPopup(
    anchor: IntRect,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    /** 标题行右侧当前值（9sp mono，画布 32–71 的右上读数） */
    valueText: String? = null,
    /** 弹窗最大宽（画布实测 360/380/400/420 按各弹窗传；默认保留旧 400 上限） */
    maxWidth: Dp = 400.dp,
    /** 内距（画布 20vp；旧调用默认 10/8 保持兼容） */
    contentPadding: Dp = 10.dp,
    verticalPadding: Dp = 8.dp,
    /** 是否渲染旧「收起」行；传 false 时由调用方在 content 内自绘底部按钮/收起 */
    showDismiss: Boolean = true,
    /** 录制页 2026-12-22：无背景形态（完全不渲染 GlassSurface/霜板；紧凑头/无收起脚；其他页默认 false 不改） */
    frameless: Boolean = false,
    /** 录制页取景器高透光学玻璃形态：拉高通透度（去掉闷黑遮罩）并采用紧凑精密抬头，不挡取景画面 */
    translucent: Boolean = false,
    /** 设置页就近定位模式：采用绝对窗口坐标系 [PillAnchor.placeAdjacent]，紧贴右侧当前值且绝不遮挡/不超屏 */
    adjacentSettings: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val root = LocalView.current.rootView
    val gapPx = with(density) { (if (adjacentSettings) 6.dp else 8.dp).roundToPx() }
    // 距屏边最小 6dp（设置页留 12dp 避免贴边圆角裁切）
    val marginPx = with(density) { (if (adjacentSettings) 12.dp else 6.dp).roundToPx() }
    var popupSize by remember { mutableStateOf(IntSize.Zero) }
    var popupWindowRect by remember { mutableStateOf<Rect?>(null) }
    val area = IntSize(max(1, root.width), max(1, root.height))
    val positionProvider = remember(anchor, gapPx, marginPx, adjacentSettings) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val safeArea = IntSize(max(1, windowSize.width), max(1, windowSize.height))
                val placed = if (adjacentSettings) {
                    PillAnchor.placeAdjacent(anchor, popupContentSize, safeArea, gapPx, marginPx)
                } else {
                    PillAnchor.place(anchor, popupContentSize, safeArea, gapPx, marginPx)
                }
                if (popupContentSize.width > 0 && popupContentSize.height > 0) {
                    val r = Rect(
                        placed.x.toFloat(),
                        placed.y.toFloat(),
                        (placed.x + popupContentSize.width).toFloat(),
                        (placed.y + popupContentSize.height).toFloat()
                    )
                    if (!hudRectApproxEquals(popupWindowRect, r)) popupWindowRect = r
                }
                return placed
            }
        }
    }
    val effectiveMaxWidth = clampPopupWidthDp(
        designWidthDp = maxWidth.value,
        availableWidthPx = area.width,
        density = density.density
    ).dp
    val measured = popupSize.width > 0 && popupSize.height > 0
    /**
     * 量到真实尺寸之后才淡入+从 0.94 长开。
     *
     * 原来这里是 `alpha = if (measured) 1f else 0f` 的硬切：弹窗会先在左上角闪一帧空框、再瞬移到
     * 锚点旁边，看着像"跳出来"。走动画档之后，锚定跳变被量框那一帧的透明期吃掉，出现动作是连续的。
     */
    val motion = LocalMotion.current
    // 锚点有效性闸（2026-10-05）：IntRect.Zero = 写入方还没量到（首帧 / 条目刚被显隐收掉）。
    // 此时 place() 会把弹窗按「margin,margin」摆到屏幕左上角——老缺陷族 §69 的闪现路径。
    // 量框完成但锚点无效时**不显形**，等下一帧锚点到位再从终位淡入：首帧即终位，左上角闪框灭绝
    val anchorOk = anchor != IntRect.Zero
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(measured, anchorOk) { if (measured && anchorOk) shown = true }
    val appearAlpha by animateFloatAsState(if (shown) 1f else 0f, motion.float)
    val appearScale by animateFloatAsState(if (shown) 1f else 0.94f, motion.float)

    // Popup 是独立子组合，CompositionLocal 不自动继承；同时在弹窗内阻尼系统大字体（≤1.05×），
    // 防止 1.35× 系统字号把专业调参台撑成大字表单框。
    // 录制页弹窗按「弹窗自身最终落点矩形」独立采样背景局部亮度并滞回（非录制页自动回退 LocalHudBright）。
    val ambientLumaSource = LocalHudLumaSource.current
    val ambientPreview = LocalHudPreviewRect.current
    val localPopupBright = rememberLocalHudBright(popupWindowRect)
    val popupDensity = androidx.compose.ui.unit.Density(
        density.density,
        density.fontScale.coerceAtMost(1.05f)
    )
    val openedAtMs = remember { android.os.SystemClock.uptimeMillis() }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = {
            if (android.os.SystemClock.uptimeMillis() - openedAtMs >= 220L) {
                onDismiss()
            }
        },
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true)
    ) {
        CompositionLocalProvider(
            LocalDensity provides popupDensity,
            LocalHudLumaSource provides ambientLumaSource,
            LocalHudBright provides localPopupBright,
            LocalHudPreviewRect provides ambientPreview
        ) {
        // 内容区自己滚、标题与「收起」钉住：本机分辨率有 16 档，整块不滚的话「收起」被顶出屏幕底
        // （720p 横屏真机截图核对），弹窗也会盖住整屏。
        // 画布 32–71：头/底各 44dp 带（标题行 44、底部按钮 84×28 r14 落 44 带内，命中 44dp），
        // 内容上限 = 屏高比例上限与「屏高 − 壳固定高度」取小，360dp 横屏也不会把底栏挤出屏。
        val hasHeader = title != null || valueText != null
        val areaHeightDp = area.height / density.density
        val compactVertical = areaHeightDp < 460f
        val effContentPad = if (compactVertical) minOf(contentPadding, 13.dp) else contentPadding
        val effVerticalPad = if (compactVertical) minOf(verticalPadding, 9.dp) else verticalPadding
        val headerBand = if (hasHeader) {
            if (frameless || translucent) 28f else if (compactVertical) 34f else 40f
        } else 0f
        val footerBand = if (showDismiss && !frameless) {
            if (compactVertical) 36f else 40f
        } else 0f
        val dividerH = if (hasHeader && !frameless) 1f else 0f
        val gapDp = if (translucent) 7f else if (compactVertical && !frameless) 6f else 8f
        val gapCount = when {
            hasHeader && showDismiss -> 3
            hasHeader || showDismiss -> 2
            else -> 1
        }
        val shellFixedDp = if (frameless) {
            headerBand + 18f
        } else {
            18f + effVerticalPad.value * 2f + headerBand + dividerH + footerBand + gapCount * gapDp
        }
        val availableContentDp = if (adjacentSettings && anchor != IntRect.Zero) {
            val aboveRoom = (anchor.top - marginPx - gapPx) / density.density
            val belowRoom = (area.height - marginPx - anchor.bottom - gapPx) / density.density
            val bestVerticalBand = maxOf(aboveRoom, belowRoom)
            val verticalCap = if (bestVerticalBand >= 150f) bestVerticalBand else areaHeightDp
            (verticalCap - shellFixedDp).coerceAtLeast(88f)
        } else {
            (areaHeightDp - shellFixedDp).coerceAtLeast(96f)
        }
        val maxRatio = if (compactVertical) 0.60f else MAX_HEIGHT_RATIO
        val maxContentH = minOf(areaHeightDp * maxRatio, availableContentDp).dp
        if (frameless) {
            // 录制页 2026-12-22：无背景弹窗（完全去掉霜板/GlassSurface，性能损耗最小）；
            // 按弹窗自身最终落点矩形采样局部亮度决定深/浅色控件，紧凑 30dp 标题、无收起脚、4dp 间距。
            val localBright = localPopupBright
            CompositionLocalProvider(
                LocalHudPopupAdaptive provides true,
                LocalHudBright provides localBright
            ) {
                Column(
                    modifier = modifier
                        .widthIn(max = effectiveMaxWidth)
                        .onSizeChanged { popupSize = it }
                        .graphicsLayer {
                            alpha = appearAlpha
                            scaleX = appearScale
                            scaleY = appearScale
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasHeader) {
                        Row(
                            Modifier.height(30.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (title != null) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = HudAdaptive.bareText(localBright, WotaColor.textHi),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = true)
                                )
                            } else {
                                Box(Modifier.weight(1f, fill = true))
                            }
                            if (valueText != null) {
                                Text(
                                    text = valueText,
                                    style = WotaType.mono.copy(fontSize = 9.sp, lineHeight = 12.sp),
                                    color = HudAdaptive.bareSubText(localBright, WotaColor.textMid),
                                    maxLines = 1
                                )
                            }
                            Box(
                                Modifier
                                    .padding(start = 2.dp)
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = HudAdaptive.bareText(localBright, WotaColor.textHi),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Column(
                        Modifier.heightIn(max = maxContentH).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        content()
                    }
                }
            }
        } else {
        // 2026-12-21 液态玻璃：弹窗壳统一 glassRegular + 32vp 超大圆角（WotaShape.sheet），
        // 1vp 顶部高光（白 30%）+ 1vp 描边（白 20%）由 GlassSurface 统一绘制；深色层级用明度差，不用投影。
        GlassSurface(
            modifier = modifier
                // 最大宽按窗口实际可用宽钳制：360dp 竖屏上设计宽自动收窄，不溢出；
                // 仍保留「上限只是 max、内容定宽」的紧凑口径（2026-10-05 裁决）。
                .widthIn(max = effectiveMaxWidth)
                .onSizeChanged { popupSize = it }
                .graphicsLayer {
                    alpha = appearAlpha
                    scaleX = appearScale
                    scaleY = appearScale
                },
            tier = WotaGlass.regular,
            corner = WotaShape.sheet,
            cornerOverride = if (translucent) 18.dp else null,
            tint = if (translucent) {
                if (localPopupBright) Color(0xFF070A0F) else Color(0xFF0A0D14)
            } else if (localPopupBright) Color(0xFF0E1117) else Color(0xFF13161C),
            alphaOverride = if (translucent) {
                HudAdaptive.popupGlassAlpha(localPopupBright, Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
            } else null,
            borderAlphaOverride = if (translucent) HudAdaptive.popupBorderAlpha(localPopupBright) else null,
        ) {
            if (!translucent) {
                // 非取景器页（设置页暗底文字密集处）：近纯实色光学黑底，彻底根除背后文字穿透残影。
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Color(0xFF0E121B).copy(
                                alpha = if (adjacentSettings) {
                                    0.98f
                                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                    if (localPopupBright) 0.84f else 0.78f
                                } else {
                                    if (localPopupBright) 0.72f else 0.68f
                                }
                            )
                        )
                )
            }
            Column(
                Modifier.padding(horizontal = effContentPad, vertical = effVerticalPad),
                verticalArrangement = Arrangement.spacedBy(gapDp.dp)
            ) {
                if (title != null || valueText != null) {
                    Row(
                        Modifier.height(headerBand.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (translucent) 12.5.sp else 13.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.3.sp
                                ),
                                color = Color(0xFFF8FAFC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = true)
                            )
                        } else {
                            Box(Modifier.weight(1f, fill = true))
                        }
                        if (valueText != null) {
                            Box(
                                Modifier
                                    .padding(end = 6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF0A0E17).copy(alpha = 0.52f))
                                    .border(0.5.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = valueText,
                                    style = WotaType.mono.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                                    color = Color(0xFF93C5FD),
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            Modifier
                                .size(headerBand.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(if (translucent) 23.dp else 26.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = Color.White.copy(alpha = 0.80f),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    // 光学发丝渐隐光边：拉宽匹配内容宽度并两端柔和渐隐，视觉齐整不突兀
                    Box(
                        Modifier
                            .height(0.5.dp)
                            .align(Alignment.CenterHorizontally)
                            .widthIn(min = 216.dp, max = effectiveMaxWidth)
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color.Transparent,
                                    0.12f to Color.White.copy(alpha = 0.14f),
                                    0.88f to Color.White.copy(alpha = 0.14f),
                                    1.0f to Color.Transparent
                                )
                            )
                    )
                }
                Column(
                    Modifier.heightIn(max = maxContentH).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(gapDp.dp)
                ) {
                    content()
                }
                if (showDismiss) {
                    // 低调克制的次级玻璃收起按钮，不再用刺眼高饱和蓝药丸喧宾夺主
                    Box(
                        Modifier
                            .align(Alignment.End)
                            .widthIn(min = 76.dp)
                            .height(footerBand.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .widthIn(min = 76.dp)
                                .heightIn(min = 28.dp)
                                .wotaGlass(
                                    tier = WotaGlass.thin,
                                    shape = RoundedCornerShape(14.dp),
                                    tint = Color.White,
                                    tintAlpha = 0.10f,
                                    borderColor = Color.White,
                                    borderAlpha = 0.18f,
                                )
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.pill_dismiss),
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.3.sp
                                ),
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        }
        }
    }
}
