package ru.chitatelsky.dnevnik.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import ru.chitatelsky.dnevnik.data.model.AppLanguage
import ru.chitatelsky.dnevnik.data.model.HomeBackground
import ru.chitatelsky.dnevnik.data.model.HomeBackgroundMode
import ru.chitatelsky.dnevnik.data.model.LibraryViewMode
import ru.chitatelsky.dnevnik.data.model.SourceType
import ru.chitatelsky.dnevnik.data.model.ThemeMode
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.readerSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "reader_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val sourcePriority: List<SourceType> = SettingsRepository.DEFAULT_SOURCES,
    val enabledSources: Set<SourceType> = SettingsRepository.DEFAULT_SOURCES.toSet(),
    val includeRereadsInStats: Boolean = false,
    val firstRunDone: Boolean = false,
    val displayName: String = "",
    val lastSeenVersionCode: Int = 0,
    val avatarFile: String? = null,
    val cloudFolderUri: String? = null,
    val homeBackgroundMode: HomeBackgroundMode = HomeBackgroundMode.AUTO,
    val homeBackground: HomeBackground = HomeBackground.EVERYDAY,
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val language = stringPreferencesKey("language")
        val viewMode = stringPreferencesKey("view_mode")
        val sourcePriority = stringPreferencesKey("source_priority")
        val enabledSources = stringPreferencesKey("enabled_sources")
        val sourcesV2Migrated = booleanPreferencesKey("sources_v2_migrated")
        val sourcesV3Migrated = booleanPreferencesKey("sources_v3_migrated")
        val includeRereads = booleanPreferencesKey("include_rereads")
        val firstRunDone = booleanPreferencesKey("first_run_done")
        val displayName = stringPreferencesKey("display_name")
        val lastSeenVersionCode = intPreferencesKey("last_seen_version_code")
        val avatarFile = stringPreferencesKey("avatar_file")
        val cloudFolderUri = stringPreferencesKey("cloud_folder_uri")
        val homeBackgroundMode = stringPreferencesKey("home_background_mode")
        val homeBackground = stringPreferencesKey("home_background")
    }

    private val safeData: Flow<Preferences> = context.readerSettingsStore.data.catch { error ->
        if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
        else throw error
    }

    val settings: Flow<AppSettings> = safeData.map { p ->
        val defaultPriority = DEFAULT_SOURCES
        val migrated = p[Keys.sourcesV2Migrated] ?: false
        val migratedV3 = p[Keys.sourcesV3Migrated] ?: false
        val storedPriority = p[Keys.sourcePriority]
            ?.split(',')
            ?.mapNotNull { runCatching { SourceType.valueOf(it) }.getOrNull() }
            ?.filter { it in defaultPriority }
            .orEmpty()
        val priority = (storedPriority + defaultPriority).distinct()
        val storedEnabled = p[Keys.enabledSources]
            ?.split(',')
            ?.mapNotNull { runCatching { SourceType.valueOf(it) }.getOrNull() }
            ?.filter { it in defaultPriority }
            ?.toSet()
        val enabled = when {
            storedEnabled == null -> defaultPriority.toSet()
            // Existing installs had only three sources saved. Add the new catalogs once;
            // after any explicit source toggle the stored set is respected verbatim.
            !migrated -> storedEnabled + NEW_SOURCES + NEW_SOURCES_V3
            !migratedV3 -> storedEnabled + NEW_SOURCES_V3
            else -> storedEnabled
        }
        AppSettings(
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            language = p[Keys.language]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.SYSTEM,
            viewMode = p[Keys.viewMode]?.let { runCatching { LibraryViewMode.valueOf(it) }.getOrNull() } ?: LibraryViewMode.GRID,
            sourcePriority = priority,
            enabledSources = enabled,
            includeRereadsInStats = p[Keys.includeRereads] ?: false,
            firstRunDone = p[Keys.firstRunDone] ?: false,
            displayName = p[Keys.displayName].orEmpty().take(60),
            lastSeenVersionCode = p[Keys.lastSeenVersionCode] ?: 0,
            avatarFile = p[Keys.avatarFile]?.takeIf { it.isNotBlank() },
            cloudFolderUri = p[Keys.cloudFolderUri]?.takeIf { it.isNotBlank() },
            homeBackgroundMode = p[Keys.homeBackgroundMode]?.let { runCatching { HomeBackgroundMode.valueOf(it) }.getOrNull() } ?: HomeBackgroundMode.AUTO,
            homeBackground = p[Keys.homeBackground]?.let { runCatching { HomeBackground.valueOf(it) }.getOrNull() } ?: HomeBackground.EVERYDAY,
        )
    }

    suspend fun setTheme(mode: ThemeMode) = context.readerSettingsStore.edit { it[Keys.theme] = mode.name }
    suspend fun setLanguage(language: AppLanguage) = context.readerSettingsStore.edit { it[Keys.language] = language.name }
    suspend fun setViewMode(mode: LibraryViewMode) = context.readerSettingsStore.edit { it[Keys.viewMode] = mode.name }
    suspend fun setIncludeRereads(enabled: Boolean) = context.readerSettingsStore.edit { it[Keys.includeRereads] = enabled }
    suspend fun setFirstRunDone(done: Boolean = true) = context.readerSettingsStore.edit { it[Keys.firstRunDone] = done }
    suspend fun setDisplayName(name: String) = context.readerSettingsStore.edit { it[Keys.displayName] = name.trim().take(60) }
    suspend fun setLastSeenVersionCode(code: Int) = context.readerSettingsStore.edit { it[Keys.lastSeenVersionCode] = code }
    suspend fun setAvatarFile(fileName: String?) = context.readerSettingsStore.edit { prefs ->
        if (fileName == null) prefs.remove(Keys.avatarFile) else prefs[Keys.avatarFile] = fileName
    }
    suspend fun setCloudFolderUri(uri: String?) = context.readerSettingsStore.edit { prefs ->
        if (uri.isNullOrBlank()) prefs.remove(Keys.cloudFolderUri) else prefs[Keys.cloudFolderUri] = uri
    }
    suspend fun setHomeBackgroundAuto() = context.readerSettingsStore.edit { it[Keys.homeBackgroundMode] = HomeBackgroundMode.AUTO.name }
    suspend fun setHomeBackground(background: HomeBackground) = context.readerSettingsStore.edit {
        it[Keys.homeBackgroundMode] = HomeBackgroundMode.FIXED.name
        it[Keys.homeBackground] = background.name
    }

    suspend fun setSourcePriority(priority: List<SourceType>) = context.readerSettingsStore.edit {
        it[Keys.sourcePriority] = priority.distinct().joinToString(",") { source -> source.name }
    }

    suspend fun setSourceEnabled(source: SourceType, enabled: Boolean) = context.readerSettingsStore.edit { prefs ->
        val stored = prefs[Keys.enabledSources]?.split(',')?.mapNotNull {
            runCatching { SourceType.valueOf(it) }.getOrNull()
        }?.filter { it in DEFAULT_SOURCES }?.toSet()
        val current = (when {
            stored == null -> DEFAULT_SOURCES
            prefs[Keys.sourcesV2Migrated] != true -> stored + NEW_SOURCES + NEW_SOURCES_V3
            prefs[Keys.sourcesV3Migrated] != true -> stored + NEW_SOURCES_V3
            else -> stored
        }).toMutableSet()
        if (enabled) current.add(source) else current.remove(source)
        prefs[Keys.enabledSources] = current.joinToString(",") { it.name }
        prefs[Keys.sourcesV2Migrated] = true
        prefs[Keys.sourcesV3Migrated] = true
    }

    companion object {
        val NEW_SOURCES = setOf(SourceType.LITMIR, SourceType.LITNET, SourceType.ROYALLIB, SourceType.FLIBUSTA)
        val NEW_SOURCES_V3 = setOf(SourceType.FANTASY_WORLDS)
        val DEFAULT_SOURCES = listOf(
            SourceType.FB2, SourceType.AUTHOR_TODAY, SourceType.SEARCHFLOOR,
            SourceType.LITMIR, SourceType.LITNET, SourceType.ROYALLIB, SourceType.FLIBUSTA, SourceType.FANTASY_WORLDS,
        )
    }
}
