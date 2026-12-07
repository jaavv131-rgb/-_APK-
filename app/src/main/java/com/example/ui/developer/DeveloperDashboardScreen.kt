package com.example.ui.developer

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SyrianFlagRibbon
import com.example.domain.model.AiModelsPlatformConfig
import com.example.domain.model.DEVELOPER_ADMIN_EMAIL
import com.example.domain.model.PaymentGatewayConfig
import com.example.domain.model.PaymentMethodType
import com.example.domain.model.PaymentRequestStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionRequest
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.UserAccount
import com.example.domain.model.UserSubscription
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.SubscriptionViewModel
import java.text.SimpleDateFormat
import java.util.Locale

private enum class DevTab(val titleAr: String) {
    USERS("المستخدمون"),
    PAYMENTS("المدفوعات"),
    CONFIG("الأسعار والتجربة"),
    AI_MODELS("نماذج الذكاء"),
    ALERTS("التنبيهات والسجل")
}

private enum class UserFilter(val labelAr: String) {
    ALL("الكل"),
    SUBSCRIBED("مشترك"),
    FREE("مجاني"),
    EXPIRED("منتهي")
}

@Composable
fun DeveloperDashboardScreen(
    viewModel: SubscriptionViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    if (!viewModel.isDeveloper) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("غير مصرح بالدخول — هذه اللوحة مخصصة لحساب المطوّر المعتمد فقط.", color = SyrianRed)
                Button(onClick = onBack) { Text("رجوع") }
            }
        }
        return
    }

    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val allSubscriptions by viewModel.allSubscriptions.collectAsStateWithLifecycle()
    val allRequests by viewModel.allPaymentRequests.collectAsStateWithLifecycle()
    val notifications by viewModel.developerNotifications.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val trialConfig by viewModel.trialConfig.collectAsStateWithLifecycle()
    val paymentConfig by viewModel.paymentConfig.collectAsStateWithLifecycle()
    val aiConfig by viewModel.aiModelsConfig.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var userSearch by remember { mutableStateOf("") }
    var userFilter by remember { mutableStateOf(UserFilter.ALL) }
    var paymentFilter by remember { mutableStateOf<PaymentRequestStatus?>(PaymentRequestStatus.PENDING) }

    var grantTargetUser by remember { mutableStateOf<UserAccount?>(null) }
    var rejectTargetRequest by remember { mutableStateOf<SubscriptionRequest?>(null) }
    var proofZoomBase64 by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedback.statusMessage, feedback.errorMessage) {
        val msg = feedback.statusMessage ?: feedback.errorMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearFeedbackMessages()
        }
    }

    val subsByUid = remember(allSubscriptions) { allSubscriptions.associateBy { it.userId } }
    val nowMs = System.currentTimeMillis()
    val activeSubsCount = remember(allSubscriptions) {
        allSubscriptions.count {
            SubscriptionStatus.safeParse(it.status) == SubscriptionStatus.ACTIVE &&
                (it.endAt?.toDate()?.time ?: 0L) > nowMs
        }
    }
    val pendingReqsCount = remember(allRequests) {
        allRequests.count { PaymentRequestStatus.safeParse(it.status) == PaymentRequestStatus.PENDING }
    }
    val unreadNotifCount = remember(notifications) {
        notifications.count { !it.read }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SyrianFlagRibbon(height = 4.dp)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("dev_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = BasaltGold)
                    Column {
                        Text("لوحة المطوّر — تورة AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(DEVELOPER_ADMIN_EMAIL, style = MaterialTheme.typography.labelSmall, color = SyrianGreen)
                    }
                }
            }
        }

        // KPI Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DevStatPill("المستخدمون", allUsers.size.toString(), SyrianGreen)
            DevStatPill("المشتركون الفعّالون", activeSubsCount.toString(), BasaltGold)
            DevStatPill("طلبات قيد المراجعة", pendingReqsCount.toString(), SyrianRed)
            DevStatPill("تنبيهات غير مقروءة", unreadNotifCount.toString(), SyrianGreen)
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = SyrianGreen,
            edgePadding = 8.dp
        ) {
            DevTab.entries.forEachIndexed { idx, tab ->
                val label = when (tab) {
                    DevTab.PAYMENTS -> "${tab.titleAr} ($pendingReqsCount)"
                    DevTab.ALERTS -> "${tab.titleAr} ($unreadNotifCount)"
                    else -> tab.titleAr
                }
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }

        when (DevTab.entries[selectedTab]) {
            DevTab.USERS -> {
                val filteredUsers = remember(allUsers, subsByUid, userSearch, userFilter) {
                    val q = userSearch.trim().lowercase()
                    allUsers.filter { user ->
                        val sub = subsByUid[user.userId]
                        val subStatus = SubscriptionStatus.safeParse(sub?.status)
                        val isActive = subStatus == SubscriptionStatus.ACTIVE && (sub?.endAt?.toDate()?.time ?: 0L) > nowMs
                        val isExpired = subStatus == SubscriptionStatus.EXPIRED ||
                            subStatus == SubscriptionStatus.REVOKED ||
                            (subStatus == SubscriptionStatus.ACTIVE && !isActive)
                        val matchesFilter = when (userFilter) {
                            UserFilter.ALL -> true
                            UserFilter.SUBSCRIBED -> isActive
                            UserFilter.FREE -> !isActive && !isExpired
                            UserFilter.EXPIRED -> isExpired
                        }
                        val matchesQuery = q.isBlank() ||
                            user.displayName.lowercase().contains(q) ||
                            user.email.lowercase().contains(q) ||
                            user.phoneNumber.lowercase().contains(q) ||
                            user.membershipCode.lowercase().contains(q)
                        matchesFilter && matchesQuery
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = userSearch,
                            onValueChange = { userSearch = it },
                            placeholder = { Text("ابحث بالاسم، البريد، الهاتف، أو كود العضوية...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = userFilter == f,
                                    onClick = { userFilter = f },
                                    label = { Text(f.labelAr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SyrianGreen,
                                        selectedLabelColor = SyrianWhite
                                    )
                                )
                            }
                        }
                    }

                    items(filteredUsers, key = { it.userId }) { user ->
                        val sub = subsByUid[user.userId]
                        DevUserCard(
                            user = user,
                            sub = sub,
                            nowMs = nowMs,
                            onGrantClick = { grantTargetUser = user },
                            onRevokeClick = { viewModel.revokeSubscription(user) }
                        )
                    }
                }
            }

            DevTab.PAYMENTS -> {
                val filteredReqs = remember(allRequests, paymentFilter) {
                    if (paymentFilter == null) allRequests
                    else allRequests.filter { PaymentRequestStatus.safeParse(it.status) == paymentFilter }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = paymentFilter == null,
                                onClick = { paymentFilter = null },
                                label = { Text("الكل (${allRequests.size})") }
                            )
                            PaymentRequestStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = paymentFilter == st,
                                    onClick = { paymentFilter = st },
                                    label = { Text(st.labelAr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SyrianGreen,
                                        selectedLabelColor = SyrianWhite
                                    )
                                )
                            }
                        }
                    }

                    items(filteredReqs, key = { it.id }) { req ->
                        DevPaymentRequestCard(
                            req = req,
                            onZoomProof = { proofZoomBase64 = req.proofImageBase64 },
                            onApprove = { viewModel.approveRequest(req) },
                            onReject = { rejectTargetRequest = req }
                        )
                    }
                }
            }

            DevTab.CONFIG -> {
                DevPricingAndTrialTab(
                    paymentConfig = paymentConfig,
                    trialEnabledInitial = trialConfig.trialEnabled,
                    trialDaysInitial = trialConfig.trialDurationDays,
                    onSavePaymentConfig = viewModel::savePaymentConfig,
                    onSaveTrialConfig = viewModel::saveTrialConfig
                )
            }

            DevTab.AI_MODELS -> {
                DevAiModelsTab(
                    config = aiConfig,
                    onSave = viewModel::saveAiModelsConfig
                )
            }

            DevTab.ALERTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Notifications, contentDescription = null, tint = SyrianGreen)
                                Text("تنبيهات المطوّر الفورية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = viewModel::markAllNotificationsRead) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("تحديد الكل مقروء")
                            }
                        }
                    }

                    items(notifications, key = { it.id }) { notif ->
                        val dateStr = notif.createdAt?.toDate()?.let {
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(it)
                        }.orEmpty()
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (!notif.read) SyrianGreen.copy(alpha = 0.1f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = if (!notif.read) BorderStroke(1.dp, SyrianGreen) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.markNotificationRead(notif.id) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(notif.type, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BasaltGold)
                                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(notif.message, style = MaterialTheme.typography.bodyMedium)
                                if (notif.userEmail.isNotBlank() || notif.requestCode.isNotBlank()) {
                                    Text(
                                        text = listOfNotNull(
                                            notif.userEmail.takeIf { it.isNotBlank() },
                                            notif.requestCode.takeIf { it.isNotBlank() },
                                            notif.amountSyp.takeIf { it > 0L }?.let { "$it ل.س" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SyrianGreen
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = BasaltGold)
                            Text("سجل التدقيق الإداري", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    items(auditLogs, key = { it.id }) { log ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = SyrianGreen)
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    // Grant / Extend Dialog
    val targetUser = grantTargetUser
    if (targetUser != null) {
        var chosenPlan by remember { mutableStateOf(SubscriptionPlan.MONTHLY) }
        var customDays by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { grantTargetUser = null },
            title = { Text("تفعيل / تمديد اشتراك: ${targetUser.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubscriptionPlan.entries.forEach { p ->
                        FilterChip(
                            selected = chosenPlan == p,
                            onClick = { chosenPlan = p },
                            label = { Text("${p.titleAr} (${p.durationDays} يوم)") }
                        )
                    }
                    OutlinedTextField(
                        value = customDays,
                        onValueChange = { customDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("عدد أيام مخصص (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.grantSubscription(targetUser, chosenPlan, customDays.toIntOrNull())
                        grantTargetUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
                ) { Text("تفعيل الآن", color = SyrianWhite) }
            },
            dismissButton = {
                TextButton(onClick = { grantTargetUser = null }) { Text("إلغاء") }
            }
        )
    }

    // Reject Payment Reason Dialog
    val rejReq = rejectTargetRequest
    if (rejReq != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTargetRequest = null },
            title = { Text("رفض طلب الدفع ${rejReq.requestCode}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الرفض") },
                    placeholder = { Text("مثال: لم تصل الحوالة أو رقم العملية غير مطابق") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectRequest(rejReq, reason)
                        rejectTargetRequest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianRed)
                ) { Text("تأكيد الرفض", color = SyrianWhite) }
            },
            dismissButton = {
                TextButton(onClick = { rejectTargetRequest = null }) { Text("إلغاء") }
            }
        )
    }

    // Proof Screenshot Zoom Dialog
    val zoomB64 = proofZoomBase64
    if (!zoomB64.isNullOrBlank()) {
        val bmp = remember(zoomB64) {
            runCatching {
                val bytes = Base64.decode(zoomB64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { proofZoomBase64 = null },
            title = { Text("صورة إثبات التحويل") },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Payment Proof Zoom",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text("تعذر عرض الصورة.")
                }
            },
            confirmButton = {
                TextButton(onClick = { proofZoomBase64 = null }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun DevStatPill(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DevUserCard(
    user: UserAccount,
    sub: UserSubscription?,
    nowMs: Long,
    onGrantClick: () -> Unit,
    onRevokeClick: () -> Unit
) {
    val status = SubscriptionStatus.safeParse(sub?.status)
    val endMs = sub?.endAt?.toDate()?.time
    val isActive = status == SubscriptionStatus.ACTIVE && endMs != null && endMs > nowMs
    val badgeText = when {
        isActive -> "${SubscriptionPlan.safeParse(sub?.planType)?.titleAr ?: sub?.planType} (ينتهي ${
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(endMs!!)
        })"
        status == SubscriptionStatus.REVOKED -> "موقوف"
        status == SubscriptionStatus.EXPIRED || (status == SubscriptionStatus.ACTIVE && !isActive) -> "منتهي"
        else -> "مجاني"
    }
    val badgeColor = if (isActive) SyrianGreen else if (status == SubscriptionStatus.REVOKED) SyrianRed else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(user.displayName.ifBlank { "مستخدم" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(badgeText, style = MaterialTheme.typography.labelSmall, color = badgeColor, fontWeight = FontWeight.Bold)
            }
            if (user.email.isNotBlank()) Text(user.email, style = MaterialTheme.typography.bodySmall)
            if (user.phoneNumber.isNotBlank()) Text("هاتف: ${user.phoneNumber}", style = MaterialTheme.typography.bodySmall)
            Text("${user.governorate} • ${user.membershipCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onGrantClick,
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (isActive) "تعديل / تمديد" else "تفعيل اشتراك", color = SyrianWhite, style = MaterialTheme.typography.labelMedium)
                }
                if (isActive) {
                    OutlinedButton(
                        onClick = onRevokeClick,
                        border = BorderStroke(1.dp, SyrianRed),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("إيقاف", color = SyrianRed, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DevPaymentRequestCard(
    req: SubscriptionRequest,
    onZoomProof: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val st = PaymentRequestStatus.safeParse(req.status)
    val method = PaymentMethodType.safeParse(req.paymentMethod)
    val plan = SubscriptionPlan.safeParse(req.planDuration)
    val color = when (st) {
        PaymentRequestStatus.PENDING -> BasaltGold
        PaymentRequestStatus.APPROVED -> SyrianGreen
        PaymentRequestStatus.REJECTED -> SyrianRed
        PaymentRequestStatus.EXPIRED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${req.requestCode} • ${req.userName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(st.labelAr, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Text("${plan?.titleAr ?: req.planDuration} • ${req.amountSyp} ل.س عبر ${method.titleAr}")
            Text("المرجع: ${req.transactionRef} • ${req.userEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (req.proofImageBase64.isNotBlank()) {
                val bmp = remember(req.proofImageBase64) {
                    runCatching {
                        val bytes = Base64.decode(req.proofImageBase64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull()
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Proof thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onZoomProof)
                    )
                }
            }

            if (st == PaymentRequestStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("قبول وتفعيل")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        border = BorderStroke(1.dp, SyrianRed),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = SyrianRed)
                        Spacer(Modifier.width(4.dp))
                        Text("رفض", color = SyrianRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun DevPricingAndTrialTab(
    paymentConfig: PaymentGatewayConfig,
    trialEnabledInitial: Boolean,
    trialDaysInitial: Int,
    onSavePaymentConfig: (PaymentGatewayConfig) -> Unit,
    onSaveTrialConfig: (Boolean, Int, Boolean) -> Unit
) {
    var weeklyStr by remember(paymentConfig) { mutableStateOf(paymentConfig.weeklyPriceSyp.toString()) }
    var monthlyStr by remember(paymentConfig) { mutableStateOf(paymentConfig.monthlyPriceSyp.toString()) }
    var yearlyStr by remember(paymentConfig) { mutableStateOf(paymentConfig.yearlyPriceSyp.toString()) }

    var shamEnabled by remember(paymentConfig) { mutableStateOf(paymentConfig.shamCashEnabled) }
    var shamNum by remember(paymentConfig) { mutableStateOf(paymentConfig.shamCashNumber) }
    var shamInst by remember(paymentConfig) { mutableStateOf(paymentConfig.shamCashInstructions) }

    var syrEnabled by remember(paymentConfig) { mutableStateOf(paymentConfig.syriatelCashEnabled) }
    var syrNum by remember(paymentConfig) { mutableStateOf(paymentConfig.syriatelCashNumber) }
    var syrInst by remember(paymentConfig) { mutableStateOf(paymentConfig.syriatelCashInstructions) }

    var mtnEnabled by remember(paymentConfig) { mutableStateOf(paymentConfig.mtnCashEnabled) }
    var mtnNum by remember(paymentConfig) { mutableStateOf(paymentConfig.mtnCashNumber) }
    var mtnInst by remember(paymentConfig) { mutableStateOf(paymentConfig.mtnCashInstructions) }

    var trialEnabled by remember(trialEnabledInitial) { mutableStateOf(trialEnabledInitial) }
    var trialDaysStr by remember(trialDaysInitial) { mutableStateOf(trialDaysInitial.toString()) }
    var resetTrialFromNow by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Global Trial Control
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إدارة الفترة التجريبية العامة (30 يومًا)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تفعيل التجربة المجانية لجميع المستخدمين")
                        Switch(
                            checked = trialEnabled,
                            onCheckedChange = { trialEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = SyrianGreen)
                        )
                    }
                    OutlinedTextField(
                        value = trialDaysStr,
                        onValueChange = { trialDaysStr = it.filter { c -> c.isDigit() } },
                        label = { Text("مدة التجربة بالأيام") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تصفير البداية من لحظة الحفظ الآن")
                        Switch(checked = resetTrialFromNow, onCheckedChange = { resetTrialFromNow = it })
                    }
                    Button(
                        onClick = {
                            onSaveTrialConfig(trialEnabled, trialDaysStr.toIntOrNull() ?: 30, resetTrialFromNow)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = SyrianWhite)
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ إعدادات التجربة المجانية", color = SyrianWhite)
                    }
                }
            }
        }

        // Pricing & Gateways
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("أسعار الباقات (بالليرة السورية الجديدة ل.س)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = weeklyStr,
                            onValueChange = { weeklyStr = it.filter { c -> c.isDigit() } },
                            label = { Text("الأسبوعي") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyStr,
                            onValueChange = { monthlyStr = it.filter { c -> c.isDigit() } },
                            label = { Text("الشهري") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = yearlyStr,
                            onValueChange = { yearlyStr = it.filter { c -> c.isDigit() } },
                            label = { Text("السنوي") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider()
                    GatewayEditorBlock("شام كاش (Sham Cash)", shamEnabled, { shamEnabled = it }, shamNum, { shamNum = it }, shamInst, { shamInst = it })
                    HorizontalDivider()
                    GatewayEditorBlock("سيريتل كاش (Syriatel Cash)", syrEnabled, { syrEnabled = it }, syrNum, { syrNum = it }, syrInst, { syrInst = it })
                    HorizontalDivider()
                    GatewayEditorBlock("MTN كاش (MTN Cash)", mtnEnabled, { mtnEnabled = it }, mtnNum, { mtnNum = it }, mtnInst, { mtnInst = it })

                    Button(
                        onClick = {
                            onSavePaymentConfig(
                                PaymentGatewayConfig(
                                    weeklyPriceSyp = weeklyStr.toLongOrNull() ?: 100L,
                                    monthlyPriceSyp = monthlyStr.toLongOrNull() ?: 500L,
                                    yearlyPriceSyp = yearlyStr.toLongOrNull() ?: 2000L,
                                    shamCashEnabled = shamEnabled,
                                    shamCashNumber = shamNum,
                                    shamCashInstructions = shamInst,
                                    syriatelCashEnabled = syrEnabled,
                                    syriatelCashNumber = syrNum,
                                    syriatelCashInstructions = syrInst,
                                    mtnCashEnabled = mtnEnabled,
                                    mtnCashNumber = mtnNum,
                                    mtnCashInstructions = mtnInst
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = SyrianWhite)
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ الأسعار وبوابات الدفع", color = SyrianWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun GatewayEditorBlock(
    title: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    number: String,
    onNumberChange: (String) -> Unit,
    instructions: String,
    onInstructionsChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Switch(checked = enabled, onCheckedChange = onEnabledChange, colors = SwitchDefaults.colors(checkedTrackColor = SyrianGreen))
        }
        OutlinedTextField(
            value = number,
            onValueChange = onNumberChange,
            label = { Text("رقم المحفظة / الحساب") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = instructions,
            onValueChange = onInstructionsChange,
            label = { Text("تعليمات التحويل") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DevAiModelsTab(
    config: AiModelsPlatformConfig,
    onSave: (AiModelsPlatformConfig) -> Unit
) {
    var freeModel by remember(config) { mutableStateOf(config.freeModelId) }
    var proModel by remember(config) { mutableStateOf(config.proModelId) }
    var plusModel by remember(config) { mutableStateOf(config.plusModelId) }

    var freeEnabled by remember(config) { mutableStateOf(config.freeEnabled) }
    var proEnabled by remember(config) { mutableStateOf(config.proEnabled) }
    var plusEnabled by remember(config) { mutableStateOf(config.plusEnabled) }

    var freeLimit by remember(config) { mutableStateOf(config.dailyFreeLimit.toString()) }
    var proLimit by remember(config) { mutableStateOf(config.dailyProLimit.toString()) }
    var plusLimit by remember(config) { mutableStateOf(config.dailyPlusLimit.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إدارة نماذج الذكاء الاصطناعي والحدود اليومية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    TierConfigBlock("THAWRA (مجاني دائمًا)", freeEnabled, { freeEnabled = it }, freeModel, { freeModel = it }, freeLimit, { freeLimit = it }, listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-hydrogen"))
                    HorizontalDivider()
                    TierConfigBlock("THAWRA PRO", proEnabled, { proEnabled = it }, proModel, { proModel = it }, proLimit, { proLimit = it }, listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-4-argon"))
                    HorizontalDivider()
                    TierConfigBlock("THAWRA PLUS", plusEnabled, { plusEnabled = it }, plusModel, { plusModel = it }, plusLimit, { plusLimit = it }, listOf("gemini-4-argon", "gemini-4-hydrogen"))

                    Button(
                        onClick = {
                            onSave(
                                AiModelsPlatformConfig(
                                    freeModelId = freeModel,
                                    proModelId = proModel,
                                    plusModelId = plusModel,
                                    freeEnabled = freeEnabled,
                                    proEnabled = proEnabled,
                                    plusEnabled = plusEnabled,
                                    dailyFreeLimit = freeLimit.toIntOrNull() ?: 50,
                                    dailyProLimit = proLimit.toIntOrNull() ?: 120,
                                    dailyPlusLimit = plusLimit.toIntOrNull() ?: 200
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = SyrianWhite)
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ إعدادات النماذج", color = SyrianWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun TierConfigBlock(
    title: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    modelId: String,
    onModelChange: (String) -> Unit,
    dailyLimit: String,
    onLimitChange: (String) -> Unit,
    presets: List<String>
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Switch(checked = enabled, onCheckedChange = onEnabledChange, colors = SwitchDefaults.colors(checkedTrackColor = SyrianGreen))
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { preset ->
                FilterChip(
                    selected = modelId == preset,
                    onClick = { onModelChange(preset) },
                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        OutlinedTextField(
            value = dailyLimit,
            onValueChange = { onLimitChange(it.filter { c -> c.isDigit() }) },
            label = { Text("الحد اليومي للمستخدم") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
