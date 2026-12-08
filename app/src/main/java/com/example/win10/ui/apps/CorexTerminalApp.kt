package com.example.win10.ui.apps

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.win10.manager.FileSystemManager
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.model.Win10AppId
import com.example.win10.theme.CorexPalette
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TerminalLine(
    val text: String,
    val color: Color = Color(0xFFE6EDF7)
)

@Composable
fun CorexTerminalApp(
    viewModel: Win10DesktopViewModel,
    isWindowActive: Boolean
) {
    val scope = rememberCoroutineScope()
    val accountState by viewModel.accountManager.state.collectAsState()
    val telemetry by viewModel.notificationManager.telemetry.collectAsState()
    val fs = viewModel.fileSystemManager
    val username = accountState.activeAccount?.username ?: "corex"

    var currentRelDir by remember { mutableStateOf("") }
    var commandInput by remember { mutableStateOf("") }
    val commandHistory = remember { mutableStateListOf<String>() }
    var historyCursor by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()

    val lines = remember {
        mutableStateListOf(
            TerminalLine("COREX DESKTOP — Interactive Shell [Version 1.0]", CorexPalette.ElectricCyan),
            TerminalLine("The Core of Computing. | A PRODUCT BY AURA COMMUNITY ACT", CorexPalette.Silver),
            TerminalLine("Type 'help' to list available commands.", CorexPalette.Silver),
            TerminalLine("")
        )
    }

    val promptPrefix = "$username@corex:~/${currentRelDir}$ "

    fun appendOutput(text: String, color: Color = Color(0xFFE6EDF7)) {
        text.lines().forEach { line -> lines.add(TerminalLine(line, color)) }
    }

    fun executeCommand(raw: String) {
        val trimmed = raw.trim()
        lines.add(TerminalLine("$promptPrefix$trimmed", CorexPalette.CoreBlue))
        if (trimmed.isEmpty()) return

        commandHistory.add(trimmed)
        historyCursor = commandHistory.size

        val parts = trimmed.split(Regex("\\s+"))
        val cmd = parts.first().lowercase()
        val args = parts.drop(1)

        scope.launch {
            when (cmd) {
                "help" -> appendOutput(
                    """
                    Available COREX Terminal commands:
                      help              Show this command list
                      ls                List files and folders in current directory
                      pwd               Print current workspace directory
                      cd <dir>          Change directory (e.g. cd Documents, cd .., cd ~)
                      cat <file>        Display text file contents
                      mkdir <name>      Create a new folder
                      touch <file>      Create an empty file
                      rm <name>         Move file/folder to Recycle Bin
                      echo <text>       Print text to terminal
                      whoami            Show active COREX Desktop user
                      uname             Show system environment details
                      df                Show real Android storage capacity
                      free              Show real Android RAM & JVM heap metrics
                      date              Show current system date & time
                      open <app>        Launch COREX app (browser, explorer, notepad, calc, settings)
                      clear             Clear terminal output
                    """.trimIndent(),
                    Color(0xFFBFD7FF)
                )

                "clear", "cls" -> lines.clear()

                "pwd" -> appendOutput("/home/$username/${currentRelDir}".trimEnd('/'))

                "whoami" -> appendOutput("$username (${accountState.activeAccount?.displayName ?: "Local User"})")

                "date" -> appendOutput(SimpleDateFormat("EEE MMM dd HH:mm:ss zzz yyyy", Locale.getDefault()).format(Date()))

                "uname" -> appendOutput(
                    "COREX Desktop 1.0 (${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT} • ${telemetry.cpuCores} cores)"
                )

                "df" -> {
                    val used = (telemetry.internalTotalBytes - telemetry.internalFreeBytes).coerceAtLeast(0L)
                    appendOutput(
                        "Filesystem       Size       Used      Avail\n" +
                            "Android Internal ${FileSystemManager.formatBytes(telemetry.internalTotalBytes).padEnd(10)} " +
                            "${FileSystemManager.formatBytes(used).padEnd(9)} ${FileSystemManager.formatBytes(telemetry.internalFreeBytes)}"
                    )
                }

                "free" -> {
                    val usedRam = (telemetry.totalRamBytes - telemetry.availableRamBytes).coerceAtLeast(0L)
                    appendOutput(
                        "Device RAM: ${FileSystemManager.formatBytes(usedRam)} used / ${FileSystemManager.formatBytes(telemetry.totalRamBytes)} total\n" +
                            "App Heap  : ${FileSystemManager.formatBytes(telemetry.appHeapUsedBytes)} used / ${FileSystemManager.formatBytes(telemetry.appHeapMaxBytes)} max"
                    )
                }

                "echo" -> appendOutput(args.joinToString(" "))

                "ls", "dir" -> {
                    val entries = fs.listVirtualDirectory(currentRelDir)
                    if (entries.isEmpty()) {
                        appendOutput("(empty directory)", CorexPalette.Silver)
                    } else {
                        entries.forEach { e ->
                            val marker = if (e.isDirectory) "[DIR]  " else "[FILE] "
                            val size = if (e.isDirectory) "" else " (${FileSystemManager.formatBytes(e.sizeBytes)})"
                            appendOutput(
                                "$marker${e.name}$size",
                                if (e.isDirectory) CorexPalette.ElectricCyan else Color(0xFFE6EDF7)
                            )
                        }
                    }
                }

                "cd" -> {
                    val target = args.firstOrNull().orEmpty()
                    val nextDir = when {
                        target.isEmpty() || target == "~" || target == "/" -> ""
                        target == ".." -> currentRelDir.substringBeforeLast('/', "")
                        else -> if (currentRelDir.isEmpty()) target else "$currentRelDir/$target"
                    }
                    val folder = fs.folderFile(nextDir)
                    if (folder.exists() && folder.isDirectory) {
                        currentRelDir = nextDir
                    } else {
                        appendOutput("cd: no such directory: $target", Color(0xFFF87171))
                    }
                }

                "cat" -> {
                    val fileName = args.firstOrNull()
                    if (fileName.isNullOrBlank()) {
                        appendOutput("Usage: cat <filename>", Color(0xFFFBBF24))
                    } else {
                        val rel = if (currentRelDir.isEmpty()) fileName else "$currentRelDir/$fileName"
                        fs.readVirtualTextFile(rel)
                            .onSuccess { appendOutput(it.ifEmpty { "(empty file)" }) }
                            .onFailure { appendOutput("cat: cannot read '$fileName'", Color(0xFFF87171)) }
                    }
                }

                "mkdir" -> {
                    val dirName = args.firstOrNull()
                    if (dirName.isNullOrBlank()) {
                        appendOutput("Usage: mkdir <folder_name>", Color(0xFFFBBF24))
                    } else {
                        fs.createVirtualFolder(currentRelDir, dirName)
                            .onSuccess { appendOutput("Created folder '${it.name}'", Color(0xFF4ADE80)) }
                            .onFailure { appendOutput(it.localizedMessage ?: "mkdir failed", Color(0xFFF87171)) }
                    }
                }

                "touch" -> {
                    val fileName = args.firstOrNull()
                    if (fileName.isNullOrBlank()) {
                        appendOutput("Usage: touch <file_name>", Color(0xFFFBBF24))
                    } else {
                        runCatching { FileSystemManager.sanitizeFileName(fileName) }
                            .fold(
                                onSuccess = { safeName ->
                                    val rel = if (currentRelDir.isEmpty()) safeName else "$currentRelDir/$safeName"
                                    fs.writeVirtualTextFile(rel, "")
                                        .onSuccess { appendOutput("Created file '${it.name}'", Color(0xFF4ADE80)) }
                                        .onFailure { appendOutput(it.localizedMessage ?: "touch failed", Color(0xFFF87171)) }
                                },
                                onFailure = { appendOutput(it.localizedMessage ?: "Invalid file name", Color(0xFFF87171)) }
                            )
                    }
                }

                "rm" -> {
                    val name = args.firstOrNull()
                    if (name.isNullOrBlank()) {
                        appendOutput("Usage: rm <name>", Color(0xFFFBBF24))
                    } else {
                        val entries = fs.listVirtualDirectory(currentRelDir)
                        val match = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                        if (match == null) {
                            appendOutput("rm: '$name' not found", Color(0xFFF87171))
                        } else {
                            fs.deleteEntry(match, permanentWorkspaceDelete = false)
                                .onSuccess { appendOutput("Moved '${match.name}' to Recycle Bin", Color(0xFF4ADE80)) }
                                .onFailure { appendOutput(it.localizedMessage ?: "rm failed", Color(0xFFF87171)) }
                        }
                    }
                }

                "open" -> {
                    val app = args.joinToString(" ")
                    if (app.isBlank()) {
                        appendOutput("Usage: open <browser|explorer|notepad|calc|settings|taskmgr>", Color(0xFFFBBF24))
                    } else {
                        viewModel.executeRunCommand(app)
                        appendOutput("Launching '$app'...", Color(0xFF4ADE80))
                    }
                }

                else -> appendOutput("Command not found: '$cmd'. Type 'help' for commands.", Color(0xFFF87171))
            }
        }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    LaunchedEffect(isWindowActive) {
        if (!isWindowActive) return@LaunchedEffect
        viewModel.keyboardManager.events.collect { ev ->
            when (ev) {
                is VirtualKeyEvent.Text -> commandInput += ev.value
                VirtualKeyEvent.Backspace -> commandInput = commandInput.dropLast(1)
                VirtualKeyEvent.Enter -> {
                    val toRun = commandInput
                    commandInput = ""
                    executeCommand(toRun)
                }
                VirtualKeyEvent.ArrowUp -> {
                    if (commandHistory.isNotEmpty()) {
                        historyCursor = (historyCursor - 1).coerceAtLeast(0)
                        commandInput = commandHistory[historyCursor]
                    }
                }
                VirtualKeyEvent.ArrowDown -> {
                    if (commandHistory.isNotEmpty()) {
                        historyCursor = (historyCursor + 1).coerceAtMost(commandHistory.size)
                        commandInput = commandHistory.getOrNull(historyCursor).orEmpty()
                    }
                }
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CorexPalette.MidnightBlack)
            .padding(10.dp)
            .testTag("corex_terminal_root")
    ) {
        // Quick command helper bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("help", "ls", "df", "free", "uname", "clear").forEach { quick ->
                Text(
                    text = quick,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = CorexPalette.ElectricCyan,
                    modifier = Modifier
                        .background(CorexPalette.MidnightElevated)
                        .border(1.dp, CorexPalette.MidnightBorder)
                        .clickable { executeCommand(quick) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        HorizontalDivider(color = CorexPalette.MidnightBorder)
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(lines) { line ->
                Text(
                    text = line.text,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = line.color
                )
            }
        }

        HorizontalDivider(color = CorexPalette.MidnightBorder, modifier = Modifier.padding(vertical = 6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = promptPrefix,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CorexPalette.ElectricCyan
            )
            Spacer(modifier = Modifier.width(4.dp))
            BasicTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = CorexPalette.PureWhite
                ),
                cursorBrush = SolidColor(CorexPalette.ElectricCyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    val toRun = commandInput
                    commandInput = ""
                    executeCommand(toRun)
                }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("corex_terminal_input")
            )
            Text(
                text = "RUN",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .background(CorexPalette.CoreBlue)
                    .clickable {
                        val toRun = commandInput
                        commandInput = ""
                        executeCommand(toRun)
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("corex_terminal_run_button")
            )
        }
    }
}
