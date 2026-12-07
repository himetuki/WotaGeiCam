package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * plan36 §10 的线程优先级核对：音频采集/编码链不能与 GL 抢同一档，
 * 编码泵线程也不能再被提回 AUDIO 档（2026-10-09 的降级决策）。
 */
class ThreadPriorityGuardTest {

    @Test
    fun `音频与GL与编码泵各用各的优先级`() {
        val audio = KotlinSourceScan.mainSourceText("record/AudioFeeder.kt")
        assertTrue("音频采集线程必须提 AUDIO 档", audio.contains("THREAD_PRIORITY_AUDIO"))

        val gl = KotlinSourceScan.mainSourceText("camera/GlRenderEngine.kt")
        assertTrue(
            "GL 渲染线程必须 URGENT_DISPLAY",
            gl.contains("HandlerThread(\"WotaGlRender\", Process.THREAD_PRIORITY_URGENT_DISPLAY)")
        )

        val recorder = KotlinSourceScan.mainSourceText("record/CodecRecorder.kt")
        assertTrue(
            "编码泵保持 DEFAULT，不得提回 AUDIO",
            recorder.contains("THREAD_PRIORITY_DEFAULT") &&
                !recorder.contains("setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)")
        )
    }
}
