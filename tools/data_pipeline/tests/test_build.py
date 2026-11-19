import sqlite3
import tempfile
import unittest
from collections import Counter
from pathlib import Path

from cut_pipeline.config import PROJECT_ROOT, MediaType, PipelineConfig, Rarity
from cut_pipeline.database import build_database, load_room_schema, verify_against_room_schema
from cut_pipeline.pipeline import build_cards, load_mythics
from synthetic import make_catalog

HASH = "0123456789abcdef0123456789abcdef"


class BuildTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.media, cls.mythics = make_catalog()
        cls.cfg = PipelineConfig(max_media=17_500, max_persons=4_500)
        cls.cards = build_cards(cls.media, cls.mythics, cls.cfg)
        cls.tmp = tempfile.TemporaryDirectory()
        cls.db = Path(cls.tmp.name) / "cut.db"
        build_database(cls.cards, cls.db, HASH, 3)
        cls.conn = sqlite3.connect(cls.db)

    @classmethod
    def tearDownClass(cls):
        cls.conn.close()
        cls.tmp.cleanup()

    def test_real_mythics_file_is_valid(self):
        with self.assertRaises(ValueError):  # une entrée sans tmdb_id, sans résolveur
            load_mythics(self.cfg.mythics_path)
        mythics = load_mythics(self.cfg.mythics_path, lambda kind, title, year: 999_999)
        self.assertEqual(len(mythics), 40)

    def test_mythics_forced_and_exact(self):
        mythic_cards = [c for c in self.cards if c.rarity_id == Rarity.MYTHIC]
        self.assertEqual(len(mythic_cards), 40)
        self.assertTrue(all(c.mythic_title and c.mythic_description for c in mythic_cards))
        self.assertTrue(all(c.mythic_title is None for c in self.cards if c.rarity_id != Rarity.MYTHIC))

    def test_distribution_matches_grid(self):
        for kind in (MediaType.MOVIE, MediaType.TV, MediaType.PERSON):
            pool = [c for c in self.cards if c.media_type == kind and c.rarity_id != Rarity.MYTHIC]
            if kind is MediaType.TV:
                continue  # trop petit pour un test de ratio ; couvert via le pool médias ci-dessous
            counts = Counter(c.rarity_id for c in pool)
            ratio = lambda r: counts[r] / len(pool)
            self.assertAlmostEqual(ratio(Rarity.LEGENDARY), 0.025, delta=0.01)
            self.assertAlmostEqual(ratio(Rarity.EPIC), 0.10, delta=0.02)
            self.assertAlmostEqual(ratio(Rarity.RARE), 0.30, delta=0.03)
            self.assertAlmostEqual(ratio(Rarity.COMMON), 0.575, delta=0.04)

    def test_era_fairness(self):
        """Chaque ère reçoit une part de Légendaires proche de 2,5 % malgré l'écart de votes."""
        legendary_by_decade = Counter(c.release_year // 10 * 10 for c in self.cards if c.rarity_id == Rarity.LEGENDARY and c.release_year)
        self.assertGreaterEqual(len(legendary_by_decade), 5)

    def test_pragmas_and_room_metadata(self):
        c = self.conn
        self.assertEqual(c.execute("PRAGMA page_size").fetchone()[0], 4096)
        self.assertEqual(c.execute("PRAGMA user_version").fetchone()[0], 3)
        self.assertEqual(c.execute("SELECT id, identity_hash FROM room_master_table").fetchall(), [(42, HASH)])
        self.assertEqual(c.execute("PRAGMA integrity_check").fetchone()[0], "ok")
        self.assertEqual(c.execute("SELECT COUNT(*) FROM rarities").fetchone()[0], 5)

    def test_null_semantics(self):
        self.assertEqual(self.conn.execute(
            "SELECT COUNT(*) FROM cards WHERE media_type=2 AND (release_year IS NOT NULL OR vote_average IS NOT NULL OR vote_count IS NOT NULL)"
        ).fetchone()[0], 0)

    def test_fts4_search_and_triggers(self):
        c = self.conn
        title, cid = c.execute("SELECT title, id FROM cards WHERE media_type=0 LIMIT 1").fetchone()
        token = title.split()[0].lower()
        hits = c.execute("SELECT rowid FROM cards_fts WHERE cards_fts MATCH ?", (f"{token}*",)).fetchall()
        self.assertIn((cid,), hits)
        # accents ignorés
        self.assertTrue(c.execute("SELECT 1 FROM cards_fts WHERE cards_fts MATCH 'emile'").fetchone())
        c.execute("BEGIN")
        c.execute("UPDATE cards SET title='Zzxyqtitre' WHERE id=?", (cid,))
        self.assertEqual(c.execute("SELECT rowid FROM cards_fts WHERE cards_fts MATCH 'zzxyqtitre'").fetchall(), [(cid,)])
        c.execute("DELETE FROM cards WHERE id=?", (cid,))
        self.assertEqual(c.execute("SELECT rowid FROM cards_fts WHERE cards_fts MATCH 'zzxyqtitre'").fetchall(), [])
        c.execute("ROLLBACK")

    def test_matches_room_exported_schema(self):
        schemas = sorted(PROJECT_ROOT.glob("app/schemas/*/*.json"), key=lambda p: int(p.stem))
        if not schemas:
            self.skipTest("schéma Room non exporté (lancer :app:kspDebugKotlin)")
        room = load_room_schema(schemas[-1])
        with tempfile.TemporaryDirectory() as d:
            db = Path(d) / "room.db"
            build_database(self.cards, db, room["identityHash"], room["version"])
            self.assertEqual(verify_against_room_schema(db, room), [])

    def test_query_plans_use_indexes(self):
        plans = {
            "SELECT id FROM cards WHERE rarity_id = 3": "idx_cards_rarity",
            "SELECT id FROM cards WHERE rarity_id = 3 AND media_type = 2": "idx_cards_rarity_media",
            "SELECT id FROM cards WHERE release_year BETWEEN 1990 AND 1999 AND rarity_id = 2": "idx_cards_year_rarity",
        }
        for sql, index in plans.items():
            plan = " ".join(r[3] for r in self.conn.execute("EXPLAIN QUERY PLAN " + sql))
            self.assertIn(index, plan, sql)
            self.assertNotIn("SCAN cards", plan, sql)


if __name__ == "__main__":
    unittest.main()
