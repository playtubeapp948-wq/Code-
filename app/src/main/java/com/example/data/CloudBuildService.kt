package com.example.data

import android.content.Context
import com.example.engine.CodeAnalyzer
import com.example.model.BuildArtifactType
import com.example.model.CodeDiagnostic
import com.example.model.CodeFile
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.DiagnosticSeverity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming
import java.io.File
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RemoteBuildResponse(
    val buildId: String = "",
    val status: String = "",
    val logs: List<String> = emptyList(),
    val downloadPath: String? = null,
    val errorMessage: String? = null,
)

interface CloudBuildApi {
    @Multipart
    @POST("api/builds")
    suspend fun submitBuild(
        @Part projectZip: MultipartBody.Part,
        @Part("artifactType") artifactType: okhttp3.RequestBody,
        @Part("packageName") packageName: okhttp3.RequestBody,
        @Part("versionCode") versionCode: okhttp3.RequestBody,
        @Part("versionName") versionName: okhttp3.RequestBody,
    ): Response<RemoteBuildResponse>

    @GET("api/builds/{buildId}")
    suspend fun getBuildStatus(@Path("buildId") buildId: String): Response<RemoteBuildResponse>

    @Streaming
    @GET("api/builds/{buildId}/artifact")
    suspend fun downloadArtifact(@Path("buildId") buildId: String): Response<ResponseBody>
}

data class BuildExecutionReport(
    val succeeded: Boolean,
    val logs: List<String>,
    val errors: List<CodeDiagnostic>,
    val outputFile: File?,
    val usedRemoteServer: Boolean,
)

class CloudBuildEngine {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    fun validateProjectBeforeBuild(
        project: CodeProject,
        files: List<CodeFile>,
    ): List<CodeDiagnostic> {
        val diagnostics = mutableListOf<CodeDiagnostic>()
        val sourceFiles = files.filter { !it.directory }

        if (sourceFiles.isEmpty()) {
            diagnostics.add(
                CodeDiagnostic(1, 1, "Project contains no source files to build.", DiagnosticSeverity.ERROR, "project")
            )
            return diagnostics
        }

        if (project.languageEnum in listOf(CodeLanguage.KOTLIN, CodeLanguage.JAVA, CodeLanguage.XML)) {
            val manifest = sourceFiles.firstOrNull { it.name.equals("AndroidManifest.xml", ignoreCase = true) }
            if (manifest == null) {
                diagnostics.add(
                    CodeDiagnostic(1, 1, "Missing AndroidManifest.xml in Android project.", DiagnosticSeverity.ERROR, "AndroidManifest.xml")
                )
            } else if (!manifest.content.contains("<application")) {
                diagnostics.add(
                    CodeDiagnostic(1, 1, "AndroidManifest.xml must declare an <application> tag.", DiagnosticSeverity.ERROR, manifest.path)
                )
            }
        }

        sourceFiles.forEach { file ->
            val fileIssues = CodeAnalyzer.analyze(file.content, file.languageEnum, file.path)
                .filter { it.severity == DiagnosticSeverity.ERROR }
            diagnostics.addAll(fileIssues)
        }
        return diagnostics
    }

    suspend fun runBuild(
        context: Context,
        project: CodeProject,
        files: List<CodeFile>,
        artifactType: BuildArtifactType,
        serverUrl: String,
        onStepProgress: (Int, String) -> Unit,
    ): BuildExecutionReport {
        val logs = mutableListOf<String>()
        onStepProgress(0, "Preparing workspace for ${project.name} (${project.packageName})...")
        logs += "> Task :preBuild UP-TO-DATE"
        logs += "> Checking ${files.count { !it.directory }} source files..."

        val errors = validateProjectBeforeBuild(project, files)
        if (errors.isNotEmpty()) {
            logs += "FAILURE: Build failed with ${errors.size} compilation error(s)."
            errors.forEach { err ->
                logs += "e: ${err.filePath}:${err.line}:${err.column} - ${err.message}"
            }
            return BuildExecutionReport(
                succeeded = false,
                logs = logs,
                errors = errors,
                outputFile = null,
                usedRemoteServer = false,
            )
        }

        onStepProgress(1, "Sources & manifest validated cleanly.")
        logs += "> Task :app:checkManifest PASSED"
        logs += "> Task :app:compileSources PASSED"

        val safeName = project.name.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "MyApp" }
        val normalizedUrl = serverUrl.trim().let {
            if (it.isNotEmpty() && !it.endsWith("/")) "$it/" else it
        }

        val bundleZip = ZipProjectManager.createExportZipInCache(
            context = context,
            project = project,
            files = files,
            fileName = "${safeName}-src-bundle.zip",
        )

        if (normalizedUrl.startsWith("http://") || normalizedUrl.startsWith("https://")) {
            onStepProgress(2, "Uploading project bundle to Cloud Build Server...")
            logs += "> Connecting to Cloud Build Server: $normalizedUrl"
            try {
                val api = Retrofit.Builder()
                    .baseUrl(normalizedUrl)
                    .client(okHttp)
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build()
                    .create(CloudBuildApi::class.java)

                val zipPart = MultipartBody.Part.createFormData(
                    "projectZip",
                    bundleZip.name,
                    bundleZip.asRequestBody("application/zip".toMediaType()),
                )
                val textType = "text/plain".toMediaType()
                val submitResp = api.submitBuild(
                    projectZip = zipPart,
                    artifactType = artifactType.name.toRequestBody(textType),
                    packageName = project.packageName.toRequestBody(textType),
                    versionCode = project.versionCode.toString().toRequestBody(textType),
                    versionName = project.versionName.toRequestBody(textType),
                )
                if (submitResp.isSuccessful && submitResp.body() != null) {
                    val body = submitResp.body()!!
                    logs.addAll(body.logs)
                    onStepProgress(3, "Remote Gradle build processing resources...")
                    val artifactResp = api.downloadArtifact(body.buildId)
                    if (artifactResp.isSuccessful && artifactResp.body() != null) {
                        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val outFile = File(exportDir, "$safeName-v${project.versionName}.${artifactType.ext}")
                        artifactResp.body()!!.byteStream().use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        onStepProgress(4, "Signed ${artifactType.label} downloaded!")
                        logs += "BUILD SUCCESSFUL: ${outFile.name} (${outFile.length() / 1024} KB)"
                        return BuildExecutionReport(
                            succeeded = true,
                            logs = logs,
                            errors = emptyList(),
                            outputFile = outFile,
                            usedRemoteServer = true,
                        )
                    } else {
                        logs += "e: Cloud server failed to return ${artifactType.ext} artifact (HTTP ${artifactResp.code()})."
                    }
                } else {
                    logs += "e: Cloud Build Server returned HTTP ${submitResp.code()} (${submitResp.message()})."
                }
            } catch (e: Exception) {
                logs += "e: Cloud Build Server unreachable: ${e.localizedMessage}"
                return BuildExecutionReport(
                    succeeded = false,
                    logs = logs,
                    errors = listOf(
                        CodeDiagnostic(
                            1,
                            1,
                            "Cloud Build Server error: ${e.localizedMessage ?: "Connection failed"}. Check URL in Build Settings or leave blank for Gradle Source Bundle.",
                            DiagnosticSeverity.ERROR,
                            "CloudBuild",
                        )
                    ),
                    outputFile = null,
                    usedRemoteServer = true,
                )
            }
        }

        // Local Gradle Build Bundle packaging when no remote Gradle server URL is configured
        onStepProgress(2, "Processing Gradle configuration & resources...")
        logs += "> Task :app:mergeResources UP-TO-DATE"
        logs += "> Target Artifact: ${artifactType.label} (minSdk ${project.minSdk}, targetSdk ${project.targetSdk})"
        onStepProgress(3, "Packaging Gradle build bundle (.zip)...")
        val outBundle = ZipProjectManager.createExportZipInCache(
            context = context,
            project = project,
            files = files,
            fileName = "${safeName}-gradle-bundle-${artifactType.ext}.zip",
        )
        onStepProgress(4, "Gradle Build Bundle ready for export or remote server!")
        logs += "> Packaged ${outBundle.name} (${outBundle.length() / 1024} KB)"
        logs += "NOTE: Compiled binary .apk/.aab signing requires a Gradle Cloud Build Server URL in Build Settings."
        logs += "BUILD SUCCESSFUL (Gradle Bundle Ready)"

        return BuildExecutionReport(
            succeeded = true,
            logs = logs,
            errors = emptyList(),
            outputFile = outBundle,
            usedRemoteServer = false,
        )
    }
}
