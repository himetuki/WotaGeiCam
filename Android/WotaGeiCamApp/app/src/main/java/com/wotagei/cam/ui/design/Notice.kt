package com.wotagei.cam.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.anim.LocalMotion
import kotlinx.coroutines.delay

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
            .widthIn(max = 420.dp)
            // 画布 82 页脚：全状态可用读屏读出（Toast 进入时以 live region 播报）
            .semantics { liveRegion = LiveRegionMode.Polite },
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
            // 画布 13/14 与交接手册：Toast 文案 11vp（随 TextScaleLayer 缩放）；用 labelSmall 的
            // 已缩放字号 + 正文家族，避免直接写死 11.sp 跳过整屏文本高度。
            val body = MaterialTheme.typography.bodyMedium
            val base = MaterialTheme.typography.labelSmall
            Text(
                text = text,
                style = body.copy(fontSize = base.fontSize, lineHeight = base.lineHeight),
                color = WotaColor.textHi,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 一条提示数据（key 用于堆叠时的同一性与生命周期绑定）。 */
data class WotaNoticeData(
    val key: Long,
    val text: String,
    val tone: NoticeTone = NoticeTone.Neutral,
    val maxLines: Int = 2,
)

/**
 * Toast 堆叠宿主（§6 提示类，画布 13/14）：最多 [maxVisible] 条、间距 8vp、水平居中；
 * 每条独立进场（8vp 上移 + 淡入，走当前 [LocalMotion] 的 float 槽位）、停留 [durationMs]（默认 2600ms）、
 * 退出后回调 [onExpire] 移除。纯展示、不挂点击/不拦截触摸。
 */
@Composable
fun WotaNoticeStack(
    items: List<WotaNoticeData>,
    onExpire: (Long) -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 2600L,
    maxVisible: Int = 2,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.takeLast(maxVisible).forEach { item ->
            key(item.key) {
                WotaNoticeStackItem(
                    item = item,
                    durationMs = durationMs,
                    onExpire = onExpire,
                )
            }
        }
    }
}

@Composable
private fun WotaNoticeStackItem(
    item: WotaNoticeData,
    durationMs: Long,
    onExpire: (Long) -> Unit,
) {
    val mtn = LocalMotion.current
    val appear = remember(item.key) { Animatable(0f) }
    // §9.2：上移 8vp（液态）/4vp（流畅）/0（无动画、reduced），配合 motion.float 淡入淡出
    val slidePx = with(LocalDensity.current) { mtn.toastRiseDp.dp.toPx() }
    LaunchedEffect(item.key) {
        appear.animateTo(1f, mtn.float)
        delay(durationMs)
        appear.animateTo(0f, mtn.float)
        onExpire(item.key)
    }
    WotaNotice(
        text = item.text,
        tone = item.tone,
        maxLines = item.maxLines,
        modifier = Modifier.graphicsLayer {
            alpha = appear.value
            translationY = -(1f - appear.value) * slidePx
        },
    )
}

/**
 * 页内常驻 Banner（画布 81/82/85，异常态四级承载之二）：高 44、圆角 12、14% 语义色底 + 50% 描边、
 * 左侧色点/图标 + 文案 + 右侧动作；用于内容区顶部（不拦截空白区域触摸）。
 */
@Composable
fun WotaBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null,
    maxLines: Int = 2,
) {
    val shape = RoundedCornerShape(WotaShape.level5)
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = tone.dotColor,
                tintAlpha = 0.14f,
                borderColor = tone.dotColor,
                borderAlpha = 0.50f,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tone.dotColor, modifier = Modifier.size(16.dp))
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
            modifier = Modifier.weight(1f, fill = true),
        )
        if (actionLabel != null && onAction != null) {
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(WotaShape.chip))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = tone.dotColor,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 面板内说明条 InlineNote（画布 81/82/83）：左 3dp 竖条 r2 + 9.5sp 正文（随 TextScaleLayer），最多 3 行。
 */
@Composable
fun WotaInlineNote(
    text: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.Neutral,
    maxLines: Int = 3,
) {
    val body = MaterialTheme.typography.bodyMedium
    val base = MaterialTheme.typography.labelSmall
    val ratio = 9.5f / 11f
    Row(
        modifier = modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(tone.dotColor.copy(alpha = 0.85f))
        )
        Text(
            text = text,
            style = body.copy(
                fontSize = base.fontSize * ratio,
                lineHeight = base.lineHeight * ratio,
            ),
            color = WotaColor.textMid,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 整页不可用 FullState（画布 81/82/84）：居中图标 48 + 标题 15 + 正文 + 可选主按钮；
 * 由调用方决定是否同时隐藏播放/HUD 控件（本组件只负责承载样式）。
 */
@Composable
fun WotaFullState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    tone: NoticeTone = NoticeTone.Neutral,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tone.dotColor,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = WotaColor.textHi,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Default),
                color = WotaColor.textMid,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actionLabel != null && onAction != null) {
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(WotaShape.level6))
                    .background(WotaColor.accent)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WotaColor.textHi,
                    maxLines = 1,
                )
            }
        }
    }
}
