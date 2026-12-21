package com.wotagei.cam.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 提示条/Toast 语义色（画布 13/14，2026-12-21 全界面改造）：
 * 信息/进行中=brand，完成/已授予=confirm，次级警示=alert，失败/危险=warning，中性=灰 #A6A6A6。
 */
enum class NoticeTone(val dotColor: Color) {
    Info(WotaColor.brand),
    Success(WotaColor.confirm),
    Warn(WotaColor.alert),
    Error(WotaColor.warning),
    Neutral(Color(0xFFA6A6A6)),
}

/**
 * 全应用统一提示条（Toast）：画布 13/14 规格。
 *
 * - 材质 `glassRegular`（0.42 / 32vp），圆角 16（[WotaShape.level6]），最小高 40；
 * - 左右内距 14；图标槽 14（默认 8vp 状态点，可按语义传入 14vp 图标）；
 * - 宽度自适应内容、上限 420；文字用当前屏 typography（随「文本高度」缩放），主文本白色；
 * - 禁止：红色大底、居中遮挡、拦截触摸（纯展示，不挂点击）；
 * - 出现/消失动效由调用方按当前 MotionMode（§9）驱动，不在本组件里写死旧 §5 spring 值。
 */
@Composable
fun WotaNotice(
    text: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.Neutral,
    icon: ImageVector? = null,
    maxLines: Int = 2,
) {
    GlassSurface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .widthIn(max = 420.dp),
        tier = WotaGlass.regular,
        corner = WotaShape.level6,
        tint = WotaColor.surface,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tone.dotColor,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(8.dp).background(tone.dotColor, CircleShape))
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = WotaColor.textHi,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
