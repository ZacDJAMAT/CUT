#!/usr/bin/env python3
"""Écrit la saga, la spécialité des personnes et les liens de casting dans app/src/main/assets/databases/cut_database.db.

Les données viennent du cache d'hydratation TMDB (`.cache/media`), sans appel réseau :
- **Saga** (`saga_id`, `saga_name`) : `belongs_to_collection` d'un film, seulement si au moins un autre film de la base en
  fait partie. Les séries n'ont pas de saga (TMDB n'a pas de collection de séries).
- **Lien de casting** (table `card_links`) : une personne de la base est liée à un film ou une série si elle fait partie
  des 10 premiers rôles (`order` de 0 à 9), a réalisé le film (`job` = Director) ou créé la série (`created_by`).
  Un seul lien par couple, quel que soit le crédit.
- **Spécialité** (`person_role`) : `known_for_department` de TMDB (Directing donne réalisateur, Acting donne acteur) ;
  pour les autres départements ou s'il manque, réalisateur si ses crédits de réalisation sont plus nombreux que ceux d'acteur.

Peut s'appliquer à une base déjà générée (ajoute les colonnes et la table manquantes), puis aligne `user_version` et le
hash Room sur le dernier schéma exporté et vérifie que Room acceptera le fichier. Idempotent. Voir README.md.

    sh ./gradlew :app:kspDebugKotlin
    python3 tools/data_pipeline/apply_card_links.py            # --dry-run : rapport seul, sans écrire
"""
from __future__ import annotations

import argparse
import json
import sqlite3
import sys
from collections import Counter, defaultdict
from dataclasses import dataclass, field
from pathlib import Path

from apply_card_stats import latest_room_schema
from cut_pipeline.config import PROJECT_ROOT, MediaType, PipelineConfig
from cut_pipeline.database import load_room_schema, verify_against_room_schema

# Un lien d'acteur : l'un des 10 premiers rôles (`order` de TMDB commence à 0).
CAST_LINK_MAX_ORDER = 9
ACTOR, DIRECTOR = 0, 1

CARD_COLUMNS = (("saga_id", "INTEGER"), ("saga_name", "TEXT"), ("person_role", "INTEGER"))
LINKS_DDL = (
    """CREATE TABLE IF NOT EXISTS card_links (
        person_card_id INTEGER NOT NULL,
        work_card_id INTEGER NOT NULL,
        PRIMARY KEY (person_card_id, work_card_id),
        FOREIGN KEY (person_card_id) REFERENCES cards (id) ON UPDATE NO ACTION ON DELETE NO ACTION,
        FOREIGN KEY (work_card_id) REFERENCES cards (id) ON UPDATE NO ACTION ON DELETE NO ACTION
    )""",
    "CREATE INDEX IF NOT EXISTS idx_card_links_work ON card_links (work_card_id)",
)


@dataclass
class Computation:
    sagas: dict[int, tuple[int, str]] = field(default_factory=dict)  # id de carte du film -> (id TMDB de la collection, nom)
    roles: dict[int, int] = field(default_factory=dict)  # id de carte de la personne -> ACTOR ou DIRECTOR
    links: set[tuple[int, int]] = field(default_factory=set)  # (id de carte de la personne, id de carte de l'œuvre)
    missing_files: int = 0


def media_file(cache_dir: Path, media_type: int, tmdb_id: int) -> Path:
    prefix = "movie" if media_type == MediaType.MOVIE else "tv"
    return cache_dir / "media" / f"{prefix}_{tmdb_id}.json"


def role_of(departments: Counter, directing_credits: int, acting_credits: int) -> int:
    """Spécialité d'une personne : le département TMDB d'abord, ses crédits en dernier recours."""
    department = departments.most_common(1)[0][0] if departments else None
    if department == "Directing":
        return DIRECTOR
    if department == "Acting":
        return ACTOR
    return DIRECTOR if directing_credits > acting_credits else ACTOR


def compute(conn: sqlite3.Connection, cache_dir: Path) -> Computation:
    persons = {tmdb: card_id for card_id, tmdb in conn.execute("SELECT id, tmdb_id FROM cards WHERE media_type = ?", (int(MediaType.PERSON),))}
    out = Computation()
    collection_of: dict[int, tuple[int, str]] = {}
    departments: dict[int, Counter] = defaultdict(Counter)
    acting: Counter = Counter()
    directing: Counter = Counter()

    works = conn.execute("SELECT id, media_type, tmdb_id FROM cards WHERE media_type IN (?, ?)", (int(MediaType.MOVIE), int(MediaType.TV)))
    for card_id, media_type, tmdb_id in works.fetchall():
        path = media_file(cache_dir, media_type, tmdb_id)
        if not path.exists():
            out.missing_files += 1
            continue
        raw = json.loads(path.read_text("utf-8"))
        if media_type == MediaType.MOVIE and (collection := raw.get("belongs_to_collection")):
            collection_of[card_id] = (int(collection["id"]), collection["name"])
        credits = raw.get("credits") or {}
        for c in credits.get("cast", []):
            person = persons.get(c["id"])
            if person is None:
                continue
            if department := c.get("known_for_department"):
                departments[c["id"]][department] += 1
            if c.get("order", 999) <= CAST_LINK_MAX_ORDER:
                out.links.add((person, card_id))
                acting[c["id"]] += 1
        creators = [c for c in credits.get("crew", []) if c.get("job") == "Director"] if media_type == MediaType.MOVIE else raw.get("created_by") or []
        for c in creators:
            person = persons.get(c["id"])
            if person is None:
                continue
            if department := c.get("known_for_department"):
                departments[c["id"]][department] += 1
            out.links.add((person, card_id))
            directing[c["id"]] += 1

    size = Counter(collection for collection, _ in collection_of.values())
    out.sagas = {card: col for card, col in collection_of.items() if size[col[0]] >= 2}
    out.roles = {card: role_of(departments[tmdb], directing[tmdb], acting[tmdb]) for tmdb, card in persons.items()}
    return out


def report(conn: sqlite3.Connection, comp: Computation) -> list[str]:
    """Résumé chiffré (coûts lus dans la base si ses stats sont présentes)."""
    cost = dict(conn.execute("SELECT id, cost FROM cards"))
    lines = []
    sagas = Counter(col[0] for col in comp.sagas.values())
    by_cost = Counter(cost.get(card) for card in comp.sagas)
    lines.append(f"sagas : {len(sagas)} (taille médiane {sorted(sagas.values())[len(sagas) // 2] if sagas else 0}, "
                 f"max {max(sagas.values(), default=0)}), {len(comp.sagas)} films concernés")
    lines.append("films en saga par coût : " + ", ".join(f"{k}: {v}" for k, v in sorted(by_cost.items(), key=lambda kv: (kv[0] is None, kv[0]))))
    roles = Counter(comp.roles.values())
    lines.append(f"personnes : {roles[ACTOR]} acteurs, {roles[DIRECTOR]} réalisateurs")
    by_role_cost: dict[int, Counter] = {ACTOR: Counter(), DIRECTOR: Counter()}
    for person, role in comp.roles.items():
        by_role_cost[role][cost.get(person)] += 1
    for role, name in ((ACTOR, "acteurs"), (DIRECTOR, "réalisateurs")):
        lines.append(f"{name} par coût : " + ", ".join(f"{k}: {v}" for k, v in sorted(by_role_cost[role].items(), key=lambda kv: (kv[0] is None, kv[0]))))
    per_person = Counter(person for person, _ in comp.links)
    counts = sorted(per_person.get(p, 0) for p in comp.roles)
    lines.append(f"liens de casting : {len(comp.links)} ; par personne : médiane {counts[len(counts) // 2] if counts else 0}, "
                 f"max {counts[-1] if counts else 0}, {sum(1 for n in counts if n == 0)} personnes sans lien")
    if comp.missing_files:
        lines.append(f"ATTENTION : {comp.missing_files} œuvres sans fichier de cache (liens incomplets)")
    return lines


def apply(db_path: Path, cache_dir: Path, room: dict) -> Computation:
    conn = sqlite3.connect(db_path, isolation_level=None)
    try:
        existing = {r[1] for r in conn.execute("PRAGMA table_info(cards)")}
        for name, kind in CARD_COLUMNS:
            if name not in existing:
                conn.execute(f"ALTER TABLE cards ADD COLUMN {name} {kind}")
        for ddl in LINKS_DDL:
            conn.execute(ddl)
        comp = compute(conn, cache_dir)
        conn.execute("BEGIN")
        conn.execute("DELETE FROM card_links")
        conn.execute("UPDATE cards SET saga_id = NULL, saga_name = NULL WHERE saga_id IS NOT NULL")
        conn.execute("UPDATE cards SET person_role = NULL WHERE person_role IS NOT NULL")
        conn.executemany("UPDATE cards SET saga_id = ?, saga_name = ? WHERE id = ?", [(col, name, card) for card, (col, name) in sorted(comp.sagas.items())])
        conn.executemany("UPDATE cards SET person_role = ? WHERE id = ?", [(role, card) for card, role in sorted(comp.roles.items())])
        conn.executemany("INSERT INTO card_links (person_card_id, work_card_id) VALUES (?, ?)", sorted(comp.links))
        conn.execute("UPDATE room_master_table SET identity_hash = ? WHERE id = 42", (room["identityHash"],))
        conn.execute("COMMIT")
        conn.execute(f"PRAGMA user_version = {int(room['version'])}")
        conn.execute("INSERT INTO cards_fts (cards_fts) VALUES ('integrity-check')")
        assert conn.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
        assert conn.execute("PRAGMA foreign_key_check").fetchall() == []
        conn.execute("VACUUM")
        return comp
    finally:
        conn.close()


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--db", type=Path, default=PROJECT_ROOT / "app/src/main/assets/databases/cut_database.db")
    p.add_argument("--cache", type=Path, default=PipelineConfig().cache_dir)
    p.add_argument("--room-schema", type=Path, help="schéma Room (défaut : le plus récent de app/schemas)")
    p.add_argument("--dry-run", action="store_true", help="affiche le rapport sans écrire dans la base")
    a = p.parse_args()
    if a.dry_run:
        conn = sqlite3.connect(f"file:{a.db}?mode=ro", uri=True)
        try:
            print(*report(conn, compute(conn, a.cache)), sep="\n")
        finally:
            conn.close()
        return 0
    room = load_room_schema(a.room_schema or latest_room_schema())
    comp = apply(a.db, a.cache, room)
    conn = sqlite3.connect(f"file:{a.db}?mode=ro", uri=True)
    try:
        print(*report(conn, comp), sep="\n")
    finally:
        conn.close()
    problems = verify_against_room_schema(a.db, room)
    if problems:
        print("Écarts avec le schéma Room :", *problems, sep="\n  - ")
        return 1
    print(f"{len(comp.links)} liens écrits, base en version {room['version']}, conforme au schéma Room.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
