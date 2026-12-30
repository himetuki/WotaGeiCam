package com.wotagei.cam.record

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.wotagei.cam.diag.Diag as Log
import com.wotagei.cam.core.WotaTiers
import java.io.Closeable
import java.io.File
import java.io.FileDescriptor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** `content://` 前缀判据：pending uri 走 FileDescriptor，其余走真实路径 */
private const val SCHEME_CONTENT = "content"

/**
 * 录像文件输出与入库（``、04 文件 §5）：
 *
 * - 命名：`VID_yyyyMMdd_HHmmss_%03d.mp4`（`Locale.US`，3 位序号**进程内单调**防同秒撞名；
 *   序号回绕/进程重启时由 [createPending] 的 provider 回查重试兜底）；
 * - 入库：MediaStore `IS_PENDING` 两段式——插入拿 pending uri（IS_PENDING=1）→ 写完 update 0；
 *   失败或废片必须 delete，否则相册留 0 字节幽灵条目；
 * - 全程不用 MediaScanner（pending 机制自带可见性）；
 * - 分段续写：本类给每一段取新 pending uri，引擎负责封段与重启；
 * - 空间门槛：`StatFs` **实际写入卷**可用 < [WotaTiers.MIN_FREE_MB] 直接拒绝启动并给出原因码。
 */
class VideoStore(private val ctx: Context, private val sessionNamePrefix: String = "") {

    companion object {
        /** 成片目录（相对公共外部存储） */
        const val RELATIVE_PATH = "Movies/WotaGeiCam/Camera"
        const val MIME_MP4 = "video/mp4"
        private const val NAME_STAMP = "yyyyMMdd_HHmmss"
        private const val MB = 1024L * 1024L

        /** 同秒撞名时的重试次数（每次换下一个序号；4 次远超单秒可能的分段数） */
        private const val NAME_RETRIES = 4

        /**
         * 3 位序号的进程内进位器。**不再用 `Random.nextInt(1000)`**：同秒内 1000 个值
         * 随手抽，换段/自动重录挤在同一秒就有 1/1000 的撞名概率（撞了 provider 会自行加
         * " (1)" 改名，拼装名与真实落盘名分叉）。单调递增把同秒内的碰撞概率压到 0；
         * 回绕与跨进程重启的残余碰撞由 [createPending] 的 provider 回查重试兜住。
         */
        private val nameSeq = AtomicInteger(0)

        /**
         * 纯拼接（JVM 单测钉格式与序号规则）：`<prefix>VID_<stamp>_<seq%1000 三位>.mp4`。
         * 负序号也归到 `[0,999]`（时钟/状态异常时不许拼出非法名）。
         */
        internal fun fileName(namePrefix: String, stamp: String, seq: Int): String =
            String.format(Locale.US, "%sVID_%s_%03d.mp4", namePrefix, stamp, ((seq % 1000) + 1000) % 1000)

        /**
         * 公共成片目录（MediaStore 外部主卷的公共 Movies 根，与 [RELATIVE_PATH] 同一来源）。
         * 空间探测与实际写入共用这一个路径口径，不与 [Context.getExternalFilesDir] 混用
         * （应用专属目录在卷切换/多卷设备上可能不是同一块磁盘）。
         */
        @Suppress("DEPRECATION") // 公共目录定位：本工程持 MANAGE_EXTERNAL_STORAGE，与 StalePendingSweep 同口径
        internal fun outputDir(): File = File(Environment.getExternalStorageDirectory(), RELATIVE_PATH)
    }

    /**
     * 一次录制的分段归属标识（媒体库 Room 表用它把分段串成同一段落）。
     *
     * 类型是 [Long] 而非 String：Room 侧 `MediaSeries.seriesId` 是 Long 主键，
     * 生成端归一到 Long 后实体一字不改 ⇒ 不改 schema ⇒ 不触发破坏性重建库（用户收藏/标签/回收站会清空）。
     * id 由 [SeriesIds] 生成（时间基 + 进程内单调序号），不再用「同毫秒 1/1000 随机」那种会撞的写法。
     */
    val seriesId: Long = SeriesIds.nextSeriesId()

    private val resolver get() = ctx.contentResolver

    /** 成片文件名；每段用各自创建时刻，同秒碰撞由**进程内单调**的 3 位序号吸收
     *  [sessionNamePrefix] 会话级技名前缀（如 "雷蛇→天照_"）与 [namePrefix] 处理前缀都置于时间戳前 */
    fun displayName(createdAtMs: Long = System.currentTimeMillis(), namePrefix: String = ""): String {
        val stamp = SimpleDateFormat(NAME_STAMP, Locale.US).format(Date(createdAtMs))
        return fileName(sessionNamePrefix + namePrefix, stamp, nameSeq.getAndIncrement())
    }

    /**
     * 当前**实际写入卷**的可用空间（MB）。
     *
     * 成片与 sidecar 都落在 MediaStore 外部主卷的公共 [RELATIVE_PATH] 下，因此量那个目录
     * 所在的卷才是真写入口径；[Context.getExternalFilesDir] 是应用专属目录，单卷设备上数值
     * 相同、卷切换/多卷设备上未必。目录尚未创建（首次录制）时向上找已存在的祖先再量。
     */
    fun freeSpaceMb(): Long = try {
        StatFs(freeSpaceProbe().absolutePath).availableBytes / MB
    } catch (e: IllegalArgumentException) {
        Log.e(TAG, "StatFs failed: ${e.message}")
        Long.MAX_VALUE // 探测失败不拦录制
    }

    /** 空间探测落点：公共成片目录 →（不存在则）最近的已存在祖先 → 应用目录兜底 */
    private fun freeSpaceProbe(): File {
        var probe: File? = outputDir()
        while (probe != null && !probe.exists()) probe = probe.parentFile
        return probe ?: ctx.getExternalFilesDir(null) ?: ctx.filesDir
    }

    /**
     * 录像前余量校验（``：可用 < 200MB 拒绝启动）。
     * @return null = 允许；非 null = 原因码 `LOW_STORAGE:可用MB`（UI 侧映射中文文案）
     */
    fun checkFreeSpace(): String? {
        val mb = freeSpaceMb()
        if (mb < WotaTiers.MIN_FREE_MB) {
            Log.i(TAG, "refuse record, free=${mb}MB need>=${WotaTiers.MIN_FREE_MB}MB")
            return "${RecordError.LOW_STORAGE}:$mb"
        }
        return null
    }

    /**
     * 插入 pending 记录；失败返回 null（调用方按 [RecordError.NO_OUTPUT] 处理）。
     *  [namePrefix] 非空时置于成片名前（处理过片的可辨前缀，见 [displayName]） */
    fun createPending(partIndex: Int, namePrefix: String = ""): Uri? {
        checkFreeSpace()?.let {
            Log.e(TAG, "createPending rejected: $it")
            return null
        }
        // 撞名两道保险：displayName 的序号进程内单调；序号回绕/进程重启撞上历史条目时，
        // 以 **provider 回查为准**换下一个序号重试（查询失败按没撞处理，不因一次探测失败拒录）。
        var name = displayName(namePrefix = namePrefix)
        var tries = 0
        while (tries < NAME_RETRIES && videoNameTaken(name)) {
            Log.i(TAG, "name taken part=$partIndex name=$name, next seq")
            name = displayName(namePrefix = namePrefix)
            tries++
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_MP4)
        }
        return try {
            // 选卷显式化：成片与 sidecar 必须落在**同一枚卷常量**（外部主卷）上，
            // entries/cursor 查询仍走 EXTERNAL_CONTENT_URI（同卷的聚合口径）。
            val uri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            if (uri == null) {
                Log.e(TAG, "insert returned null, part=$partIndex name=$name")
                null
            } else {
                // Provider 可能在撞名时自行改名。回查并记录是否改名，媒体行只记数字 ID。
                val actual = queryStr(uri, MediaStore.MediaColumns.DISPLAY_NAME)
                val id = mediaIdOf(uri)
                if (actual != null && actual != name) {
                    Log.w(TAG, "provider renamed part=$partIndex id=$id")
                } else {
                    Log.i(TAG, "pending part=$partIndex id=$id")
                }
                uri
            }
        } catch (e: Exception) {
            Log.e(TAG, "insert failed: ${e.message}")
            null
        }
    }

    /**
     * Provider 里本目录是否已有同名条目（pending 行同进程可见，历史成片也查得到）。
     * 查询失败按"没撞"处理——宁可让 provider 自己改名，也不因一次探测失败拒绝录制。
     */
    private fun videoNameTaken(name: String): Boolean = try {
        resolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
            arrayOf(name, "$RELATIVE_PATH/"),
            null
        )?.use { it.count > 0 } ?: false
    } catch (e: Exception) {
        Log.w(TAG, "name probe failed: ${e.message}")
        false
    }

    /** 写完清 pending 标志，相册立即可见（两段式的第二段，日志 "commit"） */
    fun commit(uri: Uri?): Boolean {
        if (uri == null) return false
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        return try {
            val n = resolver.update(uri, values, null, null)
            Log.i(TAG, "commit id=${mediaIdOf(uri)} rows=$n")
            n > 0
        } catch (e: Exception) {
            Log.e(TAG, "commit failed: ${e.message}")
            false
        }
    }

    /**
     * 补弧位次 sidecar 的 **MediaStore 兜底通道**（2026-10-26，反馈附A）。
     *
     * 为什么存在：sidecar（`.drops.json`）是共享 `Movies/WotaGeiCam/Camera/` 下的**非媒体文件**，
     * 直写 `java.io.File` 在 Android 11+ 的部分机型上被拒（dada / vivo 实测 `sidecar ok=false`，
     * WIKO 恰好放行——机型差异，不可依赖）。而视频**本体**刚刚经 MediaStore 成功 commit，
     * 这就是"本机 MediaStore 可写"的现成证明 ⇒ File 通道失败时 sidecar 走同一条。
     *
     * 走 [MediaStore.Files]（非媒体集合）+ 同一 [RELATIVE_PATH] + `application/json`，
     * 两段式（pending → 写 → commit）与成片一致。中途失败即删 pending 行，不留幽灵。
     *
     * @return 成功落库的 uri；失败 null（调用方保留 File 通道的失败日志与"归位"语义）
     */
    fun writeSidecar(displayName: String, bytes: ByteArray): Uri? = try {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
        }
        // 选卷与成片同源：Video 与 Files 都显式落在外部主卷（[MediaStore.VOLUME_EXTERNAL_PRIMARY]），
        // 与 [createPending] 的插入卷是同一枚常量——分卷设备上 Files 落到别的卷时，
        // ArcDropLog.readFrom 按成片路径拼出的 File 就找不到这份 sidecar（B04 选卷口径）。
        val uri = resolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
        if (uri == null) {
            Log.e(TAG, "sidecar insert returned null name=$displayName")
            null
        } else {
            runCatching {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("output stream 为空")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null, null
                )
                Log.i(TAG, "sidecar via MediaStore name=$displayName bytes=${bytes.size}")
                uri
            }.getOrElse {
                runCatching { resolver.delete(uri, null, null) } // 幽灵 pending 行不留
                Log.e(TAG, "sidecar write failed: ${it.message}")
                null
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "sidecar insert failed: ${e.message}")
        null
    }

    /** 失败/废片回收：删 pending 记录（content uri）或删真实文件（File sink） */
    fun discard(sink: OutputSink?) {
        if (sink == null) return
        try {
            when (sink) {
                is OutputSink.Pending -> {
                    SealMarker.clear(pathOf(sink))
                    val n = resolver.delete(sink.uri, null, null)
                    Log.i(TAG, "discard id=${mediaIdOf(sink.uri)} rows=$n")
                }
                is OutputSink.File -> {
                    SealMarker.clear(sink.f.absolutePath)
                    if (sink.f.exists() && !sink.f.delete()) Log.e(TAG, "discard file failed: ${sink.f.name}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "discard failed: ${e.message}")
        }
    }

    /** 产物大小：content uri 查 SIZE 列，File sink 直接 stat */
    fun sizeOf(sink: OutputSink?): Long = when (sink) {
        null -> 0L
        is OutputSink.Pending -> queryStr(sink.uri, MediaStore.MediaColumns.SIZE)?.toLongOrNull() ?: 0L
        is OutputSink.File -> if (sink.f.exists()) sink.f.length() else 0L
    }

    /**
     * 与 [sizeOf] 同一条读取路径，但**量不到回 -1L**（sink 为空 / 查询失败 / 值非数字）。
     *
     * 产出活性判定（`resolveOutputBytes` / `streamHealthVerdict`）必须能区分"provider 说不清"
     * 与"provider 说 0 字节"——前者是不可观测（不许当 0 判废，会误杀正常录制），后者才是真信号。
     * [sizeOf] 对两种情形都回 0，用在这里会把一次查询失败误译成"零字节"，故另开此名。
     */
    fun sizeOfOrUnknown(sink: OutputSink?): Long = when (sink) {
        null -> -1L
        is OutputSink.Pending -> queryStr(sink.uri, MediaStore.MediaColumns.SIZE)?.toLongOrNull() ?: -1L
        is OutputSink.File -> if (sink.f.exists()) sink.f.length() else -1L
    }

    /** 真实路径（只用于回看兜底与调试；pending 项可能查不到，返回 null 即可） */
    fun pathOf(sink: OutputSink?): String? = when (sink) {
        null -> null
        is OutputSink.File -> sink.f.absolutePath
        is OutputSink.Pending -> queryStr(sink.uri, MediaStore.MediaColumns.DATA)
    }

    private fun queryStr(uri: Uri, column: String): String? {
        var c: Cursor? = null
        return try {
            c = resolver.query(uri, arrayOf(column), null, null, null)
            if (c != null && c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        } catch (e: Exception) {
            Log.e(TAG, "query $column failed: ${e.message}")
            null
        } finally {
            c?.close()
        }
    }

    /**
     * 封一段：成功则清 IS_PENDING，废片则删记录，并回报本段元数据给引擎汇总。
     * @param keep false = 废片/失败（04 文件 §5.4）
     */
    fun seal(sink: OutputSink?, partIndex: Int, startMs: Long, durationMs: Long, keep: Boolean): VideoSegment {
        // 单次查询出两套口径：日志要能分辨「量不到」与「真 0 字节」，数据口径必须仍与 sizeOf 逐字等价
        //（恒等式 sizeOf(s) ≡ max(0, sizeOfOrUnknown(s))：两者同一条读取路径，只差失败回值 0/-1）。
        // 绝不把 -1 灌进 VideoSegment.bytes——那是数据路径（buildResult 求和、MrRecorder 汇总）都在消费的口径。
        val bytesUnknown = sizeOfOrUnknown(sink)
        val bytes = bytesUnknown.coerceAtLeast(0L)
        val path = pathOf(sink)
        val pending = sink as? OutputSink.Pending
        val committed = when {
            !keep -> true.also { discard(sink) }
            // File 输出不经 MediaStore，没有 IS_PENDING 可清，谈不上未登记
            pending == null -> true
            else -> {
                // 失败多半是 Provider 瞬时忙，立即重试一次；再失败只报不删——
                // 字节已经在盘上，这时候删记录就是把用户的成片丢掉
                val ok = commit(pending.uri) || commit(pending.uri)
                if (!ok) {
                    Log.e(TAG, "COMMIT_PENDING part=$partIndex id=${mediaIdOf(pending.uri)} 清 IS_PENDING 失败，相册可能看不到")
                }
                ok
            }
        }
        // 封口与发布分离（R08）：发布了就清标记；封口成功但发布失败才落标记，冷启救援据此
        // 只等 SealMarker.SEALED_RESCUE_MS（明确"已写好、只差发布"的行走快通道）。
        if (sealNeedsMarker(keep, pending != null, committed)) SealMarker.mark(path) else SealMarker.clear(path)
        Log.i(
            TAG,
            "seal part=$partIndex keep=$keep bytes=${if (bytesUnknown < 0) "量不到" else bytesUnknown} dur=${durationMs}ms " +
                "id=${mediaIdOf(pending?.uri)} committed=$committed"
        )
        return VideoSegment(pending?.uri, path, partIndex, bytes, startMs, durationMs, committed)
    }
}

/**
 * 输出目标适配：`content://` 前缀 → `openAssetFileDescriptor("rw")` 取 FileDescriptor；
 * 其余 → 真实路径字符串。MediaRecorder 与 MediaMuxer 共用这一条判据，引擎层不碰入库细节。
 */
class OutputTarget private constructor(
    val sink: OutputSink,
    val path: String?,
    val fileDescriptor: FileDescriptor?,
    private val held: Closeable?
) {
    /** MediaRecorder 可用 fd 或 path；两者至少有其一 */
    val usable: Boolean get() = fileDescriptor != null || path != null

    val uri: Uri? get() = (sink as? OutputSink.Pending)?.uri

    /**
     * 关输出句柄（MediaMuxer/MediaRecorder 释放之后再调）。
     *
     * 旧路径吞异常（收摊尽量不抛），**发布线程不许用这一版**：清 `IS_PENDING` 前必须确认
     * fd 真的关了；关闭失败 = 本段发布失败（[closeStrict] 抛出，由发布线程归入 FAILED）。
     */
    fun close() {
        try {
            closeStrict()
        } catch (e: Exception) {
            Log.i(TAG, "close output target: ${e.message}")
        }
    }

    /** 严格关闭：关闭失败向上抛（发布线程据此判 FAILED，绝不在未确认关闭的句柄上发布） */
    fun closeStrict() {
        held?.close()
    }

    companion object {
        /** 打不开返回 null（调用方按 [RecordError.NO_OUTPUT] 处理） */
        fun open(ctx: Context, sink: OutputSink): OutputTarget? = try {
            when (sink) {
                is OutputSink.Pending ->
                    if (sink.uri.scheme == SCHEME_CONTENT) {
                        val afd = ctx.contentResolver.openAssetFileDescriptor(sink.uri, "rw")
                        if (afd == null) {
                            Log.e(TAG, "openAssetFileDescriptor null: id=${mediaIdOf(sink.uri)}")
                            null
                        } else {
                            OutputTarget(sink, null, afd.fileDescriptor, afd)
                        }
                    } else {
                        val p = sink.uri.path
                        if (p == null) null else forPath(sink, File(p))
                    }
                is OutputSink.File -> forPath(sink, sink.f)
            }
        } catch (e: Exception) {
            Log.e(TAG, "open sink failed: ${e.message}")
            null
        }

        private fun forPath(sink: OutputSink, f: File): OutputTarget? {
            val parent = f.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                Log.e(TAG, "mkdirs failed: ${parent.path}")
                return null
            }
            return OutputTarget(sink, f.absolutePath, null, null)
        }
    }
}
