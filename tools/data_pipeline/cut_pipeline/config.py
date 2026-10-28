"""Constantes métier et paramètres du pipeline."""
from __future__ import annotations

from dataclasses import dataclass
from enum import IntEnum
from pathlib import Path


class MediaType(IntEnum):
    MOVIE = 0
    TV = 1
    PERSON = 2


class Rarity(IntEnum):
    COMMON = 1
    RARE = 2
    EPIC = 3
    LEGENDARY = 4
    MYTHIC = 5


# Seuils de percentile (borne basse incluse), du plus haut au plus bas.
RARITY_THRESHOLDS: tuple[tuple[float, Rarity], ...] = (
    (97.5, Rarity.LEGENDARY),
    (87.5, Rarity.EPIC),
    (57.5, Rarity.RARE),
)

# Hypothèse : le cahier des charges ne fixe pas les poids de tirage.
DROP_WEIGHTS: dict[Rarity, float] = {
    Rarity.COMMON: 60.0,
    Rarity.RARE: 25.0,
    Rarity.EPIC: 10.0,
    Rarity.LEGENDARY: 4.0,
    Rarity.MYTHIC: 1.0,
}

CAREER_WEIGHTS: tuple[float, ...] = (0.35, 0.25, 0.20, 0.12, 0.08)
MAX_CAST_ORDER = 10

PACKAGE_DIR = Path(__file__).resolve().parent
PROJECT_ROOT = PACKAGE_DIR.parents[2]


@dataclass(slots=True)
class PipelineConfig:
    out_path: Path = PROJECT_ROOT / "app/src/main/assets/databases/cut_database.db"
    cache_dir: Path = PACKAGE_DIR.parent / ".cache"
    mythics_path: Path = PACKAGE_DIR.parent / "data/CartesMythiques.json"
    schema_version: int = 1
    identity_hash: str | None = None
    room_schema_path: Path | None = None

    skip_unresolved_mythics: bool = False

    min_votes: int = 150
    # Les exports TMDB ne contiennent ni votes ni poster : on garde les N IDs les plus
    # populaires comme candidats, puis on filtre après hydratation.
    movie_candidates: int = 40_000
    tv_candidates: int = 10_000
    # Hypothèses de dimensionnement (~22 000 cartes au total, hors mythiques).
    max_media: int = 17_500
    max_persons: int = 4_500
    min_person_works: int = 2
    # Cohortes de décennies plus petites que ça sont fusionnées avec la suivante.
    min_cohort_size: int = 50

    workers: int = 8
    requests_per_second: float = 30.0
    language: str = "fr-FR"
