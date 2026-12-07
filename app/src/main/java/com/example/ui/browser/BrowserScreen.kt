package com.example.ui.browser

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.core.SyrianFlagView
import com.example.domain.model.BrowserTab
import com.example.domain.model.THAWRA_BROWSER_HOME_URL
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.BrowserViewModel

private data class QuickSite(val titleAr: String, val titleEn: String, val url: String)

private val QUICK_SITES = listOf(
    QuickSite("ويكيبيديا العربية", "Wikipedia Arabic", "https://ar.wikipedia.org"),
    QuickSite("أخبار العالم • الجزيرة", "Al Jazeera", "https://www.aljazeera.net"),
    QuickSite("الطقس والمناخ", "Open-Meteo", "https://open-meteo.com"),
    QuickSite("DuckDuckGo", "DuckDuckGo Search", "https://duckduckgo.com"),
    QuickSite("GitHub", "GitHub", "https://github.com")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val strings = LocalAppStrings.current

    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var addressInput by remember(activeTab.id) {
        mutableStateOf(if (activeTab.url == THAWRA_BROWSER_HOME_URL) "" else activeTab.url)
    }

    LaunchedEffect(activeTab.url) {
        addressInput = if (activeTab.url == THAWRA_BROWSER_HOME_URL) "" else activeTab.url
    }

    var showTabsDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val webViews = remember { mutableStateMapOf<String, WebView>() }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.destroy()
                }
            }
            webViews.clear()
        }
    }

    val activeWebView = webViews[activeTab.id]
    val isBookmarked = bookmarks.any { it.url == activeTab.url }

    BackHandler(enabled = activeTab.canGoBack) {
        activeWebView?.goBack()
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { existing ->
            return existing
        }
        return createConfiguredWebView(
            context = context,
            tabId = tab.id,
            isPrivate = tab.isPrivate,
            onPageStarted = { wv, url ->
                viewModel.updateTabState(
                    tabId = tab.id,
                    url = url,
                    canGoBack = wv.canGoBack(),
                    canGoForward = wv.canGoForward(),
                    isLoading = true,
                    progress = 15
                )
            },
            onPageFinished = { wv, url, title ->
                viewModel.updateTabState(
                    tabId = tab.id,
                    url = url,
                    title = title,
                    canGoBack = wv.canGoBack(),
                    canGoForward = wv.canGoForward(),
                    isLoading = false,
                    progress = 100
                )
                viewModel.recordVisit(tab.id, title, url)
            },
            onProgress = { progress ->
                viewModel.updateTabState(
                    tabId = tab.id,
                    progress = progress,
                    isLoading = progress < 100
                )
            }
        ).also { created ->
            webViews[tab.id] = created
        }
    }

    fun destroyTabWebView(tabId: String, hasMorePrivate: Boolean, wasPrivate: Boolean) {
        webViews.remove(tabId)?.let { wv ->
            runCatching {
                if (wasPrivate) {
                    wv.clearHistory()
                    wv.clearCache(true)
                    wv.clearFormData()
                }
                wv.stopLoading()
                wv.destroy()
            }
        }
        if (wasPrivate && !hasMorePrivate) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Address & Navigation Bar
        Surface(
            color = if (activeTab.isPrivate) SyrianBlack else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                SyrianFlagRibbon(height = 3.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (activeTab.isPrivate) {
                        Icon(
                            Icons.Filled.PrivacyTip,
                            contentDescription = "Private Mode",
                            tint = BasaltGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        placeholder = {
                            Text(
                                text = if (activeTab.isPrivate)
                                    (if (strings.isArabic) "تصفح خاص في THAWRA BROWSER..." else "Private browsing...")
                                else
                                    (if (strings.isArabic) "أدخل رابطًا أو ابحث..." else "Enter URL or search..."),
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val normalized = BrowserViewModel.normalizeUrlOrSearchQuery(addressInput)
                            viewModel.updateTabUrl(activeTab.id, normalized)
                            if (normalized != THAWRA_BROWSER_HOME_URL) {
                                getOrCreateWebView(activeTab).loadUrl(normalized)
                            }
                        }),
                        modifier = Modifier.weight(1f).testTag("browser_address_input")
                    )

                    // Tabs Counter Button
                    OutlinedButton(
                        onClick = { showTabsDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("browser_tabs_button")
                    ) {
                        Icon(Icons.Filled.Tab, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${tabs.size}")
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("browser_menu_button")
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "Menu",
                                tint = if (activeTab.isPrivate) SyrianWhite else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "تبويب جديد" else "New Tab") },
                                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.newTab(isPrivate = false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "تبويب تصفح خاص" else "New Private Tab") },
                                leadingIcon = { Icon(Icons.Filled.PrivacyTip, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.newTab(isPrivate = true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "المفضلة (${bookmarks.size})" else "Bookmarks (${bookmarks.size})") },
                                leadingIcon = { Icon(Icons.Filled.Bookmarks, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showBookmarksSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "سجل التصفح" else "Browsing History") },
                                leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showHistorySheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "نسخ الرابط" else "Copy URL") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    clipboard.setText(AnnotatedString(activeTab.url))
                                    Toast.makeText(context, if (strings.isArabic) "تم النسخ" else "Copied", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "مشاركة الصفحة" else "Share Page") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, activeTab.title))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (strings.isArabic) "الخصوصية ومسح البيانات" else "Privacy & Clear Data") },
                                leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = SyrianRed) },
                                onClick = {
                                    showMenu = false
                                    showPrivacyDialog = true
                                }
                            )
                        }
                    }
                }

                // Bottom quick browser controls strip inside header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iconTint = if (activeTab.isPrivate) SyrianWhite else MaterialTheme.colorScheme.onSurface
                    IconButton(
                        onClick = { activeWebView?.goBack() },
                        enabled = activeTab.canGoBack && activeTab.url != THAWRA_BROWSER_HOME_URL
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = iconTint)
                    }
                    IconButton(
                        onClick = { activeWebView?.goForward() },
                        enabled = activeTab.canGoForward && activeTab.url != THAWRA_BROWSER_HOME_URL
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", tint = iconTint)
                    }
                    IconButton(
                        onClick = { viewModel.updateTabUrl(activeTab.id, THAWRA_BROWSER_HOME_URL) }
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = "Home", tint = iconTint)
                    }
                    IconButton(
                        onClick = {
                            if (activeTab.isLoading) {
                                activeWebView?.stopLoading()
                            } else if (activeTab.url != THAWRA_BROWSER_HOME_URL) {
                                activeWebView?.reload()
                            }
                        }
                    ) {
                        Icon(
                            if (activeTab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                            contentDescription = if (activeTab.isLoading) "Stop" else "Reload",
                            tint = iconTint
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleBookmark(activeTab.title, activeTab.url, isBookmarked) },
                        enabled = activeTab.url.startsWith("http")
                    ) {
                        Icon(
                            if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) BasaltGold else iconTint
                        )
                    }
                }

                if (activeTab.isLoading && activeTab.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { activeTab.progress / 100f },
                        color = SyrianGreen,
                        modifier = Modifier.fillMaxWidth().height(3.dp)
                    )
                }
            }
        }

        // Body: Home Start Page OR Live Android WebView
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (activeTab.url == THAWRA_BROWSER_HOME_URL) {
                BrowserStartPage(
                    isPrivate = activeTab.isPrivate,
                    bookmarks = bookmarks.map { it.title to it.url },
                    onNavigateUrl = { url ->
                        val normalized = BrowserViewModel.normalizeUrlOrSearchQuery(url)
                        viewModel.updateTabUrl(activeTab.id, normalized)
                        getOrCreateWebView(activeTab).loadUrl(normalized)
                    },
                    onNewPrivateTab = { viewModel.newTab(isPrivate = true) }
                )
            } else {
                val wv = remember(activeTab.id) { getOrCreateWebView(activeTab) }
                LaunchedEffect(activeTab.id, activeTab.url) {
                    if (activeTab.url.startsWith("http") && wv.url != activeTab.url) {
                        wv.loadUrl(activeTab.url)
                    }
                }
                AndroidView(
                    factory = {
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        wv
                    },
                    update = { view ->
                        if (activeTab.url.startsWith("http") && view.url != activeTab.url && !activeTab.isLoading) {
                            view.loadUrl(activeTab.url)
                        }
                    },
                    modifier = Modifier.fillMaxSize().testTag("browser_webview")
                )
            }
        }
    }

    if (showTabsDialog) {
        AlertDialog(
            onDismissRequest = { showTabsDialog = false },
            title = { Text(if (strings.isArabic) "التبويبات المفتوحة (${tabs.size})" else "Open Tabs (${tabs.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.newTab(isPrivate = false)
                                showTabsDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "عادي" else "Normal")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.newTab(isPrivate = true)
                                showTabsDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "خاص" else "Private")
                        }
                    }

                    tabs.forEach { tab ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (tab.id == activeTab.id) SyrianGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = if (tab.id == activeTab.id) BorderStroke(1.dp, SyrianGreen) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectTab(tab.id)
                                    showTabsDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (tab.isPrivate) Icons.Filled.PrivacyTip else Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = if (tab.isPrivate) BasaltGold else SyrianGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                        Text(tab.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                IconButton(onClick = {
                                    val wasPriv = tab.isPrivate
                                    viewModel.closeTab(tab.id) { hasMore ->
                                        destroyTabWebView(tab.id, hasMore, wasPriv)
                                    }
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.delete, tint = SyrianRed)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTabsDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (strings.isArabic) "سجل التصفح" else "Browsing History",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = viewModel::clearBrowsingHistory) {
                        Text(if (strings.isArabic) "مسح السجل" else "Clear", color = SyrianRed)
                    }
                }
                if (history.isEmpty()) {
                    Text(
                        text = if (strings.isArabic) "لا يوجد سجل تصفح محفوظ." else "No browsing history saved.",
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(history, key = { it.id }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.updateTabUrl(activeTab.id, entry.url)
                                        getOrCreateWebView(activeTab).loadUrl(entry.url)
                                        showHistorySheet = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(entry.url, style = MaterialTheme.typography.labelSmall, color = SyrianGreen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (strings.isArabic) "المواقع المفضلة" else "Bookmarks",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (bookmarks.isEmpty()) {
                    Text(
                        text = if (strings.isArabic) "لم تضف أي صفحات إلى المفضلة بعد." else "No bookmarks yet.",
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.updateTabUrl(activeTab.id, bm.url)
                                        getOrCreateWebView(activeTab).loadUrl(bm.url)
                                        showBookmarksSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(bm.url, style = MaterialTheme.typography.labelSmall, color = SyrianGreen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { viewModel.removeBookmark(bm.url) }) {
                                        Icon(Icons.Filled.Close, contentDescription = strings.delete, tint = SyrianRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = SyrianGreen) },
            title = { Text(if (strings.isArabic) "إعدادات الخصوصية والتصفح" else "Browser Privacy & Data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.clearBrowsingHistory()
                            Toast.makeText(context, if (strings.isArabic) "تم مسح السجل" else "History cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isArabic) "مسح سجل التصفح" else "Clear Browsing History")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                CookieManager.getInstance().removeAllCookies(null)
                                CookieManager.getInstance().flush()
                            }
                            Toast.makeText(context, if (strings.isArabic) "تم مسح ملفات الارتباط" else "Cookies cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (strings.isArabic) "مسح ملفات تعريف الارتباط (Cookies)" else "Clear Cookies")
                    }
                    Button(
                        onClick = {
                            viewModel.clearBrowsingHistory()
                            webViews.values.forEach { wv ->
                                runCatching {
                                    wv.clearCache(true)
                                    wv.clearHistory()
                                    wv.clearFormData()
                                }
                            }
                            runCatching {
                                CookieManager.getInstance().removeAllCookies(null)
                                CookieManager.getInstance().flush()
                                WebStorage.getInstance().deleteAllData()
                            }
                            Toast.makeText(context, if (strings.isArabic) "تم مسح كافة بيانات التصفح والذاكرة المؤقتة" else "All browsing data cleared", Toast.LENGTH_SHORT).show()
                            showPrivacyDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianRed, contentColor = SyrianWhite),
                        modifier = Modifier.fillMaxWidth().testTag("browser_clear_all_data_button")
                    ) {
                        Text(if (strings.isArabic) "مسح السجل + الكوكيز + الكاش بالكامل" else "Clear History, Cookies & Cache")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun BrowserStartPage(
    isPrivate: Boolean,
    bookmarks: List<Pair<String, String>>,
    onNavigateUrl: (String) -> Unit,
    onNewPrivateTab: () -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isPrivate) SyrianBlack else MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SyrianFlagView(modifier = Modifier.size(width = 40.dp, height = 25.dp), cornerRadius = 4.dp)
                        Text(
                            text = if (isPrivate) "THAWRA BROWSER • خاص" else "THAWRA BROWSER",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isPrivate) BasaltGold else SyrianGreen
                        )
                    }
                    Text(
                        text = if (isPrivate) {
                            if (strings.isArabic)
                                "وضع التصفح الخاص مفعل: لن يتم حفظ سجل المواقع، وتُمسح بيانات الجلسة عند إغلاق التبويب."
                            else
                                "Private mode active: history is not recorded and session data clears on tab close."
                        } else {
                            if (strings.isArabic)
                                "متصفح إنترنت مدمج وآمن متعدد التبويبات مع حماية الملفات وإدارة المفضلة والسجل."
                            else
                                "Built-in multi-tab browser with file isolation, bookmarks, history, and privacy controls."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isPrivate) SyrianWhite else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isPrivate) {
                        OutlinedButton(onClick = onNewPrivateTab) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isArabic) "فتح تبويب تصفح خاص" else "Open Private Tab")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (strings.isArabic) "وصول سريع" else "Quick Access",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(QUICK_SITES) { site ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().clickable { onNavigateUrl(site.url) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = SyrianGreen)
                        Column {
                            Text(if (strings.isArabic) site.titleAr else site.titleEn, fontWeight = FontWeight.SemiBold)
                            Text(site.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (bookmarks.isNotEmpty()) {
            item {
                Text(
                    text = if (strings.isArabic) "المفضلة المحفوظة" else "Saved Bookmarks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(bookmarks.take(6)) { (title, url) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().clickable { onNavigateUrl(url) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = BasaltGold)
                        Column {
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: android.content.Context,
    tabId: String,
    isPrivate: Boolean,
    onPageStarted: (WebView, String) -> Unit,
    onPageFinished: (WebView, String, String) -> Unit,
    onProgress: (Int) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            if (isPrivate) {
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
        }
        if (isPrivate) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString().orEmpty()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (view != null && !url.isNullOrBlank()) {
                    onPageStarted(view, url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view != null && !url.isNullOrBlank()) {
                    onPageFinished(view, url, view.title.orEmpty().ifBlank { url })
                }
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgress(newProgress)
            }
        }
        tag = tabId
    }
}
