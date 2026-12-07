package com.wotagei.cam.record

/**
 * 被抽帧并入后保留帧时的取亮口径（2026-12-07 用户定版）。
 *
 * - [SELECT]：默认 MEND。只有块内最大亮度差 `> deadband` 才整块取被抽帧；死区吸收暗场噪声。
 * - [MAX]：Max 变亮。死区强制为 0，只要后帧块更亮就整块取被抽帧；不做逐通道 `max()`，
 *   避免把两帧的 Y/U/V 拼成不存在的颜色（项目既有“不造色”约束）。
 *
 * 两种口径都只搬**整像素/整块**，不叠加、不 Screen、不乘。真正逐通道取大会造色，已拒绝。
 */
enum class ArcMergeMode {
    SELECT,
    MAX;

    /** 该模式实际下发给 CPU/GL 的差分死区；Max 恒 0（但仍保留“严格更亮”判据） */
    fun effectiveDeadband(base: Int): Int = when (this) {
        SELECT -> base
        MAX -> 0
    }
}
