import json
import unittest
from pathlib import Path


class OriginalDrillsTest(unittest.TestCase):
    def setUp(self) -> None:
        data_path = Path(__file__).with_name("original_drills.json")
        self.spec = json.loads(data_path.read_text(encoding="utf-8"))

    def test_covers_all_units_1_to_19_with_two_patterns_each(self) -> None:
        drills = self.spec["drills"]
        self.assertEqual(len(drills), 38)
        counts: dict[int, int] = {}
        ids: set[str] = set()
        for d in drills:
            self.assertNotIn(d["id"], ids)
            ids.add(d["id"])
            u = d["unit_number"]
            counts[u] = counts.get(u, 0) + 1
            self.assertTrue(d["title"].strip())
            self.assertTrue(d["grammar_focus"].strip())
            self.assertTrue(d["model"].strip())
            self.assertEqual(len(d["items"]), 3, f"{d['id']} should have 3 drill items")
            for item in d["items"]:
                self.assertTrue(item["cue"].strip())
                self.assertTrue(item["answer"].strip())
        for u in range(1, 20):
            self.assertEqual(counts.get(u), 2, f"Unit {u} should have 2 original drills")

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


if __name__ == "__main__":
    unittest.main()
