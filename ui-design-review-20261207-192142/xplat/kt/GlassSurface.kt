package com.wotagei.cam.ui.design.xplat

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.design.WotaColor

/**
 * Android 侧玻璃实现。
 *
 * 三端共用 [XGlass] 的 alpha / blur / fallback 数值；这里只负责 Android 的落地差异：
 * - API 31+：`Modifier.blur` 做真实背景模糊
 * - API < 31：退化为 fallbackAlpha 实底，**不允许**用假透明冒充玻璃
 *
 * 不改变任何既有绘制顺序与业务逻辑。
 */
@Composable
fun Modifier.xGlassSurface(
    tier: GlassTier = XGlass.regular,
    corner: Dp = XRadius.sheet,
    tint: Color = WotaColor.surface,
): Modifier {
    val shape = RoundedCornerShape(corner)
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    return this
        .clip(shape)
        .then(if (supportsBlur) Modifier.blur(tier.blurDp) else Modifier)
        .background(tint.copy(alpha = if (supportsBlur) tier.alpha else tier.fallbackAlpha))
        .border(
            width = 1.dp,
            color = Color.White.copy(alpha = XGlass.BORDER_ALPHA),
            shape = shape,
        )
}

/**
 * 顶部 1vp 高光：三端都画，位置与透明度一致。
 *
 * 用法：玻璃容器内第一个子节点，`Modifier.fillMaxWidth().height(1.dp).xGlassHighlight()`。
 */
@Composable
fun Modifier.xGlassHighlight(): Modifier =
    this.background(Color.White.copy(alpha = XGlass.HIGHLIGHT_ALPHA))

/**
 * 玻璃嵌套守卫：同一祖先链上最多 2 层玻璃。
 *
 * 由调用方在组合期传入当前层数；超过时降级为实底，避免文字对比度不可控。
 */
fun xGlassShouldDegrade(layer: Int): Boolean = layer >= XGlass.MAX_LAYERS
