package com.wotagei.cam.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import com.wotagei.cam.R
import com.wotagei.cam.backup.WotaBackupAgent
import com.wotagei.cam.core.MediaAccessState
import com.wotagei.cam.core.allMediaVolumesMounted
import com.wotagei.cam.core.isMediaStoreVideoUri
import com.wotagei.cam.core.mediaAccessLabel
import com.wotagei.cam.core.mediaAccessState
import com.wotagei.cam.diag.Diag as Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

/** 媒体库读查询的日志锚点（查询失败的现场取证用） */
private const val TAG = "WotaMediaRepo"

/**
 * 选片失败的细分阶段（28 §3.4-2）。[label] 直接进 WotaPick 日志的 stage 字段，
 * 用户导出诊断件后不需要再猜「权限 / 来源 / 解码」哪一类。
 */
enum class PickFailStage(val label: String) {
    /** URI 打不开：SecurityException / FileNotFound / provider 返回 null（权限不足属此类） */
    UNREADABLE("不可读"),

    /** provider 明说不是视频（image、audio、text 前缀与 application/pdf）——右槽是视频位 */
    NOT_VIDEO("非视频MIME"),

    /** 类型声明不明（octet-stream / 空 / application 前缀）且 MediaMetadataRetriever 探不出视频轨 */
    UNDECODABLE("解码失败")
}

/** [MediaRepo.pickClipByUri] 的出口：成功 [clip] 非 null 且 [fail] 为 null；失败反之 */
data class PickOutcome(val clip: VideoClip?, val fail: PickFailStage?)

/**
 * 媒体库**列表读**失败的类别（Y26）。
 *
 * 查询失败原先被 `runCatching` 收敛成空列表，界面上与「本来就没有视频」完全同形；
 * 撤权后又没有主动失效，旧列表/缩略图会一直留在屏上。这里把失败分成两类：
 * - [PERMISSION]：provider 抛 SecurityException（撤权、权限门收紧）；
 * - [QUERY]：其余查询故障（provider 忙、数据库损坏、返回 null cursor）。
 *
 * 纯函数 [listFailureFor] 是唯一分类点，JVM 单测直接驱动。
 */
internal enum class MediaListFailure { PERMISSION, QUERY }

/** 异常 → 失败类别；null（未失败）→ null。只把 SecurityException 归为权限，别的原因不得引用户去开权限。 */
internal fun listFailureFor(error: Throwable?): MediaListFailure? = when {
    error == null -> null
    error is SecurityException -> MediaListFailure.PERMISSION
    else -> MediaListFailure.QUERY
}

/**
 * 一次列表读的**同帧结果**：列表 + 失败类别。
 *
 * 两者必须一起返回：只给列表的话，调用侧只能靠「空」猜失败（又把两种事实混成一团）；
 * 只给失败的话，半截列表（cursor 中途抛错）就丢了已经读到的行。
 */
internal data class MediaListRead(val clips: List<VideoClip>, val failure: MediaListFailure?)

/**
 * 回前台重验后要做的失效档位（Y26，纯函数）。
 *
 * - [NONE]：首次探测（还没有旧数据）或同枚举的非部分授权重验（可见集合没变）；
 * - [FULL]：授权枚举变了（撤权/授权/所有文件访问之间切换）——列表重查 + 缩略图全量换代；
 * - [TARGETED]：枚举没变但仍是 [MediaAccessState.PARTIAL_READ]——Android 14 的
 *   「选择部分照片/视频」允许反复重选，前后两次都停在 PARTIAL_READ，可见集合却换了一批。
 *   列表必须重查；缩略图只清**确实不再可见**的行，不再每次回前台都全量清空/推进代数
 *   （高频清空会让整屏缩略图反复重解码，而留在屏上的行本来仍然可读）。
 */
internal enum class AccessRefresh { NONE, FULL, TARGETED }

internal fun accessRefreshMode(prev: MediaAccessState?, next: MediaAccessState): AccessRefresh = when {
    prev == null -> AccessRefresh.NONE
    prev != next -> AccessRefresh.FULL
    next == MediaAccessState.PARTIAL_READ -> AccessRefresh.TARGETED
    else -> AccessRefresh.NONE
}

/**
 * 裸 `_ID` 反查的唯一命中裁决（Y27，纯函数）。
 *
 * 聚合集合（`content://media/external/video/media`）上不同卷的 `_ID` **可以重号**：
 * 0 行 = 查无此片；1 行 = 唯一答案；≥2 行 = 光凭 ID 无法判定是哪一条。最后一种返回 null，
 * 调用方据此按「查无此片」关死——宁可让一条旧 ID 深链失效，也不能静默拿第一行
 * （那可能把同号的另一卷视频当成目标，播放/删除都会落到错误条目上）。
 */
internal fun <T> failClosedIfAmbiguous(hits: List<T>): T? = hits.singleOrNull()

/**
 * provider 的类型声明是否**明确**不是视频（纯函数，JVM 可测）。
 * 只拒确定非视频的声明；`application/octet-stream`、`binary/octet-stream`、空声明等
 * 类型不明的放行交给解码探测——部分 provider 对 MP4 就报 octet-stream，直接拒会误杀
 * （28 §3.3-1 的残余风险：HyperOS 相册/云相册的实际案例）。
 */
fun declaredMimeClearlyNotVideo(mime: String?): Boolean {
    val m = mime?.trim()?.lowercase(Locale.US).orEmpty()
    if (m.isEmpty()) return false
    return m.startsWith("image/") || m.startsWith("audio/") || m.startsWith("text/") ||
        m.startsWith("application/pdf")
}

/**
 * 媒体库条目。tags 来自 Room 标签表，isTrashed 来自 MediaStore（API 30+）或本地回收站记录。
 * 名称刻意用 VideoClip 而非 MediaItem，避免与 media3 的 MediaItem 混淆。
 *
 * 后三个 series 字段**全部带默认值**（#5 Step 4c）：`readRows` 的构造点一个字都不用改，
 * 单段片的语义与改动前逐字相同；分组信息由 [annotateSeries] 在联表那一层统一补。
 */
data class VideoClip(
    val id: Long,
    val uri: Uri,
    val name: String,
    val dataPath: String?,
    val relativePath: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val tags: Set<String>,
    val isTrashed: Boolean,
    /** 分段归组：所属系列 id（Room `series_part`）；null = 单段片 */
    val seriesId: Long? = null,
    /** 组内段序（Room `series_part.partIndex`） */
    val partIndex: Int? = null,
    /**
     * 该系列在库里的总段数（`media_series.partCount`）。**预留字段**：UI 角标实际消费
     * [GalleryEntry.seriesCount]（SeriesGroup 的呈现层投影），本字段当前在 main source
     * 零消费点，但 SeriesGroupGuardTest 钉住了这条声明与 annotateSeries 的填充——它是
     * 「系列元数据随 VideoClip 下发」的预留通道，删它得连守卫一起拆，故保留不删。
     */
    val seriesParts: Int = 1
) {
    val liked: Boolean get() = tags.contains(TagSpace.LIKE)
}

/**
 * 把 Room 的系列成员关系盖到 MediaStore 读出来的行上。
 *
 * 为什么在**联表这一层**做而不是在 `readRows` 里查：`readRows` 只认得 Cursor，
 * 系列信息在另一张表里；放这里就一处出口，`clips()` 与 `joinTags()` 并列在同一条管道上。
 *
 * 键是 `mediaId`（Room 里 `series_part.mediaId` 指向 MediaStore `_ID`）。
 * 命中不了的行原样返回：单段片逐字不变。
 *
 * **跨卷同号不能认**（Y27）：`_ID` 只在卷内唯一，SD 卡上同号的另一条视频若也按 id
 * 盖成系列成员，会和真正的分段一起从列表消失。同一 id 可能挂着多条成员记录（id 复用
 * 的历史残留），所以先按 id 收成表再逐条按卷比对，取**第一条**与本行同卷的；
 * `SeriesPart.uri` 已存录制时的行 URI，按卷比对（[sameStorageVolume]）——旧账的合成卷
 * `external` 只有在该 id 的可见行唯一时才认主卷（否则无法证明是哪一行），解析不出版本行原样返回。
 */
internal fun annotateSeries(
    clips: List<VideoClip>,
    series: List<MediaSeries>,
    parts: List<SeriesPart>
): List<VideoClip> {
    if (series.isEmpty() && parts.isEmpty()) return clips
    val partCount = series.associate { it.seriesId to it.partCount }
    // 同一 id 的多条成员记录逐条留着（旧实现 last-wins 会把能对上的那条挤掉）
    val byMedia = HashMap<Long, MutableList<SeriesPart>>(parts.size)
    parts.forEach { byMedia.getOrPut(it.mediaId) { ArrayList(1) }.add(it) }
    // 同 id 命中的**不同行 URI** 数：合成卷账键只有在唯一时才允许认主卷（Y27）
    val rowUris = HashMap<Long, MutableSet<String>>(clips.size)
    clips.forEach { rowUris.getOrPut(it.id) { HashSet(1) }.add(it.uri.toString()) }
    return clips.map { c ->
        val sameIdRows = rowUris[c.id]?.size ?: 1
        val p = byMedia[c.id]?.firstOrNull { sameStorageVolume(it.uri, c.uri.toString(), sameIdRows) }
            ?: return@map c
        c.copy(
            seriesId = p.seriesId,
            partIndex = p.partIndex,
            seriesParts = partCount[p.seriesId] ?: 1
        )
    }
}

/**
 * 媒体仓库：MediaStore 查询 + Room 标签联表 + 时间线分组。
 * 查询一律 Dispatchers.IO；列表变化靠 [invalidate] 版本号驱动，删除/收藏/tag 改完后调用它。
 */
class MediaRepo private constructor(private val app: Context) {

    private val db = WotaDb.get(app)
    private val tagDao = db.tagDao()
    private val trashDao = db.trashDao()
    private val seriesDao = db.seriesDao()
    val tagOrderStore = TagOrderStore(app)

    /**
     * 权限重验的**旁路**协程（Y26）：同枚举部分授权重选时要重读一次全量可见行，
     * 再按结果只驱逐确实不可见的缩略图。不能借用调用屏的 scope —— 回前台事件来自
     * Lifecycle，屏可能正在重建；也不能把这次读塞进 `refreshAccess()` 的同步路径，
     * 那会把 ON_RESUME 的首帧拖在一次 MediaStore 查询后面。
     */
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val version = MutableStateFlow(0L)

    /**
     * 列表刷新闸门。删除链路先关闸（Room 清标签会立刻触发列表重算），
     * pop 之后再开闸 ——  定版：列表刷新必须晚于播放页出栈，否则 pager 用陈旧 position 越界。
     */
    private val listRefreshOwners = MediaListRefreshGate(::invalidate)
    private val refreshGate = listRefreshOwners.state

    internal fun holdListRefresh(): AutoCloseable = listRefreshOwners.hold()

    /**
     * 闸门当前态的只读视图。每个删除批次通过 [holdListRefresh] 取得自己的持有权。
     *
     * 为什么只放一个 StateFlow 出去、不让 UI 调那两个写方法：闸门的开合是删除收尾的编排
     * （见 [runDeleteFinish]），UI 只该"知道"它，不该"参与"它。
     *
     * 消费方是媒体库的空态裁决：关闸期间列表**故意**不下发（定版：刷新必须晚于播放页出栈），
     * 那一刻"列表是空的"是**编排的结果**而不是真相——播放器彻底删除后返回媒体库，最多约
     * `POP_DELAY + REFRESH_DELAY` 里 `collectAsState(emptyList())` 只有空列表可显示，
     * 照旧显示"这里还没有视频"会让用户以为 13 条视频没了。读到这里就该显示"刷新中"，
     * 闸门一开真实快照自然替换（见 `GalleryScreen.galleryEmptyState`）。
     */
    val listRefreshing: StateFlow<Boolean> get() = refreshGate

    /**
     * 媒体读取权限四态（Y26）：UI 只在屏内订阅，重验入口是 [refreshAccess]。
     * null = 尚未探测（首次组合前），UI 按「加载中」处理，不能当成未授权。
     */
    private val access = MutableStateFlow<MediaAccessState?>(null)
    val mediaAccess: StateFlow<MediaAccessState?> get() = access

    /** 最近一次列表读的失败类别；成功查询会把它清回 null。 */
    private val listFailureState = MutableStateFlow<MediaListFailure?>(null)

    /**
     * 失败类别只给同模块的媒体库屏消费；`MediaListFailure` 保持 internal，
     * 不把仓库内部诊断枚举升成对外 API（需要公开时再逐条评审）。
     */
    internal val listFailure: StateFlow<MediaListFailure?> get() = listFailureState

    /**
     * 是否至少完成过一次列表读。false = 首帧查询还没回来（加载中），
     * 与「查过且确实为空」必须分开——否则冷启会先闪一下「这里还没有视频」。
     */
    private val listLoadedState = MutableStateFlow(false)
    val listLoaded: StateFlow<Boolean> get() = listLoadedState

    /**
     * 回前台重验媒体权限（Y26）。判定见 [accessRefreshMode]：
     *
     * - [AccessRefresh.FULL]（枚举变化）：`invalidate()` 重查列表；[ThumbLoader.invalidateAll]
     *   清空缓存并推进代数——**只清缓存不清代数**的话，屏内 `remember(uri, px)` 仍抱着旧
     *   Bitmap，已撤权的缩略图会继续显示。
     * - [AccessRefresh.TARGETED]（同枚举 PARTIAL_READ 重选）：`invalidate()` 重查列表；
     *   缩略图**只驱逐确实不再可见的行**（[retainVisibleThumbs]），不再每次回前台全量清空。
     *   留在屏上的行仍可读，缓存本来有效；消失的行随列表快照一起离开组合，缓存里它们的
     *   条目随后异步丢掉即可，不需要推进代数。
     * - [AccessRefresh.NONE]：首次探测只记录状态；同枚举非部分授权重验可见集合没变。
     */
    fun refreshAccess() {
        val next = mediaAccessState(app)
        val prev = access.value
        access.value = next
        val mode = accessRefreshMode(prev, next)
        if (mode == AccessRefresh.NONE) return
        invalidate()
        if (mode == AccessRefresh.FULL) {
            ThumbLoader.invalidateAll()
            Log.i(TAG, "媒体访问变化 ${mediaAccessLabel(prev!!)} → ${mediaAccessLabel(next)}，列表与缩略图全量失效")
        } else {
            retainVisibleThumbs()
            Log.i(TAG, "部分授权重选（${mediaAccessLabel(next)}），列表重查并只清理已不可见行的缩略图")
        }
    }

    /**
     * 同枚举部分授权重选的**定向**缩略图清理：按当前权限重读全量可见行，
     * 只驱逐缓存里 URI 已不在该集合中的媒体缩略图（[ThumbLoader.retainMediaRows]）。
     *
     * 读失败时按空集合保守清理：此时无法证明哪一行仍可见，宁可让仍可见的行重解码一次，
     * 也不把已撤权行的缩略图留在缓存里。全程只 `cache.remove`，不推进代数——
     * 屏内已组合的可见行 Bitmap 仍是有效内容。
     */
    private fun retainVisibleThumbs() {
        refreshScope.launch {
            val read = queryMediaStore(MediaScope.AllVideos)
            if (read.failure != null) {
                Log.w(TAG, "权限重验时全量可见行读取失败（${read.failure}）→ 保守清空媒体缩略图缓存")
            }
            val visible = read.clips.mapTo(HashSet()) { it.uri.toString() }
            ThumbLoader.retainMediaRows(visible)
        }
    }

    /** 裸键台账只有在 live + 回收站的唯一真实行仍是所选快照时才可写（Y27）。 */
    internal fun canWriteLedgerFor(clip: VideoClip): Boolean {
        val failures = ArrayList<Throwable>(2)
        val hits = queryRowsById(clip.id, failures = failures)
        return failures.isEmpty() && ledgerWriteMatches(clip.ledgerRow(), hits.map { it.ledgerRow() })
    }

    fun invalidate() {
        version.update { it + 1 }
    }

    fun db(): WotaDb = db

    private data class Snapshot(
        val version: Long,
        val tags: List<MediaTag>,
        val local: List<TrashItem>,
        val series: List<MediaSeries>,
        val parts: List<SeriesPart>
    )

    private fun triggers(): Flow<Snapshot> = combine(
        version, tagDao.observeAll(), trashDao.observeAll(),
        seriesDao.observeAllSeries(), seriesDao.observeAllParts()
    ) { v, tags, local, series, parts -> Snapshot(v, tags, local, series, parts) }

    /** 关闸期间不下发任何列表，开闸后用最新快照重算 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T : Any> gated(builder: suspend () -> T?): Flow<T> =
        refreshGate.flatMapLatest { open ->
            if (open) flow<T> { } else flow { builder()?.let { emit(it) } }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun clips(scope: MediaScope, filter: ClipFilter): Flow<List<VideoClip>> =
        triggers()
            .flatMapLatest { s ->
                gated {
                    val read = queryMediaStore(scope)
                    // 查询失败单独回报；即使已读到部分行，也不能据此恢复标签。
                    listFailureState.value = read.failure
                    listLoadedState.value = true
                    val raw = read.clips
                    val local = if (read.failure == null) reconcileLegacyTrashAliases(s.local) else s.local
                    val restored = try {
                        // Y39：部分授权/未授权、卷未挂载或查询只返回半截时，可见集合都不足以
                        // 证明指纹唯一；迁移必须继续等待，不能把标签贴到看不见的重复候选上。
                        val access = mediaAccessState(app)
                        val complete = read.failure == null &&
                            (access == MediaAccessState.ALL_FILES || access == MediaAccessState.FULL_READ) &&
                            allMediaVolumesMounted(app)
                        WotaBackupAgent.restoreTags(app, raw, complete)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "收藏迁移未完成，保留待匹配数据供下次重试", e)
                        emptyList()
                    }
                    filterByTab(
                        annotateSeries(joinTags(raw, s.tags + restored), s.series, s.parts),
                        filter,
                        local
                    )
                }
            }
            .flowOn(Dispatchers.IO)

    /**
     * 单条查询。**不能复用 [gated]**：gated 的 builder 返回 null 时零发射，而"查无此片"必须作为
     * 一次 null 下发——吞掉 null 的话，消费侧（路由播放页）的"尚未回包"哨兵永远顶不掉，
     * "片已消失"空态不可达，页面停在转圈。闸门语义与 [gated] 相同：关闸期间不下发
     * （删除编排期不闪空态），开闸后按最新快照重查。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun clipById(id: Long): Flow<VideoClip?> {
        return triggers()
            .flatMapLatest { s ->
                refreshGate.flatMapLatest { open ->
                    if (open) flow<VideoClip?> { } else flow {
                        emit(queryById(id, s.local)?.let { clip ->
                            clip.copy(tags = tagsForRow(s.tags.filter { it.mediaId == id }, clip.tagPathKeys()))
                        })
                    }
                }
            }
            .flowOn(Dispatchers.IO)
    }

    /**
     * 按**真实行 URI** 单条查询（Y27 正常播放/对比路由的唯一入口）。
     *
     * 行 URI 自带具体卷：解出 `(卷, _ID)` 后按卷集合查，回收站兜底也按卷收窄——
     * 回收站里同号的另一卷活片不可能顶替（`clipById` 的裸 id 入口只能 fail-closed，
     * 这里没有歧义可关）。形状不符（旧聚合 `external` 别名、非视频集合、非法 id）
     * 按「没有这一行」下发一次 null，**不退回裸 id** 猜。
     *
     * 标签仍按本行路径匹配（[tagsForRow]），不额外查询同号行。闸门与 [clipById] 同口径。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun clipByRowUri(rowUri: Uri): Flow<VideoClip?> {
        val ref = mediaRowRefOf(rowUri.toString()) ?: return flow { emit(null) }
        return triggers()
            .flatMapLatest { s ->
                refreshGate.flatMapLatest { open ->
                    if (open) flow<VideoClip?> { } else flow {
                        emit(
                            queryById(ref.mediaId, s.local, ref.volume)?.let { clip ->
                                clip.copy(tags = tagsForRow(s.tags.filter { it.mediaId == ref.mediaId }, clip.tagPathKeys()))
                            }
                        )
                    }
                }
            }
            .flowOn(Dispatchers.IO)
    }

    /**
     * 一次性明确查询：不受列表刷新闸门约束（闸门只护列表/播放页两条流）。
     *
     * 为什么有了 [clipById] 还要它：关闸期 [clipById] 的闸门分支**零发射**，散点的单次反查
     * （练习回程 / 历史面板的库内条目 / 分屏自动挂载）用 `.first()` 收流会在零发射流上
     * **挂起整个关闸期**（约 1.15s）——挂起不是异常，但一样是缺陷。这里一次查完即返回，
     * 语义与 [clipById] 开闸后的单次发射相同：null = 查过且没有。手选右片自 2026-10-26 起
     * 改走 [clipByUri]（外来来源没有 mediaId 可查），不再经这里。
     */
    suspend fun clipByIdOnce(id: Long): VideoClip? {
        // 块体而非 `= withContext(...)` 表达式体：源码守卫（ClipByIdOnceGateGuardTest）按花括号体
        // 定位本函数，表达式体会让守卫失去输入
        return withContext(Dispatchers.IO) {
            val clip = queryById(id)
            clip?.copy(tags = tagsForRow(tagDao.rowsOf(id), clip.tagPathKeys()))
        }
    }

    /**
     * 按**任意可读的 content:// URI** 反查播放条目（对比页右槽的来源无关入口）。
     *
     * 两支：
     * 1. URI 是 MediaStore 视频集合条目（`content://media/<volume>/video/media/<id>`）：
     *    按 `_ID` 走 [queryById]，命中即补 Room 标签返回（与 [clipByIdOnce] 同口径）；
     * 2. 其它来源（照片选择器 / 文档 provider / 下载 provider …）或 MediaStore 查无此行：
     *    先做可读性预检（`openAssetFileDescriptor` 能打开才算可读），再取 `DISPLAY_NAME`、
     *    `MediaMetadataRetriever` 时长，构造一个**外来条目**。
     *
     * 返回条目的 `id == 0L` 是刻意语义：表示「非本机媒体库条目」（外来来源/照片选择器/文档
     * provider）。这类条目**只用于对比右槽播放与历史**，**不得进入媒体库列表**——它没有 Room
     * 标签、没有 MediaStore 行，混进列表会被删除/收藏/系列等按 `_ID` 工作的链路当成真条目。
     * 跨重启能否再读到它，取决于该 URI 的读授权是否被持久化（见 `persistPickReadPermission`，
     * 只有 ACTION_OPEN_DOCUMENT 类结果可持久化；ACTION_PICK 回程通常只在本次会话内有效）。
     *
     * 读不到（SecurityException / FileNotFound / provider 返回 null）或 URI 非法、任何异常
     * 一律返回 null，**不抛**。
     */
    suspend fun clipByUri(uri: Uri): VideoClip? = pickClipByUri(uri).clip

    /**
     * 选片回程的**带诊断出口**（28 §3.4-2）：成功给条目，失败给细分阶段——
     * 「不可读」（打不开/权限）/「非视频MIME」（provider 明说不是视频）/
     * 「解码失败」（类型不明且探不出视频轨）。对比页把 [PickFailStage.label] 直接写进
     * WotaPick 日志的 stage 字段，一次导出就能定位「权限 / 来源 / 解码」哪一类。
     */
    suspend fun pickClipByUri(uri: Uri): PickOutcome {
        return withContext(Dispatchers.IO) {
            try {
                mediaStoreClipByUri(uri)?.let { return@withContext PickOutcome(it, null) }
                // 先验可读性（[canReadUri]），再验类型：两条失败原因完全不同，不能合并报
                if (!canReadUri(uri)) return@withContext PickOutcome(null, PickFailStage.UNREADABLE)
                val declared = runCatching { app.contentResolver.getType(uri) }.getOrNull()
                if (declaredMimeClearlyNotVideo(declared)) {
                    return@withContext PickOutcome(null, PickFailStage.NOT_VIDEO)
                }
                // 类型不明（octet-stream / 空声明 / application 前缀等）不直接拒：
                // 部分 provider 对 MP4 就报 binary/octet-stream，交给 MediaMetadataRetriever 探，
                // 探不出视频轨才算「解码失败」（28 §3.3-1：MIME 过严会误杀可选中的视频）
                if (!declared.isNullOrEmpty() && !declared.startsWith("video/") &&
                    !probeHasVideoTrack(uri)
                ) {
                    return@withContext PickOutcome(null, PickFailStage.UNDECODABLE)
                }
                foreignClipByUri(uri)?.let { PickOutcome(it, null) }
                    ?: PickOutcome(null, PickFailStage.UNREADABLE)
            } catch (e: kotlinx.coroutines.CancellationException) {
                // 取消必须原样冒泡：吞掉会让调用方在已取消的协程里继续写 UI 状态
                throw e
            } catch (e: Exception) {
                // 失败现场要留：调用方只拿到 null，不看这条日志就分不清权限/IO/解码
                Log.w(TAG, "pickClipByUri 读取失败 uri=$uri", e)
                PickOutcome(null, PickFailStage.UNREADABLE)
            }
        }
    }

    /** [clipByUri] 的 MediaStore 分支：命中返回带标签的库条目；非 MediaStore 形态或查无此行返回 null */
    private suspend fun mediaStoreClipByUri(uri: Uri): VideoClip? {
        if (!isMediaStoreVideoUri(uri)) return null
        // 末段超出 Long 范围时不要整条判死：交给外来分支按 URI 直读
        val id = runCatching { ContentUris.parseId(uri) }.getOrNull() ?: return null
        // 手选 URI 自带真实卷（Y27）：按卷反查，聚合查询上同号另一卷的行不能顶替
        val hit = queryById(id, volume = uri.pathSegments.first()) ?: return null
        // 标签是增强信息：Room 抖动不该把一条已命中的可播片判成「读取失败」
        val tags = try {
            tagsForRow(tagDao.rowsOf(id), hit.tagPathKeys())
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "选片标签查询失败 mediaId=$id", e)
            emptySet()
        }
        return hit.copy(tags = tags)
    }

    /**
     * [pickClipByUri] 的「任意来源」分支：可读性与 MIME 门槛已在上游逐级验过（原因可细分），
     * 这里只负责把 URI 解码成条目。
     */
    private fun foreignClipByUri(uri: Uri): VideoClip? {
        val name = displayNameOf(uri)
            ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.compare_unnamed_video)
        return VideoClip(
            id = 0L,
            uri = uri,
            name = name,
            dataPath = null,
            relativePath = "",
            dateAddedSec = 0L,
            sizeBytes = 0L,
            durationMs = durationOf(uri),
            width = 0,
            height = 0,
            mimeType = "video/*",
            tags = emptySet(),
            isTrashed = false
        )
    }

    /** 可读性预检：能打开（并关闭）读描述符即可读；任何异常/返回 null 都按不可读处理 */
    private fun canReadUri(uri: Uri): Boolean = runCatching {
        app.contentResolver.openAssetFileDescriptor(uri, "r")?.let { fd -> fd.use { true } } ?: false
    }.getOrDefault(false)

    /** 类型不明时的解码探测：能读出时长或视频宽高任一即认定有视频轨；探不出/异常都算没有 */
    private fun probeHasVideoTrack(uri: Uri): Boolean = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(app, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION) != null ||
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) != null
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(false)

    /** provider 的 DISPLAY_NAME；查不到/为空返回 null（由调用方回退到路径段/默认名） */
    private fun displayNameOf(uri: Uri): String? = runCatching {
        app.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    /** 时长（ms）；取不到或任何异常一律 0，不影响播放 */
    private fun durationOf(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(app, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** 自定义 tag 列表（优先用户自定义顺序，新增未记录项按首次使用时间追加到末尾） */
    fun customTags(): Flow<List<String>> =
        combine(tagDao.observeAll(), tagOrderStore.orderFlow) { tags, savedOrder ->
            val dbTags = tags.filter { TagSpace.isCustom(it.tag) }
                .sortedBy { it.createdAt }
                .map { it.tag }
                .distinct()
            mergeTagOrder(dbTags, savedOrder)
        }
            .flowOn(Dispatchers.IO)

    /** 各自定义标签当前绑定的独立视频数量 */
    fun tagCounts(): Flow<Map<String, Int>> =
        tagDao.observeAll()
            .map { tags ->
                tags.filter { TagSpace.isCustom(it.tag) }
                    .groupBy({ it.tag }, { "${it.mediaId}@${it.path}" })
                    .mapValues { (_, keys) -> keys.distinct().size }
            }
            .flowOn(Dispatchers.IO)

    fun updateTagOrder(newOrder: List<String>) {
        tagOrderStore.saveOrder(newOrder)
    }

    fun trashItems(): Flow<List<TrashItem>> = trashDao.observeAll().flowOn(Dispatchers.IO)

    /** API 29 旧回收账只在未按页签/目录收窄的查询上确认；不把失败或不可见当作已经迁移。 */
    private suspend fun reconcileLegacyTrashAliases(items: List<TrashItem>): List<TrashItem> {
        if (SYSTEM_TRASH_SUPPORTED) return items
        val aliases = items.filter { legacyAggregateRowRefOf(it.uri) != null }
        if (aliases.isEmpty()) return items
        val access = mediaAccessState(app)
        if ((access != MediaAccessState.FULL_READ && access != MediaAccessState.ALL_FILES) ||
            !allMediaVolumesMounted(app)
        ) return items
        var changed = false
        for (item in aliases) {
            val failures = ArrayList<Throwable>(1)
            val hits = queryRowsById(item.mediaId, failures = failures)
            if (failures.isNotEmpty()) continue
            val probes = hits.map { RowProbe(it.uri.toString(), it.name, it.relativePath) }
            val target = legacyTrashAliasTarget(item.uri, item.name, item.origin, probes) ?: continue
            // 数据库单句检查冲突；不依赖先前的台账快照来判断主键是否仍然空着。
            if (trashDao.rewriteUri(item.uri, target, item.name, item.origin, item.deletedAt) > 0) changed = true
        }
        return if (changed) trashDao.observeAll().first() else items
    }

    // region MediaStore

    private val projectionBase = listOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.WIDTH,
        MediaStore.Video.Media.HEIGHT,
        MediaStore.Video.Media.RELATIVE_PATH,
        MediaStore.Video.Media.DATA,
        MediaStore.Video.Media.MIME_TYPE,
        // 行所在卷（Y27）：聚合 EXTERNAL_CONTENT_URI 会把 SD 卡上的行也报成 `external`，
        // 写操作/播放按这个字段拼回**真实卷**的 URI，保留原始卷身份
        MediaStore.MediaColumns.VOLUME_NAME
    )

    private val projection: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            (projectionBase + TRASHED_COLUMN).toTypedArray()
        } else {
            projectionBase.toTypedArray()
        }

    private fun queryMediaStore(scope: MediaScope): MediaListRead {
        // IS_PENDING 门：写一半的 pending 记录对 owner 的查询默认可见（只对外部 app 隐藏），
        // 不挡的话录制中/剪辑导出中回到媒体库，网格里会出现 0 字节幽灵条目，点开是半成品文件；
        // 「commit 后相册立即可见」由该门 + 完成侧 invalidate 共同成立
        val pendingGate = "${MediaStore.MediaColumns.IS_PENDING} = 0 AND "
        val selection = if (scope == MediaScope.WotaLibrary) {
            "${pendingGate}MIME_TYPE LIKE ? AND RELATIVE_PATH LIKE ?"
        } else {
            "${pendingGate}MIME_TYPE LIKE ?"
        }
        val args = if (scope == MediaScope.WotaLibrary) {
            arrayOf("video/%", "%$WOTA_DIR_KEYWORD%")
        } else {
            arrayOf("video/%")
        }
        val failures = ArrayList<Throwable>(2)
        val live = readCursor(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            selection,
            args,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
            failures
        )
        val trashed = trashedMatching(scope, failures)
        val clips = if (trashed.isEmpty()) live else live + trashed
        return MediaListRead(clips, listFailureFor(failures.firstOrNull()))
    }

    /** 回收站行只能单独查，所以作用域过滤改在内存里做 */
    private fun trashedMatching(scope: MediaScope, failures: MutableList<Throwable>? = null): List<VideoClip> =
        readTrashed(failures).filter {
            // 再认一次列值：万一某个 ROM 对 MATCH_ONLY 支持不完整，也不该把在用的成片漏进回收站页签
            it.isTrashed && it.mimeType.startsWith("video/") &&
                (scope == MediaScope.AllVideos || it.relativePath.contains(WOTA_DIR_KEYWORD))
        }

    private suspend fun queryById(id: Long, localTrash: List<TrashItem>? = null, volume: String? = null): VideoClip? {
        val failures = ArrayList<Throwable>(2)
        val hits = queryRowsById(id, volume, failures)
        if (failures.isNotEmpty()) return null
        val clip = failClosedIfAmbiguous(hits) ?: return null
        if (SYSTEM_TRASH_SUPPORTED) return clip
        // 三个单片出口共用状态投影；流式查询复用同拍快照，单次查询只取一拍本地记录。
        val localUris = (localTrash ?: trashDao.observeAll().first()).map { it.uri }.toSet()
        return clip.copy(isTrashed = trashedFor(clip, localUris))
    }

    /** 单次限定 ID 的 Provider 查询同时包含 live / trash；不先到先得，也不全表扫描回收站。 */
    private fun queryRowsById(id: Long, volume: String? = null, failures: MutableList<Throwable>): List<VideoClip> {
        val concreteVolume = volume?.takeIf { it.isNotBlank() && it != MediaStore.VOLUME_EXTERNAL }
        val collection = concreteVolume?.let { MediaStore.Video.Media.getContentUri(it) }
            ?: MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val selection = "${MediaStore.Video.Media._ID} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
        val hits = readCursor(collection, selection, arrayOf(id.toString()), null, failures, includeTrash = SYSTEM_TRASH_SUPPORTED)
        return hits.filter { it.id == id &&
            (concreteVolume == null || mediaRowRefOf(it.uri.toString())?.volume == concreteVolume) }
            .distinctBy { it.uri.toString() }
    }

    private fun readCursor(
        contentUri: Uri,
        selection: String?,
        args: Array<String>?,
        sort: String?,
        failures: MutableList<Throwable>? = null,
        includeTrash: Boolean = false
    ): List<VideoClip> {
        val out = ArrayList<VideoClip>()
        val resolver = app.contentResolver
        runCatching {
            val cursor = if (includeTrash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                resolver.query(contentUri, projection, Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                }, null)
            } else {
                resolver.query(contentUri, projection, selection, args, sort)
            }
            if (cursor == null) {
                // 返回 null 与「查到 0 行」是两件事：前者是 provider 故障，后者才是真空库
                failures?.add(IllegalStateException("query returned null"))
                Log.e(TAG, "查询返回 null uri=$contentUri selection=$selection → 按空列表返回")
            } else {
                cursor.use { c -> readRows(c, out) }
            }
        }.onFailure {
            // 语义不变：失败仍返回（可能是空的）out。补日志+失败类别只为把"媒体库列表空"从
            // 「本来就没视频」和「查询炸了」这两种现场里区分出来——不记就永远无从判断。
            failures?.add(it)
            Log.e(TAG, "查询失败 uri=$contentUri selection=$selection → 按空/半截列表返回", it)
        }
        return out
    }

    /**
     * 已进回收站的行。
     *
     * 必须单独查：MediaStore 默认把 trashed 行整个隐藏（本机实测 `?include_trashed=1` 这个 URI 参数
     * 根本不生效，只有 Bundle 版 `QUERY_ARG_MATCH_TRASHED` 认）。不查它的话「回收站」页签恒显示空，
     * 而条目同时已从「全部」消失 —— 用户彻底找不到自己的废片。
     *
     * **只能 API 30+ 查**：`QUERY_ARG_MATCH_TRASHED` 是 API 30 才有的，API 29 的 provider 会把它当
     * 未知参数忽略掉，那条查询就退化成"返回全部视频"，而 29 上 `is_trashed` 列也不存在、行解析出来
     * 全是 `isTrashed=false`，`filterByTab` 的回收站判据又只看本地表 —— 结果会是每条成片在网格里出现两遍。
     * 29 上本地 `trash_item` 表才是唯一权威（见 [SYSTEM_TRASH_SUPPORTED]），直接返回空。
     */
    private fun readTrashed(failures: MutableList<Throwable>? = null): List<VideoClip> {
        if (!SYSTEM_TRASH_SUPPORTED) return emptyList()
        val out = ArrayList<VideoClip>()
        val queryArgs = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        runCatching {
            val cursor = app.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                queryArgs,
                null
            )
            if (cursor == null) {
                failures?.add(IllegalStateException("trash query returned null"))
                Log.e(TAG, "回收站查询返回 null（API ${Build.VERSION.SDK_INT}）→ 按空列表返回")
            } else {
                cursor.use { c -> readRows(c, out) }
            }
        }.onFailure {
            // 同上：失败仍返回空列表（回收站页签显示空），只是把失败现场留下来。
            // 不记的话「回收站是空的」与「系统回收站查询炸了」在界面上长得一模一样。
            failures?.add(it)
            Log.e(TAG, "回收站查询失败（API ${Build.VERSION.SDK_INT}）→ 按空列表返回", it)
        }
        return out
    }

    private fun readRows(c: android.database.Cursor, out: ArrayList<VideoClip>) {
        val iId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val iName = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
        val iAdded = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
        val iSize = c.getColumnIndex(MediaStore.Video.Media.SIZE)
        val iDur = c.getColumnIndex(MediaStore.Video.Media.DURATION)
        val iW = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
        val iH = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
        val iRel = c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
        val IData = c.getColumnIndex(MediaStore.Video.Media.DATA)
        val iMime = c.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
        val iTrashed = c.getColumnIndex(TRASHED_COLUMN)
        val iVolume = c.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
        while (c.moveToNext()) {
            val id = c.getLong(iId)
            // 逐行按真实卷拼 URI（Y27）：`content://media/<volume>/video/media/<id>`；
            // 拿不到卷名才退回聚合集合。id 仍是同一行身份（Room 标签/系列继续按 mediaId 关联）
            val volume = if (iVolume >= 0) c.getString(iVolume) else null
            val base = if (volume.isNullOrBlank()) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Video.Media.getContentUri(volume)
            }
            out += VideoClip(
                id = id,
                uri = android.content.ContentUris.withAppendedId(base, id),
                name = if (iName >= 0) c.getString(iName) ?: "" else "",
                dataPath = if (IData >= 0) c.getString(IData) else null,
                relativePath = if (iRel >= 0) c.getString(iRel) ?: "" else "",
                dateAddedSec = if (iAdded >= 0) c.getLong(iAdded) else 0L,
                sizeBytes = if (iSize >= 0) c.getLong(iSize) else 0L,
                durationMs = if (iDur >= 0) c.getLong(iDur) else 0L,
                width = if (iW >= 0) c.getInt(iW) else 0,
                height = if (iH >= 0) c.getInt(iH) else 0,
                mimeType = if (iMime >= 0) c.getString(iMime) ?: "video/mp4" else "video/mp4",
                tags = emptySet(),
                isTrashed = iTrashed >= 0 && c.getInt(iTrashed) == 1
            )
        }
    }

    // endregion

    /**
     * 标签联表（Y27 读端）：一次建索引；不因同号另一行被隐藏/卸载而改变标签归属。
     */
    private fun joinTags(raw: List<VideoClip>, tags: List<MediaTag>): List<VideoClip> {
        if (tags.isEmpty()) return raw
        val byId = tags.groupBy { it.mediaId }
        return raw.map { clip ->
            val candidates = byId[clip.id] ?: return@map clip
            clip.copy(tags = tagsForRow(candidates, clip.tagPathKeys()))
        }
    }

    private fun filterByTab(list: List<VideoClip>, filter: ClipFilter, localTrash: List<TrashItem>): List<VideoClip> {
        val localUris = localTrash.map { it.uri }.toSet()
        // API29 的本地状态也必须随条目下发，否则回收站里的三个还原入口仍认为它是正常片。
        val projected = if (SYSTEM_TRASH_SUPPORTED) list else list.map {
            it.copy(isTrashed = trashedFor(it, localUris))
        }
        return when (filter) {
            ClipFilter.All -> projected.filter { !it.isTrashed }
            ClipFilter.Like -> projected.filter { !it.isTrashed && it.liked }
            ClipFilter.Trash -> projected.filter { it.isTrashed }
            ClipFilter.Untagged -> projected.filter { !it.isTrashed && it.tags.none { t -> TagSpace.isCustom(t) } }
            is ClipFilter.Tagged -> projected.filter { !it.isTrashed && filter.tag in it.tags }
        }
    }

    /**
     * 隐藏条件必须与系统真实态一致：API 30+ 以 IS_TRASHED 为唯一权威 —— 本地 trash_item 只是授权成功后的
     * 记账，弹窗被拒（或用户在系统相册里还原）后会残留，此时文件仍在，不该从常规页签消失。
     * API 29 没有 is_trashed 列，本地记录才是退化路径的唯一凭据。
     */
    private fun trashedFor(clip: VideoClip, localUris: Set<String>): Boolean =
        clip.isTrashed || (!SYSTEM_TRASH_SUPPORTED && localUris.contains(clip.uri.toString()))

    companion object {

        /** 系统回收站语义是否可用（API 30 起 MediaStore 才有 is_trashed 列） */
        private val SYSTEM_TRASH_SUPPORTED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

        /** 与 04 录制管线入库路径 Movies/WotaGeiCam/Camera 对应 */
        const val WOTA_DIR_KEYWORD = "WotaGeiCam"
        private const val TRASHED_COLUMN = "is_trashed"

        // 单例只持 applicationContext（见下方 get()），不会把 Activity 留在进程里
        @android.annotation.SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: MediaRepo? = null

        fun get(context: Context): MediaRepo =
            instance ?: synchronized(this) {
                instance ?: MediaRepo(context.applicationContext).also { instance = it }
            }
    }
}

/**
 * 时间线分组文案（今天 / 昨天 / 某月某日 / 跨年补年）。
 * 放仓库层，UI 只做渲染，避免中文出现在 Compose 里。
 */
fun groupTimeline(clips: List<VideoClip>, app: Context): List<TimelineGroup> {
    if (clips.isEmpty()) return emptyList()
    val todayEpochDay = epochDay(Calendar.getInstance())
    val groups = LinkedHashMap<String, MutableList<VideoClip>>()
    clips.forEach { c ->
        val cal = Calendar.getInstance().apply { timeInMillis = c.dateAddedSec * 1000L }
        val epochDay = epochDay(cal)
        val diff = todayEpochDay - epochDay
        val sameYear = cal.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)
        val key = epochDay.toString()
        val label = when {
            diff == 0L -> app.getString(R.string.gallery_day_today)
            diff == 1L -> app.getString(R.string.gallery_day_yesterday)
            sameYear -> app.getString(
                R.string.gallery_day_month_date,
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            else -> app.getString(
                R.string.gallery_day_year_date,
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
        groups.getOrPut("$key|$label") { ArrayList() }.add(c)
    }
    return groups.entries.map { (k, v) ->
        val i = k.indexOf('|')
        TimelineGroup(label = k.substring(i + 1), dayKey = k.substring(0, i), clips = v)
    }
}

/** 距 1970-01-01 的天数（比 DAY_OF_YEAR 安全，跨年不会误判「昨天」） */
private fun epochDay(cal: Calendar): Long {
    val copy = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return copy.timeInMillis / 86_400_000L
}

/** mm:ss / h:mm:ss */
fun formatDuration(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

/** 文件大小可读化（单位是硬编码英文缩写不算界面中文文案？不，走资源更安全，但 KB/MB 为国际单位符号，保留） */
fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024
    val gb = mb * 1024
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        else -> String.format(Locale.US, "%.0f KB", bytes / kb)
    }
}

/** 媒体库缩略图缓存键前缀：只有这些键参与「按可见行清理」，外来 provider 的缩略图不碰 */
private const val MEDIA_URI_PREFIX = "content://media/"

/**
 * 从 [ThumbLoader.bitmapKey] 的 `"$uri@$px@$gen"` 里取回行 URI（Y26，纯函数）。
 *
 * 取**最后两个** `@` 之前的部分：URI 自身允许含 `@`（路径/查询里都可能出现），
 * 从右往左切才不会被截断。格式不符返回 null（调用方跳过，不猜）。
 */
internal fun thumbKeyUri(key: String): String? {
    val gen = key.lastIndexOf('@')
    if (gen <= 0) return null
    val px = key.lastIndexOf('@', gen - 1)
    if (px <= 0) return null
    return key.substring(0, px).takeIf { it.isNotEmpty() }
}

/**
 * 该缓存键是否应因「行已不可见」被驱逐（Y26，纯函数）。
 *
 * 只处理媒体库 URI：`content://media/...` 之外的缓存（照片选择器等外来来源）没有
 * 对应的列表可见集合，不参与清理。可见集合为空 = 保守清空全部媒体缩略图。
 */
internal fun thumbKeyShouldEvict(key: String, visibleUris: Set<String>): Boolean {
    val uri = thumbKeyUri(key) ?: return false
    return uri.startsWith(MEDIA_URI_PREFIX) && uri !in visibleUris
}

/**
 * 缩略图加载：ContentResolver.loadThumbnail（API 29+）失败回退 MediaMetadataRetriever。
 * 并发限 2；列表滑动中由 [paused] 暂停新请求（06 文档性能节）。
 *
 * ⚠ **解码必须切到 [Dispatchers.IO]**：本函数的调用方是 `VideoThumbnail` 的 `LaunchedEffect`，
 * 那是组合期上下文（AndroidUiDispatcher.Main）。`MediaMetadataRetriever.setDataSource` +
 * `getFrameAtTime` 是**阻塞调用**，不切线程就是把每张缩略图的解码直接压在主线程上——
 * 进媒体库时网格一次组合出十几张卡，主线程被排队的解码逐张占住，转场动画就一顿一顿的
 * （这正是"进出媒体库动画卡顿"那一条的定位结论，`GalleryScreen.kt` 的 `LaunchedEffect(uri, px)`）。
 * 切到 IO 之后阻塞调用不再参与上屏帧预算；调用方取消后**本次结果不再写缓存、也不再返回**，
 * 但**本次解码仍会跑完**——`MediaMetadataRetriever.setDataSource` / `getFrameAtTime` 阻塞且不可中断，
 * 取消只能作废结果（原先在主线程上的 decode 连这一点都做不到）。
 */
object ThumbLoader {

    private const val CACHE_BYTES = 48 * 1024 * 1024
    private const val DEFAULT_PX = 512

    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val permits = Semaphore(2)

    /**
     * 缓存代数（Y26）：撤权/权限变化时推进。键里带代数 ⇒ 屏内 `remember(uri, px, gen)`
     * 跟着换代重取，旧 Bitmap 不会被继续显示。只清 `cache` 而不推进代数时，已经组合出来的
     * 缩略图会一直挂在记忆里（那是 `evictAll` 够不着的层）。
     */
    private val generationState = MutableStateFlow(0)
    val generation: StateFlow<Int> get() = generationState

    /** 滑动中置 true：新请求直接排队等待，不抢解码资源 */
    @Volatile
    var paused: Boolean = false

    fun bitmapKey(uri: Uri, px: Int): String = "$uri@$px@${generationState.value}"

    fun peek(uri: Uri, px: Int = DEFAULT_PX): Bitmap? = cache.get(bitmapKey(uri, px))

    suspend fun load(app: Context, uri: Uri, px: Int = DEFAULT_PX): Bitmap? {
        val key = bitmapKey(uri, px)
        cache.get(key)?.let { return it }
        while (paused) {
            kotlinx.coroutines.delay(80)
        }
        return permits.withPermit {
            cache.get(key)?.let { return@withPermit it }
            val bmp = withContext(Dispatchers.IO) { decode(app, uri, px) }
            if (bmp != null) cache.put(key, bmp)
            bmp
        }
    }

    /**
     * 取**中点帧**而不是首帧：成片开头经常是黑帧或手挡着，首帧当缩略图根本认不出内容。
     * retriever 没有系统缩略图缓存，靠并发限 2 + LruCache 兜；打不开（损坏/无权限）才退回 loadThumbnail。
     */
    private fun decode(app: Context, uri: Uri, px: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        val mid = try {
            retriever.setDataSource(app, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            // duration 是毫秒，取帧要求微秒；乘500即中点，异常元数据也不能溢出成负时刻。
            val timeUs = if (durationMs > 0L) durationMs.coerceAtMost(Long.MAX_VALUE / 500L) * 500L else -1L
            val midpointUs = if (durationMs > Long.MAX_VALUE / 500L) Long.MAX_VALUE else timeUs
            val bound = px.coerceAtLeast(1)
            // API27+由解码器直接缩放，避免双并发4K源先分配两张全帧再缩小。
            retriever.getScaledFrameAtTime(midpointUs, MediaMetadataRetriever.OPTION_CLOSEST, bound, bound)
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        if (mid != null) return mid
        return runCatching { app.contentResolver.loadThumbnail(uri, Size(px, px), null) }.getOrNull()
    }

    fun evict(uri: Uri) {
        cache.remove(bitmapKey(uri, DEFAULT_PX))
    }

    /**
     * 全量失效（Y26 撤权/授权枚举变化）：清空缓存并推进代数。
     * 两个动作缺一不可——`evictAll` 管仓库缓存，代数管屏内已组合的 Bitmap。
     */
    fun invalidateAll() {
        cache.evictAll()
        generationState.value += 1
    }

    /**
     * **定向**失效（Y26 同枚举部分授权重选）：只驱逐确实不再可见的媒体行缩略图。
     *
     * 与 [invalidateAll] 的分工：可见集合换了一批时，留在屏上的行仍可读、缓存仍有效；
     * 消失的行会随列表快照离开组合。此时全量清空 + 推进代数会让整屏缩略图白白重解码，
     * 每次回前台都清一次。这里只 `remove` 不在 [visibleUris] 里的媒体键，不动代数。
     *
     * 遍历 [LruCache.snapshot] 而不是缓存自己记录键：LruCache 的淘汰是被动的，
     * 快照是唯一能拿到当前全部键的公开入口；`remove` 在遍历副本上执行是安全的。
     */
    fun retainMediaRows(visibleUris: Set<String>) {
        val keys = cache.snapshot().keys
        keys.forEach { key ->
            if (thumbKeyShouldEvict(key, visibleUris)) cache.remove(key)
        }
    }
}
