#!/usr/bin/env python3
"""Ajoute à cut_database.db les détails affichés à l'ouverture d'un pack (genres, dates, lieu de naissance).

Enrichit la base EXISTANTE sans toucher aux lignes ni aux ids (les collections des joueurs y font référence) :
ajoute les colonnes manquantes, interroge TMDB pour les cartes de rareté >= `--min-rarity` (Légendaire par
défaut : c'est la seule rareté dont l'animation affiche ces infos), puis aligne `user_version` et l'identity_hash
sur le schéma exporté par Room. Voir README.md.

    sh ./gradlew :app:kspDebugKotlin
    cd tools/data_pipeline
    python3 enrich_card_details.py --room-schema ../../app/schemas/com.saturne.cut.data.local.CutDatabase/2.json
"""
from __future__ import annotations

import argparse
import json
import logging
import sqlite3
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from cut_pipeline.config import PROJECT_ROOT, MediaType, PipelineConfig, Rarity
from cut_pipeline.database import load_room_schema, verify_against_room_schema
from cut_pipeline.pipeline import resolve_tmdb_credential
from cut_pipeline.tmdb import TmdbClient

log = logging.getLogger("enrich")

NEW_COLUMNS = ("release_date", "genres", "birth_date", "death_date", "birth_place")
_PATHS = {MediaType.MOVIE: "movie", MediaType.TV: "tv", MediaType.PERSON: "person"}


def _clean(value: str | None) -> str | None:
    value = (value or "").strip()
    return value or None


def details_for(kind: MediaType, raw: dict) -> dict[str, str | None]:
    """Colonnes à écrire pour une réponse TMDB (en français : genres localisés)."""
    if kind is MediaType.PERSON:
        return {
            "birth_date": _clean(raw.get("birthday")),
            "death_date": _clean(raw.get("deathday")),
            "birth_place": _clean(raw.get("place_of_birth")),
        }
    date = raw.get("release_date") if kind is MediaType.MOVIE else raw.get("first_air_date")
    genres = [g["name"] for g in raw.get("genres", []) if g.get("name")]
    return {"release_date": _clean(date), "genres": "|".join(genres) or None}


def main() -> int:
    d = PipelineConfig()
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--db", type=Path, default=d.out_path)
    p.add_argument("--room-schema", type=Path, required=True, help="JSON exporté par Room (app/schemas/.../N.json)")
    p.add_argument("--min-rarity", type=int, default=int(Rarity.LEGENDARY), help="rareté minimale à enrichir (1-5, défaut 4)")
    p.add_argument("--cache-dir", type=Path, default=d.cache_dir)
    p.add_argument("--workers", type=int, default=d.workers)
    p.add_argument("--rps", type=float, default=d.requests_per_second)
    a = p.parse_args()
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")

    room = load_room_schema(a.room_schema)
    cfg = PipelineConfig(cache_dir=a.cache_dir, workers=a.workers, requests_per_second=a.rps)
    client = TmdbClient(resolve_tmdb_credential(PROJECT_ROOT), cfg)

    conn = sqlite3.connect(a.db, isolation_level=None)  # transactions explicites (VACUUM interdit dans une transaction)
    try:
        have = {r[1] for r in conn.execute("PRAGMA table_info(cards)")}
        for col in NEW_COLUMNS:
            if col not in have:
                conn.execute(f"ALTER TABLE cards ADD COLUMN {col} TEXT")

        rows = conn.execute(
            "SELECT id, media_type, tmdb_id FROM cards WHERE rarity_id >= ? ORDER BY id", (a.min_rarity,)
        ).fetchall()
        log.info("%d cartes à enrichir (rareté >= %d)", len(rows), a.min_rarity)

        detail_dir = a.cache_dir / "details"
        detail_dir.mkdir(parents=True, exist_ok=True)

        def fetch(row: tuple[int, int, int]) -> tuple[int, MediaType, dict | None]:
            card_id, media_type, tmdb_id = row
            kind = MediaType(media_type)
            cache = detail_dir / f"{kind.name.lower()}_{tmdb_id}.json"
            if cache.exists():
                return card_id, kind, json.loads(cache.read_text("utf-8"))
            raw = client._get(f"/{_PATHS[kind]}/{tmdb_id}", {"language": cfg.language})  # noqa: SLF001
            cache.write_text(json.dumps(raw), "utf-8")
            return card_id, kind, raw

        missing = 0
        updates = []
        with ThreadPoolExecutor(max_workers=cfg.workers) as pool:
            for n, (card_id, kind, raw) in enumerate(pool.map(fetch, rows), 1):
                if raw is None:
                    missing += 1
                    log.warning("Carte %d (%s) introuvable sur TMDB", card_id, kind.name)
                    continue
                updates.append((card_id, details_for(kind, raw)))
                if n % 100 == 0:
                    log.info("%d/%d", n, len(rows))

        conn.execute("BEGIN")
        for card_id, cols in updates:
            sets = ", ".join(f"{c} = ?" for c in cols)
            conn.execute(f"UPDATE cards SET {sets} WHERE id = ?", (*cols.values(), card_id))
        conn.execute("UPDATE room_master_table SET identity_hash = ? WHERE id = 42", (room["identityHash"],))
        conn.execute("COMMIT")
        conn.execute(f"PRAGMA user_version = {int(room['version'])}")
        conn.execute("INSERT INTO cards_fts (cards_fts) VALUES ('integrity-check')")  # lève si FTS désynchronisé
        conn.execute("VACUUM")
        log.info("%d cartes mises à jour, %d introuvables", len(updates), missing)
    finally:
        conn.close()

    problems = verify_against_room_schema(a.db, room)
    if problems:
        print("Écarts avec le schéma Room :", *problems, sep="\n  - ")
        return 1
    print(f"Schéma conforme à l'export Room (version {room['version']}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
