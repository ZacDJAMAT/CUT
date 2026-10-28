"""Génération du fichier SQLite compatible Room, et vérification contre le schéma exporté par Room."""
from __future__ import annotations

import json
import logging
import re
import sqlite3
from pathlib import Path
from string import Template

from .config import DROP_WEIGHTS, PACKAGE_DIR, Rarity
from .models import Card

log = logging.getLogger(__name__)

_HASH_RE = re.compile(r"^[0-9a-f]{32}$")
_AFFINITY = {"INTEGER": "INTEGER", "TEXT": "TEXT", "REAL": "REAL"}


def load_room_schema(path: Path) -> dict:
    return json.loads(path.read_text("utf-8"))["database"]


def build_database(cards: list[Card], out_path: Path, identity_hash: str, schema_version: int) -> None:
    if not _HASH_RE.match(identity_hash):
        raise ValueError(f"identity_hash invalide (32 hex attendus) : {identity_hash!r}")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.unlink(missing_ok=True)

    ddl = Template((PACKAGE_DIR / "schema.sql").read_text("utf-8")).substitute(
        IDENTITY_HASH=identity_hash, SCHEMA_VERSION=int(schema_version)
    )
    conn = sqlite3.connect(out_path, isolation_level=None)
    try:
        conn.executescript(ddl)
        # Lignes groupées par rareté puis type : les tirages lisent des pages contiguës.
        ordered = sorted(cards, key=lambda c: (c.rarity_id, int(c.media_type), -c.notoriety_score, c.tmdb_id))
        conn.execute("BEGIN")
        conn.executemany(
            "INSERT INTO rarities (id, code, drop_weight) VALUES (?, ?, ?)",
            [(int(r), r.name, DROP_WEIGHTS[r]) for r in Rarity],
        )
        conn.executemany(
            """INSERT INTO cards (tmdb_id, media_type, title, release_year, image_path, rarity_id,
                                  notoriety_score, vote_average, vote_count, mythic_title, mythic_description)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            [(c.tmdb_id, int(c.media_type), c.title, c.release_year, c.image_path, c.rarity_id,
              c.notoriety_score, c.vote_average, c.vote_count, c.mythic_title, c.mythic_description)
             for c in ordered],
        )
        conn.execute("COMMIT")
        conn.executescript((PACKAGE_DIR / "finalize.sql").read_text("utf-8"))
        _sanity_check(conn, len(cards))
    finally:
        conn.close()


def _sanity_check(conn: sqlite3.Connection, expected_rows: int) -> None:
    assert conn.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    assert conn.execute("PRAGMA foreign_key_check").fetchall() == []
    assert conn.execute("SELECT COUNT(*) FROM cards").fetchone()[0] == expected_rows
    conn.execute("INSERT INTO cards_fts (cards_fts) VALUES ('integrity-check')")  # lève si FTS désynchronisé
    dist = dict(conn.execute("SELECT rarity_id, COUNT(*) FROM cards GROUP BY rarity_id"))
    log.info("Répartition par rareté : %s", {Rarity(k).name: v for k, v in sorted(dist.items())})


def verify_against_room_schema(db_path: Path, room_schema: dict) -> list[str]:
    """Compare le .db au schéma JSON exporté par Room (colonnes, PK, index, version, hash).

    Retourne la liste des écarts ; vide = Room acceptera le fichier.
    """
    problems: list[str] = []
    conn = sqlite3.connect(f"file:{db_path}?mode=ro", uri=True)
    try:
        if (v := conn.execute("PRAGMA user_version").fetchone()[0]) != room_schema["version"]:
            problems.append(f"user_version={v}, Room attend {room_schema['version']}")
        h = conn.execute("SELECT identity_hash FROM room_master_table WHERE id = 42").fetchone()
        if not h or h[0] != room_schema["identityHash"]:
            problems.append(f"identity_hash={h}, Room attend {room_schema['identityHash']}")

        for ent in room_schema["entities"]:
            table = ent["tableName"]
            cols = {r[1]: r for r in conn.execute(f"PRAGMA table_info({table})")}
            if not cols:
                problems.append(f"table {table} absente")
                continue
            for f in ent["fields"]:
                col = cols.get(f["columnName"])
                if col is None:
                    problems.append(f"{table}.{f['columnName']} absente")
                    continue
                declared = _AFFINITY.get(col[2].upper(), col[2].upper())
                if declared != f["affinity"]:
                    problems.append(f"{table}.{f['columnName']} type {declared} ≠ {f['affinity']}")
                not_null = f.get("notNull", False)  # Room omet la clé pour les champs nullables
                if bool(col[3]) != not_null:
                    problems.append(f"{table}.{f['columnName']} notNull {bool(col[3])} ≠ {not_null}")
            pk_cols = [n for n, r in sorted(cols.items(), key=lambda kv: kv[1][5]) if r[5] > 0]
            if pk_cols != ent["primaryKey"]["columnNames"]:
                problems.append(f"{table} PK {pk_cols} ≠ {ent['primaryKey']['columnNames']}")
            actual = {
                r[1]: [i[2] for i in conn.execute(f"PRAGMA index_info({r[1]})")]
                for r in conn.execute(f"PRAGMA index_list({table})") if r[3] == "c"
            }
            for idx in ent.get("indices", []):
                if actual.get(idx["name"]) != idx["columnNames"]:
                    problems.append(f"index {idx['name']} : {actual.get(idx['name'])} ≠ {idx['columnNames']}")
            if extra := set(actual) - {i["name"] for i in ent.get("indices", [])}:
                problems.append(f"{table} : index en trop {sorted(extra)}")
    finally:
        conn.close()
    return problems
