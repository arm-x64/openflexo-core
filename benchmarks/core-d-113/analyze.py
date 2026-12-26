"""Python 3.10+. Fit log(t) = a + b log(size) using the four medians."""
import csv
from math import log, log2
from pathlib import Path
from statistics import median, linear_regression, correlation
import sys

home = Path(__file__).resolve().parent
def read(file):
    with file.open() as stream:
        return list(csv.DictReader(stream))

ticket = read(home / 'ticket.csv')
sizes = [int(r['n']) for r in ticket]
lines = [int(r['lines']) for r in ticket]
historical = [float(r['seconds']) for r in ticket]
variants = ['base', 'p2pp', 'both']

def describe(label, seconds):
    x, y = list(map(log, sizes)), list(map(log, seconds))
    xl = list(map(log, lines))
    ratios = [b/a for a,b in zip(seconds,seconds[1:])]
    print(f'{label}   s =', *(f'{t:.6f}' for t in seconds))
    print('  T(2n)/T(n) =', *(f'{r:.4f}' for r in ratios),
          '  log2(r) =', *(f'{log2(r):.4f}' for r in ratios))
    print(f'  exponent(n) = {linear_regression(x,y).slope:.5f}  R2(log) = {correlation(x,y)**2:.6f}'
          f'  exponent(lines) = {linear_regression(xl,y).slope:.5f}')

def load(folder):
    nf, nw, nr = map(int,(folder/'plan.txt').read_text().split())
    if min(nf,nw,nr) < 1 or not (folder/'check.txt').read_text().startswith('index vs scan + round trip OK'):
        raise ValueError('Missing preflight or invalid plan')
    hashes = {int(n): h for n,l,h in (s.split() for s in (home/'models.sha256').read_text().splitlines())}
    times = {}
    for v in variants:
        for f in range(nf):
            rows = read(folder/f'{v}-{f}.csv')
            if len(rows) != 4*(nw+nr):
                raise ValueError(f'Incomplete {v} fork {f}')
            for k,row in enumerate(rows):
                rnd,pos = divmod(k,4)
                i = (f+rnd+pos)%4
                n = sizes[i]
                wanted = [v,f,'warm' if rnd<nw else 'measure',rnd,pos,n,lines[i],hashes[n]]
                if list(row.values())[:-1] != list(map(str,wanted)) or int(row['ns']) <= 0:
                    raise ValueError(f'Invalid record {row}')
                if rnd >= nw:
                    times.setdefault((v,n),[]).append(int(row['ns'])/1e9)
    return times

def main():
    describe('ticket #177 (2026-12-22)', historical)
    if len(sys.argv) == 1: return
    folder = Path(sys.argv[1])
    times = load(folder)
    t = {v: [median(times[v,n]) for n in sizes] for v in variants}
    for v in variants: describe(v,t[v])
    with (folder/'summary.csv').open('w',newline='') as stream:
        out = csv.writer(stream)
        out.writerow(['n','lines','ticket_s'] + [v+'_'+m for v in variants for m in ['median_s','mad_s']]
                     + ['base_over_p2pp','p2pp_over_both','base_over_both'])
        for i,n in enumerate(sizes):
            row = [n,lines[i],historical[i]]
            for v in variants:
                m = t[v][i]
                row.extend([m,median(abs(x-m) for x in times[v,n])])
            a,b,c = (t[v][i] for v in variants)
            row.extend([a/b,b/c,a/c])
            out.writerow(row)
            print(f'n={n:3}  base/p2pp={a/b:.3f}  p2pp/both={b/c:.3f}  base/both={a/c:.3f}')

if __name__ == '__main__': main()
