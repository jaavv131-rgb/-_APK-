package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppLanguage
import com.example.core.AppStrings
import com.example.core.AppThemeMode
import com.example.core.LocalAppStrings
import com.example.core.NotificationHelper
import com.example.core.configureAppCheck
import com.example.data.local.CodeLabDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.SearchAndBrowserDao
import com.example.data.location.GeoWallpaperManager
import com.example.repository.AiRepository
import com.example.repository.AuthRepository
import com.example.repository.ChatRepository
import com.example.repository.CodeLabRepository
import com.example.repository.SearchRepository
import com.example.repository.SocialRepository
import com.example.repository.SubscriptionRepository
import com.example.repository.SupportRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.SavePasswordPromptDialog
import com.example.ui.auth.SplashScreen
import com.example.ui.auth.WelcomeScreen
import com.example.ui.main.MainShellScreen
import com.example.ui.permissions.PermissionsOnboardingScreen
import com.example.ui.theme.ThawraPlusTheme
import com.example.ui.viewmodel.AiViewModel
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.BrowserViewModel
import com.example.ui.viewmodel.ChatsViewModel
import com.example.ui.viewmodel.CodeLabViewModel
import com.example.ui.viewmodel.PhotoStudioViewModel
import com.example.ui.viewmodel.SearchViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SocialViewModel
import com.example.ui.viewmodel.SubscriptionViewModel
import com.example.ui.viewmodel.SupportViewModel
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Install Firebase App Check before Firebase services or ViewModels initialize
        configureAppCheck(this, intent)
        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge()

        val firestoreDbId = getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(firestoreDbId)
        val preferencesRepository = PreferencesRepository(applicationContext)
        val geoWallpaperManager = GeoWallpaperManager(applicationContext)
        val database = CodeLabDatabase.getInstance(applicationContext)
        val authRepository = AuthRepository(db = firestore)

        setContent {
            ThawraPlusApp(
                application = application,
                firestore = firestore,
                preferencesRepository = preferencesRepository,
                geoWallpaperManager = geoWallpaperManager,
                codeLabRepository = CodeLabRepository(database.codeLabDao()),
                searchAndBrowserDao = database.searchAndBrowserDao(),
                authRepository = authRepository
            )
        }
    }
}

private enum class UnauthStep {
    WELCOME, AUTH_LOGIN, AUTH_REGISTER
}

@Composable
private fun ThawraPlusApp(
    application: Application,
    firestore: FirebaseFirestore,
    preferencesRepository: PreferencesRepository,
    geoWallpaperManager: GeoWallpaperManager,
    codeLabRepository: CodeLabRepository,
    searchAndBrowserDao: SearchAndBrowserDao,
    authRepository: AuthRepository
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(preferencesRepository, geoWallpaperManager) }
        }
    )
    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AuthViewModel(authRepository) }
        }
    )

    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val userAccount by authViewModel.userAccount.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    val isDark = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val isArabic = settings.language == AppLanguage.ARABIC
    val appStrings = remember(isArabic) { AppStrings(isArabic = isArabic) }
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var unauthStep by rememberSaveable { mutableStateOf(UnauthStep.WELCOME) }

    LaunchedEffect(Unit) {
        authViewModel.attemptAutoSignInIfNeeded(context)
    }

    LaunchedEffect(currentUser?.uid, settings.autoGeoWallpaper) {
        if (currentUser != null && settings.autoGeoWallpaper && geoWallpaperManager.hasLocationPermission()) {
            settingsViewModel.refreshGeoWallpaperOnce()
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalLayoutDirection provides layoutDirection
    ) {
        ThawraPlusTheme(darkTheme = isDark) {
            if (showSplash) {
                SplashScreen(onFinished = { showSplash = false })
            } else {
                val user = currentUser
                if (user == null) {
                    when (unauthStep) {
                        UnauthStep.WELCOME -> WelcomeScreen(
                            onNavigateToAuth = { startOnRegister ->
                                unauthStep = if (startOnRegister) UnauthStep.AUTH_REGISTER else UnauthStep.AUTH_LOGIN
                            }
                        )
                        UnauthStep.AUTH_LOGIN, UnauthStep.AUTH_REGISTER -> AuthScreen(
                            initialRegisterTab = unauthStep == UnauthStep.AUTH_REGISTER,
                            authUiState = authUiState,
                            onBack = { unauthStep = UnauthStep.WELCOME },
                            onGoogleSignInClick = { name, handle, gov, bio ->
                                authViewModel.signInWithGoogle(
                                    context = context,
                                    customDisplayName = name,
                                    customHandle = handle,
                                    customGovernorate = gov,
                                    customBio = bio
                                )
                            },
                            onEmailSignInClick = { email, password ->
                                authViewModel.signInWithEmail(email, password, isArabic)
                            },
                            onSavedCredentialClick = { act ->
                                authViewModel.fillAndSignInFromCredentialManager(act, isArabic)
                            },
                            onEmailRegisterClick = { fullName, email, phone, password, gov, bio, terms ->
                                authViewModel.registerWithEmail(
                                    fullName = fullName,
                                    email = email,
                                    phoneNumber = phone,
                                    password = password,
                                    governorate = gov,
                                    bio = bio,
                                    termsAccepted = terms,
                                    isArabic = isArabic
                                )
                            },
                            onSendOtpClick = { act, fullPhone, customName, customGov ->
                                authViewModel.sendPhoneOtp(
                                    activity = act,
                                    fullPhoneNumber = fullPhone,
                                    isArabic = isArabic,
                                    customDisplayName = customName,
                                    customGovernorate = customGov
                                )
                            },
                            onVerifyOtpClick = { smsCode ->
                                authViewModel.verifyPhoneOtp(smsCode, isArabic)
                            },
                            onResetOtpClick = { authViewModel.resetOtpSession() },
                            onSendPasswordResetClick = { email ->
                                authViewModel.sendPasswordReset(email, isArabic)
                            }
                        )
                    }
                } else if (!settings.permissionsOnboardingDone) {
                    PermissionsOnboardingScreen(
                        onLocationGranted = { settingsViewModel.refreshGeoWallpaperOnce() },
                        onFinish = { settingsViewModel.markPermissionsOnboardingDone() }
                    )
                } else {
                    val chatRepository = remember(firestore) { ChatRepository(db = firestore) }
                    val socialRepository = remember(firestore) { SocialRepository(db = firestore) }
                    val supportRepository = remember(firestore) { SupportRepository(db = firestore) }
                    val subscriptionRepository = remember(firestore) { SubscriptionRepository(db = firestore) }
                    val searchRepository = remember(searchAndBrowserDao) { SearchRepository(dao = searchAndBrowserDao) }
                    val aiRepository = remember { AiRepository() }

                    key(user.uid) {
                        val subscriptionViewModel: SubscriptionViewModel = viewModel(
                            key = "sub_${user.uid}",
                            factory = viewModelFactory {
                                initializer { SubscriptionViewModel(application, subscriptionRepository, user.uid) }
                            }
                        )
                        val chatsViewModel: ChatsViewModel = viewModel(
                            key = "chats_${user.uid}",
                            factory = viewModelFactory {
                                initializer { ChatsViewModel(chatRepository, socialRepository, user.uid) }
                            }
                        )
                        val socialViewModel: SocialViewModel = viewModel(
                            key = "social_${user.uid}",
                            factory = viewModelFactory {
                                initializer { SocialViewModel(socialRepository, user.uid) }
                            }
                        )
                        val aiViewModel: AiViewModel = viewModel(
                            key = "ai_${user.uid}",
                            factory = viewModelFactory {
                                initializer { AiViewModel(application, aiRepository, searchRepository, codeLabRepository) }
                            }
                        )
                        val codeLabViewModel: CodeLabViewModel = viewModel(
                            key = "codelab_${user.uid}",
                            factory = viewModelFactory {
                                initializer { CodeLabViewModel(codeLabRepository) }
                            }
                        )
                        val photoStudioViewModel: PhotoStudioViewModel = viewModel(
                            key = "studio_${user.uid}",
                            factory = viewModelFactory {
                                initializer { PhotoStudioViewModel(aiRepository) }
                            }
                        )
                        val supportViewModel: SupportViewModel = viewModel(
                            key = "support_${user.uid}",
                            factory = viewModelFactory {
                                initializer { SupportViewModel(application, supportRepository, user.uid) }
                            }
                        )
                        val searchViewModel: SearchViewModel = viewModel(
                            key = "search_${user.uid}",
                            factory = viewModelFactory {
                                initializer { SearchViewModel(searchRepository) }
                            }
                        )
                        val browserViewModel: BrowserViewModel = viewModel(
                            key = "browser_${user.uid}",
                            factory = viewModelFactory {
                                initializer { BrowserViewModel(searchAndBrowserDao) }
                            }
                        )

                        MainShellScreen(
                            currentUserId = user.uid,
                            fallbackName = user.displayName ?: "مستخدم تورة AI",
                            fallbackEmail = user.email ?: "",
                            fallbackPhotoUrl = user.photoUrl?.toString() ?: "",
                            userAccount = userAccount,
                            settings = settings,
                            authViewModel = authViewModel,
                            settingsViewModel = settingsViewModel,
                            chatsViewModel = chatsViewModel,
                            aiViewModel = aiViewModel,
                            codeLabViewModel = codeLabViewModel,
                            photoStudioViewModel = photoStudioViewModel,
                            socialViewModel = socialViewModel,
                            supportViewModel = supportViewModel,
                            searchViewModel = searchViewModel,
                            browserViewModel = browserViewModel,
                            subscriptionViewModel = subscriptionViewModel
                        )
                    }
                }
            }

            // Google Password Manager style save prompt rendered across auth & authenticated states
            val pendingSave = authUiState.pendingSaveCredentials
            if (pendingSave != null && activity != null) {
                SavePasswordPromptDialog(
                    email = pendingSave.first,
                    onSavePassword = { authViewModel.savePendingPassword(activity, isArabic) },
                    onNotNow = { authViewModel.dismissPendingPasswordSave() }
                )
            }
        }
    }
}
