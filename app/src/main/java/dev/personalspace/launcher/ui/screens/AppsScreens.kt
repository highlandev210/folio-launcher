package dev.personalspace.launcher.ui.screens

import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import dev.personalspace.launcher.ui.Accent
import dev.personalspace.launcher.ui.DotBlue
import dev.personalspace.launcher.ui.LocalDesign
import dev.personalspace.launcher.ui.LocalReducedMotion
import dev.personalspace.launcher.ui.Motion
import dev.personalspace.launcher.ui.Success
import dev.personalspace.launcher.ui.SurfaceCard
import dev.personalspace.launcher.ui.SurfaceStrong
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import dev.personalspace.launcher.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LaunchDecision
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.data.ContactMatch
import dev.personalspace.launcher.data.LaunchableApp
import dev.personalspace.launcher.data.SettingsStore.Companion.MAX_FAVOURITES
import dev.personalspace.launcher.ui.Choices
import dev.personalspace.launcher.ui.Divider
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.DotAmber
import dev.personalspace.launcher.ui.Faint
import dev.personalspace.launcher.ui.FieldInput
import dev.personalspace.launcher.ui.FlatSheet
import dev.personalspace.launcher.ui.Hairline
import dev.personalspace.launcher.ui.Ink
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SPACE_PAGE
import dev.personalspace.launcher.ui.SheetFooter
import dev.personalspace.launcher.ui.SheetRow
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.bottomBorder
import dev.personalspace.launcher.ui.tap
import dev.personalspace.launcher.ui.topBorder
import dev.personalspace.launcher.ui.ts
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Header of the captured screens: large title with a muted action or note on the right. */
@Composable
fun CapturedHeader(title: String, trailing: String? = null, onTrailing: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, style = Type.capturedTitle, modifier = Modifier.weight(1f), maxLines = 1)
        if (trailing != null) {
            Text(
                trailing, style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true), maxLines = 1,
                modifier = if (onTrailing != null) Modifier.tap(onClick = onTrailing) else Modifier,
            )
        }
    }
}

/** Body of the captured screens: 20 padding between the system bars. */
@Composable
fun CapturedScreen(scroll: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (!scroll) {
        Column(
            Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp),
            content = content,
        )
        return
    }
    // Scrolls when tall, and still fills the screen so weighted spacers push actions down.
    BoxWithConstraints(Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(start = 20.dp, end = 20.dp, top = 20.dp),
            content = content,
        )
    }
}

private val alphabet = ('A'..'Z').map { it.toString() }

private sealed interface AppListEntry {
    val key: String
    data class Section(val letter: String) : AppListEntry { override val key = "section-$letter" }
    data class Item(val app: LaunchableApp) : AppListEntry { override val key = "app-${app.id}" }
}

@Composable
fun AllAppsScreen(viewModel: LauncherViewModel, nav: Nav) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hidden = settings?.hidden.orEmpty()
    val visible = apps.orEmpty().filter { it.id !in hidden }
    val entries = remember(visible) {
        buildList {
            visible.groupBy { it.section }.toSortedMap(compareBy { if (it == "#") "ZZ" else it }).forEach { (letter, list) ->
                add(AppListEntry.Section(letter))
                list.forEach { add(AppListEntry.Item(it)) }
            }
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var jumpGrid by remember { mutableStateOf(false) }
    val jump: (String) -> Unit = { letter ->
        val index = entries.indexOfFirst { it is AppListEntry.Section && it.letter >= letter }
            .takeIf { it >= 0 } ?: entries.lastIndex
        if (index >= 0) scope.launch { listState.scrollToItem(index) }
    }
    val hiddenCount = apps.orEmpty().count { it.id in hidden }
    var activeLetter by remember { mutableStateOf<String?>(null) }

    CapturedScreen {
        CapturedHeader(
            "All apps",
            if (apps == null) null else buildString {
                append(Formats.plural(visible.size, "app"))
                if (hiddenCount > 0) append(" · $hiddenCount hidden")
            },
        )
        Spacer(Modifier.height(12.dp))
        if (apps == null) {
            Text("Loading apps…", style = Type.bodyMuted, modifier = Modifier.padding(top = 16.dp))
            return@CapturedScreen
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(end = 28.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(entries, key = { _, entry -> entry.key }) { index, entry ->
                    when (entry) {
                        is AppListEntry.Section -> Box(
                            Modifier.fillMaxWidth().padding(top = if (index > 0) 8.dp else 0.dp).height(32.dp).topBorder()
                                .tap { jumpGrid = true }.padding(top = 8.dp),
                        ) {
                            Text(entry.letter, style = ts(12f, 400, Muted, lh = 1.3333f, ls = 0.72f))
                        }
                        is AppListEntry.Item -> AppRow(
                            entry.app, settings?.pauseFor(entry.app.id) ?: 0,
                            onOpen = { nav.launch(entry.app) },
                            onOptions = { nav.appSheet(entry.app) },
                        )
                    }
                }
            }
            // In the page margin, centred 13 from the screen edge as in the design (taps there still reach it).
            AlphabetRail(
                Modifier.align(Alignment.TopEnd).offset(x = 21.dp).padding(top = 12.dp),
                onLetter = jump,
                onActiveLetter = { activeLetter = it },
            )
            val reduced = LocalReducedMotion.current
            androidx.compose.animation.AnimatedVisibility(
                visible = activeLetter != null,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 48.dp),
                enter = if (reduced) fadeIn(Motion.quick(reduced = true))
                else fadeIn(Motion.quick(reduced = false)) + scaleIn(Motion.quick(reduced = false), initialScale = 0.94f),
                exit = if (reduced) fadeOut(Motion.quick(reduced = true))
                else fadeOut(Motion.quick(reduced = false)) + scaleOut(Motion.quick(reduced = false), targetScale = 0.94f),
            ) {
                val design = LocalDesign.current
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(design.cardShape)
                        .background(if (design.useTonalCards) SurfaceStrong else Paper)
                        .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Accent, design.cardShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(activeLetter.orEmpty(), style = ts(24f, 400, Ink, lh = 1f))
                }
            }
        }
        // Bottom thumb-zone search bar with explicit A–Z jump trigger.
        val barDesign = LocalDesign.current
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (barDesign.useTonalCards) Modifier else Modifier.topBorder())
                .padding(top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(if (barDesign.isExpressive) 52.dp else 44.dp)
                    .clip(barDesign.buttonShape)
                    .background(if (barDesign.useTonalCards) SurfaceStrong else Paper)
                    .then(if (barDesign.showBorderOnButtons) Modifier.border(1.dp, Hairline, barDesign.buttonShape) else Modifier)
                    .tap { nav.go(Route.Search) }
                    .padding(horizontal = if (barDesign.isExpressive) 20.dp else 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text("Search apps or space", style = ts(16f, 300, Muted, lh = 1.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SpaceButton("A–Z", { jumpGrid = true }, height = if (barDesign.isExpressive) 52.dp else 44.dp, paddingH = if (barDesign.isExpressive) 18.dp else 12.dp)
        }
    }
    if (jumpGrid) {
        JumpGridSheet(visible.map { it.section }.toSet(), visible.size, { jumpGrid = false }) { letter ->
            jumpGrid = false
            jump(letter)
        }
    }
}

@Composable
private fun AppRow(app: LaunchableApp, pause: Int, onOpen: () -> Unit, onOptions: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).tap(onLongClick = onOptions, onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            app.label, style = ts(20f, 300, lh = 1.4f, ls = -0.2f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (pause > 0) {
            val design = LocalDesign.current
            Box(
                Modifier
                    .heightIn(min = 32.dp)
                    .clip(design.buttonShape)
                    .background(if (design.useTonalCards) SurfaceCard else Paper)
                    .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Hairline, design.buttonShape) else Modifier)
                    .tap(onClick = onOptions)
                    .padding(horizontal = if (design.isExpressive) 12.dp else 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Pause $pause s", style = ts(12f, 300, Muted, lh = 1.3333f, ls = -0.2f))
            }
        }
    }
}

@Composable
private fun AlphabetRail(modifier: Modifier, onLetter: (String) -> Unit, onActiveLetter: (String?) -> Unit = {}) {
    var height by remember { mutableIntStateOf(1) }
    fun letterAt(y: Float) = alphabet[((y / height) * alphabet.size).toInt().coerceIn(0, alphabet.lastIndex)]
    // Each letter centred in its own 18.5 step from the top, so whole-pixel text heights never add up down the rail.
    Layout(
        content = { alphabet.forEach { Text(it, style = ts(12f, 400, Muted, lh = 1.5417f), textAlign = TextAlign.Center) } },
        modifier = modifier.width(28.dp)
            .onSizeChanged { height = it.height.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { onLetter(letterAt(it.y)) } }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        val l = letterAt(offset.y); onActiveLetter(l); onLetter(l)
                    },
                    onVerticalDrag = { change, _ ->
                        val l = letterAt(change.position.y); onActiveLetter(l); onLetter(l)
                    },
                    onDragEnd = { onActiveLetter(null) },
                    onDragCancel = { onActiveLetter(null) },
                )
            },
    ) { measurables, constraints ->
        val step = 18.5.dp.toPx()
        val letters = measurables.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        layout(width, (step * letters.size).roundToInt()) {
            letters.forEachIndexed { i, letter ->
                letter.place((width - letter.width) / 2, (i * step + (step - letter.height) / 2).roundToInt())
            }
        }
    }
}

@Composable
internal fun JumpGridSheet(sections: Set<String>, count: Int, onDismiss: () -> Unit, onLetter: (String) -> Unit) {
    FlatSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("Jump to", style = Type.section, modifier = Modifier.weight(1f))
            Text(Formats.plural(count, "app"), style = Type.labelMuted)
        }
        Spacer(Modifier.height(16.dp))
        alphabet.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { letter ->
                    val present = letter in sections
                    val design = LocalDesign.current
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .then(
                                if (present) Modifier
                                    .clip(design.buttonShape)
                                    .background(if (design.useTonalCards) SurfaceStrong else Paper)
                                    .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Hairline, design.buttonShape) else Modifier)
                                    .tap { onLetter(letter) }
                                else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(letter, style = ts(20f, 300, if (present) Ink else Faint, lh = 1.4f))
                    }
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private data class SpaceHit(val title: String, val meta: String, val colour: Color, val open: () -> Unit)

@Composable
fun SearchScreen(viewModel: LauncherViewModel, nav: Nav, initialQuery: String = "") {
    val context = LocalContext.current
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val agenda by viewModel.agenda.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val access by viewModel.access.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var contacts by remember { mutableStateOf<List<ContactMatch>>(emptyList()) }
    val q = query.trim()
    LaunchedEffect(q, access.contacts) {
        contacts = if (q.length >= 2 && access.contacts) {
            delay(150); viewModel.searchContacts(q)
        } else emptyList()
    }
    val hidden = settings?.hidden.orEmpty()
    val appHits = if (q.isEmpty()) emptyList() else apps.orEmpty()
        .filter { it.id !in hidden && it.label.contains(q, ignoreCase = true) }
        .sortedBy { if (it.label.startsWith(q, true)) 0 else 1 }.take(6)
    val today = LocalDate.now()
    val spaceHits = if (q.isEmpty()) emptyList() else buildList {
        agenda.filter { !it.date.isBefore(today) && it.title.contains(q, true) }.take(4).forEach { item ->
            add(SpaceHit(item.title, Formats.relativeDay(item.date, today), Color(item.colour)) {
                item.localId?.let { nav.go(Route.EventEditor(it)) } ?: nav.home(SPACE_PAGE)
            })
        }
        projects.filter { it.name.contains(q, true) || it.nextStep.contains(q, true) }.take(3).forEach { p ->
            add(SpaceHit(p.name, listOf("Project", p.kind, p.status).filter { it.isNotBlank() }.joinToString(" · "), statusColour(p.status)) {
                nav.go(Route.ProjectEditor(p.id))
            })
        }
        notes.filter { it.text.contains(q, true) }.take(3).forEach { n ->
            add(SpaceHit(n.text, if (n.done) "Note · Done" else "Note", DotAmber) { nav.go(Route.NoteEditor(n.id)) })
        }
    }
    val webSearch = {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.openUrl("https://duckduckgo.com/?q=" + Uri.encode(q))
        }
    }
    val dial: (String) -> Unit = { number ->
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            viewModel.say("No phone app is available.")
        }
    }

    if (q.isNotEmpty() && appHits.isEmpty() && spaceHits.isEmpty() && contacts.isEmpty()) {
        SearchEmpty(query, { query = it }, access.contacts, nav, webSearch)
        return
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    CapturedScreen {
        Row(Modifier.fillMaxWidth().height(48.dp).bottomBorder(), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                textStyle = ts(20f, 300, lh = 1.4f), cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    when {
                        appHits.isNotEmpty() -> nav.launch(appHits.first())
                        q.isNotEmpty() -> webSearch()
                    }
                }),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("Search", style = ts(20f, 300, Muted, lh = 1.4f))
                        inner()
                    }
                },
            )
            Text("Cancel", style = Type.labelMuted, modifier = Modifier.heightIn(min = 44.dp).tap { nav.back() }.padding(start = 12.dp, top = 12.dp))
        }
        val held by viewModel.held.collectAsStateWithLifecycle()
        val byId = remember(apps) { apps.orEmpty().associateBy { it.id } }
        val recentApps = remember(settings?.recentApps, settings?.favourites, byId, hidden) {
            val ids = settings?.recentApps.orEmpty().ifEmpty { settings?.favourites.orEmpty() }
            ids.filter { it !in hidden }.mapNotNull(byId::get).take(4)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().imePadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (q.isEmpty()) {
                if (recentApps.isNotEmpty()) {
                    item { SearchSection(if (settings?.recentApps.orEmpty().isNotEmpty()) "Recent" else "Favourites") }
                    items(recentApps, key = { "r-" + it.id }) { app ->
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).topBorder().tap(onLongClick = { nav.appSheet(app) }) { nav.launch(app) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) { Text(app.label, style = ts(20f, 300, lh = 1.4f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                item { SearchSection("Quick actions") }
                item {
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().height(52.dp).topBorder().tap { nav.go(Route.EventEditor(null)) }, verticalAlignment = Alignment.CenterVertically) {
                            Dot(DotBlue, 8.dp); Spacer(Modifier.width(10.dp))
                            Text("Add to Today", style = ts(17f, 300))
                        }
                        Row(Modifier.fillMaxWidth().height(52.dp).topBorder().tap { nav.go(Route.NoteEditor(null)) }, verticalAlignment = Alignment.CenterVertically) {
                            Dot(DotAmber, 8.dp); Spacer(Modifier.width(10.dp))
                            Text("Write a quick note", style = ts(17f, 300))
                        }
                        Row(Modifier.fillMaxWidth().height(52.dp).topBorder().tap { nav.go(Route.FocusStart) }, verticalAlignment = Alignment.CenterVertically) {
                            Dot(DotBlue, 8.dp); Spacer(Modifier.width(10.dp))
                            Text("Start Focus", style = ts(17f, 300))
                        }
                        if (held.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().height(52.dp).topBorder().tap { nav.go(Route.Held) }, verticalAlignment = Alignment.CenterVertically) {
                                Dot(DotAmber, 8.dp); Spacer(Modifier.width(10.dp))
                                Text("Review ${held.size} held", style = ts(17f, 300))
                            }
                        }
                        Row(Modifier.fillMaxWidth().height(52.dp).topBorder().tap { nav.go(Route.LauncherSettings) }, verticalAlignment = Alignment.CenterVertically) {
                            Dot(Muted, 8.dp); Spacer(Modifier.width(10.dp))
                            Text("Launcher settings", style = ts(17f, 300))
                        }
                        Divider()
                    }
                }
            }
            if (appHits.isNotEmpty()) {
                item { SearchSection("Apps") }
                items(appHits, key = { "a-" + it.id }) { app ->
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).topBorder().tap(onLongClick = { nav.appSheet(app) }) { nav.launch(app) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Text(app.label, style = ts(20f, 300, lh = 1.4f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
            if (spaceHits.isNotEmpty()) {
                item { SearchSection("Personal space") }
                items(spaceHits.size) { index ->
                    val hit = spaceHits[index]
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 59.dp).topBorder().tap(onClick = hit.open).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Centred on the title line, as in the design.
                        Dot(hit.colour, 8.dp, Modifier.padding(top = 8.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(hit.title, style = ts(17f, 300, lh = 1.4118f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(hit.meta, style = Type.small, maxLines = 1)
                        }
                    }
                }
            }
            if (q.isNotEmpty()) {
                if (contacts.isNotEmpty() || !access.contacts) item { SearchSection("Contacts") }
                items(contacts.size) { index ->
                    val contact = contacts[index]
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 59.dp).topBorder().tap { dial(contact.number) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(contact.name, style = ts(17f, 300, lh = 1.4118f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(contact.type, style = Type.small)
                        }
                        Text("Call", style = Type.labelMuted)
                    }
                }
                if (!access.contacts) item {
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).topBorder().tap { nav.go(Route.ContactsDenied) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Include contacts", style = ts(17f, 300, Muted, lh = 1.4118f), modifier = Modifier.weight(1f))
                        Text("Allow", style = Type.labelMuted)
                    }
                }
                item {
                    // Set 22 below the results, as in the design, with only a rule above it.
                    Row(
                        Modifier.fillMaxWidth().padding(top = 22.dp).height(52.dp).topBorder().tap(onClick = webSearch),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Search the web for “$q”", style = ts(17f, 300, lh = 1.4118f), modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("↗", style = Type.labelMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSection(title: String) {
    Text(
        title.uppercase(), style = Type.caps,
        modifier = Modifier.padding(top = 21.8.dp, bottom = 8.2.dp),
    )
}

@Composable
private fun SearchEmpty(query: String, onQuery: (String) -> Unit, contactsGranted: Boolean, nav: Nav, onWeb: () -> Unit) {
    val q = query.trim()
    P1Screen(
        title = "Search",
        subtitle = "No results for “$q”.",
        onBack = { nav.back() },
        actions = { SpaceButton("Clear search", { onQuery("") }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        FieldInput("Search", query, onQuery, "Search apps and personal space", imeAction = ImeAction.Search, onDone = onWeb)
        Text("Try another name.", style = ts(24f, 300, ls = -0.5f))
        Text("You can also search the web.", style = Type.bodyMuted)
        SpaceButton("Search the web for $q", onWeb, Modifier.fillMaxWidth())
        if (!contactsGranted) SpaceButton("Include contacts", { nav.go(Route.ContactsDenied) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun AppSheet(viewModel: LauncherViewModel, nav: Nav, app: LaunchableApp, onDismiss: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val s = settings ?: return
    val favourite = app.id in s.favourites
    val hidden = app.id in s.hidden
    val pause = s.pauseFor(app.id)
    val limit = s.limitFor(app.id)
    val minutes = (usage.perPackage[app.packageName] ?: 0L) / 60_000
    val opens = usage.opens[app.packageName] ?: 0
    FlatSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(app.label, style = Type.section, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (usage.granted) Text("$minutes min today", style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true))
        }
        if (usage.granted) {
            Text(
                when (opens) {
                    0 -> "Not opened today."
                    1 -> "Opened once today."
                    else -> "Opened $opens times today."
                },
                style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true), modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        if (!app.isSelf) {
            SheetRow("Pause before opening", if (pause > 0) "$pause s" else "Off") { onDismiss(); nav.go(Route.ChoosePause(app.id)) }
            SheetRow("Daily limit", if (limit > 0) "$limit min" else "Off") { onDismiss(); nav.go(Route.ChooseLimit(app.id)) }
        }
        SheetRow(if (favourite) "Remove from favourites" else "Add to favourites") {
            if (!favourite && s.favourites.size >= MAX_FAVOURITES) {
                viewModel.say("Home holds six favourites. Remove one first.")
                onDismiss(); nav.go(Route.EditFavourites)
            } else {
                viewModel.favourite(app, !favourite); onDismiss()
            }
        }
        SheetRow(if (hidden) "Show in All apps" else "Hide from All apps") { viewModel.hide(app, !hidden); onDismiss() }
        SheetRow("App info") { viewModel.appInfo(app); onDismiss() }
        SheetFooter { SpaceButton("Done", onDismiss, solid = true, height = 40.dp) }
    }
}

/** [countdown] false holds the count where it starts, as the design shows it. */
@Composable
fun PauseGateScreen(viewModel: LauncherViewModel, nav: Nav, appId: String, countdown: Boolean = true) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val app = viewModel.app(appId)
    if (app == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val total = remember { (settings?.pauseFor(appId) ?: 5).coerceAtLeast(1) }
    var left by remember { mutableIntStateOf(total) }
    var stayed by remember { mutableStateOf(false) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(Unit) {
        while (countdown && left > 0 && !stayed) { delay(1000); left-- }
    }
    LaunchedEffect(stayed) {
        if (stayed) {
            delay(if (reduced) 150 else 420)
            nav.back()
        }
    }
    val limit = settings?.limitFor(appId) ?: 0
    val minutes = (usage.perPackage[app.packageName] ?: 0L) / 60_000
    val opens = usage.opens[app.packageName] ?: 0
    val unlockBorder by animateColorAsState(if (left == 0) Accent else Hairline, Motion.quick(reduced), label = "openBorder")
    val unlockText by animateColorAsState(if (left == 0) Ink else Muted, Motion.quick(reduced), label = "openText")
    val breathProgress by animateFloatAsState(
        targetValue = 1f - (left.toFloat() / total),
        animationSpec = if (reduced) tween(0) else tween(1000, easing = LinearEasing),
        label = "breath",
    )
    Column(
        Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Offsets from the design's pause gate: dots 18 below the status bar, the name 72 below them.
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(if (total > 10) 10.dp else 14.dp)) {
            repeat(total) { index ->
                val active = index < left
                val dotAlpha by animateFloatAsState(if (active) 1f else 0.25f, Motion.quick(reduced), label = "pDotA")
                Box(Modifier.graphicsLayer { alpha = dotAlpha }) {
                    Dot(Accent, 6.dp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // Continuous 1dp hairline timer advancing evenly with each second.
        Box(Modifier.fillMaxWidth(0.35f).height(if (LocalDesign.current.isExpressive) 3.dp else 1.dp).clip(LocalDesign.current.barShape).background(Hairline)) {
            Box(Modifier.fillMaxWidth(breathProgress.coerceIn(0f, 1f)).fillMaxHeight().clip(LocalDesign.current.barShape).background(Accent))
        }
        Spacer(Modifier.height(60.dp))
        Text("Opening", style = Type.labelMuted)
        Spacer(Modifier.height(4.dp))
        Text(app.label, style = ts(40f, 300, lh = 1.1f, ls = -1.4f), textAlign = TextAlign.Center, maxLines = 2)
        Spacer(Modifier.height(40.dp))
        AnimatedContent(
            targetState = if (stayed) "✓" else "$left",
            transitionSpec = { Motion.fade(reduced) },
            label = "pauseCount",
        ) { value ->
            Text(
                value,
                style = ts(if (stayed) 96f else 128f, 200, color = if (stayed) Success else Ink, lh = 1f, ls = -5.12f, tnum = true),
            )
        }
        Spacer(Modifier.height(36.dp))
        Text(
            when {
                stayed -> "Stayed present."
                usage.granted && opens > 0 -> "Breathe out. You have opened it ${if (opens == 1) "once" else "$opens times"} today."
                else -> "Breathe out. Take a moment before it opens."
            },
            style = Type.bodyMuted, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 244.dp),
        )
        if (usage.granted) {
            Spacer(Modifier.height(36.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("Today", style = ts(14f, 300, Muted, lh = 1.4286f), modifier = Modifier.weight(1f))
                Text(if (limit > 0) "$minutes of $limit min" else "$minutes min", style = ts(14f, 300, lh = 1.4286f, tnum = true))
            }
            if (limit > 0) {
                Spacer(Modifier.height(8.dp))
                ProgressLine((minutes.toFloat() / limit).coerceIn(0f, 1f), Ink)
            }
        }
        Spacer(Modifier.weight(1f))
        SpaceButton(
            "Not now",
            {
                if (!stayed) {
                    viewModel.recordPauseHonoured()
                    stayed = true
                }
            },
            Modifier.fillMaxWidth(), solid = true, height = 48.dp, style = ts(16f, 300, lh = 1.25f),
        )
        Spacer(Modifier.height(10.dp))
        val pDesign = LocalDesign.current
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(pDesign.buttonShape)
                .background(if (pDesign.useTonalCards) SurfaceStrong else Paper)
                .then(if (pDesign.showBorderOnButtons) Modifier.border(1.dp, unlockBorder, pDesign.buttonShape) else Modifier)
                .tap(enabled = left == 0 && !stayed) {
                    when (viewModel.requestLaunch(app, skipPause = true)) {
                        LaunchDecision.Opened -> nav.back()
                        is LaunchDecision.Limit -> nav.replace(Route.LimitReached(app.id))
                        is LaunchDecision.Blocked -> nav.replace(Route.FocusBlocked(app.id))
                        else -> Unit
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (left > 0) "Open in $left s" else "Open ${app.label}",
                style = ts(16f, 300, unlockText, lh = 1.25f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.height(44.dp).tap { nav.appSheet(app) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text("Change for ${app.label}", style = Type.labelMuted)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun ProgressLine(fraction: Float, colour: Color, modifier: Modifier = Modifier) {
    val barShape = LocalDesign.current.barShape
    Box(modifier.fillMaxWidth().height(if (LocalDesign.current.isExpressive) 4.dp else 2.dp).clip(barShape).background(Hairline)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(barShape).background(colour))
    }
}

@Composable
fun ChoosePauseScreen(viewModel: LauncherViewModel, nav: Nav, appId: String) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val app = viewModel.app(appId) ?: run { LaunchedEffect(Unit) { nav.back() }; return }
    // Wait for settings so the saved pause is the one selected.
    val loaded = settings ?: return
    val options = listOf(0, 5, 15)
    var choice by rememberSaveable { mutableIntStateOf(options.indexOf(loaded.pausedApps[appId] ?: 0).coerceAtLeast(0)) }
    P1Screen(
        title = "Pause before opening",
        subtitle = app.label,
        onBack = { nav.back() },
        actions = {
            SpaceButton("Save", { viewModel.setPause(app, options[choice]); nav.back() }, Modifier.fillMaxWidth(), solid = true)
            SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth())
        },
    ) {
        Text("A moment to choose before the app opens.", style = Type.bodyMuted)
        Choices(listOf("Off", "5 s", "15 s"), choice, { choice = it })
        Divider()
        Text("Applies when you open ${app.label} from personal space.", style = Type.labelMuted)
    }
}

@Composable
fun ChooseLimitScreen(viewModel: LauncherViewModel, nav: Nav, appId: String) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val app = viewModel.app(appId) ?: run { LaunchedEffect(Unit) { nav.back() }; return }
    // Wait for settings so the saved limit is the one selected.
    val loaded = settings ?: return
    val presets = listOf(0, 15, 30, 45, 60)
    val current = loaded.limitFor(appId)
    var choice by rememberSaveable { mutableIntStateOf(presets.indexOf(current).let { if (it < 0) 5 else it }) }
    var custom by rememberSaveable { mutableStateOf(if (current > 0) current.toString() else "") }
    val pick = { index: Int ->
        choice = index
        if (index < 5) custom = if (presets[index] > 0) presets[index].toString() else ""
    }
    val minutes = if (choice == 5) custom.toIntOrNull()?.coerceIn(1, 1440) ?: 0 else presets[choice]
    val used = (usage.perPackage[app.packageName] ?: 0L) / 60_000
    P1Screen(
        title = "Daily limit",
        subtitle = app.label,
        onBack = { nav.back() },
        actions = {
            SpaceButton("Save", {
                if (choice == 5 && minutes == 0) viewModel.say("Enter the minutes first.") else { viewModel.setLimit(app, minutes); nav.back() }
            }, Modifier.fillMaxWidth(), solid = true)
            SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth())
        },
    ) {
        Text("Time for this app each day.", style = Type.bodyMuted)
        Choices(listOf("Off", "15 min", "30 min"), if (choice < 3) choice else -1, { pick(it) })
        Choices(listOf("45 min", "60 min", "Custom"), if (choice >= 3) choice - 3 else -1, { pick(it + 3) })
        // Always shown, as in the design: it mirrors the chosen preset, and typing picks Custom.
        FieldInput(
            "Custom limit in minutes", custom,
            { value ->
                custom = value.filter(Char::isDigit).take(4)
                choice = presets.indexOf(custom.toIntOrNull() ?: -1).takeIf { it > 0 } ?: 5
            },
            "30", keyboardType = KeyboardType.Number,
        )
        if (usage.granted) {
            Text(if (minutes > 0) "Today · $used of $minutes min" else "Today · $used min", style = Type.labelMuted)
        }
        Divider()
        Text("The limit is checked when you open the app from personal space.", style = Type.labelMuted)
    }
}

@Composable
fun LimitReachedScreen(viewModel: LauncherViewModel, nav: Nav, appId: String) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val app = viewModel.app(appId) ?: run { LaunchedEffect(Unit) { nav.back() }; return }
    val limit = settings?.limitFor(appId) ?: 0
    val used = (usage.perPackage[app.packageName] ?: 0L) / 60_000
    P1Screen(
        title = "Enough for today",
        subtitle = app.label,
        onBack = { nav.back() },
        actions = { SpaceButton("Back to Home", { nav.home() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        Text("$used of $limit min", style = ts(40f, 200, ls = -0.5f, tnum = true))
        Divider()
        Text("You have reached your daily limit. Come back tomorrow.", style = Type.bodyMuted)
        SpaceButton("Change daily limit", { nav.replace(Route.ChooseLimit(app.id)) }, Modifier.fillMaxWidth())
    }
}

/** [initialMoved] opens it as just after that app moved up. */
@Composable
fun EditFavouritesScreen(viewModel: LauncherViewModel, nav: Nav, initialMoved: String? = null) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val byId = apps.orEmpty().associateBy { it.id }
    val favourites = settings?.favourites.orEmpty().mapNotNull(byId::get)
    var moved by rememberSaveable { mutableStateOf(initialMoved) }
    val full = favourites.size >= MAX_FAVOURITES
    val movedApp = moved?.let(byId::get)
    val movedIndex = movedApp?.let { favourites.indexOf(it) } ?: -1
    P1Screen(
        title = "Favourites",
        subtitle = when {
            movedApp != null && movedIndex == 0 -> "${movedApp.label} moved to the top."
            movedApp != null -> "${movedApp.label} moved up."
            favourites.isEmpty() -> "Choose up to six apps for Home."
            full -> "Six apps on Home. Move an app up or remove it."
            else -> "${favourites.size} of six apps on Home. Move an app up or remove it."
        },
        onBack = { nav.back() },
        actions = {
            SpaceButton("Add an app", { nav.go(Route.AddFavourite) }, Modifier.fillMaxWidth())
            SpaceButton("Done", { nav.home() }, Modifier.fillMaxWidth(), solid = true)
        },
    ) {
        if (movedApp != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                favourites.forEachIndexed { index, app ->
                    ListRow(app.label, if (index == 0) "First" else "Move up", onClick = {
                        if (index > 0) { viewModel.moveFavourite(app, -1); moved = app.id } else moved = null
                    })
                }
            }
        } else {
            favourites.forEachIndexed { index, app ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(app.label, style = Type.body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        SpaceButton("Up", {
                            if (index > 0) { viewModel.moveFavourite(app, -1); moved = app.id } else viewModel.say("${app.label} is already first.")
                        }, height = 44.dp, style = ts(12f, 300), paddingH = 12.dp)
                        SpaceButton("Remove", { viewModel.favourite(app, false) }, height = 44.dp, style = ts(12f, 300), paddingH = 12.dp)
                    }
                    Divider()
                }
            }
            if (favourites.isEmpty()) Text("Home has no favourites yet.", style = Type.bodyMuted)
        }
    }
}

@Composable
fun AddFavouriteScreen(viewModel: LauncherViewModel, nav: Nav) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val favourites = settings?.favourites.orEmpty()
    val hidden = settings?.hidden.orEmpty()
    val full = favourites.size >= MAX_FAVOURITES
    val list = apps.orEmpty().filter { it.id !in hidden && (query.isBlank() || it.label.contains(query.trim(), true)) }
    P1Screen(
        title = "Add a favourite",
        subtitle = "Choose an app for your home screen.",
        onBack = { nav.back() },
        actions = { SpaceButton("Done", { nav.back() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        FieldInput("Search apps", query, { query = it }, "Search by name")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            list.forEach { app ->
                val on = app.id in favourites
                ListRow(app.label, if (on) "On Home" else "Add", onClick = if (on) null else {
                    {
                        if (full) {
                            viewModel.say("Home holds six apps. Remove one first.")
                        } else {
                            viewModel.favourite(app, true)
                            nav.backTo(Route.EditFavourites)
                        }
                    }
                })
            }
            if (apps == null) Text("Loading apps…", style = Type.bodyMuted)
            else if (list.isEmpty()) Text("No apps match.", style = Type.bodyMuted, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
fun HiddenAppsScreen(viewModel: LauncherViewModel, nav: Nav) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val hidden = apps.orEmpty().filter { it.id in settings?.hidden.orEmpty() }
    if (hidden.isEmpty()) {
        P1Screen(
            title = "Hidden apps",
            onBack = { nav.back() },
            actions = { SpaceButton("All apps", { nav.replace(Route.Apps) }, Modifier.fillMaxWidth(), solid = true) },
        ) {
            Text("No hidden apps", style = ts(24f, 300, ls = -0.5f))
            Text("Apps you hide from All apps appear here.", style = Type.bodyMuted)
        }
        return
    }
    P1Screen(
        title = "Hidden apps",
        subtitle = "Show an app in All apps again.",
        onBack = { nav.back() },
        actions = { SpaceButton("Done", { nav.back() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { hidden.forEach { app -> ListRow(app.label, "Unhide", onClick = { viewModel.hide(app, false) }) } }
    }
}
