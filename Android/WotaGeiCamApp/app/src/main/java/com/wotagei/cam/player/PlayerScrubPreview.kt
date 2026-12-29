package com.wotagei.cam.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.unit.IntOffset
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 内置播放器进度条上滑逐帧精调的展示模式决策（纯函数，JVM 可直接单测）。 */
internal fun shouldShowFramePreviewPopup(frameScrubActive: Boolean, popupEnabled: Boolean): Boolean =
    frameScrubActive && popupEnabled

/** 关闭「预览小窗」时，由主播放器视频画面直接实时寻帧预览，不弹出缩略小窗。 */
internal fun shouldLiveSeekMainVideo(frameScrubActive: Boolean, popupEnabled: Boolean): Boolean =
    frameScrubActive && !popupEnabled

/** 帧步进拖动模式下进度点周围的单颗极微小蓝色星闪/荧光点（相对进度点中心的 dp 偏移与外观）。 */
internal data class ThumbSparkle(
    val dxDp: Float,
    val dyDp: Float,
    val radiusDp: Float,
    val alpha: Float,
    val isStar: Boolean,
    val tintTier: Int
)

/**
 * 计算帧步进拖动模式下进度点周围的 6 颗极微小蓝色星闪/荧光微尘位置与呼吸亮度。
 *
 * 粒子严格控制在 ±12.5dp 内，确保极小精致、不溢出 46dp 进度卡胶囊，也不影响画面观感。
 */
internal fun computeFrameScrubSparkles(phase: Float): List<ThumbSparkle> {
    val p = ((phase % 1f) + 1f) % 1f
    val twoPi = (2.0 * PI).toFloat()
    val baseX = floatArrayOf(-11.5f, 10.8f, 12.0f, -10.0f, -4.8f, 5.6f)
    val baseY = floatArrayOf(-7.8f, -6.2f, 6.6f, 6.8f, -11.6f, 11.2f)
    val ampX = floatArrayOf(0.8f, 0.7f, 0.7f, 0.6f, 0.5f, 0.5f)
    val ampY = floatArrayOf(0.9f, 0.7f, 0.6f, 0.6f, 0.7f, 0.6f)
    val baseR = floatArrayOf(2.7f, 2.35f, 2.10f, 1.05f, 0.90f, 0.85f)
    val isStar = booleanArrayOf(true, true, true, false, false, false)
    val tintTier = intArrayOf(0, 1, 2, 1, 0, 2)
    val offsets = floatArrayOf(0.00f, 0.21f, 0.47f, 0.63f, 0.79f, 0.91f)
    return List(6) { i ->
        val angle = twoPi * (p + offsets[i] + i * 0.13f)
        val pulse = (0.5f + 0.5f * sin(angle)).coerceIn(0f, 1f)
        val dx = baseX[i] + ampX[i] * sin(angle + 0.6f)
        val dy = baseY[i] + ampY[i] * cos(angle)
        val radius = baseR[i] * (0.85f + 0.15f * pulse)
        val alpha = (0.28f + 0.70f * pulse).coerceIn(0f, 1f)
        ThumbSparkle(
            dxDp = dx,
            dyDp = dy,
            radiusDp = radius,
            alpha = alpha,
            isStar = isStar[i],
            tintTier = tintTier[i]
        )
    }
}

/** 普通播放或普通拖动时，进度点上方微型上移提示的视觉参数。 */
internal data class UpwardHintState(
    val visible: Boolean,
    val primaryOffsetDp: Float,
    val primaryAlpha: Float,
    val secondaryVisible: Boolean,
    val secondaryOffsetDp: Float,
    val secondaryAlpha: Float,
    val blueBlend: Float,
    val tetherHeightDp: Float
)

/**
 * 计算普通播放态与普通拖动进度条态在进度点正上方的微型上移提示状态。
 * - 对比播放页（supportsFrameScrub=false）或已进入帧步进模式时隐藏；
 * - 普通播放态：静态克制单人字（不占缩放，不影响操作）；
 * - 普通拖动态：柔和双层上浮人字并随手指微抬过渡淡蓝与细光丝。
 */
internal fun computeUpwardScrubHint(
    supportsFrameScrub: Boolean,
    dragging: Boolean,
    frameScrubbing: Boolean,
    liftProgress: Float,
    phase: Float
): UpwardHintState {
    if (!supportsFrameScrub || frameScrubbing) {
        return UpwardHintState(
            visible = false,
            primaryOffsetDp = 0f,
            primaryAlpha = 0f,
            secondaryVisible = false,
            secondaryOffsetDp = 0f,
            secondaryAlpha = 0f,
            blueBlend = 0f,
            tetherHeightDp = 0f
        )
    }
    if (!dragging) {
        return UpwardHintState(
            visible = true,
            primaryOffsetDp = 4.3f,
            primaryAlpha = 0.42f,
            secondaryVisible = false,
            secondaryOffsetDp = 0f,
            secondaryAlpha = 0f,
            blueBlend = 0f,
            tetherHeightDp = 0f
        )
    }
    val lift = liftProgress.coerceIn(0f, 1f)
    val p = ((phase % 1f) + 1f) % 1f
    val primaryOffset = 3.8f + lift * 1.4f
    val primaryAlpha = (0.58f + 0.34f * lift).coerceIn(0f, 1f)
    val secondaryOffset = primaryOffset + 1.6f + p * 4.4f
    val secondaryAlpha = (sin(p.toDouble() * PI).toFloat() * (0.52f + 0.38f * lift)).coerceIn(0f, 1f)
    val blueBlend = (lift * 1.15f).coerceIn(0f, 1f)
    val tetherHeight = if (lift > 0.12f) ((lift - 0.12f) / 0.88f) * 4.0f else 0f
    return UpwardHintState(
        visible = true,
        primaryOffsetDp = primaryOffset,
        primaryAlpha = primaryAlpha,
        secondaryVisible = true,
        secondaryOffsetDp = secondaryOffset,
        secondaryAlpha = secondaryAlpha,
        blueBlend = blueBlend,
        tetherHeightDp = tetherHeight
    )
}

/** 将毫秒与帧率格式化为逐帧时间码 `MM:SS.FF`（供小窗与无小窗底栏共用）。 */
internal fun formatScrubTimecode(timeMs: Long, fps: Float): String {
    val safeMs = timeMs.coerceAtLeast(0L)
    val safeFps = fps.coerceIn(12f, 120f)
    val frameIndex = ((safeMs / 1000.0) * safeFps).roundToInt().coerceAtLeast(0)
    val frameInSec = frameIndex % safeFps.roundToInt().coerceAtLeast(1)
    val totalSec = safeMs / 1000L
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}.${frameInSec.toString().padStart(2, '0')}"
}

/**
 * 进度条上滑逐帧精调的预览浮窗精确跟手位置计算（纯函数，JVM 可直接单测）。
 *
 * 与旧实现「拿 WotaSeekBar 局部比例去乘全屏宽」不同，本函数直接吃**窗口坐标系下的真实手指像素**
 * `[pointerWindowX, pointerWindowY]` 与浮窗容器在窗口中的位置 `[overlayWindowLeftX, overlayWindowTopY]`，
 * 将预览框水平中心 1:1 锁在手指正上方（仅在左右安全边界夹紧），纵向稳在底栏上方并在手指继续上滑时
 * 自动留出指尖避让净空，避免手指遮住预览画面。
 */
internal fun computeFramePreviewOffset(
    pointerWindowX: Float,
    pointerWindowY: Float,
    overlayWindowLeftX: Float,
    overlayWindowTopY: Float,
    overlayWidthPx: Int,
    overlayHeightPx: Int,
    cardWidthPx: Int,
    cardHeightPx: Int,
    baseBottomPx: Int,
    fingerClearancePx: Int,
    leftSafeMarginPx: Int,
    rightSafeMarginPx: Int,
    topSafeMarginPx: Int
): IntOffset {
    if (overlayWidthPx <= 0 || overlayHeightPx <= 0) {
        return IntOffset(leftSafeMarginPx, topSafeMarginPx)
    }
    val localX = pointerWindowX - overlayWindowLeftX
    val minLeft = leftSafeMarginPx
    val maxLeft = (overlayWidthPx - cardWidthPx - rightSafeMarginPx).coerceAtLeast(minLeft)
    val leftPx = (localX - cardWidthPx / 2f).roundToInt().coerceIn(minLeft, maxLeft)

    val localY = pointerWindowY - overlayWindowTopY
    val fingerFromBottom = (overlayHeightPx - localY).roundToInt()
    val desiredBottom = maxOf(baseBottomPx, fingerFromBottom + fingerClearancePx)
    val maxBottom = (overlayHeightPx - cardHeightPx - topSafeMarginPx).coerceAtLeast(baseBottomPx)
    val clampedBottom = desiredBottom.coerceIn(baseBottomPx, maxBottom)
    val topPx = (overlayHeightPx - clampedBottom - cardHeightPx).coerceAtLeast(topSafeMarginPx)
    return IntOffset(leftPx, topPx)
}

/**
 * 最新值合并（Conflated Latest-Only）串行帧解码调度器（纯 Kotlin，JVM 可单测）。
 *
 * 解决此前 `LaunchedEffect(frameScrubMs)` 导致的「取消风暴 + 并发调用非线程安全 MediaMetadataRetriever」：
 * - 任何时刻至多只有 **1** 次 `decode` 在运行（严格串行）；
 * - 解码期间新到来的时间戳只覆盖 `pendingMs`，**绝不取消**正在进行的单帧解码，保证首帧与连续帧稳定出图；
 * - 一帧解完后若期间有更新的时间戳到达，立即无缝续解最新目标，天然自适应设备解码速率。
 */
internal class LatestFrameScheduler<T>(
    private val decode: suspend (Long) -> T?,
    private val onResult: (targetMs: Long, frame: T) -> Unit
) {
    private val pendingMs = AtomicLong(NO_REQUEST)
    private val active = AtomicBoolean(false)
    private val wake = Channel<Unit>(Channel.CONFLATED)

    fun start(scope: CoroutineScope): Job {
        active.set(true)
        return scope.launch {
            var lastDecodedMs = NO_REQUEST
            while (isActive && active.get()) {
                val target = pendingMs.get()
                if (target == NO_REQUEST || target == lastDecodedMs) {
                    wake.receiveCatching().getOrNull() ?: break
                    continue
                }
                val frame = runCatching { decode(target) }.getOrNull()
                lastDecodedMs = target
                if (frame != null && active.get()) {
                    onResult(target, frame)
                }
            }
        }
    }

    fun request(timeMs: Long) {
        pendingMs.set(timeMs.coerceAtLeast(0L))
        wake.trySend(Unit)
    }

    fun stop() {
        active.set(false)
        pendingMs.set(NO_REQUEST)
        wake.trySend(Unit)
    }

    companion object {
        private const val NO_REQUEST = Long.MIN_VALUE
    }
}

/**
 * 专属于单条视频的串行缩略帧解码器：
 * - 在独立单线程上延迟打开、解码并释放 `MediaMetadataRetriever`，彻底规避主线程同步 IPC 与多线程竞态；
 * - 打开数据源支持 `setDataSource(context, uri)` → `ParcelFileDescriptor` 双路径兜底；
 * - 帧提取支持 `OPTION_CLOSEST` 缩放 → `OPTION_CLOSEST` 原图缩放 → `OPTION_CLOSEST_SYNC` 回退链，
 *   并在 API 26+ 将 `Bitmap.Config.HARDWARE` 转为软件 `ARGB_8888`，彻底杜绝 Compose 渲染黑屏。
 */
internal class ScrubFrameDecoder(
    private val context: Context,
    private val uri: Uri
) {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "WotaScrubFrame").apply { isDaemon = true }
    }
    val dispatcher = executor.asCoroutineDispatcher()

    private var retriever: MediaMetadataRetriever? = null
    private var pfd: ParcelFileDescriptor? = null
    private var closed = false

    /** 仅允许在 [dispatcher] 单线程上调用。 */
    fun decodeAtMs(targetMs: Long): Bitmap? {
        if (closed) return null
        val r = ensureRetriever() ?: return null
        val targetUs = targetMs.coerceAtLeast(0L) * 1000L
        val raw = extractWithFallback(r, targetUs) ?: run {
            // 某些硬件解码器在流异常后需要重建一次实例再尝试关键帧兜底
            releaseRetrieverLocked()
            val retry = ensureRetriever() ?: return null
            extractSyncOnly(retry, targetUs)
        } ?: return null
        return ensureSoftwareScaled(raw)
    }

    fun closeAsync() {
        if (closed) return
        closed = true
        runCatching {
            executor.execute {
                releaseRetrieverLocked()
                executor.shutdown()
            }
        }
    }

    private fun ensureRetriever(): MediaMetadataRetriever? {
        retriever?.let { return it }
        val r = MediaMetadataRetriever()
        val openedByUri = runCatching {
            r.setDataSource(context, uri)
            true
        }.getOrDefault(false)
        if (openedByUri) {
            retriever = r
            return r
        }
        val openedByFd = runCatching {
            val fd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching false
            pfd = fd
            r.setDataSource(fd.fileDescriptor)
            true
        }.getOrDefault(false)
        if (openedByFd) {
            retriever = r
            return r
        }
        runCatching { r.release() }
        runCatching { pfd?.close() }
        pfd = null
        return null
    }

    private fun extractWithFallback(r: MediaMetadataRetriever, targetUs: Long): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                r.getScaledFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST, PREVIEW_MAX_W, PREVIEW_MAX_H)
            }.getOrNull()?.let { return it }
        }
        runCatching {
            r.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST)
        }.getOrNull()?.let { return it }
        return extractSyncOnly(r, targetUs)
    }

    private fun extractSyncOnly(r: MediaMetadataRetriever, targetUs: Long): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                r.getScaledFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, PREVIEW_MAX_W, PREVIEW_MAX_H)
            }.getOrNull()?.let { return it }
        }
        return runCatching {
            r.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull()
    }

    private fun ensureSoftwareScaled(src: Bitmap): Bitmap {
        val soft = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false)?.also { src.recycle() } ?: src
        } else {
            src
        }
        val w = soft.width
        val h = soft.height
        if (w <= PREVIEW_MAX_W && h <= PREVIEW_MAX_H) return soft
        val scale = minOf(PREVIEW_MAX_W.toFloat() / w, PREVIEW_MAX_H.toFloat() / h)
        val nw = (w * scale).roundToInt().coerceAtLeast(1)
        val nh = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(soft, nw, nh, true).also {
            if (it !== soft) soft.recycle()
        }
    }

    private fun releaseRetrieverLocked() {
        runCatching { retriever?.release() }
        retriever = null
        runCatching { pfd?.close() }
        pfd = null
    }

    companion object {
        private const val PREVIEW_MAX_W = 360
        private const val PREVIEW_MAX_H = 202
    }
}
