package dev.personalspace.launcher

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import dev.personalspace.launcher.ui.Divider
import dev.personalspace.launcher.ui.ListRow
import dev.personalspace.launcher.ui.P1Screen
import dev.personalspace.launcher.ui.PersonalSpaceTheme
import dev.personalspace.launcher.ui.SpaceButton
import dev.personalspace.launcher.ui.Type
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the phase 1 template the way p1-home-empty draws it in the Tidy file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w375dp-h812dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun emptyHome() {
        compose.setContent {
            PersonalSpaceTheme(dark = false) {
                P1Screen(
                    title = "16:46",
                    subtitle = "Monday, December 21",
                    onBack = {},
                    actions = { SpaceButton("All apps", {}, Modifier.fillMaxWidth(), solid = true) },
                ) {
                    Text("A little space.", style = Type.screenTitle)
                    Text("Choose the apps you want close at hand.", style = Type.bodyMuted)
                    SpaceButton("Choose favourites", {}, Modifier.fillMaxWidth())
                    Divider()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ListRow("Today", "Nothing scheduled", onClick = {})
                        ListRow("Held", "All caught up", onClick = {})
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/home-empty.png")
    }
}
