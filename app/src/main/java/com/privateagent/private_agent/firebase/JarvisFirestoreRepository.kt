package com.privateagent.private_agent.firebase

import android.content.Context
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import com.privateagent.private_agent.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FsTodo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: Long = 1L,
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsCalendarEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateTimeLabel: String = "",
    val location: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val tag: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMemoryFact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fact: String = "",
    val category: String = "Preference",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsTaskHistory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val mode: String = "JARVIS",
    val status: String = "COMPLETED",
    val stepCount: Long = 0L,
    val logs: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsHermesProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val soulMd: String = "",
    val userMd: String = "",
    val agentMd: String = "",
    val userName: String = "Sir",
    val archetype: String = "butler",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class JarvisFirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private inline fun <reified T : Any> observeSubcollection(
        subcollection: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            db.collection("users").document(uid).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTodos(): Flow<List<FsTodo>> = observeSubcollection("todos")
    fun observeCalendar(): Flow<List<FsCalendarEvent>> = observeSubcollection("calendar")
    fun observeNotes(): Flow<List<FsNote>> = observeSubcollection("notes")
    fun observeMemories(): Flow<List<FsMemoryFact>> = observeSubcollection("memories")
    fun observeHistory(): Flow<List<FsTaskHistory>> = observeSubcollection("history")

    fun observeHermesProfile(): Flow<FsHermesProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/hermes"
        emitAll(
            db.collection("users").document(uid).collection("profile").document("hermes")
                .snapshots()
                .map { doc ->
                    doc.toObject(FsHermesProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTodo(title: String, notes: String = "", priority: Int = 1): Result<Unit> =
        safeWrite("todos", OperationType.CREATE) { uid ->
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty" }
            val ref = db.collection("users").document(uid).collection("todos").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "notes" to notes.trim().take(1000).ifEmpty { null },
                "priority" to priority.coerceIn(0, 2).toLong(),
                "done" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
        }

    suspend fun toggleTodo(todoId: String, done: Boolean): Result<Unit> =
        safeWrite("todos/$todoId", OperationType.UPDATE) { uid ->
            require(todoId.isNotBlank())
            db.collection("users").document(uid).collection("todos").document(todoId)
                .update(mapOf("done" to done, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun deleteTodo(todoId: String): Result<Unit> =
        safeWrite("todos/$todoId", OperationType.DELETE) { uid ->
            db.collection("users").document(uid).collection("todos").document(todoId).delete().await()
        }

    suspend fun addCalendarEvent(
        title: String,
        dateTimeLabel: String,
        location: String = "",
        notes: String = ""
    ): Result<Unit> = safeWrite("calendar", OperationType.CREATE) { uid ->
        val cleanTitle = title.trim().take(200)
        require(cleanTitle.isNotEmpty())
        val ref = db.collection("users").document(uid).collection("calendar").document()
        val payload = mapOf(
            "userId" to uid,
            "title" to cleanTitle,
            "dateTimeLabel" to dateTimeLabel.trim().take(120).ifEmpty { "Scheduled" },
            "location" to location.trim().take(200).ifEmpty { null },
            "notes" to notes.trim().take(1000).ifEmpty { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
    }

    suspend fun deleteCalendarEvent(eventId: String): Result<Unit> =
        safeWrite("calendar/$eventId", OperationType.DELETE) { uid ->
            db.collection("users").document(uid).collection("calendar").document(eventId).delete().await()
        }

    suspend fun addNote(title: String, content: String, tag: String = "General"): Result<Unit> =
        safeWrite("notes", OperationType.CREATE) { uid ->
            val ref = db.collection("users").document(uid).collection("notes").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(200).ifEmpty { "Untitled Note" },
                "content" to content.trim().take(5000),
                "tag" to tag.trim().take(60).ifEmpty { "General" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        }

    suspend fun deleteNote(noteId: String): Result<Unit> =
        safeWrite("notes/$noteId", OperationType.DELETE) { uid ->
            db.collection("users").document(uid).collection("notes").document(noteId).delete().await()
        }

    suspend fun addMemoryFact(fact: String, category: String = "Preference"): Result<Unit> =
        safeWrite("memories", OperationType.CREATE) { uid ->
            val clean = fact.trim().take(500)
            require(clean.isNotEmpty())
            val ref = db.collection("users").document(uid).collection("memories").document()
            val payload = mapOf(
                "userId" to uid,
                "fact" to clean,
                "category" to category.trim().take(60).ifEmpty { "Preference" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        }

    suspend fun deleteMemoryFact(memoryId: String): Result<Unit> =
        safeWrite("memories/$memoryId", OperationType.DELETE) { uid ->
            db.collection("users").document(uid).collection("memories").document(memoryId).delete().await()
        }

    suspend fun addHistoryEntry(
        prompt: String,
        mode: String,
        status: String,
        logs: List<String>
    ): Result<Unit> = safeWrite("history", OperationType.CREATE) { uid ->
        val safeMode = if (mode in listOf("AGENT", "CHAT", "JARVIS")) mode else "JARVIS"
        val safeStatus = if (status in listOf("RUNNING", "PAUSED", "COMPLETED", "FAILED", "CANCELLED")) status else "COMPLETED"
        val boundedLogs = logs.take(60)
        val ref = db.collection("users").document(uid).collection("history").document()
        val payload = mapOf(
            "userId" to uid,
            "prompt" to prompt.trim().take(1000).ifEmpty { "Session" },
            "mode" to safeMode,
            "status" to safeStatus,
            "stepCount" to boundedLogs.size.coerceAtMost(100).toLong(),
            "logs" to boundedLogs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
    }

    suspend fun saveHermesProfile(
        soulMd: String,
        userMd: String,
        agentMd: String,
        userName: String,
        archetype: String
    ): Result<Unit> = safeWrite("profile/hermes", OperationType.WRITE) { uid ->
        val ref = db.collection("users").document(uid).collection("profile").document("hermes")
        val existing = ref.get().await()
        if (existing.exists()) {
            ref.update(
                mapOf(
                    "soulMd" to soulMd.take(10000),
                    "userMd" to userMd.take(10000),
                    "agentMd" to agentMd.take(10000),
                    "userName" to userName.trim().take(80).ifEmpty { "Sir" },
                    "archetype" to archetype.trim().take(40).ifEmpty { "butler" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "soulMd" to soulMd.take(10000),
                    "userMd" to userMd.take(10000),
                    "agentMd" to agentMd.take(10000),
                    "userName" to userName.trim().take(80).ifEmpty { "Sir" },
                    "archetype" to archetype.trim().take(40).ifEmpty { "butler" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun safeWrite(
        subPath: String,
        op: OperationType,
        block: suspend (String) -> Unit
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val fullPath = "users/$uidPreview/$subPath"
        return try {
            val uid = requireUserId()
            block(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, fullPath)
            Result.failure(e)
        }
    }
}
