package ru.chitatelsky.dnevnik.data.db

import androidx.room.TypeConverter
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ReadingKind
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SourceType

class Converters {
    @TypeConverter fun statusToString(v: ReadingStatus): String = v.name
    @TypeConverter fun stringToStatus(v: String): ReadingStatus = ReadingStatus.valueOf(v)

    @TypeConverter fun formatToString(v: BookFormat): String = v.name
    @TypeConverter fun stringToFormat(v: String): BookFormat = BookFormat.valueOf(v)

    @TypeConverter fun kindToString(v: ReadingKind): String = v.name
    @TypeConverter fun stringToKind(v: String): ReadingKind = ReadingKind.valueOf(v)

    @TypeConverter fun sourceToString(v: SourceType): String = v.name
    @TypeConverter fun stringToSource(v: String): SourceType = SourceType.valueOf(v)
}
