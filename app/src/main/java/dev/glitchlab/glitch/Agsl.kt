package dev.glitchlab.glitch

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect

/** Живой CRT-шиммер поверх «после»: бегущая полоса, микро-джиттер, мерцание строк. */
const val CRT_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float time;
uniform float amount;
half4 main(float2 coord) {
    float2 uv = coord / resolution;
    float roll = fract(uv.y * 0.5 - time * 0.11);
    float band = smoothstep(0.0, 0.06, abs(roll - 0.5));
    float glow = (1.0 - band) * 0.10 * amount;
    float jitter = sin(uv.y * 240.0 + time * 43.0) * 1.2 * amount;
    half4 c = content.eval(coord + float2(jitter, 0.0));
    float sl = 0.94 + 0.06 * sin(uv.y * resolution.y * 3.14159);
    c.rgb *= half(sl);
    c.rgb += half3(glow);
    return c;
}
"""

fun newCrtShader(): RuntimeShader? =
    if (Build.VERSION.SDK_INT >= 33) try { RuntimeShader(CRT_AGSL) } catch (t: Throwable) { null } else null

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun crtRenderEffect(shader: RuntimeShader, amount: Float, time: Float, w: Float, h: Float): ComposeRenderEffect? = try {
    shader.setFloatUniform("resolution", w, h)
    shader.setFloatUniform("time", time)
    shader.setFloatUniform("amount", amount)
    RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
} catch (t: Throwable) { null }
