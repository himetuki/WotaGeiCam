package com.wotagei.cam.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.wotagei.cam.R
import com.wotagei.cam.ui.theme.MonoStyle
import kotlin.math.abs

/**
 * 标签批量管理液态玻璃弹窗：
 * - 多选 + 单项/多选保序拖拽排序（整组移动只计 1 步历史）；
 * - 勾选删除（无单行删除按钮，带二次确认）；
 * - 重命名（仅单选 1 项时可用，禁止批量重命名）；
 * - 撤消/重做（与外层标签管理态共享同一个 6 步历史栈）。
 */
@Composable
fun TagBatchManageDialog(
    tags: List<String>,
    tagCounts: Map<String, Int>,
    history: TagHistoryController,
    ops: MediaOps,
    onDismiss: () -> Unit,
    onTagRenamed: (oldTag: String, newTag: String) -> Unit = { _, _ -> }
) {
    val historyState by history.state.collectAsState()
    val currentTags by rememberUpdatedState(tags)
    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    var draftTags by remember { mutableStateOf(tags) }
    var draggingTag by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val rowSpacingPx = remember(density) { with(density) { 4.dp.toPx() } }
    val fallbackRowPx = remember(density) { with(density) { 40.dp.toPx() } }
    val dragThresholdPx = remember(density) { with(density) { 8.dp.toPx() } }

    LaunchedEffect(tags) {
        val alive = tags.toSet()
        if (!alive.containsAll(selectedTags)) selectedTags = selectedTags.intersect(alive)
        if (draggingTag == null) draftTags = tags
    }

    val dragGroup: Set<String> = draggingTag?.let { d ->
        if (d in selectedTags && selectedTags.size >= 2) selectedTags else setOf(d)
    } ?: emptySet()

    fun rowTopOf(target: String): Float {
        var y = 0f
        for (t in draftTags) {
            if (t == target) return y
            y += (rowHeights[t]?.toFloat() ?: fallbackRowPx) + rowSpacingPx
        }
        return 0f
    }

    fun computeTargetSlot(dragged: String, group: Set<String>, offsetY: Float): Int {
        val remaining = draftTags.filter { it !in group }
        val draggedCenter = rowTopOf(dragged) + (rowHeights[dragged]?.toFloat() ?: fallbackRowPx) / 2f + offsetY
        var slot = 0
        for (r in remaining) {
            val rCenter = rowTopOf(r) + (rowHeights[r]?.toFloat() ?: fallbackRowPx) / 2f
            if (draggedCenter > rCenter) slot++ else break
        }
        return slot
    }

    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 340.dp, maxWidth = 400.dp) {
        // 顶栏：标题 + 已选计数 + 撤消 / 重做 + 关闭
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(start = 14.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.gallery_tag_batch_title),
                style = TextStyle(
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                ),
                color = Color(0xFFF8FAFC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${selectedTags.size}/${draftTags.size}",
                style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                color = Color(0xFF93C5FD),
                maxLines = 1
            )
            Spacer(Modifier.width(6.dp))
            CompactTextButton(
                label = "↶ ${stringResource(R.string.gallery_tag_undo)}",
                enabled = historyState.canUndo,
                accent = false,
                danger = false,
                onClick = {
                    val op = history.peekUndo()
                    if (op is TagHistoryOp.Rename) onTagRenamed(op.newTag, op.oldTag)
                    ops.undoTagOp(history)
                }
            )
            Spacer(Modifier.width(4.dp))
            CompactTextButton(
                label = "${stringResource(R.string.gallery_tag_redo)} ↷",
                enabled = historyState.canRedo,
                accent = false,
                danger = false,
                onClick = {
                    val op = history.peekRedo()
                    if (op is TagHistoryOp.Rename) onTagRenamed(op.oldTag, op.newTag)
                    ops.redoTagOp(history)
                }
            )
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        GalleryDialogDivider()
        // 工具动作栏：全选/取消全选 | 重命名（仅单选1项可用） | 删除（无单行删除钮）
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val allSelected = draftTags.isNotEmpty() && selectedTags.size == draftTags.size
            CompactTextButton(
                label = stringResource(
                    if (allSelected) R.string.gallery_tag_unselect_all else R.string.gallery_tag_select_all
                ),
                enabled = draftTags.isNotEmpty(),
                accent = false,
                danger = false,
                onClick = {
                    selectedTags = if (allSelected) emptySet() else draftTags.toSet()
                }
            )
            Spacer(Modifier.weight(1f))
            CompactTextButton(
                label = stringResource(R.string.gallery_rename_title),
                icon = Icons.Outlined.Edit,
                enabled = selectedTags.size == 1,
                accent = false,
                danger = false,
                onClick = { renameTarget = selectedTags.singleOrNull() }
            )
            CompactTextButton(
                label = stringResource(R.string.gallery_select_delete),
                icon = Icons.Outlined.DeleteOutline,
                enabled = selectedTags.isNotEmpty(),
                accent = false,
                danger = true,
                onClick = { confirmDelete = true }
            )
        }
        GalleryDialogDivider(alpha = 0.16f)
        // 列表：勾选 + 名称 + 视频数 + 拖拽手柄（无单行删除按钮）
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (draftTags.isEmpty()) {
                Text(
                    text = stringResource(R.string.gallery_tag_none),
                    style = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp),
                    color = Color(0xFF94A3B8),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp)
                )
            } else {
                draftTags.forEach { tag ->
                    val checked = tag in selectedTags
                    val isDragging = draggingTag == tag
                    val isGroupMate = draggingTag != null && tag in dragGroup && tag != draggingTag
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp)
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                                alpha = if (isGroupMate) 0.45f else 1f
                            }
                            .onSizeChanged { rowHeights[tag] = it.height }
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isDragging -> Color(0xFF2563EB).copy(alpha = 0.26f)
                                    checked -> Color(0xFF2563EB).copy(alpha = 0.12f)
                                    else -> Color.White.copy(alpha = 0.04f)
                                }
                            )
                            .border(
                                0.75.dp,
                                when {
                                    isDragging -> Color(0xFF60A5FA).copy(alpha = 0.85f)
                                    checked -> Color(0xFF60A5FA).copy(alpha = 0.45f)
                                    else -> Color.White.copy(alpha = 0.08f)
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                selectedTags = if (checked) selectedTags - tag else selectedTags + tag
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (checked) Color(0xFF2563EB) else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (checked) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.32f),
                                    RoundedCornerShape(5.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tag,
                            style = TextStyle(
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color(0xFFF1F5F9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isDragging && dragGroup.size >= 2) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.gallery_tag_move_group_fmt, dragGroup.size),
                                style = TextStyle(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                                color = Color(0xFFBFDBFE),
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = (tagCounts[tag] ?: 0).toString(),
                            style = MonoStyle.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                            color = Color(0xFF94A3B8),
                            maxLines = 1
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isDragging) Color(0xFF2563EB).copy(alpha = 0.34f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .pointerInput(tag) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingTag = tag
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            if (draggingTag != null) dragOffsetY += dragAmount.y
                                        },
                                        onDragEnd = {
                                            val dragged = draggingTag
                                            val offset = dragOffsetY
                                            draggingTag = null
                                            dragOffsetY = 0f
                                            if (dragged != null && abs(offset) > dragThresholdPx) {
                                                val group = if (dragged in selectedTags && selectedTags.size >= 2) {
                                                    selectedTags
                                                } else {
                                                    setOf(dragged)
                                                }
                                                val slot = computeTargetSlot(dragged, group, offset)
                                                val reordered = moveGroupPreservingOrder(draftTags, group, slot)
                                                if (reordered != draftTags) {
                                                    val base = currentTags
                                                    draftTags = reordered
                                                    ops.reorderTags(base, reordered, history) { result ->
                                                        if (result !is TagOpResult.Ok) draftTags = base
                                                    }
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            draggingTag = null
                                            dragOffsetY = 0f
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DragHandle,
                                contentDescription = null,
                                tint = if (isDragging) Color(0xFFBFDBFE) else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { oldTag ->
        TagRenameDialog(
            oldTag = oldTag,
            existingTags = draftTags,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                val normalized = TagSpace.normalize(newName)
                renameTarget = null
                if (normalized != null && normalized != oldTag) {
                    onTagRenamed(oldTag, normalized)
                    ops.renameTag(oldTag, normalized, currentTags, history)
                }
            }
        )
    }

    if (confirmDelete) {
        val targets = draftTags.filter { it in selectedTags }
        if (targets.isNotEmpty()) {
            TagDeleteConfirmDialog(
                tags = targets,
                onDismiss = { confirmDelete = false },
                onConfirm = {
                    confirmDelete = false
                    selectedTags = selectedTags - targets.toSet()
                    ops.deleteTags(targets, currentTags, history)
                }
            )
        } else {
            confirmDelete = false
        }
    }
}

@Composable
private fun CompactTextButton(
    label: String,
    enabled: Boolean,
    accent: Boolean,
    danger: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(7.dp)
    val contentColor = when {
        !enabled -> Color.White.copy(alpha = 0.28f)
        danger -> Color(0xFFFCA5A5)
        accent -> Color(0xFFBFDBFE)
        else -> Color(0xFFE2E8F0)
    }
    val bg = when {
        !enabled -> Color.White.copy(alpha = 0.03f)
        danger -> Color(0xFFDC2626).copy(alpha = 0.22f)
        accent -> Color(0xFF2563EB).copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val edge = when {
        !enabled -> Color.White.copy(alpha = 0.08f)
        danger -> Color(0xFFF87171).copy(alpha = 0.45f)
        accent -> Color(0xFF60A5FA).copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    Row(
        Modifier
            .height(26.dp)
            .clip(shape)
            .background(bg)
            .border(0.75.dp, edge, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label,
            style = TextStyle(fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1
        )
    }
}

/** 重命名标签小弹窗（外层与批量管理弹窗共用） */
@Composable
fun TagRenameDialog(
    oldTag: String,
    existingTags: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember(oldTag) { mutableStateOf(oldTag) }
    val normalized = TagSpace.normalize(input)
    val duplicate = normalized != null && normalized != oldTag && normalized in existingTags
    val invalidMsg = when {
        input.trim().isNotEmpty() && normalized == null -> stringResource(R.string.media_tag_invalid)
        duplicate -> stringResource(R.string.gallery_tag_exists)
        else -> null
    }
    val canConfirm = normalized != null && !duplicate && normalized != oldTag

    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 256.dp, maxWidth = 304.dp) {
        GalleryDialogHeader(
            title = stringResource(R.string.gallery_tag_rename_title),
            badge = null,
            onClose = onDismiss
        )
        Spacer(Modifier.height(10.dp))
        val inputShape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(38.dp)
                .clip(inputShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(
                    0.75.dp,
                    if (invalidMsg != null) Color(0xFFF87171) else Color.White.copy(alpha = 0.16f),
                    inputShape
                )
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, color = Color(0xFFF8FAFC)),
                singleLine = true,
                cursorBrush = SolidColor(Color(0xFF60A5FA)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm(input) })
            )
        }
        if (invalidMsg != null) {
            Text(
                text = invalidMsg,
                style = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp),
                color = Color(0xFFFCA5A5),
                modifier = Modifier.padding(start = 16.dp, top = 5.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        GalleryDialogDivider()
        GalleryDialogActions(
            onCancel = onDismiss,
            onConfirm = { onConfirm(input) },
            confirmEnabled = canConfirm
        )
    }
}

/** 删除标签二次确认小弹窗 */
@Composable
fun TagDeleteConfirmDialog(
    tags: List<String>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    GalleryGlassDialog(onDismiss = onDismiss, minWidth = 260.dp, maxWidth = 316.dp) {
        GalleryDialogHeader(
            title = stringResource(R.string.gallery_tag_delete_title),
            badge = null,
            onClose = onDismiss
        )
        Text(
            text = if (tags.size == 1) {
                stringResource(R.string.gallery_tag_delete_msg_one, tags.single())
            } else {
                stringResource(R.string.gallery_tag_delete_msg_many, tags.size)
            },
            style = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
            color = Color(0xFFCBD5E1),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp)
        )
        GalleryDialogDivider()
        GalleryDialogActions(
            onCancel = onDismiss,
            onConfirm = onConfirm,
            confirmColor = Color(0xFFDC2626)
        )
    }
}
