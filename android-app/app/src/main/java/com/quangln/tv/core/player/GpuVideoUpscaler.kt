package com.quangln.tv.core.player

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.quangln.tv.core.data.UpscaleMode

/**
 * Real-time GPU Video Upscaling & Sharpening (Level 2) built on Media3 [GlEffect].
 * Supports:
 * - [UpscaleMode.CAS]: Fast 1-pass Contrast Adaptive Sharpening (ideal for low-end TV Boxes).
 * - [UpscaleMode.FSR]: 2-pass AMD FSR 1.0 style directional EASU (<=720p -> 1080p) + RCAS sharpening
 *   with IPTV macro-block noise gating.
 */
@OptIn(UnstableApi::class)
object GpuVideoUpscaler {

    fun buildEffects(
        mode: UpscaleMode,
        autoOnly720p: Boolean,
        sharpness: Float
    ): List<Effect> {
        val clampedSharpness = sharpness.coerceIn(0f, 1f)
        return when (mode) {
            UpscaleMode.AUTO, UpscaleMode.OFF -> emptyList()
            UpscaleMode.CAS -> {
                val maxSrc = if (autoOnly720p) 720 else Int.MAX_VALUE
                listOf(RcasSharpenEffect(clampedSharpness, maxSourceHeight = maxSrc, passCtx = null))
            }
            UpscaleMode.FSR -> {
                val ctx = UpscalePassContext()
                listOf(
                    EasuUpscaleEffect(
                        maxOutWidth = 1920,
                        maxOutHeight = 1080,
                        maxSourceHeight = if (autoOnly720p) 720 else 1079,
                        passCtx = ctx
                    ),
                    RcasSharpenEffect(
                        sharpness = clampedSharpness,
                        maxSourceHeight = if (autoOnly720p) 720 else Int.MAX_VALUE,
                        passCtx = ctx
                    )
                )
            }
            UpscaleMode.FSR_4K -> {
                val ctx = UpscalePassContext()
                listOf(
                    EasuUpscaleEffect(
                        maxOutWidth = 3840,
                        maxOutHeight = 2160,
                        maxSourceHeight = if (autoOnly720p) 1080 else 2159,
                        passCtx = ctx
                    ),
                    RcasSharpenEffect(
                        sharpness = clampedSharpness,
                        maxSourceHeight = if (autoOnly720p) 1080 else Int.MAX_VALUE,
                        passCtx = ctx
                    )
                )
            }
        }
    }

    fun activeBadge(
        mode: UpscaleMode,
        autoOnly720p: Boolean,
        sourceHeight: Int,
        isAutoMode: Boolean = false
    ): String {
        if (mode == UpscaleMode.OFF || mode == UpscaleMode.AUTO || sourceHeight <= 0) return ""
        val core = when (mode) {
            UpscaleMode.AUTO, UpscaleMode.OFF -> ""
            UpscaleMode.CAS -> if (autoOnly720p && sourceHeight > 720) "" else "CAS Nét"
            UpscaleMode.FSR -> {
                if (autoOnly720p && sourceHeight > 720) "" else if (sourceHeight < 1080) "FSR ↑1080p" else "FSR Nét"
            }
            UpscaleMode.FSR_4K -> {
                if (autoOnly720p && sourceHeight >= 2160) "" else if (sourceHeight < 2160) "FSR ↑4K" else "FSR Nét"
            }
        }
        return if (core.isNotEmpty() && isAutoMode) "Auto • $core" else core
    }
}

private class UpscalePassContext(
    @Volatile var sourceHeight: Int = 0,
    @Volatile var upscaled: Boolean = false
)

@OptIn(UnstableApi::class)
private class EasuUpscaleEffect(
    private val maxOutWidth: Int,
    private val maxOutHeight: Int,
    private val maxSourceHeight: Int,
    private val passCtx: UpscalePassContext
) : GlEffect {

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        passCtx.sourceHeight = inputHeight
        val skip = inputHeight <= 0 || inputHeight >= maxOutHeight || inputHeight > maxSourceHeight
        passCtx.upscaled = !skip
        return skip
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return EasuShaderProgram(useHdr, maxOutWidth, maxOutHeight, maxSourceHeight, passCtx)
    }
}

@OptIn(UnstableApi::class)
private class RcasSharpenEffect(
    private val sharpness: Float,
    private val maxSourceHeight: Int,
    private val passCtx: UpscalePassContext?
) : GlEffect {

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        val srcHeight = passCtx?.sourceHeight?.takeIf { it > 0 } ?: inputHeight
        return sharpness <= 0.01f || srcHeight > maxSourceHeight
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return RcasShaderProgram(useHdr, sharpness, maxSourceHeight, passCtx)
    }
}

@OptIn(UnstableApi::class)
private abstract class FullscreenQuadShaderProgram(
    useHdr: Boolean,
    fragmentShaderGlsl: String
) : BaseGlShaderProgram(useHdr, 1) {

    protected val glProgram: GlProgram = try {
        GlProgram(VERTEX_SHADER_ES100, fragmentShaderGlsl).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        }
    } catch (e: GlUtil.GlException) {
        throw VideoFrameProcessingException(e)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        try {
            super.release()
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER_ES100 = """
            attribute vec4 aFramePosition;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexCoord = aFramePosition.xy * 0.5 + 0.5;
            }
        """
    }
}

/**
 * Pass 1: Edge-Adaptive Spatial Upsampling (12-tap directional Lanczos-2 + 4-neighbor deringing).
 */
@OptIn(UnstableApi::class)
private class EasuShaderProgram(
    useHdr: Boolean,
    private val maxOutWidth: Int,
    private val maxOutHeight: Int,
    private val maxSourceHeight: Int,
    private val passCtx: UpscalePassContext
) : FullscreenQuadShaderProgram(useHdr, EASU_FRAGMENT_SHADER) {

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        passCtx.sourceHeight = inputHeight
        val safeW = inputWidth.coerceAtLeast(2)
        val safeH = inputHeight.coerceAtLeast(2)
        val shouldUpscale = safeH in 240 until maxOutHeight && safeH <= maxSourceHeight

        glProgram.setFloatsUniform("uInputSize", floatArrayOf(safeW.toFloat(), safeH.toFloat()))
        glProgram.setFloatsUniform("uInputTexelSize", floatArrayOf(1f / safeW.toFloat(), 1f / safeH.toFloat()))

        if (!shouldUpscale) {
            passCtx.upscaled = false
            glProgram.setFloatUniform("uPassthrough", 1f)
            return Size(safeW, safeH)
        }

        val maxTexBuf = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTexBuf, 0)
        val maxTexSize = maxTexBuf[0].takeIf { it >= 1024 } ?: 4096
        val effMaxW = minOf(maxOutWidth, maxTexSize)
        val effMaxH = minOf(maxOutHeight, maxTexSize)

        val scale = minOf(effMaxW.toFloat() / safeW.toFloat(), effMaxH.toFloat() / safeH.toFloat()).coerceAtLeast(1f)
        val outW = ((safeW * scale).toInt() and 0x7FFFFFFE).coerceIn(2, effMaxW)
        val outH = ((safeH * scale).toInt() and 0x7FFFFFFE).coerceIn(2, effMaxH)
        passCtx.upscaled = true
        glProgram.setFloatUniform("uPassthrough", 0f)
        return Size(outW, outH)
    }

    companion object {
        private const val EASU_FRAGMENT_SHADER = """
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uInputSize;
            uniform vec2 uInputTexelSize;
            uniform float uPassthrough;
            varying vec2 vTexCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            float easuTap(vec2 off, vec2 dir, vec2 len2, float lob) {
                vec2 v = vec2(dot(off, dir), dot(off, vec2(-dir.y, dir.x))) * len2;
                float d2 = min(dot(v, v), 4.0);
                float wB = 0.4 * d2 - 1.0;
                float wA = lob * d2 - 1.0;
                wB = 1.5625 * wB * wB - 0.5625;
                wA = wA * wA;
                return wB * wA;
            }

            void main() {
                if (uPassthrough > 0.5) {
                    gl_FragColor = texture2D(uTexSampler, vTexCoord);
                    return;
                }

                // Texel center & sub-pixel offset matching AMD FSR EASU grid
                vec2 pp = vTexCoord * uInputSize - vec2(0.5);
                vec2 fp = floor(pp);
                vec2 p = pp - fp;
                vec2 baseUv = (fp + vec2(0.5)) * uInputTexelSize;

                // 12-tap neighborhood (cross + outer ring without distant corners)
                vec3 f = texture2D(uTexSampler, baseUv).rgb;
                vec3 b = texture2D(uTexSampler, baseUv + vec2( 0.0, -1.0) * uInputTexelSize).rgb;
                vec3 c = texture2D(uTexSampler, baseUv + vec2( 1.0, -1.0) * uInputTexelSize).rgb;
                vec3 e = texture2D(uTexSampler, baseUv + vec2(-1.0,  0.0) * uInputTexelSize).rgb;
                vec3 g = texture2D(uTexSampler, baseUv + vec2( 1.0,  0.0) * uInputTexelSize).rgb;
                vec3 h = texture2D(uTexSampler, baseUv + vec2( 2.0,  0.0) * uInputTexelSize).rgb;
                vec3 i = texture2D(uTexSampler, baseUv + vec2(-1.0,  1.0) * uInputTexelSize).rgb;
                vec3 j = texture2D(uTexSampler, baseUv + vec2( 0.0,  1.0) * uInputTexelSize).rgb;
                vec3 k = texture2D(uTexSampler, baseUv + vec2( 1.0,  1.0) * uInputTexelSize).rgb;
                vec3 l = texture2D(uTexSampler, baseUv + vec2( 2.0,  1.0) * uInputTexelSize).rgb;
                vec3 n = texture2D(uTexSampler, baseUv + vec2( 0.0,  2.0) * uInputTexelSize).rgb;
                vec3 o = texture2D(uTexSampler, baseUv + vec2( 1.0,  2.0) * uInputTexelSize).rgb;

                float lf = luma(f);
                float lb = luma(b);
                float lc = luma(c);
                float le = luma(e);
                float lg = luma(g);
                float lh = luma(h);
                float li = luma(i);
                float lj = luma(j);
                float lk = luma(k);
                float ll = luma(l);
                float ln = luma(n);
                float lo = luma(o);

                // Local directional gradients over the 4 bilinear quadrants around p
                vec2 dir0 = vec2(lg - le, lj - lb);
                vec2 dir1 = vec2(lh - lf, lk - lc);
                vec2 dir2 = vec2(lk - li, ln - lf);
                vec2 dir3 = vec2(ll - lj, lo - lg);

                float lenSq0 = dot(dir0, dir0);
                float lenSq1 = dot(dir1, dir1);
                float lenSq2 = dot(dir2, dir2);
                float lenSq3 = dot(dir3, dir3);

                // Align directions consistently before bilinear blend
                vec2 dir = dir0 * ((1.0 - p.x) * (1.0 - p.y));
                dir += (dot(dir0, dir1) < 0.0 ? -dir1 : dir1) * (p.x * (1.0 - p.y));
                dir += (dot(dir0, dir2) < 0.0 ? -dir2 : dir2) * ((1.0 - p.x) * p.y);
                dir += (dot(dir0, dir3) < 0.0 ? -dir3 : dir3) * (p.x * p.y);

                float dirLen2 = dot(dir, dir);
                dir = (dirLen2 > 1e-5) ? (dir * inversesqrt(dirLen2)) : vec2(1.0, 0.0);

                // Edge anisotropy & negative-lobe control
                float edgeStrength = clamp(sqrt(max(max(lenSq0, lenSq1), max(lenSq2, lenSq3))) * 2.5, 0.0, 1.0);
                float stretch = 1.0 / max(abs(dir.x), abs(dir.y));
                vec2 len2 = mix(vec2(1.0), vec2(1.0 + 0.85 * edgeStrength * (stretch - 1.0), 1.0 - 0.35 * edgeStrength), edgeStrength);
                float lob = mix(0.5, 0.28, edgeStrength);

                float wf = easuTap(vec2( 0.0,  0.0) - p, dir, len2, lob);
                float wg = easuTap(vec2( 1.0,  0.0) - p, dir, len2, lob);
                float wj = easuTap(vec2( 0.0,  1.0) - p, dir, len2, lob);
                float wk = easuTap(vec2( 1.0,  1.0) - p, dir, len2, lob);
                float wb = easuTap(vec2( 0.0, -1.0) - p, dir, len2, lob);
                float wc = easuTap(vec2( 1.0, -1.0) - p, dir, len2, lob);
                float we = easuTap(vec2(-1.0,  0.0) - p, dir, len2, lob);
                float wh = easuTap(vec2( 2.0,  0.0) - p, dir, len2, lob);
                float wi = easuTap(vec2(-1.0,  1.0) - p, dir, len2, lob);
                float wl = easuTap(vec2( 2.0,  1.0) - p, dir, len2, lob);
                float wn = easuTap(vec2( 0.0,  2.0) - p, dir, len2, lob);
                float wo = easuTap(vec2( 1.0,  2.0) - p, dir, len2, lob);

                vec3 accum =
                    f * wf + g * wg + j * wj + k * wk +
                    b * wb + c * wc + e * we + h * wh +
                    i * wi + l * wl + n * wn + o * wo;
                float wSum = wf + wg + wj + wk + wb + wc + we + wh + wi + wl + wn + wo;
                vec3 color = accum / max(wSum, 1e-4);

                // Anti-ringing clamp against the 2x2 nearest texels
                vec3 mn4 = min(min(f, g), min(j, k));
                vec3 mx4 = max(max(f, g), max(j, k));
                color = clamp(color, mn4, mx4);

                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}

/**
 * Pass 2 (and standalone CAS mode): Contrast Adaptive Sharpening with IPTV compression-noise gate.
 */
@OptIn(UnstableApi::class)
private class RcasShaderProgram(
    useHdr: Boolean,
    private val sharpness: Float,
    private val maxSourceHeight: Int,
    private val passCtx: UpscalePassContext?
) : FullscreenQuadShaderProgram(useHdr, RCAS_FRAGMENT_SHADER) {

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val safeW = inputWidth.coerceAtLeast(2)
        val safeH = inputHeight.coerceAtLeast(2)
        val srcHeight = passCtx?.sourceHeight?.takeIf { it > 0 } ?: safeH
        val bypassed = sharpness <= 0.01f || srcHeight > maxSourceHeight

        glProgram.setFloatsUniform("uTexelSize", floatArrayOf(1f / safeW.toFloat(), 1f / safeH.toFloat()))
        glProgram.setFloatUniform("uSharpness", if (bypassed) 0f else sharpness.coerceIn(0f, 1f))
        return Size(safeW, safeH)
    }

    companion object {
        private const val RCAS_FRAGMENT_SHADER = """
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uSharpness;
            varying vec2 vTexCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            void main() {
                vec3 e = texture2D(uTexSampler, vTexCoord).rgb;
                if (uSharpness <= 0.005) {
                    gl_FragColor = vec4(e, 1.0);
                    return;
                }

                vec3 b = texture2D(uTexSampler, vTexCoord + vec2( 0.0, -uTexelSize.y)).rgb;
                vec3 d = texture2D(uTexSampler, vTexCoord + vec2(-uTexelSize.x,  0.0)).rgb;
                vec3 f = texture2D(uTexSampler, vTexCoord + vec2( uTexelSize.x,  0.0)).rgb;
                vec3 h = texture2D(uTexSampler, vTexCoord + vec2( 0.0,  uTexelSize.y)).rgb;

                float lb = luma(b);
                float ld = luma(d);
                float le = luma(e);
                float lf = luma(f);
                float lh = luma(h);

                float mnL = min(min(lb, ld), min(lf, lh));
                float mxL = max(max(lb, ld), max(lf, lh));
                float nz = 0.25 * (lb + ld + lf + lh) - le;
                float range = max(mxL - mnL, 1e-4);

                // Suppress high-frequency IPTV macro-block artifacts while keeping edges/text sharp
                float noiseGate = smoothstep(0.018, 0.075, range);

                // AMD RCAS-style adaptive negative lobe weight capped to avoid clipping/halos
                float hitMin = min(mnL, le) / max(4.0 * max(mxL, le), 1e-4);
                float hitMax = (1.0 - max(mxL, le)) / max(4.0 * min(mnL, le) - 4.0, -1e-4);
                float lobe = max(-hitMin, -hitMax);
                float maxLobe = mix(-0.04, -0.18, clamp(uSharpness, 0.0, 1.0));
                float w = clamp(lobe, maxLobe, 0.0) * noiseGate;

                // Apply sharpening on luminance delta and reconstruct RGB cleanly
                float rcpWeight = 1.0 / (1.0 + 4.0 * w);
                float sharpL = (lb * w + ld * w + lf * w + lh * w + le) * rcpWeight;
                float deltaL = (sharpL - le) * (1.0 - clamp(abs(nz) / range, 0.0, 0.5));
                vec3 outColor = clamp(e + vec3(deltaL), min(e, min(min(b, d), min(f, h))), max(e, max(max(b, d), max(f, h))));

                gl_FragColor = vec4(outColor, 1.0);
            }
        """
    }
}
