package com.pickledgames.stardewvalleyguide.ui.design

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * The motion tokens (iOS GUIDELINES "Motion").
 *
 * **Reduce Motion:** with it on, every token's duration is 0 and [ambient] never starts. The token
 * applies this, not the caller: read [durationMillis], [spec] or [shouldRun], never
 * [baseDurationMillis] with a check of your own. On Android, Reduce Motion is the system's
 * "Remove animations" (animator duration scale 0), read by [isReduceMotionEnabled].
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewMotion.swift`.
 */
@Immutable
data class StardewMotion(
    /** The duration with Reduce Motion off. iOS: `StardewMotion.baseDuration` (seconds there). */
    val baseDurationMillis: Int,
    val curve: Curve,
    /** Repeats for as long as it runs ([ambient]). iOS: `StardewMotion.repeats`. */
    val repeats: Boolean,
) {
    /** The token's curve. iOS: `StardewMotion.Curve`. */
    enum class Curve(val easing: Easing) {
        /** Core Animation's ease out. */
        EaseOut(CubicBezierEasing(0f, 0f, 0.58f, 1f)),

        /** Core Animation's ease in-out. */
        EaseInOut(CubicBezierEasing(0.42f, 0f, 0.58f, 1f)),
        Linear(LinearEasing),
    }

    /** The duration to animate for: 0 under Reduce Motion. iOS: `StardewMotion.duration(reduceMotion:)`. */
    fun durationMillis(reduceMotion: Boolean): Int = if (reduceMotion) 0 else baseDurationMillis

    /** Whether the motion runs at all: a repeating token never starts under Reduce Motion. iOS: `StardewMotion.shouldRun(reduceMotion:)`. */
    fun shouldRun(reduceMotion: Boolean): Boolean = !(repeats && reduceMotion)

    /** The Compose animation spec: a snap under Reduce Motion. iOS: `StardewMotion.animation(reduceMotion:)`. */
    fun <T> spec(reduceMotion: Boolean): AnimationSpec<T> {
        if (reduceMotion) return snap()
        val tween = tween<T>(durationMillis = baseDurationMillis, easing = curve.easing)
        return if (repeats) infiniteRepeatable(tween, RepeatMode.Restart) else tween
    }

    companion object {
        /** `motion.press`: a button's pressed state. 0.1 s, ease out. iOS: `StardewMotion.press`. */
        val press = StardewMotion(baseDurationMillis = 100, curve = Curve.EaseOut, repeats = false)

        /** `motion.standard`: a row expanding, a pill being chosen, a sheet's content changing. 0.25 s, ease in-out. iOS: `StardewMotion.standard`. */
        val standard = StardewMotion(baseDurationMillis = 250, curve = Curve.EaseInOut, repeats = false)

        /** `motion.ambient`: the promo button's sparkle. 10 s, linear, repeating. iOS: `StardewMotion.ambient`. */
        val ambient = StardewMotion(baseDurationMillis = 10_000, curve = Curve.Linear, repeats = true)

        /** `motion.reveal`: an ad banner fading in. 1 s, ease in-out. iOS: `StardewMotion.reveal`. */
        val reveal = StardewMotion(baseDurationMillis = 1_000, curve = Curve.EaseInOut, repeats = false)

        /** Every token with its iOS name. For the catalog and tests. */
        val tokens: List<Pair<String, StardewMotion>> = listOf(
            "press" to press,
            "standard" to standard,
            "ambient" to ambient,
            "reveal" to reveal,
        )

        /** Whether the system asks for reduced motion ("Remove animations"). iOS: `StardewMotion.isReduceMotionEnabled`. */
        fun isReduceMotionEnabled(context: Context): Boolean =
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

        /**
         * [isReduceMotionEnabled] for the current composition, kept current: a change of the
         * setting while the screen is open recomposes with the new value (iOS reads it on every call).
         */
        @Composable
        fun rememberReduceMotion(): Boolean {
            val context = LocalContext.current
            var reduceMotion by remember(context) { mutableStateOf(isReduceMotionEnabled(context)) }
            DisposableEffect(context) {
                val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        reduceMotion = isReduceMotionEnabled(context)
                    }
                }
                context.contentResolver.registerContentObserver(
                    Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                    false,
                    observer,
                )
                onDispose { context.contentResolver.unregisterContentObserver(observer) }
            }
            return reduceMotion
        }
    }
}
