package com.wotagei.cam.ui

import android.app.Activity
import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import com.wotagei.cam.diag.Diag as Log
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wotagei.cam.BuildConfig
import com.wotagei.cam.R
import com.wotagei.cam.bt.BtSpeakerController
import com.wotagei.cam.camera.CameraController
import com.wotagei.cam.camera.CameraPulse
import com.wotagei.cam.camera.CameraWatchClock
import com.wotagei.cam.camera.DeviceStatus
import com.wotagei.cam.camera.DirectSink
import com.wotagei.cam.camera.GlRenderEngine
import com.wotagei.cam.camera.LevelSensor
import com.wotagei.cam.camera.PreviewOrientation
import com.wotagei.cam.camera.PreviewSink
import com.wotagei.cam.camera.PreviewStatus
import com.wotagei.cam.camera.RecordStatus
import com.wotagei.cam.camera.concurrentCameraIdsWith
import com.wotagei.cam.core.AeMode
import com.wotagei.cam.core.hasAdjustableFocus
import com.wotagei.cam.core.forcedShutterOutOfRange
import com.wotagei.cam.core.segmentCapApproached
import com.wotagei.cam.core.AfMode
import com.wotagei.cam.core.FrameEffect
import com.wotagei.cam.core.WbPreset
import com.wotagei.cam.core.DisplayScale
import com.wotagei.cam.core.displayScaleReadoutLabel
import com.wotagei.cam.core.CamPill
import com.wotagei.cam.core.MarkerLineColor
import com.wotagei.cam.core.MarkerLines
import com.wotagei.cam.core.HudItem
import com.wotagei.cam.core.LensType
import com.wotagei.cam.core.MediaAccessState
import com.wotagei.cam.core.RenderMode
import com.wotagei.cam.skill.SkillRepository
import com.wotagei.cam.stance.PreviewStreamGeometry
import com.wotagei.cam.stance.StanceFeature
import com.wotagei.cam.core.isMediaStoreVideoUri
import com.wotagei.cam.core.mediaAccessLabel
import com.wotagei.cam.core.mediaAccessState
import com.wotagei.cam.core.needsMediaAccessHint
import com.wotagei.cam.core.Stabilize
import com.wotagei.cam.core.TOP_BAR_CHROME_RESERVE_DP
import com.wotagei.cam.core.aspectOf
import com.wotagei.cam.core.TapPoint
import com.wotagei.cam.core.WotaParams
import com.wotagei.cam.core.WotaTiers
import com.wotagei.cam.core.popupWidthCapPx
import com.wotagei.cam.media.SeriesStore
import com.wotagei.cam.media.VideoThumbnail
import com.wotagei.cam.media.formatDuration
import com.wotagei.cam.media.persistPickReadPermission
import com.wotagei.cam.media.rememberMediaRepo
import com.wotagei.cam.media.WotaDb
import com.wotagei.cam.player.AudioTrackKind
import com.wotagei.cam.player.ComparePractice
import com.wotagei.cam.player.LoopMode
import com.wotagei.cam.player.PostStopSync
import com.wotagei.cam.player.nextCcwQuarter
import com.wotagei.cam.player.pinchZoom
import com.wotagei.cam.player.splitAudioPlanOf
import com.wotagei.cam.player.TrackSync
import com.wotagei.cam.player.WotaPlayerSurface
import com.wotagei.cam.player.WotaSeekBar
import com.wotagei.cam.player.rememberPlayerEngine
import com.wotagei.cam.ui.design.EmberThumbStyle
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.drawEmberTrackAndThumb
import com.wotagei.cam.ui.design.isEmberSliderEnabled
import com.wotagei.cam.ui.design.observeEmberDragPointer
import com.wotagei.cam.ui.design.rememberEmberSliderInteraction
import com.wotagei.cam.ui.theme.MonoStyle
import com.wotagei.cam.core.ArcConvertMode
import com.wotagei.cam.record.AudioProbe
import com.wotagei.cam.record.AudioTrack
import com.wotagei.cam.record.AndroidTakeSettlementBackend
import com.wotagei.cam.record.ArcDropLog
import com.wotagei.cam.record.ArcDropSegment
import com.wotagei.cam.record.ArcRateProbe
import com.wotagei.cam.record.AutoStopRules
import com.wotagei.cam.record.Bounded
import com.wotagei.cam.record.BoundedStore
import com.wotagei.cam.record.CameraLostWatch
import com.wotagei.cam.record.CaptureState
import com.wotagei.cam.record.CaptureTrackLostReason
import com.wotagei.cam.record.DEFAULT_AUDIO_CHANNELS
import com.wotagei.cam.record.OutputSink
import com.wotagei.cam.record.PendingName
import com.wotagei.cam.record.RecordError
import com.wotagei.cam.record.RecordHealthWindow
import com.wotagei.cam.record.RecordProfile
import com.wotagei.cam.record.RecordResult
import com.wotagei.cam.record.RecordSession
import com.wotagei.cam.record.Recorder
import com.wotagei.cam.record.RecorderDelivery
import com.wotagei.cam.record.Recorders
import com.wotagei.cam.record.RetryAction
import com.wotagei.cam.record.RotateFailLog
import com.wotagei.cam.record.STORE_CALL_BUDGET_MS
import com.wotagei.cam.record.SessionDelta
import com.wotagei.cam.record.SessionDeliverySink
import com.wotagei.cam.record.HealthVerdict
import com.wotagei.cam.record.muxRecoveredCode
import com.wotagei.cam.record.MAX_RESTART_ATTEMPTS
import com.wotagei.cam.record.MIN_OUTPUT_BYTES
import com.wotagei.cam.record.PlaybackCaptureController
import com.wotagei.cam.record.VIDEO_WINDOW_MS
import com.wotagei.cam.record.FULL_WINDOW_MS
import com.wotagei.cam.record.TakeSettlement
import com.wotagei.cam.record.VideoStore
import com.wotagei.cam.record.audioTrackPlan
import com.wotagei.cam.record.engineWatchdogTrips
import com.wotagei.cam.record.healthVerdict
import com.wotagei.cam.record.recordOrientationHint
import com.wotagei.cam.record.resolveOutputBytes
import com.wotagei.cam.record.retryActionOf
import com.wotagei.cam.record.rotateFailLedgerLine
import com.wotagei.cam.record.shouldDiscardAbandonedSink
import com.wotagei.cam.record.streamHealthVerdict
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.anim.MergeDebugBadge
import com.wotagei.cam.ui.design.WotaChip
import com.wotagei.cam.ui.design.LocalPreviewOverlaysOn
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaType
import com.wotagei.cam.ui.design.WotaHit
import com.wotagei.cam.ui.design.WotaIconButton as DesignIconButton
import com.wotagei.cam.ui.design.HudTopBar
import com.wotagei.cam.ui.design.WotaTopIconButton
import com.wotagei.cam.ui.design.WotaNoticeData
import com.wotagei.cam.ui.design.WotaNoticeStack
import com.wotagei.cam.ui.design.WotaFullState
import com.wotagei.cam.ui.design.NoticeTone
import com.wotagei.cam.ui.design.HudAdaptive
import com.wotagei.cam.ui.design.HudLumaSource
import com.wotagei.cam.ui.design.LocalHudPopupAdaptive
import com.wotagei.cam.ui.design.LocalHudBright
import com.wotagei.cam.ui.design.LocalHudLumaSource
import com.wotagei.cam.ui.design.LocalHudPreviewRect
import com.wotagei.cam.ui.design.rememberLocalHudBright
import com.wotagei.cam.ui.design.trackHudBounds
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.wotagei.cam.ui.design.WotaSpace
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.wotaCard
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.dialog.CurvePopup
import com.wotagei.cam.ui.dialog.MediaAccessDialog
import com.wotagei.cam.ui.dialog.evText
import com.wotagei.cam.ui.dialog.lensLabelRes
import com.wotagei.cam.ui.dialog.observed
import com.wotagei.cam.ui.dialog.shutterText
import com.wotagei.cam.ui.dialog.sizeText
import com.wotagei.cam.ui.skill.SkillPickerDialog
import com.wotagei.cam.ui.theme.WotaAccent
import com.wotagei.cam.ui.theme.WotaBg
import com.wotagei.cam.ui.theme.WotaDivider
import com.wotagei.cam.ui.theme.WotaSurface
import com.wotagei.cam.ui.theme.WotaText
import com.wotagei.cam.ui.theme.WotaWarn
import com.wotagei.cam.ui.widget.CameraSurface
import com.wotagei.cam.ui.widget.LiveAttitudeCard
import com.wotagei.cam.ui.widget.MarkerLineOverlay
import com.wotagei.cam.ui.widget.LiveRefLineOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * 录制页（06 文档 §4）：**五枚可拖动的容器**浮在预览之上 —— 顶栏胶囊组 / 左竖 Dock / 右竖 Dock /
 * **录制键右侧**的常驻读数块（六项第 4 条）/ 底栏那枚紧凑胶囊 Dock（13 号计划第 5 条的两级模型）。
 *
 * 渲染与定位的代码全在 `ui/HudLayer.kt`（与「编辑控件」页同一条路），这一页只管三件事：
 * ① 从相机 / 录制 / 参数总线取这一帧的读数造 [HudCtx]；② 从 prefs 读 `hud_layout` 位置表并把
 * 用户拖过的坐标钳进安全区（[clampZonePos]）；③ 就近胶囊的锚点表与弹出宿主。
 * 位置表的哨兵档（用户没拖过）走 B1–B3 的原生对齐：画面吃满整屏，五枚容器各自用 safeDrawing /
 * 实测避让量贴边；没有"竖屏走列布局"的分支，也没有左参数抽屉（创作项已按六项第 2 条收进左竖 Dock）。
 * 参考线永远画在实际预览矩形上。
 *
 * 跨模块接缝全部走 public API：
 * - 取景：[CameraController]（页面级 ViewModel）+ [CameraSurface]，换渲染模式即换 sink 重建引擎；
 * - 录制：[Recorders.create] + [VideoStore]，DIRECT 把编码面交给 Camera2 会话，GPU 交给 [GlRenderEngine]；
 * - 回看：[VideoStore] 已清 IS_PENDING，这里只 `repo.invalidate()` 让媒体库重查。
 */
/**
 * 录制页顶栏图标钮适配（P1-B · 画布 05 §1.1）：统一渲染成 32×32 r12（WotaShape.level5）方钮 /
 * 14 图标 / 白 8% 底 + 白 18% 边。函数名保留 `WotaIconButton` 是为了保住
 * `ExperimentalSplitGateTest` 钉的分屏入口文本锚点（`if (experimentalOn) {\n WotaIconButton(`）；
 * 命中盒沿用 [WotaHit.iconButton]（38dp）以保持顶栏整排 44dp 的既有实测高与锚点让位公式。
 * 分屏练习播放器里的圆形按钮走 [DesignIconButton]（原 design.WotaIconButton 别名）。
 */
@Composable
private fun WotaIconButton(
    image: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    WotaTopIconButton(
        image = image,
        description = description,
        onClick = onClick,
        modifier = modifier,
        selected = selected,
        onLongClick = onLongClick,
        size = 34.dp,
        iconSize = 16.dp,
        corner = 9.dp,
        hitSize = WotaHit.iconButton
    )
}

@Composable
private fun SplitChromeIconButton(
    image: ImageVector,
    description: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    WotaTopIconButton(
        image = image,
        description = description,
        onClick = onClick,
        modifier = modifier,
        selected = selected,
        onLongClick = onLongClick,
        size = 24.dp,
        iconSize = 13.dp,
        hitSize = 28.dp,
        corner = 7.dp
    )
}

@Composable
private fun SplitCompactRecordButton(
    recording: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = if (recording) "停止录制" else "开始录制" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(2.dp, Color.White.copy(alpha = 0.92f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            when {
                busy -> CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                recording -> Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(2.5.dp))
                        .background(Color.White)
                )
                else -> Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935))
                )
            }
        }
    }
}

/**
 * 从任意 context 往上找宿主 [MainActivity]（`LocalContext` 可能是 ContextThemeWrapper 包出来的）。
 * Activity 级自愈布防要用它——页面手里就有现成的 [CameraController]，不必再按路由回查
 * backStackEntry（那条路在冷启/快速导航竞态下会拿到 null，兜底层不许靠运气布防）。
 */
private fun findHostActivity(ctx: Context): MainActivity? {
    var c: Context? = ctx
    while (c != null) {
        if (c is MainActivity) return c
        c = (c as? ContextWrapper)?.baseContext
    }
    return null
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Suppress("LongMethod")
fun CameraScreen(
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onPracticeFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    // B12 测量入口：组合体起点时间戳（探针关闭时恒 0）。前面再串一枚编译期常量
    // BuildConfig.HUD_RECOMP_PROBE：debug/release 里它是 false（javac 常量），Kotlin 折叠后
    // 整句连 @Volatile 读都不剩——正常变体的关闭态是真正的零开销。
    // 终点在函数末尾，两者之差就是"这份 UI 自己在一帧里花掉多少组合时间"——审查 B12 要的就是这个数。
    val hudProbeStartNs =
        if (BuildConfig.HUD_RECOMP_PROBE && HudRecompProbe.enabled) System.nanoTime() else 0L
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext }
    val owner = LocalLifecycleOwner.current
    val hostActivity = remember(context) { findHostActivity(context) }
    val storeOwner = LocalViewModelStoreOwner.current
    // 门面收口到 **Activity 作用域**（2026-10-30 生命周期重构，黑屏五轮定案后的结构修复）：
    // 相机管线的寿命 = 窗口寿命，而非导航条目——此前 per-entry 作用域让"导航竞态拆组合"
    // 连带杀死引擎/GL 缓存/全部接线，才有保活定时器、组合在场回报、recreate 兜底这一整串
    // 补丁。收口后：页面只负责「可见时驱动、隐藏时按保活策略收放」；导航怎么竞争都动不到
    // 相机状态，重新组合（含 recreate）拿回的就是同一个控制器与同一枚 GL 引擎。
    val ctrl = remember(hostActivity, storeOwner) {
        if (hostActivity != null) CameraController.of(hostActivity)
        else CameraController.of(checkNotNull(storeOwner) { "CameraScreen 必须在 NavHost 目的地内使用" })
    }
    val params = ctrl.params
    // 默认档位必须在建 sink 之前套用：渲染模式默认值会决定首个 sink 是 GL 还是直显，晚一帧就白起一个 GL 线程
    WotaSettings.applyDefaultsOnce(app, params)
    val repo = rememberMediaRepo()

    val ui by ctrl.state.observed()
    val renderMode by params.renderMode.observed()
    val size by params.size.observed()
    val fps by params.fps.observed()
    val shutter by params.shutter.observed()
    val iso by params.iso.observed()
    val ev by params.ev.observed()
    // 帧率坍塌守卫（2026-10-28 用户6/7）：持续低帧时顶栏告警行如实告知「画面为什么卡」
    val lowFpsHint by params.lowFpsHint.observed()
    val aeMode by params.aeMode.observed()
    val wbMode by params.wbMode.observed()
    val stabilize by params.stabilize.observed()
    val afMode by params.afMode.observed()
    val kelvin by params.kelvin.observed()
    val tint by params.tint.observed()
    val zoom by params.zoom.observed()
    val flash by params.flash.observed()
    val frameEffect by params.frameEffect.observed()
    val zebraThreshold by params.zebraThreshold.observed()
    val zebraDensity by params.zebraDensity.observed()
    val peakingStrength by params.peakingStrength.observed()
    val peakingColor by params.peakingColor.observed()
    val curveStack by params.curve.observed()
    // 色调（29 §4.3，2026-10-28）：烘进同一条 LUT，随长键下发（换引擎同曲线一样补发）
    val toneParams by params.tone.observed()
    val bitrate by params.bitrate.observed()
    val refLines by params.refLines.observed()
    val levelEnabled by params.levelEnabled.observed()
    val arcMergeDeadband by params.arcMergeDeadband.observed()
    /** 画面降噪档（2026-10-26）：实际生效档由 core.effectiveVideoDenoise 与本页 renderMode 共同裁决 */
    val videoDenoise by params.videoDenoise.observed()
    /**
     * 音频降噪档（2026-10-27）：与画面降噪一起算"降噪是否生效中"。必须在组合里**收集**而不是
     * 读 `.value`——后者不订阅变化，且触发 lint `StateFlowValueCalledInComposition`。
     */
    val audioDenoise by params.audioDenoise.observed()
    /**
     * Glow 参数（2026-10-27）：整份参数一个流。滑杆拖动时每拍只写总线，落盘走 [persist].flush()。
     * 长键 LaunchedEffect 会把它下发给 `GlowProvider`（不触发重画，见 setGlowParams 的注释）。
     */
    val glowParams by params.glowParams.observed()
    /**
     * 残影参数（R2，2026-11-05）：与 Glow 同一套总线纪律——改参每拍只写总线、落盘走
     * [persist].flush()、独立 LaunchedEffect 下发给 `EchoProvider`（不触发重画）。
     */
    val echoParams by params.echoParams.observed()
    /** 上屏渲染比例（2026-10-27）：只影响窗口 pass 的离屏 RT；换引擎由下面那条长键补发 */
    val displayScale by params.displayScale.observed()
    // 站位指示线（2026-10-27 二轮定版）：**线的开/关只由线数驱动**（0 = 关），没有独立开关——
    // 点按圆钮出的浮层控件被误点（点外部即关）也不会连累线消失，这是用户点名要的行为。
    // markerControlsOpen 是纯 UI 态：+/线数/- 与间距滑杆那层透明浮层的开/关。
    val markerCount by params.markerCount.observed()
    val markerSpread by params.markerSpread.observed()
    val markerColor by params.markerColor.observed()
    var markerControlsOpen by remember { mutableStateOf(false) }
    var markerColorPop by remember { mutableStateOf(false) }
    var markerOpenedAtMs by remember { mutableLongStateOf(0L) }
    var markerColorOpenedAtMs by remember { mutableLongStateOf(0L) }
    // 浮层落点（2026-10-27 三轮）：实测的**圆钮**矩形 = 锚点，实测的**右 Dock 槽**矩形 = 右侧保留区。
    // 都取窗口坐标（boundsInWindow），与 PopupPositionProvider 的坐标口径一致；
    // 用户两次点名落点问题（先"别漂画面中间"，再"别压右 Dock"），所以这里不写任何手算常量。
    var markerAnchorRect by remember { mutableStateOf<Rect?>(null) }
    var rightDockSlotRect by remember { mutableStateOf<Rect?>(null) }
    val fineRightRailLefts = remember { mutableMapOf<HudEntry, Float>() }
    // 右上独立水平俯仰仪实测矩形：marker 两个浮层（控件/选色）的右缘还必须避让它，
    // 否则滑杆「间距」与仪表叠字（.22 实拍）。测量不到时退回只用右轨保留区。
    var attitudeCardRect by remember { mutableStateOf<Rect?>(null) }
    // ---- 站位提示（方案 32 M3）：AI 自主站位判定（不绑站位线），预览态专属，
    //      录制开始自动关闭（§5.1）、切前置关闭（D13）。Controller 是页面级单例。
    val stance = remember(app) { StanceFeature.get(app) }
    val stanceState by stance.state.observed()
    var stanceControlsOpen by remember { mutableStateOf(false) }
    // 「选择技」弹窗与已选计数（录制文件名前缀来源）
    val skillRepo = remember(app) { SkillRepository.get(app) }
    val skillState by skillRepo.state.collectAsState()
    val skillSelectedCount = skillState.selectedRefs.size
    var skillPickerOpen by remember { mutableStateOf(false) }
    var stanceOpenedAtMs by remember { mutableLongStateOf(0L) }
    var stanceAnchorRect by remember { mutableStateOf<Rect?>(null) }
    // 模型组装配 + 引擎槽接缝（prepare 幂等；hooks 一次性注入）
    remember(app) {
        // B16：装配前先同步渲染门（首帧 renderMode），避免 DIRECT 冷启按 GPU 偏好先装配一遍。
        stance.setRenderGpuAllowed(renderMode == RenderMode.GPU)
        stance.prepare(app)
        stance.attachHook = { s, r -> ctrl.setAnalysisTarget(s, r) }
        stance.detachHook = { ctrl.setAnalysisTarget(null) }
        // Controller 非配置销毁时，reader 的最终 close 也交给分析 owner，避免 Main 与在途帧并发。
        ctrl.analysisOwnerRelease = { stance.onCameraControllerCleared() }
        // 分析流按预览画幅比选 YUV 档（否则分析帧与预览 FOV 不同，叠框/判定都偏）
        stance.targetAspectProvider = {
            if (size.height > 0) size.width.toFloat() / size.height else null
        }
        // YUV 尺寸表从当前镜头的 characteristics 现取（枚举完成前回退默认档）
        stance.characteristicsProvider = { ctrl.currentCharacteristics() }
        // Y09/B14：分析 reader 的复用键取「实际槽位」（与 D13 的 frontLens 同一条真值）——
        // 请求中的档位可能还没落到物理头，拿它当键会把旧 FOV 的 reader 复用到新镜头上。
        stance.lensKeyProvider = { ctrl.state.value.currentSlot?.key }
        true
    }
    // 常驻 HUD 与震动开关是纯 UI 设置，直接读 prefs：走参数总线会被 applyDefaultsOnce 的
    // 「进程内只套一次」挡住，在设置页改完回录制页看不到效果
    val settingsPrefs = remember(app) { WotaSettings.of(app) }
    var surfaceViewPrefOn by remember(settingsPrefs) { mutableStateOf(WotaSettings.surfaceViewDirect(settingsPrefs)) }
    val surfaceViewGuard = remember { SurfaceViewHealthGuard() }
    var surfaceViewDegraded by remember { mutableStateOf(false) }
    DisposableEffect(settingsPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == null || key == WotaSettings.KEY_SURFACE_VIEW_DIRECT) {
                val next = WotaSettings.surfaceViewDirect(prefs)
                if (next && !surfaceViewPrefOn) {
                    surfaceViewGuard.reset()
                    surfaceViewDegraded = false
                }
                surfaceViewPrefOn = next
            }
        }
        settingsPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settingsPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // 配置持久化会话（用户反馈第 1 条）：进页冻结影子=当前总线（applyDefaultsOnce 之后），
    // 五个动作完成点（H1-H5）与滑杆松手只 flush「本次会话真的动过」的字段，无差异不写盘。
    // 声明位置必须先于 :closePill 与 previewStage（局部声明先于使用）
    val persist = remember(params) { ParamsPersistSession(settingsPrefs, params) }
    // H5 兜底：滑杆拖完没关弹窗就按 Home / 从最近任务划掉——退后台这一刻补一次落盘
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) persist.flush()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val hudMask = WotaSettings.hudItems(settingsPrefs)
    // #54：控件胶囊的显隐位掩码，默认全开；关掉的那几颗整颗不出现（不是变灰）
    val hiddenPills = CamPill.hiddenOf(WotaSettings.hudPills(settingsPrefs))
    // 高级功能总开关（plan36 §11.3）：关闭时下列算法控件隐藏，且实际下发一律走“关”值。
    // 持久化值仍留在参数总线里，下次打开总开关恢复；关闭期间不初始化 GL 资源。
    val advancedOn = WotaSettings.advanced(settingsPrefs)
    // 实验功能总门（plan36 §11.3）：分屏属于“会改变版面/画面内容”的实验项，关闭时不显示入口。
    val experimentalOn = advancedOn && WotaSettings.experimental(settingsPrefs)
    val effectiveFrameEffect = if (advancedOn) frameEffect else FrameEffect.NONE
    val effectiveCurve = if (advancedOn) curveStack else com.wotagei.cam.core.CurveStack.IDENTITY
    val effectiveTone = if (advancedOn) toneParams else com.wotagei.cam.core.ToneParams.IDENTITY
    val effectiveGlow = if (advancedOn) glowParams else com.wotagei.cam.core.GlowParams.DEFAULT
    val effectiveEcho = if (advancedOn) echoParams else com.wotagei.cam.core.EchoParams()
    val effectiveVideoDenoise =
        if (advancedOn) videoDenoise else com.wotagei.cam.core.VideoDenoise.OFF
    val effectiveAudioDenoise =
        if (advancedOn) audioDenoise else com.wotagei.cam.core.AudioDenoise.OFF
    // 高级功能关闭时整颗隐藏的控件（保留位置表，重新打开回原位）
    val advancedPills = setOf(
        CamPill.MONITOR, CamPill.GLOW, CamPill.TONE, CamPill.ECHO, CamPill.DENOISE, CamPill.CURVE
    )
    LaunchedEffect(advancedOn) { params.advancedEnabled.value = advancedOn }
    val levelBuzz = WotaSettings.levelBuzzEnabled(settingsPrefs)

    /**
     * 录制期转换是否激活：强制档 24/25 且本机无原生精确档（※ 档）时按设置给出模式
     * （默认自动抽帧补弧）。设备有精确档时返回 null——原生帧率无需转换。
     */
    fun arcConvertNow(): ArcConvertMode? =
        if (fps.value in WotaTiers.REQUIRED_FPS && !fps.exact) {
            WotaSettings.arcConvertMode(settingsPrefs)
        } else {
            null
        }

    // §59/§74：容量段取哪一档取决于顶栏真能给多宽。这条账放在 safeW 量到之后再算（见下面的 topBarRoomDp），
    // 因为它必须与顶栏胶囊组自己的布局上限 topBarMaxWidthDp **同一个来源**：套了 safeDrawingPadding()
    // 之后的安全区实测宽，而不是 configuration.screenWidthDp（本机横屏两者差 34dp，就是挖孔那条边）
    val configuration = LocalConfiguration.current
    val focusPoint by params.focusPoint.observed()
    // 对焦锁定（用户反馈第 2 条）：锁定态 + 锁定锚点（常显框与锁标的数据源）
    val focusLocked by params.focusLocked.observed()
    val focusLockPoint by params.focusLockPoint.observed()
    val lens by params.lens.observed()
    val audioEnabled by params.audioEnabled.observed()

    val runner = remember(ctrl) { RecordRunner(app, params, ctrl, { repo.db() }) }
    // 设备丢失转移检测器（跨重组保活）：观察钩子的"上一拍设备态"住在这里，纯函数折叠见 CameraLostWatch
    val cameraLostWatch = remember { CameraLostWatch() }
    val recStatus by runner.status.observed()
    val recElapsedSec by remember(runner) {
        runner.elapsedMs.map { it / 1000L }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = 0L)
    val recDb by runner.volumeDb.observed()
    // 换段预提示（2026-10-28 审查加固）：pollTask 按真实写入字节置位，录制结束自动清
    val segNearCap by runner.segNearCap.observed()
    // B13：起录按下的本地闩锁 = 合成 PREPARE。insert + 编码器准备要 1~2s，这段里 runner.status
    // 还没离开 IDLE；按钮若等状态回流才变忙碌，第二按会再排一次 start——工作线程拒非 IDLE 的
    // 重复 start，那一按等于被静默吞掉。闩锁在按下的同一下拉响（同一次点击里立即可见），
    // 状态机一旦自己接管（离开 IDLE）就交还，此后按真实 PREPARE/START 语义走。
    var startQueued by remember { mutableStateOf(false) }
    LaunchedEffect(recStatus) {
        if (recStatus != RecordStatus.IDLE) startQueued = false
    }
    val recording = startQueued || recStatus == RecordStatus.START || recStatus == RecordStatus.PREPARE ||
        recStatus == RecordStatus.STOPPING

    var sheet by remember { mutableStateOf(Sheet.NONE) }
    // Toast 堆叠（§6）：最多 2 条、间距 8、顶部安全区内居中，单条驻留 2600ms。
    var hintItems by remember { mutableStateOf<List<WotaNoticeData>>(emptyList()) }
    var hintSeq by remember { mutableStateOf(0L) }
    var lastUri by remember { mutableStateOf<Uri?>(null) }
    var freeMb by remember { mutableLongStateOf(0L) }

    // ---- 分屏（用户第 3 项）：把**完整录制页**压到左半屏，右侧让给模式面板。
    // 压缩只做 graphicsLayer 变换、布局参数一个都没动 ⇒ 参数/参考线/用户摆好的位置全部**结构性保持**
    //（什么都没重排，只是整层做了个变换）。这是**变换动画不是布局动画**，不撞 #81——守卫拦的是
    // animateColorAsState/animateDp 那类颜色与尺寸动画，animateFloatAsState 驱动的 scale 不在禁列。
    // ---- 无操作 UI 低刷新率状态机：3s 无触摸且无弹窗/拖拽/分屏动画时切入空闲节能态
    var dockDragging by remember { mutableStateOf(false) }
    var splitOn by remember { mutableStateOf(false) }
    val splitMotion = LocalMotion.current
    val splitP by animateFloatAsState(if (splitOn) 1f else 0f, splitMotion.float)
    val useSurfaceViewDirect = resolveUseSurfaceViewDirect(
        renderMode = renderMode,
        userEnabled = surfaceViewPrefOn,
        splitOn = splitOn,
        splitProgress = splitP,
        degradedToTextureView = surfaceViewDegraded
    )
    val useSurfaceViewDirectNow by rememberUpdatedState(useSurfaceViewDirect)
    // 右侧面板的第二态：false = 模式列表，true = 「实时对比播放」。
    // 切出分屏时把它清回 false ⇒ 对比子树离开组合，播放器随之被 rememberPlayerEngine 的
    // DisposableEffect 释放（切出分屏 / 返回模式列表 / 离开录制页三条出口共用这一条收尾）。
    var compareOn by remember { mutableStateOf(false) }
    LaunchedEffect(splitOn) { if (!splitOn) compareOn = false }
    // 关闭实验功能时立即收起分屏，避免入口消失后还留着一层压版面和右侧面板。
    LaunchedEffect(experimentalOn) { if (!experimentalOn) splitOn = false }

    // 「对着左片练」动线（2026-10-04 增补）：对比页发起的这次压栈带着参考片 id——
    // 取到即自动切进分屏对比模式，右半屏循环播放左片，边看参考边跳。
    // remember 包住首取：重组不再重复读桥（那时恒为 null，读了也无意义）
    val practiceLeftId = remember { ComparePractice.takeLeftId() }
    LaunchedEffect(practiceLeftId) {
        if (practiceLeftId != null && experimentalOn) {
            splitOn = true    // 先切分屏：compareOn 的复位 effect 以 splitOn 为闸，顺序不能反
            compareOn = true
        }
    }

    // ---- 就近胶囊：锚点矩形由各控件在布局期回报，弹窗同一帧就能量到位置
    val pillAnchors = remember { mutableStateMapOf<PillKey, IntRect>() }
    var pop by remember { mutableStateOf<PillKey?>(null) }
    /** 面板/抽屉/二级弹窗互斥：开任何一个都先把胶囊收掉，避免两层浮层叠字 */
    val openSheet: (Sheet) -> Unit = { s ->
        pop = null
        sheet = s
    }
    /** 只读一次总线现值，弹窗内的判据不依赖组合期的 observed 快照 */
    val closePill: () -> Unit = {
        pop = null
        // H1：关弹窗 = 用户动作完成点，把本次会话真正改过的参数落盘（用户反馈第 1 条）
        persist.flush()
    }
    val uiIdleState = remember { mutableStateOf(false) }
    var uiIdle by uiIdleState
    val lastUserTouchMs = remember { AtomicLong(SystemClock.elapsedRealtime()) }
    val hasActiveOverlay = sheet != Sheet.NONE || pop != null || stanceControlsOpen ||
        markerControlsOpen || markerColorPop || skillPickerOpen || dockDragging ||
        (splitP > 0.01f && splitP < 0.99f)
    val uiIdleLowRate = uiIdle && !hasActiveOverlay
    LaunchedEffect(hasActiveOverlay) {
        if (hasActiveOverlay) {
            uiIdle = false
            return@LaunchedEffect
        }
        while (true) {
            if (uiIdle) {
                snapshotFlow { uiIdle }.first { !it }
            }
            val remain = UI_IDLE_TIMEOUT_MS - (SystemClock.elapsedRealtime() - lastUserTouchMs.get())
            if (remain > 0L) {
                delay(remain)
                continue
            }
            uiIdle = true
            snapshotFlow { uiIdle }.first { !it }
        }
    }
    LaunchedEffect(uiIdleLowRate, fps.value) {
        applyWindowIdleRefreshRate(hostActivity, uiIdleLowRate, fps.value)
    }
    LaunchedEffect(uiIdleLowRate) {
        HudFrost.setIdleLowRate(uiIdleLowRate)
    }
    DisposableEffect(hostActivity) {
        onDispose { applyWindowIdleRefreshRate(hostActivity, false, 60) }
    }
    DisposableEffect(Unit) {
        onDispose { HudFrost.setIdleLowRate(false) }
    }
    /**
     * 进入录制态就收掉就近胶囊（S3-2，与 [openSheet] 里那句 `pop = null` 同语义）。
     * 三个"开面板"的触发点都 gate 了录制中，但 `onRecordClick` 不清 pop ⇒ 长按开镜头面板后再按快门，
     * 面板仍按**未变换**的布局矩形定位，而那颗此刻已位移并淡到 alpha 0，浮层就飘在空位上。
     */
    LaunchedEffect(recording) { if (recording) pop = null }
    // 站位提示联动（§5.1/D13）：录制窗口 = 叠加+播报+推理全停（**引擎分析槽不动**，
// 只暂停本管线回调——MediaRecorder 面已在会话里时再摘槽重建会打断录制；停录自动恢复，
// 开关与持久化都不重置）。切前置 = 直接关闭并重置开关（D13）。
    LaunchedEffect(recording) { stance.setRecordingActive(recording) }
    // B16：设置页切渲染模式 = 推理加速准入变化；与弹窗「GPU/NPU 加速」显示/装配同口径。
    LaunchedEffect(renderMode) { stance.setRenderGpuAllowed(renderMode == RenderMode.GPU) }
    // 前置 = 直接关闭并重置开关（D13）；同时挡住"在前置下重新开启"（方向语义只对后置成立）。
    // Y70：判据取**实际落定**的镜头 [CameraUiState.currentLens]，不是请求中的 `lens`——
    // 后者的档位在切镜途中已变，此时新会话还没开好，先把开关关掉会让用户在后摄上看到
    // 「前置禁用」的假判定；而真正的切换窗口由 lensSwitching 负责先停分析。
    // 两条写在同一协程里且 frontLens 在前：落定那一拍若先放行 settling，maybeAttachAfterGate
    // 会在 frontLens 还没置位的窗口里把分析挂到前置上——拆成两条 effect 就没有这条顺序保证了。
    LaunchedEffect(ui.currentSlot?.key, ui.currentLens, ui.lensSwitching, size) {
        stance.setFrontLens(ui.currentLens == LensType.FRONT)
        stance.setLensSettling(ui.lensSwitching)
        stance.onAnalysisTargetChanged()
    }

    // ---- 提示与文案（录制失败码、锁定提示、近似帧率说明）
    val lockTipText = stringResource(R.string.cam_lock_tip)
    val unsupportedText = stringResource(R.string.unsupported_by_device)
    val approxTipText = stringResource(R.string.approx_mark_tip)
    val showTip: (String) -> Unit = { text ->
        hintSeq += 1
        hintItems = (hintItems + WotaNoticeData(key = hintSeq, text = text)).takeLast(2)
    }
    val lockTip: () -> Unit = { showTip(lockTipText) }
    // 对焦锁定（用户反馈第 2 条）的文案与「首次轻触」节流：
    // 锁定成功一句；锁定期间轻触/双击/按中心对焦条目都走同一条"被挡"提示，每次上锁最多给一次
    val focusLockedTipText = stringResource(R.string.cam_focus_locked_tip)
    val focusTapLockedTipText = stringResource(R.string.cam_focus_tap_locked_tip)
    val focusLockRecordingText = stringResource(R.string.cam_focus_lock_recording)
    val focusManualLockedText = stringResource(R.string.cam_focus_manual_locked)
    val focusLockUnsupportedText = stringResource(R.string.cam_focus_lock_unsupported)
    var lockedTapTipShown by remember { mutableStateOf(false) }
    val showLockedTapTip: () -> Unit = {
        if (!lockedTapTipShown) {
            lockedTapTipShown = true
            showTip(focusTapLockedTipText)
        }
    }
    // 解锁后重置"已提示"标志（下次上锁重新给一次）
    LaunchedEffect(focusLocked) { if (!focusLocked) lockedTapTipShown = false }

    // Toast 的进出场/驻留/移除全部交给 WotaNoticeStack（每项独立生命周期）：
    // 旧单条两阶段计时（hintShown）已由堆叠宿主统一处理。
    LaunchedEffect(focusPoint) {
        if (focusPoint == null) return@LaunchedEffect
        delay(FOCUS_HINT_MS)
        params.focusPoint.value = null
    }
    LaunchedEffect(runner) {
        runner.result.collect { result ->
            if (result == null) return@collect
            // 提示计划（纯函数，见 ui/RecordResultNotice.kt）：非 null = 本次结果**含已保存分段**
            //（干净成功、降级、混合、join 超时快照），一律走"已保存 + 附注"；null = 无产物失败。
            val plan = recordTextPlan(result)
            if (plan != null) {
                lastUri = result.uri ?: lastUri
                // 凡结果含已保存分段就刷新相册（含失败/降级/join 超时路径，2026-10-16 "录制结果
                // 如实化"）：旧实现只认 ok，失败/混合路径下已 commit 的片段要等退出重进才可见。
                repo.invalidate()
                // 分段归组与练习交付的唯一入口是**进程级会话所有者**（RecordSession →
                // TakeSettlement，Y21/R07）：页面不再自行结算。stopInternal 登记时已按会话键
                // 发起首次结算，迟到发布/终态由同一槽按确切段序对账；本页只消费它的增量。
                // 结果文案 = 原因句 + 附注句**叠加**（P3-1/P3-2 收口）：判定（哪个标志出哪件事、
                // 混合结果走「已保存 N 段」）全在 recordTextPlan 纯函数里，这里只做资源渲染——
                // 理由与附注各成一族、任两件同时命中谁也不许盖谁。
                showTip(app.recordText(plan))
            } else {
                // 只有**权威**的零产物失败才清练习桥：临时快照/发布仍在途时清掉，会漏掉随后
                // 迟到落地的成片（R07）。权威结论的练习交付统一在 lateResult 增量里等待。
                if (result.authoritative) ComparePractice.armed = false
                recordResultText(app.resources, result.error)?.let { showTip(it) }
            }
            runner.clearResult()
        }
    }
    // 迟到对账增量（R06/R07）：停录那一刻之后才 commit 的段 / 泵线程延迟收尾的终态。
    // 不补提示（同一场录制已经给过结果文案），只把相册与回看字段刷新到与结果一致。
    LaunchedEffect(runner) {
        runner.lateResult.collect { delta ->
            if (delta == null) return@collect
            lastUri = delta.result.uri ?: lastUri
            repo.invalidate()
            // 练习闭环：只有权威结论（terminal 且发布路静默）才等待结算任务；
            // 交付成功即弹回对比页。重复增量里 deliverPractice 已在桥态清空后返回 false。
            val job = delta.settlement
            if (delta.terminal && job != null && delta.practiceArmed) {
                val delivered = runCatching { job.await().practiceDelivered }.getOrDefault(false)
                if (delivered) onPracticeFinish()
            }
            runner.clearLateResult()
        }
    }
    // 自检自动重录提示：走既有 hint 通道（含淡出约 2.6s），不弹错误窗、status 全程 START。
    // 读走即清：StateFlow 对相等值去重，第二次重录置同一资源 id 若不清就再也不会发出来
    LaunchedEffect(runner) {
        runner.retryNotice.collect { id ->
            if (id == null) return@collect
            showTip(app.getString(id))
            runner.clearRetryNotice()
        }
    }
    // 画面降噪"按负载自动降档"的提示（2026-10-26，用户要求：自动降档都要看得见）：
    // 判据 [denoiseKernelLite] 与 GL 侧挑 program 用的是**同一支纯函数**（编码面像素 × 帧率），
    // 所以这里判它降档 = GL 那边确实换了轻量核。每次录制最多一条，退到 IDLE 复位。
    var denoiseLiteNotified by remember { mutableStateOf(false) }
    // 切手动对焦时提示峰值对焦（2026-10-26 反馈 #2/#7 方案G 的最小形态）：手动对焦只有屈光度
    // 滑杆没有判焦辅助确实难用，而峰值监看是既有功能——提示一次，不联动开启（联动改变用户
    // 的监看设置属习惯变更，用户未要）。每次进页一条，重复切不刷屏。
    var focusManualTipShown by remember { mutableStateOf(false) }
    LaunchedEffect(afMode) {
        if (afMode == AfMode.MANUAL && !focusManualTipShown) {
            focusManualTipShown = true
            showTip(app.getString(R.string.cam_focus_manual_peaking_tip))
        }
    }
    LaunchedEffect(recStatus) {
        when (recStatus) {
            RecordStatus.IDLE -> denoiseLiteNotified = false
            RecordStatus.START -> {
                val gpuDenoise = com.wotagei.cam.core.effectiveVideoDenoise(
                    effectiveVideoDenoise, renderMode == RenderMode.GPU
                ) == com.wotagei.cam.core.VideoDenoise.GPU_BILATERAL
                val lite = com.wotagei.cam.core.denoiseKernelLite(size.width, size.height, fps.value)
                if (!denoiseLiteNotified && gpuDenoise && effectiveFrameEffect == FrameEffect.NONE && lite) {
                    denoiseLiteNotified = true
                    showTip(app.getString(R.string.denoise_lite_tip))
                }
            }
            else -> Unit
        }
    }
    // 帧率被自动降档（2026-10-26）：引擎在一次高速档请求失败后把 fps 退到普通表可达上限，
    // 走同一条 hint 通道报出去。用户口径：**所有自动降档都要看得见**——不说的话他只看到帧率
    // 自己变了，只会当成 bug（本轮之前这条路径是"什么都不做、取景器假死"）。
    LaunchedEffect(ui.analysisDecision) { stance.onAnalysisSessionDecision(ui.analysisDecision) }
    LaunchedEffect(stanceState.fallbackTip) {
        stanceState.fallbackTip?.let { showTip(it) }
    }
    LaunchedEffect(ctrl) {
        ctrl.fpsDowngraded.collect { to ->
            if (to == null) return@collect
            showTip(app.getString(R.string.cam_fps_downgraded_tip, to))
            ctrl.clearFpsDowngrade()
        }
    }
    // 环境音丢失提示（S1-M3-05 可见化）：录制中巡检读到引擎置位即推一次，同款 hint 通道。
    // 提示是"这一刻没有环境音"的信息，结果层的「已保存 + 附注」是另一条通道（两条各自可见）
    LaunchedEffect(runner) {
        runner.ambientLostNotice.collect { id ->
            if (id == null) return@collect
            showTip(app.getString(id))
            runner.clearAmbientLostNotice()
        }
    }
    // 音频降噪「要了却没生效」（2026-10-26）：本机没有 NoiseSuppressor / 启用失败时如实报一次，
    // 免得用户以为环境音在降噪（面板文案只说"会按无降噪继续"，不说明"这一次到底有没有生效"）
    LaunchedEffect(runner) {
        runner.denoiseInactiveNotice.collect { id ->
            if (id == null) return@collect
            showTip(app.getString(id))
            runner.clearDenoiseInactiveNotice()
        }
    }
    // 录制中相机设备被系统收回（2026-10-16 M1-01）：唯一 CLOSE 发布点 Camera2Engine.handleDeviceLost
    // （onDisconnected 与建会话撞已关闭）之后引擎不自动重开，而录制侧此前无人观察——画面定格却一路
    // 录到用户停止，成片是定格画面还报「已保存」。这里订阅设备态总线，只认「录制中由非 CLOSE → CLOSE」
    // 的转移（CLOSE 同时是设备态初值，快照判定会把进页首拍误当丢失），命中即走既有 stopAsync 收尾：
    // 已录部分按正常产物保存（不许走 error 通道——那会让 RecordResult.ok=false，用户以为整场白录）。
    LaunchedEffect(runner, ctrl) {
        ctrl.state.collect { s ->
            if (cameraLostWatch.onSample(runner.status.value == RecordStatus.START, s.device)) {
                Log.w(TAG_UI, "相机设备被系统收回（device=${s.device}），录制走自动停录收尾")
                runner.onCameraLost()
            }
        }
    }
    // GL 渲染上下文丢失（R05，2026-11-19）：EGL_CONTEXT_LOST 是**终态**，CameraController 已经把
    // 整条引擎实例换掉；录制侧必须**显式停录收尾**——旧引擎的编码面已失效，本段不可能再有新帧，
    // 不显式停就会一路录到用户点停（成片尾部定格却报「已保存」，与相机丢失同族的欺骗）。
    // 这里只投递意图：START 正常收已录部分、PREPARE 中止起录，分派全在 RecordRunner 控制线程判。
    LaunchedEffect(runner, ctrl) {
        ctrl.glContextLost.collect { reason ->
            Log.w(TAG_UI, "GL 渲染上下文丢失（$reason）⇒ 通知录制侧显式收尾")
            runner.onGlContextLost()
        }
    }
    // 恢复结果必须可见（用户口径：一切自动变更都要看得见）——「已重启渲染」与
    // 「预览未在运行，引擎已重建」两种出口都说，不许静默。
    LaunchedEffect(ctrl) {
        ctrl.glRecoveryNotice.collect { notice -> showTip(notice) }
    }
    // 余量探测含 StatFs 磁盘访问（StrictMode P2，2026-10-24）：LaunchedEffect 跑在主线程
    // 组合作用域上，裸调 probeFreeSpace 会在每次录制态切换时给主线程插一刀 20~80ms 的磁盘读。
    // 探测本体重（runner 的其余路径本就在后台线程），这里只把调度切到 IO。
    LaunchedEffect(recStatus) { freeMb = withContext(Dispatchers.IO) { runner.probeFreeSpace() } }
    LaunchedEffect(Unit) { freeMb = withContext(Dispatchers.IO) { runner.probeFreeSpace() } }

    // ---- 常亮 + 高亮（产品裁决：进录制页 = 屏幕常亮 + 窗口亮度拉满，离开页面恢复进页前原状）。
    // 已于 2026-10-07 搬到「拥有窗口的那一层」：MainActivity.onRouteForWindowKeepOn → ui/WindowKeepOn.kt。
    // 旧写法（本页 View.keepScreenOn + 同条效果里的 window.attributes 整份赋值）在页面往返后会静默失效：
    // 视图 flag 合并进窗口 flag 是**边沿触发**的，而整份赋值会把窗口 flags 换回客户端快照（里面没有
    // KEEP_SCREEN_ON），此后 `View.setFlags` 又因"值没变"短路 ⇒ 直到冷启动才会恢复（#103）。
    // 真机验证路径（JVM 测不到窗口属性）：进录制页常亮且最亮；退到媒体库/设置页后亮度回原档、可正常熄屏；
    // 再从媒体库/设置/编辑页返回录制页，常亮与高亮都必须重新成立。

    // ---- 权限：页面进入时补缺失权限，回调里让门面重查（缺麦克风只降级纯视频）
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { ctrl.onPermissionsResult() }
    DisposableEffect(ctrl) {
        val missing = ctrl.missingPermissions()
        if (missing.isNotEmpty()) permissionLauncher.launch(missing)
        onDispose { }
    }

    // ---- 预览 sink：GPU 用 GlRenderEngine，DIRECT 用 DirectSink（全程不建 EGL，见 camera/DirectSink 注释）
    // GPU 引擎从门面取**页面级缓存**实例：跨设置往返（previewKeptBehind）复用同一 SurfaceTexture，
    // 相机会话因此不必重建——重建的首几拍在卓易通桥上是裸 AWB_OFF 的绿帧（2026-10-29 真机取证）
    val directSink = remember { DirectSink() }
    // R05：GL 引擎代。上下文丢失（EGL_CONTEXT_LOST）后 CameraController 整条换掉缓存实例并把
    // 代 +1；activeSink 必须以它为键重新取——否则页面 remember 回来的还是**已失效**的旧实例，
    // 之后的 bind/看门狗会把死引擎反复接回去（重挂永远救不活）。DIRECT 下代变化返回同一枚
    // directSink（remember 值相等 ⇒ 下游 effect 不会重跑）。
    val glSinkEpoch by ctrl.glSinkEpoch.collectAsState()
    val activeSink: PreviewSink = remember(renderMode, glSinkEpoch) {
        if (renderMode == RenderMode.GPU) ctrl.glSink() else directSink
    }
    val glEngine = activeSink as? GlRenderEngine
    // 高级总开关关闭时硬释放 Glow/残影/焊缝离屏资源；普通单项开关仍保留资源以便快速重开。
    LaunchedEffect(glEngine, advancedOn) { glEngine?.setAdvancedEnabled(advancedOn) }
    DisposableEffect(ctrl, activeSink) {
        runner.glProvider = { activeSink as? GlRenderEngine }
        (activeSink as? GlRenderEngine)?.onCameraSurfaceReady = { ctrl.onPreviewSurfaceReady() }
        // 显示面挂摘/重挂 → 布防手动白平衡稳压窗（卓易通桥过渡拍绿帧，2026-10-29）
        (activeSink as? GlRenderEngine)?.onDisplaySurfaceTransient = { ctrl.onPreviewSurfaceTransient() }
        // 上屏 swap 失败摘面 → 立刻请求重挂（GL 线程触发；tryEmit 线程安全）。
        // 这是「画面黑但应用活着」的唯一发生点，等看门狗轮询要 1.5~2.5s，这里当场救。
        val mainHandler = Handler(Looper.getMainLooper())
        (activeSink as? GlRenderEngine)?.onWindowSurfaceDropped = {
            if (useSurfaceViewDirectNow && surfaceViewGuard.onWindowSwapDropped(SystemClock.elapsedRealtime())) {
                Log.w(TAG_UI, "SurfaceView 连续上屏失败 ⇒ 自动回退 TextureView")
                mainHandler.post { surfaceViewDegraded = true }
            }
            ctrl.requestDisplayReattach()
        }
        (activeSink as? GlRenderEngine)?.onWindowSurfaceCreateFailed = { err ->
            if (useSurfaceViewDirectNow && surfaceViewGuard.onWindowSurfaceCreateFailed(err)) {
                Log.w(TAG_UI, "SurfaceView 建面失败(err=0x${Integer.toHexString(err)}) ⇒ 自动回退 TextureView")
                mainHandler.post { surfaceViewDegraded = true }
            }
            ctrl.requestDisplayReattach()
        }
        ctrl.bind(activeSink)
        ctrl.start()
        // 预览账（2026-10-30 黑屏三次取证）：本页停留期间相机出了多少帧、屏上真的换了多少帧。
        // 复用引擎时 GL 侧没有 EGL/矩阵日志可看，只有这两个计数差能回答"这一页到底黑不黑"——
        // 上屏帧为 0 而相机帧正常 = 上屏链死；两者都 0 = 相机没起来。
        val pageEnteredAtMs = SystemClock.elapsedRealtime()
        val camAtEntry = ctrl.frameResultCount() ?: -1L
        val dispAtEntry = ctrl.displayFrameCount() ?: -1L
        onDispose {
            (activeSink as? GlRenderEngine)?.onWindowSurfaceCreateFailed = null
            val seconds = (SystemClock.elapsedRealtime() - pageEnteredAtMs) / 1000.0
            val cam = ctrl.frameResultCount()
            val disp = ctrl.displayFrameCount()
            Log.i(
                TAG_UI,
                "预览账：本页 ${"%.1f".format(seconds)}s 相机帧=${if (cam == null || camAtEntry < 0) -1 else cam - camAtEntry}" +
                    " 上屏帧=${if (disp == null || dispAtEntry < 0) -1 else disp - dispAtEntry}" +
                    " hasSurface=${ctrl.hasDisplaySurface()} 保活=${ctrl.previewKeptBehind}"
            )
            if (ctrl.previewKeptBehind && activeSink is GlRenderEngine) {
                // 设置页覆盖 / 前台页面往返（旗标由 MainActivity 的目的地回调维护）：相机与 GL 引擎
                // 原样保活，回场零重建。窗口面已由 CameraSurface 的面销毁回调摘除（GL 线程与上下文
                // 保持存活是 PreviewSink 系的既有契约）；GL 引擎的释放权上收 CameraController.onCleared。
            } else {
                ctrl.unbind(activeSink)
            }
        }
    }

    // ---- 站位提示的「在页/离页」接线（2026-11-07，必须排在相机 bind 之后：要引擎在）
    // 离页只停听不摘槽（设置页覆盖期间相机可被保活，但站位播报不该在别的页面响）；
    // 回场恢复；引擎重建/离页 unbind 让分析面失效时，回场自动重建 reader 再挂回去。
    DisposableEffect(stance) {
        stance.onPageEnter()
        onDispose { stance.onPageExit() }
    }

    // ---- 上屏面重挂（2026-10-30 黑屏三次取证）
    // 「相机活着、屏幕全黑」这一档的**唯一**出路：承载视图整体重建 ⇒ 新 TextureView ⇒ 新
    // SurfaceTexture ⇒ 引擎重接窗口面。重启预览/重建引擎都动不到这条链（相机本来就在出帧）。
    // 请求来自两处看门狗（页面内 + Activity 级），这里只负责把它落成一次视图重建。
    val reattachEpoch = remember(activeSink) { ReattachEpoch { SystemClock.elapsedRealtime() } }
    // 键必须带 activeSink（Y52）：GPU↔DIRECT 切换后旧收集器若继续存活，重挂请求会把
    // 计数/日志写进**旧持有者**，新建承载视图的纪元不推进（画面仍是黑的）。收集器与
    // 计数持有者同键 ⇒ 换 sink 时旧协程取消、新协程以新持有者起步，600ms 限频窗口也随
    // 持有者重来（换面本身就是一次重建，不该被上一面的限频吞掉）。
    LaunchedEffect(ctrl, activeSink) {
        ctrl.displayReattach.collect {
            if (!reattachEpoch.request()) return@collect
            Log.i(TAG_UI, "上屏面重挂：重建承载视图 epoch=${reattachEpoch.epoch}")
        }
    }

    // ---- Activity 级自愈布防（2026-10-30）：页面在组合里时**直接用这枚 ctrl 布防**。
    // 目的地回调那条路要按路由回查 backStackEntry 取 ctrl，冷启/快速导航竞态下可能拿不到
    // （拿到 null 就整条不布防）——而这一层正是"页面卡死也要能救"的兜底，不许靠运气布防。
    // 离开路由时由目的地回调停火（watchRoute 一变，协程自己 break）。
    DisposableEffect(ctrl) {
        val host = findHostActivity(context)
        host?.onRouteForPreviewWatch(ROUTE_CAMERA, ctrl)
        // 页面在组合里 = 不需要保活（回场完成）：清掉宽限计时，避免 30s 后把正在用的相机关掉
        ctrl.cancelPreviewKeepAlive()
        // 组合在场回报已收口到 NavHost 的 DestinationPresence（2026-10-30 审查 🟡-3：
        // 六个目的地统一回报，不再由本页专用上报）
        onDispose { }
    }

    // ---- 预览自愈 watchdog（2026-10-29 黑屏取证，2026-10-30 三次修订）
    // 一次修订（r30）判的是「状态字段」，重建卡死的中间态下字段仍"看着活着"，看门狗被绕过去。
    // 二次修订（r31）改判「有没有收到相机帧」——但帧心跳只能证明**相机活着**，证明不了
    // **帧有没有上屏**。2026-10-30 真机日志：设置页往返后重建的页面里相机 3A 遥测照常 1Hz，
    // 而 GL 侧一帧都没画（没有 EGL 就绪、没有上屏 swap），整屏黑且看门狗判活、永不介入。
    // 三次修订把"活着"拆成两条**单调**心跳，各自对应一种死法：
    //  · 相机心跳 = result 回调累计（引擎侧，只增不重置）→ 不涨 = 相机会话死
    //    ⇒ 重启预览 → 仍不涨就整条重建引擎；
    //  · 上屏心跳 = 窗口面 swap 成功累计（GL 侧）→ 不涨而相机在涨 = 上屏链死
    //    ⇒ **重挂承载面**（重建承载视图 = 新 SurfaceTexture）。这一档重启相机毫无意义，
    //      相机本来就在跑（r31 的盲区正在这里）。
    // 本节留在组合里、以 ctrl 为键——录制页被弹出栈时组合销毁，页面不可见也不该后台拉相机；
    // 回到页面会重新布防（各计数归零重来）。
    LaunchedEffect(ctrl, activeSink) {
        // Y07：判活基准必须与帧计数**同代**读出。引擎换代（bind/forceRebind 新建引擎）时
        // 计数从 0 起步，只比 `cam != camLast` 会把 0 当成"涨了"：新引擎一帧没出也算活着，
        // 自愈基准被往后推。这里三代一体（代/计数/基准时刻），换代只重建基线不算进展。
        val clock = CameraWatchClock(SystemClock.elapsedRealtime())
        var camMiss = 0
        var dispLast = ctrl.displayFrameCount() ?: -1L
        var dispGrowAtMs = SystemClock.elapsedRealtime()
        var reattachTries = 0
        // 上屏判据要等相机**真的出过帧**才启用（见下方 clock.everSawFrames）：相机还没开起来时
        // "屏上没换帧"是必然的，那时去重挂面只会把首帧推得更晚（慢机型开相机要 1.5s+）
        while (true) {
            delay(1000)
            val nowMs = SystemClock.elapsedRealtime()
            val s = ctrl.state.value
            // 页面在前台才判活：熄屏 / 被别的应用盖住 / 导航离开时相机本来就该停着，
            // 不许把那时的"没帧"当死态去自愈拉起（r31 的看门狗没这道闸，后台会被反复重启相机）
            val pageOkay = !s.needsCameraPermission &&
                runner.status.value == RecordStatus.IDLE &&
                !ctrl.isRecordingActive() &&
                owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

            val health = ctrl.cameraHealth()
            val cam = health?.frameCount
            when (clock.observe(health, nowMs)) {
                // 换代（含首次采样）：新基线，0 帧不算进展，只重开一段自愈宽限。
                CameraPulse.REBASED -> {
                    dispGrowAtMs = nowMs
                    camMiss = 0
                }
                // 本代第一帧：真的出图了，上屏判据从这一刻启用。
                CameraPulse.FIRST_FRAMES -> {
                    dispGrowAtMs = nowMs
                    camMiss = 0
                }
                CameraPulse.ADVANCED -> camMiss = 0
                CameraPulse.STILL -> Unit
            }
            val disp = ctrl.displayFrameCount()
            if (disp != null && disp != dispLast) {
                dispLast = disp
                dispGrowAtMs = nowMs
                reattachTries = 0
                surfaceViewGuard.onDisplayHealthy()
            }
            if (!pageOkay) {
                clock.arm(nowMs)
                dispGrowAtMs = nowMs
                camMiss = 0
                reattachTries = 0
                continue
            }
            // ① 相机侧：连续 2.5s 无新帧才算可疑（相机打开本身约 1s，避免开局误触）
            val camDeadMs = nowMs - clock.grewAtMs
            if (camDeadMs >= 2_500L) {
                camMiss++
                when {
                    cam == null && camMiss >= 2 -> {
                        Log.w(TAG_UI, "预览自愈：引擎不在（device=${s.device}）⇒ 重新绑定引擎")
                        ctrl.bind(activeSink)
                        clock.arm(nowMs)
                        dispGrowAtMs = nowMs
                        camMiss = 0
                    }
                    cam == null -> Unit
                    camMiss == 1 -> {
                        Log.w(
                            TAG_UI,
                            "预览自愈：${camDeadMs}ms 无相机帧 ⇒ 重启预览（device=${s.device} preview=${s.preview}）"
                        )
                        ctrl.restartPreview()
                        // 重启期间本来就没帧可画：给上屏判据重开一段宽限，别紧接着把面也重挂了
                        dispGrowAtMs = nowMs
                    }
                    camMiss >= 4 -> {
                        Log.w(
                            TAG_UI,
                            "预览自愈：重启预览后仍无帧 ⇒ 整条重建引擎（device=${s.device} preview=${s.preview}）"
                        )
                        ctrl.forceRebind(activeSink)
                        clock.arm(nowMs)
                        dispGrowAtMs = nowMs
                        camMiss = 0
                    }
                }
                continue
            }
            // ② 上屏侧：相机在出帧而屏上不换帧——只有重挂承载面能救（重启相机做不到）
            if (disp != null && clock.everSawFrames && nowMs - dispGrowAtMs >= 1_500L) {
                if (useSurfaceViewDirectNow && surfaceViewGuard.onDisplayStall(ctrl.hasDisplaySurface() == true)) {
                    Log.w(TAG_UI, "SurfaceView 上屏停滞 ⇒ 自动回退 TextureView")
                    surfaceViewDegraded = true
                }
                reattachTries++
                Log.w(
                    TAG_UI,
                    "预览自愈：相机在出帧但上屏无帧 ${nowMs - dispGrowAtMs}ms" +
                        "（hasSurface=${ctrl.hasDisplaySurface()} 第${reattachTries}次）⇒ 重挂显示面"
                )
                dispGrowAtMs = nowMs
                if (reattachTries >= 3) {
                    Log.w(TAG_UI, "预览自愈：重挂显示面无效 ⇒ 整条重建引擎 + 再重挂")
                    ctrl.forceRebind(activeSink)
                    clock.arm(nowMs)
                    dispGrowAtMs = nowMs
                    reattachTries = 0
                } else {
                    ctrl.requestDisplayReattach()
                }
            }
        }
    }

    // 预览流尺寸换了档 = 会话结构签名变了，催一次重建，别让会话继续吃旧尺寸的流
    DisposableEffect(directSink, ctrl) {
        directSink.onStreamSizeChanged = { ctrl.onPreviewSurfaceReady() }
        onDispose { directSink.onStreamSizeChanged = null }
    }

    // ---- Glow 参数下发（2026-10-27）：**独立 effect**，键 = (activeSink, glowParams)。
    // 为什么不能并进下面那条长键：那条的键一变就跑**整条 effect**（重发 effect/zebra/peaking/curve/
    // 降噪…），而 Glow 形状参数是拖滑杆时每 tick 都变的 —— 并进去等于每 tick 把整条 effect 链重跑
    // 一遍（真机上是白掉帧 + 无谓的 uniform 重传）。独立之后一次改动只做一次 setGlowParams。
    // 键含 activeSink：换引擎（GPU↔DIRECT、换会话）时照样补发；DIRECT 也走这条（DirectSink 只存值）。
    // 位置在长键 **之前**、且不经 `glEngine ?: return`：DIRECT 下 glEngine 恒 null，走那里就到不了 DirectSink。
    LaunchedEffect(activeSink, effectiveGlow) {
        (activeSink as? com.wotagei.cam.camera.GlowProvider)?.setGlowParams(effectiveGlow)
    }

    // ---- 残影参数下发（R2，2026-11-05）：与 Glow 同一条纪律的姊妹 effect（键/位置/理由逐字同上）
    LaunchedEffect(activeSink, effectiveEcho) {
        (activeSink as? com.wotagei.cam.camera.EchoProvider)?.setEchoParams(effectiveEcho)
    }


    // ---- GPU 特效档位实时下发；DIRECT 强制无特效（03 文档 §1）
    LaunchedEffect(
        glEngine, renderMode, effectiveFrameEffect, zebraThreshold, zebraDensity, peakingStrength,
        peakingColor, effectiveCurve, arcMergeDeadband, effectiveVideoDenoise, displayScale, effectiveTone
    ) {
        val gl = glEngine ?: return@LaunchedEffect
        gl.setEffect(if (renderMode == RenderMode.DIRECT) FrameEffect.NONE else effectiveFrameEffect)
        gl.setZebraParameters(zebraThreshold, zebraDensity)
        gl.setPeakingParameters(peakingStrength, peakingColor)
        // 换渲染模式会 new 一个新引擎：曲线要在同一处补发，否则切回 GPU 就丢调色。
        // 色调（29 §4.3）与曲线共走 setCurve：同一张 LUT 的两个输入；高级功能关时两者都发恒等
        gl.setCurve(effectiveCurve, effectiveTone)
        // 补弧「并入门槛」同理：只下发给当前引擎的本段 uniform，下一段 setArcConvert 仍回落到
        // 参数总线发布的快照（真源在 WotaParams.setArcMergeDeadband）——这里不改打戳/抽帧节奏
        gl.setArcMergeDeadband(arcMergeDeadband)
        // 画面降噪（2026-10-26）：GPU 双边档只在 GPU 渲染下成立，实际档由 core.effectiveVideoDenoise
        // 统一裁决（DIRECT 退回 HAL，HAL 由相机请求下发、不走 GL）；换引擎时同曲线一样补发
        gl.setVideoDenoise(
            com.wotagei.cam.core.effectiveVideoDenoise(
                effectiveVideoDenoise, renderMode == RenderMode.GPU
            ) == com.wotagei.cam.core.VideoDenoise.GPU_BILATERAL
        )
        // 上屏档（24 §2.3）：不重建相机会话，只在 GL 线程换窗口 pass 的 RT 尺寸；换引擎必须补发
        // （否则切一次渲染模式再回来，上屏档静默回落到原片）
        gl.setDisplayScale(displayScale)
    }

    // 直方图采样开关（2026-10-27）：仅曲线弹窗可见 + GPU 档才采。独立 effect——键表必须含
    // sheet（弹窗开关本身就要触发），不能蹭上面那条长键表（它的键全是"值变化才重发"的参数）
    LaunchedEffect(glEngine, sheet, renderMode, advancedOn) {
        glEngine?.setHistogramEnabled(sheet == Sheet.CURVE && advancedOn && renderMode == RenderMode.GPU)
    }

    // 录制 HUD 逐控件局部明暗自适应（2026-12-28）：
    // 复用 GL 64×64 采样生成 16×16 局部亮度网格，经稳定 HudLumaSource + staticCompositionLocalOf
    // 下发；各控件按自身窗口矩形与 previewContentRect 独立加权采样并独立滞回，避免全屏大面积重组。
    // DIRECT 无 GL 采样时自动置 null，所有控件安全回退默认暗背景（浅色模式）。
    LaunchedEffect(glEngine, renderMode, uiIdleLowRate) {
        val on = renderMode == RenderMode.GPU
        glEngine?.setSceneLumaEnabled(on)
        glEngine?.setSceneLumaPeriodMs(
            if (uiIdleLowRate) LUMA_IDLE_PERIOD_MS else LUMA_ACTIVE_PERIOD_MS
        )
    }
    val hudLumaSource = remember { HudLumaSource() }
    val hudLumaIdleNow by rememberUpdatedState(uiIdleLowRate)
    LaunchedEffect(glEngine, renderMode) {
        if (renderMode != RenderMode.GPU || glEngine == null) {
            hudLumaSource.grid = null
            return@LaunchedEffect
        }
        while (true) {
            val next = glEngine.sceneLumaGrid
            if (hudLumaSource.grid !== next) hudLumaSource.grid = next
            delay(if (hudLumaIdleNow) LUMA_IDLE_PERIOD_MS else LUMA_ACTIVE_PERIOD_MS)
        }
    }

    // 上屏降档回落（24 §〇.1-4「自动变化必须可见」）：引擎说这一档不可用 ⇒ 档位改回原片 + 提示一次。
    // 键含 glEngine：换引擎后旧实例的 flow 不再收，新实例的照收。
    LaunchedEffect(glEngine) {
        val engine = glEngine ?: return@LaunchedEffect
        engine.displayScaleFallback.collect { fellBack ->
            if (!fellBack) return@collect
            // 按 24 §2.3 落到**最近可用档**（16 不可用 → 8/4/2，兜底原片），再把档位写回总线
            // （读数与实际一致；禁止"显示 4、实际按原片跑"）。等比区此刻量不到 ⇒ 直接原片。
            val content = engine.contentRect()
            params.displayScale.value = com.wotagei.cam.core.nearestDisplayScale(
                content.width(), content.height(), params.displayScale.value
            )
            showTip(app.getString(R.string.cam_display_scale_fallback))
            engine.displayScaleFallback.value = false
        }
    }

    // ---- 方向：显示角喂给两条 sink，sink 内部再叠自己读到的缓冲矩阵旋转分量（见 camera/PreviewOrientation）
    // 槽位按 key 认（同档位可能有多颗镜头），认不到再退档位名
    val slot = remember(ui.lenses, ui.currentSlot, ui.currentLens, lens) {
        ui.currentSlot ?: ui.lenses.firstOrNull { it.type == ui.currentLens }
            ?: ui.lenses.firstOrNull { it.type == lens }
    }
    val ability = slot?.ability

    // ---- 画面算法白平衡（2026-10-28）：HAL 不采纳 COLOR_CORRECTION_GAINS 的机型上，手动色温/色调
    // 改由场景层 LUT 乘相对增益落地。**独立 effect**：拖色温滑杆时每 tick 都在变，并进下面那条长键
    // 会把 effect/zebra/peaking/curve/降噪 整条链重跑一遍（同 Glow 的分键理由）。
    // 增益 null = 不参与（自动/预设档，以及能走 HAL 的机型）。
    val wbApply = remember(wbMode, kelvin.value, tint.value, ability?.manualWhiteBalancePossible(), renderMode) {
        params.wbApply()
    }
    LaunchedEffect(glEngine, wbApply.gains?.contentHashCode()) {
        glEngine?.setWbGains(wbApply.gains)
    }
    // 手动白平衡转画面算法（2026-10-28 用户需求）：本机没声明手动白平衡增益支持时，色温/色调
    // 改由场景层乘相对增益落地——这是一次**自动变更**，必须看得见（同帧率/降噪降档的规矩）。
    // 每次进页最多一条：用户切来切去不刷屏，弹层里还有常驻说明。
    var wbFallbackTipShown by remember { mutableStateOf(false) }
    LaunchedEffect(wbApply.byGl) {
        if (wbApply.byGl && !wbFallbackTipShown) {
            wbFallbackTipShown = true
            showTip(app.getString(R.string.cam_wb_gl_fallback_toast))
        }
    }

    // #44：定焦镜头上「对焦」这件事整体没有意义 —— 胶囊入口与点按对焦一起收掉
    val focusUsable = ability?.hasAdjustableFocus() ?: true
    // ---- 对焦锁定（用户反馈第 2 条）：锁定锚点取最近一次点按处（无则画面中心，供胶囊「锁定对焦」
    // 入口复用）；换镜头（槽位变化）清空——activeArray 换了，旧坐标语义失效
    var lastFocusTap by remember { mutableStateOf<TapPoint?>(null) }
    LaunchedEffect(slot?.key) { lastFocusTap = null }
    // 手势层只捕获首帧一次（pointerInput(Unit)），所以可用性判据不能吃组合期快照：
    // 把「当前镜头槽位」装进稳定持有者，锁定时现读（槽位/能力会随换镜头与枚举完成变化）
    val slotNow by rememberUpdatedState(slot)
    // 同一条纪律：录制态也是组合期 Boolean，而双击入口由 pointerInput(Unit) 首帧闭包捕获——
    // 直接读 `recording` 会把首帧值固化，录制中双击仍能上锁（审查 P1）。装进稳定持有者现读。
    val recordingNow by rememberUpdatedState(recording)
    // Y56 同款：能力枚举完成/换镜头会改 focusUsable，而点按手势层同样只捕获首帧闭包——
    // 直接读 `focusUsable` 会让"首帧能力未知（默认可用）"固化，定焦镜头上点焦照发。
    // 装进稳定持有者后闭包现读，切镜头/枚举完成即生效。
    val focusUsableLatest = remember { LatestBoolean(focusUsable) }
    focusUsableLatest.update(focusUsable)
    /** 普通点焦三处写点共用：记最近点按处 + 先置 null 再写（StateFlow 去重会吞同一点重触） */
    val focusTapAt: (TapPoint) -> Unit = { point ->
        lastFocusTap = point
        writeFocusPoint(params, point)
    }
    /**
     * 锁定入口（双击取景与胶囊条目共用）：**先写锚点再置锁定态**——引擎按总线事件回执时
     * 读到的是新锚点；锁定成功给一句提示。
     *
     * 可用性闸（R3a + 手动档语义，两处入口共用、**进闸时现读**）：① 手动对焦档本身即锁定、
     * 无需再锁；② 镜头能力不含单次自动对焦（AF_MODE_AUTO）就锁不了。命中时只给说明、
     * 不置锁定态——拒绝假开关（与胶囊条目灰显同一条判据；引擎 engageFocusLock 侧还有第二道）。
     *
     * 录制门（A4，2026-10-17）：录制中一律不置锁、只提示——双击与胶囊共用；已锁时解锁不经过这里
     * （`toggleFocusLock` 直接清态），所以"已锁可解锁"不受影响。排在能力闸**之后**：手动档/不支持
     * 自动对焦时给的是更准确的那一条说明（审查 P3）。`recordingNow` 现读，不吃首帧闭包快照（P1）。
     */
    val lockFocusAt: (TapPoint) -> Unit = { point ->
        val blockedTip = when {
            params.afMode.value == AfMode.MANUAL -> focusManualLockedText
            slotNow?.ability?.afModes?.contains(CaptureRequest.CONTROL_AF_MODE_AUTO) == false ->
                focusLockUnsupportedText
            recordingNow -> focusLockRecordingText
            else -> null
        }
        if (blockedTip != null) {
            showTip(blockedTip)
        } else {
            lastFocusTap = point
            params.focusLockPoint.value = point
            params.focusLocked.value = true
            showTip(focusLockedTipText)
        }
    }
    /** 胶囊「锁定对焦/解除锁定」：继续从最近点按处/中心锁定；已锁则解除 */
    val toggleFocusLock: () -> Unit = {
        if (params.focusLocked.value) {
            params.focusLocked.value = false
        } else {
            lockFocusAt(lastFocusTap ?: TapPoint(0.5f, 0.5f))
        }
    }
    val isFront = (slot?.type ?: lens) == LensType.FRONT
    val sensorOrientation = ability?.sensorOrientation ?: 0
    // ---- 双摄并发探测（用户第 3 项后半）：决定「另镜头录制」的可用态。
    // 现开镜头 id 取现场 [slot].logicId（**不写死任何 id**，nil 就等下一帧）；API 分级与异常吞掉
    // 都在 DualCameraProbe 内。进入分屏时探一次（分屏中换镜头会因 key 变化重探），结果只进状态与
    // 一行日志，供真机 logcat 核对。
    val camMgr = remember(app) { app.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }
    val buddies = remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(splitOn, slot?.logicId, camMgr) {
        if (!splitOn) return@LaunchedEffect
        val mgr = camMgr ?: return@LaunchedEffect
        val id = slot?.logicId ?: return@LaunchedEffect
        val found = concurrentCameraIdsWith(mgr, id)
        buddies.value = found
        Log.i("WotaSplit", "concurrent buddies=${found.joinToString(",")} camera=$id")
    }
    var deviceDegrees by remember { mutableIntStateOf(0) }
    LaunchedEffect(owner, ui.device) { deviceDegrees = readDeviceDegrees(context) }
    // 正反向横屏（90↔270）窗口尺寸不变，onSizeChanged 不会触发，必须另挂显示监听才能跟着转
    DisposableEffect(app) {
        val manager = app.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                deviceDegrees = readDeviceDegrees(context)
            }
        }
        manager?.registerDisplayListener(listener, null)
        onDispose { manager?.unregisterDisplayListener(listener) }
    }
    // 残余角 = 传感器方向 − 显示旋转，由两个 sink 各自现算，UI 只喂显示角。
    // 引擎每次重开会话都会重写裸 sensorOrientation，所以 UI 侧不能再"一次性覆盖"残余角——
    // 覆盖值会在停止录制 / 错误恢复 / 换镜头后被冲掉，真机 GPU 预览顺时针 90° 就是这么来的。
    val glOrientation = PreviewOrientation.normalize(sensorOrientation - deviceDegrees)
    // 站位分析流的 YUV 缓冲在传感器坐标系：按同一"转正"角旋转后再推理，
    // 否则竖持时把画面上/下当左/右判（叠加框也会躺倒）。
    LaunchedEffect(glOrientation) { stance.setRotation(glOrientation) }
    LaunchedEffect(glEngine, directSink, deviceDegrees) {
        glEngine?.setDisplayDegrees(deviceDegrees)
        directSink.setDisplayDegrees(deviceDegrees)
    }
    // 预览流候选尺寸必须跟着镜头换挡（PRIVATE 表），否则换镜头后仍拿旧镜头的尺寸表去选
    LaunchedEffect(directSink, slot) {
        directSink.setStreamCandidates(slot?.ability?.previewSizes ?: emptyList())
    }
    // 预览区宽高比按「画面转正后」的包围盒算，与 sink 的 contentRect 同一套语义
    val previewAspect = remember(size, glOrientation) {
        val swapped = glOrientation % 180 != 0
        val w = if (swapped) size.height else size.width
        val h = if (swapped) size.width else size.height
        if (h <= 0) 16f / 9f else w.toFloat() / h.toFloat()
    }
    // B14：站位叠加的几何证据。来源全部是可测/枚举量——
    //   DIRECT = `DirectSink.streamSize()`（实际写进 ST 的缓冲尺寸，可能按能力表换挡）；
    //   GPU    = `GlRenderEngine.streamSize()`（`onSizeChanged` 写进 GL 纹理的相机帧尺寸）；
    //   转正角 = 与画幅布局同一个 `glOrientation`；镜像 = 前置镜头的屏幕空间镜像；
    //   裁剪比 = 先取本会话帧回执的 `SCALER_CROP_REGION`，未到时才回退枚举 active-array，
    //   证据等级随几何一起下传（[StanceOverlayGeometry.evidence]），不把回退值当实测。
    // 提供器只读快照、不做查询与分配；Controller 在判定输出到达/转正角变化时各取一次。
    remember(stance, renderMode, directSink, glOrientation, isFront, slot) {
        stance.previewGeometryProvider = {
            val (streamW, streamH) = if (renderMode == RenderMode.GPU) {
                ctrl.glSink().streamSize()
            } else {
                directSink.streamSize()
            }
            if (streamW <= 0 || streamH <= 0) {
                null
            } else {
                PreviewStreamGeometry(
                    width = streamW,
                    height = streamH,
                    rotationDegrees = glOrientation,
                    mirrored = isFront,
                    measuredCropAspect = ctrl.sensorCropAspect(),
                    activeArrayAspect = slot?.characteristics?.let { c ->
                        runCatching {
                            val r = c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
                                ?: return@runCatching null
                            if (r.width() > 0 && r.height() > 0) {
                                r.width().toFloat() / r.height()
                            } else {
                                null
                            }
                        }.getOrNull()
                    },
                )
            }
        }
        true
    }
    DisposableEffect(stance) {
        onDispose { stance.previewGeometryProvider = null }
    }

    // ---- 生命周期：ON_PAUSE 停录 + 停预览（02 文档 §7）
    DisposableEffect(ctrl, owner) {
        val stopOnPause = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) runner.stopAsync()
        }
        ctrl.attachLifecycle(owner.lifecycle)
        owner.lifecycle.addObserver(stopOnPause)
        onDispose {
            runner.shutdown()
            owner.lifecycle.removeObserver(stopOnPause)
            ctrl.detachLifecycle(owner.lifecycle)
            // 设置页覆盖保活（2026-10-29 手动白平衡绿帧）：覆盖期相机与预览原样留着，
            // 回场零重建；真正离开（媒体库/播放页等）才停预览关设备
            if (!ctrl.previewKeptBehind) ctrl.stop()
        }
    }

    // ---- 并行模块：水平仪/俯仰仪与蓝牙音箱（实现已落盘，按其真实签名接线）
    val level = remember(app) { LevelSensor(app) }
    LaunchedEffect(levelBuzz) { level.buzzEnabled = levelBuzz }
    LaunchedEffect(deviceDegrees) {
        // 横屏页必须把显示方向喂给传感器换算，否则平举也会读出 ±90° 的横滚角
        level.setDisplayDegrees(deviceDegrees)
    }
    val bt = remember(app) { BtSpeakerController(app) }
    val btActive by bt.active.observed()
    val btVolumePct by bt.volumePercent.observed()
    val levelEnabledNow by rememberUpdatedState(levelEnabled)
    DisposableEffect(level, owner) {
        // 加速度计只在录制页可见且开关开启时采样（06 文档 §6 发热约束）
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (levelEnabledNow) level.start()
                Lifecycle.Event.ON_PAUSE -> level.stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (levelEnabledNow && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            level.start()
        }
        onDispose {
            owner.lifecycle.removeObserver(observer)
            level.stop()
        }
    }
    // 开关变化或会话重建（权限授予后 restartPreview / 换镜头 / 切渲染模式）时同步启停：
    // 关闭开关立即停传感器，打开且页面可见时补一脚 start（start 幂等，代价为零）
    LaunchedEffect(level, levelEnabled, ui.preview, owner) {
        if (!levelEnabled) {
            level.stop()
        } else if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            level.start()
        }
    }
    DisposableEffect(bt) { onDispose { bt.close() } }

    // ---- 内录（内录体系批 2）：授权时序接线 开关→授权→FGS→Active
    // controller 宿主是单例（PlaybackCaptureController.get，P3-2）：投影会话由前台服务持有、
    // 独立于 Activity 存活，页面重建后状态必须还在，开关才不会"会话在、灯灭了"。
    val capture = remember(app) { PlaybackCaptureController.get(app) }
    val captureState by capture.state.observed()
    // consent launcher（同 CompareScreen.pickRight 的 StartActivityForResult 先例）：
    // 发射 createConsentIntent() 的回执原样交 controller.onConsentResult
    val captureConsent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        capture.onConsentResult(result.resultCode, result.data)
        // RESULT_OK 之外（用户取消/返回）一律已回滚 Idle，这里补一句提示；建链失败是异步回执
        // （startForegroundService 之后才发生），走下面 LaunchedEffect 的 Failed 分支提示
        if (capture.state.value is CaptureState.Idle) {
            showTip(app.getString(R.string.audio_capture_cancelled))
        }
    }
    /**
     * 内录前置（2026-10-18）：Android 13+ 先要通知权限，再发投影授权框。
     *
     * 前台服务通知是内录会话唯一的常驻可见入口（含「停止内录」钮）；没有通知权限时服务照常
     * 运行，但通知在抽屉里不可见，用户只能靠系统投影状态条停止。权限**只在这里**问一次，
     * 不扩首启权限面；拒绝也继续走授权链（功能不因通知不可见而被阻断）。
     */
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> launchCaptureConsent(capture, captureConsent, showTip, app) }
    /** 切内录的入口（弹窗开关用）：走 [launchCaptureConsent]，置态与发射原子 + 拉框异常回滚（P3-1） */
    val enableCapture: () -> Unit = {
        val needsNotifPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                app, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (needsNotifPermission) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchCaptureConsent(capture, captureConsent, showTip, app)
        }
    }
    // 撤销链与建链失败链：用户状态栏停止投屏 / 通知停止钮 → ProjectionStopped → Revoked，
    // FGS 建链任一步失败 → Failed(原因)。开关态派生自 captureState，弹回环境音是自动的，
    // 这里只补提示小字（失败原因同时留在弹窗状态小字里，P3-3：撤销态给重新授权入口）
    LaunchedEffect(captureState) {
        when (val s = captureState) {
            is CaptureState.Revoked -> showTip(app.getString(R.string.audio_state_revoked))
            is CaptureState.Failed -> showTip(app.getString(R.string.audio_state_failed, s.reason))
            else -> Unit
        }
    }
    // 引擎层内录轨丢失的可见化（采集器建不起来/录制中失效/整段无样本/轨建立失败）：
    // 这些场景此前只留日志静默降级——"开了内录却没内录轨"用户毫无感知，是缺轨报告的核心痛点。
    // 读走即清：提示后 clearTrackLost 置回 null，同因再次发生仍能提示；会话已不 Active 时
    // 不提示（撤销/建链失败各有独立提示，见 [captureTrackLostTipRes] 的过滤理由）
    val trackLost by capture.trackLost.observed()
    LaunchedEffect(trackLost) {
        val evt = trackLost ?: return@LaunchedEffect
        val res = captureTrackLostTipRes(evt.reason, capture.state.value is CaptureState.Active)
        if (res != null) {
            // detail 可为 null（AudioRecord 建立成功但 startRecording 抛 ISE → INIT_FAILED + null）：
            // 必须兜底，否则带占位的 audio_track_lost_init 会原样渲染出字面量 "%1$s"。
            // 无占位的其余三条文案多传一个 formatArgs 无副作用（String.format 忽略多余参数）
            val detail = evt.detail ?: app.getString(R.string.audio_track_lost_reason_unknown)
            showTip(app.getString(res, detail))
        }
        capture.clearTrackLost()
    }
    // 内录纯静音告警（2026-10-14 数字静音流，2026-10-16 灵敏化）：部分固件的投影捕获整段给全零 PCM——
    // 内录轨在、样本在，播放却没声。独立于 trackLost 通道（那是"轨丢失"语义、会触发降级收尾）：
    // 引擎录制中巡检 / 段收尾兜底判据命中后置位，这里走既有 hint 通道提示；读走即清，
    // 同场重弹由控制器按场节流（≥60s）、每场录制开始复位。
    // 段收尾（尤其单段录制的停止）常与「已保存」提示同拍：让 saved 提示先占满 hint 窗，
    // 静音告警延后一拍补播——同一条槽只能先后，不能互相覆盖
    val captureSilent by capture.captureSilent.observed()
    LaunchedEffect(captureSilent) {
        if (!captureSilent) return@LaunchedEffect
        delay(HINT_MS + 400)
        showTip(app.getString(R.string.capture_silent_hint))
        capture.clearCaptureSilence()
    }

    val canFlash = ability?.flashAvailable == true
    // 控件条一律浮在预览之上（不再各占一条黑带）：画面吃满整屏，25% 透明的材质才透得出内容
    val hudItems = HudItem.typesOf(hudMask)

    // ---- 位置表（hud_layout）与避让量：能实测的一律由控件自己在布局期回报，**贴边避让本身交给系统**
    // （下面那层套了 safeDrawingPadding() 的盒子），这一层不留任何按方向写死的避让常量。
    // 顶栏第二行是告警条（DIRECT + 斑马纹这类常见组合会出现），竖 Dock 只让第一行的 44dp 必然叠上去；
    // 竖 Dock 的宽度跟着标签与字体缩放变（字体 120% 时比 100% 宽约两成），写死的宽度账两次都没算对。
    // 初值一律给兜底常量或预测值：首帧量不到时按兜底避让，量到之后由实测值接管。
    val hudDensity = LocalDensity.current
    // 编辑页「保存」走 commit()（同步落盘，理由见 WotaSettings.setHudLayout），这条监听在写入返回后立刻
    // 打到 → 录制页实时生效，杀进程重进读的是同一份 prefs
    val hudLayout = rememberHudLayout(settingsPrefs)
    var topBarH by remember { mutableIntStateOf(TopBarSpace.value.roundToInt()) }
    // 安全区实测尺寸就是位置表 (x, y) 的坐标参考（"root 的安全区"）：挖孔与系统栏让掉的那条边**已经包含**
    // 在这份尺寸里，所以它同时是钳制上限、顶栏容量段取档、读数块取档的同一个可用宽来源（旧写法在这里
    // 另扣一笔写死的 34dp 右缘让位，而那条带会随横屏 90/270 换边 ⇒ 两个姿态必错一次，已删，见 §九·补）。
    // 初值取 configuration 的运行时估算（不是新写的机型魔法数），量到之后由 onSizeChanged 接管；
    // 旋转换档先按新方向估算，下一帧实测校正
    var safeW by remember(configuration.orientation) { mutableIntStateOf(configuration.screenWidthDp) }
    var safeH by remember(configuration.orientation) { mutableIntStateOf(configuration.screenHeightDp) }
    var safeWPx by remember(configuration.orientation) { mutableIntStateOf(0) }
    var safeHPx by remember(configuration.orientation) { mutableIntStateOf(0) }
    // #70 A 定版「横屏永远同行」的判据：就用这两行已经在用的那个 orientation（同一个真源，不另造第二套
    // "横屏"定义，比如按窗口宽高比现推——那会和这里复位 safeW/safeH 的条件分叉）
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // §59/§74：容量段取档的可用宽 = 安全区实测宽 − 顶栏右端固定件预留。它必须与胶囊组自己的布局上限
    // topBarMaxWidthDp 同一条账、同一个来源（都吃下面这枚**实际预留**），否则判据比实际盒子宽。
    // 10-01 文本实测化：删掉了"再按录制页文本高度折算回 100% 基准"那一步除法 —— 判据另一侧的两段文案宽
    // 是 TextMeasurer 按**实际** style 量的（TextScaleLayer 的文本高度缩放与系统 fontScale 都已含在
    // 量出来的 px 里），两边必须同为"真机上真实的 dp"，再除一次缩放就是双重折算。
    // 分屏入口与设置齿轮**同排**（都在顶栏右端）⇒ 录制页的右端固定件比 core 里那枚 66f 多一枚图标钮
    // 加一枚同排间距。增量只加在录制页这一侧：编辑页没有分屏入口，它继续用 core 的 66f（两页固定件不同）。
    val splitChromeReserveDp = if (experimentalOn) WotaHit.iconButton.value + TopRowGap.value else 0f
    // P1-B：顶栏 4 钮改 32×32 方钮（间距 16；实验关时 3 钮），新增「选择技」钮计入右端固定件释放预留；
    // 不修改 HudTopBar.buttonCount 既有令牌测试口径，仅在录制页实际预留数加 1（实验开 5 / 关 4）。
    val p1TopButtonCount = (if (experimentalOn) HudTopBar.buttonCount else HudTopBar.buttonCount - 1) + 1
    val p1TopButtonsReserveDp = HudTopBar.button.size.value * p1TopButtonCount +
        HudTopBar.button.gap.value * (p1TopButtonCount - 1).coerceAtLeast(0) +
        HudEdgePad.value * 2
    val topBarChromeReserveDp = maxOf(
        TOP_BAR_CHROME_RESERVE_DP + splitChromeReserveDp,
        p1TopButtonsReserveDp
    )
    val topBarRoomDp = (safeW - topBarChromeReserveDp).coerceAtLeast(0f)
    // 五枚卡片本体在窗口里的实测矩形：钳制要的容器尺寸与第 8 条要的"底栏现在在哪"都只读这一份。
    // ⚠ 必须**随方向复位**（与上面 safeW/safeH 同一个 key）：旋转那一刻这批矩形还是上一副姿态的尺寸，
    // 而 #70 A 的读数块决策吃的正是里面的宽度（底板宽、块宽）。不复位的话，竖屏按整幅排出来的
    // 294dp 块宽会在新姿态的首帧被当成"实测越线"，配合退化档的自反馈就把读数永久闩在错误那一档
    // （#70 修复批次第 1 条点名的帮凶）。复位后首帧退回 [BottomDockWidthFallback] 等兜底值，
    // 下一帧实测接管，与 topBarH / dockStripH 那套"两轮收敛"手法同一条。
    val zoneRects = remember(configuration.orientation) { mutableStateMapOf<HudZone, IntRect>() }
    val bottomOuterPadDp = BottomBarOuterPadV.value.roundToInt()
    // P1-C：画布 05 底栏底边距 24（= 既有 BottomBarOuterPadV 6 + Dock 额外留白 18）；常量本身不改
    // （HudReadoutRowPlanTest/DockBandAvoidTest 等几何测试仍按 6/72/216 钉死），只在本页底部带账里叠加。
    val dockBottomPadDp = bottomOuterPadDp + DockP1BottomExtraPad.value.roundToInt()
    val dockCardH = zoneRects[HudZone.BOTTOM].dpHeightToDp(hudDensity)
    // S2-2 C：底栏那一排占的带高 = 卡片实测高 + 底部留白；首帧兜底仍用旧 BottomBarSpaceFallback。
    val dockStripH = if (dockCardH > 0) dockCardH + dockBottomPadDp
    else BottomBarSpaceFallback.value.roundToInt()
    // ---- 可见条目集 = 设置里开着显示的那些。关掉的整颗不出现，但**仍留在位置表里**（见
    // [HudLayoutTable.visibleOrderOf]：过滤只读表、不改表），所以"隐藏再打开显示"回到的是用户放好的位置。
    // #54 的开关位 + 运行时「本机有无闪光灯/这颗镜头能不能对焦」+ 音量表只在录制中出现。
    // 2026-10-26 口径反转：闪光/对焦这两颗**能力给不了时不再整颗摘除**——摘除会在它们的钉格上
    // 留一格空洞（marble 反馈：点亮「对焦」后录制页那格空着），且用户对着洞无从知道为什么；
    // 改为留在 visibleEntries 里，由 HudEntryItem 按 ctx 两枚布尔画半透明禁用态、点击给解释。
    // 少认一条仍是假开关：四条判据的现居处 = HudEntryItem 的 alpha + hudCtx 的 onClick 分流。
    // P1 画布 05（1600×900dp 参考板）：默认布局/默认显隐 profile 下，轨与读数按 05 呈现；
    // 用户自定义过布局/显隐位时回到原表语义（不篡改 hud_layout 持久化数据）。
    val p1LegacyPillProfile = hiddenPills == CamPill.hiddenOf(CamPill.DEFAULT_MASK)
    val p1DefaultLayout = isP1DefaultRailsAndReadout(hudLayout)
    val p1TallScreen = safeH >= 800
    val visibleEntries: Set<HudEntry> = buildSet {
        CamPill.ALL.filter { it !in hiddenPills }.filter { p ->
            when (p) {
                CamPill.LEVEL -> levelEnabled
                CamPill.VOLUME -> recording && audioEnabled
                else -> advancedOn || p !in advancedPills
            }
        }.forEach { add(HudEntry.of(it)) }
        // 旧默认掩码把 TONE/ECHO 默认关（历史决定）；画布 05 左轨 6 项含色调/残影。
        // 仅在「布局仍是默认 + 显隐仍是旧默认」的 profile 把这两颗纳入录制页呈现，
        // 不改 CamPill.DEFAULT_MASK/存储掩码；用户自定义过显隐后按原掩码执行。
        if (p1DefaultLayout && p1LegacyPillProfile) {
            add(HudEntry.of(CamPill.TONE))
            add(HudEntry.of(CamPill.ECHO))
        }
        // P1-B（画布 05 §1.4）：读数 6 项含码率 —— 码率回到 READOUT 网格（与其它读数一样走裸文字 +
        // 就近面板锚点），不再由底栏伴生 chip 独占。
        hudItems.forEach { add(HudEntry.of(it)) }
    }
    // S3-5：读数块的取档判据必须是"调用点同一个表达式"算出的可用宽（旧写法直接传 screenWidthDp 会把
    // "贴边"当"装得下"，传旧的 34dp 避让量则会在挖孔换边的那个姿态里双重让位）。
    // #70 A 之后那条表达式收进了 planReadoutRow（HudLayout.kt，纯函数 + JVM 用例）：它一次算清
    // 「底边停哪一档 + 一行几颗 + 可用内宽」，本文件与编辑页都只调它，不再各摆一份 hudRoomDp/hudPerRowFor。
    val readoutCount = hudLayout.visibleOrderOf(HudZone.READOUT, visibleEntries).size
    val baseArea = HudAreaDp(
        width = safeW,
        height = safeH,
        topAvoidDp = topBarH,
        bottomAvoidDp = dockStripH
    )
    // ---- #70 A：读数块与底栏**共用底部那一条横带**，不再被"底栏带高"抬到 Dock 上方。
    // 一次决策同时给出三件事，谁都不许另写一份：① 底边停在哪一档、② 一行几颗、③ 可用内宽。
    // 定版口径（用户 2026-09-29 12:20）：横屏**永远同行**、列数上限两颗；只有竖屏保留"退回整排之上"。
    // 底边那一档不是直接把 BottomBarOuterPadV 交给容器：读数块自己还吃一枚 HudBlockPadDp 内边距，
    // 计划里减掉它，对齐的才是**胶囊可见底边**与**底板可见底边**（第 6 条那笔 6dp 账）。
    // 输入是实测底栏宽（首帧量不到按 BottomDockWidthFallback 兜底，与 dockStripH 同一套两轮收敛手法）、
    // 安全区实测宽，以及读数块自己的实测宽（竖屏那道"估宽说谎时别压上底板"的安全网；横屏不读它，
    // 否则列数↔块宽会形成每帧振荡的环，理由见 planReadoutRow）。
    val dockCardW = zoneRects[HudZone.BOTTOM].dpWidthToDp(hudDensity)
    val readoutCardRect = zoneRects[HudZone.READOUT]
    val readoutCardW = readoutCardRect.dpWidthToDp(hudDensity)
    val readoutPlan = remember(
        readoutCount, hudDensity.fontScale, safeW, dockCardW, dockStripH, readoutCardW, isLandscape
    ) {
        planReadoutRow(
            readoutCount = readoutCount,
            fontScale = hudDensity.fontScale,
            safeWidthDp = safeW,
            dockWidthDp = if (dockCardW > 0) dockCardW else BottomDockWidthFallback.value.roundToInt(),
            dockStripDp = dockStripH,
            dockRowBaselineDp = dockBottomPadDp,
            endPadDp = HudEdgePad.value,
            dockGapDp = WotaSpace.s.value,
            landscape = isLandscape,
            // 实测块宽做竖屏安全网：`hudPerRowFor` 的字宽是算术估计，副标签「感光度 / 曝光补偿」比它假设的
            // 两汉字宽，估宽偏小时真值会压上底板。量不到那一帧传 0 = 先按估宽走，下一帧实测接管
            readoutWidthDp = readoutCardW
        )
    }
    // 读数块那枚容器的 area：底边由上面那次决策说了算（横屏恒与底栏同一行，那一档的让位已经在计划里
    // 减掉块自己的内边距 ⇒ 对齐的是可见底边），带高与钳制都只读这一份
    val readoutArea = baseArea.copy(bottomAvoidDp = readoutPlan.bottomAvoidDp)
    // S3-6：读数块高度首帧按行数预测而不是 0——0 会让进页首帧的右 Dock 下界按未扣值算，最低那颗叠一帧。
    // 旋转换档时它仍是上一轮那一档，与 topBarH 同一套"两轮收敛"手法，下一帧就正。
    val hudStripH = readoutCardRect.dpHeightToDp(hudDensity).let {
        if (it > 0) it else hudStripHeightDp(readoutCount, readoutPlan.perRow, hudDensity.fontScale).roundToInt()
    }
    // 六项第 4 条之后右竖 Dock 与读数块都在右缘：右 Dock 的下界还要多让开读数块那一截，否则会叠字。
    // #70 A 之后这两枚在**同一条横带**上（各占一半），那截让位与底栏带高取大而不是求和
    // （并联不求和那条旧账见 areaForRightDock 的 KDoc）。10-01 第 5 项起两枚竖 Dock 都改读
    // dockBottomAvoidDp：只避**真横向重叠**的邻居——底栏居中，常规屏宽下与竖 Dock 不叠，那整条
    // 72dp 不再白让（左 Dock 只留 HudEdgePad，右 Dock 另叠读数块那一截）。
    val rightArea = baseArea.copy(
        bottomAvoidDp = dockBottomAvoidDp(
            safeWidthDp = safeW,
            dockWidthDp = zoneRects[HudZone.RIGHT].dpWidthToDp(hudDensity),   // 实测宽；0 = 首帧还没量到
            bottomDockWidthDp = dockCardW,                                    // 底板常态宽（实测，首帧 0）
            bottomDockStripDp = dockStripH,
            fromEnd = true,
            readoutBottomDp = readoutPlan.bottomAvoidDp,
            readoutHeightDp = hudStripH,   // 读数块条带高（原先喂 areaForRightDock 的就是它）
        )
    )
    // 左 Dock 同一条账、fromEnd = false：它贴左缘、读数块在右缘 ⇒ 读数那两枚入参不参与左支
    // （函数 KDoc 记着），这里显式传 0 只为满足 #69 那套"无默认值必传"。
    val leftArea = baseArea.copy(
        bottomAvoidDp = dockBottomAvoidDp(
            safeWidthDp = safeW,
            dockWidthDp = zoneRects[HudZone.LEFT].dpWidthToDp(hudDensity),
            bottomDockWidthDp = dockCardW,
            bottomDockStripDp = dockStripH,
            fromEnd = false,
            readoutBottomDp = 0,
            readoutHeightDp = 0,
        )
    )
    // 画布 05：左右轨 6 项顶端 y=264dp、底端 634dp（整屏 900dp 垂直居中，不避顶栏/读数）。
    // 仅在 ≥800dp 高的设计/平板屏启用；手机短屏（360dp 高）保留原避让账，避免轨道钻到顶栏/Dock 下。
    val leftRailArea = if (p1TallScreen) {
        leftArea.copy(topAvoidDp = 0, bottomAvoidDp = 0)
    } else {
        // 手机横屏：顶栏已贴顶收紧，仅给「预览：原片」留 6dp 呼吸缝；左右轨贴边对称舒展。
        val previewExtraTop = if (renderMode == RenderMode.GPU) 6 else 0
        leftArea.copy(topAvoidDp = leftArea.topAvoidDp + previewExtraTop, bottomAvoidDp = 12)
    }
    val levelDockEntry = HudEntry.of(CamPill.LEVEL)
    val levelInRightRail = levelEnabled &&
        levelDockEntry in visibleEntries &&
        levelDockEntry !in hudLayout.pageCells &&
        hudLayout.sourceZoneOf(levelDockEntry) == HudZone.RIGHT
    val rightRailArea = if (p1TallScreen) {
        rightArea.copy(topAvoidDp = 0, bottomAvoidDp = 0)
    } else {
        // 水平俯仰仪已移至顶栏 AI 站位提示左侧，原右轨上方空间全部让给右栏控件，与左轨上下对称舒展。
        rightArea.copy(topAvoidDp = topBarH + 6, bottomAvoidDp = 12)
    }
    // 顶栏胶囊组的宽度上限：抽取前它待在 `fillMaxWidth` 的顶栏 Row 里，右边被设置入口顶死，
    // 装不下时靠 Text 的 maxLines+Ellipsis 收；搬进独立可拖容器后没有那层约束了，120% 文本 + 窄窗
    // 会直接从右缘画出去。参考区从「窗口宽」换成「安全区实测宽」，与顶栏那行 Row 当年同一个基准，
    // 预留量读的是上面那枚**实际预留**（含分屏入口多占的一枚图标钮），与 topBarRoomDp 同源。
    val topBarMaxWidthDp = (safeW - topBarChromeReserveDp).coerceAtLeast(0f).dp

    fun areaOf(zone: HudZone): HudAreaDp = when (zone) {
        HudZone.LEFT -> leftArea
        HudZone.RIGHT -> rightArea
        HudZone.READOUT -> readoutArea
        else -> baseArea
    }

    // #74：网格解析要的两份运行时输入（可见集 + 读数块一行几颗）。编辑页造的是同一份，
    // 两页都只经 [HudLayoutTable.gridItems] 这一条换算，不许出现第二份"格子 → 坐标"。
    // #75 再添两份：**纵向格距**（由胶囊档 + 该容器行距推出，与住户无关）与**每颗条目的实测高**
    //（写方只有 HudEntryGrid 一处，本页自己存一份，与编辑页各持一份同理——两页读的是同一个算式）。
    // 这两条就是"高条目自己吃掉几档、不把别人的行距顶高"的全部证据；量不到那一帧跨度按一档算，
    // 下一帧实测接管（与 topBarH / dockStripH 同一套"两轮收敛"，不是新写的首帧常量）。
    val hudEntryHeights = remember { mutableStateMapOf<HudEntry, Int>() }
    val gridPlan = HudGridPlan(
        visible = visibleEntries,
        readoutPerRow = readoutPlan.perRow,
        rowPitchOf = { zone -> hudGridRowPitchPx(zone, hudDensity) },
        cellHeightOf = { entry -> hudEntryHeights[entry] ?: 0 },
        // 2026-11-25 占格模型：每颗的固定占格（格 = 胶囊高；数值胶囊 3×1）
        spanOf = { entry -> gridSpanOf(entry) }
    )

    /**
     * 表里的位置 → 这一帧真正用的位置。
     * - 两轴都是哨兵（用户没把这枚容器拖离定稿位置）原样返回，由 [HudZoneBox] 走 B1–B3 的原生对齐分支；
     * - 有绝对轴的先钳进安全区。容器尺寸量不到那一帧按 0 算 ⇒ 左上角坐标原样成立、不跳回默认位置，
     *   下一帧实测接管"装不装得下"。**底栏**钳完的 x 恒为哨兵（[clampZonePos] 那一支），所以它只可能
     *   带绝对 y，[HudZoneBox] 因此仍按 fillMaxWidth + 居中画它。
     */
    fun placementOf(zone: HudZone): ZonePlacement {
        val raw = hudLayout.posOf(zone)
        if (raw.isDefault) return raw
        val rect = zoneRects[zone]
        val w = rect.dpWidthToDp(hudDensity)
        val h = rect.dpHeightToDp(hudDensity)
        // topZoneMinYDp 恒 0：录制页的顶栏本就该贴顶（编辑页那条操作栏在这页不存在）。
        // 它的 baseArea.topAvoidDp 是**实测顶栏高**（≠0），若拿它去当顶栏绝对定位的下限，
        // 同一份位置表会在两页渲染出不同位置——编辑页画的就是假的。录制页逐字不变靠的正是这个 0。
        return clampZonePos(zone, raw.xDp, raw.yDp, w, h, areaOf(zone), topZoneMinYDp = 0)
    }

    // 「镜头」那颗归属哪枚容器由表说了算：不在底栏时底栏那个右槽留等宽空区，那颗在别的容器里
    // 由那枚容器泛化渲染（同一颗出现两遍 = 两个锚点写入方抢写同一个 PillKey，弹窗就会抖）
    val lensEntry = HudEntry.of(CamPill.LENS)
    val lensInBottomDock = lensEntry in visibleEntries &&
        hudLayout.sourceZoneOf(lensEntry) == HudZone.BOTTOM
    // 「降噪」那颗同理（2026-10-26）：归属归表说了算，在底栏时走 [BottomBandChips] 的伴随条目渲染，
    // 被搬到别的容器时由那枚容器泛化渲染——同一颗只有一条渲染路，锚点也就只有一个写入方
    val denoiseEntry = HudEntry.of(CamPill.DENOISE)
    /** 残影（R2）：底栏伴随条目（与降噪同带，排它左侧 = 左起第一颗） */
    val echoEntry = HudEntry.of(CamPill.ECHO)

    // ---- 第 8 条：长按底栏 Dock 换栏（只作用 y，结果写进 hud_layout 的底栏容器那一份坐标）
    // 跟手位移只进 graphicsLayer（红线：不动布局参数），松手才换算成 dp 写表
    var dockShiftPx by remember { mutableFloatStateOf(0f) }
    val dockDrag = HudDockDrag(
        dragging = dockDragging,
        // gate 在这一条：PREPARE / START / STOPPING 一律不许进入拖拽——正在录的时候不能让人把底栏
        // （连着"停止录制"那一指）搬走。返回 false 时 HudBottomZone 里改播锁提示
        onAllowStart = {
            if (dockDragBlocked(recStatus)) {
                false
            } else {
                dockDragging = true
                dockShiftPx = 0f
                true
            }
        },
        onDragY = { dy -> dockShiftPx += dy },
        onDrop = {
            val area = baseArea
            val hDp = if (dockCardH > 0) dockCardH else BottomBarSpaceFallback.value.roundToInt() - 2 * bottomOuterPadDp
            val lower = dockLowerY(area, heightDp = hDp, bottomPadDp = bottomOuterPadDp)
            val snappedY = dockSnapY(
                area,
                heightDp = hDp,
                bottomPadDp = bottomOuterPadDp,
                gapDp = WotaSpace.s.value.roundToInt(),
                deltaYDp = pxToDp(dockShiftPx, hudDensity.density)
            )
            // 落回默认下栏时写回 DEFAULT 哨兵，恢复原生 BottomCenter 贴底对齐，避免原地长按一次就把底栏钉成绝对坐标悬浮；
            // 只有明确拖过半程切到上栏时才写入上栏绝对 y（x 始终留哨兵以保持水平居中）。
            val savedY = if (snappedY == lower) ZonePlacement.DEFAULT.yDp else snappedY
            // commit() 返回 false = 没落成盘（重启就回原栏），不许静默，给一句提示
            val ok = WotaSettings.setHudLayout(
                settingsPrefs,
                hudLayout.withZonePos(HudZone.BOTTOM, ZonePlacement.DEFAULT.xDp, savedY)
            )
            if (!ok) showTip(app.getString(R.string.hud_edit_save_failed))
            dockDragging = false
            dockShiftPx = 0f
        },
        onBlocked = lockTip
    )
    // 拖到一半开始录制（快门那颗仍可用）：立刻退出拖拽，吸收/分裂由录制态那一条接手，进度从当前值续
    LaunchedEffect(recStatus) {
        if (dockDragBlocked(recStatus)) {
            dockDragging = false
            dockShiftPx = 0f
        }
    }

    // 承载预览的那枚 aspectRatio 盒子的坐标：HUD 各注册点用它把卡片矩形换算到**承载视图局部坐标**，
    // 分屏那层祖先 graphicsLayer 的缩放因而被 localPositionOf 抵消（霜板不再错位/偏大）。
    // 首帧还没量到时为 null，注册点据此不写表（沿用原有 coords==null 早退）。
    var previewCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val previewStage: @Composable (Modifier) -> Unit = { stageModifier ->
        Box(stageModifier, contentAlignment = Alignment.Center) {
            Box(
                // aspectRatio 不能写在 fillMaxSize 之后：先被撑满再按比例就完全失效，
                // 预览会退化成「按视图比例拉伸、无信箱黑边」（真机 DIRECT 实测过）
                Modifier.aspectRatio(previewAspect, matchHeightConstraintsFirst = previewAspect < 1f)
                    // 承载视图 = 这枚盒子（CameraSurface 以 matchParentSize 填满它），它的坐标就是
                    // 「预览视图局部坐标系」的原点。**必须在分屏 graphicsLayer 图层的内侧**：这枚盒子
                    // 与 HUD 各容器同在那层缩放之下，localPositionOf 才能把共同的祖先变换抵消。
                    .onGloballyPositioned { previewCoords = it }
            ) {
                // 承载视图按 surfaceEpoch 重建（上屏面重挂自愈）：换 key = 换 TextureView，
                // 新 SurfaceTexture 会让引擎重接窗口面——黑屏里"相机活着、屏不换帧"的唯一出路
                key(reattachEpoch.epoch) {
                    key(useSurfaceViewDirect) {
                        CameraSurface(
                            mode = renderMode,
                            sink = activeSink,
                            useSurfaceView = useSurfaceViewDirect,
                            modifier = Modifier.matchParentSize(),
                            // 直显面尺寸变化会改会话结构签名，主动催一次重建；GL 路径同入口且幂等
                            onDisplaySurface = { surface, _, _ -> if (surface != null) ctrl.onPreviewSurfaceReady() }
                        )
                    }
                }
                LiveRefLineOverlay(
                    mask = refLines,
                    aspect = previewAspect,
                    rollFlow = level.roll,
                    showLevelLine = levelEnabled,
                    idleLowRate = uiIdleLowRate,
                    modifier = Modifier.matchParentSize()
                )
                // 站位指示线（2026-10-27）：与参考线同一 View 叠加通道——**不进录像画面**
                // （录制采集相机/GL 面，View 层结构上进不了编码器），录制中也可用。
                // 门控 = **线数 > 0**（二轮定版：没有独立开关，0 = 关；浮层控件被误关不连累线）
                if (markerCount > 0) {
                    MarkerLineOverlay(
                        count = markerCount,
                        spread = markerSpread,
                        color = markerColor,
                        aspect = previewAspect,
                        modifier = Modifier.matchParentSize()
                    )
                }
                // 站位号位叠加（方案 32 M2c）：判定输出可视化——同站位线 View 层通道，
                // 结构性不进成片；MISSING 画淡色透明人形外廓（D10）。
                // 门控用 running 而非 enabled：录制窗口/离页期间"开关仍开但已暂停"，
                // 叠加必须一起消失（§5.1 叠加+播报+推理全停）。
                if (stanceState.running) {
                    stance.Overlay(modifier = Modifier.matchParentSize())
                }
                FocusBox(
                    // 锁定期的数据源切换成锁定锚点（缺省画面中心，与引擎同一口径）；未锁路径一字不动
                    point = if (focusLocked) (focusLockPoint ?: TapPoint(0.5f, 0.5f)) else focusPoint,
                    locked = focusLocked
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .tapFocus(
                            onTap = { point ->
                                when {
                                    !focusUsableLatest.value -> Unit
                                    // 锁定期轻触不重焦（防误触字面要求）：首次轻触给一句提示
                                    focusLocked -> showLockedTapTip()
                                    else -> focusTapAt(point)
                                }
                            },
                            onDoubleTap = { point ->
                                when {
                                    !focusUsableLatest.value -> Unit
                                    // 锁定期双击按轻触同款处理（不重焦、给提示）；未锁时是该点锁定入口
                                    focusLocked -> showLockedTapTip()
                                    else -> lockFocusAt(point)
                                }
                            },
                            onLongPress = { point ->
                                // 锁定期长按 = 快速解链（Q2）：先解锁（引擎回执恢复用户 AF 模式），
                                // 再按原语义在该点重新对焦 + 切 AE 锁；未锁定时这一行是空操作
                                if (params.focusLocked.value) params.focusLocked.value = false
                                // 组合动作：点按对焦 + 锁 AE；再长按解锁。直接读总线避免闭包取到旧值
                                focusTapAt(point)
                                when (params.aeMode.value) {
                                    AeMode.AUTO -> params.aeMode.value = AeMode.LOCK
                                    AeMode.LOCK -> params.aeMode.value = AeMode.AUTO
                                    else -> Unit
                                }
                                // H3：长按锁 AE 后落盘（用户反馈第 1 条；LOCK 存为 AUTO，见 ParamsPersist）
                                persist.flush()
                            }
                        )
                )

                // 锁定 AE/AF 提示：放在取景器顶部居中，避免原先在右下角与读数控件重叠
                val motion = LocalMotion.current
                AnimatedVisibility(
                    visible = sheet == Sheet.NONE && aeMode == AeMode.LOCK && splitP < 0.99f,
                    enter = fadeIn(motion.float) + slideInVertically(motion.offset) { -it },
                    exit = fadeOut(motion.float) + slideOutVertically(motion.offset) { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(top = WotaSpace.s)
                ) {
                    Text(
                        text = stringResource(R.string.cam_ae_lock),
                        style = MaterialTheme.typography.labelSmall,
                        color = WotaColor.warn,
                        modifier = Modifier
                            .wotaCard(WotaShape.pill)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                // 六项第 4 条：常驻读数从画面左下搬到**录制键右侧**（横屏右手拇指可达），所以预览层里
                // 只剩画面、参考线、对焦框与点按对焦层；读数块是浮在安全区里的第五枚容器。
            }
        }
    }

    // ---- 一帧 HUD 的全部输入：录制页这份读实时参数总线，编辑页那份读出厂默认，渲染只有一条路
    // §59 + 10-01 文本实测化：容量段取档的三段文案宽**现量现传**（画幅段 / 满档 / 小时档），样式取
    // TopSegment 现显示的那条 labelMedium，TextScaleLayer 的文本高度缩放与系统 fontScale 都在量出来的
    // px 里；阈值不再是测试机字体度量常量。三段文本随剩余空间/码率变，自然键 = 文案 + 样式 + 密度
    val topBarTotalBps = bitrate + com.wotagei.cam.record.BitratePolicy.AUDIO_BITRATE
    val topBarSizeLabel = sizeText(size)
    val topBarWidths = rememberCapacityTextWidths(freeMb, topBarTotalBps, topBarSizeLabel)
    // B12：单量 HudCtx 这一段汇集（含 stringResource/String.format 的标签计算）的耗时，
    // 回答"组合耗时里 HudCtx 占几成"；探针关闭时恒 0，不进入计时分支
    val hudCtxStartNs =
        if (BuildConfig.HUD_RECOMP_PROBE && HudRecompProbe.enabled) System.nanoTime() else 0L
    val hudCtx = HudCtx(
        // 能力闸两颗（2026-10-26 口径反转）：给不了时胶囊**在场但禁用**（HudEntryItem 画半透明，
        // 点击给解释），不再整颗隐藏——隐藏会在钉格上留洞且用户无从理解（见 visibleEntries 处注释）
        focusUsable = focusUsable,
        flashUsable = canFlash,
        recording = recStatus == RecordStatus.START,
        busy = startQueued || recStatus == RecordStatus.PREPARE || recStatus == RecordStatus.STOPPING,
        // 计时与状态是**读数**不是入口：给它们挂 onClick 只会让人以为点开有配置项（§37 第 4 条）
        recStateLabel = when (recStatus) {
            RecordStatus.PREPARE -> stringResource(R.string.cam_state_prepare)
            RecordStatus.STOPPING -> stringResource(R.string.cam_state_stopping)
            else -> null
        },
        elapsedLabel = formatDuration(recElapsedSec * 1000L),
        sizeLabel = topBarSizeLabel,
        // P1-B（画布 05 §1.1）：顶栏左读数按裸文字两行 —— 主值 `1920×1080` / 次标 `25p · 16:9`
        sizeValueLabel = "${size.width}×${size.height}",
        sizeSubLabel = "${fps.value}p · ${aspectOf(size.width, size.height)}",
        // §59：窄屏（或文本高度被放大到 120%）时先退成只剩容量。判断放在调用方——这里拿得到根容器的
        // 实测宽度，而在胶囊组里套测量层会把整段容量从树里吞掉；
        // roomDp 先经 capacityNetRoomDp 扣掉画幅段文案与卡内固定件，比的才是容量段自己的净可用宽
        capacityLabel = com.wotagei.cam.core.capacityTierText(
            freeMb,
            topBarTotalBps,
            com.wotagei.cam.core.capacityNetRoomDp(topBarRoomDp, topBarWidths.sizeDp),
            topBarWidths.fullDp,
            topBarWidths.hoursDp
        ),
        freeLow = freeMb < WotaTiers.MIN_FREE_MB,
        zoomLabel = String.format(java.util.Locale.US, "%.1fx", zoom.value),
        focusLabel = stringResource(R.string.pill_focus),
        stabLabel = stringResource(R.string.cam_p_stab),
        stabActive = stabilize != Stabilize.OFF,
        focusActive = afMode == AfMode.MANUAL || focusLocked,
        refLineOn = refLines != 0,
        monitorLabel = stringResource(
            if (effectiveFrameEffect == FrameEffect.NONE) R.string.cam_p_monitor
            else effectShortRes(effectiveFrameEffect)
        ),
        monitorActive = effectiveFrameEffect != FrameEffect.NONE,
        curveOn = !effectiveCurve.isPassthrough,
        // 降噪胶囊读数（2026-10-26）：短名与"生效中"标记。短名恒取**控件名**（与 防抖/对焦/监看
        // 同一条口径：读数颗的字面量是"它是什么"，而"开没开"由 TierChip 的选中态上色承担）。
        // 不在这里改成"当前档短名"：底栏左带最窄只有 ≈64dp（竖屏 360dp 那一档），
        // 一串「系统降噪·GPU 双边」会把那颗 chip 撑到顶掉整个 Dock 左带。
        // 2026-10-27（双槽改口）：成片恒按所选档降噪 ⇒ 判据不再看监看叠加态；
        // 两个档位都在组合里收集（`videoDenoise`/`audioDenoise`），组合期不读 `.value`
        denoiseLabel = stringResource(R.string.cam_pill_denoise),
        denoiseActive = com.wotagei.cam.core.videoDenoiseActive(
            effectiveVideoDenoise, renderMode == RenderMode.GPU
        ) || effectiveAudioDenoise != com.wotagei.cam.core.AudioDenoise.OFF,
        // Glow（2026-10-27）：读数恒取控件名（与降噪/防抖同口径），"开着"由选中态承担；
        // DIRECT 下相机帧不进 GL 管线 ⇒ 在场但禁用（半透明 + 点了给解释）
        glowLabel = stringResource(R.string.cam_pill_glow),
        glowActive = effectiveGlow.enabled && renderMode == RenderMode.GPU,
        glowUsable = renderMode == RenderMode.GPU,
        // TONE（29 §4.4）：读数恒取控件名；"生效中" = tone 非恒等且 GPU；DIRECT 下在场但禁用
        toneLabel = stringResource(R.string.cam_pill_tone),
        toneActive = effectiveTone.isIdentity.not() && renderMode == RenderMode.GPU,
        toneUsable = renderMode == RenderMode.GPU,
        // 残影（R2，2026-11-05）：读数恒取控件名；DIRECT 下在场但禁用（与 Glow 同口径）
        echoLabel = stringResource(R.string.cam_pill_echo),
        echoActive = effectiveEcho.enabled && renderMode == RenderMode.GPU,
        echoUsable = renderMode == RenderMode.GPU,
        flash = flash,
        // 六项第 7 条：镜头入口从顶栏搬到底栏那颗，标签读当前镜头名
        lensLabel = stringResource(lensLabelRes(slot?.type ?: lens)),
        // P1-C：Dock 左槽副标（等效焦距，如 `13mm`）；没有可用焦距时退回不显示
        lensSubLabel = slot?.eqFocal?.takeIf { it > 0f }?.let { "${it.roundToInt()}mm" },
        btConnected = btActive?.connected == true,
        btVolumePct = btVolumePct,
        captureActive = captureState is CaptureState.Active,
        levelEnabled = levelEnabled,
        roll = 0f,
        pitch = 0f,
        levelRollFlow = level.roll,
        levelPitchFlow = level.pitch,
        uiIdleLowRate = uiIdleLowRate,
        db = recDb,
        lastUri = lastUri,
        aeLocked = aeMode == AeMode.LOCK,
        readoutValue = { item ->
            val aeAuto = aeMode != AeMode.MANUAL
            when (item) {
                // 快门读数：强制档（1/24、1/25）超出本机曝光范围时也打 ※，
                // 与帧率读数那颗 `24※` 同一套可见性（判据 core/forcedShutterOutOfRange，与下发侧同源）
                HudItem.SHUTTER -> if (aeAuto) "AUTO" else {
                    val forced = ability?.exposureNs
                        ?.let { forcedShutterOutOfRange(shutter.value, it) } == true
                    shutterText(shutter.value) +
                        if (forced) stringResource(R.string.approx_mark) else ""
                }
                HudItem.ISO -> if (aeAuto) "AUTO" else "${iso.value}"
                // 画布 05 §1.4：EV 读数只显示 `+0.3`（EV 已在标签列），不重复 EV 后缀
                HudItem.EV ->
                    // 补 ev.enabled 判据（EV 闪退诊断 P3 同类）：EV 能力缺失的机器上 applyEv 给
                    // range=null+enabled=false，只判 aeMode 会显示假 "+0.0EV"
                    // （enabled 由 applyAbility 从 ability.evRange.ok() 写入，range 单一真源）
                    if (aeMode == AeMode.AUTO && ev.enabled) {
                        evText(ev.value, ability?.evStep ?: 1f).removeSuffix("EV")
                    } else {
                        null
                    }
                HudItem.WB ->
                    // 画布 05 读数：自动档显示 AUTO（弹窗/预设名仍走 wbShort 的资源名）
                    if (wbMode == WbPreset.AUTO) "AUTO" else wbShort(wbMode, kelvin.value)
                HudItem.ZOOM -> String.format(java.util.Locale.US, "%.1fx", zoom.value)
                HudItem.FPS ->
                    fps.value.toString() + if (!fps.exact) stringResource(R.string.approx_mark) else ""
                // 必须走上面 observed() 的那份：直接读 params.bitrate.value 不会触发重绘，
                // 在别处改完码率回到取景器，HUD 那张卡还停在旧值
                HudItem.BITRATE -> "${bitrate / 1_000_000}M"
            }
        },
        // 录制页不做格子吸附（拖拽只在编辑页），这一路给空链：一个节点都不加，零成本。
        // 形参没有默认值是故意的（#69 铁律），漏挂的那一页会静默失去格子吸附能力而编译照过
        gridOf = { Modifier },
        // #75：实测高仍要回报——录制页不做吸附，但**跨度**（高条目吃掉几档）在两页都得算，
        // 而它唯一的数据源就是这份实测高（不回报就永远按一档 ⇒ 又变回"行距取最高那颗"那个老模型）
        entryHeights = hudEntryHeights,
        anchorOf = { entry ->
            val key = entry.pillKey()
            when {
                key == null -> Modifier
                // 变焦的锚点平时让给竖 Dock 那颗常驻胶囊：读数上的「变焦」只是读数，两处都抢写同一个
                // key 会让弹窗在两个位置之间抖。但 #54 之后那颗可以被关掉或被挪出可见集——这时读数自己
                // 顶上，否则长按读数弹出的面板会因为量不到锚点而弹到屏幕原点
                key == PillKey.ZOOM && entry.kind == HudEntryKind.READOUT &&
                    HudEntry.of(CamPill.ZOOM) in visibleEntries -> Modifier
                else -> Modifier.pillAnchorReport(pillAnchors, key)
            }
        },
        onSizeClick = { pop = PillKey.SIZE },
        onFreeClick = { pop = PillKey.STORAGE },
        onRefLineClick = { pop = PillKey.REFLINE },
        onMonitorClick = { pop = PillKey.MONITOR },
        // 能力给不了的两颗（2026-10-26 口径反转）：不再从 visibleEntries 整颗摘除（那会在它的
        // 钉格上留一格空洞，用户对着洞无从理解），改为**在场但禁用**——点了给一句解释，面板不出现
        //（#44「不摆灰选项骗点」保留在面板层）。半透明的禁用观感由 HudEntryItem 按 ctx 两枚布尔画。
        onFlashClick = {
            if (canFlash) pop = PillKey.FLASH else showTip(app.getString(R.string.cam_flash_unsupported))
        },
        onDenoiseClick = { pop = PillKey.DENOISE },
        onGlowClick = {
            if (renderMode == RenderMode.GPU) pop = PillKey.GLOW
            else showTip(app.getString(R.string.cam_monitor_need_gpu))
        },
        onToneClick = {
            if (renderMode == RenderMode.GPU) pop = PillKey.TONE
            else showTip(app.getString(R.string.cam_monitor_need_gpu))
        },
        onEchoClick = {
            if (renderMode == RenderMode.GPU) pop = PillKey.ECHO
            else showTip(app.getString(R.string.cam_monitor_need_gpu))
        },
        onCurveClick = {
            openSheet(Sheet.CURVE)
            // 小弹窗没有副标题位：CPU 渲染档曲线不可拖，进弹窗第一时间用提示条说清
            // （原 CurveSheet 面板的副标题「cam_monitor_need_gpu」语义挪到这一条）
            if (renderMode != RenderMode.GPU) showTip(app.getString(R.string.cam_monitor_need_gpu))
        },
        onZoomClick = { pop = PillKey.ZOOM },
        onFocusClick = {
            if (focusUsable) pop = PillKey.FOCUS else showTip(app.getString(R.string.cam_focus_unsupported))
        },
        onStabClick = { pop = PillKey.STAB },
        onBtClick = { pop = PillKey.BT },
        // 2026-10-17：点按/长按都开镜头面板（点按不再切下一颗镜头）；录制中也能开，弹窗内只读
        onOpenLensPanel = { pop = PillKey.LENS },
        onRecordClick = {
            when {
                recStatus == RecordStatus.START -> runner.stopAsync()
                // 准备期（insert+prepare+挂面窗 1~2s）点停止不许静默吞：挂 pendingStop，
                // 会话进 START 后立即停（2026-10-07 真机"一次停止点击未生效"的根因）
                recStatus == RecordStatus.PREPARE -> runner.requestStopWhenReady()
                // B13：上一按已排起录、真实 PREPARE 还没回流（按钮已按合成 PREPARE 画忙碌）：
                // 同一段准备期的第二按不许再排一次 start。
                startQueued -> Unit
                recStatus != RecordStatus.IDLE -> Unit
                ui.preview != PreviewStatus.ING -> showTip(app.getString(R.string.cam_wait_preview))
                else -> {
                    // 强制 24/25fps 且本机无原生精确档（※ 档）→ 录制期转换（抽帧/补弧）。
                    // DIRECT 渲染没有 GL 编码支路、无法拒帧，按用户裁决自动切 GPU 并提示；
                    // 切换会重建取景会话，本次录制放行到下一次按下（预览未就绪那道门也会拦）。
                    val convert = arcConvertNow()
                    if (convert != null && renderMode == RenderMode.DIRECT) {
                        params.renderMode.value = RenderMode.GPU
                        showTip(app.getString(R.string.cam_arc_switch_gpu))
                    } else {
                        // B13：先闩住请求，填平 start 投递到 PREPARE 回流之间的窗口。
                        startQueued = true
                        // Y71：先同步停播报，再投递起录，避免麦克风收进提示尾音。
                        stance.setRecordingActive(true)
                        runner.start(
                            width = size.width,
                            height = size.height,
                            fps = fps.value,
                            sensorOrientation = sensorOrientation,
                            deviceDegrees = deviceDegrees,
                            front = isFront,
                            arcConvert = convert,
                            // 内录体系批 3：捕获源健康与否在**录制开始时**由 controller 态决定
                            //（录制中撤销=内录轨提前 EOS 收尾，不中断录制，见 CodecRecorder）
                            captureAudio = captureState is CaptureState.Active
                        )
                    }
                }
            }
        },
        onThumbClick = { if (recording) lockTip() else onOpenGallery() },
        // 点按与长按共用：开读数对应弹窗（近似帧率先说明再开）；录制中同样可开，弹窗内按 A4 只读/可调
        onReadoutOpen = { item ->
            // 近似帧率先说明再让改：点上去弹一个"这档其实是 23.976"的浮层比直接改值有用
            if (item == HudItem.FPS && !fps.exact) {
                pop = PillKey.FPS
                showTip(approxTipText)
            } else {
                pop = item.pillKey()
            }
        }
    )
    // 终点同样先过编译期常量：debug/release 整句消失，连这枚"起点恒 0"的判空都不留。
    if (BuildConfig.HUD_RECOMP_PROBE && hudCtxStartNs != 0L) {
        HudRecompProbe.onCtxAssembled(System.nanoTime() - hudCtxStartNs)
    }

    /** 卡片本体的窗口矩形进实测表：值真变了才写。布局期写状态会重组，空转一次就是白掉一帧 */
    fun putCardRect(zone: HudZone, rect: IntRect) {
        if (zoneRects[zone] != rect) zoneRects[zone] = rect
    }

    var rootStageSize by remember { mutableStateOf(IntSize.Zero) }
    var splitTopChromePx by remember { mutableIntStateOf(0) }
    var splitBottomChromePx by remember { mutableIntStateOf(0) }

    Box(
        modifier
            .fillMaxSize()
            .background(WotaBg)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastUserTouchMs.set(SystemClock.elapsedRealtime())
                        if (uiIdleState.value) uiIdleState.value = false
                    }
                }
            }
            .onSizeChanged {
                deviceDegrees = readDeviceDegrees(context)
                if (it != rootStageSize) rootStageSize = it
            }
    ) {
        // 画面先铺满整屏，五枚容器浮在它上面：横竖屏共用一套布局，各自那条不透明黑带随之消失。
        // 容器统一放进这层套了 safeDrawingPadding() 的盒子里——它就是位置表 (x, y) 的坐标参考，
        // 系统栏与挖孔由这一层**按它实际所在的那条边**自动避让，容器自己不再各写一份（也不许再往容器
        // 上补按方向写死的让位量：那 68px 是竖屏顶边居中的挖孔，横屏 90/270 会让它换边，
        // 写死 end 就必错一次。docs/plan/13 §九·补，任务 #68）
        // 画布 05 §1.3：水平俯仰仪作为右上独立仪表（64×64 位置），不再混在右侧工具轨里。
        // 仅当 LEVEL 仍在默认 RIGHT 栏位且可见时从右轨渲染列表剔除并叠加；用户把它拖到别的栏位则
        // 原位渲染、不叠加第二份（纯布局表/锚点/编辑页不受影响）。
        val rightRailAll = hudLayout.gridItems(HudZone.RIGHT, gridPlan)
        val levelFromRightRail = levelInRightRail &&
            rightRailAll.any { it.entry == levelDockEntry }
        // 画布 05 右轨顺序：对焦/变焦/闪光灯/参考线/监看/音频（音量表仅录制中且音频启用时追加）。
        // 默认布局下按画布重排/重分组；自定义布局仍按用户摆放结果渲染。
        val rightRailItems = if (p1DefaultLayout) {
            val p1RightOrder = listOf(
                CamPill.FOCUS, CamPill.ZOOM, CamPill.FLASH,
                CamPill.REFLINE, CamPill.MONITOR, CamPill.BT
            ).map { HudEntry.of(it) }
            val volume = HudEntry.of(CamPill.VOLUME)
            (p1RightOrder + listOf(volume))
                .filter { it in visibleEntries }
                .map { HudGridItem(it, GridCell.DEFAULT) }
        } else if (hudLayout.cellsOf(HudZone.RIGHT).isEmpty()) {
            // 右轨未摆自定义格子时直接走默认流式列表（剔除独立俯仰仪后不保留预计算 row=3..6 造成顶部大片空洞）
            hudLayout.visibleOrderOf(HudZone.RIGHT, visibleEntries)
                .let { list -> if (levelFromRightRail) list.filterNot { it == levelDockEntry } else list }
                .map { HudGridItem(it, GridCell.DEFAULT) }
        } else if (levelFromRightRail) {
            rightRailAll.filterNot { it.entry == levelDockEntry }
        } else {
            rightRailAll
        }
        // 画布 05 左轨顺序：降噪/防抖/残影/色调/光晕/曲线（默认布局时生效）。
        val p1LeftRailEntries = if (p1DefaultLayout) {
            listOf(
                CamPill.DENOISE, CamPill.STAB, CamPill.ECHO,
                CamPill.TONE, CamPill.GLOW, CamPill.CURVE
            ).map { HudEntry.of(it) }.filter { it in visibleEntries }
        } else {
            null
        }
        // 画布 05 §1.4：右下读数固定 3×2 六项（快门/ISO/EV，白平衡/码率/帧率）。
        // 旧默认 hud_items=15（4 项）时按画布补上 EV/WB 显示；任一自定义掩码则按原掩码/布局。
        val p1ReadoutProfile = p1DefaultLayout && hudMask == HudItem.DEFAULT_MASK
        val readoutDisplayItems = if (p1ReadoutProfile) {
            listOf(
                HudItem.SHUTTER, HudItem.ISO, HudItem.EV,
                HudItem.WB, HudItem.BITRATE, HudItem.FPS
            ).map { HudGridItem(HudEntry.of(it), GridCell.DEFAULT) }
        } else {
            hudLayout.gridItems(HudZone.READOUT, gridPlan)
        }
        // 全站 GCD 细网格共享真源：同时驱动常规录制页解耦渲染与分屏左半页上下横轨中线划分
        val fineCellPxNow = finePageCellPx(p1TallScreen, hudDensity.density)
        val safeWPxNow = if (safeWPx > 0) safeWPx else with(hudDensity) { safeW.dp.roundToPx() }
        val safeHPxNow = if (safeHPx > 0) safeHPx else with(hudDensity) { safeH.dp.roundToPx() }
        val fineLeftInsetPx = with(hudDensity) { HudEdgePad.roundToPx() }
        val fineOrigin = finePageGridOriginPx(safeWPxNow, safeHPxNow, fineLeftInsetPx, fineCellPxNow)
        val fineBox = pageGridBoxOf(safeWPxNow, safeHPxNow, fineCellPxNow, fineOrigin.x, fineOrigin.y)
        val fineVisibleEntries = if (p1ReadoutProfile) {
            visibleEntries + setOf(HudEntry.of(HudItem.EV), HudEntry.of(HudItem.WB))
        } else {
            visibleEntries
        }
        val defaultFineCells = defaultFinePageCellsOf(
            visibleEntries = fineVisibleEntries,
            box = fineBox,
            tallScreen = p1TallScreen,
            isLandscape = isLandscape,
            topButtonsCount = p1TopButtonCount
        )
        val effectiveFineCells = effectiveFinePageCells(
            layout = hudLayout,
            defaultCells = defaultFineCells,
            visibleEntries = fineVisibleEntries,
            box = fineBox,
            tallScreen = p1TallScreen
        )
        val effectiveTopActions = effectiveTopActionCells(
            layout = hudLayout,
            box = fineBox,
            experimentalOn = experimentalOn,
            tallScreen = p1TallScreen
        )
        val showLensInBottomDock = lensInBottomDock && hudLayout.pageCellOf(lensEntry) == null
        val dockCellNow = effectiveDockFineCell(
            layout = hudLayout,
            box = fineBox,
            showLens = showLensInBottomDock,
            tallScreen = p1TallScreen
        )
        val dockSpanNow = fineDockSpanOf(
            showLens = showLensInBottomDock,
            rotationDeg = hudLayout.dockRotationDeg,
            tallScreen = p1TallScreen
        )
        val dockBlockAt = pageCellOffsetPx(dockCellNow, fineCellPxNow, fineOrigin)
        val stageW = (if (rootStageSize.width > 0) rootStageSize.width else safeWPxNow).coerceAtLeast(1).toFloat()
        val stageH = (if (rootStageSize.height > 0) rootStageSize.height else safeHPxNow).coerceAtLeast(1).toFloat()
        val previewAr = if (size.height > 0) size.width.toFloat() / size.height.toFloat() else (16f / 9f)
        val contentW = if (stageW / stageH > previewAr) stageH * previewAr else stageW
        val contentH = if (stageW / stageH > previewAr) stageH else stageW / previewAr
        val topChromePx = (if (splitTopChromePx > 0) splitTopChromePx else with(hudDensity) { 82.dp.roundToPx() }).toFloat()
        val botChromePx = (if (splitBottomChromePx > 0) splitBottomChromePx else with(hudDensity) { 88.dp.roundToPx() }).toFloat()
        val availW = stageW * 0.5f
        val availH = (stageH - topChromePx - botChromePx).coerceAtLeast(stageH * 0.28f)
        val containScale = minOf(availW / contentW.coerceAtLeast(1f), availH / contentH.coerceAtLeast(1f)).coerceIn(0.25f, 1f)
        val targetCx = stageW * 0.25f
        val targetCy = topChromePx + availH * 0.5f
        // 分屏（用户第 3 项）：把**完整录制页**（取景器 + 参考线/站位线）Fit/Contain 等比居中到左半屏上下黑区之间。
        // 只做 graphicsLayer 变换，布局参数一个都没动 ⇒ 不重建预览 Surface / GL 会话。splitP 由 animateFloatAsState 驱动，
        // 是变换动画不是布局动画，不撞 #81。
        var previewStageBounds by remember { mutableStateOf(Rect.Zero) }
        val previewContentRect = remember(previewStageBounds, size.width, size.height) {
            val b = previewStageBounds
            if (b.width <= 0f || b.height <= 0f || size.width <= 0 || size.height <= 0) {
                null
            } else {
                val ar = size.width.toFloat() / size.height.toFloat()
                val bw = b.width
                val bh = b.height
                if (bw / bh > ar) {
                    val w = bh * ar
                    Rect(b.left + (bw - w) / 2f, b.top, b.left + (bw + w) / 2f, b.bottom)
                } else {
                    val h = bw / ar
                    Rect(b.left, b.top + (bh - h) / 2f, b.right, b.top + (bh + h) / 2f)
                }
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    val s = 1f + (containScale - 1f) * splitP
                    scaleX = s
                    scaleY = s
                    translationX = (targetCx - stageW * 0.5f) * splitP
                    translationY = (targetCy - stageH * 0.5f) * splitP
                }
        ) {
            previewStage(
                Modifier.fillMaxSize().onGloballyPositioned { previewStageBounds = it.boundsInWindow() }
            )
            // 参考线/站位线是**预览层的 Compose 叠加**：开霜时 HUD 卡片会让出实底（霜板在 GL 层，
            // 比叠加层更下），线就会看起来压在控件上（2026-10-28 用户报障，真机截图取证）。
            // 叠加层在画 ⇒ 通知 HUD 卡片改回近乎不透明实底，把线挡在控件之下（设计侧判据见
            // LocalPreviewOverlaysOn 的 KDoc）；关掉即恢复霜观感。
            CompositionLocalProvider(
                LocalPreviewCoords provides previewCoords,
                LocalPreviewOverlaysOn provides (refLines != 0 || markerCount > 0),
                LocalHudLumaSource provides hudLumaSource,
                LocalHudPreviewRect provides previewContentRect
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        // 横屏吃纵向安全区与侧边系统导航栏，避免单侧挖孔 inset 造成左右不对称，同时防止最右按钮被三键导航栏裁切
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)
                                .union(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                        )
                        .onSizeChanged {
                            if (it.width != safeWPx) safeWPx = it.width
                            if (it.height != safeHPx) safeHPx = it.height
                            val w = with(hudDensity) { it.width.toDp().value.roundToInt() }
                            val h = with(hudDensity) { it.height.toDp().value.roundToInt() }
                            if (w != safeW) safeW = w
                            if (h != safeH) safeH = h
                        }
                ) {
                    val railSpinOutP = (splitP * 1.8f).coerceIn(0f, 1f)
                    // 顶栏那排的固定件（设置入口 + 告警条）实测高回报给竖 Dock 当上边界（S2-1）
                    HudTopChrome(
                        audioDegraded = ui.audioDegraded,
                        legacy = ability?.isLegacy() == true,
                        deviceFailedHighFps = ui.device == DeviceStatus.OPEN_FAILED_HIGH_FPS,
                        effect = effectiveFrameEffect,
                        renderMode = renderMode,
                        // 取景器不在（重开中/已关）时不显示：会话关闭后结果回调停了，总线里
                        // 可能残留上一场的提示，跟着设备状态机走才不会"回取景页先看半截旧告警"
                        lowFpsNote = if (ui.device == DeviceStatus.OPEN_SUCCEED) {
                            lowFpsHint?.let {
                                stringResource(R.string.cam_state_low_fps, it.achievedFps, it.targetFps)
                            }
                        } else {
                            null
                        },
                        segNearCap = segNearCap && recording,
                        // 近似档+手动曝光组合预告知（2026-10-28 审查加固）：※ 档的区间下界不受
                        // App 控制，暗光下 HAL 可以合法下探——r03 时代这一组合正是帧率坍塌主力，
                        // 修复后残余面仍存在，按"预想所有问题"口径在取景态就告知
                        approxManual = !fps.exact && fps.enabled && aeMode == AeMode.MANUAL,
                        onSettingsClick = { if (recording) lockTip() else onOpenSettings() },
                        onHeightChanged = { if (topBarH != it) topBarH = it },
                        modifier = Modifier.graphicsLayer {
                            alpha = (1f - railSpinOutP).coerceIn(0f, 1f)
                        }
                    )
                    // 分屏入口：与设置齿轮**同级**的固定件（同一排右端）。它是"开/关分屏"的开关，
                    // 不是可拖动/可隐藏的胶囊 ⇒ 不进 hud_pills 掩码、不进位置表、不进 pillAnchorWriters。
                    // 与齿轮同一道录制锁：录制中只给锁提示，不切分屏（会话与文件已经开写，不能中途改版面）。
                    // 实验功能关闭时整颗不出现（分屏属于会改变版面的实验项）。
                    if (experimentalOn) {
                        WotaIconButton(
                            image = Icons.Outlined.Splitscreen,
                            description = stringResource(R.string.cam_split),
                            selected = splitOn,
                            onClick = {
                                if (splitP < 0.5f) {
                                    if (recording) lockTip() else splitOn = !splitOn
                                }
                            },
                            modifier = if (p1DefaultLayout) {
                                val at = effectiveTopActions[HudTopAction.SPLIT]?.let {
                                    pageCellOffsetPx(it, fineCellPxNow, fineOrigin)
                                } ?: HudPointPx(-9999, -9999)
                                Modifier
                                    .align(Alignment.TopStart)
                                    .offset { IntOffset(at.x, at.y) }
                                    .size(with(hudDensity) { (fineCellPxNow * 3).toDp() })
                                    .graphicsLayer { alpha = (1f - railSpinOutP).coerceIn(0f, 1f) }
                            } else {
                                Modifier
                                    .align(Alignment.TopEnd)
                                    // 让到齿轮左侧：右缘按「设计留白 + 齿轮宽 + 同排间距」退，令牌全部来自同一套
                                    // （HudEdgePad/TopRowGap 是 HudTopChrome 那排自己的令牌，不新造间距数字）
                                    .padding(end = HudEdgePad + WotaHit.iconButton + TopRowGap, top = TopTopPad)
                            }
                        )
                    }
                    // 站位指示线圆钮（2026-10-27 二轮定版）：分屏钮**左侧**、同款圆形（同一
                    // size/glyph 令牌）。点按 = 开/关**透明浮层控件**（+/线数/- 与滑杆）；
                    // 长按 = 选色弹窗。线的显隐只由线数驱动（0 = 关）——浮层被误点关闭
                    // （点外部）不会连累线消失。与分屏的录制锁不同：站位线是 View 叠加层
                    // 不进成片，**录制中照常可用**。
                    WotaIconButton(
                        image = Icons.Outlined.ViewWeek,
                        description = stringResource(R.string.cam_marker),
                        selected = markerControlsOpen || markerColorPop,
                        onClick = {
                            if (splitP < 0.5f) {
                                // 两个浮层互斥：点圆钮只翻控件层，顺手收掉选色窗与 AI 站位窗；记录开窗时刻防同一点击误关
                                val next = !markerControlsOpen
                                markerControlsOpen = next
                                if (next) {
                                    markerOpenedAtMs = SystemClock.uptimeMillis()
                                    markerColorPop = false
                                    stanceControlsOpen = false
                                    pop = null
                                }
                                Log.i(TAG_UI, "marker 控件层 toggle open=$markerControlsOpen")
                            }
                        },
                        onLongClick = {
                            if (splitP < 0.5f) {
                                markerColorPop = true
                                markerColorOpenedAtMs = SystemClock.uptimeMillis()
                                markerControlsOpen = false
                                stanceControlsOpen = false
                                pop = null
                            }
                        },
                        modifier = if (p1DefaultLayout) {
                            val at = effectiveTopActions[HudTopAction.MARKER]?.let {
                                pageCellOffsetPx(it, fineCellPxNow, fineOrigin)
                            } ?: HudPointPx(-9999, -9999)
                            Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(at.x, at.y) }
                                .size(with(hudDensity) { (fineCellPxNow * 3).toDp() })
                                .graphicsLayer { alpha = (1f - railSpinOutP).coerceIn(0f, 1f) }
                                .onGloballyPositioned {
                                    val r = it.boundsInWindow()
                                    if (splitP < 0.5f && markerAnchorRect != r) markerAnchorRect = r
                                }
                        } else {
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(
                                    end = HudEdgePad + (WotaHit.iconButton + TopRowGap) * 2,
                                    top = TopTopPad
                                )
                                // 锚点实测（含分屏缩放等变换）：浮层按这枚矩形贴到圆钮正下方
                                .onGloballyPositioned {
                                    val r = it.boundsInWindow()
                                    if (splitP < 0.5f && markerAnchorRect != r) markerAnchorRect = r
                                }
                        }
                    )
                    // 选择技圆钮：水平俯仰仪与 AI 站位提示之间（可进细网格编辑，选技数量 > 0 时显示角标）
                    Box(
                        modifier = if (p1DefaultLayout) {
                            val at = effectiveTopActions[HudTopAction.SKILL]?.let {
                                pageCellOffsetPx(it, fineCellPxNow, fineOrigin)
                            } ?: HudPointPx(-9999, -9999)
                            Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(at.x, at.y) }
                                .size(with(hudDensity) { (fineCellPxNow * 3).toDp() })
                                .graphicsLayer { alpha = (1f - railSpinOutP).coerceIn(0f, 1f) }
                        } else {
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(
                                    end = HudEdgePad + (WotaHit.iconButton + TopRowGap) * 4,
                                    top = TopTopPad
                                )
                                .size(WotaHit.iconButton)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        WotaIconButton(
                            image = Icons.Default.List,
                            description = stringResource(R.string.skill_picker_entry),
                            selected = skillPickerOpen || skillSelectedCount > 0,
                            onClick = {
                                if (splitP < 0.5f) {
                                    skillPickerOpen = true
                                    markerControlsOpen = false
                                    markerColorPop = false
                                    stanceControlsOpen = false
                                    pop = null
                                }
                            }
                        )
                        if (skillSelectedCount > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-1).dp, y = 1.dp)
                                    .heightIn(min = 14.dp)
                                    .widthIn(min = 14.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2563EB))
                                    .border(0.75.dp, Color(0xFF93C5FD), CircleShape)
                                    .padding(horizontal = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (skillSelectedCount > 99) "99+" else skillSelectedCount.toString(),
                                    style = TextStyle(fontSize = 8.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    // 站位提示圆钮（方案 32 M3b）：站位线钮**左侧**（padding 系数 *3）、同款
                    // 圆形（同一 size/glyph 令牌）。点按 = 开/关高透光学玻璃浮层（StancePopupContent）。
                    // 叠加/播报不进成片，且录制开始会自动关闭功能（§5.1）。
                    WotaIconButton(
                        image = Icons.Outlined.Accessibility,
                        description = "站位提示",
                        selected = stanceControlsOpen,
                        onClick = {
                            if (splitP < 0.5f) {
                                val next = !stanceControlsOpen
                                stanceControlsOpen = next
                                if (next) {
                                    stanceOpenedAtMs = SystemClock.uptimeMillis()
                                    markerControlsOpen = false
                                    markerColorPop = false
                                    pop = null
                                }
                            }
                        },
                        modifier = if (p1DefaultLayout) {
                            val at = effectiveTopActions[HudTopAction.STANCE]?.let {
                                pageCellOffsetPx(it, fineCellPxNow, fineOrigin)
                            } ?: HudPointPx(-9999, -9999)
                            Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(at.x, at.y) }
                                .size(with(hudDensity) { (fineCellPxNow * 3).toDp() })
                                .graphicsLayer { alpha = (1f - railSpinOutP).coerceIn(0f, 1f) }
                                .onGloballyPositioned {
                                    val r = it.boundsInWindow()
                                    if (splitP < 0.5f && stanceAnchorRect != r) stanceAnchorRect = r
                                }
                        } else {
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(
                                    end = HudEdgePad + (WotaHit.iconButton + TopRowGap) * 3,
                                    top = TopTopPad
                                )
                                .onGloballyPositioned {
                                    val r = it.boundsInWindow()
                                    if (splitP < 0.5f && stanceAnchorRect != r) stanceAnchorRect = r
                                }
                        }
                    )
                    // Y55：浮层**内容**实测宽上限（不是只钳滑杆）。右缘目标 = 锚点右缘与右 Dock 槽
                    // 左缘取小（与 [MarkerPopupPosition] 同源），再让出左缘最小边距：内容宽不超
                    // 该值时，左缘钳制与右缘目标才同时成立。锚点落点不动，只是内容变窄——控件层
                    // 与选色层用 FlowRow 换行/折行，站位面板按宽收缩，窄窗下依然可用。
                    val stancePopupMaxWidth = remember(stanceAnchorRect, rightDockSlotRect, hudDensity) {
                        popupContentMaxWidthOf(
                            anchor = stanceAnchorRect,
                            rightKeepOutPx = rightDockSlotRect?.left?.roundToInt(),
                            density = hudDensity,
                            fallback = 304.dp
                        )
                    }
                    val markerRightKeepOutPx = remember(rightDockSlotRect, attitudeCardRect, markerAnchorRect) {
                        // 俯仰仪默认在顶栏与 AI 站位提示同行，不与下方弹出的站位线浮层纵向相交；
                        // 仅当用户手动将俯仰仪拖到顶栏按钮下方纵带时，才纳入右侧保留区避让。
                        val attitudeBelowTopRow = attitudeCardRect != null &&
                            (markerAnchorRect == null || attitudeCardRect!!.top >= markerAnchorRect!!.bottom)
                        listOfNotNull(
                            rightDockSlotRect?.left,
                            if (attitudeBelowTopRow) attitudeCardRect?.left else null
                        ).minOrNull()?.roundToInt()
                    }
                    val markerPopupMaxWidth = remember(markerAnchorRect, rightDockSlotRect, attitudeCardRect, hudDensity) {
                        popupContentMaxWidthOf(
                            anchor = markerAnchorRect,
                            rightKeepOutPx = markerRightKeepOutPx,
                            density = hudDensity,
                            fallback = 256.dp
                        )
                    }
                    if (stanceControlsOpen) {
                        // 按 AI 站位弹窗自身最终落点矩形独立采样背景亮度（非按钮锚点）
                        var stancePopupRect by remember { mutableStateOf<Rect?>(null) }
                        val stancePopupBright = rememberLocalHudBright(stancePopupRect)
                        Popup(
                            popupPositionProvider = MarkerPopupPosition(
                                anchor = stanceAnchorRect,
                                rightKeepOutPx = rightDockSlotRect?.left?.roundToInt(),
                                gapPx = with(hudDensity) { WotaSpace.xs.roundToPx() },
                                marginPx = with(hudDensity) { HudEdgePad.roundToPx() },
                                onPlaced = { r -> if (stancePopupRect != r) stancePopupRect = r }
                            ),
                            onDismissRequest = {
                                if (SystemClock.uptimeMillis() - stanceOpenedAtMs >= 260L) {
                                    stanceControlsOpen = false
                                }
                            },
                            properties = PopupProperties(focusable = true)
                        ) {
                            CompositionLocalProvider(
                                LocalHudLumaSource provides hudLumaSource,
                                LocalHudPreviewRect provides previewContentRect,
                                LocalHudBright provides stancePopupBright,
                                LocalHudPopupAdaptive provides true
                            ) {
                                stance.ControlsPopup(
                                    gpuAllowed = renderMode == RenderMode.GPU,
                                    modifier = Modifier.widthIn(max = stancePopupMaxWidth),
                                    onDismiss = { stanceControlsOpen = false }
                                )
                            }
                        }
                    }
                    val pickMarkerColor: (MarkerLineColor) -> Unit = { c ->
                        params.markerColor.value = c
                        persist.flush()
                    }
                    if (markerControlsOpen) {
                        // 按站位线控件浮层自身最终落点矩形独立采样背景亮度（非按钮锚点）
                        var markerControlsPopupRect by remember { mutableStateOf<Rect?>(null) }
                        val markerBright = rememberLocalHudBright(markerControlsPopupRect)
                        Popup(
                            popupPositionProvider = MarkerPopupPosition(
                                anchor = markerAnchorRect,
                                rightKeepOutPx = markerRightKeepOutPx,
                                gapPx = with(hudDensity) { WotaSpace.xs.roundToPx() },
                                marginPx = with(hudDensity) { HudEdgePad.roundToPx() },
                                onPlaced = { r -> if (markerControlsPopupRect != r) markerControlsPopupRect = r }
                            ),
                            onDismissRequest = {
                                if (SystemClock.uptimeMillis() - markerOpenedAtMs >= 260L) {
                                    markerControlsOpen = false
                                    Log.i(TAG_UI, "marker 控件层 dismiss(点外部/失焦)")
                                }
                            },
                            properties = PopupProperties(focusable = true)
                        ) {
                            DisposableEffect(Unit) {
                                Log.i(TAG_UI, "marker 控件层 compose")
                                onDispose { Log.i(TAG_UI, "marker 控件层 dispose") }
                            }
                            val markerMtn = LocalMotion.current
                            val markerAppear = remember { Animatable(0f) }
                            LaunchedEffect(Unit) { markerAppear.animateTo(1f, markerMtn.float) }
                            val markerCountPop = remember { Animatable(1f) }
                            var markerCountFirst by remember { mutableStateOf(true) }
                            LaunchedEffect(markerCount) {
                                if (markerCountFirst) markerCountFirst = false
                                else { markerCountPop.snapTo(1.18f); markerCountPop.animateTo(1f, markerMtn.float) }
                            }
                            CompositionLocalProvider(
                                LocalHudLumaSource provides hudLumaSource,
                                LocalHudPreviewRect provides previewContentRect,
                                LocalHudBright provides markerBright,
                                LocalHudPopupAdaptive provides true
                            ) {
                                com.wotagei.cam.ui.design.GlassSurface(
                                    modifier = Modifier
                                        .widthIn(max = markerPopupMaxWidth)
                                        .graphicsLayer {
                                            alpha = markerAppear.value
                                            scaleX = 0.94f + 0.06f * markerAppear.value
                                            scaleY = 0.94f + 0.06f * markerAppear.value
                                        },
                                    tier = WotaGlass.regular,
                                    corner = WotaShape.sheet,
                                    cornerOverride = 18.dp,
                                    tint = if (markerBright) Color(0xFF070A0F) else Color(0xFF0A0D14),
                                    alphaOverride = HudAdaptive.popupGlassAlpha(
                                        markerBright,
                                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                                    ),
                                    borderAlphaOverride = HudAdaptive.popupBorderAlpha(markerBright)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = markerPopupMaxWidth)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.widthIn(max = minOf(220.dp, markerPopupMaxWidth)).fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.cam_marker),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.3.sp
                                                ),
                                                color = Color(0xFFF8FAFC),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Box(
                                                Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF0A0E17).copy(alpha = 0.52f))
                                                    .border(0.5.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (markerCount > 0) "${markerCount}条" else "关",
                                                    style = WotaType.mono.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                                                    color = Color(0xFF93C5FD),
                                                    maxLines = 1
                                                )
                                            }
                                            Box(
                                                Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                                    .clickable { markerControlsOpen = false },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = stringResource(R.string.close),
                                                    tint = Color.White.copy(alpha = 0.80f),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            Modifier
                                                .widthIn(max = minOf(220.dp, markerPopupMaxWidth))
                                                .fillMaxWidth()
                                                .height(0.5.dp)
                                                .background(
                                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                        0.0f to Color.Transparent,
                                                        0.12f to Color.White.copy(alpha = 0.16f),
                                                        0.88f to Color.White.copy(alpha = 0.16f),
                                                        1.0f to Color.Transparent
                                                    )
                                                )
                                        )
                                        // +/线数/-：居中 FlowRow，窄窗自动换行不越界
                                        FlowRow(
                                            verticalArrangement = Arrangement.spacedBy(WotaSpace.xs),
                                            horizontalArrangement = Arrangement.spacedBy(
                                                WotaSpace.m,
                                                Alignment.CenterHorizontally
                                            )
                                        ) {
                                            MarkerClusterButton(
                                                image = Icons.Outlined.Remove,
                                                description = stringResource(R.string.cam_marker_remove),
                                                bright = false,
                                                onClick = {
                                                    params.markerCount.value =
                                                        MarkerLines.clampCount(markerCount - 1)
                                                }
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .height(MarkerClusterButtonSize)
                                                    .padding(horizontal = WotaSpace.s),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = markerCount.toString(),
                                                    style = WotaType.mono.copy(
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = Color(0xFFF8FAFC),
                                                    modifier = Modifier.graphicsLayer {
                                                        scaleX = markerCountPop.value
                                                        scaleY = markerCountPop.value
                                                    }
                                                )
                                            }
                                            MarkerClusterButton(
                                                image = Icons.Outlined.Add,
                                                description = stringResource(R.string.cam_marker_add),
                                                bright = false,
                                                onClick = {
                                                    params.markerCount.value =
                                                        MarkerLines.clampCount(markerCount + 1)
                                                }
                                            )
                                        }
                                        Row(
                                            Modifier
                                                .widthIn(max = minOf(220.dp, markerPopupMaxWidth))
                                                .fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val emberEnabled = isEmberSliderEnabled()
                                            if (emberEnabled) {
                                                val (emberState, emberInteraction) = rememberEmberSliderInteraction(enabled = true)
                                                Box(
                                                    Modifier
                                                        .weight(1f)
                                                        .height(34.dp)
                                                        .observeEmberDragPointer(enabled = true, state = emberState),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val fraction = (
                                                        (markerSpread - MarkerLines.MIN_SPREAD) /
                                                            (MarkerLines.MAX_SPREAD - MarkerLines.MIN_SPREAD)
                                                        ).coerceIn(0f, 1f)
                                                    Canvas(
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .height(34.dp)
                                                    ) {
                                                        val inset = 7.dp.toPx()
                                                        val startX = inset
                                                        val endX = (size.width - inset).coerceAtLeast(startX)
                                                        val thumbX = startX + (endX - startX) * fraction
                                                        drawEmberTrackAndThumb(
                                                            startX = startX,
                                                            endX = endX,
                                                            thumbX = thumbX,
                                                            cy = size.height / 2f,
                                                            trackHeightPx = 3.5.dp.toPx(),
                                                            thumbRadiusPx = 6.dp.toPx(),
                                                            idleTrackColor = Color.White.copy(alpha = 0.24f),
                                                            activeEnabled = true,
                                                            heat = emberState.heat,
                                                            phase = emberState.phase,
                                                            dragDir = emberState.dragDir,
                                                            thumbStyle = EmberThumbStyle.LIQUID_PEARL,
                                                            tailEnergy = emberState.tailEnergy,
                                                            tailDir = emberState.tailDir
                                                        )
                                                    }
                                                    Slider(
                                                        value = markerSpread,
                                                        onValueChange = {
                                                            val clamped = MarkerLines.clampSpread(it)
                                                            val span = MarkerLines.MAX_SPREAD - MarkerLines.MIN_SPREAD
                                                            if (span > 0f) {
                                                                emberState.onValueChanged((clamped - MarkerLines.MIN_SPREAD) / span)
                                                            }
                                                            params.markerSpread.value = clamped
                                                        },
                                                        onValueChangeFinished = {
                                                            emberState.onDragEnd()
                                                            persist.flush()
                                                        },
                                                        interactionSource = emberInteraction,
                                                        valueRange = MarkerLines.MIN_SPREAD..MarkerLines.MAX_SPREAD,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(34.dp),
                                                        colors = SliderDefaults.colors(
                                                            thumbColor = Color.Transparent,
                                                            activeTrackColor = Color.Transparent,
                                                            inactiveTrackColor = Color.Transparent,
                                                            activeTickColor = Color.Transparent,
                                                            inactiveTickColor = Color.Transparent,
                                                            disabledThumbColor = Color.Transparent,
                                                            disabledActiveTrackColor = Color.Transparent,
                                                            disabledInactiveTrackColor = Color.Transparent,
                                                            disabledActiveTickColor = Color.Transparent,
                                                            disabledInactiveTickColor = Color.Transparent
                                                        ),
                                                        thumb = { Box(Modifier.size(12.dp)) },
                                                        track = { Box(Modifier.fillMaxWidth().height(34.dp)) }
                                                    )
                                                }
                                            } else {
                                                // 无动画模式：恢复原版 Material3 间距滑块
                                                Slider(
                                                    value = markerSpread,
                                                    onValueChange = {
                                                        params.markerSpread.value = MarkerLines.clampSpread(it)
                                                    },
                                                    onValueChangeFinished = { persist.flush() },
                                                    valueRange = MarkerLines.MIN_SPREAD..MarkerLines.MAX_SPREAD,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Text(
                                                text = stringResource(R.string.marker_spread),
                                                style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
                                                color = Color(0xFFCBD5E1),
                                                maxLines = 1,
                                                modifier = Modifier.padding(start = 6.dp)
                                            )
                                        }
                                        Text(
                                            text = stringResource(
                                                R.string.marker_spread_note,
                                                String.format(Locale.US, "%.2f", markerSpread),
                                                String.format(Locale.US, "%.2f", MarkerLines.MIN_SPREAD),
                                                String.format(Locale.US, "%.2f", MarkerLines.MAX_SPREAD)
                                            ),
                                            style = TextStyle(fontSize = 9.5.sp, lineHeight = 13.sp),
                                            color = Color(0xFF94A3B8),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // 快捷选色条：无需记长按手势也能在站位线弹窗里一键切换线色
                                        Row(
                                            modifier = Modifier
                                                .widthIn(max = minOf(220.dp, markerPopupMaxWidth))
                                                .fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            MarkerLineColor.ALL.forEach { c ->
                                                val selected = c == markerColor
                                                Box(
                                                    Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .then(
                                                            if (selected) Modifier.border(1.5.dp, Color.White, CircleShape)
                                                            else Modifier
                                                        )
                                                        .clickable {
                                                            pickMarkerColor(c)
                                                        }
                                                        .semantics {
                                                            contentDescription = context.getString(c.labelRes)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(c.argb.toULong() shl 32))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (markerColorPop) {
                        // 按站位线选色窗自身最终落点矩形独立采样背景亮度（非按钮锚点）
                        var markerColorPopupRect by remember { mutableStateOf<Rect?>(null) }
                        val markerColorBright = rememberLocalHudBright(markerColorPopupRect)
                        Popup(
                            popupPositionProvider = MarkerPopupPosition(
                                anchor = markerAnchorRect,
                                rightKeepOutPx = markerRightKeepOutPx,
                                gapPx = with(hudDensity) { WotaSpace.xs.roundToPx() },
                                marginPx = with(hudDensity) { HudEdgePad.roundToPx() },
                                onPlaced = { r -> if (markerColorPopupRect != r) markerColorPopupRect = r }
                            ),
                            onDismissRequest = {
                                if (SystemClock.uptimeMillis() - markerColorOpenedAtMs >= 260L) {
                                    markerColorPop = false
                                }
                            },
                            properties = PopupProperties(focusable = true)
                        ) {
                            CompositionLocalProvider(
                                LocalHudLumaSource provides hudLumaSource,
                                LocalHudPreviewRect provides previewContentRect,
                                LocalHudBright provides markerColorBright,
                                LocalHudPopupAdaptive provides true
                            ) {
                            com.wotagei.cam.ui.design.GlassSurface(
                                modifier = Modifier.widthIn(max = markerPopupMaxWidth),
                                tier = WotaGlass.regular,
                                corner = WotaShape.sheet,
                                cornerOverride = 18.dp,
                                tint = if (markerColorBright) Color(0xFF070A0F) else Color(0xFF0A0D14),
                                alphaOverride = HudAdaptive.popupGlassAlpha(
                                    markerColorBright,
                                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                                ),
                                borderAlphaOverride = HudAdaptive.popupBorderAlpha(markerColorBright)
                            ) {
                                FlowRow(
                                    Modifier
                                        .widthIn(max = markerPopupMaxWidth)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        2.dp,
                                        Alignment.CenterHorizontally
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    // 封顶紧凑宽度（与主弹窗 ~248dp 同宽齐整，避免 fillMaxWidth 被 markerPopupMaxWidth 撑成横贯大半屏的歪长条）
                                    val colorContentW = minOf(216.dp, (markerPopupMaxWidth - 28.dp).coerceAtLeast(132.dp))
                                    Column(
                                        Modifier
                                            .width(colorContentW)
                                            .padding(horizontal = 2.dp, vertical = 1.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.marker_color_panel_title),
                                                style = TextStyle(
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.3.sp
                                                ),
                                                color = Color(0xFFF8FAFC),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(
                                                Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF0A0E17).copy(alpha = 0.52f))
                                                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(markerColor.argb.toULong() shl 32))
                                                )
                                                Text(
                                                    text = stringResource(markerColor.labelRes),
                                                    style = WotaType.mono.copy(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                                                    color = Color(0xFFE2E8F0),
                                                    maxLines = 1
                                                )
                                            }
                                            Box(
                                                Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                                    .clickable { markerColorPop = false },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = stringResource(R.string.close),
                                                    tint = Color.White.copy(alpha = 0.80f),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(0.5.dp)
                                                .background(
                                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                        0.0f to Color.Transparent,
                                                        0.12f to Color.White.copy(alpha = 0.16f),
                                                        0.88f to Color.White.copy(alpha = 0.16f),
                                                        1.0f to Color.Transparent
                                                    )
                                                )
                                        )
                                        // 3 列 × 2 行居中对称色块矩阵（窄窗自动折为 2×3 且保持居中不偏歪）
                                        FlowRow(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            MarkerLineColor.ALL.forEach { c ->
                                                val selected = c == markerColor
                                                val cellShape = RoundedCornerShape(10.dp)
                                                Column(
                                                    Modifier
                                                        .width(64.dp)
                                                        .clip(cellShape)
                                                        .background(
                                                            if (selected) Color.White.copy(alpha = 0.10f)
                                                            else Color.Transparent
                                                        )
                                                        .border(
                                                            0.6.dp,
                                                            if (selected) Color.White.copy(alpha = 0.36f)
                                                            else Color.Transparent,
                                                            cellShape
                                                        )
                                                        .clickable {
                                                            pickMarkerColor(c)
                                                            markerColorPop = false
                                                        }
                                                        .padding(vertical = 5.dp)
                                                        .semantics {
                                                            contentDescription = context.getString(c.labelRes)
                                                        },
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Box(
                                                        Modifier
                                                            .size(28.dp)
                                                            .then(
                                                                if (selected) Modifier.border(
                                                                    1.6.dp, Color.White, CircleShape
                                                                ) else Modifier
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Box(
                                                            Modifier
                                                                .size(20.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(c.argb.toULong() shl 32))
                                                        )
                                                    }
                                                    Text(
                                                        text = stringResource(c.labelRes),
                                                        style = TextStyle(
                                                            fontSize = 10.sp,
                                                            lineHeight = 13.sp,
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        color = if (selected) Color(0xFFF8FAFC) else Color(0xFFCBD5E1),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                    // 弹窗/浮层打开时，四周 HUD（左右轨、右上俯仰仪、底 Dock、右下参数读数）统一向边缘平滑收起，
                    // 彻底避免弹窗与底 Dock / 右下读数 / 俯仰仪重叠冲突；关闭时丝滑弹回。
                    val dockSlideMotion = LocalMotion.current
                    val docksOut = sheet != Sheet.NONE || pop != null
                    val hudOut = docksOut || stanceControlsOpen
                    val dockSlide = remember { Animatable(0f) }
                    LaunchedEffect(hudOut) {
                        val target = if (hudOut) 1f else 0f
                        if (dockSlide.value != target) dockSlide.animateTo(target, dockSlideMotion.float)
                    }
                    val hudEdgePadPx = with(hudDensity) { HudEdgePad.toPx() }
                    val hudRootView = LocalView.current.rootView
                    // #73 取证钩子生效时的标识：顶栏正中一枚胶囊，写明钉住的进度与时长倍率。
                    // 钩子关着（release / debug / 没带 adb extra）时它**根本不组合**，所以截图里看见它
                    // 就等于这张是钩子态，不会把钉住的中间帧当成正常渲染写进验收结论。
                    // 位置只吃 safeDrawingPadding()（贴边避让交系统），不写任何方向常量。
                    MergeDebugBadge(Modifier.align(Alignment.TopCenter).padding(top = WotaSpace.xs))
                    // #84 霜探针：debugHook 变体 + adb extra 才组合（见 FrostProbe 的类注释）。
                    // 挂 TopStart：默认横屏下左上角不与顶栏（居中）或左 Dock（中段）相压；只画不收指
                    FrostProbeOverlay(glEngine, Modifier.align(Alignment.TopStart))
                    // B12 重组测量：debugHook/probe 变体 + adb extra 才组合（见 HudRecompProbe 的类注释）。
                    // 让在霜探针读数下方，避免同角叠放互挡；偏移是探针专用常量，不进布局账。
                    // 外层编译期常量：debug/release 整段被折叠掉，连 mountEnabled 的状态读都不发生。
                    if (BuildConfig.HUD_RECOMP_PROBE) {
                        HudRecompProbeOverlay(
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(top = HUD_RECOMP_PROBE_TOP_DP.dp)
                        )
                    }
                    // 顶栏胶囊组（可拖动）：录制计时/状态那颗 + 画幅 | 容量
                    // 不进 sheet 互斥那一道门：抽取前的 TopBar 是整条顶栏（胶囊组 + 设置入口 + 告警条），
                    // 门只夹住四周一圈控件，顶栏恒组合。曲线面板开着又在录的时候，计时那颗是唯一的"还在录"
                    // 凭证，跟着四周一起收掉就等于把录制指示藏了，所以这里与 [HudTopChrome] 同进同出。
                    // 宽度上限补回抽取前那条 fillMaxWidth Row 给的硬约束（见 topBarMaxWidthDp）：胶囊组一旦
                    // 脱离那行 Row 就没有布局兜底了，字宽估算是纯算术，估算偏了只会从右缘溢出去。
                    // 顶栏左读数紧贴屏幕上方并与右上 4 钮顶部齐平（手机短屏 8dp，平板大屏 18dp），
                    // 彻底消除录制页上方大片空余。
                    val pagePinned = hudLayout.pageCells.filterKeys { it in visibleEntries }
                    val containerVisible = visibleEntries - pagePinned.keys
                    val containerGridPlan = gridPlan.copy(visible = containerVisible)
                    val unifiedRailSpec = com.wotagei.cam.ui.design.HudRailSpec.unifiedFor(p1TallScreen)
                    val unifiedReadoutSpec = com.wotagei.cam.ui.design.HudReadoutSpec.unifiedFor(p1TallScreen)
                    val railSpinShiftPx = with(hudDensity) { 64.dp.toPx() }

                    if (p1DefaultLayout) {
                        // ---- 全控件独立解耦 GCD 细网格层（默认态与自定义态 100% 与编辑页同源）：
                        // 拖动任意 1 颗控件后，其余所有控件坐标纹丝不动，零自动填补、零连坐位移。

                        // 录制中保留顶栏 `● REC + 计时` 状态条（常态不占位，与独立细网格画幅/容量解耦共存）
                        if (splitP < 0.99f) {
                            HudZoneBox(
                                zone = HudZone.TOP,
                                placement = placementOf(HudZone.TOP),
                                area = baseArea,
                                modifier = Modifier
                                    .widthIn(max = topBarMaxWidthDp)
                                    .padding(start = if (p1TallScreen) 16.dp else 14.dp)
                                    .graphicsLayer {
                                        val base = if (recording) 1f else (1f - dockSlide.value).coerceIn(0f, 1f)
                                        alpha = (base * (1f - railSpinOutP).coerceIn(0f, 1f)).coerceIn(0f, 1f)
                                    },
                                nativeTopMinDp = if (p1TallScreen) 18 else 10,
                                onCardRect = { putCardRect(HudZone.TOP, it) }
                            ) {
                                HudTopZone(emptyList(), hudCtx)
                            }
                        }

                        // 底部居中快门 Dock（细网格同源定位 + 旋转 + 镜头脱离/吸附）
                        if (sheet == Sheet.NONE && splitP < 0.99f) {
                            val dockBoxW = with(hudDensity) { (dockSpanNow.cols * fineCellPxNow).toDp() }
                            val dockBoxH = with(hudDensity) { (dockSpanNow.rows * fineCellPxNow).toDp() }
                            val canDockDrag = hudLayout.dockPageCellOf() == null && hudLayout.dockRotationDeg == 0
                            Box(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .offset { IntOffset(dockBlockAt.x, dockBlockAt.y) }
                                    .size(dockBoxW, dockBoxH)
                                    .graphicsLayer {
                                        val s = dockSlide.value
                                        if (canDockDrag && dockDragging) {
                                            translationY = dockShiftPx
                                        } else if (s > 0f) {
                                            val top = (zoneRects[HudZone.BOTTOM] ?: IntRect.Zero).top
                                            val dist = if (top > 0) (hudRootView.height - top).coerceAtLeast(0) else hudRootView.height / 3
                                            translationY = s * (dist + hudEdgePadPx)
                                        }
                                        alpha = ((1f - railSpinOutP).coerceIn(0f, 1f) * (1f - s).coerceIn(0f, 1f)).coerceIn(0f, 1f)
                                    }
                                    .onGloballyPositioned {
                                        val b = it.boundsInWindow()
                                        putCardRect(
                                            HudZone.BOTTOM,
                                            IntRect(
                                                b.left.roundToInt(),
                                                b.top.roundToInt(),
                                                b.right.roundToInt(),
                                                b.bottom.roundToInt()
                                            )
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                HudBottomZone(
                                    showLens = showLensInBottomDock,
                                    ctx = hudCtx,
                                    drag = if (canDockDrag) dockDrag else null,
                                    frostVisible = !docksOut,
                                    rotationDeg = hudLayout.dockRotationDeg
                                )
                            }
                        }

                        // 全站所有独立解耦控件按 GCD 细网格精确落位
                        CompositionLocalProvider(
                            com.wotagei.cam.ui.design.LocalHudRailSpec provides unifiedRailSpec,
                            com.wotagei.cam.ui.design.LocalHudReadoutSpec provides unifiedReadoutSpec
                        ) {
                            val fineRightKeepOutEntries: Set<HudEntry> = if (splitP >= 0.99f) emptySet() else buildSet {
                                for ((entry, pageCell) in effectiveFineCells) {
                                    if (entry !in fineVisibleEntries || pageCell.isDefault) continue
                                    val pill = entry.pill ?: continue
                                    if (pill !in SPLIT_RAIL_PILLS) continue
                                    val span = finePageSpanOf(entry, p1TallScreen)
                                    val onLeftHalf = pageCell.col * 2 + span.cols < fineBox.cols
                                    if (!onLeftHalf && pageCell.col >= fineBox.cols - 4) add(entry)
                                }
                            }
                            fineRightRailLefts.keys.retainAll(fineRightKeepOutEntries)
                            effectiveFineCells.forEach { (entry, pageCell) ->
                                if (entry !in fineVisibleEntries || pageCell.isDefault) return@forEach
                                if (splitP >= 0.99f) return@forEach
                                val pill = entry.pill
                                val isTopInfo = pill == CamPill.SIZE || pill == CamPill.STORAGE
                                val isLevel = pill == CamPill.LEVEL
                                val isRailTool = pill != null && pill in SPLIT_RAIL_PILLS
                                // 非顶栏/非轨道项在曲线面板打开时隐藏
                                if (!isTopInfo && !isRailTool && !isLevel && sheet != Sheet.NONE) return@forEach

                                val at = pageCellOffsetPx(pageCell, fineCellPxNow, fineOrigin)
                                val span = finePageSpanOf(entry, p1TallScreen)
                                val boxW = with(hudDensity) { (span.cols * fineCellPxNow).toDp() }
                                val boxH = with(hudDensity) { (span.rows * fineCellPxNow).toDp() }
                                val isLeftAligned = entry.kind == HudEntryKind.READOUT || isTopInfo
                                val boxAlignment = if (isLeftAligned) Alignment.CenterStart else Alignment.Center
                                val onLeftHalf = pageCell.col * 2 + span.cols < fineBox.cols
                                val slideDistPx = with(hudDensity) { 96.dp.toPx() }
                                val spinHide = (1f - railSpinOutP).coerceIn(0f, 1f)

                                Box(
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .then(if (isLevel) Modifier.zIndex(2f) else Modifier)
                                        .offset { IntOffset(at.x, at.y) }
                                        .size(boxW, boxH)
                                        .then(
                                            if (isRailTool && !onLeftHalf && pageCell.col >= fineBox.cols - 4) {
                                                Modifier.onGloballyPositioned {
                                                    if (splitP < 0.5f) {
                                                        val left = it.boundsInWindow().left
                                                        if (fineRightRailLefts[entry] != left) {
                                                            fineRightRailLefts[entry] = left
                                                            val minLeft = fineRightRailLefts.values.minOrNull()
                                                            if (minLeft != null) {
                                                                val cur = rightDockSlotRect
                                                                if (cur == null || kotlin.math.abs(cur.left - minLeft) >= 0.5f) {
                                                                    rightDockSlotRect = Rect(minLeft, 0f, minLeft, 0f)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .graphicsLayer {
                                            val s = dockSlide.value
                                            when {
                                                isTopInfo -> {
                                                    alpha = (if (recording) 1f else (1f - s).coerceIn(0f, 1f)) * spinHide
                                                }
                                                isRailTool -> {
                                                    val slideX = if (onLeftHalf) -s * slideDistPx else s * slideDistPx
                                                    translationX = slideX
                                                    rotationZ = 90f * railSpinOutP
                                                    // 与中线分栏一致：左半屏控件向上旋入上栏，右半屏控件向下旋入下栏
                                                    translationY = (if (onLeftHalf) -railSpinShiftPx else railSpinShiftPx) * railSpinOutP
                                                    alpha = ((1f - s) * spinHide).coerceIn(0f, 1f)
                                                }
                                                isLevel -> {
                                                    if (pageCell.row <= 2) {
                                                        translationY = -s * slideDistPx * 0.5f
                                                    } else {
                                                        translationX = (if (onLeftHalf) -s else s) * slideDistPx
                                                    }
                                                    alpha = ((1f - s) * spinHide).coerceIn(0f, 1f)
                                                }
                                                entry.kind == HudEntryKind.READOUT -> {
                                                    translationY = s * slideDistPx
                                                    alpha = ((1f - s) * spinHide).coerceIn(0f, 1f)
                                                }
                                                else -> {
                                                    translationX = (if (onLeftHalf) -s else s) * slideDistPx
                                                    alpha = ((1f - s) * spinHide).coerceIn(0f, 1f)
                                                }
                                            }
                                        },
                                    contentAlignment = boxAlignment
                                ) {
                                    if (isLevel) {
                                        Box(
                                            Modifier
                                                .wrapContentSize(unbounded = true, align = Alignment.CenterEnd)
                                                .onGloballyPositioned {
                                                    if (splitP < 0.5f) {
                                                        val r = it.boundsInWindow()
                                                        if (r != attitudeCardRect) attitudeCardRect = r
                                                    }
                                                }
                                        ) {
                                            LiveAttitudeCard(
                                                rollFlow = level.roll,
                                                pitchFlow = level.pitch,
                                                enabled = levelEnabled,
                                                idleLowRate = uiIdleLowRate,
                                                card = true
                                            )
                                        }
                                    } else if (pill == CamPill.LENS) {
                                        val clicksOk = !docksOut && splitP < 0.35f
                                        val lensShape = RoundedCornerShape(14.dp)
                                        Column(
                                            modifier = Modifier
                                                .size(
                                                    with(hudDensity) { (fineCellPxNow * 3.5f).toDp() },
                                                    with(hudDensity) { (fineCellPxNow * 3.15f).toDp() }
                                                )
                                                .wotaGlass(
                                                    tier = WotaGlass.thin,
                                                    shape = lensShape,
                                                    tint = Color(0xFF14171D),
                                                    tintAlpha = 0.72f,
                                                    borderColor = Color.White,
                                                    borderAlpha = 0.22f
                                                )
                                                .clickable(enabled = clicksOk, onClick = hudCtx.onOpenLensPanel)
                                                .then(if (splitP < 0.5f) hudCtx.anchorOf(entry) else Modifier)
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = hudCtx.lensLabel,
                                                style = TextStyle(
                                                    fontSize = 11.sp,
                                                    lineHeight = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                            if (!hudCtx.lensSubLabel.isNullOrEmpty()) {
                                                Text(
                                                    text = hudCtx.lensSubLabel,
                                                    style = TextStyle(fontSize = 9.5.sp, lineHeight = 11.sp),
                                                    color = Color.White.copy(alpha = 0.62f),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    } else {
                                        val tier = if (entry.kind == HudEntryKind.PILL && !isTopInfo) {
                                            com.wotagei.cam.ui.design.WotaChipTier.Dock
                                        } else {
                                            chipTierFor(hudLayout.sourceZoneOf(entry))
                                        }
                                        HudEntryItem(
                                            entry = entry,
                                            ctx = hudCtx,
                                            tier = tier,
                                            clicksAccepted = !docksOut && splitP < 0.35f
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                    // ---- 历史旧版自定义容器布局兼容分支 ----
                    if (levelFromRightRail && levelEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .zIndex(2f)
                                .padding(
                                    top = TopTopPad,
                                    end = HudEdgePad + (WotaHit.iconButton + TopRowGap) * p1TopButtonCount
                                )
                                .onGloballyPositioned {
                                    val r = it.boundsInWindow()
                                    if (r != attitudeCardRect) attitudeCardRect = r
                                }
                                .graphicsLayer {
                                    val s = dockSlide.value
                                    translationY = -s * (with(hudDensity) { 48.dp.toPx() })
                                    alpha = (1f - s).coerceIn(0f, 1f)
                                }
                        ) {
                            LiveAttitudeCard(
                                rollFlow = level.roll,
                                pitchFlow = level.pitch,
                                enabled = levelEnabled,
                                idleLowRate = uiIdleLowRate,
                                card = true
                            )
                        }
                    }
                    HudZoneBox(
                        zone = HudZone.TOP,
                        placement = placementOf(HudZone.TOP),
                        area = baseArea,
                        modifier = Modifier
                            .widthIn(max = topBarMaxWidthDp)
                            .padding(start = if (p1TallScreen) 16.dp else 14.dp)
                            .graphicsLayer {
                                alpha = if (recording) 1f else (1f - dockSlide.value).coerceIn(0f, 1f)
                            },
                        nativeTopMinDp = if (p1TallScreen) 18 else 10,
                        onCardRect = { putCardRect(HudZone.TOP, it) }
                    ) {
                        HudTopZone(hudLayout.visibleOrderOf(HudZone.TOP, containerVisible), hudCtx)
                    }
                    val leftItemsResolved = if (p1LeftRailEntries != null) {
                        p1LeftRailEntries.filter { it in containerVisible }.map { HudGridItem(it, GridCell.DEFAULT) }
                    } else {
                        val p1LeftExtra = buildList {
                            if (echoEntry in containerVisible && hudLayout.sourceZoneOf(echoEntry) == HudZone.BOTTOM) add(echoEntry)
                            if (denoiseEntry in containerVisible && hudLayout.sourceZoneOf(denoiseEntry) == HudZone.BOTTOM) add(denoiseEntry)
                        }
                        val baseLeft = if (hudLayout.cellsOf(HudZone.LEFT).isEmpty()) {
                            hudLayout.visibleOrderOf(HudZone.LEFT, containerVisible).map { HudGridItem(it, GridCell.DEFAULT) }
                        } else {
                            hudLayout.gridItems(HudZone.LEFT, containerGridPlan)
                        }
                        baseLeft + p1LeftExtra.map { HudGridItem(it, GridCell.DEFAULT) }
                    }
                    val rightItemsResolved = rightRailItems.filterNot { it.entry in pagePinned }
                    val readoutItemsResolved = readoutDisplayItems.filterNot { it.entry in pagePinned }
                    val leftBandH = zoneBandHeight(HudZone.LEFT, leftRailArea)
                    val rightBandH = zoneBandHeight(HudZone.RIGHT, rightRailArea)
                    if (splitP < 0.99f) {
                        HudZoneBox(
                            zone = HudZone.LEFT,
                            placement = placementOf(HudZone.LEFT),
                            area = leftRailArea,
                            modifier = (if (p1TallScreen) Modifier.padding(start = 12.dp) else Modifier)
                                .graphicsLayer {
                                    rotationZ = 90f * railSpinOutP
                                    translationY = -railSpinShiftPx * railSpinOutP
                                    alpha = (1f - railSpinOutP).coerceIn(0f, 1f)
                                },
                            shiftXPx = { -dockSlide.value * ((zoneRects[HudZone.LEFT] ?: IntRect.Zero).right.coerceAtLeast(0) + hudEdgePadPx) },
                            nativeTopMinDp = 0,
                            onCardRect = { putCardRect(HudZone.LEFT, it) }
                        ) {
                            HudDockZone(
                                HudZone.LEFT,
                                leftItemsResolved,
                                hudCtx,
                                leftBandH,
                                hudLayout.defaultGridOf(HudZone.LEFT, gridPlan),
                                frostVisible = !docksOut,
                                overrideRailSpec = unifiedRailSpec
                            )
                        }
                        HudZoneBox(
                            zone = HudZone.RIGHT,
                            placement = placementOf(HudZone.RIGHT),
                            area = rightRailArea,
                            shiftXPx = { dockSlide.value * ((hudRootView.width - (zoneRects[HudZone.RIGHT] ?: IntRect.Zero).left.coerceAtLeast(0)) + hudEdgePadPx) },
                            nativeTopMinDp = 0,
                            modifier = (if (p1TallScreen) Modifier.padding(end = 12.dp) else Modifier)
                                .graphicsLayer {
                                    rotationZ = 90f * railSpinOutP
                                    translationY = railSpinShiftPx * railSpinOutP
                                    alpha = (1f - railSpinOutP).coerceIn(0f, 1f)
                                }
                                .onGloballyPositioned {
                                    val r = it.boundsInWindow()
                                    val cur = rightDockSlotRect
                                    if (cur == null || kotlin.math.abs(cur.left - r.left) >= 0.5f) {
                                        rightDockSlotRect = r
                                    }
                                },
                            onCardRect = { putCardRect(HudZone.RIGHT, it) }
                        ) {
                            HudDockZone(
                                HudZone.RIGHT,
                                rightItemsResolved,
                                hudCtx,
                                rightBandH,
                                hudLayout.defaultGridOf(HudZone.RIGHT, containerGridPlan),
                                frostVisible = !docksOut,
                                overrideRailSpec = unifiedRailSpec
                            )
                        }
                    }
                    if (sheet == Sheet.NONE) {
                        HudZoneBox(
                            zone = HudZone.READOUT,
                            placement = placementOf(HudZone.READOUT),
                            area = readoutArea,
                            shiftYPx = {
                                val top = (zoneRects[HudZone.READOUT] ?: IntRect.Zero).top
                                val dist = if (top > 0) (hudRootView.height - top).coerceAtLeast(0) else hudRootView.height / 3
                                dockSlide.value * (dist + hudEdgePadPx)
                            },
                            nativeTopMinDp = 0,
                            onCardRect = { putCardRect(HudZone.READOUT, it) }
                        ) {
                            val effectiveReadoutPerRow = if (p1ReadoutProfile && isLandscape && safeW >= 560) {
                                3
                            } else {
                                readoutPlan.perRow
                            }
                            HudReadoutZone(
                                readoutItemsResolved,
                                hudCtx,
                                zoneBandHeight(HudZone.READOUT, readoutArea),
                                hudLayout.defaultGridOf(HudZone.READOUT, containerGridPlan),
                                perRow = effectiveReadoutPerRow,
                                modifier = Modifier.padding(end = if (p1TallScreen) 0.dp else 56.dp)
                            )
                        }
                        HudZoneBox(
                            zone = HudZone.BOTTOM,
                            placement = placementOf(HudZone.BOTTOM),
                            area = baseArea,
                            modifier = Modifier.padding(bottom = DockP1BottomExtraPad),
                            shiftYPx = {
                                if (dockDragging) {
                                    dockShiftPx
                                } else {
                                    val top = (zoneRects[HudZone.BOTTOM] ?: IntRect.Zero).top
                                    val dist = if (top > 0) (hudRootView.height - top).coerceAtLeast(0) else hudRootView.height / 3
                                    dockSlide.value * (dist + hudEdgePadPx)
                                }
                            },
                            nativeTopMinDp = 0,
                            onCardRect = { putCardRect(HudZone.BOTTOM, it) },
                            bandExtra = { dockLeftPx ->
                                BottomBandChips(
                                    dockLeftPx = dockLeftPx,
                                    dockStripH = dockStripH,
                                    echoEntry = null,
                                    denoiseEntry = null,
                                    hudCtx = hudCtx,
                                    bitrateLabel = null,
                                    pillAnchors = pillAnchors,
                                    onBitrateClick = { hudCtx.onReadoutOpen(HudItem.BITRATE) }
                                )
                            }
                        ) {
                            HudBottomZone(
                                showLens = lensInBottomDock && lensEntry !in pagePinned,
                                ctx = hudCtx,
                                drag = dockDrag,
                                frostVisible = !docksOut
                            )
                        }
                        if (pagePinned.isNotEmpty()) {
                            val pageCellPxNow = finePageCellPx(p1TallScreen, hudDensity.density)
                            val safeHPxNow = if (safeHPx > 0) safeHPx else with(hudDensity) { safeH.dp.roundToPx() }
                            val fineOrigin = finePageGridOriginPx(safeHPxNow, with(hudDensity) { HudEdgePad.roundToPx() }, pageCellPxNow)
                            CompositionLocalProvider(
                                com.wotagei.cam.ui.design.LocalHudRailSpec provides unifiedRailSpec,
                                com.wotagei.cam.ui.design.LocalHudReadoutSpec provides unifiedReadoutSpec
                            ) {
                                pagePinned.forEach { (entry, pageCell) ->
                                    if (!pageCell.isDefault) {
                                        val at = pageCellOffsetPx(pageCell, pageCellPxNow, fineOrigin)
                                        val span = finePageSpanOf(entry, p1TallScreen)
                                        val boxW = with(hudDensity) { (span.cols * pageCellPxNow).toDp() }
                                        val boxH = with(hudDensity) { (span.rows * pageCellPxNow).toDp() }
                                        val tier = if (entry.kind == HudEntryKind.PILL &&
                                            entry.pill != CamPill.SIZE && entry.pill != CamPill.STORAGE
                                        ) {
                                            com.wotagei.cam.ui.design.WotaChipTier.Dock
                                        } else {
                                            chipTierFor(hudLayout.sourceZoneOf(entry))
                                        }
                                        Box(
                                            Modifier
                                                .align(Alignment.TopStart)
                                                .offset { IntOffset(at.x, at.y) }
                                                .size(boxW, boxH)
                                                .graphicsLayer {
                                                    alpha = (1f - dockSlide.value).coerceIn(0f, 1f)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            HudEntryItem(
                                                entry = entry,
                                                ctx = hudCtx,
                                                tier = tier,
                                                clicksAccepted = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            CurvePopup(
                params = params,
                gpuMode = renderMode == RenderMode.GPU,
                onDismiss = { sheet = Sheet.NONE },
                visible = sheet == Sheet.CURVE,
                modifier = Modifier.matchParentSize(),
                histogramProvider = { (activeSink as? GlRenderEngine)?.histogramSnapshot }
            )
            // 录制中会话会因换输出面而重建，预览瞬间回到 START，此时不能盖遮罩。
            // 遮罩本身改成淡入淡出：镜头切换 / 会话重建时它原来是「啪地盖上、啪地撤掉」，
            // 但淡入淡出只处理这层的进出，加载该多久还是多久 —— 不用动画去掩盖真实延迟
            val gateMotion = LocalMotion.current
            AnimatedVisibility(
                visible = ui.preview != PreviewStatus.ING && recStatus == RecordStatus.IDLE,
                enter = fadeIn(gateMotion.float),
                exit = fadeOut(gateMotion.float),
                modifier = Modifier.matchParentSize()
            ) {
                PreviewGate(
                    // 打开中 = 相机打开进行时（OPEN_ING）或设备健康只是会话在重建/等重开
                    //（OPEN_SUCCEED / CLOSE）：这三种都该转圈。**只有真正的失败档**
                    //（OPEN_FAILED_*）才给「重试/去设置」。2026-10-30 真机视频实锤：回场重开的
                    // ~1s 里 device 还没到 OPEN_ING（枚举能力中）或已回到 CLOSE，这行失败文案
                    // 直接把用户吓退（按返回 = 接一整段黑屏），是黑屏反馈链的起爆点。
                    // Y60：缺相机权限是确定态，直呈拒权提示——否则 CLOSE/INIT 且缺权限时
                    // 转圈盖住「去设置」入口，权限弹窗关掉后用户无路可走（判定见 previewGateOpening）。
                    opening = previewGateOpening(ui),
                    needPermission = ui.needsCameraPermission,
                    modifier = Modifier.fillMaxSize(),
                    onRetry = {
                        val missing = ctrl.missingPermissions()
                        if (missing.isNotEmpty()) permissionLauncher.launch(missing) else ctrl.restartPreview()
                    },
                    onOpenSettings = { context.openAppSettings() }
                )
            }
        }

        // 分屏模式专属：左半屏上下黑区承接全量外迁控件（顶部：1:1 状态/画幅容量 + 紧凑俯仰仪 + 4 颗顶栏钮 + 上横轨；
        // 底部：下横轨 + 紧凑镜头/录制/相册 + 1:1 横向读数条），中间为 Fit/Contain 等比居中的取景器。
        if (splitP > 0.02f) {
            val splitRails = splitHorizontalRailsByMidline(effectiveFineCells, fineBox, p1TallScreen)
            val splitLeftItems = splitRails.top.map { HudGridItem(it, GridCell.DEFAULT) }
            val splitRightItems = splitRails.bottom.map { HudGridItem(it, GridCell.DEFAULT) }
            // 分屏上下横轨紧凑光学规格：缩小高度占用，把更多垂直视野空间留给左半屏主体取景器
            val splitRailSpec = com.wotagei.cam.ui.design.HudRailSpec(
                button = 24.dp,
                icon = 12.5.dp,
                label = 7.5.sp,
                dotGap = 1.dp,
                itemGap = 6.dp,
                edgeInset = 8.dp,
                pitch = 36.dp,
                labelLineHeight = 9.sp,
            )
            val spinInP = ((splitP - 0.22f) / 0.78f).coerceIn(0f, 1f)
            val splitRailHideAlpha = if (sheet != Sheet.NONE || pop != null || stanceControlsOpen) 0f else 1f
            val splitClicksOk = splitP >= 0.5f && splitRailHideAlpha > 0.5f
            val splitChromeAlpha = spinInP * splitRailHideAlpha
            val splitReadoutItems = listOf(
                HudItem.SHUTTER, HudItem.ISO, HudItem.EV,
                HudItem.WB, HudItem.BITRATE, HudItem.FPS
            ).filter { HudEntry.of(it) in fineVisibleEntries }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
            ) {
                // 顶部黑区：1:1 清晰状态/画幅容量 + 紧凑俯仰仪 + 4 颗顶栏钮 + 上横轨
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .onSizeChanged {
                            if (it.height != splitTopChromePx) splitTopChromePx = it.height
                        }
                        .graphicsLayer { alpha = splitChromeAlpha },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // 左上 1:1 清晰状态 / 画幅与容量
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (recording || hudCtx.recStateLabel != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444))
                                    )
                                    Text(
                                        text = "${hudCtx.recStateLabel ?: "REC"} ${hudCtx.elapsedLabel}",
                                        style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFF8FAFC),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = hudCtx.sizeValueLabel ?: hudCtx.sizeLabel,
                                        style = TextStyle(fontSize = 9.5.sp, lineHeight = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFF8FAFC),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clickable(enabled = splitClicksOk, onClick = hudCtx.onSizeClick)
                                            .then(if (splitP >= 0.5f) hudCtx.anchorOf(HudEntry.of(CamPill.SIZE)) else Modifier)
                                    )
                                    Text(
                                        text = hudCtx.capacityLabel,
                                        style = TextStyle(fontSize = 8.5.sp, lineHeight = 10.5.sp),
                                        color = if (hudCtx.freeLow) WotaColor.warn else Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clickable(enabled = splitClicksOk, onClick = hudCtx.onFreeClick)
                                            .then(if (splitP >= 0.5f) hudCtx.anchorOf(HudEntry.of(CamPill.STORAGE)) else Modifier)
                                    )
                                }
                            }
                        }
                        // 紧凑俯仰仪（保留水平垂直线、圆形线与中心点，底板透明度极高）
                        if (levelEnabled) {
                            Box(
                                Modifier.size(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .wrapContentSize(unbounded = true)
                                        .graphicsLayer {
                                            scaleX = 0.64f
                                            scaleY = 0.64f
                                        }
                                ) {
                                    LiveAttitudeCard(
                                        rollFlow = level.roll,
                                        pitchFlow = level.pitch,
                                        enabled = levelEnabled,
                                        idleLowRate = uiIdleLowRate,
                                        card = true
                                    )
                                }
                            }
                        }
                        // 5 颗顶栏按钮：选择技 / AI 站位提示 / 站位线 / 分屏退出 / 设置
                        Box(contentAlignment = Alignment.Center) {
                            SplitChromeIconButton(
                                image = Icons.Default.List,
                                description = stringResource(R.string.skill_picker_entry),
                                selected = skillPickerOpen || skillSelectedCount > 0,
                                onClick = {
                                    if (splitClicksOk) {
                                        skillPickerOpen = true
                                        stanceControlsOpen = false
                                        markerControlsOpen = false
                                        markerColorPop = false
                                        pop = null
                                    }
                                }
                            )
                            if (skillSelectedCount > 0) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-1).dp, y = 1.dp)
                                        .heightIn(min = 14.dp)
                                        .widthIn(min = 14.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2563EB))
                                        .border(0.75.dp, Color(0xFF93C5FD), CircleShape)
                                        .padding(horizontal = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (skillSelectedCount > 99) "99+" else skillSelectedCount.toString(),
                                        style = TextStyle(fontSize = 8.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        SplitChromeIconButton(
                            image = Icons.Outlined.Accessibility,
                            description = "站位提示",
                            selected = stanceControlsOpen,
                            onClick = {
                                if (splitClicksOk) {
                                    val next = !stanceControlsOpen
                                    stanceControlsOpen = next
                                    if (next) {
                                        stanceOpenedAtMs = SystemClock.uptimeMillis()
                                        markerControlsOpen = false
                                        markerColorPop = false
                                        pop = null
                                    }
                                }
                            },
                            modifier = Modifier.onGloballyPositioned {
                                if (splitP >= 0.5f) {
                                    val r = it.boundsInWindow()
                                    if (stanceAnchorRect != r) stanceAnchorRect = r
                                }
                            }
                        )
                        SplitChromeIconButton(
                            image = Icons.Outlined.ViewWeek,
                            description = stringResource(R.string.cam_marker),
                            selected = markerControlsOpen || markerColorPop,
                            onClick = {
                                if (splitClicksOk) {
                                    val next = !markerControlsOpen
                                    markerControlsOpen = next
                                    if (next) {
                                        markerOpenedAtMs = SystemClock.uptimeMillis()
                                        markerColorPop = false
                                        stanceControlsOpen = false
                                        pop = null
                                    }
                                }
                            },
                            onLongClick = {
                                if (splitClicksOk) {
                                    markerColorPop = true
                                    markerColorOpenedAtMs = SystemClock.uptimeMillis()
                                    markerControlsOpen = false
                                    stanceControlsOpen = false
                                    pop = null
                                }
                            },
                            modifier = Modifier.onGloballyPositioned {
                                if (splitP >= 0.5f) {
                                    val r = it.boundsInWindow()
                                    if (markerAnchorRect != r) markerAnchorRect = r
                                }
                            }
                        )
                        SplitChromeIconButton(
                            image = Icons.Outlined.Splitscreen,
                            description = stringResource(R.string.cam_split),
                            selected = true,
                            onClick = { if (splitClicksOk) { if (recording) lockTip() else splitOn = false } }
                        )
                        SplitChromeIconButton(
                            image = Icons.Outlined.Settings,
                            description = stringResource(R.string.cam_settings),
                            selected = false,
                            onClick = { if (splitClicksOk) { if (recording) lockTip() else onOpenSettings() } }
                        )
                    }
                    HudSplitHorizontalRail(
                        zone = HudZone.LEFT,
                        items = splitLeftItems,
                        ctx = hudCtx,
                        railSpec = splitRailSpec,
                        clicksAccepted = splitClicksOk,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
                // 底部黑区：下横轨 + 紧凑镜头/录制/相册 + 1:1 横向参数读数条
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .onSizeChanged {
                            if (it.height != splitBottomChromePx) splitBottomChromePx = it.height
                        }
                        .graphicsLayer { alpha = splitChromeAlpha },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    HudSplitHorizontalRail(
                        zone = HudZone.RIGHT,
                        items = splitRightItems,
                        ctx = hudCtx,
                        railSpec = splitRailSpec,
                        clicksAccepted = splitClicksOk,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 30.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (lensEntry in visibleEntries) {
                            Box(
                                Modifier
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .wotaGlass(
                                        tier = WotaGlass.thin,
                                        shape = RoundedCornerShape(9.dp),
                                        tint = Color(0xFF14171D),
                                        tintAlpha = 0.72f,
                                        borderColor = Color.White,
                                        borderAlpha = 0.22f
                                    )
                                    .clickable(enabled = splitClicksOk, onClick = hudCtx.onOpenLensPanel)
                                    .then(if (splitP >= 0.5f) hudCtx.anchorOf(lensEntry) else Modifier)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = hudCtx.lensLabel,
                                    style = TextStyle(fontSize = 8.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF8FAFC),
                                    maxLines = 1
                                )
                            }
                        }
                        SplitCompactRecordButton(
                            recording = recording,
                            busy = recStatus == RecordStatus.PREPARE || startQueued,
                            enabled = splitClicksOk,
                            onClick = hudCtx.onRecordClick
                        )
                        val thumbShape = RoundedCornerShape(7.dp)
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(thumbShape)
                                .background(Color(0xFF14171D).copy(alpha = 0.72f))
                                .clickable(enabled = splitClicksOk, onClick = hudCtx.onThumbClick),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hudCtx.lastUri != null) {
                                VideoThumbnail(
                                    uri = hudCtx.lastUri,
                                    modifier = Modifier.matchParentSize(),
                                    px = 120
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.86f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            splitReadoutItems.forEach { item ->
                                val value = hudCtx.readoutValue(item)
                                if (value != null) {
                                    val entry = HudEntry.of(item)
                                    Column(
                                        modifier = Modifier
                                            .clickable(enabled = splitClicksOk) { hudCtx.onReadoutOpen(item) }
                                            .then(if (splitP >= 0.5f) hudCtx.anchorOf(entry) else Modifier),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = TextStyle(fontSize = 7.5.sp, lineHeight = 9.sp),
                                            color = Color(0xFF94A3B8),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = value,
                                            style = MonoStyle.copy(
                                                fontSize = 9.5.sp,
                                                lineHeight = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Color(0xFFF8FAFC),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 右侧分屏面板：挂在**压图层之外**（根 Box 的另一个孩子），所以它自己不跟着压缩。
        // 两态由 [compareOn] 决定：模式列表（另镜头录制 / 实时对比播放 / 退出分屏）或对比播放器。
        // 「另镜头录制」的可用态来自 [buddies]（双摄并发探测）；可用也仍是占位，点击只给「下一批实现」提示。
        AnimatedVisibility(
            visible = splitOn,
            enter = fadeIn(splitMotion.float) + slideInHorizontally(splitMotion.offset) { it },
            exit = fadeOut(splitMotion.float) + slideOutHorizontally(splitMotion.offset) { it },
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            SplitPanel(
                onExit = { splitOn = false },
                compareOn = compareOn,
                onToggleCompare = { compareOn = it },
                lensSupported = buddies.value.isNotEmpty(),
                onLensClick = { showTip(app.getString(R.string.cam_split_lens_soon)) },
                autoAttachId = practiceLeftId
            )
        }

        // 画幅胶囊下方读数（24 R3 钉子 3）：无背景 + 半透明灰 + 红描边，仅 GPU 显示。
        // 锚点用 SIZE 胶囊布局期回报的窗口矩形（与 pillAnchorReport 同一坐标系），不改 HUD 布局/不占格；
        // DIRECT 无独立预览分辨率参数、分屏态锚点不随 graphicsLayer 变换回报，两态都不显示。
        // 画布 64/65：曲线浮层打开时隐藏这组 HUD 辅助读数，避免「预览：原片」亮红字
        // 压在曲线面板顶边被切；关闭即恢复（不改预览/浮层 scrim/锚点逻辑）。
        if (renderMode == RenderMode.GPU && !splitOn && sheet != Sheet.CURVE) {
            // 弹窗打开时同步隐藏辅助预览读数，避免与长弹窗叠影
            val popupHidden = pop != null || stanceControlsOpen
            val rawSizeAnchor = pillAnchors[PillKey.SIZE]
            val storageAnchor = pillAnchors[PillKey.STORAGE]
            val sizeAnchor = rawSizeAnchor?.let { a ->
                val bottom = maxOf(a.bottom, storageAnchor?.bottom ?: a.bottom)
                IntRect(a.left, bottom, a.right, bottom)
            }
            if (sizeAnchor != null && sizeAnchor.width > 0 && !popupHidden) {
                CompositionLocalProvider(
                    LocalHudLumaSource provides hudLumaSource,
                    LocalHudPreviewRect provides previewContentRect
                ) {
                    DisplayScaleReadout(displayScale, sizeAnchor)
                    // 等号档实测读数行（方案 31）：与上面那行同锚点，钉在「预览：<档位>」正下方一行；
                    // 手动曝光且实际下发值在场才显示（组件内部判定）
                    ExposureTelemetryReadout(params, sizeAnchor)
                }
            }
        }

        // 就近胶囊与提示条是**全局浮层**（各自独立 Popup 窗口），挂在压图层之外：窗口不参与父层
        // 变换，压进去反而会拿被缩放的父坐标去定位。所以它们不进左侧那层 graphicsLayer。
        // 就近胶囊：只在没有整块面板时挂出。锚点由各控件在布局期回报，正常路径同一帧就量得到；
        // 真量不到的只有两种：首帧还没测完、以及那颗控件刚被显隐开关收掉——这两种都下一帧就修正。
        // 「有触发点但没有写入方」这一种已经由 pillAnchorWriters 登记表 + PillAnchorRegistryTest 封死：
        // 蓝牙那颗当初就是没人写锚点，弹窗于是永远按 IntRect.Zero 钉在左上角（审查 S2-2，§69 缺陷族）
        //
        // 锚点快照冻结（2026-10-05 闪跳裁决）：开弹窗瞬间把「矩形 + 是否右竖 Dock 条目」定格成
        // [pillAnchorSnap]，弹窗存续期不再跟踪。dock 滑出是 graphicsLayer 平移、本就不回报布局；
        // 这道闸挡的是另一条账：弹窗开着时控件文本/状态变化 → chip 重排 → 锚点跟着动 → 弹窗横跳。
        // 首帧还没量到时先按 live 值走、量到即冻（WotaPillPopup 侧有「锚点无效不显形」闸兜首帧，
        // 不会闪左上角空框）。右 Dock 条目的弹窗改**贴屏幕右缘**：锚点换成 x 钉在窗口右缘的
        // [rightEdgeAnchorOf] 合成矩形，place() 的居中策略下弹窗右缘自然贴「屏幕右缘 − margin」，
        // 不再因「宽弹窗被 clamp 到 x = 右缘−宽」从右下跳看去像闪到左上（旧症状：右下弹→左上闪）。
        // 左 Dock / 顶栏 / 底栏条目的锚点不落在右 Dock 卡片矩形内，定位路径一字不变（回归口径）。
        val popped = pop
        if (popped != null && sheet == Sheet.NONE) {
            val liveAnchor = pillAnchors[popped]
            var anchorSnap by remember(popped) {
                mutableStateOf<Pair<IntRect, Boolean>?>(null)
            }
            SideEffect {
                val live = pillAnchors[popped]
                if (anchorSnap == null && live != null && live != IntRect.Zero) {
                    // 右 Dock 判定与矩形同帧冻结：锚点中心落在右 Dock 卡片的**实测布局矩形**内
                    // （zoneRects 布局期回报，不随滑出位移变化——见上面 dockSlide 的注释）。
                    // 控件被挪到别的容器时自动失配，判定永远跟着实际摆位走
                    val right = zoneRects[HudZone.RIGHT]
                    anchorSnap = live to (right != null && right.contains(live.center))
                }
            }
            val snap = anchorSnap
            val anchor = (snap?.first ?: liveAnchor) ?: IntRect.Zero
            // 贴右换算要**窗口像素宽**：与锚点同一坐标系（pillAnchorReport 是 boundsInWindow）。
            // 弹窗挂在压图层之外（见上），这里自取 rootView，别拿布局层的什么宽度来折算
            val windowWidthPx = LocalView.current.rootView.width
            // PillHost 挂在主 Provider 之外：显式透传稳定局部亮度网格源与预览内容矩形，
            // 供 19 个录制页就近弹窗按弹窗自身最终落点矩形独立采样深/浅背景。
            CompositionLocalProvider(
                LocalHudLumaSource provides hudLumaSource,
                LocalHudPreviewRect provides previewContentRect
            ) {
            PillHost(
                key = popped,
                anchor = if (snap?.second == true) {
                    rightEdgeAnchorOf(anchor, windowWidthPx)
                } else {
                    anchor
                },
                params = params,
                slot = slot,
                recording = recording,
                gpuMode = renderMode == RenderMode.GPU,
                onClose = closePill,
                // R4：滑杆「松手即落盘」通道——拖着滑杆没关弹窗就被 force-stop 也不丢值
                onPersist = { persist.flush() },
                onUnsupported = { showTip(unsupportedText) },
                onFocusCenter = {
                    when {
                        !focusUsable -> Unit
                        // R3b：锁定期按「中心点按对焦」不静默——同款提示、不重焦（不隐式解锁；
                        // 解锁后此条恢复原语义）
                        params.focusLocked.value -> showLockedTapTip()
                        else -> focusTapAt(TapPoint(0.5f, 0.5f))
                    }
                },
                focusLocked = focusLocked,
                onToggleFocusLock = toggleFocusLock,
                onPickLens = { picked -> ctrl.switchLens(picked) },
                freeMb = freeMb,
            bt = bt,
            capture = capture,
            onEnableCapture = enableCapture,
            // HAL 两档逐档判可用 ⇒ 传集合（不是"有没有任意模式"）。
            // 斑马纹/峰值开着时**预览**不叠降噪（成片照降，2026-10-27 双槽改口），面板要如实说明；
            // 胶囊的"生效中"标记走 core.videoDenoiseActive（不再看监看态）
            halNoiseReductionModes = slot?.ability?.noiseReductionModes.orEmpty(),
            monitorEffectOn = effectiveFrameEffect != FrameEffect.NONE,
            // 上屏档的分母 = 取景器等比区实测尺寸（还没出帧时为 null ⇒ 非原片档灰显）
            previewContentSize = {
                glEngine?.contentRect()?.let { it.width() to it.height() }
            },
            // Glow 状态行（分档/停用/夹取/DIRECT）：两个 sink 都实现 GlowProvider，DIRECT 回 available=false
            glowStatusProvider = {
                (activeSink as? com.wotagei.cam.camera.GlowProvider)?.glowStatus()
            },
            // 残影状态行（停用/DIRECT）：与 Glow 同一条纪律——无默认值必传，两个 sink 都实现 EchoProvider
            echoStatusProvider = {
                (activeSink as? com.wotagei.cam.camera.EchoProvider)?.echoStatus()
            },
            )
            }
        }
        // 提示必须与胶囊同一层甚至更高：胶囊是独立窗口，写在主窗口里的提示会被它整个盖住，
        // 于是「录制中不能改画幅」这句话在真机上点了锁定项也看不见（v0.0.2 胶囊改造实测）
        if (hintItems.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                properties = PopupProperties(focusable = false, dismissOnClickOutside = false)
            ) {
                // 顶部偏移 = 顶栏固定件**实测高** + 一枚间隙令牌。原 `76.dp` 无出处
                //（AGENTS.md 禁机型性写死值），字重/字号/告警条一变就压上去，现在跟着同一条实测链走。
                // ⚠ 坐标系：topBarH 是 HudTopChrome 在 **safeDrawingPadding 内层**量的（不含系统 inset），
                // 而这个 Popup 挂在根 Box（窗口原点）下——审查 P1：不先消费 inset 的话，竖屏挖孔机
                //（顶 inset 34dp 级）提示条会压进顶栏。所以先 safeDrawingPadding() 把原点对回安全盒，
                // 再叠实测高；横屏 inset=0 时逐字等于旧算式
                WotaNoticeStack(
                    items = hintItems,
                    onExpire = { key -> hintItems = hintItems.filterNot { it.key == key } },
                    modifier = Modifier
                        .safeDrawingPadding()
                        .padding(top = topBarH.dp + WotaSpace.s)
                )
            }
        }
        // 画布 84：无相机权限是整页不可用态（居中图标 48 + 标题 15 + 主按钮；不显示播放/HUD 控件）。
        // 放在根层最上方，用不透明底 + 吞掉所有指针事件遮住 HUD/顶栏/缩放等控件；主出口「去系统设置」，
        // 另保留「重试」以沿用原来的重新请求权限/重启预览行为（不新增文案/权限语义）。
        if (skillPickerOpen) {
            SkillPickerDialog(onDismiss = { skillPickerOpen = false })
        }
        if (ui.needsCameraPermission) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(WotaColor.bg)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(WotaSpace.m)
                ) {
                    WotaFullState(
                        icon = Icons.Filled.Lock,
                        title = stringResource(R.string.cam_no_camera_perm),
                        tone = NoticeTone.Warn,
                        actionLabel = stringResource(R.string.perm_open_settings),
                        onAction = { context.openAppSettings() }
                    )
                    Box(
                        Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(WotaShape.level6))
                            .clickable {
                                val missing = ctrl.missingPermissions()
                                if (missing.isNotEmpty()) permissionLauncher.launch(missing) else ctrl.restartPreview()
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.retry),
                            style = MaterialTheme.typography.bodyMedium,
                            color = WotaColor.textHi
                        )
                    }
                }
            }
        }
    }
    // B12 终点：非 Composable 语句，画完这棵子树再记一笔。
    // 前置编译期常量 ⇒ debug/release 整句消失；只有 debugHook/probe 才可能走到。
    if (BuildConfig.HUD_RECOMP_PROBE && hudProbeStartNs != 0L) {
        HudRecompProbe.onBodyComposed(System.nanoTime() - hudProbeStartNs)
    }
}

/** 面板互斥态（就近胶囊不占这里：它可以和顶栏共存，只跟整块面板互斥） */
private enum class Sheet { NONE, CURVE }

/**
 * 右竖 Dock 弹窗的贴右合成锚点（2026-10-05 闪跳裁决）：x 钉在窗口右缘、纵向沿用原锚点。
 *
 * 喂给 `PillAnchor.place` 后其居中算式 `x = (left+right)/2 − popup.width/2` 变成
 * 「右缘 − 弹宽」，再被 `coerceIn(margin, right)` 收进屏内——弹窗右缘恰落在「屏幕右缘 − margin」，
 * 弹窗多宽都贴右，横向不再随宽度在右下与左中之间跳。纵向（above/below/bottom 三段）原样保留。
 * 纯函数、单位 px，JVM 可测（PopupCompactGuardTest 锁「贴右缘 − margin」这条行为桥）。
 */
internal fun rightEdgeAnchorOf(anchor: IntRect, areaWidth: Int): IntRect =
    IntRect(areaWidth, anchor.top, areaWidth, anchor.bottom)

/**
 * 分屏时整页的压缩比例：`scale = 1 − SPLIT_SQUEEZE · splitP`，1f 那一帧恰好压到半宽/半高。
 * 这是版面比例（不是机型参数），左右各占半屏的对半分屏由它定义。
 */
@Suppress("unused")
private const val SPLIT_SQUEEZE = 0.5f

/**
 * 右侧分屏面板（用户第 3 项）。宽度取根宽一半，与左侧被压进去的那半屏对齐；它挂在**压图层之外**
 * （根 Box 的兄弟节点），所以自己不跟着压缩——左侧压缩与右侧面板是同一层级里互不干涉的两块。
 *
 * 两态：
 * - [compareOn] = false（模式列表）：两个功能项 + 退出。
 *   「另镜头录制」的可用态由 [lensSupported]（双摄并发探测所见即所得）决定：不可用 = `onClick = null`
 *   （[WotaChip] 的纯读数形态）+ `valueColor` 退到 `textLo` 灰显，并在项下挂一行小字；
 *   **可用也仍是占位**（双录实现是下一批），点击只给「下一批实现」提示 ⇒ 不是假开关。
 * - [compareOn] = true（对比模式）：顶部「返回」回列表 + [SplitComparePlayer] 播放参考视频。
 */
@Composable
private fun SplitPanel(
    onExit: () -> Unit,
    compareOn: Boolean,
    onToggleCompare: (Boolean) -> Unit,
    lensSupported: Boolean,
    onLensClick: () -> Unit,
    /** 「对着左片练」带进来的参考片：非空时对比播放器直接挂它循环播（不再让用户去相册选） */
    autoAttachId: Long?
) {
    // 分屏右侧视觉（与对比播放页同源）：纯粹暗场黑底（无色阶断层）+ 上下渐隐中线 + 现代烟熏液态玻璃主舱
    Box(
        Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.5f)
            .background(Color(0xFF050507))
            .pointerInput(Unit) {}
    ) {
        // 左缘上下渐隐中性细分割线，干净切分左侧实时取景与右侧分屏舱
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .width(0.75.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.12f to Color.White.copy(alpha = 0.14f),
                        0.88f to Color.White.copy(alpha = 0.14f),
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                tier = WotaGlass.regular,
                corner = 26.dp,
                tint = Color(0xFF202028),
                alphaOverride = 0.50f,
                borderAlphaOverride = 0.30f
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (compareOn) {
                        // 对比模式顶栏：左「← 返回」液态胶囊 / 正中「实时对比播放」标题 / 右关闭圆钮，三段对称
                        Box(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier
                                    .align(Alignment.CenterStart)
                                    .wotaGlass(
                                        tier = WotaGlass.thin,
                                        shape = RoundedCornerShape(percent = 50),
                                        tint = Color.White,
                                        tintAlpha = 0.10f,
                                        borderColor = Color.White,
                                        borderAlpha = 0.28f
                                    )
                                    .clickable { onToggleCompare(false) }
                                    .padding(horizontal = 12.dp, vertical = 5.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.hud_edit_back),
                                    tint = Color(0xFFF2F2F7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.hud_edit_back),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = Color(0xFFF2F2F7),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = stringResource(R.string.cam_split_compare),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.2.sp
                                ),
                                color = Color(0xFFF5F5F7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 68.dp)
                            )
                            Box(Modifier.align(Alignment.CenterEnd)) {
                                SplitPanelClose(onExit)
                            }
                        }
                        SplitComparePlayer(autoAttachId, Modifier.weight(1f).fillMaxWidth())
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.cam_split),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = Color(0xFFF5F5F7),
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            SplitPanelClose(onExit)
                        }
                        // 弹性上下留白让功能卡落在黄金视觉重心，消除头重脚轻与下半屏空洞
                        Spacer(Modifier.weight(0.45f))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SplitPanelRow(
                                icon = Icons.Outlined.Cameraswitch,
                                label = stringResource(R.string.cam_split_lens),
                                selected = false,
                                enabled = lensSupported,
                                detail = if (!lensSupported) {
                                    stringResource(R.string.cam_split_lens_unsupported)
                                } else {
                                    null
                                },
                                onClick = if (lensSupported) onLensClick else null
                            )
                            SplitPanelRow(
                                icon = Icons.AutoMirrored.Outlined.CompareArrows,
                                label = stringResource(R.string.cam_split_compare),
                                selected = false,
                                enabled = true,
                                onClick = { onToggleCompare(true) }
                            )
                        }
                        Spacer(Modifier.weight(0.75f))
                        // 退出分屏：克制居中的轻量次级幽灵胶囊，不抢主功能卡风头
                        Box(
                            Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .height(34.dp)
                                    .wotaGlass(
                                        tier = WotaGlass.thin,
                                        shape = RoundedCornerShape(percent = 50),
                                        tint = Color.White,
                                        tintAlpha = 0.045f,
                                        borderColor = Color.White,
                                        borderAlpha = 0.16f,
                                    )
                                    .clickable(onClick = onExit)
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.cam_split_exit),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.3.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.68f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 分屏面板右上角关闭（与退出分屏同一动作，液态玻璃微光圆钮）。 */
@Composable
private fun SplitPanelClose(onExit: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = CircleShape,
                tint = Color.White,
                tintAlpha = 0.10f,
                borderColor = Color.White,
                borderAlpha = 0.28f,
            )
            .clickable(
                onClickLabel = stringResource(R.string.cam_split_exit),
                onClick = onExit
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.cam_split_exit),
            tint = Color(0xFFE5E5EA),
            modifier = Modifier.size(15.dp)
        )
    }
}

/** 分屏选项行：清透霜白液态玻璃交互卡 + 左侧圆形线性图标徽 + 矢量右箭头，无蓝灰砖感。 */
@Composable
private fun SplitPanelRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    detail: String? = null,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = Color.White,
                tintAlpha = when {
                    selected -> 0.18f
                    enabled -> 0.11f
                    else -> 0.025f
                },
                borderColor = Color.White,
                borderAlpha = when {
                    selected -> 0.44f
                    enabled -> 0.32f
                    else -> 0.09f
                },
            )
            .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(34.dp)
                .wotaGlass(
                    tier = WotaGlass.thin,
                    shape = CircleShape,
                    tint = Color.White,
                    tintAlpha = if (enabled) 0.14f else 0.03f,
                    borderColor = Color.White,
                    borderAlpha = if (enabled) 0.34f else 0.08f,
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) Color.White else Color.White.copy(alpha = 0.28f),
                modifier = Modifier.size(16.dp)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (enabled) Color(0xFFFAFAFC) else Color.White.copy(alpha = 0.36f),
                maxLines = 1
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                    color = Color.White.copy(alpha = 0.42f),
                    maxLines = 2
                )
            }
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * 分屏右侧的实时对比播放器（用户第 3 项后半）。
 *
 * 生命周期：引擎由 [rememberPlayerEngine] 持有，它在**本子树离开组合时** releasePlayer——
 * 切出分屏 / 返回模式列表 / 离开录制页三条出口全走这一条，与单播放页同一先例，不会漏 release。
 * 左侧录制与这里互不干扰：这是**独立**的引擎实例，整条相机链路一次都不碰。
 *
 * 参考视频**外放**（用 PlayerEngine 默认音量）：内录要 MediaProjection 授权，本批不做，
 * 只让用户听得见。选片走系统相册 ACTION_PICK（与对比页同一手法）：回程 content Uri 直接交仓库
 * 解码播放（2026-10-26 起 URI 优先，mediaId 不再是播放门槛，外来 provider 也能播），
 * 选完默认暂停（[com.wotagei.cam.player.PlayerEngine.attach] 内置 playWhenReady=false），点播放才播。
 * （上面这句说的是**采集**外放，不是选轨：内录出产片——容器双音轨——的选轨播放已支持，见下。）
 *
 * [autoAttachId]：「对着左片练」带进来的参考片（2026-10-04 增补）——非空且还没挂片时直接挂上，
 * 单曲循环并**自动开播**（练习场景左片就是用来边看边跳的，不再让用户去相册里点一遍）；
 * 挂上后即与手选片无异，用户仍可换片/暂停。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitComparePlayer(autoAttachId: Long?, modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext
    val repo = rememberMediaRepo()
    val engine = rememberPlayerEngine()
    val scope = rememberCoroutineScope()
    var clipUri by remember { mutableStateOf<Uri?>(null) }
    var banner by remember { mutableStateOf<Int?>(null) }
    /**
     * 选片失败且媒体读取权限不足时的提示档（null = 不弹）。
     *
     * 与 [banner] 分工：权限不足要引导去开权限（可操作），其它失败（云端/私密相册/来源不支持）
     * 只给一句文案。判据是运行时权限，不是列表内容——本应用自录的行在部分授权下同样可见，
     * 「切到手机相册仍能看到自己录的视频」证明不了权限正常。
     */
    var accessPrompt by remember { mutableStateOf<MediaAccessState?>(null) }
    /**
     * 选片请求序号：云相册/远程 provider 的解析可能阻塞数秒，用户等不及再点一次时
     * 先后两次的结果可能乱序返回。只应用最新一次的结果，旧的失败/弹层不许盖在新选择上。
     */
    var pickSeq by remember { mutableIntStateOf(0) }
    // 拖动中本地值覆盖轮询值（与单播放页同一条  手法）：松手才 seek，避免 seek 未完成时进度回跳
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    // 观看辅助（部分参考视频可能是竖屏的，转个角度看）：双指缩放+平移复用 PlayerScreen 的
    // pinchZoom（默认 0.1..4x），旋转用四分之一圈计数（度数在 WotaPlayerSurface 调用点换算）。
    // 全部会话态：不持久化、换片不清零（与镜像开关同口径）；自动挂片/循环/自动开播动线零影响
    val zoom = remember { mutableFloatStateOf(1f) }
    val pan = remember { mutableStateOf(Offset.Zero) }
    var rotationQuarter by remember { mutableIntStateOf(0) }
    var mirror by remember { mutableStateOf(false) }

    // 内录选轨（本轮）：双音轨片才亮音轨 chip。audioPick 是会话态，remember(clipUri) 让换片复位 ENV
    // （引擎侧 override 由 attach 内置的 clearAudioOverride 兜底）；dualAudio 由挂片时 MediaExtractor 探测。
    var audioPick by remember(clipUri) { mutableStateOf(AudioTrackKind.ENV) }
    var dualAudio by remember(clipUri) { mutableStateOf(false) }

    val pos by engine.positionMs.observed()
    val dur by engine.durationMs.observed()
    val playing by engine.isPlaying.observed()
    val audioGroups by engine.audioGroups.observed()
    // 播放错误可见（2026-10-26）：坏文件/不支持的编码在 ExoPlayer 里只会走 onPlayerError，
    // 不给 UI 反馈就是「画面黑着、进度不动」——导出诊断件也看不出是解码失败。
    val playbackErr by engine.playbackError.observed()
    LaunchedEffect(playbackErr) {
        if (playbackErr != null) banner = R.string.player_error
    }

    // 练习参考片自动挂载：只挂一次（clipUri 已非空 = 用户换过片，别再拉回去）
    LaunchedEffect(autoAttachId) {
        val id = autoAttachId ?: return@LaunchedEffect
        if (clipUri != null) return@LaunchedEffect
        val clip = repo.clipByIdOnce(id)
        if (clip == null) {
            banner = R.string.compare_pick_failed
        } else {
            engine.loopMode = LoopMode.ONE
            engine.attach(clip.uri)
            engine.softPause(false)
            clipUri = clip.uri
        }
    }

    // 挂片时探测音轨数（IO 线程，MediaExtractor；与单播放页 PlayerScreen 同口径）：>=2 才亮音轨 chip，
    // 单音轨片与外来视频静默不显；cap-only 单音轨段同样不显（内录轨零样本废弃后与普通录像不可分）
    LaunchedEffect(clipUri) {
        val uri = clipUri ?: return@LaunchedEffect
        dualAudio = withContext(Dispatchers.IO) { TrackSync.countAudioTracks(app, uri) >= 2 }
    }

    // 音轨 override 重放（**必须**）：attach 会 clearAudioOverride()，而轨读数要等 onTracksChanged 才到——
    // 只在「选轨那一刻」下发 override 会在换片/首帧时丢掉（"选完没效果"的经典坑），所以把 audioGroups.size
    // 也做 key，轨读数到位后自动补一次。组下标单一映射真源 = CompareAudio.splitAudioPlanOf（禁止裸写 (1,0)）。
    LaunchedEffect(audioPick, audioGroups.size, clipUri) {
        if (clipUri == null) return@LaunchedEffect
        val plan = splitAudioPlanOf(dualAudio, audioPick)
        if (plan.overrideGroupIndex == null) engine.clearAudioOverride()
        else engine.setAudioTrackOverride(plan.overrideGroupIndex, 0)
    }

    /**
     * 选片失败统一出口：先留现场（这两条失败分支原先一条日志都没有，用户导出的诊断件里
     * 看不出走到哪一步，只能靠猜），再按媒体权限决定提示形态。
     */
    suspend fun reportPickFailure(uri: Uri?, id: Long, stage: String) {
        // 权限探测里有 isExternalStorageManager 的 binder 调用：放 IO 上做，横幅仍回主线程写
        val access = withContext(Dispatchers.IO) { mediaAccessState(app) }
        // 形态也要记：MediaStore 条目之外的来源（照片选择器/文档 provider）与「权限不足」
        // 是两条完全不同的修法，日志里必须先分清
        val mediaShape = isMediaStoreVideoUri(uri)
        Log.w(
            "WotaPick",
            "分屏选片失败[$stage]（URI 直读路径）uri=$uri authority=${uri?.authority} id=$id " +
                "mediaStoreUri=$mediaShape access=${mediaAccessLabel(access)}"
        )
        if (needsMediaAccessHint(access)) {
            accessPrompt = access
        } else {
            banner = if (uri != null && !mediaShape) {
                R.string.compare_pick_foreign_source
            } else {
                R.string.compare_pick_failed
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // 每次回程先清旧横幅：原先只写不清，一次失败会把这条文案永久挂在按钮下方，
        // 之后无论重试、取消还是成功都还看得见，读作「一直失败 / 进不去选片界面」。
        banner = null
        if (result.resultCode != android.app.Activity.RESULT_OK) return@rememberLauncherForActivityResult
        // URI 优先（2026-10-26）：回程 URI 直接交仓库解码成 VideoClip 播放，不再 parseId 后按 _ID 反查。
        // mediaId 只是本应用库内的行号，不再是播放门槛——照片选择器 / 文档 provider / 云端相册给的
        // Uri 大多本来就 parse 不出数字 id（旧路会误判成「没选成」），这类外来来源也能直接播。
        // repo.clipByUri 自带 IO 切换，回调体在主线程也不会阻塞；横幅仍主线程写。
        // 个别相册把结果放 ClipData 而不是 data，两个都取；再没有才判「没选成」。
        val uri = result.data?.data
            ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        val seq = ++pickSeq
        scope.launch {
            if (uri == null) {
                reportPickFailure(null, 0L, "无回程URI")
                return@launch
            }
            val clip = repo.clipByUri(uri)
            // 慢 provider 让先后两次选片乱序返回时，只认最新一次的请求
            if (seq != pickSeq) return@launch
            if (clip == null) {
                reportPickFailure(uri, 0L, "读取失败")
            } else {
                persistPickReadPermission(app, uri)
                accessPrompt = null
                banner = null
                engine.attach(clip.uri)
                clipUri = clip.uri
            }
        }
    }

    // 权限提示是窗口层（AlertDialog 不占布局），放在分支之外：已挂片后续再选失败也能弹
    accessPrompt?.let { state ->
        MediaAccessDialog(state = state, onDismiss = { accessPrompt = null })
    }

    if (clipUri == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 轻盈通透液态玻璃「选择视频」居中浮岛（光学垂直居中，避免厚重下坠）
                Column(
                    Modifier
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = RoundedCornerShape(22.dp),
                            tint = Color.White,
                            tintAlpha = 0.055f,
                            borderColor = Color.White,
                            borderAlpha = 0.30f
                        )
                        .clickable {
                            // 不加 FLAG_GRANT_READ_URI_PERMISSION：结果 uri 的读授权由相册在 result 里自行授予
                            banner = null
                            // 没有 handler（个别 ROM 不注册 ACTION_PICK）时 launch 会抛
                            // ActivityNotFoundException，不接住就是主线程崩溃；按普通失败提示处理
                            runCatching {
                                picker.launch(Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI))
                            }.onFailure { banner = R.string.compare_pick_failed }
                        }
                        .padding(start = 30.dp, end = 30.dp, top = 18.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .wotaGlass(
                                tier = WotaGlass.thin,
                                shape = CircleShape,
                                tint = Color.White,
                                tintAlpha = 0.12f,
                                borderColor = Color.White,
                                borderAlpha = 0.36f
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = Color(0xFFFAFAFC),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.cam_split_pick),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.3.sp
                        ),
                        color = Color(0xFFF5F5F7)
                    )
                }
                // 失败提示就地挂在选择卡片下方（本页主职是录制，不另起横幅浮层）。
                banner?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD4D4D8)
                    )
                }
            }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // clipToBounds：缩放/旋转是绘制期变换（graphicsLayer 默认不裁剪），不裁会越过
            // 分栏边界压到左侧取景画面（与对比页同一手法）；pinchZoom 默认档 0.1..4x
            val videoShape = RoundedCornerShape(16.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(videoShape)
                    .background(Color.Black)
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), videoShape)
                    .clipToBounds()
                    .pinchZoom(zoom, pan)
            ) {
                WotaPlayerSurface(
                    engine = engine,
                    modifier = Modifier.fillMaxSize(),
                    scale = zoom.floatValue,
                    pan = pan.value,
                    rotation = rotationQuarter * 90,
                    mirror = mirror
                )
                // 水平翻转钮：稳固深烟熏液态玻璃圆钮（亮/暗背景均保持一致高可读对比度）
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(8.dp)
                        .size(34.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = CircleShape,
                            tint = if (mirror) Color.White else Color(0xFF141418),
                            tintAlpha = if (mirror) 0.24f else 0.68f,
                            borderColor = Color.White,
                            borderAlpha = if (mirror) 0.50f else 0.40f
                        )
                        .clickable { mirror = !mirror },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Flip,
                        contentDescription = stringResource(R.string.player_mirror),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                // 逆时针旋转钮：与左侧水平翻转钮完全对称的稳固深烟熏液态玻璃圆钮
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(8.dp)
                        .size(34.dp)
                        .wotaGlass(
                            tier = WotaGlass.thin,
                            shape = CircleShape,
                            tint = Color(0xFF141418),
                            tintAlpha = 0.68f,
                            borderColor = Color.White,
                            borderAlpha = 0.40f
                        )
                        .clickable { rotationQuarter = nextCcwQuarter(rotationQuarter) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.RotateLeft,
                        contentDescription = stringResource(R.string.player_rotate_ccw),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            // 单行紧凑一体式液态玻璃控制胶囊：亮白播放主钮 + 银白珠进度条 + 等宽时间读数 +（双音轨才显的）选轨胶囊
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = RoundedCornerShape(percent = 50),
                        tint = Color(0xFF262630),
                        tintAlpha = 0.56f,
                        borderColor = Color.White,
                        borderAlpha = 0.30f
                    )
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.96f),
                                1.0f to Color(0xFFE4E4EC).copy(alpha = 0.90f),
                                start = Offset.Zero,
                                end = Offset.Infinite
                            )
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                        .clickable { engine.softPause(playing) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.player_play_pause),
                        tint = Color(0xFF0A0A0D),
                        modifier = Modifier.size(17.dp)
                    )
                }
                WotaSeekBar(
                    fraction = dragFrac ?: if (dur > 0) (pos.toFloat() / dur.toFloat()) else 0f,
                    onDrag = { dragFrac = it },
                    onDragEnd = { frac ->
                        engine.seekTo((frac * dur).toLong())
                        dragFrac = null
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatDuration(pos)}/${formatDuration(dur)}",
                    style = MonoStyle.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = Color(0xFFE5E5EA),
                    maxLines = 1
                )
                // 音轨选择胶囊：**只在双音轨片渲染**（单音轨片/cap-only 单轨段静默不显）
                if (dualAudio) {
                    val capSelected = audioPick == AudioTrackKind.CAP
                    Row(
                        Modifier
                            .wotaGlass(
                                tier = WotaGlass.thin,
                                shape = RoundedCornerShape(percent = 50),
                                tint = Color.White,
                                tintAlpha = if (capSelected) 0.20f else 0.09f,
                                borderColor = Color.White,
                                borderAlpha = if (capSelected) 0.44f else 0.26f
                            )
                            .clickable {
                                audioPick = if (audioPick == AudioTrackKind.ENV) AudioTrackKind.CAP else AudioTrackKind.ENV
                            }
                            .padding(horizontal = 7.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                    ) {
                        Box(
                            Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (capSelected) Color.White else Color.White.copy(alpha = 0.52f))
                        )
                        Text(
                            text = stringResource(
                                if (audioPick == AudioTrackKind.ENV) R.string.player_track_env else R.string.player_track_cap
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (capSelected) Color.White else Color(0xFFE5E5EA),
                            maxLines = 1
                        )
                    }
                }
            }
            // 播放错误也要能看见：挂片后解码失败/授权中途失效只会「黑屏不动」，
            // 而上面空态的横幅渲染点已经不再可达——同一枚 banner 在已挂片分支也要画一次
            banner?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD4D4D8)
                )
            }
        }
    }
}

/** P1-C 底栏 Dock 额外底部留白（6 + 18 = 画布 05 的 24dp；不改 BottomBarOuterPadV 常量） */
private val DockP1BottomExtraPad = 18.dp
/** Toast 驻留时长（§6：2600ms；出现/消失动效由 [WotaNoticeStack] 按当前 MotionMode 驱动） */
private const val HINT_MS = 2_600L
private const val FOCUS_HINT_MS = 1_500L
private const val TAG_UI = "WotaUi"

/**
 * 顶栏容量段三档取位要的**文本实测宽**（dp）。10-01 改造：阈值不再是测试机真机字体度量常量，
 * 改由这里现量两段候选文案（外加画幅段文案，供 [com.wotagei.cam.core.capacityNetRoomDp] 扣减）。
 */
internal data class CapacityTextWidths(
    /** 画幅段文案（`sizeLabel`）实测宽 */
    val sizeDp: Float,
    /** 满档文案 [com.wotagei.cam.core.capacityLineText] 实测宽 */
    val fullDp: Float,
    /** 小时档文案 [com.wotagei.cam.core.capacityHoursText] 实测宽 */
    val hoursDp: Float,
)

/**
 * 量顶栏三段文案的宽（dp）：样式与 `HudLayer.TopSegment` 现显示的那条**同一个**
 * （`MaterialTheme.typography.labelMedium`，字号已被 TextScaleLayer 按录制页文本高度缩放过，
 * 系统 fontScale 也在密度里），所以量到的宽度就是真机上画出来的宽度。
 *
 * 缓存自然键 = **三段文案 + style + 密度**：文案随剩余空间/码率变（每变一次就三段一起重测），
 * style 变（改文本高度档）与密度变（改系统字号）都必须重测，键里少一个都会拿旧宽去比新字。
 * 量不到半帧的空档不存在：三段文案都是纯函数产物，任何时刻都能现量。
 */
@Composable
internal fun rememberCapacityTextWidths(
    freeMb: Long,
    totalBitrateBps: Int,
    sizeLabel: String,
): CapacityTextWidths {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelMedium
    val fullText = com.wotagei.cam.core.capacityLineText(freeMb, totalBitrateBps)
    val hoursText = com.wotagei.cam.core.capacityHoursText(freeMb, totalBitrateBps)
    return remember(measurer, density, style, sizeLabel, fullText, hoursText) {
        // px → dp 用**当前**密度：measurer 里缓存的布局随 measure 时的 density 重排，这里换算口径要一致
        fun widthDpOf(text: String): Float =
            with(density) { measurer.measure(text, style).size.width.toDp().value }
        CapacityTextWidths(widthDpOf(sizeLabel), widthDpOf(fullText), widthDpOf(hoursText))
    }
}

// ------------------------------------------------------------------ 取景覆盖

/**
 * 点按对焦框：黄框 + 中心点，出现时由大到小回弹（06 文档 §4 跟手动画）。
 * 带 [BoxScope] 接收者：覆盖层要与预览同尺寸，只能在 Box 内容作用域里取 `matchParentSize()`。
 *
 * [locked]（用户反馈第 2 条）：锁定态下框常显（数据源已是锁定锚点）并在右下角叠一枚小锁标；
 * 解锁后点变 null，框与锁标一起走既有淡出——零新色板、零布局改动（Q8）。
 */
@Composable
private fun BoxScope.FocusBox(point: TapPoint?, locked: Boolean) {
    val motion = LocalMotion.current
    val visible = point != null
    val alpha by animateFloatAsState(if (visible) 1f else 0f, motion.float)
    val scale by animateFloatAsState(if (visible) 1f else 1.6f, motion.float)
    val lockIcon = rememberVectorPainter(Icons.Filled.Lock)
    Canvas(Modifier.matchParentSize().alpha(alpha)) {
        val p = point ?: return@Canvas
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val cx = p.x * size.width
        val cy = p.y * size.height
        val half = 72.dp.toPx() / 2f * scale
        val stroke = 2.dp.toPx()
        drawRect(
            color = WotaWarn,
            topLeft = Offset(cx - half, cy - half),
            size = GeoSize(half * 2f, half * 2f),
            style = Stroke(width = stroke)
        )
        drawCircle(color = WotaWarn, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
        if (locked) {
            // 小锁标钉在框的右下角（与框同色的告警黄，随 alpha 一起淡出）。
            // Painter.draw 是「成员扩展」：扩展接收者就是当前 DrawScope，故在 with 里直接 draw(size=…)
            val icon = 16.dp.toPx()
            translate(cx + half - icon, cy + half - icon) {
                with(lockIcon) {
                    draw(size = GeoSize(icon, icon), colorFilter = ColorFilter.tint(WotaWarn))
                }
            }
        }
    }
}

/** 预览未就绪时的遮罩：只给重试与去设置，不遮挡录制条 */
@Composable
private fun PreviewGate(
    opening: Boolean,
    needPermission: Boolean,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(modifier.background(WotaBg.copy(alpha = 0.62f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (opening) {
                CircularProgressIndicator(color = WotaAccent, strokeWidth = 2.dp)
            } else {
                Text(
                    text = stringResource(if (needPermission) R.string.cam_no_camera_perm else R.string.cam_preview_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WotaText
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GateButton(stringResource(R.string.retry), onClick = onRetry)
                    GateButton(stringResource(R.string.perm_open_settings), onClick = onOpenSettings)
                }
            }
        }
    }
}

@Composable
private fun GateButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = WotaAccent,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/**
 * 点按/双击/长按预览区：容器已按画面比例布局，故视图坐标即画面归一化坐标。
 * 提供 `onDoubleTap` 后轻触的派发会等双击窗口结束才落（Compose 手势判定口径）——
 * 这是「双击锁定」主入口的固有代价，未锁路径的语义（4.5s 恢复/框 1.5s 淡出/长按切 AE）不变。
 */
private fun Modifier.tapFocus(
    onTap: (TapPoint) -> Unit,
    onDoubleTap: (TapPoint) -> Unit,
    onLongPress: (TapPoint) -> Unit
): Modifier =
    pointerInput(Unit) {
        detectTapGestures(
            onTap = { offset -> onTap(toTapPoint(offset, size.width, size.height)) },
            onDoubleTap = { offset -> onDoubleTap(toTapPoint(offset, size.width, size.height)) },
            onLongPress = { offset -> onLongPress(toTapPoint(offset, size.width, size.height)) }
        )
    }

private fun toTapPoint(offset: Offset, viewW: Int, viewH: Int): TapPoint =
    if (viewW <= 0 || viewH <= 0) TapPoint(0.5f, 0.5f)
    else TapPoint(
        (offset.x / viewW).coerceIn(0f, 1f),
        (offset.y / viewH).coerceIn(0f, 1f)
    )

/**
 * 写点按对焦：先置 null 再写新值。
 * 总线是 StateFlow，同一点重复轻触会被相等值去重而丢掉一次对焦触发，置空可保证每次都下发。
 */
private fun writeFocusPoint(params: WotaParams, point: TapPoint) {
    params.focusPoint.value = null
    params.focusPoint.value = point
}

// ------------------------------------------------------------------ 录制链路

/**
 * 录制控制：`prepare/start/stop` 全部投到带 Looper 的工作线程（[Recorder] 线程契约），
 * UI 只读 [status]/[elapsedMs]/[volumeDb]/[result] 四条流，200ms 轮询一次时长与振幅（04 文档 §6）。
 *
 * 编码面交接：DIRECT → [CameraController.setRecordingTarget]（会话形状变化会重建会话）；
 * GPU → [GlRenderEngine.setOutputSurface]（尺寸必须与编码器逐像素一致，03 文档 §3.8）。
 */
private class RecordRunner(
    private val app: Context,
    private val params: WotaParams,
    private val ctrl: CameraController,
    /**
     * 会话结算后端的数据来源（R06/R07 迟到对账用）：停录线程在结果交出前就要登记会话并发起
     * 首次结算——不能等页面的 `result.collect`（退页/取消会让那条路整段消失）。
     */
    private val dbProvider: () -> WotaDb
) {

    private val thread = HandlerThread("WotaRecordCtl").apply { start() }
    private val handler = Handler(thread.looper)

    @Volatile
    var glProvider: () -> GlRenderEngine? = { null }

    private var recorder: Recorder? = null
    private var polling = false

    /** 本会话的录制期转换模式（start 时定，stop 写 sidecar 用） */
    private var activeArcConvert: ArcConvertMode? = null

    /** 本会话的转换目标帧率（sidecar 记账用） */
    private var activeArcDstFps = 0

    /** 本会话（含自检重录）的起录参数：重录要重放**逐字同一套**会话接线，故与 attempt 分开存 */
    private var sessionArgs: SessionArgs? = null

    /** 本会话的输出库（重录沿用同一实例：seriesId 稳定，不因重录换系列） */
    private var sessionStore: VideoStore? = null

    /**
     * 本会话的起录时刻（`MediaSeries.startedAt` 那一列）。
     *
     * 与 [sessionStore] 同处打点、重录不刷新：它记的是"这次录制什么时候开始的"，
     * 而不是"最后一次 attempt 什么时候开始的"。落库在录制页 `result.collect` 里读它。
     */
    var sessionStartedAtMs: Long = 0L
        private set

    /**
     * 本会话的系列归属（与 [sessionStore] 同生，重录不换）。
     *
     * **不依赖结果里有没有段**：空首段/零产物失败也用同一个系列号登记结算与迟到对账；
     * 否则引擎按 `store.seriesId` 交付、页面按 0 登记，两边永远不是同一个键（R06/R07）。
     */
    val sessionSeriesId: Long get() = sessionStore?.seriesId ?: 0L

    /**
     * 当前尝试创建的输出 sink：重录时作为丢弃兜底（引擎 discardCurrent 已删，重复删幂等）。
     *
     * ⚠ **只在 [beginSession] 赋值一次**，引擎发生分段轮转后它指向的仍是**首段**——那时首段已封段
     * commit，不能无条件删。删除闸门见 `shouldDiscardAbandonedSink`（只删未进停录产物 parts 的那枚）。
     */
    private var sessionSink: OutputSink? = null

    /**
     * 自检已自动重录次数（0 = 首次尝试）；触顶 [MAX_RESTART_ATTEMPTS] 即明确失败。
     * **这是引擎身份，不是重试预算**：同一会话内只增不减（R07 迟到终态的结算键靠它隔离
     * 被判废那次与重录成功那次）。健康检查通过后也不许归零，否则会话键会与旧尝试撞车。
     */
    private var attempt = 0

    /**
     * 当前自检窗口内已用掉的重录次数（只服务 [retryActionOf] 的预算判定）。
     * 健康检查通过后可以归零（自检链结束），绝不影响 [attempt] 的引擎身份。
     */
    private var healthRestartCount = 0

    val status = MutableStateFlow(RecordStatus.IDLE)
    val elapsedMs = MutableStateFlow(0L)
    val volumeDb = MutableStateFlow(MIN_DB - 40f)
    val result = MutableStateFlow<RecordResult?>(null)

    /**
     * 迟到对账带来的结果视图增量（R06：发布等待窗后才 commit 的段、R07：泵线程延迟收尾的终态）。
     * 只用于刷新相册/回看字段——提示已在停录那一刻给过，不重复弹；读走即清（同 [retryNotice]
     * 的 StateFlow 去重口径，不清的话第二次迟到事件发不出来）。
     */
    val lateResult = MutableStateFlow<SessionDelta?>(null)

    /**
     * 换段预提示（2026-10-28 审查加固）：当前段已写字节 ≥ 单段上限 85% 时置真。
     * 50Mbps 档约 9.3 分钟才到 3.5GiB；本项目常态单条 1~4 分钟，练习一般碰不到，
     * 只有 10 分钟以上的边界长录才会踩一次换段腿——提前告知，用户看到换段瞬间的
     * 短促停顿不会当成 bug。数据源是 [RecorderHealth.outputBytes]
     * （两引擎都能报真实字节），不是码率估算；-1（量不到）恒 false。
     * 分段轮转后 outputBytes 回落到新段的小值 ⇒ 提示自然消退，换段后自动重新武装。
     */
    val segNearCap = MutableStateFlow(false)

    /**
     * 自检触发的自动重录文案（资源 id）。UI 侧 collect 后走既有 hint 通道，读走即清——
     * StateFlow 对相等值去重，不清的话同一次会话里的第二次重录置同一 id 再也不会发出来。
     */
    val retryNotice = MutableStateFlow<Int?>(null)

    /**
     * 环境音丢失提示（资源 id，S1-M3-05 收口的可见化出口）：录制中巡检读到引擎
     * [RecorderHealth.ambientLost] 置位即推一次——独立于内录轨的 CaptureTrackLost（那是内录
     * 语义，文案不同），也不占失败通道（录制照常，只是没有环境声音）。
     * UI 侧 collect 后走既有 hint 通道，读走即清（同 [retryNotice] 的 StateFlow 去重口径）。
     */
    val ambientLostNotice = MutableStateFlow<Int?>(null)

    /**
     * 音频降噪"要了却没生效"提示（2026-10-26）：与 [ambientLostNotice] 同型同节奏——录制中巡检
     * 读到引擎置位即推一次，每次录制一条。用户口径：一切自动降档的提示都有必要（这条降的是
     * 用户对"开着降噪"的预期）。
     */
    val denoiseInactiveNotice = MutableStateFlow<Int?>(null)

    /**
     * 同一次录制只提示一次环境音丢失（在录制中巡检里置位）。会话级：[start] 起新录制时复位；
     * 自检重录（attempt++）不复位——用户看到的是"这一次录制"的一条提示，不是每次 attempt 一条。
     */
    private var ambientLostNotified = false

    /** 同一次录制只提示一次「音频降噪未生效」（在录制中巡检里置位，[start] 起新录制时复位） */
    private var denoiseInactiveNotified = false

    /** 起录参数的整束（[SessionArgs]）：start 收一次，自检重录按它整束重放 */
    private class SessionArgs(
        val width: Int,
        val height: Int,
        val fps: Int,
        val sensorOrientation: Int,
        val deviceDegrees: Int,
        val front: Boolean,
        val arcConvert: ArcConvertMode?,
        val captureAudio: Boolean
    )

    fun clearRetryNotice() {
        retryNotice.value = null
    }

    /** UI 读走迟到对账增量后清槽（StateFlow 相等去重：清了才收得到下一次） */
    fun clearLateResult() {
        lateResult.value = null
    }

    /** UI 读走环境音丢失提示后清槽（StateFlow 相等去重：清了才收得到下一次同因事件） */
    fun clearAmbientLostNotice() {
        ambientLostNotice.value = null
    }

    /** UI 读走「降噪未生效」提示后清槽（StateFlow 相等去重：清了才收得到下一次同因事件） */
    fun clearDenoiseInactiveNotice() {
        denoiseInactiveNotice.value = null
    }

    /**
     * PREPARE 期的停止请求（2026-10-07 真机：起录准备需 1~2s——MediaStore insert + 编码器
     * prepare + 挂面等待窗，期间用户点"停止"会落进 onRecordClick 的非 START 守卫被静默吞掉，
     * 表现为"点了一次没反应"）。挂上标记，会话进 START 后立即停——产出 < [RecordProfile.MIN_KEEP_MS]
     * 的按废片删，用户意图（"我不想录了"）照常成立。UI 线程置位、handler 线程消费，@Volatile。
     */
    @Volatile
    private var pendingStop = false

    /**
     * 停止请求的**即时取消标志**（2026-10-13 真机：判废自动重录链是一条不可抢占的单 handler 消息，
     * 链上阻塞步依次是 createPending(≤3s) → prepare → 挂面等待(≤1.5s×2) → 自检窗口(≤3s) → 再重录，
     * 排队的 stopWithGrace 只能等整条链走完——用户点"停止"最长 ~10s 无响应）。stopAsync 在 UI 线程
     * **先置位再排队**，链上检查点见它即让出：重录放弃（abandonAndRestart 开头）、起录中止
     * （beginSession 检查点①②③）、等待窗提前打断（awaitSessionReady/awaitEncoderSurface）。
     * UI 线程写、控制线程读，@Volatile。清零点：stopInternal 收尾完成 / start() 起新会话 / shutdown()。
     */
    @Volatile
    private var stopRequested = false

    /** R01 等待结果：TIMEOUT 必须显式失败。 */
    private enum class WaitOutcome { READY, STOPPED, TIMEOUT }

    /** GL 丢失代号（R05）：UI 写，控制线程及换面回调读。 */
    @Volatile
    private var glLossSeq = 0

    /** 起录时捕获的 GL 代号，同一场录制的自检重录沿用。 */
    @Volatile
    private var sessionGlLossSeq = 0

    /** 上次自动停录巡检时刻（`SystemClock.elapsedRealtime()`；0 = 本会话还没查过）。控制线程单写者。 */
    private var lastAutoStopCheckAt = 0L

    /**
     * 非空 = 自动停录巡检已判定触发、等待 [stopInternal] 消费进 [RecordResult.autoStopReason]
     * （[AutoStopRules.REASON_BATTERY]/[AutoStopRules.REASON_STORAGE]）。控制线程单写者；
     * 置位后巡检短路、[beginSession] 复位，保证一次会话至多触发一次。
     */
    private var autoStopReason: String? = null

    /** PREPARE 期点停止：不吞，记下等会话就绪后立刻停（见 [pendingStop]） */
    fun requestStopWhenReady() {
        pendingStop = true
        Log.i(TAG_UI, "准备期收到停止请求，录制态就绪后立即停")
    }

    /**
     * 本会话的中止信号（控制线程单读）：用户停止请求，**或本会话起录途中发生 GL 上下文丢失**
     * （[glLossSeq] 与本会话起点代号不等）。后者同样走判废收尾——旧引擎的编码面已失效，
     * 本段不可能再出帧，继续 start 只会产出一段定格后尾且报「已保存」的坏片。
     */
    private fun sessionAborted(): Boolean {
        // 用户停止 ∨ 本会话起录途中 GL 上下文丢失：共用同一批检查点与等待窗轮询判据
        return stopRequested || glLossSeq != sessionGlLossSeq
    }

    fun probeFreeSpace(): Long = runCatching { VideoStore(app).freeSpaceMb() }.getOrDefault(0L)

    /**
     * 起录状态机：IDLE → PREPARE →（等会话/编码面就绪）→ START。会话体在 [beginSession]，
     * 自检重录按同一束 [SessionArgs] 重放它（**会话参数不许在重录时重读**：重放同一套才是"从零重启"）。
     */
    @Suppress("LongParameterList")
    fun start(
        width: Int,
        height: Int,
        fps: Int,
        sensorOrientation: Int,
        deviceDegrees: Int,
        front: Boolean,
        arcConvert: ArcConvertMode? = null,
        /**
         * 设备内录第二音轨（批 3）：调用方在**按下录制那刻**从 capture controller 态取
         * （`captureState is CaptureState.Active`）。无默认值：漏挂编译不过（同锚点纪律），
         * 内录接线不许静默丢失。
         */
        captureAudio: Boolean
    ) {
        handler.post {
            if (status.value != RecordStatus.IDLE) {
                Log.i(TAG_UI, "录制已在 ${status.value}，忽略重复 start")
                return@post
            }
            // 先立本次会话身份，再发布 PREPARE。用户看到准备态后发出的停止信号不能被清账。
            pendingStop = false
            stopRequested = false
            sessionGlLossSeq = glLossSeq
            ctrl.setRecordingActive(true)
            status.value = RecordStatus.PREPARE
            ambientLostNotified = false // 环境音提示按"一次录制一条"复位（重录 attempt 间不去重）
            denoiseInactiveNotified = false // 同上：降噪未生效提示也按一次录制一条复位
            activeArcConvert = arcConvert
            activeArcDstFps = if (arcConvert != null) fps else 0
            attempt = 0
            healthRestartCount = 0
            sessionArgs = SessionArgs(width, height, fps, sensorOrientation, deviceDegrees, front, arcConvert, captureAudio)
            sessionStore = VideoStore(app, sessionNamePrefix = com.wotagei.cam.skill.SkillRepository.get(app).currentFileNamePrefix())
            // 系列起始时刻：与 sessionStore 同一刻打点（重录沿用同一会话，不刷新）
            sessionStartedAtMs = System.currentTimeMillis()
            // 返回 false = 起录途中被停止请求打断（半成品已由检查点收走），这里补状态收尾
            if (!beginSession()) stopInternal()
        }
    }

    /**
     * 一次起录会话体（首录与自检重录共用）：建 pending → prepare → 取编码面 → 交给相机 → start。
     * 校验顺序：可重入守卫（在 [start]）→ 余量 → 建 pending → prepare → 取编码面 → 交给相机 → start。
     *
     * 轮询与自检只在**首次尝试**（attempt==0）挂拍：重录时 status 全程保持 START，
     * 既有的 pollTask 自续链与 healthCheckTask 不会因重录而双挂（重录全在同一个 handler 消息里跑完）。
     *
     * 【可中断化（2026-10-13）】返回 `false` = 途中撞上 [stopRequested]（用户已点停）放弃起录：
     * 半成品已由检查点收走（弃 pending / 共用判废收尾），调用方（[start]/[abandonAndRestart]）
     * 据此补一句 [stopInternal] 把状态收回 IDLE。其余出口（含各类 failNow 失败）返回 `true`——
     * 失败路径自会收尾，调用方再补 stopInternal 只会砸掉 ERROR 提示窗。
     */
    private fun beginSession(): Boolean {
        val args = sessionArgs ?: return true
        val store = sessionStore ?: return true
        // 自动停录巡检按会话复位：上一场的触发原因/节流时刻不许带进这一场
        autoStopReason = null
        lastAutoStopCheckAt = 0L
        store.checkFreeSpace()?.let { code ->
            failNow(code); return true
        }
        val renderMode = params.renderMode.value
        val profile = buildProfile(
            args.width, args.height, args.fps, args.sensorOrientation, args.deviceDegrees,
            args.front, renderMode, args.arcConvert, args.captureAudio
        )
        // 首枚 pending insert **有界化**（2026-10-12：此前是本 handler 线程上唯一的无界 MediaProvider
        // 调用，这台机有 30-45s 级卡顿前科——"点录制后卡半分钟才起录/没反应"。同一能力在引擎换段腿
        // 已铺满（BoundedStore），这里是最后一条尾巴）：超 [STORE_CALL_BUDGET_MS] 判起录失败、快门
        // 立即放行，不再无界死等。超时那枚 insert 晚到仍会插进 MediaStore（binder 无取消），
        // 它是 IS_PENDING=1 且文件永远不在盘的孤儿——由既有 StalePendingSweep（龄 ≥1h 冷启清）兜底，
        // 本处不造新回收机制（beginSession 是一次性流程，没有泵路 OneShotHandoff 的常驻消费者）。
        val t0 = SystemClock.elapsedRealtime()
        val insert = BoundedStore("WotaBeginStore").run(STORE_CALL_BUDGET_MS) { store.createPending(0) }
        val costMs = SystemClock.elapsedRealtime() - t0
        val pending: Uri? = when (insert) {
            is Bounded.Done -> insert.value
            Bounded.TimedOut -> null
        }
        Log.i(TAG_UI, "首枚 pending insert 耗时=${costMs}ms 结果=${if (pending != null) "ok" else if (insert is Bounded.TimedOut) "timeout" else "null"}")
        when {
            pending == null && insert is Bounded.TimedOut ->
                Log.e(TAG_UI, "首枚 pending insert 超时（${STORE_CALL_BUDGET_MS}ms 预算）判起录失败；" +
                    "晚到的那行由 StalePendingSweep 兜底清扫")
            costMs > STORE_CALL_BUDGET_MS ->
                Log.w(
                    TAG_UI,
                    "首枚 pending insert 慢于${STORE_CALL_BUDGET_MS}ms（=STORE_CALL_BUDGET_MS 对照引擎有界预算，阈值真机可调）：" +
                        "MediaProvider 同步调用无界，本次 ${costMs}ms"
                )
        }
        if (pending == null) {
            failNow(RecordError.NO_OUTPUT); return true
        }
        // 停止检查点①：pending 已建、引擎未建——用户意图立即生效，弃掉这枚 pending 即走。
        // R05：判据同检查点②③（sessionAborted 含"本会话途中 GL 上下文丢失"），否则丢失落在
        // 这一小段时会被 start() 的清账吞掉，继续建引擎并 start，产出旧引擎零帧的坏段。
        if (sessionAborted()) {
            store.discard(OutputSink.Pending(pending))
            Log.i(TAG_UI, "起录准备期收到停止请求：弃 pending 收场，不再起录")
            return false
        }
        val sink = OutputSink.Pending(pending)
        sessionSink = sink
        val rec = Recorders.create(app, profile, store)
        recorder = rec
        // 会话身份（R07 交付键）与交付通道：迟到发布/泵线程终态回到本页，由 RecordSession
        // 合并去重后补结算（页面退场不影响：结算任务在进程级作用域里跑）。
        // 只有带超时收尾形态的引擎实现该内部接口（MR 路不实现，行为与旧版逐字一致）。
        (rec as? SessionDeliverySink)?.let { deliverySink ->
            deliverySink.bindSession(store.seriesId, sessionStartedAtMs, attempt)
            deliverySink.onSessionDelivery = { delivery ->
                RecordSession.onDelivery(delivery)?.let { lateResult.value = it }
                if (delivery is RecorderDelivery.FinalResult) {
                    Log.i(
                        TAG_UI,
                        "泵线程延迟收尾终态：error=${delivery.result.error} parts=${delivery.result.parts.size}"
                    )
                }
            }
        }
        if (!rec.prepare(profile, sink)) {
            rec.release()
            // prepare 内部已按原因码记日志；这里把余量不足与通用失败区分给 UI
            failNow(store.checkFreeSpace() ?: RecordError.PREPARE_FAILED)
            return true
        }
        // 停止检查点②：引擎已 prepare、面未交相机——走共用判废收尾（停引擎/弃段账目/摘面，
        // 与 abandonAndRestart/GIVE_UP 同一套，禁止另写一份）
        if (sessionAborted()) {
            teardownAbandonedSession(rec)
            return false
        }
        val surface = rec.surface as? Surface
        if (surface == null) {
            rec.stop()
            rec.release()
            failNow(RecordError.NO_OUTPUT); return true
        }
        // 蓝牙内录预校准（A2DP 双音轨才实际执行；失败只返回 false，绝不打断起录）：
        // 必须在编码面交给相机**之前**跑——此时正式采集器尚未 start，临时 AudioRecord 不会与
        // 录制链抢同一路采集。取消信号必须同时看 pendingStop：PREPARE 期点停只置 pendingStop
        // （requestStopWhenReady），只看 stopRequested 会白等满 800ms 并继续 start。
        val preflightCancelled = { sessionAborted() || pendingStop }
        runCatching { rec.preflightAudioSync(preflightCancelled) }
            .onFailure { Log.w(TAG_UI, "预校准异常（已忽略）：${it.javaClass.simpleName} ${it.message}") }
        if (preflightCancelled()) {
            teardownAbandonedSession(rec)
            return false
        }
        if (renderMode == RenderMode.DIRECT) {
            // 交接号只在本次 Surface 进入 repeating 后回执。其他原因的会话重建不能放行这段。
            val firstHandoff = ctrl.setRecordingTarget(surface)
            rec.onInputSurfaceRecreated = { newSurface ->
                val s = checkNotNull(newSurface as? Surface)
                val handoff = ctrl.setRecordingTarget(s)
                check(awaitSessionReady(handoff) == WaitOutcome.READY) { "相机未接纳本次换段编码面" }
            }
            when (awaitSessionReady(firstHandoff)) {
                WaitOutcome.READY -> Unit
                WaitOutcome.STOPPED -> {
                    teardownAbandonedSession(rec)
                    return false
                }
                WaitOutcome.TIMEOUT -> {
                    Log.e(TAG_UI, "首段编码面会话交接未就绪（拒绝乐观 start）")
                    teardownAbandonedSession(rec)
                    failNow(RecordError.START_FAILED)
                    return true
                }
            }
        } else {
            // 转换配置**每段必发**（含 null）：引擎侧的模式/档位账不随停录自清，
            // 按本段是否转换跳过下发的话，关掉转换后的录制仍被上段残留模式暗改
            //（无 sidecar 无前缀，用户无从察觉）。重录也是"新会话"，同样必发
            glProvider()?.setArcMergeMode(profile.arcMergeMode)
            glProvider()?.setArcWeld(
                profile.arcWeld, profile.arcWeldG, profile.arcWeldThreshold, profile.arcWeldMotion
            )
            glProvider()?.setArcConvert(profile.arcConvert, profile.fps)
            glProvider()?.setOutputSurface(
                surface, profile.width, profile.height, profile.fps, profile.fpsNtsc,
                profile.cadenceRetime, profile.cadenceRetimeStepNs
            )
            // 换段重挂：GPU 路 per-codec 输入面随分段轮转换代（引擎在泵线程建好新面后
            // 同步回调），这里与首段同一口径「下发 + 等挂好」，GL 挂好前新段不 start；
            // MrRecorder 默认档（persistent 面被接受）面跨实例不变，引擎永不回调（空挂无害）；
            // 只有 setInputSurface 被 ROM 拒绝的退回路才会随换代回调到这里（面变成实例自建面）
            rec.onInputSurfaceRecreated = { newSurface ->
                (newSurface as? Surface)?.let { s ->
                    // 换段抑制窗口：mark 必须在 setOutputSurface 之前——旧编码面已死（codec.stop）
                    // 而旧绑定还没解，await 的旧谓词此时首查恒真，等它 = 零等待后旧面先于 GL 解绑
                    // 被 release。窗口内 GL 撞死面的失败是拆解伪影，丢几帧可接受（换段点附近丢帧
                    // 好过降级把后半段变成慢放/清掉位次账）；await 落定或超时都必须 clear。
                    val gl = glProvider()
                    gl?.markSegmentRotating()
                    val bound = try {
                        gl?.setOutputSurface(
                            s, profile.width, profile.height, profile.fps, profile.fpsNtsc,
                            profile.cadenceRetime, profile.cadenceRetimeStepNs
                        )
                        awaitEncoderSurface(s)
                    } finally {
                        gl?.clearSegmentRotating()
                    }
                    // 同步回调失败由 Recorder 弃掉本段并结算前面的段。
                    if (!bound) {
                        throw IllegalStateException("GL 未绑定本次换段编码面")
                    }
                }
            }
            // 首段：先确认相机会话本身可出帧（R01），再要求编码面确实挂到**本次** Surface 上。
            // R01：expected=surface —— 首段也必须是「本段编码面已挂」，不能沿用「任意面已绑定」
            // 的乐观谓词：换代后旧绑定可能尚未解绑，首查恒真，编码器会把帧写进已死的旧面。
            when (awaitSessionReady()) {
                WaitOutcome.READY -> Unit
                WaitOutcome.STOPPED -> {
                    teardownAbandonedSession(rec)
                    return false
                }
                WaitOutcome.TIMEOUT -> {
                    Log.e(TAG_UI, "首段相机会话未就绪（拒绝乐观 start）")
                    teardownAbandonedSession(rec)
                    failNow(RecordError.START_FAILED)
                    return true
                }
            }
            if (!awaitEncoderSurface(surface)) {
                if (sessionAborted()) {
                    teardownAbandonedSession(rec)
                    return false
                }
                Log.e(TAG_UI, "首段编码面未在预算内挂载到本次 Surface（拒绝乐观 start）")
                teardownAbandonedSession(rec)
                failNow(RecordError.START_FAILED)
                return true
            }
        }
        // 停止检查点③：面已下发、等待窗结束（含被停止提前打断）——rec.start 前最后一道闸，
        // 收尾与检查点②同一套共用判废收尾
        if (sessionAborted()) {
            teardownAbandonedSession(rec)
            return false
        }
        rec.start()
        status.value = RecordStatus.START
        // 准备期挂着的停止请求在此消费：先让按钮走完"进录制态"的一拍再立即停，
        // 比在 PREPARE 里中断半成品会话（拆 pending/编码器）安全且语义等价。
        // 走 stopAsync（带宽限）：此处 elapsed≈0 是「stop 过快废片」的最典型现场，宽限凑满
        // 再收尾；同 looper post 按序执行，"让一拍"的原语义不变
        if (pendingStop) {
            pendingStop = false
            stopAsync()
            return true
        }
        // 轮询只挂一次：重录(attempt>0)复用已在跑的 pollTask 自续链，重挂会让时长/音量条翻倍刷新
        if (attempt == 0) {
            polling = true
            handler.post(pollTask)
        }
        handler.post(healthCheckTask)
        Log.i(
            TAG_UI,
            "record start attempt=$attempt ${profile.width}x${profile.height}@${profile.fps} gpu=${profile.useGpu} " +
                "hint=${profile.orientationHint} audio=${profile.audioEnabled} " +
                "capture=${profile.captureAudio}"
        )
        return true
    }

    /** 非阻塞停止（ON_PAUSE 用）：投递到工作线程，避免卡主线程 */
    fun stopAsync() {
        // 先置即时信号再排队：重录链在阻塞步之间看 [stopRequested] 让位（点停止不再等整条链），
        // 正常宽限收尾仍由排队的 stopWithGrace 完成（宽限语义不变，maybeAutoStop 同样受益）
        stopRequested = true
        handler.post { stopWithGrace() }
    }

    /**
     * 相机设备被系统收回时的自动停录入口（观察钩子见录制页 composable 的设备态订阅）。
     * 与电量/存储巡检**同一条收尾通道**：置 [autoStopReason] 后走 [stopAsync] 正常停录，
     * 「已录部分已保存」由结果文案分派（`cam_record_saved_auto_camera_lost`）表达。
     *
     * **不许走 error 通道**：error 非空会让 [RecordResult.ok] = false，用户以为整场什么都没留下。
     * 重入双层：观察侧转移检测保证单发（命中即把上一拍更新为 CLOSE），这里再按 [autoStopReason]
     * 短路兜底——电量/存储先触发时相机丢失不再改写原因（同类收尾不叠两个原因）。
     * 投到控制线程执行：[autoStopReason] 是控制线程单写者（与巡检同纪律）。
     */
    fun onCameraLost() {
        handler.post {
            if (status.value != RecordStatus.START || autoStopReason != null) return@post
            autoStopReason = AutoStopRules.REASON_CAMERA_LOST
            Log.w(TAG_UI, "自动停录：相机设备被系统收回（已录部分按正常产物收尾）")
            stopAsync()
        }
    }

    /**
     * GL 渲染上下文丢失时的自动停录入口（R05；观察钩子见录制页 composable 的
     * [com.wotagei.cam.camera.CameraController.glContextLost] 订阅）。
     *
     * 为什么必须显式停：`EGL_CONTEXT_LOST` 是终态，所有权方整条换掉引擎实例后，本段编码器的
     * 输入面仍绑在**旧**引擎的 EGLSurface 上——新引擎既不会、也不该接管这枚面（中途换面会让
     * 容器时间轴断轨）。本段不可能再有新帧，继续录只会让尾部定格、结果却报「已保存」。
     *
     * 与 [onCameraLost] 同一条**正常收尾**通道（error 保持 null），原因用独立的
     * [AutoStopRules.REASON_GL_CONTEXT_LOST]（不复用「相机被收回」——那是另一件事）。
     * 覆盖两种在途形态：
     * - START：已写数据照常封口保存，原因随结果交 UI；
     * - PREPARE：起录链可能正卡在入库/挂面等待窗——先置 [stopRequested]（@Volatile）让检查点
     *   与等待窗立刻让位，再由控制线程的检查点②/③走共用判废收尾，本段不 start。
     * 一次会话至多一条原因：autoStopReason 短路（先到的电量/存储/相机丢失不被覆盖）。
     */
    fun onGlContextLost() {
        // 即时信号先于排队（同 stopAsync 的纪律）：PREPARE 等待窗最长 1.5s×N，只靠排队消息
        // 要等整条起录链走完才生效；置位后就绪等待和起录检查点立即让出。
        glLossSeq++
        stopRequested = true
        handler.post {
            if (glLossSeq == sessionGlLossSeq) return@post
            when (status.value) {
                RecordStatus.START -> {
                    if (autoStopReason != null) return@post
                    autoStopReason = AutoStopRules.REASON_GL_CONTEXT_LOST
                    Log.w(TAG_UI, "自动停录：GL 渲染上下文丢失（已录部分按正常产物收尾）")
                    // 与 stopAsync 同一条宽限通道（起的太快就停会废片），stopRequested 已置
                    stopWithGrace()
                }
                RecordStatus.PREPARE -> Log.w(TAG_UI, "起录准备期 GL 上下文丢失：等待窗/检查点中止本段起录")
                // IDLE（start 已投递未执行）/ STOPPING（已在收尾）/ ERROR：无事可做；
                // stopRequested 由 start 起新会话或 stopInternal 收尾清账
                else -> Unit
            }
        }
    }

    /**
     * 带宽限的停止收尾（判据 [AutoStopRules.stopGraceDelayMs]）：START 态且已录时长不足
     * [AutoStopRules.STOP_GRACE_MS] 时，把真正的 [stopInternal] 推迟到宽限线再执行——
     * MediaRecorder/MediaCodec 起跑后极快 stop 会抛异常废片（OpenCamera 实证 + 本仓 MR 路
     * stop 抛 RuntimeException 现状），用户「点录又秒点停」得到的是正常收尾（极短成片或按
     * 既有 keep 判据判废），而不是一条 STOP_FAILED。
     * 状态读取全部留在控制线程（本函数只在 handler looper 上跑）；宽限窗口内重复点停安全：
     * stopInternal 对 `recorder == null` 幂等早退。巡检触发的自动停录时长必然超限，不经此路。
     * [shutdown]（退页同步收尾）**不**走宽限——3s latch 预算吃不起延迟。
     */
    private fun stopWithGrace() {
        val rec = recorder
        val grace = if (rec != null && status.value == RecordStatus.START) {
            AutoStopRules.stopGraceDelayMs(rec.elapsedMs)
        } else 0L
        if (grace > 0L) {
            Log.i(TAG_UI, "停止宽限：再等 ${grace}ms 收尾（stop 过快防废片）")
            handler.postDelayed({ stopInternal() }, grace)
        } else {
            stopInternal()
        }
    }

    /** 退出页面：同步收尾，保证文件写完、pending 清掉之后再让相机释放 */
    fun shutdown() {
        // 收尾在工作线程排队完成（quitSafely 保证已入队任务跑完再退线程）。
        // 2026-10-30 全面审查 🟡-2：此前这里是主线程 `latch.await(3s)`——长录制停录时
        // moov 收尾写盘在容器慢盘上顶到 3 秒，就是一次最长 3 秒的主线程卡顿，而这段代码
        // 正好跑在"快速返回"的高频路径上（onDispose）。现在主线程只投递，超时监控挪到
        // 旁路线程：只留日志，不阻塞任何人；quitSafely 本身保证收尾一定会完成。
        val latch = CountDownLatch(1)
        handler.post {
            stopRequested = false // 退页收尾：清掉取消信号（本路不走检查点，直接完整停录）
            runCatching { stopInternal() }
            latch.countDown()
            thread.quitSafely()
        }
        Thread({
            val ok = runCatching { latch.await(3, TimeUnit.SECONDS) }.getOrDefault(false)
            if (!ok) Log.w(TAG_UI, "录制收尾超过 3s 尚未完成（后台继续收尾），页面已先行退出")
        }, "WotaRecFinalizeWatch").start()
    }

    fun clearResult() {
        result.value = null
    }

    // ------- 以下都在工作线程执行

    /**
     * 200ms 轮询任务。写成 `object : Runnable` 而不是 `Runnable { … postDelayed(pollTask) }`：
     * 后者在自身初始化表达式里引用 `pollTask`，省略类型标注会撞上递归类型检查，
     * 补上类型标注又会被判「变量未初始化」；用匿名对象体，重投时直接 `this` 自引用。
     */
    private val pollTask: Runnable = object : Runnable {
        override fun run() {
            val rec = recorder
            if (!polling || rec == null) {
                // 停录/轮询结束必须清掉换段预提示，否则下一场录制前顶栏还挂着上一场的旧行
                if (segNearCap.value) segNearCap.value = false
                return
            }
            // 取引擎当前 attempt 的真实时长——重录跳回 00:00 是**有意为之**（2026-10-14 用户裁决）：
            // 被弃段不进成片，显示值必须与最终成片时长同口径，不掺任何跨 attempt 基线
            elapsedMs.value = rec.elapsedMs
            volumeDb.value = AudioProbe.dbOf(rec.amplitude())
            // 换段预提示：真实写入字节（不是估算）对上限；分段轮转后自然回落重新武装
            segNearCap.value = segmentCapApproached(rec.health().outputBytes)
            maybeAutoStop()
            if (status.value == RecordStatus.START) handler.postDelayed(this, POLL_MS)
        }
    }

    /**
     * 自动停录巡检（OpenCamera 机制，2026-10-12，判据核见 [AutoStopRules]）：每
     * [AutoStopRules.CHECK_INTERVAL_MS] 查一次电量与当前卷可用空间，任一判据命中 →
     * 置 [autoStopReason] 并走 [stopAsync] **正常收尾**——trailer/sidecar/入库全走既有通道，
     * 宁早停出一个完整文件，不赌「设备关机/磁盘被写满那一刻还能收尾」（那两种收不了尾的
     * 场景都是整段废片）。
     * 只活在 [pollTask]（本就只在 START 态自续）；触发一次即短路，[beginSession] 复位。
     */
    private fun maybeAutoStop() {
        if (autoStopReason != null) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastAutoStopCheckAt < AutoStopRules.CHECK_INTERVAL_MS) return
        lastAutoStopCheckAt = now
        val batteryPct = readBatteryPct()
        if (AutoStopRules.batteryStopNeeded(batteryPct)) {
            autoStopReason = AutoStopRules.REASON_BATTERY
            Log.w(TAG_UI, "自动停录：电量 ${batteryPct}% ≤ ${AutoStopRules.BATTERY_STOP_PCT}%")
        } else {
            val freeMb = sessionStore?.freeSpaceMb() ?: Long.MAX_VALUE
            if (AutoStopRules.storageStopNeeded(freeMb)) {
                autoStopReason = AutoStopRules.REASON_STORAGE
                Log.w(TAG_UI, "自动停录：可用 ${freeMb}MB < ${WotaTiers.MIN_FREE_MB}MB")
            }
        }
        if (autoStopReason != null) stopAsync()
    }

    /**
     * 电量读数（%）：粘性 ACTION_BATTERY_CHANGED 广播（注册即回、不持 receiver、无权限需求）。
     * 读不出（广播未到 / EXTRA 缺失）返回 -1，判据侧按「不停」处理——宁可漏一次巡检，
     * 不拿无效读数误停正在录的内容。
     */
    private fun readBatteryPct(): Int {
        return runCatching {
            val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return -1
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) -1 else level * 100 / scale
        }.getOrDefault(-1)
    }

    /**
     * 自检拍（约 180ms 一拍）。与 [pollTask] 同款匿名对象体：重投时自引用，不撞递归类型检查。
     */
    private val healthCheckTask: Runnable = object : Runnable {
        override fun run() {
            healthCheckLoop()
        }
    }

    /**
     * 录制中途「引擎判废看门狗」（每 [POLL_MS] 一拍，**起录自检确认健康之后**才挂）。
     *
     * 存在理由（2026-10-08 真机缺陷的次生缺陷）：引擎在录制**中途**判废时只在自己内部记账
     * （[com.wotagei.cam.record.MrRecorder] 的 failNow 置错误码 + ERROR 态、
     * [com.wotagei.cam.record.CodecRecorder] 的泵循环退出），UI 侧 status 仍是 START、计时冻结、
     * 屏幕上一个字都没有。真机「第二次换段失败」现场正是"计时恒 00:14、文件数不涨、无任何提示"，
     * 用户既不知道录废了、也没有任何收尾（本次根因已修，但同类静默失败不该再无声）。
     *
     * 【判定走纯函数】[engineWatchdogTrips]：只有录制态 + 引擎报了错误码才动作；非录制态的错误码
     * 归停止/失败收尾路径自己写进 RecordResult，看门狗插手会与 stop 抢着拆引擎。
     * 【收尾走 stopInternal 而不是 failNow】stopInternal 会把引擎错误码写进 result 并**带上本会话
     * 已提交的分段**，UI 侧走既有失败提示通道（recordResultText）把原因亮出来；failNow 只造一个
     * 无产物的失败结果，用户已录好的段落信息全丢。
     * 【为什么只挂在 HEALTHY 之后】起录窗口内的失败归自检管（那里有"自动重录"语义，attempt 有上界），
     * 看门狗抢在自检前面收尾会把自动重录挤掉（信号可从首拍起就带错误码）。
     * 【为什么不会误杀换段】三者同在 handler 控制线程的消息队列上：换段途中 engineError 的瞬时值
     * （stop 抛过一次 STOP_FAILED、新段起始又清掉）在两拍之间根本不可见——这正是"事实同线程"的用法。
     * 【只读不碰】每拍只读引擎的 @Volatile 字段快照（MR 加一次 `Os.fstat`），不写文件、不调引擎。
     */
    private val engineWatchdogTask: Runnable = object : Runnable {
        override fun run() {
            val rec = recorder
            if (!polling || rec == null) return
            val recording = status.value == RecordStatus.START
            val err = if (recording) rec.health().errorCode else null
            if (engineWatchdogTrips(recording, err)) {
                Log.w(TAG_UI, "录制中途引擎判废（$err），立即收尾并把失败亮给用户")
                stopInternal()
                return
            }
            // 环境音丢失提示（S1-M3-05 收口的可见化出口）：引擎 [RecorderHealth.ambientLost] 置位
            // （起录没建起来/中途死亡/换段重建失败）即推一条提示，同一次录制只推一次。排在判废
            // 之后：那一拍引擎已判废时收尾优先（结果层自带文案），提示不再叠发。
            // 健康读数在 Codec 路只是 @Volatile 字段快照（本拍第二次读，与上面那次同帧）
            if (recording && !ambientLostNotified && rec.health().ambientLost) {
                ambientLostNotified = true
                ambientLostNotice.value = R.string.cam_ambient_lost_tip
                Log.w(TAG_UI, "环境音轨丢失（引擎置位）：提示一次，结果文案另有附注")
            }
            // 音频降噪「要了却没生效」（2026-10-26）：同一拍、同一条提示通道、同一次一条。
            // 排在环境音丢失之后：那一件是"没有环境音"，比"降噪没生效"更重，先报重的
            val healthNow = rec.health()
            if (recording && !denoiseInactiveNotified && healthNow.denoiseInactive) {
                denoiseInactiveNotified = true
                denoiseInactiveNotice.value = R.string.denoise_audio_unsupported_tip
                Log.w(TAG_UI, "音频降噪未生效（引擎置位）：提示一次")
            }
            if (recording) handler.postDelayed(this, POLL_MS)
        }
    }

    /**
     * 起录自检：起录后**两档窗口**内问引擎"真在产出吗"（三格见 [com.wotagei.cam.record.healthVerdict]）。
     * 判废且还有机会就 [abandonAndRestart] 从零重录；触顶走 [RecordError.SELF_CHECK_FAILED]。
     * 健康即停检查（只清自检重试预算 [healthRestartCount]；[attempt] 是引擎会话身份，单调不回退）。
     * 全部在 handler 线程执行，与 [beginSession] 同一线程无竞争。
     *
     * 【窗口口径】视频路（`videoTrackAdded`）吃短窗 [VIDEO_WINDOW_MS]：编码器 1.2s 都没建起来
     * （EGL_BAD_ALLOC 那次）短窗即抓。含音轨就绪的完整三格吃长窗 [FULL_WINDOW_MS]：`muxer` 启动要等
     * 环境/内录轨 addTrack，音轨首包晚（部分机型 playback capture 无音频在播时不回缓冲）只是"慢"，
     * **不许拿视频窗误杀**——本窗口只在"确实没起来"时弃段，不对慢启动做惩罚。
     *
     * 【覆盖边界（不许含糊）】两路引擎各吃各的信号、汇进同一个判定动作：
     * - **CodecRecorder 路**（fps>MR 上限 / 光弧修复 / 内录）有逐缓冲回调 → [healthVerdict] 的完整三格；
     * - **MediaRecorder 路**（30/60fps 常规档）无逐缓冲回调（三格恒 false）→ [streamHealthVerdict] 的
     *   产出活性（`Os.fstat(fd).st_size` 是否长到 `MIN_OUTPUT_BYTES`）——正是"跳完一整段才发现录废了"
     *   那条路，现在也有健全性自检（此前只认错误码，静默零帧抓不到）。
     *
     * 【覆盖边界（说清"自检管到哪"）】自检只覆盖**起录窗口内"确实在写"这件事**：`fstat` 读数可疑
     * （< `MIN_OUTPUT_BYTES`）时另查一次 MediaStore `SIZE` 交叉核对，两源都量不到才认不可观测。
     * **过了窗口后停帧不在自检范围**——HEALTHY 即停止轮询是既定设计（若无谓地全程轮询，只会白白
     * 占用 IPC 与线程，并不能救回已经录进去的画面）。窗口之后仍有一条[engineWatchdogTask]在跑，
     * 但它只认**引擎自报的错误码**（换段准备失败、引擎回调报错、自研泵循环退出），同样不追"还在录
     * 但不长个"的停帧态——那条边界没变，别把两者混成一句"全程都有自检"。
     *
     * 副作用核对：HEALTHY 前会多跑约 2 秒（3s 内每 [HEALTH_TICK_MS] 一拍），但这只是读引擎的
     * `@Volatile` 字段快照，**不触碰录制本身**（不写文件、不调引擎、不改会话）。
     */
    private fun healthCheckLoop() {
        if (!polling || status.value != RecordStatus.START) return
        val rec = recorder ?: return
        val h = rec.health()
        val window = RecordHealthWindow(VIDEO_WINDOW_MS, FULL_WINDOW_MS, MAX_RESTART_ATTEMPTS)
        val verdict = if (h.milestonesObservable) {
            healthVerdict(
                firstVideoSample = h.firstVideoSample,
                muxStarted = h.muxStarted,
                videoTrackAdded = h.videoTrackAdded,
                errorCode = h.errorCode,
                elapsedInWindowMs = h.elapsedMs,
                window = window
            )
        } else {
            // MediaRecorder 路：无三格信号，改判产出活性。fd 直读（Os.fstat）便宜但依赖 FUSE 行为，
            // 只在读数可疑（< 门槛）时才多花一次便宜 IPC 查 MediaStore SIZE 交叉核对——健康路径
            // （早已 >=64KiB）不多花任何 IPC。两源都量不到才算不可观测（resolveOutputBytes → -1）。
            // 用 sizeOfOrUnknown（量不到回 -1）而非 sizeOf（量不到回 0）：后者会把一次查询失败
            // 误译成"零字节"，在窗口末把"量不到"误杀成"没在写"。
            var bytes = h.outputBytes
            if (bytes < MIN_OUTPUT_BYTES) {
                // 【待复核前提·不是恒等式】这行交叉核对**假设"首段即当前段"**：它查的是 sessionSink 的
                // provider 尺寸，而 sessionSink 只在 beginSession 赋值一次、恒指本 attempt 的**首段**。
                // 若引擎发生分段轮转且自检仍在跑，provider 源读到的是**已 commit 首段的大尺寸**，会把
                // "当前段没在写"误喂成 HEALTHY。此前提成立的边界 = 自检窗口 ≪ 分段轮转耗时。
                // **当前不可达**：窗口 3s vs 轮转数百秒（MR 阈值 = MAX_FILE_BYTES 3.5GiB，逼近上限才回调
                // 换段；顶档 50Mbps 也要约 10 分钟，常态单条 1~4 分钟的练习不会触发）。
                // **调大窗口或调小轮转阈值时必须重新审视这一处**。
                // （同类"sessionSink 恒指首段"的坑另见 shouldDiscardAbandonedSink 的显式闸门。）
                // 【性能留意】可疑路径上每拍（HEALTH_TICK_MS=180ms）一次 ContentResolver.query，3s 窗口最
                // 多约 17 次，跑在 RecordRunner.handler 控制线程（与 stop/beginSession 同一消息队列）；正常
                // 路径（fstat 已 >= MIN_OUTPUT_BYTES）0 次 IPC。设备 provider 慢时这些查询会给排在后面的
                // stop 等消息带来排队延迟——只记事实，不为此改代码。
                bytes = resolveOutputBytes(bytes, sessionStore?.sizeOfOrUnknown(sessionSink) ?: -1L)
            }
            streamHealthVerdict(
                bytesWritten = bytes,
                errorCode = h.errorCode,
                elapsedMs = h.elapsedMs,
                window = window
            )
        }
        when (verdict) {
            HealthVerdict.WAIT -> handler.postDelayed(healthCheckTask, HEALTH_TICK_MS)
            HealthVerdict.HEALTHY -> {
                // 只清自检重试预算；`attempt` 是当前引擎的会话身份，**不许回退**：
                // 重录到 attempt 1 后若归零，停录登记会与 attempt 0 的迟到终态撞键，
                // 缓冲里的失败结论会把这次成功会话洗成失败（R07/Y21 漏交付）。
                healthRestartCount = 0
                // 起录窗口内的健全性已确认：从这里起交给录制中途看门狗（引擎中途判废不再无声）。
                // 自检链自身到此结束（不再重投），看门狗是**另一条**自续链，只认错误码。
                handler.post(engineWatchdogTask)
            }
            HealthVerdict.UNHEALTHY -> when (retryActionOf(healthRestartCount, window, verdict)) {
                RetryAction.RESTART -> abandonAndRestart()
                RetryAction.GIVE_UP -> {
                    Log.w(TAG_UI, "录制自检未过且重录触顶（attempt=$attempt code=${h.errorCode}）")
                    // 入口守卫（rec = recorder ?: return）保证此刻引擎必然还在 START 态录着：
                    // 必须先走与自动重录同一套收尾（停引擎/弃段账目/摘面）再宣告失败。裸调 failNow
                    // 只清 polling/recorder 两个引用位，引擎会继续编码收音、pending 永不 discard、
                    // 之后的 MAX_FILE_BYTES 轮转还会按"errorCode=null 够长即 keep"把这个废会话的
                    // 后续段 commit 进相册。顺序不许反（先 failNow 再收尾 = 收尾撞早退失守）。
                    teardownAbandonedSession(rec)
                    failNow(RecordError.SELF_CHECK_FAILED)
                }
                RetryAction.NONE -> Unit
            }
        }
    }

    /**
     * 丢弃当前未成形的段、从零重启一次录制会话（不是续录、不是修补）。
     *
     * 停录+弃段账目+摘面交给 [teardownAbandonedSession]（与自检触顶的 GIVE_UP 分支共用同一套，
     * 禁止两处各写一份漂移）；这里只留重录侧的会话账目：attempt++ → [beginSession] 重放同一束
     * 会话接线（`setArcConvert`/`setOutputSurface` 每段必发，GPU/capture 轨随新会话重建）。
     *
     * 【停止检查点（2026-10-13）】进函数先问 [stopRequested]：用户已点停就不再重录——本段按判废
     * 语义丢弃、立即收尾回 IDLE。这是重录链上最重要的让位点：真机上"判废循环里点停止 ~10s 无响应"
     * 的主出口就是它（否则要等 beginSession 全链 + 下一轮自检窗口走完）。
     */
    private fun abandonAndRestart() {
        val rec = recorder
        if (rec == null) {
            failNow(RecordError.SELF_CHECK_FAILED); return
        }
        // 停止检查点（判废后、重录前）：见类注。teardownAbandonedSession 不改 status，
        // 收尾由 stopInternal 完成（此刻 recorder 已 null，走幂等早退把 START 收回 IDLE）
        if (stopRequested) {
            Log.i(TAG_UI, "自检未过且用户已请求停止：丢弃本段并收尾，不再自动重录")
            teardownAbandonedSession(rec)
            stopInternal()
            return
        }
        Log.i(TAG_UI, "录制自检未过，丢弃本段并自动重录（第 ${attempt + 1} 次重录）")
        teardownAbandonedSession(rec)
        attempt++
        healthRestartCount++
        retryNotice.value = R.string.record_auto_retry
        // 返回 false = 重录途中被停止请求打断（检查点①②③已收走半成品），补状态收尾
        if (!beginSession()) stopInternal()
    }

    /**
     * 停掉还在录的引擎并清账摘面——判废后的**共用收尾**，[abandonAndRestart]（自动重录）与
     * `healthCheckLoop` 的 GIVE_UP 分支（触顶宣告失败）两处调用，逐字同一顺序。
     *
     * 拆解顺序**逐条复刻 [stopInternal] 的既有纪律**：停止期先置位 → MEND 滞留帧冲刷 →
     * `rec.stop()`（引擎 discardCurrent 删 pending）→ `rec.release()` → discard 兜底
     * （**只删未进停录产物 parts 的那枚 sink**，闸门理由见 `shouldDiscardAbandonedSink`）→
     * **摘编码面**（GL 不许再往已释放的面上画，晚到 runnable 撞死面是修过的竞态）。
     * 不含重录侧账目（attempt/notice/beginSession），也不改 status——调方各按己意收尾。
     */
    private fun teardownAbandonedSession(rec: Recorder) {
        glProvider()?.markRecordTearingDown()
        if (activeArcConvert == ArcConvertMode.MEND) {
            val flushed = glProvider()?.flushArcPending() ?: 0
            if (flushed > 0) Log.i(TAG_UI, "arc pending flushed=$flushed")
        }
        // **先声明弃段意图，再停录**：MR 路判废的主形态是"一直在录但没写出数据、errorCode 仍为 null"，
        // 只靠停录的 keep 语义（errorCode==null && 够长即 keep）会把这段近空/不可播的坏片 commit 进
        // 相册，且它一旦进 parts，下面的 shouldDiscardAbandonedSink 就再也兜不到。顺序不许反——先停
        // 后弃的话引擎已按 keep 判过、弃段意图来不及生效。详见 Recorder.abandonCurrentSegment
        rec.abandonCurrentSegment()
        val stopped = rec.stop()
        rec.release()
        recorder = null
        // 兜底：被弃段的 pending 引擎已删（丢段不产 sidecar），这里重复删一次是幂等的。
        // **但有闸门**（见 shouldDiscardAbandonedSink 的注释）：sessionSink 只在 beginSession 赋值一次，
        // 引擎一旦分段轮转，它指向的已是**已 commit 的首段**——那时再删就是删用户成片。
        // 所以只删「不在本次停录产物 parts 里」的那一枚（未成形/被引擎判废的那种）。
        val sinkKey = when (val s = sessionSink) {
            is OutputSink.Pending -> s.uri.toString()
            is OutputSink.File -> s.f.absolutePath
            null -> null
        }
        val producedKeys = stopped.parts.mapNotNull { it.uri?.toString() ?: it.path }
        if (shouldDiscardAbandonedSink(sinkKey, producedKeys)) sessionStore?.discard(sessionSink)
        sessionSink = null
        // 摘面与 stopInternal 同口径：新会话起来前 GL 不得再碰旧编码面
        if (params.renderMode.value == RenderMode.DIRECT) ctrl.setRecordingTarget(null)
        else glProvider()?.setOutputSurface(null, 0, 0)
    }

    private fun stopInternal() {
        val rec = recorder
        if (rec == null) {
            polling = false
            if (status.value != RecordStatus.IDLE) status.value = RecordStatus.IDLE
            // 幂等早退也是"停止收尾完成"：取消信号在此清账（调用方多为检查点让出后的补收尾）
            stopRequested = false
            ctrl.setRecordingActive(false)
            return
        }
        polling = false
        status.value = RecordStatus.STOPPING
        // 收尾身份由会话持有：系列号来自本会话 store（空首段也有身份），练习武装取"停录那一刻"
        // 的快照——release/迟到收尾再久，也不许拿后来变过的桥态给同一场录制二次交付。
        val practiceArmedAtStop = ComparePractice.armed
        // 停止期先于一切拆解动作置位：此后 GL 侧任何编码失败都是「面已死」的拆解伪影而非
        // 会话中真失败，引擎侧 degradeArcConvert 看到该位不再清账换模式——否则晚到的帧撞死面
        // （codec.stop 即输入面失效 → swap EGL_BAD_ALLOC）会触发降级，把已记好的位次账/实测帧率
        // 清掉（sidecar drops 归零、成片名丢前缀，r09 实测）。下一段录制 start 必发 setArcConvert 复位。
        glProvider()?.markRecordTearingDown()
        // MEND 滞留帧先冲刷（编码器还活着），否则停止瞬间必丢最后一枚输出帧。
        // flushArcPending 是真同步屏障：runnable 执行完才返回，超时则自行撤销冲刷
        if (activeArcConvert == ArcConvertMode.MEND) {
            val flushed = glProvider()?.flushArcPending() ?: 0
            if (flushed > 0) Log.i(TAG_UI, "arc pending flushed=$flushed")
        }
        val out = rec.stop()
        // release 失败不许吞掉会话登记：登记与迟到对账是泵线程终态的唯一认领口。
        runCatching { rec.release() }.onFailure { Log.w(TAG_UI, "停录 release 失败（泵线程/资源自收）：${it.message}") }
        recorder = null
        // R06/R07 收尾责任：停录线程在结果交出前**登记会话并发起首次结算**（不依赖页面 collect——
        // 退页/取消会让那条协程整段消失）。页面只消费同一所有者的增量（含这里当场权威的那份），
        // 不再自行结算；迟到发布（R06）与泵线程延迟终态（R07）经 onSessionDelivery 合并补账。
        runCatching {
            RecordSession.record(
                backend = AndroidTakeSettlementBackend(dbProvider()),
                seriesId = sessionSeriesId,
                startedAtMs = sessionStartedAtMs,
                result = out,
                practiceArmed = practiceArmedAtStop,
                attempt = attempt,
                onDelta = { d -> lateResult.value = d }
            )
        }.onFailure { Log.w(TAG_UI, "会话登记失败（归组/练习交付走页面路径兜底）：${it.message}") }
        // 换段受阻账（2026-10-08 真机缺陷）：这台 ROM 吞掉应用日志，"哪一环卡住、丢了多久"只能靠
        // 落盘账目分辨。只在真出事时写（失败码或丢过内容），与成片同目录，adb 直接 pull。
        // 降级段（error 已置空、degradedCode 有值，如收尾抽干超时但容器收尾正常）同样落账：
        // UI 那句"末尾可能不完整"背后到底出了什么，只有这条账目留得住
        val muxDiag = out.muxDiag
        if (RotateFailLog.shouldLog(out.error, out.lostMs) || muxDiag.isNotEmpty() || out.degradedCode != null) {
            val dir = out.path?.let { File(it).parentFile } ?: app.getExternalFilesDir(null)
            val line = rotateFailLedgerLine(
                stamp = SimpleDateFormat("yyyy-MM-dd_HH:mm:ss", Locale.US).format(Date()),
                parts = out.parts.size,
                durationMs = out.durationMs,
                lostMs = out.lostMs,
                // 已重建接住的 muxer 写失败也要带快照（否则"成功了"就什么线索都没了）；
                // 降级码排在它之前：段被保留过、诊断码就是它
                code = out.error
                    ?: out.degradedCode
                    ?: if (muxDiag.isNotEmpty()) muxRecoveredCode(muxDiag) else "OK_WITH_LOSS",
                latePending = out.latePending,
                restarts = out.segmentRestarts
            )
            if (dir != null && RotateFailLog.append(dir, line)) Log.i(TAG_UI, "换段受阻账：$line")
        }
        // 被抽帧位次 sidecar（2026-10-03 定版：抽帧时把位置记下来）。纯档案/调试用途——
        // 仅抽帧模式的画面已弃、播放器无法事后补弧；弧连续由 MEND 模式在录制时完成。
        val convert = activeArcConvert
        activeArcConvert = null
        if (convert != null && out.error == null) {
            val path = out.path
            // sidecar 是否真写出去了：写成功才谈"归位"（提到外层作用域——归位块在前缀改名之后，
            // 必须能看见这个标志，而不是嵌进内层 if 里各管一段）
            var sidecarWritten = false
            // sidecar 落库通道：file = 共享目录直写（可归位）；mediastore = 兜底（按最终名落库）
            var sidecarChannel = "none"
            var sidecarStorePending: ArcDropLog? = null // File 通道失败时的兜底挂起件
            if (path != null) {
                val drops = glProvider()?.drainArcDrops() ?: emptyList()
                // 段清单（2026-10-04 裁决）：录制器逐段已写视频样本数 → {segment,first,count}，
                // 排查者凭 first/count 对段与位次（注意：drops 的 k 是段内位次、只含最后一段，
                // 换段清账的跨段失真见 ArcDropLog 类注——first/count 才是跨段真实口径）。
                // first 按段账前缀和取（丢弃段恒在尾段，前缀和即真实全局起点）。只加字段：
                // sidecar 仍在首段原名旁写入，写/搬/删时序一字不动，也不新增文件
                val segs = out.parts.map { part ->
                    ArcDropSegment(
                        segment = part.partIndex,
                        first = out.segVideoSamples.take(part.partIndex).sum(),
                        count = out.segVideoSamples.getOrNull(part.partIndex) ?: 0,
                        // 换段丢帧账（2026-10-08 真机缺陷修复）：这一段开始之前那次换段腿里丢掉的
                        // 时长（引擎逐段记账，索引同 segVideoSamples）。0 = 没丢（不落键）。
                        // 用户事后可查"这段前面丢了 N 秒"，与 UI 侧的 ROTATE_STALL 提示互补
                        lostMs = out.segLostMs.getOrNull(part.partIndex) ?: 0L
                    )
                }
                val log = ArcDropLog(
                    mode = convert.name.lowercase(), dstFps = activeArcDstFps,
                    drops = drops, segments = segs
                )
                sidecarWritten = ArcDropLog.writeTo(path, log)
                if (sidecarWritten) sidecarChannel = "file"
                // File 通道失败 ⇒ MediaStore 兜底**挂起**（2026-10-26 反馈附A）：共享目录的非媒体
                // 文件直写在 Android 11+ 部分机型被拒（dada/vivo 实测）。不能在这里写——
                // 【本轮复审修掉的缺陷】兜底名必须与成片**最终公开名**一致（含前缀改名与
                // pending 复原之后），用 pending 脏名落库 = `readFrom` 永远找不到 + 前导点是
                // 隐藏文件；所以挂到下面前缀改名/归位全部完成之后再落库。
                if (!sidecarWritten) sidecarStorePending = log
                Log.i(
                    TAG_UI,
                    "arc drops sidecar(file) ok=$sidecarWritten drops=${drops.size} " +
                        "segs=${segs.size} path=$path"
                )
            }
            // 处理过片名前缀（用户 2026-10-04 定版："XXftoXXf"，源=GL 侧实测源帧率，
            // 容器标称会被强制档标假）：commit 后 update DISPLAY_NAME 连文件改名，
            // sidecar 与成片一起更名（同 r28 的 renameFor 先例）。实测失败/过短退化为无前缀。
            // 对 **全部分段** 统一改名：分段轮转建 pending 时引擎拿不到前缀值（前缀依赖
            // GL 录制中才测得的实测源帧率），所以不给 nextSegment 另造一条命名通路，
            // 而是沿用本处「commit 后改名」的唯一口径，把 parts[1..] 一起补上。
            if (out.parts.isNotEmpty()) {
                val srcFps = glProvider()?.measuredArcSrcFps() ?: 0
                if (srcFps > 0 && activeArcDstFps > 0) {
                    val prefix = ArcRateProbe.convertNamePrefix(srcFps, activeArcDstFps)
                    for (part in out.parts) {
                        val uri = part.uri ?: continue
                        // path 查不到（VideoStore.pathOf 对 pending 项明示可能 null）时 old 为空串，
                        // 再拼前缀会把成片改名成裸前缀（如 "24fto24f_"，丢扩展名）——放弃改名保住原名
                        val old = part.path?.substringAfterLast('/') ?: ""
                        if (old.isEmpty()) continue
                        // commit 后 provider 复原 `.pending-<id>-` 临时名是异步的，old 可能还带着
                        // 临时段——直接拼会把烂名烙进成片（真机三连实证）。所有出口统一走
                        // PendingName.commitRenameTarget 剥段（sidecar 回查名同口径，见下）
                        val newName = PendingName.commitRenameTarget(prefix, old)
                        val renamed = runCatching {
                            app.contentResolver.update(
                                uri,
                                ContentValues().apply {
                                    put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
                                },
                                null, null
                            )
                        }.getOrDefault(0) > 0
                        // MediaStore 撞名时会自行改成不重名（加 " (1)" 式序号）且 update 仍报成功，
                        // 拼装名与真实落盘名可能分叉；回查名同样可能取到未复原完的临时名，与成片名
                        // 同走一遍剥段——两边名字永远同一套规则。sidecar 的搬运**不在这里**：
                        // 归位与"是否加前缀"无关，统一走下面那个无条件出口（否则不加前缀的会话会漏搬）
                        val actualName =
                            if (renamed) queryDisplayName(uri)?.let(PendingName::stripPendingJunk) ?: newName
                            else null
                        Log.i(TAG_UI, "arc rename part=${part.partIndex} ok=$renamed -> ${actualName ?: newName}")
                    }
                }
            }
            // sidecar 归位（**唯一出口**，与"是否加前缀"无关）：录制期 sidecar 是按当时的文件名落的，
            // 而 commit 后 provider 把 `.pending-<id>-` 复原成片名是**异步**的；不加前缀的会话
            //（源实测帧率 == 目标帧率，或拿不到实测值）走不到上面那块 ⇒ 旧代码直接漏搬，
            // sidecar 永久留在 pending 名下（真机每会话一条 `.pending-<id>-….drops.json` 幽灵，
            // 成片从此找不到自己的位次档案）。目标名走 [PendingName.sidecarConvergeTarget] 单一出口。
            if (sidecarWritten && path != null && sidecarChannel == "file") {
                // 只服务 File 通道：pending 期落的盘要跟 commit 后的成片名归位。
                // MediaStore 通道按**最终公开名**直接落库，没有"归位"这一步（也无 pending 可搬）
                val queriedName = out.parts.firstOrNull()?.uri?.let { queryDisplayName(it) }
                val target = PendingName.sidecarConvergeTarget(path, queriedName)
                if (target != null) {
                    Log.i(TAG_UI, "arc sidecar 归位 ok=${ArcDropLog.renameFor(path, target)} -> $target")
                }
            }
            // MediaStore 兜底落库（反馈附A）：必须在**前缀改名与归位全部完成之后**——
            // 名字要跟成片的最终公开名（含前缀、剥净 pending 段）逐字一致，
            // 否则 ArcDropLog.readFrom 对不上号（上一提交用 pending 脏名的缺陷已修）。
            val storeLog = sidecarStorePending
            if (storeLog != null && path != null) {
                val queried = out.parts.firstOrNull()?.uri?.let { queryDisplayName(it) }
                val videoName = (PendingName.sidecarConvergeTarget(path, queried) ?: path)
                    .substringAfterLast('/')
                // 规范名走 ArcDropLog.sidecarName 单一出口（与 File 通道/读取/清扫同一套规则）：
                // 去掉成片最后一段扩展名再换 `.drops.json`，不在 UI 侧各拼一套
                val displayName = ArcDropLog.sidecarName(videoName)
                val viaStore = sessionStore?.writeSidecar(displayName, storeLog.encode().toByteArray()) != null
                // 不回写 sidecarWritten/sidecarChannel：这两个标记唯一的下游是上面那段
                // File 通道归位（已在本次改名之后走完），此处再赋值是死写（编译器告警）
                Log.i(
                    TAG_UI,
                    "arc sidecar(mediastore) ok=$viaStore name=$displayName"
                )
            }
        }
        // AOSP 顺序：先 stop 编码器，再把编码面从会话里摘掉
        if (params.renderMode.value == RenderMode.DIRECT) ctrl.setRecordingTarget(null)
        else glProvider()?.setOutputSurface(null, 0, 0)
        elapsedMs.value = out.durationMs
        volumeDb.value = MIN_DB - 40f
        if (out.error != null) {
            status.value = RecordStatus.ERROR
            // ERROR 只是中间态（04 §6）：收尾失败弹完错误提示必须放行快门——status 恒挂
            // ERROR 时 onRecordClick 的重入守卫（非 IDLE 即忽略）把录制永久顶死，
            // 只能靠下一次 ON_PAUSE 的二次 stop 早退顺带复位。80ms 与 failNow 同一口径：
            // 给 UI 的 result collect 留一拍读错误态的窗口再回 IDLE
            handler.postDelayed({ if (status.value == RecordStatus.ERROR) status.value = RecordStatus.IDLE }, 80L)
        } else {
            status.value = RecordStatus.IDLE
        }
        // 自动停录原因随结果交 UI（一次会话至多一次，取走即清）；手动停路径 reason 为 null，
        // out 逐字原样（copy 会生成等值新实例，白造一次）
        val reason = autoStopReason
        autoStopReason = null
        result.value = if (reason != null) out.copy(autoStopReason = reason) else out
        // 录制完全停止后的自动音轨校准（不等待、不阻塞收尾、不影响成片）：只把已 commit 的分段
        // 交给后台；是否双音轨由本场请求的 captureAudio 标记，PostStopSync 内部还会用
        // TrackSync.autoRun 的结构性双轨判据兜底。整段 runCatching：调度失败只留日志。
        runCatching {
            val dual = sessionArgs?.captureAudio == true
            val segments = out.parts
                .filter { it.committed && it.uri != null }
                .map { it.uri!! to dual }
            PostStopSync.schedule(app, segments)
        }.onFailure {
            Log.w(TAG_UI, "后校准调度失败（不影响成片）：${it.javaClass.simpleName} ${it.message}")
        }
        // 停止收尾完成：取消信号清账（显示值 out.durationMs 是引擎结算值，下一场 start 从零起算）
        stopRequested = false
        // R02/R04：录制窗口关闭放在最后——上面的 setRecordingTarget(null) 已经摘面，
        // 之后再允许看门狗/等号探测介入，不会拆到仍在收尾的编码面。
        ctrl.setRecordingActive(false)
    }

    /** 改名后回查真实 DISPLAY_NAME：MediaStore 撞名会自行加序号后缀，代码拼的名字不可信 */
    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver.query(
            uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null
        )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null }
    }.getOrNull()

    private fun failNow(code: String) {
        polling = false
        recorder = null
        // 起录失败不走 stopInternal：录制窗口必须在这里也关掉，否则 page/activity 看门狗
        // 会误以为录制仍在进行而长期不介入预览自愈。
        ctrl.setRecordingActive(false)
        status.value = RecordStatus.ERROR
        result.value = RecordResult.fail(code)
        handler.postDelayed({ if (status.value == RecordStatus.ERROR) status.value = RecordStatus.IDLE }, 80L)
        Log.w(TAG_UI, "录制失败：$code")
    }

    /** GPU 等当前相机会话接纳 repeating，DIRECT 还须收到本次编码面交接的回执。 */
    private fun awaitSessionReady(expectedHandoff: Int? = null): WaitOutcome {
        var waited = 0L
        while (waited < WAIT_MS && !sessionAborted()) {
            if (ctrl.sessionReadiness()?.canStartRecording(expectedHandoff) == true) {
                return if (sessionAborted()) WaitOutcome.STOPPED else WaitOutcome.READY
            }
            Thread.sleep(POLL_SLICE_MS)
            waited += POLL_SLICE_MS
        }
        return if (sessionAborted()) WaitOutcome.STOPPED else WaitOutcome.TIMEOUT
    }

    /**
     * 等待本段 [expected] 在 GL 线程上完成绑定。旧段的绑定在交接前仍可见，不能用于首段或换段放行。
     * 引擎缺席、超时、用户停止或 GL 丢失均返回 false，由调用方进入弃段或失败收尾。
     */
    private fun awaitEncoderSurface(expected: Surface): Boolean {
        val gl = glProvider() ?: return false
        var waited = 0L
        while (waited < WAIT_MS && !sessionAborted() && !gl.isEncoderSurfaceNative(expected)) {
            Thread.sleep(POLL_SLICE_MS)
            waited += POLL_SLICE_MS
        }
        return !sessionAborted() && gl.isEncoderSurfaceNative(expected)
    }

    private fun buildProfile(
        width: Int,
        height: Int,
        fps: Int,
        sensorOrientation: Int,
        deviceDegrees: Int,
        front: Boolean,
        renderMode: RenderMode,
        arcConvert: ArcConvertMode?,
        captureAudio: Boolean
    ): RecordProfile {
        // 音源双开定版（2026-10-07）：环境音与内录是两个独立开关，通道位统一从
        // audioTrackPlan 桥取——面板四组合（双开/仅内录/仅环境/全关）原样落两轨，
        // 旧「内录×静音=纯视频」的互斥掐死废除（它只对批 2 单源时代成立）
        val plan = audioTrackPlan(params.audioEnabled.value, captureAudio)
        // 满窗组（1/24@24、1/25@25）判据只在这里算一次：引擎选型与 L2 变速共用同一枚事实，
        // 不写第二份档位表（判据同 ExposureCorrection.applicable）。
        val fullWindow = params.aeMode.value == AeMode.MANUAL &&
            com.wotagei.cam.core.ExposureCorrection.applicable(
                params.shutter.value.value, fps
            )
        // CLCA-ASW L2 的步长来源：探测决策的**实际帧长**。有音轨/无音轨同一口径，
        // 都按实际帧长均匀落戳、不压缩真实时长；键里带画幅与 fps，避免拿别的档位决策。
        val cadence = params.cadenceLatch.value
            ?.takeIf { it.key.contains("|${width}x${height}|$fps") }
            ?.decision
        val actualStepNs = cadence?.frameDurationNs ?: 0L
        val retimeChoice = com.wotagei.cam.core.CadenceRetime.choose(
            fullWindow = fullWindow,
            actualStepNs = actualStepNs
        )
        val profile = RecordProfile(
            audioDenoise = if (WotaSettings.advanced(WotaSettings.of(app))) {
                params.audioDenoise.value
            } else {
                com.wotagei.cam.core.AudioDenoise.OFF
            },
            width = width,
            height = height,
            fps = fps,
            captureRate = fps.toFloat(),
            bitrate = params.bitrate.value,
            codec = if (width.toLong() * height.toLong() >= HEVC_MIN_PIXELS) {
                RecordProfile.CODEC_HEVC
            } else {
                RecordProfile.CODEC_H264
            },
            sampleRate = params.sampleRate.value,
            channels = DEFAULT_AUDIO_CHANNELS,
            audioEnabled = AudioTrack.AMBIENT in plan,
            orientationHint = recordOrientationHint(
                sensorOrientation = sensorOrientation,
                deviceDegrees = deviceDegrees,
                front = front,
                direct = renderMode == RenderMode.DIRECT
            ),
            mirrored = front,
            useGpu = renderMode == RenderMode.GPU,
            arcConvert = arcConvert,
            // 录制期 MEND 取亮方式与播放器共用同一持久化设置；SELECT=带死区，MAX=死区 0
            arcMergeMode = WotaSettings.arcMergeMode(WotaSettings.of(app)),
            // L3-B1 焊缝默认关；高级+实验+功能三段都开才由引擎建两张历史/当前纹理
            arcWeld = WotaSettings.arcWeldEffective(WotaSettings.of(app)),
            arcWeldG = WotaSettings.arcWeldG(WotaSettings.of(app)),
            arcWeldThreshold = WotaSettings.arcWeldThreshold(WotaSettings.of(app)),
            arcWeldMotion = WotaSettings.arcWeldMotion(WotaSettings.of(app)),
            // ※ 档（相机给不出该 fps 的固定档）按 NTSC 非整数网格落戳：链上 fps 仍是 Int，
            // 只有网格步长改查 ntscGridStepNs（见 record/RecordProfile.fpsNtsc）
            fpsNtsc = !params.fps.value.exact,
            captureAudio = AudioTrack.CAPTURE in plan,
            // 满窗快门组（1/24@24、1/25@25）由自研管线承担（2026-12-02 架构升级）：
            // MR 设不了编码器实时档、也没有帧账，成片是否逐帧均匀只能靠外部 ffprobe 反推。
            // 判据复用等号档定义（强制快门档且快门 ≥ 帧周期），且必须真在手动曝光下——
            // AE 自动时 1/24 只是读数、根本没下发，不该把引擎选型带走。不另写一份档位表。
            fullWindowCadence = fullWindow,
            // CLCA-ASW L2：无音轨按标称帧长均匀落戳；有音轨按探测到的实际帧长均匀落戳，
            // 不压缩真实时长。两者都只在本档满窗时开启，其它档位逐字不变。
            cadenceRetime = retimeChoice.enabled,
            cadenceRetimeStepNs = retimeChoice.stepNs
        )
        // 起录决议一行（2026-10-26 取证增强）：真机反馈"录出来不对"时，用户只需说一句"录了"，
        // 这一行就把该问的全答了——用哪个引擎、走自研还是 MediaRecorder、降噪档、渲染模式、
        // 帧率与是否 ※、音轨组合、是否开抽帧补弧。放在 buildProfile 出口是因为这里是
        // **所有**决议已经落定、还没交给录制的唯一时点（改任一条都会出现在这一行里）。
        //
        // 判读示例：`engine=CODEC` 但 `audioDenoise=OFF` 且 `ambient=false` ⇒ 是内录或高帧率带的，
        // 不是降噪强制切；`videoDenoise=GPU_BILATERAL` 但 `render=DIRECT` ⇒ 会退回 HAL 快速档。
        val engine = com.wotagei.cam.record.Recorders.engineLabel(profile)
        Log.i(
            TAG_UI,
            "起录决议 engine=$engine ${profile.width}x${profile.height}@${profile.fps}" +
                "(${if (profile.fpsNtsc) "NTSC/※" else "整数"}) render=$renderMode" +
                " bitrate=${profile.bitrate} codec=${profile.codec}" +
                " audio[ambient=${profile.audioEnabled} capture=${profile.captureAudio}" +
                " denoise=${profile.audioDenoise}]" +
                " videoDenoise=${params.videoDenoise.value}" +
                " arc=${profile.arcConvert ?: "off"}" +
                " fullWindow=${profile.fullWindowCadence}" +
                " retime=${if (!profile.cadenceRetime) "off" else "actual@${profile.cadenceRetimeStepNs}ns"}"
        )
        return profile
    }

    companion object {
        private const val POLL_MS = 200L
        private const val POLL_SLICE_MS = 20L
        private const val WAIT_MS = 1_500L
        /**
         * 自检拍点（约 180ms）：视频路通常 <300ms 建轨，一拍即止；含音轨的完整三格最长等
         * [FULL_WINDOW_MS]（3s 内约 17 拍），未齐则窗口内再问几次。
         */
        private const val HEALTH_TICK_MS = 180L
    }
}

/** 4K 及以上默认走 HEVC（参数总线没有编码格式项，见交付说明缺口） */
private const val HEVC_MIN_PIXELS = 4L * 1920 * 1080

/** 设备显示旋转角（录制页锁横屏，取 0/90/180/270） */
@Suppress("DEPRECATION")
private fun readDeviceDegrees(context: Context): Int = try {
    val rotation = context.findActivity()
        ?.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    when (rotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
} catch (e: Exception) {
    Log.w(TAG_UI, "读取显示旋转失败：${e.message}")
    0
}

/**
 * 内录轨丢失事件 → 提示文案资源 id（纯函数）。
 * 仅内录会话仍 Active 时提示：撤销（Revoked）/建链失败（Failed）各有独立提示
 * （audio_state_revoked / audio_state_failed），引擎层失效若照报会双报打扰——
 * 那两类失效走这里恒 null，用户只看到状态机那条。
 */
internal fun captureTrackLostTipRes(reason: CaptureTrackLostReason, captureActive: Boolean): Int? {
    if (!captureActive) return null
    return when (reason) {
        CaptureTrackLostReason.INIT_FAILED -> R.string.audio_track_lost_init
        CaptureTrackLostReason.SOURCE_INACTIVE -> R.string.audio_track_lost_inactive
        CaptureTrackLostReason.NO_SAMPLES -> R.string.audio_track_lost_no_samples
        CaptureTrackLostReason.ENCODER_REBUILD_FAILED -> R.string.audio_track_lost_encoder
    }
}

/**
 * 发射内录授权（P3-1 回滚闸）：[PlaybackCaptureController.createConsentIntent] 已把状态置成
 * Authorizing、`launch` 才真正拉起系统授权框——两步之间若 launch 抛系统异常（个别 ROM 的
 * ActivityNotFoundException / 前台弹窗限制），Authorizing 会悬在"没有授权框可应答"的死态。
 * 捕获后按**等价用户取消**回执（RESULT_CANCELED → ConsentCancelled，转移表里只从
 * Authorizing 回滚到 Idle，恰好清掉已置的授权中态），并给提示小字。
 *
 * 拆成文件级函数不是风格偏好：守卫（AudioSourceWiringGuardTest `launch异常有Authorizing回滚`）
 * 用 bodyOf 锁本函数体的 try/发射/回执三件，lambda 里的局部 try-catch 没有可摘取的花括号体。
 */
private fun launchCaptureConsent(
    capture: PlaybackCaptureController,
    consentLauncher: ActivityResultLauncher<Intent>,
    showTip: (String) -> Unit,
    app: Context
) {
    val intent = capture.createConsentIntent()
    if (intent == null) {
        showTip(app.getString(R.string.audio_capture_unavailable))
        return
    }
    try {
        consentLauncher.launch(intent)
    } catch (e: Exception) {
        Log.w(TAG_UI, "拉起内录授权框失败：${e.message}")
        capture.onConsentResult(Activity.RESULT_CANCELED, null)
        showTip(app.getString(R.string.audio_capture_cancelled))
    }
}

/**
 * 底栏 Dock **左侧、同一带**的那几枚伴随 chip（2026-10-26 从"码率读数 chip"那块扩成通用的一枚）：
 * 左侧起依次是「降噪」（可编辑条目，用户可在编辑页把它搬走）与「码率」（固定读数，Dock 外特权）。
 *
 * ## 为什么收成一条 Row 而不是各算各的 x
 * 两枚 chip 都在 Dock 左缘外，各自反推 x 会互相压上（谁也不知道另一枚多宽）。收成一条 Row 后，
 * "贴 Dock 左缘"这条账只算一次：`x = dockLeftPx − 间隙 − 整条 Row 的实测宽`。
 *
 * ## 退让是三档，与旧码率 chip 逐字同源（不是新规矩）
 * ① 贴 Dock 左缘（装得下）；② 装不下 → 退贴安全区左缘；③ 那样右缘仍越过 Dock 左缘（竖屏窄带）→
 * 再整条上移一档（`dockStripH + 一枚间隙`）退出这条带——分两步退，第一步保持同带、第二步才是离带。
 * 横向用 `offset` 反推而**不用** `padding(end=)`：padding 会把剩余宽压成 chip 的测量上限
 * （竖屏 360dp 那档只剩 ≈64dp，chip 自然宽 ≈90dp 被迫裁字，§58/§73 那族坑）；offset 只平移
 * 不改测量约束，chip 永远按自然宽量。Row 宽实测两轮收敛（与 topBarH / dockStripH 同一套手法）：
 * 首帧按退避位画、第二帧贴上 Dock 左缘。
 *
 * ## 纵向
 * `align(BottomStart)` 落在这枚槽 Box 的**内容底**上，而槽的内容底就是卡片（Dock）底 ⇒ 与底板
 * 可见底边齐平（旧写法在根盒里补的那枚 `padding(bottom = BottomBarOuterPadV)` 正是同一档，
 * 两者等价）。降噪那枚自己不写 frost：它经 [HudBottomBandEntry] 走 [HudEntryItem]，由那条路
 * 统一决定"有没有父板"，不在这里再注册一块。
 */
@Composable
private fun BoxScope.BottomBandChips(
    dockLeftPx: Int,
    dockStripH: Int,
    echoEntry: HudEntry?,
    denoiseEntry: HudEntry?,
    hudCtx: HudCtx,
    bitrateLabel: String?,
    pillAnchors: MutableMap<PillKey, IntRect>,
    onBitrateClick: () -> Unit
) {
    if (echoEntry == null && denoiseEntry == null && bitrateLabel == null) return
    val density = LocalDensity.current
    var rowWpx by remember { mutableIntStateOf(0) }
    val gapPx = with(density) { WotaSpace.s.toPx() }
    val edgePx = with(density) { HudEdgePad.toPx() }
    val hugX = dockLeftPx - gapPx - rowWpx
    val fits = rowWpx > 0 && hugX >= edgePx
    val x = if (fits) hugX else edgePx
    val yOffPx = if (!fits && edgePx + rowWpx > dockLeftPx) {
        with(density) { (dockStripH.dp + WotaSpace.s).toPx() }.roundToInt()
    } else 0
    Row(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .offset { IntOffset(x.roundToInt(), -yOffPx) }
            .onSizeChanged { if (it.width != rowWpx) rowWpx = it.width },
        horizontalArrangement = Arrangement.spacedBy(WotaSpace.s)
    ) {
        // 残影（R2，2026-11-05）：与降噪同一条伴随条目路，Row 里排最左（= 贴 Dock 左缘第一颗）
        if (echoEntry != null) {
            HudBottomBandEntry(
                entry = echoEntry,
                ctx = hudCtx,
                clicksAccepted = true
            )
        }
        if (denoiseEntry != null) {
            HudBottomBandEntry(
                entry = denoiseEntry,
                ctx = hudCtx,
                // 这颗不参与底栏那套"吸收进录制键"（它不在 Dock 的三格里）⇒ 闸门恒开。
                // 点按动作从 ctx.onDenoiseClick 走（与 Dock 内那颗同一条 ctx，调用方一处接线）
                clicksAccepted = true
            )
        }
        if (bitrateLabel != null) {
            WotaChip(
                label = bitrateLabel,
                selected = false,
                modifier = Modifier
                    // BITRATE 就近浮层的锚点写入方从 HudEntryItem 换到这颗：不挂的话
                    // 长按弹层按 IntRect.Zero 钉回屏幕左上角（§69 缺陷族）
                    .pillAnchorReport(pillAnchors, PillKey.BITRATE),
                secondary = stringResource(HudItem.BITRATE.labelRes),
                onClick = onBitrateClick,
                onLongClick = onBitrateClick,
                frost = hudFrostPillPlate
            )
        }
    }
}

/**
 * +/− 圆钮直径（2026-10-27 二轮定版）：按钮自身与计数文本的同高 Box 共用这一枚常量，
 * 保证 FlowRow 换行时行内三者仍以同一中轴对齐。
 */
private val MarkerClusterButtonSize = 32.dp

/**
 * Y55：浮层**内容**宽上限（dp），由实测落点反推。
 *
 * [MarkerPopupPosition] 把右缘对齐到 `min(anchor.right, rightKeepOutPx)`，再整块钳进窗口、
 * 至少留 [HudEdgePad]。内容宽 > `rightLimit - margin` 时，左缘钳制会把右缘顶过目标
 * （窄窗/分屏最易出现）——70bb902 只钳了间距滑杆，+/线数/−、六色格与站位面板仍会越界。
 * 这里把同一条算术前移到内容侧：上限 = 右缘目标 − 左缘边距；**锚点落点本身不变**，
 * 只是内容变窄（控件层与选色层换行，站位面板按宽收缩），窄窗下依然可用。
 *
 * 锚点未实测到时给 [fallback]：下一帧实测值到达即改，与 [MarkerPopupPosition] 的回落一致。
 */
private fun popupContentMaxWidthOf(
    anchor: Rect?,
    rightKeepOutPx: Int?,
    density: Density,
    fallback: Dp
): Dp {
    val a = anchor ?: return fallback
    val rightLimit = minOf(a.right.roundToInt(), rightKeepOutPx ?: Int.MAX_VALUE)
    return with(density) {
        popupWidthCapPx(rightLimit, HudEdgePad.roundToPx()).toDp()
    }
}

/**
 * 站位线浮层的定位（2026-10-27 三轮）：**贴着圆钮右下**，不漂画面中间、也不压右 Dock。
 *
 * 三条约束都来自实测矩形（[anchor] = 圆钮、[rightKeepOutPx] = 右 Dock 槽左缘），
 * 纯算术部分在 [com.wotagei.cam.core.popupBelowRight]（JVM 单测钉住）：
 * 1. 右缘对齐锚点右缘（圆钮在顶栏右端 ⇒ 浮层整块落在顶栏那列之下）；
 * 2. 右缘同时不得越过右 Dock 槽左缘（Dock 宽度随 HUD 条目变，实测才跟得住）；
 * 3. 整块内容钳在窗口内，至少留 [marginPx]。
 *
 * 还没量到锚点时退回左上角（下一帧就会被实测值修正），不会闪到屏幕中央。
 */
private class MarkerPopupPosition(
    private val anchor: Rect?,
    private val rightKeepOutPx: Int?,
    private val gapPx: Int,
    private val marginPx: Int,
    private val onPlaced: ((Rect) -> Unit)? = null
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val a = anchor ?: return IntOffset(marginPx, marginPx)
        val rightLimit = minOf(a.right.roundToInt(), rightKeepOutPx ?: Int.MAX_VALUE)
        val (x, y) = com.wotagei.cam.core.popupBelowRight(
            rightLimitPx = rightLimit,
            anchorBottomPx = a.bottom.roundToInt(),
            popupWidthPx = popupContentSize.width,
            popupHeightPx = popupContentSize.height,
            windowWidthPx = windowSize.width,
            windowHeightPx = windowSize.height,
            gapPx = gapPx,
            marginPx = marginPx
        )
        if (popupContentSize.width > 0 && popupContentSize.height > 0) {
            onPlaced?.invoke(
                Rect(
                    left = x.toFloat(),
                    top = y.toFloat(),
                    right = (x + popupContentSize.width).toFloat(),
                    bottom = (y + popupContentSize.height).toFloat()
                )
            )
        }
        return IntOffset(x, y)
    }
}

/**
 * 站位线透明浮层里的 +/− 圆钮（2026-10-27 二轮）。
 *
 * 为什么不用 [com.wotagei.cam.ui.design.WotaIconButton]：那颗自带 `wotaHudCard` 卡片底
 * （玻璃/实底），而用户点名这层控件要「完全透明背景、类似浮动控件无弹窗」——只有按钮
 * 自己是半透明白圆，四周不铺任何卡片。图标与点按语义与前者一致，故只做局部小件。
 */
@Composable
private fun MarkerClusterButton(
    image: ImageVector,
    description: String,
    onClick: () -> Unit,
    bright: Boolean = false
) {
    // 2026-12-22：站位线控件消费设置页动画风格（按压 motion.press/pressScale，reduced 1.0）
    val mtn = LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) mtn.pressScale else 1f,
        animationSpec = mtn.press,
        label = "markerPress"
    )
    Box(
        Modifier
            .size(MarkerClusterButtonSize)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = CircleShape,
                tint = HudAdaptive.fillColor(bright),
                tintAlpha = HudAdaptive.fillAlpha(bright, 0.14f),
                borderColor = Color.White,
                borderAlpha = HudAdaptive.borderAlpha(bright, 0.18f)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            image,
            contentDescription = description,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * 画幅胶囊下方「预览：<档位值>」读数（docs/plan/24 R3 §2.4 / 决策钉子 3）。
 *
 * - **位置**：SIZE 胶囊布局期回报的窗口矩形正下方（同一坐标系），不改 HUD 布局、不占格；
 * - **样式**：无背景、半透明灰字、红描边（两层 Text：底层红描边、顶层半透明灰填充）；
 *   亮背景独立切深色墨字 + 浅微光描边，暗背景保持浅灰字 + 红描边；
 * - **仅 GPU**：调用方用 `renderMode == GPU` 门控；DIRECT 没有独立预览分辨率参数，不显示。
 */
@Composable
private fun DisplayScaleReadout(scale: DisplayScale, anchor: IntRect) {
    val label = displayScaleReadoutLabel(scale, stringResource(R.string.cam_display_scale_orig))
    val text = stringResource(R.string.cam_display_scale_readout, label)
    val density = LocalDensity.current
    val clamped = androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1.0f))
    val gap = with(density) { 2.dp.roundToPx() }
    val outline = with(density) { 0.65.dp.toPx() }
    var hudBounds by remember { mutableStateOf<Rect?>(null) }
    val bright = rememberLocalHudBright(hudBounds)
    val style = WotaType.label.copy(fontSize = 9.sp, lineHeight = 12.sp)
    val strokeColor = if (bright) Color.White.copy(alpha = 0.72f) else WotaColor.rec.copy(alpha = 0.55f)
    val fillColor = if (bright) Color(0xFF0B0D10) else WotaColor.textLo.copy(alpha = 0.75f)
    CompositionLocalProvider(LocalDensity provides clamped) {
        Box(
            Modifier
                .offset { IntOffset(anchor.left + with(density) { 6.dp.roundToPx() }, anchor.bottom + gap) }
                .trackHudBounds({ hudBounds }) { hudBounds = it }
        ) {
            Text(
                text = text,
                color = strokeColor,
                style = style.copy(drawStyle = Stroke(width = outline)),
                maxLines = 1
            )
            Text(
                text = text,
                color = fillColor,
                style = style,
                maxLines = 1
            )
        }
    }
}

/**
 * 「预览：<档位>」下方的**实测读数行**（2026-11-01 用户定版，docs/plan/31）：
 * 实际曝光（`XX ms | 1/YY`）· HAL 回报曝光（`HAL XX ms | 1/YY`，B01 独立读数）· 实际帧率
 * （`XX fps`）· 纠偏模式（自动/手动）· 纠偏值（`X.X ms`）。
 *
 * - 数据同源帧率守卫（~1s 采样）与曝光下发留痕（applyParams 逐次回写总线），但**渲染互不相干**：
 *   帧率过低提示是告警行（lowFpsHint），这一行是常态读数，各占各的位；
 * - 只在手动曝光（AE_OFF）且有实际下发值时显示——自动档三键缺席，"实际曝光"无从谈起；
 * - HAL 回报与送出值并排（B01）：两者不等即 HAL 夹取/改写，排障时一眼能看出"发的和跑的不一样"；
 * - 样式与 [DisplayScaleReadout] 同一套（红描边 + 半透明灰、9sp），钉在它正下方一行的位置。
 */
@Composable
private fun ExposureTelemetryReadout(params: WotaParams, anchor: IntRect) {
    val aeMode by params.aeMode.observed()
    val sentNs by params.actualSentExposureNs.observed()
    val halNs by params.actualHalExposureNs.observed()
    val shutterState by params.shutter.observed()
    val fpsMeasured by params.actualFps.observed()
    val corrAuto by params.exposureCorrectionAuto.observed()
    val corrNs by params.actualCorrectionNs.observed()
    if (aeMode != AeMode.MANUAL) return
    val sent = sentNs ?: return
    if (sent <= 0L) return
    // 分数标按**设定快门**反推，不按实发值（2026-11-05 用户反馈）：等号档纠偏会把实发曝光
    // 压低一个余量（1/24=41.67ms 纠 2.1ms → 实发 39.6ms），拿实发反推会标成 1/25，看着像快门
    // 被改了。设定快门才是用户的锚（1/24）；实发 ms + 末尾余量读数共同呈现纠偏效果。
    val refNs = shutterState.value.takeIf { it > 0L } ?: sent
    val expPart = "%.1f ms | 1/%d".format(
        sent / 1_000_000.0,
        (WotaTiers.NS_PER_SECOND.toDouble() / refNs).roundToInt().coerceAtLeast(1)
    )
    // B01：HAL 结果侧独立读数，与送出值并排；分数标同样按实发值反推（HAL 值就是实际跑的）
    val halPart = halNs?.takeIf { it > 0L }?.let {
        "HAL %.1f ms | 1/%d".format(
            it / 1_000_000.0,
            (WotaTiers.NS_PER_SECOND.toDouble() / it).roundToInt().coerceAtLeast(1)
        )
    }
    val fpsPart = fpsMeasured?.let { "%.0f fps".format(it) } ?: "-- fps"
    val modePart = stringResource(if (corrAuto) R.string.cam_ae_auto else R.string.cam_ae_manual)
    val corrPart = "%.1f ms".format((corrNs ?: 0L) / 1_000_000.0)
    val text = buildString {
        append(expPart)
        if (halPart != null) append(" · ").append(halPart)
        append(" · ").append(fpsPart).append(" · ").append(modePart).append(" · ").append(corrPart)
    }
    val density = LocalDensity.current
    val gap = with(density) { 4.dp.roundToPx() }
    // DisplayScaleReadout 的正文行高（12sp）：这一行钉在它下面一行，避免两行文字叠在一起
    val line = with(density) { 12.sp.toPx().roundToInt() }
    val outline = with(density) { 0.75.dp.toPx() }
    var hudBounds by remember { mutableStateOf<Rect?>(null) }
    val bright = rememberLocalHudBright(hudBounds)
    val style = WotaType.label.copy(fontSize = 9.sp, lineHeight = 12.sp)
    val strokeColor = if (bright) Color.White.copy(alpha = 0.78f) else WotaColor.rec.copy(alpha = 0.55f)
    val fillColor = if (bright) Color(0xFF0B0D10) else WotaColor.textLo.copy(alpha = 0.75f)
    Box(
        Modifier
            .offset { IntOffset(anchor.left, anchor.bottom + gap + line) }
            .trackHudBounds({ hudBounds }) { hudBounds = it }
    ) {
        Text(
            text = text,
            color = strokeColor,
            style = style.copy(drawStyle = Stroke(width = outline)),
            maxLines = 1
        )
        Text(
            text = text,
            color = fillColor,
            style = style,
            maxLines = 1
        )
    }
}
