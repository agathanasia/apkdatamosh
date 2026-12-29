package dev.glitchlab.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.glitchlab.data.AppSettings
import dev.glitchlab.data.ExportFormat
import dev.glitchlab.data.ImageIO
import dev.glitchlab.data.PresetRepository
import dev.glitchlab.data.SettingsRepository
import dev.glitchlab.glitch.GlitchEngine
import dev.glitchlab.model.GlitchEffect
import dev.glitchlab.model.GlitchType
import dev.glitchlab.model.MaskStroke
import dev.glitchlab.model.Preset
import dev.glitchlab.model.builtInPresets
import dev.glitchlab.model.defaultParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

data class EditorUiState(
    val original: ImageBitmap? = null,
    val processed: ImageBitmap? = null,
    val processing: Boolean = false,
    val exporting: Boolean = false,
    val effects: List<GlitchEffect> = emptyList(),
    val selectedId: Long? = null,
    val strokes: List<MaskStroke> = emptyList(),
    val invertMask: Boolean = false,
    val maskMode: Boolean = false,
    val brush: Float = 0.05f,
    val compare: Boolean = true,
    val divider: Float = 0.5f
)

class EditorViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepository(app)
    private val presetRepo = PresetRepository(app)

    val settings: StateFlow<AppSettings> =
        settingsRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val userPresets: StateFlow<List<Preset>> =
        presetRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ui = MutableStateFlow(EditorUiState())
    val ui: StateFlow<EditorUiState> = _ui

    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var sourceUri: Uri? = null
    private var previewSrc: Bitmap? = null
    private val renderTick = MutableStateFlow(0)
    private var idCounter = 1L

    init {
        viewModelScope.launch {
            renderTick.collectLatest {
                delay(40) // коалесцируем дрожание слайдеров
                renderPreview()
            }
        }
    }

    private fun nextId() = idCounter++
    private fun bump() { renderTick.value++ }

    fun importImage(uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { ImageIO.decode(getApplication(), uri, 1440) }
            if (bmp == null) { _events.send("Не удалось открыть изображение"); return@launch }
            sourceUri = uri
            previewSrc = bmp
            val starter = if (_ui.value.effects.isEmpty())
                builtInPresets().first().effects.map { it.copy(id = nextId()) }
            else _ui.value.effects
            _ui.update {
                it.copy(
                    original = bmp.asImageBitmap(), processed = null,
                    effects = starter, selectedId = starter.firstOrNull()?.id,
                    strokes = emptyList(), processing = true
                )
            }
            bump()
        }
    }

    private suspend fun renderPreview() {
        val src = previewSrc ?: run { _ui.update { it.copy(processing = false) }; return }
        val st = _ui.value
        _ui.update { it.copy(processing = true) }
        val out = withContext(Dispatchers.Default) {
            val mask = buildMask(st.strokes, src.width, src.height, st.invertMask)
            val bmp = GlitchEngine.render(src, st.effects, mask)
            mask?.recycle()
            bmp.asImageBitmap()
        }
        _ui.update { it.copy(processed = out, processing = false) }
    }

    private fun buildMask(strokes: List<MaskStroke>, w: Int, h: Int, invert: Boolean): Bitmap? {
        if (strokes.isEmpty()) return null
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.WHITE
        }
        if (invert) {
            c.drawColor(Color.WHITE)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        for (s in strokes) {
            paint.strokeWidth = (s.radius * 2f * w).coerceAtLeast(2f)
            if (s.points.size == 1) {
                val (nx, ny) = s.points[0]
                c.drawPoint(nx * w, ny * h, paint)
            } else {
                val path = Path()
                s.points.forEachIndexed { i, (nx, ny) ->
                    if (i == 0) path.moveTo(nx * w, ny * h) else path.lineTo(nx * w, ny * h)
                }
                c.drawPath(path, paint)
            }
        }
        return bmp
    }

    // ---- стек эффектов ----
    fun addEffect(type: GlitchType) {
        val e = GlitchEffect(nextId(), type, strength = 0.6f, seed = Random.nextInt(1, 99999), params = defaultParams(type))
        _ui.update { it.copy(effects = it.effects + e, selectedId = e.id) }
        bump()
    }

    fun select(id: Long?) { _ui.update { it.copy(selectedId = id) } }

    private fun mutate(id: Long, f: (GlitchEffect) -> GlitchEffect) {
        _ui.update { st -> st.copy(effects = st.effects.map { if (it.id == id) f(it) else it }) }
        bump()
    }

    fun toggle(id: Long) = mutate(id) { it.copy(enabled = !it.enabled) }
    fun setStrength(id: Long, v: Float) = mutate(id) { it.copy(strength = v) }
    fun setParam(id: Long, key: String, v: Float) = mutate(id) { it.copy(params = it.params + (key to v)) }
    fun rerollSeed(id: Long) = mutate(id) { it.copy(seed = Random.nextInt(1, 99999)) }
    fun resetParams(id: Long) = mutate(id) { it.copy(params = defaultParams(it.type)) }

    fun remove(id: Long) {
        _ui.update {
            val list = it.effects.filterNot { e -> e.id == id }
            it.copy(effects = list, selectedId = if (it.selectedId == id) list.lastOrNull()?.id else it.selectedId)
        }
        bump()
    }

    fun move(id: Long, delta: Int) {
        _ui.update {
            val list = it.effects.toMutableList()
            val i = list.indexOfFirst { e -> e.id == id }
            if (i < 0) return@update it
            val j = (i + delta).coerceIn(0, list.lastIndex)
            if (i == j) return@update it
            val e = list.removeAt(i)
            list.add(j, e)
            it.copy(effects = list)
        }
        bump()
    }

    fun chaos() {
        _ui.update {
            it.copy(effects = it.effects.map { e ->
                e.copy(
                    seed = Random.nextInt(1, 99999),
                    strength = (e.strength + (Random.nextFloat() - 0.5f) * 0.4f).coerceIn(0.15f, 1f)
                )
            })
        }
        bump()
        viewModelScope.launch { _events.send("Хаос: новые seed и силы") }
    }

    // ---- маска ----
    fun addStroke(s: MaskStroke) { _ui.update { it.copy(strokes = it.strokes + s) }; bump() }
    fun undoStroke() { _ui.update { it.copy(strokes = it.strokes.dropLast(1)) }; bump() }
    fun clearMask() { _ui.update { it.copy(strokes = emptyList()) }; bump() }
    fun setBrush(v: Float) { _ui.update { it.copy(brush = v) } }
    fun toggleMaskMode() { _ui.update { it.copy(maskMode = !it.maskMode) } }
    fun toggleInvert() { _ui.update { it.copy(invertMask = !it.invertMask) }; bump() }

    // ---- холст ----
    fun setDivider(v: Float) { _ui.update { it.copy(divider = v) } }
    fun toggleCompare() { _ui.update { it.copy(compare = !it.compare) } }

    // ---- настройки / пресеты ----
    fun updateSettings(s: AppSettings) { viewModelScope.launch { settingsRepo.update(s) } }

    fun savePreset(name: String) {
        viewModelScope.launch {
            presetRepo.save(name, _ui.value.effects)
            _events.send("Пресет «$name» сохранён")
        }
    }

    fun applyPreset(p: Preset) {
        val list = p.effects.map { it.copy(id = nextId()) }
        _ui.update { it.copy(effects = list, selectedId = list.firstOrNull()?.id) }
        bump()
    }

    fun deletePreset(name: String) { viewModelScope.launch { presetRepo.delete(name) } }

    // ---- экспорт / шаринг ----
    fun export(fmt: ExportFormat, quality: Int, maxSide: Int) {
        val uri = sourceUri ?: return
        if (_ui.value.exporting) return
        viewModelScope.launch {
            _ui.update { it.copy(exporting = true) }
            try {
                val st = _ui.value
                val saved = withContext(Dispatchers.IO) {
                    val full = ImageIO.decode(getApplication(), uri, maxSide) ?: return@withContext null
                    val mask = buildMask(st.strokes, full.width, full.height, st.invertMask)
                    val out = GlitchEngine.render(full, st.effects, mask)
                    mask?.recycle()
                    val res = ImageIO.save(getApplication(), out, fmt, quality)
                    out.recycle(); full.recycle()
                    res
                }
                _events.send(if (saved != null) "Сохранено в Pictures/GlitchLab" else "Ошибка сохранения")
            } catch (t: Throwable) {
                _events.send("Сбой экспорта: ${t.message}")
            } finally {
                _ui.update { it.copy(exporting = false) }
            }
        }
    }

    suspend fun prepareShare(fmt: ExportFormat, quality: Int): Uri? = withContext(Dispatchers.IO) {
        val uri = sourceUri ?: return@withContext null
        val st = _ui.value
        val full = ImageIO.decode(getApplication(), uri, 3072) ?: return@withContext null
        val mask = buildMask(st.strokes, full.width, full.height, st.invertMask)
        val out = GlitchEngine.render(full, st.effects, mask)
        mask?.recycle()
        val share = ImageIO.shareFile(getApplication(), out, fmt, quality)
        out.recycle(); full.recycle()
        share
    }
}