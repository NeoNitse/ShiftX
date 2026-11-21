package com.sv.shiftxo.presentation.ui.shaders

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sv.shiftxo.presentation.ui.theme.BoardSurface
import com.sv.shiftxo.presentation.ui.theme.BoardSurfaceBottom
import com.sv.shiftxo.presentation.ui.theme.BoardSurfaceTop

private const val REACTIVE_BOARD_AGSL = """
uniform float2 resolution;
uniform float2 lightPos;
uniform float lightIntensity;
uniform float3 lightColor;
uniform float2 rippleOrigin;
uniform float rippleProgress;
uniform float3 rippleColor;

half4 main(float2 fragCoord) {
    float2 safeRes = float2(max(resolution.x, 1.0), max(resolution.y, 1.0));
    float minDim = max(min(safeRes.x, safeRes.y), 1.0);
    float2 uv = fragCoord / safeRes;

    // Smoked glass / dark brushed anodized metal base (deep obsidian so graphite cells stand out cleanly)
    float3 topMetal = float3(0.088, 0.104, 0.140);
    float3 midMetal = float3(0.064, 0.076, 0.104);
    float3 botMetal = float3(0.046, 0.055, 0.076);
    float3 col = mix(topMetal, midMetal, smoothstep(0.0, 0.55, uv.y));
    col = mix(col, botMetal, smoothstep(0.55, 1.0, uv.y));

    // Fine horizontal brushed-metal anisotropic micro-lines
    float brushWave = sin(fragCoord.y * 1.35 + sin(fragCoord.x * 0.035) * 1.4);
    float brushed = brushWave * 0.0065;
    col += float3(brushed, brushed, brushed * 1.15);

    // Subtle smoked-glass diagonal reflection band near upper-left
    float diag = uv.x * 0.65 + uv.y * 0.85;
    float glassSheen = (1.0 - smoothstep(0.18, 0.62, diag)) * smoothstep(0.0, 0.22, diag);
    col += float3(0.036, 0.044, 0.060) * glassSheen;

    // Reactive GPU point light bathing the board and nearby cell bezels
    float clampedLight = clamp(lightIntensity, 0.0, 1.5);
    if (clampedLight > 0.001) {
        float lDist = length(fragCoord - lightPos) / minDim;
        float broadGlow = 1.0 - smoothstep(0.0, 0.92, lDist);
        broadGlow = broadGlow * broadGlow;
        float coreGlow = 1.0 - smoothstep(0.0, 0.38, lDist);
        coreGlow = coreGlow * coreGlow;

        float metallicCatch = 1.0 + brushWave * 0.18;
        col += lightColor * clampedLight * (broadGlow * 0.24 + coreGlow * 0.17) * metallicCatch;

        // Subtle rim reflection along edges closest to the point light
        float edgeDist = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
        float edgeMask = 1.0 - smoothstep(0.0, 0.065, edgeDist);
        col += lightColor * clampedLight * edgeMask * broadGlow * 0.22;
    }

    // Reactive radial shockwave ripple emitted when a piece lands
    float rp = clamp(rippleProgress, 0.0, 1.0);
    if (rp > 0.001 && rp < 0.999) {
        float rDist = length(fragCoord - rippleOrigin) / minDim;
        float waveRadius = rp * 0.92;
        float distFromRing = abs(rDist - waveRadius);

        float ringSharp = 1.0 - smoothstep(0.0, 0.085, distFromRing);
        ringSharp = ringSharp * ringSharp;

        float behindWave = 1.0 - smoothstep(waveRadius - 0.03, waveRadius + 0.02, rDist);
        float trailFade = (1.0 - smoothstep(0.0, 0.22, clamp(waveRadius - rDist, 0.0, 1.0))) * behindWave;

        float fadeIn = smoothstep(0.0, 0.07, rp);
        float fadeOut = (1.0 - rp) * (1.0 - rp);
        float envelope = fadeIn * fadeOut;

        col += rippleColor * (ringSharp * 0.48 + trailFade * 0.12) * envelope;
        col += float3(1.0, 1.0, 1.0) * (ringSharp * ringSharp * 0.20) * envelope;
    }

    // Delicate inner depth vignette around outer edges
    float frameVig = smoothstep(0.0, 0.08, min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y)));
    col *= mix(0.86, 1.0, frameVig);

    col = clamp(col, 0.0, 1.0);
    return half4(col.x, col.y, col.z, 1.0);
}
"""

@Composable
fun ReactiveBoardSurface(
    lightPosProvider: () -> Offset,
    lightIntensityProvider: () -> Float,
    lightColor: Color,
    rippleOrigin: Offset,
    rippleProgressProvider: () -> Float,
    rippleColor: Color,
    modifier: Modifier = Modifier,
    reduceAnimations: Boolean = false,
) {
    if (isAgslSupported(reduceAnimations) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslReactiveBoardSurface(
            lightPosProvider = lightPosProvider,
            lightIntensityProvider = lightIntensityProvider,
            lightColor = lightColor,
            rippleOrigin = rippleOrigin,
            rippleProgressProvider = rippleProgressProvider,
            rippleColor = rippleColor,
            modifier = modifier,
        )
    } else {
        FallbackReactiveBoardSurface(
            lightPosProvider = lightPosProvider,
            lightIntensityProvider = lightIntensityProvider,
            lightColor = lightColor,
            rippleOrigin = rippleOrigin,
            rippleProgressProvider = rippleProgressProvider,
            rippleColor = rippleColor,
            showRipple = !reduceAnimations,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslReactiveBoardSurface(
    lightPosProvider: () -> Offset,
    lightIntensityProvider: () -> Float,
    lightColor: Color,
    rippleOrigin: Offset,
    rippleProgressProvider: () -> Float,
    rippleColor: Color,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(REACTIVE_BOARD_AGSL) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val shaderBrush = ShaderBrush(shader)
                onDrawBehind {
                    val lightPos = lightPosProvider()
                    val lightIntensity = lightIntensityProvider()
                    val rippleProgress = rippleProgressProvider()

                    shader.setFloatUniform("resolution", size.width, size.height)
                    shader.setFloatUniform("lightPos", lightPos.x, lightPos.y)
                    shader.setFloatUniform("lightIntensity", lightIntensity)
                    shader.setFloatUniform(
                        "lightColor",
                        lightColor.red,
                        lightColor.green,
                        lightColor.blue,
                    )
                    shader.setFloatUniform("rippleOrigin", rippleOrigin.x, rippleOrigin.y)
                    shader.setFloatUniform("rippleProgress", rippleProgress)
                    shader.setFloatUniform(
                        "rippleColor",
                        rippleColor.red,
                        rippleColor.green,
                        rippleColor.blue,
                    )
                    drawRect(brush = shaderBrush)
                }
            },
    )
}

@Composable
private fun FallbackReactiveBoardSurface(
    lightPosProvider: () -> Offset,
    lightIntensityProvider: () -> Float,
    lightColor: Color,
    rippleOrigin: Offset,
    rippleProgressProvider: () -> Float,
    rippleColor: Color,
    showRipple: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val minDim = size.minDimension.coerceAtLeast(1f)
        val lightPos = lightPosProvider()
        val lightIntensity = lightIntensityProvider()
        val rippleProgress = if (showRipple) rippleProgressProvider() else 0f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(BoardSurfaceTop, BoardSurface, BoardSurfaceBottom),
            ),
        )

        // Subtle smoked glass diagonal highlight
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.045f),
                    Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset(size.width * 0.65f, size.height * 0.65f),
            ),
        )

        if (lightIntensity > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lightColor.copy(alpha = (0.28f * lightIntensity).coerceIn(0f, 0.45f)),
                        lightColor.copy(alpha = (0.10f * lightIntensity).coerceIn(0f, 0.20f)),
                        Color.Transparent,
                    ),
                    center = lightPos,
                    radius = minDim * 0.72f,
                ),
            )
        }

        if (showRipple && rippleProgress in 0.005f..0.995f) {
            val fade = (1f - rippleProgress) * (1f - rippleProgress)
            val radius = minDim * 0.90f * rippleProgress
            drawCircle(
                color = rippleColor.copy(alpha = 0.42f * fade),
                radius = radius,
                center = rippleOrigin,
                style = Stroke(width = (8.dp.toPx() * (1f - rippleProgress * 0.5f)).coerceAtLeast(1.5f)),
            )
        }
    }
}
