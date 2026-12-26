package com.phamthang.base.render

import android.opengl.GLES11Ext
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Copies an external texture into a regular one of the given size.
 *
 * It cycles through a few textures, because the video encoder may still be reading the previous
 * copy while the next one is drawn. Leaves its own program, framebuffer and viewport bound.
 */
internal class TextureCopy(private val width: Int, private val height: Int) {

    private val textures = IntArray(COPIES) { newTexture(GLES20.GL_TEXTURE_2D) }
    private val framebuffers = IntArray(COPIES).also { GLES20.glGenFramebuffers(COPIES, it, 0) }
    private val program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    private val positionAttribute = GLES20.glGetAttribLocation(program, "aPosition")
    private val matrixUniform = GLES20.glGetUniformLocation(program, "uMatrix")
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(QUAD.size * Float.SIZE_BYTES)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD)
        .apply { position(0) }
    private var next = 0

    init {
        for (index in 0 until COPIES) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[index])
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
            )
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[index])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, textures[index], 0
            )
        }
    }

    /** Returns the texture that now holds the copy. */
    fun draw(externalTexture: Int, transform: FloatArray): Int {
        val index = next
        next = (next + 1) % COPIES

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[index])
        GLES20.glViewport(0, 0, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, externalTexture)
        GLES20.glUniformMatrix4fv(matrixUniform, 1, false, transform, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnableVertexAttribArray(positionAttribute)
        GLES20.glVertexAttribPointer(positionAttribute, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, QUAD.size / 2)
        GLES20.glDisableVertexAttribArray(positionAttribute)
        // Makes the copy visible to the encoder's GL context.
        GLES20.glFlush()
        return textures[index]
    }

    fun release() {
        GLES20.glDeleteFramebuffers(COPIES, framebuffers, 0)
        GLES20.glDeleteTextures(COPIES, textures, 0)
        GLES20.glDeleteProgram(program)
    }

    private companion object {
        const val COPIES = 3
        val QUAD = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

        const val VERTEX_SHADER = """
            uniform mat4 uMatrix;
            attribute vec2 aPosition;
            varying vec2 vCoord;
            void main() {
                gl_Position = vec4(aPosition * 2.0 - 1.0, 0.0, 1.0);
                vCoord = (uMatrix * vec4(aPosition, 0.0, 1.0)).xy;
            }
        """

        const val FRAGMENT_SHADER = """#extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vCoord;
            uniform samplerExternalOES uTexture;
            void main() {
                gl_FragColor = texture2D(uTexture, vCoord);
            }
        """
    }
}

/** Creates a texture with linear filtering and leaves it bound to the active unit. */
internal fun newTexture(target: Int): Int {
    val id = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]
    GLES20.glBindTexture(target, id)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    return id
}

private fun linkProgram(vertexSource: String, fragmentSource: String): Int {
    val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
    val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
    val program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vertex)
    GLES20.glAttachShader(program, fragment)
    GLES20.glLinkProgram(program)
    GLES20.glDeleteShader(vertex)
    GLES20.glDeleteShader(fragment)
    val status = IntArray(1).also { GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, it, 0) }
    check(status[0] == GLES20.GL_TRUE) { "Cannot link: ${GLES20.glGetProgramInfoLog(program)}" }
    return program
}

private fun compileShader(type: Int, source: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, source)
    GLES20.glCompileShader(shader)
    val status = IntArray(1).also { GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, it, 0) }
    check(status[0] == GLES20.GL_TRUE) { "Cannot compile: ${GLES20.glGetShaderInfoLog(shader)}" }
    return shader
}
