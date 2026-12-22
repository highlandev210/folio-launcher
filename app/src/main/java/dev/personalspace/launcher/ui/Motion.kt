package dev.personalspace.launcher.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Shared motion language across themes:
 * - Editorial & Warm: one crisp ease-out curve and three durations (press / quick / base).
 * - Expressive: native Material 3 Expressive spatial springs.
 */
object Motion {
    val Ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val PRESS = 110
    const val QUICK = 160
    const val BASE = 240

    fun <T> press(reduced: Boolean): FiniteAnimationSpec<T> = tween(if (reduced) 0 else PRESS, easing = Ease)

    fun <T> quick(reduced: Boolean, expressive: Boolean = false): FiniteAnimationSpec<T> = when {
        reduced -> tween(0)
        expressive -> spring(dampingRatio = 0.85f, stiffness = 520f)
        else -> tween(QUICK, easing = Ease)
    }

    fun <T> base(reduced: Boolean, expressive: Boolean = false): FiniteAnimationSpec<T> = when {
        reduced -> tween(0)
        expressive -> spring(dampingRatio = 0.78f, stiffness = 380f)
        else -> tween(BASE, easing = Ease)
    }

    /** Pure opacity swap for in-place state changes and reduced-motion fallbacks. */
    fun fade(reduced: Boolean): ContentTransform =
        fadeIn(tween(if (reduced) 0 else BASE, easing = Ease)) togetherWith
            fadeOut(tween(if (reduced) 0 else QUICK, easing = Ease))

    /** Shared horizontal deck transition for routes, onboarding steps, and calendar paging. */
    fun slide(dir: Int, reduced: Boolean, expressive: Boolean = false): ContentTransform =
        if (reduced) fade(reduced = true)
        else (slideInHorizontally(base(reduced = false, expressive = expressive)) { dir * it / 8 } +
            fadeIn(tween(BASE, easing = Ease))) togetherWith
            (slideOutHorizontally(quick(reduced = false, expressive = expressive)) { -dir * it / 12 } +
                fadeOut(tween(QUICK, easing = Ease)))
}

val LocalReducedMotion = staticCompositionLocalOf { false }

fun isReducedMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Exception) {
    false
}

@Composable
fun ProvideReducedMotion(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduced = isReducedMotion(context)
    CompositionLocalProvider(LocalReducedMotion provides reduced, content = content)
}
