#!/usr/bin/env python3
"""Génère app/src/main/assets/databases/cut_database.db. Voir README.md pour le détail."""
from __future__ import annotations

import argparse
import logging
import sys
from pathlib import Path

from cut_pipeline.config import PipelineConfig
from cut_pipeline.database import build_database, load_room_schema, verify_against_room_schema
from cut_pipeline.pipeline import run


def main() -> int:
    d = PipelineConfig()
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--out", type=Path, default=d.out_path)
    p.add_argument("--cache-dir", type=Path, default=d.cache_dir)
    p.add_argument("--mythics", type=Path, default=d.mythics_path)
    p.add_argument("--room-schema", type=Path, help="JSON exporté par Room (app/schemas/.../N.json) : source de l'identity_hash et de la version")
    p.add_argument("--identity-hash", help="Hash Room manuel (32 hex), à défaut de --room-schema")
    p.add_argument("--schema-version", type=int, default=d.schema_version)
    p.add_argument("--skip-unresolved-mythics", action="store_true", help="ignore les mythiques sans tmdb_id introuvables sur TMDB au lieu d'échouer")
    p.add_argument("--min-votes", type=int, default=d.min_votes)
    p.add_argument("--movie-candidates", type=int, default=d.movie_candidates)
    p.add_argument("--tv-candidates", type=int, default=d.tv_candidates)
    p.add_argument("--max-media", type=int, default=d.max_media)
    p.add_argument("--max-persons", type=int, default=d.max_persons)
    p.add_argument("--min-person-works", type=int, default=d.min_person_works)
    p.add_argument("--workers", type=int, default=d.workers)
    p.add_argument("--rps", type=float, default=d.requests_per_second)
    a = p.parse_args()

    room = load_room_schema(a.room_schema) if a.room_schema else None
    identity_hash = room["identityHash"] if room else a.identity_hash
    if not identity_hash:
        p.error("--room-schema ou --identity-hash requis : un hash incorrect fait planter Room au démarrage")

    cfg = PipelineConfig(
        out_path=a.out, cache_dir=a.cache_dir, mythics_path=a.mythics,
        schema_version=room["version"] if room else a.schema_version, identity_hash=identity_hash,
        skip_unresolved_mythics=a.skip_unresolved_mythics, min_votes=a.min_votes, movie_candidates=a.movie_candidates, tv_candidates=a.tv_candidates,
        max_media=a.max_media, max_persons=a.max_persons, min_person_works=a.min_person_works,
        workers=a.workers, requests_per_second=a.rps,
    )
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    cards = run(cfg)
    build_database(cards, cfg.out_path, identity_hash, cfg.schema_version)
    if room:
        problems = verify_against_room_schema(cfg.out_path, room)
        if problems:
            print("Écarts avec le schéma Room :", *problems, sep="\n  - ")
            return 1
        print("Schéma conforme à l'export Room.")
    print(f"{len(cards)} cartes → {cfg.out_path} ({cfg.out_path.stat().st_size / 1e6:.2f} Mo)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
