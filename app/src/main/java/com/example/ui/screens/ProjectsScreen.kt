package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.ProjectTemplates
import com.example.model.UiState
import com.example.ui.theme.CyanNeon

@Composable
fun ProjectsScreen(
    projectsState: UiState<List<CodeProject>>,
    selectedProjectId: String?,
    onSelectProject: (CodeProject) -> Unit,
    onCreateProject: (String, String, CodeLanguage, String, String?) -> Unit,
    onDeleteProject: (String) -> Unit,
    onImportZipClick: () -> Unit,
    onExportProjectClick: (CodeProject) -> Unit,
    showNewProjectDialogExternal: Boolean,
    onDismissNewProjectDialog: () -> Unit,
    onOpenNewProjectDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterLang by remember { mutableStateOf<CodeLanguage?>(null) }
    var projectToDelete by remember { mutableStateOf<CodeProject?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenNewProjectDialog,
                containerColor = CyanNeon,
                modifier = Modifier.testTag("fab_new_project"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Project", tint = MaterialTheme.colorScheme.onPrimary)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Project Manager", style = MaterialTheme.typography.headlineSmall)
                TextButton(
                    onClick = onImportZipClick,
                    modifier = Modifier.testTag("projects_import_zip_button"),
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import ZIP")
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search projects or folders…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input"),
            )
            Spacer(Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterLang == null,
                        onClick = { filterLang = null },
                        label = { Text("All") },
                    )
                }
                items(CodeLanguage.entries) { lang ->
                    FilterChip(
                        selected = filterLang == lang,
                        onClick = { filterLang = if (filterLang == lang) null else lang },
                        label = { Text(lang.displayName) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            when (projectsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Loading projects…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is UiState.Error -> {
                    Text(projectsState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val filtered = projectsState.data.filter { proj ->
                        val matchesQuery = searchQuery.isBlank() ||
                            proj.name.contains(searchQuery, true) ||
                            proj.packageName.contains(searchQuery, true) ||
                            (proj.folderGroup?.contains(searchQuery, true) == true)
                        val matchesLang = filterLang == null || proj.languageEnum == filterLang
                        matchesQuery && matchesLang
                    }

                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No matching projects", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = onOpenNewProjectDialog) {
                                    Text("Create Project")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 90.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { proj ->
                                val isActive = proj.id == selectedProjectId
                                Card(
                                    onClick = { onSelectProject(proj) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (isActive) 1.5.dp else 1.dp,
                                            color = if (isActive) CyanNeon else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(16.dp),
                                        )
                                        .testTag("project_card_${proj.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        LanguageBadgePill(proj.languageEnum)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = proj.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (!proj.folderGroup.isNullOrBlank()) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                                        shape = RoundedCornerShape(6.dp),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(12.dp))
                                                            Spacer(Modifier.width(3.dp))
                                                            Text(proj.folderGroup, style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = proj.packageName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "${proj.fileCount} files • ${(proj.totalBytes / 1024.0).let { "%.1f KB".format(it) }} • v${proj.versionName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onExportProjectClick(proj) },
                                            modifier = Modifier.size(48.dp).testTag("export_zip_${proj.id}"),
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = "Export ZIP")
                                        }
                                        IconButton(
                                            onClick = { projectToDelete = proj },
                                            modifier = Modifier.size(48.dp).testTag("delete_project_${proj.id}"),
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Project", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialogExternal) {
        NewProjectWizardDialog(
            onDismiss = onDismissNewProjectDialog,
            onCreate = { name, pkg, lang, template, folder ->
                onCreateProject(name, pkg, lang, template, folder)
                onDismissNewProjectDialog()
            },
        )
    }

    projectToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("All source files and Git commits in this project will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(target.id)
                        projectToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewProjectWizardDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, CodeLanguage, String, String?) -> Unit,
) {
    var name by remember { mutableStateOf("MyApplication") }
    var packageName by remember { mutableStateOf("com.codespace.myapplication") }
    var folderGroup by remember { mutableStateOf("Mobile Apps") }
    var selectedLang by remember { mutableStateOf(CodeLanguage.KOTLIN) }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplates.allTemplates.first().id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Project", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { next ->
                        name = next
                        val slug = next.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "app" }
                        packageName = "com.codespace.$slug"
                    },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_project_name_input"),
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Package Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_project_pkg_input"),
                )
                OutlinedTextField(
                    value = folderGroup,
                    onValueChange = { folderGroup = it },
                    label = { Text("Workspace Folder (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Select Language", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CodeLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = {
                                selectedLang = lang
                                selectedTemplate = ProjectTemplates.allTemplates
                                    .firstOrNull { it.defaultLanguage == lang }?.id ?: "Blank App"
                            },
                            label = { Text(lang.displayName) },
                            modifier = Modifier.testTag("wizard_lang_${lang.name}"),
                        )
                    }
                }
                Text("Project Template", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectTemplates.allTemplates.forEach { tpl ->
                        val active = selectedTemplate == tpl.id
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTemplate = tpl.id }
                                .padding(2.dp),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(tpl.title, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    tpl.description,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name, packageName, selectedLang, selectedTemplate, folderGroup.ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("wizard_create_button"),
            ) {
                Text("Create Project")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
