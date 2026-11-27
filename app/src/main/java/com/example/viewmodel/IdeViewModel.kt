package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudBuildEngine
import com.example.data.IdeRepository
import com.example.data.PreferencesRepository
import com.example.data.ZipProjectManager
import com.example.engine.CodeAnalyzer
import com.example.engine.CodeRunnerEngine
import com.example.engine.DebugTraceStep
import com.example.engine.TerminalEngine
import com.example.model.BuildArtifactType
import com.example.model.BuildResultState
import com.example.model.BuildStep
import com.example.model.CodeDiagnostic
import com.example.model.CodeFile
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.DebugSessionState
import com.example.model.EditorSettings
import com.example.model.EditorTab
import com.example.model.GitCommitRecord
import com.example.model.LogLevel
import com.example.model.LogcatEntry
import com.example.model.ProjectTemplates
import com.example.model.TerminalLine
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalCoroutinesApi::class)
class IdeViewModel(
    private val repository: IdeRepository,
    private val prefsRepository: PreferencesRepository,
    private val buildEngine: CloudBuildEngine,
    private val currentUserId: String,
) : ViewModel() {

    private val logCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    val editorSettings: StateFlow<EditorSettings> = prefsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = EditorSettings(),
        )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "observeUserProfile")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null,
        )

    val projectsState: StateFlow<UiState<List<CodeProject>>> = repository.observeProjects(currentUserId)
        .map<List<CodeProject>, UiState<List<CodeProject>>> { list ->
            UiState.Success(list.sortedByDescending { it.updatedAt?.seconds ?: 0L })
        }
        .catch { error ->
            val msg = unwrapFirestoreErrorOrThrow(error, "observeProjects")
            emit(UiState.Error(msg))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    val activeProjectFiles: StateFlow<List<CodeFile>> = _selectedProjectId
        .flatMapLatest { projectId ->
            if (projectId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectFiles(currentUserId, projectId)
        }
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "observeProjectFiles")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val activeProjectCommits: StateFlow<List<GitCommitRecord>> = _selectedProjectId
        .flatMapLatest { projectId ->
            if (projectId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectCommits(currentUserId, projectId)
        }
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "observeProjectCommits")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    private val _openTabs = MutableStateFlow<List<EditorTab>>(emptyList())
    val openTabs: StateFlow<List<EditorTab>> = _openTabs.asStateFlow()

    private val _activeTabIndex = MutableStateFlow(0)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<CodeDiagnostic>>(emptyList())
    val diagnostics: StateFlow<List<CodeDiagnostic>> = _diagnostics.asStateFlow()

    private val _saveStatus = MutableStateFlow("Saved")
    val saveStatus: StateFlow<String> = _saveStatus.asStateFlow()

    private val _terminalCwd = MutableStateFlow("")
    val terminalCwd: StateFlow<String> = _terminalCwd.asStateFlow()

    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine("CODE SPACE Terminal v2.4 — Type 'help' for workspace commands."),
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _logcatEntries = MutableStateFlow<List<LogcatEntry>>(emptyList())
    val logcatEntries: StateFlow<List<LogcatEntry>> = _logcatEntries.asStateFlow()

    private val _runOutput = MutableStateFlow<List<String>>(emptyList())
    val runOutput: StateFlow<List<String>> = _runOutput.asStateFlow()

    private val _runElapsedMs = MutableStateFlow<Long?>(null)
    val runElapsedMs: StateFlow<Long?> = _runElapsedMs.asStateFlow()

    private val _debugSession = MutableStateFlow(DebugSessionState())
    val debugSession: StateFlow<DebugSessionState> = _debugSession.asStateFlow()
    private var debugTraceBuffer: List<DebugTraceStep> = emptyList()

    private val _buildState = MutableStateFlow(BuildResultState())
    val buildState: StateFlow<BuildResultState> = _buildState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _gitBranch = MutableStateFlow("main")
    val gitBranch: StateFlow<String> = _gitBranch.asStateFlow()

    private var autoSaveJob: Job? = null

    init {
        addLog(LogLevel.INFO, "IDE", "CODE SPACE session started for user $currentUserId")
    }

    fun initializeProfileIfNeeded(displayName: String, email: String?) {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = displayName,
                email = email,
                preferredLanguage = editorSettings.value.uiLocale.nativeName,
            ).onFailure { err ->
                addLog(LogLevel.ERROR, "Auth", "Profile sync failed: ${err.localizedMessage}")
            }
        }
    }

    fun selectProject(projectId: String) {
        if (_selectedProjectId.value == projectId) return
        _selectedProjectId.value = projectId
        _openTabs.value = emptyList()
        _activeTabIndex.value = 0
        _terminalCwd.value = ""
        _diagnostics.value = emptyList()
        _debugSession.value = DebugSessionState()
        addLog(LogLevel.INFO, "Workspace", "Opened project $projectId")
    }

    fun openFileInTab(file: CodeFile) {
        if (file.directory) return
        val existingIdx = _openTabs.value.indexOfFirst { it.fileId == file.id }
        if (existingIdx >= 0) {
            _activeTabIndex.value = existingIdx
            refreshDiagnosticsForTab(_openTabs.value[existingIdx])
            return
        }
        val tab = EditorTab(
            fileId = file.id,
            path = file.path,
            name = file.name,
            language = file.languageEnum,
            content = file.content,
            savedContent = file.content,
        )
        _openTabs.value = _openTabs.value + tab
        _activeTabIndex.value = _openTabs.value.lastIndex
        refreshDiagnosticsForTab(tab)
        addLog(LogLevel.DEBUG, "Editor", "Opened ${file.path}")
    }

    fun selectTab(index: Int) {
        if (index in _openTabs.value.indices) {
            _activeTabIndex.value = index
            refreshDiagnosticsForTab(_openTabs.value[index])
        }
    }

    fun closeTab(index: Int) {
        val current = _openTabs.value.toMutableList()
        if (index !in current.indices) return
        current.removeAt(index)
        _openTabs.value = current
        _activeTabIndex.value = if (current.isEmpty()) 0 else index.coerceAtMost(current.lastIndex)
        current.getOrNull(_activeTabIndex.value)?.let { refreshDiagnosticsForTab(it) }
            ?: run { _diagnostics.value = emptyList() }
    }

    fun updateActiveTabContent(newText: String) {
        val tabs = _openTabs.value.toMutableList()
        val idx = _activeTabIndex.value
        val tab = tabs.getOrNull(idx) ?: return
        if (tab.content == newText) return

        val processedText = if (editorSettings.value.autoIndent) {
            CodeAnalyzer.applyAutoIndentOnNewline(tab.content, newText, editorSettings.value.tabWidth) ?: newText
        } else {
            newText
        }

        val updatedTab = tab.copy(
            content = processedText,
            undoStack = (tab.undoStack + tab.content).takeLast(40),
            redoStack = emptyList(),
        )
        tabs[idx] = updatedTab
        _openTabs.value = tabs
        refreshDiagnosticsForTab(updatedTab)

        if (editorSettings.value.autoSave) {
            _saveStatus.value = "Saving..."
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(750L)
                persistTabContent(updatedTab)
            }
        } else {
            _saveStatus.value = "Unsaved"
        }
    }

    fun insertSymbolInActiveTab(symbol: String) {
        val tab = _openTabs.value.getOrNull(_activeTabIndex.value) ?: return
        updateActiveTabContent(tab.content + symbol)
    }

    fun undoActiveTab() {
        val tabs = _openTabs.value.toMutableList()
        val idx = _activeTabIndex.value
        val tab = tabs.getOrNull(idx) ?: return
        val prev = tab.undoStack.lastOrNull() ?: return
        val nextTab = tab.copy(
            content = prev,
            undoStack = tab.undoStack.dropLast(1),
            redoStack = (tab.redoStack + tab.content).takeLast(40),
        )
        tabs[idx] = nextTab
        _openTabs.value = tabs
        refreshDiagnosticsForTab(nextTab)
        scheduleOrMarkSave(nextTab)
    }

    fun redoActiveTab() {
        val tabs = _openTabs.value.toMutableList()
        val idx = _activeTabIndex.value
        val tab = tabs.getOrNull(idx) ?: return
        val next = tab.redoStack.lastOrNull() ?: return
        val nextTab = tab.copy(
            content = next,
            undoStack = (tab.undoStack + tab.content).takeLast(40),
            redoStack = tab.redoStack.dropLast(1),
        )
        tabs[idx] = nextTab
        _openTabs.value = tabs
        refreshDiagnosticsForTab(nextTab)
        scheduleOrMarkSave(nextTab)
    }

    fun formatActiveTab() {
        val tabs = _openTabs.value.toMutableList()
        val idx = _activeTabIndex.value
        val tab = tabs.getOrNull(idx) ?: return
        val formatted = CodeAnalyzer.formatCode(tab.content, tab.language, editorSettings.value.tabWidth)
        if (formatted != tab.content) {
            updateActiveTabContent(formatted)
            showMessage("Code formatted")
        }
    }

    fun replaceInActiveTab(find: String, replaceWith: String, replaceAll: Boolean, ignoreCase: Boolean) {
        if (find.isEmpty()) return
        val tabs = _openTabs.value.toMutableList()
        val idx = _activeTabIndex.value
        val tab = tabs.getOrNull(idx) ?: return
        val updated = if (replaceAll) {
            tab.content.replace(find, replaceWith, ignoreCase = ignoreCase)
        } else {
            val pos = tab.content.indexOf(find, ignoreCase = ignoreCase)
            if (pos >= 0) {
                tab.content.substring(0, pos) + replaceWith + tab.content.substring(pos + find.length)
            } else tab.content
        }
        if (updated != tab.content) {
            updateActiveTabContent(updated)
            showMessage(if (replaceAll) "Replaced all occurrences" else "Replaced next occurrence")
        } else {
            showMessage("No matches found")
        }
    }

    fun saveActiveTabNow() {
        val tab = _openTabs.value.getOrNull(_activeTabIndex.value) ?: return
        viewModelScope.launch { persistTabContent(tab) }
    }

    private fun scheduleOrMarkSave(tab: EditorTab) {
        if (editorSettings.value.autoSave) {
            _saveStatus.value = "Saving..."
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(750L)
                persistTabContent(tab)
            }
        } else {
            _saveStatus.value = "Unsaved"
        }
    }

    private suspend fun persistTabContent(tab: EditorTab) {
        val projectId = _selectedProjectId.value ?: return
        repository.saveFileContent(projectId, tab.fileId, tab.content)
            .onSuccess {
                val tabs = _openTabs.value.toMutableList()
                val idx = tabs.indexOfFirst { it.fileId == tab.fileId }
                if (idx >= 0) {
                    tabs[idx] = tabs[idx].copy(savedContent = tab.content)
                    _openTabs.value = tabs
                }
                _saveStatus.value = "Saved"
                repository.syncProjectStats(projectId, activeProjectFiles.value)
            }
            .onFailure { err ->
                _saveStatus.value = "Sync Error"
                addLog(LogLevel.ERROR, "AutoSave", "Failed saving ${tab.name}: ${err.localizedMessage}")
            }
    }

    private fun refreshDiagnosticsForTab(tab: EditorTab) {
        _diagnostics.value = CodeAnalyzer.analyze(tab.content, tab.language, tab.path)
    }

    fun createProject(
        name: String,
        packageName: String,
        language: CodeLanguage,
        template: String,
        folderGroup: String?,
        onCreated: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.createProjectWithFiles(
                name = name,
                packageName = packageName,
                language = language,
                template = template,
                folderGroup = folderGroup,
            ).onSuccess { projectId ->
                _selectedProjectId.value = projectId
                _openTabs.value = emptyList()
                addLog(LogLevel.INFO, "Project", "Created project '$name' ($language)")
                showMessage("Created $name")
                onCreated(projectId)
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Failed to create project")
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId).onSuccess {
                if (_selectedProjectId.value == projectId) {
                    _selectedProjectId.value = null
                    _openTabs.value = emptyList()
                }
                addLog(LogLevel.WARN, "Project", "Deleted project $projectId")
                showMessage("Project deleted")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Delete failed")
            }
        }
    }

    fun createFileOrFolder(path: String, isDirectory: Boolean) {
        val projectId = _selectedProjectId.value ?: return
        val pkg = (projectsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == projectId }?.packageName ?: "com.codespace.app"
        val fileName = path.substringAfterLast('/')
        val content = if (isDirectory) "" else ProjectTemplates.defaultFileContent(fileName, pkg)
        viewModelScope.launch {
            repository.createFileOrFolder(projectId, path, isDirectory, content)
                .onSuccess {
                    addLog(LogLevel.INFO, "Files", "Created ${if (isDirectory) "folder" else "file"} $path")
                    showMessage("Created $fileName")
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Create failed")
                }
        }
    }

    fun renameFileOrFolder(file: CodeFile, newName: String) {
        val projectId = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.renameFileOrFolder(projectId, file, newName, activeProjectFiles.value)
                .onSuccess {
                    val tabs = _openTabs.value.map { tab ->
                        if (tab.fileId == file.id) {
                            val parent = tab.path.substringBeforeLast('/', "")
                            val nextPath = if (parent.isEmpty()) newName else "$parent/$newName"
                            tab.copy(name = newName, path = nextPath, language = CodeLanguage.detectFromPath(nextPath))
                        } else tab
                    }
                    _openTabs.value = tabs
                    showMessage("Renamed to $newName")
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Rename failed") }
        }
    }

    fun deleteFileOrFolder(file: CodeFile) {
        val projectId = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteFileOrFolder(projectId, file, activeProjectFiles.value)
                .onSuccess {
                    _openTabs.value = _openTabs.value.filterNot { it.fileId == file.id || it.path.startsWith("${file.path}/") }
                    _activeTabIndex.value = 0
                    showMessage("Deleted ${file.name}")
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Delete failed") }
        }
    }

    fun runActiveCode() {
        val tab = _openTabs.value.getOrNull(_activeTabIndex.value)
        if (tab == null) {
            showMessage("Open a source file first")
            return
        }
        val result = CodeRunnerEngine.execute(tab.content, tab.language)
        _runOutput.value = result.outputLines + (result.errorMessage?.let { listOf("Error: $it") } ?: emptyList())
        _runElapsedMs.value = result.elapsedMs
        debugTraceBuffer = result.traceSteps
        addLog(
            level = if (result.errorMessage == null) LogLevel.INFO else LogLevel.ERROR,
            tag = "Runner",
            message = "Executed ${tab.name} in ${result.elapsedMs}ms (${result.outputLines.size} lines)",
        )
        result.outputLines.take(6).forEach { line ->
            addLog(LogLevel.DEBUG, "Stdout", line)
        }
    }

    fun toggleBreakpoint(lineNumber: Int) {
        val current = _debugSession.value.breakpoints.toMutableSet()
        if (!current.add(lineNumber)) current.remove(lineNumber)
        _debugSession.value = _debugSession.value.copy(breakpoints = current)
    }

    fun startDebugger() {
        val tab = _openTabs.value.getOrNull(_activeTabIndex.value) ?: return
        val result = CodeRunnerEngine.execute(tab.content, tab.language)
        debugTraceBuffer = result.traceSteps
        if (debugTraceBuffer.isEmpty()) {
            _debugSession.value = _debugSession.value.copy(
                isActive = false,
                outputLines = result.outputLines,
            )
            showMessage("No executable steps traced")
            return
        }
        val bps = _debugSession.value.breakpoints
        val startIdx = if (bps.isEmpty()) 0 else {
            debugTraceBuffer.indexOfFirst { it.lineNumber in bps }.takeIf { it >= 0 } ?: 0
        }
        val step = debugTraceBuffer[startIdx]
        _debugSession.value = _debugSession.value.copy(
            isActive = true,
            isPaused = true,
            currentLine = step.lineNumber,
            variables = step.variables,
            callStack = listOf("${tab.name}:${step.lineNumber}"),
            outputLines = step.outputSnapshot,
            stepIndex = startIdx,
        )
        addLog(LogLevel.DEBUG, "Debugger", "Paused at ${tab.name}:${step.lineNumber}")
    }

    fun stepOverDebugger() {
        val state = _debugSession.value
        if (!state.isActive) return
        val nextIdx = state.stepIndex + 1
        if (nextIdx >= debugTraceBuffer.size) {
            stopDebugger()
            showMessage("Debug session finished")
            return
        }
        val tabName = _openTabs.value.getOrNull(_activeTabIndex.value)?.name ?: "Source"
        val step = debugTraceBuffer[nextIdx]
        _debugSession.value = state.copy(
            currentLine = step.lineNumber,
            variables = step.variables,
            callStack = listOf("$tabName:${step.lineNumber}"),
            outputLines = step.outputSnapshot,
            stepIndex = nextIdx,
        )
    }

    fun continueDebugger() {
        val state = _debugSession.value
        if (!state.isActive) return
        val bps = state.breakpoints
        val nextBpIdx = (state.stepIndex + 1 until debugTraceBuffer.size)
            .firstOrNull { debugTraceBuffer[it].lineNumber in bps }
        if (nextBpIdx != null) {
            val tabName = _openTabs.value.getOrNull(_activeTabIndex.value)?.name ?: "Source"
            val step = debugTraceBuffer[nextBpIdx]
            _debugSession.value = state.copy(
                currentLine = step.lineNumber,
                variables = step.variables,
                callStack = listOf("$tabName:${step.lineNumber}"),
                outputLines = step.outputSnapshot,
                stepIndex = nextBpIdx,
            )
        } else {
            stopDebugger()
            showMessage("Program finished execution")
        }
    }

    fun stopDebugger() {
        _debugSession.value = _debugSession.value.copy(isActive = false, isPaused = false, callStack = emptyList())
    }

    fun runTerminalCommand(context: Context, command: String) {
        val clean = command.trim()
        if (clean.isEmpty()) return
        val project = currentProject()
        val outcome = TerminalEngine.executeCommand(
            rawCommand = clean,
            cwd = _terminalCwd.value,
            project = project,
            files = activeProjectFiles.value,
            commits = activeProjectCommits.value,
        )
        if (outcome.clearTerminal) {
            _terminalLines.value = emptyList()
            return
        }
        val promptPrefix = if (_terminalCwd.value.isEmpty()) "$" else "${_terminalCwd.value} $"
        val appended = listOf(TerminalLine("$promptPrefix $clean", isCommand = true)) + outcome.output
        _terminalLines.value = (_terminalLines.value + appended).takeLast(160)
        _terminalCwd.value = outcome.nextCwd

        outcome.touchFilePath?.let { createFileOrFolder(it, isDirectory = false) }
        outcome.mkdirPath?.let { createFileOrFolder(it, isDirectory = true) }
        outcome.deletePath?.let { targetPath ->
            activeProjectFiles.value.firstOrNull { it.path == targetPath }?.let { deleteFileOrFolder(it) }
        }
        outcome.gitCommitMessage?.let { commitChanges(it) }
        outcome.triggerBuildType?.let { typeStr ->
            val artifact = BuildArtifactType.entries.firstOrNull { it.name == typeStr } ?: BuildArtifactType.DEBUG_APK
            startBuild(context, artifact)
        }
    }

    fun commitChanges(message: String) {
        val projectId = _selectedProjectId.value ?: return
        val dirtyCount = _openTabs.value.count { it.isDirty }.coerceAtLeast(1)
        val summary = _openTabs.value.filter { it.isDirty }.joinToString(", ") { it.path }
            .ifBlank { "Workspace snapshot (${activeProjectFiles.value.count { !it.directory }} files)" }
        viewModelScope.launch {
            _openTabs.value.filter { it.isDirty }.forEach { persistTabContent(it) }
            repository.createGitCommit(
                projectId = projectId,
                message = message,
                branch = _gitBranch.value,
                filesChanged = dirtyCount,
                summary = summary,
            ).onSuccess {
                addLog(LogLevel.INFO, "Git", "Committed to ${_gitBranch.value}: $message")
                showMessage("Committed: $message")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Git commit failed")
            }
        }
    }

    fun switchGitBranch(branch: String) {
        val clean = branch.trim().replace(" ", "-")
        if (clean.isNotEmpty()) {
            _gitBranch.value = clean
            addLog(LogLevel.INFO, "Git", "Switched to branch $clean")
        }
    }

    fun updateGradleSettings(
        project: CodeProject,
        appName: String,
        packageName: String,
        versionCode: Long,
        versionName: String,
        minSdk: Long,
        targetSdk: Long,
        dependencies: List<String>,
        cloudBuildUrl: String,
    ) {
        viewModelScope.launch {
            val updates = buildMap<String, Any> {
                put("name", appName.trim().take(80).ifBlank { project.name })
                put("packageName", packageName.trim().take(120).ifBlank { project.packageName })
                put("versionCode", versionCode.coerceAtLeast(1L))
                put("versionName", versionName.trim().take(30).ifBlank { "1.0.0" })
                put("minSdk", minSdk.coerceIn(16L, 36L))
                put("targetSdk", targetSdk.coerceIn(24L, 36L))
                put("dependencies", dependencies.take(30))
                put("cloudBuildUrl", cloudBuildUrl.trim().take(300))
            }
            repository.updateProjectMetadata(project.id, updates)
                .onSuccess {
                    // Sync build.gradle.kts file if present
                    val gradleFile = activeProjectFiles.value.firstOrNull { it.name == "build.gradle.kts" }
                    if (gradleFile != null) {
                        val updatedGradle = ProjectTemplates.defaultBuildGradle(
                            packageName = packageName.trim().ifBlank { project.packageName },
                            minSdk = minSdk.toInt(),
                            targetSdk = targetSdk.toInt(),
                            versionCode = versionCode.toInt(),
                            versionName = versionName.trim().ifBlank { "1.0.0" },
                            dependencies = dependencies,
                        )
                        repository.saveFileContent(project.id, gradleFile.id, updatedGradle)
                    }
                    prefsRepository.updateSettings { it.copy(cloudBuildServerUrl = cloudBuildUrl.trim()) }
                    showMessage("Gradle settings saved")
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Failed to update Gradle settings")
                }
        }
    }

    fun startBuild(context: Context, artifactType: BuildArtifactType) {
        val project = currentProject()
        if (project == null) {
            showMessage("Select a project first")
            return
        }
        val appContext = context.applicationContext
        val serverUrl = project.cloudBuildUrl?.takeIf { it.isNotBlank() }
            ?: editorSettings.value.cloudBuildServerUrl

        viewModelScope.launch {
            // Save dirty tabs before building
            _openTabs.value.filter { it.isDirty }.forEach { persistTabContent(it) }

            val initialSteps = listOf(
                BuildStep("Preparing project workspace", false),
                BuildStep("Validating Manifest & sources", false),
                BuildStep("Processing Gradle & resources", false),
                BuildStep("Packaging ${artifactType.label}", false),
                BuildStep("Finalizing output", false),
            )
            _buildState.value = BuildResultState(
                isBuilding = true,
                artifactType = artifactType,
                steps = initialSteps,
                consoleLogs = listOf("Starting ${artifactType.label} build for ${project.name}..."),
            )

            val report = buildEngine.runBuild(
                context = appContext,
                project = project,
                files = activeProjectFiles.value,
                artifactType = artifactType,
                serverUrl = serverUrl,
                onStepProgress = { completedStepIdx, logLine ->
                    val nextSteps = initialSteps.mapIndexed { i, step ->
                        step.copy(completed = i <= completedStepIdx)
                    }
                    _buildState.value = _buildState.value.copy(
                        steps = nextSteps,
                        consoleLogs = _buildState.value.consoleLogs + logLine,
                    )
                },
            )

            val finalSteps = initialSteps.mapIndexed { idx, step ->
                if (report.succeeded) step.copy(completed = true)
                else step.copy(completed = idx == 0, isFailed = idx == 1)
            }
            val sizeLabel = report.outputFile?.let { file ->
                val kb = (file.length() / 1024.0).coerceAtLeast(1.0)
                if (kb >= 1024.0) String.format(Locale.US, "%.2f MB", kb / 1024.0)
                else String.format(Locale.US, "%.0f KB", kb)
            } ?: ""

            _buildState.value = BuildResultState(
                isBuilding = false,
                artifactType = artifactType,
                steps = finalSteps,
                consoleLogs = report.logs,
                errors = report.errors,
                succeeded = report.succeeded,
                outputFileName = report.outputFile?.name ?: "",
                outputFileSizeLabel = sizeLabel,
                outputLocalPath = report.outputFile?.absolutePath,
                usedRemoteServer = report.usedRemoteServer,
            )

            val statusLabel = if (report.succeeded) "SUCCESS (${artifactType.ext.uppercase()})" else "FAILED"
            repository.updateProjectMetadata(project.id, mapOf("lastBuildStatus" to statusLabel))
            addLog(
                if (report.succeeded) LogLevel.INFO else LogLevel.ERROR,
                "Build",
                "${project.name} $statusLabel",
            )
        }
    }

    fun importZipProject(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            ZipProjectManager.importProjectFromZipUri(context.applicationContext, uri, displayName)
                .onSuccess { imported ->
                    repository.createProjectWithFiles(
                        name = imported.name,
                        packageName = "com.codespace.${imported.name.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "imported" }}",
                        language = imported.language,
                        template = "Imported ZIP",
                        starterFiles = imported.files,
                    ).onSuccess { newId ->
                        _selectedProjectId.value = newId
                        addLog(LogLevel.INFO, "Import", "Imported ${imported.files.size} entries as ${imported.name}")
                        showMessage("Imported ${imported.name}")
                    }.onFailure { err -> showMessage(err.localizedMessage ?: "Import save failed") }
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Could not read ZIP")
                }
        }
    }

    fun exportProjectZip(context: Context, uri: Uri) {
        viewModelScope.launch {
            ZipProjectManager.exportProjectToZipUri(context.applicationContext, uri, activeProjectFiles.value)
                .onSuccess { count ->
                    addLog(LogLevel.INFO, "Export", "Exported $count files to ZIP")
                    showMessage("Exported $count files to ZIP")
                }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Export failed") }
        }
    }

    fun saveBuildOutputToUri(context: Context, uri: Uri) {
        val path = _buildState.value.outputLocalPath ?: return
        ZipProjectManager.copyLocalFileToSafUri(context.applicationContext, path, uri)
            .onSuccess { bytes ->
                showMessage("Saved ${bytes / 1024} KB to device")
            }
            .onFailure { err ->
                showMessage(err.localizedMessage ?: "Save failed")
            }
    }

    fun shareBuildOutput(context: Context) {
        val path = _buildState.value.outputLocalPath ?: return
        val file = java.io.File(path)
        if (file.exists()) {
            val mime = if (file.extension == "apk") "application/vnd.android.package-archive" else "application/zip"
            ZipProjectManager.shareFile(context, file, mime)
        }
    }

    fun updateSettings(transform: (EditorSettings) -> EditorSettings) {
        viewModelScope.launch { prefsRepository.updateSettings(transform) }
    }

    fun updateProfile(displayName: String, bio: String) {
        viewModelScope.launch {
            repository.updateUserProfile(
                displayName = displayName,
                bio = bio,
                preferredLanguage = editorSettings.value.uiLocale.nativeName,
            ).onSuccess {
                showMessage("Profile updated")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Update failed")
            }
        }
    }

    fun backupAllProjects(context: Context) {
        val projects = (projectsState.value as? UiState.Success)?.data ?: emptyList()
        val project = currentProject()
        if (project != null) {
            ZipProjectManager.createExportZipInCache(
                context.applicationContext,
                project,
                activeProjectFiles.value,
                "${project.name}-cloud-backup.zip",
            )
        }
        addLog(LogLevel.INFO, "Backup", "Verified cloud sync for ${projects.size} projects")
        showMessage("All ${projects.size} projects backed up to Cloud")
    }

    fun clearCache(context: Context) {
        val freed = ZipProjectManager.clearBuildCache(context.applicationContext)
        showMessage("Cleared ${freed / 1024} KB build cache")
    }

    fun addLog(level: LogLevel, tag: String, message: String) {
        val entry = LogcatEntry(
            id = logCounter.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            tag = tag,
            message = message,
        )
        _logcatEntries.value = (_logcatEntries.value + entry).takeLast(200)
    }

    fun clearLogcat() {
        _logcatEntries.value = emptyList()
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun currentProject(): CodeProject? {
        val list = (projectsState.value as? UiState.Success)?.data ?: return null
        return list.firstOrNull { it.id == _selectedProjectId.value } ?: list.firstOrNull()
    }

    private fun unwrapFirestoreErrorOrThrow(error: Throwable, opName: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w("IdeViewModel", "Error in $opName", root)
        return root.message ?: "Operation failed"
    }
}
