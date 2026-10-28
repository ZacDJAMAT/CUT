#!/usr/bin/env python3
"""Base de DÉMO (données synthétiques, titres préfixés [DEMO], affiches inexistantes) pour tester
le câblage Room de l'app sans clé TMDB. Écrase assets/databases/cut_database.db : relancer
build_cut_database.py pour la remplacer par la vraie."""
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE / "tests")]

from synthetic import make_catalog  # noqa: E402
from cut_pipeline.config import PROJECT_ROOT, PipelineConfig  # noqa: E402
from cut_pipeline.database import build_database, load_room_schema  # noqa: E402
from cut_pipeline.pipeline import build_cards  # noqa: E402

room = load_room_schema(next(PROJECT_ROOT.glob("app/schemas/*/*.json")))
cfg = PipelineConfig()
cards = build_cards(*make_catalog(), cfg)
for c in cards:
    c.title = f"[DEMO] {c.title}"
build_database(cards, cfg.out_path, room["identityHash"], room["version"])
print(f"{len(cards)} cartes de démo → {cfg.out_path}")
