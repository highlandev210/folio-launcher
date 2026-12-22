package dev.personalspace.launcher.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.personalspace.launcher.data.AccessState
import dev.personalspace.launcher.service.Glance
import dev.personalspace.launcher.ui.HOME_PAGE
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.NightPaper
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.PersonalSpaceTheme
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SPACE_PAGE
import dev.personalspace.launcher.ui.screens.AddFavouriteScreen
import dev.personalspace.launcher.ui.screens.AllAppsScreen
import dev.personalspace.launcher.ui.screens.AppSheet
import dev.personalspace.launcher.ui.screens.CalendarDeniedScreen
import dev.personalspace.launcher.ui.screens.CalendarErrorScreen
import dev.personalspace.launcher.ui.screens.ChooseLimitScreen
import dev.personalspace.launcher.ui.screens.ChoosePauseScreen
import dev.personalspace.launcher.ui.screens.ContactsDeniedScreen
import dev.personalspace.launcher.ui.screens.EditFavouritesScreen
import dev.personalspace.launcher.ui.screens.EventEditorScreen
import dev.personalspace.launcher.ui.screens.FocusAppsScreen
import dev.personalspace.launcher.ui.screens.FocusBlockedScreen
import dev.personalspace.launcher.ui.screens.FocusItemScreen
import dev.personalspace.launcher.ui.screens.FocusRunningScreen
import dev.personalspace.launcher.ui.screens.FocusStartScreen
import dev.personalspace.launcher.ui.screens.HeldDeniedScreen
import dev.personalspace.launcher.ui.screens.HeldScreen
import dev.personalspace.launcher.ui.screens.HiddenAppsScreen
import dev.personalspace.launcher.ui.screens.HomePager
import dev.personalspace.launcher.ui.screens.JumpGridSheet
import dev.personalspace.launcher.ui.screens.LauncherSettingsScreen
import dev.personalspace.launcher.ui.screens.LimitReachedScreen
import dev.personalspace.launcher.ui.screens.NoteEditorScreen
import dev.personalspace.launcher.ui.screens.OnboardingScreen
import dev.personalspace.launcher.ui.screens.PauseGateScreen
import dev.personalspace.launcher.ui.screens.PermissionsScreen
import dev.personalspace.launcher.ui.screens.ProjectEditorScreen
import dev.personalspace.launcher.ui.screens.RestrictedHelpSheet
import dev.personalspace.launcher.ui.screens.RssErrorScreen
import dev.personalspace.launcher.ui.screens.ScreenTimeScreen
import dev.personalspace.launcher.ui.screens.SearchScreen
import dev.personalspace.launcher.ui.screens.SpaceSettingsScreen
import dev.personalspace.launcher.ui.screens.UsageDeniedScreen

/** What the design's screens assume the phone grants, unless a screen says otherwise. */
val DesignAccess = AccessState(
    isHome = true, usage = true, notificationListener = true, dnd = true,
    contacts = true, calendar = false, postNotifications = true,
)

/**
 * One artboard of the Tidy file, shown over [SampleSpace]: [name] matches the artboard's render,
 * [setup] puts the sample into the artboard's state and [access] is what the phone is taken to grant.
 */
class GalleryScreen(
    val name: String,
    val page: Int = HOME_PAGE,
    val seed: Boolean = true,
    val sheet: Boolean = false,
    val dark: Boolean = false,
    val access: AccessState = DesignAccess,
    val setup: suspend SampleSpace.() -> Unit = {},
    val content: @Composable SampleSpace.(Nav) -> Unit,
)

object GalleryScreens {
    val all: List<GalleryScreen> = listOf(
        GalleryScreen("00-launcher") { HomePager(viewModel, it) },
        GalleryScreen("01-home", SPACE_PAGE) { HomePager(viewModel, it) },
        GalleryScreen("02-connectors") { SpaceSettingsScreen(viewModel, it, 0) },
        GalleryScreen("03-rss") { SpaceSettingsScreen(viewModel, it, 1) },
        GalleryScreen("04-prefs") { SpaceSettingsScreen(viewModel, it, 2) },
        GalleryScreen("05-apps") { AllAppsScreen(viewModel, it) },
        GalleryScreen("06-search", setup = { listOf("Files", "Find Hub").forEach { settings.setHidden(id(it), false) } }) {
            SearchScreen(viewModel, it, initialQuery = "fi")
        },
        GalleryScreen("07-pause") { PauseGateScreen(viewModel, it, id("Instagram"), countdown = false) },
        GalleryScreen("08-appsheet", sheet = true) { nav -> AppSheet(viewModel, nav, apps.getValue("Instagram")) {} },
        GalleryScreen("09-held") { HeldScreen(viewModel, it) },
        GalleryScreen("10-focus", setup = { focus() }) { FocusRunningScreen(viewModel, it) },
        GalleryScreen("11-screentime") { ScreenTimeScreen(viewModel, it) },
        GalleryScreen("12-lsettings") { LauncherSettingsScreen(viewModel, it) },
        GalleryScreen("13-glance", dark = true) { Glance(held) },
        GalleryScreen("14-jumpgrid", sheet = true) { JumpGridSheet(setOf("C", "I", "M", "N", "P"), 24, {}, {}) },
        GalleryScreen("15-frw", seed = false) { OnboardingScreen(viewModel, it, 0) },
        GalleryScreen("16-frh", seed = false, access = DesignAccess.copy(isHome = false)) { OnboardingScreen(viewModel, it, 1) },
        GalleryScreen("17-frp", seed = false, access = AccessState()) { OnboardingScreen(viewModel, it, 2) },
        GalleryScreen("18-restrict", sheet = true) { RestrictedHelpSheet {} },
        GalleryScreen("19-p1-fav") { EditFavouritesScreen(viewModel, it) },
        GalleryScreen("20-p1-fav-moved", setup = { settings.moveFavourite(id("Messages"), -1) }) {
            EditFavouritesScreen(viewModel, it, initialMoved = id("Messages"))
        },
        GalleryScreen("21-p1-fav-add") { AddFavouriteScreen(viewModel, it) },
        GalleryScreen(
            "22-p1-hidden",
            setup = {
                listOf("Browser", "Clock", "Files", "Find Hub", "Settings").forEach { settings.setHidden(id(it), false) }
                settings.setHidden(id("Instagram"), true)
            },
        ) { HiddenAppsScreen(viewModel, it) },
        GalleryScreen("23-p1-hidden-empty", setup = { apps.keys.forEach { settings.setHidden(id(it), false) } }) {
            HiddenAppsScreen(viewModel, it)
        },
        GalleryScreen("24-p1-pause") { ChoosePauseScreen(viewModel, it, id("Instagram")) },
        GalleryScreen("25-p1-limit") { ChooseLimitScreen(viewModel, it, id("Instagram")) },
        GalleryScreen(
            "26-p1-limit-reached",
            setup = { usage.value = usage.value.copy(perPackage = usage.value.perPackage + (pkg("Instagram") to 30 * 60_000L)) },
        ) { LimitReachedScreen(viewModel, it, id("Instagram")) },
        GalleryScreen("27-p1-focus-start") { FocusStartScreen(viewModel, it) },
        GalleryScreen("28-p1-focus-apps") { FocusAppsScreen(viewModel, it) },
        GalleryScreen("29-p1-focus-item") { FocusItemScreen(viewModel, it) },
        GalleryScreen("30-p1-focus-blocked", setup = { focus() }) { FocusBlockedScreen(viewModel, it, id("Instagram")) },
        GalleryScreen(
            "31-p1-access",
            access = DesignAccess.copy(notificationListener = false, contacts = false, calendar = false),
        ) { PermissionsScreen(viewModel, it) },
        GalleryScreen("32-p1-held-denied", access = DesignAccess.copy(notificationListener = false)) { HeldDeniedScreen(it) },
        GalleryScreen("33-p1-usage-denied", access = DesignAccess.copy(usage = false)) { UsageDeniedScreen(it) },
        GalleryScreen("34-p1-contacts-denied", access = DesignAccess.copy(contacts = false)) { ContactsDeniedScreen(viewModel, it) },
        GalleryScreen("35-p1-calendar-denied") { CalendarDeniedScreen(viewModel, it) },
        GalleryScreen("36-p1-project-new") { ProjectEditorScreen(viewModel, it, null) },
        GalleryScreen("37-p1-project-edit") { ProjectEditorScreen(viewModel, it, fieldnotes) },
        GalleryScreen("38-p1-note-new") { NoteEditorScreen(viewModel, it, null) },
        GalleryScreen("39-p1-note-edit") { NoteEditorScreen(viewModel, it, noteId) },
        GalleryScreen("40-p1-event-new") { EventEditorScreen(viewModel, it, null, null) },
        GalleryScreen("41-p1-event-edit") { EventEditorScreen(viewModel, it, reviewId, null) },
        GalleryScreen("42-p1-home-empty", seed = false, setup = { settings.setOnboarded() }) { HomePager(viewModel, it) },
        GalleryScreen("43-p1-space-empty", SPACE_PAGE, seed = false) { HomePager(viewModel, it) },
        GalleryScreen("44-p1-held-empty", seed = false) { HeldScreen(viewModel, it) },
        GalleryScreen("45-p1-search-empty", access = DesignAccess.copy(contacts = false)) {
            SearchScreen(viewModel, it, initialQuery = "sketch")
        },
        GalleryScreen("46-p1-rss-error", setup = { db.feeds().update(db.feeds().feed(feedId)!!.copy(lastError = "Timeout")) }) {
            RssErrorScreen(viewModel, it, feedId)
        },
        GalleryScreen("47-p1-calendar-error", setup = { brokenCalendar() }) { CalendarErrorScreen(viewModel, it, calendarId) },
    )

    fun named(name: String) = all.first { it.name == name }
}

/**
 * Shows [screen] over [sample] the way the launcher hosts it. [statusBars] adds the design's 32 status row
 * and 28 gesture area, for renders where the platform draws no system bars.
 */
@Composable
fun GalleryHost(
    sample: SampleSpace,
    screen: GalleryScreen,
    statusBars: Boolean = false,
    dark: Boolean? = null,
    style: dev.personalspace.launcher.data.AppThemeStyle = dev.personalspace.launcher.data.AppThemeStyle.Editorial,
) {
    val stack = remember { mutableStateListOf<Route>(Route.Root) }
    val pager = rememberPagerState(initialPage = screen.page, pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val nav = remember { Nav(stack, pager, scope, sample.viewModel, {}, {}) }
    PersonalSpaceTheme(dark ?: isSystemInDarkTheme(), style = style) {
        Column(Modifier.fillMaxSize().background(if (screen.dark) NightPaper else Paper)) {
            if (statusBars && !screen.dark) Spacer(Modifier.fillMaxWidth().height(32.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) { screen.content(sample, nav) }
            if (statusBars && !screen.dark) Spacer(Modifier.fillMaxWidth().height(28.dp))
        }
    }
}
