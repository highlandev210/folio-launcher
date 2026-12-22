package dev.personalspace.launcher.gallery

import android.content.Context
import android.content.res.Configuration
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Debug builds only. Shows one screen of the Tidy file over the design's sample data, so each can be
 * checked on a real phone. It runs in its own process with its own settings file and an in-memory
 * database, and schedules nothing, so the launcher's real data and work are never touched.
 *
 * adb shell am start -n dev.personalspace.launcher/.gallery.GalleryActivity --es screen 07-pause
 * adb shell am start -n dev.personalspace.launcher/.gallery.GalleryActivity --es screen 07-pause --es mode light
 * adb shell am start -n dev.personalspace.launcher/.gallery.GalleryActivity --ez finish true
 */
class GalleryActivity : ComponentActivity() {
    private var sample by mutableStateOf<SampleSpace?>(null)
    private var screen by mutableStateOf<GalleryScreen?>(null)
    private var shown by mutableIntStateOf(0)
    private var dark by mutableStateOf<Boolean?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val current = sample
            val entry = screen
            key(shown) { if (current != null && entry != null) GalleryHost(current, entry, dark = dark) }
        }
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_FINISH, false)) {
            finishAndRemoveTask()
            return
        }
        val entry = GalleryScreens.all.find { it.name == intent.getStringExtra(EXTRA_SCREEN) } ?: GalleryScreens.all.first()
        lifecycleScope.launch {
            val next = SampleSpace(application, store(applicationContext))
            next.settings.reset()
            if (entry.seed) next.seed()
            entry.setup(next)
            next.viewModel.pinAccess(entry.access)
            val previous = sample
            dark = when (intent.getStringExtra(EXTRA_MODE)) {
                "light" -> false
                "dark" -> true
                else -> null
            }
            sample = next
            screen = entry
            shown++
            previous?.close()
            // The screen saver runs full screen; bar icons follow the mode shown.
            WindowCompat.getInsetsController(window, window.decorView).run {
                if (entry.dark) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
                val light = !(dark ?: systemDark())
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }

    private fun systemDark() =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    override fun onDestroy() {
        sample?.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_FINISH = "finish"

        /** "light" or "dark" to show a mode whatever the phone is set to. */
        const val EXTRA_MODE = "mode"

        @Volatile private var dataStore: DataStore<Preferences>? = null

        /** The gallery's own settings file, never the launcher's. */
        private fun store(context: Context): DataStore<Preferences> = dataStore ?: synchronized(this) {
            dataStore ?: PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("gallery") }.also { dataStore = it }
        }
    }
}
