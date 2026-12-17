---
name: room-migration
description: Change le schéma d'une base Room de CUT sans casser les installations existantes ni le pipeline de données. Couvre la base catalogue (CutDatabase, recopiée depuis l'asset, liée à tools/data_pipeline par l'identityHash) et la base joueur (UserDatabase, vraies migrations).
argument-hint: "<changement de schéma voulu>"
disable-model-invocation: true
---

# Changement de schéma Room

Changement demandé : $ARGUMENTS

Garde-fous : `.claude/rules/combat.md` (ce que le combat lit de `CardEntity` et `CardEntityBattle.kt` doit rester identique sans demande explicite). Lance `/verif-combat reference` avant de commencer si l'entité touchée est lue par le combat.

## 1. Quelle base ?

| | `CutDatabase` (catalogue) | `UserDatabase` (collection du joueur) |
|---|---|---|
| Fichier | `data/local/CutDatabase.kt` | `data/local/user/UserDatabase.kt` |
| Données | lecture seule, livrées dans `assets/databases/cut_database.db` | écrites par le joueur, synchronisées avec Firestore |
| Montée de version | Room recopie l'asset (`fallbackToDestructiveMigration`) | `Migration(n, n+1)` obligatoire, aucune perte de données |
| Schéma exporté | oui, `app/schemas/…CutDatabase/N.json` | non |

Si la demande peut se faire sans changer de schéma, dis-le et arrête-toi là.

## 2a. CutDatabase

1. Modifie l'entité (`CardEntity`, `RarityEntity`, `CardLinkEntity`) ; incrémente `version` et ajoute une ligne « Version N : … » au KDoc de `CutDatabase`.
2. Exporte le schéma : `./gradlew :app:kspDebugKotlin`. Le fichier `app/schemas/…/N.json` est généré (le hook `guard.py` interdit de l'écrire à la main).
3. Mets à jour le pipeline Python si la colonne vient de lui (`tools/data_pipeline/`, voir son `README.md`), puis régénère ou complète la base selon l'étape concernée, avec `--room-schema ../../app/schemas/com.saturne.cut.data.local.CutDatabase/N.json`. Les scripts qui appellent TMDB demandent l'accord de l'utilisateur (réseau, quota, durée).
4. Vérifie : le script compare la base au schéma et échoue au moindre écart (`identity_hash`, `user_version`) ; puis `PYTHONPATH=.:tests python -m unittest discover -s tests` dans `tools/data_pipeline`.
5. Si les stats de combat sont concernées, `apply_card_stats.py` doit être relancé (voir le README) ; `StoredStatsTest` doit rester vert.

## 2b. UserDatabase

1. Modifie `CollectedCardEntity` ; incrémente `version`.
2. Ajoute `MIGRATION_N_N+1` sur le modèle des existantes (KDoc d'une ligne, `ALTER TABLE` avec une valeur par défaut pour toute colonne `NOT NULL`), puis branche-la dans `addMigrations(...)`.
3. Si la colonne doit suivre le compte, mets à jour la synchronisation (`data/sync`, `data/account`) et vérifie `firestore.rules`.
4. Ajoute un test de la migration ou de la logique qui lit la nouvelle colonne.

## 3. Fin

- `./gradlew :app:testDebugUnitTest`, puis `/verif-combat compare` si le combat lit l'entité.
- Résume : base, ancienne → nouvelle version, fichiers changés, scripts relancés ou à relancer par l'utilisateur.
