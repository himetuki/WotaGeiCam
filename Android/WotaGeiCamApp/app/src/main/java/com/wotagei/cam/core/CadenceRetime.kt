package com.wotagei.cam.core

/**
 * CLCA-ASW L2 的交付侧选择（纯函数，2026-12-07 真实速度定版）。
 *
 * 只决定"是否均匀落戳、用哪个步长"，不碰相机请求：
 * - 满窗且有有效实际帧长：按实际帧长均匀落戳，**不压缩真实时长**；
 * - 无有效实际帧长：关闭，保持旧自适应口径；
 * - 非满窗：关闭。
 *
 * 2026-12-07 用户裁决：去掉 NOMINAL。任何档位都不再用标称步长改写时间轴，
 * 有音轨/无音轨同一口径；真实速度优先，文件实际帧率随传感器。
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
        actualStepNs: Long
    ): CadenceRetimeChoice {
        if (!fullWindow || actualStepNs <= 0L) return CadenceRetimeChoice.OFF
        return CadenceRetimeChoice(enabled = true, stepNs = actualStepNs)
    }
}
