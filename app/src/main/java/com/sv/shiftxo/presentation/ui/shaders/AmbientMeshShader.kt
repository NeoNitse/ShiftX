package com.sv.shiftxo.presentation.ui.shaders

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.sv.shiftxo.presentation.ui.theme.BackgroundDeep
import kotlinx.coroutines.isActive

private const val AMBIENT_MESH_AGSL = """
uniform float time;
uniform float2 resolution;
uniform float3 accentColor;

half4 main(float2 fragCoord) {
    float2 safeRes = float2(max(resolution.x, 1.0), max(resolution.y, 1.0));
    float2 uv = fragCoord / safeRes;
    float aspect = safeRes.x / safeRes.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // Subtle deep obsidian vertical base
    float3 baseTop = float3(0.035, 0.043, 0.062);
    float3 baseMid = float3(0.048, 0.058, 0.082);
    float3 baseBot = float3(0.030, 0.036, 0.052);
    float3 col = mix(baseTop, baseMid, smoothstep(0.0, 0.55, uv.y));
    col = mix(col, baseBot, smoothstep(0.55, 1.0, uv.y));

    // Slow organic domain-warped sine flow
    float t1 = time * 0.24;
    float t2 = time * 0.17;
    float warpX = sin(p.y * 2.6 + t1) * 0.11 + cos(p.x * 2.1 - t2) * 0.08;
    float warpY = cos(p.x * 2.4 - t1 * 0.9) * 0.11 + sin(p.y * 1.9 + t2 * 1.1) * 0.07;
    float2 wp = p + float2(warpX, warpY);

    // Primary drifting accent aurora lobe (upper-center / subtle diagonal drift)
    float2 lobe1Center = float2(
        sin(t1 * 0.75) * 0.24,
        -0.24 + cos(t2 * 0.85) * 0.12
    );
    float d1 = length(wp - lobe1Center);
    float lobe1 = 1.0 - smoothstep(0.0, 0.95, d1);
    lobe1 = lobe1 * lobe1;

    // Secondary soft ambient echo lobe (lower-opposite side)
    float2 lobe2Center = float2(
        cos(t2 * 0.65) * 0.26,
        0.30 + sin(t1 * 0.60) * 0.10
    );
    float d2 = length(wp - lobe2Center);
    float lobe2 = 1.0 - smoothstep(0.0, 0.92, d2);
    lobe2 = lobe2 * lobe2;

    // Cool atmospheric slate counterweight for premium depth
    float2 coolCenter = float2(
        -0.22 + cos(t1 * 0.45) * 0.15,
        0.16 + sin(t2 * 0.55) * 0.14
    );
    float dCool = length(wp - coolCenter);
    float coolLobe = 1.0 - smoothstep(0.0, 0.98, dCool);
    coolLobe = coolLobe * coolLobe;

    // Subtle organic interference shimmer
    float ribbon = 0.5 + 0.5 * sin(wp.x * 3.4 - wp.y * 2.8 + t1 * 1.1);
    float ribbonMask = smoothstep(0.25, 0.95, ribbon) * 0.045;

    float3 coolSlate = float3(0.11, 0.17, 0.29);
    col += accentColor * (lobe1 * 0.155 + lobe2 * 0.075 + ribbonMask * lobe1);
    col += coolSlate * (coolLobe * 0.12);

    // Gentle radial vignette to frame the board
    float vigDist = length(float2((uv.x - 0.5) * 1.15, (uv.y - 0.5) * 1.05));
    float vignette = 1.0 - smoothstep(0.35, 0.98, vigDist) * 0.34;
    col *= vignette;

    // Tiny micro-dither to prevent 8-bit banding on OLED displays
    float dither = sin(fragCoord.x * 12.9898 + fragCoord.y * 78.233) * 0.002;
    col = clamp(col + float3(dither, dither, dither), 0.0, 1.0);

    return half4(col.x, col.y, col.z, 1.0);
}
"""

@Composable
fun AmbientMeshBackground(
    accentColor: Color,
    modifier: Modifier = Modifier,
    reduceAnimations: Boolean = false,
) {
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(
            durationMillis = if (reduceAnimations) 220 else 720,
            easing = FastOutSlowInEasing,
        ),
        label = "ambientMeshAccent",
    )

    if (isAgslSupported(reduceAnimations) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslAmbientMeshBackground(
            accentColor = animatedAccent,
            modifier = modifier,
        )
    } else {
        FallbackAmbientMeshBackground(
            accentColor = animatedAccent,
            modifier = modifier,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslAmbientMeshBackground(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(AMBIENT_MESH_AGSL) }
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { frameNanos ->
                elapsedSeconds = ((frameNanos - startNanos) / 1_000_000_000f) % 3600f
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val shaderBrush = ShaderBrush(shader)
                onDrawBehind {
                    shader.setFloatUniform("time", elapsedSeconds)
                    shader.setFloatUniform("resolution", size.width, size.height)
                    shader.setFloatUniform(
                        "accentColor",
                        accentColor.red,
                        accentColor.green,
                        accentColor.blue,
                    )
                    drawRect(brush = shaderBrush)
                }
            },
    )
}

@Composable
private fun FallbackAmbientMeshBackground(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0A0C12),
                    BackgroundDeep,
                    Color(0xFF080A0F),
                ),
            ),
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.14f),
                    accentColor.copy(alpha = 0.04f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.45f, size.height * 0.22f),
                radius = size.maxDimension * 0.65f,
            ),
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1D2C4A).copy(alpha = 0.18f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.25f, size.height * 0.72f),
                radius = size.maxDimension * 0.58f,
            ),
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.80f, size.height * 0.82f),
                radius = size.maxDimension * 0.50f,
            ),
        )
    }
}
