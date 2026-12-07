package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AttachmentType
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatThread
import com.example.domain.model.GeoRegion
import com.example.domain.model.PublicProfile
import com.example.domain.model.UiState
import com.example.repository.ChatRepository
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
class ChatsViewModel(
    private val chatRepository: ChatRepository,
    private val socialRepository: SocialRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    val chatsState: StateFlow<UiState<List<ChatThread>>> = chatRepository.observeChats(currentUserId)
        .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w("ChatsVM", "Error observing chats", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل المحادثات"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val directoryProfiles: StateFlow<List<PublicProfile>> = socialRepository.observeDirectoryProfiles(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w("ChatsVM", "Error observing messages", root)
                        emit(UiState.Error(root.message ?: "تعذر تحميل الرسائل"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
    }

    fun startChatWith(peer: PublicProfile?, customTitle: String?, region: GeoRegion) {
        viewModelScope.launch {
            val res = chatRepository.createOrOpenDirectChat(peer, customTitle, region)
            res.onSuccess { chatId -> _selectedChatId.value = chatId }
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر إنشاء المحادثة" }
        }
    }

    fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        attachmentType: AttachmentType = AttachmentType.NONE,
        attachmentName: String? = null,
        attachmentPreview: String? = null
    ) {
        viewModelScope.launch {
            val res = chatRepository.sendMessage(
                chatId = chat.id,
                participantIds = chat.participantIds,
                senderName = senderName,
                text = text,
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                attachmentPreview = attachmentPreview
            )
            res.onFailure { _actionError.value = it.localizedMessage ?: "فشل إرسال الرسالة" }
        }
    }

    fun updateChatWallpaper(chatId: String, region: GeoRegion) {
        viewModelScope.launch {
            chatRepository.updateChatWallpaper(chatId, region)
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            val res = chatRepository.deleteChat(chatId)
            if (res.isSuccess && _selectedChatId.value == chatId) {
                _selectedChatId.value = null
            }
            res.onFailure { _actionError.value = it.localizedMessage ?: "تعذر حذف المحادثة" }
        }
    }

    fun clearError() {
        _actionError.value = null
    }
}
