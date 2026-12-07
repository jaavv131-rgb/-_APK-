package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NotificationHelper
import com.example.domain.model.SupportReply
import com.example.domain.model.SupportTicket
import com.example.domain.model.TicketStatus
import com.example.domain.model.UiState
import com.example.repository.SupportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SupportViewModel(
    application: Application,
    private val supportRepository: SupportRepository,
    private val currentUserId: String
) : AndroidViewModel(application) {

    private val _selectedStatusFilter = MutableStateFlow<TicketStatus?>(null)
    val selectedStatusFilter: StateFlow<TicketStatus?> = _selectedStatusFilter.asStateFlow()

    private val _activeTicketId = MutableStateFlow<String?>(null)
    val activeTicketId: StateFlow<String?> = _activeTicketId.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val seenSupportSnapshots = mutableMapOf<String, Pair<Long, String>>()
    private var initialTicketsLoaded = false
    private val seenSupportReplyIds = mutableSetOf<String>()
    private var initialRepliesLoadedForTicket: String? = null

    val ticketsState: StateFlow<UiState<List<SupportTicket>>> = supportRepository.observeMyTickets(currentUserId)
        .onEach { tickets ->
            if (!initialTicketsLoaded) {
                tickets.forEach { t ->
                    seenSupportSnapshots[t.id] = t.repliesCount to t.lastReplyPreview
                }
                initialTicketsLoaded = true
            } else {
                tickets.forEach { t ->
                    val prev = seenSupportSnapshots[t.id]
                    if (prev != null && (t.repliesCount > prev.first || (t.lastReplyPreview.isNotBlank() && t.lastReplyPreview != prev.second))) {
                        if (t.status == TicketStatus.IN_PROGRESS.name || t.status == TicketStatus.RESOLVED.name) {
                            NotificationHelper.showSupportReplyNotification(
                                context = getApplication(),
                                ticketNumber = t.ticketNumber,
                                replyPreview = t.lastReplyPreview.ifBlank { "تم تحديث حالة التذكرة" },
                                notificationId = 2100 + (t.id.hashCode() and 0xFF)
                            )
                        }
                    }
                    seenSupportSnapshots[t.id] = t.repliesCount to t.lastReplyPreview
                }
            }
        }
        .map<List<SupportTicket>, UiState<List<SupportTicket>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "تعذر تحميل سجل طلبات الدعم")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeRepliesState: StateFlow<UiState<List<SupportReply>>> = _activeTicketId
        .flatMapLatest { ticketId ->
            if (ticketId.isNullOrBlank()) {
                initialRepliesLoadedForTicket = null
                flowOf(UiState.Success(emptyList()))
            } else {
                supportRepository.observeTicketReplies(ticketId, currentUserId)
                    .onEach { replies ->
                        if (initialRepliesLoadedForTicket != ticketId) {
                            replies.forEach { seenSupportReplyIds.add(it.id) }
                            initialRepliesLoadedForTicket = ticketId
                        } else {
                            replies.forEach { reply ->
                                if (reply.id !in seenSupportReplyIds) {
                                    seenSupportReplyIds.add(reply.id)
                                    if (reply.senderRole == "SUPPORT" || reply.senderId != currentUserId) {
                                        val ticketNum = (ticketsState.value as? UiState.Success)
                                            ?.data?.firstOrNull { it.id == ticketId }
                                            ?.ticketNumber ?: "SUPPORT"
                                        NotificationHelper.showSupportReplyNotification(
                                            context = getApplication(),
                                            ticketNumber = ticketNum,
                                            replyPreview = reply.message,
                                            notificationId = 2200 + (reply.id.hashCode() and 0xFF)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    .map<List<SupportReply>, UiState<List<SupportReply>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "تعذر تحميل الردود")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    fun selectStatusFilter(status: TicketStatus?) {
        _selectedStatusFilter.value = status
    }

    fun openTicket(ticketId: String) {
        _activeTicketId.value = ticketId
    }

    fun closeTicketDetail() {
        _activeTicketId.value = null
    }

    fun createTicket(
        userName: String,
        userEmail: String,
        title: String,
        description: String,
        attachmentPreviewBase64: String?,
        isArabic: Boolean,
        onCreated: (SupportTicket) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            val res = supportRepository.createTicket(
                userName = userName,
                userEmail = userEmail,
                title = title,
                description = description,
                attachmentPreviewBase64 = attachmentPreviewBase64
            )
            _isSubmitting.value = false
            res.onSuccess { created ->
                _statusMessage.value = if (isArabic)
                    "تم إرسال طلب الدعم برقم تذكرة: ${created.ticketNumber}"
                else
                    "Support ticket submitted: ${created.ticketNumber}"
                _activeTicketId.value = created.id
                onCreated(created)
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: if (isArabic) "تعذر إرسال التذكرة" else "Failed to submit ticket"
            }
        }
    }

    fun sendReply(ticket: SupportTicket, senderName: String, message: String, isArabic: Boolean) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            val res = supportRepository.addUserReply(ticket, senderName, message)
            _isSubmitting.value = false
            res.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: if (isArabic) "تعذر إرسال الرد" else "Failed to send reply"
            }
        }
    }

    fun markTicketResolved(ticketId: String, resolved: Boolean, isArabic: Boolean) {
        viewModelScope.launch {
            val nextStatus = if (resolved) TicketStatus.RESOLVED else TicketStatus.OPEN
            val res = supportRepository.updateTicketStatus(ticketId, nextStatus)
            res.onSuccess {
                _statusMessage.value = if (isArabic) {
                    if (resolved) "تم إغلاق التذكرة كمحلولة" else "تمت إعادة فتح التذكرة"
                } else {
                    if (resolved) "Ticket marked as resolved" else "Ticket reopened"
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage
            }
        }
    }

    fun deleteTicket(ticketId: String) {
        viewModelScope.launch {
            val res = supportRepository.deleteTicket(ticketId)
            res.onSuccess {
                if (_activeTicketId.value == ticketId) {
                    _activeTicketId.value = null
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage
            }
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }
}
