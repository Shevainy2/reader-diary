package ru.chitatelsky.dnevnik.ui.viewmodels

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.BuildConfig
import ru.chitatelsky.dnevnik.data.avatar.AvatarStorage
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.model.AppLanguage
import ru.chitatelsky.dnevnik.data.model.HomeBackground
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.LibraryFilter
import ru.chitatelsky.dnevnik.data.model.LibraryViewMode
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SortMode
import ru.chitatelsky.dnevnik.data.model.ThemeMode
import ru.chitatelsky.dnevnik.data.prefs.AppSettings
import ru.chitatelsky.dnevnik.data.prefs.SettingsRepository
import ru.chitatelsky.dnevnik.data.repository.BookRepository
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val repository: BookRepository,
    private val coverStorage: CoverStorage,
    private val avatarStorage: AvatarStorage,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    private val _whatsNewVersion = MutableStateFlow<String?>(null)
    val whatsNewVersion: StateFlow<String?> = _whatsNewVersion
    private val _avatarMessage = MutableStateFlow<String?>(null)
    val avatarMessage: StateFlow<String?> = _avatarMessage

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            val language = settingsRepository.settings.first().language
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            val wanted = if (language == AppLanguage.SYSTEM) "" else language.tag
            if (current != wanted) applyLanguage(language)
        }
        viewModelScope.launch {
            val stored = settingsRepository.settings.first().lastSeenVersionCode
            if (stored != BuildConfig.VERSION_CODE) _whatsNewVersion.value = BuildConfig.VERSION_NAME
        }
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setTheme(mode) }
    fun setHomeBackgroundAuto() = viewModelScope.launch { settingsRepository.setHomeBackgroundAuto() }
    fun setHomeBackground(background: HomeBackground) = viewModelScope.launch { settingsRepository.setHomeBackground(background) }
    fun setLanguage(language: AppLanguage) = viewModelScope.launch {
        settingsRepository.setLanguage(language)
        applyLanguage(language)
    }
    fun markWhatsNewSeen() {
        _whatsNewVersion.value = null
        viewModelScope.launch { settingsRepository.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
    }
    fun setAvatar(uri: Uri) = viewModelScope.launch {
        _avatarMessage.value = null
        val previous = settingsRepository.settings.first().avatarFile
        val saved = avatarStorage.saveFromUri(uri)
        if (saved == null) {
            _avatarMessage.value = "Не удалось изменить аватар. Выберите изображение JPG, PNG, WebP или GIF до 8 МБ."
            return@launch
        }
        settingsRepository.setAvatarFile(saved)
        if (!previous.isNullOrBlank() && previous != saved) avatarStorage.delete(previous)
    }
    fun removeAvatar() = viewModelScope.launch {
        val previous = settingsRepository.settings.first().avatarFile
        settingsRepository.setAvatarFile(null)
        avatarStorage.delete(previous)
    }
    fun consumeAvatarMessage() { _avatarMessage.value = null }
    fun setIncludeRereads(enabled: Boolean) = viewModelScope.launch { settingsRepository.setIncludeRereads(enabled) }
    fun setViewMode(mode: LibraryViewMode) = viewModelScope.launch { settingsRepository.setViewMode(mode) }
    fun setSourcePriority(priority: List<ru.chitatelsky.dnevnik.data.model.SourceType>) = viewModelScope.launch { settingsRepository.setSourcePriority(priority) }
    fun setSourceEnabled(source: ru.chitatelsky.dnevnik.data.model.SourceType, enabled: Boolean) = viewModelScope.launch { settingsRepository.setSourceEnabled(source, enabled) }
    fun setDisplayName(name: String) = viewModelScope.launch { settingsRepository.setDisplayName(name) }
    fun clearCache() = viewModelScope.launch {
        coverStorage.clearCache()
        context.imageLoader.memoryCache?.clear()
        context.imageLoader.diskCache?.clear()
    }
    fun setFirstRunDone(done: Boolean) = viewModelScope.launch { settingsRepository.setFirstRunDone(done) }
    fun clearLibrary(onDone: () -> Unit = {}) = viewModelScope.launch {
        runCatching { repository.clearLibrary() }
        settingsRepository.setFirstRunDone(true)
        onDone()
    }

    private fun applyLanguage(language: AppLanguage) {
        val locales = if (language == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList()
        else LocaleListCompat.forLanguageTags(language.tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }
}

data class HomeUiState(
    val loading: Boolean = true,
    val total: Int = 0,
    val read: Int = 0,
    val reading: Int = 0,
    val want: Int = 0,
    val postponed: Int = 0,
    val unfinished: Int = 0,
    val currentlyReading: List<LibraryBook> = emptyList(),
    val recent: List<LibraryBook> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: BookRepository,
) : ViewModel() {
    val state: StateFlow<HomeUiState> = repository.observeAllFull().map { books ->
        HomeUiState(
            loading = false,
            total = books.size,
            read = books.count { it.book.status == ReadingStatus.READ },
            reading = books.count { it.book.status == ReadingStatus.READING },
            want = books.count { it.book.status == ReadingStatus.WANT },
            postponed = books.count { it.book.status == ReadingStatus.POSTPONED },
            unfinished = books.count { it.book.status == ReadingStatus.UNFINISHED },
            currentlyReading = books.filter { it.book.status == ReadingStatus.READING }.sortedByDescending { it.book.updatedAt },
            recent = books.sortedByDescending { it.book.addedAt }.take(10),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}

data class LibraryFacets(
    val authors: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val series: List<String> = emptyList(),
    val publicationYears: List<Int> = emptyList(),
    val readingYears: List<Int> = emptyList(),
    val statusCounts: Map<ReadingStatus, Int> = emptyMap(),
    val favoriteCount: Int = 0,
    val total: Int = 0,
)

data class LibraryUiState(
    val books: List<LibraryBook> = emptyList(),
    val filter: LibraryFilter = LibraryFilter(),
    val sort: SortMode = SortMode.ADDED,
    val facets: LibraryFacets = LibraryFacets(),
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val hasMore: Boolean = false,
    val loading: Boolean = true,
    val query: String = "",
)

private data class LibraryControls(
    val filter: LibraryFilter,
    val sort: SortMode,
    val limit: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: BookRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(LibraryFilter())
    private val sort = MutableStateFlow(SortMode.ADDED)
    private val limit = MutableStateFlow(PAGE_SIZE)
    private val allBooks = repository.observeAllFull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val effectiveFilter = combine(filter, query) { f, q -> f.copy(query = q) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryFilter())
    private val controls = combine(effectiveFilter, sort, limit) { f, s, l -> LibraryControls(f, s, l) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryControls(LibraryFilter(), SortMode.ADDED, PAGE_SIZE))
    private val pageBooks = controls.flatMapLatest { c -> repository.observeLibrary(c.filter, c.sort, c.limit) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val facets = combine(allBooks, controls) { books, c -> books to buildFacets(books) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList<LibraryBook>() to LibraryFacets())

    val state: StateFlow<LibraryUiState> = combine(
        facets, pageBooks, controls, settingsRepository.settings
    ) { (all, facetData), page, ctrl, settings ->
        LibraryUiState(
            books = page,
            filter = ctrl.filter,
            sort = ctrl.sort,
            facets = facetData,
            viewMode = settings.viewMode,
            hasMore = page.size >= ctrl.limit && ctrl.limit < all.size,
            loading = false,
            query = ctrl.filter.query,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setQuery(value: String) {
        query.value = value.take(200)
        limit.value = PAGE_SIZE
    }

    fun setStatusFilter(status: ReadingStatus?) {
        filter.value = filter.value.copy(statuses = status?.let { setOf(it) } ?: emptySet(), favoriteOnly = false)
        limit.value = PAGE_SIZE
    }

    /** Navigation target from a Home summary tile: show only that status with no other filters. */
    fun showStatus(status: ReadingStatus?) {
        query.value = ""
        filter.value = LibraryFilter(statuses = status?.let { setOf(it) } ?: emptySet())
        limit.value = PAGE_SIZE
    }

    /** Profile shortcut: show all favourites, clearing previous filters and sorting. */
    fun showFavorites() {
        query.value = ""
        filter.value = LibraryFilter(favoriteOnly = true)
        sort.value = SortMode.ADDED
        limit.value = PAGE_SIZE
    }

    fun applyFilter(value: LibraryFilter) {
        filter.value = value.copy(query = query.value)
        limit.value = PAGE_SIZE
    }

    fun clearFilters() {
        val currentQuery = query.value
        filter.value = LibraryFilter(query = currentQuery)
        sort.value = SortMode.ADDED
        limit.value = PAGE_SIZE
    }

    fun setSort(value: SortMode) {
        sort.value = value
        limit.value = PAGE_SIZE
    }

    fun setViewMode(mode: LibraryViewMode) = viewModelScope.launch { settingsRepository.setViewMode(mode) }

    fun loadMore() {
        if (pageBooks.value.size >= limit.value && limit.value < allBooks.value.size + PAGE_SIZE) {
            limit.value += PAGE_SIZE
        }
    }

    private fun buildFacets(books: List<LibraryBook>): LibraryFacets {
        val zone = ZoneId.systemDefault()
        val readingYears = books.mapNotNull { lb -> lb.book.finishedAt?.let { Instant.ofEpochMilli(it).atZone(zone).year } }
        return LibraryFacets(
            authors = books.flatMap { it.authors }.filter { it.isNotBlank() }.distinct().sorted(),
            genres = books.flatMap { it.genres }.filter { it.isNotBlank() }.distinct().sorted(),
            series = books.mapNotNull { it.seriesName }.filter { it.isNotBlank() }.distinct().sorted(),
            publicationYears = books.mapNotNull { it.book.publicationYear }.distinct().sortedDescending(),
            readingYears = readingYears.distinct().sortedDescending(),
            statusCounts = ReadingStatus.entries.associateWith { status -> books.count { it.book.status == status } },
            favoriteCount = books.count { it.book.favorite },
            total = books.size,
        )
    }

    companion object { const val PAGE_SIZE = 36 }
}
