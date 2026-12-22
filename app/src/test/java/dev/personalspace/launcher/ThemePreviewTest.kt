package dev.personalspace.launcher

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.personalspace.launcher.data.AppThemeStyle
import dev.personalspace.launcher.gallery.GalleryHost
import dev.personalspace.launcher.gallery.GalleryScreens
import dev.personalspace.launcher.gallery.SampleSpace
import java.io.File
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Composes key screens in the Expressive and Warm theme styles, light and dark, to catch runtime errors.
 * With -Prenders=true each is written to build/renders/themes/<style>/<mode>/NN-id.png.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w375dp-h812dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemePreviewTest(
    private val style: AppThemeStyle,
    private val dark: Boolean,
    private val screenName: String,
) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} dark={1} {2}")
        fun cases(): List<Array<Any>> = listOf(AppThemeStyle.Expressive, AppThemeStyle.Warm).flatMap { style ->
            listOf(false, true).flatMap { dark ->
                listOf("00-launcher", "01-home", "05-apps", "07-pause", "11-screentime", "12-lsettings").map { name ->
                    arrayOf<Any>(style, dark, name)
                }
            }
        }
    }

    @get:Rule
    val compose = createComposeRule()

    private val renders = System.getProperty("renders") == "true"

    @Test
    fun renderTheme() {
        val app: Application = RuntimeEnvironment.getApplication()
        val store = PreferenceDataStoreFactory.create { File(app.filesDir, "datastore/theme-$style-$dark-$screenName.preferences_pb") }
        val sample = SampleSpace(app, store)
        val screen = GalleryScreens.named(screenName)
        runBlocking {
            sample.settings.setThemeStyle(style)
            if (screen.seed) sample.seed()
            screen.setup(sample)
        }
        sample.viewModel.pinAccess(screen.access)
        compose.setContent { GalleryHost(sample, screen, statusBars = true, dark = dark, style = style) }
        repeat(8) {
            Thread.sleep(40)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40))
            compose.mainClock.advanceTimeBy(40)
            compose.waitForIdle()
        }
        val mode = if (dark) "dark" else "light"
        val out = "build/renders/themes/${style.name.lowercase()}/$mode/$screenName.png"
        // Renders show the live clock, so they are written on request rather than verified.
        when {
            // A sheet is a second window, so there are two roots then.
            !renders -> assertEquals(if (screen.sheet) 2 else 1, compose.onAllNodes(isRoot()).fetchSemanticsNodes().size)
            screen.sheet -> captureScreenRoboImage(out)
            else -> compose.onRoot().captureRoboImage(out)
        }
        sample.close()
    }
}
