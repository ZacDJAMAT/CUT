"""Accès TMDB : exports quotidiens + API v3 (rate limit, retries, cache disque reprenable)."""
from __future__ import annotations

import datetime as dt
import gzip
import json
import logging
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from collections.abc import Iterable
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from .config import MAX_CAST_ORDER, MediaType, PipelineConfig
from .models import Credit, Media

log = logging.getLogger(__name__)

API_BASE = "https://api.themoviedb.org/3"
EXPORT_BASE = "https://files.tmdb.org/p/exports"
_EXPORT_NAMES = {MediaType.MOVIE: "movie_ids", MediaType.TV: "tv_series_ids", MediaType.PERSON: "person_ids"}
_PATH_SEGMENT = {MediaType.MOVIE: "movie", MediaType.TV: "tv"}


class _RateLimiter:
    def __init__(self, per_second: float) -> None:
        self._interval = 1.0 / per_second
        self._next = 0.0
        self._lock = threading.Lock()

    def wait(self) -> None:
        with self._lock:
            now = time.monotonic()
            slot = max(now, self._next)
            self._next = slot + self._interval
        if slot > now:
            time.sleep(slot - now)


# --- Exports quotidiens -------------------------------------------------------------------------

def download_export(kind: MediaType, dest_dir: Path, max_days_back: int = 5) -> Path:
    """Télécharge l'export le plus récent disponible (publié vers 08:00 UTC, retenu ~3 mois)."""
    dest_dir.mkdir(parents=True, exist_ok=True)
    today = dt.datetime.now(dt.timezone.utc).date()
    for back in range(max_days_back + 1):
        day = today - dt.timedelta(days=back)
        name = f"{_EXPORT_NAMES[kind]}_{day:%m_%d_%Y}.json.gz"
        target = dest_dir / name
        if target.exists():
            return target
        try:
            log.info("Téléchargement %s", name)
            urllib.request.urlretrieve(f"{EXPORT_BASE}/{name}", target.with_suffix(".part"))
            target.with_suffix(".part").rename(target)
            return target
        except urllib.error.HTTPError as e:
            if e.code not in (403, 404):
                raise
    raise RuntimeError(f"Aucun export {_EXPORT_NAMES[kind]} trouvé sur {max_days_back + 1} jours")


def top_candidate_ids(export_path: Path, limit: int) -> list[int]:
    """IDs hors contenu adulte, triés par popularité décroissante.

    L'export ne contient que id/titre/popularity/adult/video : pas de votes ni de poster.
    La popularité sert donc de présélection ; le filtre `vote_count`/`poster_path` s'applique
    après hydratation API.
    """
    rows: list[tuple[float, int]] = []
    with gzip.open(export_path, "rt", encoding="utf-8") as fh:
        for line in fh:
            rec = json.loads(line)
            if rec.get("adult") or rec.get("video"):
                continue
            rows.append((float(rec.get("popularity") or 0.0), int(rec["id"])))
    rows.sort(reverse=True)
    return [i for _, i in rows[:limit]]


# --- API v3 -------------------------------------------------------------------------------------

class TmdbClient:
    def __init__(self, credential: str, cfg: PipelineConfig) -> None:
        self._credential = credential
        self._cfg = cfg
        self._limiter = _RateLimiter(cfg.requests_per_second)
        self._cache_dir = cfg.cache_dir / "media"
        self._cache_dir.mkdir(parents=True, exist_ok=True)

    def _get(self, path: str, params: dict[str, str]) -> dict | None:
        headers = {"Accept": "application/json"}
        if self._credential.startswith("eyJ"):  # jeton "API Read Access" (v4)
            headers["Authorization"] = f"Bearer {self._credential}"
        else:
            params = {**params, "api_key": self._credential}
        url = f"{API_BASE}{path}?{urllib.parse.urlencode(params)}"
        for attempt in range(6):
            self._limiter.wait()
            try:
                with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=30) as resp:
                    return json.load(resp)
            except urllib.error.HTTPError as e:
                if e.code == 404:
                    return None
                if e.code == 401:
                    raise RuntimeError("Clé/jeton TMDB invalide (401)") from e
                retry_after = float(e.headers.get("Retry-After", 2 ** attempt)) if e.code == 429 else 2 ** attempt
                if e.code != 429 and e.code < 500:
                    raise
                log.warning("HTTP %s sur %s, nouvel essai dans %.0fs", e.code, path, retry_after)
                time.sleep(retry_after)
            except (urllib.error.URLError, TimeoutError):
                time.sleep(2 ** attempt)
        raise RuntimeError(f"Échec TMDB après retries : {path}")

    def fetch_media(self, kind: MediaType, tmdb_id: int) -> Media | None:
        """Détails + crédits en un seul appel. Retourne None si introuvable ; le filtre qualité est séparé."""
        cache_file = self._cache_dir / f"{kind.name.lower()}_{tmdb_id}.json"
        if cache_file.exists():
            raw = json.loads(cache_file.read_text("utf-8"))
        else:
            raw = self._get(
                f"/{_PATH_SEGMENT[kind]}/{tmdb_id}",
                {"language": self._cfg.language, "append_to_response": "credits"},
            )
            cache_file.write_text(json.dumps(raw), "utf-8")  # `null` mis en cache pour les 404
        return _parse_media(kind, raw) if raw else None

    def search_id(self, kind: MediaType, title: str, year: int) -> int | None:
        """ID TMDB si exactement un résultat a le même titre (casse ignorée) et la même année."""
        year_param = "primary_release_year" if kind is MediaType.MOVIE else "first_air_date_year"
        data = self._get(f"/search/{_PATH_SEGMENT[kind]}", {"query": title, year_param: str(year), "language": self._cfg.language})
        wanted = title.casefold()
        hits = [
            r["id"] for r in (data or {}).get("results", [])
            if wanted in {str(r.get(k, "")).casefold() for k in ("title", "original_title", "name", "original_name")}
            and str(r.get("release_date") or r.get("first_air_date") or "").startswith(str(year))
        ]
        return hits[0] if len(hits) == 1 else None

    def fetch_many(self, kind: MediaType, ids: Iterable[int]) -> list[Media]:
        ids = list(ids)
        out: list[Media] = []
        with ThreadPoolExecutor(max_workers=self._cfg.workers) as pool:
            for n, media in enumerate(pool.map(lambda i: self.fetch_media(kind, i), ids), 1):
                if media is not None:
                    out.append(media)
                if n % 1000 == 0:
                    log.info("%s : %d/%d hydratés (%d conservés)", kind.name, n, len(ids), len(out))
        return out


def _parse_media(kind: MediaType, raw: dict) -> Media | None:
    date = raw.get("release_date") if kind is MediaType.MOVIE else raw.get("first_air_date")
    if not date or not raw.get("poster_path") or raw.get("adult"):
        return None
    title = (raw.get("title") if kind is MediaType.MOVIE else raw.get("name")) or ""
    title = title or raw.get("original_title") or raw.get("original_name") or ""
    if not title:
        return None

    credits: list[Credit] = []
    cr = raw.get("credits") or {}
    for c in cr.get("cast", []):
        if c.get("order", 999) <= MAX_CAST_ORDER:
            credits.append(c_to_credit(c))
    if kind is MediaType.MOVIE:
        credits += [c_to_credit(c) for c in cr.get("crew", []) if c.get("job") == "Director"]
    else:  # pas de réalisateur global côté séries : on retient les créateurs
        credits += [c_to_credit(c) for c in raw.get("created_by", [])]
    return Media(
        tmdb_id=int(raw["id"]),
        media_type=kind,
        title=title,
        year=int(date[:4]),
        poster_path=raw["poster_path"],
        vote_average=float(raw.get("vote_average") or 0.0),
        vote_count=int(raw.get("vote_count") or 0),
        credits=[c for c in credits if c is not None],
    )


def c_to_credit(c: dict) -> Credit | None:
    if not c.get("profile_path") or not c.get("name"):
        return None
    return Credit(person_id=int(c["id"]), name=c["name"], profile_path=c["profile_path"])
