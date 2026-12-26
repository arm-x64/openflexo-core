"""Cross-check two runs and compare medians, within-run speedups and fork sensitivity."""
import argparse
import csv
from hashlib import sha256
from math import log, log2
from pathlib import Path
from statistics import median, linear_regression, correlation

from analyze import home, historical, sizes, lines, load, read, variants


def write_csv(path, records):
    with path.open('w', newline='', encoding='utf-8') as fp:
        out = csv.DictWriter(fp, fieldnames=records[0].keys(), lineterminator='\n')
        out.writeheader()
        out.writerows(records)


def validate(a, b):
    for name in ['models.sha256', 'check.txt'] + [v + '.jars' for v in variants]:
        if (a/name).read_bytes() != (b/name).read_bytes():
            raise ValueError(f'Runs differ in {name}')
    def environment(path):
        return (path/'environment.txt').read_text().splitlines()[1:]
    if environment(a) != environment(b):
        raise ValueError('Different runtime, JVM arguments or revisions')
    expected = (home/'models.sha256').read_text().splitlines()
    for folder in (a, b):
        if (folder/'models.sha256').read_text().splitlines() != expected:
            raise ValueError('Unrecognized corpus')
        for line in expected:
            n, count, h = line.split()
            data = (folder/'models'/(n + '.fml')).read_bytes()
            if len(data.splitlines()) != int(count) or sha256(data).hexdigest() != h:
                raise ValueError(f'Corpus mismatch in {folder}, n={n}')
        if not (folder/'check.txt').read_text().strip().endswith(expected[0].split()[2]):
            raise ValueError('Round-trip output differs from input')


def fit(series, name, fork, values):
    x = list(map(log, sizes))
    y = list(map(log, values))
    r = dict(series=series, variant=name, fork=fork,
             beta=linear_regression(x,y).slope, r2_log=correlation(x,y)**2)
    for left,right,t0,t1 in zip(sizes,sizes[1:],values,values[1:]):
        r[f'ratio_{left}_{right}'] = t1/t0
        r[f'beta_{left}_{right}'] = log2(t1/t0)
    return r


def compare(pilot, campaign, target):
    validate(pilot, campaign)
    fits = [fit('issue', 'reported', 'unknown', historical)]
    by_fork, times, summary = [], [], []
    pooled = {}
    for tag, folder in [('pilot',pilot), ('long',campaign)]:
        raw = load(folder)
        nf, nw, nr = map(int,(folder/'plan.txt').read_text().split())
        for v in variants:
            for f in range(nf):
                rows = read(folder/f'{v}-{f}.csv')
                data = [r for r in rows if r['phase']=='measure']
                values = []
                for n in sizes:
                    s = [int(r['ns'])/1e9 for r in data if int(r['n'])==n]
                    if len(s)!=nr:
                        raise ValueError(f'Unexpected sample size for {folder}/{v}-{f}, n={n}')
                    values.append(median(s))
                    by_fork.append(dict(series=tag, variant=v, fork=f, n=n, count=nr,
                                        median_s=median(s), min_s=min(s), max_s=max(s)))
                fits.append(fit(tag,v,f,values))
            values = []
            for n in sizes:
                samples = raw[v,n]
                m = median(samples)
                values.append(m)
                pooled[tag,v,n] = m
                ms = [r['median_s'] for r in by_fork if
                      (r['series'],r['variant'],r['n'])==(tag,v,n)]
                times.append(dict(series=tag,variant=v,n=n,count=nf*nr,median_s=m,
                                  mad_s=median(abs(t-m) for t in samples),
                                  min_s=min(samples),max_s=max(samples),
                                  min_fork_median_s=min(ms),max_fork_median_s=max(ms)))
            fits.append(fit(tag,v,'pooled',values))
    for n,l in zip(sizes,lines):
        r = dict(n=n, lines=l)
        for v in variants:
            a,b = (pooled[k,v,n] for k in ['pilot','long'])
            r[v+'_pilot_s'],r[v+'_long_s'] = a,b
            r[v+'_change_pct'] = 100*(b/a-1)
        for k in ('pilot','long'):
            base,control,fixed = (pooled[k,v,n] for v in variants)
            r[k+'_base_over_both'] = base/fixed
            r[k+'_p2pp_over_both'] = control/fixed
            r[k+'_base_over_p2pp'] = base/control
        r['speedup_change_pct'] = 100*(r['long_base_over_both']/r['pilot_base_over_both']-1)
        summary.append(r)
    target.mkdir(parents=True,exist_ok=True)
    for name,rows in [('comparison',summary),('timings',times),('forks',by_fork),('scaling',fits)]:
        write_csv(target/(name+'.csv'),rows)
    return summary, times, by_fork, fits


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('pilot',type=Path)
    parser.add_argument('campaign',type=Path)
    parser.add_argument('target',type=Path)
    args = parser.parse_args()
    result = compare(args.pilot,args.campaign,args.target)
    for row in result[0]:
        print(f"{row['n']:3} concepts    {row['pilot_base_over_both']:.2f}x -> "
              f"{row['long_base_over_both']:.2f}x    "
              f"patched median change {row['both_change_pct']:+.1f}%")
