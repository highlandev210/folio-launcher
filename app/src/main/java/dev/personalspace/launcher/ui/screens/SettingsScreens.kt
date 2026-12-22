package dev.personalspace.launcher.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import dev.personalspace.launcher.data.AppThemeStyle
import dev.personalspace.launcher.data.ThemeMode
import dev.personalspace.launcher.ui.Accent
import dev.personalspace.launcher.ui.LocalDesign
import dev.personalspace.launcher.ui.OnAccent
import dev.personalspace.launcher.ui.LocalReducedMotion
import dev.personalspace.launcher.ui.Motion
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
import androidx.compose.foundation.verticalScroll
import dev.personalspace.launcher.ui.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.personalspace.launcher.LauncherViewModel
import dev.personalspace.launcher.R
import dev.personalspace.launcher.data.Access
import dev.personalspace.launcher.data.HoldMode
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.DotAmber
import dev.personalspace.launcher.ui.DotBlue
import dev.personalspace.launcher.ui.DotGreen
import dev.personalspace.launcher.ui.FlatSheet
import dev.personalspace.launcher.ui.HugChoices
import dev.personalspace.launcher.ui.Ink
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.Muted
import dev.personalspace.launcher.ui.Success
import dev.personalspace.launcher.ui.Nav
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.Paper
import dev.personalspace.launcher.ui.Route
import dev.personalspace.launcher.ui.SheetFooter
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Type
import dev.personalspace.launcher.ui.bottomBorder
import dev.personalspace.launcher.ui.tap
import dev.personalspace.launcher.ui.topBorder
import dev.personalspace.launcher.ui.ts

private fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    2 -> "${names[0]} and ${names[1]}"
    else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
}

@Composable
private fun SettingsSection(title: String, description: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().topBorder().padding(top = 16.8.dp, bottom = 18.dp)) {
        Text(title, style = ts(18f, 400, lh = 1.35f))
        Spacer(Modifier.height(2.2.dp))
        Text(description, style = Type.labelMuted)
        Spacer(Modifier.height(16.dp))
        content()
    }
}

@Composable
fun LauncherSettingsScreen(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val access by viewModel.access.collectAsStateWithLifecycle()
    val s = settings ?: return
    val byId = apps.orEmpty().associateBy { it.id }
    val paused = s.pausedApps.filterValues { it > 0 }.keys.mapNotNull { byId[it]?.label }.sorted()
    val favouriteCount = s.favourites.count { it in byId }
    Column(
        Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Launcher", style = Type.capturedTitle, modifier = Modifier.weight(1f))
            val design = LocalDesign.current
            Box(
                Modifier.size(44.dp).clip(design.buttonShape).tap { nav.back() },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(design.buttonShape)
                        .background(Accent)
                        .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Accent, design.buttonShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_gear), "Close launcher settings", Modifier.size(14.dp), colorFilter = ColorFilter.tint(OnAccent))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Home screen, pauses and notifications for this phone.", style = Type.bodyMuted)
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().bottomBorder()) {
            SettingsSection(
                "Favourites",
                when (favouriteCount) {
                    0 -> "No apps on the home screen yet."
                    1 -> "One app on the home screen."
                    6 -> "Six apps on the home screen."
                    else -> "$favouriteCount of six apps on the home screen."
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpaceButton("Edit favourites", { nav.go(Route.EditFavourites) }, height = 40.dp, paddingH = 12.dp)
                    SpaceButton("Hidden apps", { nav.go(Route.HiddenApps) }, height = 40.dp, paddingH = 12.dp)
                    SpaceButton("Permissions", { nav.go(Route.Permissions) }, height = 40.dp, paddingH = 12.dp)
                }
            }
            SettingsSection(
                "Pause before opening",
                when {
                    !s.pauseEnabled -> "Apps open straight away."
                    paused.isEmpty() -> "Choose apps to pause from their options in All apps."
                    else -> "${joinNames(paused)} ${if (paused.size == 1) "waits" else "wait"} before ${if (paused.size == 1) "it opens" else "they open"}."
                },
            ) {
                val options = listOf(0, 5, 15)
                HugChoices(listOf("Off", "5 s", "15 s"), options.indexOf(s.globalPause).coerceAtLeast(0), { viewModel.setGlobalPause(options[it]) })
            }
            SettingsSection(
                "Hold notifications",
                if (!access.notificationListener && s.holdMode != HoldMode.Off) "Needs notification access. Open Permissions to allow it."
                else "Phone and favourites always ring through.",
            ) {
                val modes = listOf(HoldMode.Off, HoldMode.TwiceDaily, HoldMode.Hourly)
                HugChoices(listOf("Off", "Twice a day", "Hourly"), modes.indexOf(s.holdMode), { viewModel.setHoldMode(modes[it]) })
            }
            SettingsSection(
                "Theme",
                when (s.themeStyle) {
                    AppThemeStyle.Editorial -> "Swiss paper and ink with hairline rules."
                    AppThemeStyle.Expressive -> "Material 3 Expressive with dynamic colours and pills."
                    AppThemeStyle.Warm -> "Warm cream paper with gentle rounded corners."
                },
            ) {
                val styles = listOf(AppThemeStyle.Editorial, AppThemeStyle.Expressive, AppThemeStyle.Warm)
                HugChoices(listOf("Editorial", "Expressive", "Warm"), styles.indexOf(s.themeStyle), { viewModel.setThemeStyle(styles[it]) })
            }
            SettingsSection(
                "Appearance",
                when (s.themeMode) {
                    ThemeMode.System -> "Follows your phone's light or dark setting."
                    ThemeMode.Light -> "Always day paper."
                    ThemeMode.Dark -> "Always night ink."
                },
            ) {
                val modes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark)
                HugChoices(listOf("System", "Light", "Dark"), modes.indexOf(s.themeMode), { viewModel.setThemeMode(modes[it]) })
            }
            SettingsSection(
                "Home app",
                if (access.isHome) "personal space is your home screen." else "Another app is your home screen.",
            ) {
                SpaceButton("Change", { Access.open(context, Access.homeSettings(), Intent(Settings.ACTION_SETTINGS)) }, height = 40.dp)
            }
        }
        Text(
            "personal space settings", style = Type.labelMuted,
            modifier = Modifier.heightIn(min = 44.dp).tap { nav.go(Route.SpaceSettings(0)) }.padding(top = 15.dp),
        )
    }
}

@Composable
fun PermissionsScreen(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val access by viewModel.access.collectAsStateWithLifecycle()
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.refresh()
        if (!granted) Access.open(context, notificationSettings(context), Access.appInfo(context))
    }
    fun state(on: Boolean) = if (on) "Granted" else "Not granted"
    P1Screen(
        title = "Permissions",
        subtitle = "Choose which features can use your phone.",
        onBack = { nav.back() },
        actions = { SpaceButton("Done", { nav.back() }, Modifier.fillMaxWidth(), solid = true) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ListRow("Home app", if (access.isHome) "Active" else "Not set", onClick = {
                Access.open(context, Access.homeSettings(), Intent(Settings.ACTION_SETTINGS))
            })
            ListRow("Usage access", state(access.usage), onClick = {
                if (access.usage) Access.open(context, Access.usageSettings(context)) else nav.go(Route.UsageDenied)
            })
            ListRow("Notification access", state(access.notificationListener), onClick = {
                if (access.notificationListener) Access.open(context, Access.listenerSettings(context)) else nav.go(Route.HeldDenied)
            })
            ListRow("Do Not Disturb", state(access.dnd), onClick = { Access.open(context, Access.dndSettings()) })
            ListRow("Contacts", state(access.contacts), onClick = {
                if (access.contacts) Access.open(context, Access.appInfo(context)) else nav.go(Route.ContactsDenied)
            })
            ListRow("Calendar", state(access.calendar), onClick = {
                if (access.calendar) Access.open(context, Access.appInfo(context)) else nav.go(Route.CalendarDenied)
            })
            ListRow("Notifications", state(access.postNotifications), onClick = {
                if (!access.postNotifications && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else Access.open(context, notificationSettings(context), Access.appInfo(context))
            })
        }
    }
}

private fun notificationSettings(context: android.content.Context) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

@Composable
fun ContactsDeniedScreen(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.refresh()
        if (granted) nav.back() else Access.open(context, Access.appInfo(context))
    }
    P1Screen(
        title = "Find a person",
        subtitle = "Contacts access is off.",
        onBack = { nav.back() },
        actions = {
            SpaceButton("Allow contacts", { request.launch(Manifest.permission.READ_CONTACTS) }, Modifier.fillMaxWidth(), solid = true)
            SpaceButton("Continue to app search", { nav.back() }, Modifier.fillMaxWidth())
        },
    ) {
        Text("Search the people on your phone.", style = ts(24f, 300, ls = -0.5f))
        Text("Allow contacts access to include names and phone numbers in search.", style = Type.bodyMuted)
    }
}

@Composable
fun RestrictedHelpSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    FlatSheet(onDismiss) {
        Text("Greyed out?", style = Type.section)
        Spacer(Modifier.height(6.dp))
        Text(
            "From Android 13, some settings can be restricted for apps you install. If notification access is greyed out:",
            style = Type.labelMuted,
        )
        Spacer(Modifier.height(14.dp))
        listOf(
            "Open App info for personal space.",
            "Tap ⋮ (More), then Allow restricted settings.",
            "Follow Android's steps, then turn on notification access.",
        ).forEachIndexed { index, step ->
            Row(Modifier.fillMaxWidth().topBorder().padding(top = 13.dp, bottom = 12.dp)) {
                Text("${index + 1}", style = ts(14f, 300, Muted, lh = 1.4286f), modifier = Modifier.width(24.dp).padding(top = 2.dp))
                Text(step, style = Type.body)
            }
        }
        SheetFooter {
            SpaceButton("Done", onDismiss, height = 40.dp)
            SpaceButton("Open App info", { Access.open(context, Access.appInfo(context)); onDismiss() }, solid = true, height = 40.dp)
        }
    }
}

@Composable
private fun OnboardingFrame(
    step: Int,
    footer: String?,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp),
    ) {
        Text("STEP ${step + 1} OF 3", style = Type.caps)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) { content() }
        Spacer(Modifier.height(16.dp))
        actions()
        if (footer != null) {
            Text(footer, style = Type.labelMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
}

private val bigTitle: TextStyle @Composable @ReadOnlyComposable get() = ts(40f, 300, lh = 1.1f, ls = -1.4f)
private val bigButton: TextStyle @Composable @ReadOnlyComposable get() = ts(16f, 300, lh = 1.25f)

@Composable
fun OnboardingScreen(viewModel: LauncherViewModel, nav: Nav, step: Int) {
    when (step) {
        0 -> OnboardingWelcome(nav)
        1 -> OnboardingFavourites(viewModel, nav)
        else -> OnboardingHome(viewModel, nav)
    }
}

@Composable
private fun OnboardingWelcome(nav: Nav) {
    // Rides cleanly on the single screen transition (no competing inner stagger timers).
    OnboardingFrame(
        0, "About a minute. You can change everything later.",
        actions = { SpaceButton("Get started", { nav.go(Route.Onboarding(1)) }, Modifier.fillMaxWidth(), solid = true, height = 48.dp, style = bigButton) },
    ) {
        Spacer(Modifier.height(72.dp))
        Text("A quieter\nhome screen.", style = bigTitle)
        Spacer(Modifier.height(16.dp))
        Text(
            "personal space replaces your launcher with a short list of apps, your day, and notifications held until you want them.",
            style = Type.bodyMuted,
        )
        Spacer(Modifier.height(28.dp))
        Column(Modifier.fillMaxWidth().bottomBorder()) {
            listOf(
                DotBlue to "Six favourites, no icons",
                DotAmber to "Notifications held until 12:00 and 18:00",
                DotGreen to "Your plan, one swipe left of home",
            ).forEach { (colour, line) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).topBorder().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Dot(colour, 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(line, style = Type.body)
                }
            }
        }
    }
}

@Composable
private fun OnboardingFavourites(viewModel: LauncherViewModel, nav: Nav) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val favourites = settings?.favourites.orEmpty()
    val starterLabels = listOf("Phone", "Messages", "Camera", "Maps", "Notes", "Browser", "Calendar", "Mail")
    val candidates = remember(apps) {
        val list = apps.orEmpty().filter { !it.isSelf }
        val matched = starterLabels.mapNotNull { label -> list.firstOrNull { it.label.equals(label, ignoreCase = true) } }
        (matched + list.filter { it !in matched }).distinctBy { it.id }.take(8)
    }
    OnboardingFrame(
        1, "${favourites.size} of 6 chosen. Change them anytime.",
        actions = {
            SpaceButton("Continue", { nav.go(Route.Onboarding(2)) }, Modifier.fillMaxWidth(), solid = true, height = 48.dp, style = bigButton)
            Spacer(Modifier.height(8.dp))
            SpaceButton("Skip for now", { nav.go(Route.Onboarding(2)) }, Modifier.fillMaxWidth(), height = 48.dp, style = bigButton)
        },
    ) {
        Spacer(Modifier.height(48.dp))
        Text("Pick your\nfavourites", style = bigTitle)
        Spacer(Modifier.height(12.dp))
        Text("Choose up to six apps to keep close at hand on Home.", style = Type.bodyMuted)
        Spacer(Modifier.height(24.dp))
        if (candidates.isEmpty()) {
            Text("Loading your apps…", style = Type.bodyMuted)
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                candidates.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { app ->
                            val selected = app.id in favourites
                            SpaceButton(
                                app.label,
                                { viewModel.favourite(app, !selected) },
                                Modifier.weight(1f),
                                solid = selected,
                                height = 48.dp,
                                paddingH = 12.dp,
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHome(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val access by viewModel.access.collectAsStateWithLifecycle()
    val finish = { viewModel.finishOnboarding() }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refresh(); finish()
    }
    OnboardingFrame(
        2, "Permissions are optional — turn them on when you need each feature.",
        actions = {
            SpaceButton(if (access.isHome) "Start using personal space" else "Set as home app", {
                if (access.isHome) finish()
                else {
                    val roles = context.getSystemService(RoleManager::class.java)
                    if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                        roleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    } else {
                        Access.open(context, Access.homeSettings()); finish()
                    }
                }
            }, Modifier.fillMaxWidth(), solid = true, height = 48.dp, style = bigButton)
            Spacer(Modifier.height(10.dp))
            SpaceButton("Not now", finish, Modifier.fillMaxWidth(), height = 48.dp, style = bigButton)
        },
    ) {
        Spacer(Modifier.height(72.dp))
        Text("Make it your\nhome screen", style = bigTitle)
        Spacer(Modifier.height(16.dp))
        Text("Android asks which app to use as home. Choose personal space.", style = Type.bodyMuted)
        Spacer(Modifier.height(12.dp))
        Text("Your current launcher stays installed, and you can switch back any time.", style = Type.bodyMuted)
        Spacer(Modifier.height(24.dp))
        Text(
            "Until then, personal space opens like any other app and the home gesture goes to your old launcher.",
            style = Type.labelMuted,
            modifier = Modifier.fillMaxWidth().topBorder().bottomBorder().padding(vertical = 16.dp),
        )
        Spacer(Modifier.height(16.dp))
        SpaceButton("Set up permissions now (optional)", { nav.go(Route.Permissions) }, Modifier.fillMaxWidth(), height = 44.dp)
    }
}

@Composable
private fun OnboardingPermissions(viewModel: LauncherViewModel, nav: Nav) {
    val context = LocalContext.current
    val access by viewModel.access.collectAsStateWithLifecycle()
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
    OnboardingFrame(
        2, null,
        actions = {
            SpaceButton("Done", { viewModel.finishOnboarding() }, Modifier.fillMaxWidth(), solid = true, height = 48.dp, style = bigButton)
        },
    ) {
        Spacer(Modifier.height(16.dp))
        Text("Permissions", style = bigTitle)
        Spacer(Modifier.height(10.dp))
        Text(
            "Each one turns on one feature. Skip any you like; you can change them later in Launcher settings.",
            style = ts(17f, 300, Muted, lh = 1.4529f),
        )
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth()) {
            PermissionRow(
                "Notification access", "Held notifications and message lines on Home", access.notificationListener, "Open settings",
                // 6 above a 20 line, as the design lays it out; Compose still widens the touch area of small targets.
                extra = { Text("Greyed out? How to allow it", style = ts(14f, 300, Muted, lh = 1.4286f), modifier = Modifier.tap { nav.showRestricted() }.padding(top = 6.dp)) },
            ) { Access.open(context, Access.listenerSettings(context), Access.appInfo(context)) }
            PermissionRow("Usage access", "Screen time, Pause and daily limits", access.usage, "Open settings") {
                Access.open(context, Access.usageSettings(context))
            }
            PermissionRow("Do Not Disturb access", "Focus", access.dnd, "Open settings") { Access.open(context, Access.dndSettings()) }
            PermissionRow("Contacts", "Search finds people", access.contacts, "Allow") { runtime.launch(Manifest.permission.READ_CONTACTS) }
            PermissionRow("Calendar", "Your phone's calendars in personal space", access.calendar, "Allow") {
                runtime.launch(Manifest.permission.READ_CALENDAR)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                PermissionRow("Notifications", "Tells you when held notifications are ready", access.postNotifications, "Allow") {
                    runtime.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    action: String,
    extra: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    // The design's row: 11.8 above, a 24 title, 1.2, 20 lines of description, 11 below (68 for one line).
    Column(Modifier.fillMaxWidth().topBorder().padding(top = 11.8.dp, bottom = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = ts(17f, 300, lh = 1.4118f))
                Spacer(Modifier.height(1.2.dp))
                Text(description, style = ts(14f, 300, Muted, lh = 1.4286f))
            }
            Spacer(Modifier.width(12.dp))
            if (granted) Text("On", style = ts(14f, 300, Success, lh = 1.4286f))
            else SpaceButton(action, onClick, height = 44.dp, paddingH = 14.dp)
        }
        if (!granted && extra != null) extra()
    }
}
