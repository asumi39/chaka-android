package xyz.asumi.chaka.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.ByteFormat
import xyz.asumi.chaka.protocol.LogEntry
import xyz.asumi.chaka.protocol.LogsResult
import xyz.asumi.chaka.protocol.RuntimeStats
import xyz.asumi.chaka.state.AppUiState
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType

private const val MAX_DISPLAY_ENTRIES = 1500
private val LEVEL_FILTERS = listOf("all", "debug", "info", "warn", "error")
private val SOURCE_FILTERS = listOf("all", "core", "mihomo", "helper", "sub", "tailscale", "sysproxy", "updater", "ipc", "client")
private val CORE_LEVELS = listOf("warn", "info", "debug", "error")

@Composable
fun DebugConsoleSheet(
    uiState: AppUiState,
    onSnapshotClientLogs: () -> List<LogEntry>,
    onTailLogs: suspend (Long, Int) -> LogsResult?,
    onClearAllLogs: suspend () -> Unit,
    onSetCoreLogLevel: suspend (String) -> String?,
    onResetCoreLogLevel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val l10n = uiState.l10n
    val listState = rememberLazyListState()

    val coreEntries = remember { mutableStateListOf<LogEntry>() }
    val seenKeys = remember { HashSet<String>() }
    var mergedEntries by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
    var lastCoreSeq by remember { mutableLongStateOf(0L) }
    var stats by remember { mutableStateOf<RuntimeStats?>(null) }
    var coreOffline by remember { mutableStateOf(false) }

    var isLive by remember { mutableStateOf(true) }
    var selectedLevel by remember { mutableStateOf("all") }
    var selectedSource by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var coreLevel by remember { mutableStateOf("warn") }
    var didElevateCoreLevel by remember { mutableStateOf(false) }
    var copiedFlash by remember { mutableStateOf(false) }

    // Restore mobile default "warn" core level on close so idle overhead remains minimal.
    DisposableEffect(Unit) {
        onDispose {
            if (didElevateCoreLevel) {
                onResetCoreLogLevel()
            }
        }
    }

    LaunchedEffect(isLive) {
        while (isLive) {
            val localSnap = onSnapshotClientLogs()
            val res = onTailLogs(lastCoreSeq, 200)
            if (res != null) {
                coreOffline = false
                stats = res.stats
                if (res.logLevel.isNotBlank()) {
                    coreLevel = res.logLevel.lowercase()
                }
                if (res.nextSeq > lastCoreSeq) {
                    lastCoreSeq = res.nextSeq
                }
                for (entry in res.entries) {
                    val key = "${entry.source}-${entry.seq}-${entry.time}"
                    if (seenKeys.add(key)) {
                        coreEntries.add(entry)
                    }
                }
                if (coreEntries.size > MAX_DISPLAY_ENTRIES) {
                    val drop = coreEntries.size - MAX_DISPLAY_ENTRIES
                    repeat(drop) {
                        val old = coreEntries.removeAt(0)
                        seenKeys.remove("${old.source}-${old.seq}-${old.time}")
                    }
                }
            } else {
                coreOffline = true
            }

            val combined = ArrayList<LogEntry>(coreEntries.size + localSnap.size)
            combined.addAll(coreEntries)
            combined.addAll(localSnap)
            combined.sortWith(compareBy<LogEntry> { it.time }.thenBy { it.seq })
            mergedEntries = if (combined.size > MAX_DISPLAY_ENTRIES) {
                combined.subList(combined.size - MAX_DISPLAY_ENTRIES, combined.size).toList()
            } else {
                combined
            }
            delay(1000L)
        }
    }

    val filtered = remember(mergedEntries, selectedLevel, selectedSource, searchQuery) {
        val q = searchQuery.trim().lowercase()
        mergedEntries.filter { entry ->
            if (selectedLevel != "all" && !entry.level.equals(selectedLevel, ignoreCase = true)) {
                return@filter false
            }
            if (selectedSource != "all" && !entry.source.equals(selectedSource, ignoreCase = true)) {
                return@filter false
            }
            if (q.isNotEmpty()) {
                val hay = "${entry.source} ${entry.level} ${entry.message}".lowercase()
                if (!hay.contains(q)) return@filter false
            }
            true
        }
    }

    LaunchedEffect(filtered.size, isLive) {
        if (isLive && filtered.isNotEmpty()) {
            listState.scrollToItem(filtered.lastIndex)
        }
    }

    LaunchedEffect(copiedFlash) {
        if (copiedFlash) {
            delay(1500L)
            copiedFlash = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ChakaTheme.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(l10n.text(L10nKey.DebugConsoleTitle), style = ChakaType.Headline)
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isLive) ChakaTheme.PositiveSoft else ChakaTheme.WarningSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (isLive) l10n.text(L10nKey.DebugLive) else l10n.text(L10nKey.DebugPaused),
                        color = if (isLive) ChakaTheme.Positive else ChakaTheme.Warning,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { isLive = !isLive },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = if (isLive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isLive) l10n.text(L10nKey.DebugPause) else l10n.text(L10nKey.DebugResume),
                        tint = ChakaTheme.Porcelain,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = {
                        val payload = buildString {
                            appendLine("Chaka Android v${uiState.appVersion} Debug Log")
                            stats?.let { s ->
                                appendLine(
                                    "core=v${s.coreVersion} os=${s.goos}/${s.goarch} up=${s.uptimeSeconds}s " +
                                        "heap=${ByteFormat.human(s.heapAllocBytes)}/${ByteFormat.human(s.heapSysBytes)} " +
                                        "gc=${s.numGC} gr=${s.goroutines} conn=${s.connections} " +
                                        "upBytes=${s.uploadBytes} downBytes=${s.downloadBytes}",
                                )
                            }
                            for (e in filtered) {
                                appendLine("${e.time} [${e.level.uppercase()}] [${e.source}] ${e.message}")
                            }
                        }
                        AndroidPlatform.copyToClipboard(context, "Chaka Logs", payload)
                        copiedFlash = true
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = l10n.text(L10nKey.DebugCopyLogs),
                        tint = if (copiedFlash) ChakaTheme.Positive else ChakaTheme.Muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(
                    onClick = {
                        coreEntries.clear()
                        seenKeys.clear()
                        mergedEntries = emptyList()
                        scope.launch { onClearAllLogs() }
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = l10n.text(L10nKey.DebugClear),
                        tint = ChakaTheme.Danger,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = l10n.text(L10nKey.Done),
                        tint = ChakaTheme.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Runtime stats strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ChakaTheme.RadiusControl))
                    .background(ChakaTheme.Surface)
                    .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusControl))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                val statsLine = stats?.let { s ->
                    "Core v${s.coreVersion} | Up ${formatUptime(s.uptimeSeconds)} | " +
                        "Heap ${ByteFormat.human(s.heapAllocBytes)}/${ByteFormat.human(s.heapSysBytes)} | " +
                        "GC ${s.numGC} | GR ${s.goroutines} | Conn ${s.connections} | " +
                        "↑${ByteFormat.human(s.uploadBytes)} ↓${ByteFormat.human(s.downloadBytes)}"
                } ?: if (coreOffline) l10n.text(L10nKey.Offline) else "—"
                Text(
                    text = statsLine,
                    color = ChakaTheme.Muted,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 14.sp,
                )
            }

            // Level chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LEVEL_FILTERS.forEach { lvl ->
                    val active = selectedLevel == lvl
                    FilterChipPill(
                        label = if (lvl == "all") l10n.text(L10nKey.DebugAllLevels) else lvl.uppercase(),
                        active = active,
                        onClick = { selectedLevel = lvl },
                    )
                }
            }

            // Source chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SOURCE_FILTERS.forEach { src ->
                    val active = selectedSource == src
                    FilterChipPill(
                        label = if (src == "all") l10n.text(L10nKey.DebugAllSources) else src,
                        active = active,
                        onClick = { selectedSource = src },
                    )
                }
            }

            // Search + Core level selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(l10n.text(L10nKey.DebugSearchPlaceholder), fontSize = 12.sp, color = ChakaTheme.Faint)
                    },
                    singleLine = true,
                    textStyle = ChakaType.Mono.copy(fontSize = 12.sp, color = ChakaTheme.Porcelain),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChakaTheme.Cobalt,
                        unfocusedBorderColor = ChakaTheme.Hairline,
                        focusedContainerColor = ChakaTheme.Surface,
                        unfocusedContainerColor = ChakaTheme.Surface,
                        cursorColor = ChakaTheme.CobaltBright,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = l10n.text(L10nKey.DebugLogLevel),
                    color = ChakaTheme.Faint,
                    fontSize = 11.sp,
                )
                CORE_LEVELS.forEach { lvl ->
                    FilterChipPill(
                        label = lvl.uppercase(),
                        active = coreLevel == lvl,
                        activeColor = ChakaTheme.Glacier,
                        onClick = {
                            if (lvl != "warn") {
                                didElevateCoreLevel = true
                            }
                            scope.launch {
                                val applied = onSetCoreLogLevel(lvl)
                                if (applied != null) coreLevel = applied.lowercase()
                            }
                        },
                    )
                }
            }

            // Log stream viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(ChakaTheme.RadiusControl))
                    .background(Color(0xFF0A0F1A))
                    .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusControl)),
            ) {
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(l10n.text(L10nKey.DebugNoLogs), style = ChakaType.Caption)
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        items(filtered, key = { "${it.source}-${it.seq}-${it.time}" }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "${shortTime(entry.time)} ",
                                    color = ChakaTheme.Faint,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = "[${entry.level.uppercase()}] ",
                                    color = levelColor(entry.level),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = "[${entry.source}] ",
                                    color = ChakaTheme.Glacier,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = entry.message,
                                    color = ChakaTheme.Porcelain,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 14.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(color = ChakaTheme.Hairline.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    active: Boolean,
    activeColor: Color = ChakaTheme.CobaltBright,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.18f) else ChakaTheme.Surface)
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.55f) else ChakaTheme.Hairline,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = if (active) ChakaTheme.Porcelain else ChakaTheme.Muted,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun levelColor(level: String): Color = when (level.lowercase()) {
    "error" -> ChakaTheme.Danger
    "warn" -> ChakaTheme.Warning
    "debug" -> ChakaTheme.Faint
    else -> ChakaTheme.Positive
}

private fun shortTime(iso: String): String {
    val idx = iso.indexOf('T')
    if (idx >= 0 && idx + 1 < iso.length) {
        val rest = iso.substring(idx + 1).removeSuffix("Z")
        return if (rest.length > 12) rest.take(12) else rest
    }
    return if (iso.length > 12) iso.take(12) else iso
}

private fun formatUptime(secs: Long): String {
    val s = secs.coerceAtLeast(0L)
    if (s < 60L) return "${s}s"
    if (s < 3600L) return "${s / 60L}m${s % 60L}s"
    return "${s / 3600L}h${(s % 3600L) / 60L}m"
}
