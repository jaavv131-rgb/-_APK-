package com.example.ui.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BrowserBookmarkEntity
import com.example.data.local.BrowserHistoryEntity
import com.example.data.local.SearchAndBrowserDao
import com.example.domain.model.BrowserTab
import com.example.domain.model.THAWRA_BROWSER_HOME_URL
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.UUID

class BrowserViewModel(
    private val dao: SearchAndBrowserDao
) : ViewModel() {

    private val initialTab = BrowserTab(
        id = UUID.randomUUID().toString(),
        title = "THAWRA BROWSER",
        url = THAWRA_BROWSER_HOME_URL,
        isPrivate = false
    )

    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    val history: StateFlow<List<BrowserHistoryEntity>> = dao.observeBrowserHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bookmarks: StateFlow<List<BrowserBookmarkEntity>> = dao.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun activeTab(): BrowserTab? = _tabs.value.firstOrNull { it.id == _activeTabId.value }

    fun selectTab(tabId: String) {
        if (_tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
        }
    }

    fun newTab(url: String = THAWRA_BROWSER_HOME_URL, isPrivate: Boolean = false): String {
        val tab = BrowserTab(
            id = UUID.randomUUID().toString(),
            title = if (isPrivate) "تصفح خاص" else "THAWRA BROWSER",
            url = url,
            isPrivate = isPrivate
        )
        _tabs.value = _tabs.value + tab
        _activeTabId.value = tab.id
        return tab.id
    }

    fun openUrlInActiveOrNewTab(rawInput: String) {
        val normalized = normalizeUrlOrSearchQuery(rawInput)
        val current = activeTab()
        if (current == null) {
            newTab(url = normalized, isPrivate = false)
        } else {
            updateTabUrl(current.id, normalized)
        }
    }

    fun closeTab(tabId: String, onPrivateTabClosed: (hasRemainingPrivateTabs: Boolean) -> Unit = {}) {
        val closing = _tabs.value.firstOrNull { it.id == tabId }
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab(
                id = UUID.randomUUID().toString(),
                title = "THAWRA BROWSER",
                url = THAWRA_BROWSER_HOME_URL,
                isPrivate = false
            )
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                _activeTabId.value = remaining.last().id
            }
        }
        if (closing?.isPrivate == true) {
            val hasMorePrivate = _tabs.value.any { it.isPrivate }
            onPrivateTabClosed(hasMorePrivate)
        }
    }

    fun updateTabUrl(tabId: String, url: String) {
        _tabs.value = _tabs.value.map { tab ->
            if (tab.id == tabId) tab.copy(url = url) else tab
        }
    }

    fun updateTabState(
        tabId: String,
        url: String? = null,
        title: String? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
        isLoading: Boolean? = null,
        progress: Int? = null
    ) {
        _tabs.value = _tabs.value.map { tab ->
            if (tab.id == tabId) {
                tab.copy(
                    url = url ?: tab.url,
                    title = title ?: tab.title,
                    canGoBack = canGoBack ?: tab.canGoBack,
                    canGoForward = canGoForward ?: tab.canGoForward,
                    isLoading = isLoading ?: tab.isLoading,
                    progress = progress ?: tab.progress
                )
            } else tab
        }
    }

    fun recordVisit(tabId: String, title: String, url: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isPrivate) return
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        viewModelScope.launch {
            dao.insertBrowserHistory(
                BrowserHistoryEntity(
                    title = title.ifBlank { url }.take(140),
                    url = url.take(1000),
                    visitedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleBookmark(title: String, url: String, currentlyBookmarked: Boolean) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        viewModelScope.launch {
            if (currentlyBookmarked) {
                dao.deleteBookmarkByUrl(url)
            } else {
                dao.insertBookmark(
                    BrowserBookmarkEntity(
                        title = title.ifBlank { url }.take(120),
                        url = url.take(1000)
                    )
                )
            }
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch { dao.deleteBookmarkByUrl(url) }
    }

    fun clearBrowsingHistory() {
        viewModelScope.launch { dao.clearBrowserHistory() }
    }

    companion object {
        fun normalizeUrlOrSearchQuery(rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty() || trimmed == THAWRA_BROWSER_HOME_URL) {
                return THAWRA_BROWSER_HOME_URL
            }
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return trimmed
            }
            if (!trimmed.contains(" ") && trimmed.contains(".") &&
                Patterns.WEB_URL.matcher("https://$trimmed").matches()
            ) {
                return "https://$trimmed"
            }
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            return "https://duckduckgo.com/?q=$encoded"
        }
    }
}
