package com.wotagei.cam.skill

/** 技名称来源：Wiki 拉取列表 / 用户自建「我的」列表 */
enum class SkillSource { WIKI, MY }

/** Wiki 技条目：rawTitle 为 wiki 原标题，canonicalName 为解析后的通用名，customName 为用户重命名 */
data class WikiSkillEntry(
    val rawTitle: String,
    val canonicalName: String,
    val customName: String? = null
) {
    val displayName: String
        get() = customName?.takeIf { it.isNotBlank() } ?: canonicalName
}

/** 「我的」技条目 */
data class MySkillEntry(
    val id: String,
    val name: String
)

/** 已选技引用（顺序即文件名前缀拼接顺序） */
data class SelectedSkillRef(
    val source: SkillSource,
    val key: String
)

/** 技选择器完整状态（纯数据，可 JVM 单测） */
data class SkillStoreState(
    val wikiFetched: Boolean = false,
    val wikiEntries: List<WikiSkillEntry> = emptyList(),
    val myEntries: List<MySkillEntry> = emptyList(),
    val selectedRefs: List<SelectedSkillRef> = emptyList()
)

/** Wiki 技标题 → 通用显示名解析与搜索/文件名前缀纯函数 */
object WikiSkillNameParser {

    /** 消歧后缀：(技) / (wota艺) / (Wotagei) / (ヲタ芸) 等，支持全半角括号 */
    private val DISAMBIG_SUFFIX = Regex(
        """\s*[（(](?:技|wota艺|wota艺|WOTAGEI|wotagei|ヲタ芸)[)）]\s*$""",
        RegexOption.IGNORE_CASE
    )

    /** 文件名非法字符（跨 Android/MediaStore/通用文件系统） */
    private val ILLEGAL_FILE_CHARS = Regex("""[\\/:*?"<>|\u0000-\u001F\u007F]""")

    /**
     * 解析 Wiki 原标题的通用显示名：
     * - `サンダースネイク〈雷蛇〉` → `雷蛇`
     * - `サンダースネイク〈雷蛇〉改` → `雷蛇改`（保留括号后的后缀）
     * - `A〈甲〉/B〈乙〉` → `甲/乙`（多译名保留原分隔符）
     * - 无 `〈〉` 的标题（如 `千手観音` / `OAD` / `ロマンス`）→ 清洗消歧后缀后原样保留
     * - 空标题返回空串
     */
    fun parseCanonicalName(rawTitle: String): String {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return ""
        var base = trimmed
        while (true) {
            val next = DISAMBIG_SUFFIX.replace(base, "").trim()
            if (next == base) break
            base = next
        }
        val pairs = extractAngleTranslations(base)
        if (pairs.isNotEmpty()) {
            if (pairs.size == 1) {
                val p = pairs[0]
                val before = base.substring(0, p.start).trim()
                val after = base.substring(p.endExclusive).trim()
                val inner = p.inner.trim()
                if (inner.isNotEmpty()) {
                    // 若括号在开头且后面无其他内容，或前面是外文名，取译名 + 后缀
                    if (before.isEmpty() || after.isEmpty()) {
                        return inner + after
                    }
                    // 前后都有非空内容：保留译名与后缀（如 雷蛇改）
                    return inner + after
                }
            } else {
                val sb = StringBuilder()
                for (i in pairs.indices) {
                    val p = pairs[i]
                    if (i > 0) {
                        val prevEnd = pairs[i - 1].endExclusive
                        val between = base.substring(prevEnd, p.start)
                        // 若两个尖括号之间夹着后一段外文原名（如 `/B`），只保留分隔符本身
                        val sepChars = between.filter { it in "/・&、,|+·" }
                        sb.append(sepChars.ifEmpty { '/' })
                    }
                    sb.append(p.inner.trim())
                }
                val translated = sb.toString().trim()
                if (translated.isNotEmpty()) return translated
            }
        }
        return base.ifBlank { trimmed }
    }

    private data class AnglePair(val start: Int, val endExclusive: Int, val inner: String)

    private fun extractAngleTranslations(text: String): List<AnglePair> {
        val out = ArrayList<AnglePair>()
        var i = 0
        while (i < text.length) {
            val open = text[i]
            if (open != '〈') {
                i++
                continue
            }
            val closeIdx = text.indexOf('〉', i + 1)
            if (closeIdx < 0) break
            out.add(AnglePair(i, closeIdx + 1, text.substring(i + 1, closeIdx)))
            i = closeIdx + 1
        }
        return out
    }

    /** 输入归一化：去所有空白、全角 ASCII 转半角、转小写 */
    fun normalizeForSearch(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch.isWhitespace()) continue
            val normalized = when (ch) {
                in '！'..'～' -> (ch.code - 0xFEE0).toChar().lowercaseChar()
                else -> ch.lowercaseChar()
            }
            sb.append(normalized)
        }
        return sb.toString()
    }

    private fun isOrderedSubsequence(needle: String, haystack: String): Boolean {
        if (needle.isEmpty()) return true
        var i = 0
        for (c in haystack) {
            if (c == needle[i]) {
                i++
                if (i == needle.length) return true
            }
        }
        return false
    }

    /**
     * 模糊搜索匹配：大小写不敏感、忽略空白、支持子串包含与有序子序列模糊匹配。
     * 同时匹配当前显示名（含用户重命名）与 Wiki 原标题。
     */
    fun matchesSkillQuery(query: String, displayName: String, rawTitle: String? = null): Boolean {
        val q = normalizeForSearch(query)
        if (q.isEmpty()) return true
        val candidates = if (rawTitle != null) listOf(displayName, rawTitle) else listOf(displayName)
        for (candidate in candidates) {
            val n = normalizeForSearch(candidate)
            if (n.contains(q) || isOrderedSubsequence(q, n)) return true
        }
        return false
    }

    /** 清洗单个文件名片段：非法字符替换为「·」，去首尾空白与尾部点 */
    fun sanitizeFileNameSegment(text: String): String =
        ILLEGAL_FILE_CHARS.replace(text, "·").trim().trimEnd('.')

    /**
     * 生成录制文件名前缀：`<技1>→<技2>_`。
     * UTF-8 总长受 [maxUtf8Bytes]（默认 160 字节，为 `VID_yyyyMMdd_HHmmss_000.mp4` 留 255 字节余量）保护；
     * 超长时保留尽量多完整名称并以 `…等N技_` 收尾；单个名称仍超长时按 UTF-8 码点安全截断并以 `…_` 收尾。
     */
    fun buildSkillFileNamePrefix(names: List<String>, maxUtf8Bytes: Int = 160): String {
        val cleaned = names.map { sanitizeFileNameSegment(it) }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return ""
        val limit = maxUtf8Bytes.coerceAtLeast(16)
        val full = cleaned.joinToString("→") + "_"
        if (utf8ByteCount(full) <= limit) return full

        val ellipsisSuffix = "…等${cleaned.size}技_"
        val ellipsisBytes = utf8ByteCount(ellipsisSuffix)
        val kept = ArrayList<String>()
        var used = 0
        for (name in cleaned) {
            val sepBytes = if (kept.isEmpty()) 0 else utf8ByteCount("→")
            val add = sepBytes + utf8ByteCount(name)
            if (used + add + ellipsisBytes <= limit) {
                kept.add(name)
                used += add
            } else {
                break
            }
        }
        if (kept.isNotEmpty() && cleaned.size > 1) {
            val candidate = kept.joinToString("→") + ellipsisSuffix
            if (utf8ByteCount(candidate) <= limit) return candidate
        }

        val tail = "…_"
        val budget = (limit - utf8ByteCount(tail)).coerceAtLeast(0)
        val head = truncateUtf8Safe(cleaned.first(), budget)
        return head + tail
    }

    /** 字节数统计（UTF-8） */
    fun utf8ByteCount(text: String): Int = text.toByteArray(Charsets.UTF_8).size

    private fun truncateUtf8Safe(text: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        var bytes = 0
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            val part = text.substring(i, i + charCount)
            val b = utf8ByteCount(part)
            if (bytes + b > maxBytes) break
            sb.append(part)
            bytes += b
            i += charCount
        }
        return sb.toString()
    }
}

/**
 * 仅重排某一来源子集在全局已选顺序中的占位：
 * 保持该来源在全局中的槽位位置不变，把来源子集内保留下来的引用按 [newSubsetOrder] 填入这些槽位；
 * 另一来源的槽位与顺序一动不动。
 */
fun reorderSubsetInGlobal(
    global: List<SelectedSkillRef>,
    source: SkillSource,
    newSubsetOrder: List<SelectedSkillRef>
): List<SelectedSkillRef> {
    val slots = global.indices.filter { global[it].source == source }
    if (slots.isEmpty()) return global
    val subsetFiltered = newSubsetOrder.filter { it.source == source }
    val pool = subsetFiltered + slots.drop(subsetFiltered.size).map { global[it] }
    val result = global.toMutableList()
    slots.forEachIndexed { i, globalIdx ->
        if (i < pool.size) result[globalIdx] = pool[i]
    }
    return result
}
