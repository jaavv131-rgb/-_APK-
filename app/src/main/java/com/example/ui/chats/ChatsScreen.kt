package com.example.ui.chats

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.ExportPayload
import com.example.core.LandmarkBackdrop
import com.example.core.LocalAppStrings
import com.example.core.NotificationHelper
import com.example.domain.model.AttachmentType
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatThread
import com.example.domain.model.GeoRegion
import com.example.domain.model.PublicProfile
import com.example.domain.model.UiState
import com.example.ui.common.ExportBottomSheet
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianGreenLight
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.ChatsViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatsScreen(
    viewModel: ChatsViewModel,
    currentUserId: String,
    currentUserName: String,
    activeRegion: GeoRegion,
    chatWallpaperEnabled: Boolean,
    compactDensity: Boolean
) {
    val strings = LocalAppStrings.current
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val directory by viewModel.directoryProfiles.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    var showNewChatDialog by remember { mutableStateOf(false) }
    var chatPendingDelete by remember { mutableStateOf<ChatThread?>(null) }

    val selectedChat = remember(chatsState, selectedChatId) {
        (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedChatId }
    }

    if (selectedChat != null) {
        BackHandler { viewModel.selectChat(null) }
        ChatDetailScreen(
            chat = selectedChat,
            messagesState = messagesState,
            currentUserId = currentUserId,
            currentUserName = currentUserName,
            activeRegion = activeRegion,
            chatWallpaperEnabled = chatWallpaperEnabled,
            compactDensity = compactDensity,
            onBack = { viewModel.selectChat(null) },
            onSendMessage = { text, type, name, preview ->
                viewModel.sendMessage(selectedChat, currentUserName, text, type, name, preview)
            },
            onChangeWallpaper = { region -> viewModel.updateChatWallpaper(selectedChat.id, region) }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text(strings.search) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("chats_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (!actionError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(actionError.orEmpty(), modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearError) { Text("OK") }
                    }
                }
            }

            when (val state = chatsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SyrianGreen)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(state.data, searchQuery) {
                        if (searchQuery.isBlank()) state.data
                        else state.data.filter {
                            it.title.contains(searchQuery, ignoreCase = true) ||
                                it.peerName.contains(searchQuery, ignoreCase = true) ||
                                it.lastMessage.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = SyrianGreen,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = if (strings.isArabic) "لا توجد محادثات حقيقية بعد" else "No conversations yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (strings.isArabic)
                                        "اضغط + لبدء محادثة حقيقية مع عضو مسجل أو فتح مساحة ملاحظاتك."
                                    else
                                        "Tap + to start a real chat with a registered member or your saved notes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(filtered, key = { it.id }) { thread ->
                                ChatThreadRow(
                                    thread = thread,
                                    onClick = { viewModel.selectChat(thread.id) },
                                    onDelete = { chatPendingDelete = thread }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewChatDialog = true },
            containerColor = SyrianGreen,
            contentColor = SyrianWhite,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = if (strings.isArabic) "محادثة جديدة" else "New Chat")
        }
    }

    if (showNewChatDialog) {
        NewChatPickerDialog(
            profiles = directory.filter { it.userId != currentUserId },
            onDismiss = { showNewChatDialog = false },
            onSelectPeer = { peer ->
                showNewChatDialog = false
                viewModel.startChatWith(peer, null, activeRegion)
            },
            onCreateSoloNotes = { title ->
                showNewChatDialog = false
                viewModel.startChatWith(null, title, activeRegion)
            }
        )
    }

    chatPendingDelete?.let { thread ->
        AlertDialog(
            onDismissRequest = { chatPendingDelete = null },
            title = { Text(if (strings.isArabic) "حذف المحادثة" else "Delete Chat") },
            text = { Text(if (strings.isArabic) "هل تريد حذف محادثة \"${thread.title}\"؟" else "Delete \"${thread.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteChat(thread.id)
                        chatPendingDelete = null
                    }
                ) { Text(strings.delete, color = SyrianRed) }
            },
            dismissButton = {
                TextButton(onClick = { chatPendingDelete = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ChatThreadRow(
    thread: ChatThread,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(thread.updatedAt) { formatTimestamp(thread.updatedAt) }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                if (thread.peerPhotoUrl.isNotBlank()) {
                    AsyncImage(
                        model = thread.peerPhotoUrl,
                        contentDescription = thread.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(50.dp).clip(CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = SyrianGreen,
                        modifier = Modifier.size(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = thread.title.take(1),
                                color = SyrianWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (thread.peerOnline) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(SyrianGreenLight)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = thread.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = thread.lastMessage.ifBlank { "ابدأ المراسلة الآن..." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Delete chat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NewChatPickerDialog(
    profiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onSelectPeer: (PublicProfile) -> Unit,
    onCreateSoloNotes: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var soloTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isArabic) "بدء محادثة جديدة" else "Start New Conversation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = soloTitle,
                    onValueChange = { soloTitle = it },
                    label = { Text(if (strings.isArabic) "أو أنشئ مساحة ملاحظات خاصة" else "Or create a personal notes chat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onCreateSoloNotes(soloTitle.ifBlank { "ملاحظاتي السريعة" }) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
                ) {
                    Text(if (strings.isArabic) "إنشاء محادثة ملاحظات" else "Create Notes Thread", color = SyrianWhite)
                }

                if (profiles.isNotEmpty()) {
                    Text(
                        text = if (strings.isArabic) "الأعضاء المسجلون:" else "Registered Members:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyColumn(modifier = Modifier.height(180.dp)) {
                        items(profiles, key = { it.userId }) { profile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPeer(profile) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(shape = CircleShape, color = SyrianGreen, modifier = Modifier.size(36.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(profile.displayName.take(1), color = SyrianWhite)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.displayName, fontWeight = FontWeight.SemiBold)
                                    Text("${profile.handle} • ${profile.governorate}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun ChatDetailScreen(
    chat: ChatThread,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    currentUserName: String,
    activeRegion: GeoRegion,
    chatWallpaperEnabled: Boolean,
    compactDensity: Boolean,
    onBack: () -> Unit,
    onSendMessage: (String, AttachmentType, String?, String?) -> Unit,
    onChangeWallpaper: (GeoRegion) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showRegionMenu by remember { mutableStateOf(false) }
    var exportPayload by remember { mutableStateOf<ExportPayload?>(null) }
    val chatRegion = remember(chat.wallpaperRegion, activeRegion) {
        if (chat.wallpaperRegion.isNotBlank()) GeoRegion.fromKey(chat.wallpaperRegion) else activeRegion
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = encodeImagePreviewBase64(context.contentResolver, uri)
                if (base64 != null) {
                    onSendMessage(inputText, AttachmentType.IMAGE, "photo.jpg", base64)
                    inputText = ""
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveFileName(context.contentResolver, uri) ?: "document"
            onSendMessage(inputText, AttachmentType.FILE, fileName, uri.toString())
            inputText = ""
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    LaunchedEffect(messagesState) {
        val list = (messagesState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (list.isNotEmpty()) {
            listState.animateScrollToItem(list.lastIndex)
            val last = list.last()
            if (last.senderId != currentUserId) {
                NotificationHelper.showMessageNotification(
                    context = context,
                    senderName = last.senderName,
                    preview = last.text.ifBlank { "مرفق جديد" }
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (chatWallpaperEnabled) {
            LandmarkBackdrop(
                drawableRes = chatRegion.wallpaperRes,
                contentDescription = chatRegion.displayLandmark(strings.isArabic),
                scrimAlphaTop = 0.72f,
                scrimAlphaBottom = 0.88f,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Instagram-like Chat Header
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chat.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (chat.peerOnline)
                                "${chatRegion.displayName(strings.isArabic)} • ${if (strings.isArabic) "متصل الآن" else "Active now"}"
                            else chatRegion.displayName(strings.isArabic),
                            style = MaterialTheme.typography.labelSmall,
                            color = SyrianGreen
                        )
                    }

                    Box {
                        IconButton(onClick = { showRegionMenu = true }) {
                            Icon(Icons.Filled.LocationOn, contentDescription = "Change chat wallpaper", tint = SyrianGreen)
                        }
                        DropdownMenu(expanded = showRegionMenu, onDismissRequest = { showRegionMenu = false }) {
                            GeoRegion.entries.forEach { region ->
                                DropdownMenuItem(
                                    text = { Text(region.displayName(strings.isArabic)) },
                                    onClick = {
                                        showRegionMenu = false
                                        onChangeWallpaper(region)
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val msgs = (messagesState as? UiState.Success)?.data.orEmpty()
                            val body = msgs.joinToString("\n") {
                                "[${formatTimestamp(it.createdAt)}] ${it.senderName}: ${it.text}"
                            }.ifBlank { "لا توجد رسائل بعد." }
                            exportPayload = ExportPayload(
                                title = chat.title,
                                sourceSection = if (strings.isArabic) "المحادثات" else "Chats",
                                body = body,
                                isRtl = strings.isArabic
                            )
                        }
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = strings.exportTitle)
                    }
                }
            }

            // Messages list
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = SyrianGreen
                        )
                    }
                    is UiState.Error -> {
                        Text(
                            text = messagesState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center).padding(16.dp)
                        )
                    }
                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(if (compactDensity) 6.dp else 10.dp)
                        ) {
                            items(messagesState.data, key = { it.id }) { msg ->
                                ChatBubbleItem(
                                    message = msg,
                                    isMine = msg.senderId == currentUserId
                                )
                            }
                        }
                    }
                }
            }

            // Composer bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = "Pick image", tint = SyrianGreen)
                    }
                    IconButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) }
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = "Attach file", tint = SyrianGreen)
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (strings.isArabic) "ar-SY" else "en-US")
                            }
                            runCatching { speechLauncher.launch(intent) }.onFailure {
                                Toast.makeText(context, "Voice input unavailable on this device", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Voice input")
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(if (strings.isArabic) "اكتب رسالة..." else "Message...") },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.weight(1f).testTag("chat_message_input")
                    )

                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendMessage(inputText, AttachmentType.NONE, null, null)
                                inputText = ""
                            }
                        },
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SyrianGreen)
                    }
                }
            }
        }
    }

    exportPayload?.let { payload ->
        ExportBottomSheet(payload = payload, onDismiss = { exportPayload = null })
    }
}

@Composable
private fun ChatBubbleItem(message: ChatMessage, isMine: Boolean) {
    val decodedImage = remember(message.attachmentPreview, message.attachmentType) {
        if (message.attachmentType == AttachmentType.IMAGE.name && message.attachmentPreview.isNotBlank()) {
            runCatching {
                val bytes = Base64.decode(message.attachmentPreview, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } else null
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = if (isMine) SyrianGreen else SyrianBlack.copy(alpha = 0.85f),
            border = if (isMine) null else BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.14f)),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isMine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = SyrianGreenLight,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (decodedImage != null) {
                    Image(
                        bitmap = decodedImage.asImageBitmap(),
                        contentDescription = message.attachmentName.ifBlank { "Image attachment" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                if (message.attachmentType == AttachmentType.FILE.name) {
                    Surface(
                        color = SyrianWhite.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, tint = SyrianWhite, modifier = Modifier.size(16.dp))
                            Text(
                                text = message.attachmentName.ifBlank { "ملف مرفق" },
                                color = SyrianWhite,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        color = SyrianWhite,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    text = formatTimestamp(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = SyrianWhite.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

private fun formatTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "..."
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(timestamp.toDate())
}

private suspend fun encodeImagePreviewBase64(
    contentResolver: android.content.ContentResolver,
    uri: Uri
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
        val maxSide = 480f
        val scale = minOf(maxSide / bitmap.width, maxSide / bitmap.height, 1f)
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()
}

private fun resolveFileName(contentResolver: android.content.ContentResolver, uri: Uri): String? {
    return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}
