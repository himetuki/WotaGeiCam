package com.wotagei.cam

import com.wotagei.cam.core.RenderMode
import com.wotagei.cam.source.KotlinSourceScan
import com.wotagei.cam.ui.ParamsPersist
import com.wotagei.cam.ui.SurfaceViewHealthGuard
import com.wotagei.cam.ui.WotaSettings
import com.wotagei.cam.ui.resolveUseSurfaceViewDirect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SurfaceView GPU 硬件直出开关、策略矩阵、运行时自动降级守卫与源码接线守卫。
 */
class SurfaceViewDirectGuardTest {

    private val maskedSettings by lazy { KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("ui/SettingsScreen.kt")) }
    private val maskedScreen by lazy { KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("ui/CameraScreen.kt")) }
    private val maskedSurface by lazy { KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("ui/widget/CameraSurface.kt")) }
    private val maskedGl by lazy { KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("camera/GlRenderEngine.kt")) }

    @Test
    fun `SurfaceView直出开关默认开启且可关闭读回_且不入参数持久化白名单`() {
        assertEquals("surface_view_direct", WotaSettings.KEY_SURFACE_VIEW_DIRECT)
        val prefs = FakePrefs()
        assertTrue("缺键时 SurfaceView 直出必须默认开启", WotaSettings.surfaceViewDirect(prefs))
        WotaSettings.setSurfaceViewDirect(prefs, false)
        assertFalse("写入 false 后必须读回 false", WotaSettings.surfaceViewDirect(prefs))
        WotaSettings.setSurfaceViewDirect(prefs, true)
        assertTrue("写入 true 后必须读回 true", WotaSettings.surfaceViewDirect(prefs))
        assertFalse(
            "SurfaceView 直出开关为运行期偏好（且含自动降级态），有意不加入 ParamsPersist.KEYS",
            ParamsPersist.KEYS.contains(WotaSettings.KEY_SURFACE_VIEW_DIRECT)
        )
    }

    @Test
    fun `SurfaceView直出策略矩阵_仅GPU_开_非分屏且未降级时启用`() {
        assertTrue(
            "GPU + 开关开 + 非分屏 + 未降级 ⇒ 启用 SurfaceView 直出",
            resolveUseSurfaceViewDirect(
                renderMode = RenderMode.GPU,
                userEnabled = true,
                splitOn = false,
                splitProgress = 0f,
                degradedToTextureView = false
            )
        )
        assertFalse(
            "用户关闭开关 ⇒ 回 TextureView",
            resolveUseSurfaceViewDirect(RenderMode.GPU, userEnabled = false, splitOn = false, splitProgress = 0f, degradedToTextureView = false)
        )
        assertFalse(
            "DIRECT 模式依赖 TextureView.setTransform，始终不走 SurfaceView",
            resolveUseSurfaceViewDirect(RenderMode.DIRECT, userEnabled = true, splitOn = false, splitProgress = 0f, degradedToTextureView = false)
        )
        assertFalse(
            "分屏开启中 ⇒ 回 TextureView（SurfaceView 不跟随外层 graphicsLayer 缩放平移）",
            resolveUseSurfaceViewDirect(RenderMode.GPU, userEnabled = true, splitOn = true, splitProgress = 0f, degradedToTextureView = false)
        )
        assertFalse(
            "分屏动画进行中（splitProgress >= 0.001）⇒ 回 TextureView",
            resolveUseSurfaceViewDirect(RenderMode.GPU, userEnabled = true, splitOn = false, splitProgress = 0.2f, degradedToTextureView = false)
        )
        assertFalse(
            "运行时已降级 ⇒ 回 TextureView",
            resolveUseSurfaceViewDirect(RenderMode.GPU, userEnabled = true, splitOn = false, splitProgress = 0f, degradedToTextureView = true)
        )
    }

    @Test
    fun `健康守卫_EGL建面失败立即降级且仅首次返回true`() {
        val guard = SurfaceViewHealthGuard()
        assertFalse(guard.degraded)
        assertNull(guard.degradeReason)
        assertTrue("首次 EGL 建面失败必须立即触发降级", guard.onWindowSurfaceCreateFailed(0x3003))
        assertTrue(guard.degraded)
        assertNotNull(guard.degradeReason)
        assertFalse("已降级后再次回调不再重复触发", guard.onWindowSurfaceCreateFailed(0x3003))
    }

    @Test
    fun `健康守卫_时间窗内连续swap失败才降级_跨窗不误降级`() {
        val guard = SurfaceViewHealthGuard(swapDropWindowMs = 10_000L, maxSwapDropsInWindow = 2)
        assertFalse("窗口内第 1 次 swap 失败只计次", guard.onWindowSwapDropped(1_000L))
        assertFalse(guard.degraded)
        assertTrue("10s 窗口内第 2 次 swap 失败必须触发降级", guard.onWindowSwapDropped(2_000L))
        assertTrue(guard.degraded)

        val crossWindow = SurfaceViewHealthGuard(swapDropWindowMs = 10_000L, maxSwapDropsInWindow = 2)
        assertFalse(crossWindow.onWindowSwapDropped(1_000L))
        assertFalse(
            "间隔超过时间窗的孤立 swap 失败不得误触降级",
            crossWindow.onWindowSwapDropped(20_000L)
        )
        assertFalse(crossWindow.degraded)
    }

    @Test
    fun `健康守卫_上屏停滞两次降级_健康心跳清零计数`() {
        val noSurface = SurfaceViewHealthGuard(maxDisplayStalls = 2)
        assertFalse(noSurface.onDisplayStall(hasWindowSurface = false))
        assertTrue(noSurface.onDisplayStall(hasWindowSurface = false))
        assertTrue(noSurface.degraded)
        assertEquals("display_stall_no_surface", noSurface.degradeReason)

        val withSurface = SurfaceViewHealthGuard(maxDisplayStalls = 2)
        assertFalse(withSurface.onDisplayStall(hasWindowSurface = true))
        assertTrue(withSurface.onDisplayStall(hasWindowSurface = true))
        assertTrue(withSurface.degraded)
        assertEquals("display_stall_with_surface", withSurface.degradeReason)

        val recovered = SurfaceViewHealthGuard(maxDisplayStalls = 2)
        assertFalse(recovered.onDisplayStall(hasWindowSurface = false))
        recovered.onDisplayHealthy()
        assertFalse("上屏恢复后计数清零，下一次停滞不应立刻降级", recovered.onDisplayStall(hasWindowSurface = false))
        assertTrue("清零后再次连续停滞仍会触发降级", recovered.onDisplayStall(hasWindowSurface = true))
    }

    @Test
    fun `健康守卫_reset后清空降级态与历史记录`() {
        val guard = SurfaceViewHealthGuard(swapDropWindowMs = 10_000L, maxSwapDropsInWindow = 2, maxDisplayStalls = 2)
        guard.onWindowSwapDropped(1_000L)
        assertTrue(guard.onWindowSwapDropped(2_000L))
        assertTrue(guard.degraded)

        guard.reset()
        assertFalse("reset 后降级态必须清空", guard.degraded)
        assertNull("reset 后降级原因必须清空", guard.degradeReason)
        assertFalse("reset 后历史 swap 失败计数必须清空", guard.onWindowSwapDropped(3_000L))
        assertFalse(guard.degraded)
    }

    @Test
    fun `设置页_开关位于默认渲染模式下方并入门槛上方_仅GPU可点`() {
        val def = KotlinSourceScan.bodyOf(maskedSettings, "BlockDefault")
        val renderAt = def.indexOf("R.string.set_default_render")
        val surfaceViewAt = def.indexOf("R.string.set_surface_view_direct")
        val deadbandAt = def.indexOf("R.string.set_default_deadband")
        assertTrue("缺少默认渲染模式行", renderAt >= 0)
        assertTrue("缺少 SurfaceView 直出开关行", surfaceViewAt >= 0)
        assertTrue("缺少并入门槛行", deadbandAt >= 0)
        assertTrue(
            "SurfaceView 直出开关必须位于默认渲染模式之后、并入门槛之前",
            renderAt < surfaceViewAt && surfaceViewAt < deadbandAt
        )
        assertTrue("非 GPU 渲染模式时开关必须禁用", def.contains("defaultRender == RenderMode.GPU"))
        assertTrue("开关变更必须写回 WotaSettings.setSurfaceViewDirect", def.contains("WotaSettings.setSurfaceViewDirect(prefs, it)"))
        assertTrue(
            "WotaSettings.surfaceViewDirect 必须缺键默认 true",
            KotlinSourceScan.flatten(maskedSettings).contains(
                "fun surfaceViewDirect(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_SURFACE_VIEW_DIRECT, true)"
            )
        )
    }

    @Test
    fun `承载层_SurfaceView规范配置与同步销毁协议_DIRECT仍走TextureView`() {
        assertTrue("SurfaceView 必须采用非顶层不透明底置", maskedSurface.contains("setZOrderOnTop(false)"))
        assertTrue("SurfaceView 必须不设 mediaOverlay 保持最通用 2-Layer 合成", maskedSurface.contains("setZOrderMediaOverlay(false)"))
        assertTrue("SurfaceView 必须设 PixelFormat.OPAQUE", maskedSurface.contains("PixelFormat.OPAQUE"))
        assertTrue("必须实现 GpuSurfaceViewPreview", maskedSurface.contains("GpuSurfaceViewPreview(push, destroySync, modifier)"))
        assertTrue("surfaceDestroyed 必须走同步摘面", maskedSurface.contains("onDisplaySurfaceDestroyedSync(dying)"))
        assertTrue("surfaceDestroyed 必须调用 destroySync.value(dying)", maskedSurface.contains("destroySync.value(dying)"))
        assertTrue(
            "DIRECT 模式必须仍强制走 DirectPreview（TextureView 变换）",
            maskedSurface.contains("RenderMode.DIRECT -> DirectPreview(")
        )
    }

    @Test
    fun `GL引擎_同步摘面协议与建面失败回调_且窗口面操作不干扰编码录制`() {
        val syncRegions = KotlinSourceScan.regionsOf(maskedGl, "onDisplaySurfaceDestroyedSync")
        assertEquals("接口默认实现 + GL 同步实现应恰为两处", 2, syncRegions.size)
        val implBody = maskedGl.substring(syncRegions[1].start, syncRegions[1].end)
        assertTrue("同步摘面必须带归属判重", implBody.contains("current !== surface"))
        assertTrue("同步摘面必须在 GL 线程直接 replaceWindowSurface(null, 0, 0)", implBody.contains("replaceWindowSurface(null, 0, 0)"))
        assertTrue("异步路径必须用 CountDownLatch 等待解绑完成", implBody.contains("CountDownLatch"))
        assertTrue("异步路径必须限时等待避免卡死主线程", implBody.contains("latch.await"))

        val replaceBody = KotlinSourceScan.bodyOf(maskedGl, "replaceWindowSurface")
        assertTrue("窗口建面失败必须读取 EGL 错误并回调降级", maskedGl.contains("val err = EGL14.eglGetError()") &&
            maskedGl.contains("onWindowSurfaceCreateFailed?.invoke(err)"))
        assertFalse("换窗口面不得触碰编码器 EGL 面赋值", replaceBody.contains("encoderEglSurface ="))
        assertFalse("换窗口面不得触碰编码器 native 面", replaceBody.contains("encoderNative ="))
        assertFalse("换窗口面不得推进编码帧序号", replaceBody.contains("encoderFrameIndex"))
        assertFalse("换窗口面不得打编码 PTS 戳", replaceBody.contains("stampEncoderPresentation"))

        val drawBody = KotlinSourceScan.bodyOf(maskedGl, "drawFrame")
        val encAt = drawBody.indexOf("drawEncoderPass()")
        val winAt = drawBody.indexOf("drawWindowPass(")
        assertTrue("drawFrame 必须先跑编码 pass", encAt >= 0)
        assertTrue("drawFrame 必须后跑窗口上屏 pass（上屏失败不拖累录制帧）", winAt > encAt)
        assertTrue(
            "编码面优先 makeCurrent，无编码面才退回窗口面/pbuffer",
            KotlinSourceScan.flatten(drawBody).contains("val first = encoderEglSurface ?: windowEglSurface ?: pbufferSurface")
        )
    }

    @Test
    fun `录制页接线_开关监听_降级回退_重挂与健康清零`() {
        assertTrue("录制页必须解析 SurfaceView 直出策略", maskedScreen.contains("resolveUseSurfaceViewDirect("))
        assertTrue("分屏状态必须传入策略", maskedScreen.contains("splitOn = splitOn") && maskedScreen.contains("splitProgress = splitP"))
        assertTrue("运行时降级态必须传入策略", maskedScreen.contains("degradedToTextureView = surfaceViewDegraded"))
        assertTrue("必须监听 KEY_SURFACE_VIEW_DIRECT 变更", maskedScreen.contains("WotaSettings.KEY_SURFACE_VIEW_DIRECT"))
        assertTrue("重新打开开关时必须重置降级守卫", maskedScreen.contains("surfaceViewGuard.reset()"))
        assertTrue("上屏成功心跳必须清零停滞计数", maskedScreen.contains("surfaceViewGuard.onDisplayHealthy()"))
        assertTrue(
            "建面失败与连续 swap 失败都必须接入降级守卫",
            maskedScreen.contains("surfaceViewGuard.onWindowSurfaceCreateFailed(err)") &&
                maskedScreen.contains("surfaceViewGuard.onWindowSwapDropped(")
        )
        assertTrue(
            "上屏停滞必须接入降级守卫并置位回退",
            maskedScreen.contains("surfaceViewGuard.onDisplayStall(ctrl.hasDisplaySurface() == true)") &&
                maskedScreen.contains("surfaceViewDegraded = true")
        )
        assertTrue(
            "离页 dispose 必须清理 GL 回调",
            maskedScreen.contains("(activeSink as? GlRenderEngine)?.onWindowSurfaceCreateFailed = null")
        )
        assertTrue(
            "CameraSurface 必须收到 useSurfaceView = useSurfaceViewDirect",
            maskedScreen.contains("useSurfaceView = useSurfaceViewDirect")
        )
        assertTrue(
            "光标/视图切换必须同时尊重重挂 epoch 与直出策略",
            maskedScreen.contains("key(reattachEpoch.epoch)") && maskedScreen.contains("key(useSurfaceViewDirect)")
        )
    }

    @Test
    fun `内录与音频链路完全独立于预览载体`() {
        for (path in listOf(
            "record/CodecRecorder.kt",
            "record/PlaybackCaptureController.kt",
            "record/AudioFeeder.kt"
        )) {
            val masked = KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText(path))
            assertFalse("$path 不应依赖 TextureView", masked.contains("TextureView"))
            assertFalse("$path 不应依赖 SurfaceView", masked.contains("SurfaceView"))
        }
    }
}
