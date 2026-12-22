package dev.personalspace.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.personalspace.launcher.data.AppThemeStyle
import dev.personalspace.launcher.data.ThemeMode
import dev.personalspace.launcher.ui.LauncherApp
import dev.personalspace.launcher.ui.PersonalSpaceTheme
import dev.personalspace.launcher.ui.ProvideReducedMotion

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()
    private var homeRequest by mutableIntStateOf(0)
    private var openRequest by mutableStateOf<String?>(null)
    private var openCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (savedInstanceState == null) readOpen(intent)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings?.themeMode ?: ThemeMode.System) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            val style = settings?.themeStyle ?: AppThemeStyle.Editorial
            LaunchedEffect(dark) {
                val bar = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            ProvideReducedMotion {
                PersonalSpaceTheme(dark = dark, style = style) { LauncherApp(viewModel, homeRequest, openRequest, openCount) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!readOpen(intent)) homeRequest++
    }

    /** Opens a screen named by a notification. Returns false for a plain Home press. */
    private fun readOpen(intent: Intent?): Boolean {
        val open = intent?.getStringExtra(EXTRA_OPEN) ?: return false
        intent.removeExtra(EXTRA_OPEN)
        openRequest = open
        openCount++
        return true
    }

    companion object {
        const val EXTRA_OPEN = "open"
    }
}
