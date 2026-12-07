package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.GeoRegion
import com.example.domain.model.UserAccount
import com.example.repository.AuthRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OtpPurpose {
    SIGN_IN, LINK_TO_ACCOUNT
}

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val verificationId: String? = null,
    val resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    val otpPhoneNumber: String = "",
    val otpCountdownSec: Int = 0,
    val otpPurpose: OtpPurpose = OtpPurpose.SIGN_IN,
    val authProvidersTick: Int = 0,
    val pendingSaveCredentials: Pair<String, String>? = null
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    val currentUser: StateFlow<FirebaseUser?> = authRepository.authStateFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = authRepository.currentUser()
        )

    val userAccount: StateFlow<UserAccount?> = currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(null)
            else authRepository.observeUserAccount(user.uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var autoSignInAttempted = false
    private var otpTimerJob: Job? = null
    private var pendingOtpDisplayName: String? = null
    private var pendingOtpGovernorate: GeoRegion? = null

    fun hasPasswordProvider(): Boolean = authRepository.hasPasswordProvider()
    fun hasPhoneProvider(): Boolean = authRepository.hasPhoneProvider()
    fun hasGoogleProvider(): Boolean = authRepository.hasGoogleProvider()
    fun linkedPhoneNumber(): String = authRepository.linkedPhoneNumber()

    fun attemptAutoSignInIfNeeded(context: Context) {
        if (autoSignInAttempted || currentUser.value != null) return
        autoSignInAttempted = true
        val credentialManager = CredentialManager.create(context)
        authRepository.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = viewModelScope,
            onAuthSuccess = {
                currentUser.value?.let { user ->
                    viewModelScope.launch {
                        authRepository.ensureUserProfileInitialized(user)
                    }
                }
            },
            onUnauthenticated = { /* Interactive fallback available */ }
        )
    }

    fun signInWithGoogle(
        context: Context,
        customDisplayName: String? = null,
        customHandle: String? = null,
        customGovernorate: GeoRegion? = null,
        customBio: String? = null
    ) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        val credentialManager = CredentialManager.create(context)
        authRepository.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = viewModelScope,
            onAuthSuccess = { user ->
                viewModelScope.launch {
                    val res = authRepository.ensureUserProfileInitialized(
                        user = user,
                        customDisplayName = customDisplayName,
                        customHandle = customHandle,
                        customGovernorate = customGovernorate?.nameAr,
                        customBio = customBio
                    )
                    _uiState.value = if (res.isSuccess) {
                        _uiState.value.copy(isLoading = false)
                    } else {
                        _uiState.value.copy(
                            isLoading = false,
                            errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to sync profile"
                        )
                    }
                }
            },
            onAuthError = { msg ->
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = msg)
            },
            onAuthCancelled = {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        )
    }

    fun signInWithEmail(email: String, password: String, isArabic: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, statusMessage = null)
            val result = authRepository.signInWithEmail(email, password)
            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(isLoading = false)
            } else {
                val err = result.exceptionOrNull()!!
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(err, isArabic)
                )
            }
        }
    }

    fun fillAndSignInFromCredentialManager(activity: Activity, isArabic: Boolean) {
        viewModelScope.launch {
            val credentialManager = CredentialManager.create(activity)
            val result = authRepository.signInWithSavedPasswordCredential(activity, credentialManager)
            result.onSuccess { pair ->
                if (pair != null) {
                    signInWithEmail(pair.first, pair.second, isArabic)
                }
            }
            result.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    errorMessage = authRepository.formatAuthError(err, isArabic)
                )
            }
        }
    }

    fun registerWithEmail(
        fullName: String,
        email: String,
        phoneNumber: String,
        password: String,
        governorate: GeoRegion,
        bio: String,
        termsAccepted: Boolean,
        isArabic: Boolean
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, statusMessage = null)
            val result = authRepository.registerWithEmail(
                fullName = fullName,
                email = email,
                phoneNumber = phoneNumber,
                password = password,
                governorate = governorate,
                bio = bio,
                termsAccepted = termsAccepted
            )
            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(
                    isLoading = false,
                    pendingSaveCredentials = email.trim() to password
                )
            } else {
                val err = result.exceptionOrNull()!!
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(err, isArabic)
                )
            }
        }
    }

    fun savePendingPassword(activity: Activity, isArabic: Boolean) {
        val pair = _uiState.value.pendingSaveCredentials ?: return
        viewModelScope.launch {
            val credentialManager = CredentialManager.create(activity)
            val result = authRepository.savePasswordWithCredentialManager(
                activity = activity,
                credentialManager = credentialManager,
                email = pair.first,
                password = pair.second
            )
            _uiState.value = _uiState.value.copy(
                pendingSaveCredentials = null,
                statusMessage = if (result.getOrDefault(false)) {
                    if (isArabic) "تم حفظ كلمة المرور بأمان في Credential Manager" else "Password saved securely via Credential Manager"
                } else null
            )
        }
    }

    fun dismissPendingPasswordSave() {
        _uiState.value = _uiState.value.copy(pendingSaveCredentials = null)
    }

    fun sendPhoneOtp(
        activity: Activity,
        fullPhoneNumber: String,
        isArabic: Boolean,
        purpose: OtpPurpose = OtpPurpose.SIGN_IN,
        customDisplayName: String? = null,
        customGovernorate: GeoRegion? = null
    ) {
        val cleanPhone = fullPhoneNumber.trim()
        if (!cleanPhone.startsWith("+") || cleanPhone.length < 8) {
            _uiState.value = _uiState.value.copy(
                errorMessage = if (isArabic) "يرجى إدخال رقم هاتف صحيح مع مفتاح الدولة (مثال: +963...)" else "Please enter a valid phone number with country code."
            )
            return
        }
        pendingOtpDisplayName = customDisplayName?.trim()?.takeIf { it.isNotBlank() }
        pendingOtpGovernorate = customGovernorate
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            errorMessage = null,
            statusMessage = null,
            otpPhoneNumber = cleanPhone,
            otpPurpose = purpose
        )
        authRepository.startPhoneVerification(
            activity = activity,
            fullPhoneNumber = cleanPhone,
            resendToken = _uiState.value.resendToken,
            onCodeSent = { verId, token ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    verificationId = verId,
                    resendToken = token,
                    statusMessage = if (isArabic) "تم إرسال رمز التحقق إلى $cleanPhone" else "OTP code sent to $cleanPhone"
                )
                startOtpCountdown()
            },
            onAutoVerified = { credential ->
                viewModelScope.launch {
                    val res = if (_uiState.value.otpPurpose == OtpPurpose.LINK_TO_ACCOUNT) {
                        authRepository.linkPhoneWithCredential(credential, cleanPhone)
                    } else {
                        authRepository.signInWithPhoneCredential(
                            credential = credential,
                            phoneNumber = cleanPhone,
                            customDisplayName = pendingOtpDisplayName,
                            customGovernorate = pendingOtpGovernorate
                        )
                    }
                    _uiState.value = if (res.isSuccess) {
                        otpTimerJob?.cancel()
                        _uiState.value.copy(
                            isLoading = false,
                            verificationId = null,
                            otpCountdownSec = 0,
                            authProvidersTick = _uiState.value.authProvidersTick + 1,
                            statusMessage = if (_uiState.value.otpPurpose == OtpPurpose.LINK_TO_ACCOUNT) {
                                if (isArabic) "تم ربط رقم الهاتف $cleanPhone بحسابك الموحّد بنجاح" else "Phone $cleanPhone linked to your unified account"
                            } else null
                        )
                    } else {
                        _uiState.value.copy(
                            isLoading = false,
                            errorMessage = authRepository.formatAuthError(res.exceptionOrNull()!!, isArabic)
                        )
                    }
                }
            },
            onFailed = { ex ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(ex, isArabic)
                )
            }
        )
    }

    fun verifyPhoneOtp(smsCode: String, isArabic: Boolean, onSuccess: () -> Unit = {}) {
        val verId = _uiState.value.verificationId
        if (verId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                errorMessage = if (isArabic) "اطلب رمز التحقق أولاً" else "Please request an OTP code first"
            )
            return
        }
        val cleanCode = smsCode.trim()
        if (cleanCode.length < 4) {
            _uiState.value = _uiState.value.copy(
                errorMessage = if (isArabic) "أدخل رمز التحقق المكوّن من 6 أرقام" else "Enter the 6-digit verification code"
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val credential = PhoneAuthProvider.getCredential(verId, cleanCode)
            val isLinking = _uiState.value.otpPurpose == OtpPurpose.LINK_TO_ACCOUNT
            val phone = _uiState.value.otpPhoneNumber
            val res = if (isLinking) {
                authRepository.linkPhoneWithCredential(credential, phone)
            } else {
                authRepository.signInWithPhoneCredential(
                    credential = credential,
                    phoneNumber = phone,
                    customDisplayName = pendingOtpDisplayName,
                    customGovernorate = pendingOtpGovernorate
                )
            }
            if (res.isSuccess) {
                otpTimerJob?.cancel()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    verificationId = null,
                    otpCountdownSec = 0,
                    authProvidersTick = _uiState.value.authProvidersTick + 1,
                    statusMessage = if (isLinking) {
                        if (isArabic) "تم ربط رقم الهاتف $phone بحسابك الموحّد بنجاح" else "Phone $phone linked to your account"
                    } else null
                )
                onSuccess()
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(res.exceptionOrNull()!!, isArabic)
                )
            }
        }
    }

    fun linkGoogleAccount(context: Context, isArabic: Boolean) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, statusMessage = null)
        val credentialManager = CredentialManager.create(context)
        authRepository.linkGoogleAccount(
            context = context,
            credentialManager = credentialManager,
            scope = viewModelScope,
            onLinkSuccess = {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    authProvidersTick = _uiState.value.authProvidersTick + 1,
                    statusMessage = if (isArabic) "تم ربط حساب Google بحسابك الموحّد بنجاح" else "Google account linked successfully"
                )
            },
            onLinkError = { err ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(err, isArabic)
                )
            },
            onCancelled = {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        )
    }

    fun resetOtpSession() {
        otpTimerJob?.cancel()
        pendingOtpDisplayName = null
        pendingOtpGovernorate = null
        _uiState.value = _uiState.value.copy(verificationId = null, otpCountdownSec = 0, otpPurpose = OtpPurpose.SIGN_IN)
    }

    private fun startOtpCountdown() {
        otpTimerJob?.cancel()
        otpTimerJob = viewModelScope.launch {
            for (sec in 60 downTo 0) {
                _uiState.value = _uiState.value.copy(otpCountdownSec = sec)
                if (sec > 0) delay(1000L)
            }
        }
    }

    fun sendPasswordReset(email: String, isArabic: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, statusMessage = null)
            val res = authRepository.sendPasswordResetEmail(email)
            _uiState.value = if (res.isSuccess) {
                _uiState.value.copy(
                    isLoading = false,
                    statusMessage = if (isArabic) "تم إرسال رابط استعادة كلمة المرور إلى $email" else "Password reset email sent to $email"
                )
            } else {
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(res.exceptionOrNull()!!, isArabic)
                )
            }
        }
    }

    fun changePassword(
        currentPassword: String?,
        newPassword: String,
        isArabic: Boolean,
        onSuccess: (email: String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, statusMessage = null)
            val res = authRepository.changeOrSetPassword(currentPassword, newPassword)
            if (res.isSuccess) {
                val email = res.getOrDefault("")
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    pendingSaveCredentials = if (email.isNotBlank()) email to newPassword else null,
                    statusMessage = if (isArabic) "تم تحديث كلمة المرور بنجاح" else "Password updated successfully"
                )
                onSuccess(email)
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = authRepository.formatAuthError(res.exceptionOrNull()!!, isArabic)
                )
            }
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        governorate: String,
        bio: String,
        phoneNumber: String? = null
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = authRepository.updateProfile(displayName, handle, governorate, bio, phoneNumber)
            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(isLoading = false, statusMessage = "تم تحديث الملف الشخصي بنجاح")
            } else {
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage ?: "تعذر تحديث الملف الشخصي"
                )
            }
        }
    }

    fun signOut(context: Context, onComplete: () -> Unit = {}) {
        val credentialManager = CredentialManager.create(context)
        authRepository.signOut(credentialManager, viewModelScope, onComplete)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, statusMessage = null)
    }
}
