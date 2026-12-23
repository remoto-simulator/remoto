#!/usr/bin/env bash
# Releases a version of ReMoto, following RELEASING.md step by step.
#
#   scripts/deploy.sh                 release the version master is heading for (4.1.0-SNAPSHOT
#                                     becomes 4.1.0), tag it, push the tag (which deploys to
#                                     production) and open the next SNAPSHOT. No DOI.
#   scripts/deploy.sh -doi            the same, then publish the release on GitHub, which archives
#                                     it on Zenodo, wait for the DOI and record it.
#   scripts/deploy.sh -patch | -minor | -major
#                                     release the next patch, minor or major after the last release,
#                                     instead of the number in the SNAPSHOT.
#   scripts/deploy.sh -since <commit> compare against this commit instead of the last release tag.
#   scripts/deploy.sh -doi-only vX.Y.Z
#                                     archive a release that was deployed without a DOI, and record
#                                     the DOI. Safe to run again if Zenodo was slow.
#   scripts/deploy.sh -print-doi vX.Y.Z
#                                     print the DOI of an archived release and stop.
#   scripts/deploy.sh -no-pypi        release although pyremoto does not go to PyPI: the variable PYPI_PUBLISH of
#                                     the repository is not "true" (RELEASING.md, "pyremoto on PyPI").
#   scripts/deploy.sh -dry-run        run every check and say what would be done; change nothing.
#
# There is no confirmation prompt: the checks below are what stops a bad release. Use -dry-run to
# see a release before making it. On Windows, scripts\deploy.ps1 and scripts\deploy.cmd run this
# file through the bash that comes with Git for Windows.
#
# Needs git, gh (authenticated), node, and a JDK 25 for ./mvnw; with -doi, also Python 3 and curl.

set -euo pipefail

REPO_ROOT=$(git rev-parse --show-toplevel)
cd "$REPO_ROOT"

REFERENCES=(
  remoto-core/src/test/resources/br/remoto/core/engine/legacy/golden-master.properties
  remoto-core/src/test/resources/br/remoto/core/engine/legacy/public-scenarios.properties
)
ENGINE_SOURCE=remoto-core/src/main/java/br/remoto/core/engine/legacy/LegacyEngine.java
PYREMOTO=python/src/pyremoto/__init__.py
ZENODO_WAIT_SECONDS=600

DOI=false
DRY_RUN=false
PYPI=true
BUMP=""
SINCE=""
MODE=release
TAG_ARG=""

die() { echo "deploy: $*" >&2; exit 1; }
say() { echo "deploy: $*"; }

while [ $# -gt 0 ]; do
  case "$1" in
    -doi|--doi) DOI=true ;;
    -dry-run|-dryrun|--dry-run) DRY_RUN=true ;;
    -no-pypi|--no-pypi) PYPI=false ;;
    -patch|--patch) BUMP=patch ;;
    -minor|--minor) BUMP=minor ;;
    -major|--major) BUMP=major ;;
    -since|--since) shift; [ $# -gt 0 ] || die "-since needs a commit"; SINCE=$1 ;;
    -doi-only|--doi-only) shift; [ $# -gt 0 ] || die "-doi-only needs a tag, like v4.1.0"; MODE=archive; TAG_ARG=$1 ;;
    -print-doi|--print-doi) shift; [ $# -gt 0 ] || die "-print-doi needs a tag, like v4.0.0"; MODE=print; TAG_ARG=$1 ;;
    -h|-help|--help) sed -n '2,26p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) die "unknown option: $1 (see -help)" ;;
  esac
  shift
done

# ------------------------------------------------------------------------------------------------
# Small helpers in node: JSON from Zenodo, and edits of CHANGELOG.md and CITATION.cff that would be
# fragile in sed. One program, dispatched on its first argument.
js() {
  node - "$@" <<'JS'
const fs = require('fs');
const [cmd, ...a] = process.argv.slice(2);
const CL = 'CHANGELOG.md';
const fail = (m) => { console.error('deploy: ' + m); process.exit(1); };
// Files are edited with \n and written back with the line ending they had, so that on a
// Windows checkout (CRLF) a diff shows only the lines that changed.
const eol = {};
const read = (f) => {
  const raw = fs.readFileSync(f, 'utf8');
  eol[f] = raw.includes('\r\n') ? '\r\n' : '\n';
  return raw.replace(/\r\n/g, '\n');
};
const write = (f, s) => fs.writeFileSync(f, eol[f] === '\r\n' ? s.replace(/\n/g, '\r\n') : s);

// The Unreleased section: from its header to the next "## " header.
function unreleased(text) {
  const start = text.indexOf('\n## Unreleased\n');
  if (start < 0) fail('CHANGELOG.md has no "## Unreleased" section');
  const next = text.indexOf('\n## ', start + 1);
  return { start: start + 1, end: next < 0 ? text.length : next + 1 };
}

async function main() {
  switch (cmd) {
    case 'unreleased-engine': {           // the engine version stated under Unreleased, or empty
      const t = read(CL); const u = unreleased(t);
      const m = t.slice(u.start, u.end).match(/^Engine version: `([^`]+)`/m);
      console.log(m ? m[1] : '');
      break;
    }
    case 'unreleased-has-results': {      // "yes" if Unreleased has a Results changed section
      const t = read(CL); const u = unreleased(t);
      console.log(/^### Results changed$/m.test(t.slice(u.start, u.end)) ? 'yes' : 'no');
      break;
    }
    case 'release': {                     // Unreleased becomes "X.Y.Z (date, time)"; a new, empty one opens
      const [version, date] = a;
      let t = read(CL); const u = unreleased(t);
      let body = t.slice(u.start, u.end)
        .replace(/^## Unreleased\n/, '')
        .replace(/^\nTo be released as [^\n]*\n/, '\n');
      const head = '## Unreleased\n\nNothing yet.\n\n## ' + version + ' (' + date + ')\n';
      write(CL, t.slice(0, u.start) + head + body + t.slice(u.end));
      break;
    }
    case 'next': {                        // the new Unreleased says where master is heading
      const [base, snapshot, engine] = a;
      let t = read(CL);
      const old = '## Unreleased\n\nNothing yet.\n';
      if (!t.includes(old)) fail('CHANGELOG.md: the empty Unreleased section was not found');
      t = t.replace(old, '## Unreleased\n\nTo be released as ' + base + '. Software version on `master`: `'
        + snapshot + '`.\nEngine version: `' + engine + '`.\n');
      write(CL, t);
      break;
    }
    case 'section': {                     // the changelog section of one release, for the notes
      const [version] = a;
      const t = read(CL);
      const start = t.indexOf('\n## ' + version + ' (');
      if (start < 0) fail('CHANGELOG.md has no section for ' + version);
      const next = t.indexOf('\n## ', start + 1);
      console.log(t.slice(t.indexOf('\n', start + 1) + 1, next < 0 ? t.length : next).trim());
      break;
    }
    case 'concept-recid': {               // the concept record on Zenodo, from CITATION.cff
      const m = read('CITATION.cff').match(/value:\s*10\.5281\/zenodo\.(\d+)/);
      if (!m) fail('CITATION.cff: no concept DOI found');
      console.log(m[1]);
      break;
    }
    case 'zenodo-doi': {                  // the DOI Zenodo gave to a tag, or empty
      const [recid, tag] = a;
      // Zenodo refuses the default user agent of node (403) and pages larger than 25 (400). The
      // agent names the script and nothing else.
      const headers = { accept: 'application/json', 'user-agent': 'ReMoto-release-script' };
      try {
        for (let page = 1; page <= 40; page++) {
          const url = 'https://zenodo.org/api/records?q=conceptrecid:' + recid
            + '&all_versions=true&sort=-version&size=25&page=' + page;
          const r = await fetch(url, { headers });
          if (!r.ok) break;
          const hits = (await r.json()).hits?.hits || [];
          const hit = hits.find((h) => h.metadata?.version === tag);
          if (hit) { console.log(hit.doi || ''); return; }
          if (hits.length < 25) break;
        }
      } catch { /* network trouble reads as "not yet" */ }
      console.log('');
      break;
    }
    case 'record-doi': {                  // the DOI goes into the changelog and into CITATION.cff
      const [version, doi, date] = a;
      let t = read(CL);
      const header = '## ' + version + ' (';
      const at = t.indexOf('\n' + header);
      if (at < 0) fail('CHANGELOG.md has no section for ' + version);
      const lineEnd = t.indexOf('\n', at + 1);
      if (!t.slice(lineEnd, lineEnd + 200).includes(doi)) {
        t = t.slice(0, lineEnd + 1) + '\nArchived on Zenodo: [' + doi + '](https://doi.org/' + doi + ').'
          + t.slice(lineEnd + 1).replace(/^\n/, '\n');
        write(CL, t);
      }
      let c = read('CITATION.cff');
      c = c.replace(/^doi: .*$/m, 'doi: ' + doi)
           .replace(/^version: .*$/m, 'version: ' + version)
           .replace(/above is the one of this version, [0-9.]+\./, 'above is the one of this version, ' + version + '.');
      if (/^date-released: /m.test(c)) c = c.replace(/^date-released: .*$/m, 'date-released: ' + date);
      else c = c.replace(/^version: .*$/m, (l) => l + '\ndate-released: ' + date);
      write('CITATION.cff', c);
      break;
    }
    default: fail('internal: unknown helper ' + cmd);
  }
}
main();
JS
}

# ------------------------------------------------------------------------------------------------
version_of_pom() { ./mvnw -B -q help:evaluate -Dexpression=project.version -DforceStdout 2>/dev/null; }
engine_at() { git show "$1:$ENGINE_SOURCE" 2>/dev/null | sed -n 's/.*String VERSION = "\([^"]*\)".*/\1/p'; }
# set_version <X.Y.Z or X.Y.Z-SNAPSHOT>: in the poms, and in pyremoto, where a SNAPSHOT is a .dev0
set_version() {
  ./mvnw -B -q versions:set -DnewVersion="$1" -DprocessAllModules=true -DgenerateBackupPoms=false
  sed "s/^__version__ = \"[^\"]*\"/__version__ = \"${1/-SNAPSHOT/.dev0}\"/" "$PYREMOTO" > "$PYREMOTO.new"
  mv "$PYREMOTO.new" "$PYREMOTO"
  grep -q "^__version__ = \"${1/-SNAPSHOT/.dev0}\"" "$PYREMOTO" || die "could not set the version of $PYREMOTO"
}
semver_ok() { [[ $1 =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; }
# 0 if $1 > $2, both X.Y.Z
semver_gt() {
  local IFS=.; local -a x=($1) y=($2)
  for i in 0 1 2; do
    [ "${x[$i]}" -gt "${y[$i]}" ] && return 0
    [ "${x[$i]}" -lt "${y[$i]}" ] && return 1
  done
  return 1
}
java_bin() { if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then echo "$JAVA_HOME/bin/java"; else echo java; fi; }

require_tools() {
  command -v gh >/dev/null || die "gh is not installed (https://cli.github.com)"
  gh auth status >/dev/null 2>&1 || die "gh is not logged in: run gh auth login"
  command -v node >/dev/null || die "node is not installed"
  local jv
  jv=$(./mvnw -v 2>/dev/null | sed -n 's/^Java version: \([0-9]*\).*/\1/p')
  [ -n "$jv" ] && [ "$jv" -ge 25 ] || die "./mvnw is not running on a JDK 25 (found: ${jv:-none}); point JAVA_HOME at one"
}

# The DOI of a tag: ask Zenodo every 20 s until it appears or the wait runs out.
wait_for_doi() {
  local tag=$1 recid doi waited=0
  recid=$(js concept-recid)
  while [ "$waited" -le "$ZENODO_WAIT_SECONDS" ]; do
    doi=$(js zenodo-doi "$recid" "$tag")
    if [ -n "$doi" ]; then echo "$doi"; return 0; fi
    [ "$waited" -eq 0 ] && say "waiting for Zenodo to archive $tag (up to $((ZENODO_WAIT_SECONDS / 60)) min)..." >&2
    sleep 20; waited=$((waited + 20))
  done
  return 1
}

# What the notes of the release say about its files.
run_without_building() {
  cat <<EOF

## Run it without building

- **From Python:** \`pip install pyremoto\` brings the runner, Java and the public scenarios. Without PyPI, download
  the \`.whl\` below and give its name to \`pip install\`.
- **The simulator and the command line** need Java 25. Download the source code of this release, extract it, put the two
  \`.jar\` files in the extracted folder, and run them there:

\`\`\`bash
java -jar remoto-web-$1.jar     # the simulator, at http://localhost:8081/simulator/
java -jar remoto-cli-$1.jar run scenarios/legacy-soleus-contraction.json --duration-ms 500 -o results/soleus
\`\`\`

\`THIRD-PARTY-$1.zip\` has the libraries inside the two programs, their licences and the source code of JFreeChart.
\`sha256sum -c SHA256SUMS.txt\` checks the files.
EOF
}

# Publish the GitHub release of a tag (Zenodo archives it), wait for the DOI and record it.
archive() {
  local tag=$1 version=${1#v} notes doi date files
  git rev-parse -q --verify "refs/tags/$tag" >/dev/null || die "there is no tag $tag"
  if gh release view "$tag" >/dev/null 2>&1; then
    say "the GitHub release $tag already exists; waiting for its DOI"
  else
    files=target/release-$version
    notes=$(mktemp)
    if ! scripts/release-files.sh "$tag" "$files"; then
      say "the GitHub release $tag was not published, because its files are not complete. The missing ones can be put in"
      say "$files by hand (see the top of scripts/release-files.sh). Then run"
      say "    scripts/deploy.sh -doi-only $tag"
      return 1
    fi
    { js section "$version"; run_without_building "$version"; } > "$notes"
    gh release create "$tag" --verify-tag --title "ReMoto $version" --notes-file "$notes" "$files"/*
    rm -rf "$notes" "$files"
    say "published the GitHub release $tag, with its files; Zenodo archives it from there"
  fi
  if ! doi=$(wait_for_doi "$tag"); then
    say "Zenodo has not published a DOI for $tag yet. Nothing is lost: run"
    say "    scripts/deploy.sh -doi-only $tag"
    say "later, and it will pick up where this stopped."
    return 1
  fi
  say "DOI of $tag: $doi"
  git pull -q --ff-only origin master
  date=$(git for-each-ref "refs/tags/$tag" --format='%(taggerdate:short)')
  js record-doi "$version" "$doi" "${date:-$(date +%F)}"
  if git diff --quiet -- CHANGELOG.md CITATION.cff; then
    say "the DOI was already recorded"
    return 0
  fi
  git add CHANGELOG.md CITATION.cff
  git commit -q -F - <<EOF
Record the DOI of $version

Zenodo archived release $version as $doi. CITATION.cff now cites that
version, and the changelog entry of the release links to its record.
EOF
  git push -q origin master
  say "recorded the DOI in CHANGELOG.md and CITATION.cff, and pushed"
}

# ------------------------------------------------------------------------------------------------
if [ "$MODE" = print ]; then
  doi=$(js zenodo-doi "$(js concept-recid)" "$TAG_ARG")
  [ -n "$doi" ] || die "Zenodo has no DOI for $TAG_ARG"
  echo "$doi"
  exit 0
fi

require_tools
git fetch -q origin --tags

if [ "$MODE" = archive ]; then
  [ -z "$(git status --porcelain)" ] || die "the working tree is not clean"
  [ "$(git rev-parse --abbrev-ref HEAD)" = master ] || die "run this on master"
  $DRY_RUN && { say "dry run: would publish the GitHub release $TAG_ARG and record its DOI"; exit 0; }
  archive "$TAG_ARG"
  exit $?
fi

# ------------------------------------------------------------------------------------------------
# Release. Every check runs; in a dry run a failed check is reported and the run goes on, so that
# all problems show at once.
PROBLEMS=0
problem() { echo "deploy: NOT READY: $*" >&2; PROBLEMS=$((PROBLEMS + 1)); }

[ -z "$(git status --porcelain)" ] || problem "the working tree is not clean"
BRANCH=$(git rev-parse --abbrev-ref HEAD)
[ "$BRANCH" = master ] || problem "the current branch is $BRANCH, not master"
HEAD_SHA=$(git rev-parse HEAD)
[ "$HEAD_SHA" = "$(git rev-parse origin/master)" ] || problem "master is not the same as origin/master: pull or push first"

CI=$(gh run list --commit "$HEAD_SHA" --workflow CI --limit 1 --json status,conclusion \
  --jq '.[0] | "\(.status) \(.conclusion)"' 2>/dev/null || true)
[ "$CI" = "completed success" ] || problem "the CI of ${HEAD_SHA:0:7} is not green (${CI:-no run found})"

POM_VERSION=$(version_of_pom)
[[ $POM_VERSION == *-SNAPSHOT ]] || problem "the pom says $POM_VERSION, which is not a SNAPSHOT"
SNAP_BASE=${POM_VERSION%-SNAPSHOT}

LAST_TAG=$(git tag --list 'v[0-9]*' --sort=-v:refname | sed -n 1p)
[ -n "$LAST_TAG" ] || die "no earlier release tag found"
LAST_VERSION=${LAST_TAG#v}

# What to compare against: the last release, or the commit that stands for it when the published
# history was rewritten and the tag is no longer an ancestor (the case of v4.0.0).
if [ -n "$SINCE" ]; then
  PREV=$SINCE
elif git merge-base --is-ancestor "$LAST_TAG" HEAD; then
  PREV=$LAST_TAG
else
  key=$(git log -1 --format='%aI %s' "$LAST_TAG")
  PREV=$(git log --format='%H %aI %s' HEAD | awk -v k="$key" '!found && substr($0, 42) == k { print $1; found = 1 }')
  [ -n "$PREV" ] || die "$LAST_TAG is not in the history of master and no commit stands for it: pass -since <commit>"
  say "$LAST_TAG is not an ancestor of master (rewritten history); comparing from ${PREV:0:7}, its counterpart"
fi

# A commit changes results when it changes the value of a reference that already existed. Comments
# in the reference files and new keys (a scenario that gained a reference) do not count.
changed_values() {
  git show --format= -U0 "$1" -- "${REFERENCES[@]}" | awk '
    /^-[^#-][^=]*=/ { sub(/^-/, ""); split($0, a, "="); old[a[1]] = a[2] }
    /^\+[^#+][^=]*=/ { sub(/^\+/, ""); split($0, a, "="); new[a[1]] = a[2] }
    END { n = 0; for (k in old) if ((k in new) && old[k] != new[k]) n++; print n }'
}
RESULT_COMMITS=""
for c in $(git log --format=%h "$PREV..HEAD" -- "${REFERENCES[@]}"); do
  n=$(changed_values "$c")
  if [ "$n" -gt 0 ]; then
    RESULT_COMMITS+="$(git log -1 --format='%h %s' "$c") ($n references)"$'\n'
  fi
done
RESULT_COMMITS=${RESULT_COMMITS%$'\n'}
ENGINE_NOW=$(engine_at HEAD)
ENGINE_PREV=$(engine_at "$PREV")
ENGINE_LOGGED=$(js unreleased-engine)
if [ -n "$RESULT_COMMITS" ]; then
  [ "$ENGINE_NOW" != "$ENGINE_PREV" ] || problem "results changed since $LAST_TAG but the engine version is still $ENGINE_NOW"
  [ "$(js unreleased-has-results)" = yes ] || problem "results changed but CHANGELOG.md has no Results changed section under Unreleased"
fi
[ "$ENGINE_LOGGED" = "$ENGINE_NOW" ] || problem "CHANGELOG.md says engine ${ENGINE_LOGGED:-(none)} under Unreleased, the code says $ENGINE_NOW"

if $PYPI && [ "$(gh variable get PYPI_PUBLISH 2>/dev/null || true)" != true ]; then
  problem "pyremoto does not go to PyPI, and the guide says pip install pyremoto: see RELEASING.md, or use -no-pypi"
fi

# The number.
IFS=. read -r LMAJ LMIN LPAT <<< "$LAST_VERSION"
case "$BUMP" in
  "")    RELEASE=$SNAP_BASE ;;
  patch) RELEASE="$LMAJ.$LMIN.$((LPAT + 1))" ;;
  minor) RELEASE="$LMAJ.$((LMIN + 1)).0" ;;
  major) RELEASE="$((LMAJ + 1)).0.0" ;;
esac
semver_ok "$RELEASE" || die "cannot release '$RELEASE': not a version X.Y.Z"
semver_gt "$RELEASE" "$LAST_VERSION" || problem "$RELEASE is not after the last release, $LAST_VERSION"
git rev-parse -q --verify "refs/tags/v$RELEASE" >/dev/null && problem "the tag v$RELEASE already exists"
IFS=. read -r RMAJ RMIN RPAT <<< "$RELEASE"
if [ -n "$RESULT_COMMITS" ] && [ "$RMAJ.$RMIN" = "$LMAJ.$LMIN" ]; then
  problem "results changed since $LAST_TAG, so $RELEASE cannot be a patch release: use -minor"
fi
# The page of the validity matrix is built in step 0 from MODEL-NOTES.md; a row out of shape is
# found here, where a dry run sees it too.
node scripts/validity-page.mjs --check > /dev/null \
  || problem "the page of the validity matrix cannot be built (node scripts/validity-page.mjs --check)"
node scripts/model-page.mjs --check > /dev/null \
  || problem "the page of the ankle model cannot be built (node scripts/model-page.mjs --check)"
NEXT_BASE="$RMAJ.$((RMIN + 1)).0"
NEXT="$NEXT_BASE-SNAPSHOT"
# When the release is cut, for its heading in CHANGELOG.md: the ISO date, then the hour in the English
# way (12-hour clock), with the offset of the machine, as "2026-12-01, 6:49 PM UTC-03:00". LC_ALL=C:
# in a Portuguese locale %p is empty, and the AM or PM would be lost
RELEASED_AT="$(LC_ALL=C date '+%F, %-I:%M %p') UTC$(date '+%:z')"

echo
echo "  release           $RELEASE   (tag v$RELEASE, previous $LAST_TAG)"
echo "  engine version    $ENGINE_NOW"
echo "  pyremoto          $RELEASE$($PYPI && echo '   (on PyPI, and a version there cannot be replaced)' || echo '   (not on PyPI)')"
echo "  then master is    $NEXT"
echo "  DOI on Zenodo     $($DOI && echo yes || echo 'no (add later with -doi-only v'"$RELEASE"')')"
if [ -n "$RESULT_COMMITS" ]; then
  echo "  results changed by:"
  echo "$RESULT_COMMITS" | sed 's/^/    /'
fi
echo

if [ "$PROBLEMS" -gt 0 ]; then
  die "$PROBLEMS problem(s) above; nothing was changed"
fi
if $DRY_RUN; then
  say "dry run: every check passed; nothing was changed"
  exit 0
fi

# 0. What the release builds for the site and puts in the release commit. Before anything else
#    changes, so a failure here leaves the checkout as it was.
#
#    The page of the validity matrix (docs/guide/validity and docs/guide/pt/validity), from the
#    section of MODEL-NOTES.md as it is in this release, its links going to the tag. Before the
#    search index, which reads the pages of docs/.
#    After it, the page of the ankle model (docs/guide/ankle-model and docs/guide/pt/ankle-model),
#    which reads the rows about the model from the page of the matrix.
VALIDITY_PAGES="docs/guide/validity docs/guide/pt/validity docs/guide/ankle-model docs/guide/pt/ankle-model"
if ! node scripts/validity-page.mjs --version "$RELEASE" || ! node scripts/model-page.mjs --version "$RELEASE"; then
  git checkout -q -- $VALIDITY_PAGES 2>/dev/null || true
  die "the page of the validity matrix or that of the ankle model could not be built; nothing was changed"
fi
#    The index of the unified search of the site (docs/assets/search), for this release: the
#    simulator and the API exported by SearchSourcesExportTest, the site and the manual read from
#    docs/ and scripts/docs-pdf/sections-*.json.
SEARCH_SOURCES="$(pwd)/target/search-sources"
mkdir -p target
if ! ./mvnw -B -q -pl remoto-web -am test -Dtest=SearchSourcesExportTest -Dsurefire.failIfNoSpecifiedTests=false \
       -Dremoto.search.out="$SEARCH_SOURCES" > target/search-sources.log 2>&1 \
   || ! node scripts/search-index.mjs --sources "$SEARCH_SOURCES" --version "$RELEASE"; then
  git checkout -q -- docs/assets/search $VALIDITY_PAGES 2>/dev/null || true
  die "the search index could not be built (target/search-sources.log); nothing was changed"
fi

# 1. The release commit.
set_version "$RELEASE"
js release "$RELEASE" "$RELEASED_AT"
git add pom.xml '*/pom.xml' "$PYREMOTO" CHANGELOG.md docs/assets/search $VALIDITY_PAGES
git commit -q -F - <<EOF
Release $RELEASE

Engine version $ENGINE_NOW. The changes are in the $RELEASE section of
CHANGELOG.md.
EOF

# 2. The build must say what the tag will say. If it does not, undo the local commit: nothing has
#    been pushed yet.
./mvnw -B -q -pl remoto-cli -am package -DskipTests
SAYS=$("$(java_bin)" -jar remoto-cli/target/remoto-cli.jar --version | sed -n 1p | tr -d '\r')
if [ "$SAYS" != "ReMoto $RELEASE" ]; then
  git reset -q --hard "$HEAD_SHA"
  die "the built jar says '$SAYS', not 'ReMoto $RELEASE'; the release commit was undone"
fi

# 3. Tag and push together. The tag is what deploys.
git tag -a "v$RELEASE" -m "ReMoto $RELEASE"
git push -q --atomic origin master "v$RELEASE"
say "pushed v$RELEASE: the CI tests it and deploys it to production"

# 4. Open the next version on the same day.
set_version "$NEXT"
js next "$NEXT_BASE" "$NEXT" "$ENGINE_NOW"
git add pom.xml '*/pom.xml' "$PYREMOTO" CHANGELOG.md
git commit -q -F - <<EOF
Start $NEXT

Master opens the next version right after the release of $RELEASE, so that
nothing built from it can be mistaken for the release.
EOF
git push -q origin master
say "master is now $NEXT"

# 5. With -doi, archive the release on Zenodo.
if $DOI; then
  archive "v$RELEASE" || true
else
  say "no DOI requested; to archive this release on Zenodo later: scripts/deploy.sh -doi-only v$RELEASE"
fi

REPO=$(gh repo view --json nameWithOwner --jq .nameWithOwner)
say "follow the deployment at https://github.com/$REPO/actions"
