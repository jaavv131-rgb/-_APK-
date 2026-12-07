package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LandmarkBackdrop
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagRibbon
import com.example.core.SyrianFlagView
import com.example.domain.model.AccessResolution
import com.example.domain.model.GeoRegion
import com.example.domain.model.UserAccount
import com.example.repository.AiAssistantMode
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianGreenLight
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite

private data class HomeToolItem(
    val titleAr: String,
    val titleEn: String,
    val badgeAr: String,
    val badgeEn: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String,
    val onClick: () -> Unit
)

private data class HomeToolSection(
    val titleAr: String,
    val titleEn: String,
    val tools: List<HomeToolItem>
)

@Composable
fun HomeScreen(
    userAccount: UserAccount?,
    fallbackName: String,
    fallbackPhotoUrl: String,
    activeRegion: GeoRegion,
    isDeveloper: Boolean = false,
    accessResolution: AccessResolution = AccessResolution(),
    onRefreshGeo: () -> Unit,
    onNavigateToTab: (String) -> Unit,
    onLaunchAiMode: (AiAssistantMode) -> Unit,
    onOpenPrivateBrowser: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val displayName = userAccount?.displayName?.ifBlank { fallbackName } ?: fallbackName
    val photoUrl = userAccount?.photoUrl?.ifBlank { fallbackPhotoUrl } ?: fallbackPhotoUrl
    val membershipCode = userAccount?.membershipCode?.ifBlank { "THW-SYR-2026" } ?: "THW-SYR-2026"

    val sections = listOf(
        HomeToolSection(
            titleAr = "أدوات الذكاء الاصطناعي",
            titleEn = "AI Tools",
            tools = listOf(
                HomeToolItem("محادثة ذكية", "Smart AI Chat", "حوار فوري", "Chat", Icons.Filled.AutoAwesome, SyrianGreen, "tool_ai_chat") {
                    onLaunchAiMode(AiAssistantMode.CHAT)
                },
                HomeToolItem("إجابة عن الأسئلة", "Q&A Solver", "دقة عربية", "Answers", Icons.Filled.HelpOutline, SyrianRed, "tool_ai_qa") {
                    onLaunchAiMode(AiAssistantMode.QA)
                },
                HomeToolItem("تلخيص النصوص", "Summarize", "نقاط مرتبة", "Brief", Icons.Filled.Summarize, SyrianGreen, "tool_ai_sum") {
                    onLaunchAiMode(AiAssistantMode.SUMMARIZE)
                },
                HomeToolItem("مساعدة الكتابة", "Writing Helper", "صياغة احترافية", "Write", Icons.Filled.EditNote, SyrianBlack, "tool_ai_write") {
                    onLaunchAiMode(AiAssistantMode.WRITING)
                },
                HomeToolItem("توليد الأفكار", "Idea Generator", "عصف ذهني", "Ideas", Icons.Filled.Lightbulb, BasaltGold, "tool_ai_ideas") {
                    onLaunchAiMode(AiAssistantMode.IDEAS)
                },
                HomeToolItem("مساعد البرمجة", "AI Coding", "حلول برمجية", "Code AI", Icons.Filled.Terminal, SyrianGreen, "tool_ai_code") {
                    onLaunchAiMode(AiAssistantMode.CODING)
                }
            )
        ),
        HomeToolSection(
            titleAr = "أدوات التواصل",
            titleEn = "Communication Tools",
            tools = listOf(
                HomeToolItem("المحادثات الفورية", "Direct Chats", "خلفيات المحافظات", "Messaging", Icons.Filled.Forum, SyrianGreen, "tile_chats") {
                    onNavigateToTab("chats")
                },
                HomeToolItem("المجتمع والمنشورات", "Social Feed", "تفاعل مباشر", "Community", Icons.Filled.Groups, SyrianRed, "tile_social") {
                    onNavigateToTab("social")
                },
                HomeToolItem("دليل الأعضاء", "Member Directory", "متابعة الأصدقاء", "People", Icons.Filled.People, SyrianGreen, "tool_people") {
                    onNavigateToTab("social")
                }
            )
        ),
        HomeToolSection(
            titleAr = "أدوات الصور والتصميم",
            titleEn = "Photo & Design Tools",
            tools = listOf(
                HomeToolItem("استوديو الصور", "Photo Studio", "تعديل متكامل", "Studio", Icons.Filled.Palette, SyrianRed, "tile_studio") {
                    onNavigateToTab("studio")
                },
                HomeToolItem("توليد صور بالذكاء", "AI Image Gen", "وصف وتصميم", "AI Art", Icons.Filled.AutoFixHigh, SyrianGreen, "tool_studio_gen") {
                    onNavigateToTab("studio")
                },
                HomeToolItem("الفلاتر والألوان", "Filters & Tone", "لمسات فنية", "Filters", Icons.Filled.Brush, BasaltGold, "tool_studio_filter") {
                    onNavigateToTab("studio")
                }
            )
        ),
        HomeToolSection(
            titleAr = "أدوات البرمجة",
            titleEn = "Coding Tools",
            tools = listOf(
                HomeToolItem("مختبر البرمجة", "Code Lab", "محرر متكامل", "IDE", Icons.Filled.Code, SyrianGreen, "tile_codelab") {
                    onNavigateToTab("codelab")
                },
                HomeToolItem("معاينة الويب HTML", "HTML/CSS Preview", "عرض مباشر", "Web View", Icons.Filled.Web, SyrianRed, "tool_code_web") {
                    onNavigateToTab("codelab")
                },
                HomeToolItem("Python & Kotlin", "Multi-Language", "مشاريع محفوظة", "Projects", Icons.Filled.Terminal, SyrianBlack, "tool_code_langs") {
                    onNavigateToTab("codelab")
                }
            )
        ),
        HomeToolSection(
            titleAr = "أدوات الملفات والإنتاجية",
            titleEn = "Files & Productivity",
            tools = listOf(
                HomeToolItem("تصدير PDF و HTML", "PDF & HTML Export", "دعم RTL", "Documents", Icons.Filled.PictureAsPdf, SyrianRed, "tool_export_pdf") {
                    onNavigateToTab("codelab")
                },
                HomeToolItem("تصدير TXT و JSON", "TXT & JSON Export", "حفظ المحادثات", "Data", Icons.Filled.Description, SyrianGreen, "tool_export_json") {
                    onLaunchAiMode(AiAssistantMode.CHAT)
                },
                HomeToolItem("الملاحظات السريعة", "Saved Notes", "مساحة خاصة", "Notes", Icons.Filled.EditNote, BasaltGold, "tool_notes") {
                    onNavigateToTab("chats")
                }
            )
        ),
        HomeToolSection(
            titleAr = "البحث والمتصفح",
            titleEn = "Search & Browser",
            tools = listOf(
                HomeToolItem("THAWRA SEARCH", "THAWRA SEARCH", "بحث ويب وأخبار", "Search", Icons.Filled.Search, SyrianGreen, "tool_thawra_search") {
                    onNavigateToTab("search")
                },
                HomeToolItem("THAWRA BROWSER", "THAWRA BROWSER", "متصفح متعدد التبويب", "Browser", Icons.Filled.Public, SyrianRed, "tool_thawra_browser") {
                    onNavigateToTab("browser")
                },
                HomeToolItem("التصفح الخاص", "Private Tab", "بدون حفظ السجل", "Incognito", Icons.Filled.PrivacyTip, SyrianBlack, "tool_private_browser") {
                    onOpenPrivateBrowser()
                }
            )
        ),
        HomeToolSection(
            titleAr = "الدعم الفني والحساب",
            titleEn = "Support & Account",
            tools = buildList {
                add(
                    HomeToolItem(
                        titleAr = "الاشتراكات والباقات",
                        titleEn = "Subscriptions",
                        badgeAr = if (accessResolution.hasActivePaidSubscription) "فعّال" else if (accessResolution.isInGlobalTrial) "تجربة مجانية" else "100 ل.س+",
                        badgeEn = if (accessResolution.hasActivePaidSubscription) "Active" else "Plans",
                        icon = Icons.Filled.WorkspacePremium,
                        accent = BasaltGold,
                        testTag = "tool_subscriptions"
                    ) {
                        onNavigateToTab("subscription")
                    }
                )
                if (isDeveloper) {
                    add(
                        HomeToolItem(
                            titleAr = "لوحة المطوّر",
                            titleEn = "Developer Console",
                            badgeAr = "إدارة شاملة",
                            badgeEn = "Admin",
                            icon = Icons.Filled.AdminPanelSettings,
                            accent = SyrianGreen,
                            testTag = "tool_developer_console"
                        ) {
                            onNavigateToTab("developer")
                        }
                    )
                }
                add(
                    HomeToolItem("الدعم الفني", "Support Center", "تذاكر ومتابعة", "Tickets", Icons.Filled.SupportAgent, SyrianGreen, "tool_support_center") {
                        onNavigateToTab("support")
                    }
                )
                add(
                    HomeToolItem("إعدادات الحساب", "Account Settings", "تغيير كلمة المرور", "Security", Icons.Filled.Lock, SyrianRed, "tile_settings") {
                        onOpenSettings()
                    }
                )
                add(
                    HomeToolItem("الأذونات والخصوصية", "Privacy & Perms", "تحكم كامل", "Privacy", Icons.Filled.Security, SyrianBlack, "tool_privacy") {
                        onOpenSettings()
                    }
                )
            }
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Main Hero Card featuring Bosra al-Sham Roman Theater backdrop
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(228.dp)
                    .testTag("home_hero_card"),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LandmarkBackdrop(
                        drawableRes = R.drawable.img_bosra_theater,
                        contentDescription = strings.bosraCaption,
                        scrimAlphaTop = 0.42f,
                        scrimAlphaBottom = 0.90f,
                        modifier = Modifier.fillMaxSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (photoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = SyrianGreen,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = displayName.take(1),
                                                color = SyrianWhite,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (strings.isArabic) "أهلاً، $displayName" else "Welcome, $displayName",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SyrianWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.bosraCaption,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SyrianWhite.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            SyrianFlagView(modifier = Modifier.size(width = 44.dp, height = 28.dp))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SyrianBlack.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, BasaltGold.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Verified,
                                        contentDescription = null,
                                        tint = BasaltGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "THAWRA PLUS PERMANENT • $membershipCode",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SyrianWhite
                                    )
                                }
                            }

                            Text(
                                text = "${strings.appTitleAr} | ${strings.appTitleEn}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SyrianWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Smart Geo-Wallpaper Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(114.dp)) {
                    Image(
                        painter = painterResource(id = activeRegion.wallpaperRes),
                        contentDescription = activeRegion.displayLandmark(strings.isArabic),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        SyrianBlack.copy(alpha = 0.86f),
                                        SyrianBlack.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = SyrianGreenLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (strings.isArabic)
                                        "الخلفية الجغرافية: ${activeRegion.nameAr}"
                                    else
                                        "Geo-Wallpaper: ${activeRegion.nameEn}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SyrianWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = activeRegion.displaySubtitle(strings.isArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SyrianWhite.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = onRefreshGeo,
                            modifier = Modifier.testTag("refresh_geo_button")
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = if (strings.isArabic) "تحديث الموقع" else "Refresh Location",
                                tint = SyrianWhite
                            )
                        }
                    }
                }
            }
        }

        // 3. Horizontally Scrollable Platform Tool Sections (7 Sections)
        items(sections, key = { it.titleEn }) { section ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (strings.isArabic) section.titleAr else section.titleEn,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(section.tools, key = { it.testTag }) { tool ->
                        HorizontalToolCard(
                            title = if (strings.isArabic) tool.titleAr else tool.titleEn,
                            badge = if (strings.isArabic) tool.badgeAr else tool.badgeEn,
                            icon = tool.icon,
                            accent = tool.accent,
                            testTag = tool.testTag,
                            onClick = tool.onClick
                        )
                    }
                }
            }
        }

        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                SyrianFlagRibbon(height = 4.dp)
            }
        }
    }
}

@Composable
private fun HorizontalToolCard(
    title: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .width(156.dp)
            .height(118.dp)
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
