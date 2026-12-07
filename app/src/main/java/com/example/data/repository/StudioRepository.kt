package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ProjectStatus
import com.example.data.model.StudioLogEntry
import com.example.data.model.StudioSettings
import com.example.data.model.VideoProject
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

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProjects(userId: String): Flow<List<VideoProject>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLogs(userId: String): Flow<List<StudioLogEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/logs"
        emitAll(
            db.collection("users").document(userId).collection("logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudioLogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<StudioSettings?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/settings/studio"
        emitAll(
            db.collection("users").document(userId).collection("settings").document("studio")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StudioSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProject(project: VideoProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("projects")
            val isNew = project.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(project.id)
            docPath = docRef.path

            val safeTitle = project.title.trim().take(160).ifBlank { "Untitled Motion Project" }
            val safeStatus = ProjectStatus.safeParse(project.status).name
            val safeThumb = project.imageThumbBase64.take(440_000)

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "imageThumbBase64" to safeThumb,
                    "imageWidth" to project.imageWidth.coerceIn(0L, 16384L),
                    "imageHeight" to project.imageHeight.coerceIn(0L, 16384L),
                    "userPrompt" to project.userPrompt.take(4000),
                    "professionalPrompt" to project.professionalPrompt.take(8000),
                    "style" to project.style.take(80).ifBlank { "Cinematic Movie" },
                    "aspectRatio" to project.aspectRatio.take(10).ifBlank { "16:9" },
                    "durationSeconds" to project.durationSeconds.coerceIn(1L, 60L),
                    "resolution" to project.resolution.lowercase().take(10).ifBlank { "720p" },
                    "quality" to project.quality.take(40).ifBlank { "High Quality" },
                    "audioMode" to project.audioMode.take(40).ifBlank { "Native AI Audio" },
                    "providerId" to project.providerId.take(60).ifBlank { "gemini_omni" },
                    "modelName" to project.modelName.take(100).ifBlank { "gemini-omni-1.2-flash" },
                    "status" to safeStatus,
                    "videoUri" to project.videoUri?.take(2048),
                    "interactionId" to project.interactionId?.take(256),
                    "analysisSummary" to project.analysisSummary.take(6000),
                    "motionPlanSummary" to project.motionPlanSummary.take(6000),
                    "revisionCount" to project.revisionCount.coerceIn(0L, 1000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to safeTitle,
                    "userPrompt" to project.userPrompt.take(4000),
                    "professionalPrompt" to project.professionalPrompt.take(8000),
                    "style" to project.style.take(80).ifBlank { "Cinematic Movie" },
                    "aspectRatio" to project.aspectRatio.take(10).ifBlank { "16:9" },
                    "durationSeconds" to project.durationSeconds.coerceIn(1L, 60L),
                    "resolution" to project.resolution.lowercase().take(10).ifBlank { "720p" },
                    "quality" to project.quality.take(40).ifBlank { "High Quality" },
                    "audioMode" to project.audioMode.take(40).ifBlank { "Native AI Audio" },
                    "providerId" to project.providerId.take(60).ifBlank { "gemini_omni" },
                    "modelName" to project.modelName.take(100).ifBlank { "gemini-omni-1.2-flash" },
                    "status" to safeStatus,
                    "analysisSummary" to project.analysisSummary.take(6000),
                    "motionPlanSummary" to project.motionPlanSummary.take(6000),
                    "revisionCount" to project.revisionCount.coerceIn(0L, 1000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                project.videoUri?.take(2048)?.let { updates["videoUri"] = it }
                project.interactionId?.take(256)?.let { updates["interactionId"] = it }
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearProjectVideo(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "videoUri" to FieldValue.delete(),
                    "interactionId" to FieldValue.delete(),
                    "status" to ProjectStatus.DRAFT.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addLog(
        level: String,
        source: String,
        modelName: String,
        message: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/logs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("logs").document()
            docPath = docRef.path
            val safeLevel = if (level in listOf("INFO", "WARN", "ERROR")) level else "INFO"
            val safeSource = if (source in listOf("GEMINI_AI", "VIDEO_API", "FIRESTORE")) source else "GEMINI_AI"
            val payload = mapOf(
                "userId" to uid,
                "level" to safeLevel,
                "source" to safeSource,
                "modelName" to modelName.take(100).ifBlank { "gemini-4-hydrogen" },
                "message" to message.take(2000).ifBlank { "Event logged" },
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStudioSettings(settings: StudioSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/studio"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("settings").document("studio")
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "providerId" to settings.providerId.take(60).ifBlank { "gemini_omni" },
                "defaultModel" to settings.defaultModel.take(100).ifBlank { "gemini-omni-1.2-flash" },
                "customBaseUrl" to settings.customBaseUrl.take(512),
                "defaultAspectRatio" to settings.defaultAspectRatio.ifBlank { "16:9" },
                "defaultResolution" to settings.defaultResolution.ifBlank { "720p" },
                "defaultQuality" to settings.defaultQuality.ifBlank { "High Quality" },
                "defaultAudioMode" to settings.defaultAudioMode.ifBlank { "Native AI Audio" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
