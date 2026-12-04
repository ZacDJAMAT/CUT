# Règle : la partie combat est gelée

Règle à ne JAMAIS transgresser, pour tous les agents (game-*, gambling-*). Décision de l'utilisateur du 2026-12-02 : rien ne change dans la partie combat. En cas de conflit avec une demande ou un plan, signale-le à l'orchestrateur avant d'agir.

## Périmètre gelé

- `app/src/main/java/com/saturne/cut/domain/battle/**`
- `app/src/main/java/com/saturne/cut/ui/screens/battle/**`
- `app/src/main/java/com/saturne/cut/ui/components/battle/**`
- `app/src/main/java/com/saturne/cut/data/local/CardEntityBattle.kt`
- `app/src/test/java/com/saturne/cut/**/battle/**`

## Interdit

- Créer, modifier, déplacer ou supprimer un fichier de ce périmètre, même pour une signature, un renommage, un texte ou un import.
- Changer le comportement du combat depuis le code partagé (`MainActivity`, navigation, `AccessPolicy.battleDebugTools`, `CutCard*`, repositories, base Room, thème) : ce que le combat reçoit (paramètres, droits, données) et ce qu'il affiche doivent rester identiques.
- Revoir le combat : architecte, reviewer visuel et sécurité ne rendent aucun constat sur ce périmètre et ne le proposent dans aucun plan.

## Autorisé

- Appeler les API publiques du combat telles quelles.
- Déplacer un appel au combat qui se trouve dans du code partagé (ex. le bloc de l'onglet Combat dans `MainActivity`) vers un autre fichier hors du périmètre gelé, à condition que les arguments passés et le comportement restent strictement identiques.

## Vérification

Tout changement de code partagé se termine par une compilation complète et les tests de combat (`BattleTestViewModelTest`, `CombatSequenceBuilderTest`, `BattleUiMapperTest`, `domain/battle/**`) dans le même état que la référence.
