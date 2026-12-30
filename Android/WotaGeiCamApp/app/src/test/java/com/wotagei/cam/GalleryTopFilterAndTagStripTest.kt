package com.wotagei.cam

import com.wotagei.cam.media.ClipFilter
import com.wotagei.cam.media.GalleryTab
import com.wotagei.cam.media.GalleryTabs
import com.wotagei.cam.source.KotlinSourceScan.bodyOf
import com.wotagei.cam.source.KotlinSourceScan.codeOnly
import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 媒体库顶栏整合「全部/收藏/回收站」与条件式 Tag 分类标签行测试。
 */
class GalleryTopFilterAndTagStripTest {

    @Test
    fun `无自定义标签时Tag行返回空表_有自定义标签时首位为无标签`() {
        assertEquals(emptyList<GalleryTab>(), GalleryTabs.buildTagTabs(emptyList(), "无标签"))
        assertEquals(
            emptyList<GalleryTab>(),
            GalleryTabs.buildTagTabs(listOf("like", "trash"), "无标签")
        )
        assertEquals(
            listOf(
                GalleryTab(ClipFilter.Untagged, "无标签"),
                GalleryTab(ClipFilter.Tagged("stage"), "stage"),
                GalleryTab(ClipFilter.Tagged("practice"), "practice")
            ),
            GalleryTabs.buildTagTabs(listOf("like", "stage", "practice", "trash"), "无标签")
        )
    }

    @Test
    fun `顶栏承载全部收藏回收站且Tag行仅在非空时渲染`() {
        val gallery = codeOnly(mainSourceText("media/GalleryScreen.kt"))
        val screenBody = bodyOf(gallery, "GalleryScreen")
        val topBarBody = bodyOf(gallery, "GalleryTopBar")
        assertTrue("GalleryScreen 必须拆出 primaryTabs 与 tagTabs", screenBody.contains("tagTabs.isNotEmpty()"))
        assertTrue("GalleryScreen 必须条件渲染 GalleryTagStrip", screenBody.contains("GalleryTagStrip("))
        assertTrue("GalleryTopBar 必须渲染 filterSegment", topBarBody.contains("filterSegment()"))
        assertTrue(
            "宽屏布局中 filterSegment 必须位于 gallery_title 与 chips 之间",
            topBarBody.lastIndexOf("gallery_title") < topBarBody.lastIndexOf("filterSegment()") &&
                topBarBody.lastIndexOf("filterSegment()") < topBarBody.lastIndexOf("chips()")
        )

        val repo = codeOnly(mainSourceText("media/MediaRepo.kt"))
        assertTrue("MediaRepo 必须处理 ClipFilter.Untagged", repo.contains("ClipFilter.Untagged"))
        assertTrue("Untagged 筛选必须按 TagSpace.isCustom 排除系统标签", repo.contains("TagSpace.isCustom("))
    }
}
