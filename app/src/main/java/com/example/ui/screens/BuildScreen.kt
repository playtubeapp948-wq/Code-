package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BuildArtifactType
import com.example.model.BuildResultState
import com.example.model.CodeProject
import com.example.model.EditorSettings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildScreen(
    project: CodeProject?,
    settings: EditorSettings,
    buildState: BuildResultState,
    onSaveGradleSettings: (
        project: CodeProject,
        appName: String,
        packageName: String,
        versionCode: Long,
        versionName: String,
        minSdk: Long,
        targetSdk: Long,
        dependencies: List<String>,
        cloudBuildUrl: String,
    ) -> Unit,
    onStartBuild: (BuildArtifactType) -> Unit,
    onDownloadOutput: () -> Unit,
    onShareOutput: () -> Unit,
    onNavigateToProjects: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (project == null) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Build, contentDescription = null, tint = CyanNeon, modifier = Modifier.size(52.dp))
                Spacer(Modifier.height(10.dp))
                Text("Select a project to configure & build", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(14.dp))
                GradientActionButton(text = "Open Projects", onClick = onNavigateToProjects)
            }
        }
        return
    }

    var appName by remember(project.id) { mutableStateOf(project.name) }
    var packageName by remember(project.id) { mutableStateOf(project.packageName) }
    var versionCodeStr by remember(project.id) { mutableStateOf(project.versionCode.toString()) }
    var versionName by remember(project.id) { mutableStateOf(project.versionName) }
    var minSdkStr by remember(project.id) { mutableStateOf(project.minSdk.toString()) }
    var targetSdkStr by remember(project.id) { mutableStateOf(project.targetSdk.toString()) }
    var cloudBuildUrl by remember(project.id, settings.cloudBuildServerUrl) {
        mutableStateOf(project.cloudBuildUrl ?: settings.cloudBuildServerUrl)
    }
    var dependencies by remember(project.id) { mutableStateOf(project.dependencies) }
    var newDepInput by remember { mutableStateOf("") }
    var selectedArtifact by remember { mutableStateOf(BuildArtifactType.DEBUG_APK) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("APK / AAB Build System", style = MaterialTheme.typography.headlineSmall)
        }

        // Artifact Selector & Build Trigger
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Build Target", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BuildArtifactType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedArtifact == type,
                                onClick = { selectedArtifact = type },
                                label = { Text(type.label) },
                                modifier = Modifier.testTag("build_target_${type.name}"),
                            )
                        }
                    }

                    GradientActionButton(
                        text = if (buildState.isBuilding) "Building…" else "Build ${selectedArtifact.label}",
                        onClick = { onStartBuild(selectedArtifact) },
                        enabled = !buildState.isBuilding,
                        modifier = Modifier.fillMaxWidth().testTag("start_build_button"),
                        leadingIcon = {
                            if (buildState.isBuilding) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF04101A), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Build, contentDescription = null, tint = Color(0xFF04101A), modifier = Modifier.size(18.dp))
                            }
                        },
                    )
                }
            }
        }

        // Build Console & Output Card
        if (buildState.steps.isNotEmpty() || buildState.succeeded != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.border(
                        1.dp,
                        when (buildState.succeeded) {
                            true -> EmeraldSuccess.copy(alpha = 0.6f)
                            false -> CrimsonError.copy(alpha = 0.6f)
                            null -> CyanNeon.copy(alpha = 0.4f)
                        },
                        RoundedCornerShape(18.dp),
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Build Console", style = MaterialTheme.typography.titleMedium)
                        buildState.steps.forEach { step ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when {
                                        step.isFailed -> Icons.Default.Error
                                        step.completed -> Icons.Default.CheckCircle
                                        else -> Icons.Default.HourglassTop
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        step.isFailed -> CrimsonError
                                        step.completed -> EmeraldSuccess
                                        else -> AmberWarning
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(step.title, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Surface(
                            color = Color(0xFF060911),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                buildState.consoleLogs.takeLast(14).forEach { line ->
                                    Text(
                                        text = line,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = when {
                                            line.startsWith("e:") || line.startsWith("FAILURE") -> Color(0xFFFCA5A5)
                                            line.contains("BUILD SUCCESSFUL") -> EmeraldSuccess
                                            else -> Color(0xFFCBD5E1)
                                        },
                                    )
                                }
                            }
                        }

                        if (buildState.succeeded == true && buildState.outputLocalPath != null) {
                            Surface(
                                color = EmeraldSuccess.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Android, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(32.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(buildState.outputFileName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${buildState.outputFileSizeLabel} • ${if (buildState.usedRemoteServer) "Signed Cloud Binary" else "Gradle Build Bundle"}",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = onDownloadOutput,
                                            modifier = Modifier.weight(1f).testTag("download_build_output_btn"),
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Download")
                                        }
                                        OutlinedButton(
                                            onClick = onShareOutput,
                                            modifier = Modifier.weight(1f).testTag("share_build_output_btn"),
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Share")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Gradle & Cloud Server Settings Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Gradle & Build Settings", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { appName = it },
                        label = { Text("App Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        label = { Text("Package Name / Application ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = versionCodeStr,
                            onValueChange = { versionCodeStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Version Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = versionName,
                            onValueChange = { versionName = it },
                            label = { Text("Version Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = minSdkStr,
                            onValueChange = { minSdkStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Min SDK") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = targetSdkStr,
                            onValueChange = { targetSdkStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Target SDK") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = cloudBuildUrl,
                        onValueChange = { cloudBuildUrl = it },
                        label = { Text("Cloud Build Server URL (optional)") },
                        placeholder = { Text("https://your-gradle-builder.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cloud_build_url_input"),
                    )

                    Text("Gradle Dependencies", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dependencies.forEach { dep ->
                            InputChip(
                                selected = true,
                                onClick = { dependencies = dependencies - dep },
                                label = { Text(dep, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newDepInput,
                            onValueChange = { newDepInput = it },
                            placeholder = { Text("group:artifact:version") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                if (newDepInput.isNotBlank()) {
                                    dependencies = (dependencies + newDepInput.trim()).distinct()
                                    newDepInput = ""
                                }
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Dependency")
                        }
                    }

                    Button(
                        onClick = {
                            onSaveGradleSettings(
                                project,
                                appName,
                                packageName,
                                versionCodeStr.toLongOrNull() ?: 1L,
                                versionName,
                                minSdkStr.toLongOrNull() ?: 24L,
                                targetSdkStr.toLongOrNull() ?: 36L,
                                dependencies,
                                cloudBuildUrl,
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_gradle_settings_btn"),
                    ) {
                        Text("Save Build & Gradle Settings")
                    }
                }
            }
        }
    }
}
