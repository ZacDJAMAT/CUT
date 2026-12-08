package com.saturne.cut.ui.components.battle

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private fun animationsOn(context: android.content.Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
} catch (_: Throwable) {
    true
}

/**
 * Animations actives pour tout le sous-arbre. Fournie UNE fois au niveau de l'écran ([ProvideMotionEnabled]) : les
 * composables (une centaine) la lisent sans enregistrer chacun un observateur. Par défaut vrai (aperçus).
 */
val LocalMotionEnabled = compositionLocalOf { true }

/** Lecture de [LocalMotionEnabled] : même API qu'avant pour les composables et les aperçus. */
@Composable
fun rememberMotionEnabled(): Boolean = LocalMotionEnabled.current

/**
 * Faux si l'utilisateur a désactivé les animations (échelle de durée = 0, « réduire les animations »).
 * Suit les changements en direct avec UN SEUL observateur : à appeler une fois, à la racine de l'écran.
 */
@Composable
fun rememberSystemMotionEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember(context) { mutableStateOf(animationsOn(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { enabled = animationsOn(context) }
        }
        try {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer,
            )
        } catch (_: Throwable) { /* aperçu / environnement restreint */ }
        onDispose { try { context.contentResolver.unregisterContentObserver(observer) } catch (_: Throwable) {} }
    }
    return enabled
}

@Composable
fun ProvideMotionEnabled(enabled: Boolean, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalMotionEnabled provides enabled, content = content)

/** Sans animation si désactivées. */
fun <T> AnimationSpec<T>.orSnap(motionEnabled: Boolean): AnimationSpec<T> = if (motionEnabled) this else snap()
