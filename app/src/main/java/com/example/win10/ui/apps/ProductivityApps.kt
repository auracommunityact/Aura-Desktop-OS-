package com.example.win10.ui.apps

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// 1. NOTEPAD (real virtual workspace & SAF open/save, word wrap, font size, virtual keyboard)
@Composable
fun NotepadApp(
    viewModel: Win10DesktopViewModel,
    isWindowActive: Boolean,
    launchArg: String?,
    onTitleChange: (String) -> Unit
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    var filePath by remember { mutableStateOf("Documents/Untitled.txt") }
    var text by remember { mutableStateOf("") }
    var fontSizeSp by remember { mutableFloatStateOf(14f) }
    var wordWrap by remember { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveFileName by remember { mutableStateOf("Untitled.txt") }
    var dirty by remember { mutableStateOf(false) }

    LaunchedEffect(launchArg) {
        if (launchArg != null) {
            when {
                launchArg.startsWith("virtual:") -> {
                    val rel = launchArg.removePrefix("virtual:")
                    filePath = rel
                    saveFileName = rel.substringAfterLast('/')
                    viewModel.fileSystemManager.readVirtualTextFile(rel)
                        .onSuccess { text = it; dirty = false; onTitleChange("$saveFileName - Notepad") }
                }
                launchArg.startsWith("saf:") -> {
                    val uri = launchArg.removePrefix("saf:")
                    viewModel.fileSystemManager.readSafTextFile(uri)
                        .onSuccess { text = it; dirty = false; onTitleChange("Authorized File - Notepad") }
                }
            }
        }
    }

    LaunchedEffect(isWindowActive) {
        if (!isWindowActive) return@LaunchedEffect
        viewModel.keyboardManager.events.collect { ev ->
            when (ev) {
                is VirtualKeyEvent.Text -> { text += ev.value; dirty = true }
                VirtualKeyEvent.Backspace -> { text = text.dropLast(1); dirty = true }
                VirtualKeyEvent.Enter -> { text += "\n"; dirty = true }
                VirtualKeyEvent.Tab -> { text += "    "; dirty = true }
                else -> Unit
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg)) {
        // Classic Notepad menu strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MenuStripItem("New") { text = ""; filePath = "Documents/Untitled.txt"; saveFileName = "Untitled.txt"; dirty = false; onTitleChange("Untitled.txt - Notepad") }
            MenuStripItem("Save") {
                scope.launch {
                    viewModel.fileSystemManager.writeVirtualTextFile(filePath, text)
                        .onSuccess { dirty = false; onTitleChange("${it.name} - Notepad"); viewModel.showToast("Saved ${it.path}") }
                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Save failed") }
                }
            }
            MenuStripItem("Save As...") { showSaveDialog = true }
            MenuStripItem(if (wordWrap) "Wrap: ON" else "Wrap: OFF") { wordWrap = !wordWrap }
            MenuStripItem("A-") { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(10f) }
            MenuStripItem("A+") { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(28f) }
        }
        HorizontalDivider(color = winColors.divider)

        val editorModifier = if (wordWrap) {
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp)
        } else {
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(10.dp)
        }

        BasicTextField(
            value = text,
            onValueChange = { text = it; dirty = true },
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = fontSizeSp.sp,
                color = winColors.textPrimary
            ),
            cursorBrush = SolidColor(winColors.accentLight),
            modifier = editorModifier.testTag("notepad_editor_input")
        )

        HorizontalDivider(color = winColors.divider)
        val lineCount = text.count { it == '\n' } + 1
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${if (dirty) "* " else ""}$filePath", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
            Text("Ln $lineCount, Chars ${text.length} • UTF-8", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save File to Documents") },
            text = {
                OutlinedTextField(value = saveFileName, onValueChange = { saveFileName = it }, label = { Text("File name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val targetRel = "Documents/${saveFileName.ifBlank { "Untitled.txt" }}"
                    showSaveDialog = false
                    scope.launch {
                        viewModel.fileSystemManager.writeVirtualTextFile(targetRel, text)
                            .onSuccess {
                                filePath = it.path
                                dirty = false
                                onTitleChange("${it.name} - Notepad")
                                viewModel.showToast("Saved to ${it.path}")
                            }
                            .onFailure { viewModel.showToast(it.localizedMessage ?: "Save failed") }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } }
        )
    }
}

// 2. TEXT EDITOR (multi-tab code/markdown editor with line numbers)
private data class EditorTab(val id: Int, val name: String, val path: String, val content: String)

@Composable
fun TextEditorApp(
    viewModel: Win10DesktopViewModel,
    isWindowActive: Boolean,
    launchArg: String?
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    var nextId by remember { mutableIntStateOf(2) }
    var tabs by remember {
        mutableStateOf(
            listOf(
                EditorTab(1, "notes.md", "Documents/notes.md", "# Aura Desktop OS\n\nWrite code or Markdown here and press Save.\n")
            )
        )
    }
    var activeId by remember { mutableIntStateOf(1) }

    LaunchedEffect(launchArg) {
        if (launchArg != null && launchArg.startsWith("virtual:")) {
            val rel = launchArg.removePrefix("virtual:")
            viewModel.fileSystemManager.readVirtualTextFile(rel).onSuccess { content ->
                val id = nextId++
                tabs = tabs + EditorTab(id, rel.substringAfterLast('/'), rel, content)
                activeId = id
            }
        }
    }

    val activeTab = tabs.firstOrNull { it.id == activeId } ?: tabs.first()

    LaunchedEffect(isWindowActive, activeTab.id) {
        if (!isWindowActive) return@LaunchedEffect
        viewModel.keyboardManager.events.collect { ev ->
            val updated = when (ev) {
                is VirtualKeyEvent.Text -> activeTab.content + ev.value
                VirtualKeyEvent.Backspace -> activeTab.content.dropLast(1)
                VirtualKeyEvent.Enter -> activeTab.content + "\n"
                VirtualKeyEvent.Tab -> activeTab.content + "  "
                else -> activeTab.content
            }
            tabs = tabs.map { if (it.id == activeTab.id) it.copy(content = updated) else it }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF1E1E1E))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF252526))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { t ->
                val sel = t.id == activeTab.id
                Row(
                    modifier = Modifier
                        .background(if (sel) Color(0xFF1E1E1E) else Color(0xFF2D2D2D))
                        .border(1.dp, if (sel) winColors.accent else Color(0xFF3C3C3C))
                        .clickable { activeId = t.id }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(t.name, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    if (tabs.size > 1) {
                        Text("×", color = Color.Gray, modifier = Modifier.clickable {
                            val rem = tabs.filterNot { it.id == t.id }
                            tabs = rem
                            if (activeId == t.id) activeId = rem.first().id
                        })
                    }
                }
            }
            MenuStripItem("+ New Tab") {
                val id = nextId++
                val name = "script_$id.txt"
                tabs = tabs + EditorTab(id, name, "Documents/$name", "")
                activeId = id
            }
            MenuStripItem("Save Tab") {
                scope.launch {
                    viewModel.fileSystemManager.writeVirtualTextFile(activeTab.path, activeTab.content)
                        .onSuccess { viewModel.showToast("Saved ${it.path}") }
                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Save failed") }
                }
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp)) {
            val lines = activeTab.content.split("\n")
            Column(modifier = Modifier.width(36.dp).padding(end = 8.dp), horizontalAlignment = Alignment.End) {
                lines.indices.forEach { idx ->
                    Text("${idx + 1}", style = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = Color(0xFF858585)))
                }
            }
            BasicTextField(
                value = activeTab.content,
                onValueChange = { next ->
                    tabs = tabs.map { if (it.id == activeTab.id) it.copy(content = next) else it }
                },
                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = Color(0xFFD4D4D4)),
                cursorBrush = SolidColor(winColors.accentLight),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// 3. CALCULATOR (Windows 10 Standard & Scientific modes + history)
@Composable
fun CalculatorApp() {
    val winColors = LocalWin10Colors.current
    var scientific by remember { mutableStateOf(false) }
    var display by remember { mutableStateOf("0") }
    var accumulator by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var clearNext by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<String>() }

    fun formatNum(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Error"
        val longV = v.toLong()
        return if (v == longV.toDouble()) longV.toString() else String.format("%.6f", v).trimEnd('0').trimEnd('.')
    }

    fun applyBinary(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "-" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        "^" -> a.pow(b)
        else -> b
    }

    fun onDigit(d: String) {
        if (display == "Error" || clearNext) {
            display = if (d == ".") "0." else d
            clearNext = false
        } else if (d == "." && display.contains(".")) {
            return
        } else {
            display = if (display == "0" && d != ".") d else display + d
        }
    }

    fun onOp(op: String) {
        val current = display.toDoubleOrNull() ?: return
        if (accumulator != null && pendingOp != null && !clearNext) {
            val res = applyBinary(accumulator!!, current, pendingOp!!)
            accumulator = res
            display = formatNum(res)
        } else {
            accumulator = current
        }
        pendingOp = op
        clearNext = true
    }

    fun onEquals() {
        val a = accumulator ?: return
        val op = pendingOp ?: return
        val b = display.toDoubleOrNull() ?: return
        val res = applyBinary(a, b, op)
        val formatted = formatNum(res)
        history.add(0, "${formatNum(a)} $op ${formatNum(b)} = $formatted")
        display = formatted
        accumulator = null
        pendingOp = null
        clearNext = true
    }

    fun onUnary(fn: String) {
        val v = display.toDoubleOrNull() ?: return
        val res = when (fn) {
            "√" -> sqrt(v)
            "x²" -> v * v
            "1/x" -> if (v == 0.0) Double.NaN else 1.0 / v
            "±" -> -v
            "sin" -> sin(Math.toRadians(v))
            "cos" -> cos(Math.toRadians(v))
            "ln" -> ln(v)
            "log" -> log10(v)
            else -> v
        }
        display = formatNum(res)
        clearNext = true
    }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (scientific) "Scientific" else "Standard", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
            TextButton(onClick = { scientific = !scientific }) {
                Text(if (scientific) "Switch to Standard" else "Switch to Scientific")
            }
        }
        if (history.isNotEmpty()) {
            Text(history.first(), style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.align(Alignment.End))
        }
        Text(
            text = display,
            style = MaterialTheme.typography.displayLarge,
            color = winColors.textPrimary,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .testTag("calculator_display")
        )

        if (scientific) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("sin", "cos", "ln", "log", "^").forEach { k ->
                    CalcButton(k, Modifier.weight(1f)) { if (k == "^") onOp("^") else onUnary(k) }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        val rows = listOf(
            listOf("C", "CE", "⌫", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("±", "0", ".", "=")
        )
        rows.forEach { r ->
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                r.forEach { key ->
                    CalcButton(key, Modifier.weight(1f), accent = key == "=") {
                        when (key) {
                            "C" -> { display = "0"; accumulator = null; pendingOp = null; clearNext = false }
                            "CE" -> display = "0"
                            "⌫" -> display = if (display.length > 1) display.dropLast(1) else "0"
                            "+", "-", "×", "÷" -> onOp(key)
                            "=" -> onEquals()
                            "±" -> onUnary("±")
                            else -> onDigit(key)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun CalcButton(label: String, modifier: Modifier = Modifier, accent: Boolean = false, onClick: () -> Unit) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (accent) winColors.accent else winColors.windowSurfaceAlt)
            .border(1.dp, winColors.divider)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (accent) Color.White else winColors.textPrimary)
    }
}

// 4. PAINT (real drawing canvas with Brush, Eraser, Rect, Circle, Color palette, Undo, and PNG Save to Pictures!)
private enum class PaintTool(val label: String) { BRUSH("Brush"), ERASER("Eraser"), LINE("Line"), RECT("Rect"), CIRCLE("Circle") }
private data class PaintStroke(val tool: PaintTool, val color: Color, val width: Float, val points: List<Offset>)

@Composable
fun PaintApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    var activeTool by remember { mutableStateOf(PaintTool.BRUSH) }
    var activeColor by remember { mutableStateOf(Color.Black) }
    var strokeWidth by remember { mutableFloatStateOf(6f) }
    val strokes = remember { mutableStateListOf<PaintStroke>() }
    val redoStack = remember { mutableStateListOf<PaintStroke>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 500)) }

    val palette = listOf(
        Color.Black, Color.DarkGray, Color.White, Color(0xFFE81123),
        Color(0xFFFF8C00), Color(0xFFFFD700), Color(0xFF107C10),
        Color(0xFF0078D7), Color(0xFF0099BC), Color(0xFF744DA9)
    )

    fun saveCanvasAsPng() {
        val w = canvasSize.width.coerceIn(320, 1600)
        val h = canvasSize.height.coerceIn(240, 1200)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        val p = AndroidPaint().apply {
            isAntiAlias = true
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        strokes.forEach { s ->
            p.color = if (s.tool == PaintTool.ERASER) android.graphics.Color.WHITE else s.color.toArgb()
            p.strokeWidth = s.width
            if (s.points.size >= 2) {
                when (s.tool) {
                    PaintTool.BRUSH, PaintTool.ERASER -> {
                        val path = android.graphics.Path()
                        path.moveTo(s.points.first().x, s.points.first().y)
                        s.points.drop(1).forEach { pt -> path.lineTo(pt.x, pt.y) }
                        c.drawPath(path, p)
                    }
                    PaintTool.LINE -> c.drawLine(s.points.first().x, s.points.first().y, s.points.last().x, s.points.last().y, p)
                    PaintTool.RECT -> {
                        val a = s.points.first(); val b = s.points.last()
                        c.drawRect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y), p)
                    }
                    PaintTool.CIRCLE -> {
                        val a = s.points.first(); val b = s.points.last()
                        val r = kotlin.math.hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
                        c.drawCircle(a.x, a.y, r, p)
                    }
                }
            }
        }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        val name = "Pictures/painting_${System.currentTimeMillis()}.png"
        scope.launch {
            viewModel.fileSystemManager.writeVirtualBytes(name, out.toByteArray())
                .onSuccess { viewModel.showToast("Exported PNG to ${it.path}") }
                .onFailure { viewModel.showToast(it.localizedMessage ?: "Export failed") }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PaintTool.entries.forEach { t ->
                val sel = activeTool == t
                Box(
                    modifier = Modifier
                        .background(if (sel) winColors.accent else winColors.windowSurfaceAlt)
                        .border(1.dp, winColors.divider)
                        .clickable { activeTool = t }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (sel) Color.White else winColors.textPrimary)
                }
            }
            MenuStripItem("Undo") { if (strokes.isNotEmpty()) redoStack.add(strokes.removeAt(strokes.lastIndex)) }
            MenuStripItem("Redo") { if (redoStack.isNotEmpty()) strokes.add(redoStack.removeAt(redoStack.lastIndex)) }
            MenuStripItem("Clear") { strokes.clear(); redoStack.clear() }
            MenuStripItem("Save PNG") { saveCanvasAsPng() }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            palette.forEach { col ->
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(col)
                        .border(if (activeColor == col) 2.5.dp else 1.dp, if (activeColor == col) winColors.accentLight else Color.Gray)
                        .clickable { activeColor = col; if (activeTool == PaintTool.ERASER) activeTool = PaintTool.BRUSH }
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Size ${strokeWidth.toInt()}", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
            Slider(value = strokeWidth, onValueChange = { strokeWidth = it }, valueRange = 2f..28f, modifier = Modifier.width(100.dp))
        }

        HorizontalDivider(color = winColors.divider)

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.White)
                .onSizeChanged { canvasSize = it }
                .pointerInput(activeTool, activeColor, strokeWidth) {
                    detectDragGestures(
                        onDragStart = { start ->
                            currentPoints = listOf(start)
                            redoStack.clear()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentPoints = currentPoints + change.position
                        },
                        onDragEnd = {
                            if (currentPoints.size >= 2) {
                                strokes.add(PaintStroke(activeTool, activeColor, strokeWidth, currentPoints))
                            }
                            currentPoints = emptyList()
                        }
                    )
                }
        ) {
            val all = if (currentPoints.size >= 2) strokes + PaintStroke(activeTool, activeColor, strokeWidth, currentPoints) else strokes
            all.forEach { s ->
                val c = if (s.tool == PaintTool.ERASER) Color.White else s.color
                val st = Stroke(width = s.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (s.tool) {
                    PaintTool.BRUSH, PaintTool.ERASER -> {
                        val path = Path().apply {
                            moveTo(s.points.first().x, s.points.first().y)
                            s.points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path = path, color = c, style = st)
                    }
                    PaintTool.LINE -> drawLine(c, s.points.first(), s.points.last(), strokeWidth = s.width, cap = StrokeCap.Round)
                    PaintTool.RECT -> {
                        val a = s.points.first(); val b = s.points.last()
                        drawRect(c, topLeft = Offset(minOf(a.x, b.x), minOf(a.y, b.y)), size = Size(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y)), style = st)
                    }
                    PaintTool.CIRCLE -> {
                        val a = s.points.first(); val b = s.points.last()
                        val r = kotlin.math.hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
                        drawCircle(c, radius = r, center = a, style = st)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuStripItem(label: String, onClick: () -> Unit) {
    val winColors = LocalWin10Colors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = winColors.textPrimary,
        modifier = Modifier
            .background(winColors.windowSurfaceAlt)
            .border(1.dp, winColors.divider)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
