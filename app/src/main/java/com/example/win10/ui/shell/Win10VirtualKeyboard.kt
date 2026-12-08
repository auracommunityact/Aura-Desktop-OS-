package com.example.win10.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.win10.manager.KeyboardManager
import com.example.win10.model.KeyboardLayoutMode
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.model.VirtualKeyboardState
import com.example.win10.theme.LocalWin10Colors
import kotlin.math.roundToInt

@Composable
fun Win10VirtualKeyboardOverlay(
    state: VirtualKeyboardState,
    keyboardManager: KeyboardManager,
    onWinKeyPressed: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.isVisible) return

    val winColors = LocalWin10Colors.current
    val density = LocalDensity.current
    val offX = with(density) { state.offsetX.dp.toPx().roundToInt() }
    val offY = with(density) { state.offsetY.dp.toPx().roundToInt() }
    val upper = state.isShift xor state.isCapsLock

    Column(
        modifier = modifier
            .zIndex(8500f)
            .offset { IntOffset(offX, offY) }
            .widthIn(max = 760.dp)
            .fillMaxWidth(0.94f)
            .background(Color(0xF21A1A1A))
            .border(1.dp, winColors.accent.copy(alpha = 0.75f))
            .padding(6.dp)
            .testTag("win10_virtual_keyboard"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Draggable Top Bar with Layout Switchers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        with(density) {
                            keyboardManager.dragBy(dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                        }
                    }
                }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.DragHandle, contentDescription = "Move keyboard", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                Text("On-Screen Keyboard", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                KeyboardLayoutMode.entries.forEach { mode ->
                    val active = state.layoutMode == mode
                    Box(
                        modifier = Modifier
                            .background(if (active) winColors.accent else Color(0xFF2D2D2D))
                            .clickable { keyboardManager.setLayoutMode(mode) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xFF2D2D2D))
                        .clickable { keyboardManager.cycleLanguageLayout() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Filled.Language, contentDescription = "Switch language", tint = Color.White, modifier = Modifier.size(14.dp))
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xFF422224))
                        .clickable { keyboardManager.hide() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("virtual_keyboard_close")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close keyboard", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }

        when (state.layoutMode) {
            KeyboardLayoutMode.QWERTY -> {
                // Function Row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    KeyCap("Esc", Modifier.weight(1.1f)) { keyboardManager.emitKey(VirtualKeyEvent.Escape) }
                    (1..12).forEach { n ->
                        KeyCap("F$n", Modifier.weight(1f), compact = true) {
                            keyboardManager.emitKey(VirtualKeyEvent.Text(""))
                        }
                    }
                }
                // Number Row
                val nums = if (state.isShift) listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "_", "+")
                else listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    nums.forEach { ch ->
                        KeyCap(ch, Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(ch)) }
                    }
                    KeyCap("⌫", Modifier.weight(1.6f)) { keyboardManager.emitKey(VirtualKeyEvent.Backspace) }
                }
                // QWERTY Row
                val row1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "[", "]")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    KeyCap("Tab", Modifier.weight(1.3f)) { keyboardManager.emitKey(VirtualKeyEvent.Tab) }
                    row1.forEach { k ->
                        val label = if (upper && k[0].isLetter()) k.uppercase() else k
                        KeyCap(label, Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(label)) }
                    }
                }
                // ASDF Row
                val row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", ";", "'")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    KeyCap("Caps", Modifier.weight(1.5f), active = state.isCapsLock) { keyboardManager.toggleCapsLock() }
                    row2.forEach { k ->
                        val label = if (upper && k[0].isLetter()) k.uppercase() else k
                        KeyCap(label, Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(label)) }
                    }
                    KeyCap("Enter", Modifier.weight(1.7f), accent = true) { keyboardManager.emitKey(VirtualKeyEvent.Enter) }
                }
                // ZXCV Row
                val row3 = listOf("z", "x", "c", "v", "b", "n", "m", ",", ".", "/")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    KeyCap("Shift", Modifier.weight(1.7f), active = state.isShift) { keyboardManager.toggleShift() }
                    row3.forEach { k ->
                        val label = if (upper && k[0].isLetter()) k.uppercase() else k
                        KeyCap(label, Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(label)) }
                    }
                    KeyCap("↑", Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.ArrowUp) }
                }
                // Bottom Modifiers + Spacebar + Arrows
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    KeyCap("Ctrl", Modifier.weight(1.2f), active = state.isCtrl) { keyboardManager.toggleCtrl() }
                    KeyCap("⊞", Modifier.weight(1.1f), accent = true) { onWinKeyPressed() }
                    KeyCap("Alt", Modifier.weight(1.1f), active = state.isAlt) { keyboardManager.toggleAlt() }
                    KeyCap("Space", Modifier.weight(4.2f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(" ")) }
                    KeyCap("←", Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.ArrowLeft) }
                    KeyCap("↓", Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.ArrowDown) }
                    KeyCap("→", Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.ArrowRight) }
                }
            }

            KeyboardLayoutMode.NUMPAD -> {
                val numRows = listOf(
                    listOf("7", "8", "9", "/", "⌫"),
                    listOf("4", "5", "6", "*", "("),
                    listOf("1", "2", "3", "-", ")"),
                    listOf("0", ".", "=", "+", "Enter")
                )
                numRows.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        r.forEach { label ->
                            KeyCap(label, Modifier.weight(1f), accent = label == "Enter") {
                                when (label) {
                                    "⌫" -> keyboardManager.emitKey(VirtualKeyEvent.Backspace)
                                    "Enter" -> keyboardManager.emitKey(VirtualKeyEvent.Enter)
                                    else -> keyboardManager.emitKey(VirtualKeyEvent.Text(label))
                                }
                            }
                        }
                    }
                }
            }

            KeyboardLayoutMode.EMOJI -> {
                val emojiRows = listOf(
                    listOf("😀", "😎", "🚀", "💻", "🔥", "✅", "📁", "🌐", "⚡", "🎉"),
                    listOf("👍", "🙏", "❤️", "⭐", "📌", "📝", "🎵", "🖼️", "⚙️", "🔒"),
                    listOf("🇮🇳", "🌍", "📱", "🖥️", "⌨️", "🖱️", "📊", "📅", "⏰", "💡")
                )
                emojiRows.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        r.forEach { e ->
                            KeyCap(e, Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(e)) }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyCap("Space", Modifier.weight(3f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(" ")) }
                    KeyCap("⌫", Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Backspace) }
                    KeyCap("Enter", Modifier.weight(1.2f), accent = true) { keyboardManager.emitKey(VirtualKeyEvent.Enter) }
                }
            }

            KeyboardLayoutMode.HINDI_QUICK -> {
                val hiRows = listOf(
                    listOf("अ", "आ", "इ", "ई", "उ", "ऊ", "ए", "ऐ", "ओ", "औ"),
                    listOf("क", "ख", "ग", "घ", "च", "ज", "ट", "ड", "त", "द"),
                    listOf("न", "प", "ब", "भ", "म", "य", "र", "ल", "व", "स", "ह"),
                    listOf("ा", "ि", "ी", "ु", "ू", "े", "ै", "ो", "ं", "्")
                )
                hiRows.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        r.forEach { ch ->
                            KeyCap(ch, Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(ch)) }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyCap("Space", Modifier.weight(3f)) { keyboardManager.emitKey(VirtualKeyEvent.Text(" ")) }
                    KeyCap("⌫", Modifier.weight(1f)) { keyboardManager.emitKey(VirtualKeyEvent.Backspace) }
                    KeyCap("Enter", Modifier.weight(1.2f), accent = true) { keyboardManager.emitKey(VirtualKeyEvent.Enter) }
                }
            }
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    accent: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    val bg = when {
        active -> winColors.accent
        accent -> winColors.accent.copy(alpha = 0.78f)
        else -> Color(0xFF323232)
    }
    Box(
        modifier = modifier
            .height(if (compact) 26.dp else 34.dp)
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = if (active || accent) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
