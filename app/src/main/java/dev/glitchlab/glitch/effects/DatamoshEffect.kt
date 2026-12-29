package dev.glitchlab.glitch.effects

import dev.glitchlab.glitch.ValueNoise
import dev.glitchlab.glitch.mix
import dev.glitchlab.model.GlitchEffect
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Имитация сбоев P-кадров: изображение делится на макроблоки.
 * Гладкое поле векторов движения задаётся value-noise; каждое «поколение»
 * сэмплит ПРЕДЫДУЩЕЕ состояние кадра со сдвигом (удержание старых векторов),
 * из-за чего объекты растекаются шлейфами. Часть блоков обновляется как I-блоки.
 */
object DatamoshEffect {

    fun apply(px: IntArray, w: Int, h: Int, e: GlitchEffect, rnd: Random) {
        val s = e.strength
        val bs = e.p("block").toInt().coerceIn(4, 64)
        val iters = e.p("iters").toInt().coerceIn(1, 6)
        val hold = e.p("hold"); val refresh = e.p("refresh"); val flow = e.p("flow")
        val noise = ValueNoise(e.seed)
        val base = px.copyOf()
        val cols = (w + bs - 1) / bs; val rows = (h + bs - 1) / bs
        val pApply = 0.2f + 0.75f * s
        val blend = 0.45f + 0.5f * hold

        repeat(iters) {
            val prev = px.copyOf()
            for (by in 0 until rows) for (bx in 0 until cols) {
                if (rnd.nextFloat() > pApply) continue
                val x0 = bx * bs; val y0 = by * bs

                if (rnd.nextFloat() < refresh * 0.6f) {
                    copyBlock(base, px, w, h, x0, y0, bs)
                    continue
                }

                val ang = noise.at(bx * 0.31f, by * 0.31f) * 6.28318f * (0.5f + flow)
                val mag = bs * (0.6f + 3f * s) *
                    (0.35f + 0.65f * noise.at(bx * 0.11f + 13.7f, by * 0.11f + 7.3f))
                val dx = (cos(ang) * mag).toInt()
                val dy = (sin(ang) * mag).toInt()

                for (yy in 0 until bs) {
                    val ty = y0 + yy; if (ty >= h) break
                    val sy = (ty + dy).coerceIn(0, h - 1)
                    for (xx in 0 until bs) {
                        val tx = x0 + xx; if (tx >= w) break
                        val sx = (tx + dx).coerceIn(0, w - 1)
                        px[ty * w + tx] = mix(px[ty * w + tx], prev[sy * w + sx], blend)
                    }
                }

                if (rnd.nextFloat() < 0.2f * s) {
                    val shift = (dx / 2).coerceIn(-bs, bs)
                    val xEnd = min(x0 + bs, w) - 1
                    for (yy in 0 until bs) {
                        val ty = y0 + yy; if (ty >= h) break
                        for (xx in 0 until bs) {
                            val tx = x0 + xx; if (tx >= w) break
                            val sx = (tx + shift).coerceIn(x0, xEnd)
                            val cur = px[ty * w + tx]
                            px[ty * w + tx] = (cur and 0xFF00FF00.toInt()) or
                                (px[ty * w + sx] and 0x00FF0000)
                        }
                    }
                }
            }
        }
    }

    private fun copyBlock(src: IntArray, dst: IntArray, w: Int, h: Int, x0: Int, y0: Int, bs: Int) {
        for (yy in 0 until bs) {
            val y = y0 + yy; if (y >= h) break
            for (xx in 0 until bs) {
                val x = x0 + xx; if (x >= w) break
                dst[y * w + x] = src[y * w + x]
            }
        }
    }
}