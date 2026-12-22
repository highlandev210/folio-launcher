package dev.personalspace.launcher

import android.app.Application
import androidx.annotation.VisibleForTesting
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.personalspace.launcher.data.Access
import dev.personalspace.launcher.data.AccessState
import dev.personalspace.launcher.data.AgendaItem
import dev.personalspace.launcher.data.ContactMatch
import dev.personalspace.launcher.data.ContactsRepository
import dev.personalspace.launcher.data.FocusSession
import dev.personalspace.launcher.data.HeldGroup
import dev.personalspace.launcher.data.HeldRepository
import dev.personalspace.launcher.data.HoldMode
import dev.personalspace.launcher.data.ItemSource
import dev.personalspace.launcher.data.LaunchableApp
import dev.personalspace.launcher.data.LauncherRepository
import dev.personalspace.launcher.data.LauncherSettings
import dev.personalspace.launcher.data.LiveNotification
import dev.personalspace.launcher.data.NotificationBridge
import dev.personalspace.launcher.data.SettingsStore
import dev.personalspace.launcher.data.AppThemeStyle
import dev.personalspace.launcher.data.SpaceRepository
import dev.personalspace.launcher.data.ThemeMode
import dev.personalspace.launcher.data.UsageRepository
import dev.personalspace.launcher.data.UsageSnapshot
import dev.personalspace.launcher.data.db.ArticleEntity
import dev.personalspace.launcher.data.db.CalendarEntity
import dev.personalspace.launcher.data.db.EventEntity
import dev.personalspace.launcher.data.db.FeedEntity
import dev.personalspace.launcher.data.db.HeldEntity
import dev.personalspace.launcher.data.db.NoteEntity
import dev.personalspace.launcher.data.db.ProjectEntity
import dev.personalspace.launcher.service.FocusController
import dev.personalspace.launcher.service.Scheduler
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A reversible removal shown briefly as an inline Undo bar. */
data class UndoAction(val message: String, val onUndo: suspend () -> Unit)

/** What happens when an app is opened from personal space. */
sealed interface LaunchDecision {
    data object Opened : LaunchDecision
    data object Self : LaunchDecision
    data class Pause(val app: LaunchableApp) : LaunchDecision
    data class Limit(val app: LaunchableApp) : LaunchDecision
    data class Blocked(val app: LaunchableApp) : LaunchDecision
    data object Failed : LaunchDecision
}

@HiltViewModel
class LauncherViewModel @Inject constructor(
    application: Application,
    private val appsRepository: LauncherRepository,
    private val settingsStore: SettingsStore,
    private val space: SpaceRepository,
    private val usageRepository: UsageRepository,
    private val heldRepository: HeldRepository,
    private val contactsRepository: ContactsRepository,
    private val focusController: FocusController,
    private val scheduler: Scheduler,
) : AndroidViewModel(application) {
    private val context get() = getApplication<Application>()
    private val messages = Channel<String>(Channel.BUFFERED)
    val feedback = messages.receiveAsFlow()

    private fun <T> StateFlow<T>.keep() = this
    private fun <T> kotlinx.coroutines.flow.Flow<T>.keep(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(10_000), initial)

    val apps: StateFlow<List<LaunchableApp>?> = appsRepository.apps.keep()
    val settings: StateFlow<LauncherSettings?> = settingsStore.settings.map<LauncherSettings, LauncherSettings?> { it }.keep(null)
    val usage: StateFlow<UsageSnapshot> = usageRepository.snapshot
    val agenda: StateFlow<List<AgendaItem>> = space.agenda.keep(emptyList())
    val notes: StateFlow<List<NoteEntity>> = space.notes.keep(emptyList())
    val projects: StateFlow<List<ProjectEntity>> = space.projects.keep(emptyList())
    val feeds: StateFlow<List<FeedEntity>> = space.feeds.keep(emptyList())
    val articles: StateFlow<List<ArticleEntity>> = space.articles.keep(emptyList())
    val calendars: StateFlow<List<CalendarEntity>> = space.calendars.keep(emptyList())
    val held: StateFlow<List<HeldEntity>> = heldRepository.held.keep(emptyList())
    val heldGroups: StateFlow<List<HeldGroup>> = heldRepository.held.map { HeldRepository.group(it) }.keep(emptyList())
    val live: StateFlow<List<LiveNotification>> = NotificationBridge.active

    private var pinnedAccess: AccessState? = null
    private val _access = MutableStateFlow(Access.read(application))
    val access: StateFlow<AccessState> = _access.asStateFlow()

    /** Shows screens as if the phone granted [state], whatever it really grants. For the debug gallery and tests. */
    @VisibleForTesting
    fun pinAccess(state: AccessState) {
        pinnedAccess = state
        _access.value = state
    }

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _undo = MutableStateFlow<UndoAction?>(null)
    val undo: StateFlow<UndoAction?> = _undo.asStateFlow()

    init {
        viewModelScope.launch {
            focusController.endIfExpired()
            val s = settingsStore.current()
            scheduler.scheduleSync(s.rssIntervalMinutes)
            scheduler.scheduleDelivery(s.holdMode)
        }
        viewModelScope.launch {
            settingsStore.settings.map { it.holdMode }.distinctUntilChanged().collect { scheduler.scheduleDelivery(it) }
        }
    }

    /** Called when the launcher comes to the front. */
    fun refresh() {
        _access.value = pinnedAccess ?: Access.read(context)
        viewModelScope.launch { usageRepository.refresh() }
        viewModelScope.launch { space.refreshPhoneCalendars() }
        viewModelScope.launch { focusController.endIfExpired() }
    }

    fun refreshUsage() = viewModelScope.launch { usageRepository.refresh() }

    // Apps.

    fun app(id: String): LaunchableApp? = apps.value?.find { it.id == id }

    fun requestLaunch(app: LaunchableApp, skipPause: Boolean = false): LaunchDecision {
        if (app.isSelf) return LaunchDecision.Self
        val s = settings.value ?: LauncherSettings()
        val focus = s.focus?.takeIf { it.endsAt > System.currentTimeMillis() }
        if (focus != null && app.id !in focus.allowed) return LaunchDecision.Blocked(app)
        val limit = s.limitFor(app.id)
        if (limit > 0 && usageRepository.minutesToday(app.packageName) >= limit) return LaunchDecision.Limit(app)
        if (!skipPause && s.pauseFor(app.id) > 0) return LaunchDecision.Pause(app)
        return if (launchNow(app)) LaunchDecision.Opened else LaunchDecision.Failed
    }

    fun launchNow(app: LaunchableApp): Boolean = try {
        appsRepository.launch(app)
        save { settingsStore.recordRecentApp(app.id) }
        true
    } catch (_: ActivityNotFoundException) {
        messages.trySend("This app is no longer available."); false
    } catch (_: SecurityException) {
        messages.trySend("This app cannot open right now. Check its profile or app settings."); false
    } catch (_: IllegalStateException) {
        messages.trySend("This app cannot open right now."); false
    }

    fun appInfo(app: LaunchableApp) {
        try {
            appsRepository.appInfo(app)
        } catch (_: Exception) {
            messages.trySend("App settings are unavailable for this app.")
        }
    }

    fun favourite(app: LaunchableApp, enabled: Boolean) = save {
        settingsStore.setFavourite(app.id, enabled, apps.value.orEmpty().map { it.id }.toSet())
    }

    fun moveFavourite(app: LaunchableApp, offset: Int) = save { settingsStore.moveFavourite(app.id, offset) }
    fun hide(app: LaunchableApp, hidden: Boolean) = save { settingsStore.setHidden(app.id, hidden) }
    fun setPause(app: LaunchableApp, seconds: Int) = save { settingsStore.setPause(app.id, seconds) }
    fun setGlobalPause(seconds: Int) = save { settingsStore.setGlobalPause(seconds) }
    fun setLimit(app: LaunchableApp, minutes: Int) = save { settingsStore.setLimit(app.id, minutes) }
    fun setHoldMode(mode: HoldMode) = save { settingsStore.setHoldMode(mode) }
    fun setThemeMode(mode: ThemeMode) = save { settingsStore.setThemeMode(mode) }
    fun setThemeStyle(style: AppThemeStyle) = save { settingsStore.setThemeStyle(style) }
    fun setWeekStartsMonday(value: Boolean) = save { settingsStore.setWeekStartsMonday(value) }
    fun setShowCompleted(value: Boolean) = save { settingsStore.setShowCompleted(value) }
    fun finishOnboarding() = save { settingsStore.setOnboarded() }
    fun recordPauseHonoured() = save { settingsStore.recordPauseHonoured(LocalDate.now().toEpochDay()) }

    fun clearUndo() { _undo.value = null }
    fun runUndo() {
        val action = _undo.value ?: return
        _undo.value = null
        save { action.onUndo() }
    }

    fun setRssInterval(minutes: Int) = save {
        settingsStore.setRssInterval(minutes)
        scheduler.scheduleSync(minutes)
    }

    // Focus.

    fun setFocusMinutes(minutes: Int) = save { settingsStore.setFocusMinutes(minutes) }
    fun setFocusItem(item: String?, source: String?) = save { settingsStore.setFocusItem(item, source) }

    fun focusAllowed(): Set<String> {
        val s = settings.value ?: return emptySet()
        val ids = apps.value.orEmpty().map { it.id }.toSet()
        val self = apps.value.orEmpty().filter { it.isSelf }.map { it.id }
        return (s.focusAllowed ?: (s.favourites.toSet() + self)).filter { it in ids }.toSet()
    }

    fun toggleFocusAllowed(app: LaunchableApp) = save {
        val current = focusAllowed()
        val next = if (app.id in current) current - app.id else current + app.id
        settingsStore.setFocusAllowed(next)
        settingsStore.current().focus?.let { settingsStore.setFocus(it.copy(allowed = next)) }
    }

    fun startFocus(onStarted: (FocusSession) -> Unit) = viewModelScope.launch {
        val s = settingsStore.current()
        val session = focusController.start(s.focusMinutes, s.focusItem, s.focusItemSource, focusAllowed())
        onStarted(session)
    }

    fun endFocus(finished: Boolean = false) = viewModelScope.launch { focusController.end(finished) }

    fun markFocusItemDone(itemText: String?) = save {
        if (itemText.isNullOrBlank()) return@save
        val today = LocalDate.now()
        val match = agenda.value.firstOrNull {
            it.date == today && !it.done && it.source == ItemSource.Local &&
                (it.title == itemText || itemText.endsWith(": ${it.title}"))
        }
        if (match?.localId != null) {
            space.toggleEvent(match.localId)
            messages.trySend("Marked done.")
            return@save
        }
        val proj = projects.value.firstOrNull {
            it.name == itemText || itemText.startsWith("${it.name}: ")
        }
        if (proj != null) {
            space.setProjectStatus(proj.id, dev.personalspace.launcher.data.db.ProjectStatus.Shipped.name)
            messages.trySend("Marked ${proj.name} shipped.")
        }
    }

    // Held notifications.

    fun clearHeld() = save {
        val snapshot = held.value.toList()
        heldRepository.clear()
        if (snapshot.isNotEmpty()) {
            _undo.value = UndoAction("Cleared ${if (snapshot.size == 1) "1 notification" else "${snapshot.size} notifications"}") {
                heldRepository.restore(snapshot)
            }
        }
    }

    fun dismissHeld(packageName: String) = save {
        val snapshot = held.value.filter { it.packageName == packageName }
        heldRepository.dismissPackage(packageName)
        if (snapshot.isNotEmpty()) {
            _undo.value = UndoAction("Dismissed ${snapshot.first().appLabel}") {
                heldRepository.restore(snapshot)
            }
        }
    }

    fun openHeld(group: HeldGroup) = viewModelScope.launch {
        val intent = group.items.firstNotNullOfOrNull { NotificationBridge.intents[it.notificationKey] }
        val opened = intent?.let {
            try {
                it.send(); true
            } catch (_: Exception) {
                false
            }
        } ?: false
        if (!opened) {
            context.packageManager.getLaunchIntentForPackage(group.packageName)?.let {
                try {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
            }
        }
        heldRepository.dismissPackage(group.packageName)
    }

    // Personal space.

    fun addToday(title: String, date: LocalDate, colour: Int) = save { if (title.isNotBlank()) space.addEvent(title, date, colour) }
    fun toggleItem(item: AgendaItem) = save { if (item.source == ItemSource.Local) item.localId?.let { space.toggleEvent(it) } }
    fun removeItem(item: AgendaItem) = save {
        val id = item.localId ?: return@save
        val snapshot = space.event(id)
        space.deleteEvent(id)
        if (snapshot != null) {
            _undo.value = UndoAction("Removed \"${snapshot.title}\"") {
                space.saveEvent(snapshot.copy(id = 0))
            }
        }
    }
    fun saveEvent(event: EventEntity) = save { space.saveEvent(event) }
    suspend fun event(id: Long) = space.event(id)

    fun addNote(text: String) = save { if (text.isNotBlank()) space.addNote(text) }
    fun toggleNote(id: Long) = save { space.toggleNote(id) }
    fun removeNote(id: Long) = save {
        val snapshot = space.note(id)
        space.deleteNote(id)
        if (snapshot != null) {
            _undo.value = UndoAction("Removed note") {
                space.saveNote(snapshot.copy(id = 0))
            }
        }
    }
    fun saveNote(note: NoteEntity) = save { space.saveNote(note) }
    suspend fun note(id: Long) = space.note(id)

    fun saveProject(project: ProjectEntity) = save { space.saveProject(project) }
    fun removeProject(id: Long) = save {
        val snapshot = space.project(id)
        space.deleteProject(id)
        if (snapshot != null) {
            _undo.value = UndoAction("Removed \"${snapshot.name}\"") {
                space.saveProject(snapshot.copy(id = 0))
            }
        }
    }
    fun setProjectStatus(id: Long, status: String) = save { space.setProjectStatus(id, status) }
    suspend fun project(id: Long) = space.project(id)

    fun setRead(article: ArticleEntity, read: Boolean) = save { space.setRead(article.id, read) }

    fun openArticle(article: ArticleEntity) {
        setRead(article, true)
        openUrl(article.link)
    }

    fun openUrl(url: String) {
        if (url.isBlank()) return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            messages.trySend("No browser is available.")
        }
    }

    fun addFeed(url: String, title: String, colour: Int, done: (Boolean) -> Unit) = viewModelScope.launch {
        _syncing.value = true
        val result = space.addFeed(url, title, colour)
        _syncing.value = false
        if (result.isFailure) messages.trySend("The feed was added, but it could not refresh.")
        done(result.isSuccess)
    }

    fun removeFeed(id: Long) = save { space.removeFeed(id) }
    suspend fun feed(id: Long) = space.feed(id)

    fun retryFeed(id: Long, url: String?, done: (Boolean) -> Unit) = viewModelScope.launch {
        if (!url.isNullOrBlank()) space.updateFeedUrl(id, url)
        done(space.refreshFeed(id).isSuccess)
    }

    fun syncFeeds() = viewModelScope.launch {
        _syncing.value = true
        val failures = space.refreshFeeds()
        space.refreshCalendars()
        settingsStore.markRssChecked(System.currentTimeMillis())
        _syncing.value = false
        if (failures > 0) messages.trySend(if (failures == 1) "One feed could not refresh." else "$failures feeds could not refresh.")
    }

    fun addCalendar(provider: String, name: String, url: String, done: (Boolean) -> Unit) = viewModelScope.launch {
        _syncing.value = true
        val result = space.addCalendar(provider, name, url)
        _syncing.value = false
        done(result.isSuccess)
    }

    fun removeCalendar(id: Long) = save { space.removeCalendar(id) }
    suspend fun calendar(id: Long) = space.calendar(id)

    fun retryCalendar(id: Long, url: String?, done: (Boolean) -> Unit) = viewModelScope.launch {
        if (!url.isNullOrBlank()) space.updateCalendarUrl(id, url)
        done(space.refreshCalendar(id).isSuccess)
    }

    fun refreshPhoneCalendars() = viewModelScope.launch { space.refreshPhoneCalendars() }

    suspend fun searchContacts(query: String): List<ContactMatch> = contactsRepository.search(query)

    fun say(message: String) {
        messages.trySend(message)
    }

    private fun save(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (_: java.io.IOException) {
                messages.send("Could not save this change. Please try again.")
            }
        }
    }
}
