# Pipeline de génération de `cut_database.db`

Génère hors-ligne la base SQLite pré-packagée (cartes + raretés) lue par Room via
`createFromAsset("databases/cut_database.db")`. Python 3.10+, **aucune dépendance** (stdlib).

## Utilisation

```bash
# 1. Faire exporter son schéma à Room (produit app/schemas/.../N.json, contient l'identityHash)
sh ./gradlew :app:kspDebugKotlin

# 2. Générer la base (clé TMDB : variable TMDB_API_KEY ou local.properties)
cd tools/data_pipeline
python3 build_cut_database.py \
  --room-schema ../../app/schemas/com.saturne.cut.data.local.CutDatabase/2.json

# 3. Détails des pack openings (genres, dates, lieu de naissance) : enrichit la base existante
#    (pas besoin de relancer l'étape 2 ; `--min-rarity 4` = Légendaire et Mythique, ~540 appels, ~1 min)
python3 enrich_card_details.py \
  --room-schema ../../app/schemas/com.saturne.cut.data.local.CutDatabase/2.json

# Tests (sans réseau)
PYTHONPATH=.:tests python3 -m unittest discover -s tests
```

Le script écrit `app/src/main/assets/databases/cut_database.db`, puis compare le fichier au schéma
Room (colonnes, types, nullabilité, PK, index, `user_version`, `identity_hash`) et échoue au moindre
écart. **À relancer dès qu'une entité Room change** : le hash change, et un hash périmé fait lever
`IllegalStateException: Room cannot verify the data integrity` au démarrage.

## Stats de combat (après la génération)

Les colonnes `cost`, `atk`, `pv`, `actor_bonus`, `director_bonus`, `atk_share`, `stats_version` (Room version 2) sont
laissées à NULL par ce pipeline. La formule de stats vit en Kotlin (`FormulaConfig`, `CardStatsPool`) et n'est pas recopiée
en Python : un test Kotlin l'exporte, un script Python l'applique.

```bash
# 1. Calculer les stats de toute la base (écrit app/build/reports/card-stats.csv)
CINECLAP_GENERATE_STATS=1 sh ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*CardStatsExportTest*'

# 2. Les écrire dans la base, aligner user_version et le hash sur le dernier schéma Room, vérifier (idempotent)
python3 tools/data_pipeline/apply_card_stats.py
```

Peut s'appliquer à une base déjà générée (ajoute les colonnes manquantes), sans relancer l'hydratation TMDB. À refaire
après tout changement de formule ou de réglage (incrémenter `FormulaConfig.statsVersion`) : `StoredStatsTest` échoue si la
base et la formule divergent. Les mythiques ont leurs stats depuis la version 3 (coût de leur équivalent + 1).

## Saga et liens de casting (après la génération, Room version 4)

Les colonnes `saga_id`, `saga_name`, `person_role` et la table `card_links` sont laissées vides par ce pipeline. Un script
les remplit depuis le cache d'hydratation (`.cache/media`), sans réseau :

```bash
sh ./gradlew :app:kspDebugKotlin                           # exporte le schéma Room
python3 tools/data_pipeline/apply_card_links.py --dry-run  # rapport seul : sagas, spécialités, liens
python3 tools/data_pipeline/apply_card_links.py            # écrit dans la base, vérifie le schéma Room (idempotent)
```

- **Saga** : collection TMDB d'un film, gardée si au moins un autre film de la base en fait partie. Pas de saga pour les séries.
- **Lien de casting** : la personne est dans les 10 premiers rôles (`order` de 0 à 9), a réalisé le film ou créé la série. Un lien par couple.
- **Spécialité** (`person_role`, 0 acteur / 1 réalisateur) : `known_for_department` de TMDB, sinon la nature majoritaire de ses crédits.

Ordre complet après une base neuve : `build_cut_database.py`, `apply_card_links.py`, puis les stats (`apply_card_stats.py`). Chacun
vérifie la base contre le dernier schéma Room et échoue s'il manque une colonne : relancer l'autre script si c'est le cas.

L'hydratation (~50 000 appels API à 30 req/s ≈ 30 min) est mise en cache dans `.cache/` : une
relance est quasi instantanée et un arrêt en cours de route est reprenable.

### Détails d'ouverture de pack (`enrich_card_details.py`)

L'animation d'une carte Légendaire/Mythique affiche des infos (genres, date de sortie, pays/naissance/décès) lues
dans la base locale, **sans réseau** : seules les images viennent de TMDB. Les colonnes `release_date`, `genres`
(séparés par `|`), `birth_date`, `death_date`, `birth_place` sont ajoutées par `schema.sql` (régénération complète)
ou par `enrich_card_details.py` (base existante, lignes et ids inchangés) qui les remplit pour les cartes de rareté
≥ `--min-rarity`. Une carte d'une rareté inférieure qui deviendrait Légendaire devra être enrichie en relançant le script.
Sur macOS, si Python échoue avec `CERTIFICATE_VERIFY_FAILED` (le client réessaie en silence), lancer avec
`SSL_CERT_FILE=/etc/ssl/cert.pem`.

## Étapes

| # | Étape | Code |
|---|---|---|
| 1 | Exports quotidiens `movie_ids`/`tv_series_ids`, hors `adult`/`video`, triés par popularité | `tmdb.py` |
| 2 | Hydratation API v3 (détails + crédits en 1 appel), filtre `poster`, `vote_count ≥ 150` | `tmdb.py`, `pipeline.collect_media` |
| 3 | `S_raw`, `P_D` par cohorte de décennie, `S_career`, percentile des personnes | `scoring.py`, `pipeline.build_cards` |
| 4 | Raretés par seuils, override des mythiques | `pipeline.py` |
| 5-6 | DDL, insertion en une transaction, FTS4, `ANALYZE`/`optimize`/`VACUUM` | `database.py`, `schema.sql`, `finalize.sql` |

## Décisions de conception à connaître

Le cahier des charges laissait ces points ouverts ou irréalisables tels quels :

1. **Les exports TMDB ne contiennent pas les votes ni le poster** (seulement `id`, titre, `popularity`,
   `adult`, `video`). Le filtre `vote_count ≥ 150` ne peut donc s'appliquer qu'après hydratation ;
   l'export sert de présélection par popularité (`--movie-candidates`, `--tv-candidates`).
2. **Cohortes minimales.** Un percentile sur 3 films des années 1890 n'a pas de sens : les décennies
   sont fusionnées vers l'avant jusqu'à 50 œuvres (`min_cohort_size`).
3. **Percentile des personnes re-classé.** `S_career` est une moyenne pondérée de percentiles : elle
   se concentre vers 50, et les seuils (≥ 97,5 → Légendaire) ne donneraient presque aucune carte
   Légendaire. `S_career` est donc reconverti en percentile au sein des personnes ; c'est lui qui
   est stocké dans `notoriety_score`.
4. **Taille du catalogue.** ~22 000 n'est pas déductible des filtres. Les plafonds `max_media = 17 500`
   et `max_persons = 4 500` sont des hypothèses. Le plafond des œuvres s'applique **avant** le calcul
   des percentiles, en gardant les meilleures `S_raw` de chaque décennie au prorata, pour que `P_D`
   reste uniforme et que les ratios de rareté tiennent.
5. **Personnes** : crédits d'acteur `order ≤ 10`, réalisateurs (films) ou créateurs (séries, TMDB
   n'ayant pas de réalisateur global). Minimum 2 œuvres (`min_person_works`), sinon une personne à un
   seul crédit à `P = 99` monterait au sommet.
6. **Poids de tirage** (`DROP_WEIGHTS`, non spécifiés) : 60 / 25 / 10 / 4 / 1.
7. **Mythiques** : exemptés des filtres et plafonds, comptés dans les cohortes `P_D` mais exclus de
   la grille de raretés. L'entrée *The Queen's Messenger* de `CartesMythiques.json` n'a pas de
   `tmdb_id`, et TMDB ne la connaît pas : `--skip-unresolved-mythics` l'ignore (39 mythiques). Sinon, le pipeline tente une recherche stricte (titre + année exacts) et s'arrête si elle
   n'est pas non ambiguë. 
   Le pipeline vérifie aussi que l'année TMDB de chaque mythique est à ±1 an de celle du JSON (7 IDs erronés ont été corrigés).
8. **Égalités de score** : départagées de façon déterministe (`vote_count`, type, `tmdb_id`) pour
   respecter le « rang strictement croissant ».

## Bilan d'optimisation

Mesures sur un catalogue **synthétique** de 22 047 cartes (13 973 films, 3 574 séries, 4 500
personnes), SQLite 3.53, macOS. Les titres et chemins synthétiques sont plus courts que les vrais
(~21 caractères contre ~32 pour un chemin TMDB) : attendez-vous à ~4,5-5,5 Mo réels.
Les temps sont ceux d'un laptop ; sur mobile, comptez 2 à 5 fois plus.

### Empreinte disque

| Objet | Taille |
|---|---|
| Fichier `.db` (804 pages de 4 Ko) | **3,29 Mo** |
| Compressé (zlib 9, ≈ APK/AAB) | **0,99 Mo** |
| Table `cards` | 1 916 Ko |
| Index FTS (mesuré en FTS5 ; FTS4 non remesuré) | ~616 Ko |
| `idx_cards_year_rarity` / `_rarity_media` / `_rarity` | 244 / 212 / 188 Ko |

`idx_cards_rarity` est strictement redondant avec `idx_cards_rarity_media` (préfixe `rarity_id`) : il
coûte 188 Ko et un peu d'écriture pour aucun gain de plan. Il est conservé car demandé ; le retirer
nécessite de retirer aussi son `@Index` côté Room.

### Latences (p50 / p99)

| Requête | p50 | p99 |
|---|---|---|
| Carte par `id` | 0,008 ms | 0,014 ms |
| Tirage `OFFSET` aléatoire dans une rareté (12 k lignes) | 0,20 ms | 0,44 ms |
| `ORDER BY RANDOM() LIMIT 1` (Commune) | 1,06 ms | 1,12 ms |
| IDs Epic + type film (index couvrant) | 0,33 ms | 0,40 ms |
| Décennie + rareté (index couvrant) | 0,14 ms | 0,16 ms |
| **Tous les IDs Commune (12 k lignes)** | **3,2 ms** | 3,6 ms |
| FTS préfixe, `LIMIT 30` (mesuré en FTS5) | 0,07 ms | 0,44 ms |
| `LIKE '%x%'` (balayage complet) | 2,0-2,5 ms | 2,5-3,5 ms |

**Le seuil de 5 ms est tenu pour un tirage, pas pour tout.** Charger les 12 k IDs de la rareté Commune
coûte déjà 3 ms ici, donc probablement plus de 5 ms sur mobile. `CardDrawer` le fait une seule fois
par rareté puis garde les IDs en mémoire (~50 Ko au total) : chaque tirage suivant est un
`SELECT ... WHERE id = ?`.

### `EXPLAIN QUERY PLAN`

```
tirage par rareté    SEARCH cards USING COVERING INDEX idx_cards_rarity (rarity_id=?)
rareté + type        SEARCH cards USING COVERING INDEX idx_cards_rarity_media (rarity_id=? AND media_type=?)
décennie + rareté    SEARCH cards USING COVERING INDEX idx_cards_year_rarity (release_year>? AND release_year<?)
ORDER BY RANDOM()    SEARCH cards USING INDEX idx_cards_year_rarity (ANY(release_year) AND rarity_id=?) + TEMP B-TREE
FTS5                 SCAN cards_fts VIRTUAL TABLE INDEX 0:M1 | SEARCH cards USING INTEGER PRIMARY KEY (rowid=?)
```

Aucun `SCAN cards`. Pour `ORDER BY RANDOM()`, le planificateur choisit le skip-scan de
`idx_cards_year_rarity` grâce à `sqlite_stat4` (produit par `ANALYZE`) plutôt que `idx_cards_rarity`.

### Coût écriture / gain lecture des index

La base est en lecture seule sur l'appareil : les index ne coûtent que de l'espace disque (644 Ko
pour les trois, soit 20 % du fichier) et du temps de génération (négligeable à 22 k lignes). Sans
eux, chaque filtre `rarity_id = ?` ou `release_year BETWEEN` balaie les 1,9 Mo de `cards`.

## Risques non vérifiés

- **FTS5 est absent du SQLite d'Android** (constaté sur émulateur : `no such module: fts5`). Le schéma utilise donc **FTS4**
  (`content="cards"`, tokenizer `unicode61`, 4 triggers). Les latences FTS ci-dessus datent de la version FTS5 et n'ont pas été remesurées.
- Exécution réelle vérifiée en version réduite (3 000 films / 800 séries). Débit observé ≈ 8 req/s avec 8 workers
  (bien sous les 30 req/s configurés) : une exécution complète (~50 000 appels) prendra ~1-2 h ; passez `--workers 16`.
- Les volumes (candidats, plafonds) sont des hypothèses à ajuster après une première exécution.
