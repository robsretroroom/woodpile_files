#!/usr/bin/env bash
# check.sh [branch]: waits for the newest check on GitHub, says what ran, failed and changed, and gets the pictures into build/pics.
set -uo pipefail
cd "$(dirname "$0")/.."; R=repos/robsretroroom/woodpile_files; B="${1:-firelight-kit}"; H=$(git rev-parse HEAD); T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
run() { gh api "$R/actions/runs?branch=$B&head_sha=$H&per_page=1" --jq ".workflow_runs[0].$1 // empty"; }
for _ in $(seq 60); do [ "$(run status)" = completed ] && break; sleep 10; done
ID=$(run id); [ -n "$ID" ] || { echo "no check of ${H::7} on $B"; exit 1; }
echo "${H::7} on $B: $(run status) $(run conclusion)"
gh api "$R/actions/runs/$ID/jobs" --jq '.jobs[]|"\(.id) \(.conclusion) \(.name)"' | while read -r J C N; do
  echo "== $N: $C"; [ "$C" = skipped ] && continue; gh api "$R/actions/jobs/$J/logs" > "$T/$N.log" 2> /dev/null
  grep -hE '##\[(notice|error)\]|FIRECHANGE|FIRELIGHT PICTURES| FAILED$' -A3 "$T/$N.log" | grep -vE 'FIREPIC|FIREDIFF|^--$' | grep -E '##\[(notice|error)|FIRE|FAILED|Error|Exception' | cut -c30-260 | sort -u
done
[ -s "$T/pictures.log" ] && rm -rf build/pics && python3 tools/firelight-pictures.py decode "$T/pictures.log" build/pics woodpile && echo "$(ls build/pics | wc -l) pictures in build/pics"
[ "$(run conclusion)" = success ]
