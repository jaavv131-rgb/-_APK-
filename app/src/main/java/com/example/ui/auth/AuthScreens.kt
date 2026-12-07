package com.example.ui.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LandmarkBackdrop
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.core.SyrianFlagView
import com.example.domain.model.GeoRegion
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianGreenLight
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.AuthUiState

private enum class SignInMethod {
    EMAIL, PHONE, GOOGLE
}

private data class CountryDialCode(val code: String, val labelAr: String, val labelEn: String)

private val COUNTRY_DIAL_CODES = listOf(
    CountryDialCode("+963", "سوريا (+963)", "Syria (+963)"),
    CountryDialCode("+962", "الأردن (+962)", "Jordan (+962)"),
    CountryDialCode("+961", "لبنان (+961)", "Lebanon (+961)"),
    CountryDialCode("+90", "تركيا (+90)", "Turkey (+90)"),
    CountryDialCode("+966", "السعودية (+966)", "Saudi Arabia (+966)"),
    CountryDialCode("+971", "الإمارات (+971)", "UAE (+971)"),
    CountryDialCode("+20", "مصر (+20)", "Egypt (+20)"),
    CountryDialCode("+49", "ألمانيا (+49)", "Germany (+49)"),
    CountryDialCode("+1", "أمريكا/كندا (+1)", "US/CA (+1)")
)

@Composable
fun WelcomeScreen(
    onNavigateToAuth: (startOnRegister: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current

    Box(modifier = Modifier.fillMaxSize()) {
        LandmarkBackdrop(
            drawableRes = R.drawable.img_bosra_theater,
            contentDescription = strings.bosraCaption,
            scrimAlphaTop = 0.45f,
            scrimAlphaBottom = 0.92f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SyrianFlagView(modifier = Modifier.size(width = 56.dp, height = 34.dp))
                    Column {
                        Text(
                            text = strings.appTitleAr,
                            style = MaterialTheme.typography.titleLarge,
                            color = SyrianWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.bosraCaption,
                            style = MaterialTheme.typography.labelMedium,
                            color = SyrianWhite.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.welcomeTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = SyrianWhite,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.welcomeSubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SyrianWhite.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SyrianBlack.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.16f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WelcomeFeatureRow(Icons.Filled.Forum, if (strings.isArabic) "محادثات فورية بخلفيات المحافظات السورية" else "Instant chats with Syrian governorate wallpapers")
                        WelcomeFeatureRow(Icons.Filled.AutoAwesome, if (strings.isArabic) "مساعد ذكي يدعم العربية والبرمجة والتلخيص" else "Arabic-ready AI assistant for Q&A, writing & code")
                        WelcomeFeatureRow(Icons.Filled.Search, if (strings.isArabic) "محرك البحث THAWRA SEARCH ومتصفح THAWRA BROWSER" else "Live THAWRA SEARCH & multi-tab THAWRA BROWSER")
                        WelcomeFeatureRow(Icons.Filled.Code, if (strings.isArabic) "مختبر برمجة متكامل وتصدير PDF / HTML / JSON" else "Code Lab & Arabic RTL export to PDF, HTML, TXT, JSON")
                        WelcomeFeatureRow(Icons.Filled.Palette, if (strings.isArabic) "استوديو صور احترافي، مجتمع سوري، ودعم فني متكامل" else "Photo Studio, social hub & technical support")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { onNavigateToAuth(false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("welcome_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyrianGreen,
                        contentColor = SyrianWhite
                    )
                ) {
                    Text(strings.signInTab, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { onNavigateToAuth(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("welcome_register_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, SyrianWhite),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SyrianWhite)
                ) {
                    Text(strings.registerTab, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun WelcomeFeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = SyrianGreenLight, modifier = Modifier.size(20.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = SyrianWhite)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    initialRegisterTab: Boolean,
    authUiState: AuthUiState,
    onBack: (() -> Unit)?,
    onGoogleSignInClick: (
        displayName: String?,
        handle: String?,
        governorate: GeoRegion?,
        bio: String?
    ) -> Unit,
    onEmailSignInClick: (email: String, password: String) -> Unit,
    onSavedCredentialClick: (Activity) -> Unit,
    onEmailRegisterClick: (
        fullName: String,
        email: String,
        phoneNumber: String,
        password: String,
        governorate: GeoRegion,
        bio: String,
        termsAccepted: Boolean
    ) -> Unit,
    onSendOtpClick: (Activity, fullPhoneNumber: String, displayName: String?, governorate: GeoRegion?) -> Unit,
    onVerifyOtpClick: (smsCode: String) -> Unit,
    onResetOtpClick: () -> Unit,
    onSendPasswordResetClick: (email: String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val strings = LocalAppStrings.current

    var selectedTab by remember(initialRegisterTab) {
        mutableIntStateOf(if (initialRegisterTab) 1 else 0)
    }
    var signInMethod by remember { mutableStateOf(SignInMethod.EMAIL) }
    var registerMethod by remember { mutableStateOf(SignInMethod.EMAIL) }

    // Email sign-in state
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var loginPasswordVisible by remember { mutableStateOf(false) }

    // Phone OTP state
    var selectedDialCode by remember { mutableStateOf(COUNTRY_DIAL_CODES.first()) }
    var dialMenuExpanded by remember { mutableStateOf(false) }
    var phoneDigits by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }

    // Registration state
    var regName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPhoneDigits by remember { mutableStateOf("") }
    var regDialCode by remember { mutableStateOf(COUNTRY_DIAL_CODES.first()) }
    var regDialMenuExpanded by remember { mutableStateOf(false) }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }
    var regPassVisible by remember { mutableStateOf(false) }
    var regConfirmVisible by remember { mutableStateOf(false) }
    var regBio by remember { mutableStateOf("") }
    var selectedGov by remember { mutableStateOf(GeoRegion.DARAA) }
    var govMenuExpanded by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    var showTermsDialog by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = SyrianWhite,
        unfocusedTextColor = SyrianWhite,
        focusedBorderColor = SyrianGreenLight,
        unfocusedBorderColor = SyrianWhite.copy(alpha = 0.35f),
        focusedLabelColor = SyrianGreenLight,
        unfocusedLabelColor = SyrianWhite.copy(alpha = 0.72f),
        cursorColor = SyrianGreenLight
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LandmarkBackdrop(
            drawableRes = R.drawable.img_bosra_theater,
            contentDescription = strings.bosraCaption,
            scrimAlphaTop = 0.55f,
            scrimAlphaBottom = 0.92f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancel,
                            tint = SyrianWhite
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                SyrianFlagView(modifier = Modifier.size(width = 44.dp, height = 28.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.appTitleAr,
                    style = MaterialTheme.typography.titleLarge,
                    color = SyrianWhite,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SyrianBlack.copy(alpha = 0.86f)),
                border = BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.16f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SyrianFlagRibbon(height = 5.dp)

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = SyrianBlack.copy(alpha = 0.4f),
                        contentColor = SyrianWhite,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = SyrianGreenLight
                            )
                        }
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                localValidationError = null
                            },
                            modifier = Modifier.testTag("auth_login_tab"),
                            text = { Text(strings.signInTab, color = SyrianWhite) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                localValidationError = null
                            },
                            modifier = Modifier.testTag("auth_register_tab"),
                            text = { Text(strings.registerTab, color = SyrianWhite) }
                        )
                    }

                    AnimatedContent(targetState = selectedTab, label = "auth_tab") { tab ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (tab == 0) {
                                Text(
                                    text = if (strings.isArabic) "تسجيل الدخول إلى تورة AI" else "Sign In to تورة AI",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SyrianWhite,
                                    fontWeight = FontWeight.Bold
                                )

                                // Method selector: Email | Phone OTP | Google
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = signInMethod == SignInMethod.EMAIL,
                                        onClick = {
                                            signInMethod = SignInMethod.EMAIL
                                            localValidationError = null
                                        },
                                        label = { Text(if (strings.isArabic) "البريد" else "Email") },
                                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("auth_method_email"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SyrianGreen,
                                            selectedLabelColor = SyrianWhite,
                                            labelColor = SyrianWhite
                                        )
                                    )
                                    FilterChip(
                                        selected = signInMethod == SignInMethod.PHONE,
                                        onClick = {
                                            signInMethod = SignInMethod.PHONE
                                            localValidationError = null
                                        },
                                        label = { Text(if (strings.isArabic) "الهاتف OTP" else "Phone OTP") },
                                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("auth_method_phone"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SyrianGreen,
                                            selectedLabelColor = SyrianWhite,
                                            labelColor = SyrianWhite
                                        )
                                    )
                                    FilterChip(
                                        selected = signInMethod == SignInMethod.GOOGLE,
                                        onClick = {
                                            signInMethod = SignInMethod.GOOGLE
                                            localValidationError = null
                                        },
                                        label = { Text("Google") },
                                        leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("auth_method_google"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SyrianGreen,
                                            selectedLabelColor = SyrianWhite,
                                            labelColor = SyrianWhite
                                        )
                                    )
                                }

                                when (signInMethod) {
                                    SignInMethod.EMAIL -> {
                                        OutlinedTextField(
                                            value = loginEmail,
                                            onValueChange = { loginEmail = it; localValidationError = null },
                                            label = { Text(strings.emailLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = SyrianGreenLight) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth().testTag("login_email_input")
                                        )
                                        OutlinedTextField(
                                            value = loginPassword,
                                            onValueChange = { loginPassword = it; localValidationError = null },
                                            label = { Text(strings.passwordLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SyrianGreenLight) },
                                            trailingIcon = {
                                                IconButton(onClick = { loginPasswordVisible = !loginPasswordVisible }) {
                                                    Icon(
                                                        imageVector = if (loginPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = null,
                                                        tint = SyrianWhite
                                                    )
                                                }
                                            },
                                            visualTransformation = if (loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = { showForgotDialog = true },
                                                modifier = Modifier.testTag("forgot_password_button")
                                            ) {
                                                Text(strings.forgotPassword, color = SyrianGreenLight)
                                            }
                                            if (activity != null) {
                                                TextButton(
                                                    onClick = { onSavedCredentialClick(activity) },
                                                    modifier = Modifier.testTag("saved_password_fill_button")
                                                ) {
                                                    Icon(Icons.Filled.Key, contentDescription = null, tint = SyrianWhite, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (strings.isArabic) "كلمات المرور المحفوظة" else "Saved Passwords",
                                                        color = SyrianWhite
                                                    )
                                                }
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                if (!Patterns.EMAIL_ADDRESS.matcher(loginEmail.trim()).matches()) {
                                                    localValidationError = if (strings.isArabic) "أدخل بريدًا إلكترونيًا صحيحًا" else "Enter a valid email"
                                                } else if (loginPassword.length < 6) {
                                                    localValidationError = if (strings.isArabic) "كلمة المرور يجب أن تكون 6 أحرف على الأقل" else "Password must be at least 6 characters"
                                                } else {
                                                    onEmailSignInClick(loginEmail, loginPassword)
                                                }
                                            },
                                            enabled = !authUiState.isLoading,
                                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("email_sign_in_button"),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                        ) {
                                            if (authUiState.isLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                            } else {
                                                Text(strings.signInTab, style = MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                    }

                                    SignInMethod.PHONE -> {
                                        ExposedDropdownMenuBox(
                                            expanded = dialMenuExpanded,
                                            onExpandedChange = { dialMenuExpanded = !dialMenuExpanded }
                                        ) {
                                            OutlinedTextField(
                                                value = if (strings.isArabic) selectedDialCode.labelAr else selectedDialCode.labelEn,
                                                onValueChange = {},
                                                readOnly = true,
                                                label = { Text(if (strings.isArabic) "مفتاح الدولة" else "Country Code") },
                                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dialMenuExpanded) },
                                                colors = fieldColors,
                                                modifier = Modifier.menuAnchor().fillMaxWidth()
                                            )
                                            ExposedDropdownMenu(
                                                expanded = dialMenuExpanded,
                                                onDismissRequest = { dialMenuExpanded = false }
                                            ) {
                                                COUNTRY_DIAL_CODES.forEach { item ->
                                                    DropdownMenuItem(
                                                        text = { Text(if (strings.isArabic) item.labelAr else item.labelEn) },
                                                        onClick = {
                                                            selectedDialCode = item
                                                            dialMenuExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = phoneDigits,
                                            onValueChange = { phoneDigits = it.filter { ch -> ch.isDigit() } },
                                            label = { Text(strings.phoneLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, tint = SyrianGreenLight) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth().testTag("phone_number_input")
                                        )

                                        if (authUiState.verificationId == null) {
                                            Button(
                                                onClick = {
                                                    val clean = phoneDigits.trimStart('0')
                                                    if (clean.length < 7 || activity == null) {
                                                        localValidationError = if (strings.isArabic) "أدخل رقم هاتف صحيح" else "Enter a valid phone number"
                                                    } else {
                                                        onSendOtpClick(activity, "${selectedDialCode.code}$clean", null, null)
                                                    }
                                                },
                                                enabled = !authUiState.isLoading,
                                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("send_otp_button"),
                                                shape = RoundedCornerShape(16.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                            ) {
                                                if (authUiState.isLoading) {
                                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                                } else {
                                                    Text(if (strings.isArabic) "إرسال رمز التحقق OTP" else "Send OTP Code")
                                                }
                                            }
                                        } else {
                                            OutlinedTextField(
                                                value = otpCode,
                                                onValueChange = { otpCode = it.filter { ch -> ch.isDigit() }.take(6) },
                                                label = { Text(strings.otpLabel) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                colors = fieldColors,
                                                modifier = Modifier.fillMaxWidth().testTag("otp_code_input")
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        if (activity != null && authUiState.otpCountdownSec == 0) {
                                                            onSendOtpClick(activity, authUiState.otpPhoneNumber, null, null)
                                                        }
                                                    },
                                                    enabled = authUiState.otpCountdownSec == 0
                                                ) {
                                                    Text(
                                                        text = if (authUiState.otpCountdownSec > 0)
                                                            "${if (strings.isArabic) "إعادة الإرسال بعد" else "Resend in"} ${authUiState.otpCountdownSec}s"
                                                        else
                                                            if (strings.isArabic) "إعادة إرسال الرمز" else "Resend OTP",
                                                        color = SyrianGreenLight
                                                    )
                                                }
                                                TextButton(onClick = onResetOtpClick) {
                                                    Text(if (strings.isArabic) "تغيير الرقم" else "Change Number", color = SyrianWhite)
                                                }
                                            }

                                            Button(
                                                onClick = { onVerifyOtpClick(otpCode) },
                                                enabled = !authUiState.isLoading && otpCode.length >= 4,
                                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("verify_otp_button"),
                                                shape = RoundedCornerShape(16.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                            ) {
                                                if (authUiState.isLoading) {
                                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                                } else {
                                                    Text(if (strings.isArabic) "تأكيد الرمز والدخول" else "Verify & Sign In")
                                                }
                                            }
                                        }
                                    }

                                    SignInMethod.GOOGLE -> {
                                        Text(
                                            text = if (strings.isArabic)
                                                "سجّل الدخول بحسابك على Google لاستعادة جلسة العمل والمحادثات والملف الشخصي فورًا."
                                            else
                                                "Sign in with Google to restore your session, chats, and profile immediately.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SyrianWhite.copy(alpha = 0.85f)
                                        )
                                        Button(
                                            onClick = { onGoogleSignInClick(null, null, null, null) },
                                            enabled = !authUiState.isLoading,
                                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("google_sign_in_button"),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                        ) {
                                            if (authUiState.isLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                            } else {
                                                Text(strings.continueWithGoogle, style = MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                    }
                                }

                                if (signInMethod != SignInMethod.GOOGLE) {
                                    HorizontalDivider(color = SyrianWhite.copy(alpha = 0.14f))
                                    OutlinedButton(
                                        onClick = { onGoogleSignInClick(null, null, null, null) },
                                        enabled = !authUiState.isLoading,
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_quick_sign_in_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SyrianWhite)
                                    ) {
                                        Text(strings.continueWithGoogle)
                                    }
                                }
                            } else {
                                // CREATE ACCOUNT TAB
                                Text(
                                    text = if (strings.isArabic) "إنشاء حساب جديد في تورة AI" else "Create تورة AI Account",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SyrianWhite,
                                    fontWeight = FontWeight.Bold
                                )

                                // Method selector on Create Account tab: Email | Phone OTP | Google
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = registerMethod == SignInMethod.EMAIL,
                                        onClick = {
                                            registerMethod = SignInMethod.EMAIL
                                            localValidationError = null
                                        },
                                        label = { Text(if (strings.isArabic) "البريد" else "Email") },
                                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("register_method_email"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SyrianGreen,
                                            selectedLabelColor = SyrianWhite,
                                            labelColor = SyrianWhite
                                        )
                                    )
                                    FilterChip(
                                        selected = registerMethod == SignInMethod.PHONE,
                                        onClick = {
                                            registerMethod = SignInMethod.PHONE
                                            localValidationError = null
                                        },
                                        label = { Text(if (strings.isArabic) "الهاتف OTP" else "Phone OTP") },
                                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("register_method_phone"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SyrianGreen,
                                            selectedLabelColor = SyrianWhite,
                                            labelColor = SyrianWhite
                                        )
                                    )
                                    FilterChip(
                                        selected = registerMethod == SignInMethod.GOOGLE,
                                        onClick = {
                                            registerMethod = SignInMethod.GOOGLE
                                            localValidationError = null
                                        },
                                        label = { Text("Google") },
                                        leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("register_method_google"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SyrianGreen,
                                            selectedLabelColor = SyrianWhite,
                                            labelColor = SyrianWhite
                                        )
                                    )
                                }

                                if (registerMethod != SignInMethod.GOOGLE) {
                                    OutlinedTextField(
                                        value = regName,
                                        onValueChange = { regName = it; localValidationError = null },
                                        label = { Text(strings.displayNameLabel) },
                                        leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = SyrianGreenLight) },
                                        singleLine = true,
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth().testTag("register_name_input")
                                    )
                                }

                                when (registerMethod) {
                                    SignInMethod.EMAIL -> {
                                        OutlinedTextField(
                                            value = regEmail,
                                            onValueChange = { regEmail = it; localValidationError = null },
                                            label = { Text(strings.emailLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = SyrianGreenLight) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth().testTag("register_email_input")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ExposedDropdownMenuBox(
                                                expanded = regDialMenuExpanded,
                                                onExpandedChange = { regDialMenuExpanded = !regDialMenuExpanded },
                                                modifier = Modifier.weight(0.42f)
                                            ) {
                                                OutlinedTextField(
                                                    value = regDialCode.code,
                                                    onValueChange = {},
                                                    readOnly = true,
                                                    label = { Text(if (strings.isArabic) "المفتاح" else "Code") },
                                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = regDialMenuExpanded) },
                                                    colors = fieldColors,
                                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                                )
                                                ExposedDropdownMenu(
                                                    expanded = regDialMenuExpanded,
                                                    onDismissRequest = { regDialMenuExpanded = false }
                                                ) {
                                                    COUNTRY_DIAL_CODES.forEach { item ->
                                                        DropdownMenuItem(
                                                            text = { Text(if (strings.isArabic) item.labelAr else item.labelEn) },
                                                            onClick = {
                                                                regDialCode = item
                                                                regDialMenuExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = regPhoneDigits,
                                                onValueChange = { regPhoneDigits = it.filter { ch -> ch.isDigit() }; localValidationError = null },
                                                label = { Text(strings.phoneLabel) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                colors = fieldColors,
                                                modifier = Modifier.weight(0.58f).testTag("register_phone_input")
                                            )
                                        }

                                        OutlinedTextField(
                                            value = regPassword,
                                            onValueChange = { regPassword = it; localValidationError = null },
                                            label = { Text(strings.passwordLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SyrianGreenLight) },
                                            trailingIcon = {
                                                IconButton(onClick = { regPassVisible = !regPassVisible }) {
                                                    Icon(
                                                        imageVector = if (regPassVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = null,
                                                        tint = SyrianWhite
                                                    )
                                                }
                                            },
                                            visualTransformation = if (regPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth().testTag("register_password_input")
                                        )

                                        OutlinedTextField(
                                            value = regConfirmPassword,
                                            onValueChange = { regConfirmPassword = it; localValidationError = null },
                                            label = { Text(strings.confirmPasswordLabel) },
                                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SyrianGreenLight) },
                                            trailingIcon = {
                                                IconButton(onClick = { regConfirmVisible = !regConfirmVisible }) {
                                                    Icon(
                                                        imageVector = if (regConfirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = null,
                                                        tint = SyrianWhite
                                                    )
                                                }
                                            },
                                            visualTransformation = if (regConfirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth().testTag("register_confirm_password_input")
                                        )
                                    }

                                    SignInMethod.PHONE -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ExposedDropdownMenuBox(
                                                expanded = regDialMenuExpanded,
                                                onExpandedChange = { regDialMenuExpanded = !regDialMenuExpanded },
                                                modifier = Modifier.weight(0.42f)
                                            ) {
                                                OutlinedTextField(
                                                    value = regDialCode.code,
                                                    onValueChange = {},
                                                    readOnly = true,
                                                    label = { Text(if (strings.isArabic) "المفتاح" else "Code") },
                                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = regDialMenuExpanded) },
                                                    colors = fieldColors,
                                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                                )
                                                ExposedDropdownMenu(
                                                    expanded = regDialMenuExpanded,
                                                    onDismissRequest = { regDialMenuExpanded = false }
                                                ) {
                                                    COUNTRY_DIAL_CODES.forEach { item ->
                                                        DropdownMenuItem(
                                                            text = { Text(if (strings.isArabic) item.labelAr else item.labelEn) },
                                                            onClick = {
                                                                regDialCode = item
                                                                regDialMenuExpanded = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = regPhoneDigits,
                                                onValueChange = { regPhoneDigits = it.filter { ch -> ch.isDigit() }; localValidationError = null },
                                                label = { Text(strings.phoneLabel) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                colors = fieldColors,
                                                modifier = Modifier.weight(0.58f).testTag("register_phone_otp_input")
                                            )
                                        }
                                    }

                                    SignInMethod.GOOGLE -> {
                                        Text(
                                            text = if (strings.isArabic)
                                                "أنشئ حسابك فورًا باستخدام حساب Google ليتم ربط جميع بياناتك ومحادثاتك بأمان."
                                            else
                                                "Create your account immediately with Google Sign-In.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SyrianWhite.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                ExposedDropdownMenuBox(
                                    expanded = govMenuExpanded,
                                    onExpandedChange = { govMenuExpanded = !govMenuExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedGov.displayName(strings.isArabic),
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(strings.governorateLabel) },
                                        leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, tint = SyrianGreenLight) },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govMenuExpanded) },
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .testTag("register_governorate_picker")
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

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = termsAccepted,
                                        onCheckedChange = { termsAccepted = it; localValidationError = null },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = SyrianGreen,
                                            uncheckedColor = SyrianWhite
                                        ),
                                        modifier = Modifier.testTag("register_terms_checkbox")
                                    )
                                    Text(
                                        text = if (strings.isArabic) "أوافق على شروط الاستخدام وسياسة الخصوصية" else "I accept the Terms of Use & Privacy Policy",
                                        color = SyrianWhite,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { showTermsDialog = true }
                                    )
                                }

                                when (registerMethod) {
                                    SignInMethod.EMAIL -> {
                                        Button(
                                            onClick = {
                                                val cleanPhone = regPhoneDigits.trimStart('0')
                                                when {
                                                    regName.trim().length < 2 ->
                                                        localValidationError = if (strings.isArabic) "يرجى إدخال الاسم الكامل" else "Full name is required"
                                                    !Patterns.EMAIL_ADDRESS.matcher(regEmail.trim()).matches() ->
                                                        localValidationError = if (strings.isArabic) "صيغة البريد الإلكتروني غير صحيحة" else "Invalid email address"
                                                    cleanPhone.length < 7 ->
                                                        localValidationError = if (strings.isArabic) "أدخل رقم هاتف صحيحًا مع مفتاح الدولة" else "Enter a valid phone number"
                                                    regPassword.length < 6 ->
                                                        localValidationError = if (strings.isArabic) "كلمة المرور يجب أن تكون 6 أحرف على الأقل" else "Password must be at least 6 characters"
                                                    regPassword != regConfirmPassword ->
                                                        localValidationError = if (strings.isArabic) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
                                                    !termsAccepted ->
                                                        localValidationError = if (strings.isArabic) "يجب الموافقة على شروط الاستخدام أولاً" else "Please accept Terms of Use"
                                                    else -> {
                                                        localValidationError = null
                                                        onEmailRegisterClick(
                                                            regName.trim(),
                                                            regEmail.trim(),
                                                            "${regDialCode.code}$cleanPhone",
                                                            regPassword,
                                                            selectedGov,
                                                            regBio.trim(),
                                                            termsAccepted
                                                        )
                                                    }
                                                }
                                            },
                                            enabled = !authUiState.isLoading,
                                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("register_submit_button"),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                        ) {
                                            if (authUiState.isLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                            } else {
                                                Text(strings.registerTab, style = MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                    }

                                    SignInMethod.PHONE -> {
                                        if (authUiState.verificationId == null) {
                                            Button(
                                                onClick = {
                                                    val cleanPhone = regPhoneDigits.trimStart('0')
                                                    when {
                                                        regName.trim().length < 2 ->
                                                            localValidationError = if (strings.isArabic) "يرجى إدخال الاسم الكامل" else "Full name is required"
                                                        cleanPhone.length < 7 || activity == null ->
                                                            localValidationError = if (strings.isArabic) "أدخل رقم هاتف صحيحًا مع مفتاح الدولة" else "Enter a valid phone number"
                                                        !termsAccepted ->
                                                            localValidationError = if (strings.isArabic) "يجب الموافقة على شروط الاستخدام أولاً" else "Please accept Terms of Use"
                                                        else -> {
                                                            localValidationError = null
                                                            onSendOtpClick(
                                                                activity,
                                                                "${regDialCode.code}$cleanPhone",
                                                                regName.trim(),
                                                                selectedGov
                                                            )
                                                        }
                                                    }
                                                },
                                                enabled = !authUiState.isLoading,
                                                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("register_send_otp_button"),
                                                shape = RoundedCornerShape(16.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                            ) {
                                                if (authUiState.isLoading) {
                                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                                } else {
                                                    Text(if (strings.isArabic) "إرسال رمز التحقق SMS لإنشاء الحساب" else "Send SMS OTP to Register")
                                                }
                                            }
                                        } else {
                                            OutlinedTextField(
                                                value = otpCode,
                                                onValueChange = { otpCode = it.filter { ch -> ch.isDigit() }.take(6) },
                                                label = { Text(strings.otpLabel) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                colors = fieldColors,
                                                modifier = Modifier.fillMaxWidth().testTag("register_otp_code_input")
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        if (activity != null && authUiState.otpCountdownSec == 0) {
                                                            onSendOtpClick(activity, authUiState.otpPhoneNumber, regName.trim().ifBlank { null }, selectedGov)
                                                        }
                                                    },
                                                    enabled = authUiState.otpCountdownSec == 0
                                                ) {
                                                    Text(
                                                        text = if (authUiState.otpCountdownSec > 0)
                                                            "${if (strings.isArabic) "إعادة الإرسال بعد" else "Resend in"} ${authUiState.otpCountdownSec}s"
                                                        else
                                                            if (strings.isArabic) "إعادة إرسال الرمز" else "Resend OTP",
                                                        color = SyrianGreenLight
                                                    )
                                                }
                                                TextButton(onClick = onResetOtpClick) {
                                                    Text(if (strings.isArabic) "تغيير الرقم" else "Change Number", color = SyrianWhite)
                                                }
                                            }
                                            Button(
                                                onClick = { onVerifyOtpClick(otpCode) },
                                                enabled = !authUiState.isLoading && otpCode.length >= 4,
                                                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("register_verify_otp_button"),
                                                shape = RoundedCornerShape(16.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                            ) {
                                                Text(if (strings.isArabic) "تأكيد الرمز وإنشاء الحساب" else "Verify & Create Account")
                                            }
                                        }
                                    }

                                    SignInMethod.GOOGLE -> {
                                        Button(
                                            onClick = {
                                                if (!termsAccepted) {
                                                    localValidationError = if (strings.isArabic) "يجب الموافقة على شروط الاستخدام أولاً" else "Please accept Terms of Use"
                                                } else {
                                                    onGoogleSignInClick(
                                                        regName.ifBlank { null },
                                                        null,
                                                        selectedGov,
                                                        regBio.ifBlank { null }
                                                    )
                                                }
                                            },
                                            enabled = !authUiState.isLoading,
                                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("google_register_button"),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                        ) {
                                            if (authUiState.isLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SyrianWhite, strokeWidth = 2.dp)
                                            } else {
                                                Text(strings.createWithGoogle, style = MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                    }
                                }

                                if (registerMethod != SignInMethod.GOOGLE) {
                                    HorizontalDivider(color = SyrianWhite.copy(alpha = 0.14f))
                                    OutlinedButton(
                                        onClick = {
                                            onGoogleSignInClick(
                                                regName.ifBlank { null },
                                                null,
                                                selectedGov,
                                                regBio.ifBlank { null }
                                            )
                                        },
                                        enabled = !authUiState.isLoading,
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_register_quick_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SyrianWhite)
                                    ) {
                                        Text(strings.createWithGoogle)
                                    }
                                }
                            }

                            val displayError = localValidationError ?: authUiState.errorMessage
                            if (!displayError.isNullOrBlank()) {
                                Surface(
                                    color = SyrianRed.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SyrianRed)
                                ) {
                                    Text(
                                        text = displayError,
                                        color = SyrianWhite,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            if (!authUiState.statusMessage.isNullOrBlank()) {
                                Surface(
                                    color = SyrianGreen.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SyrianGreenLight)
                                ) {
                                    Text(
                                        text = authUiState.statusMessage,
                                        color = SyrianWhite,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = SyrianGreenLight, modifier = Modifier.size(16.dp))
                                Text(
                                    text = strings.authSecurityNote,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SyrianWhite.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text(if (strings.isArabic) "شروط الاستخدام في تورة AI" else "تورة AI Terms of Use") },
            text = {
                Text(
                    if (strings.isArabic)
                        "باستخدامك لتطبيق تورة AI فإنك تلتزم بالاستخدام الآمن والمسؤول للمحادثات، الذكاء الاصطناعي، البحث، المتصفح، والمجتمع. تُحمى بيانات حسابك عبر Firebase Authentication و Android Credential Manager ولا يتم حفظ كلمات المرور كنص مكشوف."
                    else
                        "By using تورة AI, you agree to responsible use of Chats, AI, Search, Browser, and Social services. Your credentials are managed securely by Firebase Authentication and Android Credential Manager."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        termsAccepted = true
                        showTermsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
                ) {
                    Text(if (strings.isArabic) "موافق" else "Accept", color = SyrianWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTermsDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showForgotDialog) {
        ForgotPasswordRecoveryDialog(
            initialEmail = loginEmail,
            onDismiss = { showForgotDialog = false },
            onSendResetEmail = { email ->
                onSendPasswordResetClick(email)
                showForgotDialog = false
            },
            onSwitchToPhoneRecovery = {
                signInMethod = SignInMethod.PHONE
                showForgotDialog = false
            },
            onContactSupport = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:smadya005@gmail.com")
                    putExtra(Intent.EXTRA_SUBJECT, "تورة AI Account Recovery Support")
                }
                runCatching { context.startActivity(Intent.createChooser(intent, "Support")) }
                showForgotDialog = false
            }
        )
    }
}

@Composable
private fun ForgotPasswordRecoveryDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSendResetEmail: (String) -> Unit,
    onSwitchToPhoneRecovery: () -> Unit,
    onContactSupport: () -> Unit
) {
    val strings = LocalAppStrings.current
    var email by remember { mutableStateOf(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (strings.isArabic) "استعادة الحساب وكلمة المرور" else "Account & Password Recovery") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (strings.isArabic)
                        "اختر طريقة استعادة حسابك حتى بعد تسجيل الخروج أو إعادة تثبيت التطبيق:"
                    else
                        "Choose how to recover your account even after signing out or reinstalling:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(strings.emailLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forgot_email_input")
                )
                Button(
                    onClick = { onSendResetEmail(email) },
                    enabled = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches(),
                    modifier = Modifier.fillMaxWidth().testTag("forgot_send_email_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "استعادة عبر البريد الإلكتروني" else "Reset via Email")
                }
                OutlinedButton(
                    onClick = onSwitchToPhoneRecovery,
                    modifier = Modifier.fillMaxWidth().testTag("forgot_phone_recovery_button")
                ) {
                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "استعادة الحساب برقم الهاتف (OTP)" else "Recover via Phone OTP")
                }
                OutlinedButton(
                    onClick = onContactSupport,
                    modifier = Modifier.fillMaxWidth().testTag("forgot_contact_support_button")
                ) {
                    Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "التواصل مع الدعم الفني" else "Contact Technical Support")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun SavePasswordPromptDialog(
    email: String,
    onSavePassword: () -> Unit,
    onNotNow: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onNotNow,
        icon = { Icon(Icons.Filled.Key, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(32.dp)) },
        title = {
            Text(
                text = if (strings.isArabic) "هل تريد حفظ كلمة المرور؟" else "Save password?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (strings.isArabic)
                    "سيتم حفظ بيانات الدخول الخاصة بالبريد $email بأمان عبر Google Password Manager / Android Credential Manager لتسجيل الدخول بسهولة لاحقًا."
                else
                    "Save sign-in credentials for $email securely with Android Credential Manager / Google Password Manager.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onSavePassword,
                modifier = Modifier.testTag("save_password_confirm_button"),
                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
            ) {
                Text(if (strings.isArabic) "حفظ كلمة المرور" else "Save Password")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onNotNow,
                modifier = Modifier.testTag("save_password_not_now_button")
            ) {
                Text(if (strings.isArabic) "ليس الآن" else "Not Now")
            }
        }
    )
}
