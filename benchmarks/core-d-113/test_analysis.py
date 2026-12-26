"""Small deterministic tests. All artificial records stay in temporary folders."""
import csv
import tempfile
import unittest
from contextlib import redirect_stdout
from io import StringIO
from pathlib import Path
from unittest.mock import patch
import analyze

class TestAnalysis(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.folder = Path(temp.name)
        (self.folder/'plan.txt').write_text('1 1 3')
        (self.folder/'check.txt').write_text('index vs scan + round trip OK')
        hashes = [l.split()[-1] for l in (analyze.home/'models.sha256').read_text().splitlines()]
        for v, power in zip(analyze.variants,[2,2,1]):
            with (self.folder/(v+'-0.csv')).open('w',newline='') as stream:
                writer = csv.writer(stream)
                writer.writerow('variant,fork,phase,round,position,n,lines,sha256,ns'.split(','))
                for rnd in range(4):
                    for pos in range(4):
                        i = (rnd+pos) % 4
                        n = analyze.sizes[i]
                        t = [900,1,2,3][rnd]*n**power
                        writer.writerow([v,0,'measure' if rnd else 'warm',rnd,pos,n,
                                         analyze.lines[i],hashes[i],t*10**9])

    def test_scaling(self):
        result = StringIO()
        with patch('sys.argv',['analyze.py',str(self.folder)]), redirect_stdout(result):
            analyze.main()
        self.assertIn('exponent(n) = 1.71169',result.getvalue())
        self.assertIn('exponent(n) = 2.00000',result.getvalue())
        self.assertIn('exponent(n) = 1.00000',result.getvalue())
        for row in analyze.read(self.folder/'summary.csv'):
            n = int(row['n'])
            self.assertEqual(float(row['base_over_both']),n)
            self.assertEqual(float(row['both_median_s']),2*n)
            self.assertEqual(float(row['both_mad_s']),n)

    def test_missing(self):
        (self.folder/'base-0.csv').write_text('')
        with self.assertRaises(ValueError):
            analyze.load(self.folder)

    def test_wrong_input(self):
        f = self.folder/'both-0.csv'
        f.write_text(f.read_text().replace(',1159,',',1160,'))
        with self.assertRaises(ValueError):
            analyze.load(self.folder)

if __name__ == '__main__':
    unittest.main()
