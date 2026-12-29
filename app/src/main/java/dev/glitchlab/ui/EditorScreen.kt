@file:OptIn(ExperimentalMaterial3Api::class)

package dev.glitchlab.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.StrokeCap
import androidx.compose.ui.graphics.drawscope.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.glitchlab.data.ExportFormat
import dev.glitchlab.glitch.crtRenderEffect
import dev.glitchlab.glitch.newCrtShader
import dev.glitchlab.model.GlitchType
import dev.glitchlab.model.MaskStroke
import dev.glitchlab.theme.LocalExpressive
import dev.glitchlab.theme.LocalMotion
import dev.glitchlab.theme.expressiveAccent
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun EditorRoot(vm: EditorViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val userPresets by vm.userPresets.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAdd by remember { mutableStateOf(false) }
    var showParams by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showPresets by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(vm::importImage)
    }
    var pendingExport by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingExport?.invoke()
        else scope.launch { snackbar.showSnackbar("Нет разрешения на запись в галерею") }
        pendingExport = null
    }

    LaunchedEffect(Unit) { vm.events.collect { snackbar.showSnackbar(it) } }

    fun doExport(fmt: ExportFormat, quality: Int, size: Int) {
        if (Build.VERSION.SDK_INT <= 28 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingExport = { vm.export(fmt, quality, size) }
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else vm.export(fmt, quality, size)
    }

    fun doShare(fmt: ExportFormat, quality: Int) {
        scope.launch {
            val uri = vm.prepareShare(fmt, quality) ?: return@launch
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = fmt.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Отправить глитч"))
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TopBar(
                onImport = { picker.launch("image/*") },
                onPresets = { showPresets = true },
                onSettings = { showSettings = true }
            )
            Box(Modifier.weight(1f)) {
                if (ui.original == null) {
                    EmptyState { picker.launch("image/*") }
                } else {
                    GlitchCanvas(ui, vm, Modifier.fillMaxSize())
                    FloatingToolbar(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        ui = ui, vm = vm,
                        onAdd = { showAdd = true },
                        onExport = { showExport = true },
                        onShare = { doShare(ExportFormat.JPEG, 92) }
                    )
                }
            }
            if (ui.original != null) {
                StackPanel(ui, vm, onParams = { showParams = true }, onAdd = { showAdd = true })
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedEffect = ui.effects.find { it.id == ui.selectedId }

    if (showAdd) ModalBottomSheet(onDismissRequest = { showAdd = false }, sheetState = sheetState) {
        AddEffectContent { type -> vm.addEffect(type); showAdd = false }
    }
    if (showParams && selectedEffect != null) ModalBottomSheet(onDismissRequest = { showParams = false }, sheetState = sheetState) {
        ParamsContent(selectedEffect, vm)
    }
    if (showSettings) ModalBottomSheet(onDismissRequest = { showSettings = false }, sheetState = sheetState) {
        SettingsContent(vm)
    }
    if (showPresets) ModalBottomSheet(onDismissRequest = { showPresets = false }, sheetState = sheetState) {
        PresetsContent(userPresets, vm, canSave = ui.effects.isNotEmpty(), onApplied = { showPresets = false })
    }
    if (showExport) ModalBottomSheet(onDismissRequest = { showExport = false }, sheetState = sheetState) {
        ExportContent(ui.exporting, onSave = ::doExport, onShare = ::doShare)
    }
}

@Composable
private fun TopBar(onImport: () -> Unit, onPresets: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("Glitch") }
                    append("Lab")
                },
                style = MaterialTheme.typography.displaySmall
            )
            Text(
                "необычные глитчи · неразрушающий стек",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val iconSize = if (LocalExpressive.current.compact) 20.dp else 24.dp
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpringIconButton(onImport) { Icon(Icons.Outlined.PhotoLibrary, "Импорт", Modifier.size(iconSize)) }
            SpringIconButton(onPresets) { Icon(Icons.Outlined.FolderOpen, "Пресеты", Modifier.size(iconSize)) }
            SpringIconButton(onSettings) { Icon(Icons.Filled.Settings, "Настройки", Modifier.size(iconSize)) }
        }
    }
}

@Composable
private fun GlitchCanvas(ui: EditorUiState, vm: EditorViewModel, modifier: Modifier) {
    val motion = LocalMotion.current
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showOriginal by remember { mutableStateOf(false) }

    val transform = rememberTransformableState { z, pan, _ ->
        zoom = (zoom * z).coerceIn(1f, 8f)
        offset = if (zoom <= 1.01f) Offset.Zero else offset + pan
    }

    val crtShader = remember { newCrtShader() }
    val crtAmount = ui.effects.firstOrNull { it.type == GlitchType.SCANLINE && it.enabled }
        ?.let { it.strength * it.p("scan") } ?: 0f
    val time by if (!motion.reduced && crtShader != null) {
        rememberInfiniteTransition(label = "crt").animateFloat(
            0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "crtTime"
        )
    } else remember { mutableFloatStateOf(0.3f) }

    BoxWithConstraints(
        modifier
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .then(if (!ui.maskMode) Modifier.transformable(transform) else Modifier)
            .pointerInput(ui.maskMode) {
                if (!ui.maskMode) detectTapGestures(onDoubleTap = { zoom = 1f; offset = Offset.Zero })
            }
    ) {
        val img = ui.original ?: return@BoxWithConstraints
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val fit = min(boxW / img.width, boxH / img.height)
        val dispW = img.width * fit
        val dispH = img.height * fit
        val left = (boxW - dispW) / 2f
        val top = (boxH - dispH) / 2f

        fun layer(g: GraphicsLayerScope) {
            g.scaleX = zoom; g.scaleY = zoom
            g.translationX = offset.x; g.translationY = offset.y
        }

        Image(
            bitmap = img, contentDescription = "Оригинал", contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer { layer(this) }
        )

        val processed = ui.processed
        if (processed != null && !showOriginal) {
            Image(
                bitmap = processed, contentDescription = "Результат", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .drawWithContent {
                        if (ui.compare) clipRect(left = size.width * ui.divider) { this@drawWithContent.drawContent() }
                        else this@drawWithContent.drawContent()
                    }
                    .graphicsLayer {
                        layer(this)
                        if (crtShader != null && crtAmount > 0.01f && Build.VERSION.SDK_INT >= 33) {
                            renderEffect = crtRenderEffect(crtShader, crtAmount, time, size.width, size.height)
                        }
                    }
            )
        }

        // ---- маска-кисть: ввод и отрисовка в экранных координатах, без graphicsLayer ----
        if (ui.maskMode) {
            var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
            val accent = MaterialTheme.colorScheme.primary
            Canvas(
                Modifier.fillMaxSize().pointerInput(ui.maskMode, zoom, offset, ui.brush) {
                    if (!ui.maskMode) return@pointerInput
                    val ccx = size.width / 2f; val ccy = size.height / 2f
                    fun toImage(p: Offset): Offset {
                        val px0 = ccx + (p.x - ccx - offset.x) / zoom
                        val py0 = ccy + (p.y - ccy - offset.y) / zoom
                        return Offset(
                            ((px0 - left) / dispW).coerceIn(0f, 1f),
                            ((py0 - top) / dispH).coerceIn(0f, 1f)
                        )
                    }
                    detectDragGestures(
                        onDragStart = { p -> current = listOf(toImage(p)) },
                        onDrag = { change, _ -> change.consume(); current = current + toImage(change.position) },
                        onDragEnd = {
                            if (current.isNotEmpty()) vm.addStroke(MaskStroke(current.map { it.x to it.y }, ui.brush))
                            current = emptyList()
                        },
                        onDragCancel = { current = emptyList() }
                    )
                }
            ) {
                val ccx = size.width / 2f; val ccy = size.height / 2f
                fun toScreen(p: Offset): Offset {
                    val x = left + p.x * dispW; val y = top + p.y * dispH
                    return Offset(ccx + (x - ccx) * zoom + offset.x, ccy + (y - ccy) * zoom + offset.y)
                }
                fun drawStroke(pts: List<Offset>, radius: Float) {
                    if (pts.isEmpty()) return
                    val wpx = (radius * 2f * dispW * zoom).coerceAtLeast(2f)
                    if (pts.size == 1) {
                        drawCircle(accent.copy(alpha = 0.35f), wpx / 2f, toScreen(pts[0]))
                    } else {
                        val path = Path()
                        pts.forEachIndexed { i, p ->
                            val sp = toScreen(p)
                            if (i == 0) path.moveTo(sp.x, sp.y) else path.lineTo(sp.x, sp.y)
                        }
                        drawPath(path, accent.copy(alpha = 0.35f),
                            style = Stroke(width = wpx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                ui.strokes.forEach { s -> drawStroke(s.points.map { Offset(it.first, it.second) }, s.radius) }
                drawStroke(current, ui.brush)
            }
        }

        // ---- шторка До/После ----
        if (ui.compare && processed != null && !showOriginal && !ui.maskMode) {
            val x = boxW * ui.divider
            Box(
                Modifier.align(Alignment.CenterStart)
                    .offset { IntOffset((x - 24.dp.toPx()).toInt(), 0) }
                    .width(48.dp).fillMaxHeight()
                    .pointerInput(boxW) {
                        detectHorizontalDragGestures { change, amount ->
                            change.consume()
                            vm.setDivider((vm.ui.value.divider + amount / boxW).coerceIn(0.03f, 0.97f))
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)))
                Box(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(8.dp)) {
                    Icon(Icons.Outlined.CompareArrows, "Шторка сравнения", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        // ---- верхние чипы ----
        Row(
            Modifier.align(Alignment.TopStart).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(ui.compare, { vm.toggleCompare() }, label = { Text("До/После") })
            val hold = remember { MutableInteractionSource() }
            val held by hold.collectIsPressedAsState()
            LaunchedEffect(held) { showOriginal = held }
            FilterChip(held, {}, label = { Text("Оригинал") }, interactionSource = hold)
            FilterChip(
                ui.maskMode, { vm.toggleMaskMode() },
                label = { Text("Кисть") },
                leadingIcon = { Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)) }
            )
            if (ui.maskMode) {
                FilterChip(ui.invertMask, { vm.toggleInvert() }, label = { Text("Инверсия") },
                    leadingIcon = { Icon(Icons.Outlined.InvertColors, null, Modifier.size(16.dp)) })
                SpringIconButton({ vm.clearMask() }, enabled = ui.strokes.isNotEmpty()) {
                    Icon(Icons.Filled.Delete, "Очистить маску", Modifier.size(18.dp))
                }
            }
        }

        // ---- индикаторы ----
        Column(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalAlignment = Alignment.End) {
            if (ui.processing) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    CircularProgressIndicator(Modifier.padding(8.dp).size(16.dp), strokeWidth = 2.dp)
                }
            }
            if (zoom > 1.01f) Text("%.1f×".format(zoom), style = MaterialTheme.typography.labelSmall)
            if (ui.strokes.isNotEmpty() && !ui.maskMode) {
                Text("маска: ${ui.strokes.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        if (ui.maskMode) {
            Surface(
                Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 84.dp).width(190.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
            ) {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    LabeledSlider("Кисть", ui.brush, vm::setBrush, 0.01f..0.25f, valueText = "${(ui.brush * 100).roundToInt()}%")
                }
            }
        }
    }
}

@Composable
private fun FloatingToolbar(
    modifier: Modifier, ui: EditorUiState, vm: EditorViewModel,
    onAdd: () -> Unit, onExport: () -> Unit, onShare: () -> Unit
) {
    val expressive = LocalExpressive.current
    val iconSize = if (expressive.compact) 20.dp else 24.dp
    Surface(
        modifier = modifier,
        shape = expressiveAccent(expressive.corner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        tonalElevation = 4.dp
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpringIconButton(onAdd, container = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Filled.Add, "Добавить эффект", Modifier.size(iconSize), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            SpringIconButton(vm::chaos) { Icon(Icons.Outlined.Shuffle, "Хаос", Modifier.size(iconSize)) }
            SpringIconButton(
                vm::toggleMaskMode,
                container = if (ui.maskMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
            ) { Icon(Icons.Outlined.Brush, "Режим кисти", Modifier.size(iconSize)) }
            SpringIconButton(vm::undoStroke, enabled = ui.strokes.isNotEmpty()) {
                Icon(Icons.Outlined.Undo, "Отменить штрих", Modifier.size(iconSize))
            }
            Spacer(Modifier.width(4.dp))
            SpringIconButton(onShare) { Icon(Icons.Filled.Share, "Поделиться", Modifier.size(iconSize)) }
            SpringIconButton(onExport, container = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Outlined.Download, "Экспорт", Modifier.size(iconSize), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun StackPanel(ui: EditorUiState, vm: EditorViewModel, onParams: () -> Unit, onAdd: () -> Unit) {
    val motion = LocalMotion.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Стек эффектов")
                Spacer(Modifier.weight(1f))
                Text("${ui.effects.count { it.enabled }}/${ui.effects.size}", style = MaterialTheme.typography.labelSmall)
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ui.effects, key = { it.id }) { e ->
                    val selected = e.id == ui.selectedId
                    val scale by animateFloatAsState(if (selected) 1f else 0.94f, motion.springy(), label = "chip")
                    FilterChip(
                        selected = selected,
                        onClick = { vm.select(e.id) },
                        modifier = Modifier.animateItem().graphicsLayer { scaleX = scale; scaleY = scale },
                        label = { Text(e.type.title, maxLines = 1) },
                        leadingIcon = { Icon(glitchIcon(e.type), null, Modifier.size(16.dp)) },
                        trailingIcon = if (!e.enabled) {
                            { Icon(Icons.Outlined.VisibilityOff, null, Modifier.size(14.dp)) }
                        } else null
                    )
                }
                item {
                    AssistChip(onClick = onAdd, label = { Text("Добавить") },
                        leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) })
                }
            }
            val sel = ui.effects.find { it.id == ui.selectedId }
            AnimatedVisibility(
                visible = sel != null,
                enter = expandVertically(motion.springy()) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                sel?.let { e ->
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SpringIconButton({ vm.move(e.id, -1) }) { Icon(Icons.Filled.KeyboardArrowLeft, "Раньше", Modifier.size(20.dp)) }
                            SpringIconButton({ vm.move(e.id, +1) }) { Icon(Icons.Filled.KeyboardArrowRight, "Позже", Modifier.size(20.dp)) }
                            SpringIconButton({ vm.toggle(e.id) }) {
                                Icon(if (e.enabled) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, "Вкл/выкл", Modifier.size(20.dp))
                            }
                            SeedChip(e.seed) { vm.rerollSeed(e.id) }
                            Spacer(Modifier.weight(1f))
                            SpringIconButton(onParams) { Icon(Icons.Outlined.Tune, "Параметры", Modifier.size(20.dp)) }
                            SpringIconButton({ vm.remove(e.id) }) {
                                Icon(Icons.Filled.Delete, "Удалить", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        LabeledSlider(
                            "Сила", e.strength, { vm.setStrength(e.id, it) }, 0f..1f,
                            valueText = "${(e.strength * 100).roundToInt()}%"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onImport: () -> Unit) {
    val motion = LocalMotion.current
    val expressive = LocalExpressive.current
    val bob by if (!motion.reduced) {
        rememberInfiniteTransition(label = "float").animateFloat(
            -6f, 6f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "bob"
        )
    } else remember { mutableFloatStateOf(0f) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Box(
                Modifier.graphicsLayer { translationY = bob * density }
                    .clip(expressiveAccent(expressive.corner))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(28.dp)
            ) {
                Icon(Icons.Outlined.Image, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(20.dp))
            Text("Холст пуст", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Импортируйте фото — стартовый глитч-стек применится мгновенно. Потом меняйте порядок, силу и seed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onImport, shape = expressiveAccent(expressive.corner)) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Импортировать фото", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}