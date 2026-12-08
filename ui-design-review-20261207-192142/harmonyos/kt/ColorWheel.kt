package com.wotagei.cam.ui.dialog.hos

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 正经色盘：外圈 24 段色相环 + 内圈饱和度/明度盘 + 中心回中性。
 *
 * 画布「光晕 / 残影」弹窗里的色盘即此结构：
 * - 色相环：24 段，段间留 1vp 缝，半径 R + 8vp
 * - 饱和度盘：同心圆近似（落地用径向渐变），从中心白 → 外圈纯色
 * - 中心白点 = 中性；双击整体复位为白色
 * - 选中标记：环上 2vp 白色描边圆点
 *
 * 交互与既有参数总线一致：只回传色相/饱和度/明度，不改变 GL 侧算法。
 */
@Composable
fun HosColorWheel(
    hueDegrees: Float,
    saturation: Float,
    brightness: Float,
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = 64.dp,
    onPick: (hue: Float, saturation: Float) -> Unit = { _, _ -> },
    onReset: () -> Unit = {},
) {
    Canvas(modifier = modifier.size(radius * 2 + 36.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = radius.toPx()

        // 1) 色相环：24 段
        val segments = 24
        repeat(segments) { i ->
            val start = i * (360f / segments) + 1.5f
            drawArc(
                color = Color.hsv(i * (360f / segments), 0.85f, 0.58f),
                startAngle = start,
                sweepAngle = 360f / segments - 3f,
                useCenter = false,
                topLeft = Offset(center.x - r - 8.dp.toPx(), center.y - r - 8.dp.toPx()),
                size = androidx.compose.ui.geometry.Size((r + 8.dp.toPx()) * 2, (r + 8.dp.toPx()) * 2),
                style = Stroke(width = 14.dp.toPx()),
            )
        }

        // 2) 饱和度盘（落地用径向渐变；此处给出等效 brush）
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    Color.hsv(hueDegrees, 0.85f, 0.62f),
                    Color.hsv(hueDegrees, 0.95f, 0.22f),
                ),
                center = center,
                radius = r,
            ),
            radius = r,
            center = center,
        )

        // 3) 选中标记
        val rad = Math.toRadians(hueDegrees.toDouble())
        val mx = center.x + (Math.cos(rad) * (r + 8.dp.toPx())).toFloat()
        val my = center.y + (Math.sin(rad) * (r + 8.dp.toPx())).toFloat()
        drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(mx, my), style = Stroke(2.dp.toPx()))

        // 4) 中心中性点
        drawCircle(Color.White, radius = r * 0.10f, center = center)
    }
}
