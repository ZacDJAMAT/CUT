import sqlite3
import tempfile
import unittest
from pathlib import Path

from apply_card_stats import apply
from cut_pipeline.config import PipelineConfig
from cut_pipeline.database import build_database
from cut_pipeline.pipeline import build_cards
from synthetic import make_catalog

OLD_HASH = "0123456789abcdef0123456789abcdef"
NEW_HASH = "fedcba9876543210fedcba9876543210"
COLUMNS = ["cost", "atk", "pv", "actor_bonus", "director_bonus", "atk_share", "stats_version"]


def room_schema(version: int) -> dict:
    """Schéma Room minimal : seulement ce que apply() et la vérification lisent."""
    return {"version": version, "identityHash": NEW_HASH, "entities": []}


class ApplyCardStatsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        media, mythics = make_catalog()
        cls.cards = build_cards(media, mythics, PipelineConfig(max_media=17_500, max_persons=4_500))
        cls.tmp = tempfile.TemporaryDirectory()

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def fresh_db(self, name: str) -> Path:
        db = Path(self.tmp.name) / name
        build_database(self.cards, db, OLD_HASH, 1)
        return db

    def write_csv(self, db: Path, ids: list[int]) -> Path:
        path = db.with_suffix(".csv")
        lines = ["id,cost,atk,pv,actor_bonus,director_bonus,atk_share,stats_version"]
        for i in ids:
            lines.append(f"{i},2,5,11,,,0.5000,1" if i % 2 else f"{i},3,,,6,8,,1")
        path.write_text("\n".join(lines) + "\n", encoding="utf-8")
        return path

    def test_fresh_database_has_null_stats_and_apply_fills_listed_ids_only(self):
        db = self.fresh_db("a.db")
        conn = sqlite3.connect(db)
        ids = [r[0] for r in conn.execute("SELECT id FROM cards WHERE rarity_id < 5 ORDER BY id LIMIT 10")]
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM cards WHERE cost IS NOT NULL").fetchone()[0], 0)
        conn.close()

        n = apply(db, self.write_csv(db, ids), room_schema(2))

        self.assertEqual(n, 10)
        conn = sqlite3.connect(db)
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM cards WHERE cost IS NOT NULL").fetchone()[0], 10)
        film = conn.execute("SELECT cost, atk, pv, actor_bonus, director_bonus, atk_share, stats_version FROM cards WHERE id = ?", (ids[0],)).fetchone()
        person = conn.execute("SELECT cost, atk, pv, actor_bonus, director_bonus, atk_share, stats_version FROM cards WHERE id = ?", (ids[1],)).fetchone()
        self.assertEqual(film, (2, 5, 11, None, None, 0.5, 1))
        self.assertEqual(person, (3, None, None, 6, 8, None, 1))
        self.assertEqual(conn.execute("PRAGMA user_version").fetchone()[0], 2)
        self.assertEqual(conn.execute("SELECT identity_hash FROM room_master_table WHERE id = 42").fetchone()[0], NEW_HASH)
        conn.close()

    def test_apply_adds_missing_columns_to_a_version_1_database_and_is_idempotent(self):
        db = self.fresh_db("b.db")
        conn = sqlite3.connect(db, isolation_level=None)
        for name in COLUMNS:  # simule la base livrée avant la version 2
            conn.execute(f"ALTER TABLE cards DROP COLUMN {name}")
        conn.close()
        ids = [1, 2, 3, 4]
        csv_path = self.write_csv(db, ids)
        apply(db, csv_path, room_schema(2))
        apply(db, csv_path, room_schema(2))
        conn = sqlite3.connect(db)
        self.assertEqual({r[1] for r in conn.execute("PRAGMA table_info(cards)")} >= set(COLUMNS), True)
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM cards WHERE cost IS NOT NULL").fetchone()[0], 4)
        conn.close()

    def test_reapply_clears_stats_of_cards_missing_from_the_new_csv(self):
        db = self.fresh_db("c.db")
        apply(db, self.write_csv(db, [1, 2, 3]), room_schema(2))
        apply(db, self.write_csv(db, [1]), room_schema(2))
        conn = sqlite3.connect(db)
        self.assertEqual(conn.execute("SELECT COUNT(*) FROM cards WHERE cost IS NOT NULL").fetchone()[0], 1)
        conn.close()


if __name__ == "__main__":
    unittest.main()
