package com.wotagei.cam.core

/**
 * CLCA-ASW 的 L0/L1 纯模型（2026-12-06，设计稿 `docs/research/R3-全窗24-25通用采集设计.md`）。
 *
 * 这层只回答两件事，不碰相机、不碰编码器、不做逐帧分配：
 * 1. **L0 能力边界**：给定某模式的 `SENSOR_FRAME_DURATION` 最小/最大值与读出开销，
 *    请求帧长应该落在哪（`max(最小帧长, 标称帧长)`，并夹进上下界）；
 * 2. **L1 节拍分类**：拿 [FrameCadence] 的探测摘要，把 HAL 行为分成
 *    精确 / 拉长 / 丢帧 / 未知，给出下一次请求的帧长、曝光、重整因子与物理填充率。
 *
 * 物理底线（见设计稿 §1）：滚动快门同一像素 `E + r ≤ T`，所以 `E/T = 1 − r/T < 1`；
 * 本模型不假装能到 1，只把 r 如实记进 [CadenceDecision.gapNs]，供 L3 决定焊不焊。
 *
 * 纯函数、无 Android 依赖、无逐帧调用；决策只在探测窗口/模式切换时算一次。
 */
enum class CadenceKind {
    /** 实测节拍与标称一致（Δ 在容差内，无空洞） */
    EXACT,

    /** HAL 把帧拉长了（实测中位数 > 标称；常见于满窗无读出余量） */
    STRETCHED,

    /** 探测窗口出现整帧空洞（HAL 按名义节奏走但追不上） */
    DROPPED,

    /** 没有样本，只能按能力边界给保守值 */
    UNKNOWN
}

/**
 * L0 能力：某分辨率/格式下 HAL 报出的帧长边界。
 *
 * @param minFrameDurationNs `getOutputMinFrameDuration`（HAL 会把它当请求下限）
 * @param maxFrameDurationNs `SENSOR_INFO_MAX_FRAME_DURATION`（或产品上限）
 * @param readoutNs 读出/复位开销；来自 `SENSOR_READOUT_TIMESTAMP` 时最准，未知传 null
 */
data class CadenceCaps(
    val minFrameDurationNs: Long,
    val maxFrameDurationNs: Long,
    val readoutNs: Long? = null
) {
    /** 读出开销；未知时用 [CadenceServo.DEFAULT_READOUT_NS]，负值归 0 */
    fun readoutOr(fallbackNs: Long): Long = (readoutNs ?: fallbackNs).coerceAtLeast(0L)
}

/**
 * L1 输出：下一次请求与交付侧要用的数。
 *
 * @param frameDurationNs 下一次请求的 `SENSOR_FRAME_DURATION`
 * @param exposureNs 下一次请求的 `SENSOR_EXPOSURE_TIME`（满窗 = 帧长 − 读出）
 * @param readoutNs 本次决策采用的读出开销
 * @param retimeFactor 交付侧时间轴重整因子 = 标称帧长 / 实际帧长；≈1 时归 1.0
 * @param physicalFill 物理填充率 = 曝光 / 帧长 = 1 − 读出/帧长（≤1）
 */
data class CadenceDecision(
    val kind: CadenceKind,
    val nominalFps: Int,
    val frameDurationNs: Long,
    val exposureNs: Long,
    val readoutNs: Long,
    val retimeFactor: Double,
    val physicalFill: Double,
    val reason: String
) {
    /** 每帧的读出缝（ns），供 L3 判断弧缝宽度 */
    val gapNs: Long get() = (frameDurationNs - exposureNs).coerceAtLeast(0L)

    /** 是否需要重整交付时间轴（帧长与标称不等） */
    val needsRetime: Boolean get() = retimeFactor != 1.0
}

/**
 * L1 纯函数集合。输入是探测摘要，不是逐帧样本；输出是下一次请求，不是每帧状态。
 */
object CadenceServo {

    /** 读不出 `SENSOR_READOUT_TIMESTAMP` 时的保守读出开销（0.5ms；Free 实测约 0.45ms） */
    const val DEFAULT_READOUT_NS = 500_000L

    /** 重整死区：|标称/实际 − 1| < 0.1% 视为不变速，避免 1.000x 的浮点抖动 */
    const val RETIME_EPSILON = 0.001

    /** 拉长判据：中位数 − 标称 > 标称 × 0.5%（24fps ≈ 208µs；正常抖动远小于它） */
    const val STRETCH_TOLERANCE_PERCENT = 0.5

    /** 标称帧长（ns）：24 → 41,666,666；25 → 40,000,000，与 [WotaTiers] 同一算式 */
    fun nominalPeriodNs(fps: Int): Long = WotaTiers.NS_PER_SECOND / fps.coerceAtLeast(1)

    /**
     * L0：请求帧长 = `max(最小帧长, 标称帧长)`，再夹进 [caps] 的上下界。
     * 这就是"永远不请求低于 HAL 下限"的唯一出处；低于下限的请求会被 HAL 夹回（高通 HAL 实测），
     * 或进入"名义节奏 + 丢帧"的临界区。
     */
    fun requestFrameDurationNs(caps: CadenceCaps, nominalFps: Int): Long {
        val nominal = nominalPeriodNs(nominalFps)
        val lo = caps.minFrameDurationNs.coerceAtLeast(1L)
        val hi = caps.maxFrameDurationNs.coerceAtLeast(lo)
        return maxOf(lo, nominal).coerceAtMost(hi)
    }

    /**
     * L1：探测摘要 → 下一次请求 + 交付参数。
     *
     * 分类顺序（先硬后软）：
     * 1. 有空洞 → [CadenceKind.DROPPED]，帧长退回该模式最小帧长；
     * 2. 中位数明显拉长，或能力下限本身就高于标称 → [CadenceKind.STRETCHED]，用实测/下限；
     * 3. Δ 在容差内且无空洞 → [CadenceKind.EXACT]，用标称；
     * 4. 没有样本 → [CadenceKind.UNKNOWN]，按 L0 的保守值。
     *
     * @param requestedExposureNs 调用方想用的曝光；null = 满窗（帧长 − 读出）。非满窗档
     *   （如 1/48）传入后会被夹到 `≤ 帧长 − 读出`，不会越窗。
     */
    fun decide(
        caps: CadenceCaps,
        nominalFps: Int,
        summary: CadenceSummary,
        requestedExposureNs: Long? = null
    ): CadenceDecision {
        val nominal = nominalPeriodNs(nominalFps)
        val lo = caps.minFrameDurationNs.coerceAtLeast(1L)
        val hi = caps.maxFrameDurationNs.coerceAtLeast(lo)
        val tolerance = (nominal * STRETCH_TOLERANCE_PERCENT / 100.0).toLong().coerceAtLeast(1L)
        val readout = caps.readoutOr(DEFAULT_READOUT_NS).coerceAtMost(hi)

        val kind = when {
            summary.samples <= 0 -> CadenceKind.UNKNOWN
            summary.holeCount > 0 -> CadenceKind.DROPPED
            summary.deltaNs > tolerance -> CadenceKind.STRETCHED
            lo > nominal + tolerance -> CadenceKind.STRETCHED
            else -> CadenceKind.EXACT
        }

        val rawFrame = when (kind) {
            CadenceKind.DROPPED -> lo
            CadenceKind.STRETCHED ->
                if (summary.samples > 0) summary.medianIntervalNs.coerceAtLeast(lo) else lo
            CadenceKind.EXACT -> nominal
            CadenceKind.UNKNOWN -> maxOf(lo, nominal)
        }
        val frame = rawFrame.coerceIn(lo, hi)
        val maxExposure = (frame - readout).coerceAtLeast(1L)
        val exposure = (requestedExposureNs ?: maxExposure).coerceIn(1L, maxExposure)

        val rawRetime = nominal.toDouble() / frame.toDouble()
        val retime = if (kotlin.math.abs(rawRetime - 1.0) < RETIME_EPSILON) 1.0 else rawRetime
        val fill = exposure.toDouble() / frame.toDouble()

        val reason = "kind=$kind nominal=${nominal}ns fd=${frame}ns et=${exposure}ns " +
            "r=${readout}ns delta=${summary.deltaNs}ns holes=${summary.holeCount} " +
            "samples=${summary.samples} retime=${"%.4f".format(retime)}"

        return CadenceDecision(
            kind = kind,
            nominalFps = nominalFps,
            frameDurationNs = frame,
            exposureNs = exposure,
            readoutNs = readout,
            retimeFactor = retime,
            physicalFill = fill,
            reason = reason
        )
    }
}

/**
 * L3 的纯阈值部分：读出缝在画面里有多宽，值不值得焊。
 *
 * `gapPx = 弧速(px/ms) × 缝(ns) / 1e6`；亚像素不焊（看不出来），超过上限不焊（会拉出假弧）。
 * 真正的焊是 GL 侧的事；这里只给"焊不焊、焊多宽"的判定，JVM 可测。
 */
object CadenceWeld {

    /** 小于半像素不焊：弧的采样本身就有半像素误差 */
    const val MIN_GAP_PX = 0.5

    /** 超过 10px 不焊：再拉就是造弧，不是补缝 */
    const val MAX_GAP_PX = 10.0

    /** 读出缝对应的弧长（px）；速度或缝为 0 时返回 0 */
    fun gapPx(arcSpeedPxPerMs: Double, gapNs: Long): Double {
        if (arcSpeedPxPerMs <= 0.0 || gapNs <= 0L) return 0.0
        return arcSpeedPxPerMs * gapNs.toDouble() / 1_000_000.0
    }

    /** 是否值得焊：落在 [MIN_GAP_PX, MAX_GAP_PX] 闭区间 */
    fun shouldWeld(arcSpeedPxPerMs: Double, gapNs: Long): Boolean {
        val px = gapPx(arcSpeedPxPerMs, gapNs)
        return px >= MIN_GAP_PX && px <= MAX_GAP_PX
    }

    /** 实际焊接宽度：夹进 [0, MAX_GAP_PX]；不焊时返回 0 */
    fun weldWidthPx(arcSpeedPxPerMs: Double, gapNs: Long): Double {
        if (!shouldWeld(arcSpeedPxPerMs, gapNs)) return 0.0
        return gapPx(arcSpeedPxPerMs, gapNs).coerceAtMost(MAX_GAP_PX)
    }
}
