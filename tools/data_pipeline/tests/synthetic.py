"""Jeu de données synthétique déterministe (aucun appel réseau)."""
from __future__ import annotations

import random

from cut_pipeline.config import MediaType
from cut_pipeline.models import Credit, Media, Mythic

FIRST = ["Jean", "Marie", "Alain", "Sofia", "Hugo", "Léa", "Émile", "Chloé", "Omar", "Zoé"]
LAST = ["Durand", "Bernard", "Moreau", "Lefèvre", "Garcia", "Rousseau", "Fontaine", "Girard"]


def make_catalog(n_media: int = 20_000, n_people: int = 6_000, seed: int = 7) -> tuple[list[Media], list[Mythic]]:
    rng = random.Random(seed)
    people = [
        Credit(1_000_000 + i, f"{rng.choice(FIRST)} {rng.choice(LAST)} {i}", f"/p{i:06x}abcdefghij.jpg")
        for i in range(n_people)
    ]
    media: list[Media] = []
    for i in range(n_media):
        year = int(rng.triangular(1900, 2026, 2005))
        # Les œuvres récentes cumulent plus de votes : c'est le biais que le percentile par ère neutralise.
        votes = int(150 * (1 + rng.paretovariate(1.1)) * (1 + (year - 1900) / 40))
        kind = MediaType.TV if rng.random() < 0.2 else MediaType.MOVIE
        media.append(Media(
            tmdb_id=i + 1, media_type=kind, title=f"{rng.choice(LAST)} et le {rng.choice(FIRST)} {i}",
            year=year, poster_path=f"/m{i:06x}abcdefghijklmnop.jpg",
            vote_average=round(min(9.5, max(3.0, rng.gauss(6.5, 1.0))), 1), vote_count=votes,
            credits=rng.sample(people, k=rng.randint(2, 6)),
        ))
    mythics = [
        Mythic(m.tmdb_id, m.media_type, m.title, m.year, f"Mythe {k}", f"Description {k}")
        for k, m in enumerate(rng.sample(media, 40))
    ]
    return media, mythics
