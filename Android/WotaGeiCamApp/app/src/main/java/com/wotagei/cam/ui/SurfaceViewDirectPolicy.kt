package com.wotagei.cam.ui

import com.wotagei.cam.core.RenderMode

/**
 * 解析 GPU 预览是否采用 SurfaceView 硬件直出（绕过 HWUI RenderThread）：
 * - 仅 GPU 渲染模式生效（DIRECT 依赖 TextureView.setTransform 做方向校正）；
 * - 用户开关开启；
 * - 非分屏（分屏依赖外层 graphicsLayer 缩放平移，SurfaceView 不跟随）；
 * - 未触发运行时降级（EGL 建面失败 / 连续 swap 失败 / 上屏停滞）。
 */
fun resolveUseSurfaceViewDirect(
    renderMode: RenderMode,
    userEnabled: Boolean,
    splitOn: Boolean,
    splitProgress: Float,
    degradedToTextureView: Boolean
): Boolean {
    if (renderMode != RenderMode.GPU) return false
    if (!userEnabled) return false
    if (splitOn || splitProgress >= 0.001f) return false
    if (degradedToTextureView) return false
    return true
}

/**
 * SurfaceView 直出的运行时设备支持与健康自动降级守卫。
 * 任何 EGL 建面失败、短窗内连续窗口 swap 失败、或相机出帧但上屏停滞达到阈值，
 * 均置位降级并返回 true（仅首次触发），调用方据此切回 TextureView 并重建承载视图。
 */
class SurfaceViewHealthGuard(
    private val swapDropWindowMs: Long = 10_000L,
    private val maxSwapDropsInWindow: Int = 2,
    private val maxDisplayStalls: Int = 2
) {
    @Volatile
    var degraded: Boolean = false
        private set

    @Volatile
    var degradeReason: String? = null
        private set

    private val swapDropTimestamps = ArrayDeque<Long>()
    private var stallCount = 0

    @Synchronized
    fun onWindowSurfaceCreateFailed(eglError: Int): Boolean {
        if (degraded) return false
        degraded = true
        degradeReason = "egl_create_failed_0x${Integer.toHexString(eglError)}"
        return true
    }

    @Synchronized
    fun onWindowSwapDropped(nowMs: Long): Boolean {
        if (degraded) return false
        while (swapDropTimestamps.isNotEmpty() && nowMs - swapDropTimestamps.first() > swapDropWindowMs) {
            swapDropTimestamps.removeFirst()
        }
        swapDropTimestamps.addLast(nowMs)
        if (swapDropTimestamps.size >= maxSwapDropsInWindow) {
            degraded = true
            degradeReason = "window_swap_dropped"
            return true
        }
        return false
    }

    @Synchronized
    fun onDisplayStall(hasWindowSurface: Boolean): Boolean {
        if (degraded) return false
        stallCount++
        if (stallCount >= maxDisplayStalls) {
            degraded = true
            degradeReason = if (hasWindowSurface) "display_stall_with_surface" else "display_stall_no_surface"
            return true
        }
        return false
    }

    @Synchronized
    fun onDisplayHealthy() {
        stallCount = 0
    }

    @Synchronized
    fun reset() {
        degraded = false
        degradeReason = null
        stallCount = 0
        swapDropTimestamps.clear()
    }
}
