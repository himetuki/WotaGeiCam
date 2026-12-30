package com.wotagei.cam.skill

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** 拉取 Wiki 技分类的结果 */
sealed interface WikiFetchOutcome {
    /** 成功拉取并解析出全部原始标题 */
    data class Success(val rawTitles: List<String>) : WikiFetchOutcome

    /** 遇到 Cloudflare 等需要人机验证的响应：交给系统原生 WebView 在需要验证时临时弹出 */
    data class NeedsBrowserVerify(val pageUrl: String) : WikiFetchOutcome

    /** 普通网络/解析失败 */
    data class Failed(val message: String) : WikiFetchOutcome
}

/**
 * Wiki 技分类拉取器。
 *
 * 约束：
 * - 仅允许用户在弹窗内点击「拉取」并二次确认「同意」后手动触发，不挂任何生命周期观察者/自动拉取；
 * - 仅访问 `wotagei.huijiwiki.com`，绝不绕过人机验证（返回 [WikiFetchOutcome.NeedsBrowserVerify]）；
 * - 仅此文件允许使用 `java.net.*`（UpdateNetworkGuardTest 白名单）；HTML/JSON 解析拆在纯 JVM 的 [WikiCategoryJson]。
 *
 * 灰机 Wiki 已封禁匿名 `/api.php`（huiji-gate-denied），因此改为抓取公开分类 HTML 页面
 * `#mw-pages` 并沿 `pagefrom=` 链接翻页；遇 Cloudflare 挑战或空结果时回退到系统 WebView 手动验证。
 */
object WikiCategoryFetcher {

    const val CATEGORY_TITLE = "分类:技"
    const val CATEGORY_PAGE_URL = "https://wotagei.huijiwiki.com/wiki/%E5%88%86%E7%B1%BB:%E6%8A%80"
    const val CATEGORY_INDEX_URL = "https://wotagei.huijiwiki.com/index.php?title=%E5%88%86%E7%B1%BB:%E6%8A%80"
    const val API_BASE = "https://wotagei.huijiwiki.com/api.php"

    private const val SITE_ORIGIN = "https://wotagei.huijiwiki.com"
    private const val MAX_PAGES = 25
    private const val MAX_READ_CHARS = 2 * 1024 * 1024
    private const val USER_AGENT = "WotaGeiCam/Android (SkillCategoryFetcher)"

    internal fun buildApiUrl(cmcontinue: String?): String {
        val encodedCategory = URLEncoder.encode(CATEGORY_TITLE, "UTF-8")
        val base = "$API_BASE?action=query&list=categorymembers&cmtitle=$encodedCategory" +
            "&cmnamespace=0&cmlimit=500&format=json"
        if (cmcontinue.isNullOrEmpty()) return base
        return "$base&cmcontinue=${URLEncoder.encode(cmcontinue, "UTF-8")}"
    }

    private fun resolveNextUrl(nextPagePath: String): String? {
        val clean = nextPagePath.trim()
        if (clean.isEmpty()) return null
        return when {
            clean.startsWith("/") && !clean.startsWith("//") -> "$SITE_ORIGIN$clean"
            clean.startsWith("$SITE_ORIGIN/", ignoreCase = true) -> clean
            else -> null
        }
    }

    /**
     * 同步阻塞拉取全部技分类标题（调用方放在 IO 线程执行）。
     * 抓取分类 HTML 页并跟随 `pagefrom=` 翻页，最多 [MAX_PAGES] 页。
     */
    fun fetchAll(connectTimeoutMs: Int = 8_000, readTimeoutMs: Int = 12_000): WikiFetchOutcome {
        val allTitles = LinkedHashSet<String>()
        val visitedUrls = HashSet<String>()
        var nextUrl: String? = CATEGORY_INDEX_URL
        var pageIndex = 0
        var triedFallbackOnFirst = false

        try {
            while (nextUrl != null && pageIndex < MAX_PAGES) {
                val cleanUrl = nextUrl
                if (!visitedUrls.add(cleanUrl)) break
                val conn = URL(cleanUrl).openConnection() as HttpURLConnection
                val step = try {
                    conn.requestMethod = "GET"
                    conn.connectTimeout = connectTimeoutMs
                    conn.readTimeout = readTimeoutMs
                    conn.useCaches = false
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", USER_AGENT)
                    conn.setRequestProperty(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                    )
                    conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,ja;q=0.8")

                    val code = conn.responseCode
                    val cfMitigated = conn.getHeaderField("Cf-Mitigated")
                    when {
                        cfMitigated?.contains("challenge", ignoreCase = true) == true ->
                            FetchStep.NeedsVerify
                        code == 403 || code == 429 || code == 503 || code == 102 ->
                            FetchStep.NeedsVerify
                        code != HttpURLConnection.HTTP_OK ->
                            FetchStep.Fail("HTTP $code")
                        else -> {
                            val body = readLimited(conn.inputStream.bufferedReader(Charsets.UTF_8))
                            when {
                                body.isBlank() -> FetchStep.Fail("空响应")
                                WikiCategoryJson.isCloudflareChallenge(body) -> FetchStep.NeedsVerify
                                WikiCategoryJson.isHuijiGateDenied(body) -> FetchStep.NeedsVerify
                                else -> FetchStep.Html(body)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }

                when (step) {
                    FetchStep.NeedsVerify ->
                        return WikiFetchOutcome.NeedsBrowserVerify(CATEGORY_PAGE_URL)
                    is FetchStep.Fail -> {
                        if (pageIndex == 0 && !triedFallbackOnFirst && cleanUrl == CATEGORY_INDEX_URL) {
                            triedFallbackOnFirst = true
                            nextUrl = CATEGORY_PAGE_URL
                            continue
                        }
                        return WikiFetchOutcome.Failed(step.message)
                    }
                    is FetchStep.Html -> {
                        val parsed = WikiCategoryJson.parseCategoryHtmlPage(step.body)
                        val firstPageEmpty = pageIndex == 0 && parsed.titles.isEmpty() && parsed.nextPagePath == null
                        if (pageIndex == 0 && parsed.titles.isEmpty() && !triedFallbackOnFirst) {
                            triedFallbackOnFirst = true
                            if (cleanUrl == CATEGORY_INDEX_URL) {
                                nextUrl = CATEGORY_PAGE_URL
                                continue
                            }
                        }
                        if (firstPageEmpty) {
                            return WikiFetchOutcome.NeedsBrowserVerify(CATEGORY_PAGE_URL)
                        }
                        parsed.titles.forEach { allTitles.add(it) }
                        pageIndex++
                        nextUrl = parsed.nextPagePath?.let(::resolveNextUrl)
                    }
                }
            }
            if (allTitles.isEmpty()) return WikiFetchOutcome.NeedsBrowserVerify(CATEGORY_PAGE_URL)
            return WikiFetchOutcome.Success(allTitles.toList())
        } catch (e: Exception) {
            return WikiFetchOutcome.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private sealed interface FetchStep {
        data class Html(val body: String) : FetchStep
        object NeedsVerify : FetchStep
        data class Fail(val message: String) : FetchStep
    }

    private fun readLimited(reader: java.io.BufferedReader): String {
        val sb = StringBuilder()
        val buf = CharArray(8192)
        while (true) {
            val n = reader.read(buf)
            if (n < 0) break
            sb.append(buf, 0, n)
            if (sb.length >= MAX_READ_CHARS) break
        }
        return sb.toString()
    }
}
