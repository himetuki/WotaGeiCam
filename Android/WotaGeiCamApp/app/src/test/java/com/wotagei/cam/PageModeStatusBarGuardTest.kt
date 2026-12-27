package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 设置页系统栏策略的结构守卫（2026-12-22 沉浸口径）。
 *
 * 设置页按最新口径全沉浸：同步隐藏状态栏与导航栏，消除顶栏上方系统状态栏黑边。
 * 窗口显隐只有真机才能看见，JVM 侧钉住 `ROUTE_SETTINGS` 分支显式同时隐藏双系统栏。
 */
class PageModeStatusBarGuardTest {

    @Test
    fun `设置页分支全沉浸隐藏状态栏与导航栏`() {
        val flat = KotlinSourceScan.flatten(
            KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText("ui/MainActivity.kt"))
        )
        val marker = "route == ROUTE_SETTINGS ->"
        val start = flat.indexOf(marker)
        assertTrue("MainActivity 必须仍按设置页 route 分派窗口策略", start >= 0)
        val branch = flat.substring(start, minOf(flat.length, start + 400))
        assertTrue(
            "设置页必须全沉浸隐藏状态栏（消除顶部黑边）",
            branch.contains("WindowInsetsCompat.Type.statusBars()") && branch.contains("controller.hide(")
        )
        assertTrue(
            "设置页必须同时隐藏导航栏",
            branch.contains("WindowInsetsCompat.Type.navigationBars()")
        )
    }
}