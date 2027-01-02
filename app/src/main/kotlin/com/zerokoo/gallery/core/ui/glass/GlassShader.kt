package com.zerokoo.gallery.core.ui.glass

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import org.intellij.lang.annotations.Language

/** 흐린 그림의 채도만 맞춘다. 밝기를 맞추는 것은 덧칠로 한다. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun Density.blurEffect(style: GlassStyle): RenderEffect {
    val vivid = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(style.saturation) }))
    val blur = style.blur.toPx()
    return if (blur > 0) RenderEffect.createBlurEffect(blur, blur, vivid, Shader.TileMode.CLAMP) else vivid
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun Density.refractionEffect(
    style: GlassStyle,
    size: Size,
    radius: Float,
): RenderEffect {
    val shader =
        RuntimeShader(REFRACTION).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("radius", radius)
            // 둥근 모서리의 반지름보다 넓으면 안쪽에 꺾인 자국이 생긴다.
            setFloatUniform("bezel", style.bezel.toPx().coerceIn(1f, radius.coerceAtLeast(1f)))
            setFloatUniform("refraction", style.refraction.toPx())
            setFloatUniform("saturation", style.saturation)
            setFloatUniform("brightness", style.darkest, style.brightest)
            setFloatUniform("tint", style.tint.red, style.tint.green, style.tint.blue, style.tint.alpha)
            setFloatUniform("glow", style.glow * style.rim)
            setFloatUniform("glowWidth", GlowWidth.toPx())
        }
    val refract = RenderEffect.createRuntimeShaderEffect(shader, "backdrop")
    val blur = style.blur.toPx()
    return if (blur >
        0
    ) {
        RenderEffect.createChainEffect(refract, RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP))
    } else {
        refract
    }
}

/**
 * 볼록한 유리. 가장자리에서 [d] 만큼 들어온 곳의 기울기는 반원이고, 기운 만큼 안쪽의 그림을 끌어온다.
 * 밝기는 바탕을 칠하기 전에 정한 범위로 당긴다. 바탕을 진하게 하는 것보다 색이 덜 죽는다.
 * 밝은 쪽은 제곱해서 잰다. 그냥 더해서 재면 초록과 하늘색이 눈에 보이는 것보다 어둡게 나와 글이 읽히지 않는다.
 */
@Language("AGSL")
private const val REFRACTION = """
uniform shader backdrop;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float refraction;
uniform float saturation;
uniform float2 brightness;
uniform float4 tint;
uniform float glow;
uniform float glowWidth;

const float3 LUMA = float3(0.2126, 0.7152, 0.0722);

half4 main(float2 p) {
    float2 c = p - size * 0.5;
    float2 q = abs(c) - (size * 0.5 - radius);
    float2 corner = max(q, 0.0);
    float away = length(corner);
    float d = radius - away - min(max(q.x, q.y), 0.0);
    float2 normal = away > 0.0 ? corner / away : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    normal *= sign(c);

    float t = clamp(1.0 - d / bezel, 0.0, 1.0);
    float bend = 1.0 - sqrt(1.0 - t * t);
    float3 rgb = backdrop.eval(p - normal * bend * refraction).rgb;

    float luma = dot(rgb, LUMA);
    rgb = clamp(luma + (rgb - luma) * saturation, 0.0, 1.0);
    rgb *= min(1.0, brightness.y / max(sqrt(dot(rgb * rgb, LUMA)), 0.001));
    rgb = min(rgb + max(brightness.x - dot(rgb, LUMA), 0.0), 1.0);

    rgb = mix(rgb, tint.rgb, tint.a);
    float edge = clamp(1.0 - d / glowWidth, 0.0, 1.0);
    rgb = mix(rgb, float3(1.0), glow * edge * edge);
    return half4(half3(rgb), 1.0);
}
"""
