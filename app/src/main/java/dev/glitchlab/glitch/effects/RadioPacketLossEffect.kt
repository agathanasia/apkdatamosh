package dev.glitchlab.glitch.effects

import dev.glitchlab.glitch.b
import dev.glitchlab.glitch.g
import dev.glitchlab.glitch.mix
import dev.glitchlab.glitch.r
import dev.glitchlab.glitch.rgb
import dev.glitchlab.glitch.shiftRow
import dev.glitchlab.model.GlitchEffect
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * RC-передача / packet loss: кадр режется на «пакеты» строк.
 * Потерянный пакет восстанавливается одним из 4 способов:
 *  0) hold — удержание прошлого пакета со сдвигом,
 *  1) sync-slip — нарастающий горизонтальный ролл + яркая sync-полоса,
 *  2) garbage — случайные сегменты «битых» байтов,
 *  3) blocky — усреднение 8x8 + постеризация (артефакты дожатия).
 * Плюс сдвиг цветовой поднесущей R/B по синусоиде (ошибка фазы NTSC),
 * эфирный шум и отдельные sync-полосы с роллом.
 */
object RadioPacketLossEffect {

    fun apply(px: IntArray, w: Int, h: Int, e: GlitchEffect, rnd: Random) {
        val s = e.strength
        val packet = e.p("packet").toInt().coerceIn(2, 128)
        val loss = e.p("loss"); val chroma = e.p("chroma")
        val noiseAmt = e.p("noise"); val sync = e.p("sync")
        val src = px.copyOf()

        var y = 0
        while (y < h) {
            val rows = min(packet, h - y)
            if (rnd.nextFloat() < loss * s * 0.6f) {
                when (rnd.nextInt(4)) {
                    0 -> for (k in 0 until rows) {
                        val yy = y + k
                        val from = (yy - packet).coerceAtLeast(0)
                        val off = rnd.nextInt(-8, 9)
                        for (x in 0 until w) {
                            px[yy * w + x] = mix(
                                px[yy * w + x],
                                src[from * w + (x + off).coerceIn(0, w - 1)],
                                0.85f
                            )
                        }
                    }
                    1 -> {
                        val baseOff = rnd.nextInt(w)
                        for (k in 0 until rows) {
                            val yy = y + k
                            shiftRow(px, src, yy, w, (baseOff + k * (1 + rnd.nextInt(6))) % w)
                        }
                        for (x in 0 until w) {
                            val t = x.toFloat() / w
                            px[y * w + x] = mix(px[y * w + x], rgb(230, 255, 235), 0.75f * (1f - t))
                        }
                    }
                    2 -> for (k in 0 until rows) {
                        val yy = y + k
                        var x = 0
                        while (x < w) {
                            val seg = 4 + rnd.nextInt(60)
                            if (rnd.nextFloat() < 0.5f) {
                                val c = if (rnd.nextBoolean())
                                    rgb(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256))
                                else (255 shl 24) or rnd.nextInt(0x1000000)
                                for (xx in x until min(x + seg, w)) px[yy * w + xx] = c
                            }
                            x += seg
                        }
                    }
                    else -> {
                        var by2 = y
                        while (by2 < y + rows) {
                            var bx2 = 0
                            while (bx2 < w) {
                                var sr = 0; var sg = 0; var sb = 0; var n = 0
                                val yEnd = min(by2 + 8, min(y + rows, h))
                                val xEnd = min(bx2 + 8, w)
                                for (yy in by2 until yEnd) for (xx in bx2 until xEnd) {
                                    val c = px[yy * w + xx]; sr += r(c); sg += g(c); sb += b(c); n++
                                }
                                if (n > 0) {
                                    val q = 85
                                    val c = rgb(((sr / n) / q) * q, ((sg / n) / q) * q, ((sb / n) / q) * q)
                                    for (yy in by2 until yEnd) for (xx in bx2 until xEnd) px[yy * w + xx] = c
                                }
                                bx2 += 8
                            }
                            by2 += 8
                        }
                    }
                }
            }
            y += rows
        }

        if (chroma * s > 0.01f) {
            val amp = chroma * s * 16f
            val period = 6f + rnd.nextFloat() * 26f
            val phase = rnd.nextFloat() * 6.28318f
            val c2 = px.copyOf()
            for (yy in 0 until h) {
                val off = (sin(yy * 6.28318f / period + phase) * amp).toInt()
                if (off == 0) continue
                for (x in 0 until w) {
                    val cur = px[yy * w + x]
                    val rr = c2[yy * w + (x + off).mod(w)] and 0x00FF0000
                    val bb = c2[yy * w + (x - off).mod(w)] and 0x000000FF
                    px[yy * w + x] = (cur and 0xFF00FF00.toInt()) or rr or bb
                }
            }
        }

        val np = noiseAmt * s * 0.05f
        if (np > 0f) for (i in px.indices) if (rnd.nextFloat() < np) {
            px[i] = if (rnd.nextBoolean()) (255 shl 24) or rnd.nextInt(0x1000000) else (255 shl 24)
        }

        repeat(1 + (sync * s * 4).toInt()) {
            val sy = rnd.nextInt(h)
            val roll = rnd.nextInt(w)
            val snap = px.copyOf()
            for (d in 0 until 3) {
                val yy = (sy + d) % h
                shiftRow(px, snap, yy, w, roll)
                val f = 0.8f * (1f - d / 3f)
                for (x in 0 until w) px[yy * w + x] = mix(px[yy * w + x], rgb(235, 255, 240), f)
            }
        }
    }
}