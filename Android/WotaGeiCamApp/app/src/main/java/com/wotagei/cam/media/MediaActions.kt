package com.wotagei.cam.media

import android.annotation.SuppressLint
import android.app.Activity
import android.app.RecoverableSecurityException
import android.app.RemoteAction
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import com.wotagei.cam.diag.Diag as Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.room.withTransaction
import com.wotagei.cam.core.WotaStorage
import com.wotagei.cam.core.isMediaStoreVideoUri
import com.wotagei.cam.player.TrackSync
import com.wotagei.cam.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 媒体库写操作日志锚点（launchOp 的失败兜底记日志用） */
private const val TAG = "WotaMedia"

/**
 * 媒体库写操作（收藏 / tag / 回收站 / 删除 / 重命名 / 分享入口）。
 *
 * 删除两条路都实现：
 * - API 30+：`MediaStore.createTrashRequest` / `createDeleteRequest` 批量授权；
 * - API 29：`resolver.delete/update` 抛 [RecoverableSecurityException]，取 `RemoteAction` 的 IntentSender 走授权回路。
 *
 * 授权必须由 Activity 侧起 Result，所以方法返回 [MediaOp]，由 UI 门面 [MediaOps] 启动 IntentSender 并回填结果。
 */
class MediaActions private constructor(
    private val app: Context,
    private val repo: MediaRepo,
    private val scope: CoroutineScope
) {

    private val dao get() = repo.db().tagDao()
    private val trashDao get() = repo.db().trashDao()
    private val seriesDao get() = repo.db().seriesDao()

    /**
     * 彻底删除的独立所有者（R09）：从首次不可逆删除起，物理删除、sidecar 清理、
     * Room 清账与刷新闸门都由它负责。不能借用调用屏的 `rememberCoroutineScope` ——
     * 用户删到一半退页就会把不可逆动作取消在半路。
     *
     * 跑在 Main.immediate 是**刻意**的：`pop`（导航出栈）与 Compose 状态写回一直由删除收尾
     * 在调用方主线程上执行，换到后台线程会踩 NavController 的线程约束。真正碰盘的三段
     * （contentResolver.delete / sidecar / Room 事务与缩略图）各自 `withContext(Dispatchers.IO)`，
     * 主线程上不会发生文件 IO。
     */
    private val deleteOwner = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 授权后续链路里再次冒出的请求（批量删到第 N 个才需要授权）经此回调重投 UI */
    var opSink: ((MediaOp) -> Unit)? = null

    // region 收藏 / tag

    suspend fun setLike(clip: VideoClip, liked: Boolean): MediaOp = writeTag(clip, TagSpace.LIKE, liked)

    suspend fun addTag(clip: VideoClip, rawTag: String): MediaOp {
        val tag = TagSpace.normalize(rawTag) ?: return MediaOp.Message(R.string.media_tag_invalid)
        return writeTag(clip, tag, true)
    }

    suspend fun removeTag(clip: VideoClip, tag: String): MediaOp = writeTag(clip, tag, false)

    /** 保留现有 Room schema；同号的离线卷已有标签时也不能被 REPLACE 覆盖。 */
    private suspend fun writeTag(clip: VideoClip, tag: String, add: Boolean): MediaOp {
        val applied = withContext(Dispatchers.IO) {
            if (!repo.canWriteLedgerFor(clip)) return@withContext false
            val paths = clip.tagPathKeys()
            if (add) {
                val row = MediaTag(mediaId = clip.id, path = clip.tagPathForWrite(), tag = tag,
                    createdAt = System.currentTimeMillis())
                dao.insertUnclaimed(row) != -1L || dao.rowsOf(clip.id).any { it.tag == tag && it.path in paths }
            } else {
                dao.deleteForPaths(clip.id, tag, paths.toList())
                true
            }
        }
        if (!applied) {
            Log.w(TAG, "台账写入被拒：mediaId=${clip.id} 无法确认所选行仍是唯一归属")
            return MediaOp.Message(R.string.gallery_row_ambiguous)
        }
        repo.invalidate()
        return MediaOp.Done
    }

    // endregion

    // region 标签管理（排序 / 重命名 / 删除 / 6步可逆撤消重做）

    suspend fun reorderTags(
        beforeOrder: List<String>,
        afterOrder: List<String>,
        history: TagHistoryController
    ): TagOpResult {
        val cleanBefore = beforeOrder.filter { TagSpace.isCustom(it) }.distinct()
        val cleanAfter = afterOrder.filter { TagSpace.isCustom(it) }.distinct()
        if (cleanAfter == cleanBefore) return TagOpResult.NoChange
        withContext(Dispatchers.IO) {
            repo.updateTagOrder(cleanAfter)
        }
        history.record(TagHistoryOp.Reorder(beforeOrder = cleanBefore, afterOrder = cleanAfter))
        repo.invalidate()
        return TagOpResult.Ok
    }

    suspend fun renameTag(
        oldTag: String,
        rawNewTag: String,
        currentOrder: List<String>,
        history: TagHistoryController
    ): TagOpResult {
        if (!TagSpace.isCustom(oldTag)) return TagOpResult.Error(R.string.media_tag_invalid)
        val newTag = TagSpace.normalize(rawNewTag) ?: return TagOpResult.Error(R.string.media_tag_invalid)
        if (newTag == oldTag) return TagOpResult.NoChange
        val cleanBefore = currentOrder.filter { TagSpace.isCustom(it) }.distinct()
        if (newTag in cleanBefore) return TagOpResult.Error(R.string.gallery_tag_exists)
        val cleanAfter = cleanBefore.map { if (it == oldTag) newTag else it }
        val updated = withContext(Dispatchers.IO) {
            val count = repo.db().withTransaction {
                dao.renameTagEverywhere(oldTag, newTag)
            }
            repo.updateTagOrder(cleanAfter)
            count
        }
        if (updated > 0) {
            history.record(
                TagHistoryOp.Rename(
                    oldTag = oldTag,
                    newTag = newTag,
                    beforeOrder = cleanBefore,
                    afterOrder = cleanAfter
                )
            )
        }
        repo.invalidate()
        return if (updated > 0) TagOpResult.Ok else TagOpResult.NoChange
    }

    suspend fun deleteTags(
        tagsToDelete: List<String>,
        currentOrder: List<String>,
        history: TagHistoryController
    ): TagOpResult {
        val targets = tagsToDelete.filter { TagSpace.isCustom(it) }.distinct()
        if (targets.isEmpty()) return TagOpResult.NoChange
        val cleanBefore = currentOrder.filter { TagSpace.isCustom(it) }.distinct()
        val targetSet = targets.toSet()
        val cleanAfter = cleanBefore.filter { it !in targetSet }
        val savedRows = withContext(Dispatchers.IO) {
            repo.db().withTransaction {
                val rows = dao.rowsByTags(targets).map {
                    TagRowSnapshot(mediaId = it.mediaId, path = it.path, tag = it.tag, createdAt = it.createdAt)
                }
                dao.deleteTagsEverywhere(targets)
                repo.updateTagOrder(cleanAfter)
                rows
            }
        }
        history.record(
            TagHistoryOp.Delete(
                deletedTags = targets,
                savedRows = savedRows,
                beforeOrder = cleanBefore,
                afterOrder = cleanAfter
            )
        )
        repo.invalidate()
        return TagOpResult.Ok
    }

    suspend fun undoTagOp(history: TagHistoryController): TagOpResult {
        val op = history.peekUndo() ?: return TagOpResult.NoChange
        withContext(Dispatchers.IO) {
            repo.db().withTransaction {
                when (op) {
                    is TagHistoryOp.Reorder -> Unit
                    is TagHistoryOp.Rename -> dao.renameTagEverywhere(op.newTag, op.oldTag)
                    is TagHistoryOp.Delete -> dao.insertAllIgnore(
                        op.savedRows.map {
                            MediaTag(mediaId = it.mediaId, path = it.path, tag = it.tag, createdAt = it.createdAt)
                        }
                    )
                }
            }
            repo.updateTagOrder(op.beforeOrder)
        }
        history.commitUndo()
        repo.invalidate()
        return TagOpResult.Ok
    }

    suspend fun redoTagOp(history: TagHistoryController): TagOpResult {
        val op = history.peekRedo() ?: return TagOpResult.NoChange
        withContext(Dispatchers.IO) {
            repo.db().withTransaction {
                when (op) {
                    is TagHistoryOp.Reorder -> Unit
                    is TagHistoryOp.Rename -> dao.renameTagEverywhere(op.oldTag, op.newTag)
                    is TagHistoryOp.Delete -> dao.deleteTagsEverywhere(op.deletedTags)
                }
            }
            repo.updateTagOrder(op.afterOrder)
        }
        history.commitRedo()
        repo.invalidate()
        return TagOpResult.Ok
    }

    // endregion

    // region 重命名

    suspend fun rename(clip: VideoClip, rawName: String): MediaOp {
        val name = rawName.trim()
        if (name.isEmpty()) return MediaOp.Message(R.string.media_name_empty)
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, ensureSuffix(name, clip.name))
        }
        return try {
            val oldPath = clip.dataPath
            val rows = withContext(Dispatchers.IO) {
                // 不能用可能陈旧的 clip.dataPath 搬身份：同 ID 已复用时，旧标签必须保持不匹配。
                val before = queryDataPath(clip.uri)
                withContext(NonCancellable) {
                    val changed = app.contentResolver.update(clip.uri, values, null, null)
                    if (changed > 0 && before != null) {
                        // 只信成功后回查的真实 DATA；撞名后缀/清洗结果不能由请求名称推断。
                        queryDataPath(clip.uri)?.let { after -> dao.movePathAfterRename(clip.id, before, after) }
                    }
                    changed
                }
            }
            if (rows > 0) {
                repo.invalidate()
                // MediaStore 改 DISPLAY_NAME 会连底层文件一起改名：sidecar（被抽帧位次档案）
                // 必须跟着搬，否则改名后位次档案脱钩（旧名孤儿 + 新片无档案）。
                // 撞名时 MediaStore 自行加序号后缀且 update 仍报成功，请求名不可信——
                // 与录制路（CameraScreen.stopInternal）同口径：回查真实名，回查失败退回请求名
                if (oldPath != null) withContext(Dispatchers.IO) {
                    val actualName = (queryDisplayName(clip.uri)
                        ?: values.getAsString(MediaStore.MediaColumns.DISPLAY_NAME))
                        // 回退名来自用户输入：MediaStore 自己会消毒，拼路径的这边不能裸用
                        //（`/`、`..` 能把 sidecar 挪出本应用目录，甚至指向别处的同名档案）
                        ?.substringAfterLast('/')
                        ?.takeIf { it.isNotBlank() && it != "." && it != ".." }
                    if (actualName != null) {
                        val dir = oldPath.substringBeforeLast('/', "")
                        val newPath = if (dir.isEmpty()) actualName else "$dir/$actualName"
                        com.wotagei.cam.record.ArcDropLog.renameFor(oldPath, newPath)
                    }
                }
                MediaOp.Done
            } else {
                MediaOp.Message(deniedRes(R.string.media_rename_failed))
            }
        } catch (se: SecurityException) {
            // 改动别人的文件只能走系统授权框，那个框的语言与横屏布局都不归我们管，用户明确不要它：报失败即可
            MediaOp.Message(deniedRes(R.string.media_rename_failed))
        }
    }

    private fun ensureSuffix(name: String, oldName: String): String {
        val ext = oldName.substringAfterLast('.', "")
        return if (ext.isEmpty() || name.endsWith(".$ext", ignoreCase = true)) name else "$name.$ext"
    }

    @Suppress("DEPRECATION") // DATA 只用于受控改名前后确认身份，不以请求名称猜测路径。
    private fun queryDataPath(uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(MediaStore.Video.Media.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    /** 改名后回查真实 DISPLAY_NAME：MediaStore 撞名会自行加序号后缀，拼装名与落盘名可能分叉 */
    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver.query(
            uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null
        )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null }
    }.getOrNull()

    // endregion

    // region 回收站

    /**
     * 进回收站（需求「回收站」）。
     * API 30+ 优先**直写 `IS_TRASHED`**：这些行是本应用经 MediaStore 建的、owner 就是自己，
     * 直写不会弹系统授权框（那个框的语言与横屏布局都不归我们管，真机反馈英文且按钮出界）。
     * 只有 owner 不是自己、且没拿到「所有文件访问」时才直写失败 —— 那时报我们自己的文案，
     * 让他去系统设置开权限，不再退回系统那个英文授权框（框已从代码里彻底移除）。
     * API 29 或系统不支持时退化为「本地 trash_item 记录 + 从常规页签隐藏」，还原语义成立且不删文件。
     */
    suspend fun moveToTrash(clips: List<VideoClip>): MediaOp {
        if (clips.isEmpty()) return MediaOp.Done
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!trashDirect(clips, toTrash = true)) return MediaOp.Message(deniedRes(R.string.media_trash_failed))
            recordTrashRows(clips)
            return MediaOp.Done
        }
        recordTrashRows(clips)
        return MediaOp.Done
    }

    suspend fun restoreFromTrash(clips: List<VideoClip>): MediaOp {
        if (clips.isEmpty()) return MediaOp.Done
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!trashDirect(clips, toTrash = false)) return MediaOp.Message(deniedRes(R.string.media_restore_failed))
            clearTrashRows(clips)
            return MediaOp.Done
        }
        clearTrashRows(clips)
        return MediaOp.Done
    }

    /** 逐行直写 IS_TRASHED；任一行被拒就整体返回 false，交给调用方走系统授权框 */
    private suspend fun trashDirect(clips: List<VideoClip>, toTrash: Boolean): Boolean {
        val done = writeTrashed(clips, toTrash)
        if (done.size == clips.size) return true
        // 一次失败静默截断在 takeWhile 的边界上，事后没有任何数字能区分「用户只选了一条」
        // 与「第 3 条写失败、后面根本没写」—— 这条锚点把位次与总数都留下来。
        // takeWhile 保证成功段是前缀 ⇒ done.size 就是失败位次，clips[done.size] 就是第一条失败行。
        Log.e(TAG, "回收站直写失败：已写 ${done.size}/${clips.size} 条，失败位次=${done.size} uri=${clips[done.size].uri} toTrash=$toTrash")
        // 半途失败必须先回滚已改的行：调用方接下来会去弹系统授权框，用户一取消就留下
        // 「一部分已经进回收站、本地却没有 trash_item 记录」的状态，
        // 而 IS_TRASHED=1 的行不会出现在常规查询里 —— 文件在所有页签上都看不见
        if (done.isNotEmpty()) {
            // 回滚失败才是真会坏数据的那种（进了回收站却没有本地记录），原来返回值被丢弃、整条不可见
            val back = writeTrashed(done, !toTrash)
            if (back.size != done.size) {
                Log.e(TAG, "回收站直写回滚失败：已回滚 ${back.size}/${done.size} 条，失败位次=${back.size} uri=${done[back.size].uri} toTrash=${!toTrash}")
            }
        }
        return false
    }

    /** 顺序直写，返回已经改成功的行（遇到第一个失败就停，保证失败点是单一边界） */
    private suspend fun writeTrashed(clips: List<VideoClip>, toTrash: Boolean): List<VideoClip> =
        withContext(Dispatchers.IO) { clips.takeWhile { writeTrashedOne(it, toTrash) } }

    private fun writeTrashedOne(clip: VideoClip, toTrash: Boolean): Boolean = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.IS_TRASHED, if (toTrash) 1 else 0)
        }
        app.contentResolver.update(clip.uri, values, null, null) > 0
    }
        // 只记异常现场（留栈）；语义不动，仍是 getOrDefault(false) —— 媒体库整屏不许因写库异常崩。
        // 注意这**盖不住「update 返回 0 行」**：那不是异常、不走 onFailure，所以位次锚点必须挂在
        // trashDirect 上（那里才同时看得到两种失败）。
        .onFailure { Log.e(TAG, "回收站直写异常 uri=${clip.uri} toTrash=$toTrash : ${it.javaClass.simpleName}", it) }
        .getOrDefault(false)

    private suspend fun recordTrashRows(clips: List<VideoClip>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        clips.forEach {
            trashDao.insert(
                TrashItem(uri = it.uri.toString(), mediaId = it.id, name = it.name, deletedAt = now, origin = it.relativePath)
            )
        }
        repo.invalidate()
    }

    private suspend fun clearTrashRows(clips: List<VideoClip>) = withContext(Dispatchers.IO) {
        trashDao.removeAll(clips.map { it.uri.toString() })
        repo.invalidate()
    }

    // endregion

    // region 彻底删除

    /**
     * 真删。删完必须清 media_tag（MediaStore id 复用会把旧标签串到新视频上 —— ）。
     *
     * 时序定版（v30–v33 教训：删完 finish() = 感知闪退；列表先刷 = pager 越界崩溃）：
     * 删文件 → 250ms → pop 播放页 → 900ms → 刷列表。
     * 期间 [MediaRepo.holdListRefresh] 关闸，Room 清标签引发的列表重算不下发，保证刷新晚于出栈。
     */
    internal suspend fun deleteForever(
        clips: List<VideoClip>,
        pop: () -> Unit,
        refresh: () -> Unit,
        callerToken: DeleteCallerToken = DeleteCallerToken.ALWAYS
    ): MediaOp {
        if (clips.isEmpty()) return MediaOp.Done
        // 一律直删，绝不借系统授权框：有「所有文件访问」时连别的 app 录的行也能静默删掉；
        // 没有就报我们自己的文案，让他去系统设置开一次（那个英文框已从代码里彻底移除）
        return deleteOneByOne(clips, pop, refresh, callerToken)
    }

    /**
     * 逐个直删，删不掉的（缺「所有文件访问」去改别人录的行）计数后继续剩余项，全程不弹任何系统框。
     *
     * 收尾只清**真删掉的**那些行的 media_tag / series_part / 缩略图缓存：MediaStore `_ID` 会复用，
     * 漏清会把旧标签串到新视频上，删掉的文件也还会在相册里留一张旧缩略图。
     *
     * R09：整批（含物理删除、sidecar、Room 清账、pop/开闸/refresh）都放进 [deleteOwner]。
     * 调用方取消只决定"还要不要出栈"，不会把已经开始的不可逆动作取消在半路。
     */
    private suspend fun deleteOneByOne(
        pending: List<VideoClip>,
        pop: () -> Unit,
        refresh: () -> Unit,
        callerToken: DeleteCallerToken
    ): MediaOp {
        val targets = pending.map { it.toDeleteTarget() }
        return runOnDeleteOwner(deleteOwner) {
            val batch = runDeleteFinish(
                popDelayMs = POP_DELAY_MS,
                refreshDelayMs = REFRESH_DELAY_MS,
                hold = repo::holdListRefresh,
                deleteAndReconcile = {
                    withContext(Dispatchers.IO) {
                        val result = deleteBatch(targets, ::deleteMediaRow, ::clearDeletedSidecar)
                        cleanupDeleted(result.deleted)
                        result
                    }
                },
                // 调用方退场后，导航回调可能弹掉另一张屏。已交给所有者的清账照常完成。
                pop = { if (callerToken.isActive()) pop() },
                refresh = refresh
            )
            if (batch.failed > 0) {
                MediaOp.Message(deniedRes(R.string.media_delete_failed, batch.permissionDenied))
            } else MediaOp.Done
        }
    }

    private fun deleteMediaRow(target: DeleteTarget): RowDeleteResult {
        val uri = Uri.parse(target.uri)
        val systemTrash = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val selection = target.deleteSelection(systemTrash)
        if (!isMediaStoreVideoUri(uri) || uri.lastPathSegment?.toLongOrNull() != target.mediaId || selection == null) {
            Log.w(TAG, "彻底删除未开始：媒体身份不完整")
            return RowDeleteResult(rows = 0)
        }
        val args = selection.args.toTypedArray()
        return try {
            val resolver = app.contentResolver
            val rows = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                resolver.delete(uri, Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection.where)
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
                    if (target.isTrashed) putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                })
            } else {
                resolver.delete(uri, selection.where, args)
            }
            if (rows <= 0) Log.w(TAG, "彻底删除未命中所选媒体行 rows=$rows")
            RowDeleteResult(rows = rows)
        } catch (e: CancellationException) {
            throw e
        } catch (err: Exception) {
            Log.e(TAG, "彻底删除失败 ${err.javaClass.simpleName}", err)
            RowDeleteResult(rows = 0, permissionDenied = err is SecurityException, error = err)
        }
    }

    private fun clearDeletedSidecar(target: DeleteTarget) {
        val path = target.dataPath ?: return
        com.wotagei.cam.record.ArcDropLog.deleteFor(path)
        // 回收站改名时 sidecar 仍挂原名。如果该位置已有其他成片，保留它的 sidecar。
        val originPath = target.originalTrashPath() ?: return
        if (!java.io.File(originPath).exists()) com.wotagei.cam.record.ArcDropLog.deleteFor(originPath)
    }

    /**
     * 删后清账：Room 三表在**同一事务**里按身份对清理，随后清回收站、同步偏移与缩略图缓存。
     * 事务回滚只会留下可重试的孤儿行；物理文件已经删掉，绝不让半清账把错误身份带给复用后的新片。
     */
    private suspend fun cleanupDeleted(deleted: List<DeleteTarget>) {
        if (deleted.isEmpty()) return
        val uris = deleted.map { it.uri }
        repo.db().withTransaction {
            deleted.forEach {
                dao.clearIdentity(it.mediaId, it.pathKey)
                // 系统回收站暂改 DATA，入回收站之前的标签仍以原地址为键。
                it.originalTrashPath()?.let { path -> dao.clearIdentity(it.mediaId, path) }
                seriesDao.clearIdentity(it.mediaId, it.uri)
            }
            seriesDao.pruneOrphans()
            trashDao.removeAll(uris)
        }
        // 旧同步偏移和缩略图不能继续挂在可能被 MediaStore 复用的 URI 上。
        TrackSync.clearFor(app, uris.map { Uri.parse(it) })
        uris.forEach { ThumbLoader.evict(Uri.parse(it)) }
    }

    // endregion

    // region 授权回路工具

    /**
     * 分享（resolve 的逐项磁盘 stat 在 WotaShare.share 内部走 IO 线程，chooser 回主线程起）。
     * 改成挂起返回 MediaOp 后，调用方（MediaOps.share）才能借 launchOp 的统一兜底：失败横幅 + 取消透传。
     */
    suspend fun share(clips: List<VideoClip>): MediaOp {
        val res = WotaShare.share(app, clips)
        return if (res == null) MediaOp.Done else MediaOp.Message(res)
    }

    /**
     * 直写被拒就是缺「所有文件访问」：让他去系统设置开一次，而不是每回都弹那个英文框。
     *
     * [permissionDenied] 由调用方给出「这次失败是不是 SecurityException」这一事实：
     * 只有真被权限拒了才提「去开权限」，别的失败原因照给 [fallback] —— 否则用户会被
     * 引导去开一个跟本次失败无关的权限。默认为 `true` 是给**拿不到异常类型**的老调用点
     * （rename 的 0 行、回收站直写只回布尔）保持既有口径，本轮不改变它们的行为。
     */
    private fun deniedRes(fallback: Int, permissionDenied: Boolean = true): Int =
        if (!permissionDenied) fallback
        else if (WotaStorage.hasAllFilesAccess()) fallback
        // API 29 没有「所有文件访问」页：引导用户去开一个不存在的权限只会白跑，给通用失败文案
        else if (!WotaStorage.supportsAllFilesAccess()) fallback
        else R.string.media_need_all_files

    // endregion

    companion object {
        private const val POP_DELAY_MS = 250L
        private const val REFRESH_DELAY_MS = 900L

        // 单例只持 applicationContext（见下方 get()），不会把 Activity 留在进程里
        @android.annotation.SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: MediaActions? = null

        fun get(context: Context): MediaActions {
            val app = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: MediaActions(app, MediaRepo.get(app), CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
                    .also { instance = it }
            }
        }
    }
}

/**
 * 在应用所有者内关闸，再删除并清账。成功时保留出栈与列表刷新的顺序，避免 Pager 先收到新列表。
 * 全部未命中时留在当前页显示失败。正常完成、取消和异常都只释放本批次的刷新持有权。
 */
internal suspend fun runDeleteFinish(
    popDelayMs: Long,
    refreshDelayMs: Long,
    hold: () -> AutoCloseable,
    deleteAndReconcile: suspend () -> DeleteBatch,
    pop: () -> Unit,
    refresh: () -> Unit
): DeleteBatch {
    return withContext(NonCancellable) {
        val lease = hold()
        try {
            val batch = deleteAndReconcile()
            if (batch.deleted.isNotEmpty()) {
                delay(popDelayMs)
                runCatching(pop)
                delay(refreshDelayMs)
            }
            batch
        } finally {
            lease.close()
            runCatching(refresh)
        }
    }
}

/** 写操作结果：完成 / 需提示 / 需系统授权 */
sealed class MediaOp {
    object Done : MediaOp()
    data class Message(val textRes: Int) : MediaOp()
}

sealed interface TagOpResult {
    object Ok : TagOpResult
    object NoChange : TagOpResult
    data class Error(val messageRes: Int) : TagOpResult
}

/**
 * UI 门面：非挂起方法，屏内直接调用即可。
 * 由 [rememberMediaOps] 创建。
 */
class MediaOps internal constructor(
    private val actions: MediaActions,
    private val app: Context,
    private val scope: CoroutineScope
) {

    /** 提示文案出口（string res id），屏里设成 Snackbar/横幅回调 */
    var onMessage: ((Int) -> Unit)? = null

    fun setLike(clip: VideoClip, liked: Boolean) = launchOp { actions.setLike(clip, liked) }
    fun addTag(clip: VideoClip, tag: String) = launchOp { actions.addTag(clip, tag) }
    fun removeTag(clip: VideoClip, tag: String) = launchOp { actions.removeTag(clip, tag) }

    fun reorderTags(
        beforeOrder: List<String>,
        afterOrder: List<String>,
        history: TagHistoryController,
        onResult: (TagOpResult) -> Unit = {}
    ) = launchTagOp({ actions.reorderTags(beforeOrder, afterOrder, history) }, onResult)

    fun renameTag(
        oldTag: String,
        newTag: String,
        currentOrder: List<String>,
        history: TagHistoryController,
        onResult: (TagOpResult) -> Unit = {}
    ) = launchTagOp({ actions.renameTag(oldTag, newTag, currentOrder, history) }, onResult)

    fun deleteTags(
        tags: List<String>,
        currentOrder: List<String>,
        history: TagHistoryController,
        onResult: (TagOpResult) -> Unit = {}
    ) = launchTagOp({ actions.deleteTags(tags, currentOrder, history) }, onResult)

    fun undoTagOp(
        history: TagHistoryController,
        onResult: (TagOpResult) -> Unit = {}
    ) = launchTagOp({ actions.undoTagOp(history) }, onResult)

    fun redoTagOp(
        history: TagHistoryController,
        onResult: (TagOpResult) -> Unit = {}
    ) = launchTagOp({ actions.redoTagOp(history) }, onResult)

    private fun launchTagOp(block: suspend () -> TagOpResult, onResult: (TagOpResult) -> Unit) {
        scope.launch {
            val result = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "tag op failed: ${e.javaClass.simpleName}", e)
                TagOpResult.Error(R.string.media_op_failed)
            }
            if (result is TagOpResult.Error) onMessage?.invoke(result.messageRes)
            onResult(result)
        }
    }
    fun rename(clip: VideoClip, name: String) = launchOp { actions.rename(clip, name) }
    fun moveToTrash(clips: List<VideoClip>) = launchOp { actions.moveToTrash(clips) }
    fun restoreFromTrash(clips: List<VideoClip>) = launchOp { actions.restoreFromTrash(clips) }
    fun deleteForever(clips: List<VideoClip>, pop: () -> Unit, refresh: () -> Unit = {}) =
        launchOp {
            actions.deleteForever(
                clips, pop, refresh,
                // 调用方作用域就是屏的组合作用域：它死了就不再替用户出栈，但清账仍归 owner。
                callerToken = DeleteCallerToken { scope.isActive }
            )
        }

    /**
     * #46 定版：回收站态的行**不分享**。FileProvider 递出去的是真实路径，而系统回收站会把文件
     * 改名成 `.trashed-<ts>-<原名>`，接收端拿到的就是这个带前缀的怪名字（实测走 content Uri 更糟：
     * 接收方查 DISPLAY_NAME 得到 null）。所以这里把 trashed 项剔掉并提示先还原。
     *
     * 整个调用走 [launchOp]：share 内部要逐项 `file.exists()`（磁盘 stat），批量多选几十个时
     * 直接在组合期线程跑就是主线程 N 次 stat —— 线程切换在 WotaShare.share 内部完成，这里只借
     * launchOp 的统一兜底（失败记日志 + 横幅文案，取消原样透传）。
     */
    fun share(clips: List<VideoClip>) {
        if (clips.isEmpty()) return
        val shippable = clips.filter { !it.isTrashed }
        if (shippable.isEmpty()) {
            onMessage?.invoke(R.string.media_share_trashed)
            return
        }
        launchOp { actions.share(shippable) }
    }

    private fun launchOp(block: suspend () -> MediaOp) {
        scope.launch {
            // 协程里冒出的异常（盘满的 SQLiteFullException、非 SecurityException 的 IO 失败等）
            // 没人接就是进程崩溃（SupervisorJob 不改未捕获即崩）：这里统一兜底，失败记日志并给
            // 一条横幅文案。取消不算失败——离开屏幕的正常取消原样抛回，不弹"操作失败"。
            val op = runCatching { block() }.getOrElse { e ->
                if (e is CancellationException) throw e
                Log.w(TAG, "media op failed: ${e.javaClass.simpleName}", e)
                MediaOp.Message(R.string.media_op_failed)
            }
            dispatch(op)
        }
    }

    /** 授权回路中途再冒出的请求也走同一入口（MediaActions.opSink） */
    internal fun dispatch(op: MediaOp) {
        when (op) {
            MediaOp.Done -> Unit
            is MediaOp.Message -> onMessage?.invoke(op.textRes)
        }
    }
}

/** 单例仓库：LocalContext 只能在组合期取，remember 的计算体里只放非 composable 的求值 */
@Composable
fun rememberMediaRepo(): MediaRepo {
    val app = LocalContext.current.applicationContext
    return remember(app) { MediaRepo.get(app) }
}

/** 单例写操作入口：同上，composable 取值一律提到 remember 之外 */
@Composable
fun rememberMediaActions(): MediaActions {
    val app = LocalContext.current.applicationContext
    return remember(app) { MediaActions.get(app) }
}

/**
 * 生成 [MediaOps]。
 *
 * 这里**不再**注册 StartIntentSenderForResult 授权启动器：写链路只碰本应用自己录的行，
 * 别人的文件由 `isOurs` 提前挡掉并给出我们自己的横幅文案，系统那个英文授权框永远没机会出现
 * （连带 §39 的「弹窗挂着时临时锁竖屏」也不再需要）。
 */
@Composable
fun rememberMediaOps(actions: MediaActions = rememberMediaActions()): MediaOps {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val ops = remember(actions, scope, app) { MediaOps(actions, app, scope) }
    DisposableEffect(ops) {
        actions.opSink = { op -> ops.dispatch(op) }
        onDispose { actions.opSink = null }
    }
    return ops
}

private fun VideoClip.pathKey(): String = dataPath ?: uri.toString()

/** 列表快照 → 删除身份对：`(mediaId, pathKey/dataPath/uri)` 一起带到所有者线程，清账不靠裸 ID。 */
private fun VideoClip.toDeleteTarget(): DeleteTarget = DeleteTarget(
    mediaId = id,
    uri = uri.toString(),
    pathKey = pathKey(),
    dataPath = dataPath,
    name = name,
    isTrashed = isTrashed,
    dateAddedSec = dateAddedSec,
    sizeBytes = sizeBytes,
    relativePath = relativePath
)
