package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val termsAccepted: Boolean = false,
    val photoUrl: String = "",
    val governorate: String = GeoRegion.DARAA.nameAr,
    val membershipCode: String = "",
    val bio: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val photoUrl: String = "",
    val bio: String = "",
    val governorate: String = GeoRegion.DARAA.nameAr,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val online: Boolean = false,
    val publicDirectory: Boolean = true,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)

enum class AttachmentType {
    NONE, IMAGE, FILE;

    companion object {
        fun safeParse(raw: String?): AttachmentType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val title: String = "",
    val peerName: String = "",
    val peerPhotoUrl: String = "",
    val peerOnline: Boolean = false,
    val participantIds: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val unreadCount: Long = 0L,
    val wallpaperRegion: String = GeoRegion.DARAA.key,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    val attachmentType: String = AttachmentType.NONE.name,
    val attachmentName: String = "",
    val attachmentPreview: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val governorate: String = "",
    val visibility: String = "public",
    val content: String = "",
    val imagePreviewBase64: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)

enum class TicketStatus(val labelAr: String, val labelEn: String) {
    OPEN("مفتوحة", "Open"),
    IN_PROGRESS("قيد المعالجة", "In Progress"),
    RESOLVED("تم الحل", "Resolved");

    companion object {
        fun safeParse(raw: String?): TicketStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val ticketNumber: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val title: String = "",
    val description: String = "",
    val attachmentPreviewBase64: String = "",
    val status: String = TicketStatus.OPEN.name,
    val repliesCount: Long = 0L,
    val lastReplyPreview: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportReply(
    @DocumentId val id: String = "",
    val ticketId: String = "",
    val ticketOwnerId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "USER",
    val message: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)
