---
name: game-team
description: Équipe multi-agents du jeu CUT (architecte, développeur, cybersécurité, reviewer visuel), orchestrée à la manière d'ADK (séquence, parallèle, boucle de correction). Mode « feature » pour concevoir, implémenter, auditer et faire valider une évolution du jeu ; mode « audit » pour un audit de sécurité et une revue visuelle de l'app ou du diff, sans implémentation. À utiliser pour toute évolution du jeu hors ouverture de packs, ou pour un audit global.
argument-hint: "[feature|audit] <besoin, ou périmètre de l'audit>"
---

# Équipe du jeu CUT

Demande : $ARGUMENTS

Si le premier mot est `audit`, suis le **mode audit** ; sinon, le **mode feature** (le premier mot `feature` est facultatif).

## Organisation (inspirée des agents multi-agents de google/adk-kotlin)

Chaque agent est défini comme un `LlmAgent` ADK : un nom, une description (qui dit quand l'utiliser), une instruction, des outils, et une clé de sortie dans l'état partagé.

| Agent | Rôle | Outils | Clé de sortie |
|---|---|---|---|
| `game-architect` | plan puis revue d'architecture | lecture, Gradle | `plan`, `revue_architecture` |
| `game-developer` | implémentation et corrections | lecture, écriture, Gradle | `implementation` |
| `game-security` | audit statique et pentest | lecture, Gradle, adb | `rapport_securite` |
| `game-visual-reviewer` | cohérence, lisibilité, adaptation | lecture, Gradle, adb | `rapport_visuel` |

Le workflow est une séquence (`SequentialAgent`) qui contient une phase de revues en parallèle (`ParallelAgent`) et une boucle de correction (`LoopAgent`, 3 itérations au plus).

**Toi, tu es l'orchestrateur (agent racine)** :
- Les agents ne voient pas cette conversation. Tiens l'**état partagé** : le besoin, les décisions de l'utilisateur, la référence de build, et chaque clé de sortie. Passe à chaque agent le besoin complet, les décisions et les clés dont il a besoin, recopiées dans son prompt.
- Les agents indépendants se lancent **dans le même message** (parallèle).
- Avant chaque lancement, choisis le modèle (`haiku`, `sonnet`, `opus`) selon `.claude/rules/modeles.md` et passe-le en paramètre `model`.
- Combat : gel levé le 2026-12-17 (`.claude/rules/combat.md`) ; rappelle dans le prompt de chaque agent que les règles du jeu et l'équilibrage ne changent pas sans demande explicite.
- Si la demande touche l'ouverture de packs, le tirage ou le simulateur, le périmètre relève de `.claude/rules/gambling.md` : utilise le skill `gambling-feature` pour l'implémentation, puis reviens ici seulement pour la phase de revue (sécurité + visuel).
- À chaque point **STOP**, présente le résultat à l'utilisateur et attends sa validation.

## Mode feature

### 1. Plan (séquentiel)
Lance `game-architect` en **mode PLAN** avec le besoin. Relaie le plan de façon concise.
**STOP** : l'utilisateur valide ou ajuste le plan. Les ajustements entrent dans l'état partagé.

### 2. Préparation
- Branche `feat/…` ou `fix/…`, jamais `master` ; crée-la si besoin (`git switch -c`).
- Référence : `./gradlew assembleDebug testDebugUnitTest lintDebug` sur le commit de départ. Note les échecs déjà présents : ils ne sont pas à corriger ici. Enregistre-les sous `reference`.

### 3. Implémentation (séquentiel)
Lance `game-developer` avec le besoin, `plan` et `reference`. Si le plan prévoit une animation d'ouverture de packs, enchaîne ensuite `gambling-animator`.

### 4. Revues (parallèle)
Lance **dans le même message** :
- `game-architect` en **mode REVUE** sur le diff ;
- `game-security` sur le **diff** (et sur `firestore.rules` si elles ou les accès Firestore ont changé) ;
- `game-visual-reviewer` sur le **diff**, si des écrans, composants, thèmes ou textes ont changé (sinon, saute-le et dis-le).

### 5. Boucle de correction (au plus 3 tours)
1. Fusionne les rapports en une seule liste dédoublonnée, avec la source de chaque constat. Sont **à traiter** : les constats bloquants et à corriger de l'architecte et du reviewer visuel, et ceux de sécurité de niveau critique, élevé ou moyen. Le reste est consigné pour l'utilisateur.
2. S'il ne reste rien à traiter, sors de la boucle.
3. Sinon, lance `game-developer` avec la liste à traiter.
4. Revérifie (build, tests et lint comparés à `reference`), puis relance **en parallèle** uniquement les reviewers qui avaient des constats à traiter, en leur transmettant leurs constats précédents pour qu'ils confirment les corrections.

Après 3 tours, arrête-toi et présente ce qui résiste.
**STOP** si un correctif demande une décision produit ou d'architecture (ex. déplacer la clé TMDB côté serveur, changer un modèle de données).

### 6. Clôture
Présente : fichiers changés, vérification comparée à la référence, constats corrigés, constats restants (faibles ou suggestions) et ce qui reste à valider sur appareil.
**STOP** : propose un commit ; ne commite, ne pousse et ne fusionne que sur demande explicite.

## Mode audit

Périmètre : ce qui suit `audit` (par défaut, l'app complète ; `audit diff` pour la branche courante par rapport à `master`).

1. **Préparation** : vérifie `adb devices`, la disponibilité du Firebase CLI (`firebase --version`) et l'état de `./gradlew assembleDebug`. Indique ce qui permettra ou non des tests dynamiques.
2. **Audits (parallèle)** : lance **dans le même message** `game-security` (audit statique et pentest) et `game-visual-reviewer` (revue visuelle complète), avec le périmètre et les capacités disponibles. Ajoute `game-architect` en **mode REVUE** si l'utilisateur demande aussi un audit d'architecture.
3. **Synthèse** : un rapport unique : risques de sécurité par gravité, problèmes visuels par gravité, et un plan d'action ordonné (quoi corriger d'abord, par quel agent, effort estimé). Signale explicitement ce qui n'a pas pu être testé.
4. **STOP** : propose d'enchaîner les corrections en mode feature (le plan d'action devient le besoin). Rien n'est modifié sans accord.
