package com.sfary.namaa.data.db

import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Dates are stored as epoch days (timezone-free); wall-clock date-times as ISO-8601 text
 * (floating local time, so reminders keep their clock time when the time zone changes).
 */
class Converters {
    @TypeConverter fun dateToLong(d: LocalDate?): Long? = d?.toEpochDay()
    @TypeConverter fun longToDate(v: Long?): LocalDate? = v?.let(LocalDate::ofEpochDay)
    @TypeConverter fun dateTimeToString(d: LocalDateTime?): String? = d?.toString()
    @TypeConverter fun stringToDateTime(v: String?): LocalDateTime? = v?.let(LocalDateTime::parse)
}
