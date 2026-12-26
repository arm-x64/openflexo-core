"""Integrity checks using the archived pilot. No parser invocation."""
from pathlib import Path
from tempfile import TemporaryDirectory
import shutil
import unittest

from compare import compare, home

class ComparisonTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.original = home/'pilot'
        self.copy = self.root/'copy'
        shutil.copytree(self.original, self.copy, ignore=shutil.ignore_patterns('*.log','*.png'))

    def compare_runs(self):
        return compare(self.original,self.copy,self.root/'result')

    def test_control(self):
        table,times,forks,scaling = self.compare_runs()
        self.assertEqual(len(table), 4)
        self.assertEqual(len(times), 24)
        self.assertEqual(len(forks), 24)
        for r in table:
            self.assertEqual(r['speedup_change_pct'],0)
        self.assertAlmostEqual(table[-1]['long_base_over_both'],21.91318225)
        self.assertAlmostEqual(scaling[-1]['beta'],1.20238,places=5)

    def test_invalid_corpus(self):
        (self.copy/'models'/'25.fml').write_text('invalid')
        with self.assertRaises(ValueError):
            self.compare_runs()

    def test_different_libs(self):
        (self.copy/'base.jars').write_text('changed')
        with self.assertRaises(ValueError):
            self.compare_runs()

    def test_different_jvm(self):
        (self.copy/'environment.txt').write_text('changed')
        with self.assertRaises(ValueError):
            self.compare_runs()

if __name__ == '__main__':
    unittest.main()
