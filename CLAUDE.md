# CUT

Jeu Android de collection de cartes de cinéma : Kotlin, Jetpack Compose (Material 3), Room, Retrofit + TMDB, Firebase Auth et Firestore, Coil. Textes de l'app et documentation en français.

## Garde-fous (à lire avant toute modification)

- `.claude/rules/combat.md` : gel du combat levé le 2026-12-17 ; règles du jeu et équilibrage inchangés sans demande.
- `.claude/rules/orientation.md` : portrait uniquement.
- `.claude/rules/gambling.md` : ouverture de packs, tirage, simulateur.
- `.claude/rules/modeles.md` : avant chaque tâche ou agent, choisir `haiku`, `sonnet` ou `opus` selon l'importance et la réflexion requise.
- `.claude/hooks/guard.py` refuse les écritures interdites (`local.properties`, `google-services.json`, `app/schemas/`, code paysage). Un refus est une règle du projet : ne le contourne pas, signale-le.

## Façon de travailler

- Code : skill `ponytail` (le plus petit changement complet), en suivant les structures déjà présentes.
- Réponses : skill `caveman`, en français.
- Rendu graphique (couleurs, matières, variantes cohérentes comme les niveaux de packs) : agent `game-graphic-designer`.
- Visuel d'un écran ou d'un composant : skill `unslop:unslop`, traduit en Compose ; le thème (`ui/theme/`) et les composants partagés restent la référence.
- Feature ou audit du jeu : skill `game-team`. Ouverture de packs : skill `gambling-feature`. Pipeline Python : agent `data-pipeline`. Schéma Room : `/room-migration`. Code partagé touché : `/verif-combat`.
- Branche `feat/…` ou `fix/…`, jamais de travail direct sur `master`.

## Commandes

```bash
./gradlew :app:compileDebugKotlin            # aussi lancé automatiquement en fin de tour (hook Stop)
./gradlew :app:testDebugUnitTest             # tests unitaires (--tests "*NomTest" pour cibler)
./gradlew :app:kspDebugKotlin                # exporte le schéma Room dans app/schemas/
cd tools/data_pipeline && PYTHONPATH=.:tests python -m unittest discover -s tests
```

Sans `app/google-services.json`, la build reste verte et l'app tourne en invité (`BuildConfig.ACCOUNTS_ENABLED`). La clé TMDB vient de `local.properties`.

## Architecture

`app/src/main/java/com/saturne/cut/` : `data/` (local Room, remote TMDB, account, repository, sync) → fournit `domain/` (Kotlin pur) et `ui/` (`screens/<feature>/` : Screen, ViewModel, UiState à `StateFlow` unique). Dépendances assemblées dans `di/AppContainer.kt`.
