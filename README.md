# 🎬 CUT (ex: ReelPack)

Jeu mobile Android de collection et d'ouverture de packs basé sur l'univers du cinéma et des séries.

## 🛠 Stack Technique & Architecture

* **Langage :** [Kotlin](https://kotlinlang.org/)
* **Interface Utilisateur :** [Jetpack Compose](https://developer.android.com/jetpack/compose)
* **Architecture :** MVVM + Clean Architecture (`data`, `domain`, `ui`)
* **Réseau :** Retrofit & Kotlinx Serialization
* **Images :** Coil
* **Données locales :** Room Database

---

## 🚀 Prérequis & Installation

> ⚠️ **Important :** Ce projet doit être ouvert et compilé avec **Android Studio**. N'utilisez pas VS Code pour compiler le projet.

1. **Installer Android Studio :** Téléchargez la dernière version stable sur [developer.android.com/studio](https://developer.android.com/studio).
2. **Cloner le dépôt :**
   ```bash
   git clone [https://github.com/votre-organisation/nom-du-repo.git](https://github.com/votre-organisation/nom-du-repo.git)
   ```
3. **Configurer la clé API TMDB :**
   * À la racine du projet, dupliquez le fichier `local.properties.example` et renommez la copie en `local.properties` (s'il existe déjà, ouvrez-le simplement).
   * Ajoutez votre clé API TMDB à l'intérieur :
     ```properties
     TMDB_API_KEY="votre_cle_api_tmdb_ici"
     ```
   * **Comptes (Firebase) :** pour activer la connexion et les comptes, suivez [COMPTES_FIREBASE.md](COMPTES_FIREBASE.md). Sans cette étape, l'app fonctionne en mode invité.
4. **Synchroniser Gradle :**
   * Ouvrez le dossier du projet dans Android Studio.
   * Laissez la synchronisation automatique (**Gradle Sync**) se terminer en bas à droite de l'écran. Si besoin, cliquez sur l'icône d'éléphant (*Sync Project with Gradle Files*) en haut à droite.

---

## 📱 Lancer l'application

1. Dans Android Studio, ouvrez le **Device Manager** (barre latérale droite) et créez un émulateur (ex: *Pixel 7 - API 34*), ou branchez votre téléphone Android physique avec le **Débogage USB** activé.
2. Sélectionnez votre appareil dans la barre d'outils supérieure.
3. Cliquez sur le bouton vert **Run 'app'** (`Shift + F10` sur Windows/Linux, `Ctrl + R` sur Mac).

---

## 📂 Structure du Projet

```text
app/src/main/java/com/equipe/projet/
├── data/          # Appels API TMDB (Retrofit), Base de données (Room), Repositories
├── domain/        # Modèles métiers (Cartes, Raretés) et logique d'ouverture de packs
├── ui/            # Écrans et composants visuels Jetpack Compose
└── di/            # Modules d'injection de dépendances
```

## 🤝 Règles de contribution (Git Workflow)

* Ne poussez **jamais** directement sur la branche `main`.
* Créez une branche par fonctionnalité : `git checkout -b feat/pack-opening` ou `fix/api-connection`.
* Ouvrez une **Pull Request (PR)** sur GitHub et demandez la relecture d'au moins un membre de l'équipe avant de fusionner.
