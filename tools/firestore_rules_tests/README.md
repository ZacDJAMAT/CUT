# Tests des règles Firestore

Vérifie `firestore.rules` (racine du dépôt) sur l'émulateur Firestore : chaque transition du combat en ligne
(`onlineMatches/{code}` et `turns/{tour}/moves/{A|B}`) et les refus clés. Voir `docs/COMBAT_EN_LIGNE.md`.

Le projet `demo-cut` est un projet de démonstration : rien ne part vers le vrai projet Firebase. Le déploiement des
règles et la politique TTL sur `expiresAt` (groupes `onlineMatches` et `moves`) se font dans la console, par l'utilisateur.

## Lancer

Node 24 et Firebase CLI ; l'émulateur a besoin de Java (celui d'Android Studio convient).

```bash
cd tools/firestore_rules_tests
npm install
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"; export PATH="$JAVA_HOME/bin:$PATH"
firebase emulators:exec --only firestore --project demo-cut "npm test"
```

Les tests chargent eux-mêmes `../../firestore.rules` ; l'avertissement « Did not find a Cloud Firestore rules file » de
l'émulateur est donc attendu. Les délais (réclamation à 120 s, salon de 15 min) se testent en écrivant, règles coupées,
des documents à la date vieillie.
