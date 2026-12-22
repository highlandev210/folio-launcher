package dev.personalspace.launcher.data

import android.util.Xml
import java.io.InputStream
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.xmlpull.v1.XmlPullParser

/** A minimal RSS 2.0 and Atom reader. */
object FeedParser {
    data class Item(val guid: String, val title: String, val link: String, val published: Long)
    data class Parsed(val title: String?, val items: List<Item>)

    fun parse(input: InputStream): Parsed {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        var feedTitle: String? = null
        val items = mutableListOf<Item>()
        var inItem = false
        var title = ""
        var link = ""
        var guid = ""
        var date = ""
        val stack = ArrayDeque<String>()
        var sawRoot = false
        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.substringAfter(':').lowercase(Locale.ROOT)
                    if (!sawRoot) {
                        sawRoot = true
                        if (name != "rss" && name != "feed" && name != "rdf") throw IllegalArgumentException("Not a feed")
                    }
                    if (name == "item" || name == "entry") {
                        inItem = true; title = ""; link = ""; guid = ""; date = ""
                    } else if (inItem && name == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        val rel = parser.getAttributeValue(null, "rel")
                        if (href != null && (rel == null || rel == "alternate") && link.isEmpty()) link = href
                    }
                    stack.addLast(name)
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val text = parser.text ?: ""
                    val tag = stack.lastOrNull()
                    val parent = stack.getOrNull(stack.size - 2)
                    if (inItem) when (tag) {
                        "title" -> title += text
                        "link" -> if (parser.getAttributeCount() <= 0) link += text.trim()
                        "guid", "id" -> guid += text.trim()
                        "pubdate", "published", "updated", "date" -> if (date.isBlank() || tag == "published" || tag == "pubdate") date = text.trim()
                    } else if (tag == "title" && (parent == "channel" || parent == "feed") && feedTitle == null) {
                        feedTitle = text.trim().ifBlank { null }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.substringAfter(':').lowercase(Locale.ROOT)
                    stack.removeLastOrNull()
                    if ((name == "item" || name == "entry") && inItem) {
                        inItem = false
                        val cleanTitle = title.trim().replace(Regex("\\s+"), " ")
                        if (cleanTitle.isNotEmpty() || link.isNotEmpty()) {
                            items += Item(
                                guid = guid.ifBlank { link.ifBlank { cleanTitle } },
                                title = cleanTitle.ifBlank { link },
                                link = link,
                                published = parseDate(date) ?: System.currentTimeMillis(),
                            )
                        }
                    }
                }
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return Parsed(feedTitle, items)
    }

    private val rfcPatterns = listOf(
        "EEE, d MMM yyyy HH:mm:ss zzz", "EEE, d MMM yyyy HH:mm zzz", "d MMM yyyy HH:mm:ss zzz",
        "EEE, d MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss Z",
    ).map { DateTimeFormatter.ofPattern(it, Locale.US) }

    fun parseDate(value: String): Long? {
        if (value.isBlank()) return null
        runCatching { return ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        runCatching { return OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        runCatching { return Instant.parse(value).toEpochMilli() }
        runCatching { return LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        for (pattern in rfcPatterns) {
            runCatching { return ZonedDateTime.parse(value, pattern).toInstant().toEpochMilli() }
        }
        return null
    }
}

/** A minimal iCalendar reader with simple recurrence support. */
object IcsParser {
    data class Event(val uid: String, val title: String, val start: Long, val end: Long, val allDay: Boolean)

    private data class Stamp(val millis: Long, val allDay: Boolean, val zone: ZoneId)

    fun parse(text: String, windowStart: Long, windowEnd: Long): List<Event> {
        val lines = text.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "").split('\n')
        val events = mutableListOf<Event>()
        var props: MutableMap<String, Pair<Map<String, String>, String>>? = null
        val exdates = mutableListOf<Long>()
        for (raw in lines) {
            val line = raw.trimEnd()
            when {
                line == "BEGIN:VEVENT" -> { props = mutableMapOf(); exdates.clear() }
                line == "END:VEVENT" -> {
                    props?.let { events += expand(it, exdates.toSet(), windowStart, windowEnd) }
                    props = null
                }
                props != null -> {
                    val colon = indexOfValueColon(line)
                    if (colon <= 0) continue
                    val head = line.substring(0, colon)
                    val value = line.substring(colon + 1)
                    val parts = head.split(';')
                    val name = parts[0].uppercase(Locale.ROOT)
                    val params = parts.drop(1).mapNotNull { p ->
                        val eq = p.indexOf('='); if (eq < 0) null else p.substring(0, eq).uppercase(Locale.ROOT) to p.substring(eq + 1).trim('"')
                    }.toMap()
                    if (name == "EXDATE") {
                        value.split(',').forEach { v -> stamp(params, v)?.let { exdates += it.millis } }
                    } else if (name !in props!!) {
                        props!![name] = params to value
                    }
                }
            }
        }
        return events
    }

    private fun indexOfValueColon(line: String): Int {
        var quoted = false
        line.forEachIndexed { i, c ->
            if (c == '"') quoted = !quoted
            if (c == ':' && !quoted) return i
        }
        return -1
    }

    private fun stamp(params: Map<String, String>, value: String): Stamp? = try {
        val zone = params["TZID"]?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        when {
            params["VALUE"] == "DATE" || value.length == 8 -> {
                val date = LocalDate.parse(value.take(8), DateTimeFormatter.BASIC_ISO_DATE)
                Stamp(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), true, ZoneId.systemDefault())
            }
            value.endsWith("Z") -> {
                val time = LocalDateTime.parse(value.dropLast(1), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                Stamp(time.toInstant(ZoneOffset.UTC).toEpochMilli(), false, ZoneOffset.UTC)
            }
            else -> {
                val time = LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                Stamp(time.atZone(zone).toInstant().toEpochMilli(), false, zone)
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun unescape(value: String) = value.replace("\\n", " ").replace("\\N", " ")
        .replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").trim()

    private fun expand(
        props: Map<String, Pair<Map<String, String>, String>>,
        exdates: Set<Long>,
        windowStart: Long,
        windowEnd: Long,
    ): List<Event> {
        val (startParams, startValue) = props["DTSTART"] ?: return emptyList()
        val start = stamp(startParams, startValue) ?: return emptyList()
        val end = props["DTEND"]?.let { (p, v) -> stamp(p, v)?.millis }
            ?: props["DURATION"]?.let { (_, v) -> runCatching { start.millis + Duration.parse(v.trim()).toMillis() }.getOrNull() }
            ?: (start.millis + if (start.allDay) 86_400_000L else 3_600_000L)
        val title = unescape(props["SUMMARY"]?.second ?: "Untitled")
        val uid = props["UID"]?.second ?: "$title@$startValue"
        val length = (end - start.millis).coerceAtLeast(0)
        val rule = props["RRULE"]?.second
        if (rule == null) {
            return if (end >= windowStart && start.millis <= windowEnd) {
                listOf(Event(uid, title, start.millis, end, start.allDay))
            } else emptyList()
        }
        val parts = rule.split(';').mapNotNull { p -> p.split('=').takeIf { it.size == 2 }?.let { it[0].uppercase(Locale.ROOT) to it[1] } }.toMap()
        val freq = parts["FREQ"] ?: return emptyList()
        val interval = parts["INTERVAL"]?.toLongOrNull()?.coerceAtLeast(1) ?: 1
        val count = parts["COUNT"]?.toIntOrNull()
        val until = parts["UNTIL"]?.let { stamp(emptyMap(), it)?.millis }
        val byDay = parts["BYDAY"]?.split(',')?.mapNotNull { day ->
            when (day.takeLast(2)) {
                "MO" -> DayOfWeek.MONDAY; "TU" -> DayOfWeek.TUESDAY; "WE" -> DayOfWeek.WEDNESDAY
                "TH" -> DayOfWeek.THURSDAY; "FR" -> DayOfWeek.FRIDAY; "SA" -> DayOfWeek.SATURDAY
                "SU" -> DayOfWeek.SUNDAY; else -> null
            }
        }?.toSet()
        val first = Instant.ofEpochMilli(start.millis).atZone(start.zone)
        val out = mutableListOf<Event>()
        var produced = 0
        var cursor = first
        var guard = 0
        while (guard++ < 2000) {
            val candidates = if (freq == "WEEKLY" && !byDay.isNullOrEmpty()) {
                val weekStart = cursor.with(DayOfWeek.MONDAY)
                byDay.sorted().map { weekStart.with(it) }.filter { !it.isBefore(first) }
            } else listOf(cursor)
            for (occurrence in candidates) {
                val millis = occurrence.toInstant().toEpochMilli()
                if ((until != null && millis > until) || (count != null && produced >= count) || millis > windowEnd) return out
                produced++
                if (millis + length >= windowStart && millis !in exdates) {
                    out += Event("$uid#$millis", title, millis, millis + length, start.allDay)
                }
            }
            cursor = when (freq) {
                "DAILY" -> cursor.plusDays(interval)
                "WEEKLY" -> cursor.plusWeeks(interval)
                "MONTHLY" -> cursor.plusMonths(interval)
                "YEARLY" -> cursor.plusYears(interval)
                else -> return out
            }
        }
        return out
    }

    /** Converts webcal addresses to https. */
    fun normalise(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("webcal://", ignoreCase = true) -> "https://" + trimmed.substring(9)
            trimmed.startsWith("webcals://", ignoreCase = true) -> "https://" + trimmed.substring(10)
            !trimmed.contains("://") -> "https://$trimmed"
            else -> trimmed
        }
    }

}
