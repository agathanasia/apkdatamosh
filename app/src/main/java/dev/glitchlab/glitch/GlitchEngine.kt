package dev.glitchlab.glitch

import android.graphics.Bitmap
import dev.glitchlab.glitch.effects.DatamoshEffect
import dev.glitchlab.glitch.effects.RadioPacketLossEffect
import dev.glitchlab.glitch.effects.ScanlineEffect
import dev.glitchlab.glitch.effects.SmearEffect
import dev.glitchlab.glitch.effects.SortSliceEffect
import dev.glitchlab.model.GlitchEffect
import dev.glitchlab.model.GlitchType
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.random.Random

object GlitchEngine {

    /** Неразрушающий конвейер: src не мутирует; mask (ALPHA_8/ARGB) определяет, где виден глитч. */
    suspend fun render(src: Bitmap, stack: List<GlitchEffect>, mask: Bitmap?): Bitmap {
        val w = src.width; val h = src.height
        val original = IntArray(w * h)
        src.getPixels(original, 0, w, 0, 0, w, h)
        val px = original.copyOf()

        for (e in stack) {
            if (!e.enabled || e.strength <= 0.003f) continue
            currentCoroutineContext().ensureActive()
            val rnd = Random(e.seed * 2654435761.toInt() + e.type.ordinal * 97)
            when (e.type) {
                GlitchType.SMEAR -> SmearEffect.apply(px, w, h, e, rnd)
                GlitchType.DATAMOSH -> DatamoshEffect.apply(px, w, h, e, rnd)
                GlitchType.RADIO -> RadioPacketLossEffect.apply(px, w, h, e, rnd)
                GlitchType.SCANLINE -> ScanlineEffect.apply(px, w, h, e, rnd)
                GlitchType.SORTSLICE -> SortSliceEffect.apply(px, w, h, e, rnd)
            }
        }

        if (mask != null) {
            val m = if (mask.width == w && mask.height == h) mask
                    else Bitmap.createScaledBitmap(mask, w, h, true)
            val mp = IntArray(w * h)
            m.getPixels(mp, 0, w, 0, 0, w, h)
            for (i in px.indices) {
                val a = (mp[i] ushr 24) and 255
                if (a == 0) px[i] = original[i]
                else if (a != 255) px[i] = mix(original[i], px[i], a / 255f)
            }
            if (m !== mask) m.recycle()
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}