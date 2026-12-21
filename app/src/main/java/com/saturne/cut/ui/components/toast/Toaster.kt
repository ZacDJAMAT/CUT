package com.saturne.cut.ui.components.toast

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Nature d'un toast : donne le liseré, l'icône et l'annonce d'accessibilité (une erreur est annoncée tout de suite). */
enum class ToastKind { INFO, SUCCESS, ERROR, INVITE }

/**
 * Un message passager. [action] : un seul bouton possible (« Réessayer », « Voir »). [onDismiss] : appelé quand le toast
 * se termine de lui-même ou par un geste du joueur, ni quand il est remplacé par un autre, ni après [action].
 * [persistent] : pas de minuterie. [avatarName] : l'avatar de ce joueur remplace l'icône. [dismissLabel] : ce que dit la
 * croix quand elle fait plus que fermer.
 */
class Toast(
    val text: String,
    val kind: ToastKind = ToastKind.INFO,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val onDismiss: (() -> Unit)? = null,
    val persistent: Boolean = false,
    val avatarName: String? = null,
    val dismissLabel: String? = null,
) {
    /** Durée d'affichage de base : plus longue pour une erreur ou quand un bouton est proposé. */
    val durationMillis: Long
        get() = when {
            actionLabel != null -> LONG_MILLIS
            kind == ToastKind.ERROR || kind == ToastKind.INVITE -> LONG_MILLIS
            else -> SHORT_MILLIS
        }

    private companion object {
        const val SHORT_MILLIS = 3_500L
        const val LONG_MILLIS = 6_000L
    }
}

/**
 * Un toast à la fois, le dernier arrivé remplace le courant : pas de pile qui s'allonge après une série d'erreurs. Posé
 * une fois pour l'app (`ToastHost`) et lu par les écrans via [LocalToaster].
 */
@Stable
class Toaster {
    /** Le toast affiché, null quand il n'y en a pas. */
    var current: Toast? by mutableStateOf(null)
        private set

    /** Compte les affichages : un même texte affiché deux fois de suite relance la minuterie. */
    var shown: Int by mutableStateOf(0)
        private set

    fun show(toast: Toast) {
        current = toast
        shown++
    }

    fun show(text: String, kind: ToastKind = ToastKind.INFO) = show(Toast(text, kind))

    /** Retire [toast] sans [Toast.onDismiss] : ce qu'il annonçait n'a plus cours. */
    fun hide(toast: Toast) {
        if (current === toast) current = null
    }

    /** Fin par le temps ou par le joueur. */
    fun dismiss(toast: Toast) {
        if (current !== toast) return
        current = null
        toast.onDismiss?.invoke()
    }

    /** Bouton du toast : l'action part, puis le toast se retire sans [Toast.onDismiss]. */
    fun act(toast: Toast) {
        if (current !== toast) return
        current = null
        toast.onAction?.invoke()
    }
}

/** Sans hôte (aperçu, test) : un [Toaster] isolé, qui n'affiche rien. */
val LocalToaster = staticCompositionLocalOf { Toaster() }
