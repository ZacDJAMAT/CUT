package com.saturne.cut

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import com.saturne.cut.di.AppContainer

/**
 * Point d'entrée de l'application : porte le conteneur de dépendances partagé (session de compte,
 * synchronisation de la collection) qui doit vivre plus longtemps que n'importe quel écran.
 */
class CutApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // La synchronisation tourne dès le lancement : une carte gagnée hors ligne part dès le retour du réseau
        container.start()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0

            // Premier plan : au moins une activité démarrée (une rotation ou un changement d'activité ne coupe pas la présence)
            override fun onActivityStarted(activity: Activity) {
                started++
                container.presenceBeacon.setForeground(true)
            }

            override fun onActivityStopped(activity: Activity) {
                started = (started - 1).coerceAtLeast(0)
                if (started == 0) container.presenceBeacon.setForeground(false)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}

/** Conteneur partagé, accessible depuis n'importe quel contexte de l'application. */
val Context.appContainer: AppContainer
    get() = (applicationContext as CutApplication).container
