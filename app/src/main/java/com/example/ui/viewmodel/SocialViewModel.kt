package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.PostComment
import com.example.domain.model.PublicProfile
import com.example.domain.model.SocialPost
import com.example.domain.model.UiState
import com.example.repository.SocialRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val socialRepository: SocialRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeCommentPost = MutableStateFlow<SocialPost?>(null)
    val activeCommentPost: StateFlow<SocialPost?> = _activeCommentPost.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    val postsState: StateFlow<UiState<List<SocialPost>>> = socialRepository.observePublicPosts(currentUserId)
        .map<List<SocialPost>, UiState<List<SocialPost>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w("SocialVM", "Error observing posts", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل المنشورات"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profilesState: StateFlow<List<PublicProfile>> = socialRepository.observeDirectoryProfiles(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followingIds: StateFlow<Set<String>> = socialRepository.observeFollowingIds(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val commentsState: StateFlow<UiState<List<PostComment>>> = activeCommentPost
        .flatMapLatest { post ->
            if (post == null) flowOf(UiState.Success(emptyList()))
            else socialRepository.observeComments(post.id, currentUserId)
                .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    emit(UiState.Error(root.message ?: "تعذر تحميل التعليقات"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openComments(post: SocialPost?) {
        _activeCommentPost.value = post
    }

    fun createPost(
        authorName: String,
        authorPhotoUrl: String,
        governorate: String,
        content: String,
        imagePreviewBase64: String?
    ) {
        viewModelScope.launch {
            val res = socialRepository.createPost(authorName, authorPhotoUrl, governorate, content, imagePreviewBase64)
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر نشر المنشور" }
        }
    }

    fun toggleLike(post: SocialPost) {
        viewModelScope.launch {
            val res = socialRepository.toggleLike(post)
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر تحديث الإعجاب" }
        }
    }

    fun addComment(post: SocialPost, authorName: String, authorPhotoUrl: String, text: String) {
        viewModelScope.launch {
            val res = socialRepository.addComment(post, authorName, authorPhotoUrl, text)
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر إضافة التعليق" }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val res = socialRepository.deletePost(postId)
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر حذف المنشور" }
        }
    }

    fun toggleFollow(profile: PublicProfile) {
        val isFollowing = followingIds.value.contains(profile.userId)
        viewModelScope.launch {
            val res = socialRepository.toggleFollow(profile, isFollowing)
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر تحديث المتابعة" }
        }
    }

    fun clearError() {
        _actionError.value = null
    }
}
