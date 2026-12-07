package com.example.domain.model

import androidx.annotation.DrawableRes
import com.example.R

enum class GeoRegion(
    val key: String,
    val nameAr: String,
    val nameEn: String,
    val landmarkAr: String,
    val landmarkEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    @DrawableRes val wallpaperRes: Int,
    val minLat: Double?,
    val maxLat: Double?,
    val minLon: Double?,
    val maxLon: Double?
) {
    DARAA(
        key = "DARAA",
        nameAr = "درعا",
        nameEn = "Daraa",
        landmarkAr = "مدرج بصرى الشام الأثري",
        landmarkEn = "Roman Theater of Bosra al-Sham",
        subtitleAr = "حوران وبصرى الشام • مهد التاريخ والثورة",
        subtitleEn = "Horan & Bosra al-Sham • Heritage & Pride",
        wallpaperRes = R.drawable.img_bosra_theater,
        minLat = 32.35, maxLat = 33.25, minLon = 35.75, maxLon = 36.75
    ),
    DAMASCUS(
        key = "DAMASCUS",
        nameAr = "دمشق",
        nameEn = "Damascus",
        landmarkAr = "الجامع الأموي الكبير",
        landmarkEn = "Umayyad Mosque of Damascus",
        subtitleAr = "عاصمة الياسمين • أقدم عاصمة مأهولة",
        subtitleEn = "City of Jasmine • Historic Capital",
        wallpaperRes = R.drawable.img_damascus_umayyad,
        minLat = 33.30, maxLat = 34.00, minLon = 35.95, maxLon = 37.30
    ),
    ALEPPO(
        key = "ALEPPO",
        nameAr = "حلب",
        nameEn = "Aleppo",
        landmarkAr = "قلعة حلب التاريخية",
        landmarkEn = "Aleppo Citadel",
        subtitleAr = "الشهباء • صمود الحجارة العريقة",
        subtitleEn = "Al-Shahbaa • Monumental Fortress",
        wallpaperRes = R.drawable.img_aleppo_citadel,
        minLat = 35.70, maxLat = 36.85, minLon = 36.60, maxLon = 38.30
    ),
    HAMA(
        key = "HAMA",
        nameAr = "حماة",
        nameEn = "Hama",
        landmarkAr = "نواعير حماة على العاصي",
        landmarkEn = "Norias of Hama",
        subtitleAr = "أبو الفداء • نواعير العاصي الخالدة",
        subtitleEn = "Orontes River • Historic Waterwheels",
        wallpaperRes = R.drawable.img_hama_norias,
        minLat = 34.90, maxLat = 35.60, minLon = 36.25, maxLon = 37.90
    ),
    HOMS(
        key = "HOMS",
        nameAr = "حمص",
        nameEn = "Homs",
        landmarkAr = "ساحة الساعة ومآذن حمص",
        landmarkEn = "Homs Historic Center & Clock Tower",
        subtitleAr = "مدينة ابن الوليد • قلب سوريا النابض",
        subtitleEn = "Heart of Syria • Historic Homs",
        wallpaperRes = R.drawable.img_damascus_umayyad,
        minLat = 34.10, maxLat = 34.90, minLon = 36.15, maxLon = 38.90
    ),
    LATAKIA(
        key = "LATAKIA",
        nameAr = "اللاذقية",
        nameEn = "Latakia",
        landmarkAr = "الساحل السوري والبحر المتوسط",
        landmarkEn = "Syrian Mediterranean Coast",
        subtitleAr = "عروس الساحل • زرقة المتوسط والجبال",
        subtitleEn = "Pearl of the Coast • Mediterranean Cliffs",
        wallpaperRes = R.drawable.img_latakia_coast,
        minLat = 35.25, maxLat = 35.95, minLon = 35.65, maxLon = 36.25
    ),
    TARTUS(
        key = "TARTUS",
        nameAr = "طرطوس",
        nameEn = "Tartus",
        landmarkAr = "شاطئ طرطوس وجزيرة أرواد",
        landmarkEn = "Tartus Coast & Arwad Island",
        subtitleAr = "الساحل السوري • نسيم البحر والتاريخ",
        subtitleEn = "Syrian Coast • Arwad & Sea Breeze",
        wallpaperRes = R.drawable.img_latakia_coast,
        minLat = 34.65, maxLat = 35.25, minLon = 35.70, maxLon = 36.25
    ),
    IDLIB(
        key = "IDLIB",
        nameAr = "إدلب",
        nameEn = "Idlib",
        landmarkAr = "المدن المنسية والزيتون",
        landmarkEn = "Idlib Heritage & Ancient Olive Groves",
        subtitleAr = "إدلب الخضراء • أصالة الشمال",
        subtitleEn = "Green Idlib • Northern Heritage",
        wallpaperRes = R.drawable.img_aleppo_citadel,
        minLat = 35.40, maxLat = 36.35, minLon = 36.15, maxLon = 36.95
    ),
    SUWAYDA(
        key = "SUWAYDA",
        nameAr = "السويداء",
        nameEn = "As-Suwayda",
        landmarkAr = "بازلت جبل العرب الأثري",
        landmarkEn = "Jabal al-Arab Basalt Heritage",
        subtitleAr = "جبل العرب • عراقة الحجر البازلتي",
        subtitleEn = "Jabal al-Arab • Southern Basalt Highlands",
        wallpaperRes = R.drawable.img_bosra_theater,
        minLat = 32.30, maxLat = 33.15, minLon = 36.45, maxLon = 37.35
    ),
    QUNEITRA(
        key = "QUNEITRA",
        nameAr = "القنيطرة",
        nameEn = "Quneitra",
        landmarkAr = "هضبة الجولان وجبل الشيخ",
        landmarkEn = "Golan Heights & Mount Hermon",
        subtitleAr = "الجولان السوري • شموخ جبل الشيخ",
        subtitleEn = "Syrian Golan • Mount Hermon Horizon",
        wallpaperRes = R.drawable.img_bosra_theater,
        minLat = 32.75, maxLat = 33.40, minLon = 35.65, maxLon = 36.05
    ),
    DEIR_EZ_ZOR(
        key = "DEIR_EZ_ZOR",
        nameAr = "دير الزور",
        nameEn = "Deir ez-Zor",
        landmarkAr = "نهر الفرات والجسر المعلق",
        landmarkEn = "Euphrates River & Suspension Bridge",
        subtitleAr = "عروس الفرات • أصالة الشرق السوري",
        subtitleEn = "Bride of the Euphrates • Eastern Syria",
        wallpaperRes = R.drawable.img_hama_norias,
        minLat = 34.40, maxLat = 35.90, minLon = 39.20, maxLon = 41.20
    ),
    RAQQA(
        key = "RAQQA",
        nameAr = "الرقة",
        nameEn = "Raqqa",
        landmarkAr = "باب بغداد وضفاف الفرات",
        landmarkEn = "Bab Baghdad & Euphrates Banks",
        subtitleAr = "الرقة • عراقة الفرات العباسي",
        subtitleEn = "Raqqa • Historic Euphrates",
        wallpaperRes = R.drawable.img_aleppo_citadel,
        minLat = 35.40, maxLat = 36.75, minLon = 38.20, maxLon = 39.65
    ),
    HASAKAH(
        key = "HASAKAH",
        nameAr = "الحسكة",
        nameEn = "Al-Hasakah",
        landmarkAr = "سهول الجزيرة ونهر الخابور",
        landmarkEn = "Jazira Plains & Khabur River",
        subtitleAr = "الجزيرة السورية • خصب الأرض والتاريخ",
        subtitleEn = "Syrian Jazira • Khabur Valley",
        wallpaperRes = R.drawable.img_hama_norias,
        minLat = 35.80, maxLat = 37.35, minLon = 39.70, maxLon = 42.40
    ),
    OUTSIDE_SYRIA(
        key = "OUTSIDE_SYRIA",
        nameAr = "خارج سوريا (خلفية بصرى الشام)",
        nameEn = "Global Syrian Heritage (Bosra)",
        landmarkAr = "مدرج بصرى الشام الأثري",
        landmarkEn = "Bosra al-Sham Monument",
        subtitleAr = "الهوية السورية العالمية • أينما كنت",
        subtitleEn = "Global Syrian Identity • Wherever You Are",
        wallpaperRes = R.drawable.img_bosra_theater,
        minLat = null, maxLat = null, minLon = null, maxLon = null
    );

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
    fun displayLandmark(isArabic: Boolean): String = if (isArabic) landmarkAr else landmarkEn
    fun displaySubtitle(isArabic: Boolean): String = if (isArabic) subtitleAr else subtitleEn

    companion object {
        fun fromKey(key: String?): GeoRegion =
            entries.firstOrNull { it.key == key } ?: DARAA

        fun resolveFromCoordinates(latitude: Double, longitude: Double): GeoRegion {
            // Check inside Syrian geographic bounds (lat ~32.3..37.35, lon ~35.65..42.4)
            if (latitude < 32.2 || latitude > 37.4 || longitude < 35.6 || longitude > 42.5) {
                return OUTSIDE_SYRIA
            }
            val match = entries.firstOrNull { region ->
                region.minLat != null && region.maxLat != null &&
                    region.minLon != null && region.maxLon != null &&
                    latitude in region.minLat..region.maxLat &&
                    longitude in region.minLon..region.maxLon
            }
            return match ?: DAMASCUS
        }
    }
}
