package com.koma.client.ui.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Bottom navigation style — Symfonium-style floating pill, or the classic full-width bar. */
enum class DockStyle(val label: String) {
    FLOATING("Floating"),
    CLASSIC("Classic"),
}

/** Size of posters in carousels and grids. */
enum class CoverSize(val label: String, val carouselWidthDp: Int, val gridMinDp: Int) {
    SMALL("Small", 104, 96),
    MEDIUM("Medium", 128, 116),
    LARGE("Large", 156, 148),
}

/** Library browser presentation. */
enum class LibraryViewMode(val label: String) {
    GRID("Grid"),
    COMPACT("Compact grid"),
    LIST("List"),
}

/** Dashboard rows. Order + visibility is user-configurable (Settings → Home screen). */
enum class HomeSection(val label: String, val description: String) {
    KEEP_READING("Keep reading", "Large hero carousel of books you're part-way through"),
    ON_DECK("On deck", "Next book in series you've started"),
    RECENTLY_ADDED_SERIES("New series", "Series recently added to the library"),
    RECENTLY_UPDATED_SERIES("Updated series", "Series with new books"),
    RECENTLY_ADDED_BOOKS("New books", "Books recently added"),
    RECENTLY_RELEASED_BOOKS("Recently released", "Books by release date"),
    RECENTLY_READ("Read again", "Books you finished recently"),
    ;

    companion object {
        val DEFAULT_ORDER: List<HomeSection> = entries.toList()
    }
}

data class HomeSectionConfig(val section: HomeSection, val visible: Boolean)

data class AppearanceState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val dynamicColor: Boolean = false,
    val dockStyle: DockStyle = DockStyle.FLOATING,
    val showContinueBar: Boolean = true,
    val coverSize: CoverSize = CoverSize.MEDIUM,
    val homeSections: List<HomeSectionConfig> = HomeSection.DEFAULT_ORDER.map { HomeSectionConfig(it, true) },
    val libraryViewMode: LibraryViewMode = LibraryViewMode.GRID,
    val blurUnreadCovers: Boolean = false,
)

@Singleton
class AppearancePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val AMOLED = booleanPreferencesKey("amoled")
        val DOCK_STYLE = stringPreferencesKey("dock_style")
        val SHOW_CONTINUE_BAR = booleanPreferencesKey("show_continue_bar")
        val COVER_SIZE = stringPreferencesKey("cover_size")
        val HOME_SECTIONS = stringPreferencesKey("home_sections")
        val LIBRARY_VIEW = stringPreferencesKey("library_view_mode")
        val BLUR_UNREAD = booleanPreferencesKey("blur_unread_covers")
    }

    val state: Flow<AppearanceState> = context.appPrefsDataStore.data.map { p ->
        AppearanceState(
            themeMode = p[AppPrefsKeys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            amoled = p[Keys.AMOLED] ?: false,
            dynamicColor = p[AppPrefsKeys.DYNAMIC_COLOR] ?: false,
            dockStyle = p[Keys.DOCK_STYLE]?.let { runCatching { DockStyle.valueOf(it) }.getOrNull() } ?: DockStyle.FLOATING,
            showContinueBar = p[Keys.SHOW_CONTINUE_BAR] ?: true,
            coverSize = p[Keys.COVER_SIZE]?.let { runCatching { CoverSize.valueOf(it) }.getOrNull() } ?: CoverSize.MEDIUM,
            homeSections = decodeSections(p[Keys.HOME_SECTIONS]),
            libraryViewMode = p[Keys.LIBRARY_VIEW]?.let { runCatching { LibraryViewMode.valueOf(it) }.getOrNull() } ?: LibraryViewMode.GRID,
            blurUnreadCovers = p[Keys.BLUR_UNREAD] ?: false,
        )
    }

    suspend fun setAmoled(on: Boolean) = context.appPrefsDataStore.edit { it[Keys.AMOLED] = on }
    suspend fun setDockStyle(style: DockStyle) = context.appPrefsDataStore.edit { it[Keys.DOCK_STYLE] = style.name }
    suspend fun setShowContinueBar(on: Boolean) = context.appPrefsDataStore.edit { it[Keys.SHOW_CONTINUE_BAR] = on }
    suspend fun setCoverSize(size: CoverSize) = context.appPrefsDataStore.edit { it[Keys.COVER_SIZE] = size.name }
    suspend fun setLibraryViewMode(mode: LibraryViewMode) = context.appPrefsDataStore.edit { it[Keys.LIBRARY_VIEW] = mode.name }
    suspend fun setBlurUnreadCovers(on: Boolean) = context.appPrefsDataStore.edit { it[Keys.BLUR_UNREAD] = on }
    suspend fun setHomeSections(sections: List<HomeSectionConfig>) =
        context.appPrefsDataStore.edit { it[Keys.HOME_SECTIONS] = encodeSections(sections) }

    companion object {
        /** "KEEP_READING:1,ON_DECK:0,..." — unknown names dropped, missing sections appended visible. */
        fun decodeSections(raw: String?): List<HomeSectionConfig> {
            if (raw.isNullOrBlank()) return HomeSection.DEFAULT_ORDER.map { HomeSectionConfig(it, true) }
            val parsed = raw.split(',').mapNotNull { token ->
                val parts = token.split(':')
                val section = runCatching { HomeSection.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
                HomeSectionConfig(section, parts.getOrNull(1) != "0")
            }.distinctBy { it.section }
            val missing = HomeSection.entries.filter { s -> parsed.none { it.section == s } }
            return parsed + missing.map { HomeSectionConfig(it, true) }
        }

        fun encodeSections(sections: List<HomeSectionConfig>): String =
            sections.joinToString(",") { "${it.section.name}:${if (it.visible) 1 else 0}" }
    }
}
