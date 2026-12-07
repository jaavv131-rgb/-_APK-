package com.example.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.AppLanguage
import com.example.core.AppThemeMode
import com.example.core.LandmarkBackdrop
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.core.SyrianFlagView
import com.example.domain.model.GeoRegion
import com.example.domain.model.UserAccount
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianGreenLight
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.OtpPurpose
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SubscriptionViewModel

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation

private enum class SettingsSubPage {
    MAIN, CHANGE_PASSWORD, PRIVACY_PERMISSIONS, MEMBERSHIP_INFO, PRIVACY_POLICY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    authViewModel: AuthViewModel,
    userAccount: UserAccount?,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhotoUrl: String,
    userHandle: String,
    subscriptionViewModel: SubscriptionViewModel? = null,
    onOpenSubscriptions: () -> Unit = {},
    onOpenDeveloper: () -> Unit = {},
    onOpenSupport: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val geoMessage by settingsViewModel.geoStatusMessage.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    var subPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showLinkPhoneDialog by remember { mutableStateOf(false) }
    var govMenuExpanded by remember { mutableStateOf(false) }
    val activity = context as? Activity

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            settingsViewModel.refreshGeoWallpaperOnce()
        } else {
            Toast.makeText(
                context,
                if (strings.isArabic) "يمكنك اختيار المحافظة يدويًا في أي وقت" else "You can select a governorate wallpaper manually anytime",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(geoMessage) {
        geoMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            settingsViewModel.clearGeoStatus()
        }
    }

    LaunchedEffect(authUiState.statusMessage, authUiState.errorMessage) {
        val msg = authUiState.statusMessage ?: authUiState.errorMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            authViewModel.clearMessages()
        }
    }

    BackHandler {
        if (subPage != SettingsSubPage.MAIN) {
            subPage = SettingsSubPage.MAIN
        } else {
            onBack()
        }
    }

    when (subPage) {
        SettingsSubPage.CHANGE_PASSWORD -> {
            ChangePasswordScreen(
                authViewModel = authViewModel,
                onBack = { subPage = SettingsSubPage.MAIN }
            )
            return
        }
        SettingsSubPage.PRIVACY_PERMISSIONS -> {
            PrivacyPermissionsScreen(
                onBack = { subPage = SettingsSubPage.MAIN },
                onRefreshLocation = { settingsViewModel.refreshGeoWallpaperOnce() }
            )
            return
        }
        SettingsSubPage.MEMBERSHIP_INFO -> {
            AppInfoMembershipScreen(
                userAccount = userAccount,
                fallbackName = fallbackName,
                onBack = { subPage = SettingsSubPage.MAIN }
            )
            return
        }
        SettingsSubPage.PRIVACY_POLICY -> {
            PrivacyPolicyScreen(onBack = { subPage = SettingsSubPage.MAIN })
            return
        }
        SettingsSubPage.MAIN -> Unit
    }

    val displayName = userAccount?.displayName?.ifBlank { fallbackName } ?: fallbackName
    val email = userAccount?.email?.ifBlank { fallbackEmail } ?: fallbackEmail
    val photoUrl = userAccount?.photoUrl?.ifBlank { fallbackPhotoUrl } ?: fallbackPhotoUrl
    val governorate = userAccount?.governorate?.ifBlank { settings.selectedRegion.nameAr } ?: settings.selectedRegion.nameAr
    val bio = userAccount?.bio.orEmpty()
    val membershipCode = userAccount?.membershipCode?.ifBlank { "THW-SYR-2026" } ?: "THW-SYR-2026"

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-header
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                }
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Account Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (photoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp).clip(CircleShape)
                                    )
                                } else {
                                    Surface(shape = CircleShape, color = SyrianGreen, modifier = Modifier.size(56.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(displayName.take(1), color = SyrianWhite, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Column {
                                    Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (email.isNotBlank()) {
                                        Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "$governorate • $membershipCode",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SyrianGreen
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showEditProfileDialog = true },
                                modifier = Modifier.testTag("settings_edit_profile_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = if (strings.isArabic) "تعديل الحساب" else "Edit Account", tint = SyrianGreen)
                            }
                        }
                    }
                }
            }

            // 1b. Unified Account Linked Sign-In Methods (Prevents duplicate accounts)
            item {
                val providerTick = authUiState.authProvidersTick
                val hasEmailPw = remember(providerTick) { authViewModel.hasPasswordProvider() }
                val hasPhone = remember(providerTick) { authViewModel.hasPhoneProvider() }
                val hasGoogle = remember(providerTick) { authViewModel.hasGoogleProvider() }
                val linkedPhone = remember(providerTick, userAccount?.phoneNumber) {
                    authViewModel.linkedPhoneNumber().ifBlank { userAccount?.phoneNumber.orEmpty() }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth().testTag("settings_linked_providers_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = SyrianGreen)
                            Text(
                                text = if (strings.isArabic) "طرق الدخول المرتبطة بالحساب الموحّد" else "Unified Account Sign-In Methods",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (strings.isArabic)
                                "ربط طرق الدخول يضمن استخدام نفس الحساب والبيانات دون تكرار."
                            else
                                "Link your sign-in methods to keep one unified account with all your data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LinkedProviderRow(
                            icon = Icons.Filled.Email,
                            title = if (strings.isArabic) "البريد الإلكتروني وكلمة المرور" else "Email & Password",
                            detail = email.ifBlank { if (strings.isArabic) "غير مرتبط ببريد" else "No email attached" },
                            isLinked = hasEmailPw,
                            actionLabel = if (!hasEmailPw && email.isNotBlank()) (if (strings.isArabic) "تعيين كلمة مرور" else "Set Password") else null,
                            testTag = "link_email_provider_btn",
                            onAction = { subPage = SettingsSubPage.CHANGE_PASSWORD }
                        )

                        HorizontalDivider()

                        LinkedProviderRow(
                            icon = Icons.Filled.Phone,
                            title = if (strings.isArabic) "رقم الهاتف (OTP)" else "Phone Number (OTP)",
                            detail = linkedPhone.ifBlank { if (strings.isArabic) "غير مرتبط برقم موثق" else "Not verified via OTP" },
                            isLinked = hasPhone,
                            actionLabel = if (!hasPhone) (if (strings.isArabic) "ربط برمز OTP" else "Link Phone") else null,
                            testTag = "link_phone_provider_btn",
                            onAction = {
                                authViewModel.resetOtpSession()
                                showLinkPhoneDialog = true
                            }
                        )

                        HorizontalDivider()

                        LinkedProviderRow(
                            icon = Icons.Filled.AccountCircle,
                            title = "Google Sign-In",
                            detail = if (hasGoogle) (if (strings.isArabic) "مرتبط بحسابك" else "Linked") else (if (strings.isArabic) "غير مرتبط بعد" else "Not linked yet"),
                            isLinked = hasGoogle,
                            actionLabel = if (!hasGoogle) (if (strings.isArabic) "ربط Google" else "Link Google") else null,
                            testTag = "link_google_provider_btn",
                            onAction = { authViewModel.linkGoogleAccount(context, strings.isArabic) }
                        )
                    }
                }
            }

            // 2. Theme & Language
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Brightness6, contentDescription = null, tint = SyrianGreen)
                            Text(
                                text = if (strings.isArabic) "المظهر واللغة" else "Theme & Language",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                val label = when (mode) {
                                    AppThemeMode.SYSTEM -> if (strings.isArabic) "تلقائي" else "System"
                                    AppThemeMode.LIGHT -> if (strings.isArabic) "نهاري" else "Light"
                                    AppThemeMode.DARK -> if (strings.isArabic) "ليلي" else "Dark"
                                }
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { settingsViewModel.setThemeMode(mode) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SyrianGreen,
                                        selectedLabelColor = SyrianWhite
                                    )
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(20.dp))
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.language == lang,
                                    onClick = { settingsViewModel.setLanguage(lang) },
                                    label = { Text(if (lang == AppLanguage.ARABIC) "العربية (RTL)" else "English (LTR)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SyrianGreen,
                                        selectedLabelColor = SyrianWhite
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 3. Smart Geo-Wallpaper Settings
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = SyrianGreen)
                                Text(
                                    text = if (strings.isArabic) "نظام الخلفيات الجغرافية الذكي" else "Smart Geo-Wallpapers",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    settingsViewModel.refreshGeoWallpaperOnce()
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            }) {
                                Icon(Icons.Filled.Refresh, contentDescription = if (strings.isArabic) "تحديث الموقع" else "Refresh Location", tint = SyrianGreen)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (strings.isArabic) "تحديد تلقائي عند الطلب (دون استنزاف البطارية)" else "Auto-detect on demand (battery safe)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = settings.selectedRegion.displayLandmark(strings.isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SyrianGreen
                                )
                            }
                            Switch(
                                checked = settings.autoGeoWallpaper,
                                onCheckedChange = { enabled ->
                                    if (enabled && ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    }
                                    settingsViewModel.setAutoGeoWallpaper(enabled)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = SyrianWhite, checkedTrackColor = SyrianGreen)
                            )
                        }

                        ExposedDropdownMenuBox(
                            expanded = govMenuExpanded,
                            onExpandedChange = { govMenuExpanded = !govMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = settings.selectedRegion.displayName(strings.isArabic),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(if (strings.isArabic) "اختيار الخلفية يدويًا" else "Manual Wallpaper Region") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("settings_region_picker")
                            )
                            ExposedDropdownMenu(
                                expanded = govMenuExpanded,
                                onDismissRequest = { govMenuExpanded = false }
                            ) {
                                GeoRegion.entries.forEach { region ->
                                    DropdownMenuItem(
                                        text = { Text("${region.displayName(strings.isArabic)} — ${region.displayLandmark(strings.isArabic)}") },
                                        onClick = {
                                            settingsViewModel.selectManualRegion(region)
                                            govMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Chat Customization
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Forum, contentDescription = null, tint = SyrianGreen)
                            Text(
                                text = if (strings.isArabic) "تخصيص المحادثات" else "Chat Customization",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (strings.isArabic) "تفعيل خلفيات المحافظات في المحادثة" else "Enable governorate wallpaper in chats", modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.chatWallpaperEnabled,
                                onCheckedChange = settingsViewModel::setChatWallpaperEnabled,
                                colors = SwitchDefaults.colors(checkedThumbColor = SyrianWhite, checkedTrackColor = SyrianGreen)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (strings.isArabic) "تباعد مضغوط لفقاعات الرسائل" else "Compact message bubble density", modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.compactChatDensity,
                                onCheckedChange = settingsViewModel::setCompactChatDensity,
                                colors = SwitchDefaults.colors(checkedThumbColor = SyrianWhite, checkedTrackColor = SyrianGreen)
                            )
                        }
                    }
                }
            }

            // 5. Navigation Items: Privacy & Permissions, Membership, Privacy Policy, Updates
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsActionRow(
                            icon = Icons.Filled.WorkspacePremium,
                            title = if (strings.isArabic) "الاشتراكات والباقات (THAWRA PRO / PLUS)" else "Subscriptions & Plans",
                            subtitle = if (strings.isArabic) "شام كاش، سيريتل كاش، MTN Cash • تبدأ من 100 ل.س" else "Sham Cash, Syriatel Cash, MTN Cash",
                            testTag = "settings_subscription_row",
                            onClick = onOpenSubscriptions
                        )
                        if (subscriptionViewModel?.isDeveloper == true) {
                            HorizontalDivider()
                            SettingsActionRow(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = if (strings.isArabic) "لوحة المطوّر" else "Developer Dashboard",
                                subtitle = if (strings.isArabic) "إدارة المستخدمين، المدفوعات، الأسعار، التجربة والنماذج" else "Manage users, payments, pricing, trial & AI models",
                                testTag = "settings_developer_row",
                                onClick = onOpenDeveloper
                            )
                        }
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.Key,
                            title = strings.changePassword,
                            subtitle = if (strings.isArabic) "تحديث كلمة المرور مع التحقق من هويتك" else "Verify identity & update account password",
                            testTag = "settings_change_password_row",
                            onClick = { subPage = SettingsSubPage.CHANGE_PASSWORD }
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.SupportAgent,
                            title = if (strings.isArabic) "مركز الدعم الفني والتذاكر" else "Technical Support Center",
                            subtitle = if (strings.isArabic) "إرسال طلب دعم، إرفاق لقطات، ومتابعة الردود" else "Submit tickets, attach screenshots & track replies",
                            testTag = "settings_support_row",
                            onClick = onOpenSupport
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.Security,
                            title = if (strings.isArabic) "إدارة الأذونات والخصوصية" else "Privacy & Permissions Manager",
                            subtitle = if (strings.isArabic) "عرض حالة الأذونات والانتقال لإعدادات النظام" else "Check permissions status & system settings",
                            testTag = "settings_privacy_permissions_row",
                            onClick = { subPage = SettingsSubPage.PRIVACY_PERMISSIONS }
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.Badge,
                            title = if (strings.isArabic) "معلومات التطبيق والعضوية الدائمة" else "App Info & Permanent Membership",
                            subtitle = "تورة AI PERMANENT • $membershipCode",
                            testTag = "settings_membership_row",
                            onClick = { subPage = SettingsSubPage.MEMBERSHIP_INFO }
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.Policy,
                            title = if (strings.isArabic) "سياسة الخصوصية" else "Privacy Policy",
                            subtitle = if (strings.isArabic) "كيف نحمي بياناتك وأذوناتك" else "How your data & permissions are protected",
                            testTag = "settings_policy_row",
                            onClick = { subPage = SettingsSubPage.PRIVACY_POLICY }
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Filled.SystemUpdate,
                            title = if (strings.isArabic) "فحص التحديثات" else "Check for Updates",
                            subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            testTag = "settings_updates_row",
                            onClick = { showUpdateDialog = true }
                        )
                    }
                }
            }

            // 6. Sign Out
            item {
                Button(
                    onClick = { authViewModel.signOut(context) },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_sign_out_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianRed, contentColor = SyrianWhite)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.signOut, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            initialName = displayName,
            initialHandle = userHandle,
            initialGov = governorate,
            initialBio = bio,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, handle, gov, newBio ->
                authViewModel.updateProfile(name, handle, gov, newBio)
                showEditProfileDialog = false
            }
        )
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            icon = { Icon(Icons.Filled.Info, contentDescription = null, tint = SyrianGreen) },
            title = { Text(if (strings.isArabic) "معلومات الإصدار" else "Version Status") },
            text = {
                Text(
                    if (strings.isArabic)
                        "أنت تستخدم الإصدار ${BuildConfig.VERSION_NAME} (رمز البناء ${BuildConfig.VERSION_CODE}) من تطبيق تورة AI. تتم التحديثات الرسمية عبر قناة التوزيع المعتمدة للتطبيق."
                    else
                        "You are running تورة AI v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}). Official updates are distributed via your app distribution channel."
                )
            },
            confirmButton = {
                TextButton(onClick = { showUpdateDialog = false }) {
                    Text(if (strings.isArabic) "حسنًا" else "OK")
                }
            }
        )
    }

    if (showLinkPhoneDialog && activity != null) {
        LinkPhoneOtpDialog(
            activity = activity,
            authViewModel = authViewModel,
            authUiState = authUiState,
            onDismiss = {
                authViewModel.resetOtpSession()
                showLinkPhoneDialog = false
            }
        )
    }
}

@Composable
private fun LinkedProviderRow(
    icon: ImageVector,
    title: String,
    detail: String,
    isLinked: Boolean,
    actionLabel: String?,
    testTag: String,
    onAction: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = if (isLinked) SyrianGreen else MaterialTheme.colorScheme.onSurfaceVariant)
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (isLinked) {
            Surface(shape = RoundedCornerShape(999.dp), color = SyrianGreen.copy(alpha = 0.14f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (strings.isArabic) "مرتبط" else "Linked",
                        style = MaterialTheme.typography.labelSmall,
                        color = SyrianGreen
                    )
                }
            }
        } else if (actionLabel != null) {
            TextButton(onClick = onAction, modifier = Modifier.testTag(testTag)) {
                Text(actionLabel, color = SyrianGreen, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LinkPhoneOtpDialog(
    activity: Activity,
    authViewModel: AuthViewModel,
    authUiState: com.example.ui.viewmodel.AuthUiState,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var dialCode by remember { mutableStateOf("+963") }
    var phoneDigits by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Phone, contentDescription = null, tint = SyrianGreen) },
        title = { Text(if (strings.isArabic) "ربط رقم الهاتف بالحساب الموحّد" else "Link Phone Number (OTP)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (strings.isArabic)
                        "أدخل رقم هاتفك مع مفتاح الدولة (مثال: +963) لتصلك رسالة SMS وتوثيق الرقم ضمن حسابك الحالي."
                    else
                        "Enter your phone number with country code (e.g. +963) to link it to this account.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (authUiState.verificationId == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dialCode,
                            onValueChange = { dialCode = it },
                            label = { Text(if (strings.isArabic) "المفتاح" else "Code") },
                            singleLine = true,
                            modifier = Modifier.weight(0.35f)
                        )
                        OutlinedTextField(
                            value = phoneDigits,
                            onValueChange = { phoneDigits = it.filter(Char::isDigit); localError = null },
                            label = { Text(strings.phoneLabel) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.filter(Char::isDigit).take(6); localError = null },
                        label = { Text(strings.otpLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!localError.isNullOrBlank()) {
                    Text(localError.orEmpty(), color = SyrianRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (authUiState.verificationId == null) {
                Button(
                    onClick = {
                        val e164 = com.example.repository.AuthInputValidator.normalizePhoneNumber(dialCode, phoneDigits)
                        if (!com.example.repository.AuthInputValidator.isValidE164Phone(e164)) {
                            localError = if (strings.isArabic) "أدخل رقم هاتف صحيحًا" else "Enter a valid phone number"
                        } else {
                            authViewModel.sendPhoneOtp(
                                activity = activity,
                                fullPhoneNumber = e164,
                                isArabic = strings.isArabic,
                                purpose = OtpPurpose.LINK_TO_ACCOUNT
                            )
                        }
                    },
                    enabled = !authUiState.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                ) {
                    Text(if (strings.isArabic) "إرسال رمز SMS" else "Send OTP")
                }
            } else {
                Button(
                    onClick = {
                        authViewModel.verifyPhoneOtp(otpCode, strings.isArabic) {
                            onDismiss()
                        }
                    },
                    enabled = !authUiState.isLoading && otpCode.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                ) {
                    Text(if (strings.isArabic) "تأكيد وربط الرقم" else "Verify & Link")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = SyrianGreen)
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PrivacyPermissionsScreen(
    onBack: () -> Unit,
    onRefreshLocation: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    var locationGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        locationGranted = granted
        if (granted) onRefreshLocation()
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                }
                Text(
                    text = if (strings.isArabic) "إدارة الأذونات والخصوصية" else "Privacy & Permissions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PermissionStatusRow(
                    title = if (strings.isArabic) "الموقع الجغرافي (أثناء الاستخدام)" else "Coarse Location (While in Use)",
                    reason = if (strings.isArabic) "لاختيار خلفية محافظتك السورية تلقائيًا دون تشغيل GPS المستمر." else "For automatic governorate landmark wallpaper without continuous GPS.",
                    granted = locationGranted,
                    actionLabel = if (!locationGranted) strings.allow else null,
                    onAction = { locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                )
            }
            item {
                PermissionStatusRow(
                    title = if (strings.isArabic) "منتقي الصور (Photo Picker)" else "Android Photo Picker",
                    reason = if (strings.isArabic) "وصول آمن ومقيد فقط للصور التي تختارها." else "Zero-permission access restricted strictly to user-picked photos.",
                    granted = true,
                    badgeOverride = strings.zeroPermission
                )
            }
            item {
                PermissionStatusRow(
                    title = if (strings.isArabic) "الوصول للملفات (SAF)" else "Files via SAF",
                    reason = if (strings.isArabic) "تصدير واستيراد الملفات عبر منتقي النظام الرسمي." else "Imports and exports files safely using Android Storage Access Framework.",
                    granted = true,
                    badgeOverride = strings.zeroPermission
                )
            }
            item {
                PermissionStatusRow(
                    title = if (strings.isArabic) "الميكروفون (اختياري)" else "Microphone (Optional)",
                    reason = if (strings.isArabic) "للإملاء الصوتي في المحادثات والمساعد الذكي." else "Used only for voice dictation in Chats & AI Assistant.",
                    granted = micGranted,
                    actionLabel = if (!micGranted) strings.allow else null,
                    onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    PermissionStatusRow(
                        title = if (strings.isArabic) "الإشعارات (اختياري)" else "Notifications (Optional)",
                        reason = if (strings.isArabic) "تنبيهات الرسائل الواردة." else "Incoming message alerts.",
                        granted = notificationsGranted,
                        actionLabel = if (!notificationsGranted) strings.allow else null,
                        onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            }
            item {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_system_app_settings"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.openSystemSettings, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    reason: String,
    granted: Boolean,
    badgeOverride: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (granted) SyrianGreen.copy(alpha = 0.16f) else SyrianRed.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (granted) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = badgeOverride ?: if (granted) strings.granted else strings.notGranted,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (granted) SyrianGreen else SyrianRed
                        )
                    }
                }
            }
            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun AppInfoMembershipScreen(
    userAccount: UserAccount?,
    fallbackName: String,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val displayName = userAccount?.displayName?.ifBlank { fallbackName } ?: fallbackName
    val membershipCode = userAccount?.membershipCode?.ifBlank { "THW-SYR-2026" } ?: "THW-SYR-2026"

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                }
                Text(
                    text = if (strings.isArabic) "معلومات التطبيق والعضوية الدائمة" else "App Info & Permanent Membership",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Permanent Membership Identity Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().testTag("permanent_membership_card"),
                    border = BorderStroke(1.5.dp, BasaltGold.copy(alpha = 0.8f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        LandmarkBackdrop(
                            drawableRes = R.drawable.img_bosra_theater,
                            contentDescription = strings.bosraCaption,
                            scrimAlphaTop = 0.60f,
                            scrimAlphaBottom = 0.92f,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SyrianFlagRibbon(height = 6.dp)
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.Verified, contentDescription = null, tint = BasaltGold)
                                        Text(
                                            text = "تورة AI PERMANENT",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BasaltGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    SyrianFlagView(modifier = Modifier.size(width = 48.dp, height = 30.dp))
                                }

                                Text(
                                    text = if (strings.isArabic) "العضوية الدائمة لتطبيق تورة AI" else "تورة AI Permanent Identity Card",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SyrianWhite,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SyrianGreenLight,
                                    fontWeight = FontWeight.Bold
                                )

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SyrianBlack.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = if (strings.isArabic) "رمز العضوية: $membershipCode" else "Member ID: $membershipCode",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SyrianWhite,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }

                                Text(
                                    text = if (strings.isArabic)
                                        "ملاحظة: هذه البطاقة ميزة هوية رقمية عرضية مجانية داخل التطبيق ولا تمثل اشتراكًا مدفوعًا أو ترقية خادم مدفوعة."
                                    else
                                        "Notice: This card is a complimentary in-app identity display badge and does not represent a paid subscription or billed entitlement.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SyrianWhite.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            // App Identity Info
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.appTitleAr,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${if (strings.isArabic) "الإصدار" else "Version"}: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                }
                Text(
                    text = if (strings.isArabic) "سياسة الخصوصية" else "Privacy Policy",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (strings.isArabic) "التزام الخصوصية في تورة AI" else "تورة AI Privacy Commitment",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (strings.isArabic)
                                "• المصادقة: تتم عبر Google Sign-In و Firebase Authentication دون تخزين كلمات مرور.\n" +
                                    "• الموقع الجغرافي: يُستخدم فقط عند الطلب أو أثناء فتح التطبيق لتحديد خلفية المحافظة السورية دون تتبع مستمر في الخلفية.\n" +
                                    "• الصور والملفات: يعتمد التطبيق على Android Photo Picker و Storage Access Framework بحيث لا يصل إلا إلى العناصر التي تختارها بنفسك.\n" +
                                    "• المساعد الذكي والاستوديو: تتم معالجة الطلبات عبر Firebase AI Logic المحمي بـ Firebase App Check.\n" +
                                    "• قواعد البيانات: محادثاتك وبياناتك الخاصة محمية بقواعد أمان Firebase Firestore لكل مستخدم."
                            else
                                "• Authentication uses official Google Sign-In & Firebase Auth.\n" +
                                    "• Location uses single balanced-power lookups while in the app to select your governorate wallpaper without continuous GPS tracking.\n" +
                                    "• Photos & Files rely strictly on Android Photo Picker and Storage Access Framework.\n" +
                                    "• AI Assistant & Photo Studio AI use Firebase AI Logic protected by Firebase App Check.\n" +
                                    "• Private profiles and chat threads are enforced by strict per-user Firestore Security Rules.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileDialog(
    initialName: String,
    initialHandle: String,
    initialGov: String,
    initialBio: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initialName) }
    var handle by remember { mutableStateOf(initialHandle) }
    var bio by remember { mutableStateOf(initialBio) }
    var selectedGov by remember {
        mutableStateOf(
            GeoRegion.entries.firstOrNull { it.nameAr == initialGov || it.nameEn == initialGov } ?: GeoRegion.DARAA
        )
    }
    var govMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isArabic) "تعديل الملف الشخصي" else "Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.displayNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text(strings.handleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = govMenuExpanded,
                    onExpandedChange = { govMenuExpanded = !govMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedGov.displayName(strings.isArabic),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.governorateLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govMenuExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = govMenuExpanded,
                        onDismissRequest = { govMenuExpanded = false }
                    ) {
                        GeoRegion.entries.forEach { gov ->
                            DropdownMenuItem(
                                text = { Text(gov.displayName(strings.isArabic)) },
                                onClick = {
                                    selectedGov = gov
                                    govMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(strings.bioLabel) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, handle, selectedGov.nameAr, bio) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
            ) {
                Text(strings.saveProfile)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun ChangePasswordScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val hasPasswordProvider = remember { authViewModel.hasPasswordProvider() }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("change_password_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                }
                Text(
                    text = strings.changePassword,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (hasPasswordProvider) {
                            if (strings.isArabic)
                                "للتحقق من هويتك قبل تحديث كلمة المرور، يرجى إدخال كلمة المرور الحالية ثم كلمة المرور الجديدة."
                            else
                                "Verify your identity by entering your current password before setting a new one."
                        } else {
                            if (strings.isArabic)
                                "تم التحقق من جلستك النشطة عبر Google أو الهاتف. يمكنك تعيين كلمة مرور لحسابك الآن."
                            else
                                "Your active session is verified. You can link a password to your account now."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (hasPasswordProvider) {
                        OutlinedTextField(
                            value = currentPassword,
                            onValueChange = { currentPassword = it; localError = null },
                            label = { Text(if (strings.isArabic) "كلمة المرور الحالية" else "Current Password") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SyrianGreen) },
                            trailingIcon = {
                                IconButton(onClick = { showCurrent = !showCurrent }) {
                                    Icon(
                                        if (showCurrent) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth().testTag("change_pw_current_input")
                        )
                    }

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it; localError = null },
                        label = { Text(if (strings.isArabic) "كلمة المرور الجديدة" else "New Password") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = SyrianGreen) },
                        trailingIcon = {
                            IconButton(onClick = { showNew = !showNew }) {
                                Icon(
                                    if (showNew) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("change_pw_new_input")
                    )

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; localError = null },
                        label = { Text(strings.confirmPasswordLabel) },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = SyrianGreen) },
                        visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("change_pw_confirm_input")
                    )

                    if (!localError.isNullOrBlank()) {
                        Text(localError.orEmpty(), color = SyrianRed, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            when {
                                hasPasswordProvider && currentPassword.isBlank() ->
                                    localError = if (strings.isArabic) "أدخل كلمة المرور الحالية للتحقق" else "Enter your current password"
                                newPassword.length < 6 ->
                                    localError = if (strings.isArabic) "كلمة المرور الجديدة يجب أن تكون 6 أحرف على الأقل" else "New password must be at least 6 characters"
                                newPassword != confirmPassword ->
                                    localError = if (strings.isArabic) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
                                else -> {
                                    authViewModel.changePassword(
                                        currentPassword = if (hasPasswordProvider) currentPassword else null,
                                        newPassword = newPassword,
                                        isArabic = strings.isArabic
                                    ) {
                                        onBack()
                                    }
                                }
                            }
                        },
                        enabled = !authUiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("change_pw_submit_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                    ) {
                        Text(strings.changePassword, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

