package com.example.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.model.AttachmentType
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatThread
import com.example.domain.model.GeoRegion
import com.example.domain.model.PublicProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeChats(userId: String): Flow<List<ChatThread>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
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

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        require(chatId.isNotBlank() && userId.isNotBlank())
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun createOrOpenDirectChat(
        peer: PublicProfile?,
        customTitle: String?,
        wallpaperRegion: GeoRegion
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(uid == requireUserId())
            val participants = if (peer != null && peer.userId != uid) {
                listOf(uid, peer.userId).sorted()
            } else {
                listOf(uid)
            }
            val chatDocId = if (participants.size == 2) {
                "dm_${participants[0].take(16)}_${participants[1].take(16)}"
            } else {
                "notes_${uid.take(24)}_${System.currentTimeMillis()}"
            }

            val existing = db.collection("chats").document(chatDocId).get().await()
            if (!existing.exists()) {
                val title = (customTitle?.takeIf { it.isNotBlank() }
                    ?: peer?.displayName?.takeIf { it.isNotBlank() }
                    ?: "ملاحظاتي المحفوظة").take(100)
                val payload = mapOf(
                    "createdBy" to uid,
                    "title" to title,
                    "peerName" to (peer?.displayName ?: title).take(80),
                    "peerPhotoUrl" to (peer?.photoUrl ?: "").take(500),
                    "peerOnline" to (peer?.online ?: true),
                    "participantIds" to participants,
                    "lastMessage" to "",
                    "lastSenderId" to uid,
                    "unreadCount" to 0L,
                    "wallpaperRegion" to wallpaperRegion.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("chats").document(chatDocId).set(payload).await()
            }
            Result.success(chatDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        participantIds: List<String>,
        senderName: String,
        text: String,
        attachmentType: AttachmentType = AttachmentType.NONE,
        attachmentName: String? = null,
        attachmentPreview: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId/messages"
        return try {
            require(uid == requireUserId())
            require(chatId.isNotBlank())
            val safeText = text.trim().take(4000)
            val safeParticipants = if (uid in participantIds) participantIds else (participantIds + uid).distinct()
            require(safeText.isNotEmpty() || attachmentType != AttachmentType.NONE) {
                "Message cannot be empty"
            }

            val msgRef = db.collection("chats").document(chatId).collection("messages").document()
            val msgPayload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "عضو تورة AI" }.take(80),
                "participantIds" to safeParticipants.take(10),
                "text" to safeText,
                "attachmentType" to attachmentType.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!attachmentName.isNullOrBlank()) {
                msgPayload["attachmentName"] = attachmentName.take(200)
            }
            if (!attachmentPreview.isNullOrBlank()) {
                msgPayload["attachmentPreview"] = attachmentPreview.take(340_000)
            }

            msgRef.set(msgPayload).await()

            val previewSummary = when {
                safeText.isNotBlank() -> safeText
                attachmentType == AttachmentType.IMAGE -> "📷 صورة مرفقة"
                attachmentType == AttachmentType.FILE -> "📎 ملف: ${attachmentName.orEmpty()}"
                else -> ""
            }.take(1000)

            db.collection("chats").document(chatId).update(
                mapOf(
                    "lastMessage" to previewSummary,
                    "lastSenderId" to uid,
                    "unreadCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChatWallpaper(chatId: String, region: GeoRegion): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "wallpaperRegion" to region.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
