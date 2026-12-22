# Tests des règles Firestore

Vérifie `firestore.rules` (racine du dépôt) sur l'émulateur Firestore, cas autorisés et refus clés :

- `test/online-matches.test.js` : chaque transition du combat en ligne (`onlineMatches/{code}` et
  `turns/{tour}/moves/{A|B}`). Voir `docs/COMBAT_EN_LIGNE.md`.
- `test/friends.test.js` : code ami (`friendCodes/{code}` et `users/{uid}/social/code`), compteur anti-spam
  (`users/{uid}/social/limits`), demandes (`friendRequests/{from}_{to}`), acceptation en un batch, retrait
  (`users/{uid}/friends/{fid}`).
- `test/clap-stakes.test.js` : Clap! et mise des salons publics (plafonds `capA` / `capB`, `clapA` / `clapB`,
  Clap! sans acceptation, bonus du dernier tour par `endTurn`) et reçus de mise (`users/{uid}/stakes/{code}`) écrits avec le solde.
- `test/game-invites.test.js` : invitations d'un ami à un salon en attente (`gameInvites/{from}_{to}`).
- `test/profile-packs.test.js` : ancre de recharge des packs (`users/{uid}.packsRefillAt`) : avance d'au moins
  10 minutes, pas plus de 10 minutes dans le futur, jamais retirée ni posée à la création.

Le projet `demo-cut` est un projet de démonstration : rien ne part vers le vrai projet Firebase. Les règles se
déploient avec `firebase deploy --only firestore:rules`. Les politiques TTL sur `expiresAt` ne sont pas créées (elles
exigent la facturation du projet) : voir `COMPTES_FIREBASE.md`.

## Lancer

Node 24 et Firebase CLI (sans installation globale : `npx -y firebase-tools@latest` à la place de `firebase`) ;
l'émulateur a besoin de Java (celui d'Android Studio convient).

```bash
cd tools/firestore_rules_tests
npm install
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"; export PATH="$JAVA_HOME/bin:$PATH"
firebase emulators:exec --only firestore --project demo-cut "npm test"
```

Les tests chargent eux-mêmes `../../firestore.rules` ; l'avertissement « Did not find a Cloud Firestore rules file » de
l'émulateur est donc attendu. Les délais (réclamation à 120 s, salon de 15 min, anti-spam de 10 s et 5 s) se testent en
écrivant, règles coupées, des documents à la date vieillie.
