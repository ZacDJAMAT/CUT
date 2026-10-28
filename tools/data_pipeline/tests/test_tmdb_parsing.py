import gzip
import json
import tempfile
import unittest
from pathlib import Path

from cut_pipeline.config import MediaType
from cut_pipeline.tmdb import _parse_media, top_candidate_ids

MOVIE = {
    "id": 603, "title": "Matrix", "release_date": "1999-03-30", "poster_path": "/m.jpg",
    "vote_average": 8.2, "vote_count": 25000, "adult": False,
    "credits": {
        "cast": [{"id": 6384, "name": "Keanu Reeves", "profile_path": "/k.jpg", "order": 0},
                 {"id": 1, "name": "Figurant", "profile_path": "/f.jpg", "order": 11},
                 {"id": 2, "name": "Sans photo", "profile_path": None, "order": 1}],
        "crew": [{"id": 9, "name": "Lana W.", "profile_path": "/l.jpg", "job": "Director"},
                 {"id": 10, "name": "Monteur", "profile_path": "/e.jpg", "job": "Editor"}],
    },
}


class TmdbParsingTest(unittest.TestCase):
    def test_movie_credits_filtering(self):
        m = _parse_media(MediaType.MOVIE, MOVIE)
        self.assertEqual((m.year, m.vote_count), (1999, 25000))
        self.assertEqual({c.person_id for c in m.credits}, {6384, 9})

    def test_tv_uses_creators(self):
        raw = {"id": 1, "name": "Série", "first_air_date": "2010-01-01", "poster_path": "/s.jpg",
               "vote_average": 7.0, "vote_count": 200, "created_by": [{"id": 5, "name": "Créateur", "profile_path": "/c.jpg"}]}
        self.assertEqual([c.person_id for c in _parse_media(MediaType.TV, raw).credits], [5])

    def test_rejects_missing_poster_date_or_adult(self):
        for patch in ({"poster_path": None}, {"release_date": ""}, {"adult": True}):
            self.assertIsNone(_parse_media(MediaType.MOVIE, {**MOVIE, **patch}))

    def test_export_candidates_sorted_and_filtered(self):
        rows = [{"id": 1, "popularity": 5.0}, {"id": 2, "popularity": 50.0}, {"id": 3, "popularity": 99.0, "adult": True},
                {"id": 4, "popularity": 9.0, "video": True}, {"id": 5, "popularity": 20.0}]
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "movie_ids.json.gz"
            path.write_bytes(gzip.compress("\n".join(map(json.dumps, rows)).encode()))
            self.assertEqual(top_candidate_ids(path, 2), [2, 5])


if __name__ == "__main__":
    unittest.main()
