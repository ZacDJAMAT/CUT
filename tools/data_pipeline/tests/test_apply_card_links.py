import json
import sqlite3
import tempfile
import unittest
from collections import Counter
from pathlib import Path

from apply_card_links import ACTOR, DIRECTOR, apply, compute, role_of
from cut_pipeline.config import MediaType
from cut_pipeline.database import build_database
from cut_pipeline.models import Card

OLD_HASH = "0123456789abcdef0123456789abcdef"
NEW_HASH = "fedcba9876543210fedcba9876543210"


def room_schema(version: int) -> dict:
    return {"version": version, "identityHash": NEW_HASH, "entities": []}


def card(tmdb_id: int, kind: MediaType, title: str) -> Card:
    year = None if kind is MediaType.PERSON else 2000
    return Card(tmdb_id, kind, title, year, "/x.jpg", 1, 50.0, None if year is None else 6.5, None if year is None else 1000)


def cast(person: int, order: int, department: str | None = "Acting") -> dict:
    entry = {"id": person, "order": order}
    if department:
        entry["known_for_department"] = department
    return entry


def director(person: int, department: str | None = "Directing", job: str = "Director") -> dict:
    entry = {"id": person, "job": job}
    if department:
        entry["known_for_department"] = department
    return entry


WORKS = {
    # (type, tmdb_id) -> fichier de cache TMDB
    (MediaType.MOVIE, 1): {"belongs_to_collection": {"id": 10, "name": "Saga X"},
                           "credits": {"cast": [cast(100, 0), cast(500, 10), cast(999, 0)], "crew": [director(200), director(300, "Writing", job="Producer")]}},
    (MediaType.MOVIE, 2): {"belongs_to_collection": {"id": 10, "name": "Saga X"},
                           "credits": {"cast": [cast(100, 9), cast(400, 0, "Production")], "crew": [director(300, "Writing")]}},
    (MediaType.MOVIE, 3): {"belongs_to_collection": {"id": 11, "name": "Saga seule"},
                           "credits": {"cast": [cast(100, 10), cast(400, 1, "Production")], "crew": [director(300, "Writing")]}},
    (MediaType.MOVIE, 5): {"credits": {"cast": [cast(300, 0, "Writing")], "crew": []}},
    (MediaType.TV, 4): {"belongs_to_collection": {"id": 12, "name": "Ignorée"},
                        "created_by": [{"id": 200}], "credits": {"cast": [cast(500, 11)], "crew": []}},
}
PERSONS = {100: "Actrice", 200: "Réalisateur", 300: "Scénariste", 400: "Producteur", 500: "Figurant"}


class ApplyCardLinksTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.root = Path(cls.tmp.name)
        (cls.root / "media").mkdir()
        for (kind, tmdb_id), raw in WORKS.items():
            prefix = "movie" if kind is MediaType.MOVIE else "tv"
            (cls.root / "media" / f"{prefix}_{tmdb_id}.json").write_text(json.dumps(raw), encoding="utf-8")

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def fresh_db(self, name: str) -> Path:
        cards = [card(t, k, f"Film {t}") for (k, t) in WORKS] + [card(t, MediaType.PERSON, n) for t, n in PERSONS.items()]
        db = self.root / name
        build_database(cards, db, OLD_HASH, 3)
        return db

    @staticmethod
    def card_id(conn: sqlite3.Connection, kind: MediaType, tmdb_id: int) -> int:
        return conn.execute("SELECT id FROM cards WHERE media_type = ? AND tmdb_id = ?", (int(kind), tmdb_id)).fetchone()[0]

    def test_role_comes_from_the_tmdb_department_then_from_credits(self):
        self.assertEqual(role_of(Counter({"Directing": 3, "Acting": 1}), 0, 9), DIRECTOR)
        self.assertEqual(role_of(Counter({"Acting": 1}), 9, 0), ACTOR)
        self.assertEqual(role_of(Counter({"Writing": 4}), 2, 1), DIRECTOR)
        self.assertEqual(role_of(Counter({"Production": 4}), 1, 1), ACTOR)
        self.assertEqual(role_of(Counter(), 0, 0), ACTOR)

    def test_apply_writes_sagas_roles_and_links(self):
        db = self.fresh_db("a.db")
        apply(db, self.root, room_schema(4))
        conn = sqlite3.connect(db)
        film = lambda t: self.card_id(conn, MediaType.MOVIE, t)
        person = lambda t: self.card_id(conn, MediaType.PERSON, t)

        # Saga : au moins deux films de la base ; la collection d'un seul film et celle d'une série sont ignorées.
        sagas = dict(conn.execute("SELECT id, saga_name FROM cards WHERE saga_id IS NOT NULL").fetchall())
        self.assertEqual(sagas, {film(1): "Saga X", film(2): "Saga X"})

        roles = dict(conn.execute("SELECT tmdb_id, person_role FROM cards WHERE media_type = 2").fetchall())
        self.assertEqual(roles, {100: ACTOR, 200: DIRECTOR, 300: DIRECTOR, 400: ACTOR, 500: ACTOR})
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM cards WHERE media_type != 2 AND person_role IS NOT NULL").fetchone()[0], 0)

        links = set(conn.execute("SELECT person_card_id, work_card_id FROM card_links").fetchall())
        tv = self.card_id(conn, MediaType.TV, 4)
        self.assertEqual(links, {
            (person(100), film(1)), (person(100), film(2)),  # rôles d'ordre 0 et 9, mais pas 10
            (person(200), film(1)), (person(200), tv),  # réalisateur du film, créateur de la série
            (person(300), film(2)), (person(300), film(3)), (person(300), film(5)),  # réalisatrice de 2 et 3, rôle 0 dans 5
            (person(400), film(2)), (person(400), film(3)),
        })
        self.assertEqual(conn.execute("PRAGMA user_version").fetchone()[0], 4)
        self.assertEqual(conn.execute("SELECT identity_hash FROM room_master_table WHERE id = 42").fetchone()[0], NEW_HASH)
        conn.close()

    def test_apply_is_idempotent_and_replaces_previous_links(self):
        db = self.fresh_db("b.db")
        apply(db, self.root, room_schema(4))
        conn = sqlite3.connect(db, isolation_level=None)
        conn.execute("INSERT INTO card_links VALUES (1, 2)")  # lien périmé
        conn.execute("UPDATE cards SET saga_id = 99, saga_name = 'périmée' WHERE tmdb_id = 5 AND media_type = 0")
        conn.close()
        comp = apply(db, self.root, room_schema(4))
        conn = sqlite3.connect(db)
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM card_links").fetchone()[0], len(comp.links))
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM cards WHERE saga_id IS NOT NULL").fetchone()[0], 2)
        conn.close()

    def test_apply_adds_missing_columns_and_table_to_a_version_3_database(self):
        db = self.fresh_db("c.db")
        conn = sqlite3.connect(db, isolation_level=None)
        conn.execute("DROP TABLE card_links")
        for name in ("saga_id", "saga_name", "person_role"):  # simule la base livrée en version 3
            conn.execute(f"ALTER TABLE cards DROP COLUMN {name}")
        conn.close()
        apply(db, self.root, room_schema(4))
        conn = sqlite3.connect(db)
        self.assertTrue({"saga_id", "saga_name", "person_role"} <= {r[1] for r in conn.execute("PRAGMA table_info(cards)")})
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM card_links").fetchone()[0], 9)
        conn.close()

    def test_missing_cache_files_are_counted_not_fatal(self):
        db = self.fresh_db("d.db")
        empty = self.root / "empty"
        (empty / "media").mkdir(parents=True)
        conn = sqlite3.connect(db)
        comp = compute(conn, empty)
        conn.close()
        self.assertEqual(comp.missing_files, len(WORKS))
        self.assertEqual(comp.links, set())


if __name__ == "__main__":
    unittest.main()
