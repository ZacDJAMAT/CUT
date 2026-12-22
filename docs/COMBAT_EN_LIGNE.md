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
- Reprise forcée (2026-12-22) : plus de carte « Reprendre / Abandonner » dans le salon. Un match enregistré non terminé (`saved.current`, hors `wonOnScore`) est repris d'office : `CutAppScaffold` ouvre le combat en ligne au lancement (compte connecté, hors tutoriel), et `OnlineLobbyScreen` lance `onResumeMatch` dès que l'accès est prêt, à chaque ouverture du salon (aussi avant une recherche, un salon ou un code : `onFindMatch`, `start`, `onChallenge`, `onAcceptInvite` n'agissent pas tant qu'un match est à reprendre). Pas d'annulation pendant la reprise. Échec réseau : le salon revient à l'accueil avec l'erreur et un seul bouton « Réessayer » ; aucune relance automatique tant que l'écran reste ouvert (la prochaine ouverture retente). Match disparu, fini ou expiré : oublié, mises réglées par le rattrapage. Match gagné aux points (`wonOnScore`) : jamais repris (il est fini pour moi) ; son gain est suivi par `pendingWins` et réglé par le rattrapage.
- Quitter un match en cours = « Abandonner » dans le jeu (retour système compris : il ouvre la confirmation). `OnlineBattleSession.abandon` connaît la défaite tout de suite (`MatchEnd(ABANDON, adversaire)`, `endTurn` 6 si le tour 6 est ouvert, sinon 5), l'écran de fin s'ouvre avec le résultat de la mise, le match enregistré est oublié aussitôt (un match abandonné ne se reprend pas, même si l'écriture échoue : l'adversaire réclamera, la perte se règle par le reçu), puis l'abandon est écrit au mieux (borné). La fin enregistrée dans le match, quand l'écoute la lit, remplace la fin locale.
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

Ajouté le 2026-12-21 (branche `feat/clap`), règle de mise refondue le 2026-12-22 sur demande de l'utilisateur. Seulement pour la recherche d'adversaire (salons `public`) : entre amis (code, invitation), contre l'IA et dans le tutoriel, le Clap! reste un effet visuel. Règles du jeu et moteur inchangés ; `RULES_VERSION` est à 5 (4 : la mise ; 5 : Clap! sans acceptation, bonus du dernier tour, `endTurn` à l'abandon) pour ne pas apparier deux apps qui ne calculent pas la mise pareil.

- Mise par joueur : les deux paient la même somme, le vainqueur gagne celle de l'adversaire ; l'écran affiche le total (2 × la mise de chacun). Départ : 50 chacun.
- Un Clap! par joueur et par partie, aux tours 1 à 5, avant l'envoi de son coup du tour : +50 chacun tout de suite, sans acceptation (100 chacun après un Clap!, 150 après deux). Un appui suffit.
- Dernier tour (tour 6, `ClapStakes.LAST_TURN`) : +50 chacun d'office dès que ce tour est ouvert, Clap! ou non. Maximum : 50 + 50 + 50 + 50 = 200 chacun, 400 au total.
- Plafond : chaque joueur entre avec `capA` / `capB` = 50, 100, 150 ou 200 selon son solde (le plus grand palier couvert) ; la mise de chacun ne dépasse jamais le plus petit des deux, bonus compris. Un Clap! n'est possible que si `50 × (1 + Clap! + 1) ≤ plafond` ; sinon il est grisé. Sous 50 billets, la recherche est refusée (`NOT_ENOUGH_BILLETS`).
- Mise finale = `min(50 × (1 + nombre de Clap! + (1 si fin au tour 6)), plafond)`. Victoire : +mise finale ; défaite, abandon, inactivité, réclamation subie : −mise finale ; égalité ou fin sans vainqueur (désync, coup invalide, annulation) : mise rendue.
- Payé d'avance : `50 × (1 + nombre de Clap!)` pour chaque joueur, donc un Clap! adverse augmente aussi ce que je dois payer d'avance (mon client le débite au prochain règlement demandé). Le bonus du dernier tour n'est pas payé d'avance : il se règle à la fin (delta = payé ± mise finale, solde borné à 0..999 999).
- Le bonus est dû si le tour 6 a été ouvert (les deux coups du tour 5 existent). Le match porte `endTurn` : 6 sur `score`, sur une réclamation au tour 6, et sur un abandon quand le tour 6 est ouvert ; 5 sur un abandon avant. Les règles (`abandonOk`) exigent sur un match misé en cours `endTurn == 6` si et seulement si `bothMoves(code, '5')` : l'abandon lit les coups du tour 5 dans sa transaction (`FirestoreOnlineMatchStore.abandonTurn`, le coup adverse seulement après le mien). Côté client, `bonus = (endTurn == 6)`.
- Calcul pur : `domain/battle/online/ClapStake.kt` (`MatchStake` : mise, mise au tour, Clap! possible, gain ; `StakeLedger.reconcile` : règlement idempotent). Mêmes montants dans `firestore.rules` (`stakeOf`, `finalStake`, `stakeNet`).
- Match : champs facultatifs `capA`, `capB`, `clapA`, `clapB` (tour du Clap!). Plus d'acceptation : le Clap! (transaction qui échoue tout de suite hors ligne, pas d'écriture fantôme) monte la mise pour les deux, et le coup se poste par un `set` simple, misé ou non.
- Fin aux points d'un match misé : seule la concession du perdant l'écrit. Les règles (`scoreResultOk`) n'acceptent pour `score` que la victoire de l'adversaire de l'auteur ou `draw` ; sa propre victoire est refusée à tout moment (elle ne se prouve pas sans serveur de jeu). Le gagnant n'écrit rien : le match reste `playing` jusqu'à la concession (immédiate, ou à la reprise du perdant). Écran du gagnant : « +N billets, en attente de confirmation de l'adversaire », sans erreur ni « Réessayer » ; le gain est versé quand la fin est enregistrée (écoute en cours, sinon rattrapage par le reçu). Le reçu est assuré à la fin (`onStakeChange`), et le code reste suivi localement (`SavedMatchSlot.pendingWins`) jusqu'à un règlement réussi : un gagnant sans reçu (paiement du lancement raté) est quand même réglé. Le match gardé est marqué `wonOnScore` : il n'est jamais repris d'office, et une nouvelle recherche reste possible. Reprise d'un match `playing` expiré : refermé, mises rendues.
- Coup invalide d'un match misé : toujours sans vainqueur, quel que soit le camp qui écrit (invérifiable par les règles). L'app écrit tout de suite `invalid` / `none` (mise rendue, même écran des deux côtés) ; les règles (`invalidResultOk`) n'acceptent que `none`. Le match fermé, un coup t+1 puis une réclamation de l'adversaire sont refusés. Match privé : inchangé.
- Match fermé par le salon (échec de reprise, salon annulé) : il n'est plus repris tout de suite, mais reste enregistré jusqu'au règlement réussi de sa mise ; en échec, le rattrapage le retrouve. Rejoindre par code n'attend pas le profil (salon entre amis sans mise). L'attente tourne même écran quitté ; le match reste gardé pour la reprise jusqu'à la fin enregistrée, et la reprise recalcule la fin et repasse par la même attente.
- Argent payé d'avance (comptes connectés) : reçu `users/{uid}/stakes/{code}` (`paid` jusqu'à 150, `settled`, `updatedAt`) écrit dans la même transaction que le solde (`FirestoreStakeStore`, par `WalletRepository.syncStake`). Pendant la partie, la mise sans bonus est débitée ; à la fin, on reçoit `paid` ± la mise finale, puis `settled` ne change plus. Un écart (app tuée avant de payer, solde insuffisant au moment du Clap! adverse) se corrige au règlement.
- Règlement demandé par la session (lancement, Clap! mien ou adverse, fin, abandon) et par le salon (« Abandonner ce match », dans la portée de l'app), hors de l'écran (`AppContainer.syncStake`). Rattrapage à chaque ouverture de compte et à chaque ouverture du salon (`AppContainer.settleStakes`) : reçus non réglés et match gardé pour la reprise (même sans reçu). Un match fini se règle, un match expiré sans fin rend l'avance, un match en cours reste ouvert. Un match disparu (TTL) laisse le reçu tel quel, sans toucher au solde ; un match présent mais illisible n'est pas traité comme disparu (rien n'est écrit).
- Recherche : le solde n'est lu qu'une fois le profil chargé (`WalletRepository.loadedBillets`, borné) ; profil absent à temps, erreur réseau plutôt qu'un faux « pas assez de billets ».
- Règles (`firestore.rules`) : plafond borné par le solde, Clap! (`clapOk`), abandon avec `endTurn` cohérent, reçus (paiement borné par `engaged`, règlement calculé depuis le match, jamais remis à faux, suppression seulement profil effacé). Limite acceptée : le solde reste écrit par l'app, sans Cloud Functions.
- Écran : cagnotte sous ma bannière et mise (le total) sous le clap (`BattleTopBar`) ; billets de la cagnotte et de la bannière adverse vers la mise : premier remplissage au début du premier tour live ; ensuite, dès qu'un Clap! a lieu (le mien ou l'adverse), une fois l'animation du Clap! finie (`CLAP_BURST_MS`, sans attendre ACTION ni le tour suivant) ; le +50 du dernier tour quand le tour 6 est live, après son annonce ; animations réduites : d'un coup. Même vibration et même explosion pour un Clap! adverse (`opponentClapTurn`, une seule fois). Clap! grisé qui explique au toucher pourquoi (`ClapBlock` : déjà fait, après le tour 5, coup parti, plafond ; lu aussi par TalkBack avec la mise courante), gain ou perte sur le panneau de fin (20 sp, annoncé par TalkBack), mise rendue dans le dialogue des fins sans vainqueur, « Mise 50 billets » au-dessus du bouton de la carte « En ligne ». Pas de texte « billets » dans l'écran de combat : l'icône seule. Aperçus de l'écran de fin (victoire/défaite, avec et sans mise, police ×2, 360×640) : `ui/screens/battle/preview/EndGamePreview.kt`.
- Limites connues, acceptées (revue sécurité du 2026-12-21, mise à jour du 2026-12-22) :
  - le solde reste écrit par l'app (les règles bornent chaque écriture, sans Cloud Functions) ;
  - un perdant tricheur peut toujours annuler sa défaite (`draw`, `none` ou `desync` abusifs, mise rendue) ;
  - un joueur peut quitter (abandon) juste avant l'ouverture du tour 6 pour éviter le bonus : il perd quand même la mise payée d'avance et la victoire ;
  - perdant disparu (ne revient jamais concéder) : le gain est versé à son retour ; sinon, les mises sont rendues après l'expiration du match (24 h) ;
  - un reçu dont le match aurait été effacé reste bloqué (non réglé) : la politique TTL n'est pas activée ; à revoir si on l'active ;
  - F1 : `capA` d'un salon public en attente est lisible par tout compte connecté et révèle la tranche de solde de l'hôte (50, 100, 150 ou 200) ;
  - F3 : les reçus `users/{uid}/stakes` ne sont pas purgés si le compte est supprimé depuis une ancienne version de l'app (sans la suppression de cette sous-collection).
- Tests : `ClapStakeTest`, `StakeLedgerTest` (Clap! adverse qui monte l'avance, bonus non payé d'avance, gagnant/perdant, remboursement), `BattleViewModelClapTest` (dont Clap! sans acceptation, dernier tour, abandon avec `endTurn`, concession, gagnant qui attend sans écrire, gagnant qui quitte l'écran, coup invalide fermé sans vainqueur), `OnlineLobbyStakeTest`, `OnlineMatchCodecTest`, `WalletRepositoryTest`, et `clap-stakes.test.js` sur l'émulateur (paliers 50 à 200, Clap! sans acceptation, bonus par `endTurn`, plafonds, abandon avec `endTurn` cohérent ou non, match non misé inchangé, règlements gagnant/perdant, remboursement après expiration, coup invalide puis coup t+1 et réclamation refusée).

## Tests

`LockstepParityTest` (deux clients, environ 200 graines, même empreinte à chaque tour), `BattleMirrorTest`, `StateDigestTest`, `EngineFingerprintTest`, `ReplayTest`, `MatchSeedTest`, `OnlineMatchCodecTest`, `OnlineDeckLoaderTest`, `OnlineLobbyViewModelTest`, `BattleViewModelOnlineTest`, et les tests de règles Firestore sur l'émulateur. `/verif-combat` à la fin de chaque lot.

## À valider sur deux appareils

Latence et ordre des écouteurs, écritures hors ligne, arrière-plan et écran éteint, mort du processus puis reprise, réclamation à 120 s avec horloges décalées, deux invités sur le même code, versions d'app différentes, déroulés de durées différentes, TTL effectif, même fin affichée des deux côtés.
