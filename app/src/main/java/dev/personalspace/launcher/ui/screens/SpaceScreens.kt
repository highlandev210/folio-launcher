package dev.personalspace.launcher.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import dev.personalspace.launcher.ui.Accent
import dev.personalspace.launcher.ui.AccentContainer
import dev.personalspace.launcher.ui.LocalDesign
import dev.personalspace.launcher.ui.OnAccent
import dev.personalspace.launcher.ui.OnAccentContainer
import dev.personalspace.launcher.ui.SurfaceCard
import dev.personalspace.launcher.ui.SurfaceStrong
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import dev.personalspace.launcher.ui.LocalReducedMotion
import dev.personalspace.launcher.ui.Motion
import dev.personalspace.launcher.ui.SwipeRemoveRow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import dev.personalspace.launcher.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.R
import dev.personalspace.launcher.data.AgendaItem
import dev.personalspace.launcher.data.ItemSource
import dev.personalspace.launcher.data.db.ArticleEntity
import dev.personalspace.launcher.data.db.FeedEntity
import dev.personalspace.launcher.data.db.NoteEntity
import dev.personalspace.launcher.data.db.ProjectEntity
import dev.personalspace.launcher.data.db.ProjectStatus
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.DotAmber
import dev.personalspace.launcher.ui.DotBlue
import dev.personalspace.launcher.ui.DotGreen
import dev.personalspace.launcher.ui.DotIndigo
import dev.personalspace.launcher.ui.DotOrange
import dev.personalspace.launcher.ui.Hairline
import dev.personalspace.launcher.ui.Ink
import dev.personalspace.launcher.ui.ItemColours
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Success
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.bottomBorder
import dev.personalspace.launcher.ui.tap
import dev.personalspace.launcher.ui.topBorder
import dev.personalspace.launcher.ui.ts
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

fun statusColour(status: String): Color = when (status) {
    ProjectStatus.Active.name -> DotGreen
    ProjectStatus.Idea.name -> DotAmber
    ProjectStatus.Paused.name -> DotOrange
    else -> DotIndigo
}

fun intervalLabel(minutes: Int) = when (minutes) {
    0 -> "Refreshes when you sync"
    60 -> "Auto-refreshes hourly"
    180 -> "Auto-refreshes every 3 hours"
    360 -> "Auto-refreshes every 6 hours"
    1440 -> "Auto-refreshes daily"
    else -> "Auto-refreshes every $minutes minutes"
}

/** Header shared by personal space and its settings: counts and the gear button. */
@Composable
fun SpaceHeader(
    title: String?,
    today: Int,
    active: Int,
    gearInverted: Boolean,
    onTitle: () -> Unit,
    onGear: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().bottomBorder()) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            if (title != null) {
                Text(title, style = ts(17f, 400, ls = -0.425f), modifier = Modifier.tap(onClick = onTitle))
            }
            Spacer(Modifier.weight(1f))
            Dot(DotBlue, 6.dp)
            Spacer(Modifier.width(6.dp))
            Text("$today today", style = Type.small)
            Spacer(Modifier.width(12.dp))
            Dot(DotGreen, 6.dp)
            Spacer(Modifier.width(6.dp))
            Text("$active active", style = Type.small)
            Spacer(Modifier.width(16.dp))
            val design = LocalDesign.current
            Box(
                Modifier.size(44.dp).clip(design.buttonShape).tap(onClick = onGear),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(design.buttonShape)
                        .background(if (gearInverted) Accent else if (design.useTonalCards) SurfaceStrong else Paper)
                        .then(if (design.showBorderOnButtons) Modifier.border(1.dp, if (gearInverted) Accent else Hairline, design.buttonShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(R.drawable.ic_gear), if (gearInverted) "Close settings" else "Settings",
                        Modifier.size(14.dp), colorFilter = ColorFilter.tint(if (gearInverted) OnAccent else Muted),
                    )
                }
            }
        }
        Spacer(Modifier.height(15.dp))
    }
}

@Composable
fun SectionHead(title: String, style: androidx.compose.ui.text.TextStyle, trailing: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, style = style, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = if (style.fontSize.value >= 24f) Type.labelMuted else Type.small,
            modifier = Modifier.padding(bottom = if (style.fontSize.value >= 24f) 0.dp else 6.dp))
    }
}

/** Underlined input with an Add button, as in Today and Working notes. */
@Composable
fun AddRow(placeholder: String, onAdd: (String) -> Unit, buttonLabel: String = "Add", fieldWidth: Modifier? = null) {
    var text by rememberSaveable(placeholder) { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) { onAdd(text.trim()); text = "" }
    }
    val design = LocalDesign.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = ts(16f, 300, lh = 1.5f), cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = (fieldWidth ?: Modifier.weight(1f))
                .heightIn(min = if (design.useTonalCards) 48.dp else 41.dp)
                .then(
                    if (design.useTonalCards) Modifier.clip(design.inputShape).background(SurfaceCard).padding(horizontal = 16.dp)
                    else Modifier.bottomBorder(),
                ),
            decorationBox = { inner ->
                Box(Modifier.padding(vertical = if (design.useTonalCards) 12.dp else 8.5.dp)) {
                    if (text.isEmpty()) Text(placeholder, style = ts(16f, 300, Muted, lh = 1.5f), maxLines = 1)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(12.dp))
        SpaceButton(buttonLabel, submit, height = 40.dp, style = ts(14f, 400), paddingH = 16.dp)
    }
}

@Composable
fun TabChip(label: String, count: Int?, dot: Color?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).tap(onClick = onClick)
            .then(if (selected) Modifier.bottomBorder(Ink) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Dot(dot, 6.dp)
        val style = ts(13f, if (selected) 400 else 300, if (selected) Ink else Muted)
        Text(label, style = style, maxLines = 1)
        if (count != null) Text("$count", style = style, modifier = Modifier.alpha(0.7f))
    }
}

@Composable
fun SmallAction(label: String, alpha: Float = 0.7f, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).padding(start = 12.dp).tap(onClick = onClick).alpha(alpha), contentAlignment = Alignment.Center) {
        Text(label, style = Type.small, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

/** Underline tab bar with a smoothly gliding 2dp ink indicator. */
@Composable
fun SlidingTabs(
    labels: List<Pair<String, Int?>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val reduced = LocalReducedMotion.current
    val design = LocalDesign.current
    val scroll = rememberScrollState()
    if (design.useTonalCards) {
        Row(
            modifier.fillMaxWidth().horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            labels.forEachIndexed { index, (label, count) ->
                val current = index == selectedIndex
                Row(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(design.buttonShape)
                        .background(if (current) AccentContainer else SurfaceCard)
                        .tap { onSelect(index) }
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(label, style = ts(14f, if (current) 400 else 300, if (current) OnAccentContainer else Muted, lh = 1.4286f))
                    if (count != null) Text(
                        "$count",
                        style = ts(12f, if (current) 400 else 300, if (current) OnAccentContainer else Muted, lh = 1.3333f, tnum = true),
                        modifier = Modifier.alpha(0.75f),
                    )
                }
            }
        }
        return
    }
    var positions by remember(labels.size) { mutableStateOf(List(labels.size) { 0f to 0f }) }
    var hasMeasured by remember { mutableStateOf(false) }
    val target = positions.getOrElse(selectedIndex) { 0f to 0f }
    val spec = if (!hasMeasured || reduced) tween<androidx.compose.ui.unit.Dp>(0) else Motion.quick(reduced = false)
    val indicatorOffset by animateDpAsState(with(density) { target.first.toDp() }, spec, label = "tabX")
    val indicatorWidth by animateDpAsState(with(density) { target.second.toDp() }, spec, label = "tabW")
    Box(modifier.fillMaxWidth().bottomBorder().clipToBounds()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            labels.forEachIndexed { index, (label, count) ->
                val current = index == selectedIndex
                Row(
                    Modifier
                        .heightIn(min = 44.dp)
                        .onGloballyPositioned { coords ->
                            val next = positions.toMutableList()
                            if (index < next.size) {
                                next[index] = coords.positionInParent().x to coords.size.width.toFloat()
                                positions = next
                                if (index == selectedIndex && coords.size.width > 0) hasMeasured = true
                            }
                        }
                        .tap { onSelect(index) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(label, style = ts(14f, if (current) 400 else 300, if (current) Ink else Muted, lh = 1.4286f))
                    if (count != null) Text(
                        "$count",
                        style = ts(12f, if (current) 400 else 300, if (current) Ink else Muted, lh = 1.3333f, tnum = true),
                        modifier = Modifier.alpha(0.7f),
                    )
                }
            }
        }
        if (indicatorWidth > 0.dp) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(-scroll.value, 0) }
                    .offset(x = indicatorOffset)
                    .width(indicatorWidth)
                    .height(2.dp)
                    .background(Accent),
            )
        }
    }
}

@Composable
fun PersonalSpacePage(viewModel: LauncherViewModel, nav: Nav) {
    val agenda by viewModel.agenda.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val settings = settingsState ?: return
    val context = LocalContext.current
    val reduced = LocalReducedMotion.current
    val now = rememberNow(60_000)
    val today = now.toLocalDate()

    var selectedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var anchorDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var monthView by rememberSaveable { mutableStateOf(false) }
    var colour by rememberSaveable { mutableIntStateOf(0) }
    var spaceTab by rememberSaveable { mutableIntStateOf(0) }
    var projectTab by rememberSaveable { mutableStateOf("All") }
    var projectFilter by rememberSaveable { mutableStateOf("") }
    var feedTab by rememberSaveable { mutableStateOf("All") }
    val selected = LocalDate.ofEpochDay(selectedDay)

    val showDone = settings.showCompleted
    val todayItems = agenda.filter { it.date == today }
    val dayItems = agenda.filter { it.date == selected && (showDone || !it.done) }
    val upcoming = agenda.filter { it.date.isAfter(today) && !it.date.isAfter(today.plusDays(14)) && (showDone || !it.done) }
    val active = projects.count { it.status == ProjectStatus.Active.name }
    val openToday = todayItems.count { !it.done }
    val openNotes = notes.count { !it.done }
    val unreadArticles = articles.count { !it.read }
    val visibleNotes = notes.filter { showDone || !it.done }
    val projectNames = projects.associate { it.id to it.name }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 80.dp)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp)) {
            item(key = "header") {
                SpaceHeader(null, openToday, active, gearInverted = false, onTitle = {}) { nav.go(Route.SpaceSettings(0)) }
            }
            item(key = "clock") {
                Column(Modifier.padding(top = 24.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Formats.time(context, now.toLocalTime()), style = ts(36f, 200, lh = 1.1111f, ls = -0.9f, tnum = true))
                        Spacer(Modifier.width(16.dp))
                        Text(Formats.longDate(today), style = ts(20f, 400, lh = 1.4f, ls = -0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(8.dp))
                    val scheduled = if (openToday == 0) "Nothing scheduled for today" else "${Formats.plural(openToday, "item")} scheduled for today"
                    val inFlight = if (active == 0) "" else " and ${Formats.plural(active, "active project")} in flight"
                    Text("${Formats.greeting(now.hour)}. $scheduled$inFlight.", style = Type.bodyMuted)
                }
            }
            item(key = "calendar") {
                CalendarStrip(
                    anchor = LocalDate.ofEpochDay(anchorDay), selected = selected, today = today, monthView = monthView,
                    weekStartsMonday = settings.weekStartsMonday, agenda = agenda,
                    onAnchor = { anchorDay = it.toEpochDay() },
                    onSelect = { selectedDay = it.toEpochDay(); anchorDay = it.toEpochDay(); spaceTab = 0 },
                    onToday = { selectedDay = today.toEpochDay(); anchorDay = today.toEpochDay(); spaceTab = 0 },
                    onToggleMonth = { monthView = !monthView },
                )
            }
            item(key = "workspace-tabs") {
                SlidingTabs(
                    labels = listOf(
                        "Today" to openToday,
                        "Notes" to openNotes,
                        "Projects" to active,
                        "Feeds" to unreadArticles,
                    ),
                    selectedIndex = spaceTab,
                    onSelect = { spaceTab = it },
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
            when (spaceTab) {
                0 -> {
                    item(key = "today-head") {
                        Column(Modifier.padding(top = 24.dp)) {
                            SectionHead(if (selected == today) "Today" else Formats.relativeDay(selected, today), Type.section,
                                "${dayItems.count { !it.done }} open")
                            Spacer(Modifier.height(16.dp))
                            AddRow(if (selected == today) "Add something for today..." else "Add something for ${Formats.relativeDay(selected, today).lowercase()}...",
                                { viewModel.addToday(it, selected, colour) })
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Row(Modifier.offset(x = (-6).dp)) {
                                    ItemColours.forEachIndexed { index, c ->
                                        Swatch(c, index == colour, 12.dp) { colour = index }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.heightIn(min = 44.dp).tap { nav.go(Route.FocusStart) }.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                    Text("Focus →", style = Type.small)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (dayItems.isEmpty()) {
                                Text("Nothing scheduled.", style = Type.bodyMuted, modifier = Modifier.topBorder().fillMaxWidth().padding(vertical = 18.dp))
                            }
                        }
                    }
                    items(dayItems, key = { "day-${it.key}" }) { item ->
                        AgendaRow(item, projectNames[item.projectId], null,
                            modifier = Modifier.animateItem(
                                fadeInSpec = Motion.quick(reduced),
                                fadeOutSpec = Motion.quick(reduced),
                                placementSpec = Motion.base(reduced),
                            ),
                            onToggle = { viewModel.toggleItem(item) },
                            onRemove = { viewModel.removeItem(item) },
                            onOpen = { item.localId?.let { nav.go(Route.EventEditor(it)) } })
                    }
                    item(key = "today-end") { Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline)) }
                    item(key = "upcoming-head") {
                        Column(Modifier.padding(top = 32.dp)) {
                            SectionHead("Coming up", Type.subhead, "Next 2 weeks")
                            Spacer(Modifier.height(12.dp))
                            if (upcoming.isEmpty()) {
                                Text("Nothing in the next two weeks.", style = Type.bodyMuted, modifier = Modifier.topBorder().fillMaxWidth().padding(vertical = 18.dp))
                            }
                        }
                    }
                    items(upcoming, key = { "up-${it.key}" }) { item ->
                        AgendaRow(item, projectNames[item.projectId], Formats.dayAndWeekday(item.date),
                            modifier = Modifier.animateItem(
                                fadeInSpec = Motion.quick(reduced),
                                fadeOutSpec = Motion.quick(reduced),
                                placementSpec = Motion.base(reduced),
                            ),
                            onToggle = { viewModel.toggleItem(item) },
                            onRemove = { viewModel.removeItem(item) },
                            onOpen = { item.localId?.let { nav.go(Route.EventEditor(it)) } })
                    }
                    item(key = "upcoming-end") { Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline)) }
                }
                1 -> {
                    item(key = "notes-head") {
                        Column(Modifier.padding(top = 24.dp)) {
                            SectionHead("Working notes", Type.section, "$openNotes open")
                            Spacer(Modifier.height(16.dp))
                            AddRow("Jot down a quick note or reminder...", { viewModel.addNote(it) })
                            Spacer(Modifier.height(12.dp))
                            if (visibleNotes.isEmpty()) {
                                Text("No notes yet.", style = Type.bodyMuted, modifier = Modifier.topBorder().fillMaxWidth().padding(vertical = 18.dp))
                            }
                        }
                    }
                    items(visibleNotes, key = { "note-${it.id}" }) { note ->
                        NoteRow(
                            note,
                            modifier = Modifier.animateItem(
                                fadeInSpec = Motion.quick(reduced),
                                fadeOutSpec = Motion.quick(reduced),
                                placementSpec = Motion.base(reduced),
                            ),
                            { viewModel.toggleNote(note.id) },
                            { viewModel.removeNote(note.id) },
                        ) { nav.go(Route.NoteEditor(note.id)) }
                    }
                    item(key = "notes-end") { Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline)) }
                }
                2 -> projectsSection(projects, projectTab, { projectTab = it }, projectFilter, { projectFilter = it }, viewModel, nav)
                else -> feedsSection(feeds, articles, feedTab, { feedTab = it }, settings.rssIntervalMinutes, settings.lastRssCheck, viewModel, nav)
            }
        }
    }
}

@Composable
private fun Swatch(colour: Color, selected: Boolean, size: Dp, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).tap(onClick = onClick), contentAlignment = Alignment.Center) {
        if (selected) {
            Box(
                Modifier.size(size + 7.dp).border(1.dp, Ink, CircleShape).padding(2.5.dp)
                    .background(colour, CircleShape),
            )
        } else {
            Box(Modifier.size(size).alpha(0.55f).background(colour, CircleShape))
        }
    }
}

@Composable
private fun CalendarStrip(
    anchor: LocalDate,
    selected: LocalDate,
    today: LocalDate,
    monthView: Boolean,
    weekStartsMonday: Boolean,
    agenda: List<AgendaItem>,
    onAnchor: (LocalDate) -> Unit,
    onSelect: (LocalDate) -> Unit,
    onToday: () -> Unit,
    onToggleMonth: () -> Unit,
) {
    val first = if (weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
    val dots = remember(agenda) { agenda.groupBy { it.date }.mapValues { (_, items) -> Color(items.first().colour) } }
    val reduced = LocalReducedMotion.current
    var direction by remember { mutableIntStateOf(1) }
    val weeks: List<List<LocalDate>> = if (monthView) {
        val start = anchor.withDayOfMonth(1).with(TemporalAdjusters.previousOrSame(first))
        val end = anchor.with(TemporalAdjusters.lastDayOfMonth())
        generateSequence(start) { it.plusWeeks(1) }.takeWhile { !it.isAfter(end) }.map { w -> (0L until 7L).map { w.plusDays(it) } }.toList()
    } else {
        val start = anchor.with(TemporalAdjusters.previousOrSame(first))
        listOf((0L until 7L).map { start.plusDays(it) })
    }
    Column(Modifier.padding(top = 24.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Formats.monthYear(anchor), style = Type.subhead, modifier = Modifier.weight(1f), maxLines = 1)
            Box(
                Modifier.heightIn(min = 44.dp).tap {
                    direction = -1
                    onAnchor(if (monthView) anchor.minusMonths(1) else anchor.minusWeeks(1))
                }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text("←", style = Type.labelMuted) }
            Box(Modifier.heightIn(min = 44.dp).tap(onClick = onToday).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                Text("Today", style = Type.small)
            }
            Box(
                Modifier.heightIn(min = 44.dp).tap {
                    direction = 1
                    onAnchor(if (monthView) anchor.plusMonths(1) else anchor.plusWeeks(1))
                }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text("→", style = Type.labelMuted) }
            Box(Modifier.heightIn(min = 44.dp).tap(onClick = onToggleMonth).padding(start = 4.dp), contentAlignment = Alignment.Center) {
                val design = LocalDesign.current
                Box(
                    Modifier
                        .height(28.dp)
                        .clip(design.buttonShape)
                        .background(if (design.useTonalCards) SurfaceStrong else Paper)
                        .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Hairline, design.buttonShape) else Modifier)
                        .padding(horizontal = if (design.isExpressive) 12.dp else 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (monthView) "Week" else "Month", style = Type.small)
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .topBorder()
                .padding(top = 12.dp)
                .animateContentSize(Motion.base(reduced)),
        ) {
            Row(Modifier.fillMaxWidth()) {
                weeks.first().forEach { day ->
                    Text(
                        day.dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()),
                        style = Type.small, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = Triple(anchor, monthView, weeks),
                transitionSpec = {
                    if (targetState.second != initialState.second) Motion.fade(reduced)
                    else Motion.slide(direction, reduced)
                },
                label = "calendarWeeks",
            ) { (_, _, shownWeeks) ->
                Column {
                    shownWeeks.forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { day ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    DayCell(day, day == selected, day == today, monthView && day.month != anchor.month, dots[day]) { onSelect(day) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, selected: Boolean, isToday: Boolean, outside: Boolean, dot: Color?, onClick: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val design = LocalDesign.current
    val bg by animateColorAsState(if (selected) Accent else Color.Transparent, Motion.quick(reduced, design.isExpressive), label = "dayBg")
    val fg by animateColorAsState(
        when {
            selected -> OnAccent
            outside -> Muted
            else -> Ink
        },
        Motion.quick(reduced, design.isExpressive),
        label = "dayFg",
    )
    Column(
        Modifier.size(44.dp).clip(design.cellShape).background(bg).tap(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(
            "${day.dayOfMonth}",
            style = ts(14f, if (selected || isToday) 400 else 300, fg, lh = 1.4286f, tnum = true),
        )
        Box(Modifier.size(4.dp).background(dot ?: Color.Transparent, CircleShape))
    }
}

@Composable
private fun AgendaRow(
    item: AgendaItem,
    project: String?,
    dateLabel: String?,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    val reduced = LocalReducedMotion.current
    val textColor by animateColorAsState(if (item.done) Muted else Ink, Motion.quick(reduced), label = "agText")
    SwipeRemoveRow(
        onRemove = onRemove,
        modifier = modifier,
        enabled = item.source == ItemSource.Local,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).topBorder().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp)
                    .tap(enabled = item.source == ItemSource.Local, onClick = onToggle),
                contentAlignment = Alignment.CenterStart,
            ) {
                AnimatedContent(
                    targetState = item.done,
                    transitionSpec = { Motion.fade(reduced) },
                    label = "agCheck",
                ) { done ->
                    if (done) Text("✓", style = ts(14f, 400, Success, lh = 1.4286f))
                    else Dot(Color(item.colour), 8.dp)
                }
            }
            if (dateLabel != null) {
                Text(dateLabel, style = Type.small, modifier = Modifier.width(68.dp))
            }
            Column(Modifier.weight(1f).tap(onClick = onOpen)) {
                Text(item.title, style = ts(17f, 300, textColor, strike = item.done))
                val meta = listOfNotNull(
                    item.start?.let { s -> Formats.shortTime(s) + (item.end?.let { " – " + Formats.shortTime(it) } ?: "") },
                    project, item.origin,
                )
                if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = Type.small)
            }
        }
    }
}

@Composable
private fun NoteRow(note: NoteEntity, modifier: Modifier = Modifier, onToggle: () -> Unit, onRemove: () -> Unit, onOpen: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val textColor by animateColorAsState(if (note.done) Muted else Ink, Motion.quick(reduced), label = "noteText")
    SwipeRemoveRow(onRemove = onRemove, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).topBorder().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).tap(onClick = onToggle), contentAlignment = Alignment.CenterStart) {
                AnimatedContent(
                    targetState = note.done,
                    transitionSpec = { Motion.fade(reduced) },
                    label = "noteCheck",
                ) { done ->
                    if (done) Text("✓", style = ts(14f, 400, Success, lh = 1.4286f))
                    else Dot(DotAmber, 6.dp)
                }
            }
            Text(
                note.text, style = ts(17f, 300, textColor, strike = note.done),
                modifier = Modifier.weight(1f).tap(onClick = onOpen),
            )
        }
    }
}

private fun LazyListScope.projectsSection(
    projects: List<ProjectEntity>,
    tab: String,
    onTab: (String) -> Unit,
    filter: String,
    onFilter: (String) -> Unit,
    viewModel: LauncherViewModel,
    nav: Nav,
) {
    val visible = projects.filter { (tab == "All" || it.status == tab) && (filter.isBlank() || it.name.contains(filter, true) || it.kind.contains(filter, true) || it.nextStep.contains(filter, true)) }
    item(key = "projects-head") {
        Column(Modifier.padding(top = 24.dp).fillMaxWidth()) {
            Text("Projects", style = Type.section)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TabChip("All", projects.size, null, tab == "All") { onTab("All") }
                ProjectStatus.entries.forEach { status ->
                    TabChip(status.name, projects.count { it.status == status.name }, statusColour(status.name), tab == status.name) { onTab(status.name) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = filter, onValueChange = onFilter, singleLine = true, textStyle = ts(16f, 300, lh = 1.5f),
                    cursorBrush = SolidColor(Ink),
                    modifier = Modifier.weight(1f).heightIn(min = 41.dp).bottomBorder(),
                    decorationBox = { inner ->
                        Box(Modifier.padding(vertical = 8.5.dp)) {
                            if (filter.isEmpty()) Text("Filter...", style = ts(16f, 300, Muted, lh = 1.5f))
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(12.dp))
                SpaceButton("+ New project", { nav.go(Route.ProjectEditor(null)) }, height = 40.dp, style = ts(14f, 400))
            }
            Spacer(Modifier.height(24.dp))
            if (visible.isEmpty()) {
                Text(if (projects.isEmpty()) "Start with one project." else "No projects match.", style = Type.bodyMuted,
                    modifier = Modifier.topBorder().fillMaxWidth().padding(vertical = 18.dp))
            }
        }
    }
    items(visible, key = { "project-${it.id}" }) { project ->
        ProjectRow(project, { viewModel.setProjectStatus(project.id, it) }, { viewModel.removeProject(project.id) }) {
            nav.go(Route.ProjectEditor(project.id))
        }
    }
    item(key = "projects-end") { Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline)) }
}

@Composable
private fun ProjectRow(project: ProjectEntity, onStatus: (String) -> Unit, onRemove: () -> Unit, onOpen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().topBorder().padding(top = 21.dp, bottom = 23.dp)) {
        Column(Modifier.fillMaxWidth().tap(onClick = onOpen)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(project.name, style = Type.subhead, modifier = Modifier.weight(1f, fill = false))
                if (project.kind.isNotBlank()) {
                    Spacer(Modifier.width(12.dp))
                    Text(project.kind, style = Type.small, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            if (project.description.isNotBlank()) {
                Text(project.description, style = ts(16f, 300, Muted, lh = 1.5f), modifier = Modifier.padding(top = 4.dp))
            }
            if (project.nextStep.isNotBlank()) {
                Row(Modifier.padding(top = 8.dp)) {
                    Text("Next:", style = Type.labelMuted)
                    Spacer(Modifier.width(3.5.dp))
                    Text(
                        project.nextStep, style = ts(14f, 300, lh = 1.4286f),
                        modifier = Modifier.bottomBorder(),
                    )
                }
            }
        }
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Row(Modifier.tap { menu = true }.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(statusColour(project.status), 8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(project.status, style = Type.label)
                    Spacer(Modifier.width(8.dp))
                    Text("▾", style = Type.small)
                }
                DropdownMenu(
                    expanded = menu, onDismissRequest = { menu = false },
                    containerColor = Paper, shape = RectangleShape, border = BorderStroke(1.dp, Hairline),
                    tonalElevation = 0.dp, shadowElevation = 2.dp,
                ) {
                    ProjectStatus.entries.forEach { status ->
                        DropdownMenuItem(
                            text = { Text(status.name, style = Type.label) },
                            leadingIcon = { Dot(statusColour(status.name), 8.dp) },
                            onClick = { menu = false; onStatus(status.name) },
                        )
                    }
                }
            }
            SmallAction("Remove", 0.6f, onRemove)
        }
    }
}

private fun LazyListScope.feedsSection(
    feeds: List<FeedEntity>,
    articles: List<ArticleEntity>,
    tab: String,
    onTab: (String) -> Unit,
    intervalMinutes: Int,
    lastCheck: Long,
    viewModel: LauncherViewModel,
    nav: Nav,
) {
    val byId = feeds.associateBy { it.id }
    val visible = articles.filter { a ->
        when (tab) {
            "All" -> true
            "Unread" -> !a.read
            else -> a.feedId.toString() == tab
        }
    }
    item(key = "feeds-head") {
        Column(Modifier.padding(top = 24.dp).fillMaxWidth()) {
            Text("RSS Feeds", style = Type.section)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TabChip("All", articles.size, null, tab == "All") { onTab("All") }
                TabChip("Unread", articles.count { !it.read }, null, tab == "Unread") { onTab("Unread") }
                feeds.forEach { feed ->
                    TabChip(feed.title.ifBlank { feed.url }, articles.count { it.feedId == feed.id }, ItemColours.getOrElse(feed.colour) { ItemColours[0] },
                        tab == feed.id.toString()) { onTab(feed.id.toString()) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row {
                Text(intervalLabel(intervalMinutes), style = Type.small)
                if (lastCheck > 0) Text(" · Checked ${Formats.clock(lastCheck)}", style = Type.small)
            }
            Spacer(Modifier.height(20.dp))
            if (feeds.isEmpty()) {
                Column(Modifier.topBorder().fillMaxWidth().padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Subscribe to a blog or news site to read it here.", style = Type.bodyMuted)
                    SpaceButton("Add a feed", { nav.go(Route.SpaceSettings(1)) }, height = 40.dp, style = ts(14f, 400))
                }
            } else if (visible.isEmpty()) {
                Text("Nothing to read.", style = Type.bodyMuted, modifier = Modifier.topBorder().fillMaxWidth().padding(vertical = 18.dp))
            }
        }
    }
    items(visible, key = { "article-${it.id}" }) { article ->
        val feed = byId[article.feedId]
        Row(Modifier.fillMaxWidth().topBorder().padding(top = 15.dp, bottom = 14.dp)) {
            Box(Modifier.width(32.dp).padding(top = 8.dp), contentAlignment = Alignment.TopStart) {
                if (article.read) Text("✓", style = ts(12f, 300, Success, lh = 1.3333f), modifier = Modifier.padding(start = 5.dp))
                else Dot(ItemColours.getOrElse(feed?.colour ?: 0) { ItemColours[0] }, 8.dp, Modifier.padding(start = 6.dp))
            }
            Column(Modifier.weight(1f).tap { viewModel.openArticle(article) }) {
                Text(article.title, style = ts(17f, if (article.read) 300 else 400, if (article.read) Muted else Ink))
                Text("${feed?.title ?: ""} · ${Formats.monthDay(article.published)}", style = Type.small, modifier = Modifier.padding(top = 2.dp))
            }
            SmallAction(if (article.read) "Unread" else "Read") { viewModel.setRead(article, !article.read) }
        }
    }
    item(key = "feeds-end") { Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline)) }
}
