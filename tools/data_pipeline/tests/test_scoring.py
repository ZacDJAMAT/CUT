import math
import unittest

from cut_pipeline.config import Rarity
from cut_pipeline.scoring import (
    career_score, cohort_map, era_percentiles, percentile_ranks, rarity_for_percentile, raw_score,
)


class ScoringTest(unittest.TestCase):
    def test_raw_score(self):
        self.assertAlmostEqual(raw_score(999, 8.0), 3.0 * 8.0 ** 1.5)
        self.assertEqual(raw_score(500, 0.0), 0.0)

    def test_percentiles_are_uniform_0_100(self):
        ps = percentile_ranks([5, 1, 9, 3, 7], lambda x: (x,))
        self.assertEqual(ps, [50.0, 0.0, 100.0, 25.0, 75.0])

    def test_percentile_single_item(self):
        self.assertEqual(percentile_ranks([1], lambda x: (x,)), [50.0])

    def test_ties_get_distinct_deterministic_ranks(self):
        ps = percentile_ranks([("a", 1), ("b", 1), ("c", 1)], lambda x: (x[1], x[0]))
        self.assertEqual(ps, [0.0, 50.0, 100.0])

    def test_era_percentile_is_per_cohort(self):
        works = [(1980, 1.0), (1980, 2.0), (2020, 100.0), (2020, 200.0)]
        got = dict(((y, s), p) for (y, s), p in era_percentiles(works, lambda w: w[0], lambda w: w[1], lambda w: (), 1))
        self.assertEqual(got[(1980, 2.0)], 100.0)
        self.assertEqual(got[(2020, 100.0)], 0.0)

    def test_cohort_merge(self):
        counts = {1890: 3, 1900: 10, 1910: 60, 1920: 200, 1930: 20}
        self.assertEqual(cohort_map(counts, 50), {1890: 1890, 1900: 1890, 1910: 1890, 1920: 1920, 1930: 1920})

    def test_career_full(self):
        self.assertAlmostEqual(career_score([10, 100, 50, 80, 60, 5]), 0.35 * 100 + 0.25 * 80 + 0.20 * 60 + 0.12 * 50 + 0.08 * 10)

    def test_career_redistribution(self):
        self.assertAlmostEqual(career_score([90]), 90.0)
        self.assertAlmostEqual(career_score([50, 90]), (0.35 * 90 + 0.25 * 50) / 0.60)
        # un homme à 3 crédits identiques ne perd rien face à un homme à 5
        self.assertAlmostEqual(career_score([70, 70, 70]), 70.0)
        self.assertAlmostEqual(career_score([70] * 5), 70.0)

    def test_rarity_boundaries(self):
        cases = {97.5: Rarity.LEGENDARY, 97.4999: Rarity.EPIC, 87.5: Rarity.EPIC, 87.4999: Rarity.RARE,
                 57.5: Rarity.RARE, 57.4999: Rarity.COMMON, 0: Rarity.COMMON, 100: Rarity.LEGENDARY}
        for p, expected in cases.items():
            self.assertEqual(rarity_for_percentile(p), expected, p)


if __name__ == "__main__":
    unittest.main()
