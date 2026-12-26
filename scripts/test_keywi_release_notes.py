import tempfile
import unittest
from pathlib import Path

import keywi_release_notes as notes


class ReleaseNotesTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git("init", "-b", "main")
        self.git("config", "user.email", "test@example.invalid")
        self.git("config", "user.name", "Release notes test")
        self.commit("Initial app", "app/src/main/initial")
        self.git("tag", "keywi-build-1")

    def git(self, *args):
        return notes.git(self.root, *args)

    def commit(self, title, path, body=None):
        target = self.root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(title + "\n", encoding="utf-8")
        self.git("add", path)
        args = ["commit", "-m", title]
        if body:
            args += ["-m", body]
        self.git(*args)
        return self.git("rev-parse", "HEAD")

    def test_dev_diverged_from_latest_main_release(self):
        self.git("checkout", "-b", "Dev")
        self.commit("Add Tool Deck (#12)", "app/src/main/tool")
        self.git("checkout", "main")
        self.commit("Main-only improvement", "app/src/main/main_only")
        self.git("tag", "keywi-build-9")
        self.git("checkout", "Dev")
        head = self.commit("Fix keyboard [overlap] <script> & color", "app/src/main/fix")
        self.commit("ci: Cache runtime", "app/src/main/ci")
        self.commit("Polish docs", "README.md")
        self.commit("Internal refactor", "app/src/main/refactor", "Release-note: Keep the chosen layout when switching tools.")
        output = notes.render(self.root, "dev")
        self.assertIn("keywi-build-9", output)
        self.assertIn("Add Tool Deck", output)
        self.assertIn(r"Fix keyboard \[overlap\] \<script\> &amp; color", output)
        self.assertIn("Keep the chosen layout", output)
        self.assertNotIn("Main-only", output)
        self.assertNotIn("Cache runtime", output)
        self.assertNotIn("Polish docs", output)
        self.assertNotIn("Internal refactor", output)
        self.assertNotIn("Initial app", output)
        self.assertLess(output.index("Keep the chosen layout"), output.index("Fix keyboard"))
        self.assertEqual(output, notes.render(self.root, "dev"))
        self.assertIn("Source history is unavailable", notes.render(self.root, "dev", head))

    def test_main_promotion_includes_feature_commits_and_prior_tag_on_rebuild(self):
        self.git("checkout", "-b", "Dev")
        self.commit("Add saved colors", "app/src/main/colors")
        self.commit("Cleanup", "app/src/main/cleanup", "Release-note: skip")
        self.git("checkout", "main")
        self.git("merge", "--no-ff", "Dev", "-m", "Merge Dev")
        head = self.git("rev-parse", "HEAD")
        self.git("tag", "keywi-build-2")
        output = notes.render(self.root, "main", head)
        self.assertIn("keywi-build-1", output)
        self.assertIn("Add saved colors", output)
        self.assertNotIn("Cleanup", output)
        self.assertNotIn("Merge Dev", output)
        self.assertNotIn("keywi-build-2", output)

    def test_missing_tag_or_git_and_reverted_change(self):
        self.git("tag", "-d", "keywi-build-1")
        sha = self.commit("Add experimental feature", "app/src/main/exp")
        self.git("revert", "--no-edit", sha)
        output = notes.render(self.root, "dev")
        self.assertIn("No prior Keywi release tag", output)
        self.assertNotIn("Add experimental feature", output)
        self.assertIn("Source history is unavailable", notes.render(self.root / "nonexistent", "dev"))

    def test_ignore_tags_not_in_release_ancestry_for_main(self):
        self.git("checkout", "-b", "experiment")
        self.commit("Experiment", "app/src/main/exp")
        self.git("tag", "keywi-build-100")
        self.git("checkout", "main")
        self.commit("Fix latest", "app/src/main/fix")
        self.assertIn("keywi-build-1", notes.render(self.root, "main"))
        self.assertNotIn("keywi-build-100", notes.render(self.root, "main"))

    def test_curated_duplicate_notes_and_markup(self):
        self.commit("First", "app/src/main/a", "Release-note: Add improved [switcher].\nRelease-note: Keep settings.")
        self.commit("Second", "app/src/main/b", "Release-note: Add improved [switcher].")
        output = notes.render(self.root, "dev")
        self.assertEqual(1, output.count(r"Add improved \[switcher\]."))
        self.assertIn("Keep settings.", output)


if __name__ == "__main__":
    unittest.main()
