package com.wotagei.cam.skill

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 技数据持久化接口（生产用 SharedPreferences，单测用内存实现） */
interface SkillStorage {
    fun load(): SkillStoreState
    fun save(state: SkillStoreState)
}

/** 内存存储实现（JVM 单测直打） */
class InMemorySkillStorage(initial: SkillStoreState = SkillStoreState()) : SkillStorage {
    private var stored: SkillStoreState = initial
    override fun load(): SkillStoreState = stored
    override fun save(state: SkillStoreState) {
        stored = state
    }
}

/** SharedPreferences 持久化实现（独立文件 `wota_skills_v1`，不改 Room Schema） */
class PrefsSkillStorage(context: Context) : SkillStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): SkillStoreState {
        val fetched = prefs.getBoolean(KEY_FETCHED, false)
        val wiki = decodeRecords(prefs.getString(KEY_WIKI, null)).mapNotNull { fields ->
            if (fields.size < 2) return@mapNotNull null
            val raw = fields[0]
            val canonical = fields[1]
            val custom = fields.getOrNull(2)?.takeIf { it.isNotEmpty() }
            if (raw.isEmpty()) null else WikiSkillEntry(raw, canonical.ifEmpty { raw }, custom)
        }
        val my = decodeRecords(prefs.getString(KEY_MY, null)).mapNotNull { fields ->
            if (fields.size < 2) return@mapNotNull null
            val id = fields[0]
            val name = fields[1]
            if (id.isEmpty() || name.isEmpty()) null else MySkillEntry(id, name)
        }
        val selected = decodeRecords(prefs.getString(KEY_SELECTED, null)).mapNotNull { fields ->
            if (fields.size < 2) return@mapNotNull null
            val source = runCatching { SkillSource.valueOf(fields[0]) }.getOrNull() ?: return@mapNotNull null
            val key = fields[1]
            if (key.isEmpty()) null else SelectedSkillRef(source, key)
        }
        return SkillStoreState(
            wikiFetched = fetched,
            wikiEntries = wiki,
            myEntries = my,
            selectedRefs = selected
        )
    }

    override fun save(state: SkillStoreState) {
        val wikiRaw = encodeRecords(state.wikiEntries.map { listOf(it.rawTitle, it.canonicalName, it.customName.orEmpty()) })
        val myRaw = encodeRecords(state.myEntries.map { listOf(it.id, it.name) })
        val selRaw = encodeRecords(state.selectedRefs.map { listOf(it.source.name, it.key) })
        prefs.edit()
            .putBoolean(KEY_FETCHED, state.wikiFetched)
            .putString(KEY_WIKI, wikiRaw)
            .putString(KEY_MY, myRaw)
            .putString(KEY_SELECTED, selRaw)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "wota_skills_v1"
        private const val KEY_FETCHED = "wiki_fetched"
        private const val KEY_WIKI = "wiki_entries"
        private const val KEY_MY = "my_entries"
        private const val KEY_SELECTED = "selected_refs"
    }
}

private const val REC_SEP = '\u001E'
private const val FIELD_SEP = '\u001F'
private const val HEX = "0123456789ABCDEF"

internal fun encodeRecords(records: List<List<String>>): String {
    if (records.isEmpty()) return ""
    return records.joinToString(REC_SEP.toString()) { fields ->
        fields.joinToString(FIELD_SEP.toString()) { escapeToken(it) }
    }
}

internal fun decodeRecords(raw: String?): List<List<String>> {
    if (raw.isNullOrEmpty()) return emptyList()
    return raw.split(REC_SEP).map { rec ->
        rec.split(FIELD_SEP).map { unescapeToken(it) }
    }
}

private fun escapeToken(text: String): String {
    val sb = StringBuilder(text.length)
    for (b in text.toByteArray(Charsets.UTF_8)) {
        val v = b.toInt() and 0xFF
        if (v < 0x20 || v >= 0x7F || v == '%'.code || v == REC_SEP.code || v == FIELD_SEP.code || v == '\n'.code || v == '\r'.code) {
            sb.append('%')
            sb.append(HEX[(v shr 4) and 0xF])
            sb.append(HEX[v and 0xF])
        } else {
            sb.append(v.toChar())
        }
    }
    return sb.toString()
}

private fun unescapeToken(encoded: String): String {
    val bytes = ArrayList<Byte>(encoded.length)
    var i = 0
    while (i < encoded.length) {
        val c = encoded[i]
        if (c == '%' && i + 2 < encoded.length) {
            val hi = Character.digit(encoded[i + 1], 16)
            val lo = Character.digit(encoded[i + 2], 16)
            if (hi >= 0 && lo >= 0) {
                bytes.add(((hi shl 4) or lo).toByte())
                i += 3
                continue
            }
        }
        for (b in c.toString().toByteArray(Charsets.UTF_8)) bytes.add(b)
        i++
    }
    val arr = ByteArray(bytes.size) { bytes[it] }
    return String(arr, Charsets.UTF_8)
}

/**
 * 技数据仓库（纯逻辑与状态管理，不碰网络、不碰生命周期）：
 * - Wiki 列表：按需由 [WikiCategoryFetcher] 拉取后调用 [mergeFetchedWikiTitles] 写入；
 * - 我的列表：用户创建/存到我的/删除/重排；
 * - 已选列表：记录唯一真源，录制文件名前缀按 [selectedRefs] 顺序实时生成；
 *   录制结束后不清空，方便多次 NG 重录沿用前缀。
 */
class SkillRepository(private val storage: SkillStorage) {

    private val lock = Any()
    private val _state = MutableStateFlow(storage.load())
    val state: StateFlow<SkillStoreState> get() = _state

    private fun update(transform: (SkillStoreState) -> SkillStoreState) {
        synchronized(lock) {
            val cur = _state.value
            val next = transform(cur)
            if (next != cur) {
                _state.value = next
                storage.save(next)
            }
        }
    }

    /** 合并拉取到的 Wiki 原始标题：按 rawTitle 去重；已存在条目保留用户 customName（不恢复原名、不重复添加） */
    fun mergeFetchedWikiTitles(rawTitles: List<String>): Int {
        var added = 0
        update { st ->
            val existing = st.wikiEntries.map { it.rawTitle }.toHashSet()
            val list = st.wikiEntries.toMutableList()
            for (raw in rawTitles) {
                val key = raw.trim()
                if (key.isEmpty() || !existing.add(key)) continue
                val canonical = WikiSkillNameParser.parseCanonicalName(key)
                list.add(WikiSkillEntry(rawTitle = key, canonicalName = canonical.ifEmpty { key }, customName = null))
                added++
            }
            st.copy(wikiFetched = true, wikiEntries = list)
        }
        return added
    }

    /** 重命名 Wiki 技显示名（不影响已选引用 key=rawTitle，已选页自动同步新名） */
    fun renameWikiEntry(rawTitle: String, newName: String): Boolean {
        val clean = newName.trim()
        if (clean.isEmpty() || clean.length > 60) return false
        var changed = false
        update { st ->
            val idx = st.wikiEntries.indexOfFirst { it.rawTitle == rawTitle }
            if (idx < 0) return@update st
            val old = st.wikiEntries[idx]
            val nextCustom = clean.takeIf { it != old.canonicalName }
            if (nextCustom == old.customName) return@update st
            changed = true
            val list = st.wikiEntries.toMutableList()
            list[idx] = old.copy(customName = nextCustom)
            st.copy(wikiEntries = list)
        }
        return changed
    }

    /** 批量将 Wiki 技保存到「我的」（同名跳过，返回新增数量） */
    fun saveWikiToMy(rawTitles: Collection<String>): Int {
        var added = 0
        update { st ->
            val existingNames = st.myEntries.map { it.name }.toMutableSet()
            val list = st.myEntries.toMutableList()
            var seq = nextMySeq(list)
            for (raw in rawTitles) {
                val entry = st.wikiEntries.firstOrNull { it.rawTitle == raw } ?: continue
                val name = entry.displayName.trim()
                if (name.isEmpty() || !existingNames.add(name)) continue
                list.add(MySkillEntry(id = "my_${seq++}", name = name))
                added++
            }
            st.copy(myEntries = list)
        }
        return added
    }

    /** 创建「我的」技条目；空/过长/重名返回 null */
    fun createMyEntry(rawName: String): MySkillEntry? {
        val name = rawName.trim()
        if (name.isEmpty() || name.length > 40) return null
        var created: MySkillEntry? = null
        update { st ->
            if (st.myEntries.any { it.name.equals(name, ignoreCase = true) }) return@update st
            val entry = MySkillEntry(id = "my_${nextMySeq(st.myEntries)}", name = name)
            created = entry
            st.copy(myEntries = st.myEntries + entry)
        }
        return created
    }

    /** 从「我的」删除条目，并同步清理已选项中指向它们的失效引用 */
    fun deleteMyEntries(ids: Set<String>) {
        if (ids.isEmpty()) return
        update { st ->
            st.copy(
                myEntries = st.myEntries.filterNot { it.id in ids },
                selectedRefs = st.selectedRefs.filterNot { it.source == SkillSource.MY && it.key in ids }
            )
        }
    }

    /** 重排「我的」列表 */
    fun reorderMyEntries(orderedIds: List<String>) {
        update { st ->
            val byId = st.myEntries.associateBy { it.id }
            val out = ArrayList<MySkillEntry>(st.myEntries.size)
            val seen = HashSet<String>()
            for (id in orderedIds) {
                val e = byId[id] ?: continue
                if (seen.add(id)) out.add(e)
            }
            st.myEntries.forEach { if (seen.add(it.id)) out.add(it) }
            if (out == st.myEntries) st else st.copy(myEntries = out)
        }
    }

    /** 切换已选：未选则按顺序追加到末尾，已选则移除 */
    fun toggleSelect(ref: SelectedSkillRef) {
        update { st ->
            val cur = st.selectedRefs
            val next = if (ref in cur) cur - ref else cur + ref
            st.copy(selectedRefs = next)
        }
    }

    /** 确认当前是否已选 */
    fun isSelected(ref: SelectedSkillRef): Boolean = ref in _state.value.selectedRefs

    /** 仅从已选中移除（不改动 Wiki / 我的源列表） */
    fun removeFromSelected(refs: Collection<SelectedSkillRef>) {
        if (refs.isEmpty()) return
        val drop = refs.toSet()
        update { st ->
            st.copy(selectedRefs = st.selectedRefs.filterNot { it in drop })
        }
    }

    /** 根 `已选` 全局重排 */
    fun reorderGlobalSelected(newOrder: List<SelectedSkillRef>) {
        update { st ->
            val validSet = st.selectedRefs.toSet()
            val clean = newOrder.filter { it in validSet }.distinct()
            val remaining = st.selectedRefs.filterNot { it in clean }
            val merged = clean + remaining
            if (merged == st.selectedRefs) st else st.copy(selectedRefs = merged)
        }
    }

    /** 子列表（Wiki 本页已选 / 我的本页已选）保占位重排：保留全局中另一来源的槽位 */
    fun reorderSourceSelected(source: SkillSource, newSubsetOrder: List<SelectedSkillRef>) {
        update { st ->
            val merged = reorderSubsetInGlobal(st.selectedRefs, source, newSubsetOrder)
            if (merged == st.selectedRefs) st else st.copy(selectedRefs = merged)
        }
    }

    /** 解析一条已选引用的当前显示名（找不到返回 null） */
    fun resolveDisplayName(state: SkillStoreState, ref: SelectedSkillRef): String? = when (ref.source) {
        SkillSource.WIKI -> state.wikiEntries.firstOrNull { it.rawTitle == ref.key }?.displayName
        SkillSource.MY -> state.myEntries.firstOrNull { it.id == ref.key }?.name
    }

    /** 当前已选列表按顺序解析出的显示名列表（有效且非空） */
    fun selectedDisplayNames(state: SkillStoreState = _state.value): List<String> =
        state.selectedRefs.mapNotNull { ref ->
            resolveDisplayName(state, ref)?.takeIf { it.isNotBlank() }
        }

    /** 当前录制文件名前缀（UTF-8 160 字节保护） */
    fun currentFileNamePrefix(): String =
        WikiSkillNameParser.buildSkillFileNamePrefix(selectedDisplayNames(_state.value))

    /** 当前已选引用的 1-based 全局序号表 */
    fun globalIndices(state: SkillStoreState = _state.value): Map<SelectedSkillRef, Int> {
        val map = LinkedHashMap<SelectedSkillRef, Int>(state.selectedRefs.size)
        state.selectedRefs.forEachIndexed { idx, ref -> map[ref] = idx + 1 }
        return map
    }

    private fun nextMySeq(entries: List<MySkillEntry>): Int {
        var max = 0
        for (e in entries) {
            if (e.id.startsWith("my_")) {
                val n = e.id.removePrefix("my_").toIntOrNull() ?: 0
                if (n > max) max = n
            }
        }
        return max + 1
    }

    companion object {
        @Volatile
        private var instance: SkillRepository? = null

        fun get(context: Context): SkillRepository =
            instance ?: synchronized(this) {
                instance ?: SkillRepository(PrefsSkillStorage(context.applicationContext)).also { instance = it }
            }

        /** 搜索过滤 Wiki 列表：未经拉取过时绝不返回任何远端/缓存搜索结果 */
        fun filterWiki(state: SkillStoreState, query: String): List<WikiSkillEntry> {
            if (!state.wikiFetched) return emptyList()
            return state.wikiEntries.filter {
                WikiSkillNameParser.matchesSkillQuery(query, it.displayName, it.rawTitle)
            }
        }

        /** 搜索过滤「我的」列表 */
        fun filterMy(state: SkillStoreState, query: String): List<MySkillEntry> =
            state.myEntries.filter { WikiSkillNameParser.matchesSkillQuery(query, it.name) }
    }
}
