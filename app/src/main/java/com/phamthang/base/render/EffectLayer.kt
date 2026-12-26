package com.phamthang.base.render

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.Surface
import java.util.concurrent.atomic.AtomicInteger

/** Draws effect frames into the surface it is given. All calls arrive on the main thread. */
interface EffectProducer {
    fun onSurfaceAvailable(surface: Surface, width: Int, height: Int)

    /** The previous frame was picked up, so the next one can be drawn. */
    fun onFrameRequested()

    /** The surface must not be used after this call returns. */
    fun onSurfaceDestroyed()
}

/**
 * Carries effect frames from an [EffectProducer] to the camera's OpenGL context as an external
 * texture.
 *
 * One effect frame is requested per camera frame. That keeps the two in step, and the producer can
 * never block on a full buffer queue while the camera is stopped.
 *
 * [create], [latch] and [release] run on the camera's GL thread. [bind] may also run on the video
 * encoder's thread, whose GL context shares textures with the camera's.
 */
class EffectLayer(private val producer: EffectProducer) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingFrames = AtomicInteger(0)

    @Volatile
    private var textureId = 0

    @Volatile
    private var transform = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    /** False until the first effect frame arrives; sampling the texture before that is undefined. */
    @Volatile
    var isReady = false
        private set

    private var surfaceTexture: SurfaceTexture? = null
    @Volatile
    private var surface: Surface? = null

    fun create(width: Int, height: Int) {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        val target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        textureId = ids[0]

        val newTexture = SurfaceTexture(ids[0]).apply {
            setDefaultBufferSize(width, height)
            setOnFrameAvailableListener({ pendingFrames.incrementAndGet() }, mainHandler)
        }
        val newSurface = Surface(newTexture)
        surfaceTexture = newTexture
        surface = newSurface
        mainHandler.post {
            producer.onSurfaceAvailable(newSurface, width, height)
            producer.onFrameRequested()
        }
    }

    /** Takes the newest effect frame, if there is one, and asks for the next. */
    fun latch() {
        val texture = surfaceTexture ?: return
        val frames = pendingFrames.getAndSet(0)
        if (frames > 0) {
            // Buffers come out in order, so older ones have to be passed over to reach the newest.
            repeat(frames) { texture.updateTexImage() }
            transform = FloatArray(16).also(texture::getTransformMatrix)
            isReady = true
        }
        mainHandler.post { if (surface != null) producer.onFrameRequested() }
    }

    fun bind(textureUnit: Int, transformUniform: Int) {
        GLES20.glActiveTexture(textureUnit)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glUniformMatrix4fv(transformUniform, 1, false, transform, 0)
    }

    fun release() {
        val oldTexture = surfaceTexture ?: return
        val oldSurface = surface
        isReady = false
        pendingFrames.set(0)
        surfaceTexture = null
        surface = null
        GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
        textureId = 0
        mainHandler.post {
            producer.onSurfaceDestroyed()
            oldSurface?.release()
            oldTexture.release()
        }
    }
}
