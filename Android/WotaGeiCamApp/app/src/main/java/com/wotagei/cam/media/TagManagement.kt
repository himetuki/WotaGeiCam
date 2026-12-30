package com.wotagei.cam.media

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 标签关联行快照：删除标签时记录，供 6 步撤消无损恢复视频标签绑定 */
data class TagRowSnapshot(
    val mediaId: Long,
    val path: String,
    val tag: String,
    val createdAt: Long
)

/** 标签管理可逆操作命令（外层标签管理态与批量管理弹窗共享同一 6 步历史栈） */
sealed interface TagHistoryOp {
    val beforeOrder: List<String>
    val afterOrder: List<String>

    data class Reorder(
        override val beforeOrder: List<String>,
        override val afterOrder: List<String>
    ) : TagHistoryOp

    data class Rename(
        val oldTag: String,
        val newTag: String,
        override val beforeOrder: List<String>,
        override val afterOrder: List<String>
    ) : TagHistoryOp

    data class Delete(
        val deletedTags: List<String>,
        val savedRows: List<TagRowSnapshot>,
        override val beforeOrder: List<String>,
        override val afterOrder: List<String>
    ) : TagHistoryOp
}

/** 标签历史栈可观测状态（供 JVM 单测与 Compose 订阅） */
data class TagHistoryState(
    val undoCount: Int = 0,
    val redoCount: Int = 0
) {
    val canUndo: Boolean get() = undoCount > 0
    val canRedo: Boolean get() = redoCount > 0
}

/** 6 步（或自定义上限）可逆标签历史栈控制器 */
class TagHistoryController(val maxDepth: Int = 6) {
    init {
        require(maxDepth >= 1) { "maxDepth must be >= 1" }
    }

    private val undoStack = ArrayDeque<TagHistoryOp>()
    private val redoStack = ArrayDeque<TagHistoryOp>()
    private val _state = MutableStateFlow(TagHistoryState())
    val state: StateFlow<TagHistoryState> get() = _state

    private fun publish() {
        _state.value = TagHistoryState(undoCount = undoStack.size, redoCount = redoStack.size)
    }

    fun record(op: TagHistoryOp) {
        undoStack.addLast(op)
        while (undoStack.size > maxDepth) undoStack.removeFirst()
        redoStack.clear()
        publish()
    }

    fun peekUndo(): TagHistoryOp? = undoStack.lastOrNull()
    fun peekRedo(): TagHistoryOp? = redoStack.lastOrNull()

    fun commitUndo(): TagHistoryOp? {
        val op = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(op)
        while (redoStack.size > maxDepth) redoStack.removeFirst()
        publish()
        return op
    }

    fun commitRedo(): TagHistoryOp? {
        val op = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(op)
        while (undoStack.size > maxDepth) undoStack.removeFirst()
        publish()
        return op
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        publish()
    }
}

/** 合并数据库自定义标签与已保存排序：保持 savedOrder 顺序，新增标签按原顺序追加到末尾 */
fun mergeTagOrder(dbTags: List<String>, savedOrder: List<String>): List<String> {
    val available = LinkedHashSet<String>()
    dbTags.forEach { if (TagSpace.isCustom(it)) available.add(it) }
    if (available.isEmpty()) return emptyList()
    val out = ArrayList<String>(available.size)
    val seen = HashSet<String>(available.size)
    savedOrder.forEach { tag ->
        if (tag in available && seen.add(tag)) out.add(tag)
    }
    available.forEach { tag ->
        if (seen.add(tag)) out.add(tag)
    }
    return out
}

/**
 * 单项/多选保序整体移动：
 * 选中的项保持原相对顺序，插入未选中序列 R 的目标槽位 targetIndexInRemaining。
 */
fun moveGroupPreservingOrder(
    items: List<String>,
    selected: Set<String>,
    targetIndexInRemaining: Int
): List<String> {
    if (items.isEmpty() || selected.isEmpty()) return items
    val moving = items.filter { it in selected }
    if (moving.isEmpty()) return items
    val remaining = items.filter { it !in selected }
    val idx = targetIndexInRemaining.coerceIn(0, remaining.size)
    return buildList(items.size) {
        addAll(remaining.subList(0, idx))
        addAll(moving)
        addAll(remaining.subList(idx, remaining.size))
    }
}

/** 轻量无损序列化（纯 JVM 可测，不触碰 android.util / org.json / java.net） */
fun encodeTagOrder(tags: List<String>): String =
    tags.joinToString("\n") { encodeTagToken(it) }

fun decodeTagOrder(raw: String?): List<String> {
    if (raw.isNullOrEmpty()) return emptyList()
    return raw.split('\n').mapNotNull { part ->
        if (part.isEmpty()) null else decodeTagToken(part)
    }.filter { it.isNotEmpty() }
}

private const val HEX_DIGITS = "0123456789ABCDEF"

private fun encodeTagToken(text: String): String {
    val sb = StringBuilder(text.length)
    for (b in text.toByteArray(Charsets.UTF_8)) {
        val v = b.toInt() and 0xFF
        if (v < 0x20 || v >= 0x7F || v == '%'.code || v == '\n'.code || v == '\r'.code) {
            sb.append('%')
            sb.append(HEX_DIGITS[(v shr 4) and 0xF])
            sb.append(HEX_DIGITS[v and 0xF])
        } else {
            sb.append(v.toChar())
        }
    }
    return sb.toString()
}

private fun decodeTagToken(encoded: String): String {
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
        val utf8 = c.toString().toByteArray(Charsets.UTF_8)
        for (b in utf8) bytes.add(b)
        i++
    }
    val arr = ByteArray(bytes.size) { bytes[it] }
    return String(arr, Charsets.UTF_8)
}

/** 自定义标签顺序持久化（独立 SharedPreferences，不改 Room schema） */
class TagOrderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _orderFlow = MutableStateFlow(load())
    val orderFlow: StateFlow<List<String>> get() = _orderFlow

    private fun load(): List<String> = decodeTagOrder(prefs.getString(KEY_ORDER, null))

    fun getOrder(): List<String> = _orderFlow.value

    fun saveOrder(newOrder: List<String>) {
        val normalized = newOrder.filter { TagSpace.isCustom(it) }.distinct()
        prefs.edit().putString(KEY_ORDER, encodeTagOrder(normalized)).apply()
        _orderFlow.value = normalized
    }

    companion object {
        private const val PREFS_NAME = "wota_tag_order"
        private const val KEY_ORDER = "custom_tag_order"
    }
}
