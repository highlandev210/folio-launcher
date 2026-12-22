package dev.personalspace.launcher.ui.screens

import android.provider.Telephony
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.data.Access
import dev.personalspace.launcher.data.Delivery
import dev.personalspace.launcher.data.HoldMode
import dev.personalspace.launcher.data.LaunchableApp
import dev.personalspace.launcher.data.db.ProjectStatus
import androidx.compose.ui.draw.clip
import dev.personalspace.launcher.ui.Accent
import dev.personalspace.launcher.ui.BarFill
import dev.personalspace.launcher.ui.CapsLabel
import dev.personalspace.launcher.ui.Choices
import dev.personalspace.launcher.ui.Divider
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.DotAmber
import dev.personalspace.launcher.ui.DotBlue
import dev.personalspace.launcher.ui.DotRose
import dev.personalspace.launcher.ui.FieldValue
import dev.personalspace.launcher.ui.GreyDot
import dev.personalspace.launcher.ui.Ink
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.LocalDesign
import dev.personalspace.launcher.ui.LocalReducedMotion
import dev.personalspace.launcher.ui.Motion
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SPACE_PAGE
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Success
import dev.personalspace.launcher.ui.Text
import dev.personalspace.launcher.ui.Track
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.tap
import dev.personalspace.launcher.ui.topBorder
import dev.personalspace.launcher.ui.ts
import java.time.Duration
import java.time.LocalDate
import kotlin.math.roundToInt
import java.time.ZonedDateTime

private fun deliveryLine(mode: HoldMode): Pair<String, String?> {
    val next = Delivery.next(mode) ?: return "Holding is off." to "Notifications arrive as usual."
    val left = Duration.between(ZonedDateTime.now(), next).toMillis().coerceAtLeast(0)
    val inText = "Next delivery in ${Formats.duration(left)}."
    return when (mode) {
        HoldMode.Hourly -> "Delivered every hour." to inText
        else -> "Delivered at ${Delivery.slots.joinToString(" and ") { Formats.shortTime(it) }}." to inText
    }
}

@Composable
fun HeldScreen(viewModel: LauncherViewModel, nav: Nav) {
    val groups by viewModel.heldGroups.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val access by viewModel.access.collectAsStateWithLifecycle()
    rememberNow(60_000)
    val mode = settings?.holdMode ?: HoldMode.TwiceDaily
    if (groups.isEmpty()) {
        if (!access.notificationListener) {
            HeldDeniedScreen(nav)
            return
        }
        val next = Delivery.next(mode)
        P1Screen(
            title = "Held",
            subtitle = "All caught up.",
            onBack = { nav.back() },
            actions = { SpaceButton("Back to Home", { nav.home() }, Modifier.fillMaxWidth(), solid = true) },
        ) {
            Text("Nothing waiting.", style = Type.screenTitle)
            Text(
                if (next != null) "Your next delivery is at ${Formats.shortTime(next.toLocalTime())}." else "Holding is off. Notifications arrive as usual.",
                style = Type.bodyMuted,
            )
            Divider()
            Text("Calls, chosen contacts and two-factor codes ring through.", style = Type.labelMuted)
        }
        return
    }
    val (line1, line2) = deliveryLine(mode)
    CapturedScreen(scroll = true) {
        CapturedHeader("Held", "Clear all") { viewModel.clearHeld() }
        Spacer(Modifier.height(8.dp))
        Text(line1, style = ts(17f, 300, Muted, tnum = true))
        if (line2 != null) Text(line2, style = ts(17f, 300, Muted, tnum = true))
        Spacer(Modifier.height(22.dp))
        groups.forEachIndexed { index, group ->
            Column(
                Modifier.fillMaxWidth().heightIn(min = 75.dp).topBorder()
                    .tap(onLongClick = { viewModel.dismissHeld(group.packageName) }) { viewModel.openHeld(group) }
                    .padding(top = 14.8.dp, bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (index == 0) DotAmber else GreyDot, 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(group.appLabel, style = ts(17f, 300, lh = 1.4118f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false))
                        if (group.items.size > 1) {
                            Spacer(Modifier.width(10.dp))
                            Text("${group.items.size}", style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(Formats.clock(group.latest.postedAt), style = ts(12f, 300, Muted, lh = 1.3333f, tnum = true))
                }
                // Repeats of the same notification read once.
                val summary = group.items.map { listOf(it.title, it.text).filter(String::isNotBlank).joinToString(", ") }
                    .filter(String::isNotBlank).distinct().take(3).joinToString(" · ")
                if (summary.isNotBlank()) {
                    Text(summary, style = ts(14f, 300, Muted, lh = 1.4286f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 18.dp, top = 2.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth().topBorder().padding(top = 18.8.dp)) {
            CapsLabel("Always rings through")
            Spacer(Modifier.height(8.dp))
            Text("Phone, Messages from favourites, alarms.", style = Type.body)
            Text(
                "Notification settings", style = Type.labelMuted,
                modifier = Modifier.heightIn(min = 44.dp).tap { nav.go(Route.LauncherSettings) }.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun HeldDeniedScreen(nav: Nav) {
    val context = LocalContext.current
    P1Screen(
        title = "Held",
        subtitle = "Notification access is off.",
        onBack = { nav.back() },
        actions = {
            SpaceButton("Open settings", { Access.open(context, Access.listenerSettings(context), Access.appInfo(context)) },
                Modifier.fillMaxWidth(), solid = true)
            SpaceButton("Later", { nav.home() }, Modifier.fillMaxWidth())
        },
    ) {
        Text("Choose when to catch up.", style = ts(24f, 300, ls = -0.5f))
        Text("Allow notification access to hold notifications and show message previews here.", style = Type.bodyMuted)
        SpaceButton("How to allow restricted settings", { nav.showRestricted() }, Modifier.fillMaxWidth())
    }
}

@Composable
fun FocusStartScreen(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val access by viewModel.access.collectAsStateWithLifecycle()
    val s = settings ?: return
    if (s.focus != null && s.focus.endsAt > System.currentTimeMillis()) {
        LaunchedEffect(Unit) { nav.replace(Route.FocusRunning) }
        return
    }
    val durations = listOf(25, 45, 60)
    val allowed = viewModel.focusAllowed()
    P1Screen(
        title = "Start Focus",
        subtitle = "Make room for one thing.",
        onBack = { nav.back() },
        actions = {
            SpaceButton("Start ${s.focusMinutes} min Focus", {
                viewModel.startFocus { nav.replace(Route.FocusRunning) }
            }, Modifier.fillMaxWidth(), solid = true)
        },
    ) {
        FieldValue("Working on", s.focusItem ?: "Nothing chosen", { nav.go(Route.FocusItem) }, isPlaceholder = s.focusItem == null)
        SpaceButton("Choose an item", { nav.go(Route.FocusItem) }, Modifier.fillMaxWidth())
        Text("Duration", style = Type.labelMuted)
        Choices(durations.map { "$it min" }, durations.indexOf(s.focusMinutes), { viewModel.setFocusMinutes(durations[it]) })
        Column { ListRow("Allowed apps", Formats.plural(allowed.size, "app"), onClick = { nav.go(Route.FocusApps) }) }
        if (access.dnd) {
            Text("Do Not Disturb turns on during Focus.", style = Type.labelMuted)
        } else {
            Text(
                "Allow Do Not Disturb access to silence alerts during Focus.", style = Type.labelMuted,
                modifier = Modifier.tap { Access.open(context, Access.dndSettings()) },
            )
        }
    }
}

@Composable
fun FocusAppsScreen(viewModel: LauncherViewModel, nav: Nav) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    val allowed = viewModel.focusAllowed()
    // Allowed apps first in Home order, then the rest by name. Fixed on entry so rows do not jump when toggled.
    val order = remember(apps) { focusOrder(apps.orEmpty().filter { it.id !in s.hidden || it.id in allowed }, allowed, s.favourites) }
    P1Screen(
        title = "Allowed apps",
        subtitle = "Choose what you can open during Focus.",
        onBack = { nav.back() },
        actions = { SpaceButton("Done", { nav.back() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            order.forEach { app ->
                ListRow(app.label, if (app.id in allowed) "Allowed" else "Not allowed", onClick = { viewModel.toggleFocusAllowed(app) })
            }
        }
    }
}

@Composable
fun FocusItemScreen(viewModel: LauncherViewModel, nav: Nav) {
    val agenda by viewModel.agenda.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val names = projects.associate { it.id to it.name }
    val todays = agenda.filter { it.date == today && !it.done }
    val active = projects.filter { it.status == ProjectStatus.Active.name }
    val choose: (String, String) -> Unit = { item, source -> viewModel.setFocusItem(item, source); nav.back() }
    P1Screen(
        title = "Working on",
        subtitle = "Choose an item from personal space.",
        onBack = { nav.back() },
        actions = { SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth()) },
    ) {
        // The design lists today's items, then active projects not already among them, under one heading.
        val rows = todays.map { item ->
            val project = item.projectId?.let(names::get)
            val (name, detail) = when {
                project != null -> project to item.title
                ": " in item.title -> item.title.substringBefore(": ") to
                    item.title.substringAfter(": ").replaceFirstChar { it.uppercase() }
                else -> item.title to (item.start?.let { Formats.shortTime(it) } ?: "Today")
            }
            Triple(name, detail) { choose(if (project != null) "$project: ${item.title}" else item.title, "Today") }
        }.let { today ->
            val named = today.map { it.first.lowercase() }.toSet()
            today + active.filter { it.name.lowercase() !in named }.map { project ->
                Triple(project.name, project.nextStep.ifBlank { null }) {
                    choose(if (project.nextStep.isBlank()) project.name else "${project.name}: ${project.nextStep}", "Projects")
                }
            }
        }
        if (rows.isEmpty()) {
            Text("Nothing open in personal space today.", style = Type.bodyMuted)
            Divider()
        } else {
            Text("TODAY & ACTIVE", style = ts(12f, 400, Muted, ls = 0.72f))
            rows.forEach { (name, detail, onClick) -> ListRow(name, detail, onClick = onClick) }
        }
        SpaceButton("Focus without an item", { viewModel.setFocusItem(null, null); nav.back() }, Modifier.fillMaxWidth())
    }
}

@Composable
fun FocusRunningScreen(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val held by viewModel.held.collectAsStateWithLifecycle()
    rememberNow(1_000)
    val session = settings?.focus
    if (settings != null && session == null) {
        LaunchedEffect(Unit) { nav.replace(Route.FocusStart) }
        return
    }
    if (session == null) return
    val left = session.endsAt - System.currentTimeMillis()
    val elapsedMinutes = ((System.currentTimeMillis() - session.startedAt) / 60_000L).toInt()
    val plannedMinutes = ((session.endsAt - session.startedAt) / 60_000L).toInt().coerceAtLeast(1)
    LaunchedEffect(left <= 0) {
        if (left <= 0) {
            viewModel.endFocus(finished = true)
            nav.replace(Route.FocusComplete(session.item, session.itemSource, plannedMinutes, held.size))
        }
    }
    val allowedApps = focusOrder(apps.orEmpty().filter { it.id in session.allowed }, session.allowed, settings?.favourites.orEmpty())
    val until = Formats.clock(session.endsAt)
    CapturedScreen(scroll = true) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(DotBlue, 8.dp)
            Spacer(Modifier.width(8.dp))
            Text("Focus · until $until", style = ts(14f, 300, lh = 1.4286f, tnum = true))
        }
        Spacer(Modifier.height(13.8.dp))
        Text(Formats.countdown(left), style = ts(72f, 200, lh = 1f, ls = -3.24f, tnum = true))
        if (session.item != null) {
            Spacer(Modifier.height(24.dp))
            Column(Modifier.tap { nav.home(SPACE_PAGE) }) {
                Text("Working on", style = Type.labelMuted)
                Spacer(Modifier.height(1.8.dp))
                Text(session.item, style = ts(20f, 400, lh = 1.4f, ls = -0.3f))
                Text("From ${session.itemSource ?: "Today"} in personal space", style = Type.labelMuted)
            }
        }
        Spacer(Modifier.height(30.dp))
        CapsLabel("Allowed")
        Spacer(Modifier.height(8.dp))
        val sms = remember { Telephony.Sms.getDefaultSmsPackage(context) }
        allowedApps.forEach { app ->
            Row(
                Modifier.fillMaxWidth().height(50.dp).topBorder().tap { nav.launch(app) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(app.label, style = ts(20f, 300, lh = 1.4f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                // Its notifications only ring through from favourite contacts during Focus.
                if (app.packageName == sms) Text("favourites only", style = ts(14f, 300, Muted, lh = 1.4286f))
            }
        }
        Text(
            "Everything else waits." + if (held.isNotEmpty()) " ${Formats.plural(held.size, "notification")} held." else "",
            style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true),
            modifier = Modifier.fillMaxWidth().topBorder().padding(top = 15.dp),
        )
        Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
        SpaceButton("End focus", {
            viewModel.endFocus(finished = false)
            if (elapsedMinutes >= 1) {
                nav.replace(Route.FocusComplete(session.item, session.itemSource, elapsedMinutes, held.size))
            } else {
                nav.home()
            }
        }, Modifier.fillMaxWidth(), height = 48.dp, style = ts(16f, 300, lh = 1.25f))
        Spacer(Modifier.height(16.dp))
    }
}

/** Peak-End closure card shown when a Focus session finishes. */
@Composable
fun FocusCompleteScreen(
    viewModel: LauncherViewModel,
    nav: Nav,
    item: String?,
    source: String?,
    durationMinutes: Int,
    heldCount: Int,
) {
    val reduced = LocalReducedMotion.current
    var arrived by remember { mutableStateOf(false) }
    var markedDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { arrived = true }
    val dotColor by animateColorAsState(
        if (arrived) Success else DotBlue,
        Motion.base(reduced),
        label = "completeDot",
    )
    val contentAlpha by animateFloatAsState(
        if (arrived) 1f else 0f,
        Motion.base(reduced),
        label = "completeAlpha",
    )
    P1Screen(
        title = "Focus complete",
        subtitle = "$durationMinutes min uninterrupted.",
        onBack = null,
        actions = {
            if (heldCount > 0) {
                SpaceButton(
                    "Review ${Formats.plural(heldCount, "held notification")}",
                    { nav.home(); nav.go(Route.Held) },
                    Modifier.fillMaxWidth(),
                    height = 48.dp,
                )
            }
            SpaceButton("Back to Home", { nav.home() }, Modifier.fillMaxWidth(), solid = true, height = 48.dp)
        },
    ) {
        Column(
            Modifier.fillMaxWidth().graphicsLayer { alpha = contentAlpha },
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Dot(dotColor, 10.dp)
                Text("Session complete", style = ts(14f, 400, dotColor))
            }
            if (!item.isNullOrBlank()) {
                Divider()
                Text(source ?: "Working on", style = Type.labelMuted)
                Text(item, style = ts(24f, 300, Ink, ls = -0.5f))
                SpaceButton(
                    if (markedDone) "Marked done ✓" else "Mark done",
                    {
                        if (!markedDone) {
                            viewModel.markFocusItemDone(item)
                            markedDone = true
                        }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = !markedDone,
                    textColor = if (markedDone) Success else Ink,
                    dimWhenDisabled = false,
                )
            } else {
                Divider()
                Text("Nice work making room for one thing.", style = Type.bodyMuted)
            }
            if (heldCount > 0) {
                Text("${Formats.plural(heldCount, "notification")} waited quietly during Focus.", style = Type.labelMuted)
            }
        }
    }
}

@Composable
fun FocusBlockedScreen(viewModel: LauncherViewModel, nav: Nav, appId: String) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val app = viewModel.app(appId)
    val session = settings?.focus
    P1Screen(
        title = "This can wait",
        subtitle = app?.label,
        onBack = { nav.back() },
        actions = {
            SpaceButton("Back to Focus", { nav.replace(Route.FocusRunning) }, Modifier.fillMaxWidth(), solid = true)
            SpaceButton("End Focus", { viewModel.endFocus(); nav.home() }, Modifier.fillMaxWidth())
        },
    ) {
        if (session != null) Text("Focus until ${Formats.clock(session.endsAt)}", style = Type.screenTitle)
        if (session?.item != null) {
            Text("You are working on", style = Type.labelMuted)
            Text(session.item, style = ts(20f, 300))
        }
        Divider()
        Text("${app?.label ?: "This app"} is outside your allowed apps for this session.", style = Type.bodyMuted)
        SpaceButton("Review allowed apps", { nav.go(Route.FocusApps) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun ScreenTimeScreen(viewModel: LauncherViewModel, nav: Nav) {
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refreshUsage() }
    if (!usage.granted) {
        UsageDeniedScreen(nav)
        return
    }
    val byPackage = apps.orEmpty().filter { !it.isSelf || it.packageName in usage.perPackage }.groupBy { it.packageName }
    val rows = usage.perPackage.entries.filter { it.value >= 60_000 }.sortedByDescending { it.value }.take(6)
        .mapNotNull { (pkg, millis) -> byPackage[pkg]?.firstOrNull()?.let { it to millis / 60_000 } }
    val scale = rows.maxOfOrNull { (app, minutes) -> maxOf(minutes, settings?.limitFor(app.id)?.toLong() ?: 0L) }?.coerceAtLeast(1) ?: 1
    val weekMax = usage.week.maxOrNull()?.coerceAtLeast(60_000) ?: 60_000
    val percent = (usage.todayTotal * 100.0 / (16 * 60 * 60_000L)).roundToInt().coerceAtMost(100)
    val pausesHonoured = settings?.pausesHonouredToday(LocalDate.now().toEpochDay()) ?: 0
    CapturedScreen(scroll = true) {
        CapturedHeader("Screen time", "Today")
        Spacer(Modifier.height(22.dp))
        Text(Formats.duration(usage.todayTotal), style = ts(56f, 200, lh = 1f, ls = -2.24f, tnum = true))
        Spacer(Modifier.height(10.dp))
        Text(
            buildString {
                append("$percent% of your waking day · ${Formats.plural(usage.unlocks, "unlock")}")
                if (pausesHonoured > 0) append(" · ${Formats.plural(pausesHonoured, "pause")} honoured")
            },
            style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true),
        )
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { index, day ->
                val barShape = LocalDesign.current.barShape
                Column(Modifier.width(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(6.dp).height(64.dp).clip(barShape).background(Track), contentAlignment = Alignment.BottomCenter) {
                        val fraction = (usage.week.getOrElse(index) { 0L }.toFloat() / weekMax).coerceIn(0f, 1f)
                        Box(Modifier.width(6.dp).height(64.dp * fraction).clip(barShape).background(if (index == usage.todayIndex) Accent else BarFill))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(day, style = ts(12f, 300, Muted, lh = 1.3333f), textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        rows.forEach { (app, minutes) ->
            val limit = settings?.limitFor(app.id) ?: 0
            val warn = limit > 0 && minutes * 5 >= limit * 4
            Column(
                Modifier.fillMaxWidth().height(61.dp).topBorder().tap { nav.appSheet(app) }.padding(top = 12.8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(app.label, style = ts(17f, 300, lh = 1.4118f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false))
                        if (warn) {
                            Spacer(Modifier.width(8.dp)); Dot(DotRose, 6.dp)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(if (limit > 0) "$minutes of $limit min" else "$minutes min", style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true))
                }
                Spacer(Modifier.height(8.dp))
                ProgressLine(minutes.toFloat() / scale, if (warn) DotRose else Ink)
            }
        }
        if (rows.isEmpty()) {
            Text("No app time yet today.", style = Type.bodyMuted, modifier = Modifier.fillMaxWidth().topBorder().padding(vertical = 18.dp))
        }
        Column(Modifier.fillMaxWidth().topBorder().padding(top = 3.dp)) {
            Text(
                "Limits and pauses", style = Type.labelMuted,
                modifier = Modifier.heightIn(min = 44.dp).tap { nav.go(Route.LauncherSettings) }.padding(top = 12.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun UsageDeniedScreen(nav: Nav) {
    val context = LocalContext.current
    P1Screen(
        title = "Screen time",
        subtitle = "Usage access is off.",
        onBack = { nav.back() },
        actions = {
            SpaceButton("Open settings", { Access.open(context, Access.usageSettings(context)) }, Modifier.fillMaxWidth(), solid = true)
            SpaceButton("Later", { nav.home() }, Modifier.fillMaxWidth())
        },
    ) {
        Text("Your day, in perspective.", style = ts(24f, 300, ls = -0.5f))
        Text("Allow usage access to show screen time and check daily app limits.", style = Type.bodyMuted)
        Text("Time will appear here after access is granted.", style = Type.labelMuted)
    }
}

/** Allowed apps first, in the order they sit on Home, then everything else by name. */
private fun focusOrder(apps: List<LaunchableApp>, allowed: Set<String>, favourites: List<String>): List<LaunchableApp> =
    apps.sortedWith(
        compareBy<LaunchableApp>({ it.id !in allowed })
            .thenBy { app -> favourites.indexOf(app.id).takeIf { it >= 0 && app.id in allowed } ?: Int.MAX_VALUE }
            .thenBy { it.label.lowercase() },
    )
