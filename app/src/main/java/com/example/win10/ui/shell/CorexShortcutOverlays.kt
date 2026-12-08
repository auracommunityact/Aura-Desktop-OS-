package com.example.win10.ui.shell

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.win10.model.DesktopWindowState
import com.example.win10.theme.CorexPalette
import com.example.win10.theme.LocalWin10Colors

@Composable
fun CorexAltTabSwitcherOverlay(
    windows: List<DesktopWindowState>,
    selectedIndex: Int,
    onSelectWindow: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    if (windows.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, windows.lastIndex)

    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 720.dp)
                .background(winColors.flyoutBg)
                .border(1.5.dp, CorexPalette.CoreBlue)
                .padding(16.dp)
                .testTag("corex_alt_tab_overlay"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Switch Window (Alt + Tab)",
                    style = MaterialTheme.typography.titleMedium,
                    color = winColors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = windows[safeIndex].title,
                    style = MaterialTheme.typography.bodySmall,
                    color = CorexPalette.ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(windows, key = { _, w -> w.id }) { index, win ->
                    val isSelected = index == safeIndex
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .height(106.dp)
                            .background(if (isSelected) winColors.selectionBg else winColors.windowSurface)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) CorexPalette.ElectricCyan else winColors.divider
                            )
                            .clickable { onSelectWindow(win.id) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Win10AppBadgeIcon(appId = win.appId, size = 18.dp)
                            Text(
                                text = win.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = winColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(top = 6.dp)
                                .background(winColors.windowBg.copy(alpha = 0.7f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Win10AppBadgeIcon(appId = win.appId, size = 28.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CorexRunCommandDialog(
    onRun: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    var command by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .width(410.dp)
            .background(winColors.flyoutBg)
            .border(1.5.dp, winColors.accent)
            .padding(16.dp)
            .testTag("corex_run_dialog"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.Terminal, contentDescription = null, tint = CorexPalette.ElectricCyan, modifier = Modifier.size(24.dp))
            Column {
                Text("Run — COREX Desktop", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(
                    "Type the name of an app, command, or web URL (Win + R)",
                    style = MaterialTheme.typography.labelSmall,
                    color = winColors.textSecondary
                )
            }
        }

        OutlinedTextField(
            value = command,
            onValueChange = { command = it },
            placeholder = { Text("explorer, browser, terminal, notepad, calc, settings, or https://...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                if (command.isNotBlank()) onRun(command)
            }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("corex_run_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { if (command.isNotBlank()) onRun(command) },
                colors = ButtonDefaults.buttonColors(containerColor = CorexPalette.CoreBlue),
                modifier = Modifier.testTag("corex_run_submit")
            ) {
                Text("OK", color = Color.White)
            }
        }
    }
}
