// Media3 1.1.1 把 PlayerView/ExoPlayer.Builder/DefaultRenderersFactory 都标了 @UnstableApi，
// 但这是官方推荐给非通用播放器的公开入口（AGP 会按 lint 报 UnsafeOptInUsageError），整文件认下来。
@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.wotagei.cam.player

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.view.Surface
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.wotagei.cam.R
import com.wotagei.cam.diag.Diag
import com.wotagei.cam.core.ArcMergeDeadband
import com.wotagei.cam.core.WotaParams
import com.wotagei.cam.core.WotaTiers
import com.wotagei.cam.media.MediaOps
import com.wotagei.cam.media.MediaTagDialog
import com.wotagei.cam.media.PurgeDialog
import com.wotagei.cam.media.VideoClip
import com.wotagei.cam.media.formatDuration
import com.wotagei.cam.media.formatSize
import com.wotagei.cam.media.rememberMediaOps
import com.wotagei.cam.media.rememberMediaRepo
import com.wotagei.cam.record.ArcMergeMode
import com.wotagei.cam.record.ArcRepairResult
import com.wotagei.cam.record.ArcRepairRun
import com.wotagei.cam.record.ArcResultKind
import com.wotagei.cam.record.arcResultKind
import com.wotagei.cam.ui.ParamsPersistSession
import com.wotagei.cam.ui.WotaSettings
import com.wotagei.cam.ui.findActivity
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.core.EchoMode
import com.wotagei.cam.core.EchoParams
import com.wotagei.cam.core.EchoTrailColorMode
import com.wotagei.cam.core.ECHO_TRAIL_COLOR_DEFAULT
import com.wotagei.cam.core.ECHO_TRAIL_TOL_MAX
import com.wotagei.cam.core.ECHO_TRAIL_TOL_MIN
import com.wotagei.cam.core.GlowParams
import com.wotagei.cam.core.decodeEcho
import com.wotagei.cam.core.decodeGlow
import com.wotagei.cam.ui.widget.percentLadder
import com.wotagei.cam.ui.WotaColorWheel
import com.wotagei.cam.ui.design.EmberPalette
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.GlassTier
import com.wotagei.cam.ui.design.LikeHeart
import com.wotagei.cam.ui.design.isNarrowPlayerWidth
import com.wotagei.cam.ui.design.PillChoices
import com.wotagei.cam.ui.design.PillOption
import com.wotagei.cam.ui.design.PillSlider
import com.wotagei.cam.ui.design.WotaChip
import com.wotagei.cam.ui.design.WotaIconButton
import com.wotagei.cam.ui.design.NoticeTone
import com.wotagei.cam.ui.design.WotaBanner
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaFullState
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaHit
import com.wotagei.cam.ui.design.WotaInlineNote
import com.wotagei.cam.ui.design.WotaPillPopup
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaStroke
import com.wotagei.cam.ui.design.drawEmberFlameTailGlow
import com.wotagei.cam.ui.design.drawEmberFlameTailStreaks
import com.wotagei.cam.ui.design.drawEmberSparkles
import com.wotagei.cam.ui.design.isEmberSliderEnabled
import com.wotagei.cam.ui.design.pillAnchor
import com.wotagei.cam.ui.design.rememberEmberSliderState
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.theme.MonoStyle
import com.wotagei.cam.ui.theme.WotaAccent
import com.wotagei.cam.ui.theme.WotaBg
import com.wotagei.cam.ui.theme.WotaRec
import com.wotagei.cam.ui.theme.WotaSurface
import com.wotagei.cam.ui.theme.WotaText
import com.wotagei.cam.ui.theme.WotaTextDim
import com.wotagei.cam.ui.widget.SliderKey
import com.wotagei.cam.ui.widget.deadbandLadder
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/** 双击判定窗口：单击要等满这么久才落地显隐，否则「双击启停」会顺带闪一下控件栏。
 *  提成 internal：对比播放页的沉浸式控制层（10-01）复用同一套单击/双击仲裁，两处各抄一份迟早漂移。 */
internal const val DOUBLE_TAP_WINDOW_MS = 280L

private const val TAG_UI = "WotaUi"

/**
 * 剪辑导出弹层最小宽（2026-10-05 紧凑化）：进度条与「导出」钮需要一段可用的行程/命中区，
 * 内容（区间读数）比这窄时按这个下限走；其余弹层（倍速/光弧/镜像）一律内容定宽，
 * 原 148/240/264 定宽已废——「两字按钮拉成二十字符长」的账就是定宽 + fillMaxWidth 记的。
 */
private val CLIP_POPUP_MIN_WIDTH: Dp = 200.dp

/** 「导出中」进度条定宽（画布 75：151×6 r3；宽度经 CLIP_POPUP_PROGRESS_WIDTH 单点配置） */
private val CLIP_POPUP_PROGRESS_WIDTH: Dp = 151.dp

/**
 * 播放器主屏（画布 02 v2.3 / 18 / 88 / 89）几何与材质常量（可配置默认值）。
 *
 * 画布 1600×900 基准，1 画布 px = 1vp；窄屏由 weight/滚动适配。全部走 P0 token：
 * 面板/顶栏/进度卡/状态卡 = glassThick，面板内控件 = glassThin（选中 accent 18% + 55% 边），
 * 圆角只用 WotaShape（level5=12 / level6=16 / level7=24 / pill）。
 */
/** 播放器顶栏/进度卡更透玻璃档（2026-12-22：提高透明度显现更多画面；保留 thick 模糊半径）。 */
private val PlayerBarGlass = GlassTier(
    name = "playerBarGlass",
    alpha = 0.56f,
    blur = WotaGlass.thick.blur
)

private val TopBarHeight: Dp = 46.dp
private val TopBarDividerHeight: Dp = 0.5.dp
private val TopBarIconHit: Dp = 42.dp
private val TopBarGlyphSize: Dp = 18.dp
private val TopBarBackGlyphSize: Dp = 18.dp

private val DockPanelWidth: Dp = 52.dp
private val DockPanelMinHeight: Dp = 280.dp
private val DockEdgeMargin: Dp = 28.dp
private val DockHandleGap: Dp = 4.dp
private val DockItemSize: Dp = 32.dp
private val DockItemGlyph: Dp = 15.dp
private val DockItemGap: Dp = 6.dp
private val DockLabelGap: Dp = 3.dp
private val DockHandleWidth: Dp = 20.dp
private val DockHandleCollapsedWidth: Dp = 14.dp
private val DockHandleHeight: Dp = 42.dp
private val DockHandleHitWidth: Dp = 40.dp
private val DockHandleGlyph: Dp = 13.dp
private val DockHandleAlpha: Float = 0.54f

private val ProgressCardHeight: Dp = 46.dp
private val TransportGroupWidth: Dp = 152.dp
private val PlayButtonSize: Dp = 46.dp
private val PlayGlyphSize: Dp = 23.dp
private val TransportGlyphSize: Dp = 18.dp
private val TransportHitSize: Dp = 40.dp

private val SeekBarHeight: Dp = 24.dp
private val SeekTrackHeight: Dp = 4.5.dp
private val SeekAbTickWidth: Dp = 2.dp
private val SeekAbTickHeight: Dp = 14.dp
private val SeekThumbSize: Dp = 12.dp

private val PullOutWidth: Dp = 42.dp
private val PullOutHeight: Dp = 24.dp
private val PullOutGlyphSize: Dp = 14.dp

private val PullOutGlyphColor = ComposeColor(0xFF86EFAC)
private val PlayGlyphColor = ComposeColor(0xFF0A0A0D)

private val TopBarDividerColor = ComposeColor.White.copy(alpha = 0.10f)

private val PlayerTopBarTitleStyle = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
private val PlayerFpsStyle = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
private val PlayerTimeStyle = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
private val PlayerDockLabelStyle = TextStyle(fontSize = 8.5.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium)
private val PlayerCompactTitleStyle = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
private val PlayerCardTitleStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
private val PlayerCardDetailStyle = TextStyle(fontSize = 9.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Normal)
private val PlayerZoomBadgeStyle = MonoStyle.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)

// ---- 播放侧弹窗公共视觉（专业光学黑玻璃体系） ----
private val PlayerPopupTitleStyle = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
private val PlayerPopupBodyStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal)
private val PlayerPopupLabelStyle = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)
private val PlayerPopupNoteStyle = TextStyle(fontSize = 9.5.sp, lineHeight = 13.5.sp, fontWeight = FontWeight.Normal)
private val PlayerPopupSectionTitleStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
private val PlayerPopupButtonStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
private val PlayerPopupPercentStyle = MonoStyle.copy(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)

private val PlayerPopupContentWidth: Dp = 256.dp
private val PlayerSpeedPopupContentWidth: Dp = 152.dp
private val ClipPopupContentWidth: Dp = 264.dp
private val PlayerPopupButtonHeight: Dp = 36.dp

/** 倍速档位文案（05 文档档位定版：0.1 / 0.3 / 0.5 / 0.75 / 1.0） */
@StringRes
/**
 * 帧率读数取哪个串（#51）：整数帧率给一位小数，**非整数必须给两位**。
 * 严格 30000/1001 的成片按一位小数会渲染成「30.0 fps」，等于把非整数帧率抹平 ——
 * 而这条读数正是用户判断「我这片到底是不是 29.97」的唯一入口。
 * 帧步进数学用的是 `PlayerEngine` 里的原始 float（`1000.0 / _fps.value`），不受这里影响。
 */
internal fun fpsStepLabelRes(fps: Float): Int =
    if (kotlin.math.abs(fps - kotlin.math.round(fps)) > 0.01f) R.string.player_fps_step_exact else R.string.player_fps_step

internal fun speedLabelRes(tier: Float): Int = when (tier) {
    0.1f -> R.string.player_speed_01
    0.3f -> R.string.player_speed_03
    0.5f -> R.string.player_speed_05
    0.75f -> R.string.player_speed_075
    else -> R.string.player_speed_10
}

/**
 * 引擎生命周期：dispose 时 releasePlayer（此后引擎所有方法都是空操作，不会再触到已释放的 player）。
 *
 * 切后台自动暂停（2026-10-04 产品裁决，翻案旧 R6「ON_STOP 不暂停」）：ON_STOP 一律
 * [PlayerEngine.softPause] 暂停——只收 playWhenReady，进度/AB/循环/倍速设置全保留，
 * **回前台不自动续播**（用户手点播放恢复）。挂在引擎工厂而不是各播放面各挂一份：
 * 单播放页、对比页（双引擎）、分屏练习播放器三面都经本工厂取引擎，一处挂齐全覆盖；
 * 录制不在此列——CameraScreen 的停录走它自己的 ON_PAUSE 观察处，语义一字不动。
 */
@Composable
fun rememberPlayerEngine(): PlayerEngine {
    val ctx = LocalContext.current.applicationContext
    val engine = remember(ctx) { PlayerEngine(ctx) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(engine, owner) {
        val onStopPause = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) engine.softPause(true)
        }
        owner.lifecycle.addObserver(onStopPause)
        onDispose { owner.lifecycle.removeObserver(onStopPause) }
    }
    DisposableEffect(engine) { onDispose { engine.releasePlayer() } }
    return engine
}

/**
 * 播放画面：**TextureView** + 缩放/镜像变换（不开 media3 自带 controller，控件全部自绘）。
 *
 * Media3 1.1.1 的 PlayerView 只公开 resizeMode（SURFACE_TYPE_* 与 keepAspectRatio 均非公开，
 * surface 类型只能通过 XML 的 app:surface_type 指定——本工程经 `view_player_surface.xml`
 * 指定为 texture_view，10-01 起弃默认 surface_view，理由见该 XML 与 factory 内注释）。
 * RESIZE_MODE_FIT 等价于旧的「保持宽高比」，超出部分由外层 graphicsLayer 缩放；
 * [mirror] 是同一层 graphicsLayer 上的水平翻转（scaleX 取负），与缩放正确复合；
 * [pan] 是同一层上的双指平移量（px，父坐标），与缩放/镜像复合；绘制点按当帧图层尺寸经
 * [clampPan] 兜底重夹，视口变化（自持旋转等）后的陈旧 pan 不会把画面拖出黑边；
 * [rotation] 是同一层上的旋转（度数，观看辅助只用 0/90/180/270）。graphicsLayer 的应用次序
 * 使 translation 在最外层——平移始终按屏幕方向跟手，不受旋转影响。镜像（scaleX 取负）翻转
 * 坐标系后，用户感知的旋转方向会跟着翻（钮叫逆时针、镜像下看着像顺时针）——属变换数学，
 * 不做方向补偿，按到画面正了为止。
 */
// InflateParams 是有意为之：AndroidView 的 factory 里 root 必须为 null——
// Compose 自己量尺寸并施加 LayoutParams，挂了 parent 反而带进错误的 LayoutParams
@android.annotation.SuppressLint("InflateParams")
@Composable
fun WotaPlayerSurface(
    engine: PlayerEngine,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    pan: Offset = Offset.Zero,
    rotation: Int = 0,
    mirror: Boolean = false
) {
    AndroidView(
        modifier = modifier.graphicsLayer {
            // 水平镜像=渲染层翻转 scaleX 取负：纯视图变换，不碰播放位置/帧步进/倍速/AB。
            // TextureView（见 factory）是普通 View，这类变换跨驱动确定；SurfaceView 做不到
            scaleX = if (mirror) -scale else scale
            scaleY = scale
            // 旋转（观看辅助，竖屏参考片转个角度看）：纯视图变换，绕图层中心转，不碰播放状态。
            // 会话态由调用方持有（不持久化、换片不清零，与镜像开关同口径）——这里只管画
            rotationZ = rotation.toFloat()
            // 双指平移（缩放同一手势）：translation 在 scale 之后按父坐标应用，不受 scaleX
            // 取负影响——镜像开着时拖动方向依然是手的方向。
            // 绘制点兜底重夹（P2，2026-10-04）：pan 态只在双指手势事件内被夹取，而本工程
            // manifest 自持旋转（configChanges 不重建 Activity），旋转/分栏宽度变化后 viewport
            // 变了、remember 的 pan 原样存活——仅靠手势夹取会露出最多半域差的底色条，直到
            // 下一次捏合。这里用 graphicsLayer 自身 size（=调用方手势 Box 的当帧实际视口）再过
            // 一次 clampPan，任何一帧的可见平移恒在域内，不依赖下一次手势；真源仍是 clampPan。
            // 防退化点：删掉这行 clampPan 不会有任何 JVM 测试变红——graphicsLayer 的绘制期
            // 行为属设备渲染路径，JVM 单测桩测不到，只能真机旋转验收实证
            val p = clampPan(pan, scale, size)
            translationX = p.x
            translationY = p.y
        },
        factory = { ctx ->
            // 面从默认 SurfaceView 换成 TextureView（app:surface_type="texture_view"）：
            // 镜像这类视图变换在 SurfaceView 上跨驱动不可靠（合成器旁路），TextureView 是确定性路径
            // （本机 API 30）。XML 定属性，代码里再设一遍做双保险（两处语义一致，不会打架）
            val view = android.view.LayoutInflater.from(ctx)
                .inflate(R.layout.view_player_surface, null, false) as PlayerView
            view.apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(Color.TRANSPARENT)
                setBackgroundColor(Color.TRANSPARENT)
            }
            // 绑定契约的**登记点**：inflate 后立刻 bind 一次，把视图登记进引擎的 boundViews。
            // 此刻 engine 的 player 多半还是 null（attach 在 LaunchedEffect 里懒建），但登记之后
            // 引擎 build() 会回推 player；不依赖 update 是否重跑，面必然拿到 player。
            engine.bind(view)
            view
        },
        update = { view -> engine.bind(view) },
        // B08：Pager 换页/离屏时会释放旧 AndroidView。必须 unbind，否则引擎的 boundViews
        // 一直握着已脱离组合的视图（及其 Surface），下次 build() 回推还会找到它。
        onRelease = { view -> engine.unbind(view) }
    )
}

/**
 * 逆时针旋转的四分之一圈计数（0/1/2/3 ↔ 0°/90°/180°/270°，度数 = 计数 × 90，调用方换算）。
 * 0→3→2→1→0 循环，连按 4 次必回原角。负数/超界输入先按 4 折回等价角再走一步
 * （Kotlin 的 % 保留被除数符号，这里先 q%4 归一再加 3 再取模，保证结果恒在 [0,3]）。
 * 会话态观看辅助：不持久化、换片不清零（与镜像开关同口径）。
 */
internal fun nextCcwQuarter(q: Int): Int = ((q % 4) + 3) % 4

/** clipById 查询尚未回包的哨兵（collectState 的 initial）：与"查过且没有"（收到 null）区分开 */
private object ClipQueryPending

/**
 * 路由版：/player/{mediaId}?row={row} —— UI 层传 id + **真实行 URI**。
 *
 * 行 URI 优先（Y27）：按具体卷钉行加载（[com.wotagei.cam.media.MediaRepo.clipByRowUri]），
 * 回收站里同号的另一卷活片不可能被顶上来。没有行 URI 的历史裸 ID 深链仍走
 * [com.wotagei.cam.media.MediaRepo.clipById]（唯一命中；多行命中即按查无此片关死）。
 * 行 URI 形状不合法（旧聚合别名等）时同样落到「片已不在」空态，**不退回裸 id** 猜。
 */
@Composable
fun PlayerScreen(
    mediaId: Long,
    rowUri: Uri?,
    onBack: () -> Unit,
    onCompare: (VideoClip) -> Unit,
    repo: com.wotagei.cam.media.MediaRepo = rememberMediaRepo(),
    ops: MediaOps = rememberMediaOps(),
    onPlaybackStarted: () -> Unit = {}
) {
    // 契约：clipById / clipByRowUri 对"查过且没有"（片被外部删掉/回收站清掉）会发射一次 null
    // （MediaRepo 专用管道直接 emit 可空结果，不走吞 null 的 gated）。首次发射（片在 → VideoClip、
    // 片没了 → null）顶掉哨兵：借它区分"还在查"与"片已消失"，后者必须给空态出口，不许停在转圈；
    // 也不许自动返回/自动重试
    val state by (if (rowUri != null) repo.clipByRowUri(rowUri) else repo.clipById(mediaId))
        .collectState(ClipQueryPending)
    val c = state as? VideoClip
    when {
        state === ClipQueryPending -> {
            Box(Modifier.fillMaxSize().background(WotaBg), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WotaAccent)
            }
        }
        c == null -> {
            // 画布 81 整页不可用：图标 48 + 标题 + 主按钮（只复用既有返回串/onBack，不新增「刷新列表」行为）。
            Box(Modifier.fillMaxSize().background(WotaBg), contentAlignment = Alignment.Center) {
                WotaFullState(
                    icon = Icons.Outlined.VideocamOff,
                    title = stringResource(R.string.player_clip_missing),
                    tone = NoticeTone.Warn,
                    actionLabel = stringResource(R.string.gallery_desc_back),
                    onAction = onBack
                )
            }
        }
        else -> PlayerScreen(
            clip = c,
            onBack = onBack,
            onCompare = onCompare,
            ops = ops,
            onPlaybackStarted = onPlaybackStarted
        )
    }
}

/**
 * 单视频播放页（需求 27 行）。
 *
 * 手势：双击启停、双指缩放 0.1..4x + 双指平移、单击切控件显隐（无自动隐藏——
 * 显隐只由画面单击决定，静置/播放/拖动都不收起，2026-09-28 定版）；
 * 画面区滑动一律不 seek —— 只有进度条能拖。
 */
@Composable
fun PlayerScreen(
    clip: VideoClip,
    onBack: () -> Unit,
    onCompare: (VideoClip) -> Unit,
    ops: MediaOps = rememberMediaOps(),
    onPlaybackStarted: () -> Unit = {}
) {
    val engine = rememberPlayerEngine()
    val scope = rememberCoroutineScope()

    // 光弧修复后台执行器（用户需求第 7 项）：Context 取 applicationContext，避免把 Activity 钉在
    // 一条可能跑几十秒的后台线程上。**只由按钮触发**，这里没有任何自动启动。
    // Y23：任务所有者迁到 [ArcRepairHost]（Activity 作用域，跨退页/配置重建存活）。旧实现把
    // runner 挂在本页 remember 上：退页后状态与终态整份消失，重进页面还会另起一条 runner 与
    // 在跑的任务并行。页面只按 `(来源 URI, 代数)` 展示/取消/确认，不再持有任务本身。
    val app = LocalContext.current.applicationContext
    val arcContext = LocalContext.current
    val arcActivity = remember(arcContext) { arcContext.findActivity() }
    val arcOwner = (arcActivity as? ViewModelStoreOwner) ?: LocalViewModelStoreOwner.current
    val arcHost = remember(arcOwner) {
        ArcRepairHost.of(checkNotNull(arcOwner) { "PlayerScreen 需要可用的 ViewModelStoreOwner" })
    }
    val arcState by arcHost.state.collectAsStateWithLifecycle()
    val arcSourceUri = clip.uri.toString()
    // 只有本片在跑时才把入口标成"在忙"、把进度画到本片上；别的片在跑时入口仍可点，点了给忙提示
    val arcRun = arcState.runningFor(arcSourceUri)
    val prefs = remember(app) { WotaSettings.of(app) }
    // 实验功能总门（plan36 §11.3）：30→24/25 补弧导出属于实验项，关闭时连入口都不显示。
    // 设置页返回本页不一定重组，ON_RESUME 时递增 epoch 强制重读一次持久值。
    var settingsEpoch by remember { mutableIntStateOf(0) }
    val settingsLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(settingsLifecycle) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) settingsEpoch++
        }
        settingsLifecycle.addObserver(obs)
        onDispose { settingsLifecycle.removeObserver(obs) }
    }
    val experimentalOn = remember(settingsEpoch, prefs) {
        WotaSettings.advanced(prefs) && WotaSettings.experimental(prefs)
    }
    var arcMenu by remember { mutableStateOf(false) }
    LaunchedEffect(experimentalOn) { if (!experimentalOn) arcMenu = false }
    var arcAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    // 抽帧目标帧率：产品口径 = 强制档两枚（24/25），默认 24；源实测帧率由管线自己量（容器会撒谎）
    var arcDstFps by remember { mutableIntStateOf(WotaTiers.REQUIRED_FPS.min()) }
    // 被抽帧并入后帧的取亮口径：标准 MEND（带死区）或 Max 变亮（死区 0）。起跑时定版。
    var arcMergeMode by remember(prefs) { mutableStateOf(WotaSettings.arcMergeMode(prefs)) }
    // 光弧「并入门槛」（补弧差分死区 D，0..32，默认 12）：离线修复在 start(...) 那一刻读
    // ArcMergeDeadband 的只读快照，所以滑杆必须在按「GPU 加速 / 纯 CPU」**之前**写进参数总线。
    // 播放页本来不接相机，这里只造一份本地总线走同一个 setter（发布快照），别处都不读它；
    // 落盘仍走会话影子 flush 这一条既有路径，不另造第二条。
    val arcParams = remember(prefs) {
        WotaParams(CoroutineScope(Dispatchers.Unconfined)).also { WotaSettings.applyDefaults(prefs, it) }
    }
    val arcPersist = remember(prefs, arcParams) { ParamsPersistSession(prefs, arcParams) }
    // 光弧修复中状态卡的副行读数（并入门槛）；写入口仍只走 params.setArcMergeDeadband
    val arcDeadband by arcParams.arcMergeDeadband.collectAsState()

    val pos by engine.positionMs.collectState(0L)
    val dur by engine.durationMs.collectState(clip.durationMs)
    val playing by engine.isPlaying.collectState(false)
    val state by engine.playbackState.collectState(Player.STATE_IDLE)
    val ab by engine.ab.collectState(AbRange())
    // 倍速弹窗改成就近弹：量住底栏最右那颗胶囊，弹窗跟着它走，不再手算底栏高度
    var speedAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    val speed by engine.speed.collectState(PlayerSpeedTiers.DEFAULT)
    val loop by engine.loopModeState.collectState(LoopMode.OFF)
    LaunchedEffect(ab, loop) {
        Diag.i(TAG_UI, "AB uiPublished=true engineA=${engine.ab.value.aMs} engineB=${engine.ab.value.bMs} uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled} engineLoop=${engine.ab.value.loopEnabled} singleLoop=${loop == LoopMode.ONE} engineSingleLoop=${engine.loopModeState.value == LoopMode.ONE}")
    }
    val fps by engine.fps.collectState(25f)
    val playError by engine.error.collectState(false)

    // 起播渐亮（29 §5.3-②）：每次从暂停/未播放进入播放都上报；「每页只吃第一次」的武装闸
    // 在 BrightnessRamp 收口——页面不记状态，暂停不重置、重进页面才重新武装的语义由闸保证
    LaunchedEffect(playing) {
        if (playing) onPlaybackStarted()
    }

    var controlsVisible by remember { mutableStateOf(true) }
    // 左右 Dock 折叠态：默认收起（不挡画面、视野开阔），轻点边缘半圆把手即可展开；仅页面会话态。
    var leftDockCollapsed by remember { mutableStateOf(true) }
    var rightDockCollapsed by remember { mutableStateOf(true) }
    // 顶栏展开/收起态：打开新视频时恒恢复为标准浮动展开态（false），仅由展开/收起钮控制，
    // 点击视频画面隐藏/恢复全部控件时不改变此状态。
    var topBarCollapsed by remember(clip.uri) { mutableStateOf(false) }
    val chrome = playerChromeOf(controlsVisible, topBarCollapsed)
    // 2026-12-21 响应式：侧 Dock 按实测顶/底栏高度避让，避免 800×360 横屏时底部项被进度卡/运输组盖住；
    // 首帧未量到用保守兜底（顶栏 56 / 底栏 84），真实高度下一帧接管。
    val playerDensity = LocalDensity.current
    var topChromePx by remember { mutableIntStateOf(0) }
    var bottomChromePx by remember { mutableIntStateOf(0) }
    val dockTopReserve = if (chrome.topBar) {
        with(playerDensity) { topChromePx.toDp() }.takeIf { it > 0.dp } ?: 56.dp
    } else if (chrome.floatingBack) 56.dp else 0.dp
    val dockBottomReserve = if (chrome.dock) {
        // onSizeChanged 在 padding 之前上报内容高，补回 8dp 底内距，确保 Dock 真实落在底栏上方而不相叠
        (with(playerDensity) { bottomChromePx.toDp() }.takeIf { it > 0.dp } ?: 76.dp) + 8.dp
    } else 0.dp
    var banner by remember { mutableStateOf<Int?>(null) }
    val zoom = remember { mutableFloatStateOf(1f) }
    // 双指平移（2026-10-04）：与缩放同一手势，域由 pinchZoom 内 clampPan 夹住，捏回 1x 自动归零
    val pan = remember { mutableStateOf(Offset.Zero) }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    // 进度条按住上滑→逐帧精调 + 实时帧预览状态
    var scrubPreviewPopup by remember { mutableStateOf(WotaSettings.playerScrubPreviewPopup(prefs)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == WotaSettings.KEY_PLAYER_SCRUB_PREVIEW_POPUP || key == null) {
                scrubPreviewPopup = WotaSettings.playerScrubPreviewPopup(sp)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        scrubPreviewPopup = WotaSettings.playerScrubPreviewPopup(prefs)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var frameScrubActive by remember { mutableStateOf(false) }
    var frameScrubMs by remember { mutableLongStateOf(0L) }
    var frameScrubWinX by remember { mutableFloatStateOf(0f) }
    var frameScrubWinY by remember { mutableFloatStateOf(0f) }
    var framePreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var resumeAfterFrameScrub by remember { mutableStateOf(false) }
    val liveVideoSeekTarget = remember { AtomicLong(Long.MIN_VALUE) }
    val scrubDecoder = remember(clip.uri) { ScrubFrameDecoder(app, clip.uri) }
    val scrubScheduler = remember(scrubDecoder) {
        LatestFrameScheduler<ImageBitmap>(
            decode = { ms ->
                withContext(scrubDecoder.dispatcher) {
                    scrubDecoder.decodeAtMs(ms)?.asImageBitmap()
                }
            },
            onResult = { _, bmp -> framePreviewBitmap = bmp }
        )
    }
    DisposableEffect(scrubDecoder) {
        onDispose {
            scrubScheduler.stop()
            scrubDecoder.closeAsync()
        }
    }
    // 开启「预览小窗」时：独立单线程串行解码最新缩略帧；关闭时停用小窗解码器
    LaunchedEffect(frameScrubActive, scrubPreviewPopup, scrubScheduler) {
        if (!shouldShowFramePreviewPopup(frameScrubActive, scrubPreviewPopup)) {
            scrubScheduler.stop()
            framePreviewBitmap = null
            return@LaunchedEffect
        }
        val job = scrubScheduler.start(this)
        scrubScheduler.request(frameScrubMs)
        try {
            job.join()
        } finally {
            scrubScheduler.stop()
        }
    }
    // 关闭「预览小窗」时：以主视频画面实时逐帧寻帧预览（45ms 最新值合并节流，末帧必达且零转圈闪烁）
    LaunchedEffect(frameScrubActive, scrubPreviewPopup, engine) {
        if (!shouldLiveSeekMainVideo(frameScrubActive, scrubPreviewPopup)) {
            liveVideoSeekTarget.set(Long.MIN_VALUE)
            return@LaunchedEffect
        }
        var lastSought = Long.MIN_VALUE
        liveVideoSeekTarget.set(frameScrubMs)
        while (isActive) {
            val target = liveVideoSeekTarget.get()
            if (target != Long.MIN_VALUE && target != lastSought) {
                engine.seekTo(target)
                lastSought = target
                delay(45L)
            } else {
                delay(16L)
            }
        }
    }
    var tagDialog by remember { mutableStateOf(false) }
    var purgeDialog by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    // 水平镜像（10-01 修订）：练习照镜用的会话态，不持久化——要不要记住偏好等用户提了再做
    var mirrored by remember { mutableStateOf(false) }

    // 掐头去尾剪辑导出（2026-10-04 方向 3）：区间复用底栏 A/B 标记，不引入第二套设点手势；
    // 执行走 ClipExporter 无损拷贝。**任务归 [ExportHost]（Activity 作用域）**：2026-10-30
    // 全面审查 🟡-1——此前挂在页面组合作用域上，快速返回/组合被拆会静默丢弃用户发起的导出。
    // 页面只负责展示进度、映射结果横幅、发起与取消。
    val hostContext = LocalContext.current
    val hostActivity = remember(hostContext) { hostContext.findActivity() }
    val storeOwner = LocalViewModelStoreOwner.current
    val exportHost = remember(hostActivity, storeOwner) {
        // 宿主优先挂 Activity 作用域（任务寿命=窗口）；拿不到宿主 Activity 再退回页面属主
        if (hostActivity is androidx.lifecycle.ViewModelStoreOwner) ExportHost.of(hostActivity)
        else ExportHost.of(checkNotNull(storeOwner) { "PlayerScreen 需要可用的 ViewModelStoreOwner" })
    }
    val exportState by exportHost.state.collectAsStateWithLifecycle()
    val sourceUri = clip.uri.toString()
    var exportMenu by remember(sourceUri) { mutableStateOf<ExportKind?>(null) }
    var lastAutoOpened by remember(sourceUri) { mutableLongStateOf(0L) }
    val latestExport = exportState.latestFor(sourceUri)
    LaunchedEffect(latestExport) {
        // 只因新任务打开一次。用户收起或另一条任务先结束时，旧窗不会再抢焦点。
        if (latestExport != null && latestExport.taskId > lastAutoOpened) {
            lastAutoOpened = latestExport.taskId
            exportMenu = latestExport.kind
        }
    }
    val clipMenu = exportMenu == ExportKind.CLIP
    // 导出方式：0 = 无损重封（既有）、1 = 后渲染（重编码）
    var clipMode by remember { mutableIntStateOf(0) }
    // 导出效果配置（2026-10-29 用户需求：后渲染导出必须有配置界面，不能直接开渲）：
    // 面板每次**打开**时从当前落盘值初始化（先改设置再导出仍是自然工作流），面板里的改动
    // 只作用于本次导出，不反写设置（见 sceneExportEffectsOf 的 KDoc）
    var clipGlow by remember(clipMenu) {
        mutableStateOf(decodeGlow(prefs.getString(WotaSettings.KEY_GLOW, null)).sanitize())
    }
    var clipDenoise by remember(clipMenu) {
        mutableStateOf(WotaSettings.videoDenoise(prefs) != com.wotagei.cam.core.VideoDenoise.OFF)
    }
    // 残影（R2 第三路）：与光晕同口径——面板打开时从落盘 KEY_ECHO 初始化，改动只作用本次导出
    var clipEcho by remember(clipMenu) {
        mutableStateOf(decodeEcho(prefs.getString(WotaSettings.KEY_ECHO, null)).sanitize())
    }
    val sceneEffects = remember(clipGlow, clipDenoise, clipEcho) { sceneExportEffectsOf(clipGlow, clipDenoise, clipEcho) }
    var clipAnchor by remember(sourceUri) { mutableStateOf(IntRect.Zero) }
    val clipExport = exportState.clip
    val trackExport = exportState.track
    var trackProgressAnchor by remember(sourceUri, trackExport?.request?.taskId) { mutableStateOf(IntRect.Zero) }
    // 剪辑导出的音轨选择（2026-10-18 用户定版）：只导**用户选中的那一条**，默认环境音；
    // 不再"只认第一条"（双轨素材的内录被静默丢）也不再"多轨全导"。与播放选轨（selectedAudio）
    // 分开：换播放轨不该偷偷改导出内容，反之亦然。
    var clipTrack by remember(clip.uri) { mutableStateOf(SelectedTrack.ENV) }

    // 内录选轨（批 4）：双音轨片才亮的「音轨 chip / 同步 / 导出」三控件。dualAudio 由打开时的
    // MediaExtractor 探测（IO 线程）——单音轨片与外来视频静默不显（回归红线，守卫钉住）；
    // cap-only 单音轨段（环境轨零样本废弃后）无法与普通录像区分，同一条红线覆盖：不显、不误标
    var dualAudio by remember(clip.uri) { mutableStateOf(false) }
    // 选轨是会话态：换片回环境轨（引擎 override 由 attach 清掉，两侧口径一致）
    var selectedAudio by remember(clip.uri) { mutableStateOf(SelectedTrack.ENV) }
    // 非 null = 已跑过同步（含低置信度按起点落 0），导出弹窗读数与导出平移共用它
    var syncedOffsetMs by remember(clip.uri) { mutableStateOf<Long?>(null) }
    // 偏移来源（自动校准/手动同步）；旧记录无 source 由 TrackSync.cachedSource 归一成 MANUAL
    var syncedSource by remember(clip.uri) { mutableStateOf<TrackSync.Source?>(null) }
    var syncRunning by remember(clip.uri) { mutableStateOf(false) }
    // 录制停止后的自动校准进度（PostStopSync 后台对象）：本片校准完成 → 重读偏移/来源
    val postStopRunning by PostStopSync.running.collectState(emptySet<String>())
    var trackPickMenu by remember { mutableStateOf(false) }
    var trackPickAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    var trackSyncAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    var trackExportAnchor by remember(sourceUri) { mutableStateOf(IntRect.Zero) }
    val audioGroups by engine.audioGroups.collectState(emptyList<Tracks.Group>())

    // 顺次展现；页面在前台完整呈现一条后才确认。退页或其他提示占用横幅时，结果仍留在宿主。
    val exportNotice = exportState.results.firstOrNull().takeIf { banner == null }
    val exportLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(exportHost, exportLifecycle, exportNotice?.request?.taskId) {
        val item = exportNotice ?: return@LaunchedEffect
        exportLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(2600)
            exportHost.acknowledge(item.request.taskId)
        }
    }

    // 光弧修复终态（Y23）：结果归 [ArcRepairHost]，本页只负责展示与按代数确认。退页/重建后
    // 结果仍在宿主里（不静默丢），别的片的结果也照实提示"哪条 + 结果"，但**绝不**自动打开
    // 修复弹层——只有那颗按钮能开窗（导出那边的"自动开进度窗"语义不搬过来）。
    val arcNotice = arcState.latestResult()?.takeIf { banner == null && exportNotice == null }
    LaunchedEffect(arcHost, exportLifecycle, arcNotice?.request?.taskId) {
        val item = arcNotice ?: return@LaunchedEffect
        exportLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(2600)
            arcHost.acknowledge(item.request.taskId)
        }
    }

    // 控件栏没有任何自动隐藏：显隐只由画面单击决定，静置、播放中、拖动进度、帧步进都不会让它消失
    val tapArbiter = remember { TapArbiter(DOUBLE_TAP_WINDOW_MS) }
    var toggleJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(tapArbiter) { onDispose { toggleJob?.cancel() } }

    LaunchedEffect(clip.uri) {
        engine.attach(clip.uri)
        engine.softPause(false)
    }
    // 打开时探测音轨数（IO 线程，MediaExtractor）：>=2 才亮三控件；顺带读上次同步的
    // 持久化偏移（keyed-by-uri），导出弹窗的「已同步 +Xms」读数不因退出页面丢失
    LaunchedEffect(clip.uri) {
        val snap = TrackSync.cachedSync(app, clip.uri)
        syncedOffsetMs = snap?.offsetMs
        syncedSource = snap?.source
        dualAudio = withContext(Dispatchers.IO) { TrackSync.countAudioTracks(app, clip.uri) >= 2 }
    }
    // 停止后的自动校准完成（PostStopSync.running 移除本片）→ 重读持久化结果。
    // 运行中不读：避免显示半成品；低置信/越界的自动校准不写盘，重读后保持原读数。
    LaunchedEffect(clip.uri, postStopRunning) {
        if (clip.uri.toString() !in postStopRunning) {
            val snap = TrackSync.cachedSync(app, clip.uri)
            syncedOffsetMs = snap?.offsetMs
            syncedSource = snap?.source
        }
    }
    DisposableEffect(ops) {
        ops.onMessage = { res -> banner = res }
        onDispose { ops.onMessage = null }
    }
    LaunchedEffect(banner) {
        if (banner != null) {
            delay(2600)
            banner = null
        }
    }
    LaunchedEffect(playError) {
        if (playError) banner = R.string.player_error
    }
    // 后台修复的终态提示由**宿主**的结果队列驱动（见下方 arcNotice）：结果留在宿主直到本页
    // 确认，退页/配置重建都不会丢；别的片的结果也不静默吞掉，但绝不自动打开修复弹层。

    val duration = if (dur > 0L) dur else clip.durationMs
    val fraction = dragFrac ?: if (duration > 0L) (pos.toFloat() / duration.toFloat()) else 0f
    val aFrac = if (ab.aMs >= 0 && duration > 0) ab.aMs.toFloat() / duration.toFloat() else null
    val bFrac = if (ab.bMs >= 0 && duration > 0) ab.bMs.toFloat() / duration.toFloat() else null

    // 屏上没有 M3 Surface/Scaffold 兜底，环境色必须在根上给一次；同时阻尼系统超大字体（≤1.05×）
    val dampedPlayerDensity = remember(playerDensity) {
        Density(playerDensity.density, playerDensity.fontScale.coerceAtMost(1.05f))
    }
    CompositionLocalProvider(
        LocalContentColor provides WotaText,
        LocalDensity provides dampedPlayerDensity
    ) {
        Box(Modifier.fillMaxSize().background(WotaBg)) {
            // 视频层：fillMaxSize + RESIZE_MODE_FIT（尺寸恒定硬约束；所有控件都是覆盖层，不参与避让）
            Box(
                Modifier
                    .fillMaxSize()
                    .pinchZoom(zoom, pan)
                    .pointerInput(Unit) {
                        // 只注册 onTap：双击由 TapArbiter 自己判，避免库的延迟语义与挂起定时器打架
                        detectTapGestures(onTap = {
                            val now = SystemClock.uptimeMillis()
                            toggleJob?.cancel()
                            if (tapArbiter.onPointerUp(now) == TapArbiter.Decision.PlayPause) {
                                engine.softPause(playing)
                            } else {
                                toggleJob = scope.launch {
                                    delay(DOUBLE_TAP_WINDOW_MS)
                                    if (tapArbiter.onToggleDue(SystemClock.uptimeMillis())) {
                                        controlsVisible = !controlsVisible
                                    }
                                }
                            }
                        })
                    }
            ) {
                WotaPlayerSurface(engine = engine, modifier = Modifier.fillMaxSize(), scale = zoom.floatValue, pan = pan.value, mirror = mirrored)
                // 转圈只代表"还没画面"：IDLE（未起播）与 BUFFERING（缓冲中）。
                // STATE_ENDED 是播完停在末帧，不是加载——判据漏了它就会在播完那一刻
                // 凭空转圈且不消失（用户 2026-10-01 反馈的"播完后出现加载动画"即此）；
                // 重播由 [PlayerEngine.softPause] 的 seek(0) 处理，与这枚圈无关
                if (!chrome.immersive && !shouldLiveSeekMainVideo(frameScrubActive, scrubPreviewPopup) && state != Player.STATE_READY && state != Player.STATE_ENDED) {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center).size(34.dp),
                        color = WotaAccent,
                        strokeWidth = 3.dp
                    )
                }
            }

            val cm = LocalMotion.current
            // 任意工具弹窗出现时，自动收起左右侧 Dock，并将两侧展开/收起把手置为 100% 透明，避免与弹窗重叠干扰
            val anyPopupOpen = speedMenu || clipMenu || trackPickMenu || exportMenu != null || arcMenu
            LaunchedEffect(anyPopupOpen) {
                if (anyPopupOpen) {
                    leftDockCollapsed = true
                    rightDockCollapsed = true
                }
            }
            // 播放时进一步降低全屏控件不透明度，减少观影遮挡；暂停/拖动/弹窗时恢复清晰
            val dimForPlayback = playing && !anyPopupOpen && dragFrac == null && !frameScrubActive
            val chromeAlpha by animateFloatAsState(
                targetValue = if (dimForPlayback) 0.56f else 1f,
                animationSpec = cm.float,
                label = "playerChromeAlpha"
            )
            val dockHandleAlpha by animateFloatAsState(
                targetValue = if (anyPopupOpen) 0f else chromeAlpha,
                animationSpec = cm.float,
                label = "playerDockHandleAlpha"
            )
            val floatingBackAlpha by animateFloatAsState(
                targetValue = if (playing) 0.52f else 0.94f,
                animationSpec = cm.float,
                label = "playerBackAlpha"
            )

            // 依据手机横屏摆放方向动态决定哪一侧远离边缘（避刘海/挖孔），另一侧直接贴边；无竖屏状态
            val dockMargins = rememberDockSideMargins()
            AnimatedVisibility(
                visible = chrome.dock,
                enter = fadeIn(cm.float),
                exit = fadeOut(cm.float),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = dockMargins.leftMargin, top = dockTopReserve, bottom = dockBottomReserve)
            ) {
                SideDock(
                    side = DockSide.Left,
                    collapsed = leftDockCollapsed,
                    onToggleCollapsed = { leftDockCollapsed = !leftDockCollapsed },
                    panelAlpha = chromeAlpha,
                    handleAlpha = dockHandleAlpha,
                    flushEdge = dockMargins.leftFlush,
                    dimCollapsed = dimForPlayback
                ) {
                    PlayerDockLetterItem(
                        letter = "A",
                        letterSize = 14.sp,
                        description = stringResource(R.string.player_ab_a),
                        selected = ab.aMs >= 0,
                        onClick = {
                            Diag.i(TAG_UI, "AB callback=markA engineReleased=${engine.released} uiPositionMs=$pos uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled}")
                            engine.markA()
                            Diag.i(TAG_UI, "AB afterCall=markA uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled} engineA=${engine.ab.value.aMs} engineB=${engine.ab.value.bMs} engineLoop=${engine.ab.value.loopEnabled}")
                        }
                    )
                    PlayerDockLetterItem(
                        letter = "B",
                        letterSize = 14.sp,
                        description = stringResource(R.string.player_ab_b),
                        selected = ab.bMs >= 0,
                        onClick = {
                            Diag.i(TAG_UI, "AB callback=markB engineReleased=${engine.released} uiPositionMs=$pos uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled}")
                            if (!engine.markB()) banner = R.string.player_ab_invalid
                            Diag.i(TAG_UI, "AB afterCall=markB uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled} engineA=${engine.ab.value.aMs} engineB=${engine.ab.value.bMs} engineLoop=${engine.ab.value.loopEnabled}")
                        }
                    )
                    PlayerDockIconItem(
                        image = Icons.Outlined.Repeat,
                        description = stringResource(R.string.player_ab_loop),
                        label = stringResource(R.string.player_ab_loop),
                        selected = ab.loopEnabled,
                        onClick = {
                            Diag.i(TAG_UI, "AB callback=toggleLoop engineReleased=${engine.released} uiPositionMs=$pos uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled}")
                            if (!engine.toggleAbLoop()) banner = R.string.player_ab_invalid
                            Diag.i(TAG_UI, "AB afterCall=toggleLoop uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled} engineA=${engine.ab.value.aMs} engineB=${engine.ab.value.bMs} engineLoop=${engine.ab.value.loopEnabled}")
                        }
                    )
                    PlayerDockIconItem(
                        image = Icons.Outlined.Close,
                        description = stringResource(R.string.player_ab_clear),
                        label = stringResource(R.string.player_ab_clear),
                        selected = false,
                        onClick = {
                            Diag.i(TAG_UI, "AB callback=clear engineReleased=${engine.released} uiPositionMs=$pos uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled}")
                            engine.clearAb()
                            Diag.i(TAG_UI, "AB afterCall=clear uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled} engineA=${engine.ab.value.aMs} engineB=${engine.ab.value.bMs} engineLoop=${engine.ab.value.loopEnabled}")
                        }
                    )
                    // 循环模式（画布 02 标注 5：旧「单视频循环」chip + 独立 repeat 图标合并为 1 枚 Dock 项）
                    PlayerDockIconItem(
                        image = if (loop == LoopMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                        description = stringResource(R.string.player_loop_one),
                        label = stringResource(R.string.player_loop_one),
                        selected = loop == LoopMode.ONE,
                        onClick = {
                            Diag.i(TAG_UI, "loop onClick singleLoop=${loop == LoopMode.ONE} engineSingleLoop=${engine.loopModeState.value == LoopMode.ONE} uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled}")
                            engine.loopMode = if (loop == LoopMode.ONE) LoopMode.OFF else LoopMode.ONE
                            Diag.i(TAG_UI, "loop afterCall uiSingleLoop=${loop == LoopMode.ONE} engineSingleLoop=${engine.loopModeState.value == LoopMode.ONE} uiA=${ab.aMs} uiB=${ab.bMs} uiLoop=${ab.loopEnabled} engineA=${engine.ab.value.aMs} engineB=${engine.ab.value.bMs} engineLoop=${engine.ab.value.loopEnabled}")
                        }
                    )
                }
            }

            // 右纵向 Dock：与左 Dock 按横屏方向互补（左上右下→右贴边；左下右上→右远离边缘）
            AnimatedVisibility(
                visible = chrome.dock,
                enter = fadeIn(cm.float),
                exit = fadeOut(cm.float),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = dockMargins.rightMargin, top = dockTopReserve, bottom = dockBottomReserve)
            ) {
                SideDock(
                    side = DockSide.Right,
                    collapsed = rightDockCollapsed,
                    onToggleCollapsed = { rightDockCollapsed = !rightDockCollapsed },
                    panelAlpha = chromeAlpha,
                    handleAlpha = dockHandleAlpha,
                    flushEdge = dockMargins.rightFlush,
                    dimCollapsed = dimForPlayback
                ) {
                    // 倍速：标签动态「倍速 1x」，选中 speed != DEFAULT；弹层锚在这颗上
                    PlayerDockIconItem(
                        image = Icons.Outlined.Speed,
                        description = stringResource(R.string.player_speed_title),
                        label = stringResource(R.string.player_speed_current, stringResource(speedLabelRes(speed))),
                        selected = speed != PlayerSpeedTiers.DEFAULT,
                        modifier = Modifier.pillAnchor { if (!anyPopupOpen && !rightDockCollapsed && it.width > 0) speedAnchor = it },
                        onClick = { speedMenu = !speedMenu }
                    )
                    // 水平镜像（10-01 修订）：练习动作时照镜看，选中=accent 蓝
                    PlayerDockIconItem(
                        image = Icons.Outlined.Flip,
                        description = stringResource(R.string.player_mirror),
                        label = stringResource(R.string.player_mirror),
                        selected = mirrored,
                        onClick = { mirrored = !mirrored }
                    )
                    // 内录选轨三控件（批 4，仅双音轨片渲染）：选轨/同步/导出；
                    // 整块仍被 dualAudio 门住（TrackToolsGuardTest 钉死），三枚锚点原串保留。
                    if (dualAudio) {
                        PlayerDockIconItem(
                            image = Icons.Outlined.GraphicEq,
                            description = stringResource(R.string.player_track_pick_title),
                            label = stringResource(
                                R.string.player_dock_track,
                                stringResource(
                                    if (selectedAudio == SelectedTrack.ENV) R.string.player_track_env else R.string.player_track_cap
                                )
                            ),
                            selected = selectedAudio == SelectedTrack.CAP,
                            modifier = Modifier.pillAnchor { if (!anyPopupOpen && !rightDockCollapsed && it.width > 0) trackPickAnchor = it },
                            onClick = { trackPickMenu = !trackPickMenu }
                        )
                        PlayerDockIconItem(
                            image = Icons.Outlined.Sync,
                            description = stringResource(R.string.player_track_sync),
                            label = stringResource(R.string.player_track_sync),
                            selected = syncRunning,
                            modifier = Modifier.pillAnchor { if (!anyPopupOpen && !rightDockCollapsed && it.width > 0) trackSyncAnchor = it },
                            onClick = {
                                val autoBusy = clip.uri.toString() in postStopRunning
                                if (autoBusy) {
                                    banner = R.string.player_track_sync_busy
                                } else if (!syncRunning) {
                                    syncRunning = true
                                    scope.launch {
                                        try {
                                            val r = TrackSync.run(app, clip.uri)
                                            when {
                                                r.ok && !r.lowConfidence -> {
                                                    syncedOffsetMs = r.offsetMs
                                                    syncedSource = TrackSync.Source.MANUAL
                                                    banner = R.string.player_sync_done
                                                }
                                                // 低置信度不硬凑数字：偏移已按录制起点落 0，讲明即可
                                                r.ok -> {
                                                    syncedOffsetMs = r.offsetMs
                                                    syncedSource = TrackSync.Source.MANUAL
                                                    banner = R.string.player_track_sync_low
                                                }
                                                !r.dualAudio -> banner = R.string.player_sync_no_audio
                                                else -> banner = r.reasonRes ?: R.string.player_track_sync_failed
                                            }
                                        } finally {
                                            syncRunning = false
                                        }
                                    }
                                }
                            }
                        )
                        PlayerDockIconItem(
                            image = Icons.Outlined.FileDownload,
                            description = stringResource(R.string.player_track_export),
                            label = stringResource(R.string.player_track_export),
                            selected = trackExport?.request?.sourceUri == sourceUri,
                            modifier = Modifier.pillAnchor { if (!anyPopupOpen && !rightDockCollapsed && it.width > 0) trackExportAnchor = it },
                            onClick = { exportMenu = ExportKind.TRACK.takeUnless { exportMenu == it } }
                        )
                    }
                    // 光弧修复入口（实验门保留）：进行中亮 accent
                    if (experimentalOn) {
                        PlayerDockIconItem(
                            image = Icons.Outlined.AutoFixHigh,
                            description = stringResource(R.string.player_arc_repair),
                            label = stringResource(R.string.player_arc_repair),
                            selected = arcRun != null,
                            modifier = Modifier.pillAnchor { if (!anyPopupOpen && !rightDockCollapsed && it.width > 0) arcAnchor = it },
                            onClick = { arcMenu = !arcMenu }
                        )
                    }
                    // 剪辑导出入口：区间 = A/B 标记；导出中亮 accent
                    PlayerDockIconItem(
                        image = Icons.Outlined.ContentCut,
                        description = stringResource(R.string.player_clip),
                        label = stringResource(R.string.player_clip),
                        selected = clipExport?.request?.sourceUri == sourceUri,
                        modifier = Modifier.pillAnchor { if (!anyPopupOpen && !rightDockCollapsed && it.width > 0) clipAnchor = it },
                        onClick = { exportMenu = ExportKind.CLIP.takeUnless { exportMenu == it } }
                    )
                }
            }

            // 底部进度卡（weight + r18 光学玻璃）+ 右下运输组；播放时自动柔和透明化
            AnimatedVisibility(
                visible = chrome.dock,
                enter = fadeIn(cm.float) + slideInVertically(cm.offset) { it },
                exit = fadeOut(cm.float) + slideOutVertically(cm.offset) { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { alpha = chromeAlpha }
            ) {
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bottomChromePx = it.height }
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                ) {
                    val narrow = isNarrowPlayerWidth(maxWidth.value)
                    val availableW = maxWidth
                    val displayPos = dragFrac?.let { (it * duration).toLong().coerceIn(0L, duration) } ?: pos
                    val progressCardContent: @Composable (Modifier) -> Unit = { m ->
                        ProgressCard(
                            modifier = m,
                            pos = displayPos,
                            duration = duration,
                            fps = fps,
                            fraction = fraction,
                            aFrac = aFrac,
                            bFrac = bFrac,
                            frameScrubActive = frameScrubActive,
                            showFrameTimecode = shouldLiveSeekMainVideo(frameScrubActive, scrubPreviewPopup),
                            onDrag = { dragFrac = it },
                            onDragEnd = { frac ->
                                engine.seekTo((frac * duration).toLong())
                                dragFrac = null
                                frameScrubActive = false
                                liveVideoSeekTarget.set(Long.MIN_VALUE)
                                if (resumeAfterFrameScrub) {
                                    resumeAfterFrameScrub = false
                                    engine.softPause(false)
                                }
                            },
                            onFrameScrubChange = { active, frac, pointerWinX, pointerWinY ->
                                val wasActive = frameScrubActive
                                frameScrubActive = active
                                val targetMs = (frac * duration).toLong().coerceIn(0L, duration)
                                frameScrubMs = targetMs
                                frameScrubWinX = pointerWinX
                                frameScrubWinY = pointerWinY
                                if (active) {
                                    if (!wasActive && playing) {
                                        resumeAfterFrameScrub = true
                                        engine.softPause(true)
                                    }
                                    if (scrubPreviewPopup) {
                                        scrubScheduler.request(targetMs)
                                    } else {
                                        liveVideoSeekTarget.set(targetMs)
                                    }
                                } else {
                                    liveVideoSeekTarget.set(Long.MIN_VALUE)
                                }
                            }
                        )
                    }
                    val transportContent: @Composable (Modifier) -> Unit = { m ->
                        TransportGroup(
                            modifier = m,
                            playing = playing,
                            onStepBack = { engine.stepFrame(false) },
                            onPlayPause = { engine.softPause(playing) },
                            onStepFwd = { engine.stepFrame(true) }
                        )
                    }
                    if (narrow) {
                        // 竖屏/小屏（<560dp）：进度卡独占一行，运输组居中另起一行；避免卡片被 220dp 运输组挤成 104dp 以下
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            progressCardContent(Modifier.fillMaxWidth().height(ProgressCardHeight))
                            transportContent(Modifier.width(minOf(TransportGroupWidth, availableW)).height(ProgressCardHeight))
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            progressCardContent(Modifier.weight(1f).height(ProgressCardHeight))
                            transportContent(Modifier.width(TransportGroupWidth).height(ProgressCardHeight))
                        }
                    }
                }
            }

            // 浮动圆角高透玻璃顶栏（以圆角悬浮样式作为标准展开态，废除旧贴顶硬通栏）。
            // 顶栏显隐 = chrome.topBar（控件可见 且 未收起，状态矩阵唯一真源）；播放时进一步透明化。
            AnimatedVisibility(
                visible = chrome.topBar,
                enter = fadeIn(cm.float) + slideInVertically(cm.offset) { -it },
                exit = fadeOut(cm.float) + slideOutVertically(cm.offset) { -it },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .graphicsLayer { alpha = chromeAlpha }
            ) {
                Column(Modifier.fillMaxWidth().onSizeChanged { topChromePx = it.height }) {
                    PlayerTopBar(
                        modifier = Modifier,
                        clip = clip,
                        fps = fps,
                        onBack = onBack,
                        onLike = { ops.setLike(clip, it) },
                        onTag = { tagDialog = true },
                        onShare = { ops.share(listOf(clip)) },
                        onTrash = {
                            if (clip.isTrashed) ops.restoreFromTrash(listOf(clip)) else ops.moveToTrash(listOf(clip))
                        },
                        onPurge = { purgeDialog = true },
                        onCompare = { onCompare(clip) },
                        // 收起：仅保留左上返回按钮与右上展开按钮
                        onCollapse = {
                            topBarCollapsed = true
                            WotaSettings.setPlayerTopBarCollapsed(prefs, true)
                        }
                    )
                }
            }

            // 顶栏手动收起态（控件可见且顶栏已收起）：不再显示标题栏，仅保留左上圆形返回钮（右侧配 PullOutButton）。
            AnimatedVisibility(
                visible = chrome.floatingBack && !chrome.immersive,
                enter = fadeIn(cm.float),
                exit = fadeOut(cm.float),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .graphicsLayer { alpha = floatingBackAlpha }
            ) {
                WotaIconButton(
                    image = Icons.AutoMirrored.Outlined.ArrowBack,
                    description = stringResource(R.string.gallery_desc_back),
                    onClick = onBack,
                    size = 40.dp,
                    glyph = 18.dp,
                    modifier = Modifier.padding(start = 10.dp, top = 6.dp)
                )
            }

            // 顶栏收起时的展开钮：置于画面顶部右侧高透明，播放时进一步淡化，不挤占进度条也不遮挡观看。
            if (chrome.pullOut) {
                PullOutButton(
                    onClick = {
                        topBarCollapsed = false
                        WotaSettings.setPlayerTopBarCollapsed(prefs, false)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(top = 6.dp, end = 10.dp)
                        .graphicsLayer { alpha = chromeAlpha }
                )
            }

            // 进度条按住上滑逐帧精调时的实时帧画面预览浮窗（开启「预览小窗」时 1:1 跟随手指；关闭则由主画面实时预览）
            if (shouldShowFramePreviewPopup(frameScrubActive, scrubPreviewPopup) && chrome.dock) {
                FramePreviewOverlay(
                    bitmap = framePreviewBitmap,
                    timeMs = frameScrubMs,
                    fps = fps,
                    pointerWindowX = frameScrubWinX,
                    pointerWindowY = frameScrubWinY,
                    bottomOffsetDp = dockBottomReserve + 8.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 沉浸态（点视频画面隐藏全部元素）：仅保留左上圆形返回键，不显示顶栏/展开钮/进度条/Dock。
            AnimatedVisibility(
                visible = chrome.immersive,
                enter = fadeIn(cm.float),
                exit = fadeOut(cm.float),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .graphicsLayer { alpha = floatingBackAlpha }
            ) {
                WotaIconButton(
                    image = Icons.AutoMirrored.Outlined.ArrowBack,
                    description = stringResource(R.string.gallery_desc_back),
                    onClick = onBack,
                    size = 40.dp,
                    glyph = 18.dp,
                    modifier = Modifier.padding(start = 10.dp, top = 6.dp)
                )
            }

            if (controlsVisible && speedMenu) {
                SpeedTierPopup(
                    anchor = speedAnchor,
                    current = speed,
                    onPick = { tier ->
                        engine.setSpeed(tier)
                        speedMenu = false
                    },
                    onDismiss = { speedMenu = false }
                )
            }
            // 两类导出只占一个弹层。等待锚点布局完成后再创建有焦点的窗口。
            if (chrome.dock && clipMenu && clipAnchor != IntRect.Zero) {
                ClipExportPopup(
                    anchor = clipAnchor,
                    aMs = ab.aMs,
                    bMs = ab.bMs,
                    durationMs = duration,
                    export = clipExport,
                    track = clipTrack,
                    dualReady = audioGroups.size >= 2,
                    mode = clipMode,
                    sceneEffects = sceneEffects,
                    glowCfg = clipGlow,
                    denoiseOn = clipDenoise,
                    echoCfg = clipEcho,
                    onGlowChange = { clipGlow = it.sanitize() },
                    onDenoiseChange = { clipDenoise = it },
                    onEchoChange = { clipEcho = it.sanitize() },
                    onPickMode = { clipMode = it },
                    onPickTrack = { clipTrack = it },
                    onExport = {
                        // 区间、选轨、偏移、方式和效果在起跑时定版。弹层原位切换到进度。
                        val offset = TrackSync.cachedOffsetMs(app, clip.uri) ?: 0L
                        if (exportHost.startClip(
                                clip = clip,
                                aMs = ab.aMs,
                                bMs = ab.bMs,
                                track = clipTrack,
                                offsetMs = offset,
                                postRender = clipMode == 1,
                                effects = sceneExportEffectsOf(clipGlow, clipDenoise, clipEcho)
                            )
                        ) engine.softPause(true)
                    },
                    onCancel = { clipExport?.request?.let(exportHost::cancel) },
                    onDismiss = { if (exportMenu == ExportKind.CLIP) exportMenu = null }
                )
            }

            // 音轨选择就近弹层（批 4）：锚在音轨 chip 上；内录项在引擎尚未上报第二条音频组时置灰
            if (controlsVisible && trackPickMenu) {
                TrackPickPopup(
                    anchor = trackPickAnchor,
                    selected = selectedAudio,
                    dualReady = audioGroups.size >= 2,
                    onPick = { track ->
                        selectedAudio = track
                        // 环境=容器第一条音轨=ExoPlayer 默认选择（清 override 回默认）；
                        // 内录=强制选中第二条音频组（组内单轨，trackIndex 恒 0）。
                        // 组下标一律经 CompareAudio.audioGroupIndexOf（环境=0/内录=1）——禁止再裸写 (1, 0)
                        // 字面量：那是「选了没效果」的温床（TrackToolsGuardTest 钉着三处都不许出现该字面量）
                        if (track == SelectedTrack.CAP) engine.setAudioTrackOverride(audioGroupIndexOf(AudioTrackKind.CAP), 0) else engine.clearAudioOverride()
                        trackPickMenu = false
                    },
                    onDismiss = { trackPickMenu = false }
                )
            }
            // 锚在选轨按钮；当前片没有这个入口时，运行中的任务仍可由常驻进度打开。
            val trackAnchor = if (dualAudio && trackExportAnchor != IntRect.Zero) {
                trackExportAnchor
            } else {
                trackProgressAnchor
            }
            if (chrome.dock && exportMenu == ExportKind.TRACK && trackAnchor != IntRect.Zero &&
                (dualAudio || trackExport != null)
            ) {
                TrackExportPopup(
                    anchor = trackAnchor,
                    track = selectedAudio,
                    syncedOffsetMs = syncedOffsetMs,
                    syncedSource = syncedSource,
                    export = trackExport,
                    onExport = {
                        if (exportHost.startTrack(
                                clip = clip,
                                track = selectedAudio,
                                offsetMs = syncedOffsetMs,
                                offsetSource = syncedSource
                            )
                        ) engine.softPause(true)
                    },
                    onCancel = { trackExport?.request?.let(exportHost::cancel) },
                    onDismiss = { if (exportMenu == ExportKind.TRACK) exportMenu = null }
                )
            }

            if (controlsVisible && arcMenu && experimentalOn) {
                ArcRepairPopup(
                    anchor = arcAnchor,
                    dstFps = arcDstFps,
                    params = arcParams,
                    running = arcRun != null,
                    cancelling = arcRun?.cancelling == true,
                    mergeMode = arcMergeMode,
                    onPersist = { arcPersist.flush() },
                    onPickFps = { arcDstFps = it },
                    onPickMode = {
                        arcMergeMode = it
                        WotaSettings.setArcMergeMode(prefs, it)
                    },
                    onPick = { useGpu ->
                        arcMenu = false
                        // 重复启动保护：执行槽在宿主侧（跨退页/重建），已有任务（本片或别片）一律
                        // 按忙提示，绝不再排第二轮。终态送达后槽位自动归还，可以接着修下一条。
                        val accepted = arcState.running == null &&
                            arcHost.start(
                                clip,
                                useGpu,
                                arcDstFps,
                                capOffsetMs = syncedOffsetMs?.toInt() ?: 0,
                                mergeMode = arcMergeMode
                            )
                        if (!accepted) banner = R.string.player_arc_busy
                    },
                    onPickL5 = { target ->
                        arcMenu = false
                        // L5 只走 CPU 合成（GPU 合成面尚未接）；容器 fps 用 24，
                        // 真实 PTS 由 OutputConformPlan 的 24.000/23.976 精确有理数决定。
                        val accepted = arcState.running == null &&
                            arcHost.start(
                                clip,
                                useGpu = false,
                                dstFps = 24,
                                capOffsetMs = syncedOffsetMs?.toInt() ?: 0,
                                mergeMode = arcMergeMode,
                                l5Target = target
                            )
                        if (!accepted) banner = R.string.player_arc_busy
                    },
                    // 取消按 (来源 URI, 代数) 落到宿主：只撤销本片这一轮，旧代数的迟到取消无效
                    onCancel = { arcRun?.let { arcHost.cancel(it.request) } },
                    onDismiss = { arcMenu = false }
                )
            }

            // 沉浸态隐藏全部状态卡/进度/提示（"所有元素"仅留视频与圆形返回键）。
            if (!chrome.immersive) {
            // 状态卡片区（画布 18）：反馈条 / 光弧修复中 / 剪辑导出中 / 选轨导出中，自下而上堆叠，
            // 位于底部控件之上（不遮中心画面）。文案钉在快照上，否则退场那帧会闪成空条。
            val msg = when {
                banner != null -> stringResource(checkNotNull(banner))
                exportNotice != null -> {
                    val result = stringResource(exportResultRes(exportNotice))
                    if (exportNotice.request.sourceUri == sourceUri) result else stringResource(
                        R.string.player_export_other_source, exportNotice.request.sourceName, result
                    )
                }
                arcNotice != null -> {
                    val base = stringResource(arcResultRes(arcNotice.payload))
                    val result = if (arcNotice.payload.syntheticFrames > 0) {
                        base + stringResource(R.string.player_arc_synthetic_suffix, arcNotice.payload.syntheticFrames)
                    } else {
                        base
                    }
                    if (arcNotice.request.sourceUri == sourceUri) result else stringResource(
                        R.string.player_export_other_source, arcNotice.request.sourceName, result
                    )
                }
                else -> null
            }
            val msgTone = when {
                banner != null -> playerNoticeTone(checkNotNull(banner))
                exportNotice != null -> playerNoticeTone(exportResultRes(exportNotice))
                arcNotice != null -> playerNoticeTone(arcResultRes(arcNotice.payload))
                else -> NoticeTone.Neutral
            }
            var msgSnapshot by remember { mutableStateOf("") }
            var msgToneSnapshot by remember { mutableStateOf(NoticeTone.Neutral) }
            if (msg != null) {
                msgSnapshot = msg
                msgToneSnapshot = msgTone
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val toastRisePx = with(LocalDensity.current) { cm.toastRiseDp.dp.roundToPx() }
                AnimatedVisibility(
                    visible = msg != null,
                    enter = fadeIn(cm.float) + slideInVertically(cm.toastRiseOffset) { toastRisePx },
                    exit = fadeOut(cm.float) + slideOutVertically(cm.toastRiseOffset) { toastRisePx }
                ) {
                    PlayerBannerCard(
                        text = msgSnapshot,
                        tone = msgToneSnapshot
                    )
                }
                // 光弧修复中（画布 18 3.4）：进度条 + 副行 + 取消本次修复
                if (arcRun != null) {
                    ArcRepairProgressCard(
                        run = arcRun,
                        mergeMode = arcMergeMode,
                        deadband = arcDeadband,
                        onCancel = { arcRun?.let { arcHost.cancel(it.request) } }
                    )
                }
                // 剪辑/选轨导出进行中（画布 18 3.3）：升级为状态卡，保留原函数名与调用形态
                if (clipExport != null) {
                    ExportProgressLine(
                        task = clipExport,
                        currentSourceUri = sourceUri,
                        modifier = Modifier.fillMaxWidth(),
                        onOpen = { exportMenu = ExportKind.CLIP },
                        onCancel = { clipExport?.request?.let(exportHost::cancel) }
                    )
                }
                if (trackExport != null) {
                    ExportProgressLine(
                        task = trackExport,
                        currentSourceUri = sourceUri,
                        modifier = Modifier.fillMaxWidth()
                            .pillAnchor { trackProgressAnchor = it },
                        onOpen = { exportMenu = ExportKind.TRACK },
                        onCancel = { trackExport?.request?.let(exportHost::cancel) }
                    )
                }
            }
            }
            // 偏离 1x 即显示（画布 02 缩放徽标：wotaGlass thin r8；源码条件保留）：缩小也是合法观感（下限 0.1x）
            if (!chrome.immersive && (zoom.floatValue > 1.01f || zoom.floatValue < 0.99f)) {
                Text(
                    text = stringResource(R.string.player_zoom_badge, zoom.floatValue),
                    style = PlayerZoomBadgeStyle,
                    color = WotaColor.textHi,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(top = 60.dp, end = 16.dp)
                        .wotaGlass(tier = WotaGlass.thin, shape = RoundedCornerShape(WotaShape.level4))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
    if (tagDialog) MediaTagDialog(clip = clip, ops = ops, onDismiss = { tagDialog = false })

    if (purgeDialog) {
        // 画布 09/10：与相册共用同一枚玻璃彻底删除确认框（r32/品牌主按钮/不可恢复徽标），
        // 不再落回原生 Material3 AlertDialog；删除时序（pop+NonCancellable 收尾）原样保留。
        PurgeDialog(
            title = stringResource(R.string.gallery_purge_title),
            fileName = clip.name,
            fileSize = formatSize(clip.sizeBytes),
            onDismiss = { purgeDialog = false },
            onConfirm = {
                purgeDialog = false
                // 时序定版（删文件 → 250ms → pop → 900ms → 刷列表）在 MediaActions.finishDelete 内。
                // onBack 一出栈，本屏 rememberCoroutineScope 连同收尾的 delay 一起被取消；
                // MediaActions 内 NonCancellable 保证最终刷新闸门仍会释放。
                ops.deleteForever(listOf(clip), pop = onBack)
            },
        )
    }
}

/**
 * AB 段循环四按钮（CompareScreen 复用）：A / B / 循环 / 清除。
 * 2026-12-21 收敛到 P0 [WotaChip]（glassThin；选中 accent 18% 底 + accent 55% 边 + 白字），
 * 保留四个 onClick 语义与 player_ab_* 文案；播放页主屏不再用它（改用左 Dock 项）。
 */
@Composable
internal fun AbRow(
    ab: AbRange,
    onA: () -> Unit,
    onB: () -> Unit,
    onLoop: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        WotaChip(
            label = stringResource(R.string.player_ab_a),
            selected = ab.aMs >= 0,
            onClick = {
                Diag.i(TAG_UI, "AB onClick=markA active=${ab.aMs >= 0}")
                onA()
            }
        )
        WotaChip(
            label = stringResource(R.string.player_ab_b),
            selected = ab.bMs >= 0,
            onClick = {
                Diag.i(TAG_UI, "AB onClick=markB active=${ab.bMs >= 0}")
                onB()
            }
        )
        WotaChip(
            label = stringResource(R.string.player_ab_loop),
            selected = ab.loopEnabled,
            onClick = {
                Diag.i(TAG_UI, "AB onClick=toggleLoop active=${ab.loopEnabled}")
                onLoop()
            }
        )
        WotaChip(
            label = stringResource(R.string.player_ab_clear),
            selected = false,
            onClick = {
                Diag.i(TAG_UI, "AB onClick=clear active=false")
                onClear()
            }
        )
    }
}

// region 画布 02 / 18 / 88 / 89 播放器主屏组件

internal enum class DockSide { Left, Right }

/**
 * 左右纵向 Dock（画布 02/88/89）：面板 62×363 r16 glassThick + 内缘把手 36×71 r18 brand20%。
 *
 * - 折叠行程 = 面板自身宽 62（左面板向左、右面板向右），把手贴面板内缘随面板同步位移，
 *   折叠后把手仍留在屏内（≥36×71 可点，命中带放宽到 48 宽）；
 * - 展开/收起同一曲线，动效只走 [LocalMotion] 的 offset 槽（§9 v2.3：LIQUID spring 0.42/0.80、
 *   FLUENT 415ms WotaEasing、PLAIN 120ms Linear、reduced 0），不写死旧 0.42/0.88/0.52s；
 * - 折叠态只存页面会话（remember），不落盘。
 */
/** 左右 Dock 边距与贴边语义（无竖屏状态）：远离边缘侧避刘海/挖孔，另一侧直接贴边。 */
internal data class DockSideMargins(
    val leftMargin: Dp,
    val rightMargin: Dp,
    val leftFlush: Boolean,
    val rightFlush: Boolean,
)

/**
 * 依据横屏摆放朝向与实测刘海深度计算左右 Dock 边距（纯函数，JVM 单测直验）：
 * - [Surface.ROTATION_90]（左上右下：机身顶部/刘海在左）→ 左 Dock 远离边缘、右 Dock 贴边；
 * - [Surface.ROTATION_270]（左下右上：机身顶部/刘海在右）→ 右 Dock 远离边缘、左 Dock 贴边；
 * - 远离侧边距收紧为 `maxOf(cutoutSideDp, 14.dp) + 4.dp`（约 18~24dp，不再夸张占画面）。
 */
internal fun dockSideMarginsFor(
    surfaceRotation: Int,
    cutoutLeftDp: Dp,
    cutoutRightDp: Dp,
): DockSideMargins {
    val awayLeft = when (surfaceRotation) {
        Surface.ROTATION_270 -> false
        Surface.ROTATION_90 -> true
        else -> cutoutLeftDp >= cutoutRightDp
    }
    return if (awayLeft) {
        DockSideMargins(
            leftMargin = maxOf(cutoutLeftDp, 14.dp) + 4.dp,
            rightMargin = 0.dp,
            leftFlush = false,
            rightFlush = true,
        )
    } else {
        DockSideMargins(
            leftMargin = 0.dp,
            rightMargin = maxOf(cutoutRightDp, 14.dp) + 4.dp,
            leftFlush = true,
            rightFlush = false,
        )
    }
}

@Suppress("DEPRECATION")
private fun readPlayerSurfaceRotation(context: Context): Int = try {
    context.findActivity()?.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_90
} catch (_: Throwable) {
    Surface.ROTATION_90
}

/** 监听正反横屏旋转（ROTATION_90 ↔ ROTATION_270）并实时返回左右 Dock 贴边配置（播放器与对比页共享）。 */
@Composable
internal fun rememberDockSideMargins(): DockSideMargins {
    val context = LocalContext.current
    var surfaceRotation by remember(context) { mutableIntStateOf(readPlayerSurfaceRotation(context)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                surfaceRotation = readPlayerSurfaceRotation(context)
            }
        }
        manager?.registerDisplayListener(listener, null)
        onDispose { manager?.unregisterDisplayListener(listener) }
    }
    val density = LocalDensity.current
    val cutout = WindowInsets.displayCutout
    val cutoutLeftDp = with(density) { cutout.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toDp() }
    val cutoutRightDp = with(density) { cutout.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toDp() }
    return dockSideMarginsFor(surfaceRotation, cutoutLeftDp, cutoutRightDp)
}

@Composable
internal fun SideDock(
    side: DockSide,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    panelAlpha: Float = 1f,
    handleAlpha: Float = 1f,
    compact: Boolean = false,
    flushEdge: Boolean = false,
    dimCollapsed: Boolean = false,
    panelContent: @Composable ColumnScope.() -> Unit
) {
    val motion = LocalMotion.current
    val panelWidth = if (compact) 50.dp else DockPanelWidth
    val expandedEdgePad = if (flushEdge && !collapsed) 4.dp else 0.dp
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxHeight()
            .padding(
                start = if (side == DockSide.Left) expandedEdgePad else 0.dp,
                end = if (side == DockSide.Right) expandedEdgePad else 0.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        val panelMaxHeight = maxHeight
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (collapsed) 0.dp else DockHandleGap)
        ) {
            if (side == DockSide.Right) {
                DockHandle(
                    side = side,
                    collapsed = collapsed,
                    handleAlpha = handleAlpha,
                    flushEdge = flushEdge,
                    dimCollapsed = dimCollapsed,
                    onToggle = onToggleCollapsed
                )
            }
            AnimatedVisibility(
                visible = !collapsed,
                enter = fadeIn(motion.float) + expandHorizontally(
                    animationSpec = motion.intSize,
                    expandFrom = if (side == DockSide.Left) Alignment.Start else Alignment.End
                ),
                exit = fadeOut(motion.float) + shrinkHorizontally(
                    animationSpec = motion.intSize,
                    shrinkTowards = if (side == DockSide.Left) Alignment.Start else Alignment.End
                )
            ) {
                DockPanel(
                    maxPanelHeight = panelMaxHeight,
                    panelWidth = panelWidth,
                    panelAlpha = panelAlpha,
                    compact = compact,
                    content = panelContent
                )
            }
            if (side == DockSide.Left) {
                DockHandle(
                    side = side,
                    collapsed = collapsed,
                    handleAlpha = handleAlpha,
                    flushEdge = flushEdge,
                    dimCollapsed = dimCollapsed,
                    onToggle = onToggleCollapsed
                )
            }
        }
    }
}

/** Dock 面板：现代液态玻璃悬浮舱（中性烟熏光学材质 + 45° 镜面折射边，纯黑与亮画面下皆对称清晰）。 */
@Composable
private fun DockPanel(
    maxPanelHeight: Dp,
    panelWidth: Dp,
    panelAlpha: Float,
    compact: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    val minPanelHeight = minOf(if (compact) 160.dp else DockPanelMinHeight, maxPanelHeight)
    val panelCorner = if (compact) 22.dp else 24.dp
    GlassSurface(
        modifier = Modifier
            .width(panelWidth)
            .heightIn(min = minPanelHeight, max = maxPanelHeight)
            .graphicsLayer { alpha = panelAlpha }
            .pointerInput(Unit) {},
        tier = WotaGlass.regular,
        corner = panelCorner,
        tint = ComposeColor(0xFF1F1F26),
        alphaOverride = 0.64f,
        borderAlphaOverride = 0.32f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minPanelHeight)
                .padding(vertical = if (compact) 6.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 1.5.dp else DockItemGap, Alignment.CenterVertically)
        ) {
            content()
        }
    }
}

/**
 * 折叠把手（优化版，消除浮在视频画面中央的观感干扰）：
 * - 收起态：瘦身为超纤薄 `14dp` 轻透边缘微光拉耳（仍保留 `40dp` 透明点击热区保证灵敏）；
 *   贴边侧采用单侧平切贴缘半圆弧耳标紧贴屏幕物理边缘，远离侧亦以极低存在感微光条呈现，播放态进一步淡至近隐形；
 * - 展开态：恢复 `20dp` 全圆角轻巧折叠钮贴靠 Dock 面板内缘。
 */
@Composable
private fun DockHandle(
    side: DockSide,
    collapsed: Boolean,
    handleAlpha: Float,
    flushEdge: Boolean,
    dimCollapsed: Boolean,
    onToggle: () -> Unit
) {
    val shape = when {
        collapsed && flushEdge && side == DockSide.Left ->
            RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 12.dp, bottomEnd = 12.dp)
        collapsed && flushEdge && side == DockSide.Right ->
            RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 0.dp, bottomEnd = 0.dp)
        else -> RoundedCornerShape(percent = 50)
    }
    val visualWidth = if (collapsed) DockHandleCollapsedWidth else DockHandleWidth
    val effectiveAlpha = when {
        !collapsed -> handleAlpha
        dimCollapsed -> (handleAlpha * 0.62f).coerceAtMost(0.38f)
        else -> (handleAlpha * 0.90f)
    }
    Box(
        modifier = Modifier
            .size(width = DockHandleHitWidth, height = DockHandleHeight)
            .graphicsLayer { alpha = effectiveAlpha }
            .clickable(
                enabled = handleAlpha > 0.05f,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            ),
        contentAlignment = if (side == DockSide.Left) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            Modifier
                .size(width = visualWidth, height = DockHandleHeight)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = shape,
                    tint = ComposeColor(0xFF14141A),
                    tintAlpha = if (collapsed) 0.58f else DockHandleAlpha,
                    borderColor = ComposeColor.White,
                    borderAlpha = if (collapsed) 0.42f else 0.40f
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    side == DockSide.Left && collapsed -> Icons.Outlined.ChevronRight
                    side == DockSide.Left -> Icons.Outlined.ChevronLeft
                    collapsed -> Icons.Outlined.ChevronLeft
                    else -> Icons.Outlined.ChevronRight
                },
                contentDescription = stringResource(
                    if (collapsed) R.string.player_dock_expand else R.string.player_dock_collapse
                ),
                tint = ComposeColor.White.copy(alpha = 0.94f),
                modifier = Modifier.size(if (collapsed) 12.dp else DockHandleGlyph)
            )
        }
    }
}

/**
 * Dock 项：现代极简无冗余叠框设计。
 * 外舱已承载液态玻璃材质，未选中项直接通透呈现纯白线性图标；
 * 仅选中态在图标槽浮现精致清透霜白玻璃圆斑，且严格与文字保持间距不压线。
 */
@Composable
private fun PlayerDockItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    selected: Boolean = false,
    borderAlpha: Float = 0.36f,
    compact: Boolean = false,
    glyph: @Composable () -> Unit
) {
    val itemSize = if (compact) 19.dp else DockItemSize
    val maxLabelW = if (compact) 46.dp else DockPanelWidth
    val minHitW = if (compact) 44.dp else WotaHit.min
    Column(
        modifier = modifier
            .widthIn(min = minHitW)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else DockLabelGap)
    ) {
        Box(
            modifier = Modifier
                .size(itemSize)
                .then(
                    if (selected) {
                        Modifier.wotaGlass(
                            tier = WotaGlass.thin,
                            shape = CircleShape,
                            tint = ComposeColor.White,
                            tintAlpha = 0.20f,
                            borderColor = ComposeColor.White,
                            borderAlpha = borderAlpha
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            glyph()
        }
        if (label != null) {
            Text(
                text = label,
                style = if (compact) {
                    PlayerDockLabelStyle.copy(fontSize = 6.8.sp, lineHeight = 8.sp)
                } else PlayerDockLabelStyle,
                color = if (selected) ComposeColor.White else ComposeColor(0xFFC8C8D0),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = maxLabelW)
            )
        }
    }
}

@Composable
internal fun PlayerDockIconItem(
    image: ImageVector,
    description: String,
    label: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderAlpha: Float = 0.36f,
    compact: Boolean = false
) {
    PlayerDockItem(
        onClick = onClick,
        modifier = modifier,
        label = label,
        selected = selected,
        borderAlpha = borderAlpha,
        compact = compact
    ) {
        Icon(
            imageVector = image,
            contentDescription = description,
            tint = if (selected) ComposeColor.White else ComposeColor.White.copy(alpha = 0.88f),
            modifier = Modifier.size(if (compact) 11.5.dp else DockItemGlyph)
        )
    }
}

@Composable
internal fun PlayerDockLetterItem(
    letter: String,
    letterSize: TextUnit,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    PlayerDockItem(
        onClick = onClick,
        modifier = modifier,
        label = null,
        selected = selected,
        borderAlpha = 0.20f,
        compact = compact
    ) {
        Text(
            text = letter,
            style = MonoStyle.copy(
                fontSize = if (compact) 11.5.sp else letterSize,
                lineHeight = if (compact) 11.5.sp else letterSize,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (selected) ComposeColor.White else ComposeColor(0xFFE5E5EA),
            modifier = Modifier.semantics { contentDescription = description }
        )
    }
}

/** 顶栏裸图标钮（画布 02）：48dp 命中盒 + 18dp 裸 glyph（选中 accent，危险/专色走 tint）。 */
@Composable
private fun PlayerTopBarIcon(
    image: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: ComposeColor = WotaColor.textHi,
    glyph: Dp = TopBarGlyphSize,
    selected: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(TopBarIconHit)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = image,
            contentDescription = description,
            tint = if (selected) WotaColor.accent else tint,
            modifier = Modifier.size(glyph)
        )
    }
}

/** 底部进度卡：满宽审片时间轴（展开顶栏钮已移至顶部右侧，绝不挤占进度条宽度），支持上滑逐帧精调。 */
@Composable
private fun ProgressCard(
    modifier: Modifier = Modifier,
    pos: Long,
    duration: Long,
    fps: Float,
    fraction: Float,
    aFrac: Float?,
    bFrac: Float?,
    frameScrubActive: Boolean,
    showFrameTimecode: Boolean = false,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onFrameScrubChange: (active: Boolean, frac: Float, pointerWindowX: Float, pointerWindowY: Float) -> Unit
) {
    GlassSurface(
        modifier = modifier,
        tier = PlayerBarGlass,
        corner = 24.dp,
        tint = ComposeColor(0xFF26262E),
        alphaOverride = 0.56f,
        borderAlphaOverride = if (frameScrubActive) 0.58f else 0.30f,
        borderColor = if (frameScrubActive) ComposeColor(0xFF60A5FA) else ComposeColor.White
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp).pointerInput(Unit) {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showFrameTimecode) formatScrubTimecode(pos, fps) else formatDuration(pos),
                style = PlayerTimeStyle,
                color = if (frameScrubActive) ComposeColor(0xFF93C5FD) else ComposeColor(0xFFF3F5F9),
                maxLines = 1
            )
            WotaSeekBar(
                fraction = fraction,
                aFraction = aFrac,
                bFraction = bFrac,
                durationMs = duration,
                fps = fps,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
                onFrameScrubChange = onFrameScrubChange,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            Text(formatDuration(duration), style = PlayerTimeStyle, color = ComposeColor(0xFF8B95A5), maxLines = 1)
        }
    }
}

/** 顶栏收起时的展开钮：置于画面顶部右侧，高透明度轻盈玻璃圆钮，不挤占进度条且不干扰观影。 */
@Composable
private fun PullOutButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(ComposeColor(0xFF0A0D14).copy(alpha = 0.28f))
                .border(0.5.dp, ComposeColor.White.copy(alpha = 0.20f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = stringResource(R.string.player_top_bar_expand),
                tint = ComposeColor.White.copy(alpha = 0.58f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 进度条按住上滑逐帧精调的实时帧预览浮窗（16:9 实时解码缩略帧 + 时间码/帧序号，1:1 窗口像素跟手）。 */
@Composable
private fun FramePreviewOverlay(
    bitmap: ImageBitmap?,
    timeMs: Long,
    fps: Float,
    pointerWindowX: Float,
    pointerWindowY: Float,
    bottomOffsetDp: Dp,
    modifier: Modifier = Modifier
) {
    val safeFps = fps.coerceIn(12f, 120f)
    val frameIndex = ((timeMs / 1000.0) * safeFps).roundToInt().coerceAtLeast(0)
    val frameInSec = frameIndex % safeFps.roundToInt().coerceAtLeast(1)
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val cutoutInsets = WindowInsets.displayCutout
    val statusInsets = WindowInsets.statusBars
    var overlayWinLeft by remember { mutableFloatStateOf(0f) }
    var overlayWinTop by remember { mutableFloatStateOf(0f) }
    var overlayWidthPx by remember { mutableIntStateOf(0) }
    var overlayHeightPx by remember { mutableIntStateOf(0) }
    val cardWidth = 172.dp
    val cardWidthPx = with(density) { cardWidth.roundToPx() }
    var cardHeightPx by remember { mutableIntStateOf(with(density) { 120.dp.roundToPx() }) }
    val edgeMarginPx = with(density) { 12.dp.roundToPx() }
    val leftSafeMarginPx = maxOf(
        edgeMarginPx,
        cutoutInsets.getLeft(density, layoutDir) + with(density) { 8.dp.roundToPx() }
    )
    val rightSafeMarginPx = maxOf(
        edgeMarginPx,
        cutoutInsets.getRight(density, layoutDir) + with(density) { 8.dp.roundToPx() }
    )
    val topSafeMarginPx = maxOf(
        with(density) { 12.dp.roundToPx() },
        maxOf(statusInsets.getTop(density), cutoutInsets.getTop(density)) + with(density) { 8.dp.roundToPx() }
    )
    val baseBottomPx = with(density) { bottomOffsetDp.roundToPx() }
    val fingerClearancePx = with(density) { 26.dp.roundToPx() }
    BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { coords ->
            val p = coords.positionInWindow()
            overlayWinLeft = p.x
            overlayWinTop = p.y
            overlayWidthPx = coords.size.width
            overlayHeightPx = coords.size.height
        }
    ) {
        val effW = if (overlayWidthPx > 0) overlayWidthPx else constraints.maxWidth
        val effH = if (overlayHeightPx > 0) overlayHeightPx else constraints.maxHeight
        val cardOffset = computeFramePreviewOffset(
            pointerWindowX = pointerWindowX,
            pointerWindowY = pointerWindowY,
            overlayWindowLeftX = overlayWinLeft,
            overlayWindowTopY = overlayWinTop,
            overlayWidthPx = effW,
            overlayHeightPx = effH,
            cardWidthPx = cardWidthPx,
            cardHeightPx = cardHeightPx,
            baseBottomPx = baseBottomPx,
            fingerClearancePx = fingerClearancePx,
            leftSafeMarginPx = leftSafeMarginPx,
            rightSafeMarginPx = rightSafeMarginPx,
            topSafeMarginPx = topSafeMarginPx
        )
        val cardShape = RoundedCornerShape(14.dp)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { cardOffset }
                .onSizeChanged { if (it.height > 0) cardHeightPx = it.height }
                .width(cardWidth)
                .wotaGlass(
                    tier = WotaGlass.regular,
                    shape = cardShape,
                    tint = ComposeColor(0xFF0A0D14),
                    tintAlpha = 0.68f,
                    borderColor = ComposeColor(0xFF60A5FA),
                    borderAlpha = 0.55f
                )
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ComposeColor.Black),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        color = ComposeColor(0xFF60A5FA),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ComposeColor(0xFF2563EB).copy(alpha = 0.72f))
                        .border(0.5.dp, ComposeColor(0xFF93C5FD).copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = "逐帧",
                        style = TextStyle(fontSize = 8.5.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = ComposeColor.White
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatDuration(timeMs)}.${frameInSec.toString().padStart(2, '0')}",
                    style = MonoStyle.copy(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = ComposeColor(0xFFF8FAFC)
                )
                Text(
                    text = "#$frameIndex",
                    style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                    color = ComposeColor(0xFF93C5FD)
                )
            }
        }
    }
}

/** 右下/居中运输组：帧后退 / 电影蓝微光播放暂停 / 帧步进。 */
@Composable
internal fun TransportGroup(
    modifier: Modifier = Modifier,
    playing: Boolean,
    onStepBack: () -> Unit,
    onPlayPause: () -> Unit,
    onStepFwd: () -> Unit
) {
    Row(
        modifier = modifier.pointerInput(Unit) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
    ) {
        TransportButton(Icons.Outlined.SkipPrevious, stringResource(R.string.player_step_back), onStepBack)
        PlayPauseButton(playing = playing, onClick = onPlayPause)
        TransportButton(Icons.Outlined.SkipNext, stringResource(R.string.player_step_fwd), onStepFwd)
    }
}

@Composable
private fun TransportButton(
    image: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(TransportHitSize)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = CircleShape,
                tint = ComposeColor(0xFF282832),
                tintAlpha = 0.58f,
                borderColor = ComposeColor.White,
                borderAlpha = 0.34f
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = image,
            contentDescription = description,
            tint = ComposeColor(0xFFFAFAFC),
            modifier = Modifier.size(TransportGlyphSize)
        )
    }
}

@Composable
private fun PlayPauseButton(playing: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(PlayButtonSize)
            .clip(CircleShape)
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    0.0f to ComposeColor.White.copy(alpha = 0.96f),
                    1.0f to ComposeColor(0xFFE4E4EC).copy(alpha = 0.90f),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
            .border(0.75.dp, ComposeColor.White.copy(alpha = 0.65f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.player_play_pause),
            tint = PlayGlyphColor,
            modifier = Modifier.size(PlayGlyphSize)
        )
    }
}

/**
 * 画布 18 状态卡（r16 glass）：标题 + 可选进度条（4vp，accent/layer）+ 可选副行 + 可选取消 pill。
 * 失败态：warning 45% 边 + 10dp 红点（不新增「重试」行为）。
 */
@Composable
private fun PlayerStateCard(
    title: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    detail: String? = null,
    error: Boolean = false,
    cancelling: Boolean = false,
    cancelLabel: String? = null,
    onCancel: (() -> Unit)? = null,
    tier: GlassTier = WotaGlass.thick
) {
    val shape = RoundedCornerShape(WotaShape.level6)
    Column(
        modifier = Modifier
            // 画布 18 状态卡最大 516dp；宽屏居中收口，不再被 fillMaxWidth 拉满整屏
            .widthIn(max = 516.dp)
            .then(modifier)
            .wotaGlass(
                tier = tier,
                shape = shape,
                tint = WotaColor.surface,
                borderColor = if (error) WotaColor.warning else ComposeColor.White,
                borderAlpha = if (error) 0.45f else WotaGlass.BORDER_ALPHA
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .pointerInput(Unit) {},
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (error) {
                Box(Modifier.size(10.dp).background(WotaColor.warning, CircleShape))
            }
            Text(
                text = title,
                style = PlayerCardTitleStyle,
                color = WotaColor.textHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (cancelLabel != null && onCancel != null) {
                Box(
                    Modifier
                        .heightIn(min = 26.dp)
                        .clip(WotaShape.pill)
                        .background(ComposeColor.White.copy(alpha = 0.06f))
                        .border(WotaStroke.hairline, ComposeColor.White.copy(alpha = 0.16f), WotaShape.pill)
                        .clickable(
                            enabled = !cancelling,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onCancel?.invoke() }
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(cancelLabel, style = PlayerCardDetailStyle, color = WotaColor.textHi, maxLines = 1)
                }
            }
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(WotaShape.level1)),
                color = WotaColor.accent,
                trackColor = WotaColor.layer
            )
        }
        if (detail != null) {
            Text(
                text = detail,
                style = PlayerCardDetailStyle,
                color = WotaColor.textMid,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 结果条（画布 81/82）：页内结果/终态反馈，保留原函数名与玻璃底座（内容区上方可见），
 * 内部统一走公共件 [WotaInlineNote]：左 3dp 语义竖条 + 主句；tone 由 [playerNoticeTone] 按结果语义给定。
 */
@Composable
private fun PlayerBannerCard(text: String, tone: NoticeTone) {
    Box(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .wotaGlass(
                tier = WotaGlass.regular,
                shape = RoundedCornerShape(WotaShape.level6),
                tint = WotaColor.surface
            )
            .pointerInput(Unit) {}
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        WotaInlineNote(text = text, tone = tone)
    }
}

/** 结果条语义色（画布 81/82/85）：失败=红(Error)、降级/缺失/取消/回退=橙(Warn)、进行中/信息=蓝(Info)、完成=绿(Success)。 */
private fun playerNoticeTone(@StringRes res: Int): NoticeTone = when (res) {
    R.string.player_error,
    R.string.player_clip_failed,
    R.string.player_track_export_failed,
    R.string.player_arc_failed,
    R.string.player_sync_failed,
    R.string.player_track_sync_failed,
    R.string.media_trash_failed,
    R.string.media_restore_failed,
    R.string.media_delete_failed,
    R.string.media_rename_failed,
    R.string.media_op_failed -> NoticeTone.Error
    R.string.player_clip_done,
    R.string.player_track_export_done,
    R.string.player_arc_done,
    R.string.player_sync_done -> NoticeTone.Success
    R.string.player_arc_busy,
    R.string.player_arc_no_need,
    R.string.player_arc_pending_publish,
    R.string.player_arc_cancelled,
    R.string.player_clip_commit_kept,
    R.string.player_track_commit_kept,
    R.string.player_clip_too_short,
    R.string.player_clip_busy,
    R.string.player_ab_invalid,
    R.string.player_track_sync_low,
    R.string.player_sync_low_confidence,
    R.string.player_sync_no_audio,
    R.string.player_sync_too_short,
    R.string.media_share_trashed,
    R.string.media_tag_invalid,
    R.string.media_name_empty,
    R.string.gallery_row_ambiguous,
    R.string.media_need_all_files -> NoticeTone.Warn
    R.string.player_track_sync_busy -> NoticeTone.Info
    else -> NoticeTone.Neutral
}

/**
 * 画布 85 进行中 Banner：左状态点 + 修复中百分比（或正在取消）+ 右取消动作；
 * 进度 4vp 与副行（目标帧率/取亮方式/并入门槛）保留在 Banner 下方，不删既有可见读数；
 * 取消中不再给取消钮（可逆动作，取消后回到可重试态）。
 */
@Composable
private fun ArcRepairProgressCard(
    run: ArcRepairRun,
    mergeMode: ArcMergeMode,
    deadband: Int,
    onCancel: () -> Unit
) {
    val title = if (run.cancelling) {
        stringResource(R.string.player_arc_cancelling)
    } else {
        stringResource(R.string.player_arc_running, (run.progress * 100f).toInt()) + " · " +
            stringResource(if (run.request.useGpu) R.string.player_arc_gpu else R.string.player_arc_cpu)
    }
    val detail = stringResource(
        R.string.player_arc_card_detail,
        stringResource(R.string.player_arc_fps, run.request.dstFps),
        stringResource(
            if (mergeMode == ArcMergeMode.SELECT) R.string.player_arc_merge_select_short
            else R.string.player_arc_merge_max_short
        ),
        stringResource(R.string.player_arc_deadband),
        deadband
    )
    Column(
        modifier = Modifier
            .widthIn(max = 516.dp)
            .fillMaxWidth()
            .pointerInput(Unit) {},
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        WotaBanner(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            tone = if (run.cancelling) NoticeTone.Warn else NoticeTone.Info,
            actionLabel = if (run.cancelling) null else stringResource(R.string.player_arc_cancel),
            onAction = if (run.cancelling) null else onCancel,
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { run.progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(WotaShape.level1)),
            color = WotaColor.accent,
            trackColor = WotaColor.layer
        )
        Text(
            text = detail,
            style = PlayerCardDetailStyle,
            color = WotaColor.textMid,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// endregion

// region 播放侧弹窗公共视觉（画布 28/29/30/31/66/67/72–75；只改呈现，不改逻辑/回调）

/**
 * 弹窗统一标题行（画布：标题 15sp 白 100% + 右上 × 14sp textMid + 下方分隔线）：
 * 壳 WotaPillPopup 的 title 传 null，由内容自绘；关闭 × 复用既有 onDismiss（不新增交互）。
 */
@Composable
private fun PlayerPopupHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String? = null
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = PlayerPopupTitleStyle,
                color = ComposeColor(0xFFF3F5F9),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (meta != null) {
                Text(
                    text = meta,
                    style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
                    color = ComposeColor(0xFF93C5FD),
                    maxLines = 1,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ComposeColor.White.copy(alpha = 0.08f))
                    .border(0.75.dp, ComposeColor.White.copy(alpha = 0.14f), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.pill_dismiss),
                    tint = ComposeColor.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        PlayerPopupDivider()
    }
}

@Composable
private fun PlayerPopupDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(ComposeColor.White.copy(alpha = 0.10f))
    )
}

@Composable
private fun PlayerPopupSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = PlayerPopupLabelStyle,
        color = ComposeColor(0xFF94A3B8),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun PlayerPopupSegmentRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun PlayerPopupOptionRow(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = PlayerPopupLabelStyle,
            color = ComposeColor(0xFF94A3B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        content()
    }
}

@Composable
private fun PlayerPopupPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueColor: ComposeColor? = null
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PlayerPopupButtonHeight)
            .clip(shape)
            .background(
                if (enabled) ComposeColor(0xFF2563EB).copy(alpha = 0.88f)
                else ComposeColor.White.copy(alpha = 0.06f)
            )
            .border(
                0.75.dp,
                if (enabled) ComposeColor(0xFF60A5FA) else ComposeColor.White.copy(alpha = 0.10f),
                shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = PlayerPopupButtonStyle,
            color = if (enabled) ComposeColor.White else (valueColor ?: WotaTextDim),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerPopupSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PlayerPopupButtonHeight)
            .clip(shape)
            .background(
                if (accent) ComposeColor(0xFF2563EB).copy(alpha = 0.24f)
                else ComposeColor.White.copy(alpha = 0.08f)
            )
            .border(
                0.75.dp,
                if (accent) ComposeColor(0xFF60A5FA).copy(alpha = 0.85f)
                else ComposeColor.White.copy(alpha = 0.16f),
                shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = PlayerPopupButtonStyle,
            color = if (enabled) ComposeColor(0xFFF1F5F9) else WotaTextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerPopupSelectableRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowShape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = rowShape,
                tint = if (selected) ComposeColor(0xFF2563EB) else ComposeColor(0xFF1A202C),
                tintAlpha = if (selected) 0.24f else 0.65f,
                borderColor = if (selected) ComposeColor(0xFF60A5FA) else ComposeColor.White,
                borderAlpha = if (selected) 0.85f else 0.12f
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = PlayerPopupBodyStyle.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = if (enabled) ComposeColor(0xFFF1F5F9) else WotaTextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = ComposeColor(0xFF93C5FD),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

// endregion

/**
 * 倍速选择弹窗：底栏窄，五档收进来。
 *
 * 2026-09-28 起改走 [WotaPillPopup] 就近弹在底栏最右那颗倍速胶囊旁边 —— 原来它浮在整条底栏上方，
 * 靠一个手算的 88dp 让位，底栏行数一变就对不上；壳、点外关闭、退场动画也都不用自己再写一份。
 * 提成 internal：对比播放页（10-01 沉浸式改造）的倍速入口复用同一枚弹层，五档与壳不各抄一份。
 *
 * 2026-10-05 紧凑化：废 148dp 定宽，行宽由「档位文字 + 选中对勾」决定——弹窗面积由
 * 最宽行（含壳的标题/「收起」）决定，不再给两三字符的档位拉一整条可点空白。
 */
@Composable
internal fun SpeedTierPopup(
    anchor: androidx.compose.ui.unit.IntRect,
    current: Float,
    onPick: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    WotaPillPopup(anchor, onDismiss, showDismiss = false, translucent = true) {
        Column(
            Modifier
                .width(PlayerSpeedPopupContentWidth)
                .padding(horizontal = 6.dp)
        ) {
            PlayerPopupHeader(
                title = stringResource(R.string.player_speed_title),
                onClose = onDismiss
            )
            Spacer(Modifier.height(4.dp))
            PlayerSpeedTiers.TIERS.forEachIndexed { index, tier ->
                val picked = tier == current
                val rowShape = RoundedCornerShape(8.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(rowShape)
                        .background(if (picked) ComposeColor(0xFF2563EB).copy(alpha = 0.22f) else ComposeColor.Transparent)
                        .clickable { onPick(tier) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(speedLabelRes(tier)),
                        style = MonoStyle.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (picked) ComposeColor(0xFFF8FAFC) else ComposeColor(0xFFCBD5E1),
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    if (picked) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = ComposeColor(0xFF93C5FD),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (index != PlayerSpeedTiers.TIERS.lastIndex) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(ComposeColor.White.copy(alpha = 0.06f))
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * 剪辑导出就近弹层（2026-10-04 方向 3）：区间就是底栏 A/B 标记，这里做**确认、选音轨与进度**——
 * 入点会自动向前对齐关键帧（无损剪的物理边界），读数行把它讲在明处。未圈满 A/B 时只给引导文案；
 * 导出中换进度条与取消钮，重开面板同一状态（进度是共享 State，不是弹层的局部变量）。
 *
 * 音轨选择（2026-10-18 用户定版）：只导用户选中的那一条（默认环境音）。单音轨片只亮环境音，
 * 内录项在引擎尚未上报第二条音频组时置灰（与 [TrackPickPopup] 同一口径）。
 */
@Composable
private fun ClipExportPopup(
    anchor: androidx.compose.ui.unit.IntRect,
    aMs: Long,
    bMs: Long,
    durationMs: Long,
    export: ExportTask?,
    track: SelectedTrack,
    dualReady: Boolean,
    mode: Int,
    sceneEffects: SceneExportEffects,
    /** 本次导出的光晕参数（面板内可编辑；初始值来自落盘，不反写设置） */
    glowCfg: GlowParams,
    denoiseOn: Boolean,
    /** 本次导出的残影参数（R2 第三路；面板内可编辑，初始值来自落盘，不反写设置） */
    echoCfg: EchoParams,
    onGlowChange: (GlowParams) -> Unit,
    onDenoiseChange: (Boolean) -> Unit,
    onEchoChange: (EchoParams) -> Unit,
    onPickMode: (Int) -> Unit,
    onPickTrack: (SelectedTrack) -> Unit,
    onExport: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val details = export?.request?.details as? ExportDetails.Clip
    val displayDuration = details?.durationMs ?: durationMs
    val range = ClipRule.normalize(details?.aMs ?: aMs, details?.bMs ?: bMs, displayDuration)
    WotaPillPopup(
        anchor = anchor,
        onDismiss = onDismiss,
        modifier = Modifier.widthIn(min = CLIP_POPUP_MIN_WIDTH),
        showDismiss = false,
        translucent = true
    ) {
        // 画布 72–75：外宽 400（内容 380 + 壳 20）；标题 15sp + × / 区间读数 / 分段 / 效果 chips / 实心主按钮。
        Column(
            Modifier
                .width(ClipPopupContentWidth)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlayerPopupHeader(
                title = stringResource(R.string.player_clip_title),
                onClose = onDismiss
            )
            // 进度窗的区间跟随任务快照，编辑 A/B 或换片后仍显示实际导出的区间。
            if (export != null) ExportSourceLabel(export.request)
            if (range != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.player_clip_in, formatDuration(range.first)),
                        style = PlayerPopupBodyStyle,
                        color = WotaColor.textHi,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(R.string.player_clip_out, formatDuration(range.second)),
                        style = PlayerPopupBodyStyle,
                        color = WotaColor.textHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(
                            R.string.player_clip_keep,
                            formatDuration(range.second - range.first),
                            formatDuration(displayDuration)
                        ),
                        style = PlayerPopupNoteStyle,
                        color = WotaColor.textMid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (export != null) {
                ExportProgressContent(export, onCancel)
            } else if (range != null) {
                // 音轨选择：只导选中的那一条。单音轨片只亮环境音；内录项在引擎尚未上报第二条
                // 音频组时置灰（与 TrackPickPopup 同口径——点了没反应比置灰更糟）
                PlayerPopupSectionLabel(stringResource(R.string.player_track_export))
                PlayerPopupSegmentRow {
                    WotaChip(
                        label = stringResource(R.string.player_track_env),
                        selected = track == SelectedTrack.ENV,
                        onClick = { onPickTrack(SelectedTrack.ENV) },
                        modifier = Modifier.weight(1f)
                    )
                    WotaChip(
                        label = stringResource(R.string.player_track_cap),
                        selected = track == SelectedTrack.CAP,
                        enabled = dualReady,
                        // enabled 本身不新造灰显视觉（Widgets.kt 的 [WotaChip] 注）：不补 valueColor
                        // 就是"看起来能点、点了没反应"——双音轨片在引擎上报第二条音频组之前正是这个态
                        valueColor = if (dualReady) null else WotaTextDim,
                        onClick = { onPickTrack(SelectedTrack.CAP) },
                        modifier = Modifier.weight(1f)
                    )
                }
                // 导出方式（2026-10-28）：无损 = 既有重封；后渲染 = 重编码并应用 Glow/降噪。
                //
                // 后渲染 chip **恒可点**（2026-11-07 真机「点后渲染没反应」修复）：此前这里按
                // sceneEffects.active 置灰，但 WotaChip 的 enabled 不带视觉（Widgets.kt 的注），
                // chip 看着与可点态一模一样；而效果配置区只在 mode==1 才出现 ⇒ 冷态（光晕/降噪/
                // 残影全关）既点不进后渲染、也就永远打不开配置区里的效果开关（死锁）。
                // 现在选进后渲染就露出配置区；一项效果都没开时由导出钮拦住（clipExportReady），
                // 既不偷偷降级成无损，也不白跑几分钟重编码。
                PlayerPopupSectionLabel(stringResource(R.string.player_clip_mode))
                PlayerPopupSegmentRow {
                    WotaChip(
                        label = stringResource(R.string.player_clip_mode_lossless),
                        selected = mode == 0,
                        onClick = { onPickMode(0) },
                        modifier = Modifier.weight(1f)
                    )
                    WotaChip(
                        label = stringResource(R.string.player_clip_mode_scene),
                        selected = mode == 1,
                        onClick = { onPickMode(1) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    sceneEffectNote(sceneEffects, mode),
                    style = PlayerPopupNoteStyle,
                    color = WotaColor.textMid
                )
                // 本次导出效果配置（2026-10-29 用户需求：后渲染导出不直接开渲，先在这里配光晕/降噪/残影）
                if (mode == 1) {
                    ExportEffectConfig(glowCfg, denoiseOn, echoCfg, onGlowChange, onDenoiseChange, onEchoChange)
                }
                val exportReady = clipExportReady(mode == 1, sceneEffects)
                PlayerPopupPrimaryButton(
                    label = stringResource(R.string.player_clip_export),
                    enabled = exportReady,
                    // 不可点必须看得见：主按钮的灰显由 valueColor 表达（WotaTextDim），
                    // "为什么不能点"由上一行的 sceneEffectNote 讲。
                    valueColor = if (exportReady) null else WotaTextDim,
                    onClick = onExport
                )
            } else {
                // 画布 82 B：未圈 A/B 的引导句走公共 InlineNote（橙条），文案/条件不变
                WotaInlineNote(
                    text = stringResource(R.string.player_clip_need_ab),
                    tone = NoticeTone.Warn
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * 导出弹层里的「本次导出效果」配置（2026-10-29 用户需求）：
 * 光晕开/关 + 亮度阈值/强度/混合，降噪开/关，残影开/关 + 模式/倍数/阈值/强度（R2 第三路）。
 * 参数只作用于本次导出（见 [sceneExportEffectsOf]），初始值在面板打开时从落盘值读取；
 * 这里的改动不写设置页的默认值。
 */
@Composable
private fun ExportEffectConfig(
    glow: GlowParams,
    denoiseOn: Boolean,
    echo: EchoParams,
    onGlowChange: (GlowParams) -> Unit,
    onDenoiseChange: (Boolean) -> Unit,
    onEchoChange: (EchoParams) -> Unit
) {
    // 画布 74：效果配置区（面板内分组行）；所有开关/滑杆/色盘/文案保持既有接线与资源。
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.player_clip_cfg_title),
            style = PlayerPopupSectionTitleStyle,
            color = WotaColor.textHi
        )
        Text(
            stringResource(R.string.player_clip_cfg_note),
            style = PlayerPopupNoteStyle,
            color = WotaColor.textMid
        )
        // ---- 光晕：开/关
        PlayerPopupOptionRow(label = stringResource(R.string.player_clip_cfg_glow)) {
            WotaChip(
                label = stringResource(R.string.player_clip_cfg_off),
                selected = !glow.enabled,
                onClick = { onGlowChange(glow.copy(enabled = false)) }
            )
            WotaChip(
                label = stringResource(R.string.player_clip_cfg_on),
                selected = glow.enabled,
                onClick = { onGlowChange(glow.copy(enabled = true)) }
            )
        }
        if (glow.enabled) {
            // 阈值 80..100（2026-11-08 与录制页同口径收窄+细化：步长 5→1；100% = 只给最亮像素加光晕）；
            // 强度/混合与录制页同名同义
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PillSlider(
                    value = glow.threshold * 100f, lo = 80f, hi = 100f,
                    onValueChange = { onGlowChange(glow.copy(threshold = it / 100f)) },
                    snapKey = null,
                    ladder = percentLadder(80, 100, 1),
                    step = 1f,
                    label = stringResource(R.string.player_clip_cfg_threshold),
                    format = { String.format(java.util.Locale.US, "%.0f%%", it) }
                )
                PillSlider(
                    value = glow.gain * 100f, lo = 0f, hi = 400f,
                    onValueChange = { onGlowChange(glow.copy(gain = it / 100f)) },
                    snapKey = null,
                    ladder = percentLadder(0, 400, 25),
                    step = 25f,
                    label = stringResource(R.string.player_clip_cfg_gain),
                    format = { String.format(java.util.Locale.US, "%.0f%%", it) }
                )
                PillSlider(
                    value = glow.blend * 100f, lo = 0f, hi = 100f,
                    onValueChange = { onGlowChange(glow.copy(blend = it / 100f)) },
                    snapKey = null,
                    ladder = percentLadder(0, 100, 5),
                    step = 5f,
                    label = stringResource(R.string.player_clip_cfg_blend),
                    format = { String.format(java.util.Locale.US, "%.0f%%", it) }
                )
            }
        }
        // ---- 降噪：开/关（离线统一 GPU 双边，无 HAL 档位概念）
        PlayerPopupOptionRow(label = stringResource(R.string.player_clip_cfg_denoise)) {
            WotaChip(
                label = stringResource(R.string.player_clip_cfg_off),
                selected = !denoiseOn,
                onClick = { onDenoiseChange(false) }
            )
            WotaChip(
                label = stringResource(R.string.player_clip_cfg_on),
                selected = denoiseOn,
                onClick = { onDenoiseChange(true) }
            )
        }
        // ---- 残影（R2 第三路）：开/关 + 模式 + 倍数；提亮拖尾档再露阈值/强度
        PlayerPopupOptionRow(label = stringResource(R.string.player_clip_cfg_echo)) {
            WotaChip(
                label = stringResource(R.string.player_clip_cfg_off),
                selected = !echo.enabled,
                onClick = { onEchoChange(echo.copy(enabled = false)) }
            )
            WotaChip(
                label = stringResource(R.string.player_clip_cfg_on),
                selected = echo.enabled,
                onClick = { onEchoChange(echo.copy(enabled = true)) }
            )
        }
        if (echo.enabled) {
            // 模式：保持亮度（max 星轨式）/ 提亮拖尾（高光加法），与录制页残影面板同口径
            PlayerPopupSegmentRow {
                WotaChip(
                    label = stringResource(R.string.player_clip_cfg_echo_keep),
                    selected = echo.mode == EchoMode.KEEP_BRIGHTNESS,
                    onClick = { onEchoChange(echo.copy(mode = EchoMode.KEEP_BRIGHTNESS)) },
                    modifier = Modifier.weight(1f)
                )
                WotaChip(
                    label = stringResource(R.string.player_clip_cfg_echo_trail),
                    selected = echo.mode == EchoMode.TRAIL,
                    onClick = { onEchoChange(echo.copy(mode = EchoMode.TRAIL)) },
                    modifier = Modifier.weight(1f)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // 倍数 2..10（整数梯恒定吸附，不进设置页吸附开关）；换算 echoDecayOf 在决策/GL 层
                PillSlider(
                    value = echo.multiplier.toFloat(), lo = 2f, hi = 10f,
                    onValueChange = { onEchoChange(echo.copy(multiplier = it.toInt())) },
                    snapKey = null,
                    ladder = (2..10).map { it.toFloat() },
                    step = 1f,
                    label = stringResource(R.string.player_clip_cfg_echo_multiplier),
                    format = { String.format(java.util.Locale.US, "%.0f×", it) }
                )
                if (echo.mode == EchoMode.TRAIL) {
                    // 拖尾颜色补丁（plan/35，2026-11-09）：加/减/择/除 四模式 + 色盘 + 择色容差。
                    // 与阈值/强度同一条面板纪律：只写本地 clipEcho 副本，不反写落盘；双击色盘同样回 OFF+白
                    PillChoices(
                        options = listOf(
                            EchoTrailColorMode.OFF to R.string.cam_echo_tcm_off,
                            EchoTrailColorMode.ADD to R.string.cam_echo_tcm_add,
                            EchoTrailColorMode.SUBTRACT to R.string.cam_echo_tcm_sub,
                            EchoTrailColorMode.ONLY to R.string.cam_echo_tcm_only,
                            EchoTrailColorMode.EXCEPT to R.string.cam_echo_tcm_except
                        ).map { PillOption(it.first.ordinal, stringResource(it.second)) },
                        selected = echo.trailColorMode.ordinal,
                        columns = 3,
                        onPick = { opt -> onEchoChange(echo.copy(trailColorMode = EchoTrailColorMode.values()[opt.value])) }
                    )
                    WotaColorWheel(
                        current = echo.trailColor,
                        editable = true,
                        labelRes = R.string.cam_echo_trail_color,
                        onPick = { onEchoChange(echo.copy(trailColor = it)) },
                        onDoubleTap = {
                            onEchoChange(
                                echo.copy(
                                    trailColorMode = EchoTrailColorMode.OFF,
                                    trailColor = ECHO_TRAIL_COLOR_DEFAULT
                                )
                            )
                        }
                    )
                    PillSlider(
                        value = echo.trailTol * 100f,
                        lo = ECHO_TRAIL_TOL_MIN * 100f, hi = ECHO_TRAIL_TOL_MAX * 100f,
                        onValueChange = { onEchoChange(echo.copy(trailTol = it / 100f)) },
                        snapKey = null,
                        ladder = percentLadder(5, 80, 5),
                        step = 5f,
                        // 只对择/除参与（加/减不筛源像素，E6）；整段已在 TRAIL 分支内，这里只灰择/除之外的模式
                        enabled = echo.trailColorMode == EchoTrailColorMode.ONLY ||
                            echo.trailColorMode == EchoTrailColorMode.EXCEPT,
                        label = stringResource(R.string.cam_echo_trail_tol),
                        format = { String.format(java.util.Locale.US, "%.0f%%", it) }
                    )
                    PillSlider(
                        value = echo.threshold * 100f, lo = 60f, hi = 100f,
                        onValueChange = { onEchoChange(echo.copy(threshold = it / 100f)) },
                        snapKey = null,
                        ladder = percentLadder(60, 100, 5),
                        step = 5f,
                        label = stringResource(R.string.player_clip_cfg_echo_threshold),
                        format = { String.format(java.util.Locale.US, "%.0f%%", it) }
                    )
                    PillSlider(
                        value = echo.gain * 100f, lo = 0f, hi = 200f,
                        onValueChange = { onEchoChange(echo.copy(gain = it / 100f)) },
                        snapKey = null,
                        ladder = percentLadder(0, 200, 10),
                        step = 10f,
                        label = stringResource(R.string.player_clip_cfg_echo_gain),
                        format = { String.format(java.util.Locale.US, "%.0f%%", it) }
                    )
                }
            }
        }
    }
}

/**
 * 导出方式下方的说明行：无损时说清"像素不变"，后渲染列出**这一轮**真正会应用的效果，
 * 并讲明曲线不在此列（曲线是录制期 scene layer，已在源片像素里——再套一次会双倍）。
 */
@Composable
private fun sceneEffectNote(effects: SceneExportEffects, mode: Int): String {
    if (mode != 1) return stringResource(R.string.player_clip_scene_lossless_note)
    if (!effects.active) return stringResource(R.string.player_clip_scene_none)
    val parts = buildList {
        if (effects.glow != null) add(stringResource(R.string.player_clip_scene_glow))
        if (effects.denoise) add(stringResource(R.string.player_clip_scene_denoise))
        if (effects.echo != null) add(stringResource(R.string.player_clip_scene_echo))
    }
    // 曲线固定不在后渲染里：这句是用户口径的明面化，不随效果开关变化
    return stringResource(
        R.string.player_clip_scene_summary,
        parts.joinToString(stringResource(R.string.player_clip_scene_sep))
    ) + stringResource(R.string.player_clip_scene_curve_note)
}

/**
 * 音轨选择就近弹层（批 4）：环境/内录两项，当前选中带 ✓。入口被 dualAudio 门住，
 * 只在双音轨片可达；内录项在引擎尚未上报第二条音频组（prepare 未完）时置灰——
 * override 无从挂靠，置灰比点了没反应诚实。锚点无默认值必传（锚点纪律）。
 */
@Composable
private fun TrackPickPopup(
    anchor: androidx.compose.ui.unit.IntRect,
    selected: SelectedTrack,
    dualReady: Boolean,
    onPick: (SelectedTrack) -> Unit,
    onDismiss: () -> Unit
) {
    WotaPillPopup(anchor, onDismiss, showDismiss = false, translucent = true) {
        Column(
            Modifier
                .width(PlayerPopupContentWidth)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlayerPopupHeader(
                title = stringResource(R.string.player_track_pick_title),
                onClose = onDismiss
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    SelectedTrack.ENV to R.string.player_track_env,
                    SelectedTrack.CAP to R.string.player_track_cap
                ).forEach { (track, labelRes) ->
                    val picked = track == selected
                    val enabled = track == SelectedTrack.ENV || dualReady
                    PlayerPopupSelectableRow(
                        label = stringResource(labelRes),
                        selected = picked,
                        enabled = enabled,
                        onClick = { onPick(track) }
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * 选轨导出就近弹层（批 4）：选轨结果 + 同步读数 + 导出/取消 + 进度，壳与进度条宽度口径同
 * [ClipExportPopup]（min 200 / progress 180）。「已同步 +Xms」读数来自 TrackSync 持久化偏移，
 * 导出时原样应用（选内录轨平移、选环境轨恒 0）；未同步（含低置信度按起点对齐落 0）给平实文案不讲数字。
 */
@Composable
private fun TrackExportPopup(
    anchor: androidx.compose.ui.unit.IntRect,
    track: SelectedTrack,
    syncedOffsetMs: Long?,
    syncedSource: TrackSync.Source?,
    export: ExportTask?,
    onExport: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val details = export?.request?.details as? ExportDetails.Track
    val displayTrack = details?.selected ?: track
    val displayOffset = if (details != null) details.offsetMs else syncedOffsetMs
    val displaySource = if (details != null) details.offsetSource else syncedSource
    // 画布 29：外宽 380（内容 360 + 壳 20）；标题 15sp 白 + ×；同步读数/说明行 + 实心主按钮（导出到媒体库）。
    WotaPillPopup(
        anchor = anchor,
        onDismiss = onDismiss,
        modifier = Modifier.widthIn(min = CLIP_POPUP_MIN_WIDTH),
        showDismiss = false,
        translucent = true
    ) {
        Column(
            Modifier
                .width(PlayerPopupContentWidth)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlayerPopupHeader(
                title = stringResource(R.string.player_track_export_title),
                onClose = onDismiss
            )
            if (export != null) ExportSourceLabel(export.request)
            Text(
                stringResource(
                    R.string.player_track_export_track,
                    stringResource(if (displayTrack == SelectedTrack.ENV) R.string.player_track_env else R.string.player_track_cap)
                ),
                style = PlayerPopupBodyStyle,
                color = WotaColor.textHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            PlayerPopupSectionLabel(stringResource(R.string.player_track_sync))
            val sourceLabel = when (displaySource) {
                TrackSync.Source.AUTO -> R.string.player_track_sync_auto
                TrackSync.Source.MANUAL, null -> R.string.player_track_sync_manual
            }
            Text(
                if (displayOffset != null) {
                    stringResource(
                        R.string.player_track_sync_source_fmt,
                        stringResource(sourceLabel),
                        TrackSync.signedMs(displayOffset)
                    )
                } else {
                    stringResource(R.string.player_track_sync_none)
                },
                style = PlayerPopupBodyStyle,
                color = if (displayOffset != null) WotaColor.textHi else WotaColor.textMid,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // 诚实边界：原片分享不重写容器，只有本页导出/光弧修复会应用同步残差
            Text(
                stringResource(R.string.player_track_sync_note),
                style = PlayerPopupNoteStyle,
                color = WotaColor.textMid
            )
            if (export != null) {
                ExportProgressContent(export, onCancel)
            } else {
                PlayerPopupPrimaryButton(
                    label = stringResource(R.string.player_clip_export),
                    onClick = onExport
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * 光弧修复终态的文案映射（Y23：终态只认宿主交付的 [ArcRepairResult]，不再读执行器上"最后一次状态"）。
 * 归类真值表在 [arcResultKind]（纯函数，JVM 全表）；这里只负责"哪一类配哪句"。
 */
@StringRes
internal fun arcResultRes(result: ArcRepairResult): Int = when (arcResultKind(result)) {
    ArcResultKind.DONE -> R.string.player_arc_done
    ArcResultKind.CANCELLED -> R.string.player_arc_cancelled
    ArcResultKind.NO_NEED -> R.string.player_arc_no_need
    // 已封口待发布不是普通失败：文件在盘上，只是 IS_PENDING 没清掉。
    // 文案必须让用户知道"已保存"，否则会以为白修一遍。
    ArcResultKind.PENDING_PUBLISH -> R.string.player_arc_pending_publish
    ArcResultKind.FAILED -> R.string.player_arc_failed
}

internal fun exportResultRes(item: ExportResultItem): Int = when (val result = item.payload) {
    is ClipResult.Done -> when (item.request.kind) {
        ExportKind.CLIP -> R.string.player_clip_done
        ExportKind.TRACK -> R.string.player_track_export_done
    }
    is ClipResult.Fail -> when (result.reason) {
        ClipError.COMMIT -> when (item.request.kind) {
            ExportKind.CLIP -> R.string.player_clip_commit_kept
            ExportKind.TRACK -> R.string.player_track_commit_kept
        }
        ClipError.RANGE -> R.string.player_clip_too_short
        ClipError.BUSY -> R.string.player_clip_busy
        else -> when (item.request.kind) {
            ExportKind.CLIP -> R.string.player_clip_failed
            ExportKind.TRACK -> R.string.player_track_export_failed
        }
    }
}

@Composable
private fun ExportSourceLabel(request: ExportRequest) {
    Text(
        request.sourceName,
        style = PlayerPopupNoteStyle,
        color = WotaColor.textMid,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ExportProgressContent(task: ExportTask, onCancel: () -> Unit) {
    // 画布 75：进度条定宽 151×6、文案 10sp 白/9sp textMid、取消导出 360×36 pill（brand 22% 底 + 90% 边）。
    // 不撑满：进度条宽度只走 CLIP_POPUP_PROGRESS_WIDTH（PopupCompactGuardTest 钉住）。
    val progressWidth = Modifier.width(CLIP_POPUP_PROGRESS_WIDTH).height(6.dp)
    val progress = task.progress
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (task.cancelling || progress == 0f) {
            LinearProgressIndicator(modifier = progressWidth)
            Text(
                stringResource(if (task.cancelling) R.string.player_clip_cancelling else R.string.player_clip_preparing),
                style = PlayerPopupNoteStyle,
                color = WotaColor.textMid
            )
        } else {
            LinearProgressIndicator(
                progress = { progress },
                modifier = progressWidth,
                color = WotaColor.accent,
                trackColor = WotaColor.layer
            )
            Text(
                stringResource(R.string.player_clip_percent, (progress * 100f).toInt()),
                style = PlayerPopupPercentStyle,
                color = WotaColor.textHi
            )
        }
        if (!task.cancelling) {
            PlayerPopupSecondaryButton(
                label = stringResource(R.string.player_clip_cancel),
                onClick = onCancel,
                accent = true
            )
        }
    }
}

/**
 * 剪辑/选轨导出进行中的常驻状态卡（画布 18 3.3）：标题（百分比/取消中）+ 4vp 进度条 + 副行 + 取消。
 *
 * 2026-12-21 起从一行等宽小字升级为玻璃状态卡；函数名/调用形态保留（ExportProgressGuardTest 钉着
 * `if (clipExport != null) { ExportProgressLine(task = clipExport,` 与三个字符串锚点）。
 * 卡片整块可点开对应弹层；取消走新增的可选参数，不改变导出逻辑。
 */
@Composable
private fun ExportProgressLine(
    task: ExportTask,
    currentSourceUri: String,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val label = if (task.cancelling) {
        stringResource(R.string.player_clip_cancelling)
    } else {
        stringResource(
            if (task.request.kind == ExportKind.CLIP) R.string.player_clip_running else R.string.player_track_running,
            (task.progress * 100f).toInt()
        )
    }
    val title = if (task.request.sourceUri == currentSourceUri) label else stringResource(
        R.string.player_export_other_source, task.request.sourceName, label
    )
    val detail = when (val d = task.request.details) {
        is ExportDetails.Clip -> stringResource(
            R.string.player_clip_keep,
            formatDuration((d.bMs - d.aMs).coerceAtLeast(0L)),
            formatDuration(d.durationMs)
        )
        is ExportDetails.Track -> stringResource(
            R.string.player_track_export_track,
            stringResource(if (d.selected == SelectedTrack.ENV) R.string.player_track_env else R.string.player_track_cap)
        )
    }
    PlayerStateCard(
        title = title,
        modifier = modifier.clickable(onClick = onOpen),
        progress = task.progress,
        detail = detail,
        cancelling = task.cancelling,
        cancelLabel = if (task.cancelling) null else stringResource(R.string.cancel),
        onCancel = if (task.cancelling) null else onCancel,
        tier = WotaGlass.thick
    )
}

/**
 * 光弧修复的方式选择弹层（用户需求第 7 项，v2 抽帧+补弧口径）：就近弹在底栏那枚修复钮旁边。
 *
 * 2026-10-05 分组重设计（用户裁决「分不清 4 个控件」）：上面是**设置项**——「目标帧率」两档，
 * ✓ 对勾点选切换；分隔线之下是**动作项**——GPU/CPU 两枚并排按钮（填充/描边，主文字 + 一行小注），
 * 与文本行彻底区分，点哪个当场开工并关窗（行为不变）。说明小字讲清抽帧+补弧语义与"不改原片"。
 * GPU 路径的已知黑屏问题随后一批修，按钮不加「实验」标注（同批交付）。
 */
@Composable
private fun ArcRepairPopup(
    anchor: androidx.compose.ui.unit.IntRect,
    dstFps: Int,
    params: WotaParams,
    /** 本片是否已有一轮在跑（Y23：取消入口就挂在弹层里，按来源 URI+代数只撤销本片这一轮） */
    running: Boolean,
    cancelling: Boolean,
    mergeMode: ArcMergeMode,
    onPersist: () -> Unit,
    onPickFps: (Int) -> Unit,
    onPickMode: (ArcMergeMode) -> Unit,
    onPick: (Boolean) -> Unit,
    onPickL5: (com.wotagei.cam.record.L5ExportTarget) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val deadband by params.arcMergeDeadband.collectAsState()
    var l5Choice by remember { mutableStateOf(com.wotagei.cam.record.L5ExportTarget.AT_24) }
    WotaPillPopup(anchor, onDismiss, showDismiss = false, translucent = true) {
        Column(
            Modifier
                .width(PlayerPopupContentWidth)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlayerPopupHeader(
                title = stringResource(R.string.player_arc_repair),
                onClose = onDismiss
            )
            // 目标帧率：产品口径就是强制档那两枚（REQUIRED_FPS），不是任意档位表
            PlayerPopupSectionLabel(stringResource(R.string.player_arc_target))
            PlayerPopupSegmentRow {
                WotaTiers.REQUIRED_FPS.sorted().forEach { fps ->
                    WotaChip(
                        label = stringResource(R.string.player_arc_fps, fps),
                        selected = fps == dstFps,
                        onClick = { onPickFps(fps) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            // 被抽帧并入后帧的取亮方式：标准 MEND 带死区；Max 变亮强制死区 0，只搬更亮的整像素。
            PlayerPopupSectionLabel(stringResource(R.string.player_arc_merge_mode))
            PlayerPopupSegmentRow {
                ArcMergeMode.entries.forEach { mode ->
                    WotaChip(
                        label = stringResource(
                            when (mode) {
                                ArcMergeMode.SELECT -> R.string.player_arc_merge_select_short
                                ArcMergeMode.MAX -> R.string.player_arc_merge_max_short
                            }
                        ),
                        selected = mode == mergeMode,
                        onClick = { onPickMode(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            // 并入门槛（补弧差分死区 D，0..32，默认 12）：与录制页同一量纲，摆在分隔线之上的
            // **设置区**——离线修复在按下面两枚按钮那一刻读快照，之后再改不影响本次任务。
            // 写入走 params.setArcMergeDeadband（发布只读快照给 ArcRepairRunner.start 的默认参数）。
            PillSlider(
                value = deadband.toFloat(),
                lo = ArcMergeDeadband.MIN.toFloat(),
                hi = ArcMergeDeadband.MAX.toFloat(),
                step = 1f,
                label = stringResource(R.string.player_arc_deadband),
                onValueChange = { params.setArcMergeDeadband(it.roundToInt()) },
                format = { "${it.roundToInt()}" },
                onValueChangeFinished = onPersist,
                // 整数域（0..32 逐格），没有可关的吸附
                snapKey = null,
                ladder = deadbandLadder(),
                enabled = mergeMode == ArcMergeMode.SELECT
            )
            Text(
                stringResource(
                    if (mergeMode == ArcMergeMode.MAX) R.string.player_arc_merge_note
                    else R.string.player_arc_deadband_note
                ),
                style = PlayerPopupNoteStyle,
                color = WotaColor.textMid
            )
            // 分组分隔线：线上改设置、线下发起动作——两种语义一眼分开
            PlayerPopupDivider()
            PlayerPopupSectionLabel(stringResource(R.string.player_arc_start_group))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 行尾留空的旧文本行废了：一挂对勾就会被读成"当前选中项"，而这里点哪个是发起动作——
                // 改成填充/描边两枚按钮，主文字 + 小注，点完即关并在上层起后台任务
                Button(
                    onClick = { onPick(true) },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    shape = WotaShape.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WotaColor.brand,
                        contentColor = WotaColor.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.player_arc_gpu),
                            style = PlayerPopupBodyStyle,
                            color = WotaColor.onAccent
                        )
                        Text(
                            stringResource(R.string.player_arc_gpu_note),
                            style = PlayerPopupNoteStyle,
                            color = WotaColor.onAccent.copy(alpha = 0.78f)
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onPick(false) },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    shape = WotaShape.pill,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ComposeColor.White.copy(alpha = 0.06f),
                        contentColor = WotaColor.textHi
                    ),
                    border = BorderStroke(WotaStroke.hairline, ComposeColor.White.copy(alpha = 0.16f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.player_arc_cpu),
                            style = PlayerPopupBodyStyle,
                            color = WotaColor.textHi
                        )
                        Text(
                            stringResource(R.string.player_arc_cpu_note),
                            style = PlayerPopupNoteStyle,
                            color = WotaColor.textMid
                        )
                    }
                }
            }
            // 取消入口（Y23）：只在本片确实有一轮在跑时出现，按 (来源 URI, 代数) 落到宿主；
            // 取消与完成赛跑时照实展示真结果（宿主不会把已发布的结果改判成"已取消"）。
            if (running) {
                TextButton(
                    onClick = onCancel,
                    enabled = !cancelling,
                    modifier = Modifier.heightIn(min = 36.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (cancelling) stringResource(R.string.player_arc_cancelling)
                        else stringResource(R.string.player_arc_cancel),
                        style = PlayerPopupBodyStyle,
                        color = WotaColor.textHi
                    )
                }
            }
            // L5 合成弧帧导出（实验）：与上面 30→24/25 抽帧修复是两条链路。
            // 目标只允许 24.000 / 23.976；只走 CPU 合成，输出文件名带“含合成弧帧”。
            PlayerPopupDivider()
            PlayerPopupSectionLabel(stringResource(R.string.player_l5_title))
            PlayerPopupSegmentRow {
                com.wotagei.cam.record.L5ExportTarget.ALL.forEach { target ->
                    WotaChip(
                        label = target.label,
                        selected = target == l5Choice,
                        onClick = { l5Choice = target },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedButton(
                onClick = { onPickL5(l5Choice) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                shape = WotaShape.pill,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WotaColor.textHi),
                border = BorderStroke(WotaStroke.hairline, WotaColor.accent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    stringResource(R.string.player_l5_export, l5Choice.label),
                    style = PlayerPopupBodyStyle
                )
            }
            Text(
                stringResource(R.string.player_l5_note),
                style = PlayerPopupNoteStyle,
                color = WotaColor.textMid
            )
            Text(
                stringResource(R.string.player_arc_note),
                style = PlayerPopupNoteStyle,
                color = WotaColor.textMid
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * 播放器浮动圆角高透玻璃顶栏（标准展开态，替代旧的贴顶全宽硬通栏）：
 * 浮动圆角高透壳（padding horizontal=12dp, vertical=8dp + r16 光学黑玻璃），内嵌返回、标题、
 * 精密 FPS 胶囊、收藏/对比/删除(还原)/分享/标签/彻底删除与收起钮。
 */
@Composable
private fun PlayerTopBar(
    modifier: Modifier = Modifier,
    clip: VideoClip,
    fps: Float,
    onBack: () -> Unit,
    /** 收藏切换（2026-10-30）：传目标值而不是"取反"——红心动画要把状态与效果绑在同一次点击上 */
    onLike: (Boolean) -> Unit,
    onTag: () -> Unit,
    onShare: () -> Unit,
    onTrash: () -> Unit,
    onPurge: () -> Unit,
    onCompare: () -> Unit,
    onCollapse: () -> Unit
) {
    // 动作图标组（窄屏放第二行横向滚动；宽屏仍在主行）→ 功能一个不删
    val actionIcons: @Composable () -> Unit = {
        LikeHeart(
            liked = clip.liked,
            onToggle = onLike,
            contentDescription = stringResource(
                if (clip.liked) R.string.gallery_desc_liked else R.string.gallery_desc_unliked
            )
        )
        PlayerTopBarIcon(
            Icons.AutoMirrored.Outlined.CompareArrows,
            stringResource(R.string.gallery_menu_compare),
            onClick = onCompare
        )
        if (clip.isTrashed) {
            PlayerTopBarIcon(
                Icons.Outlined.Restore,
                stringResource(R.string.gallery_menu_restore),
                onClick = onTrash
            )
        } else {
            PlayerTopBarIcon(
                Icons.Outlined.Delete,
                stringResource(R.string.gallery_menu_trash),
                onClick = onTrash
            )
        }
        PlayerTopBarIcon(Icons.Outlined.Share, stringResource(R.string.gallery_menu_share), onClick = onShare)
        PlayerTopBarIcon(Icons.Outlined.Tune, stringResource(R.string.gallery_menu_tags), onClick = onTag)
        PlayerTopBarIcon(
            Icons.Outlined.DeleteForever,
            stringResource(R.string.gallery_menu_purge),
            tint = WotaRec,
            onClick = onPurge
        )
    }
    val collapseAction: @Composable () -> Unit = {
        PlayerTopBarIcon(
            Icons.Outlined.KeyboardArrowUp,
            stringResource(R.string.player_top_bar_collapse),
            onClick = onCollapse
        )
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val narrow = isNarrowPlayerWidth(maxWidth.value)
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            tier = PlayerBarGlass,
            corner = 18.dp,
            tint = WotaColor.surface
        ) {
            if (narrow) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {}
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerTopBarIcon(
                            image = Icons.AutoMirrored.Outlined.ArrowBack,
                            description = stringResource(R.string.gallery_desc_back),
                            glyph = TopBarBackGlyphSize,
                            onClick = onBack
                        )
                        Text(
                            clip.name,
                            style = PlayerTopBarTitleStyle,
                            color = WotaColor.textHi,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        )
                        Text(
                            stringResource(fpsStepLabelRes(fps), fps),
                            style = PlayerFpsStyle,
                            color = WotaColor.textHi,
                            maxLines = 1,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        collapseAction()
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .height(40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(4.dp))
                        actionIcons()
                        Spacer(Modifier.width(4.dp))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .padding(horizontal = 6.dp)
                        // 控件条容器必须自己是命中目标：文件名与空白处点击不穿透到视频手势区
                        .pointerInput(Unit) {},
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerTopBarIcon(
                        image = Icons.AutoMirrored.Outlined.ArrowBack,
                        description = stringResource(R.string.gallery_desc_back),
                        glyph = TopBarBackGlyphSize,
                        onClick = onBack
                    )
                    Text(
                        clip.name,
                        style = PlayerTopBarTitleStyle,
                        color = ComposeColor(0xFFF3F5F9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    // 电影机遥测微胶囊：精密 Mono 帧率读数
                    val fpsShape = RoundedCornerShape(7.dp)
                    Box(
                        Modifier
                            .padding(end = 6.dp)
                            .clip(fpsShape)
                            .background(ComposeColor.White.copy(alpha = 0.06f))
                            .border(0.75.dp, ComposeColor.White.copy(alpha = 0.13f), fpsShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(fpsStepLabelRes(fps), fps),
                            style = PlayerFpsStyle,
                            color = ComposeColor(0xFFDCE7F7),
                            maxLines = 1
                        )
                    }
                    actionIcons()
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .width(0.5.dp)
                            .height(16.dp)
                            .background(ComposeColor.White.copy(alpha = 0.16f))
                    )
                    collapseAction()
                }
            }
        }
    }
}

// region 手势与进度条

/**
 * 平移夹取：平移域=仅放大态，逐轴 `±视口×(s−1)/2`——放大后的画面恒盖住视口，拖不出黑边；
 * s≤1 时域为 0（自然禁用），捏回 1x 的过程中平移随夹取连续归零，无需专门复位动作。
 * half≤0 直接给 0：s<1 时 `-half > half` 会让 coerceIn 域倒置抛异常，视口未量出（0）同理。
 */
internal fun clampPan(pan: Offset, scale: Float, viewport: Size): Offset =
    Offset(
        clampPanAxis(pan.x, viewport.width * (scale - 1f) / 2f),
        clampPanAxis(pan.y, viewport.height * (scale - 1f) / 2f)
    )

private fun clampPanAxis(v: Float, half: Float): Float = if (half <= 0f) 0f else v.coerceIn(-half, half)

/** 双指缩放 0.1..4x + 双指平移（用户 2026-10-04 需求）：缩放走双指张合、平移走双指整体位移，
 *  同一手势并行；平移只在第二指按下后才开始消费——**单指行为零变化**（单击显隐、双击启停、
 *  画面滑动不 seek 均不受影响）。
 *  提成 internal：对比播放页（#4，用户 2026-09-30 反馈「对比播放没有双指缩放」）复用同一份
 *  手势与同一档上下限，两边各抄一份迟早各改各的。[panState] 无默认值必传：漏挂让编译期拦截，
 *  避免出现"能缩放不能拖"的半实现调用点。 */
internal fun Modifier.pinchZoom(
    zoomState: MutableState<Float>,
    panState: MutableState<Offset>,
    min: Float = 0.1f,
    max: Float = 4f
): Modifier =
    pointerInput(min, max) {
        awaitEachGesture {
            var baseDist = 0f
            var baseZoom = zoomState.value
            var baseCentroid = Offset.Zero
            var basePan = panState.value
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                when {
                    pressed.size >= 2 -> {
                        val d = (pressed[0].position - pressed[1].position).getDistance()
                        val c = (pressed[0].position + pressed[1].position) / 2f
                        if (baseDist <= 0f) {
                            // 第二指落下那一刻记基准：距离定缩放、质心定平移、平移取当下值
                            baseDist = d
                            baseZoom = zoomState.value
                            baseCentroid = c
                            basePan = panState.value
                            // 落下即消费本枚事件：静置双指 touch（按下→抬起零移动）的 down/up
                            // 若全程无 consumed 变更，Main pass 的 detectTapGestures 会把它判成
                            // 一次单击——幽灵 tap（控制层误显隐 / 经 TapArbiter 误启停）。
                            // 此处消费后 tap 观察在该事件即取消，与"有移动时首个 move 消费"
                            // 的取消时点同效；后续 move 的消费仍由 d>0f 分支承担，逻辑不变；
                            // 第一指的 up（pressed.size 回落 1，走 else 分支）不消费也不受影响
                            // ——tap 早在本枚已被判死。单指路径不经本分支，零影响。
                            // 防退化点：删掉这行 consume 不会有任何 JVM 测试变红——指针消费
                            // 时序属设备输入路径，JVM 单测桩测不到，只能真机验收实证：
                            // 静置双指按下即抬起，控制层显隐不得切换、播放不得启停（单播放页
                            // 与对比页两处 pinchZoom 调用点各验一遍）。
                            event.changes.forEach { it.consume() }
                        } else if (d > 0f) {
                            val scale = (baseZoom * (d / baseDist)).coerceIn(min, max)
                            zoomState.value = scale
                            panState.value = clampPan(
                                basePan + (c - baseCentroid),
                                scale,
                                Size(size.width.toFloat(), size.height.toFloat())
                            )
                            event.changes.forEach { it.consume() }
                        }
                    }
                    pressed.isEmpty() -> {
                        break
                    }
                    else -> baseDist = 0f
                }
            }
        }
    }

/**
 * 进度条：唯一可拖动 seek 的入口，轨道上画 A/B 标记。
 * 拖动中本地值覆盖轮询值，松手才 seek。签名/回调保持不变（CompareScreen 复用）。
 *
 * 2026-12-21 画布 02 新进度卡视觉：轨道 12dp 圆角 [WotaColor.sliderRest]（#333）、已播放白
 * [WotaColor.sliderFill]、A/B 蓝竖线 3×24 [WotaColor.accent]、thumb 18dp 蓝圆（拖动时放大 2dp）——
 * 颜色/尺寸一律 if 跳变，不做颜色/尺寸动画（MotionHygieneTest 守卫）。
 */
@Composable
fun WotaSeekBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    aFraction: Float? = null,
    bFraction: Float? = null,
    enabled: Boolean = true,
    durationMs: Long = 0L,
    fps: Float = 25f,
    onDrag: (Float) -> Unit = {},
    onDragEnd: (Float) -> Unit = {},
    onFrameScrubChange: ((active: Boolean, frac: Float, pointerWindowX: Float, pointerWindowY: Float) -> Unit)? = null
) {
    var dragging by remember { mutableStateOf(false) }
    var frameScrubbing by remember { mutableStateOf(false) }
    var liftProgress by remember { mutableFloatStateOf(0f) }
    var visualPhase by remember { mutableFloatStateOf(0f) }
    val emberEnabled = isEmberSliderEnabled()
    val emberState = rememberEmberSliderState()
    var seekBarWinLeft by remember { mutableFloatStateOf(0f) }
    var seekBarWinTop by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val onDragLatest by rememberUpdatedState(onDrag)
    val onDragEndLatest by rememberUpdatedState(onDragEnd)
    val onFrameScrubLatest by rememberUpdatedState(onFrameScrubChange)
    val emberEnabledLatest by rememberUpdatedState(emberEnabled)
    val frameEnterPx = with(density) { 28.dp.toPx() }
    val frameExitPx = with(density) { 10.dp.toPx() }
    val pxPerFrame = with(density) { 10.dp.toPx() }
    val supportsFrameScrub = durationMs > 0L && onFrameScrubChange != null
    val animateVisual = emberEnabled && (frameScrubbing || (dragging && supportsFrameScrub))
    LaunchedEffect(animateVisual, frameScrubbing) {
        if (!animateVisual) {
            visualPhase = 0f
            return@LaunchedEffect
        }
        val periodMs = if (frameScrubbing) 2200L else 1400L
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            visualPhase = (((now - start) % periodMs).toFloat() / periodMs.toFloat()).coerceIn(0f, 1f)
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(SeekBarHeight)
            .onGloballyPositioned { coords ->
                val p = coords.positionInWindow()
                seekBarWinLeft = p.x
                seekBarWinTop = p.y
            }
            .pointerInput(enabled, durationMs, fps) {
                awaitEachGesture {
                    if (!enabled) return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downY = down.position.y
                    var last = fracOf(down.position.x, size.width)
                    var inFrameMode = false
                    var frameAnchorX = down.position.x
                    var frameAnchorFrac = last
                    down.consume()
                    dragging = true
                    frameScrubbing = false
                    liftProgress = 0f
                    if (emberEnabledLatest) emberState.onDragStart()
                    onDragLatest(last)
                    if (emberEnabledLatest) emberState.onValueChanged(last)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.pressed } ?: break
                        val liftPx = downY - change.position.y
                        val ptrFrac = fracOf(change.position.x, size.width)
                        val ptrWinX = seekBarWinLeft + change.position.x
                        val ptrWinY = seekBarWinTop + change.position.y
                        val scrubCb = onFrameScrubLatest
                        if (durationMs > 0L && scrubCb != null) {
                            if (!inFrameMode && liftPx >= frameEnterPx) {
                                inFrameMode = true
                                frameScrubbing = true
                                frameAnchorX = change.position.x
                                frameAnchorFrac = last
                                if (emberEnabledLatest) emberState.onDragEnd()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (inFrameMode && liftPx <= frameExitPx) {
                                inFrameMode = false
                                frameScrubbing = false
                                if (emberEnabledLatest) emberState.onDragStart()
                            }
                        }
                        liftProgress = if (durationMs > 0L && scrubCb != null && !inFrameMode) {
                            (liftPx / frameEnterPx).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        last = if (inFrameMode && durationMs > 0L) {
                            val frameMs = (1000.0 / fps.coerceIn(12f, 120f)).coerceAtLeast(8.0)
                            val deltaFrames = ((change.position.x - frameAnchorX) / pxPerFrame).roundToInt()
                            val targetMs = (frameAnchorFrac * durationMs + deltaFrames * frameMs)
                                .toLong()
                                .coerceIn(0L, durationMs)
                            (targetMs.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 1f)
                        } else {
                            ptrFrac
                        }
                        if (!inFrameMode && emberEnabledLatest) {
                            emberState.onValueChanged(last)
                        }
                        change.consume()
                        onDragLatest(last)
                        scrubCb?.invoke(inFrameMode, last, ptrWinX, ptrWinY)
                    }
                    dragging = false
                    frameScrubbing = false
                    liftProgress = 0f
                    if (emberEnabledLatest) emberState.onDragEnd()
                    onFrameScrubLatest?.invoke(false, last, seekBarWinLeft + size.width * last, seekBarWinTop)
                    onDragEndLatest(last)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxWidth().height(SeekBarHeight)) {
            val cy = size.height / 2f
            val w = size.width
            val f = fraction.coerceIn(0f, 1f)
            val trackW = SeekTrackHeight.toPx()
            val capInset = (trackW / 2f).coerceAtMost(w / 2f)
            val startX = capInset
            val endX = (w - capInset).coerceAtLeast(startX)
            val baseTrackColor = if (frameScrubbing) {
                ComposeColor(0xFF38BDF8).copy(alpha = 0.22f)
            } else {
                ComposeColor.White.copy(alpha = 0.18f)
            }
            drawLine(baseTrackColor, Offset(startX, cy), Offset(endX, cy), strokeWidth = trackW, cap = StrokeCap.Round)
            // A/B 区间高亮带（两者都打点时清晰标示循环片段）
            if (aFraction != null && bFraction != null) {
                val ax = (w * aFraction.coerceIn(0f, 1f)).coerceIn(startX, endX)
                val bx = (w * bFraction.coerceIn(0f, 1f)).coerceIn(startX, endX)
                if (bx > ax) {
                    drawLine(ComposeColor(0xFF3B82F6).copy(alpha = 0.42f), Offset(ax, cy), Offset(bx, cy), strokeWidth = trackW + 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            if (f > 0f) {
                val fillX = (w * f).coerceIn(startX, endX)
                if (!emberEnabled) {
                    // 无动画模式：恢复原版干净银白条（帧步进保持亮蓝条），零燃薪渐变与外晕
                    val legacyColor = if (frameScrubbing) ComposeColor(0xFF60A5FA) else ComposeColor(0xFFE2E8F0)
                    drawLine(legacyColor, Offset(startX, cy), Offset(fillX, cy), strokeWidth = trackW, cap = StrokeCap.Round)
                } else {
                    val scrubBlend = if (!frameScrubbing && supportsFrameScrub) liftProgress.coerceIn(0f, 1f) else 0f
                    val emberFade = if (supportsFrameScrub) (1f - (scrubBlend / 0.72f).coerceIn(0f, 1f)) else 1f
                    val emberWarmth = if (frameScrubbing || !enabled) 0f else emberState.heat * emberFade
                    if (frameScrubbing) {
                        // 帧步进模式：进度条由白变亮蓝渐变并带轻柔外晕
                        drawLine(
                            color = ComposeColor(0xFF38BDF8).copy(alpha = 0.24f),
                            start = Offset(startX, cy),
                            end = Offset(fillX, cy),
                            strokeWidth = trackW + 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(ComposeColor(0xFF2563EB), ComposeColor(0xFF38BDF8), ComposeColor(0xFF7DD3FC)),
                                startX = startX,
                                endX = fillX.coerceAtLeast(startX + 1f)
                            ),
                            start = Offset(startX, cy),
                            end = Offset(fillX, cy),
                            strokeWidth = trackW,
                            cap = StrokeCap.Round
                        )
                    } else {
                        // 普通播控/普通拖动：激活段暗红→暖橙炭火渐变；上滑趋向帧步进时平滑过渡为冰蓝，避免撞色
                        val baseEmberColors = EmberPalette.trackColors(emberWarmth)
                        val trackColors = if (scrubBlend > 0.01f) {
                            val iceColors = listOf(ComposeColor(0xFF2563EB), ComposeColor(0xFF38BDF8), ComposeColor(0xFF7DD3FC))
                            listOf(
                                lerp(baseEmberColors[0], iceColors[0], scrubBlend),
                                lerp(baseEmberColors[1], iceColors[1], scrubBlend),
                                lerp(baseEmberColors[2], iceColors[2], scrubBlend)
                            )
                        } else {
                            baseEmberColors
                        }
                        if (emberWarmth > 0.02f || scrubBlend > 0.08f) {
                            val glowColor = if (scrubBlend > 0.05f) {
                                lerp(EmberPalette.glowColor(0.24f * emberWarmth), ComposeColor(0xFF38BDF8).copy(alpha = 0.24f * scrubBlend), scrubBlend)
                            } else {
                                EmberPalette.glowColor(alpha = 0.24f * emberWarmth)
                            }
                            drawLine(
                                color = glowColor,
                                start = Offset(startX, cy),
                                end = Offset(fillX, cy),
                                strokeWidth = trackW + 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = trackColors,
                                startX = startX,
                                endX = fillX.coerceAtLeast(startX + 1f)
                            ),
                            start = Offset(startX, cy),
                            end = Offset(fillX, cy),
                            strokeWidth = trackW,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            val tickHalf = SeekAbTickHeight.toPx() / 2f
            val tickW = SeekAbTickWidth.toPx()
            aFraction?.let {
                val x = (w * it.coerceIn(0f, 1f)).coerceIn(0f, w)
                drawLine(ComposeColor.White.copy(alpha = 0.85f), Offset(x, cy - tickHalf), Offset(x, cy + tickHalf), strokeWidth = tickW, cap = StrokeCap.Round)
            }
            bFraction?.let {
                val x = (w * it.coerceIn(0f, 1f)).coerceIn(0f, w)
                drawLine(ComposeColor.White.copy(alpha = 0.85f), Offset(x, cy - tickHalf), Offset(x, cy + tickHalf), strokeWidth = tickW, cap = StrokeCap.Round)
            }
            val thumbR = ((SeekThumbSize / 2) + if (frameScrubbing) 2.5.dp else if (dragging) 1.5.dp else 0.dp).toPx()
            val thumbCenter = Offset(w * f, cy)
            if (!emberEnabled) {
                // 无动画模式：恢复原版静态蓝珠白芯推子，零粒子零循环
                drawCircle(
                    color = if (frameScrubbing) ComposeColor(0xFF60A5FA) else ComposeColor(0xFF3B82F6),
                    radius = thumbR,
                    center = thumbCenter
                )
                drawCircle(ComposeColor.White, radius = thumbR * 0.45f, center = thumbCenter)
            } else if (frameScrubbing) {
                val pulse01 = 0.5f + 0.5f * kotlin.math.sin(visualPhase * 2f * kotlin.math.PI.toFloat())
                // 帧步进态：冰白蓝边晶珠 + 极微小蓝色星闪与荧光微尘
                drawCircle(ComposeColor(0xFF38BDF8).copy(alpha = 0.22f + 0.12f * pulse01), radius = thumbR * 1.75f, center = thumbCenter)
                drawCircle(ComposeColor(0xFF60A5FA).copy(alpha = 0.45f + 0.15f * pulse01), radius = thumbR * 1.32f, center = thumbCenter)
                drawCircle(ComposeColor(0xFFF0F9FF), radius = thumbR * 0.92f, center = thumbCenter)
                drawCircle(
                    color = ComposeColor(0xFF60A5FA),
                    radius = thumbR * 0.92f,
                    center = thumbCenter,
                    style = Stroke(width = 1.25.dp.toPx())
                )
                val dpScale = this.density
                val glowColors = listOf(
                    ComposeColor(0xFFE0F2FE),
                    ComposeColor(0xFF7DD3FC),
                    ComposeColor(0xFF38BDF8)
                )
                val minBound = 2.dp.toPx()
                val maxBoundX = (w - minBound).coerceAtLeast(minBound)
                val minBoundY = cy - 17.dp.toPx()
                val maxBoundY = cy + 17.dp.toPx()
                for (sp in computeFrameScrubSparkles(visualPhase)) {
                    val sx = (thumbCenter.x + sp.dxDp * dpScale).coerceIn(minBound, maxBoundX)
                    val sy = (thumbCenter.y + sp.dyDp * dpScale).coerceIn(minBoundY, maxBoundY)
                    val spCenter = Offset(sx, sy)
                    val rPx = sp.radiusDp * dpScale
                    val spColor = glowColors[sp.tintTier.coerceIn(0, glowColors.lastIndex)]
                    if (sp.isStar) {
                        drawCircle(ComposeColor(0xFF38BDF8).copy(alpha = sp.alpha * 0.26f), radius = rPx * 1.35f, center = spCenter)
                        val inner = rPx * 0.26f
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
                        drawPath(starPath, spColor.copy(alpha = sp.alpha))
                        drawCircle(ComposeColor.White.copy(alpha = sp.alpha * 0.85f), radius = (rPx * 0.30f).coerceAtLeast(0.8f), center = spCenter)
                    } else {
                        drawCircle(ComposeColor(0xFF38BDF8).copy(alpha = sp.alpha * 0.24f), radius = rPx * 1.9f, center = spCenter)
                        drawCircle(spColor.copy(alpha = sp.alpha * 0.90f), radius = rPx, center = spCenter)
                    }
                }
            } else {
                // 现代液态银白滑块珠：静止通透克制，拖动时泛暖橙余热晕、短焰尾与微弱火星；上滑趋向帧步进时同步淡出暖晕避免撞色
                val scrubBlend = if (supportsFrameScrub) liftProgress.coerceIn(0f, 1f) else 0f
                val emberFade = 1f - (scrubBlend / 0.72f).coerceIn(0f, 1f)
                val emberWarmth = if (enabled) emberState.heat * emberFade else 0f
                val tailEnergyEff = if (enabled) emberState.tailEnergy * emberFade else 0f
                if (emberWarmth > 0.02f && tailEnergyEff > 0.03f) {
                    drawEmberFlameTailGlow(
                        thumbCenter = thumbCenter,
                        startX = startX,
                        endX = endX,
                        trackHeightPx = trackW,
                        thumbRadiusPx = thumbR,
                        heat = emberWarmth,
                        tailEnergy = tailEnergyEff,
                        phase = emberState.phase,
                        dragDir = emberState.tailDir,
                        wideSpread = true
                    )
                }
                if (emberWarmth > 0.015f) {
                    drawCircle(
                        color = EmberPalette.glowColor(alpha = 0.30f * emberWarmth),
                        radius = thumbR * (1.50f + 0.16f * emberWarmth),
                        center = thumbCenter
                    )
                }
                if (scrubBlend > 0.08f && enabled) {
                    drawCircle(
                        color = ComposeColor(0xFF38BDF8).copy(alpha = 0.24f * scrubBlend),
                        radius = thumbR * 1.58f,
                        center = thumbCenter
                    )
                }
                val idleHaloAlpha = (if (dragging) 0.28f else 0.22f) * (1f - emberWarmth) * (1f - scrubBlend)
                if (idleHaloAlpha > 0.01f) {
                    drawCircle(
                        color = ComposeColor.White.copy(alpha = idleHaloAlpha),
                        radius = thumbR * 1.48f,
                        center = thumbCenter
                    )
                }
                val warmPearl = lerp(ComposeColor(0xFFFAFAFC), ComposeColor(0xFFFFF2E2), emberWarmth * 0.52f)
                val pearlColor = lerp(warmPearl, ComposeColor(0xFFE0F2FE), scrubBlend * 0.85f)
                drawCircle(pearlColor, radius = thumbR * 0.92f, center = thumbCenter)
                // 推子中心极微小炭芯：静止低透明暗示余烬，拖动时升温暖亮，上滑过渡为冰蓝
                val coreColor = lerp(
                    EmberPalette.thumbCoreColor(emberWarmth),
                    ComposeColor(0xFF38BDF8),
                    scrubBlend
                )
                drawCircle(
                    color = coreColor.copy(alpha = 0.34f + 0.48f * emberWarmth + 0.30f * scrubBlend),
                    radius = thumbR * (0.27f + 0.07f * emberWarmth),
                    center = thumbCenter
                )
                if (emberWarmth > 0.06f) {
                    drawCircle(
                        color = ComposeColor(EmberPalette.CORE_HIGHLIGHT).copy(alpha = 0.72f * emberWarmth),
                        radius = thumbR * 0.14f,
                        center = thumbCenter
                    )
                }
                // 短细拉丝焰尾 + 微弱燃薪炭烬火星（全程收在 24dp 进度条画布与 46dp 胶囊安全边界内）
                if (emberWarmth > 0.02f) {
                    if (tailEnergyEff > 0.03f) {
                        drawEmberFlameTailStreaks(
                            thumbCenter = thumbCenter,
                            startX = startX,
                            endX = endX,
                            heat = emberWarmth,
                            tailEnergy = tailEnergyEff,
                            phase = emberState.phase,
                            dragDir = emberState.tailDir,
                            wideSpread = true
                        )
                    }
                    drawEmberSparkles(
                        thumbCenter = thumbCenter,
                        startX = startX,
                        endX = endX,
                        heat = emberWarmth,
                        phase = emberState.phase,
                        dragDir = emberState.dragDir,
                        wideSpread = true
                    )
                }
            }
            // 普通播放/普通拖动时的微型上移提示（零遮挡、不影响操作，不干扰进度点与时间码）
            val hint = computeUpwardScrubHint(
                supportsFrameScrub = supportsFrameScrub,
                dragging = dragging,
                frameScrubbing = frameScrubbing,
                liftProgress = liftProgress,
                phase = visualPhase
            )
            if (hint.visible) {
                val dpScale = this.density
                val hintX = thumbCenter.x.coerceIn(startX + 4.dp.toPx(), endX - 4.dp.toPx())
                val hintColor = lerp(ComposeColor(0xFFDCEAFE), ComposeColor(0xFF7DD3FC), hint.blueBlend)
                val baseGap = thumbR * 0.92f + 1.2.dp.toPx()
                val topLimit = cy - 18.dp.toPx()
                if (hint.tetherHeightDp > 0.2f) {
                    val tTop = (cy - baseGap - hint.tetherHeightDp * dpScale - 1.2.dp.toPx()).coerceAtLeast(topLimit)
                    drawLine(
                        color = hintColor.copy(alpha = 0.42f * hint.blueBlend),
                        start = Offset(hintX, cy - baseGap),
                        end = Offset(hintX, tTop),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                fun drawChevron(offsetDp: Float, alpha: Float, halfWDp: Float, peakHDp: Float, strokeDp: Float) {
                    if (alpha <= 0.02f) return
                    val peakY = (cy - baseGap - offsetDp * dpScale).coerceAtLeast(topLimit)
                    val halfW = halfWDp * dpScale
                    val peakH = peakHDp * dpScale
                    val p = Path().apply {
                        moveTo(hintX - halfW, peakY + peakH)
                        lineTo(hintX, peakY)
                        lineTo(hintX + halfW, peakY + peakH)
                    }
                    drawPath(
                        path = p,
                        color = hintColor.copy(alpha = alpha),
                        style = Stroke(width = strokeDp * dpScale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                drawChevron(hint.primaryOffsetDp, hint.primaryAlpha, 3.2f, 2.0f, 1.2f)
                if (hint.secondaryVisible && hint.secondaryAlpha > 0.02f) {
                    drawChevron(hint.secondaryOffsetDp, hint.secondaryAlpha, 2.8f, 1.8f, 1.05f)
                }
            }
        }
    }
}

private fun fracOf(x: Float, widthPx: Int): Float =
    if (widthPx <= 0) 0f else (x / widthPx.toFloat()).coerceIn(0f, 1f)

// endregion

@Composable
private fun <T> Flow<T>.collectState(initial: T): State<T> = collectAsState(initial)
