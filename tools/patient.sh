#!/usr/bin/env bash
# patient.sh <command>: runs it, and once more after a pause when a server of libraries said "too many requests". Nothing else is
# repeated: a failed test or a mistake in the code fails at once.
set -o pipefail
for i in 1 2 3 4; do
  "$@" 2>&1 | tee /tmp/patient.log; e=${PIPESTATUS[0]}
  [ "$e" = 0 ] && exit 0
  grep -qE "status code (429|5[0-9][0-9]) from server|Connection reset|Read timed out" /tmp/patient.log || exit "$e"
  echo "::warning::A server of libraries was busy: waiting, then once more ($i)"; sleep $((i * 40))
done
exit "$e"
