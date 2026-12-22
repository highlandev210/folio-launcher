package dev.personalspace.launcher.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import dev.personalspace.launcher.ui.Accent
import dev.personalspace.launcher.ui.LocalDesign
import dev.personalspace.launcher.ui.SurfaceCard
import dev.personalspace.launcher.ui.SurfaceStrong
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.R
import dev.personalspace.launcher.data.AgendaItem
import dev.personalspace.launcher.data.LaunchableApp
import dev.personalspace.launcher.data.LiveNotification
import dev.personalspace.launcher.data.db.ProjectStatus
import dev.personalspace.launcher.ui.Divider
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.DotAmber
import dev.personalspace.launcher.ui.DotBlue
import dev.personalspace.launcher.ui.DotViolet
import dev.personalspace.launcher.ui.Faint
import dev.personalspace.launcher.ui.GreyDot
import dev.personalspace.launcher.ui.Hairline
import dev.personalspace.launcher.ui.HOME_PAGE
import dev.personalspace.launcher.ui.Ink
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.Motion
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SPACE_PAGE
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Text
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.bottomBorder
import dev.personalspace.launcher.ui.tap
import dev.personalspace.launcher.ui.topBorder
import dev.personalspace.launcher.ui.ts
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@Composable
fun HomePager(viewModel: LauncherViewModel, nav: Nav) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val agenda by viewModel.agenda.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val s = settings ?: return
    val favourites = remember(apps, s.favourites) {
        val byId = apps.orEmpty().associateBy { it.id }
        s.favourites.mapNotNull(byId::get)
    }
    val today = LocalDate.now()
    val spaceEmpty = agenda.none { !it.date.isBefore(today) } && notes.isEmpty() && projects.isEmpty() && feeds.isEmpty()
    val homeEmpty = apps != null && favourites.isEmpty()
    val activeProjects = projects.count { it.status == ProjectStatus.Active.name }

    Box(Modifier.fillMaxSize().background(Paper)) {
        HorizontalPager(nav.pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            if (page == SPACE_PAGE) {
                if (spaceEmpty) SpaceEmptyPage(nav) else PersonalSpacePage(viewModel, nav)
            } else if (homeEmpty) {
                HomeEmptyPage(viewModel, nav)
            } else {
                LauncherHomePage(viewModel, nav, favourites, agenda.filter { it.date == today }, activeProjects)
            }
        }
        val dotsVisible = if (nav.pager.currentPage == SPACE_PAGE) !spaceEmpty else !homeEmpty
        if (dotsVisible) {
            val pagePos = nav.pager.currentPage + nav.pager.currentPageOffsetFraction
            Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 52.dp).height(44.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(2) { index ->
                    val progress = (if (index == 0) 1f - pagePos else pagePos).coerceIn(0f, 1f)
                    val color = lerp(Faint, Accent, progress)
                    Box(
                        Modifier.height(44.dp).tap { nav.home(index) }.padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.width(10.dp + (10.dp * progress)).height(2.dp).clip(LocalDesign.current.barShape).background(color))
                    }
                }
            }
        }
    }
}

@Composable
fun rememberNow(periodMillis: Long = 1_000): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(periodMillis - System.currentTimeMillis() % periodMillis)
        }
    }
    return now
}

@Composable
fun rememberBatteryPercent(): Int? {
    val context = LocalContext.current
    var percentage by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                percentage = if (level >= 0 && scale > 0) level * 100 / scale else null
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return percentage
}

@Composable
private fun LauncherHomePage(
    viewModel: LauncherViewModel,
    nav: Nav,
    favourites: List<LaunchableApp>,
    today: List<AgendaItem>,
    activeProjects: Int,
) {
    val now = rememberNow(60_000)
    val battery = rememberBatteryPercent()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val live by viewModel.live.collectAsStateWithLifecycle()
    val held by viewModel.held.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val focus = settings?.focus?.takeIf { it.endsAt > System.currentTimeMillis() }
    val open = today.filter { !it.done }
    val dragThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    var dragTotal by remember { mutableFloatStateOf(0f) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragTotal = 0f },
                    onVerticalDrag = { _, dragAmount -> dragTotal += dragAmount },
                    onDragEnd = {
                        when {
                            dragTotal > dragThresholdPx -> nav.go(Route.Search)
                            dragTotal < -dragThresholdPx -> nav.go(Route.Apps)
                        }
                        dragTotal = 0f
                    },
                    onDragCancel = { dragTotal = 0f },
                )
            },
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(24.dp))
                val design = LocalDesign.current
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Formats.longDate(now.toLocalDate()),
                        style = ts(28f, 300, lh = 1.15f, ls = -0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.size(44.dp).clip(design.buttonShape).tap { nav.go(Route.LauncherSettings) },
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(design.buttonShape)
                                .background(if (design.useTonalCards) SurfaceStrong else Paper)
                                .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Hairline, design.buttonShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(painterResource(R.drawable.ic_gear), "Launcher settings", Modifier.size(14.dp), colorFilter = ColorFilter.tint(Muted))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val metaStyle = ts(14f, 300, Muted, lh = 1.4286f, tnum = true)
                    val batteryText = battery?.let { "$it% battery" }
                    if (batteryText != null) {
                        Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
                            Text(batteryText, style = metaStyle, maxLines = 1)
                        }
                    }
                    if (batteryText != null && usage.granted) {
                        Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            Text("·", style = metaStyle)
                        }
                    }
                    if (usage.granted) {
                        Box(
                            Modifier.heightIn(min = 44.dp).tap { nav.go(Route.ScreenTime) },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text("${Formats.duration(usage.todayTotal)} today", style = metaStyle, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                TodayCard(open.firstOrNull() ?: today.firstOrNull(), open.size, activeProjects) { nav.home(SPACE_PAGE) }
                // Flexible space sits above favourites so the most-tapped apps rest in the thumb zone.
                Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    favourites.forEach { app ->
                        FavouriteRow(app, live.filter { it.packageName == app.packageName }, { nav.launch(app) }, { nav.appSheet(app) })
                    }
                }
                Spacer(Modifier.height(48.dp))
            }
        }
        val design = LocalDesign.current
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (design.useTonalCards) 16.dp else 0.dp, vertical = if (design.useTonalCards) 8.dp else 0.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(if (design.useTonalCards) 56.dp else 48.dp)
                    .then(
                        if (design.useTonalCards) Modifier.clip(design.buttonShape).background(SurfaceCard).padding(horizontal = 20.dp)
                        else Modifier.padding(horizontal = 20.dp),
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomLink(
                    if (held.isEmpty()) "Held" else "${held.size} held",
                    if (held.isEmpty()) GreyDot else DotAmber, Modifier.weight(1f),
                ) { nav.go(Route.Held) }
                BottomLink(
                    if (focus != null) "Focus · ${Formats.minutesLeft(focus.endsAt)}" else "Focus",
                    DotBlue, Modifier.weight(1f), Alignment.CenterHorizontally,
                ) { nav.go(if (focus != null) Route.FocusRunning else Route.FocusStart) }
                BottomLink("All apps", null, Modifier.weight(1f), Alignment.End) { nav.go(Route.Apps) }
            }
        }
    }
}

@Composable
private fun BottomLink(
    label: String,
    dot: androidx.compose.ui.graphics.Color?,
    modifier: Modifier,
    alignment: Alignment.Horizontal = Alignment.Start,
    onClick: () -> Unit,
) {
    Box(modifier, contentAlignment = when (alignment) {
        Alignment.End -> Alignment.CenterEnd
        Alignment.CenterHorizontally -> Alignment.Center
        else -> Alignment.CenterStart
    }) {
        Row(
            Modifier.heightIn(min = 48.dp).tap(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (dot != null) Dot(dot, 6.dp)
            Text(label, style = ts(15f, 300, lh = 1.4667f, tnum = true), maxLines = 1)
        }
    }
}

@Composable
private fun TodayCard(item: AgendaItem?, open: Int, active: Int, onClick: () -> Unit) {
    val design = LocalDesign.current
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (design.useTonalCards) Modifier.clip(design.cardShape).background(SurfaceCard).tap(onClick = onClick).padding(16.dp)
                else Modifier.topBorder().bottomBorder().tap(onClick = onClick).padding(top = 15.dp, bottom = 15.dp),
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Blue marks "today" here, as in personal space's "1 today"; the item keeps its own colour there.
            Dot(if (item != null) DotBlue else GreyDot, 8.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                item?.title ?: "Nothing scheduled",
                style = ts(16f, 300, if (item != null) Ink else Muted, lh = 1.375f),
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(if (item != null) item.start?.let { Formats.shortTime(it) } ?: "Today" else "Today", style = Type.small)
        }
        Text(
            "$open today · $active active · open personal space",
            style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true),
            modifier = Modifier.padding(start = 18.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FavouriteRow(app: LaunchableApp, live: List<LiveNotification>, onOpen: () -> Unit, onOptions: () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = 44.dp).tap(onLongClick = onOptions, onClick = onOpen), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(app.label, style = ts(28f, 300, lh = 1.2f, ls = -0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false))
            if (live.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text("${live.size}", style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true), modifier = Modifier.padding(bottom = 2.dp))
            }
        }
        live.firstOrNull()?.let { latest ->
            val line = listOf(latest.title, latest.text).filter { it.isNotBlank() }.joinToString(": ")
            if (line.isNotBlank()) {
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(DotViolet, 6.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(line, style = ts(14f, 300, Muted, lh = 1.4286f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Home with no favourites: calm empty state with 1-tap starter suggestions and settings gear. */
@Composable
private fun HomeEmptyPage(viewModel: LauncherViewModel, nav: Nav) {
    val now = rememberNow(60_000)
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val agenda by viewModel.agenda.collectAsStateWithLifecycle()
    val held by viewModel.held.collectAsStateWithLifecycle()
    val today = agenda.count { it.date == now.toLocalDate() && !it.done }
    val starterLabels = listOf("Phone", "Messages", "Camera", "Maps", "Notes", "Browser")
    val starters = remember(apps) {
        val list = apps.orEmpty().filter { !it.isSelf }
        val matched = starterLabels.mapNotNull { label -> list.firstOrNull { it.label.equals(label, ignoreCase = true) } }
        (matched + list.filter { it !in matched }).distinctBy { it.id }.take(6)
    }
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                Formats.longDate(now.toLocalDate()),
                style = ts(24f, 300, lh = 1.2f, ls = -0.5f),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val design = LocalDesign.current
            Box(Modifier.size(44.dp).clip(design.buttonShape).tap { nav.go(Route.LauncherSettings) }, contentAlignment = Alignment.CenterEnd) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(design.buttonShape)
                        .background(if (design.useTonalCards) SurfaceStrong else Paper)
                        .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Hairline, design.buttonShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_gear), "Launcher settings", Modifier.size(14.dp), colorFilter = ColorFilter.tint(Muted))
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("A little space.", style = Type.screenTitle)
            Text("Tap an app below to pin it to Home, or pick from All apps.", style = Type.bodyMuted)
            if (starters.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    starters.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { app ->
                                SpaceButton("+ ${app.label}", { viewModel.favourite(app, true) }, Modifier.weight(1f), height = 44.dp, paddingH = 12.dp)
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                SpaceButton("Choose favourites", { nav.go(Route.AddFavourite) }, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(4.dp))
            Divider()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ListRow("Today", if (today == 0) "Nothing scheduled" else "$today today", onClick = { nav.home(SPACE_PAGE) })
                ListRow("Held", if (held.isEmpty()) "All caught up" else "${held.size} held", onClick = { nav.go(Route.Held) })
            }
        }
        Spacer(Modifier.height(12.dp))
        SpaceButton("All apps", { nav.go(Route.Apps) }, Modifier.fillMaxWidth(), solid = true, height = 48.dp)
    }
}

/** Personal space with nothing in it yet. */
@Composable
private fun SpaceEmptyPage(nav: Nav) {
    val now = rememberNow(60_000)
    P1Screen(
        title = "personal space",
        subtitle = "${Formats.greeting(now.hour)}. A clear day ahead.",
        onBack = null,
        actions = { SpaceButton("Home →", { nav.home(HOME_PAGE) }, Modifier.fillMaxWidth(), height = 48.dp) },
    ) {
        Text("Today", style = ts(24f, 400, ls = -0.5f))
        Text("Nothing scheduled.", style = Type.bodyMuted)
        SpaceButton("Add an event", { nav.go(Route.EventEditor(null)) }, Modifier.fillMaxWidth())
        Divider()
        Text("Working notes", style = ts(18f, 400))
        SpaceButton("Write a note", { nav.go(Route.NoteEditor(null)) }, Modifier.fillMaxWidth())
        Divider()
        Text("In flight", style = ts(18f, 400))
        Text("Start with one project.", style = Type.bodyMuted)
        SpaceButton("Add a project", { nav.go(Route.ProjectEditor(null)) }, Modifier.fillMaxWidth())
    }
}
