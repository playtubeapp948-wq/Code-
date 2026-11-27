package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CodeFile
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import com.example.model.GitCommitRecord
import com.example.model.ProjectTemplates
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class IdeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeProjects(userId: String): Flow<List<CodeProject>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CodeProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeProjectFiles(userId: String, projectId: String): Flow<List<CodeFile>> = flow {
        require(userId.isNotBlank() && projectId.isNotBlank()) { "IDs must not be blank" }
        val path = "users/$userId/projects/$projectId/files"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("files")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CodeFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<CodeFile> { !it.directory }.thenBy { it.path.lowercase() })
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeProjectCommits(userId: String, projectId: String): Flow<List<GitCommitRecord>> = flow {
        require(userId.isNotBlank() && projectId.isNotBlank()) { "IDs must not be blank" }
        val path = "users/$userId/projects/$projectId/commits"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("commits")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GitCommitRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        preferredLanguage: String? = null,
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Developer" },
                    email = email,
                    preferredLanguage = preferredLanguage ?: "English",
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        bio: String?,
        preferredLanguage: String?,
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val updates = buildMap<String, Any> {
                put("displayName", cleanName)
                put("bio", (bio ?: "").trim().take(240))
                put("preferredLanguage", (preferredLanguage ?: "English").take(32))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createProjectWithFiles(
        name: String,
        packageName: String,
        language: CodeLanguage,
        template: String,
        folderGroup: String? = null,
        starterFiles: List<Triple<String, Boolean, String>>? = null,
    ): Result<String> {
        var docPath = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Project name is required" }
            val cleanPkg = packageName.trim().take(120)
            require(cleanPkg.length >= 3) { "Package name must be at least 3 characters" }

            val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            docPath = "users/$uid/projects/$projectId"

            val files = starterFiles ?: ProjectTemplates.generateStarterFiles(
                projectName = cleanName,
                packageName = cleanPkg,
                language = language,
                template = template,
            )
            val nonDirFiles = files.filter { !it.second }
            val totalBytes = nonDirFiles.sumOf { it.third.toByteArray().size.toLong() }

            val project = CodeProject(
                userId = uid,
                name = cleanName,
                packageName = cleanPkg,
                language = language.name,
                template = template.take(60),
                folderGroup = folderGroup?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                minSdk = 24L,
                targetSdk = 36L,
                versionCode = 1L,
                versionName = "1.0.0",
                dependencies = listOf(
                    "androidx.core:core-ktx:1.15.0",
                    "androidx.compose.material3:material3:1.3.1",
                ),
                fileCount = nonDirFiles.size.toLong(),
                totalBytes = totalBytes,
            )

            val projectRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            val batch = db.batch()
            batch.set(projectRef, project.toCreateMap())

            files.forEach { (path, isDir, content) ->
                val fileId = "file_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val fileName = path.substringAfterLast('/')
                val fileLang = if (isDir) "FOLDER" else CodeLanguage.detectFromPath(path).name
                val codeFile = CodeFile(
                    userId = uid,
                    projectId = projectId,
                    path = path.take(250),
                    name = fileName.take(100),
                    directory = isDir,
                    language = fileLang,
                    content = content.take(500_000),
                    sizeBytes = if (isDir) 0L else content.toByteArray().size.toLong(),
                )
                batch.set(projectRef.collection("files").document(fileId), codeFile.toCreateMap())
            }

            val commitId = "commit_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val initialCommit = GitCommitRecord(
                userId = uid,
                projectId = projectId,
                message = "Initial project creation ($template)",
                branch = "main",
                filesChanged = nonDirFiles.size.toLong(),
                summary = nonDirFiles.joinToString(", ") { it.first }.take(1800),
            )
            batch.set(projectRef.collection("commits").document(commitId), initialCommit.toCreateMap())
            batch.commit().await()

            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProjectMetadata(
        projectId: String,
        updates: Map<String, Any>,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID is required" }
            docPath = "users/$uid/projects/$projectId"
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID is required" }
            docPath = "users/$uid/projects/$projectId"
            val projectRef = db.collection("users").document(uid).collection("projects").document(projectId)
            val files = projectRef.collection("files").get().await()
            val commits = projectRef.collection("commits").get().await()
            val batch = db.batch()
            files.documents.forEach { batch.delete(it.reference) }
            commits.documents.forEach { batch.delete(it.reference) }
            batch.delete(projectRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createFileOrFolder(
        projectId: String,
        path: String,
        isDirectory: Boolean,
        content: String,
    ): Result<String> {
        var docPath = "users/unauthenticated/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val cleanPath = path.trim().trimStart('/').take(250)
            require(cleanPath.isNotEmpty()) { "File path cannot be empty" }
            val fileId = "file_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            docPath = "users/$uid/projects/$projectId/files/$fileId"
            val fileName = cleanPath.substringAfterLast('/').take(100)
            val lang = if (isDirectory) "FOLDER" else CodeLanguage.detectFromPath(cleanPath).name
            val codeFile = CodeFile(
                userId = uid,
                projectId = projectId,
                path = cleanPath,
                name = fileName,
                directory = isDirectory,
                language = lang,
                content = if (isDirectory) "" else content.take(500_000),
                sizeBytes = if (isDirectory) 0L else content.toByteArray().size.toLong(),
            )
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("files").document(fileId)
                .set(codeFile.toCreateMap())
                .await()
            Result.success(fileId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveFileContent(
        projectId: String,
        fileId: String,
        content: String,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId/files/$fileId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank() && fileId.isNotBlank()) { "IDs required" }
            docPath = "users/$uid/projects/$projectId/files/$fileId"
            val safeContent = content.take(500_000)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("files").document(fileId)
                .update(
                    mapOf(
                        "content" to safeContent,
                        "sizeBytes" to safeContent.toByteArray().size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameFileOrFolder(
        projectId: String,
        target: CodeFile,
        newName: String,
        allFiles: List<CodeFile>,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId/files/${target.id}"
        return try {
            val uid = requireUserId()
            val cleanName = newName.trim().replace("/", "").take(100)
            require(cleanName.isNotEmpty()) { "New name cannot be empty" }
            val parentPrefix = target.path.substringBeforeLast('/', "")
            val newPath = if (parentPrefix.isEmpty()) cleanName else "$parentPrefix/$cleanName"
            val filesRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("files")
            docPath = filesRef.document(target.id).path

            val batch = db.batch()
            val newLang = if (target.directory) "FOLDER" else CodeLanguage.detectFromPath(newPath).name
            batch.update(
                filesRef.document(target.id),
                mapOf(
                    "name" to cleanName,
                    "path" to newPath.take(250),
                    "language" to newLang,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (target.directory) {
                val oldPrefix = "${target.path}/"
                val newDirPrefix = "$newPath/"
                allFiles.filter { it.path.startsWith(oldPrefix) }.forEach { child ->
                    val updatedChildPath = newDirPrefix + child.path.removePrefix(oldPrefix)
                    batch.update(
                        filesRef.document(child.id),
                        mapOf(
                            "path" to updatedChildPath.take(250),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFileOrFolder(
        projectId: String,
        target: CodeFile,
        allFiles: List<CodeFile>,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId/files/${target.id}"
        return try {
            val uid = requireUserId()
            val filesRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("files")
            docPath = filesRef.document(target.id).path
            val batch = db.batch()
            batch.delete(filesRef.document(target.id))
            if (target.directory) {
                val prefix = "${target.path}/"
                allFiles.filter { it.path.startsWith(prefix) }.forEach { child ->
                    batch.delete(filesRef.document(child.id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncProjectStats(projectId: String, files: List<CodeFile>): Result<Unit> {
        val nonDir = files.filter { !it.directory }
        val totalBytes = nonDir.sumOf { it.sizeBytes }
        return updateProjectMetadata(
            projectId = projectId,
            updates = mapOf(
                "fileCount" to nonDir.size.toLong(),
                "totalBytes" to totalBytes,
            )
        )
    }

    suspend fun createGitCommit(
        projectId: String,
        message: String,
        branch: String,
        filesChanged: Int,
        summary: String,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/projects/$projectId/commits"
        return try {
            val uid = requireUserId()
            val cleanMsg = message.trim().take(200)
            require(cleanMsg.isNotEmpty()) { "Commit message is required" }
            val commitId = "commit_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            docPath = "users/$uid/projects/$projectId/commits/$commitId"
            val commit = GitCommitRecord(
                userId = uid,
                projectId = projectId,
                message = cleanMsg,
                branch = branch.trim().ifBlank { "main" }.take(60),
                filesChanged = filesChanged.coerceAtLeast(0).toLong(),
                summary = summary.take(2000),
            )
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("commits").document(commitId)
                .set(commit.toCreateMap())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
