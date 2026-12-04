# Refonte de la disposition de l'UI : lots de travail

Source : audit `game-team` du 2026-12-02 (architecte + reviewer visuel, lecture du code, sans appareil).
Codes de constats : **B** bloquant, **C** à corriger, **S** suggestion (1re passe) ; **N** (passe complémentaire).

## Règles pour tous les lots

- **Combat gelé** (`.claude/rules/combat.md`) : aucun fichier de `domain/battle`, `ui/screens/battle`, `ui/components/battle` n'est touché, et le combat reçoit et affiche exactement la même chose qu'avant.
- **Ouverture de packs et simulateur** (`packopening/**`, `simulator/**`) : implémentés par `gambling-developer`, selon `.claude/rules/gambling.md`. Animations et timings inchangés.
- **Un lot = une branche `fix/ui-<lot>`**, lancée par `/game-team <Lot X>`. Avant de modifier : référence `./gradlew assembleDebug testDebugUnitTest lintDebug`. Après : même commande, sans nouvel échec, et tests de combat dans le même état.
- **Ordre** : lot 1, puis lot 2, puis les lots 3 à 7 dans n'importe quel ordre. Les lots 3 à 7 utilisent les composants du lot 2.

## Décisions (validées le 2026-12-02 : recommandations retenues)

| # | Question | Décision | Lot |
|---|---|---|---|
| D1 | Qui voit les outils dev ? | Rôles `tester`/`admin` seulement, même en build debug. Les outils de debug du **combat** gardent leur règle actuelle, car le combat est gelé. | 1 |
| D2 | Où placer le simulateur ? | Hors de la barre du bas : Profil > ⚙️ Compte > Administration > Outils de test. Barre fixe à 4 onglets. | 1, 6 |
| D3 | Header | Logo + titre à gauche, actions à droite, identique sur tous les onglets. | 2 |
| D4 | Header de Collection | La barre du haut se replie aussi au défilement, avec la recherche et les filtres : comportement actuel conservé (`CutTabScaffold` + en-tête de la galerie), pas de barre fixe (décision utilisateur 2026-12-02). | 4 |
| D5 | Titres | Noms des onglets (Boosters, Collection, Combat, Profil) plutôt que « STUDIO PACKS » / « CINÉCLAP ». | 2, 3 |
| D6 | Badge de rôle | Masqué pour un joueur simple. | 5 |
| D7 | Vitrine vide | Emplacements vides cliquables + court texte d'aide. | 5 |
| D8 | Textes | Migrer vers `strings.xml` uniquement les textes touchés par chaque lot. | tous |
| D9 | Registre (N17) | Tutoiement partout. | tous |
| D10 | **Header de l'onglet Combat** | `CombatMenuScreen` est dans le périmètre gelé. Laissé tel quel : exception acceptée, le combat reste gelé. | 2 |

---

## Lot 1 : Navigation et droits (transverse) · ~1 j · `game-developer`

- [x] **B1** : outils dev visibles selon le rôle seul (D1). Source unique `AppContainer.debuggableBuild` utilisée par `AppSessionViewModel` et `ProfileViewModel`. Tests `AccessPolicyTest` : `PLAYER` et invité n'ont jamais `devTab`. Le critère de `battleDebugTools` reste inchangé.
- [x] **B1 / D2** : retirer `DEV_TESTS` de la barre du bas (4 onglets fixes). Le simulateur devient une sous-page, branchée au lot 6. Barre fixe : pas de `visibleTabs` (P2) ; test `AppNavigationStateTest` (retour racine, ordre des onglets). En attendant le lot 6, bouton temporaire « Outils de test » dans le Profil pour TESTER/ADMIN (P1).
- [x] **B3** : `currentTab` en `rememberSaveable` (rotation, mort du processus).
- [x] **C8** : `BackHandler` racine qui ramène à Boosters depuis les autres onglets.
- [x] **C9** : onglet toujours nommé « Profil », même pour un invité.
- [x] **C10** : `contentDescription = null` sur les icônes de la barre qui ont un libellé.
- [x] **S3** : `SaveableStateHolder` par onglet (défilement et filtres conservés ; une sous-page Profil ouverte est retrouvée au retour sur l'onglet, P3).
- [x] Extraire `ui/app/AppNavigationState.kt` + `ui/app/CutAppScaffold.kt` depuis `MainActivity`. Le bloc Combat est **déplacé tel quel** hors de `ui/screens/battle` (mêmes arguments). Supprimer le code mort `MainActivity.kt:103`.
- [x] Recette : rotation sur chaque onglet, retour, envoi d'un pack vers Collection (position de l'onglet mesurée).

## Lot 2 : Composants partagés et coque commune (transverse) · ~1 j · `game-developer`

- [x] **B2** : `ui/components/AppTopBar.kt` (titre, `None`/`Back`, actions, hauteur fixe, gestion des insets). Remplace `SheetTopBar` dans les sous-pages. D3, D5, D10.
- [x] **C5 / C6** : `CutTabScaffold` (fond commun, `consumeWindowInsets`, `safeDrawing` haut et côtés) ; retirer les `statusBarsPadding()` posés écran par écran (hors combat).
- [x] **C7** : `CutLoadingState`, `CutEmptyState(message, action?)`, `CutErrorState(message, onRetry)`.
- [x] `EditIconButton(onClick, contentDescription)` (crayon du pseudo). `SectionHeader` reporté au lot 5.
- [x] **N10** : `OwnedCountBadge(count, isNew)` ; **N15** : `DropdownTrigger(label, onClick)` ; **N18** : `CardGridDefaults.MinCellWidth` (hors périmètre gambling).
- [x] Poser `AppTopBar` sur les onglets Collection et Profil/Connexion. Boosters est traité au lot 3 ; pour Combat, voir D10.
- [x] `res/values/strings.xml` pour les textes touchés (D8, D9).

## Lot 3 : Onglet Boosters · ~1 j · `gambling-developer` (règles gambling)

- [x] **B2** : `TopGachaHud` supprimé, `FadingHud` affiche `AppTopBar("Boosters")` avec la seule encoche latérale (displayCutout horizontal), la racine appliquant les barres système. Fondu et condition `showHud` identiques ; le bilan réserve `AppTopBarDefaults.Height` au lieu du `padding(top = 64.dp)`.
- [x] **C5** : `tabOwnsShellInsets` inclut Boosters (option A) : la coque consomme l'inset du bas sous la barre de navigation, la marge de barre système de l'écran ne joue plus qu'en plein écran. À vérifier sur appareil.
- [x] **N1** (bloquant) : un seul `BackHandler` piloté par `packBackAction` : en révélation il passe au bilan, au bilan il envoie vers la collection ; absorbé pendant la sortie du sachet, le saut et l'envoi.
- [x] **N2** (bloquant) : bouton « Envoyer dans la collection » fixé en bas, hors de la grille.
- [ ] **N11** : compteur « 2 / 5 » pendant la révélation : abandonné (décision utilisateur 2026-12-02), les pastilles de progression restent.
- [x] **N21** : « PASSER » cible ≥ 48 dp, texte dans `strings.xml` ; visibilité inchangée (décision : masqué pendant les animations de cartes).
- [ ] **N12** : en-tête de bilan (« Ton pack · 2 nouvelles ») : abandonné (décision utilisateur 2026-12-02).
- [x] **N10 / N18** : grille adaptative faite dans `PackSummaryView` ; badge abandonné : doublons retirés du bilan (plus de nombre d'exemplaires), seules les pastilles « nouvelle » restent.

## Lot 4 : Onglet Collection · ~1 j · `game-developer`

- [x] **B2 / D4** : `AppTopBar("Collection", actions = compteur + menu)` ; la barre du haut se replie aussi, comportement conservé (D4 réécrite).
- [x] **N3** (revu le 2026-12-03, décision utilisateur) : raretés puis types restent en rangées défilantes dans l'en-tête, appliqués au tap ; le bouton à côté de la bascule ouvre seulement la feuille « Trier » (`CollectionSortSheet`) : boutons radio restylés (lignes arrondies, liseré et point dorés), « Appliquer » et « Réinitialiser » ; brouillon local abandonné à la fermeture. Un point doré sur le bouton signale un tri autre que celui par défaut. Plus de rangée de puces actives.
- [x] **N4** : le lien « Réinitialiser les filtres » quitte l'en-tête.
- [x] **N5** : « Aucun résultat » propose « Effacer la recherche et les filtres ».
- [x] **N6** : tri en `selectable` + `selectableGroup`, la ligne cochée est le tri effectif ; libellés raccourcis (« Plus connues »…).
- [x] **N7** : cibles tactiles des filtres ≥ 48 dp (`toggleable` + `minimumInteractiveComponentSize`) ; **N8** : bascule « Ma collection / Global » (anciennement « Les miennes / Toutes ») avec points de suspension.
- [x] **C7** : chargement, vide et erreur via les composants communs (« Aucun résultat » unique pour les deux modes).
- [x] **S5** : barre compacte ‹ « 2 / 12 » › fixée sous le pager, hors de la grille.
- ~~**N10**~~ — abandonné (doublons retirés, décision 2026-12-02) : `OwnedCountBadge` supprimé, plus de « x{count} » ni « Non obtenue » sous les cartes ; une carte non possédée reste assombrie et l'annonce à TalkBack. Aucune marque « nouvelle » dans la Collection.
- [x] **N18** : grille adaptative et espacements partagés (`CardGridDefaults`).
- [x] Dette : `CardGalleryScreen.kt` découpé (`GalleryPager.kt`, `GalleryCardItem.kt`, `CollectionSortSheet.kt`, `GallerySortOptions.kt`, `CollectionFilterChips.kt`).
- [x] Erreur de chargement : `GalleryUiState.Error(GalleryLoadError)`, texte `strings.xml`, plus d'`e.localizedMessage` ; le flux Room de « Ma collection » ne fait plus planter l'app (tests `GalleryLoadTest`).
- [x] Bug : en « Global », un tri par date d'obtention retombait sans le dire sur la notoriété ; `effectiveSort()` sert partout (tests `GalleryFilterStateTest`).
- [x] Compteur : description TalkBack « %1$d cartes sur %2$d » (`plurals`), état déplié/replié, libellé de remplacement pendant le chargement ; textes du menu dans `strings.xml`.
- [x] Report du lot 3 : `clickableWithBounds` (déplacé dans `ClickableWithBounds.kt`) annoncé « bouton, Agrandir la carte ».
- [x] Corrections de revue : brouillon de la feuille réduit au tri (`FilterDraftSaver` supprimé, `withSort` testé), code mort `activeFilterCount` retiré, bouton « Trier » dans `CollectionSortButton.kt` ; rareté choisie en fond plein avec coche dorée, bascule à 48 dp aux coins des champs, couleurs de `SheetColors`, espacements des filtres agrandis ; menu de progression lisible à 200 % (largeur minimale, nombres jamais coupés) et raretés dans l'ordre de l'en-tête ; en-tête mesuré à sa vraie hauteur en paysage ou grande police.

## Lot 5 : Onglet Profil, page principale et connexion · ~0,5 j · `game-developer`

- [ ] **C1** : nom vraiment centré (espace symétrique au crayon, aucun saut au chargement, points de suspension sur un pseudo long).
- [ ] **C2 / D7** : vitrine avec `SectionHeader` + crayon `Icons.Filled.Edit` (« Modifier la vitrine »), lien texte supprimé ; emplacements vides cliquables.
- [ ] **C4 / D6** : `showRoleBadge` calculé dans `ProfileViewModel` (test).
- [ ] **C3** : la page garde l'avatar, le pseudo, la vitrine et les stats. Icône ⚙️ dans le header qui ouvre la sous-page Compte (lot 6). Messages en Snackbar.
- [ ] **S2** : stats du profil réduites à deux chiffres + lien vers Collection (plus de copie du menu de Collection).
- [ ] **C11** : connexion : bouton principal → « ou » → Google en secondaire → liens en bas.
- [ ] **N17** : registre unifié sur ces écrans (« Vos cartes », « Connectez-vous » dans `SignInScreen`, « Vous jouez » dans `ProfileContent`), textes vers `strings.xml`.
- [ ] Hiérarchie : « Profil » (header) au-dessus du pseudo et de « Compte CUT » ; retirer le `Spacer` en trop sous le header de la connexion. Option : `ProfileTabScaffold` commun.

## Lot 6 : Profil, sous-pages Compte et Administration · ~1 j · `game-developer` (+ `gambling-developer` pour le simulateur)

- [ ] **C3** : sous-page `AccountSettingsPage` : e-mail, méthode de connexion, réinitialisation du mot de passe, déconnexion (secondaire), suppression (danger, en dernier).
- [ ] Rubrique **Administration**, visible selon `Access` : gestion des rôles + **Outils de test** (simulateur, D2).
- [ ] **S6** (simulateur, `gambling-developer`) : `AppTopBar(Back)`, sans emoji, `rarity.label`, erreur avec « Réessayer ».
- [ ] **N13** : dialogues du pseudo et de la suppression : confirmation désactivée si le champ est invalide, spinner pendant l'attente.
- [ ] **N14** : confirmation avant d'envoyer l'e-mail de réinitialisation.
- [ ] **N15** : rôles : `DropdownTrigger` avec flèche, confirmation pour tout passage vers ou depuis `ADMIN`.
- [ ] **N16** : rôles : chargement, erreur et vide centrés.
- [ ] **C12** : éditeur de vitrine : `Row` résiduelle supprimée, « Enregistrer » désactivé si collection vide ou sélection inchangée.
- [ ] **N19** : éditeur de vitrine : appui long qui ouvre l'aperçu.
- [ ] Vérification `game-security` sur ce lot (rôles, suppression de compte).

## Lot 7 : Aperçu de carte et finitions transverses · ~0,5 j · `game-developer`

- [ ] **N9** : `CardZoomOverlay` : bouton Fermer visible, chevron « Revenir à la carte » dans la fiche ; option précédent / suivant dans Collection.
- ~~**N10**~~ — abandonné (doublons retirés, décision 2026-12-02).
- [ ] **N20** : avatar de la barre du bas qui suit la taille de police.
- [ ] **N18** : grilles adaptatives restantes (éditeur de vitrine).
- [ ] Passe finale **N17 / D8** : registre et `strings.xml` sur ce qui reste.

---

## Hors périmètre (combat gelé)

- **S1** (dialogues de debug du combat inaccessibles) et tout constat sur l'écran de partie : non traités.
- Header de l'onglet Combat : voir D10.

## Reste à vérifier sur appareil (aucun appareil pendant l'audit)

Marges système (navigation gestuelle et 3 boutons, encoche), double marge Boosters, grande police à 200 %, petit écran 360 × 640, compte `PLAYER` en build debug et en build release.
