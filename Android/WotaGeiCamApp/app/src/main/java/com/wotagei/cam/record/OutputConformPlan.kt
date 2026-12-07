package com.wotagei.cam.record

/**
 * L5 输出 conform 的纯规划：把“真实速度、真实帧率约 23.77/24.7”的素材，
 * 按目标 24.000 或 23.976 生成**帧位次表**。
 *
 * 只规划“哪些输出位是真实帧、哪些位需要合成弧帧”，不生成像素、不改音频。
 * - 输出 PTS 用目标帧率的精确有理数步长，保持真实速度；
 * - 输出位按端点对齐重采样到源帧（首尾真实帧都用上），同一源帧被连续取到两次时，
 *   后一位标记 [ConformFrame.synthetic]（合成弧帧）；
 * - 目标帧率不高于源实测帧率时 [applicable] = false（降帧走 ArcRepair，不归 L5）。
 *
 * 背景拷贝 + 高光弧拟合由后续 GL 链路按 [synthetic] 标记填充；文件名“含合成弧帧”也读这里。
 */
data class ConformFrame(
    /** 输出位次（0 起） */
    val index: Int,
    /** 该位对应的源帧下标（背景拷贝源） */
    val sourceIndex: Int,
    /** 输出 PTS（µs，目标帧率精确有理步长） */
    val ptsUs: Long,
    /** true = 该位没有新的真实帧，是插在前后真实帧之间的合成弧帧 */
    val synthetic: Boolean
)

data class OutputConformPlan(
    val applicable: Boolean,
    val sourceFrames: Int,
    val targetFrames: Int,
    val syntheticFrames: Int,
    val targetNum: Int,
    val targetDen: Int,
    val frames: List<ConformFrame>,
    val reason: String
) {
    companion object {
        fun none(reason: String) = OutputConformPlan(
            applicable = false,
            sourceFrames = 0,
            targetFrames = 0,
            syntheticFrames = 0,
            targetNum = 0,
            targetDen = 1,
            frames = emptyList(),
            reason = reason
        )

        /**
         * @param sourceFrames 源真实帧数（>0）
         * @param srcNum/srcDen 源实测帧率有理数（如 2377/100 = 23.77）
         * @param targetNum/targetDen 目标帧率（24/1 或 24000/1001）
         */
        fun of(
            sourceFrames: Int,
            srcNum: Int,
            srcDen: Int,
            targetNum: Int,
            targetDen: Int
        ): OutputConformPlan {
            if (sourceFrames <= 0 || srcNum <= 0 || srcDen <= 0 || targetNum <= 0 || targetDen <= 0) {
                return none("invalid-rate")
            }
            // 目标低于源：这是降帧，交给 ArcRepair 的抽帧/补弧，不在这里造帧
            if (targetNum.toLong() * srcDen < srcNum.toLong() * targetDen) {
                return none("not-upsample")
            }
            // 源时长 = N * srcDen/srcNum 秒；目标帧数四舍五入，保持时长最接近
            val targetExactNum = sourceFrames.toLong() * targetNum * srcDen
            val targetExactDen = srcNum.toLong() * targetDen
            val targetFrames = ((targetExactNum + targetExactDen / 2) / targetExactDen)
                .coerceAtLeast(1L).toInt()
            val out = ArrayList<ConformFrame>(targetFrames)
            var prevSource = -1
            var synthetic = 0
            for (i in 0 until targetFrames) {
                // 输出位→源帧：按端点对齐的整数重采样，保证首尾真实帧都用上、中间源帧不漏；
                // 比按时间 floor 更诚实（floor 会跨过最后一帧并多造一枚合成帧）。
                val srcIndex = if (targetFrames <= 1) 0 else {
                    val num = i.toLong() * (sourceFrames - 1) + (targetFrames - 1) / 2
                    (num / (targetFrames - 1)).toInt().coerceIn(0, sourceFrames - 1)
                }
                val isSynthetic = i > 0 && srcIndex == prevSource
                if (isSynthetic) synthetic++
                val ptsUs = i.toLong() * 1_000_000L * targetDen / targetNum
                out += ConformFrame(i, srcIndex, ptsUs, isSynthetic)
                prevSource = srcIndex
            }
            return OutputConformPlan(
                applicable = true,
                sourceFrames = sourceFrames,
                targetFrames = targetFrames,
                syntheticFrames = synthetic,
                targetNum = targetNum,
                targetDen = targetDen,
                frames = out,
                reason = if (synthetic > 0) "conform" else "no-insert"
            )
        }

        /** 24.000 */
        fun at24(sourceFrames: Int, srcNum: Int, srcDen: Int) =
            of(sourceFrames, srcNum, srcDen, 24, 1)

        /** 23.976 = 24000/1001 */
        fun at23976(sourceFrames: Int, srcNum: Int, srcDen: Int) =
            of(sourceFrames, srcNum, srcDen, 24_000, 1_001)
    }
}
