package dev.glitchlab.glitch.effects

import dev.glitchlab.glitch.b
import dev.glitchlab.glitch.g
import dev.glitchlab.glitch.lum
import dev.glitchlab.glitch.r
import dev.glitchlab.glitch.rgb
import dev.glitchlab.glitch.shiftRow
import dev.glitchlab.model.GlitchEffect
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pixel sort: сортируются непрерывные отрезки строки/столбца, чья яркость
 * попала в окно [lo, hi]*255. Slice: полосы переносятся/сдвигаются.
 * Crush: квантование каналов до 2..16 уровней с опциональным Bayer-дизерингом.
 */
object SortSliceEffect {

    private val BAYER = arrayOf(
        intArrayOf(0, 8, 2, 10),
        intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9),
        intArrayOf(15, 7, 13, 5)
    )

    fun apply(px: IntArray, w: Int, h: Int, e: GlitchEffect, rnd: Random) {
        val s = e.strength
        val sortAmt = e.p("sort"); val lo = e.p("lo"); val hi = e.p("hi")
        val slice = e.p("slice"); val crush = e.p("crush")
        val vert = e.p("vertical"); val dither = e.p("dither")

        if (sortAmt * s > 0.01f) {
            val loT = (lo * 255).toInt()
            val hiT = (hi * 255).toInt().coerceAtLeast(loT + 1)
            val vertical = vert > 0.5f
            val lines = if (vertical) w else h
            val span = if (vertical) h else w
            val prob = sortAmt * s

            for (line in 0 until lines) {
                if (rnd.nextFloat() > prob) continue
                fun idx(a: Int) = if (vertical) a * w + line else line * w + a
                var a = 0
                while (a < span) {
                    val l0 = lum(px[idx(a)])
                    if (l0 < loT || l0 > hiT) { a++; continue }
                    var b2 = a
                    while (b2 < span) {
                        val l = lum(px[idx(b2)])
                        if (l < loT || l > hiT) break
                        b2++
                    }
                    val len = b2 - a
                    if (len > 3) {
                        val seg = Array(len) { px[idx(a + it)] }
                        seg.sortBy { lum(it) }
                        val reverse = rnd.nextFloat() < 0.3f
                        for (i in 0 until len) px[idx(a + i)] = seg[if (reverse) len - 1 - i else i]
                    }
                    a = b2 + 1
                }
            }
        }

        if (slice * s > 0.01f) {
            val src = px.copyOf()
            repeat(2 + (slice * s * 12).toInt()) {
                val y0 = rnd.nextInt(h)
                val bh = 2 + rnd.nextInt((h * 0.08f).toInt().coerceAtLeast(1) + 1)
                if (rnd.nextFloat() < 0.35f) {
                    val y1 = rnd.nextInt(h)
                    for (k in 0 until bh) {
                        val ya = y0 + k; val yb = y1 + k
                        if (ya >= h || yb >= h) break
                        System.arraycopy(src, ya * w, px, yb * w, w)
                    }
                } else {
                    val off = ((rnd.nextFloat() - 0.5f) * w * 0.5f * slice * s).toInt()
                    for (y in y0 until min(y0 + bh, h)) shiftRow(px, src, y, w, off)
                }
            }
        }

        if (crush * s > 0.01f) {
            val levels = (2f + (1f - crush * s) * 14f).toInt().coerceIn(2, 16)
            val step = 255f / (levels - 1)
            val useDither = dither > 0.5f
            for (y in 0 until h) for (x in 0 until w) {
                val c = px[y * w + x]
                val d = if (useDither) (BAYER[y and 3][x and 3] / 16f - 0.5f) * step else 0f
                px[y * w + x] = rgb(
                    (((r(c) + d) / step).roundToInt().coerceIn(0, levels - 1) * step).toInt(),
                    (((g(c) + d) / step).roundToInt().coerceIn(0, levels - 1) * step).toInt(),
                    (((b(c) + d) / step).roundToInt().coerceIn(0, levels - 1) * step).toInt()
                )
            }
        }
    }
}