package com.example.data.firebase

import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.CodeProject
import com.example.data.model.Conversation
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectTemplateType
import com.example.data.model.StudioThemeMode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing cloud workspace.")

    private fun safeDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun usersDoc(uid: String) = db.collection("users").document(uid)
    private fun projectsCol(uid: String) = usersDoc(uid).collection("projects")
    private fun filesCol(uid: String, projectId: String) =
        projectsCol(uid).document(projectId).collection("files")
    private fun conversationsCol(uid: String) = usersDoc(uid).collection("conversations")
    private fun messagesCol(uid: String, conversationId: String) =
        conversationsCol(uid).document(conversationId).collection("messages")

    // -------- User Profile --------

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            usersDoc(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowError(error, userId, OperationType.GET, path); throw error }
        )
    }

    suspend fun ensureProfile(
        displayName: String,
        language: AppLanguage = AppLanguage.ENGLISH,
        themeMode: StudioThemeMode = StudioThemeMode.CYBER_DARK,
        selectedModel: String = "",
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = usersDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(100),
                    "language" to language.code,
                    "themeMode" to themeMode.key,
                    "selectedModel" to selectedModel.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        language: AppLanguage? = null,
        themeMode: StudioThemeMode? = null,
        selectedModel: String? = null,
        displayName: String? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            language?.let { updates["language"] = it.code }
            themeMode?.let { updates["themeMode"] = it.key }
            selectedModel?.let { updates["selectedModel"] = it.take(120) }
            displayName?.let { updates["displayName"] = it.take(100) }
            usersDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------- Projects --------

    fun observeProjects(userId: String): Flow<List<CodeProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            projectsCol(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CodeProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, userId, OperationType.LIST, path); throw error }
        )
    }

    suspend fun createProjectWithFiles(
        name: String,
        description: String,
        templateType: ProjectTemplateType,
        entryFile: String,
        initialFiles: List<Triple<String, String, String>>, // (path, language, content)
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Project name cannot be empty." }
            val safeEntry = sanitizeRelativePath(entryFile).ifBlank { "index.html" }.take(120)
            val projectId = safeDocId("proj")
            path = "users/$uid/projects/$projectId"

            val batch = db.batch()
            val projRef = projectsCol(uid).document(projectId)
            val projPayload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(500),
                "templateType" to templateType.name,
                "entryFile" to safeEntry,
                "fileCount" to initialFiles.size.coerceIn(0, 200).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(projRef, projPayload)

            initialFiles.take(200).forEach { (filePath, lang, content) ->
                val cleanPath = sanitizeRelativePath(filePath)
                if (cleanPath.isNotEmpty() && content.length <= 300_000) {
                    val fileRef = filesCol(uid, projectId).document(safeDocId("file"))
                    batch.set(
                        fileRef,
                        mapOf(
                            "userId" to uid,
                            "projectId" to projectId,
                            "path" to cleanPath.take(200),
                            "language" to lang.take(32).ifBlank { "plaintext" },
                            "content" to content,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameProject(projectId: String, newName: String, newDescription: String? = null): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val cleanName = newName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Project name cannot be empty." }
            path = "users/$uid/projects/$projectId"
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            newDescription?.let { updates["description"] = it.trim().take(500) }
            projectsCol(uid).document(projectId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/projects/$projectId"
            val fileDocs = filesCol(uid, projectId).get().await().documents
            fileDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            projectsCol(uid).document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------- Project Files --------

    fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectFile>> = flow {
        val path = "users/$userId/projects/$projectId/files"
        emitAll(
            filesCol(userId, projectId)
                .orderBy("path", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, userId, OperationType.LIST, path); throw error }
        )
    }

    suspend fun getProjectFilesOnce(projectId: String): Result<List<ProjectFile>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            path = "users/$uid/projects/$projectId/files"
            val snap = filesCol(uid, projectId)
                .orderBy("path", Query.Direction.ASCENDING)
                .get()
                .await()
            val list = snap.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertProjectFile(
        projectId: String,
        existingFileId: String?,
        filePath: String,
        language: String,
        content: String,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files"
        return try {
            val uid = requireUserId()
            val cleanPath = sanitizeRelativePath(filePath).take(200)
            require(cleanPath.isNotEmpty()) { "File path cannot be empty." }
            require(content.length <= 300_000) { "File exceeds 300 KB editor limit." }
            val cleanLang = language.take(32).ifBlank { detectLanguage(cleanPath) }

            val fileId = existingFileId ?: safeDocId("file")
            path = "users/$uid/projects/$projectId/files/$fileId"
            val docRef = filesCol(uid, projectId).document(fileId)

            if (existingFileId != null) {
                docRef.update(
                    mapOf(
                        "path" to cleanPath,
                        "language" to cleanLang,
                        "content" to content,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "projectId" to projectId,
                        "path" to cleanPath,
                        "language" to cleanLang,
                        "content" to content,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                val count = filesCol(uid, projectId).get().await().size().coerceIn(0, 200).toLong()
                projectsCol(uid).document(projectId).update(
                    mapOf(
                        "fileCount" to count,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(fileId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectFile(projectId: String, fileId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId/files/$fileId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/projects/$projectId/files/$fileId"
            filesCol(uid, projectId).document(fileId).delete().await()
            val count = filesCol(uid, projectId).get().await().size().coerceIn(0, 200).toLong()
            projectsCol(uid).document(projectId).update(
                mapOf(
                    "fileCount" to count,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------- Conversations & Messages --------

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val path = "users/$userId/conversations"
        emitAll(
            conversationsCol(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, userId, OperationType.LIST, path); throw error }
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/conversations/$conversationId/messages"
        emitAll(
            messagesCol(userId, conversationId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, userId, OperationType.LIST, path); throw error }
        )
    }

    suspend fun createConversation(
        title: String,
        model: String,
        projectId: String,
        language: AppLanguage,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val convId = safeDocId("conv")
            path = "users/$uid/conversations/$convId"
            conversationsCol(uid).document(convId).set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "New Chat" }.take(120),
                    "model" to model.take(100),
                    "projectId" to projectId.take(128),
                    "language" to language.code,
                    "messageCount" to 0L,
                    "lastMessagePreview" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        content: String,
        actionType: String,
        model: String,
        inputTokens: Long = 0L,
        outputTokens: Long = 0L,
        newTitleIfFirst: String? = null,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val msgId = safeDocId("msg")
            val safeRole = if (role == "assistant") "assistant" else "user"
            val safeContent = content.ifBlank { "(empty)" }.take(100_000)
            path = "users/$uid/conversations/$conversationId/messages/$msgId"

            messagesCol(uid, conversationId).document(msgId).set(
                mapOf(
                    "userId" to uid,
                    "conversationId" to conversationId,
                    "role" to safeRole,
                    "content" to safeContent,
                    "actionType" to actionType.take(32),
                    "model" to model.take(100),
                    "inputTokens" to inputTokens.coerceIn(0L, 10_000_000L),
                    "outputTokens" to outputTokens.coerceIn(0L, 10_000_000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val convRef = conversationsCol(uid).document(conversationId)
            val snap = convRef.get().await()
            if (snap.exists()) {
                val prevCount = (snap.getLong("messageCount") ?: 0L).coerceIn(0L, 1999L)
                val updates = mutableMapOf<String, Any>(
                    "messageCount" to (prevCount + 1L),
                    "lastMessagePreview" to safeContent.replace("\n", " ").take(180),
                    "model" to model.take(100),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (newTitleIfFirst != null && prevCount == 0L) {
                    updates["title"] = newTitleIfFirst.trim().take(120).ifBlank { "New Chat" }
                }
                convRef.update(updates).await()
            }
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/conversations/$conversationId"
            val msgs = messagesCol(uid, conversationId).get().await().documents
            msgs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            conversationsCol(uid).document(conversationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        fun sanitizeRelativePath(raw: String): String {
            return raw.replace('\\', '/')
                .split('/')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "." && it != ".." }
                .joinToString("/")
        }

        fun detectLanguage(path: String): String {
            return when (path.substringAfterLast('.', "").lowercase()) {
                "html", "htm" -> "html"
                "css", "scss" -> "css"
                "js", "mjs", "cjs", "jsx" -> "javascript"
                "ts", "tsx" -> "typescript"
                "json" -> "json"
                "md", "markdown" -> "markdown"
                "kt", "kts" -> "kotlin"
                "java" -> "java"
                "py" -> "python"
                "xml", "svg" -> "xml"
                "sql" -> "sql"
                "sh", "bash" -> "bash"
                else -> "plaintext"
            }
        }
    }
}
