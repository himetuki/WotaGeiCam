package com.wotagei.cam.ui.design

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

/**
 * 录制页 HUD 场景明暗自适应（2026-12-22 用户要求）：
 * - false = 取景背景偏暗 → 控件用白色/透亮底（避免黑色背景配透明黑控件）；
 * - true  = 取景背景偏亮 → 控件用深色底（避免白色背景配透明白控件）。
 *
 * 由 CameraScreen 读取 GL 采样场景亮度（含滞回）驱动；未提供时默认 false（保持暗场白透默认）。
 * 控件前景图形保持白色，保证在白透与深透两种底上都可读；裸文字读数在亮背景转深色。
 */
val LocalHudBright = compositionLocalOf { false }

/** 取景内容在窗口中的 FIT 矩形（null=未知）；用于判定控件是否真的压在画面上或落在黑边上。 */
val LocalHudPreviewRect = compositionLocalOf<Rect?> { null }

/** 仅录制页无背景弹窗内为 true：共享 Pill 控件读取后启用按背景局部明暗自适应（其他页默认 false 不变）。 */
val LocalHudPopupAdaptive = compositionLocalOf { false }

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
    /** 轻透白玻璃控件（顶栏 4 钮 / Dock 侧槽）：暗场保持 Pixso 极淡白透，亮场切深墨玻璃防白底消失 */
    fun fillColor(bright: Boolean): Color =
        if (bright) Color(0xFF0E1116) else Color.White

    fun fillAlpha(bright: Boolean, darkSceneWhiteAlpha: Float): Float =
        if (bright) 0.54f else darkSceneWhiteAlpha

    /** 深邃黑玻璃容器/控件（Dock / 左右工具圆钮 / 俯仰仪）：暗场还原 Pixso 黑玻璃不发灰，亮场加深保清晰 */
    fun darkGlassFillColor(bright: Boolean, darkBase: Color = Color(0xFF1A1A1A)): Color =
        if (bright) Color(0xFF0C0F14) else darkBase

    fun darkGlassFillAlpha(bright: Boolean, darkAlpha: Float): Float =
        if (bright) (darkAlpha + 0.16f).coerceIn(0.62f, 0.86f) else darkAlpha

    /** 描边 alpha：亮场景适当提亮分隔深底，暗场景维持克制细描边 */
    fun borderAlpha(bright: Boolean, baseAlpha: Float = 0.18f): Float =
        if (bright) maxOf(baseAlpha, 0.28f) else baseAlpha

    /** 暗场景（默认）白透填充；亮场景深色防白底消失 */
    fun fill(bright: Boolean, darkSceneWhiteAlpha: Float): Color =
        fillColor(bright).copy(alpha = fillAlpha(bright, darkSceneWhiteAlpha))

    /** 描边：亮场景允许更实的浅描边分隔深底，暗场景维持浅白描边 */
    fun border(bright: Boolean, baseAlpha: Float = 0.18f): Color =
        Color.White.copy(alpha = borderAlpha(bright, baseAlpha))

    /** 裸文字（无底板读数）：亮背景用深色，暗背景用浅色 */
    fun bareText(bright: Boolean, darkScene: Color): Color =
        if (bright) Color(0xFF0B0D10) else darkScene

    /** 裸次级文字：亮背景深灰，暗背景保持传入的中灰 */
    fun bareSubText(bright: Boolean, darkScene: Color): Color =
        if (bright) Color(0xFF2E3338) else darkScene

    /** 裸文字柔和衬底阴影：暗场防高光处吃字，亮场轻浅微光保边缘干净 */
    fun bareTextShadow(bright: Boolean): Shadow =
        if (bright) {
            Shadow(color = Color.White.copy(alpha = 0.45f), offset = Offset(0f, 0.5f), blurRadius = 2f)
        } else {
            Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 1f), blurRadius = 3f)
        }
}
