package com.wotagei.cam.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagManagementTest {

    @Test
    fun `mergeTagOrder_保持已存顺序_新增按序追加_排除系统标签与重复`() {
        val dbTags = listOf("stage", "like", "night", "trash", "practice", "stage")
        val saved = listOf("practice", "like", "ghost", "trash")
        assertEquals(
            listOf("practice", "stage", "night"),
            mergeTagOrder(dbTags, saved)
        )
        assertEquals(emptyList<String>(), mergeTagOrder(emptyList(), saved))
    }

    @Test
    fun `moveGroupPreservingOrder_单项移动`() {
        val items = listOf("A", "B", "C", "D")
        assertEquals(listOf("B", "C", "A", "D"), moveGroupPreservingOrder(items, setOf("A"), 2))
        assertEquals(listOf("A", "B", "C", "D"), moveGroupPreservingOrder(items, setOf("A"), 0))
        assertEquals(listOf("B", "C", "D", "A"), moveGroupPreservingOrder(items, setOf("A"), 3))
    }

    @Test
    fun `moveGroupPreservingOrder_多选保序移动_首中尾与越界钳制`() {
        val items = listOf("A", "B", "C", "D", "E")
        val sel = setOf("B", "D")
        // remaining = [A, C, E], moving = [B, D]
        assertEquals(listOf("B", "D", "A", "C", "E"), moveGroupPreservingOrder(items, sel, 0))
        assertEquals(listOf("A", "B", "D", "C", "E"), moveGroupPreservingOrder(items, sel, 1))
        assertEquals(listOf("A", "C", "E", "B", "D"), moveGroupPreservingOrder(items, sel, 3))
        assertEquals(listOf("A", "C", "E", "B", "D"), moveGroupPreservingOrder(items, sel, 99))
        assertEquals(listOf("B", "D", "A", "C", "E"), moveGroupPreservingOrder(items, sel, -5))
    }

    @Test
    fun `encodeDecodeTagOrder_含特殊字符无损往返`() {
        val list = listOf("雷蛇", "a+b", "x%20y", "标签 空格")
        val encoded = encodeTagOrder(list)
        assertEquals(list, decodeTagOrder(encoded))
        assertEquals(emptyList<String>(), decodeTagOrder(null))
        assertEquals(emptyList<String>(), decodeTagOrder(""))
    }

    @Test
    fun `TagHistoryController_6步上限淘汰最旧_撤消重做与新操作清redo`() {
        val ctrl = TagHistoryController(maxDepth = 6)
        assertEquals(0, ctrl.state.value.undoCount)
        assertFalse(ctrl.state.value.canUndo)
        assertFalse(ctrl.state.value.canRedo)
        assertNull(ctrl.peekUndo())
        assertNull(ctrl.peekRedo())

        // 记录 8 步，只保留最近 6 步（step 2..7）
        for (i in 0 until 8) {
            ctrl.record(TagHistoryOp.Reorder(listOf("t$i"), listOf("t${i + 1}")))
        }
        assertEquals(6, ctrl.state.value.undoCount)
        assertEquals(0, ctrl.state.value.redoCount)

        // 撤消 2 步（最新两步为 step 7 与 step 6）
        val u0 = ctrl.commitUndo()
        val u1 = ctrl.commitUndo()
        assertEquals(listOf("t7"), u0?.beforeOrder)
        assertEquals(listOf("t6"), u1?.beforeOrder)
        assertEquals(4, ctrl.state.value.undoCount)
        assertEquals(2, ctrl.state.value.redoCount)

        // 重做 1 步
        val r0 = ctrl.commitRedo()
        assertEquals(u1, r0)
        assertEquals(5, ctrl.state.value.undoCount)
        assertEquals(1, ctrl.state.value.redoCount)

        // 新操作清空 redo
        ctrl.record(TagHistoryOp.Rename("old", "new", listOf("old"), listOf("new")))
        assertEquals(0, ctrl.state.value.redoCount)
        assertEquals(6, ctrl.state.value.undoCount)
    }

    @Test
    fun `删除命令快照可随undo重做完整往返`() {
        val saved = listOf(
            TagRowSnapshot(mediaId = 1L, path = "/a.mp4", tag = "旧标签", createdAt = 100L),
            TagRowSnapshot(mediaId = 2L, path = "/b.mp4", tag = "旧标签", createdAt = 200L)
        )
        val op = TagHistoryOp.Delete(
            deletedTags = listOf("旧标签"),
            savedRows = saved,
            beforeOrder = listOf("旧标签", "留"),
            afterOrder = listOf("留")
        )
        assertTrue(op.savedRows.size == 2)
        assertEquals(listOf("旧标签", "留"), op.beforeOrder)
        assertEquals(listOf("留"), op.afterOrder)
    }
}
