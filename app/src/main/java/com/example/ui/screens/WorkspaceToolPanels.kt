package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Commit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CodeFile
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.DebugSessionState
import com.example.model.EditorTab
import com.example.model.GitCommitRecord
import com.example.model.LogLevel
import com.example.model.LogcatEntry
import com.example.model.TerminalLine
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AppPreviewPanel(
    project: CodeProject?,
    files: List<CodeFile>,
    activeTab: EditorTab?,
    onLog: (LogLevel, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var deviceMode by remember { mutableStateOf("Phone") }
    var refreshKey by remember { mutableIntStateOf(0) }
    var isFullScreen by remember { mutableStateOf(false) }

    val htmlFile = files.firstOrNull { !it.directory && it.name.endsWith(".html", true) }
    val isWebProject = project?.languageEnum in listOf(CodeLanguage.HTML, CodeLanguage.CSS, CodeLanguage.JAVASCRIPT) ||
        activeTab?.language == CodeLanguage.HTML ||
        htmlFile != null

    val previewContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060913))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val frameWidth = if (deviceMode == "Phone") 320.dp else 540.dp
            Surface(
                modifier = Modifier
                    .widthIn(max = frameWidth)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .border(2.dp, CyanNeon.copy(alpha = 0.55f), RoundedCornerShape(26.dp)),
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF0D1326),
            ) {
                if (isWebProject) {
                    val cssContent = files.firstOrNull { it.name.endsWith(".css", true) }?.content.orEmpty()
                    val jsContent = files.firstOrNull { it.name.endsWith(".js", true) }?.content.orEmpty()
                    val rawHtml = (activeTab?.takeIf { it.language == CodeLanguage.HTML }?.content ?: htmlFile?.content)
                        ?: "<html><body><h2>${project?.name ?: "Web Preview"}</h2></body></html>"
                    val inlinedHtml = remember(rawHtml, cssContent, jsContent, refreshKey) {
                        rawHtml
                            .replace(Regex("""<link[^>]*href=["']styles\.css["'][^>]*>"""), "<style>$cssContent</style>")
                            .replace(Regex("""<script[^>]*src=["']app\.js["'][^>]*></script>"""), "<script>$jsContent</script>")
                    }
                    WebLivePreview(html = inlinedHtml, refreshKey = refreshKey, onLog = onLog)
                } else {
                    AndroidUiLivePreview(
                        projectName = project?.name ?: "MyApp",
                        files = files,
                        activeTab = activeTab,
                    )
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = deviceMode == "Phone",
                    onClick = { deviceMode = "Phone" },
                    label = { Text("Phone") },
                )
                FilterChip(
                    selected = deviceMode == "Tablet",
                    onClick = { deviceMode = "Tablet" },
                    label = { Text("Tablet") },
                )
            }
            Row {
                IconButton(onClick = { refreshKey++ }, modifier = Modifier.size(48.dp).testTag("preview_refresh_btn")) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Preview")
                }
                IconButton(onClick = { isFullScreen = true }, modifier = Modifier.size(48.dp).testTag("preview_fullscreen_btn")) {
                    Icon(Icons.Default.Fullscreen, contentDescription = "Full Screen Preview")
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            previewContent()
        }
    }

    if (isFullScreen) {
        Dialog(
            onDismissRequest = { isFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF060913)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Full Screen App Preview", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        IconButton(onClick = { isFullScreen = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close Full Screen", tint = Color.White)
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        previewContent()
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebLivePreview(
    html: String,
    refreshKey: Int,
    onLog: (LogLevel, String, String) -> Unit,
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        consoleMessage?.let {
                            onLog(LogLevel.DEBUG, "WebView", "${it.message()} (line ${it.lineNumber()})")
                        }
                        return true
                    }
                }
            }
        },
        update = { webView ->
            webView.tag = refreshKey
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun AndroidUiLivePreview(
    projectName: String,
    files: List<CodeFile>,
    activeTab: EditorTab?,
) {
    val xmlSource = activeTab?.takeIf { it.language == CodeLanguage.XML }?.content
        ?: files.firstOrNull { it.name.endsWith(".xml", true) && !it.name.equals("AndroidManifest.xml", true) && !it.name.equals("strings.xml", true) }?.content
        ?: ""
    val ktSource = activeTab?.takeIf { it.language == CodeLanguage.KOTLIN }?.content
        ?: files.firstOrNull { it.name.endsWith(".kt", true) }?.content
        ?: ""

    val extractedWidgets = remember(xmlSource, ktSource) {
        val list = mutableListOf<Pair<String, String>>()
        // Parse XML widgets
        Regex("""<(TextView|Button|EditText)[^>]*android:(?:text|hint)="([^"]+)"[^>]*>""").findAll(xmlSource).forEach { m ->
            list += m.groupValues[1] to m.groupValues[2]
        }
        // Parse Compose widgets
        if (list.isEmpty()) {
            Regex("""(Text|Button)\s*\(\s*"([^"]+)"\s*\)""").findAll(ktSource).forEach { m ->
                list += m.groupValues[1] to m.groupValues[2]
            }
        }
        list
    }

    var previewInput by remember { mutableStateOf("") }
    var tapCount by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CodeSpaceHexLogo(size = 56.dp)
        Text(projectName, style = MaterialTheme.typography.titleLarge, color = Color.White)
        if (extractedWidgets.isEmpty()) {
            Text(
                "Edit XML layout or Compose Text()/Button() widgets to see live UI updates here.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8),
            )
        } else {
            extractedWidgets.forEach { (kind, label) ->
                when (kind) {
                    "TextView", "Text" -> Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE2E8F0),
                    )
                    "EditText" -> OutlinedTextField(
                        value = previewInput,
                        onValueChange = { previewInput = it },
                        label = { Text(label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    "Button" -> GradientActionButton(
                        text = if (tapCount > 0) "$label ($tapCount)" else label,
                        onClick = { tapCount++ },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun RunAndDebugPanel(
    runOutput: List<String>,
    elapsedMs: Long?,
    debugSession: DebugSessionState,
    onRunClick: () -> Unit,
    onStartDebug: () -> Unit,
    onStepOver: () -> Unit,
    onContinue: () -> Unit,
    onStopDebug: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onRunClick,
                modifier = Modifier.testTag("panel_run_code_button"),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run")
            }
            if (!debugSession.isActive) {
                OutlinedButton(
                    onClick = onStartDebug,
                    modifier = Modifier.testTag("panel_start_debug_button"),
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Debug")
                }
            } else {
                OutlinedButton(onClick = onStepOver, modifier = Modifier.testTag("debug_step_over_btn")) {
                    Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Step")
                }
                OutlinedButton(onClick = onContinue, modifier = Modifier.testTag("debug_continue_btn")) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Resume")
                }
                OutlinedButton(onClick = onStopDebug, modifier = Modifier.testTag("debug_stop_btn")) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Stop")
                }
            }
            if (elapsedMs != null) {
                Surface(color = EmeraldSuccess.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "${elapsedMs}ms",
                        color = EmeraldSuccess,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        if (debugSession.isActive) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, CyanNeon.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Paused at Line ${debugSession.currentLine} • Breakpoints: ${debugSession.breakpoints.sorted().joinToString().ifBlank { "None" }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanNeon,
                    )
                    Text("Variables:", style = MaterialTheme.typography.labelMedium)
                    if (debugSession.variables.isEmpty()) {
                        Text("(no variables assigned yet)", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    } else {
                        debugSession.variables.forEach { (k, v) ->
                            Text(
                                "$k = $v",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        Surface(
            color = Color(0xFF060911),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            val linesToShow = if (debugSession.isActive) debugSession.outputLines else runOutput
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (linesToShow.isEmpty()) {
                    item {
                        Text(
                            "Tap Run or Debug to execute Kotlin, Java, Python, JS, or C++ code.",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFF64748B),
                        )
                    }
                } else {
                    items(linesToShow) { line ->
                        Text(
                            text = line,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = if (line.startsWith("Error:")) Color(0xFFFCA5A5) else Color(0xFFE2E8F0),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TerminalPanel(
    cwd: String,
    lines: List<TerminalLine>,
    onExecuteCommand: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by remember { mutableStateOf("") }
    val quickCommands = listOf("ls", "run", "git status", "./gradlew assembleDebug", "help", "clear")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF05070D))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            quickCommands.forEach { cmd ->
                FilterChip(
                    selected = false,
                    onClick = { onExecuteCommand(cmd) },
                    label = { Text(cmd, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(lines) { item ->
                Text(
                    text = item.text,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = when {
                        item.isError -> Color(0xFFF87171)
                        item.isCommand -> CyanNeon
                        item.text.contains("SUCCESS") -> EmeraldSuccess
                        else -> Color(0xFFD1D5DB)
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (cwd.isEmpty()) "$ " else "$cwd $ ",
                fontFamily = JetBrainsMonoFontFamily,
                color = EmeraldSuccess,
                fontWeight = FontWeight.Bold,
            )
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Enter command…") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("terminal_command_input"),
            )
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = {
                    val cmd = input
                    input = ""
                    onExecuteCommand(cmd)
                },
                modifier = Modifier.testTag("terminal_execute_button"),
            ) {
                Text("Run")
            }
        }
    }
}

@Composable
fun LogcatPanel(
    entries: List<LogcatEntry>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterLevel by remember { mutableStateOf<LogLevel?>(null) }
    var search by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06080F))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter tag or log…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Clear Logcat", tint = Color(0xFF94A3B8))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(selected = filterLevel == null, onClick = { filterLevel = null }, label = { Text("ALL") })
            LogLevel.entries.forEach { lvl ->
                FilterChip(
                    selected = filterLevel == lvl,
                    onClick = { filterLevel = if (filterLevel == lvl) null else lvl },
                    label = { Text(lvl.name) },
                )
            }
        }
        val filtered = entries.filter { e ->
            (filterLevel == null || e.level == filterLevel) &&
                (search.isBlank() || e.tag.contains(search, true) || e.message.contains(search, true))
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(filtered.reversed(), key = { it.id }) { e ->
                Text(
                    text = "${e.timestamp} ${e.level.tag}/${e.tag}: ${e.message}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = e.level.color,
                )
            }
        }
    }
}

@Composable
fun GitPanel(
    currentBranch: String,
    openTabs: List<EditorTab>,
    commits: List<GitCommitRecord>,
    onSwitchBranch: (String) -> Unit,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var commitMessage by remember { mutableStateOf("") }
    var showBranchDialog by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf(currentBranch) }
    val modifiedTabs = openTabs.filter { it.isDirty }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(color = ElectricViolet.copy(alpha = 0.2f), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "branch: $currentBranch",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = CyanNeon,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                OutlinedButton(onClick = { showBranchDialog = true }) {
                    Text("Switch Branch")
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stage & Commit (${modifiedTabs.size} modified open file(s))", style = MaterialTheme.typography.titleMedium)
                    modifiedTabs.forEach { tab ->
                        Text(
                            "M  ${tab.path}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFFBBF24),
                        )
                    }
                    OutlinedTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        placeholder = { Text("Commit message (e.g. feat: add login UI)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("git_commit_message_input"),
                    )
                    Button(
                        onClick = {
                            if (commitMessage.isNotBlank()) {
                                onCommit(commitMessage)
                                commitMessage = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("git_commit_button"),
                    ) {
                        Icon(Icons.Outlined.Commit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Commit Changes")
                    }
                }
            }
        }

        item {
            Text("Commit History (${commits.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(commits, key = { it.id }) { commit ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(commit.message, style = MaterialTheme.typography.labelLarge)
                        Text(
                            commit.branch,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = CyanNeon,
                        )
                    }
                    if (!commit.summary.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            commit.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showBranchDialog) {
        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text("Switch / Create Branch") },
            text = {
                OutlinedTextField(
                    value = newBranchName,
                    onValueChange = { newBranchName = it },
                    label = { Text("Branch name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSwitchBranch(newBranchName)
                    showBranchDialog = false
                }) { Text("Switch") }
            },
            dismissButton = {
                TextButton(onClick = { showBranchDialog = false }) { Text("Cancel") }
            },
        )
    }
}
