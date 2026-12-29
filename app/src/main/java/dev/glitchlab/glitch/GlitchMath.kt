package dev.glitchlab.glitch

import kotlin.math.floor

fun r(c: Int) = (c shr 16) and 255
fun g(c: Int) = (c shr 8) and 255
fun b(c: Int) = c and 255
fun lum(c: Int) = (r(c) * 77 + g(c) * 150 + b(c) * 29) shr 8

fun rgb(rr: Int, gg: Int, bb: Int) =
    (255 shl 24) or (rr.coerceIn(0, 255) shl 16) or (gg.coerceIn(0, 255) shl 8) or bb.coerceIn(0, 255)

fun mix(a: Int, c: Int, t: Float): Int {
    val tt = t.coerceIn(0f, 1f); val u = 1f - tt
    return rgb((r(a) * u + r(c) * tt).toInt(), (g(a) * u + g(c) * tt).toInt(), (b(a) * u + b(c) * tt).toInt())
}

fun scale(c: Int, f: Float) = rgb((r(c) * f).toInt(), (g(c) * f).toInt(), (b(c) * f).toInt())

/** Детерминированный 2D value-noise (би-линейная интерполяция хэшей решётки). */
class ValueNoise(seed: Int) {
    private val s = seed
    private fun hash(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263 + s * 974634211
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0xFFFFFF) / 16777215f
    }
    fun at(x: Float, y: Float): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        val fx = x - xi; val fy = y - yi
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        val a = hash(xi, yi); val b2 = hash(xi + 1, yi)
        val c = hash(xi, yi + 1); val d = hash(xi + 1, yi + 1)
        return a + (b2 - a) * sx + (c - a) * sy + (a - b2 - c + d) * sx * sy
    }
}

/** Циклический сдвиг строки: dst[y, x] = src[y, (x - off) mod w]. */
fun shiftRow(dst: IntArray, src: IntArray, y: Int, w: Int, off: Int) {
    if (off == 0) { System.arraycopy(src, y * w, dst, y * w, w); return }
    val base = y * w
    for (x in 0 until w) dst[base + x] = src[base + (x - off).mod(w)]
}