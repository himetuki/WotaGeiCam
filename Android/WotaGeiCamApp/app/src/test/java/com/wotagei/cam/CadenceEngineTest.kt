package com.wotagei.cam

import com.wotagei.cam.core.ArcConvertMode
import com.wotagei.cam.record.EngineKind
import com.wotagei.cam.record.RecordProfile
import com.wotagei.cam.record.Recorders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 满窗快门组的引擎选型（2026-12-02 架构升级）。
 *
 * 产品口径：`1/24@24` 与 `1/25@25` 这两组曝光占满整帧，成片是否逐帧均匀完全取决于交付侧——
 * 自研管线有帧账、能设编码器实时档（防反压）；MediaRecorder 两样都没有。因此满窗组期望走
 * Codec，只有「这台机器连 Surface 编码器都没有」这个能力事实才允许回退 MR。
 *
 * 这组用例钉的是**选型真值表**，不是实现细节：能力参数显式传入，不在 JVM 里碰 MediaCodecList。
 */
class CadenceEngineTest {

    /** 最小可用 profile：只动本组关心的四个开关，其余给合法默认 */
    private fun profile(
        fps: Int,
        fullWindow: Boolean = false,
        captureAudio: Boolean = false,
        convert: ArcConvertMode? = null
    ): RecordProfile = RecordProfile(
        width = 1920,
        height = 1080,
        fps = fps,
        captureRate = fps.toFloat(),
        bitrate = 0,
        codec = RecordProfile.CODEC_H264,
        sampleRate = 48_000,
        audioEnabled = false,
        orientationHint = 0,
        mirrored = false,
        useGpu = true,
        arcConvert = convert,
        captureAudio = captureAudio,
        fullWindowCadence = fullWindow
    )

    @Test
    fun `满窗组默认期望自研管线_24与25都一样`() {
        assertTrue("1/24@24 必须由自研管线掌握节奏", Recorders.useCodecEngine(profile(24, fullWindow = true)))
        assertTrue("1/25@25 同理", Recorders.useCodecEngine(profile(25, fullWindow = true)))
        assertFalse(
            "满窗不是 Codec 独有能力：能力不足时应允许回退",
            Recorders.requiresCodecEngine(profile(24, fullWindow = true))
        )
    }

    @Test
    fun `能力可用时满窗组选Codec`() {
        assertEquals(
            EngineKind.CODEC,
            Recorders.chooseEngine(profile(24, fullWindow = true), codecSupported = true)
        )
        assertEquals(
            EngineKind.CODEC,
            Recorders.chooseEngine(profile(25, fullWindow = true), codecSupported = true)
        )
    }

    @Test
    fun `没有Surface编码器时满窗组回退MR_不许录不出来`() {
        assertEquals(
            EngineKind.MR,
            Recorders.chooseEngine(profile(24, fullWindow = true), codecSupported = false)
        )
        // 能力探测为真也不许把普通档拉进 Codec：选型只认 fullWindow/独有能力两条
        assertEquals(EngineKind.MR, Recorders.chooseEngine(profile(30), codecSupported = true))
        assertEquals(
            "24fps 但快门不满窗（如 1/50）不属于本组，维持 MR",
            EngineKind.MR,
            Recorders.chooseEngine(profile(24), codecSupported = true)
        )
    }

    @Test
    fun `Codec独有能力能力不足也不回退`() {
        // 回退后功能本身就不成立：让 prepare 按既有原因码失败，比静默降级诚实
        assertEquals(
            "内录双轨回退 MR 等于直接丢一条音轨",
            EngineKind.CODEC,
            Recorders.chooseEngine(profile(24, captureAudio = true), codecSupported = false)
        )
        assertEquals(
            "抽帧补弧回退 MR 等于不抽帧",
            EngineKind.CODEC,
            Recorders.chooseEngine(
                profile(24, convert = ArcConvertMode.MEND), codecSupported = false
            )
        )
        assertEquals(
            "高速档回退 MR 等于撑不住",
            EngineKind.CODEC,
            Recorders.chooseEngine(profile(120), codecSupported = false)
        )
    }

    @Test
    fun `满窗叠加独有能力时仍按不回退处理`() {
        assertEquals(
            EngineKind.CODEC,
            Recorders.chooseEngine(
                profile(24, fullWindow = true, captureAudio = true), codecSupported = false
            )
        )
    }
}
