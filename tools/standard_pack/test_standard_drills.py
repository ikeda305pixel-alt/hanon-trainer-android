import json
import unittest
from pathlib import Path


VALID_TAGS = {
    "CLAUSE_VALENCY",
    "AUX_INVERSION",
    "WH_MOVEMENT",
    "PASSIVE_VOICE",
    "IMPERATIVE_TAG_Q",
    "PRESENT_PAST",
    "PROGRESSIVE",
    "PERFECT_CONT",
    "PERFECT_RESULT_EXP",
    "INF_NOMINAL",
    "INF_VS_GERUND",
    "INF_ADJECTIVAL",
    "INF_ADVERBIAL",
    "PARTICIPLE_MOD",
    "PARTICIPLE_CLAUSE",
    "LINKING_REDUCTION",
}


class StandardDrillsTest(unittest.TestCase):
    def setUp(self) -> None:
        self.source_path = Path(__file__).with_name("standard_drills.json")
        self.spec = json.loads(self.source_path.read_text(encoding="utf-8"))

    def test_covers_units_20_to_36_with_two_patterns_each(self) -> None:
        drills = self.spec["drills"]
        self.assertEqual(len(drills), 34)
        counts: dict[int, int] = {}
        ids: set[str] = set()
        for d in drills:
            self.assertNotIn(d["id"], ids)
            ids.add(d["id"])
            u = d["unit_number"]
            counts[u] = counts.get(u, 0) + 1
            expected_tier = 3 if u <= 30 else 4
            self.assertEqual(d["grammar_tier"], expected_tier, f"{d['id']} tier mismatch")
            self.assertTrue(d["title"].strip())
            self.assertTrue(d["grammar_focus"].strip())
            self.assertTrue(d["model"].strip())
            self.assertTrue(d["model_ja"].strip())
            self.assertTrue(d["tags"], f"{d['id']} missing tags")
            for tag in d["tags"]:
                self.assertIn(tag, VALID_TAGS, f"{d['id']} invalid tag {tag}")
            self.assertEqual(len(d["items"]), 3, f"{d['id']} should have 3 drill items")
            for item in d["items"]:
                self.assertTrue(item["cue"].strip())
                self.assertTrue(item["cue_ja"].strip())
                self.assertTrue(item["answer"].strip())
                self.assertTrue(item["answer_ja"].strip())
        for u in range(20, 37):
            self.assertEqual(counts.get(u), 2, f"Unit {u} should have 2 standard drills")

    def test_has_four_uk_au_speakers(self) -> None:
        speakers = self.spec["speakers"]
        self.assertEqual(len(speakers), 4)
        ids = {s["id"] for s in speakers}
        self.assertEqual(ids, {"uk_female", "uk_male", "au_female", "au_male"})
        voices = {s["voice"] for s in speakers}
        self.assertEqual(
            voices,
            {"en-GB-SoniaNeural", "en-GB-RyanNeural", "en-AU-NatashaNeural", "en-AU-WilliamNeural"},
        )

    def test_assets_copy_matches_source(self) -> None:
        assets_path = (
            self.source_path.parents[2] / "app" / "src" / "main" / "assets" / "standard_drills_rich.json"
        )
        self.assertTrue(assets_path.exists(), f"Missing assets copy: {assets_path}")
        self.assertEqual(
            self.source_path.read_text(encoding="utf-8"),
            assets_path.read_text(encoding="utf-8"),
        )


if __name__ == "__main__":
    unittest.main()
