package com.phamthang.base.render

import android.opengl.GLES20
import com.otaliastudios.cameraview.filter.BaseFilter

/**
 * Draws the effect on top of the camera image.
 *
 * CameraView runs the filter for the preview and runs a copy of it for the recorded video, so both
 * show the same picture.
 */
class EffectOverlayFilter private constructor(
    private val layer: EffectLayer,
    private val isPreview: Boolean
) : BaseFilter() {

    constructor(layer: EffectLayer) : this(layer, isPreview = true)

    @Volatile
    private var outputWidth = DEFAULT_WIDTH

    @Volatile
    private var outputHeight = DEFAULT_HEIGHT

    private var effectSampler = -1
    private var effectTransform = -1
    private var effectOpacity = -1

    override fun onCopy(): BaseFilter = EffectOverlayFilter(layer, isPreview = false)

    override fun getVertexShader(): String = VERTEX_SHADER

    override fun getFragmentShader(): String = FRAGMENT_SHADER

    override fun setSize(width: Int, height: Int) {
        super.setSize(width, height)
        outputWidth = width
        outputHeight = height
    }

    override fun onCreate(programHandle: Int) {
        super.onCreate(programHandle)
        effectSampler = GLES20.glGetUniformLocation(programHandle, "uEffect")
        effectTransform = GLES20.glGetUniformLocation(programHandle, "uEffectMatrix")
        effectOpacity = GLES20.glGetUniformLocation(programHandle, "uEffectOpacity")
        if (isPreview) {
            val scale = minOf(1f, MAX_EFFECT_WIDTH / outputWidth.toFloat())
            layer.create((outputWidth * scale).toInt(), (outputHeight * scale).toInt())
        }
    }

    override fun onPreDraw(timestampUs: Long, transformMatrix: FloatArray) {
        super.onPreDraw(timestampUs, transformMatrix)
        if (isPreview) layer.latch()
        layer.bind(GLES20.GL_TEXTURE1, effectTransform)
        GLES20.glUniform1i(effectSampler, 1)
        GLES20.glUniform1f(effectOpacity, if (layer.isReady) 1f else 0f)
        // The camera texture lives in unit 0 and CameraView expects it to stay active.
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    override fun onDestroy() {
        if (isPreview) layer.release()
        super.onDestroy()
    }

    private companion object {
        const val MAX_EFFECT_WIDTH = 720
        const val DEFAULT_WIDTH = 720
        const val DEFAULT_HEIGHT = 1280

        const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uTexMatrix;
            uniform mat4 uEffectMatrix;
            attribute vec4 aPosition;
            attribute vec4 aTextureCoord;
            varying vec2 vTextureCoord;
            varying vec2 vEffectCoord;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                vTextureCoord = (uTexMatrix * aTextureCoord).xy;
                vEffectCoord = (uEffectMatrix * vec4(aTextureCoord.xy, 0.0, 1.0)).xy;
            }
        """

        // Effects are light on a black background. Screen blending keeps their glow and never
        // clips the camera image, and black leaves it untouched.
        const val FRAGMENT_SHADER = """#extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTextureCoord;
            varying vec2 vEffectCoord;
            uniform samplerExternalOES sTexture;
            uniform samplerExternalOES uEffect;
            uniform float uEffectOpacity;
            void main() {
                vec3 camera = texture2D(sTexture, vTextureCoord).rgb;
                vec3 light = texture2D(uEffect, vEffectCoord).rgb * uEffectOpacity;
                gl_FragColor = vec4(camera + light - camera * light, 1.0);
            }
        """
    }
}
