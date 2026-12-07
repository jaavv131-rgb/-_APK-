package com.example.ui.support

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalAppStrings
import com.example.domain.model.SupportReply
import com.example.domain.model.SupportTicket
import com.example.domain.model.TicketStatus
import com.example.domain.model.UiState
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.SupportViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SupportScreen(
    viewModel: SupportViewModel,
    currentUserName: String,
    currentUserEmail: String
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val ticketsState by viewModel.ticketsState.collectAsStateWithLifecycle()
    val statusFilter by viewModel.selectedStatusFilter.collectAsStateWithLifecycle()
    val activeTicketId by viewModel.activeTicketId.collectAsStateWithLifecycle()
    val activeRepliesState by viewModel.activeRepliesState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage, errorMessage) {
        val msg = statusMessage ?: errorMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    val activeTicket = (ticketsState as? UiState.Success)?.data?.firstOrNull { it.id == activeTicketId }

    BackHandler(enabled = activeTicket != null) {
        viewModel.closeTicketDetail()
    }

    if (activeTicket != null) {
        TicketDetailView(
            ticket = activeTicket,
            repliesState = activeRepliesState,
            isSubmitting = isSubmitting,
            currentUserName = currentUserName,
            onBack = viewModel::closeTicketDetail,
            onSendReply = { msg -> viewModel.sendReply(activeTicket, currentUserName, msg, strings.isArabic) },
            onToggleResolved = { resolved -> viewModel.markTicketResolved(activeTicket.id, resolved, strings.isArabic) },
            onDeleteTicket = { viewModel.deleteTicket(activeTicket.id) }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header Banner
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SyrianGreen.copy(alpha = 0.14f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = SyrianGreen)
                            }
                        }
                        Column {
                            Text(
                                text = if (strings.isArabic) "مركز الدعم الفني • تورة AI" else "تورة AI Support Center",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isArabic) "تذاكر برقم تلقائي، إرفاق لقطات، ومتابعة الردود لحظيًا" else "Auto ticket IDs, screenshot upload & live reply tracking",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Status Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { viewModel.selectStatusFilter(null) },
                        label = { Text(if (strings.isArabic) "الكل" else "All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SyrianGreen,
                            selectedLabelColor = SyrianWhite
                        )
                    )
                }
                TicketStatus.entries.forEach { st ->
                    item {
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { viewModel.selectStatusFilter(st) },
                            label = { Text(if (strings.isArabic) st.labelAr else st.labelEn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SyrianGreen,
                                selectedLabelColor = SyrianWhite
                            )
                        )
                    }
                }
            }

            // Ticket List
            when (val state = ticketsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SyrianGreen)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.message, color = SyrianRed)
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(state.data, statusFilter) {
                        if (statusFilter == null) state.data
                        else state.data.filter { it.status == statusFilter?.name }
                    }
                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(48.dp))
                                Text(
                                    text = if (strings.isArabic) "لا توجد طلبات دعم حاليًا" else "No support tickets yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = { showCreateDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite),
                                    modifier = Modifier.testTag("support_empty_create_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (strings.isArabic) "إرسال طلب دعم جديد" else "Submit Support Request")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { ticket ->
                                SupportTicketCard(
                                    ticket = ticket,
                                    onClick = { viewModel.openTicket(ticket.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = SyrianGreen,
            contentColor = SyrianWhite,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("support_create_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = if (strings.isArabic) "طلب دعم جديد" else "New Support Ticket")
        }
    }

    if (showCreateDialog) {
        CreateSupportTicketDialog(
            isSubmitting = isSubmitting,
            onDismiss = { showCreateDialog = false },
            onSubmit = { title, description, imageBase64 ->
                viewModel.createTicket(
                    userName = currentUserName,
                    userEmail = currentUserEmail,
                    title = title,
                    description = description,
                    attachmentPreviewBase64 = imageBase64,
                    isArabic = strings.isArabic
                ) {
                    showCreateDialog = false
                }
            }
        )
    }
}

@Composable
private fun SupportTicketCard(
    ticket: SupportTicket,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val status = TicketStatus.safeParse(ticket.status)
    val badgeColor = statusColor(status)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_ticket_card_${ticket.id}")
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.ConfirmationNumber, contentDescription = null, tint = BasaltGold, modifier = Modifier.size(16.dp))
                    Text(
                        text = ticket.ticketNumber,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SyrianGreen
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (strings.isArabic) status.labelAr else status.labelEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = ticket.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = ticket.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (strings.isArabic) "الردود: ${ticket.repliesCount}" else "Replies: ${ticket.repliesCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ticket.attachmentPreviewBase64.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (strings.isArabic) "صورة مرفقة" else "Image attached",
                            style = MaterialTheme.typography.labelSmall,
                            color = SyrianGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketDetailView(
    ticket: SupportTicket,
    repliesState: UiState<List<SupportReply>>,
    isSubmitting: Boolean,
    currentUserName: String,
    onBack: () -> Unit,
    onSendReply: (String) -> Unit,
    onToggleResolved: (Boolean) -> Unit,
    onDeleteTicket: () -> Unit
) {
    val strings = LocalAppStrings.current
    val status = TicketStatus.safeParse(ticket.status)
    val badgeColor = statusColor(status)
    var replyText by remember { mutableStateOf("") }

    val decodedAttachment = remember(ticket.attachmentPreviewBase64) {
        if (ticket.attachmentPreviewBase64.isNotBlank()) {
            runCatching {
                val bytes = Base64.decode(ticket.attachmentPreviewBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } else null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("support_detail_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                    Column {
                        Text(
                            text = ticket.ticketNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SyrianGreen
                        )
                        Text(
                            text = if (strings.isArabic) status.labelAr else status.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = { onToggleResolved(status != TicketStatus.RESOLVED) },
                        modifier = Modifier.testTag("support_toggle_resolved_button")
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = if (strings.isArabic) "تغيير حالة التذكرة" else "Toggle Resolved",
                            tint = if (status == TicketStatus.RESOLVED) SyrianGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDeleteTicket,
                        modifier = Modifier.testTag("support_delete_ticket_button")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = SyrianRed)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ticket.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(ticket.description, style = MaterialTheme.typography.bodyMedium)
                        if (decodedAttachment != null) {
                            Image(
                                bitmap = decodedAttachment.asImageBitmap(),
                                contentDescription = ticket.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (strings.isArabic) "سجل الردود والمتابعة" else "Replies & Updates",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            when (repliesState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SyrianGreen)
                        }
                    }
                }
                is UiState.Error -> {
                    item { Text(repliesState.message, color = SyrianRed) }
                }
                is UiState.Success -> {
                    if (repliesState.data.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (strings.isArabic)
                                        "تم تسجيل تذكرتك برقم ${ticket.ticketNumber}. سيظهر أي رد من فريق الدعم هنا مع إشعار فوري."
                                    else
                                        "Ticket ${ticket.ticketNumber} is logged. Support replies will appear here with instant notifications.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(repliesState.data, key = { it.id }) { reply ->
                            SupportReplyBubble(reply = reply)
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    placeholder = {
                        Text(if (strings.isArabic) "أضف متابعة أو ردًا..." else "Add a follow-up message...")
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("support_reply_input")
                )
                IconButton(
                    onClick = {
                        if (replyText.isNotBlank() && !isSubmitting) {
                            onSendReply(replyText)
                            replyText = ""
                        }
                    },
                    enabled = replyText.isNotBlank() && !isSubmitting,
                    modifier = Modifier.testTag("support_reply_send_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = if (strings.isArabic) "إرسال الرد" else "Send Reply",
                        tint = SyrianGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportReplyBubble(reply: SupportReply) {
    val isSupport = reply.senderRole == "SUPPORT"
    val dateFmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
    val timeLabel = reply.createdAt?.toDate()?.let { dateFmt.format(it) }.orEmpty()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSupport) SyrianGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = if (isSupport) BorderStroke(1.dp, SyrianGreen.copy(alpha = 0.4f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSupport) "${reply.senderName} • الدعم الفني" else reply.senderName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isSupport) SyrianGreen else MaterialTheme.colorScheme.primary
                )
                if (timeLabel.isNotBlank()) {
                    Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(reply.message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CreateSupportTicketDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (title: String, description: String, imageBase64: String?) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedBase64 by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (bmp, encoded) = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null to null
                    val raw = stream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null to null
                    val maxDim = 900f
                    val scale = minOf(maxDim / raw.width, maxDim / raw.height, 1f)
                    val resized = if (scale < 1f) {
                        Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
                    } else raw
                    val out = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, 72, out)
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP).take(320_000)
                    resized to b64
                }
                attachedBitmap = bmp
                attachedBase64 = encoded
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isArabic) "إرسال طلب دعم فني" else "Submit Support Request") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (strings.isArabic) "عنوان المشكلة" else "Issue Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("support_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(if (strings.isArabic) "وصف المشكلة بالتفصيل" else "Detailed Description") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("support_description_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("support_attach_image_button")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isArabic) "إرفاق صورة" else "Attach Image")
                    }
                    if (attachedBitmap != null) {
                        IconButton(onClick = {
                            attachedBitmap = null
                            attachedBase64 = null
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.delete, tint = SyrianRed)
                        }
                    }
                }

                attachedBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Attachment Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, description, attachedBase64) },
                enabled = title.isNotBlank() && description.isNotBlank() && !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite),
                modifier = Modifier.testTag("support_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SyrianWhite, strokeWidth = 2.dp)
                } else {
                    Text(if (strings.isArabic) "إرسال الطلب" else "Submit Ticket")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private fun statusColor(status: TicketStatus): Color = when (status) {
    TicketStatus.OPEN -> SyrianGreen
    TicketStatus.IN_PROGRESS -> BasaltGold
    TicketStatus.RESOLVED -> Color(0xFF2E7D32)
}
