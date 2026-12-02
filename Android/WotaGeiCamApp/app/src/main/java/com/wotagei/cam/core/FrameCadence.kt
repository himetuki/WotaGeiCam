package com.wotagei.cam.core

/**
 * 探测窗口的帧节奏摘要（2026-12-02，观测用）。
 *
 * 为什么要它：[ExposureCorrection.probeDeltaNs] 只回答「典型拉长了多少」（中位数），
 * **看不见偶发整帧丢失**——24fps 窗口 32 个间隔里丢 3 帧，中位数仍是 41.67ms、Δ 仍是 0，
 * 而用户看到的就是三次顿一下。2026-12-02 小米 24129PN74C 的结论正是这样被证实又被推翻的：
 * 满窗 0 空洞 / 39.58ms 有 7~8 个空洞，两者中位数都健康。
 *
 * 因此探测在落 Δ 的同时多记三件事：**空洞拍数、最长间隔、样本数**。这三项只进日志，不参与
 * 纠偏决策（决策仍只看 Δ，见 [ExposureCorrection.autoMarginNs]）——但它们是「这台机器满窗
 * 到底丢不丢帧」的唯一手上证据：探测请求本身就是等号（满窗），窗口里出现 83.3ms 间隔，
 * 就是该机满窗在丢整帧。
 *
 * 空洞判据取 **帧周期 × 1.5**：24fps ⇒ ≥62.5ms。真实丢帧间隔是 2×41.67=83.3ms，两倍余量
 * 之上；正常抖动（±1ms 级）离 62.5ms 极远，不会被误计。
 */
data class CadenceSummary(
    /** 参与统计的帧间隔数 */
    val samples: Int,
    /** 帧间隔中位数（偶数样本取中间两数平均） */
    val medianIntervalNs: Long,
    /** 中位数 − 请求帧周期，负值归 0（「没拉长」不是「负拉长」） */
    val deltaNs: Long,
    /** 达到空洞判据的间隔数（≥ 帧周期 × 1.5） */
    val holeCount: Int,
    /** 最长帧间隔（无样本时为 0） */
    val maxIntervalNs: Long
) {
    /** 空洞占样本比例（无样本时 0，不返回 NaN） */
    val holeRatio: Float
        get() = if (samples <= 0) 0f else holeCount.toFloat() / samples.toFloat()

    /** 一行诊断摘要（只含数值，不含机型/用户信息） */
    fun describe(): String =
        "samples=$samples Δ=${deltaNs}ns(${"%.2f".format(deltaNs / 1_000_000.0)}ms)" +
            " holes=$holeCount max=${"%.1f".format(maxIntervalNs / 1_000_000.0)}ms"
}

/** 纯函数：帧间隔样本 → [CadenceSummary]（JVM 全测，引擎只负责采与记） */
object FrameCadence {

    /** 空洞判据：间隔 ≥ 帧周期 × 150%（余量 50% 只为躲抖动，真实丢帧是 200%） */
    const val HOLE_FACTOR_PERCENT = 150L

    /** 空洞阈值（ns）：24fps ⇒ 62,499,999 + 1 = 62,500,000ns */
    fun holeThresholdNs(periodNs: Long): Long = periodNs * HOLE_FACTOR_PERCENT / 100

    /**
     * 一次算全：中位数 / Δ / 空洞 / 最长间隔。
     * 样本为空时返回全 0（不含 NaN、不抛异常——探测提前退出是常态）。
     */
    fun summarize(intervalsNs: List<Long>, periodNs: Long): CadenceSummary {
        if (intervalsNs.isEmpty()) return CadenceSummary(0, 0L, 0L, 0, 0L)
        val sorted = intervalsNs.sorted()
        val mid = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2]
        } else {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2L
        }
        val threshold = holeThresholdNs(periodNs)
        return CadenceSummary(
            samples = sorted.size,
            medianIntervalNs = mid,
            deltaNs = (mid - periodNs).coerceAtLeast(0L),
            holeCount = sorted.count { it >= threshold },
            maxIntervalNs = sorted.last()
        )
    }
}
