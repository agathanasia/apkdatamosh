@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.glitchlab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.glitchlab.data.ExportFormat
import dev.glitchlab.model.GlitchEffect
import dev.glitchlab.model.GlitchType
import dev.glitchlab.model.Preset
import dev.glitchlab.model.builtInPresets
import dev.glitchlab.model.paramSpecs
import dev.glitchlab.theme.LocalExpressive
import dev.glitchlab.theme.PaletteSeeds
import dev.glitchlab.theme.PaletteTitles
import dev.glitchlab.theme.expressiveAccent
import kotlin.math.roundToInt

private fun deg(v: Float): String = "${v.roundToInt()}°"

@Composable
fun AddEffectContent(onAdd: (GlitchType) -> Unit) {
    val corner = LocalExpressive.current.corner
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        SectionTitle("Новый слой глитча")
        GlitchType.entries.forEach { type ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .clip(expressiveAccent(corner))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onAdd(type) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(10.dp)) {
                    Icon(glitchIcon(type), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(type.title, style = MaterialTheme.typography.titleMedium)
                    Text(type.blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun ParamsContent(e: GlitchEffect, vm: EditorViewModel) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 32.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(e.type.title)
            Spacer(Modifier.weight(1f))
            SeedChip(e.seed) { vm.rerollSeed(e.id) }
            TextButton({ vm.resetParams(e.id) }) { Text("Сброс") }
        }
        LabeledSlider("Сила", e.strength, { vm.setStrength(e.id, it) }, 0f..1f,
            valueText = "${(e.strength * 100).roundToInt()}%")
        paramSpecs(e.type).forEach { spec ->
            val v = e.p(spec.key)
            val text = when {
                spec.key == "dir" -> listOf("Гориз", "Верт", "Оба")[v.roundToInt().coerceIn(0, 2)]
                spec.steps > 0 && spec.max - spec.min <= 1f -> if (v > 0.5f) "вкл" else "выкл"
                spec.steps > 0 -> v.roundToInt().toString()
                else -> "%.2f".format(v)
            }
            LabeledSlider(spec.label, v, { vm.setParam(e.id, spec.key, it) }, spec.min..spec.max, spec.steps, text)
        }
    }
}

@Composable
fun SettingsContent(vm: EditorViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val corner = LocalExpressive.current.corner
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 32.dp)
    ) {
        SectionTitle("Тема")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Системная", "Светлая", "Тёмная").forEachIndexed { i, label ->
                FilterChip(s.themeMode == i, { vm.updateSettings(s.copy(themeMode = i)) }, label = { Text(label) })
            }
        }

        SectionTitle("Палитра")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaletteTitles.forEach { (key, title) ->
                FilterChip(s.palette == key, { vm.updateSettings(s.copy(palette = key)) }, label = { Text(title) })
            }
        }
        if (s.palette == "dynamic") {
            Text("Material You на Android 12+; ниже — fallback Acid Lime.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (s.palette == "custom") {
            SectionTitle("Seed-цвет")
            val hsl = remember(s.customSeed) { FloatArray(3).also { ColorUtils.colorToHSL(s.customSeed, it) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(s.customSeed)))
                Spacer(Modifier.width(12.dp))
                Text("#%06X".format(0xFFFFFF and s.customSeed), style = MaterialTheme.typography.labelSmall)
            }
            LabeledSlider("Оттенок", hsl[0], {
                vm.updateSettings(s.copy(customSeed = ColorUtils.HSLToColor(floatArrayOf(it, hsl[1].coerceAtLeast(0.25f), 0.5f))))
            }, 0f..360f, valueText = deg(hsl[0]))
            LabeledSlider("Насыщенность", hsl[1], {
                vm.updateSettings(s.copy(customSeed = ColorUtils.HSLToColor(floatArrayOf(hsl[0], it, 0.5f))))
            }, 0f..1f)
        }

        SectionTitle("Экспрессивность")
        LabeledSlider("Скругления", s.corner, { vm.updateSettings(s.copy(corner = it)) }, 0f..1f,
            valueText = "${(s.corner * 100).roundToInt()}%")
        LabeledSlider("Анимации (0 = reduced motion)", s.motion, { vm.updateSettings(s.copy(motion = it)) }, 0f..1f,
            valueText = if (s.motion < 0.05f) "reduced" else "${(s.motion * 100).roundToInt()}%")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Компактная панель инструментов", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(s.compact, { vm.updateSettings(s.copy(compact = it)) })
        }

        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().clip(expressiveAccent(corner))
                .background(MaterialTheme.colorScheme.primaryContainer).padding(20.dp)
        ) {
            Text("Aa · Глитч", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PaletteSeeds.values.forEach { seed ->
                Box(Modifier.size(22.dp).clip(CircleShape).background(Color(seed))
                    .clickable { vm.updateSettings(s.copy(palette = "custom", customSeed = seed)) })
            }
        }
    }
}

@Composable
fun ExportContent(
    exporting: Boolean,
    onSave: (ExportFormat, Int, Int) -> Unit,
    onShare: (ExportFormat, Int) -> Unit
) {
    var fmt by remember { mutableStateOf(ExportFormat.JPEG) }
    var quality by remember { mutableFloatStateOf(0.92f) }
    var size by remember { mutableIntStateOf(3072) }
    val q = (quality * 100).roundToInt()

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        SectionTitle("Экспорт в галерею")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportFormat.entries.forEach { f ->
                FilterChip(fmt == f, { fmt = f }, label = { Text(f.label) })
            }
        }
        if (fmt != ExportFormat.PNG) {
            LabeledSlider("Качество", quality, { quality = it }, 0.5f..1f, valueText = "$q%")
        }
        SectionTitle("Макс. сторона рендера")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2048, 3072, 4096).forEach { px ->
                FilterChip(size == px, { size = px }, label = { Text("$px") })
            }
        }
        Spacer(Modifier.height(12.dp))
        if (exporting) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ onSave(fmt, q, size) }, Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Download, null); Spacer(Modifier.width(8.dp)); Text("В галерею")
                }
                OutlinedButton({ onShare(fmt, q) }, Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(8.dp)); Text("Поделиться")
                }
            }
        }
        Text("PNG — без потерь · WEBP — компактнее · сохранение в Pictures/GlitchLab",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PresetsContent(userPresets: List<Preset>, vm: EditorViewModel, canSave: Boolean, onApplied: () -> Unit) {
    var name by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 32.dp)
    ) {
        SectionTitle("Сохранить текущий стек")
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Имя пресета") }, singleLine = true, modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = { vm.savePreset(name.trim()); name = "" },
                enabled = canSave && name.isNotBlank()
            ) { Icon(Icons.Outlined.Save, null) }
        }

        SectionTitle("Встроенные")
        builtInPresets().forEach { p ->
            PresetRow(p, onApply = { vm.applyPreset(p); onApplied() }, onDelete = null)
        }

        SectionTitle("Мои пресеты")
        if (userPresets.isEmpty()) {
            Text("Пока пусто — сохраните свой первый стек.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else userPresets.forEach { p ->
            PresetRow(p, onApply = { vm.applyPreset(p); onApplied() }, onDelete = { vm.deletePreset(p.name) })
        }
    }
}

@Composable
private fun PresetRow(p: Preset, onApply: () -> Unit, onDelete: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onApply)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall)
            Text("${p.effects.size} слоёв", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SpringIconButton(onApply) { Icon(Icons.Filled.PlayArrow, "Применить", Modifier.size(20.dp)) }
        if (onDelete != null) {
            Spacer(Modifier.width(6.dp))
            SpringIconButton(onDelete) {
                Icon(Icons.Filled.Delete, "Удалить", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}