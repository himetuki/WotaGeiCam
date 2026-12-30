package com.wotagei.cam.skill

/** MediaWiki categorymembers API 分页解析结果 */
data class CategoryMembersPage(
    val titles: List<String>,
    val nextContinue: String?
)

/** MediaWiki 分类 HTML 页面（#mw-pages）解析结果 */
data class CategoryHtmlPage(
    val titles: List<String>,
    val nextPagePath: String?
)

/**
 * 轻量纯 JVM MediaWiki 分类解析器（不依赖 org.json / android.* 桩，便于单测）。
 * - 兼容旧的 categorymembers JSON 解析；
 * - 支持解析公开分类 HTML 页的 `#mw-pages` 条目与 `pagefrom=` 翻页链接；
 * - 识别 Cloudflare 中英文挑战页与灰机 Wiki 匿名 API 封锁响应。
 */
object WikiCategoryJson {

    private val CF_MARKERS = listOf(
        "just a moment",
        "_cf_chl_opt",
        "cf-chl-",
        "challenge-platform",
        "cf-browser-verification",
        "enable javascript and cookies to continue",
        "请稍候",
        "启用 javascript 和 cookie",
        "进行安全验证",
        "challenges.cloudflare-cn.com",
        "challenges.cloudflare.com",
        "cf-mitigated"
    )

    private const val SITE_ORIGIN = "https://wotagei.huijiwiki.com"

    private val MW_PAGES_OPEN_REGEX = Regex(
        """<(?:div|section)\b[^>]*(?:\bid\s*=\s*["']mw-pages["']|\bclass\s*=\s*["'](?:[^"']*\s)?mw-pages(?=[\s"']))[^>]*>""",
        RegexOption.IGNORE_CASE
    )

    private val SECTION_END_MARKERS = listOf(
        "id=\"catlinks\"",
        "id='catlinks'",
        "id=\"printfooter\"",
        "id='printfooter'",
        "class=\"printfooter\"",
        "class='printfooter'",
        "<footer",
        "</main>"
    )

    private val LI_REGEX = Regex("""<li\b[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
    private val A_TAG_REGEX = Regex("""<a\b([^>]*)>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
    private val ATTR_TITLE_REGEX = Regex("""\btitle\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
    private val ATTR_HREF_REGEX = Regex("""\bhref\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
    private val TAG_STRIP_REGEX = Regex("""<[^>]+>""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val NAMESPACE_PREFIX_REGEX = Regex(
        """^(?:分类|分类讨论|Category|Category talk|Special|Help|Help talk|File|Image|File talk|Template|Template talk|Talk|User|User talk|Project|Project talk|WikiProject|MediaWiki|MediaWiki talk|Module|Module talk|Portal|Portal talk)\s*[:：]""",
        RegexOption.IGNORE_CASE
    )
    private val ENTITY_REGEX = Regex("""&(#x[0-9a-fA-F]+|#\d+|[a-zA-Z]+);""")

    /** 响应是否为 Cloudflare 人机验证页（命中任一特征即需要交给系统 WebView 由用户手动验证） */
    fun isCloudflareChallenge(body: String): Boolean {
        val lower = body.lowercase()
        return CF_MARKERS.any { lower.contains(it) }
    }

    /** 灰机 Wiki 匿名 API 封锁响应（huiji-gate-denied） */
    fun isHuijiGateDenied(body: String): Boolean {
        val lower = body.lowercase()
        return lower.contains("huiji-gate-denied") || body.contains("本接口不对匿名程序化访问开放")
    }

    /** WebView 人机验证面板允许访问的主机（灰机 Wiki 及其 Cloudflare 验证域） */
    fun isAllowedVerifyHost(host: String?): Boolean {
        val h = host?.trim()?.lowercase() ?: return false
        if (h.isEmpty() || h.startsWith(".")) return false
        return h == "huijiwiki.com" ||
            h.endsWith(".huijiwiki.com") ||
            h == "cloudflare.com" ||
            h.endsWith(".cloudflare.com") ||
            h == "cloudflare-cn.com" ||
            h.endsWith(".cloudflare-cn.com")
    }

    /**
     * 解析公开分类 HTML 页面的 `#mw-pages` 区块：
     * - 只读取本分类的成员页条目（不读取 `#mw-subcategories`）；
     * - 提取下一页 `pagefrom=` 路径（去掉 `#anchor`，仅接受同站相对路径或白名单绝对 URL）；
     * - 无 `#mw-pages` 时返回空列表与 null。
     */
    fun parseCategoryHtmlPage(html: String): CategoryHtmlPage {
        val openMatch = MW_PAGES_OPEN_REGEX.find(html)
            ?: return CategoryHtmlPage(emptyList(), null)
        val regionStart = openMatch.range.last + 1
        var regionEnd = html.length
        for (marker in SECTION_END_MARKERS) {
            val idx = html.indexOf(marker, regionStart, ignoreCase = true)
            if (idx in regionStart until regionEnd) regionEnd = idx
        }
        val region = html.substring(regionStart, regionEnd)

        val titles = LinkedHashSet<String>()
        for (li in LI_REGEX.findAll(region)) {
            val anchor = A_TAG_REGEX.find(li.groupValues[1]) ?: continue
            val attrs = anchor.groupValues[1]
            val innerHtml = anchor.groupValues[2]
            val href = ATTR_HREF_REGEX.find(attrs)?.let { htmlUnescape(attrValue(it)).trim() }.orEmpty()
            if (href.startsWith("#") || href.contains("pagefrom=", ignoreCase = true)) continue
            val titleAttr = ATTR_TITLE_REGEX.find(attrs)?.let { htmlUnescape(attrValue(it)).trim() }
            val raw = titleAttr?.takeIf { it.isNotEmpty() }
                ?: htmlUnescape(innerHtml.replace(TAG_STRIP_REGEX, " "))
            val decoded = raw.replace(WHITESPACE_REGEX, " ").trim()
            if (decoded.isEmpty()) continue
            if (NAMESPACE_PREFIX_REGEX.containsMatchIn(decoded)) continue
            titles.add(decoded)
        }

        val nextPagePath = A_TAG_REGEX.findAll(region).firstNotNullOfOrNull { anchor ->
            val attrs = anchor.groupValues[1]
            val href = ATTR_HREF_REGEX.find(attrs)?.let { htmlUnescape(attrValue(it)).trim() }.orEmpty()
            if (!href.contains("pagefrom=", ignoreCase = true)) return@firstNotNullOfOrNull null
            val cleaned = href.substringBefore('#').trim()
            if (cleaned.startsWith("/") && !cleaned.startsWith("//")) {
                cleaned
            } else if (cleaned.startsWith("$SITE_ORIGIN/", ignoreCase = true)) {
                cleaned
            } else {
                null
            }
        }

        return CategoryHtmlPage(titles = titles.toList(), nextPagePath = nextPagePath)
    }

    private fun attrValue(match: MatchResult): String =
        match.groups[1]?.value ?: match.groups[2]?.value ?: ""

    private fun htmlUnescape(text: String): String {
        if (!text.contains('&')) return text
        return ENTITY_REGEX.replace(text) { match ->
            val token = match.groupValues[1]
            when {
                token.startsWith("#x", ignoreCase = true) ->
                    token.substring(2).toIntOrNull(16)?.let(::codePointToStr) ?: match.value
                token.startsWith("#") ->
                    token.substring(1).toIntOrNull()?.let(::codePointToStr) ?: match.value
                else -> when (token.lowercase()) {
                    "amp" -> "&"
                    "lt" -> "<"
                    "gt" -> ">"
                    "quot" -> "\""
                    "apos" -> "'"
                    "nbsp" -> " "
                    "middot" -> "·"
                    "hellip" -> "…"
                    "mdash" -> "—"
                    "ndash" -> "–"
                    "laquo" -> "«"
                    "raquo" -> "»"
                    "ldquo" -> "“"
                    "rdquo" -> "”"
                    "lsquo" -> "‘"
                    "rsquo" -> "’"
                    "times" -> "×"
                    else -> match.value
                }
            }
        }
    }

    private fun codePointToStr(cp: Int): String? =
        if (cp in 0..0x10FFFF && cp !in 0xD800..0xDFFF) String(Character.toChars(cp)) else null

    /**
     * 解析 `action=query&list=categorymembers` 的一页结果。
     * @throws IllegalArgumentException 非合法 JSON
     */
    fun parseCategoryMembersPage(json: String): CategoryMembersPage {
        val root = SimpleJsonParser(json).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("JSON 根节点不是对象")
        val query = root["query"] as? Map<*, *>
        val members = query?.get("categorymembers") as? List<*>
        val titles = members.orEmpty().mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val title = obj["title"] as? String ?: return@mapNotNull null
            val ns = (obj["ns"] as? Number)?.toInt()
            if (ns == null || ns == 0) title.trim().takeIf { it.isNotEmpty() } else null
        }
        val cont = root["continue"] as? Map<*, *>
        val next = (cont?.get("cmcontinue") as? String)?.takeIf { it.isNotEmpty() }
        return CategoryMembersPage(titles = titles, nextContinue = next)
    }

    /** 解析 JSON 字符串数组（供 WebView JS 桥回传标题列表） */
    fun parseStringArray(json: String): List<String> {
        val root = SimpleJsonParser(json).parse()
        val list = root as? List<*> ?: return emptyList()
        return list.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }

    /** 极简递归下降 JSON 解析器：仅支持标准 JSON 对象/数组/字符串/数字/布尔/null */
    private class SimpleJsonParser(private val src: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWs()
            val value = parseValue()
            skipWs()
            if (pos != src.length) throw IllegalArgumentException("JSON 尾部有多余内容 pos=$pos")
            return value
        }

        private fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) throw IllegalArgumentException("JSON 意外结束")
            return when (val c = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expectLiteral("true"); true }
                'f' -> { expectLiteral("false"); false }
                'n' -> { expectLiteral("null"); null }
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("未知 JSON 字符 '$c' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek() == '}') { pos++; return map }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWs()
                when (peek()) {
                    ',' -> { pos++; continue }
                    '}' -> { pos++; return map }
                    else -> throw IllegalArgumentException("对象分隔符非法 at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWs()
            if (peek() == ']') { pos++; return list }
            while (true) {
                list.add(parseValue())
                skipWs()
                when (peek()) {
                    ',' -> { pos++; continue }
                    ']' -> { pos++; return list }
                    else -> throw IllegalArgumentException("数组分隔符非法 at $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("字符串转义未结束")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("\\u 转义不完整")
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("非法 \\u 转义 $hex")
                                sb.append(code.toChar())
                            }
                            else -> throw IllegalArgumentException("未知转义 \\$esc")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("字符串未闭合")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            if (pos < src.length && src[pos] == '.') {
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("非法数字 $token")
        }

        private fun expectLiteral(lit: String) {
            if (!src.startsWith(lit, pos)) throw IllegalArgumentException("期望 $lit at $pos")
            pos += lit.length
        }

        private fun expect(ch: Char) {
            if (pos >= src.length || src[pos] != ch) {
                throw IllegalArgumentException("期望 '$ch' at $pos")
            }
            pos++
        }

        private fun peek(): Char? = if (pos < src.length) src[pos] else null

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
