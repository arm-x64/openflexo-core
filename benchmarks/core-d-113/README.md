# CORE-D-113 · Temps de parsing FML

Voir [les résultats de la série pilote](RESULTATS.md) et les CSV dans pilot/. Pour recalculer directement les statistiques fournies, lancer `python3 analyze.py pilot`.

Le [ticket 177 du 22 décembre 2026](https://github.com/openflexo-team/openflexo-core/issues/177)
publie quatre temps arrondis sur Apple silicon, JDK 17 et JVM chaude. Il donne la forme des modèles sans publier le générateur. Le corpus de cette expérience est donc une reconstruction déterministe. Seuls les ratios entre variantes rejouées sur la même machine mesurent ici les gains.

## Rejouer

Prévoir Bash, curl, unzip, Python 3.10+, un JDK 17 complet, 4 Gio de tas disponibles pour la JVM et un accès aux dépôts Gradle et Openflexo. Depuis le répertoire extrait, définir JAVA_HOME pour le JDK 17. Les scripts écrivent dans des répertoires locaux et ne publient rien.

```bash
export PATH="$JAVA_HOME/bin:$PATH"
java -version
python3 analyze.py
bash fetch.sh
bash build.sh base p2pp both
FORKS=1 WARM=1 REPS=3 bash run.sh essai
python3 analyze.py essai
# Campagne plus longue, 3 JVM par variante, 2 tours de chauffe puis 5 tours retenus
bash run.sh campagne
```

Utiliser un dossier de résultats neuf à chaque fois. Une seule récupération et une seule compilation des trois variantes suffisent. Pour examiner les entrées seules, exécuter `java src/Models.java exemples`. Chaque fichier .fml a des fins de ligne LF et une empreinte de référence dans models.sha256 (colonnes n, lignes, SHA-256).

## Révisions et commandes Gradle

| Variante | Core | P2PP | Effet observé |
|---|---|---|---|
| base | C0 | P0 | Parcours historique |
| p2pp | C0 | P1 | Parcours réécrit, sans activation de l’index |
| both | C1 | P1 | Index temporaire activé dans Core |

Les SHA complets sont dans versions.sh. P0 et P1 sont la base et la tête de [P2PP 28](https://github.com/openflexo-team/p2pp/pull/28). C0 et C1 sont celles de [Core 3](https://github.com/arm-x64/openflexo-core/pull/3). Chaque PR est à un commit de sa base. C1 avec P0 ne compile pas car la méthode withMappedFragmentIndex manque. La base du ticket n'est pas identifiée par un SHA dans son texte.

Le script build.sh lance l’équivalent de ces commandes avec les wrappers 9.8.2, en incluant les sources de test du banc via benchmark.init.gradle. Voici la version explicite pour les trois compilations après fetch.sh.

```bash
source versions.sh
for v in base p2pp both; do
  case "$v" in
    base) c=$C0; p=$P0 ;;
    p2pp) c=$C0; p=$P1 ;;
    both) c=$C1; p=$P1 ;;
  esac
  core="$PWD/work/openflexo-core-$c"
  pp="$PWD/work/p2pp-$p"
  bash "$core/gradlew" -p "$core" --include-build "$pp" \
    --no-configuration-cache --max-workers=3 -I "$PWD/benchmark.init.gradle" \
    -PbenchDir="$PWD" -Pp2ppDir="$pp" -PbenchCp="$PWD/classpaths/$v.cp" \
    :fml-parser:benchmarkClasspath
done
```

La tâche dépend de testClasses et du classpath de test. L’étape Java se déroule hors de Gradle. verify.py vérifie la provenance et la présence de la méthode d’indexation dans le bytecode, l’unicité des deux classes cibles et les empreintes des bibliothèques externes entre variantes. Des dépendances SNAPSHOT et un plugin SableCC à version dynamique peuvent évoluer. Conserver les caches Gradle et les fichiers .jars (listes d'empreintes) pour comparer les exécutions. Pour une répétition hors ligne après amorçage des caches, ajouter --offline à Gradle ou réutiliser les classpaths existants sur place.

## Protocole

- Le corpus contient 9 lignes communes et 46 lignes par concept, dont 9 propriétés entières et 5 méthodes de 4 instructions chacune. Les identifiants de concept ont une largeur fixe. Les sources sont identiques d’une variante à l’autre.
- Une JVM indépendante avec `-Dp2pp.checkFragmentIndex=true` compare l’index aux recherches exhaustives à 25 concepts, puis réimprime et réanalyse le texte. Le fichier check.txt conserve l’empreinte de la sortie. Les temps proviennent d’autres processus avec cette option désactivée.
- Une JVM Java 17 par variante et par répétition de la campagne (fork), sans concurrence. Le service manager est celui de TestInlineBlockRoundTrip, commun aux deux commits. Une unité Seed est analysée hors mesure pour obtenir sa fabrique. Le résolveur conserve cette fabrique, le modèle n’ayant pas de déclaration use.
- Le chronomètre System.nanoTime encadre exclusivement `parser.parse(source, factory, RESOLVER, true)`, y compris l’initialisation de l’impression et la finalisation. Chaque analyse utilise un nouveau parseur. Après chaque appel, contrôle des noms, de l’ordre, des effectifs des concepts, propriétés et comportements. Les temps englobent les pauses GC éventuelles. Pas de System.gc().
- Chaque tour traite les quatre tailles. L’ordre est décalé à chaque tour et à chaque fork. L’ordre des variantes change aussi entre forks. Exécuter sur machine peu chargée, alimentation et réglages JVM constants. Les premiers tours sont consignés comme warm et exclus. Vérifier la stabilité dans les CSV, puis augmenter WARM si nécessaire.
- Les CSV bruts donnent les nanosecondes par appel. Le script rejette un plan incomplet ou des empreintes inattendues. Il calcule la médiane des mesures regroupées par taille et variante et la MAD brute, médiane des écarts absolus à cette médiane. Le fichier summary.csv exprime ces durées en secondes. Les trois rapports sont des rapports de médianes, supérieurs à 1 en cas d’accélération. Les logs JVM peuvent contenir des avertissements de découverte de ressources de test au démarrage, hors chronométrage.

## Interprétation

Sur les temps publiés 0,3 / 0,9 / 2,9 / 10,6 s, les facteurs successifs sont 3,00 / 3,22 / 3,66. Les pentes locales log₂(T(2n)/T(n)) valent 1,585 / 1,688 / 1,870. La régression linéaire non pondérée de ln(T) sur ln(n) donne un exposant de 1,71169 (R² en log de 0,99859). Sur le nombre de lignes, l’exposant est 1,71730. Les temps publiés étant arrondis, ces chiffres servent à reproduire le calcul.

Le parcours récursif peut visiter presque tout l’arbre à chaque requête de fragment. Si leur nombre et la taille de l’arbre croissent chacun comme n, ce travail peut devenir quadratique. P2PP 28 modifie aussi le parcours de secours, notamment la copie des contenus. Core 3 active la recherche par source et par ligne autour des deux préparations du pretty-print. Une TreeMap permet d’atteindre la première ligne en coût logarithmique, puis il reste les lignes parcourues et les tests exacts sur les candidats. L’index doit aussi être construit et mis à jour. Densité par ligne, étendue des fragments, hauteur de l’arbre et coût des autres phases comptent. Quatre tailles ne déterminent ni la classe asymptotique du parseur ni le temps de chaque phase.

## Vérifications complémentaires

```bash
python3 test_analysis.py
# Après la compilation, régressions de la PR Core avec contrôle des requêtes P2PP
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -Dp2pp.strict=true \
  -Dp2pp.checkFragmentIndex=true -cp "$(cat classpaths/both.cp)" \
  org.junit.runner.JUnitCore org.openflexo.foundation.fml.parser.TestInlineBlockRoundTrip
# Graphique facultatif après analyse, nécessite Matplotlib 3.6 ou ultérieur
python3 plot.py essai
```

Le contrôle JUnit utilise directement le classpath préparé par Gradle et renvoie un statut non nul si un test échoue. Pour exécuter les tests de chaque dépôt via Gradle, vérifier également les rapports XML, car le plugin peut ignorer les échecs de tests.

```bash
source versions.sh
pp="$PWD/work/p2pp-$P1"
core="$PWD/work/openflexo-core-$C1"
bash "$pp/gradlew" -p "$pp" :p2pp-test:test --tests '*TestMiniParser'
bash "$core/gradlew" -p "$core" --include-build "$pp" \
  :fml-parser:test --tests '*TestInlineBlockRoundTrip'
```

Pour isoler d’éventuelles pauses mémoire lors d'une campagne séparée, on peut activer les journaux GC avec `JDK_JAVA_OPTIONS='-Xlog:gc' bash run.sh diagnostic`. Conserver cette option identique entre variantes. Les traces restent dans les journaux locaux de chaque JVM.
