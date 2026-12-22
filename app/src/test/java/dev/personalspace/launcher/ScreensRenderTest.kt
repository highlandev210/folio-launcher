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
 * Composes every screen of the Tidy file (the debug gallery's list) over the design's sample data, to
 * catch runtime errors. With -Prenders=true each is written to build/renders/NN-id.png, named like
 * the Tidy artboards, and the dark mode version to build/renders/dark.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w375dp-h812dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensRenderTest(private val name: String, private val dark: Boolean) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} dark={1}")
        fun screens(): List<Array<Any>> = listOf(false, true).flatMap { dark -> GalleryScreens.all.map { arrayOf<Any>(it.name, dark) } }
    }

    @get:Rule
    val compose = createComposeRule()

    private val renders = System.getProperty("renders") == "true"

    @Test
    fun render() {
        val app: Application = RuntimeEnvironment.getApplication()
        val store = PreferenceDataStoreFactory.create { File(app.filesDir, "datastore/$name-$dark.preferences_pb") }
        val sample = SampleSpace(app, store)
        val screen = GalleryScreens.named(name)
        runBlocking {
            if (screen.seed) sample.seed()
            screen.setup(sample)
        }
        sample.viewModel.pinAccess(screen.access)
        compose.setContent { GalleryHost(sample, screen, statusBars = true, dark = dark) }
        repeat(12) {
            Thread.sleep(60)
            // Effects run on the test clock and the main looper only moves when told, so advance both.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60))
            compose.mainClock.advanceTimeBy(60)
            compose.waitForIdle()
        }
        val file = if (dark) "dark/$name" else name
        // Renders show the live clock, so they are written on request rather than verified.
        when {
            // A sheet is a second window, so there are two roots then.
            !renders -> assertEquals(if (screen.sheet) 2 else 1, compose.onAllNodes(isRoot()).fetchSemanticsNodes().size)
            screen.sheet -> captureScreenRoboImage("build/renders/$file.png")
            else -> compose.onRoot().captureRoboImage("build/renders/$file.png")
        }
        sample.close()
    }
}
