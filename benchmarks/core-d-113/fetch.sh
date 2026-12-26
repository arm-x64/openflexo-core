#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source versions.sh
mkdir -p work
cd work
fetch_source() {
  local name="$1" sha="$2" file="$1-$2.zip"
  [[ ! -e "$1-$2" ]] || { echo "Existing source directory $1-$2" >&2; exit 1; }
  curl -fsSL --retry 2 "https://codeload.github.com/arm-x64/$name/zip/$sha" -o "$file"
  python3 - "$file" "$sha" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    if z.comment.decode().strip() != sys.argv[2]:
        raise SystemExit('Unexpected archive revision')
PY
  unzip -q "$file"
}
fetch_source p2pp "$P0"
fetch_source p2pp "$P1"
fetch_source openflexo-core "$C0"
fetch_source openflexo-core "$C1"
