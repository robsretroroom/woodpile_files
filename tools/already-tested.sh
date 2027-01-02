#!/usr/bin/env bash
# Says whether the full check has passed for this very code already, so a release need not test it a second time.
#
#   tools/already-tested.sh <owner/repo> <workflow file> <work branch>
#
# Prints "tested=yes" when one of the last runs of the workflow on the work branch passed, was no "[only …]" run, and nothing but docs/ differs between its commit and the one that is checked out.
# In every other case, also when GitHub doesn't answer, it prints "tested=no": then the full check runs as ever. Why stands in the log. It needs the whole history (actions/checkout with fetch-depth: 0),
# GH_TOKEN and the permission "actions: read". The same file in every app that tests before a release; it comes from tools/ of the kit's repo.
set -u
say() { echo "$1" >&2; }
runs=$(gh api "repos/$1/actions/workflows/$2/runs?branch=$3&status=success&per_page=10" --jq '.workflow_runs[].head_sha' 2> /dev/null) || { say "GitHub does not answer"; echo "tested=no"; exit 0; }
for sha in $runs; do
  git cat-file -e "$sha^{commit}" 2> /dev/null || continue
  message=$(git log -1 --format=%B "$sha") || continue
  case "$message" in *"[only "*) continue;; esac
  # git's own answer: 0 nothing differs, 1 something does, anything else is a fault
  if git diff --quiet "$sha" HEAD -- . ':(exclude,top)docs'; then say "The full check of ${sha:0:7} has passed, and since then only docs/ changed"; echo "tested=yes"; exit 0; fi
done
say "No full check of this code has passed yet"
echo "tested=no"
