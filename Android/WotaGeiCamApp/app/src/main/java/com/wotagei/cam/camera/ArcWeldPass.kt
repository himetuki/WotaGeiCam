package com.wotagei.cam.camera

import android.opengl.GLES20
import com.wotagei.cam.camera.nativeFloatBuffer
import com.wotagei.cam.diag.Diag as Log

private const val TAG_WELD = "ArcWeldPass"

private const val WELD_UNIT_CUR = 0
private const val WELD_UNIT_PREV = 1

/**
 * L3-B1 GPU 焊缝（2026-12-07 plan36）：不读回 CPU，只维护当前/历史两张 2D 纹理。
 *
 * 拓扑：
 * - `cur`：本帧特效链渲染目标；
 * - `prev`：上一帧最终画面；
 * - 输出：`cur` + `prev` 进入 [Shaders.ARC_WELD_FS]，按高光桥接后画到**当前已绑定的编码面**；
 * - 画完把 `cur` 拷进 `prev`，供下一帧使用。
 *
 * 本类只做画布/画笔，不做开关决策；开关与 g 由 [GlRenderEngine] 下发。默认关闭，
 * 关闭时引擎完全不创建本类，零显存/零 shader 成本。
 */
internal class ArcWeldPass {

    private var width = 0
    private var height = 0

    private var curTex = 0
    private var curFbo = 0
    private var prevTex = 0
    private var prevFbo = 0

    private var blitProgram = 0
    private var weldProgram = 0
    private var blitAPosition = -1
    private var blitATexCoord = -1
    private var blitUTexMatrix = -1
    private var blitUFrame = -1
    private var weldAPosition = -1
    private var weldATexCoord = -1
    private var weldUTexMatrix = -1
    private var weldUCur = -1
    private var weldUPrev = -1
    private var weldUTexel = -1
    private var weldUG = -1
    private var weldUThreshold = -1
    private var weldUMotion = -1

    private var gPx = 1.5f
    private var threshold = 0.55f
    /** 同位置前后帧 luma 差门限（0..1）：静态高光前后不变，不能焊 */
    private var motion = 0.06f
    private var hasPrev = false

    private val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f
    )
    private val positionBuffer = nativeFloatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val texCoordBuffer = nativeFloatBuffer(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))

    val ready: Boolean get() = blitProgram != 0 && weldProgram != 0 && curFbo != 0 && prevFbo != 0

    fun setG(g: Float) {
        gPx = g.coerceIn(0f, 4f)
    }

    fun setThreshold(t: Float) {
        threshold = t.coerceIn(0.05f, 0.95f)
    }

    fun setMotion(m: Float) {
        motion = m.coerceIn(0f, 0.5f)
    }

    fun ensure(w: Int, h: Int): Boolean {
        if (ready && width == w && height == h) return true
        release()
        width = w
        height = h
        createRenderTarget().let { (t, f) -> curTex = t; curFbo = f }
        createRenderTarget().let { (t, f) -> prevTex = t; prevFbo = f }
        if (curFbo == 0 || prevFbo == 0) {
            release()
            Log.w(TAG_WELD, "离屏目标建不全")
            return false
        }
        blitProgram = link(Shaders.TEXTURE_VS, Shaders.PASS_THROUGH_2D_FS)
        weldProgram = link(Shaders.TEXTURE_VS, Shaders.ARC_WELD_FS)
        if (blitProgram == 0 || weldProgram == 0) {
            release()
            return false
        }
        blitAPosition = GLES20.glGetAttribLocation(blitProgram, "aPosition")
        blitATexCoord = GLES20.glGetAttribLocation(blitProgram, "aTexCoord")
        blitUTexMatrix = GLES20.glGetUniformLocation(blitProgram, "uTexMatrix")
        blitUFrame = GLES20.glGetUniformLocation(blitProgram, "uFrame")
        weldAPosition = GLES20.glGetAttribLocation(weldProgram, "aPosition")
        weldATexCoord = GLES20.glGetAttribLocation(weldProgram, "aTexCoord")
        weldUTexMatrix = GLES20.glGetUniformLocation(weldProgram, "uTexMatrix")
        weldUCur = GLES20.glGetUniformLocation(weldProgram, "uCur")
        weldUPrev = GLES20.glGetUniformLocation(weldProgram, "uPrev")
        weldUTexel = GLES20.glGetUniformLocation(weldProgram, "uTexel")
        weldUG = GLES20.glGetUniformLocation(weldProgram, "uG")
        weldUThreshold = GLES20.glGetUniformLocation(weldProgram, "uThreshold")
        weldUMotion = GLES20.glGetUniformLocation(weldProgram, "uMotion")
        hasPrev = false
        drainGlError("weldEnsure")
        return true
    }

    fun release() {
        if (curFbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(curFbo), 0)
        if (curTex != 0) GLES20.glDeleteTextures(1, intArrayOf(curTex), 0)
        if (prevFbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(prevFbo), 0)
        if (prevTex != 0) GLES20.glDeleteTextures(1, intArrayOf(prevTex), 0)
        curFbo = 0
        curTex = 0
        prevFbo = 0
        prevTex = 0
        if (blitProgram != 0) GLES20.glDeleteProgram(blitProgram)
        if (weldProgram != 0) GLES20.glDeleteProgram(weldProgram)
        blitProgram = 0
        weldProgram = 0
        hasPrev = false
    }

    /** 本帧特效链的离屏目标；引擎 bind 后自行 viewport + drawPass(encoderPass=true) */
    fun curFbo(): Int = curFbo

    /**
     * 把焊缝结果画进**当前已绑定的目标面**（引擎负责 makeCurrent(编码面) + viewport + stamp/swap）。
     * 首帧没有历史帧时按直通画当前帧。
     */
    fun drawWelded(): Boolean {
        if (!ready) return false
        return if (hasPrev) drawWeld() else drawTex(curTex, "weldFirst")
    }

    /** 把本帧 cur 拷进 prev，供下一帧桥接；必须在 drawWelded 之后调用 */
    fun copyCurToPrev(): Boolean = copyInto(prevFbo, curTex).also { if (it) hasPrev = true }

    private fun drawWeld(): Boolean {
        if (weldProgram == 0) return false
        GLES20.glUseProgram(weldProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + WELD_UNIT_CUR)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, curTex)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + WELD_UNIT_PREV)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, prevTex)
        if (weldUCur >= 0) GLES20.glUniform1i(weldUCur, WELD_UNIT_CUR)
        if (weldUPrev >= 0) GLES20.glUniform1i(weldUPrev, WELD_UNIT_PREV)
        if (weldUTexel >= 0) GLES20.glUniform2f(weldUTexel, 1f / width.coerceAtLeast(1), 1f / height.coerceAtLeast(1))
        if (weldUG >= 0) GLES20.glUniform1f(weldUG, gPx)
        if (weldUThreshold >= 0) GLES20.glUniform1f(weldUThreshold, threshold)
        if (weldUMotion >= 0) GLES20.glUniform1f(weldUMotion, motion)
        if (weldUTexMatrix >= 0) GLES20.glUniformMatrix4fv(weldUTexMatrix, 1, false, identity, 0)
        drawQuad(weldAPosition, weldATexCoord)
        unbindUnits()
        return drainGlError("weldDraw") == 0
    }

    private fun drawTex(tex: Int, where: String): Boolean {
        if (blitProgram == 0) return false
        GLES20.glUseProgram(blitProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + WELD_UNIT_CUR)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        if (blitUFrame >= 0) GLES20.glUniform1i(blitUFrame, WELD_UNIT_CUR)
        if (blitUTexMatrix >= 0) GLES20.glUniformMatrix4fv(blitUTexMatrix, 1, false, identity, 0)
        drawQuad(blitAPosition, blitATexCoord)
        unbindUnits()
        return drainGlError(where) == 0
    }

    private fun copyInto(dstFbo: Int, src2D: Int): Boolean {
        if (blitProgram == 0) return false
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, dstFbo)
        GLES20.glViewport(0, 0, width, height)
        val ok = drawTex(src2D, "weldCopy")
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        return ok
    }

    private fun unbindUnits() {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + WELD_UNIT_PREV)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + WELD_UNIT_CUR)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun drawQuad(aPosition: Int, aTexCoord: Int) {
        if (aPosition >= 0) {
            GLES20.glEnableVertexAttribArray(aPosition)
            GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, positionBuffer)
        }
        if (aTexCoord >= 0) {
            GLES20.glEnableVertexAttribArray(aTexCoord)
            GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun createRenderTarget(): Pair<Int, Int> {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val tex = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

        val fboIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fboIds, 0)
        val fbo = fboIds[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex, 0
        )
        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            Log.w(TAG_WELD, "离屏 FBO 不完整 status=0x${Integer.toHexString(status)}")
            GLES20.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
            GLES20.glDeleteTextures(1, intArrayOf(tex), 0)
            return 0 to 0
        }
        return tex to fbo
    }

    private fun link(vertexSrc: String, fragmentSrc: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            if (shader == 0) return 0
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.w(TAG_WELD, "shader 编译失败: ${GLES20.glGetShaderInfoLog(shader)}")
                GLES20.glDeleteShader(shader)
                return 0
            }
            return shader
        }
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
        if (vs == 0) return 0
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        if (fs == 0) {
            GLES20.glDeleteShader(vs)
            return 0
        }
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.w(TAG_WELD, "program 链接失败: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun drainGlError(where: String): Int {
        var count = 0
        var error = GLES20.glGetError()
        while (error != GLES20.GL_NO_ERROR) {
            count++
            Log.w(TAG_WELD, "$where: glError 0x${Integer.toHexString(error)}")
            error = GLES20.glGetError()
        }
        return count
    }
}
