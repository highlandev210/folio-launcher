package dev.personalspace.launcher

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The All apps rail sits in the page margin, past its parent's edge; taps there must still reach it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OverflowTapTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tapOutsideParentReachesOffsetChild() {
        var tapped = false
        var px = 0f
        compose.setContent {
            px = with(LocalDensity.current) { 1.dp.toPx() }
            Box(Modifier.size(300.dp)) {
                Box(Modifier.size(100.dp)) {
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 21.dp).size(28.dp).pointerInput(Unit) { detectTapGestures { tapped = true } })
                }
            }
        }
        // 100 - 28 + 21 = 93 to 121: tap at 115, outside the 100 wide parent.
        compose.onRoot().performTouchInput { click(Offset(115 * px, 10 * px)) }
        compose.waitForIdle()
        assertTrue("tap past the parent's edge was lost", tapped)
    }
}
