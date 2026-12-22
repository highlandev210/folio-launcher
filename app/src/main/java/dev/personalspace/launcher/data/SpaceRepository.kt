package dev.personalspace.launcher.data

import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import dev.personalspace.launcher.ui.ItemColours
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.personalspace.launcher.data.db.ArticleEntity
import dev.personalspace.launcher.data.db.CalendarEntity
import dev.personalspace.launcher.data.db.EventEntity
import dev.personalspace.launcher.data.db.FeedEntity
import dev.personalspace.launcher.data.db.NoteEntity
import dev.personalspace.launcher.data.db.ProjectEntity
import dev.personalspace.launcher.data.db.RemoteEventEntity
import dev.personalspace.launcher.data.db.SpaceDatabase
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

enum class ItemSource { Local, Phone, Calendar }

/** One thing on a day, from personal space, a phone calendar or a subscribed calendar. */
data class AgendaItem(
    val key: String,
    val title: String,
    val date: LocalDate,
    val allDay: Boolean,
    val start: LocalTime?,
    val end: LocalTime?,
    val colour: Long,
    val done: Boolean,
    val source: ItemSource,
    val localId: Long? = null,
    val projectId: Long? = null,
    val origin: String? = null,
)

/** The theme's item colours (blue, green, rose, violet) as stored ARGB values. */
val ItemColourValues: List<Long> = ItemColours.map { it.toArgb().toLong() and 0xFFFFFFFFL }

@Singleton
class SpaceRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: SpaceDatabase,
) {
    private val space = db.space()
    private val feedDao = db.feeds()
    private val calendarDao = db.calendars()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val events = space.events()
    val notes = space.notes()
    val projects = space.projects()
    val feeds = feedDao.feeds()
    val articles = feedDao.articles()
    val calendars = calendarDao.calendars()

    private val _phoneEvents = MutableStateFlow<List<AgendaItem>>(emptyList())
    val phoneEvents: StateFlow<List<AgendaItem>> = _phoneEvents.asStateFlow()

    /** Everything on the agenda, from all sources, in date order. */
    val agenda: Flow<List<AgendaItem>> = combine(events, calendarDao.events(), calendars, phoneEvents) { local, remote, cals, phone ->
        val zone = ZoneId.systemDefault()
        val names = cals.associate { it.id to it.name }
        val localItems = local.map { e ->
            AgendaItem(
                key = "local-${e.id}", title = e.title, date = LocalDate.ofEpochDay(e.epochDay), allDay = e.allDay,
                start = e.startMinute?.let { LocalTime.of(it / 60, it % 60) },
                end = e.endMinute?.let { LocalTime.of(it / 60 % 24, it % 60) },
                colour = ItemColourValues.getOrElse(e.colour) { ItemColourValues[0] },
                done = e.done, source = ItemSource.Local, localId = e.id, projectId = e.projectId,
            )
        }
        val remoteItems = remote.map { r ->
            val start = Instant.ofEpochMilli(r.startMillis).atZone(zone)
            val end = Instant.ofEpochMilli(r.endMillis).atZone(zone)
            AgendaItem(
                key = "ics-${r.id}", title = r.title, date = start.toLocalDate(), allDay = r.allDay,
                start = if (r.allDay) null else start.toLocalTime(), end = if (r.allDay) null else end.toLocalTime(),
                colour = if (r.calendarId % 2 == 0L) ItemColourValues[3] else ItemColourValues[2],
                done = false, source = ItemSource.Calendar, origin = names[r.calendarId],
            )
        }
        (localItems + remoteItems + phone).sortedWith(
            compareBy<AgendaItem> { it.date }.thenBy { !it.allDay }.thenBy { it.start }.thenBy { it.title },
        )
    }

    // Personal space items.

    suspend fun addEvent(title: String, date: LocalDate, colour: Int) =
        space.insert(EventEntity(title = title.trim(), epochDay = date.toEpochDay(), colour = colour))

    suspend fun event(id: Long) = space.event(id)
    suspend fun saveEvent(event: EventEntity) = if (event.id == 0L) space.insert(event) else { space.update(event); event.id }
    suspend fun deleteEvent(id: Long) = space.deleteEvent(id)
    suspend fun toggleEvent(id: Long) { space.event(id)?.let { space.update(it.copy(done = !it.done)) } }

    suspend fun addNote(text: String) = space.insert(NoteEntity(text = text.trim()))
    suspend fun note(id: Long) = space.note(id)
    suspend fun saveNote(note: NoteEntity) = if (note.id == 0L) space.insert(note) else { space.update(note); note.id }
    suspend fun deleteNote(id: Long) = space.deleteNote(id)
    suspend fun toggleNote(id: Long) { space.note(id)?.let { space.update(it.copy(done = !it.done)) } }

    suspend fun project(id: Long) = space.project(id)
    suspend fun saveProject(project: ProjectEntity) = if (project.id == 0L) space.insert(project) else { space.update(project); project.id }
    suspend fun deleteProject(id: Long) { space.detachProject(id); space.deleteProject(id) }
    suspend fun setProjectStatus(id: Long, status: String) { space.project(id)?.let { space.update(it.copy(status = status)) } }

    // Phone calendars.

    suspend fun refreshPhoneCalendars() = withContext(Dispatchers.IO) {
        if (!Access.granted(context, Manifest.permission.READ_CALENDAR)) {
            _phoneEvents.value = emptyList(); return@withContext
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val begin = today.minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.plusDays(62).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, begin); ContentUris.appendId(it, end)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances._ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        )
        val items = mutableListOf<AgendaItem>()
        try {
            context.contentResolver.query(uri, projection, "${CalendarContract.Instances.VISIBLE} = 1", null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(4) == 1
                    // All-day instances are stored in UTC.
                    val startZone = if (allDay) java.time.ZoneOffset.UTC else zone
                    val start = Instant.ofEpochMilli(c.getLong(2)).atZone(startZone)
                    val stop = Instant.ofEpochMilli(c.getLong(3)).atZone(startZone)
                    val colour = c.getInt(5).toLong() and 0xFFFFFFFFL
                    items += AgendaItem(
                        key = "phone-${c.getLong(0)}-${c.getLong(2)}", title = c.getString(1)?.ifBlank { null } ?: "Busy",
                        date = start.toLocalDate(), allDay = allDay,
                        start = if (allDay) null else start.toLocalTime(), end = if (allDay) null else stop.toLocalTime(),
                        colour = if (colour == 0L) ItemColourValues[0] else colour or 0xFF000000L,
                        done = false, source = ItemSource.Phone, origin = c.getString(6),
                    )
                }
            }
        } catch (_: SecurityException) {
        }
        _phoneEvents.value = items
    }

    // Subscribed calendars.

    suspend fun addCalendar(provider: String, name: String, url: String): Result<Long> {
        val id = calendarDao.insert(CalendarEntity(provider = provider, name = name.ifBlank { provider }, url = IcsParser.normalise(url)))
        return refreshCalendar(id).map { id }
    }

    suspend fun calendar(id: Long) = calendarDao.calendar(id)
    suspend fun removeCalendar(id: Long) = calendarDao.delete(id)

    suspend fun updateCalendarUrl(id: Long, url: String) {
        calendarDao.calendar(id)?.let { calendarDao.update(it.copy(url = IcsParser.normalise(url))) }
    }

    suspend fun refreshCalendar(id: Long): Result<Int> = withContext(Dispatchers.IO) {
        val calendar = calendarDao.calendar(id) ?: return@withContext Result.failure(IOException("Missing calendar"))
        val now = System.currentTimeMillis()
        try {
            val body = fetch(calendar.url)
            if (!body.contains("BEGIN:VCALENDAR")) throw IOException("Not a calendar")
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val events = IcsParser.parse(
                body,
                today.minusDays(30).atStartOfDay(zone).toInstant().toEpochMilli(),
                today.plusDays(180).atStartOfDay(zone).toInstant().toEpochMilli(),
            ).map { RemoteEventEntity(calendarId = id, uid = it.uid, title = it.title, startMillis = it.start, endMillis = it.end, allDay = it.allDay) }
            calendarDao.replaceEvents(id, events)
            calendarDao.update(calendar.copy(lastChecked = now, lastError = null))
            Result.success(events.size)
        } catch (error: Exception) {
            calendarDao.update(calendar.copy(lastChecked = now, lastError = error.message ?: "Could not refresh"))
            Result.failure(error)
        }
    }

    suspend fun refreshCalendars() {
        calendarDao.allCalendars().forEach { refreshCalendar(it.id) }
    }

    // RSS.

    suspend fun addFeed(url: String, title: String, colour: Int): Result<Long> {
        val normal = url.trim().let { if (it.contains("://")) it else "https://$it" }
        val id = feedDao.insert(FeedEntity(url = normal, title = title.trim(), colour = colour))
        return refreshFeed(id).map { id }
    }

    suspend fun feed(id: Long) = feedDao.feed(id)
    suspend fun removeFeed(id: Long) = feedDao.delete(id)
    suspend fun setRead(id: Long, read: Boolean) = feedDao.setRead(id, read)

    suspend fun updateFeedUrl(id: Long, url: String) {
        feedDao.feed(id)?.let { feedDao.update(it.copy(url = url.trim())) }
    }

    suspend fun refreshFeed(id: Long): Result<Int> = withContext(Dispatchers.IO) {
        val feed = feedDao.feed(id) ?: return@withContext Result.failure(IOException("Missing feed"))
        val now = System.currentTimeMillis()
        try {
            val parsed = http.newCall(request(feed.url)).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                FeedParser.parse(response.body?.byteStream() ?: throw IOException("Empty response"))
            }
            val articles = parsed.items.take(KEEP_ARTICLES).map {
                ArticleEntity(feedId = id, guid = it.guid, title = it.title, link = it.link, published = it.published)
            }
            feedDao.insertArticles(articles)
            feedDao.trim(id, KEEP_ARTICLES)
            feedDao.update(feed.copy(title = feed.title.ifBlank { parsed.title ?: feed.url }, lastChecked = now, lastError = null))
            Result.success(articles.size)
        } catch (error: Exception) {
            feedDao.update(
                feed.copy(
                    title = feed.title.ifBlank { feed.url.substringAfter("://").substringBefore('/') },
                    lastChecked = now, lastError = error.message ?: "Could not refresh",
                ),
            )
            Result.failure(error)
        }
    }

    suspend fun refreshFeeds(): Int {
        var failures = 0
        feedDao.allFeeds().forEach { if (refreshFeed(it.id).isFailure) failures++ }
        return failures
    }

    private fun request(url: String) = Request.Builder().url(url)
        .header("User-Agent", "personal-space/0.2 (Android)")
        .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, text/calendar, */*")
        .build()

    /** An address over HTTP, or an imported .ics file kept as a content address. */
    private fun fetch(url: String): String {
        if (url.startsWith("content://")) {
            return context.contentResolver.openInputStream(Uri.parse(url))?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("The file could not be read")
        }
        return http.newCall(request(url)).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.string() ?: throw IOException("Empty response")
        }
    }

    companion object {
        const val KEEP_ARTICLES = 40
    }
}
