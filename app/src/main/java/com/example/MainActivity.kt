package com.example

import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.CloudBuildEngine
import com.example.data.IdeRepository
import com.example.data.PreferencesRepository
import com.example.model.EditorSettings
import com.example.model.UiLocale
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BuildScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.CodeSpaceTheme
import com.example.viewmodel.IdeViewModel
import com.example.viewmodel.LocalizationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val PROJECTS = "projects"
    const val EDITOR = "editor"
    const val BUILD = "build"
    const val SETTINGS = "settings"
}

private data class NavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
            val settings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = EditorSettings())
            val scope = rememberCoroutineScope()

            CodeSpaceTheme(themeMode = settings.themeMode) {
                val currentUser by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
                var showSplash by remember { mutableStateOf(true) }

                LaunchedEffect(Unit) {
                    val cm = CredentialManager.create(context)
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = cm,
                        scope = scope,
                        onAuthSuccess = {},
                        onUnauthenticated = {},
                    )
                    delay(900L)
                    showSplash = false
                }

                when {
                    showSplash -> SplashScreen()
                    currentUser == null -> AuthScreen(
                        selectedLocale = settings.uiLocale,
                        onSelectLocale = { locale ->
                            scope.launch { prefsRepo.updateSettings { it.copy(uiLocale = locale) } }
                        },
                        onAuthSuccess = {},
                    )
                    else -> {
                        val user = currentUser!!
                        key(user.uid) {
                            AuthenticatedIdeRoot(
                                currentUserId = user.uid,
                                userDisplayName = user.displayName ?: "Developer",
                                userEmail = user.email,
                                prefsRepo = prefsRepo,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedIdeRoot(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    prefsRepo: PreferencesRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: IdeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                IdeViewModel(
                    repository = IdeRepository(db),
                    prefsRepository = prefsRepo,
                    buildEngine = CloudBuildEngine(),
                    currentUserId = currentUserId,
                )
            }
        },
    )

    LaunchedEffect(currentUserId) {
        viewModel.initializeProfileIfNeeded(userDisplayName, userEmail)
    }

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val files by viewModel.activeProjectFiles.collectAsStateWithLifecycle()
    val commits by viewModel.activeProjectCommits.collectAsStateWithLifecycle()
    val openTabs by viewModel.openTabs.collectAsStateWithLifecycle()
    val activeTabIndex by viewModel.activeTabIndex.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val settings by viewModel.editorSettings.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val runOutput by viewModel.runOutput.collectAsStateWithLifecycle()
    val runElapsedMs by viewModel.runElapsedMs.collectAsStateWithLifecycle()
    val debugSession by viewModel.debugSession.collectAsStateWithLifecycle()
    val terminalCwd by viewModel.terminalCwd.collectAsStateWithLifecycle()
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val logcatEntries by viewModel.logcatEntries.collectAsStateWithLifecycle()
    val gitBranch by viewModel.gitBranch.collectAsStateWithLifecycle()
    val buildState by viewModel.buildState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    var showNewProjectDialog by remember { mutableStateOf(false) }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            var displayName = "ImportedProject"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
            viewModel.importZipProject(context, uri, displayName)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportProjectZip(context, uri)
        }
    }

    val saveBuildLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) {
            viewModel.saveBuildOutputToUri(context, uri)
        }
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: Routes.HOME
    val labels = LocalizationHelper.labelsFor(settings.uiLocale)

    val navItems = listOf(
        NavDest(Routes.HOME, labels.navHome, Icons.Filled.Home, Icons.Outlined.Home),
        NavDest(Routes.PROJECTS, labels.navProjects, Icons.Filled.Folder, Icons.Outlined.Folder),
        NavDest(Routes.EDITOR, labels.navEditor, Icons.Filled.Code, Icons.Outlined.Code),
        NavDest(Routes.BUILD, labels.navBuild, Icons.Filled.Build, Icons.Outlined.Build),
        NavDest(Routes.SETTINGS, labels.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings),
    )

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val activeProject = viewModel.currentProject()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("rail_${item.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    composable(Routes.HOME) {
                        HomeDashboardScreen(
                            projectsState = projectsState,
                            activeFiles = files,
                            settings = settings,
                            userDisplayName = userProfile?.displayName ?: userDisplayName,
                            onNewProjectClick = {
                                showNewProjectDialog = true
                                navigateTo(Routes.PROJECTS)
                            },
                            onImportZipClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                            onOpenProject = { proj ->
                                viewModel.selectProject(proj.id)
                                navigateTo(Routes.EDITOR)
                            },
                            onOpenFile = { file ->
                                viewModel.openFileInTab(file)
                                navigateTo(Routes.EDITOR)
                            },
                            onNavigateToProjects = { navigateTo(Routes.PROJECTS) },
                            onNavigateToEditor = { navigateTo(Routes.EDITOR) },
                            onNavigateToBuild = { navigateTo(Routes.BUILD) },
                            onSelectLocale = { loc -> viewModel.updateSettings { it.copy(uiLocale = loc) } },
                        )
                    }
                    composable(Routes.PROJECTS) {
                        ProjectsScreen(
                            projectsState = projectsState,
                            selectedProjectId = selectedProjectId,
                            onSelectProject = { proj ->
                                viewModel.selectProject(proj.id)
                                navigateTo(Routes.EDITOR)
                            },
                            onCreateProject = { name, pkg, lang, tpl, folder ->
                                viewModel.createProject(name, pkg, lang, tpl, folder) {
                                    navigateTo(Routes.EDITOR)
                                }
                            },
                            onDeleteProject = { id -> viewModel.deleteProject(id) },
                            onImportZipClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                            onExportProjectClick = { proj ->
                                viewModel.selectProject(proj.id)
                                exportZipLauncher.launch("${proj.name}.zip")
                            },
                            showNewProjectDialogExternal = showNewProjectDialog,
                            onDismissNewProjectDialog = { showNewProjectDialog = false },
                            onOpenNewProjectDialog = { showNewProjectDialog = true },
                        )
                    }
                    composable(Routes.EDITOR) {
                        WorkspaceScreen(
                            project = activeProject,
                            files = files,
                            openTabs = openTabs,
                            activeTabIndex = activeTabIndex,
                            diagnostics = diagnostics,
                            saveStatus = saveStatus,
                            settings = settings,
                            runOutput = runOutput,
                            runElapsedMs = runElapsedMs,
                            debugSession = debugSession,
                            terminalCwd = terminalCwd,
                            terminalLines = terminalLines,
                            logcatEntries = logcatEntries,
                            gitBranch = gitBranch,
                            commits = commits,
                            onSelectFile = { file -> viewModel.openFileInTab(file) },
                            onCreateFileOrFolder = { path, isDir -> viewModel.createFileOrFolder(path, isDir) },
                            onRenameFileOrFolder = { file, newName -> viewModel.renameFileOrFolder(file, newName) },
                            onDeleteFileOrFolder = { file -> viewModel.deleteFileOrFolder(file) },
                            onExportZip = {
                                val name = activeProject?.name ?: "codespace"
                                exportZipLauncher.launch("$name.zip")
                            },
                            onSelectTab = { viewModel.selectTab(it) },
                            onCloseTab = { viewModel.closeTab(it) },
                            onCodeChanged = { viewModel.updateActiveTabContent(it) },
                            onInsertSymbol = { viewModel.insertSymbolInActiveTab(it) },
                            onUndo = { viewModel.undoActiveTab() },
                            onRedo = { viewModel.redoActiveTab() },
                            onFormat = { viewModel.formatActiveTab() },
                            onSaveNow = { viewModel.saveActiveTabNow() },
                            onFindReplace = { find, rep, all, ic -> viewModel.replaceInActiveTab(find, rep, all, ic) },
                            onToggleBreakpoint = { viewModel.toggleBreakpoint(it) },
                            onRunCode = { viewModel.runActiveCode() },
                            onStartDebug = { viewModel.startDebugger() },
                            onStepOver = { viewModel.stepOverDebugger() },
                            onContinueDebug = { viewModel.continueDebugger() },
                            onStopDebug = { viewModel.stopDebugger() },
                            onExecuteTerminal = { cmd -> viewModel.runTerminalCommand(context, cmd) },
                            onClearLogcat = { viewModel.clearLogcat() },
                            onLog = { lvl, tag, msg -> viewModel.addLog(lvl, tag, msg) },
                            onSwitchGitBranch = { viewModel.switchGitBranch(it) },
                            onGitCommit = { viewModel.commitChanges(it) },
                            onNavigateToBuild = { navigateTo(Routes.BUILD) },
                            onNavigateToProjects = { navigateTo(Routes.PROJECTS) },
                        )
                    }
                    composable(Routes.BUILD) {
                        BuildScreen(
                            project = activeProject,
                            settings = settings,
                            buildState = buildState,
                            onSaveGradleSettings = { proj, name, pkg, vc, vn, minS, tgtS, deps, url ->
                                viewModel.updateGradleSettings(proj, name, pkg, vc, vn, minS, tgtS, deps, url)
                            },
                            onStartBuild = { artifact -> viewModel.startBuild(context, artifact) },
                            onDownloadOutput = {
                                val fileName = buildState.outputFileName.ifBlank { "build-output.zip" }
                                saveBuildLauncher.launch(fileName)
                            },
                            onShareOutput = { viewModel.shareBuildOutput(context) },
                            onNavigateToProjects = { navigateTo(Routes.PROJECTS) },
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            userProfile = userProfile,
                            fallbackName = userDisplayName,
                            fallbackEmail = userEmail,
                            settings = settings,
                            projectsState = projectsState,
                            onUpdateProfile = { name, bio -> viewModel.updateProfile(name, bio) },
                            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                            onBackupNow = { viewModel.backupAllProjects(context) },
                            onClearCache = { viewModel.clearCache(context) },
                            onOpenBuildScreen = { navigateTo(Routes.BUILD) },
                            onLogout = {
                                signOutUser(credentialManager, scope)
                            },
                        )
                    }
                }
            }
        }
    }
}
