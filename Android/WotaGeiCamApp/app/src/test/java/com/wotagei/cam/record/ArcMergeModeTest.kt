package com.wotagei.cam.record

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Max 变亮口径：只强制死区为 0，仍走“整像素/整块搬更亮”的既有无造色路径。
 * 真正的逐通道 max() 会拼出跨帧颜色，项目已拒绝；这里钉的是模式到下发的映射。
 */
class ArcMergeModeTest {

    @Test
    fun `标准模式保留用户死区`() {
        assertEquals(0, ArcMergeMode.SELECT.effectiveDeadband(0))
        assertEquals(12, ArcMergeMode.SELECT.effectiveDeadband(12))
        assertEquals(32, ArcMergeMode.SELECT.effectiveDeadband(32))
    }

    @Test
    fun `Max变亮恒用零死区`() {
        assertEquals(0, ArcMergeMode.MAX.effectiveDeadband(0))
        assertEquals(0, ArcMergeMode.MAX.effectiveDeadband(12))
        assertEquals(0, ArcMergeMode.MAX.effectiveDeadband(32))
    }
}
