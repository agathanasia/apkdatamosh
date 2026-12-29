package dev.glitchlab.glitch.effects

import dev.glitchlab.glitch.b
import dev.glitchlab.glitch.g
import dev.glitchlab.glitch.lum
import dev.glitchlab.glitch.mix
import dev.glitchlab.glitch.r
import dev.glitchlab.glitch.rgb
import dev.glitchlab.model.GlitchEffect
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pixel drag: для случайно выбранных полос якорный пиксель «протягивается»
 * вдоль оси с весом (1 - t)^decay — экспоненциальное затухание шлейфа.
 * Опциональный гейт по локальному градиенту яркости (маска краёв).
 */
object SmearEffect {

    fun apply(px: IntArray, w: Int, h: Int, e: GlitchEffect, rnd: Random) {
        val s = e.strength
        val dir = e.p("dir").toInt()
        val lenF = e.p("length"); val decay = e.p("decay")
        val gate = e.p("edge"); val density = e.p("density")
        if (dir != 1) axis(px, w, h, false, s, lenF, decay, gate, density, rnd)
        if (dir != 0) axis(px, w, h, true, s, lenF, decay, gate, density, rnd)
    }

    private fun axis(
        px: IntArray, w: Int, h: Int, vertical: Boolean,
        s: Float, lenF: Float, decay: Float, gate: Float, density: Float, rnd: Random
    ) {
        val lines = if (vertical) w else h
        val span = if (vertical) h else w
        val maxLen = (span * lenF).toInt().coerceAtLeast(4)
        val bands = ((lines / 6f) * density * (0.3f + s)).toInt().coerceAtLeast(3)
        val maxThick = 1 + (6 * s).toInt()

        repeat(bands) {
            val line0 = rnd.nextInt(lines)
            val thick = 1 + rnd.nextInt(maxThick)
            val len = (maxLen * (0.25f + 0.75f * rnd.nextFloat())).toInt().coerceAtLeast(3)
            val a0 = rnd.nextInt(span)
            val sign = if (rnd.nextBoolean()) 1 else -1

            for (t in 0 until thick) {
                val line = line0 + t
                if (line >= lines) break

                fun idx(a: Int) = if (vertical) a * w + line else line * w + a

                var ar = 0; var ag = 0; var ab = 0
                for (k in -1..1) {
                    val c = px[idx((a0 + k).coerceIn(0, span - 1))]
                    ar += r(c); ag += g(c); ab += b(c)
                }
                val anchor = rgb(ar / 3, ag / 3, ab / 3)

                if (gate > 0f) {
                    val grad = abs(lum(px[idx((a0 + 2).coerceAtMost(span - 1))]) -
                                   lum(px[idx((a0 - 2).coerceAtLeast(0))]))
                    if (grad < gate * 140) continue
                }

                for (i in 0 until len) {
                    val a = a0 + i * sign
                    if (a < 0 || a >= span) break
                    val tt = i.toFloat() / len
                    val weight = Math.pow((1f - tt).toDouble(), decay.toDouble()).toFloat() * (0.5f + 0.5f * s)
                    val p = idx(a)
                    px[p] = mix(px[p], anchor, weight)
                }
            }
        }
    }
}