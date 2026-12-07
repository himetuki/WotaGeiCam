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

    /** 首包墙钟（µs）；-1 = 尚未观测 */
    private var firstWallUs: Long = -1L

    /** 最近一次观测：墙钟包时间 - 采样钟应有 PTS（µs，正 = 墙钟落后于样本账） */
    var driftUs: Long = 0L
        private set

    /** 整段观测到的最大绝对漂移（µs），诊断用 */
    var maxAbsDriftUs: Long = 0L
        private set

    val anchored: Boolean get() = baseUs >= 0L

    /** 用首枚真实包的时间戳定绝对锚点；重复调用不覆盖（保持首锚） */
    fun anchor(firstPtsUs: Long) {
        if (baseUs < 0L) {
            baseUs = firstPtsUs.coerceAtLeast(0L)
            firstWallUs = baseUs
            driftUs = 0L
            maxAbsDriftUs = 0L
        }
    }

    /**
     * 用当前包的墙钟时间观测漂移：只记账，不改 [ptsUs]。
     *
     * 正常路径下音频线程按实时速度收包，墙钟与样本账只差首锚偏移；持续正漂移说明采集/入队
     * 落后于样本时间轴，持续负漂移说明样本账超前。缓冲区排队会引入固定延迟，所以只在
     * 超过调用方阈值时告警，不用单包结论去改 PTS。
     */
    fun observeWall(wallPtsUs: Long) {
        if (baseUs < 0L) return
        if (firstWallUs < 0L) firstWallUs = wallPtsUs
        driftUs = wallPtsUs - ptsUs()
        val abs = kotlin.math.abs(driftUs)
        if (abs > maxAbsDriftUs) maxAbsDriftUs = abs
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
