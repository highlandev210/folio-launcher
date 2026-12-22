package dev.personalspace.launcher.service

import android.service.dreams.DreamService
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import dev.personalspace.launcher.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dagger.hilt.android.AndroidEntryPoint
import dev.personalspace.launcher.data.HeldRepository
import dev.personalspace.launcher.ui.Dot
import dev.personalspace.launcher.ui.NightInk
import dev.personalspace.launcher.ui.NightPaper
import dev.personalspace.launcher.ui.screens.Formats
import dev.personalspace.launcher.ui.screens.rememberNow
import dev.personalspace.launcher.ui.ts
import javax.inject.Inject

/** Screen saver: a dim clock, the date and how many notifications are held. */
@AndroidEntryPoint
class GlanceDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {
    @Inject lateinit var held: HeldRepository

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@GlanceDream)
            setViewTreeSavedStateRegistryOwner(this@GlanceDream)
            setContent { Glance(held) }
        }
        window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        setContentView(view)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDetachedFromWindow()
    }
}

@Composable
internal fun Glance(held: HeldRepository) {
    val context = LocalContext.current
    val now = rememberNow(60_000)
    val items by held.held.collectAsState(initial = emptyList())
    // Discrete anti-burn-in pixel shift on minute ticks (matches real OLED AOD behaviour).
    val driftIndex = (now.hour * 60 + now.minute) % 8
    val driftX = when (driftIndex) { 1, 2, 3 -> 6.dp; 5, 6, 7 -> (-6).dp; else -> 0.dp }
    val driftY = when (driftIndex) { 0, 1, 7 -> (-39).dp; 3, 4, 5 -> (-27).dp; else -> (-33).dp }
    Box(Modifier.fillMaxSize().background(NightPaper)) {
        // Centred near the design's -33 offset, drifting subtly to protect OLED pixels.
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp).offset(x = driftX, y = driftY)) {
            Text(Formats.time(context, now.toLocalTime()), style = ts(72f, 200, NightInk, lh = 1f, ls = -3.24f, tnum = true))
            Spacer(Modifier.height(10.dp))
            Text(Formats.longDate(now.toLocalDate()), style = ts(20f, 300, NightInk, lh = 1.4f))
            if (items.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(NightInk, 6.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("${items.size} held", style = ts(14f, 300, NightInk, lh = 1.4286f, tnum = true))
                }
            }
        }
    }
}
