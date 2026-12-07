package com.example.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.model.SupportReply
import com.example.domain.model.SupportTicket
import com.example.domain.model.TicketStatus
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
import java.util.UUID

class SupportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in to access support tickets.")

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "support_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeTicketReplies(ticketId: String, userId: String): Flow<List<SupportReply>> = flow {
        require(ticketId.isNotBlank() && userId.isNotBlank())
        val path = "support_tickets/$ticketId/replies"
        emitAll(
            db.collection("support_tickets").document(ticketId).collection("replies")
                .whereEqualTo("ticketOwnerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SupportReply::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createTicket(
        userName: String,
        userEmail: String,
        title: String,
        description: String,
        attachmentPreviewBase64: String? = null
    ): Result<SupportTicket> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "support_tickets"
        return try {
            require(uid == requireUserId())
            val cleanTitle = title.trim().take(140)
            val cleanDesc = description.trim().take(3000)
            require(cleanTitle.isNotEmpty()) { "Ticket title must not be empty" }
            require(cleanDesc.isNotEmpty()) { "Ticket description must not be empty" }

            val docRef = db.collection(path).document()
            val ticketCode = generateTicketNumber()
            val safeName = userName.trim().ifBlank { "عضو تورة AI" }.take(80)
            val safeEmail = userEmail.trim().take(120)

            val payload = mutableMapOf<String, Any>(
                "ticketNumber" to ticketCode,
                "userId" to uid,
                "userName" to safeName,
                "userEmail" to safeEmail,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "status" to TicketStatus.OPEN.name,
                "repliesCount" to 0L,
                "lastReplyPreview" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!attachmentPreviewBase64.isNullOrBlank()) {
                payload["attachmentPreviewBase64"] = attachmentPreviewBase64.take(340_000)
            }

            docRef.set(payload).await()

            Result.success(
                SupportTicket(
                    id = docRef.id,
                    ticketNumber = ticketCode,
                    userId = uid,
                    userName = safeName,
                    userEmail = safeEmail,
                    title = cleanTitle,
                    description = cleanDesc,
                    attachmentPreviewBase64 = attachmentPreviewBase64?.take(340_000).orEmpty(),
                    status = TicketStatus.OPEN.name,
                    repliesCount = 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addUserReply(
        ticket: SupportTicket,
        senderName: String,
        message: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "support_tickets/${ticket.id}/replies"
        return try {
            require(uid == requireUserId())
            require(ticket.id.isNotBlank())
            val cleanMsg = message.trim().take(2000)
            require(cleanMsg.isNotEmpty()) { "Reply message cannot be empty" }

            val replyRef = db.collection("support_tickets").document(ticket.id)
                .collection("replies").document()
            val payload = mapOf(
                "ticketId" to ticket.id,
                "ticketOwnerId" to ticket.userId.ifBlank { uid },
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "عضو تورة AI" }.take(80),
                "senderRole" to "USER",
                "message" to cleanMsg,
                "createdAt" to FieldValue.serverTimestamp()
            )
            replyRef.set(payload).await()

            val nextStatus = if (ticket.status == TicketStatus.RESOLVED.name) {
                TicketStatus.OPEN.name
            } else {
                ticket.status.ifBlank { TicketStatus.OPEN.name }
            }

            db.collection("support_tickets").document(ticket.id).update(
                mapOf(
                    "status" to nextStatus,
                    "repliesCount" to ticket.repliesCount + 1L,
                    "lastReplyPreview" to cleanMsg.take(500),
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

    suspend fun updateTicketStatus(ticketId: String, status: TicketStatus): Result<Unit> {
        val path = "support_tickets/$ticketId"
        return try {
            requireUserId()
            db.collection("support_tickets").document(ticketId).update(
                mapOf(
                    "status" to status.name,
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

    suspend fun deleteTicket(ticketId: String): Result<Unit> {
        val path = "support_tickets/$ticketId"
        return try {
            requireUserId()
            db.collection("support_tickets").document(ticketId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun generateTicketNumber(): String {
            val suffix = UUID.randomUUID().toString()
                .replace("-", "")
                .take(6)
                .uppercase()
            return "THW-TKT-$suffix"
        }
    }
}
