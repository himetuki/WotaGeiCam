package com.wotagei.cam.ui.design

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃材质（设计规范 §0.2 / §2，2026-12-21 全界面改造）。
 *
 * 4 档 alpha/blur 是三端共用语义：
 * - thin    0.28 / 20vp：边缘读数底衬、工具胶囊
 * - regular 0.42 / 32vp：控件弹窗、半模态
 * - thick   0.58 / 40vp：Dock、长文弹窗
 * - ultra   0.72 / 48vp：设置页卡片、强对比文本
 *
 * 每块玻璃必须带 1vp 顶部高光（白 30%）与 1vp 描边（白 20%），叠层最多 2 层
 * （容器 + 内部控件）；更低一层不再叠玻璃，改用描边/明度差表达。
 *
 * Android 落地口径（CROSS_PLATFORM_SPEC §3）：
 * - API 31+：背景层使用 Modifier.blur 做模糊；
 * - API < 31：不回退成假透明，改用 0.72 实底（[WotaGlass.FALLBACK_SOLID_ALPHA]）；
 * - 模糊只作用于背景层，避免把容器里的文字/图标一起糊掉；
 * - 模糊开启后背景只保留一层 tint（不再叠 backgroundColor，语义同「开模糊后不再叠底色」）。
 */
@Immutable
data class GlassTier(
    val name: String,
    val alpha: Float,
    val blur: Dp,
    val fallbackAlpha: Float = WotaGlass.FALLBACK_SOLID_ALPHA,
    val highlightAlpha: Float = WotaGlass.HIGHLIGHT_ALPHA,
    val borderAlpha: Float = WotaGlass.BORDER_ALPHA,
)

object WotaGlass {
    /** Android < API 31 的实底回退（规范 §2 / xplat §3：0.72 实底，不允许假透明） */
    const val FALLBACK_SOLID_ALPHA = 0.72f
    const val HIGHLIGHT_ALPHA = 0.30f
    const val BORDER_ALPHA = 0.20f
    const val MAX_LAYERS = 2

    val thin = GlassTier(name = "glassThin", alpha = 0.28f, blur = 20.dp)
    val regular = GlassTier(name = "glassRegular", alpha = 0.42f, blur = 32.dp)
    val thick = GlassTier(name = "glassThick", alpha = 0.58f, blur = 40.dp)
    val ultra = GlassTier(name = "glassUltra", alpha = 0.72f, blur = 48.dp)

    /** 从薄到厚的四档（供守卫/主题切换遍历） */
    val all: List<GlassTier> = listOf(thin, regular, thick, ultra)
}

/** 当前嵌套玻璃层数：根为 0，进入一层 [GlassSurface] 后 +1；达到 [WotaGlass.MAX_LAYERS] 即降级实底。 */
val LocalGlassLayer = compositionLocalOf { 0 }

/** 叠层守卫：容器 + 内部控件 = 2 层，再往里就不再叠加玻璃。 */
fun wotaGlassShouldDegrade(layer: Int): Boolean = layer >= WotaGlass.MAX_LAYERS

private fun glassAlphaFor(tier: GlassTier, layer: Int, supportsBlur: Boolean): Float {
    val degrade = wotaGlassShouldDegrade(layer)
    return if (supportsBlur && !degrade) tier.alpha else tier.fallbackAlpha
}

/**
 * 贴合圆角/圆弧轮廓的液态玻璃 45° 双向折射描边（Apple Liquid Glass 光学边缘）：
 * 左上主入射微光柔和衰减至中段通透，右下承接二次折射回光，
 * 在纯黑背景与视频背景上皆能勾勒出晶莹液态轮廓。
 */
private fun glassEdgeBrush(borderColor: Color, borderAlpha: Float): Brush {
    val primaryRim = (borderAlpha * 1.45f).coerceAtMost(0.56f)
    val midFaint = (borderAlpha * 0.34f).coerceAtLeast(0.06f)
    val bounceRim = (borderAlpha * 0.85f).coerceAtMost(0.32f)
    return Brush.linearGradient(
        0.0f to borderColor.copy(alpha = primaryRim),
        0.38f to borderColor.copy(alpha = midFaint),
        0.72f to borderColor.copy(alpha = midFaint * 0.90f),
        1.0f to borderColor.copy(alpha = bounceRim),
        start = androidx.compose.ui.geometry.Offset.Zero,
        end = androidx.compose.ui.geometry.Offset.Infinite,
    )
}

/**
 * 中性光学液态玻璃底色：无任何蓝偏，顶部附带细腻 45° 霜白入射光泽过渡至沉静中性本体，
 * 既避免旧式偏蓝与上白下黑垂直渐变，又防止在纯黑暗场上“黑化隐身”。
 */
private fun glassBodyBrush(tint: Color, alpha: Float): Brush {
    val topSheen = Color(
        red = (tint.red + 0.055f).coerceAtMost(1f),
        green = (tint.green + 0.055f).coerceAtMost(1f),
        blue = (tint.blue + 0.055f).coerceAtMost(1f),
        alpha = (alpha * 0.96f).coerceIn(0f, 1f),
    )
    val body = tint.copy(alpha = alpha.coerceIn(0f, 0.96f))
    return Brush.linearGradient(
        0.0f to topSheen,
        0.48f to body,
        1.0f to body,
        start = androidx.compose.ui.geometry.Offset.Zero,
        end = androidx.compose.ui.geometry.Offset.Infinite,
    )
}

/**
 * 玻璃容器：背景层做模糊/tint，内容层保持清晰。
 *
 * 与直接给整个节点挂 `Modifier.blur` 的区别：`blur` 只挂在空的背景层上，
 * 文字、图标与交互控件不参与模糊；容器外仍由调用方的 [Modifier] 负责尺寸/点击/布局。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    tier: GlassTier = WotaGlass.regular,
    corner: Dp = WotaShape.sheet,
    tint: Color = WotaColor.surface,
    layer: Int = LocalGlassLayer.current,
    alphaOverride: Float? = null,
    borderAlphaOverride: Float? = null,
    borderColor: Color = Color.White,
    cornerOverride: Dp? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape: Shape = RoundedCornerShape(cornerOverride ?: corner)
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val degrade = wotaGlassShouldDegrade(layer)
    val alpha = alphaOverride ?: glassAlphaFor(tier, layer, supportsBlur)
    val edgeAlpha = borderAlphaOverride ?: tier.borderAlpha
    val clipModifier = Modifier.clip(shape)
    Box(modifier.then(clipModifier)) {
        // 背景层：API 31+ 才真的上模糊；采用光学微渐变底色增强玻璃厚度感
        Box(
            Modifier
                .matchParentSize()
                .then(if (supportsBlur && !degrade) Modifier.blur(tier.blur) else Modifier)
                .background(glassBodyBrush(tint, alpha))
        )
        // 贴合轮廓的 0.75dp 细腻液态玻璃渐变描边（上柔光过渡至底缘，无硬切水平白线）
        Box(
            Modifier
                .matchParentSize()
                .border(0.75.dp, glassEdgeBrush(borderColor, edgeAlpha), shape)
        )
        CompositionLocalProvider(LocalGlassLayer provides layer + 1) {
            content()
        }
    }
}

/**
 * 玻璃控件的绘制修饰（不模糊内容）：用于 chip / 按钮 / 分段 / 开关轨道 / 滑杆轨道等
 * 「容器内控件」——按规范与容器同一材质族（通常 [WotaGlass.thin]），不混实心填充。
 *
 * 描边采用贴合 [shape] 轮廓的 0.75dp 垂直渐变柔光边，避免水平直线在圆钮/胶囊顶部产生硬白边。
 */
@Composable
fun Modifier.wotaGlass(
    tier: GlassTier = WotaGlass.thin,
    shape: Shape = WotaShape.pill,
    tint: Color = WotaColor.surface,
    layer: Int = LocalGlassLayer.current,
    tintAlpha: Float? = null,
    borderColor: Color = Color.White,
    borderAlpha: Float = tier.borderAlpha,
): Modifier {
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val alpha = tintAlpha ?: glassAlphaFor(tier, layer, supportsBlur)
    return this
        .clip(shape)
        .background(glassBodyBrush(tint, alpha), shape)
        .border(0.75.dp, glassEdgeBrush(borderColor, borderAlpha), shape)
}

/** 纸面页面卡片的玻璃底（设置页/相册/播放器/弹窗内容卡）：glassUltra + 24vp 大卡圆角。 */
@Composable
fun Modifier.wotaGlassCard(
    shape: Shape = RoundedCornerShape(WotaShape.card),
    tier: GlassTier = WotaGlass.ultra,
): Modifier = wotaGlass(tier = tier, shape = shape, tint = WotaColor.surface)
