package com.example.ui.subscription

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.domain.model.PaymentMethodType
import com.example.domain.model.PaymentRequestStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionRequest
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.SubscriptionViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SubscriptionScreen(
    viewModel: SubscriptionViewModel,
    currentUserName: String,
    currentUserEmail: String,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val strings = LocalAppStrings.current

    val access by viewModel.accessResolution.collectAsStateWithLifecycle()
    val paymentConfig by viewModel.paymentConfig.collectAsStateWithLifecycle()
    val userRequests by viewModel.userRequests.collectAsStateWithLifecycle()
    val userHistory by viewModel.userHistory.collectAsStateWithLifecycle()
    val userNotifications by viewModel.userNotifications.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.MONTHLY) }
    var selectedMethod by remember { mutableStateOf(PaymentMethodType.SHAM_CASH) }
    var transactionRef by remember { mutableStateOf("") }

    val proofPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachProofImage(uri)
        }
    }

    LaunchedEffect(feedback.statusMessage, feedback.errorMessage) {
        val msg = feedback.statusMessage ?: feedback.errorMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            if (feedback.statusMessage != null) {
                transactionRef = ""
            }
            viewModel.clearFeedbackMessages()
        }
    }

    val enabledMethods = remember(paymentConfig) {
        PaymentMethodType.entries.filter { paymentConfig.isEnabled(it) }
    }
    LaunchedEffect(enabledMethods) {
        if (enabledMethods.isNotEmpty() && selectedMethod !in enabledMethods) {
            selectedMethod = enabledMethods.first()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("sub_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                        }
                    }
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = BasaltGold)
                    Text(
                        text = if (strings.isArabic) "الاشتراكات والدفع — تورة AI" else "Subscriptions & Payments — تورة AI",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = { viewModel.refreshServerTime() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Sync", tint = SyrianGreen)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Current Access Status Banner
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.2.dp, if (access.hasPaidModelsAccess) SyrianGreen else BasaltGold),
                    modifier = Modifier.fillMaxWidth().testTag("subscription_status_card")
                ) {
                    Column {
                        SyrianFlagRibbon(height = 5.dp)
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (access.hasPaidModelsAccess) Icons.Filled.Verified else Icons.Filled.HourglassTop,
                                    contentDescription = null,
                                    tint = if (access.hasPaidModelsAccess) SyrianGreen else BasaltGold
                                )
                                Text(
                                    text = when {
                                        access.isDeveloper -> if (strings.isArabic) "حساب المطوّر الرئيسي (وصول كامل)" else "Developer Master Account"
                                        access.hasActivePaidSubscription -> if (strings.isArabic)
                                            "اشتراك فعّال: ${access.activePlan?.titleAr ?: ""}"
                                        else
                                            "Active Plan: ${access.activePlan?.titleEn ?: ""}"
                                        access.isInGlobalTrial -> if (strings.isArabic)
                                            "الفترة التجريبية المجانية الشاملة (30 يومًا)"
                                        else
                                            "30-Day Launch Free Trial Active"
                                        access.subscriptionExpired -> if (strings.isArabic)
                                            "انتهى اشتراكك — نموذج THAWRA مجاني دائمًا"
                                        else
                                            "Subscription Expired — THAWRA Free Always Active"
                                        else -> if (strings.isArabic)
                                            "الباقة المجانية الدائمة (THAWRA)"
                                        else
                                            "Permanent Free Tier (THAWRA)"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = when {
                                    access.hasActivePaidSubscription ->
                                        "متبقي ${access.subscriptionDaysRemaining} يوم (ينتهي في ${access.formattedExpiryDate()}) • THAWRA + PRO + PLUS مفتوحة بالكامل."
                                    access.isInGlobalTrial ->
                                        "متبقي ${access.trialDaysRemaining} يوم على نهاية الفترة التجريبية للإطلاق (تنتهي ${access.formattedExpiryDate()}) • جميع النماذج الثلاثة متاحة الآن."
                                    else ->
                                        "نموذج THAWRA متاح مجانًا دائمًا بدون أي قيود. اشترك لفتح THAWRA PRO و THAWRA PLUS."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (userNotifications.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (strings.isArabic) "إشعارات الإدارة" else "Platform Announcements",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SyrianGreen
                            )
                            userNotifications.take(3).forEach { notif ->
                                Column {
                                    Text(text = notif.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(text = notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Plan Cards (Weekly 100 / Monthly 500 / Yearly 2000 SYP)
            item {
                Text(
                    text = if (strings.isArabic) "1. اختر باقة الاشتراك (بالليرة السورية الجديدة ل.س)" else "1. Choose Subscription Plan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubscriptionPlan.entries.forEach { plan ->
                        val isSelected = selectedPlan == plan
                        val priceSyp = paymentConfig.priceFor(plan)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) SyrianGreen.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) SyrianGreen else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("plan_${plan.name.lowercase()}")
                                .clickable { selectedPlan = plan }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (strings.isArabic) plan.titleAr else plan.titleEn,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (plan == SubscriptionPlan.YEARLY) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = BasaltGold.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = if (strings.isArabic) "الأوفر" else "Best Value",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = BasaltGold,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (strings.isArabic)
                                            "صلاحية ${plan.durationDays} يوم • يفتح THAWRA PRO و THAWRA PLUS"
                                        else
                                            "${plan.durationDays} days • Unlocks THAWRA PRO & THAWRA PLUS",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) SyrianGreen else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "$priceSyp ل.س",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) SyrianWhite else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Payment Method Cards (Sham Cash / Syriatel Cash / MTN Cash)
            item {
                Text(
                    text = if (strings.isArabic) "2. اختر وسيلة الدفع وأرسل التحويل" else "2. Select Payment Method",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (enabledMethods.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SyrianRed.copy(alpha = 0.1f)),
                        border = BorderStroke(1.dp, SyrianRed),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "جميع وسائل الدفع متوقفة مؤقتًا من قِبل المطوّر. يرجى المحاولة لاحقًا أو التواصل مع الدعم.",
                            color = SyrianRed,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        enabledMethods.forEach { method ->
                            val isSelected = selectedMethod == method
                            val accent = when (method) {
                                PaymentMethodType.SHAM_CASH -> SyrianGreen
                                PaymentMethodType.SYRIATEL_CASH -> SyrianRed
                                PaymentMethodType.MTN_CASH -> BasaltGold
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) accent.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payment_method_${method.name.lowercase()}")
                                    .clickable { selectedMethod = method }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = accent.copy(alpha = 0.16f),
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (method == PaymentMethodType.SHAM_CASH) Icons.Filled.AccountBalanceWallet else Icons.Filled.PhoneAndroid,
                                                    contentDescription = method.titleAr,
                                                    tint = accent
                                                )
                                            }
                                        }
                                        Column {
                                            Text(method.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(method.titleEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accent)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Transfer details + submission form for chosen payment method
                    val walletNumber = paymentConfig.accountNumber(selectedMethod)
                    val instructions = paymentConfig.instructions(selectedMethod)
                    val amountSyp = paymentConfig.priceFor(selectedPlan)

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "تفاصيل الدفع عبر ${selectedMethod.titleAr}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "المبلغ المطلوب: $amountSyp ل.س جديدة • المدة: ${selectedPlan.durationDays} يوم (${selectedPlan.titleAr})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SyrianGreen,
                                fontWeight = FontWeight.SemiBold
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "رقم الحساب / المحفظة المستلمة:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = walletNumber.ifBlank { "لم يحدد المطوّر رقم الحساب بعد — راجع المطوّر قبل التحويل" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (walletNumber.isBlank()) SyrianRed else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (walletNumber.isNotBlank()) {
                                        IconButton(onClick = {
                                            clipboard.setText(AnnotatedString(walletNumber))
                                            Toast.makeText(context, "تم نسخ رقم الحساب", Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = SyrianGreen)
                                        }
                                    }
                                }
                            }

                            Text(
                                text = instructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = transactionRef,
                                onValueChange = { transactionRef = it },
                                label = { Text("رقم عملية التحويل (مطلوب)") },
                                placeholder = { Text("أدخل رقم الإشعار أو المرجع بعد التحويل") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("payment_tx_ref_input")
                            )

                            // Proof image upload
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        proofPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("payment_attach_proof_button")
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (feedback.proofPreviewBase64.isBlank()) "إرفاق صورة إثبات التحويل"
                                        else "تغيير صورة الإثبات"
                                    )
                                }
                                if (feedback.proofPreviewBase64.isNotBlank()) {
                                    IconButton(onClick = viewModel::clearProofImage) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove", tint = SyrianRed)
                                    }
                                }
                            }

                            if (feedback.proofPreviewBase64.isNotBlank()) {
                                val proofBmp = remember(feedback.proofPreviewBase64) {
                                    runCatching {
                                        val bytes = Base64.decode(feedback.proofPreviewBase64, Base64.DEFAULT)
                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                    }.getOrNull()
                                }
                                if (proofBmp != null) {
                                    Image(
                                        bitmap = proofBmp,
                                        contentDescription = "Payment Proof",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    viewModel.submitPaymentRequest(
                                        userName = currentUserName,
                                        userEmail = currentUserEmail,
                                        method = selectedMethod,
                                        plan = selectedPlan,
                                        transactionRef = transactionRef
                                    )
                                },
                                enabled = !feedback.isSubmitting && transactionRef.trim().length >= 3,
                                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("payment_submit_button")
                            ) {
                                if (feedback.isSubmitting) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Payment, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("إرسال طلب الاشتراك للمراجعة", fontWeight = FontWeight.Bold)
                                }
                            }

                            Text(
                                text = "ملاحظة: يتم تفعيل الاشتراك فور تحقق المطوّر من الحوالة في لوحة المراجعة المالية (التحقق اليدوي المعتمد).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. User Payment Requests & Status
            if (userRequests.isNotEmpty()) {
                item {
                    Text(
                        text = if (strings.isArabic) "طلبات الاشتراك الخاصة بك" else "Your Subscription Requests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(userRequests, key = { it.id }) { req ->
                    UserPaymentRequestCard(req)
                }
            }

            // 5. Subscription History
            if (userHistory.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = SyrianGreen)
                        Text(
                            text = if (strings.isArabic) "سجل الاشتراكات" else "Subscription History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(userHistory, key = { it.id }) { entry ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${SubscriptionPlan.safeParse(entry.planDuration)?.titleAr ?: entry.planDuration} • ${entry.status}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (entry.note.isNotBlank()) {
                                Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserPaymentRequestCard(req: SubscriptionRequest) {
    val status = PaymentRequestStatus.safeParse(req.status)
    val method = PaymentMethodType.safeParse(req.paymentMethod)
    val plan = SubscriptionPlan.safeParse(req.planDuration)
    val statusColor: Color = when (status) {
        PaymentRequestStatus.PENDING -> BasaltGold
        PaymentRequestStatus.APPROVED -> SyrianGreen
        PaymentRequestStatus.REJECTED -> SyrianRed
        PaymentRequestStatus.EXPIRED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val dateStr = req.createdAt?.toDate()?.let {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(it)
    }.orEmpty()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(req.requestCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(999.dp), color = statusColor.copy(alpha = 0.16f)) {
                    Text(
                        text = status.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "${plan?.titleAr ?: req.planDuration} • ${req.amountSyp} ل.س عبر ${method.titleAr}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "مرجع التحويل: ${req.transactionRef}${if (dateStr.isNotBlank()) " • $dateStr" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (req.reviewNote.isNotBlank()) {
                Text(
                    text = "ملاحظة المراجعة: ${req.reviewNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor
                )
            }
        }
    }
}
