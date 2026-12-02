package com.saturne.cut.data.remote.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.saturne.cut.BuildConfig

/**
 * Indique si les comptes CUT peuvent fonctionner dans cette build.
 *
 * Sans `google-services.json`, la build compile quand même (ACCOUNTS_ENABLED = false) et Firebase
 * n'est pas initialisé : appeler `FirebaseAuth.getInstance()` planterait. Tout accès à Firebase
 * passe donc d'abord par ce test.
 */
object FirebaseAvailability {
    fun isReady(context: Context): Boolean =
        BuildConfig.ACCOUNTS_ENABLED && FirebaseApp.getApps(context).isNotEmpty()
}
