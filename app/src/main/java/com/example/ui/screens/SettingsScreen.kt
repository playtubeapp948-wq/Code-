package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ZipProjectManager
import com.example.model.AppThemeMode
import com.example.model.CodeProject
import com.example.model.EditorSettings
import com.example.model.SyntaxTheme
import com.example.model.UiLocale
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userProfile: UserProfile?,
    fallbackName: String,
    fallbackEmail: String?,
    settings: EditorSettings,
    projectsState: UiState<List<CodeProject>>,
    onUpdateProfile: (String, String) -> Unit,
    onUpdateSettings: ((EditorSettings) -> EditorSettings) -> Unit,
    onBackupNow: () -> Unit,
    onClearCache: () -> Unit,
    onOpenBuildScreen: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var displayName by remember(userProfile?.displayName, fallbackName) {
        mutableStateOf(userProfile?.displayName ?: fallbackName)
    }
    var bio by remember(userProfile?.bio) {
        mutableStateOf(userProfile?.bio ?: "")
    }
    var cacheBytes by remember { mutableStateOf(ZipProjectManager.calculateCacheBytes(context)) }
    val projects = (projectsState as? UiState.Success)?.data ?: emptyList()
    val totalProjectBytes = projects.sumOf { it.totalBytes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Settings & Profile", style = MaterialTheme.typography.headlineSmall)
        }

        // Profile Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(ElectricViolet),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = displayName.firstOrNull()?.uppercase() ?: "D",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(displayName.ifBlank { "Developer" }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                userProfile?.email ?: fallbackEmail ?: "Signed in with Google",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Developer Bio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onUpdateProfile(displayName, bio) },
                        modifier = Modifier.fillMaxWidth().testTag("save_profile_btn"),
                    ) {
                        Text("Save Profile")
                    }
                }
            }
        }

        // Appearance & Language Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance & Language", style = MaterialTheme.typography.titleMedium)
                    Text("App Theme", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_${mode.name}"),
                            )
                        }
                    }
                    Text("UI Language", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UiLocale.entries.forEach { locale ->
                            FilterChip(
                                selected = settings.uiLocale == locale,
                                onClick = { onUpdateSettings { it.copy(uiLocale = locale) } },
                                label = { Text(locale.nativeName) },
                                modifier = Modifier.testTag("settings_locale_${locale.code}"),
                            )
                        }
                    }
                }
            }
        }

        // Editor Settings Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Editor Settings", style = MaterialTheme.typography.titleMedium)
                    Text("Font Size: ${settings.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.fontSizeSp,
                        onValueChange = { size -> onUpdateSettings { it.copy(fontSizeSp = size) } },
                        valueRange = 11f..20f,
                        steps = 8,
                    )
                    Text("Syntax Color Theme", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SyntaxTheme.entries.forEach { st ->
                            FilterChip(
                                selected = settings.syntaxTheme == st,
                                onClick = { onUpdateSettings { it.copy(syntaxTheme = st) } },
                                label = { Text(st.label) },
                            )
                        }
                    }

                    SettingsToggleRow("Auto Save", settings.autoSave) { v -> onUpdateSettings { it.copy(autoSave = v) } }
                    SettingsToggleRow("Auto Indent", settings.autoIndent) { v -> onUpdateSettings { it.copy(autoIndent = v) } }
                    SettingsToggleRow("Show Line Numbers", settings.showLineNumbers) { v -> onUpdateSettings { it.copy(showLineNumbers = v) } }
                    SettingsToggleRow("Word Wrap", settings.wordWrap) { v -> onUpdateSettings { it.copy(wordWrap = v) } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tab Width", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4).forEach { w ->
                                FilterChip(
                                    selected = settings.tabWidth == w,
                                    onClick = { onUpdateSettings { it.copy(tabWidth = w) } },
                                    label = { Text("$w spaces") },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cloud Backup & Storage Manager
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = CyanNeon)
                        Spacer(Modifier.width(8.dp))
                        Text("Backup & Storage Manager", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Cloud Projects: ${projects.size} (${formatBytes(totalProjectBytes)}) • Local Build Cache: ${formatBytes(cacheBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    projects.take(4).forEach { proj ->
                        val ratio = if (totalProjectBytes > 0L) (proj.totalBytes.toFloat() / totalProjectBytes).coerceIn(0.05f, 1f) else 0.1f
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(proj.name, style = MaterialTheme.typography.labelMedium)
                                Text(formatBytes(proj.totalBytes), style = MaterialTheme.typography.labelMedium)
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = CyanNeon,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onBackupNow,
                            modifier = Modifier.weight(1f).testTag("backup_now_btn"),
                        ) {
                            Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup All")
                        }
                        OutlinedButton(
                            onClick = {
                                onClearCache()
                                cacheBytes = 0L
                            },
                            modifier = Modifier.weight(1f).testTag("clear_cache_btn"),
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Cache")
                        }
                    }
                }
            }
        }

        // APK / AAB Generator Shortcut
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APK / AAB Build Generator", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Configure Gradle settings, connect a Cloud Build Server URL, and generate APK, AAB, or Gradle Build Bundles.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenBuildScreen,
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_build_btn"),
                    ) {
                        Text("Open APK / AAB Generator")
                    }
                }
            }
        }

        // Logout
        item {
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError.copy(alpha = 0.18f), contentColor = Color(0xFFFCA5A5)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("logout_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Logout", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatBytes(bytes: Long): String {
    return if (bytes >= 1024 * 1024) {
        String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    } else {
        String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    }
}
