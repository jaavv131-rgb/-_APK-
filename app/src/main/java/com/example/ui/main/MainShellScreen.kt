package com.example.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.core.SyrianFlagView
import com.example.data.local.UserSettingsState
import com.example.domain.model.UserAccount
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.browser.BrowserScreen
import com.example.ui.chats.ChatsScreen
import com.example.ui.codelab.CodeLabScreen
import com.example.ui.developer.DeveloperDashboardScreen
import com.example.ui.home.HomeScreen
import com.example.ui.search.SearchScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.social.SocialScreen
import com.example.ui.studio.PhotoStudioScreen
import com.example.ui.subscription.SubscriptionScreen
import com.example.ui.support.SupportScreen
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianWhite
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

private data class MainNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShellScreen(
    currentUserId: String,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhotoUrl: String,
    userAccount: UserAccount?,
    settings: UserSettingsState,
    authViewModel: AuthViewModel,
    settingsViewModel: SettingsViewModel,
    chatsViewModel: ChatsViewModel,
    aiViewModel: AiViewModel,
    codeLabViewModel: CodeLabViewModel,
    photoStudioViewModel: PhotoStudioViewModel,
    socialViewModel: SocialViewModel,
    supportViewModel: SupportViewModel,
    searchViewModel: SearchViewModel,
    browserViewModel: BrowserViewModel,
    subscriptionViewModel: SubscriptionViewModel
) {
    val strings = LocalAppStrings.current
    var activeTab by rememberSaveable { mutableStateOf("home") }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val profiles by socialViewModel.profilesState.collectAsStateWithLifecycle()
    val ownPublicProfile = profiles.firstOrNull { it.userId == currentUserId }
    val accessResolution by subscriptionViewModel.accessResolution.collectAsStateWithLifecycle()

    val primaryTabs = listOf(
        MainNavTab("home", strings.navHome, Icons.Filled.Home, "nav_home"),
        MainNavTab("chats", strings.navChats, Icons.Filled.Forum, "nav_chats"),
        MainNavTab("search", strings.navSearch, Icons.Filled.Search, "nav_search"),
        MainNavTab("browser", strings.navBrowser, Icons.Filled.Public, "nav_browser"),
        MainNavTab("ai", strings.navAi, Icons.Filled.AutoAwesome, "nav_ai")
    )

    BackHandler(enabled = showSettings || activeTab != "home") {
        if (showSettings) {
            showSettings = false
        } else if (activeTab != "home") {
            activeTab = "home"
        }
    }

    val currentUserName = userAccount?.displayName?.ifBlank { fallbackName } ?: fallbackName
    val currentUserEmail = userAccount?.email?.ifBlank { fallbackEmail } ?: fallbackEmail
    val currentUserPhoto = userAccount?.photoUrl?.ifBlank { fallbackPhotoUrl } ?: fallbackPhotoUrl
    val currentGov = userAccount?.governorate?.ifBlank { settings.selectedRegion.nameAr } ?: settings.selectedRegion.nameAr
    val userHandle = ownPublicProfile?.handle?.ifBlank { "@${currentUserId.take(6)}" } ?: "@${currentUserId.take(6)}"

    if (showSettings) {
        Scaffold(
            topBar = { SyrianFlagRibbon(height = 4.dp) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                SettingsScreen(
                    settingsViewModel = settingsViewModel,
                    authViewModel = authViewModel,
                    userAccount = userAccount,
                    fallbackName = fallbackName,
                    fallbackEmail = fallbackEmail,
                    fallbackPhotoUrl = fallbackPhotoUrl,
                    userHandle = userHandle,
                    subscriptionViewModel = subscriptionViewModel,
                    onOpenSubscriptions = {
                        showSettings = false
                        activeTab = "subscription"
                    },
                    onOpenDeveloper = {
                        if (subscriptionViewModel.isDeveloper) {
                            showSettings = false
                            activeTab = "developer"
                        }
                    },
                    onOpenSupport = {
                        showSettings = false
                        activeTab = "support"
                    },
                    onBack = { showSettings = false }
                )
            }
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                Column {
                    SyrianFlagRibbon(height = 3.dp)
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SyrianFlagView(modifier = Modifier.size(width = 34.dp, height = 22.dp), cornerRadius = 4.dp)
                                Column {
                                    Text(
                                        text = if (strings.isArabic) strings.appTitleAr else strings.appTitleEn,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = settings.selectedRegion.displayName(strings.isArabic),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { activeTab = "subscription" },
                                modifier = Modifier.testTag("topbar_subscription_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = if (strings.isArabic) "الاشتراكات" else "Subscriptions",
                                    tint = if (activeTab == "subscription") BasaltGold else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { activeTab = "support" },
                                modifier = Modifier.testTag("topbar_support_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SupportAgent,
                                    contentDescription = strings.navSupport,
                                    tint = if (activeTab == "support") SyrianGreen else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = strings.settingsTitle
                                )
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        primaryTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab.route,
                                onClick = { activeTab = tab.route },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SyrianWhite,
                                    selectedTextColor = SyrianGreen,
                                    indicatorColor = SyrianGreen
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab.route,
                                onClick = { activeTab = tab.route },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SyrianWhite,
                                    selectedTextColor = SyrianGreen,
                                    indicatorColor = SyrianGreen
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeTab) {
                        "home" -> HomeScreen(
                            userAccount = userAccount,
                            fallbackName = fallbackName,
                            fallbackPhotoUrl = fallbackPhotoUrl,
                            activeRegion = settings.selectedRegion,
                            isDeveloper = subscriptionViewModel.isDeveloper,
                            accessResolution = accessResolution,
                            onRefreshGeo = settingsViewModel::refreshGeoWallpaperOnce,
                            onNavigateToTab = { route -> activeTab = route },
                            onLaunchAiMode = { mode ->
                                aiViewModel.selectMode(mode)
                                activeTab = "ai"
                            },
                            onOpenPrivateBrowser = {
                                browserViewModel.newTab(isPrivate = true)
                                activeTab = "browser"
                            },
                            onOpenSettings = { showSettings = true }
                        )
                        "chats" -> ChatsScreen(
                            viewModel = chatsViewModel,
                            currentUserId = currentUserId,
                            currentUserName = currentUserName,
                            activeRegion = settings.selectedRegion,
                            chatWallpaperEnabled = settings.chatWallpaperEnabled,
                            compactDensity = settings.compactChatDensity
                        )
                        "search" -> SearchScreen(
                            viewModel = searchViewModel,
                            onOpenInBrowser = { url ->
                                browserViewModel.openUrlInActiveOrNewTab(url)
                                activeTab = "browser"
                            }
                        )
                        "browser" -> BrowserScreen(viewModel = browserViewModel)
                        "ai" -> AiAssistantScreen(
                            viewModel = aiViewModel,
                            subscriptionViewModel = subscriptionViewModel,
                            onOpenSubscriptions = { activeTab = "subscription" },
                            onOpenInBrowser = { url ->
                                browserViewModel.openUrlInActiveOrNewTab(url)
                                activeTab = "browser"
                            },
                            onOpenCodeLab = { activeTab = "codelab" }
                        )
                        "codelab" -> CodeLabScreen(viewModel = codeLabViewModel)
                        "studio" -> PhotoStudioScreen(viewModel = photoStudioViewModel)
                        "social" -> SocialScreen(
                            viewModel = socialViewModel,
                            currentUserId = currentUserId,
                            currentUserName = currentUserName,
                            currentUserPhoto = currentUserPhoto,
                            currentGovernorate = currentGov
                        )
                        "support" -> SupportScreen(
                            viewModel = supportViewModel,
                            currentUserName = currentUserName,
                            currentUserEmail = currentUserEmail
                        )
                        "subscription" -> SubscriptionScreen(
                            viewModel = subscriptionViewModel,
                            currentUserName = currentUserName,
                            currentUserEmail = currentUserEmail,
                            onBack = { activeTab = "home" }
                        )
                        "developer" -> if (subscriptionViewModel.isDeveloper) {
                            DeveloperDashboardScreen(
                                viewModel = subscriptionViewModel,
                                onBack = { activeTab = "home" }
                            )
                        } else {
                            activeTab = "home"
                        }
                    }
                }
            }
        }
    }
}
