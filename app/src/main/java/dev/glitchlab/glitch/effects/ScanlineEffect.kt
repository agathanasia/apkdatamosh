package dev.glitchlab.glitch.effects

import dev.glitchlab.glitch.b
import dev.glitchlab.glitch.g
import dev.glitchlab.glitch.r
import dev.glitchlab.glitch.rgb
import dev.glitchlab.glitch.scale
import dev.glitchlab.glitch.shiftRow
import dev.glitchlab.model.GlitchEffect
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * CRT & Frame Tear: баррель-дисторсия r' = r*(1 + k*r^2), разрывы кадра,
 * построчный джиттер (синус + шум), хроматическая аберрация R/B,
 * scanlines с фосфорной RGB-триадой и виньетка.
 */
object ScanlineEffect {

    fun apply(px: IntArray, w: Int, h: Int, e: GlitchEffect, rnd: Random) {
        val s = e.strength
        val tear = e.p("tear"); val jit = e.p("jitter"); val ab = e.p("aberration")
        val scan = e.p("scan"); val curve = e.p("curve"); val vig = e.p("vignette")
        val cx = w / 2f; val cy = h / 2f

        if (curve * s > 0.01f) {
            val src = px.copyOf()
            val k = curve * s * 0.32f
            for (y in 0 until h) {
                val ny = (y - cy) / cy
                for (x in 0 until w) {
                    val nx = (x - cx) / cx
                    val f = 1f + k * (nx * nx + ny * ny)
                    val sx = (cx + nx * f * cx).toInt()
                    val sy = (cy + ny * f * cy).toInt()
                    px[y * w + x] = if (sx in 0 until w && sy in 0 until h) src[sy * w + sx] else (255 shl 24)
                }
            }
        }

        if (tear * s > 0.01f) {
            val src = px.copyOf()
            repeat(1 + (tear * s * 7).toInt()) {
                val y0 = rnd.nextInt(h)
                val bh = 2 + rnd.nextInt((h * 0.06f).toInt().coerceAtLeast(1) + 1)
                val off = ((rnd.nextFloat() - 0.5f) * w * 0.45f * tear * s).toInt()
                for (y in y0 until min(y0 + bh, h)) shiftRow(px, src, y, w, off)
            }
        }

        if (jit * s > 0.01f) {
            val src = px.copyOf()
            val ph = rnd.nextFloat() * 6.28318f
            for (y in 0 until h) {
                val off = (sin(y * 0.55f + ph) * jit * s * 5f +
                    (rnd.nextFloat() - 0.5f) * jit * s * 7f).toInt()
                if (off != 0) shiftRow(px, src, y, w, off)
            }
        }

        if (ab * s > 0.01f) {
            val src = px.copyOf()
            val d = 1 + (ab * s * 9f).toInt()
            for (y in 0 until h) for (x in 0 until w) {
                val cur = px[y * w + x]
                val rr = src[y * w + (x + d).coerceAtMost(w - 1)] and 0x00FF0000
                val bb = src[y * w + (x - d).coerceAtLeast(0)] and 0x000000FF
                px[y * w + x] = (cur and 0xFF00FF00.toInt()) or rr or bb
            }
        }

        if (scan * s > 0.01f) {
            val dark = scan * s * 0.42f
            for (y in 0 until h) {
                val f = if (y % 2 == 1) 1f - dark else 1f
                for (x in 0 until w) {
                    val c = px[y * w + x]
                    val m = x % 3
                    px[y * w + x] = rgb(
                        (r(c) * f * (if (m == 0) 1.07f else 0.96f)).toInt(),
                        (g(c) * f * (if (m == 1) 1.07f else 0.96f)).toInt(),
                        (b(c) * f * (if (m == 2) 1.07f else 0.96f)).toInt()
                    )
                }
            }
        }

        if (vig * s > 0.01f) {
            val inv = 1f / 1.4142f
            for (y in 0 until h) {
                val ny = (y - cy) / cy
                for (x in 0 until w) {
                    val nx = (x - cx) / cx
                    val d = sqrt(nx * nx + ny * ny) * inv
                    val t = ((d - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    val f = 1f - vig * s * 0.8f * t * t * (3f - 2f * t)
                    px[y * w + x] = scale(px[y * w + x], f)
                }
            }
        }
    }
}