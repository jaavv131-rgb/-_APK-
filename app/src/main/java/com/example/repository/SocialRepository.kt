package com.example.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.model.FollowRelation
import com.example.domain.model.PostComment
import com.example.domain.model.PublicProfile
import com.example.domain.model.SocialPost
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

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observePublicPosts(currentUserId: String): Flow<List<SocialPost>> = flow {
        require(currentUserId.isNotBlank())
        val path = "posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDirectoryProfiles(currentUserId: String): Flow<List<PublicProfile>> = flow {
        require(currentUserId.isNotBlank())
        val path = "public_profiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicDirectory", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        require(userId.isNotBlank())
        val path = "follows"
        emitAll(
            db.collection(path)
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FollowRelation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.targetId }
                        .toSet()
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

    fun observeComments(postId: String, currentUserId: String): Flow<List<PostComment>> = flow {
        require(postId.isNotBlank() && currentUserId.isNotBlank())
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("postId", postId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createPost(
        authorName: String,
        authorPhotoUrl: String,
        governorate: String,
        content: String,
        imagePreviewBase64: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "posts"
        return try {
            require(uid == requireUserId())
            val safeContent = content.trim().take(2000)
            require(safeContent.isNotEmpty()) { "Post content cannot be empty" }

            val docRef = db.collection(path).document()
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "عضو تورة AI" }.take(80),
                "authorPhotoUrl" to authorPhotoUrl.take(500),
                "governorate" to governorate.take(60),
                "visibility" to "public",
                "content" to safeContent,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!imagePreviewBase64.isNullOrBlank()) {
                payload["imagePreviewBase64"] = imagePreviewBase64.take(340_000)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(post: SocialPost): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val postRef = db.collection("posts").document(post.id)
        val likeRef = postRef.collection("likes").document(uid)
        return try {
            require(uid == requireUserId())
            val existingLike = likeRef.get().await()
            if (existingLike.exists()) {
                likeRef.delete().await()
                val nextCount = (post.likesCount - 1L).coerceAtLeast(0L)
                postRef.update(
                    mapOf(
                        "likesCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(false)
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                postRef.update(
                    mapOf(
                        "likesCount" to (post.likesCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postRef.path)
            Result.failure(e)
        }
    }

    suspend fun addComment(post: SocialPost, authorName: String, authorPhotoUrl: String, text: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "posts/${post.id}/comments"
        return try {
            require(uid == requireUserId())
            val safeText = text.trim().take(1000)
            require(safeText.isNotEmpty()) { "Comment cannot be empty" }
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            commentRef.set(
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorName" to authorName.ifBlank { "عضو تورة AI" }.take(80),
                    "authorPhotoUrl" to authorPhotoUrl.take(500),
                    "text" to safeText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            postRef.update(
                mapOf(
                    "commentsCount" to (post.commentsCount + 1L),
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

    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(targetProfile: PublicProfile, currentlyFollowing: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetProfile.userId == uid) return Result.success(false)
        val followId = "${uid}_${targetProfile.userId}"
        val followRef = db.collection("follows").document(followId)
        val targetRef = db.collection("public_profiles").document(targetProfile.userId)
        return try {
            require(uid == requireUserId())
            if (currentlyFollowing) {
                followRef.delete().await()
                targetRef.update(
                    mapOf(
                        "followersCount" to (targetProfile.followersCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(false)
            } else {
                followRef.set(
                    mapOf(
                        "followerId" to uid,
                        "targetId" to targetProfile.userId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                targetRef.update(
                    mapOf(
                        "followersCount" to (targetProfile.followersCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, followRef.path)
            Result.failure(e)
        }
    }
}
