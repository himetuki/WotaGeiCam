package com.wotagei.cam.core

/**
 * CLCA-ASW L2 的交付侧选择（纯函数，2026-12-06）。
 *
 * 只决定"是否均匀落戳、用哪个步长"，不碰相机请求：
 * - 无音轨：标称步长（24.000/25.000），成片速度换精确帧率；
 * - 有音轨：探测到的实际帧长，**不压缩真实时长**，音画同步；
 * - 非满窗 / 无有效实际帧长：关闭，保持旧自适应口径。
 */
data class CadenceRetimeChoice(
    val enabled: Boolean,
    val stepNs: Long
) {
    companion object {
        val OFF = CadenceRetimeChoice(false, 0L)
    }
}

object CadenceRetime {
    fun choose(
        fullWindow: Boolean,
        hasAudio: Boolean,
        nominalStepNs: Long,
        actualStepNs: Long
    ): CadenceRetimeChoice {
        if (!fullWindow || nominalStepNs <= 0L) return CadenceRetimeChoice.OFF
        if (!hasAudio) return CadenceRetimeChoice(enabled = true, stepNs = 0L)
        // 有音轨只有实际帧长不小于标称（源慢/夹取）才均匀化；源更快或无决策时保持旧口径。
        return if (actualStepNs > 0L && actualStepNs >= nominalStepNs) {
            CadenceRetimeChoice(enabled = true, stepNs = actualStepNs)
        } else {
            CadenceRetimeChoice.OFF
        }
    }
}
