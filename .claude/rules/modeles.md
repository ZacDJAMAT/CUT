# Règle : choisir le modèle selon la tâche

Décision de l'utilisateur du 2026-12-17, pour tous les agents et orchestrateurs (game-*, gambling-*, data-pipeline, skills `game-team` et `gambling-feature`, session principale).

Avant de lancer une tâche ou un agent, évalue son importance (impact sur le jeu, sur les données ou la sécurité, facilité à revenir en arrière) et le niveau de réflexion qu'elle demande, puis choisis le plus petit modèle qui suffit : `haiku`, `sonnet` ou `opus` (paramètre `model` de l'outil Agent ; il remplace le `model: opus` des définitions d'agents).

## Repères

- **haiku** : rechercher des fichiers ou des symboles, inventorier, lire et résumer un fichier ou un journal, lancer une commande et en relever le résultat, modifications mécaniques sans décision (renommer, mettre à jour une liste, recopier un texte).
- **sonnet** : implémenter selon un plan clair, écrire des tests unitaires, corriger un constat précis, écran ou composant Compose courant, revue visuelle et des textes, mise à jour de documentation.
- **opus** : plan et revue d'architecture, moteur de combat, déterminisme et jeu en ligne, sécurité (règles Firestore, comptes, audit), équilibrage et IA, débogage difficile, changement long sur plusieurs couches avec un risque de régression.

## Façon de faire

- En cas de doute entre deux modèles, prends le plus fort.
- Une tâche qui mélange recherche et décision se découpe : la recherche en `haiku`, la décision au modèle qu'elle demande.
- Note le modèle choisi en une ligne quand tu lances l'agent (« sonnet : implémentation d'un plan validé »).
- Si un modèle plus petit a rendu un résultat douteux, relance avec le modèle au-dessus plutôt que de corriger à la main.
