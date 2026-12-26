package ru.chitatelsky.dnevnik.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.data.db.BookSourceEntity
import ru.chitatelsky.dnevnik.data.db.MetadataHistoryEntity
import ru.chitatelsky.dnevnik.data.db.NoteEntity
import ru.chitatelsky.dnevnik.data.db.QuoteEntity
import ru.chitatelsky.dnevnik.data.db.ReadingProgressEntity
import ru.chitatelsky.dnevnik.data.db.ReadingSessionEntity
import ru.chitatelsky.dnevnik.data.db.ReviewEntity
import ru.chitatelsky.dnevnik.data.importer.toDraft
import ru.chitatelsky.dnevnik.data.model.BookWithDetails
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.repository.BookRepository
import javax.inject.Inject

data class BookDetailUiState(
    val loading: Boolean = true,
    val details: BookWithDetails? = null,
    val notes: List<NoteEntity> = emptyList(),
    val quotes: List<QuoteEntity> = emptyList(),
    val reviews: List<ReviewEntity> = emptyList(),
    val sessions: List<ReadingSessionEntity> = emptyList(),
    val progress: List<ReadingProgressEntity> = emptyList(),
    val sources: List<BookSourceEntity> = emptyList(),
    val history: List<MetadataHistoryEntity> = emptyList(),
) {
    val latestReview: ReviewEntity? get() = reviews.firstOrNull()
}

private data class DetailRelatedA(
    val notes: List<NoteEntity>, val quotes: List<QuoteEntity>,
    val reviews: List<ReviewEntity>, val sessions: List<ReadingSessionEntity>,
)

private data class DetailRelatedB(
    val progress: List<ReadingProgressEntity>, val sources: List<BookSourceEntity>,
    val history: List<MetadataHistoryEntity>,
)

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    val bookId: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages = _messages.asSharedFlow()
    private val _finishPrompt = MutableStateFlow(false)
    val finishPrompt: StateFlow<Boolean> = _finishPrompt
    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted

    private val relatedA = combine(
        repository.observeNotes(bookId), repository.observeQuotes(bookId),
        repository.observeReviews(bookId), repository.observeSessions(bookId),
    ) { n, q, r, s -> DetailRelatedA(n, q, r, s) }
    private val relatedB = combine(
        repository.observeProgress(bookId), repository.observeSources(bookId),
        repository.observeHistory(bookId),
    ) { p, s, h -> DetailRelatedB(p, s, h) }

    val state: StateFlow<BookDetailUiState> = combine(
        repository.observeBook(bookId), relatedA, relatedB
    ) { details, a, b ->
        BookDetailUiState(
            loading = false,
            details = details,
            notes = a.notes, quotes = a.quotes, reviews = a.reviews, sessions = a.sessions,
            progress = b.progress, sources = b.sources, history = b.history,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookDetailUiState())

    fun changeStatus(status: ReadingStatus) = viewModelScope.launch {
        runCatching { repository.setStatus(bookId, status) }
            .onSuccess { if (status == ReadingStatus.READ) _finishPrompt.value = true }
            .onFailure { _messages.tryEmit("Не удалось изменить статус") }
    }

    fun updateProgress(page: Int, totalPages: Int?) = viewModelScope.launch {
        runCatching { repository.updateProgress(bookId, page, totalPages) }
            .onSuccess { completed ->
                if (completed) _finishPrompt.value = true
                else _messages.tryEmit("Прогресс сохранён")
            }
            .onFailure { _messages.tryEmit(it.message ?: "Проверьте номер страницы") }
    }

    fun finishBook(rating: Int?, review: String) = viewModelScope.launch {
        runCatching { repository.finishBook(bookId, rating, review) }
            .onSuccess {
                _finishPrompt.value = false
                _messages.tryEmit("Книга отмечена прочитанной")
            }
            .onFailure { _messages.tryEmit("Не удалось завершить чтение") }
    }

    fun dismissFinishPrompt() { _finishPrompt.value = false }

    fun startReread() = viewModelScope.launch {
        runCatching { repository.startReread(bookId) }
            .onSuccess { _messages.tryEmit("Начато повторное чтение. История сохранена") }
    }

    fun updateRating(rating: Int?) = viewModelScope.launch {
        runCatching { repository.updateRating(bookId, rating?.takeIf { it in 1..5 }) }
    }

    fun toggleFavorite() = viewModelScope.launch {
        val details = state.value.details ?: return@launch
        repository.saveDraft(details.toDraft().copy(favorite = !details.book.favorite), manualEdit = false)
    }

    fun deleteBook() = viewModelScope.launch {
        runCatching { repository.deleteBook(bookId) }
            .onSuccess { _deleted.value = true }
            .onFailure { _messages.tryEmit("Не удалось удалить книгу") }
    }
}
