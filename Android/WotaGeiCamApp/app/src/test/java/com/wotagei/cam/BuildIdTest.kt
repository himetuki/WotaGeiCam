package com.wotagei.cam

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 构建身份必须可被人眼/日志直接区分：提交短哈希 + 构建时刻。
 * 本机 git 可用；若 CI 无 git 会回退 nogit，因此只钉“时间戳格式”和整体非空，
 * 不把哈希是否存在写成发布阻断条件。
 */
class BuildIdTest {

    @Test
    fun `构建身份带短哈希或nogit与构建时刻`() {
        assertTrue("BUILD_ID 不能为空", BuildConfig.BUILD_ID.isNotBlank())
        assertTrue(
            "BUILD_ID 必须是 <短哈希|nogit>-yyyyMMdd-HHmmss，实际=${BuildConfig.BUILD_ID}",
            Regex("^(?:[0-9a-f]{7,40}|nogit)-\\d{8}-\\d{6}$").matches(BuildConfig.BUILD_ID)
        )
    }
}
