package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CodeLanguage(
    val displayName: String,
    val primaryExt: String,
    val badgeColor: Color,
    val shortCode: String,
) {
    KOTLIN("Kotlin", "kt", Color(0xFF7F52FF), "KT"),
    JAVA("Java", "java", Color(0xFFF89820), "JV"),
    XML("XML", "xml", Color(0xFF38BDF8), "XML"),
    HTML("HTML", "html", Color(0xFFE34F26), "HTM"),
    CSS("CSS", "css", Color(0xFF264DE4), "CSS"),
    JAVASCRIPT("JavaScript", "js", Color(0xFFF7DF1E), "JS"),
    PYTHON("Python", "py", Color(0xFF3776AB), "PY"),
    CPP("C / C++", "cpp", Color(0xFF00599C), "C++");

    companion object {
        fun fromString(raw: String?): CodeLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: KOTLIN

        fun detectFromPath(path: String): CodeLanguage {
            val lower = path.lowercase()
            return when {
                lower.endsWith(".kt") || lower.endsWith(".kts") -> KOTLIN
                lower.endsWith(".java") -> JAVA
                lower.endsWith(".xml") -> XML
                lower.endsWith(".html") || lower.endsWith(".htm") -> HTML
                lower.endsWith(".css") -> CSS
                lower.endsWith(".js") || lower.endsWith(".mjs") -> JAVASCRIPT
                lower.endsWith(".py") -> PYTHON
                lower.endsWith(".c") || lower.endsWith(".cpp") || lower.endsWith(".h") || lower.endsWith(".hpp") -> CPP
                else -> KOTLIN
            }
        }
    }
}

enum class AppThemeMode(val label: String) {
    MIDNIGHT_DARK("Midnight Neon"),
    DEEP_PURPLE("Deep Purple"),
    CLEAN_LIGHT("Clean Light");

    companion object {
        fun fromString(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: MIDNIGHT_DARK
    }
}

enum class SyntaxTheme(val label: String) {
    MIDNIGHT_NEON("Midnight Neon"),
    DRACULA("Dracula"),
    MONOKAI("Monokai"),
    SOLARIZED_LIGHT("Solarized Light");

    companion object {
        fun fromString(raw: String?): SyntaxTheme =
            entries.firstOrNull { it.name == raw } ?: MIDNIGHT_NEON
    }
}

enum class UiLocale(val code: String, val nativeName: String, val flagLabel: String) {
    EN("en", "English", "US"),
    HI("hi", "हिन्दी", "IN"),
    ES("es", "Español", "ES"),
    FR("fr", "Français", "FR"),
    AR("ar", "العربية", "SA"),
    ZH("zh", "中文", "CN");

    companion object {
        fun fromCode(raw: String?): UiLocale =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) || it.nativeName == raw } ?: EN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Developer",
    val email: String? = null,
    val bio: String? = null,
    val preferredLanguage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("displayName", displayName.take(80).ifBlank { "Developer" })
        email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(120)) }
        bio?.takeIf { it.isNotBlank() }?.let { put("bio", it.take(240)) }
        preferredLanguage?.takeIf { it.isNotBlank() }?.let { put("preferredLanguage", it.take(32)) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CodeProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val packageName: String = "com.codespace.app",
    val language: String = CodeLanguage.KOTLIN.name,
    val template: String = "Empty Compose Activity",
    val folderGroup: String? = null,
    val minSdk: Long = 24L,
    val targetSdk: Long = 36L,
    val versionCode: Long = 1L,
    val versionName: String = "1.0.0",
    val dependencies: List<String> = emptyList(),
    val cloudBuildUrl: String? = null,
    val lastBuildStatus: String? = null,
    val fileCount: Long = 0L,
    val totalBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val languageEnum: CodeLanguage
        get() = CodeLanguage.fromString(language)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("name", name.take(80))
        put("packageName", packageName.take(120))
        put("language", languageEnum.name)
        put("template", template.take(60))
        folderGroup?.takeIf { it.isNotBlank() }?.let { put("folderGroup", it.take(60)) }
        put("minSdk", minSdk.coerceIn(16L, 36L))
        put("targetSdk", targetSdk.coerceIn(24L, 36L))
        put("versionCode", versionCode.coerceAtLeast(1L))
        put("versionName", versionName.take(30).ifBlank { "1.0.0" })
        put("dependencies", dependencies.take(30))
        cloudBuildUrl?.takeIf { it.isNotBlank() }?.let { put("cloudBuildUrl", it.take(300)) }
        lastBuildStatus?.takeIf { it.isNotBlank() }?.let { put("lastBuildStatus", it.take(40)) }
        put("fileCount", fileCount.coerceAtLeast(0L))
        put("totalBytes", totalBytes.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CodeFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val path: String = "",
    val name: String = "",
    val directory: Boolean = false,
    val language: String = CodeLanguage.KOTLIN.name,
    val content: String = "",
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val languageEnum: CodeLanguage
        get() = CodeLanguage.fromString(language)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "projectId" to projectId,
        "path" to path.take(250),
        "name" to name.take(100),
        "directory" to directory,
        "language" to language.take(30),
        "content" to content.take(500_000),
        "sizeBytes" to sizeBytes.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class GitCommitRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val message: String = "",
    val branch: String = "main",
    val filesChanged: Long = 0L,
    val summary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("projectId", projectId)
        put("message", message.take(200))
        put("branch", branch.take(60))
        put("filesChanged", filesChanged.coerceAtLeast(0L))
        summary?.takeIf { it.isNotBlank() }?.let { put("summary", it.take(2000)) }
        put("createdAt", FieldValue.serverTimestamp())
    }
}

data class EditorTab(
    val fileId: String,
    val path: String,
    val name: String,
    val language: CodeLanguage,
    val content: String,
    val savedContent: String,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
) {
    val isDirty: Boolean get() = content != savedContent
}

enum class DiagnosticSeverity { ERROR, WARNING, INFO }

data class CodeDiagnostic(
    val line: Int,
    val column: Int,
    val message: String,
    val severity: DiagnosticSeverity,
    val filePath: String = "",
)

enum class LogLevel(val tag: String, val color: Color) {
    VERBOSE("V", Color(0xFF94A3B8)),
    DEBUG("D", Color(0xFF38BDF8)),
    INFO("I", Color(0xFF10B981)),
    WARN("W", Color(0xFFF59E0B)),
    ERROR("E", Color(0xFFEF4444)),
}

data class LogcatEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

data class DebugSessionState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val currentLine: Int = 1,
    val breakpoints: Set<Int> = emptySet(),
    val variables: Map<String, String> = emptyMap(),
    val callStack: List<String> = emptyList(),
    val outputLines: List<String> = emptyList(),
    val stepIndex: Int = 0,
)

data class TerminalLine(
    val text: String,
    val isError: Boolean = false,
    val isCommand: Boolean = false,
)

enum class BuildArtifactType(val label: String, val ext: String) {
    DEBUG_APK("Debug APK", "apk"),
    RELEASE_APK("Release APK", "apk"),
    PLAY_AAB("Play App Bundle (AAB)", "aab"),
}

data class BuildStep(
    val title: String,
    val completed: Boolean,
    val isFailed: Boolean = false,
)

data class BuildResultState(
    val isBuilding: Boolean = false,
    val artifactType: BuildArtifactType = BuildArtifactType.DEBUG_APK,
    val steps: List<BuildStep> = emptyList(),
    val consoleLogs: List<String> = emptyList(),
    val errors: List<CodeDiagnostic> = emptyList(),
    val succeeded: Boolean? = null,
    val outputFileName: String = "",
    val outputFileSizeLabel: String = "",
    val outputLocalPath: String? = null,
    val usedRemoteServer: Boolean = false,
)

data class EditorSettings(
    val fontSizeSp: Float = 14f,
    val tabWidth: Int = 4,
    val autoSave: Boolean = true,
    val autoIndent: Boolean = true,
    val showLineNumbers: Boolean = true,
    val wordWrap: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.MIDNIGHT_DARK,
    val syntaxTheme: SyntaxTheme = SyntaxTheme.MIDNIGHT_NEON,
    val uiLocale: UiLocale = UiLocale.EN,
    val cloudBuildServerUrl: String = "",
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
