package com.example.media

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.FramingConfig
import com.example.model.FramingMode
import kotlin.math.max
import kotlin.math.min

/**
 * Hardware-accelerated OpenGL ES 2.0 Media3 GlEffect that transforms any source video
 * into an exact 1:1 square output frame matching the preview canvas:
 * - Mode 0 (CROP_PAN_ZOOM): Aspect-fill 1:1 with user zoom (>= 1f) and normalized panX/panY.
 * - Mode 1 (FIT_SOLID): Full frame scaled to fit inside 1:1 over a solid RGB background.
 * - Mode 2 (FIT_BLUR): Full frame scaled to fit inside 1:1 over a smooth blurred fill backdrop.
 */
@OptIn(UnstableApi::class)
class SquareFrameEffect(
    private val framing: FramingConfig,
    private val maxOutputSize: Int = 1080
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return SquareFrameShaderProgram(useHdr, framing, maxOutputSize)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@OptIn(UnstableApi::class)
private class SquareFrameShaderProgram(
    useHdr: Boolean,
    private val framing: FramingConfig,
    private val maxOutputSize: Int
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram = try {
        GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        }
    } catch (e: GlUtil.GlException) {
        throw VideoFrameProcessingException(e)
    }

    private var inputAspect: Float = 1f
    private var outputSizePx: Int = 1080

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        inputAspect = if (inputHeight > 0) inputWidth.toFloat() / inputHeight.toFloat() else 1f
        val maxSide = max(inputWidth, inputHeight).coerceAtLeast(360)
        // Ensure even dimensions for H.264/H.265 hardware encoders
        val rawTarget = min(maxSide, maxOutputSize)
        outputSizePx = (rawTarget / 2) * 2
        return Size(outputSizePx, outputSizePx)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)

            val modeInt = when (framing.mode) {
                FramingMode.CROP_PAN_ZOOM -> 0
                FramingMode.FIT_SOLID -> 1
                FramingMode.FIT_BLUR -> 2
            }
            glProgram.setIntUniform("uMode", modeInt)
            glProgram.setFloatUniform("uInputAspect", inputAspect)

            // Crop mode UV mapping parameters
            val zoom = framing.zoom.coerceIn(1f, 4f)
            val cropSpanU: Float
            val cropSpanV: Float
            if (inputAspect >= 1f) {
                cropSpanU = 1f / (inputAspect * zoom)
                cropSpanV = 1f / zoom
            } else {
                cropSpanU = 1f / zoom
                cropSpanV = inputAspect / zoom
            }
            val maxShiftU = ((1f - cropSpanU) * 0.5f).coerceAtLeast(0f)
            val maxShiftV = ((1f - cropSpanV) * 0.5f).coerceAtLeast(0f)
            val centerU = 0.5f - framing.panX.coerceIn(-1f, 1f) * maxShiftU
            val centerV = 0.5f + framing.panY.coerceIn(-1f, 1f) * maxShiftV
            glProgram.setFloatsUniform("uCropParams", floatArrayOf(centerU, centerV, cropSpanU, cropSpanV))

            // Fit mode foreground normalized bounds inside [0, 1]
            val fitWidthNorm: Float
            val fitHeightNorm: Float
            if (inputAspect >= 1f) {
                fitWidthNorm = 1f
                fitHeightNorm = 1f / inputAspect
            } else {
                fitWidthNorm = inputAspect
                fitHeightNorm = 1f
            }
            glProgram.setFloatsUniform("uFitSize", floatArrayOf(fitWidthNorm, fitHeightNorm))

            // Solid fill RGB
            val argb = framing.padColor.argbInt
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            glProgram.setFloatsUniform("uBgColor", floatArrayOf(r, g, b))

            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform int uMode;
            uniform float uInputAspect;
            uniform vec4 uCropParams; // centerU, centerV, spanU, spanV
            uniform vec2 uFitSize;    // fitWidthNorm, fitHeightNorm
            uniform vec3 uBgColor;
            varying vec2 vTexSamplingCoord;

            vec4 sampleBlurredBg(vec2 uv) {
                // Scale-to-fill background UV mapping
                vec2 bgSpan = (uInputAspect >= 1.0)
                    ? vec2(1.0 / uInputAspect, 1.0)
                    : vec2(1.0, uInputAspect);
                vec2 baseUv = vec2(0.5) + (uv - vec2(0.5)) * bgSpan;

                // 25-tap Gaussian-weighted blur across wide radius
                vec4 sum = vec4(0.0);
                float totalWeight = 0.0;
                float stepSize = 0.022;
                for (int x = -2; x <= 2; x++) {
                    for (int y = -2; y <= 2; y++) {
                        float dist2 = float(x * x + y * y);
                        float w = exp(-dist2 / 4.5);
                        vec2 offset = vec2(float(x), float(y)) * stepSize;
                        vec2 sampleUv = clamp(baseUv + offset, vec2(0.002), vec2(0.998));
                        sum += texture2D(uTexSampler, sampleUv) * w;
                        totalWeight += w;
                    }
                }
                vec4 blurred = sum / totalWeight;
                // Subtle darkening so foreground pops cleanly
                return vec4(blurred.rgb * 0.62, 1.0);
            }

            void main() {
                vec2 uv = vTexSamplingCoord;

                if (uMode == 0) {
                    // CROP / PAN & ZOOM
                    vec2 sampleUv = vec2(
                        uCropParams.x + (uv.x - 0.5) * uCropParams.z,
                        uCropParams.y + (uv.y - 0.5) * uCropParams.w
                    );
                    sampleUv = clamp(sampleUv, vec2(0.001), vec2(0.999));
                    gl_FragColor = texture2D(uTexSampler, sampleUv);
                } else {
                    // FIT / PAD (Solid or Blurred)
                    vec2 halfFit = uFitSize * 0.5;
                    vec2 minBound = vec2(0.5) - halfFit;
                    vec2 maxBound = vec2(0.5) + halfFit;

                    if (uv.x >= minBound.x && uv.x <= maxBound.x &&
                        uv.y >= minBound.y && uv.y <= maxBound.y) {
                        vec2 fgUv = (uv - minBound) / uFitSize;
                        fgUv = clamp(fgUv, vec2(0.001), vec2(0.999));
                        gl_FragColor = texture2D(uTexSampler, fgUv);
                    } else if (uMode == 2) {
                        gl_FragColor = sampleBlurredBg(uv);
                    } else {
                        gl_FragColor = vec4(uBgColor, 1.0);
                    }
                }
            }
        """
    }
}
