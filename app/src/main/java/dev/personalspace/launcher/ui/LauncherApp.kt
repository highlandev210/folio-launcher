package dev.personalspace.launcher.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import dev.personalspace.launcher.LaunchDecision
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.data.LaunchableApp
import dev.personalspace.launcher.ui.screens.AddFavouriteScreen
import dev.personalspace.launcher.ui.screens.AllAppsScreen
import dev.personalspace.launcher.ui.screens.AppSheet
import dev.personalspace.launcher.ui.screens.CalendarDeniedScreen
import dev.personalspace.launcher.ui.screens.CalendarErrorScreen
import dev.personalspace.launcher.ui.screens.ChooseLimitScreen
import dev.personalspace.launcher.ui.screens.ChoosePauseScreen
import dev.personalspace.launcher.ui.screens.ConnectCalendarScreen
import dev.personalspace.launcher.ui.screens.ContactsDeniedScreen
import dev.personalspace.launcher.ui.screens.EditFavouritesScreen
import dev.personalspace.launcher.ui.screens.EventEditorScreen
import dev.personalspace.launcher.ui.screens.FocusAppsScreen
import dev.personalspace.launcher.ui.screens.FocusBlockedScreen
import dev.personalspace.launcher.ui.screens.FocusCompleteScreen
import dev.personalspace.launcher.ui.screens.FocusItemScreen
import dev.personalspace.launcher.ui.screens.FocusRunningScreen
import dev.personalspace.launcher.ui.screens.FocusStartScreen
import dev.personalspace.launcher.ui.screens.HeldDeniedScreen
import dev.personalspace.launcher.ui.screens.HeldScreen
import dev.personalspace.launcher.ui.screens.HiddenAppsScreen
import dev.personalspace.launcher.ui.screens.HomePager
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Destinations. Home is the root pager with personal space on the left. */
sealed interface Route {
    data object Root : Route
    data class Onboarding(val step: Int) : Route
    data object Apps : Route
    data object Search : Route
    data class PauseGate(val appId: String) : Route
    data class LimitReached(val appId: String) : Route
    data class FocusBlocked(val appId: String) : Route
    data object Held : Route
    data object HeldDenied : Route
    data object FocusStart : Route
    data object FocusApps : Route
    data object FocusItem : Route
    data object FocusRunning : Route
    data class FocusComplete(val item: String?, val source: String?, val durationMinutes: Int, val heldCount: Int) : Route
    data object ScreenTime : Route
    data object UsageDenied : Route
    data object LauncherSettings : Route
    data object EditFavourites : Route
    data object AddFavourite : Route
    data object HiddenApps : Route
    data class ChoosePause(val appId: String) : Route
    data class ChooseLimit(val appId: String) : Route
    data object Permissions : Route
    data object ContactsDenied : Route
    data object CalendarDenied : Route
    data class SpaceSettings(val tab: Int) : Route
    data class ConnectCalendar(val provider: String) : Route
    data class CalendarError(val id: Long) : Route
    data class RssError(val id: Long) : Route
    data class ProjectEditor(val id: Long?) : Route
    data class NoteEditor(val id: Long?) : Route
    data class EventEditor(val id: Long?, val epochDay: Long? = null) : Route
}

const val SPACE_PAGE = 0
const val HOME_PAGE = 1

/** Navigation for screens: a back stack over the Home pager. */
class Nav(
    private val stack: SnapshotStateList<Route>,
    val pager: PagerState,
    private val scope: CoroutineScope,
    private val viewModel: LauncherViewModel,
    private val showSheet: (String) -> Unit,
    val showRestricted: () -> Unit,
) {
    val current: Route get() = stack.last()

    fun go(route: Route) {
        if (stack.lastOrNull() != route) stack.add(route)
    }

    fun replace(route: Route) {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        go(route)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    /** Back to a route already in the stack, or replaces the current screen with it. */
    fun backTo(route: Route) {
        val index = stack.lastIndexOf(route)
        if (index >= 0) {
            while (stack.size > index + 1) stack.removeAt(stack.lastIndex)
        } else {
            replace(route)
        }
    }

    fun home(page: Int = HOME_PAGE, animate: Boolean = true) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        if (stack.firstOrNull() !is Route.Root) return
        scope.launch { if (animate) pager.animateScrollToPage(page) else pager.scrollToPage(page) }
    }

    fun appSheet(app: LaunchableApp) = showSheet(app.id)

    /** Opens an app through Focus, daily limits and pauses. */
    fun launch(app: LaunchableApp) {
        when (val decision = viewModel.requestLaunch(app)) {
            LaunchDecision.Self -> home(SPACE_PAGE)
            is LaunchDecision.Blocked -> go(Route.FocusBlocked(decision.app.id))
            is LaunchDecision.Limit -> go(Route.LimitReached(decision.app.id))
            is LaunchDecision.Pause -> go(Route.PauseGate(decision.app.id))
            LaunchDecision.Opened, LaunchDecision.Failed -> Unit
        }
    }
}

@Composable
fun LauncherApp(viewModel: LauncherViewModel, homeRequest: Int, openRequest: String?, openCount: Int) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val undoAction by viewModel.undo.collectAsStateWithLifecycle()
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = HOME_PAGE, pageCount = { 2 })
    val stack = remember { mutableStateListOf<Route>() }
    var sheetAppId by remember { mutableStateOf<String?>(null) }
    var restricted by remember { mutableStateOf(false) }
    val nav = remember(viewModel) {
        Nav(stack, pager, scope, viewModel, { sheetAppId = it }, { restricted = true })
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    val loaded = settings
    LaunchedEffect(loaded?.onboarded) {
        if (loaded == null) return@LaunchedEffect
        val root: Route = if (loaded.onboarded) Route.Root else Route.Onboarding(0)
        if (stack.isEmpty()) stack.add(root)
        else if (stack.first() != root && (root is Route.Root || stack.first() is Route.Root)) {
            stack.clear(); stack.add(root)
        }
    }
    LaunchedEffect(homeRequest) {
        if (homeRequest == 0 || stack.isEmpty()) return@LaunchedEffect
        sheetAppId = null
        restricted = false
        nav.home(HOME_PAGE, animate = stack.size == 1)
    }
    LaunchedEffect(openCount, stack.isNotEmpty()) {
        if (openCount == 0 || stack.isEmpty() || stack.first() !is Route.Root) return@LaunchedEffect
        sheetAppId = null
        when (openRequest) {
            "held" -> { nav.home(HOME_PAGE, animate = false); nav.go(Route.Held) }
            "home" -> nav.home(HOME_PAGE, animate = false)
        }
    }

    Surface(Modifier.fillMaxSize(), color = Paper) {
        if (stack.isEmpty()) return@Surface
        Box(Modifier.fillMaxSize()) {
            val expressive = LocalDesign.current.isExpressive
            NavDisplay(
                backStack = stack,
                onBack = { nav.back() },
                transitionSpec = { Motion.slide(dir = 1, reduced = reduced, expressive = expressive) },
                popTransitionSpec = { Motion.slide(dir = -1, reduced = reduced, expressive = expressive) },
                predictivePopTransitionSpec = { Motion.slide(dir = -1, reduced = reduced, expressive = expressive) },
                entryProvider = entryProvider {
                    entry<Route.Root> { HomePager(viewModel, nav) }
                    entry<Route.Onboarding> { OnboardingScreen(viewModel, nav, it.step) }
                    entry<Route.Apps> { AllAppsScreen(viewModel, nav) }
                    entry<Route.Search> { SearchScreen(viewModel, nav) }
                    entry<Route.PauseGate> { PauseGateScreen(viewModel, nav, it.appId) }
                    entry<Route.LimitReached> { LimitReachedScreen(viewModel, nav, it.appId) }
                    entry<Route.FocusBlocked> { FocusBlockedScreen(viewModel, nav, it.appId) }
                    entry<Route.Held> { HeldScreen(viewModel, nav) }
                    entry<Route.HeldDenied> { HeldDeniedScreen(nav) }
                    entry<Route.FocusStart> { FocusStartScreen(viewModel, nav) }
                    entry<Route.FocusApps> { FocusAppsScreen(viewModel, nav) }
                    entry<Route.FocusItem> { FocusItemScreen(viewModel, nav) }
                    entry<Route.FocusRunning> { FocusRunningScreen(viewModel, nav) }
                    entry<Route.FocusComplete> { FocusCompleteScreen(viewModel, nav, it.item, it.source, it.durationMinutes, it.heldCount) }
                    entry<Route.ScreenTime> { ScreenTimeScreen(viewModel, nav) }
                    entry<Route.UsageDenied> { UsageDeniedScreen(nav) }
                    entry<Route.LauncherSettings> { LauncherSettingsScreen(viewModel, nav) }
                    entry<Route.EditFavourites> { EditFavouritesScreen(viewModel, nav) }
                    entry<Route.AddFavourite> { AddFavouriteScreen(viewModel, nav) }
                    entry<Route.HiddenApps> { HiddenAppsScreen(viewModel, nav) }
                    entry<Route.ChoosePause> { ChoosePauseScreen(viewModel, nav, it.appId) }
                    entry<Route.ChooseLimit> { ChooseLimitScreen(viewModel, nav, it.appId) }
                    entry<Route.Permissions> { PermissionsScreen(viewModel, nav) }
                    entry<Route.ContactsDenied> { ContactsDeniedScreen(viewModel, nav) }
                    entry<Route.CalendarDenied> { CalendarDeniedScreen(viewModel, nav) }
                    entry<Route.SpaceSettings> { SpaceSettingsScreen(viewModel, nav, it.tab) }
                    entry<Route.ConnectCalendar> { ConnectCalendarScreen(viewModel, nav, it.provider) }
                    entry<Route.CalendarError> { CalendarErrorScreen(viewModel, nav, it.id) }
                    entry<Route.RssError> { RssErrorScreen(viewModel, nav, it.id) }
                    entry<Route.ProjectEditor> { ProjectEditorScreen(viewModel, nav, it.id) }
                    entry<Route.NoteEditor> { NoteEditorScreen(viewModel, nav, it.id) }
                    entry<Route.EventEditor> { EventEditorScreen(viewModel, nav, it.id, it.epochDay) }
                },
            )
            UndoBar(
                action = undoAction,
                onUndo = { viewModel.runUndo() },
                onDismiss = { viewModel.clearUndo() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    sheetAppId?.let { id ->
        val app = viewModel.app(id)
        if (app == null) sheetAppId = null else AppSheet(viewModel, nav, app) { sheetAppId = null }
    }
    if (restricted) RestrictedHelpSheet { restricted = false }

    BackHandler(enabled = stack.size == 1 && stack.firstOrNull() is Route.Root) {
        if (pager.currentPage != HOME_PAGE) scope.launch { pager.animateScrollToPage(HOME_PAGE) }
    }
}
