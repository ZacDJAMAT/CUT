---
name: gambling-feature
description: Workflow complet pour ajouter ou modifier une feature de la partie gambling (ouverture de packs, tirage, animations de révélation, simulateur) : cadrage produit, plan d'architecture, implémentation, vérification, revue. À utiliser quand l'utilisateur demande une évolution gambling.
argument-hint: "<besoin ou feature à réaliser>"
---

# Workflow feature gambling

Besoin : $ARGUMENTS

Règles non négociables : `.claude/rules/gambling.md` (lis-les avant de commencer). Avant chaque lancement d'agent, choisis le modèle (`haiku`, `sonnet`, `opus`) selon `.claude/rules/modeles.md` et passe-le en paramètre `model`. Les agents ne voient pas cette conversation : transmets-leur à chaque fois le besoin complet, les décisions prises et la partie du plan qui les concerne. À chaque point marqué **STOP**, présente le résultat à l'utilisateur et attends sa validation.

## 1. Cadrage (si le besoin touche au produit)

Si le besoin concerne ce que vit le joueur (taux, pity, doublons, récompenses, nouvelle mécanique) ou s'il est flou, lance l'agent `gambling-advisor`. Résume sa recommandation en quelques lignes.
Saute cette étape pour une tâche purement technique ou visuelle déjà précise.
**STOP** : l'utilisateur choisit l'option.

## 2. Plan

Lance l'agent `gambling-architect` en mode PLAN avec le besoin validé. Relaie le plan (fichiers, état, séquence, répartition, tests, risques).
**STOP** : l'utilisateur valide le plan.

## 3. Préparation

- Vérifie la branche : `feat/…`, jamais `master` ; crée-la si besoin.
- Établis l'état de référence : build, tests unitaires et lint sur le commit de départ. Note les échecs déjà présents : ils ne sont pas à corriger dans ce travail.

## 4. Implémentation

- Logique, état, données, UI non animée : agent `gambling-developer`.
- Visuel (animations, shaders, haptique, séquences de révélation) : agent `gambling-animator`.
- Quand les deux interviennent, le développeur passe en premier (état et points d'accroche), puis l'animateur.

## 5. Vérification

Build complet, tests unitaires et lint, comparés à l'état de référence : aucun nouvel échec, combat compris. Si du code partagé a changé, vérifie en plus que le comportement des combats est inchangé. Corrige jusqu'à ce que tout soit au niveau de la référence ou mieux.

## 6. Revue

Lance l'agent `gambling-architect` en mode REVUE sur le diff. Fais corriger les constats **bloquants** et **à corriger** par l'agent concerné, puis refais l'étape 5 si du code a changé.

## 7. Clôture

Présente : ce qui a changé (fichiers), les résultats de vérification comparés à la référence, et ce qui reste à valider sur appareil.
**STOP** : propose un commit ; ne commite, ne pousse et ne fusionne que sur demande explicite.
