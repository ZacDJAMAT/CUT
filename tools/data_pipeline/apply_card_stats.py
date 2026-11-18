#!/usr/bin/env python3
"""Écrit les stats de combat dans app/src/main/assets/databases/cut_database.db.

Les stats viennent de la formule Kotlin (`CardStatsExportTest`, fichier `app/build/reports/card-stats.csv`) : la formule
n'est volontairement pas recopiée en Python. Ce script peut s'appliquer à une base déjà générée (il ajoute les colonnes
manquantes) ou à une base neuve (colonnes de `schema.sql`), puis aligne `user_version` et le hash Room sur le dernier
schéma exporté et vérifie que Room acceptera le fichier. Idempotent. Voir README.md.

    CINECLAP_GENERATE_STATS=1 sh ./gradlew :app:testDebugUnitTest --tests '*CardStatsExportTest*'
    python3 tools/data_pipeline/apply_card_stats.py
"""
from __future__ import annotations

import argparse
import csv
import re
import sqlite3
import sys
from pathlib import Path

from cut_pipeline.config import PROJECT_ROOT
from cut_pipeline.database import load_room_schema, verify_against_room_schema

STATS_COLUMNS = (
    ("cost", "INTEGER"), ("atk", "INTEGER"), ("pv", "INTEGER"),
    ("actor_bonus", "INTEGER"), ("director_bonus", "INTEGER"),
    ("atk_share", "REAL"), ("stats_version", "INTEGER"),
)


def latest_room_schema() -> Path:
    schemas = (PROJECT_ROOT / "app/schemas").glob("*/*.json")
    numbered = [(int(m.group(1)), p) for p in schemas if (m := re.fullmatch(r"(\d+)\.json", p.name))]
    if not numbered:
        sys.exit("aucun schéma Room exporté : lancer sh ./gradlew :app:kspDebugKotlin")
    return max(numbered)[1]


def to_number(text: str, kind: str):
    if text == "":
        return None
    return float(text) if kind == "REAL" else int(text)


def apply(db_path: Path, csv_path: Path, room: dict) -> int:
    conn = sqlite3.connect(db_path, isolation_level=None)
    try:
        existing = {r[1] for r in conn.execute("PRAGMA table_info(cards)")}
        for name, kind in STATS_COLUMNS:
            if name not in existing:
                conn.execute(f"ALTER TABLE cards ADD COLUMN {name} {kind}")
        with csv_path.open(newline="", encoding="utf-8") as f:
            rows = [
                tuple(to_number(r[name], kind) for name, kind in STATS_COLUMNS) + (int(r["id"]),)
                for r in csv.DictReader(f)
            ]
        sets = ", ".join(f"{name} = ?" for name, _ in STATS_COLUMNS)
        conn.execute("BEGIN")
        # Remise à NULL avant l'application : une carte absente du CSV n'a pas de stats périmées.
        conn.execute(f"UPDATE cards SET {', '.join(f'{name} = NULL' for name, _ in STATS_COLUMNS)}")
        conn.executemany(f"UPDATE cards SET {sets} WHERE id = ?", rows)
        conn.execute("UPDATE room_master_table SET identity_hash = ? WHERE id = 42", (room["identityHash"],))
        conn.execute("COMMIT")
        conn.execute(f"PRAGMA user_version = {int(room['version'])}")
        conn.execute("INSERT INTO cards_fts (cards_fts) VALUES ('integrity-check')")
        assert conn.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
        conn.execute("VACUUM")
        return len(rows)
    finally:
        conn.close()


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--db", type=Path, default=PROJECT_ROOT / "app/src/main/assets/databases/cut_database.db")
    p.add_argument("--stats", type=Path, default=PROJECT_ROOT / "app/build/reports/card-stats.csv")
    p.add_argument("--room-schema", type=Path, help="schéma Room (défaut : le plus récent de app/schemas)")
    a = p.parse_args()
    if not a.stats.exists():
        p.error(f"{a.stats} absent : lancer CardStatsExportTest (voir l'en-tête de ce script)")
    room = load_room_schema(a.room_schema or latest_room_schema())
    n = apply(a.db, a.stats, room)
    problems = verify_against_room_schema(a.db, room)
    if problems:
        print("Écarts avec le schéma Room :", *problems, sep="\n  - ")
        return 1
    print(f"{n} cartes mises à jour, base en version {room['version']}, conforme au schéma Room.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
