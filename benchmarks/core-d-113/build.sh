#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source versions.sh
src="${SRC:-$PWD/work}"
mkdir -p classpaths
for v in "${@:-}"; do
  case "$v" in
    base) core=$C0; pp=$P0 ;;
    p2pp) core=$C0; pp=$P1 ;;
    both) core=$C1; pp=$P1 ;;
    *) echo "Usage: bash build.sh base p2pp both" >&2; exit 2 ;;
  esac
  c="$src/openflexo-core-$core"
  p="$src/p2pp-$pp"
  g=("${GRADLE:-$c/gradlew}")
  if [[ ! -x "${g[0]}" && -z "${GRADLE:-}" ]]; then g=(bash "$c/gradlew"); fi
  "${g[@]}" -p "$c" --include-build "$p" --max-workers=3 --no-configuration-cache \
    -I "$PWD/benchmark.init.gradle" -PbenchDir="$PWD" -Pp2ppDir="$p" \
    -PbenchCp="$PWD/classpaths/$v.cp" :fml-parser:benchmarkClasspath
done
