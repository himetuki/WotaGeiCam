package com.wotagei.cam.player

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.StringRes
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.navigation.NavBackStackEntry
import com.wotagei.cam.R
import com.wotagei.cam.core.MediaAccessState
import com.wotagei.cam.core.isMediaStoreVideoUri
import com.wotagei.cam.core.mediaAccessLabel
import com.wotagei.cam.core.mediaAccessState
import com.wotagei.cam.core.needsMediaAccessHint
import com.wotagei.cam.diag.Diag as Log
import com.wotagei.cam.media.MediaRepo
import com.wotagei.cam.media.VideoClip
import com.wotagei.cam.media.formatDuration
import com.wotagei.cam.media.persistPickReadPermission
import com.wotagei.cam.media.rememberMediaRepo
import com.wotagei.cam.ui.CompareProbe
import com.wotagei.cam.ui.CompareProbeOverlay
import com.wotagei.cam.ui.CompareProbeState
import com.wotagei.cam.ui.WotaSettings
import com.wotagei.cam.ui.anim.LocalMotion
import com.wotagei.cam.ui.dialog.BottomPanel
import com.wotagei.cam.ui.dialog.MediaAccessDialog
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.NoticeTone
import com.wotagei.cam.ui.design.WotaChip
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaFullState
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaIconButton
import com.wotagei.cam.ui.design.WotaInlineNote
import com.wotagei.cam.ui.design.WotaPillPopup
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.pillAnchor
import com.wotagei.cam.ui.design.wotaCard
import com.wotagei.cam.ui.design.wotaGlass
import com.wotagei.cam.ui.theme.MonoStyle
import com.wotagei.cam.ui.theme.WotaAccent
import com.wotagei.cam.ui.theme.WotaBg
import com.wotagei.cam.ui.theme.WotaDivider
import com.wotagei.cam.ui.theme.WotaText
import com.wotagei.cam.ui.theme.WotaTextDim
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 硬 seek 阈值：漂出此邻域才动播放位置（seek 冲刷解码器=可见卡顿，rarity） */
private const val HARD_RESYNC_MS = 250L

/**
 * 圆钮尺寸与播放页取齐（30/18dp，播放键大一圈），不复用 WotaHit.iconButton(38)：
 * 两屏是同一套控件，尺寸不一致会读作两套东西；且顶栏还有模式胶囊要占宽。
 */
private val BarIconSize = 30.dp
private val BarGlyphSize = 18.dp
private val PlayIconSize = 36.dp
private val PlayGlyphSize = 26.dp

/**
 * 左侧片 `clipById` 查询尚未回包的哨兵（Y36）：与「查过且没有」（收到 null）区分开。
 * 与单播放页同一套查询契约（[MediaRepo.clipById] 对查无此片会发射一次 null），但哨兵不跨文件
 * 复用（PlayerScreen 里的那枚是 private）：对比页自己的组合生命周期只认自己这枚。
 */
internal object CompareLeftQueryPending

/**
 * Y36 左片查询的三态判定（纯函数）：哨兵 = 还在查；null = 查过且没有；其余 = 有片。
 * 放在组合外是为了让「加载中 / 缺失 / 有片」能用真值表钉住，而不是只靠源码字符串守卫。
 */
internal enum class CompareLeftPhase { PENDING, MISSING, READY }

internal fun compareLeftPhase(state: Any?): CompareLeftPhase {
    return when {
        state === CompareLeftQueryPending -> CompareLeftPhase.PENDING
        state == null -> CompareLeftPhase.MISSING
        else -> CompareLeftPhase.READY
    }
}

/**
 * 对比页结果条语义色（画布 81/85）：播放/选片/同步失败=红(Error)，
 * 降级/缺失/校验提示=橙(Warn)，同步完成=绿(Success)，未归类信息=灰(Neutral)。
 */
private fun compareNoticeTone(@StringRes res: Int): NoticeTone = when (res) {
    R.string.player_error,
    R.string.compare_pick_failed,
    R.string.compare_pick_foreign_source,
    R.string.player_sync_failed,
    R.string.player_track_sync_failed -> NoticeTone.Error
    R.string.compare_need_right,
    R.string.player_sync_low_confidence,
    R.string.player_sync_no_audio,
    R.string.player_sync_too_short,
    R.string.player_ab_invalid -> NoticeTone.Warn
    R.string.player_sync_done -> NoticeTone.Success
    else -> NoticeTone.Neutral
}

/**
 * 右片选择代次门（Y35）：Picker 回调、历史面板、练习回填等**所有能改写右槽的入口**共享一枚
 * 单调代次。每次用户动作先取 [newRequest]（或 [invalidate] 作废在途请求），异步结果落地前
 * 必须用 [isCurrent] 复核——旧 Picker 过校验后等授权/慢 provider 期间用户改选历史片或再次
 * 打开选择器又取消，晚到的旧回调/失败探测不得再写右槽或错误横幅。
 *
 * 只在主线程使用（ActivityResult 回调、组合事件、练习 ON_RESUME 与主线程协程续体），
 * 因此不做额外同步；代次本身是纯值，JVM 单测可直打。
 */
internal class RightPickGate {
    private var generation: Int = 0

    /** 登记一次新的右片选择动作，返回该次请求的代次（其后所有写入都要带着它复核） */
    fun newRequest(): Int = ++generation

    /** 作废所有在途请求（再次打开选择器/取消选择/历史改选等「最新用户动作」） */
    fun invalidate() {
        generation++
    }

    /** 该代次的异步结果是否仍是当前最新的一次选择 */
    fun isCurrent(token: Int): Boolean = token == generation
}

/**
 * 双视频对比同步播放页（需求 27 行原文流程）：
 * 1. 媒体库打开的视频进左；2. 右侧从内置媒体库 / 手机相册再选一个；
 * 3. 同步模式二选一：基于音频自动同步（[AudioSync]）或手动拖左右独立进度条；
 * 4. 两视频下方一条统一进度条 + 统一启停 + AB 循环 + 帧步进/退，统一轴以左视频为基准，右视频按 offsetMs 平移。
 *
 * 左片加载（Y27）：有真实行 URI 时按具体卷钉行（[MediaRepo.clipByRowUri]），回收站里同号的
 * 另一卷活片不可能被顶上来；没有行 URI 的历史裸 ID 深链仍走 [MediaRepo.clipById]（唯一命中，
 * 多行即关死）。行 URI 形状不合法按「加载不出」处理，不退回裸 id 猜。
 */
@Composable
fun CompareScreen(
    leftMediaId: Long,
    leftRowUri: Uri?,
    onBack: () -> Unit,
    onPractice: () -> Unit,
    repo: MediaRepo = rememberMediaRepo()
) {
    // 左片身份变化时一并重建查询与页面状态。Y36：只有哨兵态转圈；查询发出 null 后给出返回入口。
    key(repo, leftMediaId, leftRowUri) {
        val lookup = remember {
            if (leftRowUri != null) repo.clipByRowUri(leftRowUri) else repo.clipById(leftMediaId)
        }
        val state by lookup.collectState(CompareLeftQueryPending)
        when (compareLeftPhase(state)) {
            CompareLeftPhase.PENDING -> {
                Box(Modifier.fillMaxSize().background(WotaBg), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = WotaAccent)
                }
            }
            CompareLeftPhase.MISSING -> {
                // 画布 81 FullState：缺失态不再只有一行纯文本；保留既有返回入口（onClick = onBack 守卫锚点）。
                Box(Modifier.fillMaxSize().background(WotaBg), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        WotaFullState(
                            icon = Icons.Outlined.VideocamOff,
                            title = stringResource(R.string.player_clip_missing),
                            tone = NoticeTone.Warn
                        )
                        Spacer(Modifier.height(8.dp))
                        WotaIconButton(
                            image = Icons.AutoMirrored.Outlined.ArrowBack,
                            description = stringResource(R.string.gallery_desc_back),
                            onClick = onBack,
                            size = 48.dp
                        )
                    }
                }
            }
            CompareLeftPhase.READY -> CompareContent(
                left = state as VideoClip, onBack = onBack, onPractice = onPractice
            )
        }
    }
}

@Composable
private fun CompareContent(left: VideoClip, onBack: () -> Unit, onPractice: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val leftEngine = rememberPlayerEngine()
    val rightEngine = rememberPlayerEngine()
    val launchSync = rememberSyncLauncher()

    var right by remember { mutableStateOf<VideoClip?>(null) }
    var manual by remember { mutableStateOf(false) }
    val offsetMs = remember { mutableLongStateOf(0L) }
    var syncing by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<Int?>(null) }
    /**
     * 选片失败且媒体读取权限不足时的提示档（null = 不弹）。
     *
     * 部分授权（Android 14+「选择照片和视频」）下相册里未被选中的视频对本应用不可见，
     * 选片必然落到「无法读取」。这类用户启动门与设置页都显示「已授予」，所以只能在这里
     * 就地告知并给「去设置」出口；判据是运行时权限，不能从媒体库列表内容反推
     * （本应用自录的行在任何授权态下都可见）。
     */
    var accessPrompt by remember { mutableStateOf<MediaAccessState?>(null) }
    /**
     * 右片选择代次（Y35）：Picker 回调、历史面板、练习回填等全部写入口共享这一枚门。
     * 旧的 `pickSeq` 只在 Picker 首次解析后校验一次，历史改选/练习回填/取消都不推进代次，
     * 慢 provider 晚到的旧回调仍会越过最新选择写回右槽。
     */
    val pickGate = remember { RightPickGate() }
    /**
     * 右槽成功换片（含重复选同一条 URI）的修订号：`r?.uri` 不变时 LaunchedEffect 不会重跑，
     * 同 URI 重选就收不到 PlayerEngine.attach 的失败重试分支；把它并入 attach/编排/起播三个
     * effect 的 key，选片动作每次都重新走一遍挂载与起播。
     */
    var rightRevision by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var dragUnified by remember { mutableStateOf<Float?>(null) }
    var dragLeft by remember { mutableStateOf<Float?>(null) }
    var dragRight by remember { mutableStateOf<Float?>(null) }
    // PR 式双轨时间线（r02）的会话态：两窗黑层位是 decide 上一拍输出/seekTimeline 写入的
    // 回灌（纯位置区分不了「park 在域边界」与「真在双素材域」，见 CompareTimeline 类注释）；
    // 全程循环开关默认开（T≥Tmax 统一回绕 Tmin），关=末帧停驻
    var domBlackL by remember { mutableStateOf(false) }
    var domBlackR by remember { mutableStateOf(false) }
    // 编排本拍下发的黑层决定（只给探针读数用，不参与任何播放判断）：与 domBlack（会话位）对照，
    // 能一眼看出「seekTimeline 写的会话位」与「decide 每拍的决定」是否打架
    var cmdBlackL by remember { mutableStateOf(false) }
    var cmdBlackR by remember { mutableStateOf(false) }
    var timelineLoop by remember { mutableStateOf(true) }
    // 会话播放意图（r05 修 r04「进页/选片后双黑」）：对比页进页即自动开播（需求 27 行
    // 「左右同时播放」；单播放页同款 PlayerScreen attach 后 softPause(false)）。它与引擎
    // isPlaying 的分工：ON_STOP 软暂停（切后台/选片器 round-trip）只压引擎、**不动它**——
    // 选片回来 attach 右片时靠它区分「用户在播放途中（要续上）」与「用户显式暂停过（保持静）」；
    // 只有 setPlaying（播放钮/双击/练习桥压栈）写它。背景往返不重跑任何 effect，
    // 「回前台不自动续播」语义不受影响。
    var wantPlaying by remember { mutableStateOf(true) }

    val leftPos by leftEngine.positionMs.collectState(0L)
    val leftDur by leftEngine.durationMs.collectState(left.durationMs)
    val rightPos by rightEngine.positionMs.collectState(0L)
    val rightDur by rightEngine.durationMs.collectState(0L)
    // 两引擎上报的音频组（onTracksChanged）：切边/换片后判「当前音频侧是不是双音轨片」，
    // 并做重放 override 的 key（attach 会 clearAudioOverride，轨读数到位要补一次）
    val leftAudioGroups by leftEngine.audioGroups.collectState(emptyList<Tracks.Group>())
    val rightAudioGroups by rightEngine.audioGroups.collectState(emptyList<Tracks.Group>())
    // 探针只读的播放态（不参与判断）
    val leftState by leftEngine.playbackState.collectState(Player.STATE_IDLE)
    val rightState by rightEngine.playbackState.collectState(Player.STATE_IDLE)
    // 右引擎播放错误可见（2026-10-26）：坏文件/不支持的编码在 ExoPlayer 里只走 onPlayerError，
    // 不给 UI 反馈就是「右窗黑着、进度不动」，导出的诊断件也看不出是解码失败。外来 URI
    // 直接播（见 pickRight）后这类失败概率更高，所以右槽必须能报出来。左引擎既有错误
    // 消费逻辑不在这里动。
    val rightErr by rightEngine.playbackError.collectState(null)
    LaunchedEffect(rightErr) { if (rightErr != null) banner = R.string.player_error }
    // 启停态取两引擎并集：只读左引擎会在右引擎自己播完/绕回后把按钮状态显示错
    val leftPlaying by leftEngine.isPlaying.collectState(false)
    val rightPlaying by rightEngine.isPlaying.collectState(false)
    val playing = leftPlaying || rightPlaying
    val ab by leftEngine.ab.collectState(AbRange())
    val speed by leftEngine.speed.collectState(PlayerSpeedTiers.DEFAULT)

    // v0.0.1 固定 50/50，拖动分隔线改比例留到 v0.0.2（05 文档第 6 节第 5 条）
    val split = 0.5f

    // #4（用户 2026-09-30 反馈；**10-01 修订：两窗分别单独缩放**，不做同倍率）：各一枚 zoom 态，
    // 手势挂**各自那一栏**的 Box 上——pointerInput 只收自己布局界内的事件，压哪栏就缩哪栏。
    // 手势本体复用单播放页那条 pinchZoom（1..4x + 双指平移，第二指才消费，单指滑动不受影响）。
    // 一指各压一栏的双指手势两边都凑不齐两指、两栏都不动，这是自然语义，不需要特殊处理。
    // 左/右标签在 graphicsLayer 之外，缩放时保持原大不跟着糊。
    val zoomL = remember { mutableFloatStateOf(1f) }
    val zoomR = remember { mutableFloatStateOf(1f) }
    // 双指平移（2026-10-04）：同样两窗各自独立；pane Box 已 clipToBounds，越界绘制天然裁掉
    val panL = remember { mutableStateOf(Offset.Zero) }
    val panR = remember { mutableStateOf(Offset.Zero) }
    // 左右窗独立逆时针旋转（观看辅助，移入右 Dock「旋转」弹窗，彻底消除与右 Dock 把手重叠）：
    // 四分之一圈计数逆时针循环（0→3→2→1→0，度数在 WotaPlayerSurface 换算为 quarter * 90）；会话态不持久化。
    var rotateL by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var rotateR by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    // 沉浸式浮层（仿 HarmonyOS 6/7 / iOS 26，10-01）：单击显隐控制层、双击启停——
    // TapArbiter 与窗口常量复用单播放页的 internal 件，不各抄一份；不做自动隐藏，
    // 口径与单播放页一致（显隐只由画面单击决定）。
    var controlsVisible by remember { mutableStateOf(true) }
    var toggleJob by remember { mutableStateOf<Job?>(null) }
    val tapArbiter = remember { TapArbiter(DOUBLE_TAP_WINDOW_MS) }
    val tapScope = rememberCoroutineScope()
    val motion = LocalMotion.current
    // 音频源（参考图 Side A/B）：此前两台引擎全音量齐播（PlayerEngine.setVolume 全工程零
    // 调用方），对比场景双声混音没法听；选定一边、另一边静音，默认 Side A。
    // r06 剪辑模型：音频会话态 = 「哪一侧」+「哪条轨（环境/内录）」，经 CompareAudio 落两引擎，
    // 页内不再裸调 setVolume/setAudioTrackOverride（组下标单一映射见 CompareAudio.audioGroupIndexOf）
    var audioSide by remember { mutableStateOf(Side.LEFT) }
    // 当前音频侧那一侧的片 uri（右槽为空时空 → 探测关）
    val audioSideUri = if (audioSide == Side.LEFT) left.uri else right?.uri
    // 选轨是会话态：换片（含切边）复位回环境轨，口径与单播放页一致
    var audioTrack by remember(audioSideUri) { mutableStateOf(AudioTrackKind.ENV) }
    // 当前音频侧的容器音轨数（MediaExtractor 探测，IO 线程，按 uri 记忆）：>=2 才亮音轨选 pill
    var audioSideTrackCount by remember(audioSideUri) { mutableIntStateOf(0) }
    // 「当前音频侧是不是双音轨片」的**唯一真源**（MediaExtractor 探测）：UI 的 chip 门与
    // CompareAudio 的行为门同吃这一位。旧实现 UI 门用 countAudioTracks、行为门却用引擎上报的
    // audioGroups.size —— 两源不一致时会「UI 能选、点了没效果」或「双音轨片看不到 chip」。
    // audioGroups.size 保留只作**重放 effect 的 key**（表示轨读数已到达，见下），不再作行为门。
    val audioSideDual = audioSideTrackCount >= 2
    // 倍速就近弹层（复用单播放页 SpeedTierPopup），锚点与开关两枚状态
    var speedMenu by remember { mutableStateOf(false) }
    // 水平镜像（10-01 修订）：0=关 1=左片 2=右片 3=双片都翻。会话态不持久化；
    // 弹层三选（左/右/全），点当前已选项=关闭（归 0），约定写进 MirrorPopup 的注释
    var mirror by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var mirrorMenu by remember { mutableStateOf(false) }
    var mirrorAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    var rotateMenu by remember { mutableStateOf(false) }
    var rotateAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    var speedAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
    // 与内置播放器同款的左右贴边折叠 Dock 状态（默认收起，视野开阔不遮画面）
    var leftDockCollapsed by remember { mutableStateOf(true) }
    var rightDockCollapsed by remember { mutableStateOf(true) }
    // 历史面板开关（顶栏「历史」胶囊），面板本体在文件尾 CompareHistorySheet
    var historyOpen by remember { mutableStateOf(false) }
    val repo = rememberMediaRepo()
    val prefs = remember(app) { WotaSettings.of(app) }

    /**
     * 选片失败统一出口：先留现场（失败分支原先一条日志都没有，导出的诊断件里看不出
     * 走到哪一步），再按媒体权限决定提示形态——权限不足给可操作提示，其余只给文案。
     *
     * URI 优先后失败按 [MediaRepo.pickClipByUri] 的细分阶段记录：`无回程URI` /
     * `不可读` / `非视频MIME` / `解码失败`（未知异常兜底「读取失败」）；
     * [id] 仅对库内来源有意义，外来来源恒 0。
     *
     * [token] 是本次选择动作的代次（[RightPickGate]）：权限探测在 IO 上挂起期间用户可能已经
     * 改选历史片/取消选择，回来必须先复核代次，旧失败不得再弹权限框或横幅。
     */
    suspend fun reportPickFailure(uri: Uri?, id: Long, stage: String, token: Int) {
        // 权限探测里有 isExternalStorageManager 的 binder 调用：放 IO 上做，横幅仍回主线程写
        val access = withContext(Dispatchers.IO) { mediaAccessState(app) }
        // 探测期间用户改选：这次失败已不是最新意图，丢弃（含权限弹层/横幅/日志）
        if (!pickGate.isCurrent(token)) return
        // 形态也要记：MediaStore 条目之外的来源（照片选择器/文档 provider）与「权限不足」
        // 是两条完全不同的修法，日志里必须先分清
        val mediaShape = isMediaStoreVideoUri(uri)
        Log.w(
            "WotaPick",
            "对比页选片失败[$stage] uri=$uri authority=${uri?.authority} id=$id " +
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

    /**
     * 右槽写入的**唯一落地点**（Y35）：代次复核通过才真正换片，并推进 [rightRevision]。
     * Picker 成功回程、历史面板点选、练习回填全部经这里；任何旁路直接写 `right =` 都会让
     * 代次门失效（守卫测试锁“CompareContent 内只有此处写右槽”）。
     *
     * @return 是否真的写入（false = 结果已过期，调用方不得再清/写横幅等旁路状态）
     */
    fun acceptRightClip(clip: VideoClip, token: Int): Boolean {
        if (!pickGate.isCurrent(token)) return false
        right = clip
        rightRevision++
        offsetMs.longValue = 0L
        CompareHistory.record(prefs, clip.id, clip.uri.toString(), left.id)
        return true
    }

    // 右侧视频改走系统图库选择器（ACTION_PICK 直开系统相册）：测试机无 GMS，
    // Photo Picker 会退化成文档界面，ACTION_PICK 才是用户熟悉的相册入口。
    //
    // 2026-10-26 URI 优先（H1/H2/H3 的共同修复点）：回程 content Uri **直接播**——
    // clipByUri 一次解码成可播片，mediaId 不再是播放门槛。照片选择器/文档 provider 等
    // 外来来源没有 MediaStore 行，旧实现先 parseId/_ID 反查再播会把它们全判死。
    // clip.id 对库内条目才是真 MediaStore id（外来来源为 0），只用于库内历史去重与增强。
    val pickRight = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // 每次回程先清旧横幅：否则上一次的失败文案会盖在新一次尝试的反馈上
        banner = null
        if (result.resultCode == Activity.RESULT_OK) {
            // 个别相册把结果放 ClipData 而不是 data：两个都取，都没有才判「没选成」
            val uri = result.data?.data
                ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            val token = pickGate.newRequest()
            tapScope.launch {
                if (uri == null) {
                    reportPickFailure(null, 0L, "无回程URI", token)
                    return@launch
                }
                val outcome = repo.pickClipByUri(uri)
                // 慢 provider 让先后两次选片乱序返回时，只认最新一次的请求
                if (!pickGate.isCurrent(token)) return@launch
                val clip = outcome.clip
                if (clip == null) {
                    // 失败阶段细分（28 §3.4-2）：不可读/非视频MIME/解码失败直接进日志 stage，
                    // 授权全开还失败的 case 从此一条日志定位
                    reportPickFailure(uri, 0L, outcome.fail?.label ?: "读取失败", token)
                } else {
                    // 持久读授权是 best-effort：历史条目日后重播同一条 uri 时仍可读。
                    // 它是挂起调用（IO 上做 binder），回来再复核一次代次——期间历史改选也算新意图
                    persistPickReadPermission(app, uri)
                    if (acceptRightClip(clip, token)) {
                        accessPrompt = null
                        banner = null
                    }
                }
            }
        } else {
            // 用户取消也是「最新动作」：作废仍在等 provider/授权的旧 Picker 回程，
            // 否则旧结果会在取消之后突然把右片换掉
            pickGate.invalidate()
        }
    }

    fun launchPicker() {
        // 不加 FLAG_GRANT_READ_URI_PERMISSION：它只对启动 intent 自己的 uri 有意义，
        // 结果 uri 的读授权由相册在 result 里自行授予
        banner = null
        // 新一次选择动作立刻作废所有在途旧回程（无论随后选成还是取消）
        pickGate.invalidate()
        // 没有 handler（个别 ROM 不注册 ACTION_PICK）时 launch 会抛 ActivityNotFoundException，
        // 不接住就是主线程崩溃；按普通失败提示处理
        runCatching {
            pickRight.launch(Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI))
        }.onFailure { banner = R.string.compare_pick_failed }
    }

    // 练习闭环回程消费（2026-10-04 方向 4）：本页 ON_RESUME 时先自愈清 armed（录制失败/
    // 没录就退的尾巴），再收 pendingRightId 填右槽。不引 lifecycle-runtime-compose，
    // LifecycleEventObserver 三行的事。收货后记进对比历史，与手动选右片同一待遇
    val practiceOwner = LocalLifecycleOwner.current
    DisposableEffect(practiceOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            if (ComparePractice.armed) {
                // 整条意图丢弃（含发起者 id）：旧发起页身份不能留给下一次回程核对（Y51）
                ComparePractice.disarm()
            }
            val id = ComparePractice.pendingRightId
            if (id != null) {
                ComparePractice.pendingRightId = null
                tapScope.launch {
                    // 练习回填也是一次新的右槽选择（Y35）：先取代次作废在途 Picker 回程，
                    // 查库挂起期间旧 Picker 晚到也不得越权写入
                    val token = pickGate.newRequest()
                    val clip = repo.clipByIdOnce(id)
                    if (clip != null) acceptRightClip(clip, token)
                }
            }
        }
        practiceOwner.lifecycle.addObserver(obs)
        onDispose { practiceOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(left.uri) {
        leftEngine.attach(left.uri)
        // 进页自动开播（r05 修 r04 双黑）：attach 固定 playWhenReady=false（PlayerEngine.attach），
        // 必须在这里显式起播——编排拍的 resume 门是 blackXxx && userPlaying，userPlaying 只能由
        // 已起的播放产生，「进页双静止」是 decide 的不动点，等不来第一拍起播（内核红线见
        // CompareTimelineTest 入口态用例）。与单播放页 PlayerScreen 同款：attach 后 softPause(false)
        leftEngine.softPause(false)
        // 不再设 LoopMode.ONE（r02 根源性改动）：EOS 从引擎无缝回绕变成可检测事件，
        // 时间线循环改由编排 tick 的 decide 统一回绕（TimelineLoop），左轨早尽时要能被
        // 域判定看见（REPEAT_ONE 会把位置缩回 0，域判定就永远读不出"左已尽"）
    }
    val r = right
    // rightRevision：同 URI 重选时 `r?.uri` 键不变，旧版不会重跑 attach，引擎的错误重试分支
    // （attach 对同 URI 且 error=true 会 prepare+seek 0）就收不到调用；每次右槽落账都 ++
    LaunchedEffect(r?.uri, rightRevision) {
        val clip = r ?: return@LaunchedEffect
        rightEngine.attach(clip.uri)
        // 右引擎不开 REPEAT_ONE：它会先于左视频绕回导致错位，绕回改由低频编排 tick 跟随主钟
        rightEngine.loopMode = LoopMode.OFF
        rightEngine.seekTo(leftEngine.positionMs.value + offsetMs.longValue)
    }

    // ---- PR 式双轨时间线：几何、统一 seek、当前时刻（片 2/片 3 的落点都在这三枚上） ----

    /** 效果/协程语境的几何快照：时长直读引擎（轮询态），没量到时回落 Clip 元数据 */
    fun timelineGeo(): TimelineGeometry =
        TimelineGeometry(
            leftDurMs = leftEngine.durationMs.value.takeIf { it > 0L } ?: left.durationMs,
            rightDurMs = rightEngine.durationMs.value.takeIf { it > 0L } ?: (right?.durationMs ?: 0L),
            offsetMs = offsetMs.longValue
        )

    /** 当前时间线时刻：按素材域取主钟（双素材/左独播=左钟，右独播=右钟−off，末=Tmax） */
    fun currentTimelineMs(): Long {
        val g = timelineGeo()
        return CompareTimeline.resolveT(
            g,
            leftEngine.livePositionMs(),
            rightEngine.livePositionMs(),
            domBlackL,
            domBlackR
        )
    }

    /**
     * 统一时间线 seek：T∈[Tmin,Tmax]，有素材一侧精确落位，无素材一侧 park（早头 park 0、
     * 越尾 park 到素材尽头=ENDED 停末帧）并就地暂停（不许 park 完自己播走，黑层遮住）；
     * 黑层会话位同步写——下一拍域判定靠它消歧，不会把停在边界的主钟误判成双素材域。
     * AB 回绕（abWrapHook）与时间线末重播（setPlaying）都走这里：A+off<0 时右轨不再被
     * 引擎 coerce 到 0 误播（旧 seekTo 直呼的边角），park+黑层接管无素材段。
     */
    fun seekTimeline(tMs: Long) {
        val g = timelineGeo()
        leftEngine.seekTo(g.leftTarget(tMs))
        rightEngine.seekTo(g.rightTarget(tMs))
        val atEnd = tMs >= g.tMax
        if (!g.leftCovers(tMs)) leftEngine.softPause(true)
        if (!g.rightCovers(tMs)) rightEngine.softPause(true)
        domBlackL = !atEnd && !g.leftCovers(tMs)
        domBlackR = !atEnd && !g.rightCovers(tMs)
    }

    // AB 回绕：统一轴回到 A 时两轨经 seekTimeline 落位（hook 返回 true，左引擎不再自己 seek）
    DisposableEffect(rightEngine) {
        leftEngine.abWrapHook = { aMs, _ ->
            seekTimeline(aMs)
            true
        }
        onDispose { leftEngine.abWrapHook = null }
    }

    // PR 式双轨时间线的编排拍（r02 重构，取代旧纠偏循环）：每拍把两引擎实时位置交
    // [CompareTimeline.decide] 判素材域，再按固定顺序应用指令——先停/走（幂等断言）、
    // 再 seek、最后软追赶。旧循环的 `ended ||`、`wrapped &&`、`desired > rd-1 continue`
    // 三分支由 decide 的素材域判定与交接语义取代（右轨 ENDED ⟹ 不再覆盖 ⟹ 不进纠偏分支）。
    // 纠偏三层原样保留：节流=本拍间隔（设置页可调）、250ms 硬 seek、邻域 nudgeSpeedForSync。
    // 拖动让路由 decide 承担（dragging 压 seek/nudge/wrap，素材域 pause/黑层照做）。
    // 抽成具名局部函数：守卫测试用 bodyOf 锁循环体（红绿突变实证），无名块锁不住
    suspend fun orchestrateLoop() {
        if (right == null) return
        while (true) {
            // 节拍从设置页读（默认 200ms，范围 100–1000）：每次循环重读，改完下一拍生效
            delay(WotaSettings.compareTickMs(prefs).toLong())
            val cmd = CompareTimeline.decide(
                DecideInput(
                    geo = timelineGeo(),
                    leftLiveMs = leftEngine.livePositionMs(),
                    rightLiveMs = rightEngine.livePositionMs(),
                    // Y37：播放意图读**独立会话态** wantPlaying，不读两引擎瞬时 isPlaying 并集。
                    // 双屏等长片同时播完时两台 ExoPlayer 都先落 isPlaying=false，并集会把这拍
                    // 误判成「用户暂停」，时间线末回绕分支被跳过（停在末帧），回绕意图丢失。
                    // 并集只留给 UI 启停按钮的图标态，不进 decide。
                    userPlaying = wantPlaying,
                    abLoopActive = leftEngine.ab.value.let { it.loopEnabled && it.valid },
                    timelineLoop = timelineLoop,
                    dragging = dragLeft != null || dragRight != null || dragUnified != null,
                    blackLeft = domBlackL,
                    blackRight = domBlackR,
                    hardResyncMs = HARD_RESYNC_MS
                )
            )
            if (cmd.pauseLeft) leftEngine.softPause(true)
            if (cmd.pauseRight) rightEngine.softPause(true)
            if (cmd.resumeLeft) leftEngine.softPause(false)
            if (cmd.resumeRight) rightEngine.softPause(false)
            cmd.seekLeftMs?.let(leftEngine::seekTo)
            cmd.seekRightMs?.let(rightEngine::seekTo)
            cmd.nudgeRightDriftMs?.let(rightEngine::nudgeSpeedForSync)
            // 黑层位写回会话态：驱动两窗黑层 Box，也给下一拍域判定做回灌
            domBlackL = cmd.blackLeft
            domBlackR = cmd.blackRight
            // 探针只读：本拍 decide 的黑层决定（与上面会话位对照，见 ui/CompareProbe 判读表）
            cmdBlackL = cmd.blackLeft
            cmdBlackR = cmd.blackRight
        }
    }
    LaunchedEffect(r?.uri, rightRevision) {
        orchestrateLoop()
    }

    // 探测当前音频侧的容器音轨数（IO，MediaExtractor）：>=2 才亮音轨选 pill；换片/切边重探
    LaunchedEffect(audioSideUri) {
        val uri = audioSideUri
        audioSideTrackCount = if (uri == null) 0 else withContext(Dispatchers.IO) { TrackSync.countAudioTracks(app, uri) }
    }

    fun engineFor(s: Side): PlayerEngine = if (s == Side.LEFT) leftEngine else rightEngine

    // Side A/B + 音轨落两引擎：切边、换片、选轨、以及引擎上报的音频组数任一变化都重下发。
    // **重放是必须的**：attach 会 clearAudioOverride()，而轨读数要等 onTracksChanged 才到——
    // 只在「选轨那一刻」下发 override 会在换片/首帧时丢掉（"选完没效果"的经典坑），
    // 所以把 audioGroups.size 也做 key（只作"轨读数已到达"的重放触发器，**不再作行为门**），
    // 轨读数到位后自动补一次。行为门的唯一真源是 audioSideDual（= UI chip 门同一枚 countAudioTracks）。
    //
    // 【为什么 audioSideDual 不做 key（审查判定当前不可达，不是漏了）】它确实影响 plan 的落点，但它一变，
    // 本 effect 的 key 里必有一项同步变，故不存在"该重下发却没重跑"的时刻：
    // - 由假变真（探测完成）：audioTrack 初始恒 ENV，音轨 chip 只有 audioSideDual 为真才出现 ⇒ 用户能把
    //   audioTrack 切到 CAP 的一刻，探测必然已完成；而 audioTrack 本身是 key，选中即重跑、此拍读到的
    //   audioSideDual 已为真。此前 audioTrack 恒 ENV，plan 对假/真两位产出同一条（CAP 被兜底成 ENV）。
    // - 由真变假（换片/切边）：audioSideUri 变 ⇒ audioTrack 被 remember(audioSideUri) 复位成 ENV、
    //   audioSideTrackCount 归 0；这条路径同时改了 r?.uri 或 audioSide 这两个 key，照样重跑。
    // 加它进 key 只会让 ComparePlaybackGuardTest 里锁整条 key 串的断言一起改，收益为零。
    LaunchedEffect(audioSide, audioTrack, r?.uri, leftAudioGroups.size, rightAudioGroups.size) {
        val plan = CompareAudio.audioPlanOf(audioSide, audioTrack, audioSideDual)
        CompareAudio.applyOrderOf(plan).forEach { cmd -> engineFor(cmd.side).applyAudioCommand(cmd) }
    }

    val leftDuration = if (leftDur > 0L) leftDur else left.durationMs
    // 统一轴全部时间线化（r02）：进度条 fraction、A/B 刻度都是 (x−Tmin)/(Tmax−Tmin)，
    // 当前时刻按素材域取主钟。off=0 时 Tmin=0、Tmax=max(L,R)，双素材段观感与旧单左轴一致
    val rDur = if (rightDur > 0L) rightDur else r?.durationMs ?: 0L
    val geoNow = TimelineGeometry(leftDuration, rDur, offsetMs.longValue)
    val timelineSpan = geoNow.tMax - geoNow.tMin
    val timelineNow = CompareTimeline.resolveT(geoNow, leftPos, rightPos, domBlackL, domBlackR)
    val unifiedFrac = dragUnified ?: if (timelineSpan > 0L) {
        (timelineNow - geoNow.tMin).toFloat() / timelineSpan.toFloat()
    } else {
        0f
    }
    val aFrac = if (ab.aMs >= 0 && timelineSpan > 0) {
        (ab.aMs - geoNow.tMin).toFloat() / timelineSpan.toFloat()
    } else {
        null
    }
    val bFrac = if (ab.bMs >= 0 && timelineSpan > 0) {
        (ab.bMs - geoNow.tMin).toFloat() / timelineSpan.toFloat()
    } else {
        null
    }

    fun setPlaying(play: Boolean) {
        // 会话播放意图落账：用户显式暂停后，选片/练习回填的 attach 起播门（wantPlaying）
        // 关上，不会被自动唤醒；再点播放重新打开
        wantPlaying = play
        if (play && currentTimelineMs() >= timelineGeo().tMax) {
            // 时间线末点播放（两轨素材都尽的 ENDED 态）：先统一回绕 Tmin 再起播。
            // 不走引擎 softPause 的 ENDED 自动回零——那个只回各引擎自己的 0，off≠0 时
            // 右轨的 0 不是时间线 Tmin 处该有的素材位
            seekTimeline(timelineGeo().tMin)
        }
        // 素材感知：dormant 轨保持 softPause(true)——否则恢复播放会让黑层后的轨道
        // 偷偷走钟（跨域唤醒交给编排拍，tick 侧重断言兜底）
        leftEngine.softPause(!play || domBlackL)
        rightEngine.softPause(!play || domBlackR)
    }

    // 选片/换片/练习回填完成 → 续上会话播放意图（r05 修 r04「选完右片双黑」的第二段）：
    // 右引擎 attach 固定 playWhenReady=false，且编排拍的交接 resume 只认在册黑层——
    // 中途挂上的右轨没有任何起播路径；左轨还可能被选片器 round-trip 的 ON_STOP 软暂停压着。
    // 这里在 attach 之后补一发：用户没显式暂停过（wantPlaying 在册）就按 setPlaying 的
    // 素材感知语义把整条时间线送进播放；显式暂停过则保持静止等手点。key 与 attach effect
    // 同为 (r?.uri, rightRevision) 且声明序在后 ⇒ attach 落位后才跑（Compose effect 按声明序启动）。
    // 选片是用户动作，把它唤起的播放与「回前台不自动续播」（无用户动作、无 effect 重跑）
    // 区分开，两者不冲突。
    LaunchedEffect(r?.uri, rightRevision) {
        if (r != null && wantPlaying) setPlaying(true)
    }

    fun seekUnified(frac: Float) {
        val g = timelineGeo()
        // 拖动落点映射到时间线：T = Tmin + frac·(Tmax−Tmin)，无素材段由 seekTimeline park
        seekTimeline(g.tMin + (frac.coerceIn(0f, 1f) * (g.tMax - g.tMin)).toLong())
    }

    fun stepBoth(fwd: Boolean) {
        if (domBlackL) {
            // 右独播域：主钟=右，步进右引擎（stepFrame 内部 softPause(true)）再把素材位
            // 换算回时间线 T′=素材位−off；跨域另一轨的 park/唤醒交给编排拍
            val target = rightEngine.stepFrame(fwd)
            seekTimeline(target - offsetMs.longValue)
        } else {
            // 双素材域/左独播域：主钟=左。步进=暂停态逐帧看，从钟也要就地停住，
            // 否则它继续走钟、画面两半一动一静（旧实现先 softPause 右引擎同款）
            rightEngine.softPause(true)
            val target = leftEngine.stepFrame(fwd)
            seekTimeline(target)
        }
    }

    fun runAudioSync(clip: VideoClip) {
        syncing = true
        launchSync(app, left, clip) { res ->
            syncing = false
            if (res.ok) {
                offsetMs.longValue = res.offsetMs
                // r03 重锚：旧形态 seekTo(leftPos+offset) 隐含 T=leftLive，只在双素材域成立，
                // 独播域发起对齐会把左 park 位错当锚点（负值 coerce 0 的老边角同族）。改走
                // 统一轴重锚：T 取回调时刻的 currentTimelineMs()（对齐期间时间线在走也不跳，
                // 双素材域 T=左钟天然连续），两轨各落新 offset 下的映射位，无素材一侧由
                // seekTimeline 正确 park+黑层，不再手写 coerce
                seekTimeline(currentTimelineMs())
                manual = false
                banner = if (res.lowConfidence) R.string.player_sync_low_confidence else R.string.player_sync_done
            } else {
                banner = res.reasonRes ?: R.string.player_sync_failed
            }
        }
    }

    // pointerInput(Unit)长期驻留：通过State转交最新闭包，也同步setPlaying内的时间线/黑层状态。
    val onDoubleTap by rememberUpdatedState { setPlaying(!playing) }
    val rawCompareDensity = LocalDensity.current
    val dampedCompareDensity = remember(rawCompareDensity) {
        Density(rawCompareDensity.density, rawCompareDensity.fontScale.coerceAtMost(1.05f))
    }
    // 任意弹窗/历史面板出现时自动收起左右 Dock，并将把手置为 100% 透明，避免与弹层重叠
    val anyComparePopup = speedMenu || mirrorMenu || rotateMenu || historyOpen
    LaunchedEffect(anyComparePopup) {
        if (anyComparePopup) {
            leftDockCollapsed = true
            rightDockCollapsed = true
        }
    }
    // 播放中进一步降低全部控件不透明度，突出双画面对比观看体验；暂停/拖动/弹窗时恢复
    val dimForPlayback = playing && !anyComparePopup && dragUnified == null && dragLeft == null && dragRight == null
    val chromeAlpha by animateFloatAsState(
        targetValue = if (dimForPlayback) 0.56f else 1f,
        animationSpec = motion.float,
        label = "compareChromeAlpha"
    )
    val topPillAlpha by animateFloatAsState(
        targetValue = if (dimForPlayback) 0.44f else 0.94f,
        animationSpec = motion.float,
        label = "compareTopPillAlpha"
    )
    val dockHandleAlpha by animateFloatAsState(
        targetValue = if (anyComparePopup) 0f else chromeAlpha,
        animationSpec = motion.float,
        label = "compareDockHandleAlpha"
    )
    val backAlpha by animateFloatAsState(
        targetValue = if (playing) 0.52f else 0.94f,
        animationSpec = motion.float,
        label = "compareBackAlpha"
    )

    CompositionLocalProvider(LocalDensity provides dampedCompareDensity) {
    Box(Modifier.fillMaxSize().background(Color(0xFF050507))) {
        // ① 视频层：铺满整屏（仿参考图的沉浸式）。单击显隐控制层、双击启停（TapArbiter 与
        //    单播放页同一套仲裁）；控制层没吃掉的空档，指头会落到这一层的 onTap 上。
        //    双指缩放挂各栏自己的 Box（#4 的 10-01 修订）：压哪栏缩哪栏，两窗倍率互不相干。
        Row(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {
                        val now = SystemClock.uptimeMillis()
                        toggleJob?.cancel()
                        if (tapArbiter.onPointerUp(now) == TapArbiter.Decision.PlayPause) {
                            onDoubleTap()
                        } else {
                            toggleJob = tapScope.launch {
                                delay(DOUBLE_TAP_WINDOW_MS)
                                if (tapArbiter.onToggleDue(SystemClock.uptimeMillis())) {
                                    controlsVisible = !controlsVisible
                                    // 控制层收起时把就近弹层一并收掉（审查 P3）：
                                    // 否则 speedMenu/mirrorMenu 残留，再展开时弹层凭空复现
                                    if (!controlsVisible) {
                                        speedMenu = false
                                        mirrorMenu = false
                                        rotateMenu = false
                                    }
                                }
                            }
                        }
                    })
                }
        ) {
            // clipToBounds：镜像/缩放是绘制期变换（graphicsLayer 默认不裁剪），不裁会越过
            // 2dp 分隔线压到邻栏（审查 P2；单页全屏无感，分栏后任何一次捏合都可见）
            Box(Modifier.weight(split).fillMaxHeight().clipToBounds().pinchZoom(zoomL, panL)) {
                WotaPlayerSurface(engine = leftEngine, modifier = Modifier.fillMaxSize(), scale = zoomL.floatValue, pan = panL.value, rotation = rotateL * 90, mirror = mirror == 1 || mirror == 3)
                // dormant 轨黑层：常驻节点 alpha 0/1 切换（增删节点会闪帧）。Box 无指针
                // 处理器不构成命中目标，事件照旧落到画面层；角标在它之后组合、不被盖住。
                // **alpha 必须在 background 之前**：modifier 链左为外、右为内，`alpha` 只会作用在
                // 它右边的绘制上；写成 `.background(Black).alpha(x)` 时黑底在黑层之外恒不透明，
                // 两窗就被常驻纯黑永久盖死（2026-10-06 双黑真因，与 domBlack 位无关）。
                Box(Modifier.fillMaxSize().alpha(if (domBlackL) 1f else 0f).background(Color.Black))
                // 左窗缩放比例角标（1.0x 自动隐藏），避让左上返回圆钮
                ZoomBadge(
                    zoomL.floatValue,
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 56.dp, top = 12.dp)
                        .graphicsLayer { alpha = topPillAlpha }
                )
                // 左视频顶部居中：高透明「右偏移」显示与快捷切换（点击可开关手动偏移微调），播放时进一步透明化
                if (controlsVisible) {
                    TopFloatingPill(
                        text = stringResource(R.string.compare_offset, formatDuration(offsetMs.longValue)),
                        active = manual,
                        onClick = { manual = !manual },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .graphicsLayer { alpha = topPillAlpha }
                    )
                }
                SideLabel(
                    stringResource(R.string.compare_left, left.name),
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp)
                        .graphicsLayer { alpha = topPillAlpha }
                )
            }
            // 上下两端渐隐的中性细分割线：清晰区隔左右视频，同时不硬切顶部与底部悬浮控制栏
            Box(
                Modifier
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.14f to Color.White.copy(alpha = 0.12f),
                            0.82f to Color.White.copy(alpha = 0.12f),
                            1.0f to Color.Transparent
                        )
                    )
            ) {}
            Box(Modifier.weight(1f - split).fillMaxHeight().clipToBounds().pinchZoom(zoomR, panR)) {
                if (r == null) {
                    // 右半屏空态：纯净电影暗场黑底 + 极微弱中性银白光学漫反射 + 现代液态玻璃悬浮浮岛
                    Box(Modifier.fillMaxSize().background(Color(0xFF050507)), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(240.dp)
                                .background(
                                    Brush.radialGradient(
                                        0.0f to Color.White.copy(alpha = 0.065f),
                                        0.55f to Color.White.copy(alpha = 0.02f),
                                        1.0f to Color.Transparent
                                    )
                                )
                        )
                        GlassSurface(
                            modifier = Modifier.clickable { launchPicker() },
                            tier = WotaGlass.regular,
                            corner = 26.dp,
                            tint = Color(0xFF2A2A32),
                            alphaOverride = 0.50f,
                            borderAlphaOverride = 0.36f
                        ) {
                            Column(
                                Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                            borderAlpha = 0.40f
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
                                    stringResource(R.string.compare_pick_right),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.3.sp
                                    ),
                                    color = Color(0xFFF5F5F7)
                                )
                            }
                        }
                    }
                } else {
                    WotaPlayerSurface(engine = rightEngine, modifier = Modifier.fillMaxSize(), scale = zoomR.floatValue, pan = panR.value, rotation = rotateR * 90, mirror = mirror == 2 || mirror == 3)
                    // alpha 在 background 之前（同上：反过来黑底恒不透明 → 右窗永久黑）
                    Box(Modifier.fillMaxSize().alpha(if (domBlackR) 1f else 0f).background(Color.Black))
                    // 右窗缩放比例角标（1.0x 自动隐藏）
                    ZoomBadge(
                        zoomR.floatValue,
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 10.dp, top = 12.dp)
                            .graphicsLayer { alpha = topPillAlpha }
                    )
                    SideLabel(
                        stringResource(R.string.compare_right, r.name),
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp)
                            .graphicsLayer { alpha = topPillAlpha }
                    )
                }
                // 右视频顶部居中：高透明「左/右·环境音/内录」显示与快捷切换控件（点按切换音源/音轨），播放时进一步透明化
                if (controlsVisible) {
                    TopFloatingPill(
                        text = stringResource(if (audioSide == Side.LEFT) R.string.compare_left_tag else R.string.compare_right_tag) +
                            "·" +
                            stringResource(if (audioTrack == AudioTrackKind.ENV) R.string.player_track_env else R.string.player_track_cap),
                        active = audioSide == Side.RIGHT || audioTrack == AudioTrackKind.CAP,
                        onClick = {
                            if (audioSideDual && audioTrack == AudioTrackKind.ENV) {
                                audioTrack = AudioTrackKind.CAP
                            } else if (audioSide == Side.LEFT) {
                                if (r == null) {
                                    if (audioSideDual) audioTrack = AudioTrackKind.ENV
                                    else banner = R.string.compare_need_right
                                } else {
                                    audioSide = Side.RIGHT
                                    audioTrack = AudioTrackKind.ENV
                                }
                            } else {
                                audioSide = Side.LEFT
                                audioTrack = AudioTrackKind.ENV
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .graphicsLayer { alpha = topPillAlpha }
                    )
                }
            }
        }

        // ② 控制层（与内置播放器统一视觉体系）：无顶栏，仅左上保留一枚高质光学玻璃返回圆钮；
        //    左右采用紧凑无滚动贴边折叠 Dock；底栏与内置播放器同构（左下满宽进度卡 + 右下步退/播放/步进）。

        // 左上角常驻返回圆钮（全沉浸隐藏控件时依然保留出口，播放时柔和透明化）
        WotaIconButton(
            image = Icons.AutoMirrored.Outlined.ArrowBack,
            description = stringResource(R.string.gallery_desc_back),
            onClick = onBack,
            size = 40.dp,
            glyph = 18.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(start = 10.dp, top = 8.dp)
                .graphicsLayer { alpha = backAlpha }
        )

        // 依据横屏手机摆放朝向动态决定左右 Dock 贴边（无竖屏）：
        // 左上右下（ROTATION_90）→ 左远离右贴边；左下右上（ROTATION_270）→ 右远离左贴边
        val cmpDockMargins = rememberDockSideMargins()
        // 左纵向紧凑悬浮折叠 Dock
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(motion.float),
            exit = fadeOut(motion.float),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = cmpDockMargins.leftMargin, top = 14.dp, bottom = 54.dp)
        ) {
            SideDock(
                side = DockSide.Left,
                collapsed = leftDockCollapsed,
                onToggleCollapsed = { leftDockCollapsed = !leftDockCollapsed },
                panelAlpha = chromeAlpha,
                handleAlpha = dockHandleAlpha,
                compact = true,
                flushEdge = cmpDockMargins.leftFlush,
                dimCollapsed = dimForPlayback
            ) {
                PlayerDockIconItem(
                    image = Icons.AutoMirrored.Outlined.VolumeUp,
                    description = stringResource(R.string.compare_side_a),
                    label = stringResource(R.string.compare_side_a),
                    selected = audioSide == Side.LEFT,
                    compact = true,
                    onClick = { audioSide = Side.LEFT }
                )
                PlayerDockIconItem(
                    image = Icons.AutoMirrored.Outlined.VolumeUp,
                    description = stringResource(R.string.compare_side_b),
                    label = stringResource(R.string.compare_side_b),
                    selected = audioSide == Side.RIGHT,
                    compact = true,
                    onClick = {
                        val clip = r
                        if (clip == null) banner = R.string.compare_need_right else audioSide = Side.RIGHT
                    }
                )
                if (audioSideDual) {
                    PlayerDockIconItem(
                        image = Icons.Outlined.GraphicEq,
                        description = stringResource(
                            if (audioTrack == AudioTrackKind.ENV) R.string.player_track_env else R.string.player_track_cap
                        ),
                        label = stringResource(
                            if (audioTrack == AudioTrackKind.ENV) R.string.player_track_env else R.string.player_track_cap
                        ),
                        selected = audioTrack == AudioTrackKind.CAP,
                        compact = true,
                        onClick = {
                            audioTrack = if (audioTrack == AudioTrackKind.ENV) AudioTrackKind.CAP else AudioTrackKind.ENV
                        }
                    )
                }
                PlayerDockLetterItem(
                    letter = "A",
                    letterSize = 12.sp,
                    description = stringResource(R.string.player_ab_a),
                    selected = ab.aMs >= 0,
                    compact = true,
                    onClick = { if (currentTimelineMs() < 0L) banner = R.string.player_ab_invalid else leftEngine.markA() }
                )
                PlayerDockLetterItem(
                    letter = "B",
                    letterSize = 12.sp,
                    description = stringResource(R.string.player_ab_b),
                    selected = ab.bMs >= 0,
                    compact = true,
                    onClick = { if (currentTimelineMs() < 0L || !leftEngine.markB()) banner = R.string.player_ab_invalid }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Repeat,
                    description = stringResource(R.string.player_ab_loop),
                    label = stringResource(R.string.player_ab_loop),
                    selected = ab.loopEnabled,
                    compact = true,
                    onClick = { if (!leftEngine.toggleAbLoop()) banner = R.string.player_ab_invalid }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Close,
                    description = stringResource(R.string.player_ab_clear),
                    label = stringResource(R.string.player_ab_clear),
                    selected = false,
                    compact = true,
                    onClick = { leftEngine.clearAb() }
                )
                PlayerDockIconItem(
                    image = if (timelineLoop) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                    description = stringResource(R.string.compare_loop_full),
                    label = stringResource(R.string.compare_loop_full),
                    selected = timelineLoop,
                    compact = true,
                    onClick = { timelineLoop = !timelineLoop }
                )
            }
        }

        // 右纵向紧凑悬浮折叠 Dock：与左 Dock 按横屏摆放朝向互补贴边
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(motion.float),
            exit = fadeOut(motion.float),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = cmpDockMargins.rightMargin, top = 14.dp, bottom = 54.dp)
        ) {
            SideDock(
                side = DockSide.Right,
                collapsed = rightDockCollapsed,
                onToggleCollapsed = { rightDockCollapsed = !rightDockCollapsed },
                panelAlpha = chromeAlpha,
                handleAlpha = dockHandleAlpha,
                compact = true,
                flushEdge = cmpDockMargins.rightFlush,
                dimCollapsed = dimForPlayback
            ) {
                PlayerDockIconItem(
                    image = Icons.Outlined.Tune,
                    description = stringResource(if (manual) R.string.compare_mode_manual else R.string.compare_mode_auto),
                    label = if (manual) "手动同步" else "自动同步",
                    selected = manual,
                    compact = true,
                    onClick = { manual = !manual }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Sync,
                    description = stringResource(R.string.compare_sync),
                    label = stringResource(R.string.compare_sync),
                    selected = syncing,
                    compact = true,
                    onClick = {
                        val clip = r
                        if (clip == null) banner = R.string.compare_need_right else runAudioSync(clip)
                    }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.History,
                    description = stringResource(R.string.compare_history),
                    label = stringResource(R.string.compare_history),
                    selected = historyOpen,
                    compact = true,
                    onClick = { historyOpen = !historyOpen }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Add,
                    description = stringResource(R.string.compare_add_right),
                    label = "换右片",
                    selected = false,
                    compact = true,
                    onClick = { launchPicker() }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Speed,
                    description = stringResource(R.string.player_speed_title),
                    label = stringResource(speedLabelRes(speed)),
                    selected = speed != PlayerSpeedTiers.DEFAULT,
                    compact = true,
                    modifier = Modifier.pillAnchor { rect -> if (!anyComparePopup && !rightDockCollapsed && rect.width > 0) speedAnchor = rect },
                    onClick = { speedMenu = !speedMenu }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Flip,
                    description = stringResource(R.string.compare_mirror),
                    label = stringResource(R.string.compare_mirror),
                    selected = mirror != 0,
                    compact = true,
                    modifier = Modifier.pillAnchor { rect -> if (!anyComparePopup && !rightDockCollapsed && rect.width > 0) mirrorAnchor = rect },
                    onClick = { mirrorMenu = !mirrorMenu }
                )
                PlayerDockIconItem(
                    image = Icons.AutoMirrored.Outlined.RotateLeft,
                    description = stringResource(R.string.compare_rotate),
                    label = stringResource(R.string.compare_rotate),
                    selected = rotateL != 0 || rotateR != 0,
                    compact = true,
                    modifier = Modifier.pillAnchor { rect -> if (!anyComparePopup && !rightDockCollapsed && rect.width > 0) rotateAnchor = rect },
                    onClick = { rotateMenu = !rotateMenu }
                )
                PlayerDockIconItem(
                    image = Icons.Outlined.Videocam,
                    description = stringResource(R.string.compare_practice),
                    label = "跟练",
                    selected = false,
                    compact = true,
                    onClick = {
                        setPlaying(false)
                        ComparePractice.primeWith(
                            left.id,
                            (practiceOwner as? NavBackStackEntry)?.id
                        )
                        onPractice()
                    }
                )
            }
        }

        // 底部控制层（与内置播放器页完全同构）：左下满宽进度条卡 + 右下「帧步退 / 播放暂停 / 帧步进」
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(motion.float) + scaleIn(motion.float, initialScale = 0.96f),
            exit = fadeOut(motion.float) + scaleOut(motion.float, targetScale = 0.96f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                .graphicsLayer { alpha = chromeAlpha }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (manual) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .wotaGlass(
                                tier = WotaGlass.thin,
                                shape = RoundedCornerShape(16.dp),
                                tint = Color(0xFF141417),
                                tintAlpha = 0.56f,
                                borderColor = Color.White,
                                borderAlpha = 0.20f
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .pointerInput(Unit) {},
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.compare_left_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1AA),
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            WotaSeekBar(
                                fraction = dragLeft ?: if (leftDuration > 0) leftPos.toFloat() / leftDuration.toFloat() else 0f,
                                onDrag = { dragLeft = it },
                                onDragEnd = { frac ->
                                    val target = (frac * leftDuration).toLong().coerceAtLeast(0L)
                                    val rightLive = rightEngine.livePositionMs()
                                    leftEngine.seekTo(target)
                                    dragLeft = null
                                    offsetMs.longValue = rightLive - target
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.compare_right_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1AA),
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            WotaSeekBar(
                                fraction = dragRight ?: run {
                                    val rd = if (rightDur > 0) rightDur else r?.durationMs ?: 0L
                                    if (rd > 0) (rightPos.toFloat() / rd.toFloat()) else 0f
                                },
                                onDrag = { dragRight = it },
                                onDragEnd = { frac ->
                                    val rd = if (rightDur > 0) rightDur else r?.durationMs ?: 0L
                                    val target = (frac * rd).toLong().coerceAtLeast(0L)
                                    val leftLive = leftEngine.livePositionMs()
                                    rightEngine.seekTo(target)
                                    dragRight = null
                                    offsetMs.longValue = target - leftLive
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 左下：满宽进度条卡（中性烟熏液态玻璃胶囊，在纯黑与视频上皆清晰晶莹）
                    Row(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .wotaGlass(
                                tier = WotaGlass.regular,
                                shape = RoundedCornerShape(24.dp),
                                tint = Color(0xFF26262E),
                                tintAlpha = 0.56f,
                                borderColor = Color.White,
                                borderAlpha = 0.30f
                            )
                            .padding(horizontal = 16.dp)
                            .pointerInput(Unit) {},
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            formatDuration(leftPos),
                            style = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                            color = Color(0xFFF5F5F7),
                            maxLines = 1
                        )
                        WotaSeekBar(
                            fraction = unifiedFrac,
                            aFraction = aFrac,
                            bFraction = bFrac,
                            onDrag = { dragUnified = it },
                            onDragEnd = { frac ->
                                seekUnified(frac)
                                dragUnified = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        )
                        Text(
                            formatDuration(timelineSpan),
                            style = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                            color = Color(0xFF8E8E93),
                            maxLines = 1
                        )
                    }
                    // 右下：帧步退 / 播放暂停 / 帧步进（与内置播放器完全相同布局）
                    TransportGroup(
                        playing = playing,
                        onStepBack = { stepBoth(false) },
                        onPlayPause = { setPlaying(!playing) },
                        onStepFwd = { stepBoth(true) },
                        modifier = Modifier.width(156.dp).height(48.dp)
                    )
                }
            }
        }

        // 倍速就近弹层（与单播放页同一枚：锚在底部那颗倍速胶囊上；控制层收起时一并收）
        if (controlsVisible && speedMenu) {
            SpeedTierPopup(
                anchor = speedAnchor,
                current = speed,
                onPick = { tier ->
                    leftEngine.setSpeed(tier)
                    rightEngine.setSpeed(tier)
                    speedMenu = false
                },
                onDismiss = { speedMenu = false }
            )
        }
        // 镜像三选弹层（10-01 修订）：与倍速弹层同一套就近弹范式
        if (controlsVisible && mirrorMenu) {
            MirrorPopup(
                anchor = mirrorAnchor,
                current = mirror,
                onPick = { picked -> mirror = if (picked == mirror) 0 else picked },
                onDismiss = { mirrorMenu = false }
            )
        }
        // 旋转二选弹层（左旋转 / 右旋转，无全旋转）：每次点按逆时针转 90° 并就地刷新右侧度数文本
        if (controlsVisible && rotateMenu) {
            RotatePopup(
                anchor = rotateAnchor,
                leftQuarter = rotateL,
                rightQuarter = rotateR,
                onRotateLeft = { rotateL = nextCcwQuarter(rotateL) },
                onRotateRight = { rotateR = nextCcwQuarter(rotateR) },
                onDismiss = { rotateMenu = false }
            )
        }

        // 权限提示是窗口层（AlertDialog 不占布局），与底部反馈条并列互不影响
        accessPrompt?.let { state ->
            MediaAccessDialog(state = state, onDismiss = { accessPrompt = null })
        }

        // 同步结果反馈条：从底边浮起、2.6s 后淡出（§6 Toast 停留 2600ms，与相机/相册/播放器对齐）。文案钉在快照上，
        // 否则退场动画那一帧 banner 已置空，条子会先变成空的再滑走
        val msg = banner
        val mtn = com.wotagei.cam.ui.anim.LocalMotion.current
        val snapshot = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val toneSnapshot = remember { mutableStateOf(NoticeTone.Neutral) }
        // 必须在组合期间写：LaunchedEffect 是组合之后才跑的，那样 AnimatedVisibility 首次组合
        // 会读到资源 id 0 并抛 NotFoundException（真机实测闪退过）
        if (msg != null) {
            snapshot.intValue = msg
            toneSnapshot.value = compareNoticeTone(msg)
        }
        LaunchedEffect(msg) {
            if (msg != null) {
                kotlinx.coroutines.delay(2600)
                banner = null
            }
        }
        // 画布 81/85：选片失败/同步结果/播放错误走公共 InlineNote（红/橙/蓝/绿语义竖条），保留玻璃底座
        val toastRisePx = with(androidx.compose.ui.platform.LocalDensity.current) {
            mtn.toastRiseDp.dp.roundToPx()
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = msg != null,
            enter = androidx.compose.animation.fadeIn(mtn.float) +
                androidx.compose.animation.slideInVertically(mtn.toastRiseOffset) { toastRisePx },
            exit = androidx.compose.animation.fadeOut(mtn.float) +
                androidx.compose.animation.slideOutVertically(mtn.toastRiseOffset) { toastRisePx },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                Modifier
                    .padding(bottom = 120.dp)
                    .widthIn(max = 420.dp)
                    .wotaGlass(
                        tier = WotaGlass.regular,
                        shape = RoundedCornerShape(WotaShape.level6),
                        tint = WotaColor.surface
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                WotaInlineNote(
                    text = stringResource(snapshot.intValue),
                    tone = toneSnapshot.value
                )
            }
        }
        if (syncing) {
            Box(Modifier.fillMaxSize().background(WotaColor.scrim), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = WotaAccent)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.compare_syncing), color = WotaText, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        // 历史半屏面板：换装录制页同一套自绘半模态（ui/design/SheetSpec 纪律，宿主 BottomPanel）
        // ——原先 M3 ModalBottomSheet(fillMaxHeight(0.55f)) 接不上 480dp 宽/最小高 320/短边 90%
        // 这套档位。BottomPanel 是同层覆盖，必须挂在铺满整屏的根 Box 里（放在最后=绘制在最上）；
        // AnimatedVisibility 隐藏时不组合内容，等价于原先 if(historyOpen) 的按需组合。
        BottomPanel(
            visible = historyOpen,
            onDismiss = { historyOpen = false },
            title = stringResource(R.string.compare_history)
        ) {
            CompareHistorySheet(
                prefs = prefs,
                repo = repo,
                onPick = { clip ->
                    // 历史改选也是最新右片动作（Y35）：取代次作废在途 Picker 回程，
                    // 晚到的旧 Picker 结果不得覆盖这次选择
                    val token = pickGate.newRequest()
                    acceptRightClip(clip, token)
                    historyOpen = false
                }
            )
        }

        // 黑屏取证探针（只在带 extra 的进程里存在，见 ui/CompareProbe）：挂根 Box 的 TopStart，
        // 只画不收指。读数每 200ms 现读，用 live 位置不用轮询快照
        CompareProbeOverlay(
            snapshot = {
                val g = timelineGeo()
                val lL = leftEngine.livePositionMs()
                val lR = rightEngine.livePositionMs()
                CompareProbeState(
                    playerL = leftEngine.hasPlayer,
                    playerR = rightEngine.hasPlayer,
                    boundViewsL = leftEngine.boundViewCount,
                    boundViewsR = rightEngine.boundViewCount,
                    surfaceAvailL = leftEngine.boundSurfaceAvailable(),
                    surfaceAvailR = rightEngine.boundSurfaceAvailable(),
                    viewSizeL = leftEngine.boundViewSize(),
                    viewSizeR = rightEngine.boundViewSize(),
                    domBlackL = domBlackL,
                    domBlackR = domBlackR,
                    cmdBlackL = cmdBlackL,
                    cmdBlackR = cmdBlackR,
                    playingL = leftPlaying,
                    playingR = rightPlaying,
                    tL = lL,
                    tR = lR,
                    off = g.offsetMs,
                    t = CompareTimeline.resolveT(g, lL, lR, domBlackL, domBlackR),
                    tMin = g.tMin,
                    tMax = g.tMax,
                    stateL = leftState,
                    stateR = rightState
                )
            },
            modifier = Modifier.align(Alignment.TopStart)
        )
    }
    }
}

/**
 * 「历史」面板**内容**：把 [CompareHistory] 的记录逐条还原成视频——库内条目经
 * [MediaRepo.clipByIdOnce] 反查，外来来源经 [MediaRepo.clipByUri] 直接解码回程 URI——
 * 还在的显示片名 + 时长（整行点选直接设为右侧视频，并把这条记回队首再收面板），
 * 已不存在的（删了/换库/URI 失效）显示灰色占位行，行尾删除钮把这条记录摘掉后就地刷新。
 *
 * 容器（标题/关闭钮/scrim/滚动/宽高纪律）全部由录制页同一枚 [BottomPanel] 提供——
 * 本函数只管行列表。换装取舍：M3 ModalBottomSheet 的**手势下滑关闭**没有等价搬过来
 * （自绘容器做拖拽收起要另起 anchoredDraggable 一套，代价大于收益），关闭语义由
 * scrim 点击 + 标题行关闭钮承担，与录制页全部面板一致；M3 的半开档/手势条避让
 * 也一并由 BottomPanel 的最小高 320dp 与 safeDrawingPadding 取代。
 * 行配色全部即时切换（#81：面板内不做任何颜色/尺寸动画）。
 */
@Composable
private fun CompareHistorySheet(
    prefs: SharedPreferences,
    repo: MediaRepo,
    onPick: (VideoClip) -> Unit
) {
    // 记录 → (记录, 反查结果)；反查 null = 视频已不存在。面板由 BottomPanel 的
    // AnimatedVisibility 承载：隐藏时不组合、打开瞬间才进组合，LaunchedEffect 首组合必跑；
    // 行内删除后靠 refresh 换 key 重解析。
    // 解析直接用 LaunchedEffect 自己的协程（一次性反查 clipByIdOnce 自带 IO 切换），不丢进外部 scope：
    // 外部 scope 在换 key 重解析时不会取消上一个任务，旧结果可能反过来盖掉刚删完的新列表。
    var items by remember { mutableStateOf<List<Pair<CompareHistory.Entry, VideoClip?>>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        val resolved = ArrayList<Pair<CompareHistory.Entry, VideoClip?>>()
        CompareHistory.entries(prefs).forEach { entry ->
            // 库内条目按 mediaId 一次性反查；外来来源没有 MediaStore 行，直接按历史里存的
            // 回程 URI 解码（clipByUri 自带 IO 切换）。两条都失败 = 失效行（灰度删除线）。
            val clip = if (entry.rightId > 0L) {
                // 库内条目优先按 id；权限态变化/行暂时不可见时回退到历史里存的 URI，
                // 否则「视频还在、只是这一行查不到」会被误显示成「视频已不存在」
                repo.clipByIdOnce(entry.rightId) ?: entry.rightUri?.let { repo.clipByUri(Uri.parse(it)) }
            } else {
                entry.rightUri?.let { repo.clipByUri(Uri.parse(it)) }
            }
            resolved += entry to clip
        }
        items = resolved
    }
    Column(Modifier.fillMaxWidth()) {
        if (items.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.compare_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    // 底从 WotaSurface 换成 BottomPanel 的 AcrylicScrim(0xB3)：正文压 scrim
                    // 只准 textHi（textMid worst ≈4.28 < 4.5），与录制页面板同一纪律
                    color = WotaText
                )
            }
        } else {
            items.forEach { (entry, clip) ->
                val c = clip
                if (c == null) {
                    // 失效行：灰度语义交给删除线 + 行尾删除钮
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            // 外来来源没有库行：读不到多半是临时授权过期，不是文件被删
                            stringResource(
                                if (entry.rightId > 0L) R.string.compare_history_missing
                                else R.string.compare_history_unreadable
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            // 正文压 AcrylicScrim 只准 textHi（同上）；「失效」语义由删除线承担
                            color = WotaText,
                            textDecoration = TextDecoration.LineThrough,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            CompareHistory.remove(prefs, entry.key)
                            refresh++
                        }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.compare_history_remove),
                                tint = WotaTextDim
                            )
                        }
                    }
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(c) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            c.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WotaText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatDuration(c.durationMs),
                            style = MonoStyle,
                            // 时长读数与片名同为正文字号（MonoStyle=bodyLarge）：压 scrim 一并升 textHi
                            color = WotaText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SideLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFFF2F2F7),
        modifier = modifier
            .padding(6.dp)
            .widthIn(max = 114.dp)
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = WotaShape.pill,
                tint = Color(0xFF22222A),
                tintAlpha = 0.60f,
                borderColor = Color.White,
                borderAlpha = 0.28f
            )
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

/**
 * 镜像三选弹层（10-01 修订）：左镜像 / 右镜像 / 全镜像，三行等长各 3 字。
 * 与单播放页 [SpeedTierPopup] 同一套 [WotaPillPopup] 就近弹范式，120dp 定宽（10-01
 * 用户指令收窄弹窗）——宽度账：3 字×12sp ≈ 36dp + 行内左右边距 20dp + 对勾 15dp ≈ 71dp，
 * 文本区 85dp 富余，即使 fontScale 放大也装得下。
 * 约定：**点当前已选项 = 关闭镜像**（调用方把 0 写回去）；再点底部胶囊收弹层。
 * 激活语义由行尾 accent 对勾承担（图形件压 3.0 档）；文字保持浅色——
 * accent 换 HarmonyOS 蓝后不当小字色的既定纪律。
 */
@Composable
private fun MirrorPopup(
    anchor: androidx.compose.ui.unit.IntRect,
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    WotaPillPopup(
        anchor,
        onDismiss,
        title = stringResource(R.string.compare_mirror),
        maxWidth = 172.dp,
        contentPadding = 12.dp,
        verticalPadding = 10.dp,
        showDismiss = false,
        translucent = true
    ) {
        Column(Modifier.width(140.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(
                1 to R.string.compare_mirror_left,
                2 to R.string.compare_mirror_right,
                3 to R.string.compare_mirror_all
            ).forEach { (value, res) ->
                val picked = value == current
                val rowShape = RoundedCornerShape(10.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(rowShape)
                        .background(if (picked) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onPick(value) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(res),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (picked) Color(0xFFFAFAFC) else Color(0xFFD4D4D8),
                        modifier = Modifier.weight(1f)
                    )
                    if (picked) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 逆时针四分之一圈计数（0→3→2→1→0）换算为用户感知的逆时针累积度数（0°→90°→180°→270°→0°）：
 * 点按 1 次（quarter=3，画面 rotationZ=270°）显示 90°；点按 3 次（quarter=1）显示 270°。
 */
internal fun ccwDisplayDegrees(quarter: Int): Int {
    val norm = ((quarter % 4) + 4) % 4
    return ((4 - norm) % 4) * 90
}

/**
 * 对比页旋转二选弹层（与 [MirrorPopup] 同构的液态玻璃就近弹层，无全旋转项）：
 * - 仅含「左旋转」与「右旋转」两行；
 * - 每次点按逆时针旋转 90°（不关闭弹窗方便连续点按至 180°/270°），文本右侧实时显示对应度数（0°/90°/180°/270°）。
 */
@Composable
private fun RotatePopup(
    anchor: androidx.compose.ui.unit.IntRect,
    leftQuarter: Int,
    rightQuarter: Int,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onDismiss: () -> Unit
) {
    WotaPillPopup(
        anchor,
        onDismiss,
        title = stringResource(R.string.compare_rotate),
        maxWidth = 184.dp,
        contentPadding = 12.dp,
        verticalPadding = 10.dp,
        showDismiss = false,
        translucent = true
    ) {
        Column(Modifier.width(152.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(
                Triple(R.string.compare_rotate_left, ccwDisplayDegrees(leftQuarter), onRotateLeft),
                Triple(R.string.compare_rotate_right, ccwDisplayDegrees(rightQuarter), onRotateRight)
            ).forEach { (labelRes, deg, onTap) ->
                val rotated = deg != 0
                val rowShape = RoundedCornerShape(10.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(rowShape)
                        .background(if (rotated) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(onClick = onTap)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (rotated) Color(0xFFFAFAFC) else Color(0xFFD4D4D8),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${deg}°",
                        style = MonoStyle.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                        color = if (rotated) Color.White else Color(0xFF8E8E93),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 对比页双视频顶部居中高透明液态玻璃胶囊（「右偏移」与「左/右·环境音/内录」）：
 * 中性烟熏光学玻璃底 + 45° 折射微光边 + 左侧精密状态圆点，在纯黑与视频背景上皆通透清晰。
 */
@Composable
private fun TopFloatingPill(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (active) Color.White else Color(0xFF282830),
                tintAlpha = if (active) 0.22f else 0.58f,
                borderColor = Color.White,
                borderAlpha = if (active) 0.44f else 0.32f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 4.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier
                .size(4.5.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.48f))
        )
        Text(
            text = text,
            style = MonoStyle.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
            color = if (active) Color.White else Color(0xFFF2F2F7),
            maxLines = 1
        )
    }
}

/** 每片缩放倍率角标（参考图左上角 x1.2088724 那枚）：1x 附近不组合；缩小（下限 0.1x）同样显示。wotaGlass(thin) 胶囊。 */
@Composable
private fun ZoomBadge(zoom: Float, modifier: Modifier = Modifier) {
    if (zoom in 0.99f..1.01f) return
    Text(
        stringResource(R.string.player_zoom_badge, zoom),
        style = MonoStyle,
        color = WotaColor.textHi,
        maxLines = 1,
        modifier = modifier
            .wotaGlass(tier = WotaGlass.thin, shape = WotaShape.pill)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** 在 Default 线程跑音频对齐，结果回主线程 */
@Composable
private fun rememberSyncLauncher(): (android.content.Context, VideoClip, VideoClip, (AudioSync.Result) -> Unit) -> Unit {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return { ctx, l, rr, done ->
        scope.launch {
            val res = AudioSync.align(ctx, l.uri, rr.uri)
            done(res)
        }
    }
}

@Composable
private fun <T> Flow<T>.collectState(initial: T): State<T> = collectAsState(initial)
