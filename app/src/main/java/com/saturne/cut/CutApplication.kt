package com.saturne.cut

import android.app.Application
import android.content.Context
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
    }
}

/** Conteneur partagé, accessible depuis n'importe quel contexte de l'application. */
val Context.appContainer: AppContainer
    get() = (applicationContext as CutApplication).container
