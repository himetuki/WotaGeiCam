package com.wotagei.cam.stance

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.ui.design.WotaColor

/**
 * 号位叠加（M2c · 电影机级光学 HUD 同步改造）：判定输出的可视化——画在 previewStage 的
 * Compose View 层（与站位线同通道，结构性不进成片；严禁接进 GL effect）。
 *
 * 视觉语言与录制页新 GUI 统一：
 * - 检测到人：极克制细框 + 四角电影机精密 L 形对焦角标（到位=翡翠绿、左右偏=珊瑚红、
 *   前后/观察=电影蓝），顶部附高对比深墨玻璃状态胶囊（亮/暗背景均锐利不吃字）；
 * - 缺位（MISSING）：按缺位序号横向均匀落位（不叠压），dp 密度适配的柔和虚线人形剪影 +
 *   下方深墨玻璃缺位胶囊标牌。
 *
 * B14：模型输出是**已转正分析帧**的归一化坐标，而画布是**预览内容区**。两者之间隔着
 * 分析流尺寸/裁剪、共享 `SCALER_CROP_REGION`、预览流尺寸/转正/镜像（[StanceOverlayGeometry]）。
 * 没有几何就宁可不画——不再假设「归一化坐标天然对齐预览」。
 */
@Composable
fun StanceOverlay(
    output: EngineOutput?,
    geometry: StanceOverlayGeometry?,
    modifier: Modifier = Modifier,
) {
    if (output == null || output.slots.isEmpty() || geometry == null) return
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        // 预览内容在画布内的等比居中区（信箱黑边）；通常就是整块画布。
        val content = geometry.previewContentRect(size.width, size.height)
        fun px(u: Float): Float = (content.left + u * content.width) * size.width
        fun py(v: Float): Float = (content.top + v * content.height) * size.height

        val contentLeftPx = px(0f)
        val contentTopPx = py(0f)
        val contentRightPx = px(1f)
        val contentBottomPx = py(1f)

        val frameHairPx = 1.dp.toPx()
        val bracketStrokePx = 2.2.dp.toPx()
        val cornerMaxPx = 15.dp.toPx()
        val radiusPx = 10.dp.toPx()
        val pillPadH = 8.dp.toPx()
        val pillPadV = 3.5.dp.toPx()
        val dotRadius = 3.dp.toPx()
        val dotGap = 5.dp.toPx()
        val pillBorderPx = 0.75.dp.toPx()
        val pillGapPx = 6.dp.toPx()

        val labelTextStyle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF8FAFC),
            letterSpacing = 0.2.sp,
        )

        val missingSlots = output.slots.filter { it.person == null && it.verdict == Verdict.MISSING }
        val missingCount = missingSlots.size

        for (slot in output.slots) {
            val person = slot.person
            if (person != null) {
                // 模型坐标 → 预览内容区坐标（同源裁剪/转正/镜像），再落到画布像素。
                val mapped = geometry.mapAnalysisRect(
                    NormRect(
                        left = person.cx - person.w / 2f,
                        top = person.by - person.h,
                        right = person.cx + person.w / 2f,
                        bottom = person.by,
                    )
                )
                val x1 = px(mapped.left)
                val y1 = py(mapped.top)
                val w = (mapped.width * content.width * size.width).coerceAtLeast(16.dp.toPx())
                val h = (mapped.height * content.height * size.height).coerceAtLeast(16.dp.toPx())
                val x2 = x1 + w
                val y2 = y1 + h

                val accent = when {
                    slot.done -> WotaColor.confirm
                    slot.verdict == Verdict.LEFT || slot.verdict == Verdict.RIGHT -> Color(0xFFF43F5E)
                    else -> Color(0xFF3B82F6)
                }

                // 1) 轻柔半透明全框轮廓 + 微淡状态内晕
                drawRoundRect(
                    color = accent.copy(alpha = 0.06f),
                    topLeft = Offset(x1, y1),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.36f),
                    topLeft = Offset(x1, y1),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = frameHairPx),
                )

                // 2) 四角精密电影机 L 形对焦角标
                val arm = minOf(cornerMaxPx, w * 0.26f, h * 0.26f)
                // 左上
                drawLine(accent, Offset(x1, y1 + arm), Offset(x1, y1), bracketStrokePx, StrokeCap.Round)
                drawLine(accent, Offset(x1, y1), Offset(x1 + arm, y1), bracketStrokePx, StrokeCap.Round)
                // 右上
                drawLine(accent, Offset(x2 - arm, y1), Offset(x2, y1), bracketStrokePx, StrokeCap.Round)
                drawLine(accent, Offset(x2, y1), Offset(x2, y1 + arm), bracketStrokePx, StrokeCap.Round)
                // 左下
                drawLine(accent, Offset(x1, y2 - arm), Offset(x1, y2), bracketStrokePx, StrokeCap.Round)
                drawLine(accent, Offset(x1, y2), Offset(x1 + arm, y2), bracketStrokePx, StrokeCap.Round)
                // 右下
                drawLine(accent, Offset(x2 - arm, y2), Offset(x2, y2), bracketStrokePx, StrokeCap.Round)
                drawLine(accent, Offset(x2, y2 - arm), Offset(x2, y2), bracketStrokePx, StrokeCap.Round)

                // 3) 顶部深墨玻璃状态胶囊（自带深底 + 状态点 + 状态色细边，亮暗背景均锐利不吃字）
                val label = if (slot.done) "${slot.slot}号 已到位 ✓" else "${slot.slot}号 ${slot.verdict.speak}"
                val measured = measurer.measure(label, labelTextStyle)
                val pillW = pillPadH * 2f + dotRadius * 2f + dotGap + measured.size.width
                val pillH = pillPadV * 2f + measured.size.height
                val pillX = (x1 + (w - pillW) / 2f).coerceIn(
                    contentLeftPx + 4.dp.toPx(),
                    (contentRightPx - pillW - 4.dp.toPx()).coerceAtLeast(contentLeftPx + 4.dp.toPx()),
                )
                val preferAbove = y1 - pillGapPx - pillH
                val pillY = if (preferAbove >= contentTopPx + 4.dp.toPx()) {
                    preferAbove
                } else {
                    (y1 + pillGapPx).coerceAtMost((contentBottomPx - pillH - 4.dp.toPx()).coerceAtLeast(contentTopPx + 4.dp.toPx()))
                }
                val pillCorner = pillH / 2f
                drawRoundRect(
                    color = Color(0xFF080B12).copy(alpha = 0.82f),
                    topLeft = Offset(pillX, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillCorner, pillCorner),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.72f),
                    topLeft = Offset(pillX, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillCorner, pillCorner),
                    style = Stroke(width = pillBorderPx),
                )
                drawCircle(
                    color = accent,
                    radius = dotRadius,
                    center = Offset(pillX + pillPadH + dotRadius, pillY + pillH / 2f),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        pillX + pillPadH + dotRadius * 2f + dotGap,
                        pillY + (pillH - measured.size.height) / 2f,
                    ),
                )
            }
        }

        // 缺位：横向均匀排布在预览内容区内，dp 密度适配的柔和虚线光学剪影 + 深墨胶囊标牌
        if (missingCount > 0) {
            val headR = 14.dp.toPx()
            val bodyW = 46.dp.toPx()
            val bodyH = 62.dp.toPx()
            val bodyCorner = 16.dp.toPx()
            val dashStroke = Stroke(
                width = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f),
            )
            val ghostStrokeColor = Color(0xFFE2E8F0).copy(alpha = 0.56f)
            val ghostFillColor = Color(0xFF0A0D14).copy(alpha = 0.24f)
            val anchorY = py(0.56f)

            missingSlots.forEachIndexed { idx, slot ->
                val u = if (missingCount == 1) 0.5f else 0.22f + 0.56f * (idx.toFloat() / (missingCount - 1))
                val anchorX = px(u)
                val headCenter = Offset(anchorX, anchorY - headR - 14.dp.toPx())
                val bodyTopLeft = Offset(anchorX - bodyW / 2f, anchorY - 10.dp.toPx())

                drawCircle(ghostFillColor, radius = headR, center = headCenter)
                drawCircle(ghostStrokeColor, radius = headR, center = headCenter, style = dashStroke)
                drawRoundRect(
                    color = ghostFillColor,
                    topLeft = bodyTopLeft,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(bodyCorner, bodyCorner),
                )
                drawRoundRect(
                    color = ghostStrokeColor,
                    topLeft = bodyTopLeft,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(bodyCorner, bodyCorner),
                    style = dashStroke,
                )

                val measured = measurer.measure("${slot.slot}号 缺位", labelTextStyle)
                val pillW = pillPadH * 2f + dotRadius * 2f + dotGap + measured.size.width
                val pillH = pillPadV * 2f + measured.size.height
                val pillX = (anchorX - pillW / 2f).coerceIn(
                    contentLeftPx + 4.dp.toPx(),
                    (contentRightPx - pillW - 4.dp.toPx()).coerceAtLeast(contentLeftPx + 4.dp.toPx()),
                )
                val pillY = (bodyTopLeft.y + bodyH + 8.dp.toPx()).coerceAtMost(
                    (contentBottomPx - pillH - 4.dp.toPx()).coerceAtLeast(contentTopPx + 4.dp.toPx()),
                )
                val pillCorner = pillH / 2f
                drawRoundRect(
                    color = Color(0xFF080B12).copy(alpha = 0.78f),
                    topLeft = Offset(pillX, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillCorner, pillCorner),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(pillX, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillCorner, pillCorner),
                    style = Stroke(width = pillBorderPx),
                )
                drawCircle(
                    color = Color(0xFF94A3B8),
                    radius = dotRadius,
                    center = Offset(pillX + pillPadH + dotRadius, pillY + pillH / 2f),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        pillX + pillPadH + dotRadius * 2f + dotGap,
                        pillY + (pillH - measured.size.height) / 2f,
                    ),
                )
            }
        }
    }
}
