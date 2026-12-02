package com.wotagei.cam.record

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.wotagei.cam.diag.Diag as Log
import com.wotagei.cam.core.WotaTiers

/** 全模块统一日志锚点（07 文件：`WotaRecord` 覆盖 prepare/start/stop/分段/失败码） */
const val TAG = "WotaRecord"

/**
 * 录制输出的失败/终止原因码。面向用户的中文文案一律在 `res/values/strings.xml`，
 * 这里只给机器可读码，UI 侧按码映射文案（00 文件 §7：代码里不写中文字面量）。
 */
object RecordError {
    /** 存储余量不足，附 `:可用MB` */
    const val LOW_STORAGE = "LOW_STORAGE"

    /** 输出目标打不开（pending uri 插入失败 / FD 为空） */
    const val NO_OUTPUT = "NO_OUTPUT"

    const val BAD_STATE = "BAD_STATE"
    const val PREPARE_FAILED = "PREPARE_FAILED"
    const val START_FAILED = "START_FAILED"

    /** 引擎运行期报错，附 `:what:extra` */
    const val ENGINE_ERROR = "ENGINE_ERROR"

    /** 自研管线没等到视频轨（轨对齐失败） */
    const val NO_VIDEO_TRACK = "NO_VIDEO_TRACK"

    /** 录制时长 < [RecordProfile.MIN_KEEP_MS]，按废片删除 */
    const val TOO_SHORT = "TOO_SHORT"

    const val STOP_FAILED = "STOP_FAILED"

    /** 未 start 就 release：pending 记录直接回收 */
    const val RELEASED = "RELEASED"

    /** 起录自检窗口内三格未立齐/引擎已报错，重录次数触顶：明确失败（文案见 strings.xml） */
    const val SELF_CHECK_FAILED = "SELF_CHECK_FAILED"

    /**
     * 换段受阻超上限：分段轮转这一腿（拆旧编码器/muxer + 关输出 fd + 查 SIZE/DATA + 清 IS_PENDING
     * + 建新 pending + 重建编码器）里的某一步长时间不返回，超过 [ROTATE_LEG_BUDGET_MS]。
     * 附 `:丢失ms` 载荷（见 `rotateStallError`/`rotateStallLostMs`），UI 侧按码映射成
     * 「换段受阻，已停止…丢失约 N 秒」。**必须明确失败**：这条腿卡住时画面在持续丢，
     * 静默陪它丢几十秒正是 2026-10-08 真机缺陷的形态。
     */
    const val ROTATE_STALL = "ROTATE_STALL"
}

/**
 * 引擎的起录健康读数（[Recorder.health]）。**两个独立通道**，各自服务一路引擎：
 * - 三格（[videoTrackAdded]／[muxStarted]／[firstVideoSample]）+ [milestonesObservable]：
 *   逐缓冲观测，只有 [CodecRecorder] 具备（见 [healthVerdict]）；
 * - [outputBytes]：输出文件产出活性，[MrRecorder] 用（见 [streamHealthVerdict]）。
 *
 * [milestonesObservable] 描述的是**三格里程碑是否可见**（Codec 路 true / MR 路 false），
 * 与 [outputBytes] 不是一回事：它 false 只说明"别拿恒 false 的三格去套超窗"，不代表 [outputBytes]
 * 也无意义——两通道互不蕴含。UI 侧按它分流：true 走 [healthVerdict]，false 走 [streamHealthVerdict]。
 */
data class RecorderHealth(
    val videoTrackAdded: Boolean = false,
    val muxStarted: Boolean = false,
    val firstVideoSample: Boolean = false,
    val errorCode: String? = null,
    /** start() 至今的墙钟经过 ms（当前段）；未 start 或引擎不报时为 0 */
    val elapsedMs: Long = 0L,
    /**
     * 当前段输出文件已落盘字节数（[MrRecorder] 路经 `Os.fstat(fd).st_size`）。
     * **-1L = 不可观测**（拿不到 fd/真实路径、或 fstat/读路径抛错）——判定侧必须把它当"没信号"
     * 而非"0 字节"（见 [streamHealthVerdict]，误把量不到当 0 会误杀正常录制）。默认 -1 = 未覆写。
     */
    val outputBytes: Long = -1L,
    /** 三格里程碑是否可见（Codec 路 true / MR 路 false）；与 [outputBytes] 是两个独立通道 */
    val milestonesObservable: Boolean = false,
    /**
     * 本次录制**环境音（麦克风）路丢失**（S1-M3-05 收口）：起录建不起来 / prepare 期编码器建
     * 失败 / 录制中采集源死亡 / 换段重建失败，四路任一命中 ⇒ true = 本次成片没有环境声音。
     * 录制页录制中巡检读到即经提示通道报一次；结果层另有 [RecordResult.ambientLost] 在
     * 「已保存」文案上附注（两条通道各自可见，互不替代）。
     * 默认 false：MR 路（无环境轨降级语义）与旧构造点行为逐字不变。
     */
    val ambientLost: Boolean = false,
    /**
     * 本次录制**要了音频降噪但本机没生效**（2026-10-26）：用户选了"音频降噪"，而效果器没挂上
     * （机型没有 NoiseSuppressor / 启用失败 / sessionId 无效）⇒ 环境音其实是原样录的。
     * 与 [ambientLost] 同一族：录制页录制中巡检读到即经提示通道报一次——用户口径是
     * "一切自动降档的提示都有必要"，这里降的不是画质，是"以为开着其实没开"。
     * 默认 false：没选降噪（OFF）与 MR 路都不置位。
     */
    val denoiseInactive: Boolean = false
)

/**
 * 输出目标（``）：优先 MediaStore pending content uri；私有目录/调试用真实文件。
 * 引擎不关心入库细节，只按 sink 分流 FileDescriptor 与 path。
 *
 * 注意嵌套类名 `File` 会遮蔽 `java.io.File`，属性类型必须写全限定名。
 */
sealed interface OutputSink {
    data class Pending(val uri: Uri) : OutputSink
    data class File(val f: java.io.File) : OutputSink
}

/** 分段后的单个成品文件（04 文件 §5.3：同一段录用 partIndex 关联，Room 侧记 series_id） */
data class VideoSegment(
    val uri: Uri?,
    val path: String?,
    val partIndex: Int,
    val bytes: Long,
    val startMs: Long,
    val durationMs: Long,
    /** false = 文件已写完但 `IS_PENDING` 没清掉：字节在盘上，相册却可能看不到 */
    val committed: Boolean = true
)

/**
 * 一次停止的结果。[uri]/[path]/[bytes]/[durationMs] 描述首段（UI「回看缩略图」直接用它），
 * 全部分段见 [parts]，[seriesId] 供媒体库把分段归到同一录制片段。
 */
data class RecordResult(
    val uri: Uri?,
    val path: String?,
    val bytes: Long,
    val durationMs: Long,
    val error: String?,
    /** [Long] 与 Room 侧 `MediaSeries.seriesId`（Long 主键）对齐；0 = 本次没有系列归属 */
    val seriesId: Long = 0L,
    val parts: List<VideoSegment> = emptyList(),
    /** 有几段没能在 MediaStore 登记成可见；>0 时 UI 要在「已保存」里额外提示 */
    val uncommitted: Int = 0,
    /**
     * 逐段已写**视频**样本数（索引=段序号，与 [parts] 的 partIndex 对应）。纯内存计数的排查
     * 增量信息：转换录制 sidecar 的段清单（[ArcDropLog] 的 segments）凭它把每段对上跨段全局
     * 输出位次——位次只数视频帧，音频样本不入账。MediaRecorder 路线不参与位次账
     * （转换会话恒走 Codec 引擎），恒空表。
     */
    val segVideoSamples: List<Int> = emptyList(),
    /**
     * 逐段的**换段丢失时长**（ms，索引=段序号）：该段开始之前那次换段腿里丢掉的画面。
     * 口径与 [segVideoSamples] 同款（索引=partIndex、0 值不落键）——差别只在它记载的是
     * "这段前面丢了多久"，用户事后可查（sidecar 段清单的 `lostMs`）。
     * 两个引擎都填（2026-10-10 S2-M4-01 之前 MR 路恒空表 ⇒ MR 换段慢时零证据）。
     */
    val segLostMs: List<Long> = emptyList(),
    /** 本次录制因换段受阻丢掉的总时长（ms；[segLostMs] 之和，0 = 一次都没丢） */
    val lostMs: Long = 0L,
    /** 发生过丢失的换段次数（良性开销不计；配合 [lostMs] 判"是否踩到换段受阻"） */
    val rotateStalls: Int = 0,
    /**
     * 被判超时后**迟到落地**的 pending 行数（`Resolver.insert` 不可取消：泵线程早已判超时、
     * 回收、甚至重试成功，那条入库线程才把行插进去）。这些行由 [OneShotHandoff] 就地回收，
     * 计在这里是为了"能不能看见"——>0 说明本场踩到过迟到插入（幽灵候选），MR 路恒 0。
     */
    val latePending: Long = 0L,
    /**
     * 本会话"重建本段"（新段首笔写不进 muxer 的有限恢复）发生了几次。>0 说明踩到过 muxer 写失败，
     * 但被有界重建接住了、录制继续（每一次的现场快照都在失败码/账目里，见 `muxFailDiagnostic`）。
     */
    val segmentRestarts: Int = 0,
    /**
     * 本会话最近一次 muxer 写失败的现场快照（"" = 没踩过）。**已被有界重建接住的那次也在**：
     * `error == null` 时它靠 `muxRecoveredCode` 进账目，用户看到"这次没问题"而排查者能看到"踩过"。
     */
    val muxDiag: String = "",
    /**
     * 非空 = 本次停止由**应用自动停录巡检**触发（[AutoStopRules.REASON_BATTERY] 电量过低 /
     * [AutoStopRules.REASON_STORAGE] 存储不足），收尾通道与手动停完全同一条（stopAsync），
     * 只是 UI 的「已保存」文案要换成带原因的版本——用户必须知道"为什么自己停了"。
     * null = 用户手动停（默认，旧构造点行为逐字不变）。
     */
    val autoStopReason: String? = null,
    /**
     * 非空 = 本次有段"**被保留但带错误码**"（容器已确认收尾：muxer 正常 stop、moov 已写完、
     * 本段有视频样本，只是收尾阶段出过错，如 `ENGINE_ERROR:DRAIN`）。语义是**已保存 + 提示**：
     * [error] 已被清空、[ok] == true（不这么做用户会把完好的成片当成"录制失败"），UI 走
     * 专门文案（"末尾可能不完整"）而不是失败文案；诊断原文照旧留在日志与落盘账目里。
     * null = 一切正常（默认，旧构造点行为逐字不变）。
     */
    val degradedCode: String? = null,
    /**
     * true = 本次录制**环境音（麦克风）路丢失**（起录没建起来 / prepare 期编码器建失败 / 录制中
     * 采集源死亡 / 换段重建失败）：成片没有环境声音。[ok] 时 UI 在「已保存」文案上附注；与
     * [degradedCode] 同时命中走组合文案（两件事互不矛盾，谁也不盖谁）；录制中另有一次巡检提示
     * （[RecorderHealth.ambientLost] 通道）。
     * false = 正常或引擎不报（默认，MR 路与旧构造点行为逐字不变）。
     */
    val ambientLost: Boolean = false,
    /**
     * false = 这是**临时快照**（典型：`stop()` 的 join 超时返回，泵线程/发布线程仍在收尾）。
     * 临时快照可以带已封段与真实丢失账，但**不是**最终成功/失败结论；UI 不许据此清练习桥、
     * 交付练习或把"还在发布"渲染成硬失败。泵线程终态/迟到发布完成会以同一会话身份
     * `(seriesId, startedAtMs, attempt)` 再交付一次权威结论。默认 true（旧构造点行为不变）。
     */
    val terminal: Boolean = true,
    /**
     * 还有几段已封口、但发布结论尚未落地（`IS_PENDING` 是否已清还不知道）。>0 时：
     * - 结果不是权威结论（[ok] 恒 false）；
     * - 若同时 `terminal=true`，表示引擎已停、只剩发布路在收，**不是失败**；
     * - 迟到发布完成后以新的结果版本补齐（见 `RecorderDelivery.LatePart.pendingPublications`）。
     * 默认 0（旧构造点行为不变）。
     */
    val pendingPublications: Int = 0,
    /**
     * 尚未落地的**确切段序**（与 [pendingPublications] 同源，但可被迟到结论按段消账）。
     * null = 旧构造点/夹具未提供段集；生产收尾一律带上，会话所有者据此按段减去已交付结论，
     * 不再用"还剩几段"的计数覆盖：终态快照可能比迟到结论更早成型，计数回写会把已发布段
     * 重新算成待发布，系列归组与练习交付永远等不到权威结论（R06/R07）。
     */
    val pendingPartIds: Set<Int>? = null,
    /** 本次发布路真实失败（close 抛错/发布块抛错）的段数；只在没有其它产物时负责给出失败码 */
    val publicationFailures: Int = 0
) {
    /**
     * 有可用产物、无错误，且**结论已经权威**（引擎终态 + 发布路静默）。
     * 临时快照即使已带段也不许返回 true：练习交付/清桥态只能发生在权威结论上。
     */
    val ok: Boolean
        get() = authoritative && error == null && (uri != null || path != null)

    /** 结果已到权威时刻（引擎终态且没有未落地发布）；UI 可据此决定是否提示最终结论 */
    val authoritative: Boolean
        get() = terminal && (pendingPartIds?.isEmpty() ?: (pendingPublications == 0))

    companion object {
        /**
         * 无产物的失败结果（[failNow] 与引擎收尾共用）。[lostMs] 只给"换段受阻"这类
         * 有内容丢失但没成片的场景带上账目，默认 0 = 无丢失（旧调用点行为逐字不变）。
         */
        fun fail(code: String, durationMs: Long = 0L, lostMs: Long = 0L, muxDiag: String = "") =
            RecordResult(null, null, 0L, durationMs, code, lostMs = lostMs, muxDiag = muxDiag)
    }
}

/**
 * 已封段快照 → [RecordResult] 的**桥函数**（纯 JVM 可测；快照→结果字段映射的唯一落点）。
 *
 * 用途：收尾被迫「只记账不拆资源」的路径（`CodecRecorder.finishWithoutTeardown()`——joinLoop
 * 超时、泵线程仍活着）。那份结果必须**如实**带出"此刻已封段"：泵线程随后照常 sealCurrent 把
 * 它们 commit 进相册，用户看到的必须与相册一致——旧行为返回无产物的失败结果，用户被告知全丢，
 * 相册里却躺着 N 段。
 *
 * 【哪些账能带（宁缺勿假）】[sealed] 由调用方用线程安全容器的快照给出（`CodecRecorder.parts`
 * 已 CopyOnWriteArrayList）；逐段样本/逐段丢失账（`segSampleCounts`/`segLostMs`）是泵线程单写者
 * 的普通账本，取快照那一刻可能正在被写 ⇒ **一律不带**（缺的账由泵线程自己的收尾正常落盘）。
 * [lostMs]/[rotateStalls] 来自内部加锁的账本、[muxDiag]/[ambientLost] 是 @Volatile 字段、
 * [seriesId] 是构造期常量——这几枚可安全带出。
 *
 * @param sealed 已封段快照（空 = 退回 [RecordResult.fail] 的旧形态，字段逐字不变）
 * @param err 非空失败/降级诊断码；**null 仅在"临时快照且没有任何真实错误"时合法**（发布/封段仍在路上，
 *   不许伪造 TOO_SHORT/ROTATE_STALL 把 pending 说成失败）。用户面文案由 UI 侧呈现计划按
 *   "已保存 N 段 / 收尾中"重写。
 * @param terminal false = 泵线程仍活着，这份只是临时快照；最终结论由终态交付改正
 * @param pendingPublications 发布路尚未落地的段数（见 [RecordResult.pendingPublications]）
 * @param publicationFailures 发布路真实失败段数（见 [RecordResult.publicationFailures]）
 */
internal fun sealedPartsResult(
    sealed: List<VideoSegment>,
    err: String?,
    durationMs: Long,
    seriesId: Long,
    lostMs: Long,
    rotateStalls: Int,
    muxDiag: String,
    ambientLost: Boolean,
    latePending: Long,
    terminal: Boolean = true,
    pendingPublications: Int = 0,
    pendingPartIds: Set<Int>? = null,
    publicationFailures: Int = 0
): RecordResult {
    val first = sealed.firstOrNull()
        // 空首段不是"没有会话"：失败结果仍要带系列归属，否则停录线程按 0 登记、发布线程按
        // 真实 seriesId 交付，两边永远不是同一个会话键（R06 迟到 commit 的段无人认领）。
        ?: run {
            val empty = if (err != null) {
                RecordResult.fail(err, durationMs, lostMs, muxDiag)
            } else {
                RecordResult(
                    uri = null,
                    path = null,
                    bytes = 0L,
                    durationMs = durationMs,
                    error = null,
                    lostMs = lostMs,
                    muxDiag = muxDiag
                )
            }
            return empty.copy(
                seriesId = seriesId,
                terminal = terminal,
                pendingPublications = pendingPublications,
                pendingPartIds = pendingPartIds,
                publicationFailures = publicationFailures
            )
        }
    return RecordResult(
        uri = first.uri,
        path = first.path,
        bytes = sealed.sumOf { it.bytes },
        durationMs = durationMs,
        error = err,
        seriesId = seriesId,
        parts = sealed,
        uncommitted = sealed.count { !it.committed },
        lostMs = lostMs,
        rotateStalls = rotateStalls,
        latePending = latePending,
        muxDiag = muxDiag,
        ambientLost = ambientLost,
        terminal = terminal,
        pendingPublications = pendingPublications,
        pendingPartIds = pendingPartIds,
        publicationFailures = publicationFailures
    )
}

/**
 * 会话级交付事件（R07）：控制线程（stop/release）等泵线程超时、按「只记账不拆资源」返回之后，
 * 引擎仍必须把**真实结论**交出去——否则用户/结算拿到的只是收工那一刻的早期快照，
 * 迟到落地的段与泵线程自己的终态永远无人认领（相册里看得见、结果与系列里对不上）。
 *
 * 两个事件都带会话键（`seriesId + 会话起始墙钟`，与 UI 结算键同一套）；线程可能是泵线程或
 * 发布线程，接线方必须线程安全（生产 = `RecordSession` 内部加锁）。
 *
 * 为什么是内部类型：结算视图（[SettledPart]）与发布分类（[PublishClass]）都是包内实现细节，
 * 放进公开的 [Recorder] 契约就要把整条内部口径一起公开。引擎实现 [SessionDeliverySink]，
 * 接线方（同模块）按该内部接口取用；[MrRecorder] 不实现，行为与旧版逐字一致。
 */
internal sealed interface RecorderDelivery {

    /**
     * 已封段在发布等待窗过后才落地的结论（发布线程发出，**分类是实际结果**）。
     * [settled] 是这段的结算视图（生产由 [VideoSegment.toSettledPart] 给出；废弃/失败为 null）：
     * 独立成字段是为了让"结算视图从哪来"在交付处就定型，消费方不再二次反推。
     */
    data class LatePart(
        val seriesId: Long,
        val startedAtMs: Long,
        val partIndex: Int,
        /** 保留段（已发布/未发布）的段视图；废弃/发布失败为 null */
        val segment: VideoSegment?,
        val classification: PublishClass,
        val settled: SettledPart? = segment?.toSettledPart(),
        /**
         * 本会话内的第几次尝试（0 = 首录，自检重录逐次 +1）。结算键必须带它：同一场录制
         * （`seriesId + startedAtMs` 不变）的自检重录会换一枚引擎，被判废的那次尝试的迟到终态
         * 不许串进重录成功那次——否则一次"整段作废"的收尾会把最终成功洗成失败（或反之）。
         */
        val attempt: Int = 0,
        /** 本次结论落账后发布路还剩几段未落地（0 = 发布路已静默，终态可定稿） */
        val pendingPublications: Int = 0
    ) : RecorderDelivery

    /**
     * 泵线程退出时自己收尾得到的会话终态（只在控制线程 join 超时、收尾职责已交给泵线程时发出；
     * 正常停录的终态由控制线程 [Recorder.stop] 的返回值承载，不重复交付）。
     */
    data class FinalResult(
        val seriesId: Long,
        val startedAtMs: Long,
        val result: RecordResult,
        val settled: List<SettledPart> = result.parts.map { it.toSettledPart() },
        /** 尝试序号（见 [LatePart.attempt]）：自检重录各尝试的迟到终态不许互相串场 */
        val attempt: Int = 0
    ) : RecorderDelivery
}

/**
 * 会话交付通道（R07）的内部接口：只有带超时收尾形态的引擎（[CodecRecorder]）实现。
 * 接线方必须在 `start` 前绑定会话身份；交付可能来自泵线程/发布线程，接线方负责线程安全。
 */
internal interface SessionDeliverySink {
    var onSessionDelivery: ((RecorderDelivery) -> Unit)?

    /**
     * 绑定本次会话身份（`seriesId` + 会话起始墙钟 + 尝试序号），与 UI 结算键同源。
     * 尝试序号必须带：自检重录沿用同一 `seriesId/startedAtMs`，只有它能区分"被判废的那次"
     * 与"重录成功的那次"（见 [RecorderDelivery.LatePart.attempt]）。
     */
    fun bindSession(seriesId: Long, startedAtMs: Long, attempt: Int)
}

/**
 * 引擎内部状态（04 文件 §6）。对外状态机由 `camera/Camera2Engine` 的 `RecordStatus` 承载，
 * 本包只用它守住 prepare/start/stop 的调用顺序。
 */
enum class EngineState { IDLE, PREPARE, START, STOPPING, ERROR }

/**
 * 录制引擎接口（04 文件 §2 契约）。两个实现：
 * [MrRecorder]（MediaRecorder，fps ≤ 60 默认）与 [CodecRecorder]（MediaCodec+MediaMuxer+AudioRecord 自采，高速帧率）。
 *
 * 线程约定：[prepare]/[start]/[stop] 在同一台带有 Looper 的工作线程调用；
 * [MrRecorder] 的分段在 MediaRecorder 信息回调里同步执行，会占用该线程约 500ms。
 */
interface Recorder {

    /**
     * 编码器输入面（`android.view.Surface`）；prepare 成功后有效，未 prepare 时为 null。
     * - DIRECT 模式：Camera2 把录像面直接挂进 session；
     * - GPU 模式：`GlRenderEngine.outputSurface` 接同一个面（零拷贝；成片支路 effect 恒 NONE，
     *   只含曲线/Glow/降噪；斑马纹/峰值对焦只上屏）。
     */
    val surface: Any?

    /**
     * 换段输入面重挂钩（默认无操作）：[CodecRecorder] GPU 路的 per-codec 面、[MrRecorder]
     * DIRECT 或 GPU persistent 被拒后的实例面，均会随编码器实例换代。在新面建好、引擎 start
     * 之前**同步**回调；接线方（UI 层）重挂 GL 或相机会话并等挂好。
     * persistent 面跨段不变时不回调（Codec DIRECT、MR GPU 接受 persistent 的路径）。
     */
    var onInputSurfaceRecreated: ((Any) -> Unit)?
        get() = null
        set(_) {}

    /** @return false = 失败（内部已回 IDLE 并记日志），调用方不进 START */
    fun prepare(p: RecordProfile, sink: OutputSink): Boolean

    /**
     * 录制正式开始前的蓝牙内录预校准（[com.wotagei.cam.record.AudioPreflightCapture]）。
     * 只有「双音轨 + 当前输出是 A2DP」才值得跑；默认实现直接 false（MediaRecorder 路无多音轨能力，
     * 也不改它的行为）。**约定：任何失败都只返回 false，绝不置错误、不删文件**；成功路径是
     * 800ms 有界采集 + 两条临时采集器的有界收尾（各 ≤300ms join），最坏约 1.4s，
     * 失败/取消也由采集轮询的 shouldCancel 在同一量级内返回。
     *
     * @param shouldCancel 采集轮询每拍检查一次；返回 true 立即放弃本次预校准
     * @return true = 测量成功（即使 shift=0）；false = 跳过/失败，调用方照常录制
     */
    fun preflightAudioSync(shouldCancel: () -> Boolean = { false }): Boolean = false

    fun start()

    /** 停引擎 + 收尾入库（成功清 IS_PENDING，失败/废片删记录），任何状态都可调、幂等 */
    fun stop(): RecordResult

    /**
     * 显式声明「放弃当前段」：**下一次停录必须丢弃当前段**（keep=false、不 commit、不进 parts、
     * 记录连同 pending 一并删除），无论错误码是否为空、时长是否够。
     *
     * 只给自检判废这类"这段本就没有可用内容"的场景调用（[Recorder] 契约里弃段意图不许靠停录的
     * keep 语义反推，见 `segmentKeepDecision`）。默认无操作——引擎不实现该通路时行为与旧版一致。
     * 新会话/新段起始必须复位该意图，否则一次判废会把之后每一段都拖成废段。
     */
    fun abandonCurrentSegment() {}

    fun release()

    /** 累计录制时长（跨分段），UI 以 200ms 轮询读取（04 文件 §6） */
    val elapsedMs: Long

    /** 0..32767 量程振幅：MR 走 `getMaxAmplitude()`，自采走 PCM RMS；dB 换算用 [AudioProbe.dbOf] */
    fun amplitude(): Int

    /**
     * 起录自检读数（录制中轮询）。默认实现返回「未就绪」（`milestonesObservable=false` →
     * UI 侧走 [streamHealthVerdict]，但默认 [RecorderHealth.outputBytes] 也是 -1 = 不可观测，
     * 即无信号时不误判）。两个引擎各自覆写：能逐格观测的 [CodecRecorder] 填三格 + 写入字节，
     * [MrRecorder] 填 `Os.fstat` 读到的 [RecorderHealth.outputBytes]。
     */
    fun health(): RecorderHealth = RecorderHealth()
}

/**
 * 录制引擎的实际选型结果（[Recorders.chooseEngine] 的唯一产出类型）。
 * 日志/UI 只许从它取值，禁止在别处再写一份「fps>60 或 …」的分支。
 */
enum class EngineKind { CODEC, MR }

/**
 * 引擎选型入口（04 文件 §3，按「预览类型/帧率档」分流而非按录制类型）：
 * fps ≤ 60 → [MrRecorder]（DIRECT 与 GPU 都一样，GPU 时 GL 画进编码器面）；
 * fps > 60（120/240 高速会话）→ [CodecRecorder]。
 * **例外**：24/25fps 录制期转换（强制档无原生精确档的抽帧/补弧）恒走 [CodecRecorder]——
 * MediaRecorder 的面输入来帧即编、没有拒帧能力，抽帧只在 GL 编码支路做得了（用户 2026-10-03 定版）；
 * 设备内录第二音轨（captureAudio）同理恒走 [CodecRecorder]——MediaRecorder 无多音轨能力
 * （内录体系批 3，与 arcConvert 同款强制先例）。
 *
 * **2026-12-02 架构升级**：满窗快门组（1/24@24、1/25@25，见 [RecordProfile.fullWindowCadence]）
 * 也交给自研管线——MR 结构上设不了编码器实时档、也没有帧账可自证成片节奏；能力不足时按
 * [chooseEngine] 回退 MR（此时如实记日志，不静默假装还是逐帧均匀）。
 */
object Recorders {

    /** MediaRecorder 路径的最高帧率档，超过即必须自研管线 */
    const val MR_MAX_FPS = 60

    /**
     * MR 结构上做不到的条件（**不允许回退**，回退等于功能直接失效）：
     * - 高速档（>60fps）：MediaRecorder 面输入撑不住；
     * - 抽帧/补弧：MR 来帧即编，没有拒帧能力（用户 2026-10-03 定版）；
     * - 内录第二音轨：MR 只能一条音轨；
     * - 环境音降噪（2026-10-26）：NoiseSuppressor 只能挂在自采 AudioRecord 上。
     */
    fun requiresCodecEngine(p: RecordProfile): Boolean {
        return p.fps > MR_MAX_FPS || p.arcConvert != null || p.captureAudio ||
            com.wotagei.cam.core.audioDenoiseNeedsCodec(p.audioDenoise)
    }

    /**
     * 期望引擎：Codec 独有能力，或本档必须由我们掌握节奏（[RecordProfile.fullWindowCadence]）。
     * 与 [requiresCodecEngine] 的差别只有一处：满窗组允许在能力不足时回退 MR（见 [chooseEngine]）。
     */
    fun useCodecEngine(p: RecordProfile): Boolean = requiresCodecEngine(p) || p.fullWindowCadence

    /**
     * 实际选型（含能力回退，2026-12-02 架构升级）。
     *
     * 满窗 24/25 组本该走自研管线，但设备若连该分辨率/编码格式的 Surface 编码器都没有
     * （[supportsSurfaceEncode] = false），宁可回退厂商 MR 也不能录不出来——
     * 此时成片会退回 MR 的节奏（可能不是逐帧均匀），日志必须如实写明回退。
     * Codec 独有能力（[requiresCodecEngine]）不回退：那几档回退后功能本身就不成立，
     * 让 prepare 按既有原因码失败才是诚实的。
     */
    fun chooseEngine(p: RecordProfile, codecSupported: Boolean): EngineKind = when {
        !useCodecEngine(p) -> EngineKind.MR
        codecSupported -> EngineKind.CODEC
        requiresCodecEngine(p) -> EngineKind.CODEC
        else -> EngineKind.MR
    }

    /**
     * 起录决议日志用的引擎名（与实际 [create] 同一判据，**不许另写一份 if**）。
     * 能力探测按 (分辨率, 编码格式) 记忆化：同一会话内能力不会变，避免每次决议都扫一遍编解码器表。
     */
    fun engineLabel(p: RecordProfile): String {
        if (!useCodecEngine(p)) return "MR"
        if (codecSupportFor(p)) return "CODEC"
        return if (requiresCodecEngine(p)) "CODEC" else "MR(回退)"
    }

    /** 能力探测的结果缓存：键 = 分辨率 + 编码格式（HEVC 探测本身也走运行时能力表） */
    private val codecSupport = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    private fun codecSupportFor(p: RecordProfile): Boolean =
        codecSupport.getOrPut("${p.width}x${p.height}|${p.codec}") { supportsSurfaceEncode(p) }

    /** 供 UI 灰显高速档时用：本机高速码率建议值 */
    fun recommendedTier(p: RecordProfile): Int =
        BitratePolicy.recommendTier(p.bitrate, p.width, p.height, p.fps, p.hevc)

    fun create(ctx: Context, p: RecordProfile, store: VideoStore = VideoStore(ctx)): Recorder {
        if (p.fps !in WotaTiers.FPS) Log.i(TAG, "fps=${p.fps} not in product tiers (device-driven value), continue")
        val wantCodec = useCodecEngine(p)
        val supported = !wantCodec || codecSupportFor(p)
        return when (chooseEngine(p, supported)) {
            EngineKind.CODEC -> CodecRecorder(ctx, store)
            EngineKind.MR -> {
                if (wantCodec) {
                    Log.w(
                        TAG,
                        "本机没有可用的硬件 Surface 视频编码器，已从自研管线回退厂商 MR：" +
                            "${p.width}x${p.height}@${p.fps} codec=${p.codec} " +
                            "（满窗节奏只能尽力而为，帧账不可见）"
                    )
                }
                MrRecorder(ctx, store)
            }
        }
    }
}

/**
 * 成片的音轨类别（音源双开定版 2026-10-07）：环境音（麦克风）与内录（设备内播放）两条
 * AAC 轨，可独立在场（单 MP4 双 AAC 批 4 的「双轨并存」落地语义）。
 */
enum class AudioTrack { AMBIENT, CAPTURE }

/**
 * 面板双开关组合 → 成片预期音轨集合（纯函数桥，音源双开定版 2026-10-07）。
 *
 * 「捕获设备内音频」与「默认环境音」是**两个独立开关**：任一组合都合法——
 * 双开=双轨、仅内录=单内录轨、仅环境=单环境轨、全关=纯视频。
 * 旧「内录激活即环境音关」的互斥是批 2 单源时代的视觉遗留（引擎从来没互斥过，真机实证
 * 面板显示环境音关、成片却双轨），此处用本桥把「两开关独立映射两轨」钉成唯一口径：
 * buildProfile 的通道位从这里取，测试锁桥本身——谁把桥改回互斥，全表测试立刻红。
 */
fun audioTrackPlan(ambientEnabled: Boolean, captureActive: Boolean): Set<AudioTrack> = buildSet {
    if (ambientEnabled) add(AudioTrack.AMBIENT)
    if (captureActive) add(AudioTrack.CAPTURE)
}

/**
 * 跨分段累计的录制时钟：`elapsedMs = 已封段累计 + 当前段经过时间`。
 * 用 `elapsedRealtime()` 而非 `System.currentTimeMillis()`，避免用户改系统时间导致计时跳变。
 */
internal class ElapsedClock {
    private var accumulatedMs = 0L
    private var segmentStartMs = 0L
    private var segmentRunning = false

    fun startSegment() {
        segmentStartMs = SystemClock.elapsedRealtime()
        segmentRunning = true
    }

    /** 封当前段，返回该段时长 */
    fun closeSegment(): Long {
        if (!segmentRunning) return 0L
        val d = SystemClock.elapsedRealtime() - segmentStartMs
        accumulatedMs += d
        segmentRunning = false
        return d
    }

    fun segmentElapsedMs(): Long =
        if (segmentRunning) SystemClock.elapsedRealtime() - segmentStartMs else 0L

    fun elapsedMs(): Long = accumulatedMs + segmentElapsedMs()

    fun reset() {
        accumulatedMs = 0L
        segmentStartMs = 0L
        segmentRunning = false
    }
}
