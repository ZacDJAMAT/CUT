from __future__ import annotations

from dataclasses import dataclass, field

from .config import MediaType


@dataclass(frozen=True, slots=True)
class Credit:
    """Un crédit "de premier plan" : acteur (cast_order <= 10) ou réalisateur/créateur."""
    person_id: int
    name: str
    profile_path: str


@dataclass(slots=True)
class Media:
    tmdb_id: int
    media_type: MediaType
    title: str
    year: int
    poster_path: str
    vote_average: float
    vote_count: int
    credits: list[Credit] = field(default_factory=list)

    @property
    def key(self) -> tuple[MediaType, int]:
        return (self.media_type, self.tmdb_id)


@dataclass(frozen=True, slots=True)
class Mythic:
    tmdb_id: int
    media_type: MediaType
    title: str
    year: int
    mythic_title: str
    mythic_description: str

    @property
    def key(self) -> tuple[MediaType, int]:
        return (self.media_type, self.tmdb_id)


@dataclass(slots=True)
class Card:
    tmdb_id: int
    media_type: MediaType
    title: str
    release_year: int | None
    image_path: str
    rarity_id: int
    notoriety_score: float
    vote_average: float | None
    vote_count: int | None
    mythic_title: str | None = None
    mythic_description: str | None = None
