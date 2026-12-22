package dev.personalspace.launcher.gallery

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.os.Process
import android.provider.Telephony
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.data.ContactMatch
import dev.personalspace.launcher.data.ContactsRepository
import dev.personalspace.launcher.data.FocusSession
import dev.personalspace.launcher.data.HeldRepository
import dev.personalspace.launcher.data.HoldMode
import dev.personalspace.launcher.data.LaunchableApp
import dev.personalspace.launcher.data.LauncherRepository
import dev.personalspace.launcher.data.LiveNotification
import dev.personalspace.launcher.data.NotificationBridge
import dev.personalspace.launcher.data.SettingsStore
import dev.personalspace.launcher.data.SpaceRepository
import dev.personalspace.launcher.data.UsageRepository
import dev.personalspace.launcher.data.UsageSnapshot
import dev.personalspace.launcher.data.db.ArticleEntity
import dev.personalspace.launcher.data.db.CalendarEntity
import dev.personalspace.launcher.data.db.EventEntity
import dev.personalspace.launcher.data.db.FeedEntity
import dev.personalspace.launcher.data.db.HeldEntity
import dev.personalspace.launcher.data.db.NoteEntity
import dev.personalspace.launcher.data.db.ProjectEntity
import dev.personalspace.launcher.data.db.ProjectStatus
import dev.personalspace.launcher.data.db.SpaceDatabase
import dev.personalspace.launcher.service.FocusController
import dev.personalspace.launcher.service.Scheduler
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The design's installed apps, whatever the phone has. */
class FixedApps(context: Context, list: List<LaunchableApp>) : LauncherRepository(context) {
    override val apps: StateFlow<List<LaunchableApp>?> = MutableStateFlow(list)
}

/** The design's screen time. */
class FixedUsage(context: Context, private val state: MutableStateFlow<UsageSnapshot>) : UsageRepository(context) {
    override val snapshot: StateFlow<UsageSnapshot> = state
    override suspend fun refresh(): UsageSnapshot = state.value
}

/** The design's one contact. */
class FixedContacts(context: Context) : ContactsRepository(context) {
    override suspend fun search(query: String, limit: Int): List<ContactMatch> =
        listOf(ContactMatch("Finn Walker", "+44 7700 900123", "Mobile")).filter { it.name.contains(query, true) }
}

/** Schedules nothing, so samples never touch the launcher's real background work. */
class QuietScheduler(context: Context) : Scheduler(context) {
    override fun scheduleSync(intervalMinutes: Int) = Unit
    override fun syncNow() = Unit
    override fun scheduleDelivery(mode: HoldMode) = Unit
    override fun scheduleFocusEnd(endsAt: Long?) = Unit
}

/**
 * The design's sample data in a throwaway database and the given settings store, with the launcher's
 * view model over them. Nothing here reaches the real launcher's data or its scheduled work.
 */
class SampleSpace(val app: Application, store: DataStore<Preferences>) {
    val db: SpaceDatabase = Room.inMemoryDatabaseBuilder(app, SpaceDatabase::class.java).allowMainThreadQueries().build()
    val settings = SettingsStore(store)
    val space = SpaceRepository(app, db)
    val held = HeldRepository(db)
    val apps: Map<String, LaunchableApp>
    val usage: MutableStateFlow<UsageSnapshot>
    private val viewModels = ViewModelStore()
    val viewModel: LauncherViewModel

    var fieldnotes = 0L
        private set
    var noteId = 0L
        private set
    var reviewId = 0L
        private set
    var feedId = 0L
        private set

    init {
        val list = listOf(
            "Browser", "Calculator", "Calendar", "Camera", "Clock", "Files", "Find Hub", "Instagram", "Maps",
            "Messages", "Music", "News", "Notes", "Phone", "Settings", "YouTube",
        ).map { appOf(it) }.plus(appOf("personal space", self = true))
            // Sorted as the launcher's repository sorts them.
            .sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.getDefault())) { it.label })
        apps = list.associateBy { it.label }
        usage = MutableStateFlow(
            UsageSnapshot(
                granted = true, todayTotal = 72 * 60_000L,
                perPackage = mapOf(
                    pkg("Instagram") to 24 * 60_000L, pkg("personal space") to 22 * 60_000L,
                    pkg("Messages") to 16 * 60_000L, pkg("Maps") to 6 * 60_000L, pkg("Music") to 4 * 60_000L,
                ),
                opens = mapOf(pkg("Instagram") to 3), unlocks = 23,
                week = listOf(60, 78, 45, 69, 87, 36, 54).map { it * 60_000L },
                todayIndex = LocalDate.now().dayOfWeek.value - 1, loadedAt = System.currentTimeMillis(),
            ),
        )
        val scheduler = QuietScheduler(app)
        val factory = viewModelFactory {
            initializer {
                LauncherViewModel(
                    app, FixedApps(app, list), settings, space, FixedUsage(app, usage), held,
                    FixedContacts(app), FocusController(app, settings, scheduler), scheduler,
                )
            }
        }
        viewModel = ViewModelProvider(viewModels, factory)[LauncherViewModel::class.java]
        NotificationBridge.setActive(emptyList())
    }

    private fun appOf(label: String, self: Boolean = false): LaunchableApp {
        // Messages stands in for the phone's SMS app, which Focus lets through from favourites only.
        val sms = if (label == "Messages") Telephony.Sms.getDefaultSmsPackage(app) else null
        val pkg = if (self) app.packageName else sms ?: ("com.example." + label.lowercase().replace(" ", ""))
        val cls = if (self) "$pkg.MainActivity" else "$pkg.Main"
        return LaunchableApp(ComponentName(pkg, cls), Process.myUserHandle(), label, 0, self)
    }

    fun id(label: String) = apps.getValue(label).id
    fun pkg(label: String) = apps.getValue(label).packageName

    /** Favourites, hidden apps, pauses, a limit, a Today item, projects, a note, a feed and held notifications. */
    suspend fun seed() {
        settings.setOnboarded()
        val ids = apps.keys.map(::id).toSet()
        listOf("Phone", "Messages", "Camera", "Maps", "Notes", "personal space").forEach { settings.setFavourite(id(it), true, ids) }
        listOf("Browser", "Clock", "Files", "Find Hub", "Settings", "YouTube").forEach { settings.setHidden(id(it), true) }
        settings.setPause(id("Instagram"), 5)
        settings.setPause(id("News"), 5)
        settings.setLimit(id("Instagram"), 30)
        settings.setFocusAllowed(setOf(id("Phone"), id("Messages"), id("Notes"), id("personal space")))
        settings.setFocusItem("Fieldnotes: test keyboard nav", "Today")
        val today = LocalDate.now()
        fieldnotes = space.saveProject(
            ProjectEntity(
                name = "Fieldnotes", kind = "Web app", description = "A quiet notebook for field research.",
                nextStep = "Test keyboard navigation", status = ProjectStatus.Active.name, dueEpochDay = today.plusDays(2).toEpochDay(),
            ),
        )
        space.saveProject(ProjectEntity(name = "Desk Timer", kind = "macOS app", nextStep = "Prepare macOS build", status = ProjectStatus.Active.name, colour = 1))
        // Colours as the design: Today's item green, Thursday's rose, the review violet.
        space.saveEvent(EventEntity(title = "Fieldnotes: test keyboard nav", epochDay = today.toEpochDay(), colour = 1))
        space.saveEvent(EventEntity(title = "Desk Timer: notarize macOS build", epochDay = today.plusDays(2).toEpochDay(), colour = 2))
        reviewId = space.saveEvent(
            EventEntity(
                title = "Weekly project review", epochDay = today.plusDays(5).toEpochDay(), allDay = true,
                startMinute = 16 * 60, endMinute = 16 * 60 + 30, projectId = fieldnotes, colour = 3,
            ),
        )
        noteId = space.saveNote(NoteEntity(text = "Keep Sunday afternoons free for tinkering without deadlines."))
        feedId = db.feeds().insert(FeedEntity(url = "https://example.com/feed.xml", title = "Design notes", colour = 1, lastChecked = System.currentTimeMillis()))
        db.feeds().insertArticles(
            listOf(
                ArticleEntity(feedId = feedId, guid = "1", title = "Quiet interfaces", link = "https://example.com/1", published = System.currentTimeMillis()),
                ArticleEntity(feedId = feedId, guid = "2", title = "On typography", link = "https://example.com/2", published = System.currentTimeMillis() - 86_400_000, read = true),
            ),
        )
        val now = System.currentTimeMillis()
        held.hold(HeldEntity(notificationKey = "a", packageName = "com.google.android.calendar", appLabel = "Calendar", title = "Weekly project review", text = "tomorrow 10:00", postedAt = now - 600_000))
        listOf(2_400_000L, 3_000_000L, 3_600_000L).forEachIndexed { i, ago ->
            held.hold(HeldEntity(notificationKey = "b$i", packageName = pkg("Instagram"), appLabel = "Instagram", title = "New likes and a follow request", text = "", postedAt = now - ago))
        }
        held.hold(HeldEntity(notificationKey = "e", packageName = pkg("News"), appLabel = "News", title = "Evening briefing", text = "", postedAt = now - 9_960_000))
        held.hold(HeldEntity(notificationKey = "c", packageName = "com.mail", appLabel = "Mail", title = "Invoice from Studio Hum", text = "", postedAt = now - 1_800_000))
        held.hold(HeldEntity(notificationKey = "d", packageName = "com.mail", appLabel = "Mail", title = "Your parcel is on its way", text = "", postedAt = now - 2_000_000))
        NotificationBridge.setActive(
            listOf(
                LiveNotification("m1", pkg("Messages"), "Mum", "Running ten minutes late", now),
                LiveNotification("m2", pkg("Messages"), "Sam", "See you there", now - 60_000),
            ),
        )
    }

    /** A Focus session with 24:12 left on the sample item. */
    suspend fun focus() {
        val now = System.currentTimeMillis()
        settings.setFocus(
            FocusSession(
                now, now + 24 * 60_000 + 12_000, "Fieldnotes: test keyboard nav", "Today",
                setOf(id("Phone"), id("Messages"), id("Notes"), id("personal space")), false, 1,
            ),
        )
    }

    var calendarId = 0L
        private set

    /** A connector whose last refresh failed. */
    suspend fun brokenCalendar() {
        calendarId = db.calendars().insert(
            CalendarEntity(provider = "Custom .ics Feed", name = "Work calendar", url = "https://example.com/calendar.ics", lastError = "404"),
        )
    }

    fun close() {
        viewModels.clear()
        db.close()
    }
}
