package com.wotagei.cam

import com.wotagei.cam.source.KotlinSourceScan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 录制期转换链的**源码结构守卫**（v2 抽帧+补弧，2026-10-03 定版）。
 *
 * 行为有 `ArcRecordConvertTest`/`ArcRepairPlanTest` 钉着，这里钉**结构红线**——
 * 这些线一旦被"顺手重构"破坏，行为测试未必红（架构烂掉不改变当次输出）：
 * - 补弧画笔（`Shaders.ARC_MERGE_FS`，整像素选择 + 差分死区）全工程**唯一**，离线引擎与
 *   录制引擎**共用**同一份；引擎侧（GlRenderEngine）不许直接摸画笔，必须经 ArcMendPass——
 *   两处各内联一份选择式迟早各改各的；
 * - v1 插帧词汇（`blendWeight`/`FrameSource`/`ARC_REPAIR_FS`）**不得复活**：插帧是被用户
 *   点名的方向性错误（抽帧再插帧帧数绕回原点、0.5 混合即"来回闪动"），谁加回来谁红。
 */
class ArcConvertGuardTest {

    private fun maskedMain(rel: String): String =
        KotlinSourceScan.codeOnly(KotlinSourceScan.mainSourceText(rel))

    @Test
    fun `补弧画笔全工程唯一且双引擎共用`() {
        // 定义恰一次（KDoc 已被遮蔽，计入的都是代码引用）
        val shaders = maskedMain("camera/Shaders.kt")
        assertEquals(
            "ARC_MERGE_FS 必须只在 Shaders.kt 定义一次",
            1,
            KotlinSourceScan.occurrences(shaders, "ARC_MERGE_FS").size
        )
        // 离线引擎与录制引擎都走这一支，不许各内联一份选择式
        assertTrue(
            "离线引擎 ArcRepairGl 应引用 ARC_MERGE_FS",
            maskedMain("record/ArcRepairGl.kt").contains("ARC_MERGE_FS")
        )
        assertTrue(
            "录制引擎补弧通道 ArcMendPass 应引用 ARC_MERGE_FS",
            maskedMain("camera/ArcMendPass.kt").contains("ARC_MERGE_FS")
        )
        // GlRenderEngine 自己不许摸画笔：它的补弧绘制只许经 ArcMendPass 走
        assertFalse(
            "GlRenderEngine 不许直接引用 ARC_MERGE_FS（补弧绘制只许在 ArcMendPass 里）",
            maskedMain("camera/GlRenderEngine.kt").contains("ARC_MERGE_FS")
        )
    }

    @Test
    fun `插帧词汇不得复活`() {
        val rels = listOf(
            "record/ArcRepairPlan.kt",
            "record/ArcRepairRunner.kt",
            "record/ArcRepairGl.kt",
            "camera/Shaders.kt",
            "camera/GlRenderEngine.kt",
            "camera/ArcMendPass.kt",
            "ui/CameraScreen.kt",
            "ui/dialog/CurvePopup.kt"
        )
        rels.forEach { rel ->
            val text = maskedMain(rel)
            listOf("blendWeight", "FrameSource", "ARC_REPAIR_FS").forEach { word ->
                assertEquals(
                    "$rel 出现插帧词汇 $word（v2 已废弃插帧：抽帧再插帧帧数绕回原点，0.5 混合即来回闪动）",
                    0,
                    KotlinSourceScan.occurrences(text, word).size
                )
            }
        }
    }

    @Test
    fun `录制侧转换接线在位`() {
        val screen = maskedMain("ui/CameraScreen.kt")
        assertTrue(
            "录制启动必须把转换模式写进编码面（setArcConvert 接线缺失 = 抽帧静默失效）",
            screen.contains("setArcConvert(")
        )
        assertTrue(
            "DIRECT 撞上转换必须自动切 GPU 并提示（cam_arc_switch_gpu 守卫缺失 = 出 30fps 假 24 文件）",
            screen.contains("cam_arc_switch_gpu")
        )
        assertTrue(
            "停止录制必须写被抽帧位次 sidecar（ArcDropLog.writeTo 缺失 = 位次记录需求失效）",
            screen.contains("ArcDropLog.writeTo(")
        )
        assertTrue(
            "停录前必须冲刷 MEND 滞留帧（flushArcPending 缺失 = 每段尾帧必丢）",
            screen.contains("flushArcPending(")
        )
        val recorder = maskedMain("record/Recorder.kt")
        assertTrue(
            "useCodecEngine 必须感知 arcConvert（MediaRecorder 无法拒帧，转换会话漏进 MR = 抽帧全废）",
            recorder.contains("arcConvert")
        )
    }

    @Test
    fun `档位接线与改名回查在位`() {
        // 判定必须锁函数体（bodyOf）：整文件 contains 会被字段声明行
        //（arcRule = ArcKeepRule(slotNs = 0L)）与辅助函数定义行自身满足——
        // 删掉修复行后测试照样绿，那正是守卫要杜绝的假绿
        val engine = maskedMain("camera/GlRenderEngine.kt")
        val setBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "setArcConvert"))
        assertTrue(
            "setArcConvert 必须在体内重建 ArcKeepRule 接入档位（slotNs 只构造不赋值 = 恒 0 = " +
                "onFrame 恒真 = 抽帧整条失效而 PTS 照 dstFps 盖，成片时长被压缩）",
            setBody.contains("ArcKeepRule(") && setBody.contains("slotNs = arcSlotNs")
        )
        assertTrue(
            "相位容差必须按槽宽的运行时比例显式传入（写死毫秒 = 换档位就漂）",
            setBody.contains("toleranceNs = arcKeepToleranceNs(arcSlotNs)")
        )
        assertTrue(
            "GL 实测源帧率必须四舍五入（截断把 29.97 打成 29，与修复路中位数四舍五入的前缀分叉）",
            engine.contains("+ spanNs / 2) / spanNs")
        )
        val screen = maskedMain("ui/CameraScreen.kt")
        assertFalse(
            "setArcConvert 不得按「本段有转换」条件下发（引擎侧模式账不随停录自清，" +
                "关掉转换后的录制会被上段残留模式暗改且无 sidecar 无前缀）",
            screen.contains("if (profile.arcConvert != null)")
        )
        val stopBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(screen, "stopInternal"))
        assertTrue(
            "改名后必须在收尾体内回查真实 DISPLAY_NAME（MediaStore 撞名自行加序号仍报成功，" +
                "拼装名与 sidecar 落点会分叉；只定义不调用等于没修）",
            stopBody.contains("queryDisplayName(uri)")
        )
    }

    @Test
    fun `MEND 返回极性取反与 flush 尾补步在位`() {
        // 与上条同理锁函数体：整文件 contains 会被 drawEncoderMended 的声明/KDoc 自身满足，
        // 锁住 drawFrame 体内才测得出调用点的极性
        val engine = maskedMain("camera/GlRenderEngine.kt")
        val frameBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "drawFrame"))
        assertTrue(
            "drawFrame 的 MEND 支路必须取反 drawEncoderMended 返回值（契约：true=已降级需直通补发、" +
                "false=已处理。直赋 skip 会把已处理帧当跳过再直通一遍——MEND 抽帧整条失效、成片时长" +
                "膨胀音画错位；把降级帧当跳过则丢掉直通补发）",
            frameBody.contains("skip = !drawEncoderMended(")
        )
        assertFalse(
            "drawFrame 不许把 drawEncoderMended 返回值直赋 skip（极性反 = 每源帧双编一帧，见上条）",
            frameBody.contains("skip = drawEncoderMended(")
        )
        assertTrue(
            "转换账（保留判定/位次/实测帧率）必须只在新相机帧上进（无新帧的状态重画拿旧时间戳" +
                "重复分类 = 幻记丢弃、源帧双计数、实测前缀偏高）",
            frameBody.contains("if (hasFrame)")
        )
        assertTrue(
            "转换模式下无新帧的重画必须跳过编码 pass（往均匀节奏塞无账重复帧 = 位次账错位）",
            frameBody.contains("skip = true")
        )
        val flushBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "flushArcPending"))
        assertTrue(
            "flushArcPending 必须先发 pending，再把尾部 acc 作为独立补帧发出（v3 next-only；" +
                "不准再折进前帧，也不准把 acc 留在复用面里丢掉）",
            flushBody.contains("mend.drawPending()") && flushBody.contains("mend.drawAcc()")
        )
        assertTrue(
            "flush 必须只在 hasAcc 时追加尾帧，避免无补弧时多发一帧",
            flushBody.contains("arcFlow.hasAcc")
        )
        assertFalse(
            "v3 已删除 foldAccIntoPending，flush 不许再调用旧折叠步",
            flushBody.contains("foldAccIntoPending()")
        )
    }

    @Test
    fun `DROP 位次账与帧号下界在位`() {
        // 记账配对在 GL 侧、JVM 不可测：锁三处记账点的函数体形态，删行/改形即红
        val engine = maskedMain("camera/GlRenderEngine.kt")
        val frameBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "drawFrame"))
        assertTrue(
            "DROP 保留帧直通发出后必须落位次账（与 MEND emit 同一 (输出位次, 丢弃数) 口径；" +
                "漏记则 DROP 的 sidecar drops 恒空，被抽帧位次立档落空）",
            frameBody.contains(
                "arcDrops += (encoderFrameIndex - 1).coerceAtLeast(0) to arcRule.takeDrops()"
            )
        )
        assertTrue(
            "DROP 记账必须以编码面在位为前提（面已被摘时 drawEncoderPass 是空操作，" +
                "记账会写入从未发出的假位次）",
            frameBody.contains("encoderEglSurface != null")
        )
        val mendBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "drawEncoderMended"))
        assertTrue(
            "MEND emit 位次账帧号必须夹下界（frameRate=0 直注时 stamp 不推进序号，裸 -1 出负位次）",
            mendBody.contains("coerceAtLeast(0)")
        )
        val flushBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "flushArcPending"))
        assertTrue(
            "flush 位次账帧号必须夹下界（同上）",
            flushBody.contains("coerceAtLeast(0)")
        )
    }

    @Test
    fun `补弧降级两段阀在位`() {
        // 2026-10-04 裁决：补弧失败降「仅抽帧不补弧」，不再全速直通（直通当第一响应 =
        // 降级点后成片段落慢放、音画渐进漂移到秒级）。锁 degradeArcConvert 函数体：
        // 删掉两段链改回「arcConvert = null」旧形态必红。
        val engine = maskedMain("camera/GlRenderEngine.kt")
        val degradeBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "degradeArcConvert"))
        assertTrue(
            "MEND 失败必须经 setArcConvert 降 DROP（仅抽帧不补弧；直改 arcConvert 字段 = 绕过 " +
                "slotNs 接线/状态机/位次账的按档重建，节奏锚点残留）",
            degradeBody.contains("setArcConvert(ArcConvertMode.DROP")
        )
        assertTrue(
            "阀必须保留 DROP→直通的二段保底分支（失败源于 makeCurrent/编码面这类公共部件时抽帧也救不了）",
            degradeBody.contains("ArcConvertMode.DROP ->")
        )
        assertFalse(
            "阀体内不许直接把 arcConvert 置 null（全速直通当第一响应 = 降级点后按 dstFps 均匀盖 " +
                "PTS 照跑，成片段落慢放、音画漂移）",
            degradeBody.contains("arcConvert = null")
        )
        // 二段触发点锁在 drawFrame 体内：没有它，DROP→直通分支是死代码
        val frameBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "drawFrame"))
        assertTrue(
            "drawFrame 必须检测 DROP 直通编码面帧中掉链并触发二段降级（无触发点则保底分支永远走不到）",
            frameBody.contains("degradeArcConvert(")
        )
        assertTrue(
            "掉链判定必须以「帧前在位 → 帧后为 null」为据（只看当前 null 会把面本来就未挂的帧误判成失败）",
            frameBody.contains("encoderBound && encoderEglSurface == null")
        )
    }

    @Test
    fun `MEND cur渲染后必须先恢复FB0再进指令环`() {
        // P1（2026-10-05 采样器修复揭开）：drawEncoderMended 第 1 步绑 curFbo 渲特效链，
        // ArcMendPass 的 copyInto/mergeInto 自绑自还、唯独 drawPending 契约是「画进当前已绑定的面」。
        // onClassification 在连续保留帧（kept&&hasPending&&!hasAcc）时 EmitPending 打头——不先还
        // FB=0，待发帧就画进 curFbo（待发帧覆盖 cur 源，MergeCurAsPending 再把污染的 cur 拷回
        // pending = 鬼影逐帧复合），编码器 swap 到从未绘制的陈旧缓冲；片头被抽帧（!kept&&!hasPending
        // → 空 op 列）时 curFbo 一路漏进霜关早退的 drawFrostPass 与 drawWindowPass 预览链，
        // 并以脏 FB 状态跨帧污染下一段直通。恢复行必须落在 cur 渲染之后、指令环（drawPending
        // 执行点）之前：drawPass 只 draw 不碰 FB，此处切换对特效链渲染零影响。
        val body = KotlinSourceScan.flatten(
            KotlinSourceScan.bodyOf(maskedMain("camera/GlRenderEngine.kt"), "drawEncoderMended")
        )
        val curBind = body.indexOf("glBindFramebuffer(GLES20.GL_FRAMEBUFFER, mend.curFbo())")
        assertTrue(
            "cur 渲染目标绑定失踪（drawEncoderMended 第 1 步被改走，特效链渲染目标不明）",
            curBind >= 0
        )
        val restore = body.indexOf("glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)")
        assertTrue(
            "drawEncoderMended 内必须恢复 FB=0（缺 = EmitPending 打头时待发帧画进 curFbo 鬼影复合、" +
                "swap 出陈旧缓冲；片头空 op 列时 curFbo 泄漏进预览链）",
            restore >= 0
        )
        val loop = body.indexOf("onClassification(")
        assertTrue(
            "恢复行必须落在指令环之前（drawPending 不自绑 FB，EmitPending 打头的指令序靠调用点前态；" +
                "放 op 之后盖不住空 op 列的片头泄漏）",
            curBind < restore && restore in 0 until loop
        )
    }

    @Test
    fun `sidecar段清单注入在位`() {
        // 2026-10-04 裁决：sidecar 加 segments 段清单（{segment,first,count}），排查者凭
        // first/count 把每段对上跨段全局位次。全链四处各锁一段函数体，删任何一处即红：
        val recorder = maskedMain("record/CodecRecorder.kt")
        val segBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(recorder, "runSegment"))
        assertTrue(
            "视频写样本处必须计数（segVideoWritten 缺 = 段清单恒 0，first/count 对不上位次）",
            segBody.contains("if (wrote > 0) segVideoWritten++")
        )
        val pumpBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(recorder, "pumpLoop"))
        assertTrue(
            "段闭必须落账归零（不落账 = 账索引与 partIndex 错位，段清单整体偏移）",
            pumpBody.contains("segSampleCounts.add(segVideoWritten)") &&
                pumpBody.contains("segVideoWritten = 0")
        )
        val buildBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(recorder, "buildResult"))
        assertTrue(
            "stop 结果必须带逐段样本数（segVideoSamples 缺 = CameraScreen 拿不到账，sidecar 退回无 segments）",
            buildBody.contains("segVideoSamples = segSampleCounts.toList()")
        )
        val stopBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(maskedMain("ui/CameraScreen.kt"), "stopInternal"))
        assertTrue(
            "sidecar 写入必须注入段清单（segments 缺 = 排查者仍对不上段与位次）",
            stopBody.contains("ArcDropSegment(") && stopBody.contains("segments = segs")
        )
    }

    @Test
    fun `停录冲刷屏障与停止期降级抑制在位`() {
        // r09 竞态修复（2026-10-06）的结构红线。竞态：flush 的 GL runnable 被 >1s 的长任务压住
        // 排队，旧实现 latch 等 1s 就放弃返回 0，stopInternal 继续拆编码器（codec.stop 即输入面
        // 失效），晚到的 runnable swap 撞死面（EGL_BAD_ALLOC），随后来帧在 drawEncoderMended 里
        // EmitPending 失败触发 degradeArcConvert——位次账/实测帧率被清，sidecar drops=0、成片名
        // 丢前缀。四条线各钉一处，删任何一处即红：
        // ① stopInternal 顺序：置位停止期标志 → flush → rec.stop；
        // ② flushArcPending 按屏障上限等待（旧固定 1s 必超时）；
        // ③ 超时置弃冲标志 + 晚到 runnable 见标志整段放弃；
        // ④ degradeArcConvert 先查停止期标志再进两段降级，setArcConvert GL 体里复位。
        val screen = maskedMain("ui/CameraScreen.kt")
        val stopBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(screen, "stopInternal"))
        val mark = stopBody.indexOf("markRecordTearingDown()")
        val flush = stopBody.indexOf("flushArcPending(")
        val stop = stopBody.indexOf("rec.stop()")
        assertTrue(
            "stopInternal 必须置位停止期标志（缺 = 停止窗口的拆解伪影失败仍会触发降级清账）",
            mark >= 0
        )
        assertTrue(
            "停止期置位必须先于冲刷（先冲刷后置位 = 冲刷/随后来帧的失败窗口不被抑制）",
            mark in 0 until flush
        )
        assertTrue(
            "冲刷必须先于 rec.stop（滞后 = 滞留帧落在已停编码器上必丢）",
            flush in 0 until stop
        )
        val engine = maskedMain("camera/GlRenderEngine.kt")
        val flushBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "flushArcPending"))
        assertTrue(
            "flushArcPending 的等待必须以屏障上限为界（锁计算式而非任意引用：只锁常量名会被" +
                "超时日志行自身满足——旧固定 1s 撞上 GL 长任务 = 屏障失效，滞留帧留死面）",
            flushBody.contains("FLUSH_BARRIER_TIMEOUT_MS * 1_000_000L")
        )
        assertTrue(
            "latch.await 必须吃进 deadline 计算（await 改回固定时长、deadline 行只喂日志时" +
                "上一条守卫仍绿——屏障名存实亡）",
            flushBody.contains("latch.await(deadline")
        )
        assertTrue(
            "屏障上限声明值必须保持 5s 量级（r09 实测长任务 >1s；改小即重新暴露 1s 竞态，" +
                "要改必须连本断言一起有意识地改）",
            engine.contains("FLUSH_BARRIER_TIMEOUT_MS = 5_000L")
        )
        assertTrue(
            "等待超时必须置弃冲标志（不置 = 晚到 runnable 照跑，在已拆编码面上 swap 撞 EGL_BAD_ALLOC）",
            flushBody.contains("flushGiveUp.set(true)")
        )
        assertTrue(
            "flush runnable 必须见弃冲标志即整段放弃（晚到不再碰编码面/状态机）",
            flushBody.contains("if (flushGiveUp.get()) return@post")
        )
        val degradeBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "degradeArcConvert"))
        val suppress = degradeBody.indexOf("recordTearingDown")
        val twoStage = degradeBody.indexOf("setArcConvert(ArcConvertMode.DROP")
        assertTrue(
            "degradeArcConvert 必须先查停止期标志再进两段降级（缺查/顺序反 = 拆解伪影清账）",
            suppress >= 0 && twoStage >= 0 && suppress < twoStage
        )
        val setBody = KotlinSourceScan.flatten(KotlinSourceScan.bodyOf(engine, "setArcConvert"))
        assertTrue(
            "setArcConvert GL 体必须复位停止期标志（不复位 = 下一会话真失败也被抑制，降级链整条哑火）",
            setBody.contains("recordTearingDown = false")
        )
        assertTrue(
            "抑制日志闩必须随停止期标志一并复位（不复位 = 下一段的首条拆解伪影被静默吞掉）",
            setBody.contains("teardownSuppressLogged = false")
        )
    }
}
