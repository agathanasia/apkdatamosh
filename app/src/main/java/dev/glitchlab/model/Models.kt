package dev.glitchlab.model

enum class GlitchType(val title: String, val blurb: String) {
    SMEAR("Smear", "Pixel drag: протяжка строк/столбцов с затуханием и маской по краям"),
    DATAMOSH("Datamosh", "Сбои P-кадров: макроблоки, векторы движения, растекание объектов"),
    RADIO("RC / Packet Loss", "Потери телеметрии: sync-полосы, сдвиг поднесущей, битые строки"),
    SCANLINE("CRT / Frame Tear", "Разрывы кадра, джиттер, хроматическая аберрация, scanlines"),
    SORTSLICE("Sort / Slice / Crush", "Пороговая сортировка пикселей, нарезка полос, квантование")
}

data class GlitchEffect(
    val id: Long,
    val type: GlitchType,
    val enabled: Boolean = true,
    val strength: Float = 0.6f,
    val seed: Int = 7,
    val params: Map<String, Float> = emptyMap()
) {
    fun p(key: String): Float = params[key] ?: defaultParams(type)[key] ?: 0f
}

data class ParamSpec(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val steps: Int = 0,
    val def: Float
)

fun paramSpecs(type: GlitchType): List<ParamSpec> = when (type) {
    GlitchType.SMEAR -> listOf(
        ParamSpec("dir", "Направление: 0=Г, 1=В, 2=оба", 0f, 2f, 1, 2f),
        ParamSpec("length", "Длина протяжки", 0.05f, 0.6f, 0, 0.28f),
        ParamSpec("decay", "Затухание", 0.4f, 4f, 0, 1.6f),
        ParamSpec("edge", "Маска по краям/яркости", 0f, 1f, 0, 0f),
        ParamSpec("density", "Плотность полос", 0.05f, 1f, 0, 0.55f)
    )
    GlitchType.DATAMOSH -> listOf(
        ParamSpec("block", "Макроблок, px", 8f, 32f, 2, 16f),
        ParamSpec("iters", "Поколения P-кадров", 1f, 6f, 4, 3f),
        ParamSpec("hold", "Удержание векторов", 0f, 1f, 0, 0.7f),
        ParamSpec("refresh", "Обновление I-блоков", 0f, 1f, 0, 0.15f),
        ParamSpec("flow", "Когерентность потока", 0f, 1f, 0, 0.6f)
    )
    GlitchType.RADIO -> listOf(
        ParamSpec("packet", "Строк в пакете", 4f, 64f, 0, 16f),
        ParamSpec("loss", "Вероятность потери", 0f, 1f, 0, 0.55f),
        ParamSpec("chroma", "Сдвиг поднесущей", 0f, 1f, 0, 0.6f),
        ParamSpec("noise", "Шум эфира", 0f, 1f, 0, 0.45f),
        ParamSpec("sync", "Sync-полосы", 0f, 1f, 0, 0.5f)
    )
    GlitchType.SCANLINE -> listOf(
        ParamSpec("tear", "Разрывы кадра", 0f, 1f, 0, 0.5f),
        ParamSpec("jitter", "Горизонтальный джиттер", 0f, 1f, 0, 0.4f),
        ParamSpec("aberration", "Хром. аберрация", 0f, 1f, 0, 0.6f),
        ParamSpec("scan", "Scanlines + фосфор", 0f, 1f, 0, 0.55f),
        ParamSpec("curve", "Кривизна CRT", 0f, 1f, 0, 0.25f),
        ParamSpec("vignette", "Виньетка", 0f, 1f, 0, 0.4f)
    )
    GlitchType.SORTSLICE -> listOf(
        ParamSpec("sort", "Доля сортировки", 0f, 1f, 0, 0.6f),
        ParamSpec("lo", "Нижний порог luma", 0f, 1f, 0, 0.25f),
        ParamSpec("hi", "Верхний порог luma", 0f, 1f, 0, 0.8f),
        ParamSpec("slice", "Нарезка/сдвиг полос", 0f, 1f, 0, 0.4f),
        ParamSpec("crush", "Bit-crush", 0f, 1f, 0, 0.3f),
        ParamSpec("vertical", "Вертикально (0/1)", 0f, 1f, 1, 0f),
        ParamSpec("dither", "Дизеринг Bayer (0/1)", 0f, 1f, 1, 0f)
    )
}

fun defaultParams(type: GlitchType): Map<String, Float> =
    paramSpecs(type).associate { it.key to it.def }

/** Штрих маски в нормализованных координатах изображения (0..1). */
data class MaskStroke(val points: List<Pair<Float, Float>>, val radius: Float)

data class Preset(val name: String, val effects: List<GlitchEffect>)

private fun fx(type: GlitchType, strength: Float, seed: Int, vararg params: Pair<String, Float>) =
    GlitchEffect(0, type, true, strength, seed, defaultParams(type) + params.toMap())

fun builtInPresets(): List<Preset> = listOf(
    Preset("Neon VHS", listOf(
        fx(GlitchType.SCANLINE, 0.65f, 41, "tear" to 0.5f, "jitter" to 0.5f, "aberration" to 0.8f, "scan" to 0.7f, "curve" to 0.3f, "vignette" to 0.5f),
        fx(GlitchType.RADIO, 0.35f, 97, "chroma" to 0.8f, "noise" to 0.4f, "sync" to 0.4f, "loss" to 0.3f),
        fx(GlitchType.SORTSLICE, 0.25f, 7, "crush" to 0.35f, "slice" to 0.2f, "sort" to 0.3f)
    )),
    Preset("Signal Lost", listOf(
        fx(GlitchType.RADIO, 0.85f, 233, "loss" to 0.8f, "noise" to 0.7f, "sync" to 0.8f, "chroma" to 0.6f, "packet" to 12f),
        fx(GlitchType.DATAMOSH, 0.5f, 55, "block" to 12f, "iters" to 4f, "hold" to 0.8f),
        fx(GlitchType.SCANLINE, 0.3f, 19, "tear" to 0.6f)
    )),
    Preset("Pixel Drag", listOf(
        fx(GlitchType.SMEAR, 0.75f, 301, "dir" to 2f, "length" to 0.4f, "decay" to 1.2f, "edge" to 0.3f, "density" to 0.7f),
        fx(GlitchType.SORTSLICE, 0.45f, 88, "sort" to 0.8f, "lo" to 0.2f, "hi" to 0.75f, "slice" to 0.15f, "crush" to 0.2f),
        fx(GlitchType.DATAMOSH, 0.25f, 12)
    ))
)