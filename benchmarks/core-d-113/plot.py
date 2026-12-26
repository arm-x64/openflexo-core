"""Optional chart. Run python3 plot.py pilot after analyze.py."""
import sys
from pathlib import Path
from statistics import median, linear_regression
from math import log
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.ticker import FuncFormatter, FixedLocator, NullLocator
from analyze import sizes, variants, historical, load

folder = Path(sys.argv[1])
samples = load(folder)
medians = {v: [median(samples[v,n]) for n in sizes] for v in variants}
fig, (time, gain) = plt.subplots(1,2,figsize=(11.8,5.75),gridspec_kw={'width_ratios':[1.48,1]})
fig.subplots_adjust(left=.075,right=.965,top=.75,bottom=.22,wspace=.28)
ink, grey, ochre, blue, teal = '#132e42','#566878','#b8541d','#4065ae','#00746a'
def fr(t, d=2):
    return f'{t:.{d}f}'.replace('.',',')
fig.text(.04,.925,'Temps de parsing des modèles FML',weight='bold',size=19,color=ink)
nf,nw,nr = map(int,(folder/'plan.txt').read_text().split())
fig.text(.04,.86,f'CORE-D-113   /   Java 17   /   {nf} JVM par variante   /   {nr} mesures par taille et par JVM après chauffe',color=grey,size=11)
for ax in (time,gain):
    ax.set_xscale('log',base=2)
    ax.set_xlim(21,253)
    ax.set_xticks(sizes, labels=sizes)
    ax.set_xlabel('Nombre de concepts',labelpad=9,color=grey)
    ax.tick_params(length=0,pad=7,colors=grey)
    ax.grid(axis='y',color='#dce6eb',linewidth=.8)
    ax.set_axisbelow(True)
    for spine in ax.spines.values(): spine.set_visible(False)
time.set_title('Durée médiane en secondes · échelles log',loc='left',fontsize=12,color=ink,pad=13)
time.set_yscale('log',base=2)
time.yaxis.set_minor_locator(NullLocator())
time.yaxis.set_major_formatter(FuncFormatter(lambda x,p: f'{x:g}'.replace('.',',')))
for v,label,color,marker in [('base','Base',ochre,'o'), ('p2pp','P2PP seul',blue,'s'), ('both','Deux PR',teal,'D')]:
    vals = medians[v]
    b = linear_regression(list(map(log,sizes)),list(map(log,vals))).slope
    for n in sizes:
        time.scatter([n]*len(samples[v,n]),samples[v,n],color=color,alpha=.34,s=16)
    time.plot(sizes,vals,marker=marker,lw=2.2,ms=6,color=color,label=f'{label}  ·  β = {fr(b)}')
time.legend(loc='upper left',fontsize=9,frameon=False,labelcolor='linecolor')
gain.set_title('Accélération avec les deux PR',loc='left',fontsize=12,color=ink,pad=13)
ratios = [a/b for a,b in zip(medians['base'],medians['both'])]
gain.set_ylim(0,1.22*max(1,max(ratios)))
gain.axhline(1,color=grey,linewidth=1,linestyle='--')
gain.plot(sizes,ratios,marker='o',ms=7,lw=2.2,color=teal)
for n,g in zip(sizes,ratios):
    gain.annotate(fr(g,1)+'×',(n,g),xytext=(-12 if n==100 else 0,12),textcoords='offset points',ha='center',color=teal,weight='bold')
gain.yaxis.set_major_formatter(FuncFormatter(lambda x,p: f'{x:g}×'.replace('.',',')))
fig.text(.04,.072,'β est la pente ajustée de ln(temps) sur ln(concepts). Les points pâles représentent les appels individuels.',size=9.5,color=grey)
fig.text(.04,.03,'Le gain compare les médianes locales sur le même corpus reconstruit. Les temps historiques du ticket sont exclus du calcul.',size=9.5,color=grey)
fig.savefig(folder/'scaling.png',dpi=180)
