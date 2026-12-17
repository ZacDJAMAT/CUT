# Règle : la partie combat (gel levé)

Le gel du combat décidé le 2026-12-02 est levé par l'utilisateur le 2026-12-17, pour mettre en place le combat en ligne. Les fichiers du combat peuvent de nouveau être créés, modifiés, revus et proposés dans un plan.

## Périmètre du combat

- `app/src/main/java/com/saturne/cut/domain/battle/**`
- `app/src/main/java/com/saturne/cut/ui/screens/battle/**`
- `app/src/main/java/com/saturne/cut/ui/components/battle/**`
- `app/src/main/java/com/saturne/cut/data/local/CardEntityBattle.kt`
- `app/src/test/java/com/saturne/cut/**/battle/**`

## Ce qui reste protégé

- Les règles du jeu et l'équilibrage (formule et valeurs des stats, `BattleConfig`, `RoomValues`, `SagaValues`, capacités, IA et ses niveaux) ne changent pas sans demande explicite de l'utilisateur. Le combat en ligne réutilise le moteur tel qu'il est.
- Le combat solo contre l'IA et le tutoriel gardent le même comportement.
- Les agents gambling (`gambling-*`) ne travaillent pas sur le combat : ce n'est pas leur périmètre.

## Vérification

Tout changement du périmètre du combat ou du code partagé qu'il utilise se termine par une compilation complète et les tests de combat (`BattleViewModelTest`, `CombatSequenceBuilderTest`, `BattleUiMapperTest`, `domain/battle/**`), qui restent verts (`/verif-combat`).
