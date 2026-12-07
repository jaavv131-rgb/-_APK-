package com.example.ui.permissions

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite

@Composable
fun PermissionsOnboardingScreen(
    onLocationGranted: () -> Unit,
    onFinish: () -> Unit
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

    var activeStep by remember { mutableIntStateOf(0) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        locationGranted = granted
        if (granted) onLocationGranted()
        activeStep = 1
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
        activeStep = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 4 else 5
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        activeStep = 5
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            SyrianFlagRibbon(height = 5.dp)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = SyrianGreen,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = strings.permissionsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = strings.permissionsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Step 0: Location (Sequential request #1)
                PermissionGuideCard(
                    icon = Icons.Filled.LocationOn,
                    title = if (strings.isArabic) "الموقع الجغرافي (أثناء الاستخدام فقط)" else "Location (While Using App)",
                    reason = if (strings.isArabic)
                        "يُستخدم مرة واحدة لتحديد محافظتك السورية وعرض خلفيات معالمها تلقائيًا (مثل بصرى الشام، دمشق، حلب، حماة، اللاذقية) دون استنزاف البطارية."
                    else
                        "Used periodically while in app to apply your governorate's landmark wallpaper without continuous GPS drain.",
                    isGranted = locationGranted,
                    isHighlighted = activeStep == 0,
                    badgeText = if (locationGranted) strings.granted else strings.optional,
                    onAllow = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                    onSkip = { activeStep = 1 }
                )

                // Step 1: Photo Picker (Zero-permission)
                PermissionGuideCard(
                    icon = Icons.Filled.PhotoLibrary,
                    title = if (strings.isArabic) "منتقي الصور الرسمي (Android Photo Picker)" else "Official Android Photo Picker",
                    reason = if (strings.isArabic)
                        "نستخدم منتقي الصور الرسمي من Android لاختيار الصور في استوديو الصور والمحادثات والمنشورات دون طلب أي إذن وصول عام للصور."
                    else
                        "Uses Android's zero-permission Photo Picker so the app only sees photos you explicitly select.",
                    isGranted = true,
                    isHighlighted = activeStep == 1,
                    badgeText = strings.zeroPermission,
                    onAllow = { activeStep = 2 },
                    onSkip = { activeStep = 2 },
                    zeroPermission = true
                )

                // Step 2: SAF Files (Zero-permission)
                PermissionGuideCard(
                    icon = Icons.Filled.FolderOpen,
                    title = if (strings.isArabic) "الوصول إلى الملفات (Storage Access Framework)" else "Files via Storage Access Framework",
                    reason = if (strings.isArabic)
                        "يتم استيراد وتصدير الأكواد والملفات (PDF / HTML / TXT / JSON) عبر منتقي الملفات الرسمي في النظام دون طلب صلاحيات تخزين شاملة."
                    else
                        "Imports and exports documents safely through Android's Storage Access Framework without broad storage access.",
                    isGranted = true,
                    isHighlighted = activeStep == 2,
                    badgeText = strings.zeroPermission,
                    onAllow = { activeStep = 3 },
                    onSkip = { activeStep = 3 },
                    zeroPermission = true
                )

                // Step 3: Microphone (Optional sequential request #2)
                PermissionGuideCard(
                    icon = Icons.Filled.Mic,
                    title = if (strings.isArabic) "الميكروفون (اختياري لميزات الصوت)" else "Microphone (Optional Voice Input)",
                    reason = if (strings.isArabic)
                        "مطلوب فقط عند استخدام الإملاء الصوتي في المساعد الذكي أو المحادثات. يمكنك التخطي واستخدام التطبيق بشكل كامل."
                    else
                        "Only used when you tap voice dictation in AI Assistant or Chats. Safe to skip.",
                    isGranted = micGranted,
                    isHighlighted = activeStep == 3,
                    badgeText = if (micGranted) strings.granted else strings.optional,
                    onAllow = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onSkip = {
                        activeStep = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 4 else 5
                    }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionGuideCard(
                        icon = Icons.Filled.Notifications,
                        title = if (strings.isArabic) "الإشعارات (اختياري للرسائل)" else "Notifications (Optional Chat Alerts)",
                        reason = if (strings.isArabic)
                            "لتنبيهك عند وصول رسائل جديدة في المحادثات."
                        else
                            "Alerts you when new messages arrive in Chats.",
                        isGranted = notificationsGranted,
                        isHighlighted = activeStep == 4,
                        badgeText = if (notificationsGranted) strings.granted else strings.optional,
                        onAllow = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        onSkip = { activeStep = 5 }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(strings.openSystemSettings)
                    }

                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("permissions_continue_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SyrianGreen,
                            contentColor = SyrianWhite
                        )
                    ) {
                        Text(strings.continueToApp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionGuideCard(
    icon: ImageVector,
    title: String,
    reason: String,
    isGranted: Boolean,
    isHighlighted: Boolean,
    badgeText: String,
    onAllow: () -> Unit,
    onSkip: () -> Unit,
    zeroPermission: Boolean = false
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isHighlighted)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else
                MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(icon, contentDescription = null, tint = SyrianGreen)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isGranted) SyrianGreen.copy(alpha = 0.16f) else SyrianRed.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isGranted) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = SyrianGreen,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isGranted) SyrianGreen else SyrianRed
                        )
                    }
                }
            }

            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!zeroPermission && !isGranted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSkip,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.skipForNow)
                    }
                    Button(
                        onClick = onAllow,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
                    ) {
                        Text(strings.allow, color = SyrianWhite)
                    }
                }
            } else if (zeroPermission && isHighlighted) {
                Button(
                    onClick = onAllow,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
                ) {
                    Text(if (strings.isArabic) "فهمت • التالي" else "Got it • Next", color = SyrianWhite)
                }
            }
        }
    }
}
