package com.example.repository

import android.app.Activity
import android.content.Context
import android.content.MutableContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.model.GeoRegion
import com.example.domain.model.UserAccount
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val TAG = "AuthRepository"

object AuthInputValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean =
        EMAIL_REGEX.matches(email.trim())

    fun normalizePhoneNumber(dialCode: String, rawDigits: String): String {
        val cleanDial = dialCode.trim().let { if (it.startsWith("+")) it else "+${it.filter(Char::isDigit)}" }
        val digits = rawDigits.filter(Char::isDigit).trimStart('0')
        return if (digits.isEmpty()) "" else "$cleanDial$digits"
    }

    fun isValidE164Phone(e164: String): Boolean {
        val trimmed = e164.trim()
        return trimmed.startsWith("+") && trimmed.drop(1).all(Char::isDigit) && trimmed.length in 9..16
    }

    fun validateRegistration(
        fullName: String,
        email: String,
        dialCode: String,
        rawPhoneDigits: String,
        password: String,
        confirmPassword: String,
        termsAccepted: Boolean,
        isArabic: Boolean
    ): String? {
        val e164 = normalizePhoneNumber(dialCode, rawPhoneDigits)
        return when {
            fullName.trim().length < 2 ->
                if (isArabic) "يرجى إدخال الاسم الكامل" else "Full name is required"
            !isValidEmail(email) ->
                if (isArabic) "صيغة البريد الإلكتروني غير صحيحة" else "Invalid email address"
            !isValidE164Phone(e164) ->
                if (isArabic) "أدخل رقم هاتف صحيحًا مع مفتاح الدولة" else "Enter a valid phone number with country code"
            password.length < 6 ->
                if (isArabic) "كلمة المرور يجب أن تكون 6 أحرف على الأقل" else "Password must be at least 6 characters"
            password != confirmPassword ->
                if (isArabic) "كلمتا المرور غير متطابقتين" else "Passwords do not match"
            !termsAccepted ->
                if (isArabic) "يجب الموافقة على شروط الاستخدام أولاً" else "Please accept Terms of Use"
            else -> null
        }
    }
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun hasPasswordProvider(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    fun hasPhoneProvider(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == PhoneAuthProvider.PROVIDER_ID } == true

    fun hasGoogleProvider(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == GoogleAuthProvider.PROVIDER_ID } == true

    fun linkedPhoneNumber(): String =
        auth.currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.providerData?.firstOrNull { it.providerId == PhoneAuthProvider.PROVIDER_ID }?.phoneNumber.orEmpty()

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in.")

    fun generateMembershipCode(uid: String): String {
        val clean = uid.replace(Regex("[^A-Za-z0-9]"), "").uppercase()
        val p1 = clean.take(4).padEnd(4, 'S')
        val p2 = clean.takeLast(4).padStart(4, 'Y')
        return "THW-$p1-$p2"
    }

    fun formatAuthError(error: Throwable, isArabic: Boolean): String {
        val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
        return when {
            code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                if (isArabic) "بيانات الدخول هذه مرتبطة بحساب آخر بالفعل. سجّل الدخول مباشرة باستخدامها لتجنب تكرار الحسابات."
                else "These credentials are already linked to another account. Sign in with that method directly."
            code == "ERROR_PROVIDER_ALREADY_LINKED" ->
                if (isArabic) "طريقة تسجيل الدخول هذه مرتبطة بحسابك الموحّد بالفعل."
                else "This sign-in provider is already linked to your unified account."
            error is FirebaseAuthUserCollisionException || code == "ERROR_EMAIL_ALREADY_IN_USE" || code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                if (isArabic) "يوجد حساب مسجل بهذه البيانات مسبقًا. سجّل الدخول بالطريقة الأصلية أو استخدم استعادة كلمة المرور."
                else "An account already exists with this email/credential. Please sign in or recover your password."
            error is FirebaseAuthWeakPasswordException ->
                if (isArabic) "كلمة المرور ضعيفة؛ يرجى اختيار كلمة مرور من 6 أحرف على الأقل."
                else "Password is too weak; choose at least 6 characters."
            error is FirebaseAuthInvalidUserException ->
                if (isArabic) "لا يوجد حساب مطابق لهذه البيانات."
                else "No matching account was found."
            code == "ERROR_INVALID_PHONE_NUMBER" ->
                if (isArabic) "صيغة رقم الهاتف غير صحيحة. تأكد من مفتاح الدولة والرقم."
                else "Invalid phone number format. Check country code and digits."
            code == "ERROR_INVALID_VERIFICATION_CODE" ->
                if (isArabic) "رمز التحقق (OTP) غير صحيح. تأكد من الأرقام وأعد المحاولة."
                else "Invalid OTP verification code. Please check and try again."
            code == "ERROR_SESSION_EXPIRED" ->
                if (isArabic) "انتهت صلاحية رمز التحقق (OTP). اطلب رمزًا جديدًا."
                else "Verification code expired. Please request a new OTP."
            code == "ERROR_TOO_MANY_REQUESTS" || code == "ERROR_QUOTA_EXCEEDED" ->
                if (isArabic) "تم إرسال محاولات كثيرة مؤقتًا. يرجى الانتظار قليلاً ثم المحاولة مجددًا."
                else "Too many verification attempts. Please wait briefly and try again."
            error is FirebaseAuthInvalidCredentialsException ->
                if (isArabic) "البريد الإلكتروني أو كلمة المرور أو رمز التحقق غير صحيح."
                else "Invalid email, password, or verification code."
            error is FirebaseNetworkException ->
                if (isArabic) "تعذر الاتصال بالشبكة. تحقق من الإنترنت وحاول مجددًا."
                else "Network error. Please check your internet connection."
            code == "ERROR_OPERATION_NOT_ALLOWED" || error.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true ->
                if (isArabic) "طريقة المصادقة هذه غير مفعّلة بعد في Firebase Console (Authentication > Sign-in method)."
                else "This sign-in provider is not yet enabled in Firebase Console (Authentication > Sign-in method)."
            code == "ERROR_REQUIRES_RECENT_LOGIN" ->
                if (isArabic) "يرجى إعادة التحقق من هويتك قبل إتمام هذا الإجراء الأمني."
                else "Please re-authenticate before completing this security action."
            else -> error.localizedMessage ?: if (isArabic) "حدث خطأ أثناء المصادقة." else "Authentication error."
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    suspend fun signInWithSavedPasswordCredential(
        activity: Activity,
        credentialManager: CredentialManager
    ): Result<Pair<String, String>?> {
        return try {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetPasswordOption())
                .build()
            val response = credentialManager.getCredential(MutableContextWrapper(activity), request)
            val cred = response.credential
            if (cred is PasswordCredential) {
                Result.success(cred.id to cred.password)
            } else {
                Result.success(null)
            }
        } catch (_: GetCredentialCancellationException) {
            Result.success(null)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun savePasswordWithCredentialManager(
        activity: Activity,
        credentialManager: CredentialManager,
        email: String,
        password: String
    ): Result<Boolean> {
        return try {
            val request = CreatePasswordRequest(id = email.trim(), password = password)
            credentialManager.createCredential(MutableContextWrapper(activity), request)
            Result.success(true)
        } catch (_: CreateCredentialCancellationException) {
            Result.success(false)
        } catch (e: CreateCredentialException) {
            Log.w(TAG, "CredentialManager createPassword failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val activity = context as? Activity
                    ?: throw IllegalStateException("Activity context required for Google Sign-In")
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = result.user ?: auth.currentUser
                    if (user != null) {
                        onAuthSuccess(user)
                    } else {
                        onAuthError("Authentication succeeded but user session is null")
                    }
                } else {
                    onAuthError("Unexpected credential type")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed")
            }
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val cleanEmail = email.trim()
            require(Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) { "صيغة البريد الإلكتروني غير صالحة" }
            require(password.length >= 6) { "كلمة المرور يجب أن تكون 6 أحرف على الأقل" }
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: auth.currentUser ?: error("Signed-in user is null")
            ensureUserProfileInitialized(user)
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerWithEmail(
        fullName: String,
        email: String,
        phoneNumber: String,
        password: String,
        governorate: GeoRegion,
        bio: String,
        termsAccepted: Boolean
    ): Result<FirebaseUser> {
        return try {
            val cleanName = fullName.trim()
            val cleanEmail = email.trim()
            val cleanPhone = phoneNumber.trim()
            require(cleanName.length >= 2) { "الاسم الكامل مطلوب" }
            require(Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) { "البريد الإلكتروني غير صالح" }
            require(cleanPhone.length >= 7) { "رقم الهاتف غير صالح" }
            require(password.length >= 6) { "كلمة المرور يجب أن تكون 6 أحرف على الأقل" }
            require(termsAccepted) { "يجب الموافقة على شروط الاستخدام" }

            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: auth.currentUser ?: error("Created user is null")
            runCatching {
                user.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                ).await()
            }
            runCatching {
                user.sendEmailVerification().await()
            }
            val initResult = ensureUserProfileInitialized(
                user = user,
                customDisplayName = cleanName,
                customHandle = null,
                customGovernorate = governorate.nameAr,
                customBio = bio,
                customPhoneNumber = cleanPhone,
                termsAccepted = true
            )
            if (initResult.isFailure) {
                return Result.failure(initResult.exceptionOrNull() ?: IllegalStateException("Profile sync failed"))
            }
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            val cleanEmail = email.trim()
            require(Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) { "يرجى إدخال بريد إلكتروني صحيح" }
            auth.sendPasswordResetEmail(cleanEmail).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun startPhoneVerification(
        activity: Activity,
        fullPhoneNumber: String,
        resendToken: PhoneAuthProvider.ForceResendingToken?,
        onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onAutoVerified: (PhoneAuthCredential) -> Unit,
        onFailed: (FirebaseException) -> Unit
    ) {
        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(fullPhoneNumber.trim())
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    onAutoVerified(credential)
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    onFailed(e)
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    onCodeSent(verificationId, token)
                }
            })
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    suspend fun signInWithPhoneCredential(
        credential: PhoneAuthCredential,
        phoneNumber: String,
        customDisplayName: String? = null,
        customGovernorate: GeoRegion? = null
    ): Result<FirebaseUser> {
        return try {
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: auth.currentUser ?: error("Phone user is null")
            val init = ensureUserProfileInitialized(
                user = user,
                customDisplayName = customDisplayName,
                customHandle = null,
                customGovernorate = customGovernorate?.nameAr,
                customBio = null,
                customPhoneNumber = phoneNumber.ifBlank { user.phoneNumber }
            )
            if (init.isFailure) {
                return Result.failure(init.exceptionOrNull() ?: IllegalStateException("Profile sync failed"))
            }
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun linkPhoneWithCredential(
        credential: PhoneAuthCredential,
        phoneNumber: String
    ): Result<FirebaseUser> {
        val current = auth.currentUser ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً"))
        return try {
            val res = current.linkWithCredential(credential).await()
            val updated = res.user ?: auth.currentUser ?: current
            val safePhone = phoneNumber.ifBlank { updated.phoneNumber.orEmpty() }.trim().take(30)
            if (safePhone.isNotBlank()) {
                runCatching {
                    db.collection("users").document(updated.uid).update(
                        mapOf(
                            "phoneNumber" to safePhone,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun linkGoogleAccount(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onLinkSuccess: (FirebaseUser) -> Unit,
        onLinkError: (Throwable) -> Unit,
        onCancelled: () -> Unit
    ) {
        val current = auth.currentUser
        if (current == null) {
            onLinkError(IllegalStateException("يجب تسجيل الدخول أولاً"))
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            onLinkError(e)
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val activity = context as? Activity
                    ?: throw IllegalStateException("Activity context required for Google linking")
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val linkRes = current.linkWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val updated = linkRes.user ?: auth.currentUser ?: current
                    onLinkSuccess(updated)
                } else {
                    onLinkError(IllegalStateException("Unexpected credential type"))
                }
            } catch (_: GetCredentialCancellationException) {
                onCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onLinkError(e)
            }
        }
    }

    suspend fun changeOrSetPassword(
        currentPassword: String?,
        newPassword: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً"))
        val email = user.email?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("لا يوجد بريد إلكتروني مرتبط بهذا الحساب لتعيين كلمة مرور"))
        return try {
            require(newPassword.length >= 6) { "كلمة المرور الجديدة يجب أن تكون 6 أحرف على الأقل" }
            if (hasPasswordProvider()) {
                val cur = currentPassword?.takeIf { it.isNotEmpty() }
                    ?: return Result.failure(IllegalArgumentException("يرجى إدخال كلمة المرور الحالية للتحقق من الهوية"))
                val cred = EmailAuthProvider.getCredential(email, cur)
                user.reauthenticate(cred).await()
                user.updatePassword(newPassword).await()
            } else {
                val cred = EmailAuthProvider.getCredential(email, newPassword)
                user.linkWithCredential(cred).await()
            }
            Result.success(email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    val uid = auth.currentUser?.uid
                    if (!uid.isNullOrBlank()) {
                        runCatching {
                            db.collection("public_profiles").document(uid)
                                .update(mapOf("online" to false, "updatedAt" to FieldValue.serverTimestamp()))
                                .await()
                        }
                    }
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileInitialized(
        user: FirebaseUser,
        customDisplayName: String? = null,
        customHandle: String? = null,
        customGovernorate: String? = null,
        customBio: String? = null,
        customPhoneNumber: String? = null,
        termsAccepted: Boolean? = null
    ): Result<Unit> {
        val uid = user.uid
        val privatePath = "users/$uid"
        val publicPath = "public_profiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }

            val displayName = (customDisplayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
                ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                ?: "مستخدم تورة AI").take(80)
            val handleBase = (customHandle?.takeIf { it.isNotBlank() }
                ?: displayName.lowercase().replace(Regex("[^a-z0-9_]"), "").ifBlank { "user_${uid.take(6)}" })
                .let { if (it.startsWith("@")) it else "@$it" }
                .take(40)
            val photoUrl = user.photoUrl?.toString().orEmpty().take(500)
            val email = user.email.orEmpty().take(120)
            val phone = (customPhoneNumber?.takeIf { it.isNotBlank() } ?: user.phoneNumber.orEmpty()).take(30)
            val governorate = (customGovernorate?.takeIf { it.isNotBlank() } ?: GeoRegion.DARAA.nameAr).take(60)
            val bio = (customBio ?: "").take(240)
            val membershipCode = generateMembershipCode(uid)

            val privateDoc = db.collection("users").document(uid).get().await()
            if (!privateDoc.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "phoneNumber" to phone,
                    "termsAccepted" to (termsAccepted ?: true),
                    "photoUrl" to photoUrl,
                    "governorate" to governorate,
                    "membershipCode" to membershipCode,
                    "bio" to bio,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users").document(uid).set(payload).await()
                // Notify developer feed about new account registration
                runCatching {
                    val notifId = "notif_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
                    db.collection("developer_notifications").document(notifId).set(
                        hashMapOf(
                            "type" to "NEW_USER",
                            "userId" to uid,
                            "userName" to displayName,
                            "userEmail" to email,
                            "message" to "مستخدم جديد انضم إلى تورة AI: $displayName ($governorate)",
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else if (
                !customDisplayName.isNullOrBlank() ||
                !customGovernorate.isNullOrBlank() ||
                !customBio.isNullOrBlank() ||
                !customPhoneNumber.isNullOrBlank() ||
                termsAccepted != null
            ) {
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!customDisplayName.isNullOrBlank()) updates["displayName"] = displayName
                if (!customGovernorate.isNullOrBlank()) updates["governorate"] = governorate
                if (customBio != null) updates["bio"] = bio
                if (!customPhoneNumber.isNullOrBlank()) updates["phoneNumber"] = phone
                if (termsAccepted != null) updates["termsAccepted"] = termsAccepted
                db.collection("users").document(uid).update(updates).await()
            }

            val publicDoc = db.collection("public_profiles").document(uid).get().await()
            if (!publicDoc.exists()) {
                val publicPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "handle" to handleBase,
                    "photoUrl" to photoUrl,
                    "bio" to bio,
                    "governorate" to governorate,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "online" to true,
                    "publicDirectory" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("public_profiles").document(uid).set(publicPayload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "online" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!customDisplayName.isNullOrBlank()) updates["displayName"] = displayName
                if (!customHandle.isNullOrBlank()) updates["handle"] = handleBase
                if (!customGovernorate.isNullOrBlank()) updates["governorate"] = governorate
                if (customBio != null) updates["bio"] = bio
                db.collection("public_profiles").document(uid).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$privatePath | $publicPath")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        governorate: String,
        bio: String,
        phoneNumber: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(uid == requireUserId())
            val safeName = displayName.trim().take(80).ifBlank { return Result.failure(IllegalArgumentException("Display name required")) }
            val safeHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }.take(40)
            val safeGov = governorate.trim().take(60)
            val safeBio = bio.trim().take(240)

            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to safeName,
                "governorate" to safeGov,
                "bio" to safeBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (phoneNumber != null) {
                userUpdates["phoneNumber"] = phoneNumber.trim().take(30)
            }

            db.collection("users").document(uid).update(userUpdates).await()

            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "handle" to safeHandle,
                    "governorate" to safeGov,
                    "bio" to safeBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }
}
