package com.wotagei.cam.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.design.menuMotionParamsFor
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wotagei.cam.R
import com.wotagei.cam.core.RefLineType
import com.wotagei.cam.player.computeFrameScrubSparkles
import com.wotagei.cam.ui.design.EmberPalette
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.drawEmberFlameTailGlow
import com.wotagei.cam.ui.design.drawEmberFlameTailStreaks
import com.wotagei.cam.ui.design.drawEmberSparkles
import com.wotagei.cam.ui.design.isEmberSliderEnabled
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.theme.MonoStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 设置页中仅靠文字描述难以直观理解的配置项视觉演示清单。
 *
 * 每项均绑定点击矢量 `Icons.Outlined.Info` 后按需弹出的真实界面级预览弹窗，
 * 绝不在用户切换开关或修改配置值时自动弹出。
 */
enum class SettingVisualGuide(
    val title: String,
    val summary: String,
    val modeOptions: List<String> = emptyList(),
    val defaultMode: Int = 0
) {
    PREVIEW_POPUP(
        title = "预览小窗",
        summary = "开启以跟手小窗预览缩略帧；关闭则不弹小窗，主画面实时切帧并在底栏显示帧码。",
        modeOptions = listOf("小窗预览", "主画面直览"),
        defaultMode = 0
    ),
    ARC_MERGE_DEADBAND(
        title = "并入门槛",
        summary = "忽略低于阈值的亮度波动（0–32）：调小连贯但易带噪点，调大纯净但暗弧更保守。",
        modeOptions = listOf("低 4", "默认 12", "高 26"),
        defaultMode = 1
    ),
    RENDER_MODE(
        title = "默认渲染模式",
        summary = "GPU 支持降噪、残影、光晕、曲线与毛玻璃实时生效；DIRECT 跳过特效更省电。",
        modeOptions = listOf("GPU 特效", "DIRECT 直出"),
        defaultMode = 0
    ),
    MOTION_STYLE(
        title = "动画风格",
        summary = "液态 Q 弹带轻微回弹阻尼，流畅平滑直达，无动画立即切换零过渡。",
        modeOptions = listOf("液态", "流畅", "无动画"),
        defaultMode = 0
    ),
    BRIGHTEN_CAMERA(
        title = "启动自动亮屏",
        summary = "冷启首次进取景页先沿用系统亮度，等待设定秒数后 7 秒内平滑拉升至满亮。"
    ),
    BRIGHTEN_PLAYER(
        title = "起播时渐亮",
        summary = "内置播放器起播时按设定时长柔和渐亮至满亮，离开播放页自动恢复原亮度。"
    ),
    HUD_FROST_BLUR(
        title = "HUD 毛玻璃",
        summary = "仅 GPU 模式生效：开启透出实时模糊取景画面，关闭使用通透深墨底板。",
        modeOptions = listOf("开启毛玻璃", "关闭深墨"),
        defaultMode = 0
    ),
    SLIDER_CONTINUOUS(
        title = "滑杆连续微调",
        summary = "未勾选拖动磁吸至常用刻度；勾选关闭吸附，可无级精准停在任意数值。"
    ),
    DEFAULT_REFLINES(
        title = "参考线默认",
        summary = "实时预览当前已勾选的默认参考线在 16:9 取景画面上的构图叠画效果。"
    ),
    LEVEL_ATTITUDE(
        title = "水平与俯仰仪",
        summary = "取景器右上角实时显示横滚与俯仰倾角，回正 0° 高亮提示，可配震动盲操。"
    ),
    COMPARE_TICK(
        title = "同步检查节拍",
        summary = "双轨同步与循环交接的检查间隔：越小跟得越紧，越大越省电。",
        modeOptions = listOf("100ms 紧跟", "1000ms 省电"),
        defaultMode = 0
    ),
    ARC_WELD(
        title = "L3 弧焊缝",
        summary = "仅在高速挥棒的帧间 0.5~3px 细缝用前后高光微桥焊合，不改速度与曝光。",
        modeOptions = listOf("开启焊缝", "关闭原帧"),
        defaultMode = 0
    ),
    HUD_LAYOUT_EDITOR(
        title = "编辑控件位置",
        summary = "细网格独立拖拽不连坐，支持顶栏自定、设置锁位、底栏移位旋转与镜头磁吸。",
        modeOptions = listOf("细网格与锁钮", "底栏旋转磁吸"),
        defaultMode = 0
    )
}

/** 供 JVM 单测校验：所有 13 项需要视觉演示的设置入口清单。 */
internal fun allVisualGuides(): List<SettingVisualGuide> = SettingVisualGuide.entries

/**
 * 设置项右侧统一矢量 `Info` 图标按钮（使用 Material 矢量 [Icons.Outlined.Info]，绝不使用 emoji 字符）。
 *
 * 拥有独立点击热区并拦截事件，点击只弹出对应的真实界面预览演示，不误触所在行开关或弹层。
 */
@Composable
internal fun SettingInfoIconButton(
    guide: SettingVisualGuide,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val desc = "查看${guide.title}效果演示"
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .semantics { contentDescription = desc }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = Color(0xFF60A5FA).copy(alpha = 0.92f),
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * 统一的液态玻璃视觉效果预览弹窗：点击任意设置项的矢量 `Info` 图标按需打开。
 *
 * 顶栏采用单行合并紧凑式（标题 + 内嵌模式胶囊 + 关闭），底部说明极致精简，
 * 将绝大部分弹窗空间留给中央 226dp 真实界面级模拟主体。
 *
 * 动画全程使用 `withFrameMillis` 驱动纯浮点相位，不调用任何禁用布局/颜色动画 API，
 * 严守 `MotionHygieneTest` 与 60fps 流畅渲染。
 */
@Composable
internal fun SettingVisualGuideDialog(
    guide: SettingVisualGuide,
    currentRefLinesMask: Int,
    onDismiss: () -> Unit
) {
    val motion = LocalMotion.current
    val motionParams = remember(motion) { menuMotionParamsFor(motion) }
    val slidePx = with(LocalDensity.current) { motionParams.riseDp.dp.toPx() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalMotion provides motion) {
            val appear = remember(motion.mode, motionParams.animateEntrance) {
                Animatable(if (motionParams.animateEntrance) 0f else 1f)
            }
            LaunchedEffect(motion.mode, motionParams.animateEntrance) {
                if (motionParams.animateEntrance) {
                    appear.animateTo(1f, motion.float)
                } else {
                    appear.snapTo(1f)
                }
            }
            val shape = RoundedCornerShape(18.dp)
            var selectedMode by remember(guide) { mutableIntStateOf(guide.defaultMode) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f) }
                    .background(Color(0xFF04060A).copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            val p = appear.value
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * slidePx
                            val s = motionParams.initialScale + (1f - motionParams.initialScale) * p
                            scaleX = s
                            scaleY = s
                        }
                        .widthIn(min = 320.dp, max = 468.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .wotaGlass(
                        tier = WotaGlass.regular,
                        shape = shape,
                        tint = Color(0xFF0E131D),
                        tintAlpha = 0.94f,
                        borderColor = Color(0xFF93C5FD),
                        borderAlpha = 0.40f
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 单行合并式紧凑顶栏：标题 + 内嵌模式切换胶囊 + 关闭按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = Color(0xFF60A5FA),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = guide.title,
                        style = TextStyle(
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFFF8FAFC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (guide.modeOptions.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        InlineGuideModeTabs(
                            options = guide.modeOptions,
                            selected = selectedMode,
                            onSelect = { selectedMode = it }
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .semantics { contentDescription = "关闭效果预览" }
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                when (guide) {
                    SettingVisualGuide.PREVIEW_POPUP -> PreviewPopupSim(mode = selectedMode)
                    SettingVisualGuide.ARC_MERGE_DEADBAND -> ArcMergeDeadbandSim(mode = selectedMode)
                    SettingVisualGuide.RENDER_MODE -> RenderModeSim(mode = selectedMode)
                    SettingVisualGuide.MOTION_STYLE -> MotionStyleSim(mode = selectedMode)
                    SettingVisualGuide.BRIGHTEN_CAMERA -> BrightenSim(isCamera = true)
                    SettingVisualGuide.BRIGHTEN_PLAYER -> BrightenSim(isCamera = false)
                    SettingVisualGuide.HUD_FROST_BLUR -> HudFrostBlurSim(mode = selectedMode)
                    SettingVisualGuide.SLIDER_CONTINUOUS -> SliderContinuousSim()
                    SettingVisualGuide.DEFAULT_REFLINES -> DefaultRefLinesSim(currentRefLinesMask)
                    SettingVisualGuide.LEVEL_ATTITUDE -> LevelAttitudeSim()
                    SettingVisualGuide.COMPARE_TICK -> CompareTickSim(mode = selectedMode)
                    SettingVisualGuide.ARC_WELD -> ArcWeldSim(mode = selectedMode)
                    SettingVisualGuide.HUD_LAYOUT_EDITOR -> HudLayoutEditorSim(mode = selectedMode)
                }

                Text(
                    text = guide.summary,
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        lineHeight = 12.5.sp
                    ),
                    color = Color(0xFF94A3B8),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
        }
    }
}

/** 驱动模拟演示的 60fps 连续循环相位（0f..1f）。 */
@Composable
private fun rememberLoopPhase(periodMs: Long, key: Any = Unit): Float {
    var phase by remember(key) { mutableFloatStateOf(0f) }
    LaunchedEffect(key, periodMs) {
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            phase = (((now - start) % periodMs).toFloat() / periodMs.toFloat()).coerceIn(0f, 1f)
        }
    }
    return phase
}

/** 内嵌于顶栏右侧的紧凑胶囊模式切换器（总高 22dp）。 */
@Composable
private fun InlineGuideModeTabs(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val outerShape = RoundedCornerShape(8.dp)
    val itemShape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .clip(outerShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), outerShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val on = idx == selected
            Box(
                modifier = Modifier
                    .height(18.dp)
                    .clip(itemShape)
                    .background(if (on) Color(0xFF2563EB).copy(alpha = 0.42f) else Color.Transparent)
                    .border(
                        width = if (on) 0.75.dp else 0.dp,
                        color = if (on) Color(0xFF60A5FA).copy(alpha = 0.85f) else Color.Transparent,
                        shape = itemShape
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = TextStyle(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (on) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 226dp 真实界面预览视口：带圆角裁切与细腻外框。
 * 所有子场景均铺满真实摄影级底图（暗场舞台光轨或暮色取景画面）并叠放真实液态玻璃层。
 */
@Composable
private fun SimViewport(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val vpShape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(226.dp)
            .clip(vpShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF152340), Color(0xFF070C18))
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), vpShape)
    ) {
        content()
    }
}

/** 铺满视口 16:9 裁切的真实摄影底图，可附带实时缩放/平移（模拟取景运镜或帧推进）与暗度罩。 */
@Composable
private fun SimBackdrop(
    resId: Int,
    modifier: Modifier = Modifier,
    scale: Float = 1.04f,
    transX: Float = 0f,
    transY: Float = 0f,
    dimAlpha: Float = 0f,
    saturate: Float = 1f
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(resId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = transX
                    translationY = transY
                }
        )
        if (saturate < 0.99f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0C111E).copy(alpha = (1f - saturate) * 0.55f))
            )
        }
        if (dimAlpha > 0.005f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF03060D).copy(alpha = dimAlpha.coerceIn(0f, 0.92f)))
            )
        }
    }
}

// ------------------------------------------------------------------ 1. 预览小窗（真实播放器界面级还原）

@Composable
private fun PreviewPopupSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 3800L)
    val sweep = 0.5f - 0.5f * cos(phase * 2f * PI.toFloat()) // 0f..1f 平滑往返
    val frac = 0.16f + 0.68f * sweep
    val sec = 8 + (sweep * 4f).toInt()
    val frame = ((sweep * 99f).toInt() % 25)
    val frameIndex = 250 + (sweep * 135f).toInt()
    val tcShort = "00:${sec.toString().padStart(2, '0')}"
    val tcFrame = "$tcShort.${frame.toString().padStart(2, '0')}"
    val isPopupMode = mode == 0

    SimViewport {
        // 真实 Livehouse 暗场舞台底图：开启小窗时主画面微暗定格旧帧，关闭小窗时主画面全亮实时逐帧微动
        SimBackdrop(
            resId = R.drawable.guide_bg_stage,
            scale = if (isPopupMode) 1.06f else (1.07f + 0.10f * sweep),
            transX = if (isPopupMode) -12f + 8f * sin(phase * 2f * PI.toFloat()) else (sweep - 0.5f) * 64f,
            transY = if (isPopupMode) 2f * cos(phase * 2f * PI.toFloat()) else (sweep - 0.5f) * 10f,
            dimAlpha = if (isPopupMode) 0.50f else 0f,
            saturate = if (isPopupMode) 0.86f else 1f
        )

        // 1) 真实播放器顶部液态玻璃胶囊栏（仿 PlayerTopBar）
        GlassSurface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .height(27.dp),
            tier = WotaGlass.thin,
            corner = 13.dp,
            tint = Color(0xFF1E222E),
            alphaOverride = 0.56f,
            borderAlphaOverride = 0.26f,
            cornerOverride = 13.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = null,
                    tint = Color(0xFFF3F5F9),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "VID_20261228_2140.mp4",
                    style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFFF3F5F9),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = "25.0 fps",
                        style = MonoStyle.copy(fontSize = 7.5.sp, lineHeight = 9.sp),
                        color = Color(0xFFDCE7F7),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                    contentDescription = null,
                    tint = Color(0xFFDCE7F7).copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(5.dp))
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = Color(0xFFDCE7F7).copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        // 2) 关闭小窗态：主画面实时切帧的醒目亮蓝帧码浮标（与真机底栏/直览一致）
        if (!isPopupMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 39.dp, end = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0A1324).copy(alpha = 0.78f))
                    .border(0.75.dp, Color(0xFF60A5FA).copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "实时直览",
                    style = TextStyle(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF93C5FD)
                )
                Text(
                    text = tcFrame,
                    style = MonoStyle.copy(fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFFF0F9FF)
                )
                Text(
                    text = "#$frameIndex",
                    style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
                    color = Color(0xFF7DD3FC)
                )
            }
        }

        // 3) 开启小窗态：真实 FramePreviewOverlay 液态玻璃缩略帧浮窗，1:1 水平跟随进度点
        if (isPopupMode) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 37.dp, bottom = 42.dp, start = 12.dp, end = 12.dp)
            ) {
                val totalW = maxWidth.value
                val cardW = 138f
                val maxMove = (totalW - cardW).coerceAtLeast(0f)
                val cardLeft = (frac * maxMove).coerceIn(0f, maxMove)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = cardLeft.dp, y = 0.dp)
                        .width(cardW.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFF060A12).copy(alpha = 0.78f))
                        .border(0.5.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                        .wotaGlass(
                            tier = WotaGlass.regular,
                            shape = RoundedCornerShape(13.dp),
                            tint = Color(0xFF0A0E18),
                            tintAlpha = 0.62f,
                            borderColor = Color(0xFF60A5FA),
                            borderAlpha = 0.68f
                        )
                        .padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // 16:9 实时解码缩略帧画面（比主画面更亮、视角放大推进，清晰体现当前精确帧）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.Black)
                    ) {
                        SimBackdrop(
                            resId = R.drawable.guide_bg_stage,
                            scale = 1.65f + 0.24f * sweep,
                            transX = (sweep - 0.5f) * 185f,
                            transY = (sweep - 0.5f) * (-22f),
                            dimAlpha = 0f
                        )
                        // 缩略帧内随帧推进的实时高光粒子（清晰体现目标帧与小窗比主画面更亮锐）
                        Canvas(Modifier.fillMaxSize()) {
                            val hx = size.width * (0.28f + 0.44f * sweep)
                            val hy = size.height * (0.44f - 0.08f * sin(sweep * PI.toFloat()))
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(Color(0xFFE0F2FE).copy(alpha = 0.55f), Color(0xFF38BDF8).copy(alpha = 0.24f), Color.Transparent),
                                    center = Offset(hx, hy),
                                    radius = 22f
                                ),
                                radius = 22f,
                                center = Offset(hx, hy)
                            )
                            drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.4f, center = Offset(hx, hy))
                        }
                        // 右上角真机同款蓝色「逐帧」角标（留足内边距不贴边）
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF2563EB).copy(alpha = 0.84f))
                                .border(0.5.dp, Color(0xFF93C5FD).copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "逐帧",
                                style = TextStyle(fontSize = 7.5.sp, lineHeight = 9.sp, fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    // 底部帧时间码 + 帧序号行（与 PlayerScreen.kt FramePreviewOverlay 布局一致）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 3.dp, vertical = 0.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tcFrame,
                            style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8FAFC),
                            maxLines = 1
                        )
                        Text(
                            text = "#$frameIndex",
                            style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.Medium),
                            color = Color(0xFF93C5FD),
                            maxLines = 1
                        )
                    }
                }
                // 小窗正下方指向底栏进度点的淡蓝微光牵引线与小三角指针
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (cardLeft + cardW / 2f - 10f).dp, y = 2.dp)
                        .size(width = 20.dp, height = 18.dp)
                ) {
                    val cx = size.width / 2f
                    drawLine(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF7DD3FC).copy(alpha = 0.10f), Color(0xFF60A5FA).copy(alpha = 0.85f))
                        ),
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height - 5.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val tri = Path().apply {
                        val ty = size.height - 5.dp.toPx()
                        moveTo(cx, size.height)
                        lineTo(cx - 3.6.dp.toPx(), ty)
                        lineTo(cx + 3.6.dp.toPx(), ty)
                        close()
                    }
                    drawPath(tri, Color(0xFF93C5FD).copy(alpha = 0.92f))
                }
            }
        }

        // 4) 底部真实播放器控制栏：液态玻璃 ProgressCard + 运输三键播放控制组
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProgressCardSim(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
                frac = frac,
                visualPhase = phase,
                leftTimecode = if (isPopupMode) tcShort else tcFrame,
                rightTimecode = "00:24",
                isFrameScrub = true,
                showFrameTimecode = !isPopupMode
            )

            // 真实运输三键组：步退 / 播放暂停（白亮实心圆）/ 步进
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = CircleShape,
                            tint = Color(0xFF26262E),
                            tintAlpha = 0.58f,
                            borderAlpha = 0.34f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SkipPrevious,
                        contentDescription = null,
                        tint = Color(0xFFFAFAFC),
                        modifier = Modifier.size(13.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.96f),
                                1.0f to Color(0xFFE4E4EC).copy(alpha = 0.90f)
                            )
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = Color(0xFF0C1220),
                        modifier = Modifier.size(15.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = CircleShape,
                            tint = Color(0xFF26262E),
                            tintAlpha = 0.58f,
                            borderAlpha = 0.34f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SkipNext,
                        contentDescription = null,
                        tint = Color(0xFFFAFAFC),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/**
 * 与真实 `PlayerScreen.kt` 1:1 风格的液态玻璃进度卡片段：
 * 支持普通白轨 / 帧步进亮蓝渐变轨 + 淡蓝外晕 + 冰白蓝边晶珠 + 6 颗微小蓝色星闪。
 */
@Composable
private fun ProgressCardSim(
    modifier: Modifier = Modifier,
    frac: Float,
    visualPhase: Float,
    leftTimecode: String,
    rightTimecode: String,
    isFrameScrub: Boolean,
    showFrameTimecode: Boolean
) {
    GlassSurface(
        modifier = modifier,
        tier = WotaGlass.regular,
        corner = 17.dp,
        tint = Color(0xFF26262E),
        alphaOverride = 0.56f,
        borderAlphaOverride = if (isFrameScrub) 0.62f else 0.30f,
        borderColor = if (isFrameScrub) Color(0xFF60A5FA) else Color.White,
        cornerOverride = 17.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftTimecode,
                style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.Medium),
                color = if (showFrameTimecode) Color(0xFF93C5FD) else Color(0xFFF3F5F9),
                maxLines = 1
            )
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .padding(horizontal = 8.dp)
            ) {
                val cy = size.height / 2f
                val w = size.width
                val f = frac.coerceIn(0f, 1f)
                val trackW = 3.2.dp.toPx()
                val startX = trackW / 2f
                val endX = (w - trackW / 2f).coerceAtLeast(startX)

                // 基础轨道
                drawLine(
                    color = if (isFrameScrub) Color(0xFF38BDF8).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.20f),
                    start = Offset(startX, cy),
                    end = Offset(endX, cy),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )
                val fillX = (w * f).coerceIn(startX, endX)
                if (isFrameScrub) {
                    // 亮蓝渐进度条 + 淡蓝外晕
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = 0.28f),
                        start = Offset(startX, cy),
                        end = Offset(fillX, cy),
                        strokeWidth = trackW + 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF2563EB), Color(0xFF38BDF8), Color(0xFF7DD3FC)),
                            startX = startX,
                            endX = fillX.coerceAtLeast(startX + 1f)
                        ),
                        start = Offset(startX, cy),
                        end = Offset(fillX, cy),
                        strokeWidth = trackW,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawLine(
                        color = Color(0xFFF5F5F7),
                        start = Offset(startX, cy),
                        end = Offset(fillX, cy),
                        strokeWidth = trackW,
                        cap = StrokeCap.Round
                    )
                }

                val thumbR = 4.6.dp.toPx()
                val tc = Offset((w * f).coerceIn(startX, endX), cy)
                if (isFrameScrub) {
                    val pulse = 0.5f + 0.5f * sin(visualPhase * 2f * PI.toFloat())
                    // 冰白蓝边晶珠
                    drawCircle(Color(0xFF38BDF8).copy(alpha = 0.22f + 0.12f * pulse), radius = thumbR * 1.75f, center = tc)
                    drawCircle(Color(0xFF60A5FA).copy(alpha = 0.46f + 0.14f * pulse), radius = thumbR * 1.32f, center = tc)
                    drawCircle(Color(0xFFF0F9FF), radius = thumbR * 0.92f, center = tc)
                    drawCircle(Color(0xFF60A5FA), radius = thumbR * 0.92f, center = tc, style = Stroke(width = 1.dp.toPx()))
                    // 复用真实 computeFrameScrubSparkles 绘制微小蓝色星闪与荧光微尘
                    val dpScale = this.density * 0.85f
                    val glowColors = listOf(Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0xFF38BDF8))
                    val minBx = 2.dp.toPx()
                    val maxBx = (w - minBx).coerceAtLeast(minBx)
                    val minBy = cy - 14.dp.toPx()
                    val maxBy = cy + 14.dp.toPx()
                    for (sp in computeFrameScrubSparkles(visualPhase)) {
                        val sx = (tc.x + sp.dxDp * dpScale).coerceIn(minBx, maxBx)
                        val sy = (tc.y + sp.dyDp * dpScale).coerceIn(minBy, maxBy)
                        val spCenter = Offset(sx, sy)
                        val rPx = sp.radiusDp * dpScale * 0.72f
                        val spCol = glowColors[sp.tintTier.coerceIn(0, glowColors.lastIndex)]
                        if (sp.isStar) {
                            drawCircle(Color(0xFF38BDF8).copy(alpha = sp.alpha * 0.24f), radius = rPx * 1.3f, center = spCenter)
                            val inner = rPx * 0.28f
                            val starPath = Path().apply {
                                moveTo(sx, sy - rPx)
                                lineTo(sx + inner, sy - inner)
                                lineTo(sx + rPx, sy)
                                lineTo(sx + inner, sy + inner)
                                lineTo(sx, sy + rPx)
                                lineTo(sx - inner, sy + inner)
                                lineTo(sx - rPx, sy)
                                lineTo(sx - inner, sy - inner)
                                close()
                            }
                            drawPath(starPath, spCol.copy(alpha = sp.alpha))
                            drawCircle(Color.White.copy(alpha = sp.alpha * 0.85f), radius = (rPx * 0.30f).coerceAtLeast(0.8f), center = spCenter)
                        } else {
                            drawCircle(Color(0xFF38BDF8).copy(alpha = sp.alpha * 0.22f), radius = rPx * 1.8f, center = spCenter)
                            drawCircle(spCol.copy(alpha = sp.alpha * 0.88f), radius = rPx, center = spCenter)
                        }
                    }
                } else {
                    drawCircle(Color.White.copy(alpha = 0.26f), radius = thumbR * 1.48f, center = tc)
                    drawCircle(Color(0xFFFAFAFC), radius = thumbR * 0.92f, center = tc)
                }
            }
            Text(
                text = rightTimecode,
                style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.Medium),
                color = Color(0xFF9AA5B6),
                maxLines = 1
            )
        }
    }
}

// ------------------------------------------------------------------ 2. 并入门槛

/** 在真实暗场舞台底图上绘制与主弧一致的多层柔光发光光弧（支持按段绘制以展示自然截断）。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNaturalGlowArc(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    startDeg: Float,
    sweepDeg: Float,
    intensity: Float = 1f,
    cap: StrokeCap = StrokeCap.Round
) {
    if (sweepDeg <= 0f) return
    val tl = Offset(cx - rx, cy - ry)
    val sz = Size(rx * 2f, ry * 2f)
    drawArc(
        color = Color(0xFF2563EB).copy(alpha = 0.17f * intensity),
        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
        topLeft = tl, size = sz, style = Stroke(width = 26.dp.toPx(), cap = cap)
    )
    drawArc(
        color = Color(0xFF38BDF8).copy(alpha = 0.34f * intensity),
        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
        topLeft = tl, size = sz, style = Stroke(width = 13.dp.toPx(), cap = cap)
    )
    drawArc(
        color = Color(0xFF7DD3FC).copy(alpha = 0.86f * intensity),
        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
        topLeft = tl, size = sz, style = Stroke(width = 6.2.dp.toPx(), cap = cap)
    )
    drawArc(
        color = Color(0xFFF0F9FF).copy(alpha = 0.96f * intensity),
        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
        topLeft = tl, size = sz, style = Stroke(width = 2.6.dp.toPx(), cap = cap)
    )
}

@Composable
private fun ArcMergeDeadbandSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 2400L)
    val breathe = 0.95f + 0.05f * sin(phase * 2f * PI.toFloat())
    SimViewport {
        // 使用不含固定主光弧的纯净暗场舞台底图，实时绘制光弧以便高门槛自然分段截断、零黑块穿帮
        SimBackdrop(
            resId = R.drawable.guide_bg_stage_clean,
            scale = 1.05f,
            transX = sin(phase * 2f * PI.toFloat()) * 6f,
            dimAlpha = 0.04f
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.60f
            val cy = h * 0.45f
            val rx = w * 0.255f
            val ry = h * 0.305f

            if (mode == 2) {
                // 高门槛（26）：低于阈值的暗弧段连同外光晕一起自然截断，完整透出纯净舞台夜景
                drawNaturalGlowArc(cx, cy, rx, ry, startDeg = -162f, sweepDeg = 34f, intensity = 0.96f)
                drawNaturalGlowArc(cx, cy, rx, ry, startDeg = -106f, sweepDeg = 22f, intensity = 0.88f)
                drawNaturalGlowArc(cx, cy, rx, ry, startDeg = -54f, sweepDeg = 28f, intensity = 0.92f)
                // 副弧在右段保留一段短弧
                val scx = w * 0.54f
                val scy = h * 0.49f
                val srx = w * 0.205f
                val sry = h * 0.215f
                val stl = Offset(scx - srx, scy - sry)
                val ssz = Size(srx * 2f, sry * 2f)
                drawArc(
                    color = Color(0xFF818CF8).copy(alpha = 0.34f),
                    startAngle = -62f, sweepAngle = 28f, useCenter = false,
                    topLeft = stl, size = ssz, style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFFE0F2FE).copy(alpha = 0.62f),
                    startAngle = -62f, sweepAngle = 28f, useCenter = false,
                    topLeft = stl, size = ssz, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                // 默认 12 / 低 4：主弧与淡紫副弧完整连续流畅
                val scx = w * 0.54f
                val scy = h * 0.49f
                val srx = w * 0.205f
                val sry = h * 0.215f
                val stl = Offset(scx - srx, scy - sry)
                val ssz = Size(srx * 2f, sry * 2f)
                drawArc(
                    color = Color(0xFF6366F1).copy(alpha = 0.24f),
                    startAngle = -148f, sweepAngle = 118f, useCenter = false,
                    topLeft = stl, size = ssz, style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFFA78BFA).copy(alpha = 0.72f * breathe),
                    startAngle = -148f, sweepAngle = 118f, useCenter = false,
                    topLeft = stl, size = ssz, style = Stroke(width = 4.8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFFF0E7FF).copy(alpha = 0.92f * breathe),
                    startAngle = -148f, sweepAngle = 118f, useCenter = false,
                    topLeft = stl, size = ssz, style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                )
                drawNaturalGlowArc(cx, cy, rx, ry, startDeg = -162f, sweepDeg = 146f, intensity = breathe)
            }

            // 低门槛（4）大量自然暗部噪点；默认 12 仅数颗微弱星尘；高门槛 26 纯净无噪点
            val noiseCount = when (mode) {
                0 -> 82
                1 -> 7
                else -> 0
            }
            val seedShift = (phase * 10f).toInt()
            for (i in 0 until noiseCount) {
                val fx = abs(sin((i + 1) * 12.9898f + seedShift * 1.73f)) * 43758.5453f
                val fy = abs(sin((i + 1) * 78.233f + seedShift * 2.19f)) * 43758.5453f
                val nx = (fx - fx.toInt()) * w
                val ny = 22f + (fy - fy.toInt()) * (h - 52f)
                val r = if (mode == 0) (1.2f + ((i * 7) % 5) * 0.25f).dp.toPx() else 1.0.dp.toPx()
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = if (mode == 0) 0.58f else 0.28f),
                    radius = r,
                    center = Offset(nx, ny)
                )
            }
        }
        // 左上角真实参数读数胶囊
        val thresholdText = when (mode) {
            0 -> "门槛 4 · 暗噪并入"
            1 -> "门槛 12 · 纯净连贯"
            else -> "门槛 26 · 暗弧截断"
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = RoundedCornerShape(7.dp),
                    tint = Color(0xFF0C1220),
                    tintAlpha = 0.70f,
                    borderColor = if (mode == 1) Color(0xFF34D399) else if (mode == 0) Color(0xFFF59E0B) else Color(0xFFF43F5E),
                    borderAlpha = 0.65f
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = thresholdText,
                style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold),
                color = Color(0xFFF8FAFC)
            )
        }
        val tag = when (mode) {
            0 -> "门槛过低：光弧最全，但暗部噪点一起被并入"
            1 -> "推荐 12：光弧连贯平滑，暗部背景保持纯净"
            else -> "门槛偏高：零噪点，但暗光弧尾段容易出现断口"
        }
        SimCornerBadge(tag, Modifier.align(Alignment.BottomStart))
    }
}

// ------------------------------------------------------------------ 3. 默认渲染模式

@Composable
private fun RenderModeSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 3200L)
    val sweep = 0.5f - 0.5f * cos(phase * 2f * PI.toFloat())
    val isGpu = mode == 0
    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_stage,
            scale = 1.05f + (if (isGpu) 0.02f * sweep else 0f),
            transX = if (isGpu) (sweep - 0.5f) * 12f else 0f,
            dimAlpha = if (isGpu) 0f else 0.12f,
            saturate = if (isGpu) 1f else 0.70f
        )
        if (isGpu) {
            // GPU 实时特效：柔顺光晕叠加 + 多重动态残影弧（无孤立灰斑）
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                for (t in 3 downTo 1) {
                    val r = h * (0.29f + t * 0.016f)
                    drawArc(
                        color = Color(0xFF60A5FA).copy(alpha = 0.14f * (4 - t) / 3f),
                        startAngle = -152f + sweep * 26f - t * 7f,
                        sweepAngle = 98f,
                        useCenter = false,
                        topLeft = Offset(w * 0.56f - r, h * 0.44f - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = (5.5f - t * 0.8f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
        // 右侧真实录制页特效按钮列（像真机右 Dock：降噪/残影/光晕/曲线/毛玻璃）
        val fxItems = listOf("降噪", "残影", "光晕", "曲线", "毛玻璃")
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            fxItems.forEach { label ->
                val active = isGpu
                val pillShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .size(width = 42.dp, height = 26.dp)
                        .clip(pillShape)
                        .background(
                            if (active) Color(0xFF192744).copy(alpha = 0.78f)
                            else Color(0xFF10131C).copy(alpha = 0.72f)
                        )
                        .border(
                            width = 0.7.dp,
                            color = if (active) Color(0xFF60A5FA).copy(alpha = 0.85f)
                            else Color.White.copy(alpha = 0.16f),
                            shape = pillShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = TextStyle(
                            fontSize = 7.5.sp,
                            lineHeight = 9.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (active) Color(0xFFE0F2FE) else Color(0xFF64748B),
                        maxLines = 1
                    )
                }
            }
        }
        // 左上角状态胶囊
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = RoundedCornerShape(7.dp),
                    tint = Color(0xFF0C1220),
                    tintAlpha = 0.68f,
                    borderColor = if (isGpu) Color(0xFF60A5FA) else Color(0xFF94A3B8),
                    borderAlpha = 0.62f
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = if (isGpu) "GPU 特效实时渲染" else "DIRECT 原片直出 · 零着色开销",
                style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold),
                color = if (isGpu) Color(0xFF93C5FD) else Color(0xFFCBD5E1)
            )
        }
        SimCornerBadge(
            if (isGpu) "GPU：残影 / 光晕 / 曲线 / 毛玻璃 / 降噪全部可用" else "DIRECT：跳过着色器最省电，特效按钮灰显不可用",
            Modifier.align(Alignment.BottomStart)
        )
    }
}

// ------------------------------------------------------------------ 4. 动画风格

@Composable
private fun MotionStyleSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 2100L, key = mode)
    val forward = phase < 0.5f
    val localT = if (forward) phase * 2f else (phase - 0.5f) * 2f
    val progress = when (mode) {
        0 -> { // 阻尼弹簧过冲（液态 Q 弹）
            val t = (localT * 1.35f).coerceIn(0f, 1f)
            val spring = 1f - exp(-5.0f * t) * cos(11.5f * t)
            if (forward) spring else 1f - spring
        }
        1 -> { // 平滑 S 型缓动（流畅）
            val t = (localT * 1.45f).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            if (forward) smooth else 1f - smooth
        }
        else -> { // 无动画瞬间跳变
            if (forward) 1f else 0f
        }
    }
    val stretch = if (mode == 0) 1f + 0.16f * sin(localT.coerceAtMost(1f) * PI.toFloat()) else 1f
    val cardScale = (0.90f + 0.10f * progress).coerceIn(0.86f, 1.08f)
    val cardAlpha = if (mode == 2) (if (forward) 1f else 0.42f) else (0.82f + 0.18f * progress).coerceIn(0f, 1f)

    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_viewfinder,
            scale = 1.06f,
            dimAlpha = 0.24f
        )

        // 上方：真实设置页液态玻璃分段切换胶囊，胶囊滑块实时按当前动画风格滑移
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 26.dp)
                .fillMaxWidth(0.72f)
                .height(34.dp)
                .wotaGlass(
                    tier = WotaGlass.regular,
                    shape = RoundedCornerShape(17.dp),
                    tint = Color(0xFF131826),
                    tintAlpha = 0.72f,
                    borderColor = Color.White,
                    borderAlpha = 0.24f
                )
                .padding(3.dp)
        ) {
            val labels = listOf("液态动效", "流畅平滑", "无动画")
            // 高亮滑块与当前选中模式列严格对齐：0=左列液态、1=中列流畅、2=右列无动画
            val activeCol = when (mode) {
                0 -> 0
                1 -> 1
                else -> if (forward) 0 else 2
            }
            val moveFrac = when (activeCol) {
                0 -> 0f
                1 -> 0.5f
                else -> 1f
            }
            // 滑块置于文字底层，避免拉长时压字
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val pillW = maxWidth * 0.32f
                val span = (maxWidth - pillW).coerceAtLeast(0.dp)
                val dynamicStretch = when (mode) {
                    0 -> stretch
                    1 -> 1f + 0.05f * sin(localT * PI.toFloat())
                    else -> 1f
                }
                val centerOffset = (span * moveFrac) - pillW * ((dynamicStretch - 1f) * 0.5f)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = centerOffset)
                        .width(pillW * dynamicStretch)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF2563EB).copy(alpha = 0.64f), Color(0xFF60A5FA).copy(alpha = 0.46f))
                            )
                        )
                        .border(0.85.dp, Color(0xFFBAE6FD).copy(alpha = 0.88f), RoundedCornerShape(14.dp))
                )
            }
            // 顶层三段文字标签
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                labels.forEachIndexed { i, text ->
                    val highlighted = i == activeCol
                    Text(
                        text = text,
                        style = TextStyle(
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (highlighted) Color(0xFFF8FAFC) else Color(0xFFCBD5E1).copy(alpha = 0.72f),
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        // 中央：真实液态玻璃「高级参数卡」随动效平滑移入/缩放弹入
        GlassSurface(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 12.dp, bottom = 26.dp)
                .fillMaxWidth(0.60f)
                .height(82.dp)
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = cardAlpha
                },
            tier = WotaGlass.regular,
            corner = 14.dp,
            tint = Color(0xFF101726),
            alphaOverride = 0.64f,
            borderAlphaOverride = 0.40f,
            borderColor = Color(0xFF93C5FD),
            cornerOverride = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "控制面板 · 参数弹层",
                        style = TextStyle(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFF8FAFC)
                    )
                    Text(
                        text = when (mode) {
                            0 -> "液态 Q 弹"
                            1 -> "流畅直达"
                            else -> "无动画"
                        },
                        style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF7DD3FC)
                    )
                }
                // 卡片内真实分段条
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("参考线", "防抖", "码率").forEachIndexed { i, tag ->
                        val on = (i == 0 && forward) || (i == 1 && !forward)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (on) Color(0xFF2563EB).copy(alpha = 0.44f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .border(
                                    0.7.dp,
                                    if (on) Color(0xFF60A5FA).copy(alpha = 0.80f)
                                    else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(7.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tag,
                                style = TextStyle(
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (on) Color(0xFFF8FAFC) else Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        SimCornerBadge(
            when (mode) {
                0 -> "液态 Q 弹：位移带弹性拉伸与轻度过冲回弹"
                1 -> "流畅：柔和 S 曲线直达目标，无过冲"
                else -> "无动画：状态立即切换，适合极致省电"
            },
            Modifier.align(Alignment.BottomStart)
        )
    }
}

// ------------------------------------------------------------------ 5 & 6. 亮度渐亮

@Composable
private fun BrightenSim(isCamera: Boolean) {
    val phase = rememberLoopPhase(periodMs = 3600L)
    val delayEnd = if (isCamera) 0.30f else 0.14f
    val rampEnd = if (isCamera) 0.84f else 0.66f
    val brightness = when {
        phase < delayEnd -> 0.32f
        phase < rampEnd -> 0.32f + 0.68f * ((phase - delayEnd) / (rampEnd - delayEnd))
        else -> 1f
    }
    val pct = (brightness * 100f).roundToInt()
    val stage = when {
        phase < delayEnd -> if (isCamera) "延迟等待（跟随系统）" else "刚进入起播"
        phase < rampEnd -> "平滑渐亮中…"
        else -> "已达满亮"
    }
    val dimOverlay = (1f - brightness) * 0.88f

    SimViewport {
        // 真实取景/舞台画面随屏幕亮度从微暗平滑提亮至满亮
        SimBackdrop(
            resId = if (isCamera) R.drawable.guide_bg_viewfinder else R.drawable.guide_bg_stage,
            scale = 1.05f + 0.02f * phase,
            dimAlpha = dimOverlay
        )

        // 左上角真实取景/播放信息微标
        if (isCamera) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(7.dp),
                        tint = Color(0xFF0B101C),
                        tintAlpha = 0.64f,
                        borderAlpha = 0.22f
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "1920×1080 · 25p",
                    style = MonoStyle.copy(fontSize = 8.sp, lineHeight = 10.sp),
                    color = Color(0xFFE2E8F0)
                )
            }
        }

        // 底部真实液态玻璃屏幕亮度曲线卡（大号实时百分比 + 7s 渐亮曲线）
        GlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .height(50.dp),
            tier = WotaGlass.regular,
            corner = 13.dp,
            tint = Color(0xFF111826),
            alphaOverride = 0.68f,
            borderAlphaOverride = 0.34f,
            cornerOverride = 13.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text(
                        text = "屏幕亮度",
                        style = TextStyle(fontSize = 8.sp, lineHeight = 10.sp),
                        color = Color(0xFF94A3B8)
                    )
                    Text(
                        text = "$pct%",
                        style = MonoStyle.copy(fontSize = 13.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold),
                        color = if (pct >= 95) Color(0xFF34D399) else Color(0xFF93C5FD)
                    )
                }
                // 真实亮度过渡曲线
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padX = 4f
                    val topY = 4f
                    val botY = h - 4f
                    val cw = w - padX * 2f
                    val xDelay = padX + cw * delayEnd
                    val xRamp = padX + cw * rampEnd
                    val yLow = botY - (botY - topY) * 0.32f

                    // 底层网格微线
                    drawLine(Color.White.copy(alpha = 0.10f), Offset(padX, topY), Offset(padX + cw, topY), strokeWidth = 1f)
                    drawLine(Color.White.copy(alpha = 0.08f), Offset(padX, yLow), Offset(padX + cw, yLow), strokeWidth = 1f)

                    val curve = Path().apply {
                        moveTo(padX, yLow)
                        lineTo(xDelay, yLow)
                        lineTo(xRamp, topY)
                        lineTo(padX + cw, topY)
                    }
                    drawPath(curve, Color.White.copy(alpha = 0.36f), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                    val curX = padX + cw * phase
                    val curY = botY - (botY - topY) * brightness
                    drawLine(Color(0xFF60A5FA).copy(alpha = 0.50f), Offset(curX, botY), Offset(curX, curY), strokeWidth = 1.4f)
                    drawCircle(Color(0xFF60A5FA).copy(alpha = 0.35f), radius = 8f, center = Offset(curX, curY))
                    drawCircle(Color(0xFFF8FAFC), radius = 3.8f, center = Offset(curX, curY))
                }
                Text(
                    text = if (isCamera) "7s 渐亮" else "起播渐亮",
                    style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF7DD3FC)
                )
            }
        }

        SimCornerBadge("$stage · $pct%", Modifier.align(Alignment.TopEnd))
    }
}

// ------------------------------------------------------------------ 7. HUD 毛玻璃背板

@Composable
private fun HudFrostBlurSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 3800L)
    val drift = sin(phase * 2f * PI.toFloat()) * 18f
    val isFrost = mode == 0

    SimViewport {
        // 真实取景画面底图
        SimBackdrop(
            resId = R.drawable.guide_bg_viewfinder,
            scale = 1.08f,
            transX = drift * 0.5f,
            dimAlpha = 0.06f
        )
        // 画面背后流动的舞台/霓虹色光团（开启毛玻璃时经真实高斯模糊弥散，透出柔和折射色晕）
        Canvas(
            Modifier
                .fillMaxSize()
                .then(if (isFrost) Modifier.blur(12.dp) else Modifier)
        ) {
            val w = size.width
            val h = size.height
            val c1x = w * 0.42f + drift
            val c1y = h * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF38BDF8).copy(alpha = 0.88f), Color(0xFF38BDF8).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(c1x, c1y),
                    radius = w * 0.34f
                ),
                radius = w * 0.34f,
                center = Offset(c1x, c1y)
            )
            val c2x = w * 0.60f - drift
            val c2y = h * 0.74f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFB7185).copy(alpha = 0.86f), Color(0xFFFB7185).copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(c2x, c2y),
                    radius = w * 0.32f
                ),
                radius = w * 0.32f,
                center = Offset(c2x, c2y)
            )
            val c3x = w * 0.50f + drift * 0.4f
            val c3y = h * 0.82f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFBBF24).copy(alpha = 0.72f), Color.Transparent),
                    center = Offset(c3x, c3y),
                    radius = w * 0.28f
                ),
                radius = w * 0.28f,
                center = Offset(c3x, c3y)
            )
        }

        // 左上角取景遥测微标
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = RoundedCornerShape(7.dp),
                    tint = Color(0xFF0B101C),
                    tintAlpha = 0.64f,
                    borderAlpha = 0.22f
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "1920×1080 · 25p",
                style = MonoStyle.copy(fontSize = 8.sp, lineHeight = 10.sp),
                color = Color(0xFFE2E8F0)
            )
        }

        // 底部真实录制页三键液态玻璃 Dock（左相册 / 中红心快门 / 右参数）
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
                .height(50.dp)
                .wotaGlass(
                    tier = WotaGlass.thick,
                    shape = RoundedCornerShape(25.dp),
                    tint = if (isFrost) Color(0xFF2B364D) else Color(0xFF070A11),
                    tintAlpha = if (isFrost) 0.28f else 0.95f,
                    borderColor = Color.White,
                    borderAlpha = if (isFrost) 0.54f else 0.20f
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isFrost) {
                // 毛玻璃态：叠一层霜面折射柔光，鲜明透出背后青/粉/金漂移灯辉
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF7DD3FC).copy(alpha = 0.28f),
                                    Color.White.copy(alpha = 0.18f),
                                    Color(0xFFFDA4AF).copy(alpha = 0.28f)
                                )
                            )
                        )
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 左：相册缩略图玻璃圆钮
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF1D2D4E), Color(0xFF3B2A54)))
                        )
                        .border(0.9.dp, Color.White.copy(alpha = 0.36f), RoundedCornerShape(9.dp))
                )
                // 中：经典白环红心录制快门
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(2.2.dp, Color.White.copy(alpha = 0.94f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                    )
                }
                // 右：参数控制玻璃圆钮
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isFrost) 0.14f else 0.08f))
                        .border(0.85.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = Color(0xFFF8FAFC),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        SimCornerBadge(
            if (isFrost) "开启毛玻璃：实时模糊透出背后冷暖光影" else "关闭深墨：高对比稳定底板，不随背景色偏",
            Modifier.align(Alignment.TopEnd)
        )
    }
}

// ------------------------------------------------------------------ 8. 滑杆连续微调

@Composable
private fun SliderContinuousSim() {
    val emberEnabled = isEmberSliderEnabled()
    val phase = rememberLoopPhase(periodMs = 3600L)
    val sweep = 0.5f - 0.5f * cos(phase * 2f * PI.toFloat())
    val stops = listOf(0f, 0.333f, 0.666f, 1f)
    val snapped = stops.minByOrNull { abs(it - sweep) } ?: 0f
    val snapVal = 1.0f + snapped * 2.5f
    val contVal = 1.0f + sweep * 2.5f

    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_viewfinder,
            scale = 1.04f + 0.02f * sweep,
            dimAlpha = 0.22f
        )

        // 左上角真实大号变焦读数胶囊（类似真机录制页参数浮窗）
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .wotaGlass(
                        tier = WotaGlass.regular,
                        shape = RoundedCornerShape(10.dp),
                        tint = Color(0xFF101828),
                        tintAlpha = 0.68f,
                        borderColor = Color(0xFF60A5FA),
                        borderAlpha = 0.65f
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = String.format(java.util.Locale.US, "连续 %.2f×", contVal),
                    style = MonoStyle.copy(fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFFE0F2FE)
                )
            }
            Box(
                modifier = Modifier
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(8.dp),
                        tint = Color(0xFF10131D),
                        tintAlpha = 0.64f,
                        borderAlpha = 0.22f
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = String.format(java.util.Locale.US, "未勾选吸附 %.1f×", snapVal),
                    style = MonoStyle.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        // 右侧真实录制页变焦液态玻璃滑杆卡（上：磁吸刻度轨 / 下：连续无级轨）
        GlassSurface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, top = 20.dp)
                .width(188.dp)
                .height(132.dp),
            tier = WotaGlass.regular,
            corner = 14.dp,
            tint = Color(0xFF141A28),
            alphaOverride = 0.68f,
            borderAlphaOverride = 0.36f,
            borderColor = Color(0xFF93C5FD),
            cornerOverride = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("变焦倍增滑杆", style = TextStyle(fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFFF8FAFC))
                    Text("0.5×–3.5×", style = MonoStyle.copy(fontSize = 8.sp, lineHeight = 10.sp), color = Color(0xFF94A3B8))
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                ) {
                    val w = size.width
                    val x0 = 4.dp.toPx()
                    val x1 = w - 4.dp.toPx()
                    val span = x1 - x0
                    // 上轨：默认刻度吸附
                    val y1 = size.height * 0.27f
                    drawLine(Color.White.copy(alpha = 0.20f), Offset(x0, y1), Offset(x1, y1), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    stops.forEach { s ->
                        val sx = x0 + span * s
                        drawCircle(Color.White.copy(alpha = 0.65f), radius = 2.6.dp.toPx(), center = Offset(sx, y1))
                    }
                    val t1 = x0 + span * snapped
                    drawLine(Color(0xFFCBD5E1), Offset(x0, y1), Offset(t1, y1), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(Color.White.copy(alpha = 0.28f), radius = 8.dp.toPx(), center = Offset(t1, y1))
                    drawCircle(Color.White, radius = 5.5.dp.toPx(), center = Offset(t1, y1))

                    // 下轨：连续微调（开启动效时展示燃薪暗红→暖橙 + 短焰尾 + 微弱炭烬火星；无动画档恢复原版亮蓝滑轨）
                    val y2 = size.height * 0.74f
                    drawLine(Color.White.copy(alpha = 0.20f), Offset(x0, y2), Offset(x1, y2), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    val t2 = x0 + span * sweep
                    if (!emberEnabled) {
                        drawLine(Color(0xFF60A5FA), Offset(x0, y2), Offset(t2, y2), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(Color(0xFF60A5FA).copy(alpha = 0.30f), radius = 8.5.dp.toPx(), center = Offset(t2, y2))
                        drawCircle(Color(0xFFE0F2FE), radius = 5.5.dp.toPx(), center = Offset(t2, y2))
                    } else {
                        val heat = 0.58f + 0.42f * (0.5f + 0.5f * sin(phase * 6f * PI.toFloat()))
                        // sweep = 0.5 - 0.5 cos(2π·phase) 的真实瞬时速度正比于 sin(2π·phase)：两端折返停顿时短焰尾自然收短归零
                        val vel = sin(phase * 2f * PI.toFloat())
                        val dragDir = if (vel >= 0f) 1f else -1f
                        val tailEnergy = kotlin.math.abs(vel).coerceIn(0f, 1f)
                        drawLine(
                            color = EmberPalette.glowColor(alpha = 0.24f * heat),
                            start = Offset(x0, y2),
                            end = Offset(t2, y2),
                            strokeWidth = 6.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(
                                EmberPalette.trackColors(heat),
                                startX = x0,
                                endX = t2.coerceAtLeast(x0 + 1f)
                            ),
                            start = Offset(x0, y2),
                            end = Offset(t2, y2),
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawEmberFlameTailGlow(
                            thumbCenter = Offset(t2, y2),
                            startX = x0,
                            endX = x1,
                            trackHeightPx = 3.5.dp.toPx(),
                            thumbRadiusPx = 5.5.dp.toPx(),
                            heat = heat,
                            tailEnergy = tailEnergy,
                            phase = phase,
                            dragDir = dragDir,
                            wideSpread = false
                        )
                        drawCircle(EmberPalette.glowColor(alpha = 0.28f * heat), radius = 10.5.dp.toPx(), center = Offset(t2, y2))
                        drawCircle(
                            Color(EmberPalette.pearlArgb(heat, blend = 0.5f)),
                            radius = 5.5.dp.toPx(),
                            center = Offset(t2, y2)
                        )
                        drawCircle(EmberPalette.thumbCoreColor(heat), radius = 2.0.dp.toPx(), center = Offset(t2, y2))
                        drawEmberFlameTailStreaks(
                            thumbCenter = Offset(t2, y2),
                            startX = x0,
                            endX = x1,
                            heat = heat,
                            tailEnergy = tailEnergy,
                            phase = phase,
                            dragDir = dragDir,
                            wideSpread = false
                        )
                        drawEmberSparkles(
                            thumbCenter = Offset(t2, y2),
                            startX = x0,
                            endX = x1,
                            heat = heat,
                            phase = phase,
                            dragDir = dragDir,
                            wideSpread = false
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("磁吸固定刻度", style = TextStyle(fontSize = 8.sp, lineHeight = 10.sp), color = Color(0xFF94A3B8))
                    Text("勾选后丝滑连续", style = TextStyle(fontSize = 8.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF93C5FD))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 9. 参考线默认

@Composable
private fun DefaultRefLinesSim(currentMask: Int) {
    val showSample = currentMask == 0
    val mask = if (showSample) {
        RefLineType.GRID_3X3.bit or RefLineType.CENTER_MARK.bit or RefLineType.RED_MID.bit
    } else {
        currentMask
    }
    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_viewfinder,
            scale = 1.03f,
            dimAlpha = 0.04f
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val lineColor = Color.White.copy(alpha = 0.56f)
            val redColor = Color(0xFFEF4444).copy(alpha = 0.88f)
            if (mask and RefLineType.GRID_3X3.bit != 0) {
                for (i in 1..2) {
                    drawLine(lineColor, Offset(w * i / 3f, 0f), Offset(w * i / 3f, h), strokeWidth = 1.3f)
                    drawLine(lineColor, Offset(0f, h * i / 3f), Offset(w, h * i / 3f), strokeWidth = 1.3f)
                }
            }
            if (mask and RefLineType.GRID.bit != 0) {
                for (i in 1..5) {
                    drawLine(lineColor.copy(alpha = 0.38f), Offset(w * i / 6f, 0f), Offset(w * i / 6f, h), strokeWidth = 1f)
                }
                for (i in 1..3) {
                    drawLine(lineColor.copy(alpha = 0.38f), Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
                }
            }
            if (mask and RefLineType.DIAGONAL.bit != 0) {
                drawLine(lineColor.copy(alpha = 0.45f), Offset.Zero, Offset(w, h), strokeWidth = 1.2f)
                drawLine(lineColor.copy(alpha = 0.45f), Offset(w, 0f), Offset(0f, h), strokeWidth = 1.2f)
            }
            if (mask and RefLineType.CROSSHAIR.bit != 0) {
                drawLine(lineColor, Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 1.3f)
                drawLine(lineColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1.3f)
            }
            if (mask and RefLineType.BROADCAST_SAFE.bit != 0) {
                drawRect(lineColor.copy(alpha = 0.50f), Offset(w * 0.05f, h * 0.05f), Size(w * 0.90f, h * 0.90f), style = Stroke(1.3f))
            }
            if (mask and RefLineType.SAFE_AREA.bit != 0) {
                drawRect(lineColor.copy(alpha = 0.56f), Offset(w * 0.10f, h * 0.10f), Size(w * 0.80f, h * 0.80f), style = Stroke(1.3f))
            }
            if (mask and RefLineType.CENTER_MARK.bit != 0) {
                val c = Offset(w / 2f, h / 2f)
                drawCircle(lineColor, radius = 10f, center = c, style = Stroke(1.5f))
                drawLine(lineColor, Offset(c.x - 16f, c.y), Offset(c.x + 16f, c.y), strokeWidth = 1.3f)
                drawLine(lineColor, Offset(c.x, c.y - 16f), Offset(c.x, c.y + 16f), strokeWidth = 1.3f)
            }
            if (mask and RefLineType.RED_TOP.bit != 0) {
                drawLine(redColor, Offset(0f, h * 0.25f), Offset(w, h * 0.25f), strokeWidth = 1.8f)
            }
            if (mask and RefLineType.RED_MID.bit != 0) {
                drawLine(redColor, Offset(0f, h * 0.50f), Offset(w, h * 0.50f), strokeWidth = 1.8f)
            }
            if (mask and RefLineType.RED_BOTTOM.bit != 0) {
                drawLine(redColor, Offset(0f, h * 0.75f), Offset(w, h * 0.75f), strokeWidth = 1.8f)
            }
        }
        // 左上角真机取景遥测胶囊
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = RoundedCornerShape(7.dp),
                    tint = Color(0xFF0B101C),
                    tintAlpha = 0.64f,
                    borderAlpha = 0.24f
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "1920×1080 · 25p · 参考线",
                style = MonoStyle.copy(fontSize = 8.sp, lineHeight = 10.sp),
                color = Color(0xFFE2E8F0)
            )
        }
        SimCornerBadge(
            if (showSample) "当前未勾选（示例：三分法 + 中心标记 + 中红线）" else "当前已勾选参考线实时叠画预览",
            Modifier.align(Alignment.BottomStart)
        )
    }
}

// ------------------------------------------------------------------ 10. 水平仪与俯仰仪

@Composable
private fun LevelAttitudeSim() {
    val phase = rememberLoopPhase(periodMs = 3400L)
    val roll = sin(phase * 2f * PI.toFloat()) * 3.8f
    val pitch = cos(phase * 2f * PI.toFloat()) * 2.6f
    val levelOk = abs(roll) < 0.6f && abs(pitch) < 0.6f

    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_viewfinder,
            scale = 1.04f,
            transY = -(roll / 5f) * 8f,
            dimAlpha = 0.04f
        )
        // 左侧真实液态玻璃气泡仪
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp)
                .size(92.dp)
                .wotaGlass(
                    tier = WotaGlass.regular,
                    shape = CircleShape,
                    tint = Color(0xFF0E1422),
                    tintAlpha = 0.56f,
                    borderColor = if (levelOk) Color(0xFF34D399) else Color.White,
                    borderAlpha = if (levelOk) 0.85f else 0.36f
                )
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension * 0.44f
                drawCircle(
                    color = if (levelOk) Color(0xFF34D399).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.34f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawCircle(Color.White.copy(alpha = 0.22f), radius = r * 0.44f, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
                drawLine(Color.White.copy(alpha = 0.28f), Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 1.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.28f), Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 1.dp.toPx())
                val bx = cx + (roll / 4.5f) * r * 0.56f
                val by = cy + (pitch / 4.5f) * r * 0.56f
                val dotColor = if (levelOk) Color(0xFF34D399) else Color(0xFF60A5FA)
                drawCircle(dotColor.copy(alpha = 0.35f), radius = 12.dp.toPx(), center = Offset(bx, by))
                drawCircle(dotColor, radius = 5.8.dp.toPx(), center = Offset(bx, by))
            }
        }

        // 右上角真机同款横排液态玻璃双列数值胶囊（水平 | 俯仰）
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 12.dp)
                .wotaGlass(
                    tier = WotaGlass.regular,
                    shape = RoundedCornerShape(11.dp),
                    tint = Color(0xFF0E1422),
                    tintAlpha = 0.66f,
                    borderColor = if (levelOk) Color(0xFF34D399) else Color(0xFF93C5FD),
                    borderAlpha = if (levelOk) 0.85f else 0.58f
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("水平", style = TextStyle(fontSize = 8.5.sp, lineHeight = 10.sp), color = Color(0xFF94A3B8))
                Text(
                    String.format(java.util.Locale.US, "%+.1f°", roll),
                    style = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold),
                    color = if (abs(roll) < 0.6f) Color(0xFF34D399) else Color(0xFFF8FAFC)
                )
            }
            Box(Modifier.width(0.75.dp).height(22.dp).background(Color.White.copy(alpha = 0.18f)))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("俯仰", style = TextStyle(fontSize = 8.5.sp, lineHeight = 10.sp), color = Color(0xFF94A3B8))
                Text(
                    String.format(java.util.Locale.US, "%+.1f°", pitch),
                    style = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold),
                    color = if (abs(pitch) < 0.6f) Color(0xFF34D399) else Color(0xFFF8FAFC)
                )
            }
        }

        SimCornerBadge(
            if (levelOk) "已回正 0°：高亮绿提示并轻震" else "气泡态与右上横排数值态实时反馈倾角",
            Modifier.align(Alignment.BottomStart)
        )
    }
}

// ------------------------------------------------------------------ 11. 同步检查节拍

@Composable
private fun CompareTickSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 3200L)
    val isFast = mode == 0
    val ticks = if (isFast) 12 else 3
    val cycleFrac = (phase * ticks) % 1f
    val driftFrac = if (isFast) cycleFrac * 0.015f else cycleFrac * 0.085f
    val headA = 0.14f + 0.72f * phase
    val headB = (headA - driftFrac).coerceAtLeast(0.10f)

    SimViewport {
        // 真实左右分屏对比播放界面：左右拼接两幅视角错开的舞台底图，中间清晰分割线
        Box(modifier = Modifier.fillMaxSize()) {
            // 左半屏画面
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.50f)
                    .fillMaxHeight()
            ) {
                SimBackdrop(
                    resId = R.drawable.guide_bg_stage,
                    scale = 1.12f,
                    transX = -40f + (headA - 0.5f) * 24f,
                    dimAlpha = 0f
                )
            }
            // 右半屏画面（独立视角/略微错位，模拟真实对比播放页）
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.50f)
                    .fillMaxHeight()
            ) {
                SimBackdrop(
                    resId = R.drawable.guide_bg_stage,
                    scale = 1.18f,
                    transX = 46f + (headB - 0.5f) * 28f,
                    transY = 6f,
                    dimAlpha = 0.06f
                )
            }
            // 中央分屏竖线
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(Color.White.copy(alpha = 0.38f))
            )
        }

        // 顶部真实对比页三胶囊栏（左视频 / 偏移同步 / 右视频）
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(9.dp),
                        tint = Color(0xFF0D1320),
                        tintAlpha = 0.68f,
                        borderAlpha = 0.26f
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "左: VID_2140",
                    style = MonoStyle.copy(fontSize = 7.8.sp, lineHeight = 9.5.sp),
                    color = Color(0xFFE2E8F0)
                )
            }
            Box(
                modifier = Modifier
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(9.dp),
                        tint = Color(0xFF0D1320),
                        tintAlpha = 0.72f,
                        borderColor = if (isFast) Color(0xFF34D399) else Color(0xFFF59E0B),
                        borderAlpha = 0.70f
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (isFast) "右偏移 00:00 · 100ms" else "右偏移 +0.14s · 1000ms",
                    style = MonoStyle.copy(fontSize = 8.sp, lineHeight = 9.5.sp, fontWeight = FontWeight.SemiBold),
                    color = if (isFast) Color(0xFF6EE7B7) else Color(0xFFFCD34D)
                )
            }
            Box(
                modifier = Modifier
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(9.dp),
                        tint = Color(0xFF0D1320),
                        tintAlpha = 0.68f,
                        borderAlpha = 0.26f
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "右: VID_2152",
                    style = MonoStyle.copy(fontSize = 7.8.sp, lineHeight = 9.5.sp),
                    color = Color(0xFFE2E8F0)
                )
            }
        }

        // 底部真实液态玻璃双轨同步进度卡
        GlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .height(46.dp),
            tier = WotaGlass.regular,
            corner = 16.dp,
            tint = Color(0xFF222632),
            alphaOverride = 0.62f,
            borderAlphaOverride = if (isFast) 0.56f else 0.38f,
            borderColor = if (isFast) Color(0xFF60A5FA) else Color(0xFFF59E0B),
            cornerOverride = 16.dp
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val w = size.width
                val cy = size.height / 2f
                // 节拍检查刻度竖线
                for (i in 1..ticks) {
                    val tx = w * (i.toFloat() / (ticks + 1))
                    drawLine(Color(0xFF60A5FA).copy(alpha = 0.28f), Offset(tx, 2f), Offset(tx, size.height - 2f), strokeWidth = 1f)
                }
                val yA = cy - 5.dp.toPx()
                val yB = cy + 5.dp.toPx()
                val x0 = 2.dp.toPx()
                val x1 = w - 2.dp.toPx()
                drawLine(Color.White.copy(alpha = 0.20f), Offset(x0, yA), Offset(x1, yA), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.20f), Offset(x0, yB), Offset(x1, yB), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                val pA = (x0 + (x1 - x0) * headA).coerceIn(x0, x1)
                val pB = (x0 + (x1 - x0) * headB).coerceIn(x0, x1)
                drawLine(Color(0xFF38BDF8), Offset(x0, yA), Offset(pA, yA), strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color(0xFFA78BFA), Offset(x0, yB), Offset(pB, yB), strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(Color.White, radius = 4.2.dp.toPx(), center = Offset(pA, yA))
                drawCircle(Color(0xFFC4B5FD), radius = 4.2.dp.toPx(), center = Offset(pB, yB))
            }
        }

        SimCornerBadge(
            if (isFast) "100ms：高频纠偏，双轨指针紧咬零误差" else "1000ms：低频检查更省电，检查前出现可见漂移",
            Modifier.align(Alignment.CenterStart).padding(start = 10.dp, bottom = 8.dp)
        )
    }
}

// ------------------------------------------------------------------ 12. L3 弧焊缝

@Composable
private fun ArcWeldSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 2800L)
    val isWeld = mode == 0
    val pulse = 0.5f + 0.5f * sin(phase * 2f * PI.toFloat())

    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_stage,
            scale = 1.05f,
            dimAlpha = 0.24f
        )

        // 左侧原尺寸缩略参考框
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .width(112.dp)
                .height(76.dp)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = RoundedCornerShape(10.dp),
                    tint = Color(0xFF0D1320),
                    tintAlpha = 0.64f,
                    borderAlpha = 0.26f
                )
        ) {
            SimBackdrop(resId = R.drawable.guide_bg_stage, scale = 1.06f, dimAlpha = 0.08f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF060912).copy(alpha = 0.74f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "原帧 1.0×",
                    style = MonoStyle.copy(fontSize = 7.5.sp, lineHeight = 9.sp),
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        // 右侧 2.4× 圆形放大镜视口（垂直居中；标签置于圆正上方外侧避免被圆边裁切）
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 24.dp)
                .size(112.dp)
                .clip(CircleShape)
                .background(Color(0xFF050810))
                .border(
                    width = 2.dp,
                    color = if (isWeld) Color(0xFF34D399).copy(alpha = 0.90f) else Color(0xFFF59E0B).copy(alpha = 0.90f),
                    shape = CircleShape
                )
        ) {
            // 放大裁切舞台光斑与散景纹理，叠加贯穿整个圆镜的 2.4× 真实发光光弧
            SimBackdrop(
                resId = R.drawable.guide_bg_stage,
                scale = 1.85f,
                transX = -22f,
                transY = 14f,
                dimAlpha = 0.26f
            )
            // 叠加自然透镜暗角
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Transparent, Color(0x7702050C)),
                            radius = 120f
                        )
                    )
            )
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width * 0.50f
                val cy = size.height * 1.44f
                val r = size.height * 0.94f
                val tl = Offset(cx - r, cy - r)
                val sz = Size(r * 2f, r * 2f)
                val capStyle = if (isWeld) StrokeCap.Round else StrokeCap.Butt

                fun drawArcLayers(startDeg: Float, sweepDeg: Float, alphaScale: Float) {
                    drawArc(
                        color = Color(0xFF2563EB).copy(alpha = 0.22f * alphaScale),
                        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
                        topLeft = tl, size = sz, style = Stroke(width = 22.dp.toPx(), cap = capStyle)
                    )
                    drawArc(
                        color = Color(0xFF38BDF8).copy(alpha = 0.46f * alphaScale),
                        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
                        topLeft = tl, size = sz, style = Stroke(width = 11.dp.toPx(), cap = capStyle)
                    )
                    drawArc(
                        color = Color(0xFF7DD3FC).copy(alpha = 0.88f * alphaScale),
                        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
                        topLeft = tl, size = sz, style = Stroke(width = 5.4.dp.toPx(), cap = capStyle)
                    )
                    drawArc(
                        color = Color(0xFFF0F9FF).copy(alpha = 0.96f * alphaScale),
                        startAngle = startDeg, sweepAngle = sweepDeg, useCenter = false,
                        topLeft = tl, size = sz, style = Stroke(width = 2.3.dp.toPx(), cap = capStyle)
                    )
                }

                if (isWeld) {
                    // 开启焊缝：2.4× 放大光弧整段无缝连续贯通，中心辅以极轻柔高光微桥融合
                    drawArcLayers(startDeg = -122f, sweepDeg = 64f, alphaScale = 0.94f + 0.06f * pulse)
                    val bridgeY = cy - r
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFE0F2FE).copy(alpha = 0.42f + 0.14f * pulse),
                                Color(0xFF38BDF8).copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(cx, bridgeY),
                            radius = 15.dp.toPx()
                        ),
                        radius = 15.dp.toPx(),
                        center = Offset(cx, bridgeY)
                    )
                } else {
                    // 关闭原帧：放大光弧在中心处连外光晕一起自然断开约 2px 对应的细缝（全层衬 Butter 切断）
                    drawArcLayers(startDeg = -122f, sweepDeg = 28.6f, alphaScale = 0.95f)
                    drawArcLayers(startDeg = -88.4f, sweepDeg = 30.4f, alphaScale = 0.95f)
                    // 缺口正下方极克制的细琥珀指示短线（仅标注位置，不遮挡光弧）
                    val seamY = cy - r + 10.dp.toPx()
                    drawLine(
                        color = Color(0xFFFBBF24).copy(alpha = 0.85f),
                        start = Offset(cx - 4.5.dp.toPx(), seamY),
                        end = Offset(cx + 4.5.dp.toPx(), seamY),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        // 标签独立安放在圆形放大镜正上方外侧，彻底避免被圆边裁切
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 32.dp, end = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF080D18).copy(alpha = 0.84f))
                .border(
                    0.65.dp,
                    if (isWeld) Color(0xFF34D399).copy(alpha = 0.78f) else Color(0xFFF59E0B).copy(alpha = 0.78f),
                    RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (isWeld) "2.4× · 微桥焊合" else "2.4× · 可见细缝",
                style = MonoStyle.copy(fontSize = 7.8.sp, lineHeight = 9.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (isWeld) Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                maxLines = 1
            )
        }

        SimCornerBadge(
            if (isWeld) "焊缝开启：高光微桥补齐帧间 0.5~3px 细缝，不改速度与曝光" else "焊缝关闭：放大后可见帧间微小暗裂细缝",
            Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
private fun HudLayoutEditorSim(mode: Int) {
    val phase = rememberLoopPhase(periodMs = 3600L, key = mode)
    val gridStep = 14.dp
    SimViewport {
        SimBackdrop(
            resId = R.drawable.guide_bg_viewfinder,
            dimAlpha = 0.24f,
            saturate = 0.88f
        )
        // 左上模式角标
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(7.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF0B1628).copy(alpha = 0.78f))
                .border(0.6.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (mode == 0) "细网格与锁钮" else "底栏旋转磁吸",
                style = TextStyle(fontSize = 8.2.sp, fontWeight = FontWeight.SemiBold),
                color = Color(0xFFBFDBFE),
                maxLines = 1
            )
        }

        if (mode == 0) {
            // 细网格线（横跨视口）
            Canvas(Modifier.fillMaxSize()) {
                val step = gridStep.toPx()
                val lineColor = Color.White.copy(alpha = 0.11f)
                val majorColor = Color(0xFF60A5FA).copy(alpha = 0.14f)
                var x = 0f
                var idx = 0
                while (x <= size.width) {
                    drawLine(
                        color = if (idx % 3 == 0) majorColor else lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 0.6.dp.toPx()
                    )
                    x += step
                    idx++
                }
                var y = 0f
                idx = 0
                while (y <= size.height) {
                    drawLine(
                        color = if (idx % 3 == 0) majorColor else lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 0.6.dp.toPx()
                    )
                    y += step
                    idx++
                }
            }

            // 拖拽单颗控件（其余左侧两颗保持绝对原位）
            val dragP = ((sin(phase * 2f * PI.toFloat()) + 1f) * 0.5f).coerceIn(0f, 1f)
            val col = (1f + dragP * 4.4f)
            val row = (3f + sin(phase * 2f * PI.toFloat() * 2f) * 0.28f).coerceIn(0f, 2f)
            // 目标蓝色吸附格
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = (4f + 4f * 14f).dp, top = 42.dp)
                    .size(34.dp)
                    .border(1.2.dp, Color(0xFF60A5FA).copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            )
            // 左侧固定不动的两颗控件
            for (fixedRow in listOf(1.05f, 2.55f)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 9.dp, top = (fixedRow * 34f + 18f).dp)
                        .size(30.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = CircleShape,
                            tint = Color(0xFF0E131D),
                            tintAlpha = 0.72f,
                            borderColor = Color.White,
                            borderAlpha = 0.24f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (fixedRow < 2f) "降噪" else "防抖",
                        style = TextStyle(fontSize = 6.4.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFE2E8F0),
                        maxLines = 1
                    )
                }
            }
            // 被拖动的控件
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = (9.dp) + (col * 14f).dp * 0.56f,
                        top = (34.dp) + (row * 14f).dp * 0.52f
                    )
                    .size(32.dp)
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = CircleShape,
                        tint = Color(0xFF3B82F6),
                        tintAlpha = 0.34f,
                        borderColor = Color(0xFF93C5FD),
                        borderAlpha = 0.85f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "色调",
                    style = TextStyle(fontSize = 6.8.sp, fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1
                )
            }

            // 右上角 3 颗可拖动功能钮 + 1 颗带锁固定设置钮
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (label in listOf("站", "线", "分")) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .wotaGlass(
                                tier = WotaGlass.thin,
                                shape = RoundedCornerShape(6.dp),
                                tint = Color(0xFF111827),
                                tintAlpha = 0.72f,
                                borderColor = Color.White,
                                borderAlpha = 0.28f
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFF8FAFC),
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = RoundedCornerShape(6.dp),
                            tint = Color(0xFF1E293B),
                            tintAlpha = 0.82f,
                            borderColor = Color(0xFF93C5FD),
                            borderAlpha = 0.55f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "设",
                        style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                        color = Color(0xFFE0F2FE),
                        maxLines = 1
                    )
                    // 右下锁徽章
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1D4ED8))
                            .border(0.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "L",
                            style = TextStyle(fontSize = 5.8.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            // 中下方“其余控件原位不动”标注
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 32.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF06101F).copy(alpha = 0.76f))
                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = "蓝框吸附 · 其余不位移",
                    style = TextStyle(fontSize = 7.2.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFF93C5FD),
                    maxLines = 1
                )
            }
        } else {
            // 模式 1：前半周期底栏拖动→旋转按钮→逆时针 90° 重算占格；后半周期镜头脱离→蓝环磁吸→回吸 3 槽
            if (phase < 0.5f) {
                val local = (phase / 0.5f).coerceIn(0f, 1f)
                val moveP = (local / 0.34f).coerceIn(0f, 1f)
                val rotP = ((local - 0.58f) / 0.18f).coerceIn(0f, 1f)
                val showRotBtn = local in 0.16f..0.92f
                val rotated = rotP >= 0.5f
                val dockX = (-78f + 26f * moveP - 22f * rotP)
                val dockY = (126f - 24f * moveP).coerceAtLeast(40f)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = dockX.dp, y = dockY.dp)
                        .size(width = if (rotated) 44.dp else 116.dp, height = if (rotated) 96.dp else 40.dp)
                        .wotaGlass(
                            tier = WotaGlass.regular,
                            shape = RoundedCornerShape(if (rotated) 10.dp else 20.dp),
                            tint = Color(0xFF0C1018),
                            tintAlpha = 0.84f,
                            borderColor = Color.White,
                            borderAlpha = 0.26f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (rotated) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("长焦", style = TextStyle(fontSize = 7.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
                            Box(
                                Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48))
                                    .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            )
                            Text("相册", style = TextStyle(fontSize = 6.8.sp), color = Color(0xFFCBD5E1))
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("长焦", style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
                            Box(
                                Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48))
                                    .border(1.4.dp, Color.White.copy(alpha = 0.86f), CircleShape)
                            )
                            Text("相册", style = TextStyle(fontSize = 8.sp), color = Color(0xFFCBD5E1))
                        }
                    }
                }
                if (showRotBtn) {
                    // 旋转按钮（逆时针箭头）
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (dockX + if (rotated) 6f else 42f).dp, y = (dockY - 34f).coerceAtLeast(38f).dp)
                            .size(28.dp)
                            .wotaGlass(
                                tier = WotaGlass.thin,
                                shape = CircleShape,
                                tint = Color(0xFF1D4ED8),
                                tintAlpha = 0.45f,
                                borderColor = Color(0xFF93C5FD),
                                borderAlpha = 0.88f
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.size(13.dp)) {
                            drawArc(
                                color = Color.White,
                                startAngle = -65f,
                                sweepAngle = 275f,
                                useCenter = false,
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            val ang = Math.toRadians(-115.0)
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val r = size.minDimension * 0.32f
                            val ax = cx + (cos(ang) * r).toFloat()
                            val ay = cy + (sin(ang) * r).toFloat()
                            drawLine(
                                Color.White,
                                Offset(ax, ay),
                                Offset(ax + 4.dp.toPx(), ay - 1.dp.toPx()),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                Color.White,
                                Offset(ax, ay),
                                Offset(ax + 1.dp.toPx(), ay + 4.dp.toPx()),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 42.dp, end = 10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0A1326).copy(alpha = 0.8f))
                        .border(0.6.dp, Color(0xFF93C5FD).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = if (rotated) "逆时针 90° · 占格 13×4 → 4×13" else "拖动底栏 · 3秒自动隐藏旋转钮",
                        style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFE2E8F0),
                        maxLines = 1
                    )
                }
            } else {
                val local = ((phase - 0.5f) / 0.5f).coerceIn(0f, 1f)
                val detachP = (local / 0.32f).coerceIn(0f, 1f)
                val attachP = ((local - 0.56f) / 0.24f).coerceAtLeast(0f).coerceAtMost(1f)
                val reattachP = ((local - 0.80f) / 0.16f).coerceAtLeast(0f).coerceAtMost(1f)
                val inMagnet = local in 0.60f..0.96f
                val inside = reattachP >= 0.98f
                val dockW = if (inside || detachP < 0.08f) 108.dp else 76.dp

                // 底栏（脱离后可等比缩为 2 槽，回吸后恢复 3 槽）
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 98.dp, bottom = 36.dp)
                        .width(dockW)
                        .height(38.dp)
                        .wotaGlass(
                            tier = WotaGlass.regular,
                            shape = RoundedCornerShape(19.dp),
                            tint = Color(0xFF0C1018),
                            tintAlpha = 0.86f,
                            borderColor = if (inMagnet) Color(0xFF60A5FA) else Color.White,
                            borderAlpha = if (inMagnet) 0.86f else 0.26f
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE11D48))
                            .border(1.4.dp, Color.White.copy(alpha = 0.86f), CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF334155))
                            .border(0.8.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("图", style = TextStyle(fontSize = 7.sp), color = Color(0xFFF8FAFC))
                    }
                }

                // 镜头胶囊：脱离后向外漂移，进入磁吸区时靠近底栏发蓝光环
                val lensX = 18f + 52f * detachP + 30f * attachP
                val lensY = 112f - 48f * detachP + 26f * attachP
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = lensX.dp, y = lensY.dp)
                        .size(48.dp, 32.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = RoundedCornerShape(12.dp),
                            tint = if (inMagnet) Color(0xFF1D4ED8) else Color(0xFF0C1018),
                            tintAlpha = if (inMagnet) 0.48f else 0.80f,
                            borderColor = if (inMagnet) Color(0xFF93C5FD) else Color.White,
                            borderAlpha = if (inMagnet) 0.92f else 0.28f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "长焦 27",
                        style = TextStyle(fontSize = 7.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1
                    )
                }
                // 磁吸光环
                if (inMagnet) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 74.dp, y = 74.dp)
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.1.dp, Color(0xFF60A5FA).copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                            .background(Color(0xFF2563EB).copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "松手吸附回底栏",
                            style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
                            color = Color(0xFFBFDBFE),
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 42.dp, end = 10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0A1326).copy(alpha = 0.8f))
                        .border(0.6.dp, Color(0xFF93C5FD).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = when {
                            inside -> "吸附完成 · 恢复 3 槽底栏"
                            inMagnet -> "进入磁吸区 · 触发回吸"
                            else -> "镜头拖出底栏 · 缩为 2 槽"
                        },
                        style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFE2E8F0),
                        maxLines = 1
                    )
                }
            }
        }

        SimCornerBadge(
            text = if (mode == 0) {
                "细网格独立拖拽：其余控件原位不动，右上设置钮固定带锁"
            } else {
                "拖动底栏显旋转钮3秒隐藏；镜头拖近底栏自动磁吸回位"
            },
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
private fun SimCornerBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(7.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF090E1A).copy(alpha = 0.80f))
            .border(
                0.65.dp,
                if (text.contains("关闭") || text.contains("不可用") || text.contains("断口") || text.contains("细缝")) {
                    Color(0xFF93C5FD).copy(alpha = 0.55f)
                } else {
                    Color(0xFF34D399).copy(alpha = 0.55f)
                },
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 7.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 8.5.sp, lineHeight = 10.5.sp, fontWeight = FontWeight.Medium),
            color = Color(0xFFE2E8F0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
