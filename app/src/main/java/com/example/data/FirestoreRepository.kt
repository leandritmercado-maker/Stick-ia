package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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
import java.text.Normalizer
import java.util.Locale

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    fun observeCustomWords(userId: String): Flow<List<CustomWord>> = flow {
        val path = "users/$userId/custom_words"
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("custom_words")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomWord::class.java,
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

    fun observeMessages(userId: String): Flow<List<ChatMessageRecord>> = flow {
        val path = "users/$userId/messages"
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessageRecord::class.java,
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

    suspend fun addCustomWord(keyword: String, reply: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/custom_words"
        return try {
            val uid = requireUserId()
            val cleanKeyword = keyword.trim()
            val cleanReply = reply.trim()
            require(cleanKeyword.length in 1..MAX_KEYWORD_LEN) {
                "Keyword must be between 1 and $MAX_KEYWORD_LEN characters."
            }
            require(cleanReply.length in 1..MAX_REPLY_LEN) {
                "Reply must be between 1 and $MAX_REPLY_LEN characters."
            }
            val docRef = db.collection("users").document(uid).collection("custom_words").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "keyword" to cleanKeyword,
                "reply" to cleanReply,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteCustomWord(wordId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/custom_words/$wordId"
        return try {
            val uid = requireUserId()
            require(wordId.isNotBlank()) { "Word ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("custom_words").document(wordId)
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

    suspend fun addMessage(
        sender: String,
        text: String,
        customReply: Boolean = false,
        errorState: Boolean = false
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val safeSender = if (sender == "USER") "USER" else "BOT"
            val boundedText = text.trim().take(MAX_MESSAGE_LEN)
            require(boundedText.isNotEmpty()) { "Message text must not be empty." }
            val docRef = db.collection("users").document(uid).collection("messages").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "sender" to safeSender,
                "text" to boundedText,
                "customReply" to customReply,
                "errorState" to errorState,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearMessagesAndSeedWelcome(welcomeText: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/unauthenticated/messages")
            return Result.failure(e)
        }
        val path = "users/$uid/messages"
        return try {
            val colRef = db.collection("users").document(uid).collection("messages")
            val existingDocs = colRef.get().await().documents
            existingDocs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            val welcomeRef = colRef.document()
            welcomeRef.set(
                mapOf(
                    "userId" to uid,
                    "sender" to "BOT",
                    "text" to welcomeText.take(MAX_MESSAGE_LEN),
                    "customReply" to false,
                    "errorState" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun findCustomMatch(userText: String, words: List<CustomWord>): CustomWord? {
        val normalizedInput = normalizeText(userText)
        if (normalizedInput.isEmpty()) return null

        // Exact normalized match takes top priority
        for (item in words) {
            val key = normalizeText(item.keyword)
            if (key.isNotEmpty() && normalizedInput == key) {
                return item
            }
        }
        // Fallback to partial substring match
        for (item in words) {
            val key = normalizeText(item.keyword)
            if (key.isNotEmpty() && normalizedInput.contains(key)) {
                return item
            }
        }
        return null
    }

    private fun normalizeText(text: String): String {
        val lowered = text.lowercase(Locale.ROOT)
        val normalized = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(normalized, "").trim()
    }

    companion object {
        const val MAX_KEYWORD_LEN = 160
        const val MAX_REPLY_LEN = 2000
        const val MAX_MESSAGE_LEN = 8000
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    }
}
