package com.example.core

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ARABIC
    }
}

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class AppStrings(
    val isArabic: Boolean,
    val appTitleAr: String = "تورة AI",
    val appTitleEn: String = "تورة AI",
    val tagline: String = if (isArabic) "منصة رقمية سورية متكاملة بهوية العلم السوري الجديد" else "Syrian Digital Suite with New Syrian Flag Identity",
    val bosraCaption: String = if (isArabic) "مدرج بصرى الشام الأثري • درعا" else "Ancient Roman Theater of Bosra al-Sham • Daraa",
    val welcomeTitle: String = if (isArabic) "أهلاً بك في تورة AI" else "Welcome to تورة AI",
    val welcomeSubtitle: String = if (isArabic) "مساحة متكاملة للمحادثات، الذكاء الاصطناعي، البرمجة، استوديو الصور، البحث، التصفح، والدعم الفني بهوية سورية أصيلة." else "All-in-one Syrian platform for chats, AI assistant, coding lab, photo studio, search, browser, and support.",
    val signInTab: String = if (isArabic) "تسجيل الدخول" else "Sign In",
    val registerTab: String = if (isArabic) "إنشاء حساب جديد" else "Create Account",
    val continueWithGoogle: String = if (isArabic) "المتابعة عبر حساب Google" else "Continue with Google",
    val createWithGoogle: String = if (isArabic) "إنشاء حساب باستخدام Google" else "Create Account with Google",
    val authSecurityNote: String = if (isArabic) "محمي عبر Firebase Authentication و Google Credential Manager لحفظ بيانات الاعتماد بأمان." else "Secured by Firebase Auth & Android Credential Manager.",
    val emailLabel: String = if (isArabic) "البريد الإلكتروني" else "Email Address",
    val passwordLabel: String = if (isArabic) "كلمة المرور" else "Password",
    val confirmPasswordLabel: String = if (isArabic) "تأكيد كلمة المرور" else "Confirm Password",
    val phoneLabel: String = if (isArabic) "رقم الهاتف" else "Phone Number",
    val otpLabel: String = if (isArabic) "رمز التحقق (OTP)" else "Verification Code (OTP)",
    val forgotPassword: String = if (isArabic) "نسيت كلمة المرور؟" else "Forgot Password?",
    val changePassword: String = if (isArabic) "تغيير كلمة المرور" else "Change Password",
    val displayNameLabel: String = if (isArabic) "الاسم الكامل" else "Full Name",
    val handleLabel: String = if (isArabic) "اسم المستخدم (@)" else "Handle (@)",
    val governorateLabel: String = if (isArabic) "المحافظة / المنطقة" else "Governorate / Region",
    val bioLabel: String = if (isArabic) "نبذة شخصية" else "Bio",
    val saveProfile: String = if (isArabic) "حفظ الملف الشخصي" else "Save Profile",
    val navHome: String = if (isArabic) "الرئيسية" else "Home",
    val navChats: String = if (isArabic) "المحادثات" else "Chats",
    val navSearch: String = if (isArabic) "البحث" else "Search",
    val navBrowser: String = if (isArabic) "المتصفح" else "Browser",
    val navAi: String = if (isArabic) "المساعد" else "AI",
    val navCode: String = if (isArabic) "البرمجة" else "Code",
    val navStudio: String = if (isArabic) "الاستوديو" else "Studio",
    val navSocial: String = if (isArabic) "المجتمع" else "Social",
    val navSupport: String = if (isArabic) "الدعم" else "Support",
    val settingsTitle: String = if (isArabic) "الإعدادات" else "Settings",
    val permissionsTitle: String = if (isArabic) "الأذونات والخصوصية" else "Permissions & Privacy",
    val permissionsSubtitle: String = if (isArabic) "نطلب الأذونات خطوة بخطوة وبشفافية كاملة. يمكنك المتابعة حتى عند رفض الأذونات غير الأساسية." else "Permissions are requested individually with clear reasons. You can continue even if optional permissions are declined.",
    val allow: String = if (isArabic) "سماح" else "Allow",
    val skipForNow: String = if (isArabic) "تخطي / رفض" else "Decline / Skip",
    val continueToApp: String = if (isArabic) "الدخول إلى التطبيق" else "Enter App",
    val openSystemSettings: String = if (isArabic) "إعدادات النظام" else "System Settings",
    val granted: String = if (isArabic) "ممنوح" else "Granted",
    val notGranted: String = if (isArabic) "غير ممنوح" else "Not Granted",
    val optional: String = if (isArabic) "اختياري" else "Optional",
    val zeroPermission: String = if (isArabic) "آمن بدون إذن مسبق" else "Zero-Permission API",
    val exportTitle: String = if (isArabic) "تصدير الملف" else "Export File",
    val signOut: String = if (isArabic) "تسجيل الخروج" else "Sign Out",
    val loading: String = if (isArabic) "جارٍ التحميل..." else "Loading...",
    val retry: String = if (isArabic) "إعادة المحاولة" else "Retry",
    val cancel: String = if (isArabic) "إلغاء" else "Cancel",
    val delete: String = if (isArabic) "حذف" else "Delete",
    val search: String = if (isArabic) "بحث..." else "Search..."
)

val LocalAppStrings = staticCompositionLocalOf { AppStrings(isArabic = true) }
