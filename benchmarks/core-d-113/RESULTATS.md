# CORE-D-113 · Série pilote du 26 décembre 2026

À 200 concepts, les deux PR ensemble abaissent la médiane de 67,99 à 3,10 s sur la machine de test. Le gain local est de **21,9×**. La comparaison entre P2PP seul et les deux PR donne **18,3×** pour l’activation de l’index par Core sur cette taille. P2PP seul ne procure pas un gain systématique.

Le graphique peut être régénéré avec `python3 plot.py pilot`.

## Temps en secondes

| Concepts | Lignes | Ticket du 22/12 | Base locale | P2PP seul | Deux PR | Base / deux PR |
|---:|---:|---:|---:|---:|---:|---:|
| 25 | 1 159 | 0,3 | 0,487 | 0,502 | 0,255 | 1,91× |
| 50 | 2 309 | 0,9 | 1,670 | 1,350 | 0,583 | 2,87× |
| 100 | 4 609 | 2,9 | 6,855 | 8,601 | 1,352 | 5,07× |
| 200 | 9 209 | 10,6 | 67,987 | 56,652 | 3,103 | 21,91× |

La colonne historique est fournie pour situer les résultats. Le [ticket 177](https://github.com/openflexo-team/openflexo-core/issues/177) utilise Apple silicon et ne précise ni le texte exact ni les révisions. Le test de duplication mentionné par la [PR Core](https://github.com/arm-x64/openflexo-core/pull/3) correspond à une autre charge. Aucun de ces chronos n'entre dans les gains calculés.

## Croissance observée

| Série | 25 → 50 | 50 → 100 | 100 → 200 | Exposant β sur n | R² en log |
|---|---:|---:|---:|---:|---:|
| Ticket | 3,00× | 3,22× | 3,66× | 1,712 | 0,9986 |
| Base locale | 3,43× | 4,10× | 9,92× | 2,341 | 0,9773 |
| P2PP seul | 2,69× | 6,37× | 6,59× | 2,313 | 0,9821 |
| Deux PR | 2,28× | 2,32× | 2,30× | 1,202 | 1,0000 (arrondi) |

La régression ajuste T(n) ≈ a n^β sur les quatre tailles. Avec les deux PR, les trois pentes locales sont 1,19, 1,21 et 1,20. Doubler le nombre de concepts coûte environ 2,3 fois plus sur cet intervalle. La base locale est très sensible au dernier point. Sur 25 à 100 seulement, sa pente est proche de 1,91. La rupture au-delà de 100 explique une partie du très grand gain à 200. Sans profilage, on ne peut pas attribuer cette rupture à une cause précise. Ces observations n’établissent ni une complexité linéaire ni une borne asymptotique.

## Portée de la mesure

- Linux x86_64 virtualisé, AMD EPYC 9V74, Temurin 17.0.21.1+2, Gradle 9.8.2, SableCC via plugin 1.4.0, tas de 1 à 4 Gio, G1, 4 processeurs annoncés à la JVM. Le parseur a été généré pour les deux révisions. Les tables parser.dat ont la même empreinte.
- Une JVM par variante, ordre base puis P2PP puis deux PR. Un tour de chauffe écarté et trois tours conservés, soit 12 appels de chauffe et 36 mesures. La version longue à trois JVM par variante reste à exécuter. Cette série ne quantifie pas l’effet d’ordre ou la variabilité inter-JVM.
- À 200, les trois observations vont de 59,41 à 74,40 s pour la base, de 48,25 à 63,67 s pour P2PP seul et de 2,42 à 3,43 s avec les deux PR. La MAD vaut respectivement 6,41 s, 7,02 s et 0,33 s. À 100, les deux PR donnent 0,98 à 1,79 s. Les petits écarts entre base et P2PP seul sont donc à interpréter avec prudence.
- La comparaison index/parcours et la réanalyse à 25 concepts ont réussi. L’empreinte du texte réimprimé correspond à celle du fichier source. Les deux tests JUnit de TestInlineBlockRoundTrip ont réussi avec le contrôle actif. Les avertissements de découverte des ressources de test précèdent le chronométrage. La suite intégrale des dépôts n’a pas été relancée.
- Les données brutes, les modèles et les empreintes des dépendances sont dans pilot/. Les journaux de démarrage et les chemins locaux des classpaths sont exclus de la distribution. Recalculer les chiffres sans Gradle avec `python3 analyze.py pilot` et le graphique avec `python3 plot.py pilot`. Le protocole et les commandes de compilation sont dans README.md.
