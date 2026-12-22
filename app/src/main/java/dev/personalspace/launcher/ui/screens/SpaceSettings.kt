package dev.personalspace.launcher.ui.screens

import android.content.Intent
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import dev.personalspace.launcher.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.data.AppThemeStyle
import dev.personalspace.launcher.data.ThemeMode
import dev.personalspace.launcher.data.db.CalendarEntity
import dev.personalspace.launcher.data.db.FeedEntity
import dev.personalspace.launcher.data.db.ProjectStatus
import androidx.compose.ui.draw.clip
import dev.personalspace.launcher.ui.LocalDesign
import dev.personalspace.launcher.ui.SurfaceCard
import dev.personalspace.launcher.ui.Divider
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.DotGreen
import dev.personalspace.launcher.ui.FieldInput
import dev.personalspace.launcher.ui.GreyDot
import dev.personalspace.launcher.ui.Hairline
import dev.personalspace.launcher.ui.Ink
import dev.personalspace.launcher.ui.ItemColours
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.Placeholder
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SPACE_PAGE
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.bottomBorder
import dev.personalspace.launcher.ui.tap
import dev.personalspace.launcher.ui.topBorder
import dev.personalspace.launcher.ui.ts
import java.time.LocalDate

private data class Provider(val name: String, val description: String, val help: String)

private val providers = listOf(
    Provider(
        "Google Calendar", "Sync events from a Google account or private iCal address.",
        "In Google Calendar on the web, open the calendar's settings and copy its secret address in iCal format.",
    ),
    Provider(
        "Apple Calendar", "Connect an iCloud webcal address or import a .ics export.",
        "In Calendar on a Mac or iCloud.com, share the calendar publicly and copy its webcal address.",
    ),
    Provider(
        "Outlook / Microsoft 365", "Pull work or personal calendar blocks from Microsoft 365.",
        "In Outlook on the web, open Settings, Calendar, Shared calendars, publish a calendar and copy the ICS link.",
    ),
    Provider(
        "Custom .ics Feed", "Subscribe to any read-only .ics or webcal calendar feed.",
        "Paste any .ics or webcal address.",
    ),
)

private val tabs = listOf("Connectors", "RSS Feeds", "Preferences")

@Composable
fun SpaceSettingsScreen(viewModel: LauncherViewModel, nav: Nav, initialTab: Int) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val agenda by viewModel.agenda.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val calendars by viewModel.calendars.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val access by viewModel.access.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val connected = calendars.size + if (access.calendar) 1 else 0
    val close = { nav.back(); nav.home(SPACE_PAGE) }

    Column(
        Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
    ) {
        SpaceHeader(
            "personal space", agenda.count { it.date == today && !it.done },
            projects.count { it.status == ProjectStatus.Active.name }, gearInverted = true, onTitle = close, onGear = close,
        )
        Spacer(Modifier.height(24.dp))
        Text("Settings", style = Type.settingsTitle)
        Spacer(Modifier.height(12.dp))
        Text("Manage calendar connectors, RSS subscriptions, and workspace preferences.", style = Type.bodyMuted)
        Spacer(Modifier.height(24.dp))
        SlidingTabs(
            labels = tabs.mapIndexed { index, label ->
                label to when (index) { 0 -> connected; 1 -> feeds.size; else -> null }
            },
            selectedIndex = tab,
            onSelect = { tab = it },
        )
        Spacer(Modifier.height(32.dp))
        when (tab) {
            0 -> ConnectorsTab(viewModel, nav, calendars, access.calendar, connected)
            1 -> FeedsTab(viewModel, nav, feeds)
            else -> PreferencesTab(viewModel, nav)
        }
    }
}

@Composable
private fun ConnectorsTab(viewModel: LauncherViewModel, nav: Nav, calendars: List<CalendarEntity>, phone: Boolean, connected: Int) {
    Text("Connectors", style = Type.section)
    Spacer(Modifier.height(4.dp))
    Text("Calendar connections are stored locally on this phone. Connect an account or import an .ics file.", style = Type.labelMuted)
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(if (connected > 0) DotGreen else GreyDot, 8.dp)
        Spacer(Modifier.width(8.dp))
        Text("$connected connected", style = Type.labelMuted)
    }
    Spacer(Modifier.height(24.dp))
    Column(Modifier.fillMaxWidth().bottomBorder()) {
        providers.forEach { provider ->
            val mine = calendars.filter { it.provider == provider.name }
            val phoneHere = provider.name == "Google Calendar" && phone
            Column(Modifier.fillMaxWidth().topBorder().padding(top = 21.dp, bottom = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (mine.isNotEmpty() || phoneHere) DotGreen else GreyDot, 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(provider.name, style = Type.subhead)
                }
                // The design's block: 21, a 28 title, 3.8, the description, 16.2, a 40 button, 20 (177 for two lines).
                Spacer(Modifier.height(3.8.dp))
                Text(provider.description, style = ts(16f, 300, Muted, lh = 1.5f))
                if (phoneHere) {
                    Spacer(Modifier.height(12.dp))
                    Text("Phone calendars · on", style = Type.label)
                }
                mine.forEach { calendar ->
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).tap { if (calendar.lastError != null) nav.go(Route.CalendarError(calendar.id)) }) {
                            Text(calendar.name, style = Type.label)
                            Text(
                                when {
                                    calendar.lastError != null -> "Refresh failed"
                                    calendar.lastChecked != null -> "Updated ${Formats.clock(calendar.lastChecked)}"
                                    else -> "Waiting to refresh"
                                },
                                style = Type.small,
                            )
                        }
                        SmallAction("Refresh") { viewModel.retryCalendar(calendar.id, null) { ok -> if (!ok) nav.go(Route.CalendarError(calendar.id)) } }
                        SmallAction("Remove") { viewModel.removeCalendar(calendar.id) }
                    }
                }
                Spacer(Modifier.height(16.2.dp))
                SpaceButton(if (mine.isEmpty() && !phoneHere) "Connect" else "Add another", { nav.go(Route.ConnectCalendar(provider.name)) },
                    height = 40.dp, style = ts(14f, 400))
            }
        }
    }
}

@Composable
private fun FeedsTab(viewModel: LauncherViewModel, nav: Nav, feeds: List<FeedEntity>) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val interval = settings?.rssIntervalMinutes ?: 60
    // A feed added or retried on its own also counts as a check.
    val last = maxOf(settings?.lastRssCheck ?: 0L, feeds.maxOfOrNull { it.lastChecked ?: 0L } ?: 0L)
    var url by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var colour by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }

    Text("RSS Feeds", style = Type.section)
    Spacer(Modifier.height(4.dp))
    Text(
        intervalLabel(interval) + if (last > 0) " (last checked ${Formats.clock(last)})." else ".",
        style = Type.labelMuted,
    )
    Spacer(Modifier.height(16.dp))
    SpaceButton(if (syncing) "Syncing…" else "Sync now", { viewModel.syncFeeds() }, height = 40.dp,
        style = ts(14f, 400), textColor = Muted, enabled = !syncing)
    Spacer(Modifier.height(32.dp))
    Column(Modifier.fillMaxWidth().topBorder().bottomBorder().padding(vertical = 17.dp)) {
        Text("Refresh interval", style = ts(17f, 400))
        Text("How often subscribed feeds check for new items.", style = Type.labelMuted)
        Spacer(Modifier.height(16.dp))
        Box {
            Row(
                Modifier.height(40.dp).border(1.dp, Hairline).background(Paper).tap { menu = true }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(intervalOptions.first { it.first == interval }.second, style = Type.label)
                Spacer(Modifier.width(12.dp))
                Text("▾", style = Type.small)
            }
            DropdownMenu(
                expanded = menu, onDismissRequest = { menu = false }, containerColor = Paper,
                shape = RectangleShape, border = BorderStroke(1.dp, Hairline), tonalElevation = 0.dp, shadowElevation = 2.dp,
            ) {
                intervalOptions.forEach { (minutes, label) ->
                    DropdownMenuItem(text = { Text(label, style = Type.label) }, onClick = { menu = false; viewModel.setRssInterval(minutes) })
                }
            }
        }
    }
    Spacer(Modifier.height(32.dp))
    val design = LocalDesign.current
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (design.useTonalCards) Modifier.clip(design.cardShape).background(SurfaceCard).padding(20.dp)
                else Modifier.border(1.dp, Hairline, design.cardShape).padding(21.dp),
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Feed URL (RSS or Atom)", style = Type.small)
        UnderlineInput(url, { url = it }, "https://example.com/feed.xml", KeyboardType.Uri)
        Spacer(Modifier.height(12.dp))
        Text("Title (optional)", style = Type.small)
        UnderlineInput(title, { title = it }, "e.g. Daring Fireball")
        Spacer(Modifier.height(12.dp))
        Text("Indicator color", style = Type.small)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ItemColours.forEachIndexed { index, c -> ColourDot(c, index == colour) { colour = index } }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            SpaceButton(if (syncing) "Adding…" else "Add feed", {
                if (url.isNotBlank()) viewModel.addFeed(url, title, colour) { url = ""; title = "" }
            }, solid = true, height = 40.dp, style = ts(14f, 400), enabled = url.isNotBlank() && !syncing)
        }
    }
    Spacer(Modifier.height(32.dp))
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().bottomBorder()) {
        feeds.forEach { feed ->
            val count = articles.count { it.feedId == feed.id }
            Row(Modifier.fillMaxWidth().topBorder().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).tap { if (feed.lastError != null) nav.go(Route.RssError(feed.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(ItemColours.getOrElse(feed.colour) { ItemColours[0] }, 8.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(feed.title.ifBlank { feed.url }, style = ts(17f, 400), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(10.dp))
                        Text(if (feed.lastError != null) "Refresh failed" else Formats.plural(count, "item"), style = Type.small)
                    }
                    Text(feed.url, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 18.dp))
                }
                SmallAction("Remove", 1f) { viewModel.removeFeed(feed.id) }
            }
        }
    }
}

private val intervalOptions = listOf(
    60 to "Every hour", 180 to "Every 3 hours", 360 to "Every 6 hours", 1440 to "Once a day", 0 to "Only when I sync",
)

@Composable
private fun UnderlineInput(value: String, onValue: (String) -> Unit, placeholder: String, type: KeyboardType = KeyboardType.Text) {
    BasicTextField(
        value = value, onValueChange = onValue, singleLine = true, textStyle = ts(16f, 300, lh = 1.5f), cursorBrush = SolidColor(Ink),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth().heightIn(min = 41.dp).bottomBorder(),
        decorationBox = { inner ->
            Box(Modifier.padding(vertical = 8.5.dp)) {
                if (value.isEmpty()) Text(placeholder, style = ts(16f, 300, Placeholder, lh = 1.5f))
                inner()
            }
        },
    )
}

@Composable
private fun ColourDot(colour: Color, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).tap(onClick = onClick), contentAlignment = Alignment.Center) {
        if (selected) Box(Modifier.size(21.dp).border(1.dp, Ink, CircleShape).padding(2.8.dp).background(colour, CircleShape))
        else Box(Modifier.size(14.dp).alpha(0.55f).background(colour, CircleShape))
    }
}

@Composable
private fun PreferencesTab(viewModel: LauncherViewModel, nav: Nav) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    Text("Preferences", style = Type.section)
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().bottomBorder()) {
        Column(Modifier.fillMaxWidth().topBorder().padding(vertical = 17.dp)) {
            Text("Theme", style = ts(17f, 400))
            Text(
                when (s.themeStyle) {
                    AppThemeStyle.Editorial -> "Swiss paper and ink with hairline rules."
                    AppThemeStyle.Expressive -> "Material 3 Expressive with dynamic colours and pills."
                    AppThemeStyle.Warm -> "Warm cream paper with gentle rounded corners."
                },
                style = Type.labelMuted,
            )
            Spacer(Modifier.height(16.dp))
            val styles = listOf(AppThemeStyle.Editorial, AppThemeStyle.Expressive, AppThemeStyle.Warm)
            dev.personalspace.launcher.ui.HugChoices(
                listOf("Editorial", "Expressive", "Warm"),
                styles.indexOf(s.themeStyle),
                { viewModel.setThemeStyle(styles[it]) },
                mutedUnselected = true,
            )
        }
        Column(Modifier.fillMaxWidth().topBorder().padding(vertical = 17.dp)) {
            Text("Appearance", style = ts(17f, 400))
            Text(
                when (s.themeMode) {
                    ThemeMode.System -> "Follows your phone's light or dark setting."
                    ThemeMode.Light -> "Always light mode."
                    ThemeMode.Dark -> "Always dark mode."
                },
                style = Type.labelMuted,
            )
            Spacer(Modifier.height(16.dp))
            val modes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark)
            dev.personalspace.launcher.ui.HugChoices(
                listOf("System", "Light", "Dark"),
                modes.indexOf(s.themeMode),
                { viewModel.setThemeMode(modes[it]) },
                mutedUnselected = true,
            )
        }
        Column(Modifier.fillMaxWidth().topBorder().padding(vertical = 17.dp)) {
            Text("Week starts on", style = ts(17f, 400))
            Text("First column shown in the monthly calendar grid.", style = Type.labelMuted)
            Spacer(Modifier.height(16.dp))
            dev.personalspace.launcher.ui.HugChoices(listOf("Sunday", "Monday"), if (s.weekStartsMonday) 1 else 0,
                { viewModel.setWeekStartsMonday(it == 1) }, mutedUnselected = true)
        }
        Column(Modifier.fillMaxWidth().topBorder().padding(vertical = 17.dp)) {
            Text("Show completed items", style = ts(17f, 400))
            Text("Keep checked-off items visible in Today and Coming up.", style = Type.labelMuted)
            Spacer(Modifier.height(16.dp))
            SpaceButton(if (s.showCompleted) "Showing" else "Hidden", { viewModel.setShowCompleted(!s.showCompleted) },
                solid = s.showCompleted, height = 40.dp, textColor = if (s.showCompleted) null else Muted)
        }
        Column(Modifier.fillMaxWidth().topBorder().padding(vertical = 17.dp)) {
            Text("Launcher settings", style = ts(17f, 400))
            Text("Favourites, hidden apps, permissions, pauses, held notifications and home app.", style = Type.labelMuted)
            Spacer(Modifier.height(16.dp))
            SpaceButton("Open launcher settings", { nav.go(Route.LauncherSettings) }, height = 40.dp)
        }
    }
}

@Composable
fun ConnectCalendarScreen(viewModel: LauncherViewModel, nav: Nav, providerName: String) {
    val provider = providers.find { it.name == providerName } ?: providers.last()
    val access by viewModel.access.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val connect = {
        if (url.isNotBlank()) viewModel.addCalendar(provider.name, name.ifBlank { provider.name }, url) { ok ->
            if (ok) nav.back() else failed = true
        }
    }
    // An exported .ics file: kept readable so the calendar refreshes from it like an address.
    val context = LocalContext.current
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            viewModel.addCalendar(provider.name, name.ifBlank { provider.name }, uri.toString()) { ok ->
                if (ok) nav.back() else failed = true
            }
        }
    }
    P1Screen(
        title = provider.name,
        subtitle = if (failed) "The calendar was saved, but it could not refresh." else "Connect with an .ics address or file.",
        onBack = { nav.back() },
        actions = {
            SpaceButton(if (syncing) "Connecting…" else "Connect", { connect() }, Modifier.fillMaxWidth(), solid = true, enabled = url.isNotBlank() && !syncing)
            SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth())
        },
    ) {
        Text(provider.help, style = Type.bodyMuted)
        FieldInput("Calendar address", url, { url = it; failed = false }, "https://example.com/calendar.ics", keyboardType = KeyboardType.Uri)
        FieldInput("Name · optional", name, { name = it }, provider.name)
        SpaceButton("Import an .ics file", { importFile.launch(arrayOf("text/calendar", "text/x-vcalendar", "application/octet-stream", "text/plain")) },
            Modifier.fillMaxWidth(), enabled = !syncing)
        if (provider.name == "Google Calendar") {
            Divider()
            ListRow("Phone calendars", if (access.calendar) "On" else "Off", onClick = {
                if (!access.calendar) nav.go(Route.CalendarDenied)
            })
            Text("Calendars already synced to this phone appear in personal space when calendar access is on.", style = Type.labelMuted)
        }
    }
}

@Composable
fun CalendarErrorScreen(viewModel: LauncherViewModel, nav: Nav, id: Long) {
    var calendar by remember { mutableStateOf<CalendarEntity?>(null) }
    var url by rememberSaveable { mutableStateOf("") }
    var trying by remember { mutableStateOf(false) }
    LaunchedEffect(id) {
        calendar = viewModel.calendar(id)
        if (url.isEmpty()) url = calendar?.url.orEmpty()
    }
    P1Screen(
        title = "Connectors",
        subtitle = "Calendar could not refresh.",
        onBack = { nav.back() },
        actions = { SpaceButton("Done", { nav.back() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        Column { ListRow(calendar?.name ?: "Calendar", ".ics address") }
        Text("Check the calendar address and your connection, then try again.", style = Type.bodyMuted)
        FieldInput("Calendar address", url, { url = it }, "https://example.com/calendar.ics", keyboardType = KeyboardType.Uri)
        SpaceButton(if (trying) "Trying…" else "Try again", {
            trying = true
            viewModel.retryCalendar(id, url) { ok -> trying = false; if (ok) nav.back() else viewModel.say("The calendar still could not refresh.") }
        }, Modifier.fillMaxWidth(), enabled = !trying)
        Divider()
        Text("Your previously loaded events stay in view.", style = Type.labelMuted)
    }
}

@Composable
fun RssErrorScreen(viewModel: LauncherViewModel, nav: Nav, id: Long) {
    var feed by remember { mutableStateOf<FeedEntity?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf("") }
    var trying by remember { mutableStateOf(false) }
    LaunchedEffect(id) {
        feed = viewModel.feed(id)
        if (url.isEmpty()) url = feed?.url.orEmpty()
    }
    val retry = {
        trying = true
        viewModel.retryFeed(id, if (editing) url else null) { ok ->
            trying = false
            if (ok) nav.back() else viewModel.say("The feed still could not refresh.")
        }
    }
    P1Screen(
        title = "RSS Feeds",
        subtitle = "One feed could not refresh.",
        onBack = { nav.back() },
        actions = { SpaceButton("Done", { nav.back() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        Text("Reading", style = ts(18f, 400))
        Column { ListRow(feed?.title?.ifBlank { null } ?: feed?.url ?: "Feed", "Refresh failed") }
        Text("The feed could not be reached. Your saved articles are still available.", style = Type.bodyMuted)
        if (editing) FieldInput("Feed address", url, { url = it }, "https://example.com/feed.xml", keyboardType = KeyboardType.Uri)
        SpaceButton(if (trying) "Trying…" else "Try again", { retry() }, Modifier.fillMaxWidth(), enabled = !trying)
        if (!editing) SpaceButton("Edit feed address", { editing = true }, Modifier.fillMaxWidth())
        Divider()
        val checked = feed?.lastChecked
        Text(
            if (checked != null) "Last checked · ${Formats.relativeDay(java.time.Instant.ofEpochMilli(checked).atZone(java.time.ZoneId.systemDefault()).toLocalDate())}, ${Formats.clock(checked)}" else "Not checked yet",
            style = ts(12f, 300, Muted),
        )
    }
}

@Composable
fun CalendarDeniedScreen(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.refresh()
        if (granted) {
            viewModel.refreshPhoneCalendars(); nav.back()
        } else {
            dev.personalspace.launcher.data.Access.open(context, dev.personalspace.launcher.data.Access.appInfo(context))
        }
    }
    P1Screen(
        title = "Phone calendars",
        subtitle = "Calendar access is off.",
        onBack = { nav.back() },
        actions = {
            SpaceButton("Allow calendar", { request.launch(Manifest.permission.READ_CALENDAR) }, Modifier.fillMaxWidth(), solid = true)
            SpaceButton("Later", { nav.back() }, Modifier.fillMaxWidth())
        },
    ) {
        Text("Bring your day into view.", style = ts(24f, 300, ls = -0.5f))
        Text("Allow calendar access to show your phone’s events in personal space.", style = Type.bodyMuted)
        SpaceButton("Use an .ics address instead", { nav.replace(Route.ConnectCalendar("Custom .ics Feed")) }, Modifier.fillMaxWidth())
    }
}
