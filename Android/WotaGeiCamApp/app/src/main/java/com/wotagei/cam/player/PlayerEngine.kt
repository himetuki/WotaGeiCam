// Media3 的 PlayerView/ExoPlayer.Builder/DefaultRenderersFactory 带有 @UnstableApi，
// 但这是官方推荐给非通用播放器的公开入口（AGP 会按 lint 报 UnsafeOptInUsageError），整文件认下来。
@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.wotagei.cam.player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.wotagei.cam.diag.Diag
import com.wotagei.cam.media.VideoClip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.jvm.Volatile
import kotlin.math.abs
import kotlin.math.roundToInt

/** 循环模式：不循环 / 单视频循环（AB 段循环用 [AbRange]，不走 repeat） */
enum class LoopMode { OFF, ONE }

/** AB 段：-1 表示未打点 */
data class AbRange(val aMs: Long = -1L, val bMs: Long = -1L, val loopEnabled: Boolean = false) {
    val valid: Boolean get() = aMs >= 0 && bMs > aMs
}

/**
 * 最近一次播放失败的现场（诊断用）。
 * [code] 即 `PlaybackException.errorCode`，[codeName] 为其可读名，[cause] 为底层原因链。
 */
data class PlaybackError(val code: Int, val codeName: String, val cause: Throwable?)

/** 倍速档位（需求 27 行：0.1 / 0.3 / 0.5 / 0.75 / 1.0） */
object PlayerSpeedTiers {
    val TIERS = listOf(0.1f, 0.3f, 0.5f, 0.75f, 1.0f)
    const val DEFAULT = 1.0f
    fun normalize(f: Float): Float = TIERS.minByOrNull { kotlin.math.abs(it - f) } ?: DEFAULT
}

/**
 * 倍速的音频口径（2026-11-10 用户二次确认）：**音高与音色保持 1.0，只把原声拉长时间**。
 *
 * 用户口径原文：0.1x/0.3x/0.5x/0.75x/1.0x 的音频“音色、音高要保持而不是变深沉，
 * 仅呈现为原声拉长”。因此 pitch 恒 1.0 —— 不做磁带式变调（那会把男声压成低频轰鸣）。
 * 时间拉伸由 media3 的 Sonic 完成；0.1x 这类极端慢放受平台算法限制，可能残留轻微机械感，
 * 这是“原声不变调”的物理代价。若真机仍觉得刺耳，下一步的候选是“低于阈值静音/提示”
 * 或换更高质量的时间拉伸器，不得改回随速度变调。
 *
 * 对比纠偏（[PlayerEngine.nudgeSpeedForSync]）同样保持 pitch=1.0、只微调 speed，
 * 纠偏周期内音色不会漂。
 */
internal fun audioPitchFor(@Suppress("UNUSED_PARAMETER") speed: Float): Float = 1f

/** 新实例起播要套用的倍速参数（速度取缓存档位、pitch 恒 1.0；纯值对象供 JVM 单测直打） */
internal data class CachedPlayback(val speed: Float, val pitch: Float)

/**
 * [PlayerEngine.build] 建新实例时套用的**缓存倍速**：先设倍速再选片/重建时，UI 已显示慢放，
 * 旧实现在 build 里不下发缓存值，新 ExoPlayer 会按默认 1.0 起播直到下一次 setSpeed/同步。
 * 速度先归一到档位（与 setSpeed 同口径），pitch 仍恒 1.0（原声口径见 [audioPitchFor]）。
 */
internal fun cachedPlaybackOf(speed: Float): CachedPlayback {
    val tier = PlayerSpeedTiers.normalize(speed)
    return CachedPlayback(tier, audioPitchFor(tier))
}

/**
 * Media3 封装。
 *
 * 【两种"暂停"严格区分】（记录的真实 NPE 事故：官方 stepFrame 先调破坏性 pause() 再读 currentPosition）
 * - [softPause]：唯一允许的「暂停」语义，只改 playWhenReady，播放器与状态保留，seek/步进/恢复都可用；
 * - [releasePlayer]：不可逆，之后任何方法都不得触碰 player（本类内部一律走 null 检查，released 后全部空操作）。
 *
 * 进度只有一个数据源：120ms 轮询 tick 同时产出 [positionMs]、[durationMs] 与 AB 回绕（/5）。
 *
 * 帧步进维持既有 seekTo 策略；SeekParameters 属 exoplayer 包，依赖维护不顺带改变寻帧语义。
 */
class PlayerEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tick: Job? = null

    private var player: ExoPlayer? = null
    private val boundViews = ArrayList<PlayerView>()

    /** 步进已发出但尚未落地时记下的目标：seek 未完成期间 currentPosition 仍是旧值，连点要在它之上继续推进 */
    private var pendingStepMs: Long? = null
    private var pendingStepTicks = 0

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackState = MutableStateFlow(Player.STATE_IDLE)
    val playbackState: StateFlow<Int> = _playbackState.asStateFlow()

    private val _error = MutableStateFlow(false)
    val error: StateFlow<Boolean> = _error.asStateFlow()

    /** 最近一次播放失败详情；换片（[attach]）与销毁（[releasePlayer]）时清空 */
    private val _playbackError = MutableStateFlow<PlaybackError?>(null)
    val playbackError: StateFlow<PlaybackError?> = _playbackError.asStateFlow()

    private val _fps = MutableStateFlow(DEFAULT_FPS)
    val fps: StateFlow<Float> = _fps.asStateFlow()

    private val _ab = MutableStateFlow(AbRange())
    val ab: StateFlow<AbRange> = _ab.asStateFlow()

    private val _speed = MutableStateFlow(PlayerSpeedTiers.DEFAULT)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _loopModeState = MutableStateFlow(LoopMode.OFF)
    val loopModeState: StateFlow<LoopMode> = _loopModeState.asStateFlow()

    /**
     * 当前媒体的全部**音频** TrackGroup（内录体系批 4）：下标即容器轨序——双轨内录片
     * groups[0]=环境轨、groups[1]=内录轨（env<cap 轨序由 CodecRecorder 门序结构保证；
     * env 零样本废弃后的 cap-only 单轨段无法与普通录像区分，批 4 口径=三控件静默不显）。
     * 换片即清空，等 onTracksChanged 重报。
     */
    private val _audioGroups = MutableStateFlow<List<Tracks.Group>>(emptyList())
    val audioGroups: StateFlow<List<Tracks.Group>> = _audioGroups.asStateFlow()

    var released: Boolean = false
        private set

    /**
     * 当前片。主线程写（[attach] / [releasePlayer]）；帧率兜底探测在 IO 线程读它做「还是同一片」
     * 复核，所以必须 @Volatile（与 GlRenderEngine 的跨线程字段同一纪律）。
     */
    @Volatile
    var currentUri: Uri? = null
        private set

    /**
     * AB 回绕扩展点（对比页用它让两台 ExoPlayer 同时回到 A）。
     * 返回 true 表示外部已处理，引擎不再自行 seekTo(A)。
     */
    var abWrapHook: ((aMs: Long, posMs: Long) -> Boolean)? = null

    /** 与规格 `var loopMode: LoopMode` 对齐；Compose 侧读 [loopModeState] */
    var loopMode: LoopMode
        get() = _loopModeState.value
        set(value) {
            _loopModeState.value = value
            Diag.i(TAG, "loopMode stateWritten=true released=$released singleLoop=${_loopModeState.value == LoopMode.ONE} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid}")
            applyRepeat()
        }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onPlaybackStateChanged(state: Int) {
            _playbackState.value = state
            if (state == Player.STATE_READY) refreshDurations()
        }

        override fun onTracksChanged(tracks: Tracks) {
            readFrameRate(tracks)
            readAudioGroups(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            _error.value = true
            _playbackError.value = PlaybackError(error.errorCode, error.errorCodeName, error.cause)
            // 失败现场必须落盘：库内片与外来 content:// URI 的失败原因（权限/编解码/容器）
            // 在界面上长得一样，只靠 code/name/uri 才能区分。uri 只在已 attach 过时才记。
            val uri = currentUri
            if (uri != null) {
                Diag.w(TAG, "播放失败 code=${error.errorCode} name=${error.errorCodeName} uri=$uri", error)
            } else {
                Diag.w(TAG, "播放失败 code=${error.errorCode} name=${error.errorCodeName}", error)
            }
        }
    }

    // region 生命周期

    /** 幂等：同一 uri 只换源一次；播放器实例复用，不重建（避免离屏页反复 release） */
    fun attach(uri: Uri) {
        Diag.d(TAG, "attach released=$released sameUri=${currentUri == uri} hasPlayer=${player != null} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid}")
        if (released) return
        val p = player ?: build().also { player = it }
        if (currentUri == uri) {
            // 同 URI 重选：上一轮确实失败过才真正重试——「去系统设置开完权限，回来再选同一条」
            // 是外来来源最常见的恢复路径，原先这里直接 return，等于永远停在错误态。
            // 没失败过则保持既有的「不重建」幂等语义。两个错误态必须一起清，否则会出现
            // 「横幅清了但 error 仍是 true」的矛盾状态（PlaybackError 与 error 是同一现场的两面）。
            if (!_error.value) {
                if (tick?.isActive != true) startTick()
                return
            }
            _error.value = false
            _playbackError.value = null
            _positionMs.value = 0L
            p.seekTo(0L)
            p.prepare()
            if (tick?.isActive != true) startTick()
            return
        }
        currentUri = uri
        // 换片即新一轮播放：上一轮失败现场不再成立
        _playbackError.value = null
        _error.value = false
        _positionMs.value = 0L
        pendingStepMs = null
        // 换片必须先清上一片的音频 override 与轨读数：TrackGroup 以格式为等价键，
        // 跨片残留的 override 指向已不存在的组（选轨态由 UI 会话态持有，引擎只留原生层）
        _audioGroups.value = emptyList()
        clearAudioOverride()
        p.setMediaItem(MediaItem.fromUri(uri))
        p.playWhenReady = false
        restoreAb(uri)
        p.prepare()
        startTick()
    }

    private fun build(): ExoPlayer {
        val renderers = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        val selector = DefaultTrackSelector(context)
        val p = ExoPlayer.Builder(context)
            .setRenderersFactory(renderers)
            .setTrackSelector(selector)
            .build()
            .apply {
                // 帧步进按帧栅格对齐目标后交给 seekTo；保留原策略（见 stepFrame）。
                // SeekParameters 在 exoplayer 而非 common 中；本轮升级不额外启用 EXACT。
                addListener(listener)
                repeatMode = Player.REPEAT_MODE_OFF
                // Y34：新实例先把**缓存档位**应用再挂片起播。setSpeed 可能早于 build（右片尚未
                // attach 时用户已切 0.3×），旧实现只在 setSpeed 当下写 player，缓存值不会随
                // 新实例下发，右片会以默认 1.0× 起步直到同步路径再补一次。此赋值在 apply 内，
                // 早于函数尾的 boundViews 补挂与 attach 的 setMediaItem/prepare。
                val cached = cachedPlaybackOf(_speed.value)
                playbackParameters = androidx.media3.common.PlaybackParameters(cached.speed, cached.pitch)
            }
        // player 是 attach 里懒建的，晚于首帧：AndroidView 的 factory/update 先跑，bind 只把视图
        // 登记进 boundViews（此时 view.player = null）。这里建好后**补挂**一次，登记过的视图当场
        // 拿到 player；此后 update 的重绑是幂等增益（PlayerView.setPlayer 同实例自带短路，不闪帧）。
        // 快照遍历：防遍历期间 boundViews 被增删（bind/unbind）。
        boundViews.toList().forEach { runCatching { it.player = p } }
        return p
    }

    /**
     * 非破坏性暂停：唯一允许的「暂停」语义。
     * 播完（STATE_ENDED）后再点播放/双击 = 重播：ExoPlayer 在 ENDED 停在末帧，只置
     * playWhenReady=true 不会重放、必须先 seek 回起点（用户 2026-10-01 反馈：播完后
     * 播放键与双击都无效）。seek(0) 后状态走 BUFFERING→READY，播放由 playWhenReady 自然接上。
     */
    fun softPause(paused: Boolean) {
        val p = player ?: return
        // 恢复播放即放弃步进目标：位置从此由播放推进决定，继续护着会把 AB 回绕卡住
        if (!paused) {
            pendingStepMs = null
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
        }
        p.playWhenReady = !paused
        _isPlaying.value = if (paused) false else p.isPlaying
    }

    /** 不可逆销毁；此后所有方法都是空操作 */
    fun releasePlayer() {
        if (released) return
        released = true
        Diag.i(TAG, "release stateWritten=true released=true hasPlayer=${player != null} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
        tick?.cancel()
        tick = null
        boundViews.toList().forEach { runCatching { it.player = null } }
        boundViews.clear()
        val p = player
        player = null
        currentUri = null
        runCatching { p?.removeListener(listener) }
        runCatching { p?.release() }
        _isPlaying.value = false
        _playbackState.value = Player.STATE_IDLE
        _playbackError.value = null
    }

    // endregion

    // region 播放控制

    fun seekTo(ms: Long) {
        Diag.d(TAG, "position action=seekTo hasPlayer=${player != null} targetMs=${ms.coerceAtLeast(0L)} polledPositionMs=${_positionMs.value}")
        val p = player ?: return
        val target = ms.coerceAtLeast(0L)
        pendingStepMs = null
        p.seekTo(target)
        // 这里保留乐观覆写：拖进度条要即时反馈，回跳由拖动中本地值覆盖承担
        _positionMs.value = target
        Diag.d(TAG, "position action=seekTo stateWritten=true targetMs=$target statePositionMs=${_positionMs.value}")
    }

    /** 同一时刻可读的真实位置（对比页算左右偏移用，避开 120ms 轮询的量化误差） */
    fun livePositionMs(): Long {
        val t = player?.currentPosition ?: -1L
        val result = if (t >= 0L) t else _positionMs.value
        Diag.d(TAG, "position action=livePositionMs hasPlayer=${player != null} rawValid=${t >= 0L} rawPositionMs=$t polledPositionMs=${_positionMs.value} resultMs=$result")
        return result
    }

    /**
     * 帧步进 / 帧后退。
     *
     * 目标一律对齐帧栅格（前进取 floor+1、后退取 ceil-1），反复点不会停在非帧首、来回点也不漂移；
     * 这里只定义目标帧栅格，不把 seekTo 的实际解码落点冒充精确逐帧（见类注释）。
     * 不乐观覆写 [positionMs]（进度只由轮询回读，避免 seek 未完成时进度条回跳），
     * 连点不吞步靠 [pendingStepMs] 记住上一次已发出的目标。
     * 先 [softPause] 再读位置 —— 绝不能调破坏性 pause（NPE 事故）。
     *
     * @return 本次对齐后的目标位置（对比页要用它同步右引擎，此时 [positionMs] 还没跟上）
     */
    fun stepFrame(fwd: Boolean): Long {
        val p = player ?: return _positionMs.value
        softPause(true)
        val frameMs = 1000.0 / _fps.value.coerceAtLeast(1f)
        val target = FrameStep.next(pendingStepMs, p.currentPosition, frameMs, fwd, _durationMs.value)
        p.seekTo(target)
        pendingStepMs = target
        pendingStepTicks = 0
        return target
    }

    fun setSpeed(f: Float) {
        val tier = PlayerSpeedTiers.normalize(f)
        _speed.value = tier
        val p = player ?: return
        // 旧 setPlaybackSpeed 只动 speed（pitch 恒 1.0），低速档是极端 WSOLA 拉伸＝刺耳；
        // 原声口径见 [audioPitchFor]（pitch 恒 1.0，只拉长时间）。speed 与 pitch 一次写齐，避免两次重配音频缓冲。
        p.playbackParameters = androidx.media3.common.PlaybackParameters(tier, audioPitchFor(tier))
    }

    /**
     * 对比播放纠偏专用（用户 2026-10-04「同步后右片卡顿」修复）：在**用户倍速档**的基础上
     * 微调实际播放速率做软追赶——[driftMs] 是右片相对目标的超前量（正=超前应放慢、负=落后应加快），
     * ±400ms 内线性折算 ±10% 速率、超出钳到端点；漂移归零自动回到用户档。
     *
     * 不碰 [speed] 状态：倍速胶囊显示的仍是用户档，这里只动底层实际速率。
     * 与 [setSpeed] 的关系：setSpeed 把底层重置回用户档（纠偏自然失效，下一纠偏周期重新叠加），
     * 两者不冲突。目标速率与当前实际速率差 ≤0.002 时不写——setPlaybackParameters 同值重写
     * 也会触发音频缓冲重配，纠偏周期每 800ms 来一次就是可闻的嗒声。
     */
    fun nudgeSpeedForSync(driftMs: Long) {
        val p = player ?: return
        val base = _speed.value
        val factor = 1.0 - driftMs.coerceIn(-400L, 400L) / 4000.0
        val target = (base * factor).toFloat()
        val current = p.playbackParameters.speed
        if (kotlin.math.abs(current - target) > 0.002f) {
            // 直接构造新 PlaybackParameters（media3 1.1.1 无 buildUpon）。pitch 咬住用户档
            // （audioPitchFor(base)）不随微调漂：纠偏只产生 ≤±10% 的轻微 WSOLA 拉伸，不可闻；
            // 若 pitch 也跟着 target 走，每个纠偏周期都会重采样一次音色，反而是可闻的嗒声。
            p.playbackParameters = androidx.media3.common.PlaybackParameters(target, audioPitchFor(base))
        }
    }

    fun setVolume(v: Float) {
        player?.volume = v.coerceIn(0f, 1f)
    }

    // region 音轨选择（内录体系批 4）

    /**
     * 强制选中第 [groupIndex] 个音频组的第 [trackIndex] 条轨道（Media3 1.1.1：
     * TrackSelectionOverride + setOverrideForType，覆盖 AUDIO 类型默认选择）。
     * 组下标越界/播放器已释放一律空操作——UI 侧按 [audioGroups] 的当下快照发号，
     * 换片竞态在这里兜底。
     */
    fun setAudioTrackOverride(groupIndex: Int, trackIndex: Int) {
        val p = player ?: return
        val group = _audioGroups.value.getOrNull(groupIndex) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
            .build()
    }

    /** 清除音频选轨 override，回到默认选择（默认即容器第一条音轨=环境轨） */
    fun clearAudioOverride() {
        val p = player ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .build()
    }

    private fun readAudioGroups(tracks: Tracks) {
        _audioGroups.value = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    }

    // endregion

    private fun applyRepeat() {
        Diag.d(TAG, "AB action=applyRepeat hasPlayer=${player != null} singleLoop=${_loopModeState.value == LoopMode.ONE} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid}")
        val p = player ?: return
        val ab = _ab.value
        // AB 段循环激活时交出循环控制权，避免与 REPEAT_MODE_ONE 打架
        p.repeatMode = if (_loopModeState.value == LoopMode.ONE && !ab.loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        Diag.d(TAG, "AB action=applyRepeat repeatModeOne=${_loopModeState.value == LoopMode.ONE && !ab.loopEnabled} singleLoop=${_loopModeState.value == LoopMode.ONE} abLoop=${ab.loopEnabled}")
    }

    // endregion

    // region AB 段循环

    /** 打点 A：若已有 B 且 B ≤ A，则清 B 并关循环 */
    fun markA(): Boolean {
        if (released) {
            Diag.i(TAG, "AB action=markA accepted=false stateWritten=false released=true hasPlayer=${player != null} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
            return false
        }
        val pos = currentPosition()
        val cur = _ab.value
        val b = if (cur.bMs > pos) cur.bMs else -1L
        val next = AbRange(pos, b, cur.loopEnabled && b > 0 && b > pos)
        _ab.value = next
        val written = _ab.value
        Diag.i(TAG, "AB action=markA accepted=true stateWritten=true released=$released hasPlayer=${player != null} polledPositionMs=${_positionMs.value} pendingStep=${pendingStepMs != null} pendingStepMs=${pendingStepMs ?: -1L} originalPositionMs=$pos durationMs=${_durationMs.value} beforeA=${cur.aMs} beforeB=${cur.bMs} beforeLoop=${cur.loopEnabled} stateA=${written.aMs} stateB=${written.bMs} stateLoop=${written.loopEnabled} stateValid=${written.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
        persistAb()
        applyRepeat()
        return true
    }

    /** 打点 B：需已有 A 且 B > A，成功即自动开循环 */
    fun markB(): Boolean {
        if (released) {
            Diag.i(TAG, "AB action=markB accepted=false stateWritten=false released=true hasPlayer=${player != null} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
            return false
        }
        val cur = _ab.value
        val pos = currentPosition()
        if (cur.aMs < 0 || pos <= cur.aMs) {
            Diag.i(TAG, "AB action=markB accepted=false stateWritten=false released=$released hasPlayer=${player != null} validA=${cur.aMs >= 0} bAfterA=${pos > cur.aMs} polledPositionMs=${_positionMs.value} pendingStep=${pendingStepMs != null} pendingStepMs=${pendingStepMs ?: -1L} originalPositionMs=$pos durationMs=${_durationMs.value} beforeA=${cur.aMs} beforeB=${cur.bMs} beforeLoop=${cur.loopEnabled} stateA=${cur.aMs} stateB=${cur.bMs} stateLoop=${cur.loopEnabled} stateValid=${cur.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
            return false
        }
        val next = AbRange(cur.aMs, pos, true)
        _ab.value = next
        val written = _ab.value
        Diag.i(TAG, "AB action=markB accepted=true stateWritten=true released=$released hasPlayer=${player != null} polledPositionMs=${_positionMs.value} pendingStep=${pendingStepMs != null} pendingStepMs=${pendingStepMs ?: -1L} originalPositionMs=$pos durationMs=${_durationMs.value} beforeA=${cur.aMs} beforeB=${cur.bMs} beforeLoop=${cur.loopEnabled} stateA=${written.aMs} stateB=${written.bMs} stateLoop=${written.loopEnabled} stateValid=${written.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
        persistAb()
        applyRepeat()
        return true
    }

    /** 循环开关：仅在 A/B 合法时能开启 */
    fun toggleAbLoop(): Boolean {
        val cur = _ab.value
        if (!cur.valid) {
            Diag.i(TAG, "AB action=toggleLoop accepted=false stateWritten=false released=$released hasPlayer=${player != null} abValid=false abA=${cur.aMs} abB=${cur.bMs} abLoop=${cur.loopEnabled} singleLoop=${_loopModeState.value == LoopMode.ONE}")
            return false
        }
        val next = cur.copy(loopEnabled = !cur.loopEnabled)
        _ab.value = next
        val written = _ab.value
        Diag.i(TAG, "AB action=toggleLoop accepted=true stateWritten=true released=$released hasPlayer=${player != null} stateA=${written.aMs} stateB=${written.bMs} stateLoop=${written.loopEnabled} stateValid=${written.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
        persistAb()
        applyRepeat()
        return true
    }

    fun clearAb() {
        val cur = _ab.value
        _ab.value = AbRange()
        val written = _ab.value
        Diag.i(TAG, "AB action=clear accepted=true stateWritten=true released=$released hasPlayer=${player != null} polledPositionMs=${_positionMs.value} beforeA=${cur.aMs} beforeB=${cur.bMs} beforeLoop=${cur.loopEnabled} stateA=${written.aMs} stateB=${written.bMs} stateLoop=${written.loopEnabled} stateValid=${written.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
        persistAb()
        applyRepeat()
    }

    /** 打点用的位置：步进目标尚未落地时以目标为准，否则 A/B 会打在 seek 之前的旧帧上 */
    private fun currentPosition(): Long = pendingStepMs ?: player?.currentPosition ?: _positionMs.value

    private fun restoreAb(uri: Uri) {
        val sp = prefs()
        val a = sp.getLong(key(KEY_A, uri), -1L)
        var b = sp.getLong(key(KEY_B, uri), -1L)
        // 损坏/旧版本残留的 A>B 数据按 markA 自身的修复口径收整（B ≤ A 即清 B）：
        // UI 写侧永远造不出 A>B（markB 强制 pos > A），读侧收整后进度条不会画出交叉刻度
        if (a >= 0 && b >= 0 && b <= a) b = -1L
        val loop = sp.getBoolean(key(KEY_LOOP, uri), false)
        _ab.value = AbRange(a, b, loop && a >= 0 && b > a)
        val written = _ab.value
        Diag.i(TAG, "AB action=restore stateWritten=true released=$released hasPlayer=${player != null} stateA=${written.aMs} stateB=${written.bMs} stateLoop=${written.loopEnabled} stateValid=${written.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")
        applyRepeat()
    }

    private fun persistAb() {
        val uri = currentUri ?: return
        val ab = _ab.value
        prefs().edit()
            .putLong(key(KEY_A, uri), ab.aMs)
            .putLong(key(KEY_B, uri), ab.bMs)
            .putBoolean(key(KEY_LOOP, uri), ab.loopEnabled)
            .apply()
    }

    private fun key(prefix: String, uri: Uri): String = "$prefix:$uri"

    private fun prefs() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // endregion

    // region 轮询（唯一进度源）

    private fun startTick() {
        tick?.cancel()
        // ExoPlayer 只允许在主线程访问，轮询协程必须钉在 Main 上（否则 verifyApplicationThread 直接崩）
        tick = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                pollOnce()
                delay(POLL_MS)
            }
        }
    }

    private fun pollOnce() {
        val p = player ?: return
        if (released) return
        val rawPositionMs = p.currentPosition
        val pos = rawPositionMs.coerceAtLeast(0L)
        resolvePendingStep(pos)
        _positionMs.value = pos
        val dur = p.duration.coerceAtLeast(0L)
        if (dur != _durationMs.value) _durationMs.value = dur
        Diag.d(TAG, "position action=poll stateWritten=true hasPlayer=true rawPositionMs=$rawPositionMs polledPositionMs=${_positionMs.value} durationMs=${_durationMs.value} pendingStep=${pendingStepMs != null} pendingStepMs=${pendingStepMs ?: -1L} abA=${_ab.value.aMs} abB=${_ab.value.bMs} abLoop=${_ab.value.loopEnabled} abValid=${_ab.value.valid} singleLoop=${_loopModeState.value == LoopMode.ONE}")

        val ab = _ab.value
        // 步进未落地期间不做 AB 回绕，否则刚跨出去的一帧会被立刻拉回 A 点
        if (ab.loopEnabled && ab.valid && pendingStepMs == null && pos >= ab.bMs) {
            val handled = abWrapHook?.invoke(ab.aMs, pos) == true
            if (!handled) {
                Diag.d(TAG, "AB action=wrap hookHandled=false stateA=${ab.aMs} stateB=${ab.bMs} stateLoop=${ab.loopEnabled} stateValid=${ab.valid} singleLoop=${_loopModeState.value == LoopMode.ONE} targetMs=${ab.aMs} positionMs=$pos")
                p.seekTo(ab.aMs)
                _positionMs.value = ab.aMs
            }
        }
    }

    /** 目标已到位（同一帧内）或迟迟不到位（被 clamp / seek 失败）都收摊，交回常规轮询与 AB 回绕 */
    private fun resolvePendingStep(pos: Long) {
        val pending = pendingStepMs ?: return
        pendingStepTicks++
        val halfFrameMs = (1000.0 / _fps.value.coerceAtLeast(1f) / 2.0).roundToInt().coerceAtLeast(1)
        if (abs(pos - pending) <= halfFrameMs || pendingStepTicks >= STEP_PENDING_MAX_TICKS) pendingStepMs = null
    }

    private fun refreshDurations() {
        val p = player ?: return
        _durationMs.value = p.duration.coerceAtLeast(0L)
    }

    private fun readFrameRate(tracks: Tracks) {
        var rate = 0f
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO) continue
            for (i in 0 until group.length) {
                val f = group.getTrackFormat(i)
                if (f.frameRate > 0f) {
                    rate = f.frameRate
                    break
                }
            }
            if (rate > 0f) break
        }
        if (rate <= 0f) {
            // 容器不带 fps 时 MediaMetadataRetriever 兜底：setDataSource 是**阻塞 IO**
            // （开文件 + 解析元数据），而 onTracksChanged 跑在建播放器的 Looper 上——本地录片
            // 几毫秒，外部 provider 的慢速 content:// 就不可控，主线程绝不能做。
            // 先回默认值（探测期间不留上一片的读数），探测完只认「还是同一片」的结果。
            _fps.value = DEFAULT_FPS
            val uri = currentUri
            scope.launch(Dispatchers.IO) {
                val probed = probeFrameRate(uri)
                if (probed > 0f && currentUri == uri) _fps.value = probed
            }
            return
        }
        _fps.value = rate
    }

    /** MediaStore 不给 fps，用 retriever 的拍摄帧率兜底，仍失败用 25 */
    private fun probeFrameRate(uri: Uri?): Float {
        if (uri == null) return 0f
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull() ?: 0f
        } catch (e: Exception) {
            0f
        } finally {
            runCatching { retriever.release() }
        }
    }

    // endregion

    // region Surface 绑定

    /** 供 PlayerView 绑定；release 之后调用只把 player 置空，不访问已释放实例 */
    fun bind(view: PlayerView) {
        if (!boundViews.contains(view)) boundViews.add(view)
        view.player = if (released) null else player
    }

    fun unbind(view: PlayerView) {
        boundViews.remove(view)
        runCatching { if (view.player === player) view.player = null }
    }

    // endregion

    // region 探针只读（ui/CompareProbe 专用；只读不参与任何播放判断）

    /** 是否已建出 ExoPlayer（探针/守卫：区分「没建播放器」与「建了但面没绑上」） */
    val hasPlayer: Boolean get() = !released && player != null

    /** 已登记视图数（探针：0 = update/factory 一次都没 bind 上） */
    val boundViewCount: Int get() = boundViews.size

    /** 首个登记视图的 TextureView 是否 isAvailable（探针：面还没就绪时恒黑） */
    fun boundSurfaceAvailable(): Boolean =
        (boundViews.firstOrNull()?.videoSurfaceView as? android.view.TextureView)?.isAvailable == true

    /** 首个登记视图的当帧尺寸（探针：0x0 = 布局没量出来 / 被裁掉） */
    fun boundViewSize(): Pair<Int, Int> {
        val v = boundViews.firstOrNull() ?: return 0 to 0
        return v.width to v.height
    }

    // endregion

    // region 对比页音频命令落地点

    /**
     * 对比页音频计划（[CompareAudio] 的幂等命令序列）的落地点：集中在此，对比页不裸调
     * 选轨/音量 API（组下标一律由 [audioGroupIndexOf] 决定，组内 trackIndex 恒 0）。
     */
    fun applyAudioCommand(cmd: EngineCommand) {
        when (cmd) {
            is EngineCommand.SetVolume -> setVolume(cmd.volume)
            is EngineCommand.SetAudioOverride -> setAudioTrackOverride(cmd.groupIndex, 0)
            is EngineCommand.ClearAudioOverride -> clearAudioOverride()
        }
    }

    // endregion

    companion object {
        /** 播放失败的诊断日志锚点 */
        private const val TAG = "WotaPlayer"

        private const val POLL_MS = 120L

        /** 步进目标迟迟不落地时的兜底轮询数（约 360ms），防止 AB 回绕被长期抑制 */
        private const val STEP_PENDING_MAX_TICKS = 3
        private const val DEFAULT_FPS = 25f

        /** 播放器持久化文件：AB 段与批 4 的 TrackSync 偏移共用（均按 uri 记键） */
        internal const val PREFS = "wota_player_ab"
        private const val KEY_A = "ab_a"
        private const val KEY_B = "ab_b"
        private const val KEY_LOOP = "ab_loop"
    }
}

/** 便捷：媒体库页只需 uri + duration */
fun PlayerEngine.attach(clip: VideoClip) = attach(clip.uri)
