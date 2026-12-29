package com.wotagei.cam.player

import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerScrubPreviewTest {

    @Test
    fun `浮窗水平中心1比1精确对齐手指真实窗口X坐标`() {
        val cardW = 344 // 172dp @ 2x
        val cardH = 240
        // 模拟 1600x720 横屏，进度条位于 x=126..1098；无论手指在 400 / 760 / 980，浮窗中心都必须精准对齐手指
        listOf(400f, 760f, 980f).forEach { fingerX ->
            val offset = computeFramePreviewOffset(
                pointerWindowX = fingerX,
                pointerWindowY = 580f,
                overlayWindowLeftX = 0f,
                overlayWindowTopY = 0f,
                overlayWidthPx = 1600,
                overlayHeightPx = 720,
                cardWidthPx = cardW,
                cardHeightPx = cardH,
                baseBottomPx = 160,
                fingerClearancePx = 52,
                leftSafeMarginPx = 24,
                rightSafeMarginPx = 84,
                topSafeMarginPx = 24
            )
            val centerX = offset.x + cardW / 2f
            assertEquals("手指在 x=$fingerX 时预览框中心必须 1:1 跟手", fingerX, centerX, 1f)
        }
    }

    @Test
    fun `浮窗靠近左右安全边和刘海区时平滑夹紧不出屏`() {
        val cardW = 344
        val leftClamped = computeFramePreviewOffset(
            pointerWindowX = 40f,
            pointerWindowY = 580f,
            overlayWindowLeftX = 0f,
            overlayWindowTopY = 0f,
            overlayWidthPx = 1600,
            overlayHeightPx = 720,
            cardWidthPx = cardW,
            cardHeightPx = 240,
            baseBottomPx = 160,
            fingerClearancePx = 52,
            leftSafeMarginPx = 24,
            rightSafeMarginPx = 84,
            topSafeMarginPx = 24
        )
        assertEquals(24, leftClamped.x)

        val rightClamped = computeFramePreviewOffset(
            pointerWindowX = 1560f,
            pointerWindowY = 580f,
            overlayWindowLeftX = 0f,
            overlayWindowTopY = 0f,
            overlayWidthPx = 1600,
            overlayHeightPx = 720,
            cardWidthPx = cardW,
            cardHeightPx = 240,
            baseBottomPx = 160,
            fingerClearancePx = 52,
            leftSafeMarginPx = 24,
            rightSafeMarginPx = 84,
            topSafeMarginPx = 24
        )
        assertEquals(1600 - cardW - 84, rightClamped.x)
    }

    @Test
    fun `手指继续上滑时浮窗留在指尖上方且不顶出顶部安全区`() {
        val cardH = 240
        val clearance = 52
        // 手指在 y=500，浮窗底边应在 500 - 52 = 448 及以上
        val mid = computeFramePreviewOffset(
            pointerWindowX = 760f,
            pointerWindowY = 500f,
            overlayWindowLeftX = 0f,
            overlayWindowTopY = 0f,
            overlayWidthPx = 1600,
            overlayHeightPx = 720,
            cardWidthPx = 344,
            cardHeightPx = cardH,
            baseBottomPx = 160,
            fingerClearancePx = clearance,
            leftSafeMarginPx = 24,
            rightSafeMarginPx = 84,
            topSafeMarginPx = 24
        )
        assertTrue("浮窗底边应位于指尖上方至少 clearance", mid.y + cardH <= 500 - clearance + 1)

        // 手指滑到极高处 y=100，浮窗不得突破顶部安全区
        val high = computeFramePreviewOffset(
            pointerWindowX = 760f,
            pointerWindowY = 100f,
            overlayWindowLeftX = 0f,
            overlayWindowTopY = 0f,
            overlayWidthPx = 1600,
            overlayHeightPx = 720,
            cardWidthPx = 344,
            cardHeightPx = cardH,
            baseBottomPx = 160,
            fingerClearancePx = clearance,
            leftSafeMarginPx = 24,
            rightSafeMarginPx = 84,
            topSafeMarginPx = 24
        )
        assertEquals(24, high.y)
    }

    @Test
    fun `高频拖动时串行调度器绝不并发且不因新请求取消首帧并最终收敛到最新时间戳`() = runBlocking {
        val inFlight = AtomicInteger(0)
        val maxConcurrency = AtomicInteger(0)
        val delivered = CopyOnWriteArrayList<Long>()

        val scheduler = LatestFrameScheduler<Long>(
            decode = { ms ->
                val cur = inFlight.incrementAndGet()
                maxConcurrency.accumulateAndGet(cur, ::maxOf)
                try {
                    delay(35)
                    ms
                } finally {
                    inFlight.decrementAndGet()
                }
            },
            onResult = { _, frame -> delivered.add(frame) }
        )

        val job = scheduler.start(this)
        // 模拟每 10ms 手指移动一次（比解码 35ms 快 3.5 倍）
        for (i in 1..12) {
            scheduler.request(i * 40L)
            delay(10)
        }
        // 给尾帧足够时间收敛
        delay(120)
        scheduler.stop()
        job.join()

        assertEquals("MediaMetadataRetriever 解码必须严格串行（并发度 <= 1）", 1, maxConcurrency.get())
        assertTrue("高频拖动中仍应稳定产出多帧而非被取消风暴清零", delivered.size >= 2)
        assertEquals("最终必须收敛到最后一次请求的帧时间戳", 480L, delivered.last())
    }

    @Test
    fun `停止后再次启动对同一时间戳仍能重新出图`() = runBlocking {
        val delivered = CopyOnWriteArrayList<Long>()
        val scheduler = LatestFrameScheduler<Long>(
            decode = { ms -> ms },
            onResult = { _, frame -> delivered.add(frame) }
        )

        val job1 = scheduler.start(this)
        scheduler.request(1200L)
        delay(40)
        scheduler.stop()
        job1.join()

        val job2 = scheduler.start(this)
        scheduler.request(1200L)
        delay(40)
        scheduler.stop()
        job2.join()

        assertEquals(listOf(1200L, 1200L), delivered)
    }

    @Test
    fun `PlayerScreen接线守卫_禁退回主线程Retriever或按毫秒取消的LaunchedEffect`() {
        val src = codeOnly(mainSourceText("player/PlayerScreen.kt"))
        assertTrue("PlayerScreen 必须接入 ScrubFrameDecoder", src.contains("ScrubFrameDecoder("))
        assertTrue("PlayerScreen 必须接入 LatestFrameScheduler", src.contains("LatestFrameScheduler<ImageBitmap>("))
        assertTrue("FramePreviewOverlay 必须走窗口像素精确跟手算法", src.contains("computeFramePreviewOffset("))
        assertFalse(
            "禁止退回把高频 frameScrubMs 当 key 的 LaunchedEffect（会引发取消风暴黑屏）",
            src.contains("LaunchedEffect(frameScrubActive, frameScrubMs")
        )
        assertTrue("WotaSeekBar 必须接入 computeFrameScrubSparkles 绘制蓝色星闪", src.contains("computeFrameScrubSparkles("))
        assertTrue("WotaSeekBar 必须接入 computeUpwardScrubHint 绘制上移微提示", src.contains("computeUpwardScrubHint("))
    }

    @Test
    fun `帧步进蓝色星闪荧光粒子严格微小且始终留在进度卡安全边界内`() {
        val phases = listOf(0f, 0.17f, 0.39f, 0.73f, 0.95f)
        var minAlpha = 1f
        var maxAlpha = 0f
        var totalCollected = 0
        phases.forEach { ph ->
            val sparkles = computeFrameScrubSparkles(ph)
            assertEquals("必须严格为 6 颗微小粒子（3 星闪 + 3 荧光微尘）", 6, sparkles.size)
            assertEquals(3, sparkles.count { it.isStar })
            assertEquals(3, sparkles.count { !it.isStar })
            sparkles.forEach { sp ->
                assertTrue("竖向必须在 46dp 进度卡安全边界内: dy=${sp.dyDp}", kotlin.math.abs(sp.dyDp) <= 14f)
                assertTrue("横向需保持微小不抢眼: dx=${sp.dxDp}", kotlin.math.abs(sp.dxDp) <= 13.5f)
                if (sp.isStar) {
                    assertTrue("星芒半径必须微小 <= 2.8dp: ${sp.radiusDp}", sp.radiusDp in 0.5f..2.8f)
                } else {
                    assertTrue("荧光微尘半径必须极微小 <= 1.3dp: ${sp.radiusDp}", sp.radiusDp in 0.3f..1.3f)
                }
                assertTrue("透明度需合法: ${sp.alpha}", sp.alpha in 0f..1f)
                assertTrue("色调档位需在 0..2: ${sp.tintTier}", sp.tintTier in 0..2)
                if (sp.alpha < minAlpha) minAlpha = sp.alpha
                if (sp.alpha > maxAlpha) maxAlpha = sp.alpha
                totalCollected++
            }
        }
        assertTrue("跨相位必须有星闪呼吸明暗变化", maxAlpha - minAlpha > 0.3f)
        assertTrue(totalCollected == 30)
    }

    @Test
    fun `普通播放与拖动上移提示状态机严格区分且对比页不显示`() {
        // 1. 对比播放页（不支持帧步进）不显示提示
        val noSupport = computeUpwardScrubHint(
            supportsFrameScrub = false,
            dragging = true,
            frameScrubbing = false,
            liftProgress = 0.5f,
            phase = 0.4f
        )
        assertFalse(noSupport.visible)
        assertFalse(noSupport.secondaryVisible)

        // 2. 普通播放态：静态单人字、低透明度不抢观感
        val idle = computeUpwardScrubHint(
            supportsFrameScrub = true,
            dragging = false,
            frameScrubbing = false,
            liftProgress = 0f,
            phase = 0.3f
        )
        assertTrue(idle.visible)
        assertFalse(idle.secondaryVisible)
        assertTrue("普通播放态需克制低透明", idle.primaryAlpha in 0.3f..0.55f)
        assertEquals(0f, idle.tetherHeightDp, 0.001f)

        // 3. 普通拖动态：双层上浮人字，随 liftProgress 增大蓝化与光丝平滑提升
        val dragLow = computeUpwardScrubHint(true, true, false, liftProgress = 0.1f, phase = 0.4f)
        val dragHigh = computeUpwardScrubHint(true, true, false, liftProgress = 0.85f, phase = 0.4f)
        assertTrue(dragLow.visible && dragLow.secondaryVisible)
        assertTrue(dragHigh.visible && dragHigh.secondaryVisible)
        assertTrue(dragHigh.primaryAlpha > idle.primaryAlpha)
        assertTrue(dragHigh.blueBlend > dragLow.blueBlend)
        assertTrue(dragHigh.tetherHeightDp > dragLow.tetherHeightDp)
        assertTrue(dragLow.secondaryOffsetDp > dragLow.primaryOffsetDp)

        // 4. 进入帧步进态时上移提示立即隐藏（避免与蓝色星闪叠加）
        val scrubbing = computeUpwardScrubHint(true, true, true, liftProgress = 0.5f, phase = 0.5f)
        assertFalse(scrubbing.visible)
    }
}
