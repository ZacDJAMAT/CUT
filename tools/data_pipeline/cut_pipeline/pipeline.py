"""Orchestration : sélection du catalogue, scoring, attribution des raretés."""
from __future__ import annotations

import json
import logging
import math
import os
import re
from collections import defaultdict
from collections.abc import Callable
from pathlib import Path

from .config import MediaType, PipelineConfig, Rarity
from .models import Card, Credit, Media, Mythic
from .scoring import (
    career_score,
    decade_of,
    era_percentiles,
    percentile_ranks,
    rarity_for_percentile,
    raw_score,
)
from .tmdb import TmdbClient, download_export, top_candidate_ids

log = logging.getLogger(__name__)

_JSON_TYPES = {"movie": MediaType.MOVIE, "tv": MediaType.TV}


def load_mythics(
    path: Path,
    resolve_id: Callable[[MediaType, str, int], int | None] | None = None,
    skip_unresolved: bool = False,
) -> list[Mythic]:
    """Charge CartesMythiques.json. Une entrée sans tmdb_id est résolue via `resolve_id` (recherche
    stricte titre + année) ; sans résolveur, ou si rien ne correspond, c'est une erreur."""
    mythics = []
    for e in json.loads(path.read_text("utf-8")):
        kind = _JSON_TYPES[e["media_type"]]
        tmdb_id = e["tmdb_id"]
        if tmdb_id is None:
            tmdb_id = resolve_id(kind, e["title"], e["year"]) if resolve_id else None
            if tmdb_id is None and skip_unresolved:
                log.warning("Mythique %r ignoré : introuvable sur TMDB", e["title"])
                continue
            if tmdb_id is None:
                raise ValueError(f"tmdb_id manquant et non résolu pour {e['title']!r} ({e['year']}) : renseignez-le dans {path.name}")
            log.warning("Mythique %r : tmdb_id résolu par recherche → %d (à reporter dans le JSON)", e["title"], tmdb_id)
        mythics.append(Mythic(
            tmdb_id=int(tmdb_id),
            media_type=kind,
            title=e["title"],
            year=int(e["year"]),
            mythic_title=e["myth_title"],
            mythic_description=e["myth_description"],
        ))
    if len({m.key for m in mythics}) != len(mythics):
        raise ValueError(f"Doublons dans {path}")
    return mythics


def resolve_tmdb_credential(project_root: Path) -> str:
    """Variable d'environnement TMDB_API_KEY, sinon local.properties (déjà utilisé par l'app Android)."""
    if key := os.environ.get("TMDB_API_KEY"):
        return key.strip()
    props = project_root / "local.properties"
    if props.exists():
        m = re.search(r'^TMDB_API_KEY\s*=\s*"?([^"\n]+)"?', props.read_text("utf-8"), re.MULTILINE)
        if m:
            return m.group(1).strip()
    raise RuntimeError("TMDB_API_KEY introuvable (variable d'environnement ou local.properties)")


# --- Étapes 1-2 : exports + hydratation (réseau) ----------------------------------------------

def collect_media(cfg: PipelineConfig, client: TmdbClient, mythics: list[Mythic]) -> list[Media]:
    exports_dir = cfg.cache_dir / "exports"
    media: dict[tuple[MediaType, int], Media] = {}
    for kind, limit in ((MediaType.MOVIE, cfg.movie_candidates), (MediaType.TV, cfg.tv_candidates)):
        ids = top_candidate_ids(download_export(kind, exports_dir), limit)
        log.info("%s : %d candidats (top popularité)", kind.name, len(ids))
        for m in client.fetch_many(kind, ids):
            if m.vote_count >= cfg.min_votes:
                media[m.key] = m

    # Les mythiques contournent les filtres de volume : on les récupère individuellement.
    for myth in mythics:
        if myth.key not in media:
            m = client.fetch_media(myth.media_type, myth.tmdb_id)
            if m is None:
                raise RuntimeError(f"Carte mythique introuvable ou sans poster/date : {myth}")
            media[m.key] = m

    # Garde-fou : un tmdb_id erroné pointe silencieusement vers une autre œuvre (vu en pratique).
    wrong = [
        f"{myth.title!r} ({myth.year}) → TMDB id {myth.tmdb_id} = {media[myth.key].title!r} ({media[myth.key].year})"
        for myth in mythics
        if abs(media[myth.key].year - myth.year) > 1
    ]
    if wrong:
        raise RuntimeError("tmdb_id mythiques incohérents avec l'année attendue :\n  " + "\n  ".join(wrong))
    return list(media.values())


# --- Étapes 3-4 : calcul pur, testable sans réseau ----------------------------------------------

def _stratified_trim(media: list[Media], cap: int, protected: set) -> list[Media]:
    """Réduit à `cap` œuvres en gardant les meilleures S_raw de chaque décennie, au prorata.

    Fait AVANT le calcul des percentiles pour que P_D soit uniforme sur le catalogue final
    (sinon les seuils de rareté ne donneraient pas les ratios visés).
    """
    free = [m for m in media if m.key not in protected]
    if len(free) <= cap:
        return media
    by_decade: dict[int, list[Media]] = defaultdict(list)
    for m in free:
        by_decade[decade_of(m.year)].append(m)
    keep_ratio = cap / len(free)
    kept = [m for m in media if m.key in protected]
    for group in by_decade.values():
        group.sort(key=lambda m: (raw_score(m.vote_count, m.vote_average), m.vote_count, m.tmdb_id), reverse=True)
        kept += group[: math.ceil(len(group) * keep_ratio)]
    return kept


def build_cards(media: list[Media], mythics: list[Mythic], cfg: PipelineConfig) -> list[Card]:
    myth_by_key = {m.key: m for m in mythics}
    missing = myth_by_key.keys() - {m.key for m in media}
    if missing:
        raise ValueError(f"Mythiques absents des données : {sorted(missing)}")

    works = _stratified_trim(media, cfg.max_media, protected=set(myth_by_key))
    scored = era_percentiles(
        works,
        year_of=lambda m: m.year,
        score_of=lambda m: raw_score(m.vote_count, m.vote_average),
        tie_break_of=lambda m: (m.vote_count, int(m.media_type), m.tmdb_id),
        min_cohort_size=cfg.min_cohort_size,
    )
    p_d = {m.key: p for m, p in scored}

    cards: list[Card] = []
    for m in works:
        myth = myth_by_key.get(m.key)
        cards.append(Card(
            tmdb_id=m.tmdb_id,
            media_type=m.media_type,
            title=m.title,
            release_year=m.year,
            image_path=m.poster_path,
            rarity_id=int(Rarity.MYTHIC if myth else rarity_for_percentile(p_d[m.key])),
            notoriety_score=round(p_d[m.key], 3),
            vote_average=round(m.vote_average, 3),
            vote_count=m.vote_count,
            mythic_title=myth.mythic_title if myth else None,
            mythic_description=myth.mythic_description if myth else None,
        ))
    cards += _person_cards(works, p_d, cfg)
    return cards


def _person_cards(works: list[Media], p_d: dict, cfg: PipelineConfig) -> list[Card]:
    identity: dict[int, Credit] = {}
    per_person: dict[int, dict[tuple, float]] = defaultdict(dict)  # dédoublonné par (personne, œuvre)
    for m in works:
        for c in m.credits:
            identity.setdefault(c.person_id, c)
            per_person[c.person_id][m.key] = p_d[m.key]

    careers = [
        (pid, career_score(by_work.values()))
        for pid, by_work in per_person.items()
        if len(by_work) >= cfg.min_person_works
    ]
    careers.sort(key=lambda t: (t[1], t[0]), reverse=True)
    careers = careers[: cfg.max_persons]
    if not careers:
        return []

    # Une moyenne pondérée de percentiles se concentre vers 50 : appliquer les seuils de
    # rareté dessus tel quel ne produirait presque aucun Légendaire. On re-classe donc
    # S_career en percentile au sein des personnes.
    percentiles = percentile_ranks(careers, lambda t: (t[1], t[0]))
    cards = []
    for (pid, _), p in zip(careers, percentiles):
        c = identity[pid]
        cards.append(Card(
            tmdb_id=pid,
            media_type=MediaType.PERSON,
            title=c.name,
            release_year=None,
            image_path=c.profile_path,
            rarity_id=int(rarity_for_percentile(p)),
            notoriety_score=round(p, 3),
            vote_average=None,
            vote_count=None,
        ))
    return cards


def run(cfg: PipelineConfig) -> list[Card]:
    from .config import PROJECT_ROOT

    client = TmdbClient(resolve_tmdb_credential(PROJECT_ROOT), cfg)
    mythics = load_mythics(cfg.mythics_path, client.search_id, cfg.skip_unresolved_mythics)
    media = collect_media(cfg, client, mythics)
    log.info("%d œuvres éligibles après filtres", len(media))
    cards = build_cards(media, mythics, cfg)
    log.info("%d cartes générées", len(cards))
    return cards
