#!/usr/bin/env bash
# The files that go with the release of a tag on GitHub, written in a folder (issues #192 and #182).
#
#   scripts/release-files.sh vX.Y.Z <folder>
#
#   remoto-web-X.Y.Z.jar     the file that the CI of the tag sent to the server
#   remoto-cli-X.Y.Z.jar     the runner, the same file that is inside the package of pyremoto
#   pyremoto-*.whl           the package of pyremoto, the one that goes to PyPI
#   THIRD-PARTY-X.Y.Z.zip    the libraries inside the two programs, their licences, and the source code of JFreeChart
#   SHA256SUMS.txt           the hash of each one
#
# Waits for the two workflows of the tag (ci.yml and pyremoto.yml), and takes the files from them. GitHub keeps the
# first for three days and the second for seven. After that, build the missing files from a clean copy of the tag and
# put them in the folder with the names above: a file that is already there is not looked for.
#
# scripts/deploy.sh calls it for a release with a DOI. Needs gh, curl, Python 3, and the local Maven repository of a
# machine that built the web program at the tag (scripts/third-party.py).
set -euo pipefail

die() { echo "release-files: $*" >&2; exit 1; }
[ $# -eq 2 ] && [[ $1 =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "usage: scripts/release-files.sh vX.Y.Z <folder>"
TAG=$1
VERSION=${1#v}
mkdir -p "$2"
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$2"
# the one of a Windows without Python is a stub that opens the store, so it has to run
for PYTHON in python3 python; do "$PYTHON" -c "" 2>/dev/null && break; done
"$PYTHON" -c "" 2>/dev/null || die "Python 3 is not on the PATH"
for tool in gh curl unzip sha256sum; do command -v "$tool" >/dev/null || die "$tool is not on the PATH"; done

# fetch <workflow> <artifact> <folder>: the artifact of the run that the push of the tag started, once it ends
fetch() {
  local run i
  for i in 1 2 3 4 5 6 7 8 9 10; do  # GitHub may take a while to list the run of a tag just pushed
    run=$(gh run list --workflow "$1" --branch "$TAG" --event push --limit 1 --json databaseId --jq '.[0].databaseId // empty')
    [ -z "$run" ] || break
    sleep 20
  done
  [ -n "$run" ] || die "$1 has no run for $TAG"
  echo "release-files: waiting for $1 on $TAG (run $run)" >&2
  until [ "$(gh run view "$run" --json status --jq .status)" = completed ]; do sleep 30; done
  gh run download "$run" --name "$2" --dir "$3" \
    || die "$1 has no artifact $2 for $TAG: the run failed, or the artifact expired (see the top of this script)"
}

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
if [ ! -f "remoto-web-$VERSION.jar" ]; then
  fetch ci.yml remoto-web-jar "$tmp/web"
  mv "$tmp/web/remoto-web-$VERSION.jar" .
fi
if [ ! -f "remoto-cli-$VERSION.jar" ] || ! ls pyremoto-*.whl >/dev/null 2>&1; then
  fetch pyremoto.yml pyremoto "$tmp/pyremoto"
  mv "$tmp/pyremoto/remoto-cli.jar" "remoto-cli-$VERSION.jar"
  mv "$tmp"/pyremoto/dist/pyremoto-*.whl .
fi

# JFreeChart is under the LGPL: whoever receives it receives the source code of that version too
chart=$(unzip -Z1 "remoto-web-$VERSION.jar" | sed -n 's|^BOOT-INF/lib/jfreechart-\(.*\)\.jar$|\1|p')
[ -n "$chart" ] || die "no JFreeChart in remoto-web-$VERSION.jar"
curl -fsSL -o "$tmp/jfreechart.zip" "https://github.com/jfree/jfreechart/archive/refs/tags/v$chart.zip" \
  || die "could not download the source code of JFreeChart $chart"
mkdir "$tmp/source"
mv "$tmp/jfreechart.zip" "$tmp/source/jfreechart-$chart-source.zip"
(cd "$tmp" && "$PYTHON" "$ROOT/scripts/third-party.py" -o THIRD-PARTY.zip \
  --add "source/jfreechart-$chart-source.zip:source/jfreechart-$chart-source.zip" \
  "$OLDPWD/remoto-web-$VERSION.jar" "$OLDPWD/remoto-cli-$VERSION.jar") >&2
mv "$tmp/THIRD-PARTY.zip" "THIRD-PARTY-$VERSION.zip"

rm -f SHA256SUMS.txt
sha256sum --text -- remoto-*.jar pyremoto-*.whl THIRD-PARTY-*.zip > SHA256SUMS.txt
cat SHA256SUMS.txt
