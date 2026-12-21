# Combat en ligne entre amis

Plan validé par l'utilisateur le 2026-12-17. Gel du combat levé le même jour (`.claude/rules/combat.md`) : les règles du jeu et l'équilibrage ne changent pas, le combat solo contre l'IA et le tutoriel gardent le même comportement.

## Décisions

- Lockstep déterministe via Firestore, sans serveur de jeu. Chaque appareil calcule la partie à partir d'une graine commune, des deux decks et des coups échangés.
- Matchs entre amis sur invitation (code de 6 caractères), sans classement ni récompense en v1. Réservé aux comptes connectés.
- L'hôte joue toujours le camp A, l'invité le camp B ; l'invité voit la partie en miroir.
- Délai de réclamation : 120 s sans coup adverse : réclamée toute seule 5 s plus tard (`CLAIM_MARGIN_S`), pour une app fermée ou sans réseau.
- Inactivité (`IdleForfeit.kt`) : 90 s sans action de jeu (carte posée ou reprise, « ACTION ! »), puis, au lancement du chrono du tour suivant, compte à rebours de 15 s, puis abandon de l'inactif.
- Quitter avant le reveal (salon seul, ou hôte qui ne révèle pas son secret) ferme le match sans vainqueur, qui que ce soit qui parte ; ensuite, quitter donne la victoire à l'adversaire.
- Écritures et lectures ponctuelles bornées à `NETWORK_TIMEOUT_S` (20 s) : au-delà, erreur réseau et « Réessayer ». L'attente du coup adverse n'a pas de borne, la réclamation y répond.
- Règles Firestore testées sur l'émulateur (`tools/firestore_rules_tests`). Leur déploiement et les politiques TTL se font dans la console Firebase, par l'utilisateur.
- Risque accepté en v1 : un client modifié peut voir la main et la pioche adverses (inhérent au lockstep). Un serveur qui fait autorité réglera ce point plus tard.
- Référence de build au départ : 18 tests déjà en échec (`RealCardStatsTest`, `StoredStatsTest`, `AiBenchTest`, `AiLevelsTest`, `DeckRatingTest`, `SearchBossTest`), hors de ce chantier.

## Points d'attention

1. Empreinte de désynchronisation écrite à la main (FNV-1a 64 bits sur `ordinal`/`name`), jamais `hashCode()` (celui des enums change d'un processus à l'autre).
2. Les deux appareils reconstruisent les deux decks à partir des ids, avec le même chargeur que `toBattleDeck` (tri `personne, coût, id`, liens de casting du catalogue), y compris leur propre deck.
3. `RULES_VERSION` gardée par un test d'empreinte de référence (partie scriptée sur une graine fixe, digest figé) ; si le test casse, incrémenter la constante. `CATALOG_VERSION` vérifiée aussi.
4. Rushes : le choix voyage dans le coup du tour et s'applique à l'état canonique avant `resolveTurn` (A puis B, ordre sans effet). L'empreinte se calcule à l'ouverture du tour, avant les choix.
5. Graine tirée à deux : `seedHash` (SHA-256 de l'id du match et du secret de l'hôte) à la création, `guestSecret` au join, `hostSecret` révélé ensuite ; graine = combinaison des deux secrets, vérifiée par les deux clients.
6. Pas de présence dans Firestore : délais et victoire réclamée, jugés par `request.time` côté règles.
7. Un coup n'est « envoyé » qu'une fois confirmé par le serveur (`hasPendingWrites == false`).
8. TTL : `expiresAt` sur le match et sur chaque coup (le TTL ne supprime pas les sous-collections).
9. Coup adverse non fiable : décodage strict à la frontière `data`, puis `resolveTurn` dans un try/catch. `Rejected(adverse)` ou une exception donne une fin « coup invalide », calculée pareil des deux côtés.
10. Les profils `users/{uid}` ne sont lisibles que par soi : les pseudos sont recopiés dans le match.
11. En ligne, l'intro mythique passe seule au bout de quelques secondes pour ne pas bloquer l'adversaire.

## Miroir

L'invité voit un état en miroir : camps A et B inversés, sans renuméroter les `instanceId` (rien ne déduit le camp de la plage d'ids). Fonctions pures et involutives : `BattleState.mirrored()`, `RoomState`, `GameOutcome`/`RoomCaptures`, et `BattleEvent.mirrored()` en `when` exhaustif sur l'interface scellée.

Règle d'or : le moteur ne résout jamais un état en miroir (pose A puis B, `side.ordinal` du Reboot). Seules `MoveValidator.validate(local, Side.A, …)` et `chooseRushes(local, Side.A, …)` s'appliquent à l'état local en miroir, ce qui est vérifié par test. Le runner en ligne fait `canonique = local.mirrored()`, appelle le moteur, puis remet en miroir l'état, `beforeTurnStart` et les événements.

## Lots

### Lot 0 : refactor sans effet

- `ui/screens/battle/sequence/BattleOpponent.kt` : interface interne `BattleOpponent` (`onTurnPlayable(state)`, `suspend resolve(before, mine: LocalTurn, config, motion)`, `cancel()`, `allowsRestart`) et `LocalTurn(plan, rushesPick)`.
- `ui/screens/battle/sequence/AiOpponent.kt` : y déplacer tel quel `startThinking`, `cancelThinking`, `awaitOpponentPlan`, `thinking`, `playableNanos`, `ai`, `aiRandom` et le temps de réflexion du niveau ; `waitingForOpponent` remonté par un callback.
- `BattleViewModel.onEndTurn` délègue à `opponent.resolve`.
- Critère : `BattleViewModelTest`, `DifficultyMatchTest`, `TutorialMatchScriptTest`, `CombatSequenceBuilderTest`, `BattleUiMapperTest` et `domain/battle/**` verts, sans changer une ligne de test.

### Lot 1 : cœur pur `domain/battle/online/`

- `BattleMirror.kt` : miroir de l'état et des événements.
- `StateDigest.kt` : FNV-1a 64 bits sur le canonique (tour, phase, joueurs, salles et sièges champ par champ, issue, `nextTokenId`, `reshuffleSeed`).
- `OnlineTurn.kt` : `OnlineTurn(plan: TurnPlan, rushesPick: Int?, digest: String)`.
- `LockstepResolver.kt` : `start` (`newGame` + `beginTurn`, sans `takeRushes`), `resolve` (Rushes A puis B, `resolveTurn`, `beginTurn` si la partie continue, `Resolved`/`Invalid(side)`, try/catch), `replay` pour la reprise.
- `MatchSeed.kt` : `commit` (SHA-256 hex), `verify`, `combine`.
- `OnlineProtocol.kt` : `RULES_VERSION`, `CLAIM_DELAY_S = 120`, `LOBBY_TTL_MIN = 15`, alphabet du code (6 caractères, sans 0/O/1/I).
- `OnlineMatch.kt` : `Seat`, `MatchStatus`, `MatchInfo`, `MatchEnd(reason, winner)`.
- `OnlineMatchStore.kt` : port `create`, `join`, `reveal`, `observe`, `submit`, `awaitTurn`, `fetchTurn` (lecture sans attente, pour la reprise), `claim`, `abandon`, `finish`, `markDesync`.

### Lot 2 : données et sécurité

- `data/remote/firebase/FirestoreOnlineMatchStore.kt` et `OnlineMatchCodec.kt` : décodage strict (placements et déplacements au plus 12, ids dans [0, 1000), salle dans [0, `roomCount`), choix `ATK`/`PV`) ; hors bornes = coup invalide.
- `data/repository/OnlineDeckLoader.kt` : ids → `NamedDeck`, tous les ids présents avec stats, `DeckRules.layout(...).isComplete`, même tri que `toBattleDeck`, `CardVisuals.register`. Construction extraite de `DeckRepository` en fonction pure partagée.
- `CutDatabase.CATALOG_VERSION = 5` (constante seulement, pas de migration).
- `data/local/OnlinePrefs.kt` : match en cours, pour la reprise.
- `di/AppContainer.kt` : `onlineMatches` nul sans Firebase.
- Firestore : `onlineMatches/{code}` (`seatA`, `seatB`, `nameA`, `nameB`, `deckA`, `deckB`, `rulesVersion`, `catalogVersion`, `seedHash`, `guestSecret`, `hostSecret`, `status`, `endedBy`, `claimTurn`, `result`, `createdAt`, `startedAt`, `endedAt`, `expiresAt`) et `onlineMatches/{code}/turns/{turn}/moves/{seat}` (`uid`, `placements`, `choices`, `moves`, `rushesPick`, `digest`, `createdAt`, `expiresAt`).
- Règles : `list` et `delete` refusés ; `get` du match si `waiting` ou participant ; transitions `create`, `join`, `reveal`, `abandon`, `claim` (120 s après mon coup du tour, coup adverse absent), `finish` (coups du tour 6 présents), `desync`, chacune avec `affectedKeys().hasOnly(...)`. Coups immuables, lisibles par l'adversaire seulement s'il a envoyé le sien pour ce tour ; tour `t` seulement si les deux coups de `t-1` existent.

### Lot 3 : branchement dans le combat

- `BattleTurnRunner.startOnline` et `resolveOnline` (miroir, `LockstepResolver`, miroir) qui rendent le même `TurnOutcome.Done` que le solo.
- `ui/screens/battle/online/RemoteOpponent.kt` (empreinte, envoi, attente, comparaison, décodage) et `OnlineBattleSession.kt` (écoute du match, réclamation, fin, reprise).
- `BattleViewModel` : `startOnline`, `resumeOnline`, Rushes mémorisés, redémarrage et changement de deck ignorés en ligne, quitter = abandonner.
- `BattleUiState.online: OnlineBattleUi?` (null en solo) et `OnlineBattleOverlay.kt` : erreur réseau et dialogue des fins spéciales.
- `OnlineBattleSetup` (code, siège, graine, decks et pseudos des camps A et B) fourni par le salon ; `prepareResume` (relecture du match et des coups) puis `resumeOnline` pour la reprise.
- Instance dédiée `viewModel(key = "online-battle")` dans le hub (lot 4, avec la navigation).
- Tests à temps virtuel : `kotlinx-coroutines-test` en dépendance de test.

### Lot 4 : salon et navigation

- `ui/screens/online/OnlineLobbyViewModel.kt`, `OnlineLobbyScreen.kt`, `LobbyCodeCard.kt` : créer, partager (`ACTION_SEND`), saisir un code, reprendre ; erreurs `CODE_UNKNOWN`, `MATCH_FULL`, `EXPIRED`, `VERSION_MISMATCH`, `INVALID_DECK`, `HOST_SILENT`, `NETWORK`.
- `CombatMenuScreen(onPlayOnline: (() -> Unit)? = null)`, `HubStage.ONLINE` extrait dans `ui/screens/cineclap/OnlineHubStage.kt`.
- Textes dans `strings.xml`.

Fait le 2026-12-17. Écarts et précisions :

- `OnlineLobbyUiState.kt` en plus : `LobbyAccess` (`CHECKING`, `READY`, `NOT_SIGNED_IN`, `NO_ACCOUNTS`, `DECK_NOT_READY`), `LobbyStep` scellé, `LobbyError` (`Online(OnlineError)` ou `MatchClosed` : salon fermé par l'autre joueur, ou match déjà fini), `LobbyLaunch` (`Start(setup, session)` / `Resume(resume, session)`) émis une seule fois puis `onLaunchHandled`. La session est créée par le salon, `onClosed` oublie le match enregistré.
- Decks vérifiés avant le reveal des deux côtés : l'hôte vérifie celui de l'invité à son arrivée, l'invité celui de l'hôte juste après le join. Un deck refusé ferme le match sans vainqueur (`INVALID_DECK`).
- Hôte muet : l'invité attend le reveal au plus `HOST_REVEAL_MS` = 2 × `NETWORK_TIMEOUT_S` (40 s), puis ferme le match sans vainqueur.
- Expiration du salon : horloge de l'appareil, depuis la création (ou `createdAt` du serveur à la reprise), `LOBBY_TTL_MIN`. Le salon se ferme alors sans vainqueur.
- `CODE_TAKEN` : jusqu'à 5 codes tirés, puis message. Attention : `FirestoreOnlineMatchStore.create` range tout refus des règles en `CODE_TAKEN` (pseudo hors bornes par exemple) ; ce cas finit sur le même message après 5 essais.
- Reprise depuis le salon : `WAITING` (hôte) revient à l'attente, `JOINED` (invité) à l'attente du reveal, `JOINED` (hôte) vérifie les decks puis révèle, `PLAYING` passe par `prepareResume`. Un échec de reprise autre que réseau abandonne le match (au mieux) et l'oublie.
- « Abandonner ce match » sur la carte de reprise : abandon au mieux, puis oubli.
- `OnlinePrefs` implémente `SavedMatchSlot` (interface pour les tests) ; `DECK_A_ID` / `DECK_B_ID` de `OnlineResume.kt` passent en `internal`, partagés avec le salon.
- `SheetTextField` reçoit trois paramètres optionnels (`capitalization`, `keyboardActions`, `supportingText`), sans effet sur les appels existants.
- `FakeMatchServer` (tests) implémente `create` et `join` avec les refus de `checkJoinable` (`takenCodes`, `lobbyExpired`, `createdAtMillis`).
- Hub : `CineClapHub(onlineEnabled)`, vrai si `onlineMatches != null` et hors tutoriel (décidé dans `CutAppScaffold`). L'étape `ONLINE` est plein écran ; la partie s'affiche tant que le ViewModel `online-battle` porte un match, sinon le salon. Pas de fondu en quittant l'étape en ligne (sinon le salon réapparaîtrait pendant le fondu).
- Pas de chemin vers la connexion depuis `NOT_SIGNED_IN` : avec Firebase, l'app entière est derrière l'écran de connexion, l'état ne s'atteint donc pas en pratique.

### Plus tard

Extraire `domain/battle/**` en module JVM `:battle-core` pour un serveur qui fait autorité (Cloud Run), garder le port `OnlineMatchStore` et le format `OnlineTurn`, envisager App Check.

## Amis et invitations

Ajouté le 2026-12-18 (branche `feat/amis-invitations`). Les amis se gèrent depuis le Profil (écran Amis, code ami de 8 caractères) ; le salon ne propose aucun lien vers cet écran.

- Domaine `domain/social/` : `Friend`, `FriendRequest`, `GameInvite(fromUid, fromName, code, createdAtMillis)`, `SocialError`, `FriendCodeRules`, `InviteRules.isLive` (même durée de vie que le salon, `LOBBY_TTL_MIN` ; sans date serveur, masquée). Ports `FriendsStore` et `GameInviteStore`, implémentés dans `data/remote/firebase/` ; `AppContainer.friends` et `AppContainer.gameInvites` sont nuls sans Firebase.
- Firestore : `gameInvites/{from}_{to}` (un document par ami invité, réinviter le réécrit), `friendRequests/{from}_{to}`, `users/{uid}/friends/{ami}`, `users/{uid}/social/limits` (délais anti-spam jugés par les règles). TTL `expiresAt` sur les demandes et les invitations (voir `COMPTES_FIREBASE.md`).
- Présence et bilan : `presence/{uid}` (un champ `at`, heure du serveur, lisible par moi et par mes amis, jamais listé ; écrit toutes les 60 s au premier plan par `PresenceBeacon`, effacé en arrière-plan ; « en ligne » = signal de moins de 150 s, `PresenceRules`) et `users/{uid}/duels/{ami}` (victoires, défaites, égalités, lisible par moi seul). À la fin d'un match, chaque appareil ajoute l'issue à son propre bilan (`AppContainer.recordDuel`, `duelOutcome`) : un match n'est compté qu'une fois (`lastMatch`, vérifié par les règles) et seulement contre un ami ; un match arrêté sans vainqueur ne compte pas. Aucune option pour masquer sa présence.
- **L'invitation ne porte que le code du salon.** L'accepter passe par le même chemin que la saisie du code (`join(code)`) : `onlineMatches`, ses règles, `host`/`join`/`resume`, `BattleViewModel` et le moteur sont inchangés. Plusieurs amis peuvent être invités dans un même salon : le premier arrivé prend la place, les suivants reçoivent `MATCH_FULL` comme avec un code.
- Salon (`ui/screens/online/`) : `OnlineLobbyViewModel(invites, friends, myUid)` avec valeurs par défaut (sans invitations, le salon est strictement celui d'avant). Les appels passent par `LobbyInvitations` (sans état, appels bornés à `NETWORK_TIMEOUT_S`) ; la construction de l'app est dans `OnlineLobbyFactory.kt`. État : `invites` (vivantes seulement, relues toutes les 30 s tant qu'il en reste une), `friends: List<InvitableFriend>`, `inviteNotice` (`Sent`, `Declined`, `Failed`).
- Invité : section « Invitations reçues » à l'accueil du salon (`LobbyInvitesSection`), « Rejoindre » ou « Refuser » ; deck pas prêt : « Rejoindre » désactivé. L'invitation qui a servi est retirée après l'arrivée dans le salon (ou un refus du serveur) ; elle est gardée après une annulation, un deck pas prêt ou une erreur réseau.
- Hôte : sous le code, « Inviter un ami » (`LobbyInviteFriends`), puis « Invité ». Il écoute `observeSent` pour chaque ami invité : une invitation vue vivante puis disparue pendant l'attente = « X a refusé », le salon reste ouvert et l'ami peut être réinvité. Annulation, sortie, expiration ou lancement du salon : toutes les invitations envoyées sont retirées au mieux (une tâche bornée à `NETWORK_TIMEOUT_S`), le TTL fait le reste.
- Pastille : `data/social/GameInviteWatcher` (compte des invitations vivantes, lié à `sessionRepository.activeSession`, démarré dans `AppContainer.start()`, 0 sans Firebase, en invité ou sans session) → `CutAppScaffold` → `CineClapHub(pendingInvites)` → `CombatMenuScreen(onlineBadge)`, pastille `HexBadge` sur « En ligne » (pas sur la barre de navigation). À 0, le menu est identique. Pendant le tutoriel, le bouton « En ligne » (et donc sa pastille) reste absent.
- Tests : `OnlineLobbyInvitesTest` (envoi avec le code du salon, acceptation par `join`, refus, invitation périmée masquée, retrait à l'annulation, au lancement et à l'expiration, refus vu par l'hôte, salon sans invitations identique), `GameInviteWatcherTest`, `InviteRulesTest`, `FriendCodeRulesTest`, `SocialCodecTest`, et les règles sur l'émulateur (`friends.test.js`, `game-invites.test.js`). `OnlineLobbyViewModelTest` est inchangé.

## Clap! et mise

Ajouté le 2026-12-21 (branche `feat/clap`), plan validé par l'utilisateur. Seulement pour la recherche d'adversaire (salons `public`) : entre amis (code, invitation), contre l'IA et dans le tutoriel, le Clap! reste un effet visuel. Règles du jeu et moteur inchangés ; `RULES_VERSION` passe à 4 pour ne pas apparier une app sans mise.

- Mise de base 50 billets. Victoire : +mise ; défaite, abandon, inactivité, réclamation subie : −mise ; égalité ou fin sans vainqueur (désync, coup invalide sans vainqueur, annulation) : mise rendue.
- Un Clap! par joueur et par partie, aux tours 1 à 5, avant l'envoi de son coup du tour : la mise double (50, 100, 200 au plus), sans doublement automatique au dernier tour. Un appui suffit.
- Comme Marvel Snap : l'adversaire voit le Clap! tout de suite (annonce et effet du clap) ; son coup du tour qui suit celui du Clap! l'accepte. Avant, quitter coûte l'ancienne mise.
- Plafond : chaque joueur entre avec `capA` / `capB` = 50, 100 ou 200 selon son solde ; le Clap! est grisé au-delà du plus petit. Sous 50 billets, la recherche est refusée (`NOT_ENOUGH_BILLETS`).
- Calcul pur : `domain/battle/online/ClapStake.kt` (`MatchStake` : mise en jeu, billets engagés, Clap! possible, acceptation due, gain ; `StakeLedger.reconcile` : règlement idempotent).
- Match : champs facultatifs `capA`, `capB`, `clapA`, `clapB` (tour du Clap!), `acceptedA`, `acceptedB`. Sur un match misé, l'acceptation s'écrit dans la transaction du coup (`FirestoreOnlineMatchStore.submit`, qui relit le match) ; les règles refusent le coup sans elle et l'une sans l'autre. Un match sans mise garde l'envoi d'avant (`set` simple). Le coup n'accepte qu'un Clap! que l'écran a déjà montré : sinon rien n'est envoyé (`CLAP_UNSEEN`), l'annonce s'affiche et le joueur rejoue son tour ou quitte. Le Clap! lui-même est une transaction : hors ligne, il échoue tout de suite au lieu de partir plus tard.
- Fin aux points d'un match misé : seule la concession du perdant l'écrit. Les règles (`scoreResultOk`) n'acceptent pour `score` que la victoire de l'adversaire de l'auteur ou `draw` ; sa propre victoire est refusée à tout moment (elle ne se prouve pas sans serveur de jeu). Le gagnant n'écrit rien : le match reste `playing` jusqu'à la concession (immédiate, ou à la reprise du perdant). Écran du gagnant : « +N billets, en attente de confirmation de l'adversaire », sans erreur ni « Réessayer » ; le gain est versé quand la fin est enregistrée (écoute en cours, sinon rattrapage par le reçu). Le reçu est assuré à la fin (`onStakeChange`), et le code reste suivi localement (`SavedMatchSlot.pendingWins`) jusqu'à un règlement réussi : un gagnant sans reçu (paiement du lancement raté) est quand même réglé. Le match gardé pour la reprise est marqué `wonOnScore` : le salon n'y propose jamais « Abandonner », et une nouvelle recherche reste possible. Reprise d'un match `playing` expiré : refermé, mises rendues.
- Coup invalide d'un match misé : toujours sans vainqueur, quel que soit le camp qui écrit (invérifiable par les règles). L'app écrit tout de suite `invalid` / `none` (mise rendue, même écran des deux côtés) ; les règles (`invalidResultOk`) n'acceptent que `none`. Le match fermé, un coup t+1 puis une réclamation de l'adversaire sont refusés. Match privé : inchangé.
- Coup refusé `CLAP_UNSEEN` : l'écran demande de rejouer le tour (« Votre tour n'est pas parti… »), le chrono garde au moins 15 s et ne joue jamais le tour tout seul (pas d'acceptation automatique).
- « Abandonner ce match » (salon) : le match n'est plus proposé tout de suite, mais reste enregistré jusqu'au règlement réussi de sa mise ; en échec, le rattrapage le retrouve. Rejoindre par code n'attend pas le profil (salon entre amis sans mise). L'attente tourne même écran quitté ; le match reste gardé pour la reprise jusqu'à la fin enregistrée, et la reprise recalcule la fin et repasse par la même attente.
- Argent payé d'avance (comptes connectés) : reçu `users/{uid}/stakes/{code}` (`paid`, `settled`, `updatedAt`) écrit dans la même transaction que le solde (`FirestoreStakeStore`, par `WalletRepository.syncStake`). Pendant la partie, les billets engagés sont débités ; à la fin, on reçoit `paid` ± la mise en jeu, puis `settled` ne change plus. Un écart (Clap! refusé, app tuée avant de payer) se corrige au règlement ; le solde reste entre 0 et 999 999.
- Règlement demandé par la session (lancement, Clap!, acceptation, fin, abandon) et par le salon (« Abandonner ce match », dans la portée de l'app), hors de l'écran (`AppContainer.syncStake`). Rattrapage à chaque ouverture de compte et à chaque ouverture du salon (`AppContainer.settleStakes`) : reçus non réglés et match gardé pour la reprise (même sans reçu). Un match fini se règle, un match expiré sans fin rend l'avance, un match en cours reste ouvert. Un match disparu (TTL) laisse le reçu tel quel, sans toucher au solde ; un match présent mais illisible n'est pas traité comme disparu (rien n'est écrit).
- Recherche : le solde n'est lu qu'une fois le profil chargé (`WalletRepository.loadedBillets`, borné) ; profil absent à temps, erreur réseau plutôt qu'un faux « pas assez de billets ».
- Règles (`firestore.rules`) : plafond borné par le solde, Clap! (`clapOk`), acceptation (`acceptOk`, `clapAccepted`), reçus (paiement borné par l'engagé, règlement calculé depuis le match, jamais remis à faux, suppression seulement profil effacé). Limite acceptée : le solde reste écrit par l'app, sans Cloud Functions.
- Écran : mise de part et d'autre du clap (`BattleTopBar`, « →200 » tant qu'un Clap! attend), annonce `OpponentClapNotice` (8 s, allongées par `calculateRecommendedTimeoutMillis`), Clap! grisé qui explique au toucher pourquoi (`ClapBlock` : déjà fait, après le tour 5, coup parti, plafond ; lu aussi par TalkBack), perte annoncée dans la confirmation d'abandon, gain ou perte sur le panneau de fin (20 sp, annoncé par TalkBack), mise rendue dans le dialogue des fins sans vainqueur, « Mise 50 billets » au-dessus du bouton de la carte « En ligne ». Dans le salon, « Abandonner ce match » se confirme pour un match de la recherche (`SavedOnlineMatch.public`).
- Limites connues, acceptées (revue sécurité du 2026-12-21) :
  - le solde reste écrit par l'app (les règles bornent chaque écriture, sans Cloud Functions) ;
  - un perdant tricheur peut toujours annuler sa défaite (`draw`, `none` ou `desync` abusifs, mise rendue) ;
  - perdant disparu (ne revient jamais concéder) : le gain est versé à son retour ; sinon, les mises sont rendues après l'expiration du match (24 h) ;
  - un reçu dont le match aurait été effacé reste bloqué (non réglé) : la politique TTL n'est pas activée ; à revoir si on l'active ;
  - F1 : `capA` d'un salon public en attente est lisible par tout compte connecté et révèle la tranche de solde de l'hôte (50, 100 ou 200) ;
  - F3 : les reçus `users/{uid}/stakes` ne sont pas purgés si le compte est supprimé depuis une ancienne version de l'app (sans la suppression de cette sous-collection).
- Tests : `ClapStakeTest`, `StakeLedgerTest`, `BattleViewModelClapTest` (dont Clap! pas encore vu, concession, gagnant qui attend sans écrire, gagnant qui quitte l'écran, coup invalide fermé sans vainqueur), `OnlineLobbyStakeTest`, `OnlineMatchCodecTest`, `WalletRepositoryTest`, et `clap-stakes.test.js` sur l'émulateur (dont `score` en sa faveur refusé à tout moment, concession et `draw` acceptés, gagnant sans reçu réglé, remboursement après expiration, coup invalide puis coup t+1 et réclamation refusée).

## Tests

`LockstepParityTest` (deux clients, environ 200 graines, même empreinte à chaque tour), `BattleMirrorTest`, `StateDigestTest`, `EngineFingerprintTest`, `ReplayTest`, `MatchSeedTest`, `OnlineMatchCodecTest`, `OnlineDeckLoaderTest`, `OnlineLobbyViewModelTest`, `BattleViewModelOnlineTest`, et les tests de règles Firestore sur l'émulateur. `/verif-combat` à la fin de chaque lot.

## À valider sur deux appareils

Latence et ordre des écouteurs, écritures hors ligne, arrière-plan et écran éteint, mort du processus puis reprise, réclamation à 120 s avec horloges décalées, deux invités sur le même code, versions d'app différentes, déroulés de durées différentes, TTL effectif, même fin affichée des deux côtés.
