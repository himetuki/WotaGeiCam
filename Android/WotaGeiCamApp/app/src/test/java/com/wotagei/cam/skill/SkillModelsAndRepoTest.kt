package com.wotagei.cam.skill

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillModelsAndRepoTest {

    // ------------------------------------------------------------ 名称解析

    @Test
    fun `parseCanonicalName_日文名带中文译名_取中文名`() {
        assertEquals("雷蛇", WikiSkillNameParser.parseCanonicalName("サンダースネイク〈雷蛇〉"))
        assertEquals("天照", WikiSkillNameParser.parseCanonicalName("アマテラス〈天照〉"))
        assertEquals("千手观音", WikiSkillNameParser.parseCanonicalName("千手観音〈千手观音〉"))
    }

    @Test
    fun `parseCanonicalName_保留后缀与多译名分隔符`() {
        assertEquals("雷蛇改", WikiSkillNameParser.parseCanonicalName("サンダースネイク〈雷蛇〉改"))
        assertEquals("甲/乙", WikiSkillNameParser.parseCanonicalName("A〈甲〉/B〈乙〉"))
        assertEquals("甲・乙", WikiSkillNameParser.parseCanonicalName("A〈甲〉・B〈乙〉"))
        assertEquals("雷蛇", WikiSkillNameParser.parseCanonicalName("サンダースネイク〈雷蛇〉（技）"))
    }

    @Test
    fun `parseCanonicalName_无尖括号与特殊名回退原标题`() {
        assertEquals("千手観音", WikiSkillNameParser.parseCanonicalName("千手観音"))
        assertEquals("OAD", WikiSkillNameParser.parseCanonicalName("OAD"))
        assertEquals("ロマンス", WikiSkillNameParser.parseCanonicalName("ロマンス"))
        assertEquals("千手観音", WikiSkillNameParser.parseCanonicalName("千手観音 (技)"))
        assertEquals("", WikiSkillNameParser.parseCanonicalName("   "))
    }

    // ------------------------------------------------------------ 模糊搜索

    @Test
    fun `matchesSkillQuery_子串与有序子序列与全半角空白`() {
        assertTrue(WikiSkillNameParser.matchesSkillQuery("雷蛇", "雷蛇", "サンダースネイク〈雷蛇〉"))
        assertTrue(WikiSkillNameParser.matchesSkillQuery("サネ", "雷蛇", "サンダースネイク〈雷蛇〉"))
        assertTrue(WikiSkillNameParser.matchesSkillQuery("雷 蛇", "雷蛇"))
        assertTrue(WikiSkillNameParser.matchesSkillQuery("o a d", "OAD"))
        assertTrue(WikiSkillNameParser.matchesSkillQuery("ＯＡＤ", "oad"))
        assertTrue(WikiSkillNameParser.matchesSkillQuery("", "任何技"))
        assertFalse(WikiSkillNameParser.matchesSkillQuery("不存在", "雷蛇", "サンダースネイク〈雷蛇〉"))
    }

    // ------------------------------------------------------------ 文件名前缀与 UTF-8 保护

    @Test
    fun `buildSkillFileNamePrefix_按序拼接并清洗非法字符`() {
        assertEquals("", WikiSkillNameParser.buildSkillFileNamePrefix(emptyList()))
        assertEquals("······_", WikiSkillNameParser.buildSkillFileNamePrefix(listOf("   ", "***???")))
        assertEquals("雷蛇→天照_", WikiSkillNameParser.buildSkillFileNamePrefix(listOf("雷蛇", "天照")))
        assertEquals("A·B→C·D_", WikiSkillNameParser.buildSkillFileNamePrefix(listOf("A/B", "C:D")))
    }

    @Test
    fun `buildSkillFileNamePrefix_超160字节折叠尾部且严格不超限`() {
        val many = (1..40).map { "技名$it" }
        val prefix = WikiSkillNameParser.buildSkillFileNamePrefix(many)
        assertTrue("300+ 字节前缀必须被保护 <= 160", WikiSkillNameParser.utf8ByteCount(prefix) <= 160)
        assertTrue("折叠尾部应带 …等40技_", prefix.endsWith("…等40技_"))
        assertTrue(prefix.contains("技名1→技名2"))

        val giantSingle = "雷".repeat(100) // 300 UTF-8 bytes
        val truncated = WikiSkillNameParser.buildSkillFileNamePrefix(listOf(giantSingle))
        assertTrue("单个超长名截断后 <= 160", WikiSkillNameParser.utf8ByteCount(truncated) <= 160)
        assertTrue(truncated.endsWith("…_"))
        assertEquals(52, truncated.dropLast(2).length)
    }

    // ------------------------------------------------------------ 子列表保占位重排

    @Test
    fun `reorderSubsetInGlobal_保持另一来源槽位不变`() {
        val w1 = SelectedSkillRef(SkillSource.WIKI, "w1")
        val m1 = SelectedSkillRef(SkillSource.MY, "m1")
        val w2 = SelectedSkillRef(SkillSource.WIKI, "w2")
        val m2 = SelectedSkillRef(SkillSource.MY, "m2")
        val global = listOf(w1, m1, w2, m2)
        assertEquals(listOf(w2, m1, w1, m2), reorderSubsetInGlobal(global, SkillSource.WIKI, listOf(w2, w1)))
        assertEquals(listOf(w1, m2, w2, m1), reorderSubsetInGlobal(global, SkillSource.MY, listOf(m2, m1)))
    }

    // ------------------------------------------------------------ Wiki JSON 解析

    @Test
    fun `WikiCategoryJson_解析分页标题与continue`() {
        val json = """
            {
              "continue": { "cmcontinue": "page|next\u0026val" },
              "query": {
                "categorymembers": [
                  { "ns": 0, "title": "サンダースネイク〈雷蛇〉" },
                  { "ns": 14, "title": "分类:其他" },
                  { "ns": 0, "title": "アマテラス〈天照〉" }
                ]
              }
            }
        """.trimIndent()
        val page = WikiCategoryJson.parseCategoryMembersPage(json)
        assertEquals(listOf("サンダースネイク〈雷蛇〉", "アマテラス〈天照〉"), page.titles)
        assertEquals("page|next&val", page.nextContinue)
        assertTrue(WikiCategoryJson.isCloudflareChallenge("<html><title>Just a moment...</title>"))
        assertFalse(WikiCategoryJson.isCloudflareChallenge("{\"query\":{}}"))
    }

    @Test
    fun `WikiCategoryJson_解析分类HTML页_只取mw_pages并过滤命名空间与翻页`() {
        val html = """
            <!doctype html>
            <html><body>
            <div id="mw-subcategories">
              <div class="mw-category"><ul>
                <li><a href="/wiki/%E5%AD%90%E5%88%86%E7%B1%BB" title="子分类:应排除">子分类:应排除</a></li>
              </ul></div>
            </div>
            <div id="mw-pages">
              <div class="mw-category-generated">
                <h2>分类「技」页面</h2>
                <ul class="mw-category-toc"><li><a href="#A">A</a></li></ul>
                <h3>サ</h3>
                <ul>
                  <li><a href="/wiki/%E3%82%B5%E3%83%B3%E3%83%80%E3%83%BC%E3%82%B9%E3%83%8D%E3%82%A4%E3%82%AF" title="サンダースネイク〈雷蛇〉">サンダースネイク〈雷蛇〉</a></li>
                  <li><a href="/wiki/A%26B" title="A&amp;B〈甲乙〉">A&amp;B&#x27;s</a></li>
                  <li><a href="/wiki/Special:AllPages" title="Special:AllPages">Special:AllPages</a></li>
                  <li><a href="/wiki/Category:%E6%8A%80" title="Category:技">Category:技</a></li>
                </ul>
                <div class="mw-pages-nav">
                  <a href="/index.php?title=%E5%88%86%E7%B1%BB:%E6%8A%80&amp;pagefrom=huo+lei+shen#mw-pages">下一页</a>
                </div>
              </div>
            </div>
            <div id="catlinks"><a href="/wiki/分类:技">分类:技</a></div>
            <div class="printfooter"><a href="/wiki/不该读到" title="不该读到">不该读到</a></div>
            </body></html>
        """.trimIndent()
        val page = WikiCategoryJson.parseCategoryHtmlPage(html)
        assertEquals(listOf("サンダースネイク〈雷蛇〉", "A&B〈甲乙〉"), page.titles)
        assertEquals("/index.php?title=%E5%88%86%E7%B1%BB:%E6%8A%80&pagefrom=huo+lei+shen", page.nextPagePath)
    }

    @Test
    fun `WikiCategoryJson_分类HTML末页与缺失mw_pages及挑战识别`() {
        val lastHtml = """<div id="mw-pages"><ul><li><a href="/wiki/OAD" title="OAD">OAD</a></li></ul></div>"""
        val last = WikiCategoryJson.parseCategoryHtmlPage(lastHtml)
        assertEquals(listOf("OAD"), last.titles)
        assertNull(last.nextPagePath)

        val missing = WikiCategoryJson.parseCategoryHtmlPage("<div id='mw-subcategories'><a title='误入'>x</a></div>")
        assertTrue(missing.titles.isEmpty())
        assertNull(missing.nextPagePath)

        assertTrue(WikiCategoryJson.isCloudflareChallenge("<title>请稍候…</title><script>challenges.cloudflare-cn.com</script>"))
        assertTrue(WikiCategoryJson.isCloudflareChallenge("请启用 JavaScript 和 Cookie 后继续"))
        assertTrue(WikiCategoryJson.isCloudflareChallenge("<title>Just a moment...</title>"))
        assertTrue(WikiCategoryJson.isHuijiGateDenied("""{"error":{"code":"huiji-gate-denied"}}"""))
        assertFalse(WikiCategoryJson.isHuijiGateDenied("<div id=\"mw-pages\"></div>"))

        assertTrue(WikiCategoryJson.isAllowedVerifyHost("wotagei.huijiwiki.com"))
        assertTrue(WikiCategoryJson.isAllowedVerifyHost("challenges.cloudflare-cn.com"))
        assertTrue(WikiCategoryJson.isAllowedVerifyHost("huijiwiki.com"))
        assertFalse(WikiCategoryJson.isAllowedVerifyHost("evil-huijiwiki.com"))
        assertFalse(WikiCategoryJson.isAllowedVerifyHost(".huijiwiki.com"))
        assertFalse(WikiCategoryJson.isAllowedVerifyHost(null))
    }

    // ------------------------------------------------------------ 仓库核心逻辑

    @Test
    fun `SkillRepository_未拉取时wiki为空_合并去重保留重命名不恢复原名`() {
        val repo = SkillRepository(InMemorySkillStorage())
        assertFalse(repo.state.value.wikiFetched)
        repo.mergeFetchedWikiTitles(listOf("dummy", "サンダースネイク〈雷蛇〉", "アマテラス〈天照〉"))
        assertTrue(repo.state.value.wikiFetched)
        assertEquals("雷蛇", repo.state.value.wikiEntries[1].displayName)

        // 重命名 wiki 技，并加入已选
        assertTrue(repo.renameWikiEntry("サンダースネイク〈雷蛇〉", "雷蛇（改）"))
        val w1 = SelectedSkillRef(SkillSource.WIKI, "サンダースネイク〈雷蛇〉")
        val w2 = SelectedSkillRef(SkillSource.WIKI, "アマテラス〈天照〉")
        repo.toggleSelect(w1)
        repo.toggleSelect(w2)
        assertEquals(listOf("雷蛇（改）", "天照"), repo.selectedDisplayNames())
        assertEquals("雷蛇（改）→天照_", repo.currentFileNamePrefix())

        // 再次拉取相同技：不重复添加、不恢复原名
        val added = repo.mergeFetchedWikiTitles(listOf("サンダースネイク〈雷蛇〉", "新技〈新译〉"))
        assertEquals(1, added)
        assertEquals("雷蛇（改）", repo.state.value.wikiEntries.first { it.rawTitle == "サンダースネイク〈雷蛇〉" }.displayName)
        assertEquals(listOf("雷蛇（改）", "天照"), repo.selectedDisplayNames())
    }

    @Test
    fun `SkillRepository_我的创建重名拦截_删除清理已选_存到我的去重`() {
        val repo = SkillRepository(InMemorySkillStorage())
        repo.mergeFetchedWikiTitles(listOf("サンダースネイク〈雷蛇〉", "アマテラス〈天照〉"))
        assertEquals(2, repo.saveWikiToMy(listOf("サンダースネイク〈雷蛇〉", "アマテラス〈天照〉")))
        assertEquals(0, repo.saveWikiToMy(listOf("サンダースネイク〈雷蛇〉")))
        assertEquals(2, repo.state.value.myEntries.size)

        val created = repo.createMyEntry("自编技")
        assertNotNull(created)
        assertNull("重名应拦截", repo.createMyEntry("自编技"))
        assertNull("空名应拦截", repo.createMyEntry("  "))

        val myRef = SelectedSkillRef(SkillSource.MY, created!!.id)
        repo.toggleSelect(myRef)
        assertTrue(repo.isSelected(myRef))
        repo.deleteMyEntries(setOf(created.id))
        assertFalse(repo.isSelected(myRef))
        assertEquals(0, repo.state.value.myEntries.count { it.id == created.id })
    }

    @Test
    fun `SkillRepository_已选删除不改源列表_子列表保占位重排与持久化往返`() {
        val storage = InMemorySkillStorage()
        val repo = SkillRepository(storage)
        repo.mergeFetchedWikiTitles(listOf("w1〈甲〉", "w2〈乙〉"))
        val my1 = repo.createMyEntry("我的甲")!!
        val my2 = repo.createMyEntry("我的乙")!!
        val w1 = SelectedSkillRef(SkillSource.WIKI, "w1〈甲〉")
        val w2 = SelectedSkillRef(SkillSource.WIKI, "w2〈乙〉")
        val m1 = SelectedSkillRef(SkillSource.MY, my1.id)
        val m2 = SelectedSkillRef(SkillSource.MY, my2.id)
        listOf(w1, m1, w2, m2).forEach(repo::toggleSelect)
        assertEquals(listOf("甲", "我的甲", "乙", "我的乙"), repo.selectedDisplayNames())

        // 仅重排 WIKI 本页已选子集：WIKI 占第 1、3 槽，MY 不动
        repo.reorderSourceSelected(SkillSource.WIKI, listOf(w2, w1))
        assertEquals(listOf("乙", "我的甲", "甲", "我的乙"), repo.selectedDisplayNames())

        // 全局重排
        repo.reorderGlobalSelected(listOf(m2, w2, m1, w1))
        assertEquals(listOf("我的乙", "乙", "我的甲", "甲"), repo.selectedDisplayNames())

        // 仅从已选移除：不动 wiki / 我的 源列表
        repo.removeFromSelected(listOf(m2, w1))
        assertEquals(listOf("乙", "我的甲"), repo.selectedDisplayNames())
        assertEquals(2, repo.state.value.wikiEntries.size)
        assertEquals(2, repo.state.value.myEntries.size)

        // 持久化往返（重新加载状态一致）
        val reloaded = SkillRepository(storage)
        assertEquals(repo.state.value, reloaded.state.value)
    }
}
