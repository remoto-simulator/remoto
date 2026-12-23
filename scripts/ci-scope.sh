#!/bin/sh
# Which parts of the tests a run of the CI needs (.github/workflows/ci.yml, job scope):
#
#   sh scripts/ci-scope.sh <base>   # what the files changed from <base> to HEAD can affect (to
#                                   # another commit, given as a second argument, to try the rules)
#   sh scripts/ci-scope.sh          # everything, those that Windows runs only then included
#   sh scripts/ci-scope.sh unknown  # any commit that is not an ancestor of HEAD: the parts of a push
#
# Writes linux= and windows=, the parts of scripts/ci-tests.sh as JSON lists, and python=. On a push,
# <base> is the last commit of the branch whose CI was green, and not the commit before the push: a
# run cancelled by the next push, or a red one, leaves its files to be tested by the next run.
#
# A file that no rule names needs every part, so a new folder is tested until someone says otherwise.
# resto always runs: its tests read the documentation, the site and the manual.
set -eu

core=true
editor=true
python=true
everything=false

if [ $# -eq 0 ]; then
  everything=true
elif git merge-base --is-ancestor "$1" "${2:-HEAD}" 2>/dev/null; then
  core=false
  editor=false
  python=false
  # --no-renames: a file that leaves remoto-core counts there too, and not only where it went
  files=$(git diff --name-only --no-renames "$1" "${2:-HEAD}")
  while IFS= read -r file; do
    case "$file" in
      '') continue ;;
      # text: the site, the manual, the files of the root, and the scripts that build pages
      docs/*|scripts/docs-pdf/*|scripts/docs-pdf.py|scripts/*.mjs) continue ;;
      .github/pull_request_template.md|.github/ISSUE_TEMPLATE/*) continue ;;
      */*) ;;
      *.md|CITATION.cff|LICENSE|ref.bib) continue ;;
    esac
    python=true
    case "$file" in
      python/tests/data/*) core=true ;; # TractTrainsCsvTest reads them
      python/src/pyremoto/output_names.json) core=true ;; # and PublicScenariosTest this one
      python/*|datasets/*|remoto-cli/*) ;;
      remoto-web/*|remoto-storage/*) editor=true ;;
      *) core=true; editor=true ;;
    esac
  done <<EOF
$files
EOF
fi

linux='"resto"'
windows=
if [ "$editor" = true ]; then linux="\"editor\",$linux"; fi
if [ "$core" = true ]; then
  windows='"core-1","core-2","core-3"'
  linux="$windows,$linux"
fi
if [ "$everything" = true ]; then windows="$windows,\"editor\",\"resto\""; fi

echo "linux=[$linux]"
echo "windows=[$windows]"
echo "python=$python"
