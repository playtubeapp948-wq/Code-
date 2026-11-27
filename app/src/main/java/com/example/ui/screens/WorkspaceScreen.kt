package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.SyntaxHighlighter
import com.example.model.CodeDiagnostic
import com.example.model.CodeFile
import com.example.model.CodeProject
import com.example.model.DebugSessionState
import com.example.model.DiagnosticSeverity
import com.example.model.EditorSettings
import com.example.model.EditorTab
import com.example.model.GitCommitRecord
import com.example.model.LogLevel
import com.example.model.LogcatEntry
import com.example.model.TerminalLine
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily

enum class WorkspaceToolTab(val label: String) {
    CODE("Code"),
    PREVIEW("Preview"),
    DEBUG("Run / Debug"),
    TERMINAL("Terminal"),
    LOGCAT("Logcat"),
    GIT("Git"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    project: CodeProject?,
    files: List<CodeFile>,
    openTabs: List<EditorTab>,
    activeTabIndex: Int,
    diagnostics: List<CodeDiagnostic>,
    saveStatus: String,
    settings: EditorSettings,
    runOutput: List<String>,
    runElapsedMs: Long?,
    debugSession: DebugSessionState,
    terminalCwd: String,
    terminalLines: List<TerminalLine>,
    logcatEntries: List<LogcatEntry>,
    gitBranch: String,
    commits: List<GitCommitRecord>,
    onSelectFile: (CodeFile) -> Unit,
    onCreateFileOrFolder: (String, Boolean) -> Unit,
    onRenameFileOrFolder: (CodeFile, String) -> Unit,
    onDeleteFileOrFolder: (CodeFile) -> Unit,
    onExportZip: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onCodeChanged: (String) -> Unit,
    onInsertSymbol: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onSaveNow: () -> Unit,
    onFindReplace: (String, String, Boolean, Boolean) -> Unit,
    onToggleBreakpoint: (Int) -> Unit,
    onRunCode: () -> Unit,
    onStartDebug: () -> Unit,
    onStepOver: () -> Unit,
    onContinueDebug: () -> Unit,
    onStopDebug: () -> Unit,
    onExecuteTerminal: (String) -> Unit,
    onClearLogcat: () -> Unit,
    onLog: (LogLevel, String, String) -> Unit,
    onSwitchGitBranch: (String) -> Unit,
    onGitCommit: (String) -> Unit,
    onNavigateToBuild: () -> Unit,
    onNavigateToProjects: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTool by remember { mutableStateOf(WorkspaceToolTab.CODE) }
    var showExplorerSheet by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var showDiagnosticsBar by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var fileToRename by remember { mutableStateOf<CodeFile?>(null) }
    var fileToDelete by remember { mutableStateOf<CodeFile?>(null) }

    if (project == null) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyanNeon, modifier = Modifier.size(52.dp))
                Spacer(Modifier.height(12.dp))
                Text("No Active Project", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Open or create a project from the Projects tab to start coding.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                GradientActionButton(text = "Open Projects", onClick = onNavigateToProjects)
            }
        }
        return
    }

    val activeTab = openTabs.getOrNull(activeTabIndex)

    Column(modifier = modifier.fillMaxSize()) {
        // IDE Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { showExplorerSheet = true },
                    modifier = Modifier.size(48.dp).testTag("toggle_file_explorer_btn"),
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "File Explorer", tint = CyanNeon)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$saveStatus • ${activeTab?.name ?: "${files.count { !it.directory }} files"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (saveStatus == "Saved") EmeraldSuccess else AmberWarning,
                    )
                }
                IconButton(
                    onClick = {
                        onRunCode()
                        selectedTool = WorkspaceToolTab.DEBUG
                    },
                    modifier = Modifier.size(48.dp).testTag("workspace_run_btn"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Run Code", tint = EmeraldSuccess)
                }
                IconButton(
                    onClick = onNavigateToBuild,
                    modifier = Modifier.size(48.dp).testTag("workspace_build_btn"),
                ) {
                    Icon(Icons.Default.Build, contentDescription = "Build APK", tint = CyanNeon)
                }
            }
        }

        // Open Tabs Strip
        if (openTabs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(openTabs) { idx, tab ->
                    val selected = idx == activeTabIndex
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(idx) }
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) CyanNeon.copy(alpha = 0.6f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .testTag("editor_tab_${tab.name}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (tab.isDirty) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(AmberWarning),
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = tab.name,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = if (selected) CyanNeon else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(
                                onClick = { onCloseTab(idx) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close ${tab.name}", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // Main Split Area (Adaptive side-by-side Explorer on wide screens)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 700.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    FileExplorerPane(
                        project = project,
                        files = files,
                        activeFilePath = activeTab?.path,
                        onSelectFile = {
                            onSelectFile(it)
                            selectedTool = WorkspaceToolTab.CODE
                        },
                        onCreateFile = { prefix -> showCreateDialog = false to prefix },
                        onCreateFolder = { prefix -> showCreateDialog = true to prefix },
                        onRename = { fileToRename = it },
                        onDelete = { fileToDelete = it },
                        onExportZip = onExportZip,
                        modifier = Modifier.width(240.dp).fillMaxHeight(),
                    )
                    HorizontalDivider(modifier = Modifier.width(1.dp).fillMaxHeight())
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTool) {
                        WorkspaceToolTab.CODE -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Editor Action Toolbar
                                if (activeTab != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = onUndo, enabled = activeTab.undoStack.isNotEmpty(), modifier = Modifier.size(44.dp).testTag("editor_undo_btn")) {
                                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                                        }
                                        IconButton(onClick = onRedo, enabled = activeTab.redoStack.isNotEmpty(), modifier = Modifier.size(44.dp).testTag("editor_redo_btn")) {
                                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                                        }
                                        IconButton(onClick = onFormat, modifier = Modifier.size(44.dp).testTag("editor_format_btn")) {
                                            Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, contentDescription = "Format Code")
                                        }
                                        IconButton(onClick = { showFindReplace = !showFindReplace }, modifier = Modifier.size(44.dp).testTag("editor_find_replace_btn")) {
                                            Icon(Icons.Default.FindReplace, contentDescription = "Find and Replace")
                                        }
                                        IconButton(onClick = onSaveNow, modifier = Modifier.size(44.dp).testTag("editor_save_btn")) {
                                            Icon(Icons.Default.Save, contentDescription = "Save File")
                                        }
                                        val errCount = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
                                        FilterChip(
                                            selected = showDiagnosticsBar,
                                            onClick = { showDiagnosticsBar = !showDiagnosticsBar },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = if (errCount > 0) CrimsonError else EmeraldSuccess,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            label = { Text("$errCount err") },
                                        )
                                    }
                                }

                                if (showFindReplace && activeTab != null) {
                                    FindAndReplaceBar(
                                        onReplace = onFindReplace,
                                        onClose = { showFindReplace = false },
                                    )
                                }

                                if (showDiagnosticsBar && diagnostics.isNotEmpty()) {
                                    DiagnosticsStrip(diagnostics = diagnostics)
                                }

                                if (activeTab == null) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                            Text("Select a file to edit", style = MaterialTheme.typography.titleMedium)
                                            Spacer(Modifier.height(10.dp))
                                            OutlinedFileQuickList(
                                                files = files.filter { !it.directory }.take(5),
                                                onSelect = onSelectFile,
                                            )
                                        }
                                    }
                                } else {
                                    SyntaxCodeEditor(
                                        tab = activeTab,
                                        settings = settings,
                                        breakpoints = debugSession.breakpoints,
                                        pausedLine = if (debugSession.isActive) debugSession.currentLine else null,
                                        onToggleBreakpoint = onToggleBreakpoint,
                                        onCodeChanged = onCodeChanged,
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                    )
                                    SymbolQuickInsertBar(onInsertSymbol = onInsertSymbol)
                                }
                            }
                        }
                        WorkspaceToolTab.PREVIEW -> AppPreviewPanel(
                            project = project,
                            files = files,
                            activeTab = activeTab,
                            onLog = onLog,
                        )
                        WorkspaceToolTab.DEBUG -> RunAndDebugPanel(
                            runOutput = runOutput,
                            elapsedMs = runElapsedMs,
                            debugSession = debugSession,
                            onRunClick = onRunCode,
                            onStartDebug = onStartDebug,
                            onStepOver = onStepOver,
                            onContinue = onContinueDebug,
                            onStopDebug = onStopDebug,
                        )
                        WorkspaceToolTab.TERMINAL -> TerminalPanel(
                            cwd = terminalCwd,
                            lines = terminalLines,
                            onExecuteCommand = onExecuteTerminal,
                        )
                        WorkspaceToolTab.LOGCAT -> LogcatPanel(
                            entries = logcatEntries,
                            onClear = onClearLogcat,
                        )
                        WorkspaceToolTab.GIT -> GitPanel(
                            currentBranch = gitBranch,
                            openTabs = openTabs,
                            commits = commits,
                            onSwitchBranch = onSwitchGitBranch,
                            onCommit = onGitCommit,
                        )
                    }
                }
            }
        }

        // Bottom Tool Switcher Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WorkspaceToolTab.entries.forEach { tool ->
                    FilterChip(
                        selected = selectedTool == tool,
                        onClick = { selectedTool = tool },
                        label = { Text(tool.label, fontSize = 12.sp) },
                        modifier = Modifier.testTag("tool_tab_${tool.name}"),
                    )
                }
            }
        }
    }

    if (showExplorerSheet) {
        ModalBottomSheet(onDismissRequest = { showExplorerSheet = false }) {
            FileExplorerPane(
                project = project,
                files = files,
                activeFilePath = activeTab?.path,
                onSelectFile = {
                    onSelectFile(it)
                    selectedTool = WorkspaceToolTab.CODE
                    showExplorerSheet = false
                },
                onCreateFile = { prefix -> showCreateDialog = false to prefix },
                onCreateFolder = { prefix -> showCreateDialog = true to prefix },
                onRename = { fileToRename = it },
                onDelete = { fileToDelete = it },
                onExportZip = onExportZip,
                modifier = Modifier.fillMaxWidth().height(460.dp),
            )
        }
    }

    showCreateDialog?.let { (isDir, prefix) ->
        CreateFileOrFolderDialog(
            isDirectory = isDir,
            defaultPrefix = prefix,
            onDismiss = { showCreateDialog = null },
            onCreate = { path ->
                onCreateFileOrFolder(path, isDir)
                showCreateDialog = null
            },
        )
    }

    fileToRename?.let { target ->
        var nextName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Rename ${target.name}") },
            text = {
                OutlinedTextField(
                    value = nextName,
                    onValueChange = { nextName = it },
                    label = { Text("New name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (nextName.isNotBlank()) {
                        onRenameFileOrFolder(target, nextName)
                        fileToRename = null
                    }
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { fileToRename = null }) { Text("Cancel") }
            },
        )
    }

    fileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFileOrFolder(target)
                    fileToDelete = null
                }) { Text("Delete", color = CrimsonError) }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SyntaxCodeEditor(
    tab: EditorTab,
    settings: EditorSettings,
    breakpoints: Set<Int>,
    pausedLine: Int?,
    onToggleBreakpoint: (Int) -> Unit,
    onCodeChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = remember(settings.syntaxTheme) { SyntaxHighlighter.paletteFor(settings.syntaxTheme) }
    val lines = remember(tab.content) { tab.content.lines() }
    val lineCount = lines.size.coerceAtLeast(1)
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    val visualTransformation = remember(tab.language, palette) {
        VisualTransformation { text ->
            TransformedText(
                SyntaxHighlighter.highlight(text.text, tab.language, palette),
                OffsetMapping.Identity,
            )
        }
    }

    Row(
        modifier = modifier
            .background(palette.background)
            .verticalScroll(verticalScroll),
    ) {
        if (settings.showLineNumbers) {
            Column(
                modifier = Modifier
                    .background(palette.gutterBackground)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                for (ln in 1..lineCount) {
                    val hasBp = ln in breakpoints
                    val isPaused = pausedLine == ln
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onToggleBreakpoint(ln) }
                            .background(if (isPaused) CyanNeon.copy(alpha = 0.2f) else Color.Transparent)
                            .padding(vertical = 1.dp),
                    ) {
                        if (hasBp) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonError),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = ln.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = settings.fontSizeSp.sp,
                            lineHeight = (settings.fontSizeSp * 1.45f).sp,
                            color = if (isPaused) CyanNeon else palette.gutterText,
                        )
                    }
                }
            }
        }

        val editorModifier = if (settings.wordWrap) {
            Modifier.weight(1f).padding(10.dp)
        } else {
            Modifier.weight(1f).horizontalScroll(horizontalScroll).padding(10.dp)
        }

        BasicTextField(
            value = tab.content,
            onValueChange = onCodeChanged,
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = settings.fontSizeSp.sp,
                lineHeight = (settings.fontSizeSp * 1.45f).sp,
                color = palette.defaultText,
            ),
            cursorBrush = SolidColor(CyanNeon),
            visualTransformation = visualTransformation,
            modifier = editorModifier.testTag("code_editor_textfield"),
        )
    }
}

@Composable
private fun SymbolQuickInsertBar(onInsertSymbol: (String) -> Unit) {
    val symbols = listOf("{", "}", "(", ")", "[", "]", ";", "=", "\"", "<", ">", "/", "->", "    ")
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            symbols.forEach { sym ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onInsertSymbol(sym) }
                        .padding(horizontal = 2.dp),
                ) {
                    Text(
                        text = if (sym == "    ") "TAB" else sym,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FindAndReplaceBar(
    onReplace: (String, String, Boolean, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var ignoreCase by remember { mutableStateOf(true) }

    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = findText,
                    onValueChange = { findText = it },
                    placeholder = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("find_input"),
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    placeholder = { Text("Replace") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("replace_input"),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close Find")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Checkbox(checked = ignoreCase, onCheckedChange = { ignoreCase = it })
                Text("Ignore Case", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onReplace(findText, replaceText, false, ignoreCase) }) { Text("Replace") }
                Button(onClick = { onReplace(findText, replaceText, true, ignoreCase) }) { Text("Replace All") }
            }
        }
    }
}

@Composable
private fun DiagnosticsStrip(diagnostics: List<CodeDiagnostic>) {
    Surface(
        color = CrimsonError.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            diagnostics.take(4).forEach { d ->
                Text(
                    text = "Ln ${d.line}:${d.column} [${d.severity.name}] ${d.message}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = if (d.severity == DiagnosticSeverity.ERROR) Color(0xFFFCA5A5) else AmberWarning,
                )
            }
        }
    }
}

@Composable
private fun FileExplorerPane(
    project: CodeProject,
    files: List<CodeFile>,
    activeFilePath: String?,
    onSelectFile: (CodeFile) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRename: (CodeFile) -> Unit,
    onDelete: (CodeFile) -> Unit,
    onExportZip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(project.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row {
                IconButton(onClick = { onCreateFile("") }, modifier = Modifier.size(40.dp).testTag("explorer_new_file_btn")) {
                    Icon(Icons.Default.Add, contentDescription = "New File")
                }
                IconButton(onClick = { onCreateFolder("") }, modifier = Modifier.size(40.dp).testTag("explorer_new_folder_btn")) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder")
                }
                IconButton(onClick = onExportZip, modifier = Modifier.size(40.dp).testTag("explorer_export_zip_btn")) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export ZIP")
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(files, key = { it.id }) { file ->
                val depth = file.path.count { it == '/' }
                val isSelected = file.path == activeFilePath
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) CyanNeon.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable {
                            if (!file.directory) onSelectFile(file)
                        }
                        .padding(start = (8 + depth * 12).dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (file.directory) Icons.Default.Folder else Icons.Outlined.Description,
                        contentDescription = null,
                        tint = if (file.directory) AmberWarning else file.languageEnum.badgeColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = file.name,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onRename(file) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { onDelete(file) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun OutlinedFileQuickList(files: List<CodeFile>, onSelect: (CodeFile) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        files.forEach { file ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(file) }
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            ) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LanguageBadgePill(file.languageEnum)
                    Spacer(Modifier.width(10.dp))
                    Text(file.path, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun CreateFileOrFolderDialog(
    isDirectory: Boolean,
    defaultPrefix: String,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf(if (isDirectory) "utils" else "Helper.kt") }
    val extensions = listOf(".kt", ".java", ".xml", ".html", ".css", ".js", ".py", ".cpp")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDirectory) "New Folder" else "New Source File") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isDirectory) "Folder path" else "File path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_file_name_input"),
                )
                if (!isDirectory) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        extensions.forEach { ext ->
                            FilterChip(
                                selected = name.endsWith(ext),
                                onClick = {
                                    val base = name.substringBeforeLast('.')
                                    name = "$base$ext"
                                },
                                label = { Text(ext) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val full = if (defaultPrefix.isEmpty()) name else "$defaultPrefix/$name"
                    if (full.isNotBlank()) onCreate(full)
                },
                modifier = Modifier.testTag("create_file_confirm_btn"),
            ) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
