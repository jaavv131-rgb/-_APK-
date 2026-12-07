package com.example.domain.model

enum class SearchCategory(val labelAr: String, val labelEn: String) {
    ALL("الويب والكل", "All & Web"),
    INFO("معلومات", "Info"),
    NEWS("أخبار", "News"),
    IMAGES("صور", "Images"),
    VIDEOS("فيديو", "Videos");

    companion object {
        fun safeParse(raw: String?): SearchCategory =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

data class SearchResultItem(
    val id: String,
    val title: String,
    val url: String,
    val snippet: String,
    val sourceName: String,
    val category: SearchCategory,
    val thumbnailUrl: String? = null,
    val publishedAt: String? = null
)

data class BrowserTab(
    val id: String,
    val title: String,
    val url: String,
    val isPrivate: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0
)

const val THAWRA_BROWSER_HOME_URL = "about:thawra"
