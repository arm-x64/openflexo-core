#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="${1:-results}"
forks="${FORKS:-3}"
warm="${WARM:-2}"
reps="${REPS:-5}"
for n in "$warm" "$reps" "$forks"; do [[ $n =~ ^[1-9][0-9]*$ ]] || exit 2; done
mkdir "$out"
java="${JAVA_HOME:?Set JAVA_HOME to JDK 17}/bin/java"
flags=(-Xms1g -Xmx4g -XX:+UseG1GC -XX:ActiveProcessorCount=4 -Djava.awt.headless=true -Dp2pp.strict=true -Dfile.encoding=UTF-8)
main=org.openflexo.foundation.fml.parser.Benchmark177
{
  date -u
  uname -smr
  "$java" -version
  printf '%s\n' "${flags[*]}"
  cat versions.sh
} > "$out/environment.txt" 2>&1
echo "$forks $warm $reps" > "$out/plan.txt"
"$java" src/Models.java "$out/models" > "$out/models.sha256"
diff -u models.sha256 "$out/models.sha256"
python3 verify.py "$out"
run_one() {
  local variant=$1 cp=$2 fork=$3 check=$4 target=$5
  echo "Launching $variant JVM $fork"
  "$java" "${flags[@]}" -Dp2pp.checkFragmentIndex="$check" -cp "$(cat "classpaths/$cp.cp")" \
      "$main" "$variant" "$fork" "$warm" "$reps" "$target" > "$out/$variant-$fork.log" 2>&1 || {
    tail -40 "$out/$variant-$fork.log" >&2
    exit 1
  }
}
run_one check both 0 true "$out/check.txt"
variants=(base p2pp both)
for ((f=0; f<forks; f++)); do
  for ((j=0; j<3; j++)); do
    v=${variants[$(((f+j)%3))]}
    run_one "$v" "$v" "$f" false "$out/$v-$f.csv"
  done
done
python3 analyze.py "$out"
