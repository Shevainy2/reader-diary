package ru.chitatelsky.dnevnik.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonSyntaxException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.avatar.AvatarStorage
import ru.chitatelsky.dnevnik.data.db.AppDatabase
import ru.chitatelsky.dnevnik.data.db.AuthorEntity
import ru.chitatelsky.dnevnik.data.db.BookAuthorEntity
import ru.chitatelsky.dnevnik.data.db.BookEntity
import ru.chitatelsky.dnevnik.data.db.BookGenreEntity
import ru.chitatelsky.dnevnik.data.db.BookSourceEntity
import ru.chitatelsky.dnevnik.data.db.GenreEntity
import ru.chitatelsky.dnevnik.data.db.MetadataHistoryEntity
import ru.chitatelsky.dnevnik.data.db.NoteEntity
import ru.chitatelsky.dnevnik.data.db.QuoteEntity
import ru.chitatelsky.dnevnik.data.db.ReadingGoalEntity
import ru.chitatelsky.dnevnik.data.db.ReadingProgressEntity
import ru.chitatelsky.dnevnik.data.db.ReadingSessionEntity
import ru.chitatelsky.dnevnik.data.db.ReviewEntity
import ru.chitatelsky.dnevnik.data.db.SeriesEntity
import ru.chitatelsky.dnevnik.data.model.LibraryBook
import ru.chitatelsky.dnevnik.data.model.normalized
import ru.chitatelsky.dnevnik.data.model.normalizedIsbn
import ru.chitatelsky.dnevnik.data.model.normalizedTitle
import ru.chitatelsky.dnevnik.data.prefs.SettingsRepository
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

enum class BackupFailure { INVALID_JSON, UNSUPPORTED_FORMAT, UNSUPPORTED_VERSION, INVALID_DATA, ARCHIVE_CORRUPTED, ARCHIVE_UNSAFE, TOO_LARGE, IO_ERROR }

class BackupException(val failure: BackupFailure, cause: Throwable? = null) : Exception(failure.name, cause)

enum class RestoreMode { MERGE, REPLACE }

data class RestoreReport(
    val addedBooks: Int = 0,
    val skippedDuplicates: Int = 0,
    val notes: Int = 0,
    val quotes: Int = 0,
    val sessions: Int = 0,
    val covers: Int = 0,
)

data class BackupProfile(
    val displayName: String? = null,
    val avatarFile: String? = null,
    val avatarBase64: String? = null,
)

data class BackupEnvelope(
    val format: String? = FORMAT,
    val version: Int? = BACKUP_VERSION,
    val exportedAt: Long? = 0,
    val coverFiles: List<String>? = emptyList(),
    val books: List<BookEntity>? = emptyList(),
    val authors: List<AuthorEntity>? = emptyList(),
    val series: List<SeriesEntity>? = emptyList(),
    val genres: List<GenreEntity>? = emptyList(),
    val bookAuthors: List<BookAuthorEntity>? = emptyList(),
    val bookGenres: List<BookGenreEntity>? = emptyList(),
    val sessions: List<ReadingSessionEntity>? = emptyList(),
    val progress: List<ReadingProgressEntity>? = emptyList(),
    val notes: List<NoteEntity>? = emptyList(),
    val quotes: List<QuoteEntity>? = emptyList(),
    val reviews: List<ReviewEntity>? = emptyList(),
    val goals: List<ReadingGoalEntity>? = emptyList(),
    val sources: List<BookSourceEntity>? = emptyList(),
    val history: List<MetadataHistoryEntity>? = emptyList(),
    val profile: BackupProfile? = null,
) {
    companion object {
        const val FORMAT = "reader-diary-backup"
        // Bump when a backup may contain values or fields that older app versions
        // cannot interpret (for example a new BookFormat or SourceType constant).
        // Older releases check this field before restoring and report UNSUPPORTED_VERSION.
        const val BACKUP_VERSION = 2
        const val MIN_SUPPORTED_VERSION = 1

        fun isSupportedVersion(version: Int?): Boolean =
            version != null && version in MIN_SUPPORTED_VERSION..BACKUP_VERSION
    }
}

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val coverStorage: CoverStorage,
    private val avatarStorage: AvatarStorage,
    private val settingsRepository: SettingsRepository,
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().serializeNulls().create()
    private val compactGson: Gson = Gson()

    suspend fun exportJson(uri: Uri) = withContext(Dispatchers.IO) {
        val envelope = buildEnvelope(includeCoverNames = false).copy(coverFiles = emptyList())
        writeStream(uri) { it.write(gson.toJson(envelope).toByteArray(Charsets.UTF_8)) }
    }

    suspend fun exportCsv(uri: Uri) = withContext(Dispatchers.IO) {
        val rows = db.bookDao().observeAllFull().first().map {
            LibraryBook(it.book, it.authorsText.orEmpty(), it.genresText.orEmpty(), it.seriesName)
        }
        val csv = CsvExporter.export(rows)
        writeStream(uri) { it.write(csv.toByteArray(Charsets.UTF_8)) }
    }

    suspend fun exportZip(uri: Uri) = withContext(Dispatchers.IO) {
        val envelope = buildEnvelope(includeCoverNames = true)
        val bytes = compactGson.toJson(envelope).toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_JSON_BYTES) throw BackupException(BackupFailure.TOO_LARGE)
        writeStream(uri) { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(bytes)
                zip.closeEntry()
                envelope.coverFiles.orEmpty().forEach { name ->
                    val file = coverStorage.resolve(name) ?: return@forEach
                    val coverBytes = file.readBytes()
                    if (coverBytes.size > CoverStorage.MAX_COVER_BYTES) return@forEach
                    zip.putNextEntry(ZipEntry("covers/$name"))
                    zip.write(coverBytes)
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun importJson(uri: Uri, mode: RestoreMode): RestoreReport = withContext(Dispatchers.IO) {
        val bytes = readStream(uri) { it.readLimited(MAX_JSON_BYTES, BackupFailure.TOO_LARGE) }
        val envelope = parseJson(String(bytes, Charsets.UTF_8))
        restore(envelope, emptyMap(), mode)
    }

    suspend fun importZip(uri: Uri, mode: RestoreMode): RestoreReport = withContext(Dispatchers.IO) {
        var envelopeJson: String? = null
        val covers = linkedMapOf<String, ByteArray>()
        try {
            readStream(uri) { input ->
                ZipInputStream(input).use { zip ->
                    var entries = 0
                    var total = 0L
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entries++
                        if (entries > MAX_ZIP_ENTRIES) throw BackupException(BackupFailure.ARCHIVE_UNSAFE)
                        val name = entry.name.replace('\\', '/')
                        if (name.startsWith("/") || name.split('/').any { it == ".." }) {
                            throw BackupException(BackupFailure.ARCHIVE_UNSAFE)
                        }
                        if (entry.isDirectory) continue
                        when {
                            name == "backup.json" -> {
                                val bytes = zip.readLimited(MAX_JSON_BYTES, BackupFailure.TOO_LARGE)
                                total += bytes.size
                                if (total > MAX_TOTAL_UNCOMPRESSED) throw BackupException(BackupFailure.TOO_LARGE)
                                envelopeJson = String(bytes, Charsets.UTF_8)
                            }
                            name.startsWith("covers/") -> {
                                val fileName = name.removePrefix("covers/")
                                if (fileName.isBlank() || File(fileName).name != fileName || fileName.startsWith(".")) {
                                    throw BackupException(BackupFailure.ARCHIVE_UNSAFE)
                                }
                                if (covers.size >= MAX_COVERS) throw BackupException(BackupFailure.TOO_LARGE)
                                val bytes = zip.readLimited(CoverStorage.MAX_COVER_BYTES, BackupFailure.TOO_LARGE)
                                total += bytes.size
                                if (total > MAX_TOTAL_UNCOMPRESSED) throw BackupException(BackupFailure.TOO_LARGE)
                                covers[fileName] = bytes
                            }
                            else -> {
                                // Unknown entries are ignored only after validating their size and name.
                                val bytes = zip.readLimited(32 * 1024 * 1024, BackupFailure.TOO_LARGE)
                                total += bytes.size
                                if (total > MAX_TOTAL_UNCOMPRESSED) throw BackupException(BackupFailure.TOO_LARGE)
                            }
                        }
                    }
                }
            }
        } catch (e: BackupException) {
            throw e
        } catch (e: ZipException) {
            throw BackupException(BackupFailure.ARCHIVE_CORRUPTED, e)
        } catch (e: java.io.IOException) {
            throw BackupException(BackupFailure.IO_ERROR, e)
        }
        val json = envelopeJson ?: throw BackupException(BackupFailure.ARCHIVE_CORRUPTED)
        val envelope = parseJson(json)
        restore(envelope, covers, mode)
    }

    private suspend fun buildEnvelope(includeCoverNames: Boolean): BackupEnvelope {
        val bookDao = db.bookDao()
        val books = bookDao.getAll()
        return BackupEnvelope(
            format = BackupEnvelope.FORMAT,
            version = BackupEnvelope.BACKUP_VERSION,
            exportedAt = System.currentTimeMillis(),
            coverFiles = if (includeCoverNames) books.mapNotNull { it.coverFile }.distinct() else emptyList(),
            books = books,
            authors = db.authorDao().observeAll().first(),
            series = db.seriesDao().observeSummaries().first().map { it.series },
            genres = db.genreDao().observeAll().first(),
            bookAuthors = db.bookAuthorDao().all(),
            bookGenres = db.bookGenreDao().all(),
            sessions = db.readingDao().observeAllSessions().first(),
            progress = db.readingDao().allProgress(),
            notes = db.notesDao().all(),
            quotes = db.quotesDao().all(),
            reviews = db.reviewsDao().all(),
            goals = db.goalsDao().all(),
            sources = db.sourcesDao().all(),
            history = db.historyDao().all(),
            profile = buildProfileBackup(),
        )
    }

    private suspend fun buildProfileBackup(): BackupProfile {
        val settings = settingsRepository.settings.first()
        val avatarBytes = avatarStorage.resolve(settings.avatarFile)?.let { file ->
            runCatching { file.readBytes() }.getOrNull()?.takeIf { it.size <= AvatarStorage.MAX_AVATAR_BYTES }
        }
        return BackupProfile(
            displayName = settings.displayName,
            avatarFile = settings.avatarFile,
            avatarBase64 = avatarBytes?.let { Base64.getEncoder().encodeToString(it) },
        )
    }

    private fun parseJson(json: String): BackupEnvelope {
        return try {
            gson.fromJson(json, BackupEnvelope::class.java) ?: throw BackupException(BackupFailure.INVALID_JSON)
        } catch (e: BackupException) {
            throw e
        } catch (e: JsonSyntaxException) {
            throw BackupException(BackupFailure.INVALID_JSON, e)
        } catch (e: RuntimeException) {
            throw BackupException(BackupFailure.INVALID_JSON, e)
        }
    }

    private suspend fun restore(
        raw: BackupEnvelope,
        coverBytes: Map<String, ByteArray>,
        mode: RestoreMode,
    ): RestoreReport {
        val valid = try {
            validate(raw)
        } catch (e: BackupException) {
            throw e
        } catch (e: RuntimeException) {
            throw BackupException(BackupFailure.INVALID_DATA, e)
        }
        // Save validated images before opening a transaction. Cover names are content hashes,
        // so this cannot overwrite an unrelated existing cover.
        val coverMap = linkedMapOf<String, String>()
        coverBytes.forEach { (name, bytes) ->
            if (name in valid.coverFiles.orEmpty()) {
                coverStorage.saveFromBytes(bytes)?.let { coverMap[name] = it }
            }
        }
        val usedCovers = valid.books.orEmpty().mapNotNull { book -> book.coverFile?.let { coverMap[it] } }.toSet()
        val report = when (mode) {
            RestoreMode.REPLACE -> db.withTransaction {
                clearAllInternal()
                insertReplaced(valid, coverMap)
            }
            RestoreMode.MERGE -> db.withTransaction { mergeIntoLibrary(valid, coverMap) }
        }
        if (mode == RestoreMode.REPLACE) {
            coverStorage.cleanupOrphans(usedCovers)
        }
        restoreProfile(valid.profile, mode)
        return report.copy(covers = usedCovers.size)
    }

    private suspend fun restoreProfile(profile: BackupProfile?, mode: RestoreMode) {
        if (profile == null) return
        val current = settingsRepository.settings.first()
        if (mode == RestoreMode.REPLACE || current.displayName.isBlank()) {
            settingsRepository.setDisplayName(profile.displayName.orEmpty().take(60))
        }
        if (mode == RestoreMode.REPLACE || current.avatarFile.isNullOrBlank()) {
            if (profile.avatarBase64 != null) {
                val bytes = runCatching { Base64.getDecoder().decode(profile.avatarBase64) }.getOrNull()
                    ?.takeIf { it.isNotEmpty() && it.size <= AvatarStorage.MAX_AVATAR_BYTES }
                val saved = bytes?.let { avatarStorage.saveFromBytes(it) }
                if (saved != null) {
                    settingsRepository.setAvatarFile(saved)
                    if (!current.avatarFile.isNullOrBlank() && current.avatarFile != saved) avatarStorage.delete(current.avatarFile)
                }
            } else if (mode == RestoreMode.REPLACE) {
                val old = current.avatarFile
                settingsRepository.setAvatarFile(null)
                if (!old.isNullOrBlank()) avatarStorage.delete(old)
            }
        }
    }

    private suspend fun clearAllInternal() {
        db.bookDao().deleteAll()
        db.authorDao().deleteAll()
        db.genreDao().deleteAll()
        db.seriesDao().deleteAll()
        db.goalsDao().deleteAll()
    }

    private suspend fun insertReplaced(e: BackupEnvelope, coverMap: Map<String, String>): RestoreReport {
        val authors = e.authors.orEmpty()
        val series = e.series.orEmpty()
        val genres = e.genres.orEmpty()
        val books = e.books.orEmpty()
        val sessions = e.sessions.orEmpty()
        val notes = e.notes.orEmpty()
        val quotes = e.quotes.orEmpty()
        val reviews = e.reviews.orEmpty()
        authors.forEach { db.authorDao().insert(it) }
        series.forEach { db.seriesDao().insert(it) }
        genres.forEach { db.genreDao().insert(it) }
        books.forEach { book -> db.bookDao().insert(book.copy(coverFile = book.coverFile?.let { coverMap[it] })) }
        db.bookAuthorDao().insertAll(e.bookAuthors.orEmpty())
        db.bookGenreDao().insertAll(e.bookGenres.orEmpty())
        if (sessions.isNotEmpty()) db.readingDao().insertSessions(sessions)
        if (e.progress.orEmpty().isNotEmpty()) db.readingDao().upsertProgress(e.progress.orEmpty())
        if (notes.isNotEmpty()) db.notesDao().upsertAll(notes)
        if (quotes.isNotEmpty()) db.quotesDao().upsertAll(quotes)
        if (reviews.isNotEmpty()) db.reviewsDao().upsertAll(reviews)
        if (e.goals.orEmpty().isNotEmpty()) db.goalsDao().upsertAll(e.goals.orEmpty())
        if (e.sources.orEmpty().isNotEmpty()) db.sourcesDao().upsertAll(e.sources.orEmpty())
        if (e.history.orEmpty().isNotEmpty()) db.historyDao().insertAll(e.history.orEmpty())
        return RestoreReport(
            addedBooks = books.size,
            notes = notes.size,
            quotes = quotes.size,
            sessions = sessions.size,
        )
    }

    private suspend fun mergeIntoLibrary(e: BackupEnvelope, coverMap: Map<String, String>): RestoreReport {
        val authors = e.authors.orEmpty()
        val series = e.series.orEmpty()
        val genres = e.genres.orEmpty()
        val allBooks = e.books.orEmpty()
        val existing = db.bookDao().getAll()
        val titles = existing.map { it.title.normalizedTitle() }.toMutableSet()
        val isbns = existing.mapNotNull { it.isbn?.normalizedIsbn()?.takeIf(String::isNotBlank) }.toMutableSet()
        val bookAuthors = e.bookAuthors.orEmpty().groupBy { it.bookId }
        val bookGenres = e.bookGenres.orEmpty().groupBy { it.bookId }
        val authorsById = authors.associateBy { it.id }
        val seriesById = series.associateBy { it.id }
        val genresById = genres.associateBy { it.id }
        val newBooks = mutableMapOf<Long, Long>()
        val newSessions = mutableMapOf<Long, Long>()
        val newSeries = mutableMapOf<Long, Long>()
        val newAuthors = mutableMapOf<Long, Long>()
        val newGenres = mutableMapOf<Long, Long>()
        var skipped = 0
        var noteCount = 0
        var quoteCount = 0
        var sessionCount = 0

        allBooks.forEach { old ->
            val titleKey = old.title.normalizedTitle()
            val isbnKey = old.isbn?.normalizedIsbn()?.takeIf(String::isNotBlank)
            if (titleKey in titles || (isbnKey != null && isbnKey in isbns)) {
                skipped++
                return@forEach
            }
            val newSeriesId = old.seriesId?.let { oldSeriesId ->
                newSeries.getOrPut(oldSeriesId) {
                    val source = seriesById[oldSeriesId] ?: return@getOrPut 0L
                    val normalized = source.normalizedName.ifBlank { source.name.normalized() }
                    db.seriesDao().getByNormalizedName(normalized)?.id
                        ?: db.seriesDao().insert(source.copy(id = 0, normalizedName = normalized).let {
                            if (it.id == 0L) it.copy(id = it.id) else it
                        })
                }.takeIf { it > 0 }
            }
            val newBookId = db.bookDao().insert(
                old.copy(
                    id = 0,
                    seriesId = newSeriesId,
                    coverFile = old.coverFile?.let { coverMap[it] },
                )
            )
            newBooks[old.id] = newBookId
            titles += titleKey
            if (isbnKey != null) isbns += isbnKey

            val authorLinks = mutableListOf<BookAuthorEntity>()
            bookAuthors[old.id].orEmpty().forEach { join ->
                val source = authorsById[join.authorId] ?: return@forEach
                val normalized = source.normalizedName.ifBlank { source.name.normalized() }
                val authorId = newAuthors.getOrPut(source.id) {
                    db.authorDao().getByNormalizedName(normalized)?.id
                        ?: db.authorDao().insert(source.copy(id = 0, normalizedName = normalized))
                }
                if (authorId > 0) authorLinks += BookAuthorEntity(newBookId, authorId)
            }
            if (authorLinks.isNotEmpty()) db.bookAuthorDao().insertAll(authorLinks)

            val genreLinks = mutableListOf<BookGenreEntity>()
            bookGenres[old.id].orEmpty().forEach { join ->
                val source = genresById[join.genreId] ?: return@forEach
                val normalized = source.normalizedName.ifBlank { source.name.normalized() }
                val genreId = newGenres.getOrPut(source.id) {
                    db.genreDao().getByNormalizedName(normalized)?.id
                        ?: db.genreDao().insert(source.copy(id = 0, normalizedName = normalized))
                }
                if (genreId > 0) genreLinks += BookGenreEntity(newBookId, genreId)
            }
            if (genreLinks.isNotEmpty()) db.bookGenreDao().insertAll(genreLinks)
        }

        e.sessions.orEmpty().forEach { session ->
            val bookId = newBooks[session.bookId] ?: return@forEach
            val id = db.readingDao().insertSession(session.copy(id = 0, bookId = bookId))
            newSessions[session.id] = id
            sessionCount++
        }
        e.progress.orEmpty().forEach { progress ->
            val bookId = newBooks[progress.bookId] ?: return@forEach
            db.readingDao().insertProgress(
                progress.copy(id = 0, bookId = bookId, sessionId = progress.sessionId?.let { newSessions[it] })
            )
        }
        e.notes.orEmpty().forEach { note ->
            val bookId = newBooks[note.bookId] ?: return@forEach
            db.notesDao().insert(note.copy(id = 0, bookId = bookId))
            noteCount++
        }
        e.quotes.orEmpty().forEach { quote ->
            val bookId = newBooks[quote.bookId] ?: return@forEach
            db.quotesDao().insert(quote.copy(id = 0, bookId = bookId))
            quoteCount++
        }
        e.reviews.orEmpty().forEach { review ->
            val bookId = newBooks[review.bookId] ?: return@forEach
            db.reviewsDao().insert(review.copy(id = 0, bookId = bookId))
        }
        e.goals.orEmpty().forEach { goal ->
            if (db.goalsDao().get(goal.year) == null) db.goalsDao().upsert(goal)
        }
        e.sources.orEmpty().forEach { source ->
            val bookId = newBooks[source.bookId] ?: return@forEach
            db.sourcesDao().insert(source.copy(id = 0, bookId = bookId))
        }
        val histories = e.history.orEmpty().mapNotNull { history ->
            newBooks[history.bookId]?.let { history.copy(id = 0, bookId = it) }
        }
        if (histories.isNotEmpty()) db.historyDao().insertAll(histories)
        return RestoreReport(
            addedBooks = newBooks.size,
            skippedDuplicates = skipped,
            notes = noteCount,
            quotes = quoteCount,
            sessions = sessionCount,
        )
    }

    private fun validate(raw: BackupEnvelope): BackupEnvelope {
        if (raw.format != BackupEnvelope.FORMAT) throw BackupException(BackupFailure.UNSUPPORTED_FORMAT)
        val version = raw.version ?: 0
        if (!BackupEnvelope.isSupportedVersion(version)) throw BackupException(BackupFailure.UNSUPPORTED_VERSION)
        val books = raw.books.orEmpty()
        val authors = raw.authors.orEmpty()
        val series = raw.series.orEmpty()
        val genres = raw.genres.orEmpty()
        val bookAuthors = raw.bookAuthors.orEmpty()
        val bookGenres = raw.bookGenres.orEmpty()
        val sessions = raw.sessions.orEmpty()
        val progress = raw.progress.orEmpty()
        val notes = raw.notes.orEmpty()
        val quotes = raw.quotes.orEmpty()
        val reviews = raw.reviews.orEmpty()
        val goals = raw.goals.orEmpty()
        val sources = raw.sources.orEmpty()
        val history = raw.history.orEmpty()
        fun check(condition: Boolean) { if (!condition) throw BackupException(BackupFailure.INVALID_DATA) }
        check(books.size <= 200_000 && notes.size <= 1_000_000 && quotes.size <= 1_000_000)
        val bookIds = books.map { it.id }
        check(bookIds.all { it > 0 } && bookIds.distinct().size == bookIds.size)
        check(books.all { it.title.isNotBlank() && it.title.length <= 300 && (it.rating == null || it.rating in 1..5) })
        // Gson leaves an unknown or missing enum value as null in these non-null fields.
        // Reject such a copy as invalid data instead of failing later in a Room insert.
        check(books.all { runCatching { it.format.name.isNotBlank() && it.status.name.isNotBlank() }.getOrDefault(false) })
        check(sessions.all { runCatching { it.kind.name.isNotBlank() }.getOrDefault(false) })
        check(sources.all { runCatching { it.sourceType.name.isNotBlank() }.getOrDefault(false) })
        check(history.all { runCatching { it.sourceType.name.isNotBlank() }.getOrDefault(false) })
        val authorIds = authors.map { it.id }
        val seriesIds = series.map { it.id }
        val genreIds = genres.map { it.id }
        check(authorIds.all { it > 0 } && authorIds.distinct().size == authorIds.size)
        check(seriesIds.all { it > 0 } && seriesIds.distinct().size == seriesIds.size)
        check(genreIds.all { it > 0 } && genreIds.distinct().size == genreIds.size)
        val bookIdSet = bookIds.toSet()
        val authorIdSet = authorIds.toSet()
        val genreIdSet = genreIds.toSet()
        val seriesIdSet = seriesIds.toSet()
        check(books.all { it.seriesId == null || it.seriesId in seriesIdSet })
        check(bookAuthors.all { it.bookId in bookIdSet && it.authorId in authorIdSet })
        check(bookGenres.all { it.bookId in bookIdSet && it.genreId in genreIdSet })
        val sessionIds = sessions.map { it.id }
        check(sessionIds.all { it > 0 } && sessionIds.distinct().size == sessionIds.size)
        check(sessions.all { it.bookId in bookIdSet && it.pagesRead >= 0 })
        val sessionIdSet = sessionIds.toSet()
        check(progress.all { it.bookId in bookIdSet && it.page >= 0 && (it.totalPages == null || it.totalPages > 0) && (it.sessionId == null || it.sessionId in sessionIdSet) })
        check(notes.all { it.bookId in bookIdSet && it.text.isNotBlank() })
        check(quotes.all { it.bookId in bookIdSet && it.text.isNotBlank() })
        check(reviews.all { it.bookId in bookIdSet && (it.rating == null || it.rating in 1..5) })
        check(goals.all { it.year in 1900..2200 && (it.targetBooks == null || it.targetBooks > 0) && (it.targetPages == null || it.targetPages > 0) })
        check(sources.all { it.bookId in bookIdSet })
        check(history.all { it.bookId in bookIdSet })
        val coverFiles = raw.coverFiles.orEmpty()
        check(coverFiles.all { it.isNotBlank() && File(it).name == it && !it.startsWith(".") })
        check(raw.exportedAt == null || raw.exportedAt >= 0)
        raw.profile?.let { profile ->
            check((profile.displayName?.length ?: 0) <= 60)
            val encoded = profile.avatarBase64
            if (encoded != null) {
                check(encoded.length <= (AvatarStorage.MAX_AVATAR_BYTES * 4 / 3) + 16)
                val bytes = try { Base64.getDecoder().decode(encoded) } catch (e: IllegalArgumentException) {
                    throw BackupException(BackupFailure.INVALID_DATA, e)
                }
                check(bytes.isNotEmpty() && bytes.size <= AvatarStorage.MAX_AVATAR_BYTES)
            }
        }
        return raw.copy(
            version = version,
            exportedAt = raw.exportedAt ?: 0,
            coverFiles = coverFiles,
            books = books, authors = authors, series = series, genres = genres,
            bookAuthors = bookAuthors, bookGenres = bookGenres, sessions = sessions,
            progress = progress, notes = notes, quotes = quotes, reviews = reviews,
            goals = goals, sources = sources, history = history,
            profile = raw.profile,
        )
    }

    private suspend fun writeStream(uri: Uri, block: (OutputStream) -> Unit) {
        try {
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw BackupException(BackupFailure.IO_ERROR)
            output.use(block)
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupException(BackupFailure.IO_ERROR, e)
        }
    }

    private suspend fun <T> readStream(uri: Uri, block: (InputStream) -> T): T {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: throw BackupException(BackupFailure.IO_ERROR)
            input.use(block)
        } catch (e: BackupException) {
            throw e
        } catch (e: ZipException) {
            throw BackupException(BackupFailure.ARCHIVE_CORRUPTED, e)
        } catch (e: Exception) {
            throw BackupException(BackupFailure.IO_ERROR, e)
        }
    }

    private fun InputStream.readLimited(maxBytes: Int, failure: BackupFailure): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) throw BackupException(failure)
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        const val MAX_JSON_BYTES = 96 * 1024 * 1024
        const val MAX_TOTAL_UNCOMPRESSED = 256L * 1024 * 1024
        const val MAX_ZIP_ENTRIES = 1000
        const val MAX_COVERS = 600
    }
}
