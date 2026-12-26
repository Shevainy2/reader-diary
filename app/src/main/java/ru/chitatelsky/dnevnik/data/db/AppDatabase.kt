package ru.chitatelsky.dnevnik.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        AuthorEntity::class,
        BookAuthorEntity::class,
        SeriesEntity::class,
        GenreEntity::class,
        BookGenreEntity::class,
        ReadingSessionEntity::class,
        ReadingProgressEntity::class,
        NoteEntity::class,
        QuoteEntity::class,
        ReviewEntity::class,
        ReadingGoalEntity::class,
        BookSourceEntity::class,
        MetadataHistoryEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun authorDao(): AuthorDao
    abstract fun genreDao(): GenreDao
    abstract fun seriesDao(): SeriesDao
    abstract fun bookAuthorDao(): BookAuthorDao
    abstract fun bookGenreDao(): BookGenreDao
    abstract fun readingDao(): ReadingDao
    abstract fun notesDao(): NotesDao
    abstract fun quotesDao(): QuotesDao
    abstract fun reviewsDao(): ReviewsDao
    abstract fun goalsDao(): GoalsDao
    abstract fun sourcesDao(): SourcesDao
    abstract fun historyDao(): HistoryDao

    companion object {
        /**
         * Schema history starts at version 2. The migration is kept as an executable
         * example and is exercised by the instrumentation migration test.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
