package com.cloudreel.mobile.ui.streamer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

enum class DateFilter(val label: String) {
    ALL("Any time"), TODAY("Today"), THIS_WEEK("This week"), THIS_MONTH("This month")
}

enum class UploadFilter(val label: String) {
    ALL("Uploaded or not"), NOT_UPLOADED("Not uploaded"), UPLOADED("Uploaded")
}

enum class ClipSort(val label: String) {
    NEWEST("Newest"), OLDEST("Oldest"), LARGEST("Largest"), LONGEST("Longest")
}

/** The Recordings list's filters; the defaults show every clip, newest first. */
data class ClipFilters(
    val date: DateFilter = DateFilter.ALL,
    val upload: UploadFilter = UploadFilter.ALL,
    val sort: ClipSort = ClipSort.NEWEST
) {
    /** True when a filter hides clips; the sort order alone hides nothing. */
    val isNarrowing: Boolean get() = date != DateFilter.ALL || upload != UploadFilter.ALL
}

/**
 * The clips [filters] lets through, in its order. A clip counts by when its recording started ([durations] gives the
 * length, so the start is the end time minus that); a clip whose length isn't known yet counts by when it ended.
 */
fun filterClips(
    items: List<RecordingItem>,
    durations: Map<String, Long>,
    filters: ClipFilters,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault()
): List<RecordingItem> {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val from: LocalDate? = when (filters.date) {
        DateFilter.ALL -> null
        DateFilter.TODAY -> today
        DateFilter.THIS_WEEK -> today.with(TemporalAdjusters.previousOrSame(WeekFields.of(locale).firstDayOfWeek))
        DateFilter.THIS_MONTH -> today.withDayOfMonth(1)
    }
    val fromMillis = from?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
    val startOf = { item: RecordingItem -> clipStartedAt(item, durations[item.file.absolutePath]) }
    val durationOf = { item: RecordingItem -> durations[item.file.absolutePath] ?: 0L }
    return items
        .filter { fromMillis == null || startOf(it) >= fromMillis }
        .filter {
            when (filters.upload) {
                UploadFilter.ALL -> true
                UploadFilter.NOT_UPLOADED -> !it.isUploaded
                UploadFilter.UPLOADED -> it.isUploaded
            }
        }
        .let { clips ->
            when (filters.sort) {
                ClipSort.NEWEST -> clips.sortedByDescending(startOf)
                ClipSort.OLDEST -> clips.sortedBy(startOf)
                ClipSort.LARGEST -> clips.sortedByDescending { it.sizeBytes }
                ClipSort.LONGEST -> clips.sortedByDescending(durationOf)
            }
        }
}

/** "1 file", "8 files". */
fun fileCount(count: Int): String = if (count == 1) "1 file" else "$count files"

/** When the recording started: the file is last written when it ends. */
fun clipStartedAt(item: RecordingItem, durationMs: Long?): Long = item.modifiedAt - (durationMs ?: 0L)

/** A clip's length as the list shows it: 0:42, 12:05 or 1:02:09. */
fun formatClipLength(durationMs: Long): String {
    val totalSeconds = (durationMs + 500) / 1000
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.US, "%d:%02d", minutes, seconds)
}

/** When a clip was recorded, as the list shows it: "Today, 6:05 PM", "Yesterday, 4:10 PM", "Mon 15 Dec, 9:02 AM". */
fun formatClipDate(
    millis: Long,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault()
): String {
    val at = Instant.ofEpochMilli(millis).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val time = at.format(DateTimeFormatter.ofPattern("h:mm a", locale))
    val day = when (at.toLocalDate()) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> at.format(
            DateTimeFormatter.ofPattern(if (at.year == today.year) "EEE d MMM" else "d MMM yyyy", locale)
        )
    }
    return "$day, $time"
}

/** A clip's picture size as "1080p portrait" or "720p landscape". */
fun formatClipResolution(details: ClipDetails): String? {
    if (details.width <= 0 || details.height <= 0) return null
    val shape = if (details.height > details.width) "portrait" else "landscape"
    return "${minOf(details.width, details.height)}p $shape"
}
