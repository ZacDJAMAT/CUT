---
name: verif-combat
description: Vérifie que le combat n'est pas affecté par un changement de code partagé. Mode « reference » avant de modifier, mode « compare » après ; compile tout et lance les tests de combat, puis rend un verdict identique ou régression. À utiliser dès qu'un travail touche MainActivity, la navigation, AccessPolicy, CutCard*, les repositories, Room ou le thème.
argument-hint: "[reference|compare]"
---

# Vérification du combat

Mode demandé : $ARGUMENTS (`reference` par défaut si aucune référence n'existe encore, sinon `compare`).

Gel du combat levé le 2026-12-17, mais le combat solo et le tutoriel doivent garder le même comportement (`.claude/rules/combat.md`). Ce skill ne modifie aucun fichier du dépôt ; ses sorties vont dans le scratchpad de la session (`<scratchpad>/verif-combat/`).

## Commande

Depuis la racine du dépôt (sous Windows avec l'outil Bash, `./gradlew` fonctionne aussi) :

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest \
  --tests "*BattleViewModelTest" --tests "*CombatSequenceBuilderTest" --tests "*BattleUiMapperTest" \
  --tests "com.saturne.cut.domain.battle.*" --continue --console=plain
```

Puis relève le résultat de chaque classe dans `app/build/test-results/testDebugUnitTest/TEST-*.xml` (attributs `tests`, `failures`, `errors`, `skipped`) et la liste des tests en échec.

## Mode reference

1. Lance-le AVANT toute modification (`git stash` interdit : on ne touche pas au travail en cours de l'utilisateur ; si l'arbre est déjà modifié, dis-le et prends l'état courant comme référence).
2. Enregistre dans `<scratchpad>/verif-combat/reference.txt` : le commit (`git rev-parse --short HEAD`), l'état de la compilation, et une ligne par classe : `Classe tests/échecs/erreurs/ignorés`, plus le nom de chaque test en échec.
3. Rends en une ligne : nombre de classes, de tests, d'échecs déjà présents.

## Mode compare

1. Relance la même commande et produis `<scratchpad>/verif-combat/apres.txt` au même format.
2. Compare avec `reference.txt` :
   - **Identique** : même compilation, même ensemble de tests en échec (un échec déjà présent n'est pas une régression).
   - **Régression** : compilation cassée, nouveau test en échec, ou test disparu. Donne chaque test, son message d'erreur en une ligne et le fichier partagé le plus probablement en cause dans le diff (`git diff --stat`).
   - **Amélioration** : un échec de référence passe désormais. Signale-le : le combat ne doit pas changer de comportement, c'est donc aussi à expliquer.
3. Sans `reference.txt`, dis-le et propose de comparer à `master` dans un worktree temporaire (`git worktree add`), sans toucher à l'arbre de travail.

Une régression se corrige là où elle a été introduite, sans changer les règles du jeu ni l'équilibrage.
