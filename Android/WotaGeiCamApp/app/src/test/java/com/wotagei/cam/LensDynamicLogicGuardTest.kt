package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import com.wotagei.cam.source.KotlinSourceScan.bodyOf
import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 镜头相关界面逻辑守卫（2026-12-21 主上要求）：
 * Pixso 05 的「广角 13mm」与 56/57 的镜头行数只是视觉参考；实际镜头数量、可选镜头列表与当前镜头
 * 必须继续来自运行时设备能力（enumerateLenses / ui.lenses / currentSlot），禁止按设计稿示例写死
 * 数量或按 LensType 枚举造行。
 */
class LensDynamicLogicGuardTest {

    private val pills: String by lazy { codeOnly(KotlinSourceScan.mainSourceText("ui/CameraPills.kt")) }
    private val cam: String by lazy { codeOnly(KotlinSourceScan.mainSourceText("ui/CameraScreen.kt")) }
    private val lensSlot: String by lazy { codeOnly(KotlinSourceScan.mainSourceText("core/LensSlot.kt")) }

    @Test
    fun `镜头弹窗逐次枚举实际镜头且按实际slot渲染行`() {
        val lensPill = bodyOf(pills, "LensPill")
        assertTrue("LensPill 必须重新调用 readLensCandidates 动态取数", lensPill.contains("readLensCandidates(app)"))
        assertTrue("LensPill 行必须由 items 映射（不是固定档位列表）", lensPill.contains("items.map"))
        assertTrue("点击行必须按实际 slot.key 找候选再回调", lensPill.contains("items.firstOrNull { it.slot.key == row.key }"))
        assertFalse("不得按 LensType 枚举生成镜头行", lensPill.contains("LensType.values().map { c"))
        assertFalse("不得写死 Pixso 示例镜头数量", lensPill.contains("take(3)") || lensPill.contains(".take(3)"))
        assertTrue("readLensCandidates 必须走 enumerateLenses", pills.contains("enumerateLenses(mgr)"))
    }

    @Test
    fun `HUD镜头槽显示实际currentSlot与焦距而非设计稿示例`() {
        val slotExpr = cam.substringAfter("val slot = remember(ui.lenses, ui.currentSlot, ui.currentLens, lens)").substringBefore("val isFront")
        assertTrue("当前镜头取实际 ui.currentSlot/ui.lenses", slotExpr.contains("ui.currentSlot ?: ui.lenses.firstOrNull { it.type == ui.currentLens }"))
        assertTrue("镜头标签取实际 slot.type/当前 lens", cam.contains("lensLabel = stringResource(lensLabelRes(slot?.type ?: lens))"))
        assertTrue("焦距副标取实际 slot.eqFocal", cam.contains("lensSubLabel = slot?.eqFocal?.takeIf { it > 0f }?.let"))
        assertTrue("切换镜头回调按实际 LensSlot 下发", cam.contains("onPickLens = { picked -> ctrl.switchLens(picked) }"))
        // 设计稿示例值不得进入逻辑
        assertFalse("不得写死 Pixso 广角/13mm 示例", cam.contains("13mm") || cam.contains("广角 13"))
    }

    @Test
    fun `镜头枚举真源按CameraManager能力与物理焦距动态生成`() {
        assertTrue("enumerateLenses 必须读 cameraIdList", lensSlot.contains("mgr.cameraIdList"))
        assertTrue("后摄按物理焦距动态归档", lensSlot.contains("val rears = entries.filterNot { it.front }.sortedWith(compareBy({ it.focalOrder() }, { it.eqOrder() }))"))
        assertTrue("档位由实际 rear 数量分配", lensSlot.contains("assignRearTiers(rears.size)"))
        assertTrue("能力按每颗镜头自己的 characteristics 收", lensSlot.contains("ability = CameraAbility.from("))
    }
}
