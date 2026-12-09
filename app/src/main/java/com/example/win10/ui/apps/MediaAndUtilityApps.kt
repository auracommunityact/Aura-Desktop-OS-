package com.example.win10.ui.apps

import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.win10.model.DeviceFileCategory
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSourceKind
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// 5. PHOTOS APP (Real Android Device Photos via MediaStore + Authorized SAF)
@Composable
fun PhotosApp(
    viewModel: Win10DesktopViewModel,
    launchArg: String?,
    onPickAndroidPhoto: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    val fsRevision by viewModel.fileSystemManager.fsRevision.collectAsState()
    var devicePhotos by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var selectedToken by remember(launchArg) { mutableStateOf(launchArg) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }

    fun entryToToken(entry: FileEntry): String = when (entry.sourceKind) {
        FileSourceKind.VIRTUAL_LOCAL -> "virtual:${entry.path}"
        FileSourceKind.ANDROID_SAF, FileSourceKind.MEDIA_STORE -> "saf:${entry.uriString}"
    }

    LaunchedEffect(fsRevision) {
        devicePhotos = viewModel.fileSystemManager.listDeviceCategory(DeviceFileCategory.PICTURES)
        if (selectedToken == null && devicePhotos.isNotEmpty()) {
            selectedToken = entryToToken(devicePhotos.first())
        }
    }

    LaunchedEffect(Unit) {
        viewModel.pointerManager.zoomEvents.collect { factor ->
            zoom = (zoom * factor).coerceIn(0.5f, 3.0f)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF111111))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Photos (${devicePhotos.size})", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.5f) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = winColors.textPrimary)
            }
            Text("${(zoom * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
            IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(3f) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = winColors.textPrimary)
            }
            IconButton(onClick = { rotation = (rotation + 90f) % 360f }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.RotateRight, contentDescription = "Rotate", tint = winColors.textPrimary)
            }
            OutlinedButton(onClick = onPickAndroidPhoto) { Text("Pick Photo") }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val imgMod = Modifier
                .fillMaxSize()
                .graphicsLayer(scaleX = zoom, scaleY = zoom, rotationZ = rotation)
            val current = selectedToken
            when {
                current == null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text("No device photos loaded yet.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Text(
                            "Use Pick Photo (Android Photo Picker) or authorize your Pictures / DCIM folder via SAF in COREX File Explorer.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.LightGray
                        )
                    }
                }
                current.startsWith("virtual:") -> {
                    val f = viewModel.fileSystemManager.folderFile(current.removePrefix("virtual:"))
                    AsyncImage(model = f, contentDescription = f.name, contentScale = ContentScale.Fit, modifier = imgMod)
                }
                current.startsWith("saf:") -> {
                    AsyncImage(model = current.removePrefix("saf:"), contentDescription = "Device photo", contentScale = ContentScale.Fit, modifier = imgMod)
                }
            }
        }

        // Real Device Photo Filmstrip
        if (devicePhotos.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(winColors.windowSurface)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(devicePhotos, key = { it.id }) { img ->
                    val token = entryToToken(img)
                    PhotoStripChip(img.name, selectedToken == token) {
                        selectedToken = token; zoom = 1f; rotation = 0f
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoStripChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = Modifier
            .background(if (selected) winColors.accent else winColors.windowSurfaceAlt)
            .border(1.dp, winColors.divider)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else winColors.textPrimary)
    }
}

// 6. MEDIA PLAYER (real Android MediaPlayer for local Music / Videos / SAF audio)
@Composable
fun MediaPlayerApp(
    viewModel: Win10DesktopViewModel,
    launchArg: String?,
    onPickMediaFile: () -> Unit
) {
    val context = LocalContext.current
    val winColors = LocalWin10Colors.current
    val fsRevision by viewModel.fileSystemManager.fsRevision.collectAsState()
    var libraryFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var activeLabel by remember { mutableStateOf("No media selected") }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { player.stop() }
            runCatching { player.release() }
        }
    }

    fun playSource(arg: String) {
        errorMsg = null
        try {
            player.reset()
            when {
                arg.startsWith("virtual:") -> {
                    val f: File = viewModel.fileSystemManager.folderFile(arg.removePrefix("virtual:"))
                    activeLabel = f.name
                    player.setDataSource(f.absolutePath)
                }
                arg.startsWith("saf:") -> {
                    val uri = Uri.parse(arg.removePrefix("saf:"))
                    activeLabel = uri.lastPathSegment ?: "Android Media"
                    player.setDataSource(context, uri)
                }
                else -> return
            }
            player.prepare()
            durationMs = player.duration.coerceAtLeast(1)
            player.start()
            isPlaying = true
        } catch (e: Exception) {
            isPlaying = false
            errorMsg = "Playback error: ${e.localizedMessage ?: "Unsupported media format"}"
        }
    }

    LaunchedEffect(launchArg) {
        if (!launchArg.isNullOrBlank()) playSource(launchArg)
    }

    LaunchedEffect(fsRevision) {
        val music = viewModel.fileSystemManager.listDeviceCategory(DeviceFileCategory.MUSIC)
        val videos = viewModel.fileSystemManager.listDeviceCategory(DeviceFileCategory.VIDEOS)
        libraryFiles = (music + videos).filter { !it.isDirectory }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            runCatching {
                positionMs = player.currentPosition
                if (!player.isPlaying) isPlaying = false
            }
            delay(400L)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Media Player", style = MaterialTheme.typography.titleLarge, color = winColors.textPrimary)
                Text(activeLabel, style = MaterialTheme.typography.bodySmall, color = winColors.accentLight)
            }
            OutlinedButton(onClick = onPickMediaFile) { Text("Import Media File") }
        }

        if (errorMsg != null) {
            Text(errorMsg!!, color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
        }

        Slider(
            value = if (durationMs > 0) positionMs.toFloat() else 0f,
            onValueChange = { pos ->
                positionMs = pos.toInt()
                runCatching { player.seekTo(positionMs) }
            },
            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                if (isPlaying) {
                    runCatching { player.pause() }; isPlaying = false
                } else {
                    runCatching { player.start(); isPlaying = player.isPlaying }
                }
            }) {
                Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play/Pause")
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isPlaying) "Pause" else "Play")
            }
            OutlinedButton(onClick = {
                runCatching { player.pause(); player.seekTo(0) }
                positionMs = 0; isPlaying = false
            }) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Stop")
            }
        }

        HorizontalDivider(color = winColors.divider)
        Text("Device Music & Videos (${libraryFiles.size})", style = MaterialTheme.typography.labelLarge, color = winColors.textSecondary)
        if (libraryFiles.isEmpty()) {
            Text("Authorize your Music or Movies folder via SAF in COREX File Explorer or pick a media file to play it here.", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(libraryFiles, key = { it.id }) { item ->
                    val token = when (item.sourceKind) {
                        FileSourceKind.VIRTUAL_LOCAL -> "virtual:${item.path}"
                        FileSourceKind.ANDROID_SAF, FileSourceKind.MEDIA_STORE -> "saf:${item.uriString}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(winColors.windowSurface)
                            .clickable { playSource(token) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(item.name, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                        Text("Play", style = MaterialTheme.typography.labelSmall, color = winColors.accentLight)
                    }
                }
            }
        }
    }
}

// 7. CLOCK APP (World Clock, Live Stopwatch, Countdown Timer)
@Composable
fun ClockApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    var tab by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Stopwatch state
    var swRunning by remember { mutableStateOf(false) }
    var swElapsedMs by remember { mutableLongStateOf(0L) }

    // Timer state
    var timerSec by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    LaunchedEffect(swRunning) {
        while (swRunning) {
            delay(100L)
            swElapsedMs += 100L
        }
    }
    LaunchedEffect(timerRunning) {
        while (timerRunning && timerSec > 0) {
            delay(1000L)
            timerSec--
            if (timerSec == 0) {
                timerRunning = false
                viewModel.notificationManager.pushNotification(
                    com.example.win10.model.Win10AppId.CLOCK,
                    "Timer Finished",
                    "Your Aura Desktop OS countdown timer reached 00:00."
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("World Clock", "Stopwatch", "Timer").forEachIndexed { i, title ->
                Box(
                    modifier = Modifier
                        .background(if (tab == i) winColors.accent else winColors.windowSurfaceAlt)
                        .clickable { tab = i }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.labelLarge, color = if (tab == i) Color.White else winColors.textPrimary)
                }
            }
        }
        HorizontalDivider(color = winColors.divider)

        when (tab) {
            0 -> {
                val localFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(nowMs))
                Text("Local Time", style = MaterialTheme.typography.labelLarge, color = winColors.textSecondary)
                Text(localFmt, style = MaterialTheme.typography.displayLarge, color = winColors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                listOf("UTC" to "UTC", "New York" to "America/New_York", "London" to "Europe/London", "Mumbai (IST)" to "Asia/Kolkata", "Tokyo" to "Asia/Tokyo").forEach { (city, tz) ->
                    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone(tz) }
                    Row(
                        modifier = Modifier.fillMaxWidth().background(winColors.windowSurface).padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(city, style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                        Text(fmt.format(Date(nowMs)), style = MaterialTheme.typography.titleMedium, color = winColors.accentLight)
                    }
                }
            }
            1 -> {
                val secs = (swElapsedMs / 1000) % 60
                val mins = (swElapsedMs / 60_000)
                val tenths = (swElapsedMs % 1000) / 100
                Text(String.format("%02d:%02d.%d", mins, secs, tenths), style = MaterialTheme.typography.displayLarge, color = winColors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { swRunning = !swRunning }) { Text(if (swRunning) "Pause" else "Start") }
                    OutlinedButton(onClick = { swRunning = false; swElapsedMs = 0L }) { Text("Reset") }
                }
            }
            2 -> {
                val mins = timerSec / 60
                val secs = timerSec % 60
                Text(String.format("%02d:%02d", mins, secs), style = MaterialTheme.typography.displayLarge, color = winColors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { timerSec += 30 }) { Text("+30s") }
                    OutlinedButton(onClick = { timerSec += 60 }) { Text("+1m") }
                    Button(onClick = { if (timerSec > 0) timerRunning = !timerRunning }) { Text(if (timerRunning) "Pause" else "Start") }
                    OutlinedButton(onClick = { timerRunning = false; timerSec = 60 }) { Text("Reset") }
                }
            }
        }
    }
}

// 8. CALENDAR APP (interactive month grid + persisted events)
@Composable
fun CalendarApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    val events by viewModel.calendarEvents.collectAsState()
    val cal = remember { Calendar.getInstance() }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    var selectedDay by remember { mutableIntStateOf(cal.get(Calendar.DAY_OF_MONTH)) }
    var newEventTitle by remember { mutableStateOf("") }
    var newEventTime by remember { mutableStateOf("10:00") }

    val selectedIso = String.format("%04d-%02d-%02d", year, month, selectedDay)
    val dayEvents = events.filter { it.dateIso == selectedIso }

    Row(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(modifier = Modifier.weight(1.2f)) {
            Text(
                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time),
                style = MaterialTheme.typography.headlineMedium,
                color = winColors.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            (1..daysInMonth).chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { d ->
                        val iso = String.format("%04d-%02d-%02d", year, month, d)
                        val hasEvents = events.any { it.dateIso == iso }
                        val sel = d == selectedDay
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .background(if (sel) winColors.accent else winColors.windowSurface)
                                .border(1.dp, winColors.divider)
                                .clickable { selectedDay = d }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(d.toString(), style = MaterialTheme.typography.bodySmall, color = if (sel) Color.White else winColors.textPrimary, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            if (hasEvents) {
                                Box(modifier = Modifier.size(5.dp).background(if (sel) Color.White else winColors.accentLight))
                            }
                        }
                    }
                    repeat(7 - week.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Events on $selectedIso", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
            OutlinedTextField(value = newEventTitle, onValueChange = { newEventTitle = it }, label = { Text("Event title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newEventTime, onValueChange = { newEventTime = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (newEventTitle.isNotBlank()) {
                        viewModel.addCalendarEvent(selectedIso, newEventTitle, newEventTime)
                        newEventTitle = ""
                    }
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add event")
                }
            }
            HorizontalDivider(color = winColors.divider)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(dayEvents, key = { it.id }) { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(winColors.windowSurface).padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(ev.title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                            Text(ev.timeLabel, style = MaterialTheme.typography.labelSmall, color = winColors.accentLight)
                        }
                        IconButton(onClick = { viewModel.removeCalendarEvent(ev.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete event", tint = winColors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
