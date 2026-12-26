# CORE-D-113 · FML parser scaling

[Long run and pilot comparison](COMPARISON.md) · [Raw long run](long/) · [Raw pilot](pilot/) · [French instructions](README.fr.md)

To recompute the results with Python 3.10+ from this directory, run

```bash
python3 -m unittest test_analysis test_compare
python3 analyze.py pilot
python3 analyze.py long
python3 compare.py pilot long comparison
```

To repeat the experiment, set JAVA_HOME to a JDK 17 installation. Use Bash, curl, unzip and Python 3.10+. The build needs network access to Gradle and Openflexo. Keep the machine idle.

```bash
export PATH="$JAVA_HOME/bin:$PATH"
bash fetch.sh
bash build.sh base p2pp both
FORKS=3 WARM=2 REPS=5 bash run.sh replication
python3 compare.py pilot replication comparison-new
```

See [versions.sh](versions.sh) for pinned revisions. The Gradle wrappers use composite builds. Snapshot dependencies can change, so the comparison checks runtime jar hashes as well as model hashes and JVM settings. The pilot used FORKS=1 WARM=1 REPS=3. Each fork handles all four sizes in rotating order. The JVM checks the returned model after each parse. A separate process checks index versus traversal and round-trip output at 25 concepts. Startup logs and local classpaths are excluded.
