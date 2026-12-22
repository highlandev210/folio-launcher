package dev.personalspace.launcher.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.DialogInterface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.data.db.EventEntity
import dev.personalspace.launcher.data.db.NoteEntity
import dev.personalspace.launcher.data.db.ProjectEntity
import dev.personalspace.launcher.data.db.ProjectStatus
import dev.personalspace.launcher.ui.Choices
import dev.personalspace.launcher.ui.FieldInput
import dev.personalspace.launcher.ui.FieldValue
import dev.personalspace.launcher.ui.Hairline
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.ts
import java.time.LocalDate
import java.time.LocalTime

private fun pickDate(context: Context, initial: LocalDate, onClear: (() -> Unit)?, onPick: (LocalDate) -> Unit) {
    val dialog = DatePickerDialog(
        context, { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day)) },
        initial.year, initial.monthValue - 1, initial.dayOfMonth,
    )
    if (onClear != null) dialog.setButton(DialogInterface.BUTTON_NEUTRAL, "Clear") { _, _ -> onClear() }
    dialog.show()
}

private fun pickTime(context: Context, initial: LocalTime, onPick: (LocalTime) -> Unit) {
    TimePickerDialog(
        context, { _, hour, minute -> onPick(LocalTime.of(hour, minute)) },
        initial.hour, initial.minute, true, // 24-hour, as everywhere in the design
    ).show()
}

/** Editor statuses map onto the stored project statuses. */
private val editorStatuses = listOf("Active" to ProjectStatus.Active, "Waiting" to ProjectStatus.Paused, "Done" to ProjectStatus.Shipped)

@Composable
fun ProjectEditorScreen(viewModel: LauncherViewModel, nav: Nav, id: Long?) {
    val context = LocalContext.current
    var loaded by remember { mutableStateOf<ProjectEntity?>(null) }
    var ready by rememberSaveable { mutableStateOf(id == null) }
    var name by rememberSaveable { mutableStateOf("") }
    var next by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf(ProjectStatus.Active.name) }
    var due by rememberSaveable { mutableStateOf<Long?>(null) }
    var colour by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(id) {
        if (id != null) {
            val project = viewModel.project(id)
            loaded = project
            if (!ready && project != null) {
                name = project.name; next = project.nextStep; status = project.status; due = project.dueEpochDay; colour = project.colour
            }
            ready = true
        }
    }
    val save = {
        if (name.isBlank()) {
            viewModel.say("Name the project first.")
        } else {
            val base = loaded ?: ProjectEntity(name = name)
            viewModel.saveProject(base.copy(name = name.trim(), nextStep = next.trim(), status = status, dueEpochDay = due, colour = colour))
            nav.back()
        }
    }
    P1Screen(
        title = if (id == null) "New project" else "Edit project",
        subtitle = "One clear next step.",
        onBack = { nav.back() },
        actions = {
            SpaceButton(if (id == null) "Add project" else "Save project", save, Modifier.fillMaxWidth(), solid = true)
            if (id != null) {
                SpaceButton("Delete project", { viewModel.removeProject(id); nav.back() }, Modifier.fillMaxWidth(), textColor = dev.personalspace.launcher.ui.DotRose)
            } else {
                SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth())
            }
        },
    ) {
        FieldInput("Project name", name, { name = it }, "Name your project")
        FieldInput("Next step", next, { next = it }, "What comes next?")
        Text("Status", style = ts(12f, 300, Muted))
        Choices(editorStatuses.map { it.first }, editorStatuses.indexOfFirst { it.second.name == status }, { status = editorStatuses[it].second.name })
        FieldValue(
            "Due date · optional",
            due?.let { Formats.dayMonthYear(LocalDate.ofEpochDay(it)) } ?: "Choose a date",
            { pickDate(context, due?.let(LocalDate::ofEpochDay) ?: LocalDate.now(), if (due != null) ({ due = null }) else null) { due = it.toEpochDay() } },
            isPlaceholder = due == null,
        )
        Text("Project colour", style = ts(12f, 300, Muted))
        Choices(listOf("Blue", "Amber", "Green"), colour.coerceIn(0, 2), { colour = it })
    }
}

@Composable
fun NoteEditorScreen(viewModel: LauncherViewModel, nav: Nav, id: Long?) {
    var loaded by remember { mutableStateOf<NoteEntity?>(null) }
    var ready by rememberSaveable { mutableStateOf(id == null) }
    var text by rememberSaveable { mutableStateOf("") }
    var done by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (id != null) {
            val note = viewModel.note(id)
            loaded = note
            if (!ready && note != null) { text = note.text; done = note.done }
            ready = true
        }
    }
    P1Screen(
        title = if (id == null) "New note" else "Edit note",
        subtitle = "Working notes",
        onBack = { nav.back() },
        actions = {
            SpaceButton(if (id == null) "Add note" else "Save note", {
                if (text.isBlank()) {
                    viewModel.say("Write the note first.")
                } else {
                    viewModel.saveNote((loaded ?: NoteEntity(text = text)).copy(text = text.trim(), done = done))
                    nav.back()
                }
            }, Modifier.fillMaxWidth(), solid = true)
            if (id != null) {
                SpaceButton("Delete note", { viewModel.removeNote(id); nav.back() }, Modifier.fillMaxWidth(), textColor = dev.personalspace.launcher.ui.DotRose)
            } else {
                SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth())
            }
        },
    ) {
        // The design gives the note a 168 tall block, with the underline straight after the text.
        FieldInput("Note", text, { text = it }, "What’s on your mind?", Modifier.heightIn(min = 168.dp), singleLine = false)
        Column { ListRow("Status", if (done) "Done" else "Open", onClick = { done = !done }, button = false) }
        Text("Notes stay on this phone.", style = Type.labelMuted)
    }
}

@Composable
fun EventEditorScreen(viewModel: LauncherViewModel, nav: Nav, id: Long?, epochDay: Long?) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var loaded by remember { mutableStateOf<EventEntity?>(null) }
    var ready by rememberSaveable { mutableStateOf(id == null) }
    var title by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(epochDay ?: LocalDate.now().toEpochDay()) }
    var allDay by rememberSaveable { mutableStateOf(true) }
    var start by rememberSaveable { mutableIntStateOf(16 * 60) }
    var end by rememberSaveable { mutableIntStateOf(16 * 60 + 30) }
    var projectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (id != null) {
            val event = viewModel.event(id)
            loaded = event
            if (!ready && event != null) {
                title = event.title; day = event.epochDay; allDay = event.allDay
                start = event.startMinute ?: start; end = event.endMinute ?: (start + 30); projectId = event.projectId
            }
            ready = true
        }
    }
    fun time(minute: Int) = LocalTime.of((minute / 60) % 24, minute % 60)
    P1Screen(
        title = if (id == null) "New event" else "Edit event",
        subtitle = "Your schedule",
        onBack = { nav.back() },
        actions = {
            SpaceButton(if (id == null) "Add event" else "Save event", save@{
                if (title.isBlank()) {
                    viewModel.say("Give the event a title first.")
                    return@save
                }
                val base = loaded ?: EventEntity(title = title, epochDay = day)
                viewModel.saveEvent(
                    base.copy(
                        title = title.trim(), epochDay = day, allDay = allDay,
                        startMinute = if (allDay) null else start, endMinute = if (allDay) null else end, projectId = projectId,
                    ),
                )
                nav.back()
            }, Modifier.fillMaxWidth(), solid = true)
            if (id != null) {
                SpaceButton("Delete event", {
                    loaded?.let { viewModel.removeItem(dev.personalspace.launcher.data.AgendaItem("local-$id", it.title, LocalDate.ofEpochDay(it.epochDay), it.allDay, null, null, 0L, it.done, dev.personalspace.launcher.data.ItemSource.Local, localId = id)) }
                    nav.back()
                }, Modifier.fillMaxWidth(), textColor = dev.personalspace.launcher.ui.DotRose)
            } else {
                SpaceButton("Cancel", { nav.back() }, Modifier.fillMaxWidth())
            }
        },
    ) {
        FieldInput("Title", title, { title = it }, "What’s happening?")
        val todayDay = LocalDate.now().toEpochDay()
        Choices(
            listOf("Today", "Tomorrow", "Pick date"),
            when (day) { todayDay -> 0; todayDay + 1 -> 1; else -> 2 },
            { choice ->
                when (choice) {
                    0 -> day = todayDay
                    1 -> day = todayDay + 1
                    else -> pickDate(context, LocalDate.ofEpochDay(day), null) { day = it.toEpochDay() }
                }
            },
        )
        FieldValue("Date", Formats.dayMonthYear(LocalDate.ofEpochDay(day)), {
            pickDate(context, LocalDate.ofEpochDay(day), null) { day = it.toEpochDay() }
        })
        Choices(listOf("All day", "30 min", "1 hour"), when { allDay -> 0; end - start == 30 -> 1; end - start == 60 -> 2; else -> -1 }, { choice ->
            when (choice) {
                0 -> allDay = true
                1 -> { allDay = false; end = (start + 30).coerceAtMost(23 * 60 + 59) }
                else -> { allDay = false; end = (start + 60).coerceAtMost(23 * 60 + 59) }
            }
        })
        FieldValue(
            "Time · when timed",
            "${Formats.shortTime(time(start))} – ${Formats.shortTime(time(end))}",
            {
                allDay = false
                pickTime(context, time(start)) { picked ->
                    val length = (end - start).coerceAtLeast(15)
                    start = picked.hour * 60 + picked.minute
                    pickTime(context, time(start + length)) { e ->
                        end = (e.hour * 60 + e.minute).let { if (it <= start) start + length else it }
                    }
                }
            },
        )
        Box {
            Column {
                ListRow("Project · optional", projects.find { it.id == projectId }?.name ?: "None", onClick = { menu = true }, button = false)
            }
            DropdownMenu(
                expanded = menu, onDismissRequest = { menu = false }, containerColor = Paper,
                shape = RectangleShape, border = BorderStroke(1.dp, Hairline), tonalElevation = 0.dp, shadowElevation = 2.dp,
            ) {
                DropdownMenuItem(text = { Text("None", style = Type.label) }, onClick = { projectId = null; menu = false })
                projects.forEach { p ->
                    DropdownMenuItem(text = { Text(p.name, style = Type.label) }, onClick = { projectId = p.id; menu = false })
                }
            }
        }
        Text("Saved in personal space.", style = Type.labelMuted)
    }
}
