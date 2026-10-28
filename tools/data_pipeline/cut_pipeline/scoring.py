"""Fonctions mathématiques pures : scores d'œuvres, percentiles par ère, score de carrière."""
from __future__ import annotations

import math
from collections import defaultdict
from collections.abc import Callable, Iterable, Sequence
from typing import TypeVar

from .config import CAREER_WEIGHTS, RARITY_THRESHOLDS, Rarity

T = TypeVar("T")


def raw_score(vote_count: int, vote_average: float) -> float:
    """S_raw = log10(votes + 1) * note^1.5.

    Stable pour votes >= 150 : le log borne le facteur volume à ~[2.2, 4.5] sur toute
    l'étendue TMDB (150 → 2M votes), la note (0-10) domine donc le classement intra-ère.
    """
    return math.log10(vote_count + 1) * max(vote_average, 0.0) ** 1.5


def decade_of(year: int) -> int:
    return year // 10 * 10


def cohort_map(decade_counts: dict[int, int], min_size: int) -> dict[int, int]:
    """Associe chaque décennie à une cohorte ; les décennies trop peu peuplées sont fusionnées.

    Un percentile sur 3 films (années 1890) n'a pas de sens statistique : on cumule les
    décennies consécutives depuis la plus ancienne jusqu'à atteindre `min_size` œuvres.
    Le reliquat final est absorbé par la cohorte précédente. La clé de cohorte est la
    première décennie du groupe.
    """
    groups: list[list[int]] = []
    current: list[int] = []
    size = 0
    for decade in sorted(decade_counts):
        current.append(decade)
        size += decade_counts[decade]
        if size >= min_size:
            groups.append(current)
            current, size = [], 0
    if current:
        if groups:
            groups[-1].extend(current)
        else:
            groups.append(current)
    return {decade: group[0] for group in groups for decade in group}


def percentile_ranks(items: Sequence[T], sort_key: Callable[[T], tuple]) -> list[float]:
    """P = (rang - 1) / (N - 1) * 100, rang 1 = plus petit score. Ex æquo départagés par `sort_key`.

    Retourne les percentiles alignés sur l'ordre de `items`. N = 1 → 50 (pas de division par 0).
    """
    n = len(items)
    if n == 1:
        return [50.0]
    order = sorted(range(n), key=lambda i: sort_key(items[i]))
    result = [0.0] * n
    for rank0, idx in enumerate(order):
        result[idx] = rank0 / (n - 1) * 100.0
    return result


def era_percentiles(
    works: Iterable[T],
    year_of: Callable[[T], int],
    score_of: Callable[[T], float],
    tie_break_of: Callable[[T], tuple],
    min_cohort_size: int,
) -> list[tuple[T, float]]:
    """P_D de chaque œuvre au sein de sa cohorte de décennie."""
    works = list(works)
    counts: dict[int, int] = defaultdict(int)
    for w in works:
        counts[decade_of(year_of(w))] += 1
    mapping = cohort_map(counts, min_cohort_size)

    cohorts: dict[int, list[T]] = defaultdict(list)
    for w in works:
        cohorts[mapping[decade_of(year_of(w))]].append(w)

    out: list[tuple[T, float]] = []
    for members in cohorts.values():
        ps = percentile_ranks(members, lambda w: (score_of(w), *tie_break_of(w)))
        out.extend(zip(members, ps))
    return out


def career_score(work_percentiles: Iterable[float]) -> float:
    """S_career : top 5 des P_D pondéré [.35,.25,.20,.12,.08].

    Moins de 5 œuvres : on garde les k premiers poids renormalisés à somme 1, ce qui
    équivaut à une moyenne pondérée sans pénaliser les carrières courtes.
    """
    top = sorted(work_percentiles, reverse=True)[: len(CAREER_WEIGHTS)]
    if not top:
        raise ValueError("career_score requires at least one work")
    weights = CAREER_WEIGHTS[: len(top)]
    return sum(w * p for w, p in zip(weights, top)) / sum(weights)


def rarity_for_percentile(p: float) -> Rarity:
    for threshold, rarity in RARITY_THRESHOLDS:
        if p >= threshold:
            return rarity
    return Rarity.COMMON
