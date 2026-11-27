package com.wotagei.cam.backup

import com.wotagei.cam.source.KotlinSourceScan.mainSourceText
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 备份导出账本失败的**可见性守卫**（2026-11-28，R1）。
 *
 * 账本是「上次已确认指纹」的派生缓存：写失败不中止本轮备份（本轮快照仍可发布）。
 * 但若没有现场日志，下一轮媒体部分不可读时会按 Y40 中止备份，而现场无从定位。
 * 所以钉三件事：
 * 1. 调用点必须消费 `writeLedger` 的 Boolean 回执；
 * 2. `startWrite` 失败分支必须写 `Diag.w`；
 * 3. 回读不一致 / 回读异常都必须写 `Diag.w`。
 *
 * 读原文而不用 `codeOnly`：这里要钉的正是日志**文本**，codeOnly 会把字符串字面量遮蔽掉。
 */
class BackupLedgerDiagnosticsGuardTest {
    private val text = mainSourceText("backup/WotaBackupAgent.kt")

    @Test
    fun `账本写入回执必须在调用点被检查并留日志`() {
        assertTrue(
            "调用点必须判断 writeLedger 的返回值：漏了就等于静默丢指纹",
            text.contains("if (!writeLedger(context, next)) {")
        )
        assertTrue(
            "账本未更新必须留现场日志",
            text.contains("Diag.w(\"WotaBackup\", \"导出账本未更新，下一轮部分授权时可能中止备份\")")
        )
    }

    @Test
    fun `账本打开与回读失败必须留日志`() {
        assertTrue(
            "startWrite 失败必须留日志",
            text.contains("导出账本暂存打开失败，保留旧账本")
        )
        assertTrue(
            "回读不一致必须留日志",
            text.contains("导出账本回读与本次提交不一致，视为未更新")
        )
        assertTrue(
            "回读异常必须留日志",
            text.contains("导出账本发布后回读失败，视为未更新")
        )
        // 同族：导出指纹（writeFingerprint）也不许静默失败
        assertTrue(
            "指纹打开失败必须留日志",
            text.contains("导出指纹暂存打开失败，保留旧指纹")
        )
        assertTrue(
            "指纹回读不一致必须留日志",
            text.contains("导出指纹回读与本次提交不一致，视为未更新")
        )
        assertTrue(
            "指纹回读异常必须留日志",
            text.contains("导出指纹发布后回读失败，视为未更新")
        )
        // 旧形态：startWrite 失败静默 return false（不允许回退）
        assertFalse(
            "startWrite 失败分支不许再静默 return false",
            Regex("atomic\\.startWrite\\(\\)\\s*\\}\\s*catch\\s*\\(e:\\s*Exception\\)\\s*\\{\\s*return false")
                .containsMatchIn(text)
        )
    }
}