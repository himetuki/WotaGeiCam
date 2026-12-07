package com.wotagei.cam.record

/**
 * 音频 PTS 的**采样计数时钟**（2026-12-07 音画同步常态）。
 *
 * 旧口径把每个 PCM 包的 `System.nanoTime()` 直接写进编码器：音频线程/系统调度一抖，包戳就抖，
 * 成片里表现为“有音轨时画面节奏被带乱”。音频的真实时间轴只由**入队样本数**决定，墙钟只用于
 * 给首包定一次绝对锚点；此后每包 PTS = 锚点 + 已入队帧数 × 1e6/sampleRate。
 *
 * - 只做整数 µs 换算，尾差 < 1µs；不累积浮点、不按包戳重排。
 * - [advance] 只应在 `queueInputBuffer` **成功之后**调用：入队失败/缓冲区没空位时包会 held，
 *   计数不能提前走，否则下一包 PTS 会跳。
 * - 非整帧字节（截断/异常短读）保留在 [leftoverBytes]，不丢时间；下一次入队再凑整帧。
 * - 每条 lane 各一枚（环境/内录各自独立锚点），互不串扰。
 */
class AudioPtsClock(
    val sampleRate: Int,
    val channels: Int
) {
    private val frameBytes: Int = (channels * 2).coerceAtLeast(1)

    /** 首包绝对锚点（µs）；-1 = 尚未锚定 */
    private var baseUs: Long = -1L

    /** 已成功入队的完整采样帧数 */
    private var queuedFrames: Long = 0L

    /** 不足一帧的余字节 */
    private var leftoverBytes: Long = 0L

    val anchored: Boolean get() = baseUs >= 0L

    /** 用首枚真实包的时间戳定绝对锚点；重复调用不覆盖（保持首锚） */
    fun anchor(firstPtsUs: Long) {
        if (baseUs < 0L) baseUs = firstPtsUs.coerceAtLeast(0L)
    }

    /** 下一包应写入的 PTS（µs）；首包即锚点。未锚定调用返回 0，调用方应先 [anchor]。 */
    fun ptsUs(): Long {
        if (baseUs < 0L || sampleRate <= 0) return 0L
        return baseUs + queuedFrames * 1_000_000L / sampleRate
    }

    /** 成功入队 [byteCount] 字节后推进采样计数；返回本次新增的完整帧数（诊断用） */
    fun advance(byteCount: Int): Long {
        if (byteCount <= 0) return 0L
        val total = leftoverBytes + byteCount
        val frames = total / frameBytes
        leftoverBytes = total % frameBytes
        queuedFrames += frames
        return frames
    }
}
