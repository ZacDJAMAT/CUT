---
paths:
  - "app/src/main/java/com/saturne/cut/domain/gacha/**"
  - "app/src/main/java/com/saturne/cut/ui/screens/packopening/**"
  - "app/src/main/java/com/saturne/cut/ui/screens/simulator/**"
  - "app/src/main/java/com/saturne/cut/ui/components/CutCard*.kt"
  - "app/src/main/java/com/saturne/cut/ui/components/CardDimensions.kt"
  - "app/src/main/java/com/saturne/cut/ui/components/LegendaryRevealState.kt"
  - "app/src/main/java/com/saturne/cut/data/repository/LegendaryInfoRepository.kt"
  - "app/src/test/java/com/saturne/cut/domain/gacha/**"
---

# Règles de la partie gambling (ouverture de packs)

Règles à ne JAMAIS transgresser. En cas de conflit avec une demande, signale-le avant d'agir.
Les noms de classes cités décrivent les conventions du projet ; si le code a évolué, le code fait foi : suis-le et signale l'écart pour que la règle soit mise à jour.

## Périmètre et frontière avec le combat

- Le travail gambling ne modifie pas le code de combat (`domain/battle`, `ui/screens/battle`, `ui/components/battle`). Ses API publiques peuvent être réutilisées telles quelles.
- Le combat n'est pas ton sujet : ses bugs, ses tests et sa qualité ne te concernent pas, à deux conditions : l'application compile et fonctionne, et le comportement des combats est identique avant et après tes changements.
- Si un changement touche du code partagé (`CutCard`, repositories, base de données, `MainActivity`, thème), vérifie que le combat n'est pas affecté : compilation complète et tests de combat dans le même état qu'avant.
- Établis l'état de référence (build, tests, lint) AVANT de modifier : un échec déjà présent n'est pas une régression et ne se corrige pas dans ce travail ; un nouvel échec, si.

## Architecture

- MVVM, flux unidirectionnel : une ViewModel par écran expose un unique `StateFlow` d'état immuable et en est le seul auteur. Les composables reçoivent des valeurs et des callbacks, jamais la ViewModel (sauf l'écran racine).
- Dépendances vers le bas uniquement : `ui` → `domain` → rien ; `data` fournit `domain`/`ui`. `domain/gacha` est du Kotlin pur : aucun import `android.*` ni `androidx.compose.*`.
- L'écran racine est un aiguillage de phases sans logique. Une séquence d'animation complexe a son porteur d'état `@Stable` (recréé par élément animé) et ses fonctions `suspend` d'orchestration, séparés du dessin.
- Le dessin (`components/animations/`) est pur : une progression ou un temps entre, des pixels sortent. Pas d'état métier, pas d'accès aux données.

## Moteur de tirage — équité et transparence

- Les probabilités et les raretés garanties ont une source unique dans le domaine (`RarityTable`, `PackTier`, `PackRules`). Aucun taux en dur ailleurs ; tout taux affiché au joueur est lu depuis cette source.
- Le hasard passe par un `Random` injecté : jamais `Random.Default` ni `Math.random()` dans le moteur, pour rester testable.
- La présentation ne ment jamais sur le résultat : pas de fausse rareté, pas de faux départ, pas de « presque gagné » simulé, pas d'animation qui suggère un autre résultat que le vrai.
- Les raretés cachées restent visuellement indiscernables entre elles jusqu'à leur révélation (même rendu, mêmes timings).
- Les cartes tirées sont acquises (persistées) AVANT l'animation : quitter en pleine révélation ne fait rien perdre.
- L'ouverture d'un pack ne dépend pas du réseau, hormis les images (chargées via le chargeur Coil partagé `context.imageLoader`).
- Tout changement du moteur s'accompagne de tests. Un refactoring censé ne rien changer se prouve par un test d'équivalence temporaire : ancien et nouveau moteur, mêmes graines, résultats identiques sur un grand nombre de packs.

## Animations Compose

- Pilotage par `Animatable` ou progression linéaire 0..1 ; les courbes s'appliquent au dessin.
- Les valeurs animées se lisent dans les lambdas de dessin (`drawBehind`, `graphicsLayer {}`, `offset {}`), passées en `() -> Float`, pour éviter une recomposition par frame.
- Aléas visuels : graine fixe, générés une seule fois. Jamais de `Random` dans une fonction de dessin.
- Animations parallèles d'une séquence : lancées dans le `CoroutineScope` externe (`rememberCoroutineScope`) quand elles ne doivent pas retarder la suite ; `coroutineScope {}` attendrait leur fin et décalerait la chronologie.
- Toute séquence est sautable (bouton « PASSER », gestes de saut) ; un saut n'affiche pas les étapes qu'il est censé éviter. Le nettoyage (vibrations, mode immersif) se fait dans un `finally`.
- AGSL / `RuntimeShader` et tout objet qui en dépend derrière `Build.VERSION.SDK_INT >= 33`, avec un repli Canvas visuellement proche (respecter le `minSdk` du projet).
- Réutiliser les briques partagées (dimensions de carte, fonctions mathématiques d'animation, palettes, haptique) au lieu de les redéfinir ; chercher avant de créer.
- Une interpolation de couleur ne se remplace pas par le `lerp` de Compose (Oklab) sans vérifier que le rendu est identique.
- Les vibrations passent par l'abstraction haptique du projet, jamais par un `Vibrator` direct.

## Code

- Fichiers courts (cible < 250 lignes, maximum 300), fonctions courtes à responsabilité unique ; une logique répétée est centralisée.
- Constantes nommées avec leur unité (`_MS`, `_DP`, `_PX`) ; pas de nombre magique sans nom.
- Commentaires et KDoc en français, qui expliquent le « pourquoi ». Pas de code mort, pas de paramètre inutilisé.
- Kotlin idiomatique : `val` par défaut, état immuable, `when` exhaustifs, pas de `!!`.
- Pas de nouvelle bibliothèque sans accord de l'utilisateur.

## Vérification avant de dire « terminé »

- Si `java` n'est pas dans le PATH, Gradle utilise le JDK d'Android Studio via `JAVA_HOME` (sur ce poste : `/c/Program Files/Android/Android Studio/jbr`).
- Build complet, tests unitaires, lint sans nouvelle erreur, comparés à l'état de référence.
- Une animation ne se valide pas en compilant : dire explicitement ce qui n'a pas été vu sur appareil.

## Git

- Travailler sur une branche `feat/…` ; ne jamais commiter, pousser ou fusionner dans `master` sans demande explicite.
