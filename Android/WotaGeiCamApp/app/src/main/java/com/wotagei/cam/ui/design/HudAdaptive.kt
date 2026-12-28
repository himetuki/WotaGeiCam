package com.wotagei.cam.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.wotagei.cam.core.LumaGrid
import com.wotagei.cam.core.LumaGridMath
import kotlin.math.abs

/**
 * 录制页 HUD 逐控件局部明暗自适应（2026-12-28 升级版）：
 * - `false`（背景偏暗 / 落在黑边）→ 该控件保持「浅色模式」（浅色文字/图标/描边，暗场玻璃）；
 * - `true`（背景偏亮）→ 该控件独立切为「深色模式」（深色文字/图标/衬底，亮场深墨）。
 *
 * 每个控件基于自身真实窗口矩形与 [LocalHudPreviewRect] 从 [LocalHudLumaSource] 的 16×16
 * 局部亮度网格独立加权采样，并维护各自独立的滞回状态，互不联动。
 * 未提供 [LocalHudLumaSource]（如其他页面或 DIRECT 无 GL 模式）时回退 [LocalHudBright]（默认 false）。
 */
val LocalHudBright = compositionLocalOf { false }

/**
 * 局部亮度网格稳定数据源容器：经 [staticCompositionLocalOf] 透传，避免每拍网格刷新触发
 * 整个 `CameraScreen` 重组；仅叶子控件在 `snapshotFlow` 内读取 [grid]，且只在滞回翻面时重组该单颗控件。
 */
@Stable
class HudLumaSource {
    var grid by mutableStateOf<LumaGrid?>(null)
}

/** 录制页实时 2D 局部亮度网格源（null = 非录制页或无局部采样源）。 */
val LocalHudLumaSource = staticCompositionLocalOf<HudLumaSource?> { null }

/** 取景内容在窗口中的 FIT 矩形（null=未知）；用于判定黑边与预览内容坐标映射。 */
val LocalHudPreviewRect = compositionLocalOf<Rect?> { null }

/** 仅录制页无背景弹窗内为 true：共享 Pill 控件读取后启用按背景局部明暗自适应（其他页默认 false 不变）。 */
val LocalHudPopupAdaptive = compositionLocalOf { false }

/**
 * 按控件窗口矩形 [rect] 与预览内容 FIT 矩形 [preview] 从 [grid] 计算加权平均亮度（0..1）。
 * 超出 [preview] 的黑边像素严格按 `0f` 计入；`grid == null` 或无重叠时返回 `0f`。
 */
fun sampleWindowRectLuma(rect: Rect?, preview: Rect?, grid: LumaGrid?): Float {
    if (rect == null || preview == null || grid == null) return 0f
    return LumaGridMath.sampleRectLuma(
        rectLeft = rect.left,
        rectTop = rect.top,
        rectRight = rect.right,
        rectBottom = rect.bottom,
        previewLeft = preview.left,
        previewTop = preview.top,
        previewRight = preview.right,
        previewBottom = preview.bottom,
        grid = grid,
    )
}

/** [sampleWindowRectLuma] 的 [IntRect] 重载。 */
fun sampleWindowRectLuma(rect: IntRect?, preview: Rect?, grid: LumaGrid?): Float {
    if (rect == null || preview == null || grid == null) return 0f
    return LumaGridMath.sampleRectLuma(
        rectLeft = rect.left.toFloat(),
        rectTop = rect.top.toFloat(),
        rectRight = rect.right.toFloat(),
        rectBottom = rect.bottom.toFloat(),
        previewLeft = preview.left,
        previewTop = preview.top,
        previewRight = preview.right,
        previewBottom = preview.bottom,
        grid = grid,
    )
}

/**
 * 逐控件独立局部明暗状态订阅器：
 * - 不在组合阶段读取 `source.grid`，仅通过 `LaunchedEffect + snapshotFlow` 异步监听；
 * - 每个调用点持有完全独立的 `localBright` 滞回状态，仅自身跨阈值翻面时触发该控件重组；
 * - 无 [LocalHudLumaSource]（其他页面）时回退 [LocalHudBright]；DIRECT 模式 `grid == null` 恒回退 `false`。
 */
@Composable
fun rememberLocalHudBright(
    windowRect: Rect?,
    highThreshold: Float = LumaGridMath.BRIGHT_ENTER_THRESHOLD,
    lowThreshold: Float = LumaGridMath.BRIGHT_EXIT_THRESHOLD,
): Boolean {
    val source = LocalHudLumaSource.current
    val fallbackBright = LocalHudBright.current
    if (source == null) return fallbackBright
    val previewRect = LocalHudPreviewRect.current
    val rectState = rememberUpdatedState(windowRect)
    val previewState = rememberUpdatedState(previewRect)
    var localBright by remember(source) { mutableStateOf(false) }
    LaunchedEffect(source, highThreshold, lowThreshold) {
        snapshotFlow {
            val grid = source.grid
            val rect = rectState.value
            val preview = previewState.value
            if (grid == null || rect == null || rect.width <= 0f || rect.height <= 0f) {
                0f
            } else {
                sampleWindowRectLuma(rect, preview, grid)
            }
        }.collect { luma ->
            val next = LumaGridMath.hysteresisBright(localBright, luma, highThreshold, lowThreshold)
            if (next != localBright) localBright = next
        }
    }
    return localBright
}

/** [rememberLocalHudBright] 的 [IntRect] 重载。 */
@Composable
fun rememberLocalHudBright(
    windowRect: IntRect?,
    highThreshold: Float = LumaGridMath.BRIGHT_ENTER_THRESHOLD,
    lowThreshold: Float = LumaGridMath.BRIGHT_EXIT_THRESHOLD,
): Boolean {
    val rect = remember(windowRect) {
        windowRect?.takeIf { it.width > 0 && it.height > 0 }?.let {
            Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat())
        }
    }
    return rememberLocalHudBright(rect, highThreshold, lowThreshold)
}

/** 矩形 2px 容差比较：过滤动画与亚像素微抖，避免无意义的状态写入。 */
internal fun hudRectApproxEquals(a: Rect?, b: Rect, tolerancePx: Float = 2f): Boolean {
    if (a == null) return false
    return abs(a.left - b.left) < tolerancePx &&
        abs(a.top - b.top) < tolerancePx &&
        abs(a.right - b.right) < tolerancePx &&
        abs(a.bottom - b.bottom) < tolerancePx
}

/**
 * 轻量窗口矩形追踪修饰符：仅当矩形有效且位移/尺寸变化 ≥ 2px 时才回调，
 * 用于驱动单颗 HUD 控件或弹窗的局部背景采样。
 */
fun Modifier.trackHudBounds(
    current: () -> Rect?,
    onChanged: (Rect) -> Unit,
): Modifier = onGloballyPositioned { coords ->
    if (!coords.isAttached) return@onGloballyPositioned
    val r = coords.boundsInWindow()
    if (r.width > 0f && r.height > 0f && !hudRectApproxEquals(current(), r)) {
        onChanged(r)
    }
}

fun hudBrightForWindowRect(rect: Rect?, preview: Rect?, globalBright: Boolean): Boolean {
    if (rect == null) return false
    val cx = rect.center.x
    val cy = rect.center.y
    if (!globalBright) return false
    if (preview == null) return true
    return preview.contains(Offset(cx, cy))
}

/** 弹窗实际落点（placed + 已量尺寸）中心是否在取景预览内；决定无背景弹窗控件的深/浅。 */
fun hudBrightForPopupRect(
    placed: IntOffset,
    size: IntSize,
    preview: Rect?,
    globalBright: Boolean
): Boolean {
    if (!globalBright) return false
    if (preview == null) return true
    val cx = placed.x + size.width / 2f
    val cy = placed.y + size.height / 2f
    return preview.contains(Offset(cx, cy))
}

/** 以窗口矩形中心落在取景预览内且全局亮场景判定控件背景亮度；锚点在黑边→暗场白透。 */
fun hudBrightForWindowRect(rect: IntRect, preview: Rect?, globalBright: Boolean): Boolean {
    if (!globalBright) return false
    if (preview == null) return true
    val cx = (rect.left + rect.right) / 2f
    val cy = (rect.top + rect.bottom) / 2f
    return preview.contains(Offset(cx, cy))
}

object HudAdaptive {
    /** 轻透玻璃控件（Dock 侧槽 / 无底芯片）：暗场保持淡白透，亮场切深墨实衬底防白底消失 */
    fun fillColor(bright: Boolean): Color =
        if (bright) Color(0xFF090C11) else Color.White

    fun fillAlpha(bright: Boolean, darkSceneWhiteAlpha: Float): Float =
        if (bright) 0.78f else darkSceneWhiteAlpha

    /** 光学玻璃容器/按钮（顶栏方钮 / 左右工具圆钮 / 俯仰仪 / 底 Dock）：暗场通透暗玻璃，亮场深墨高实衬底 */
    fun darkGlassFillColor(bright: Boolean, darkBase: Color = Color(0xFF1A1A1A)): Color =
        if (bright) Color(0xFF070A0F) else darkBase

    fun darkGlassFillAlpha(bright: Boolean, darkAlpha: Float): Float =
        if (bright) (darkAlpha + 0.24f).coerceIn(0.84f, 0.90f) else darkAlpha

    /** 玻璃外描边色：暗背景浅白高光描边，亮背景深墨锐利轮廓边 */
    fun borderColor(bright: Boolean): Color =
        if (bright) Color(0xFF04060A) else Color.White

    /** 描边 alpha：亮背景深墨轮廓更明确，暗背景维持克制细白描边 */
    fun borderAlpha(bright: Boolean, baseAlpha: Float = 0.18f): Float =
        if (bright) maxOf(baseAlpha, 0.48f) else baseAlpha

    /** 录制页光学玻璃弹窗底透明度：暗场保持高透，亮场提实为亮场深墨压住背后强光 */
    fun popupGlassAlpha(bright: Boolean, preApi31: Boolean): Float = when {
        bright && preApi31 -> 0.86f
        bright -> 0.80f
        preApi31 -> 0.50f
        else -> 0.44f
    }

    /** 录制页光学玻璃弹窗描边 alpha */
    fun popupBorderAlpha(bright: Boolean): Float =
        if (bright) 0.46f else 0.26f

    /** 暗场景（默认）白透填充；亮场景深墨防白底消失 */
    fun fill(bright: Boolean, darkSceneWhiteAlpha: Float): Color =
        fillColor(bright).copy(alpha = fillAlpha(bright, darkSceneWhiteAlpha))

    /** 描边：亮场景深墨描边，暗场景浅白描边 */
    fun border(bright: Boolean, baseAlpha: Float = 0.18f): Color =
        borderColor(bright).copy(alpha = borderAlpha(bright, baseAlpha))

    /** 裸文字（无底板读数 / 圆钮标签）：亮背景切深墨色，暗背景保持浅色 */
    fun bareText(bright: Boolean, darkScene: Color): Color =
        if (bright) Color(0xFF0B0D10) else darkScene

    /** 裸次级文字：亮背景切深灰，暗背景保持传入的中灰 */
    fun bareSubText(bright: Boolean, darkScene: Color): Color =
        if (bright) Color(0xFF22272E) else darkScene

    /** 裸文字柔和衬底阴影：暗场黑影防高光吃字，亮场浅白微光保深字轮廓锐利 */
    fun bareTextShadow(bright: Boolean): Shadow =
        if (bright) {
            Shadow(color = Color.White.copy(alpha = 0.62f), offset = Offset(0f, 0.5f), blurRadius = 2.5f)
        } else {
            Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 1f), blurRadius = 3f)
        }
}
