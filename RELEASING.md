# Releasing ReMoto

How a version of ReMoto goes from `master` to the public server and to Zenodo. The rules behind
it are in section 10 of [CONSTITUTION.md](CONSTITUTION.md); this file is the procedure.

**The procedure is automated.** From a clean, up-to-date `master` whose CI is green:

```bash
scripts/deploy.sh -dry-run    # every check, and what would be released; changes nothing
scripts/deploy.sh             # release, tag, deploy, open the next SNAPSHOT; no DOI
scripts/deploy.sh -doi        # the same, and archive the release on Zenodo with a DOI
```

On Windows the same commands are `scripts\deploy.ps1` or `scripts\deploy.cmd`, which run the bash
script through Git for Windows. `scripts/deploy.sh -help` lists every option. There is no
confirmation prompt: the checks are what stops a bad release, so look at `-dry-run` first. The
steps below are what the script does, and how to do any of them by hand.

## Two version numbers, and what each one is for

| | where | tells a reader | changes when |
|---|---|---|---|
| **software version** | `pom.xml` | whether the interface stayed compatible: scenario format, REST API, command line | a release is cut |
| **engine version** | `LegacyEngine.VERSION` | whether two simulation results can be compared | the numerical behaviour changes, in the same commit |

The software version follows [semantic versioning](https://semver.org), read for a simulator:

- **MAJOR**: a scenario, an API call or a command that used to work stops working.
- **MINOR**: anything new, and **any change to a simulation result**.
- **PATCH**: fixes that do not change any simulation result. A patch release never moves a number,
  so a reader who sees only the last digit change knows that their results still hold.

Between releases, `master` carries the next version with `-SNAPSHOT`, for example `4.1.0-SNAPSHOT`
after 4.0.0. The release commit is the only commit that carries an exact version.

## What runs on the public server

**Production runs tagged releases, and nothing else.** A push to `master` runs the tests and stops
there. A push of a tag `vX.Y.Z` runs the tests and deploys the simulator, the site served by it and
the public scenarios. A version that someone used on the public server can therefore always be
named, cited and rebuilt.

The CI refuses to deploy a tag whose version in the pom is not exactly the version of the tag. That
is the mistake of release 4.0.0, which was tagged while the pom still said `4.0.0-SNAPSHOT`.

The tag is also the first test of the release, and of the package of pyremoto, on macOS arm64, in a
workflow of its own (`.github/workflows/macos.yml`, which also runs once a week and on demand), and of the parts of the
CI that Windows leaves out of a push (`editor` and `resto`): pushes to `master` test
on Linux and Windows only, because GitHub is often short of macOS machines, and a job that no
machine picks up ends cancelled and turns its run red. Apart, it turns only the macOS run red, and
neither the deploy nor the release script waits for it. Look at that run after a release; if no
machine took it, run it again later (*Actions → macOS → Run workflow*, on the tag), and if it
diverges, the release breaks the reproducibility contract and needs a correction.

To roll back, run the workflow again on an earlier tag: *Actions → CI → Run workflow*, choosing the
tag instead of a branch. A run started on a branch does not deploy.

The site follows the same rule: it is the one of the version online, and its header shows that
number. **A fix after a release, even a cosmetic one, is a new PATCH release** (`X.Y.(Z+1)`),
which can go out without a DOI. Do not move a tag to take in a fix: the version that someone used
must keep naming a single commit. Running the workflow again on the same tag deploys the same
commit, and nothing newer.

## pyremoto on PyPI

The package on PyPI carries the command line of ReMoto (`remoto-cli.jar`), the public scenarios and the
licences of the libraries, so every release of ReMoto is a new package, and `pip install pyremoto` gives
the version online. `.github/workflows/pyremoto.yml` builds it, installs it on Linux and Windows with no
Java and no copy of the repository, runs a scenario, compares the results with those of the command line,
bit for bit, and, on a tag, publishes it.

- **pyremoto has the version of ReMoto**, in `python/src/pyremoto/__init__.py`, so `pip install
  pyremoto==X.Y.Z` installs ReMoto X.Y.Z. The release script sets it with that of the poms; between
  releases it is `X.Y.Z.dev0`, the `X.Y.Z-SNAPSHOT` of Python. A test fails if the two do not agree. A
  correction that is only in pyremoto is a PATCH release of ReMoto.
- **Before the first time**, the maintainer, with an account on PyPI:
  1. In *Your projects → Publishing*, adds a pending publisher of GitHub: project `pyremoto`, owner
     `remoto-simulator`, repository `remoto`, workflow `pyremoto.yml`, environment `pypi`. No token is
     created or stored.
  2. Does the same on TestPyPI, a separate site with a separate account, with the environment `testpypi`,
     and rehearses: *Actions → pyremoto → Run workflow*, with *Publish on TestPyPI* ticked. Then, in a new
     virtual environment, `pip install numpy requests jdk4py` and
     `pip install --no-deps --pre -i https://test.pypi.org/simple/ pyremoto`. In two steps, because
     anyone can put a package with the name of another one on TestPyPI. Each version goes there once.
  3. Creates the variable that turns the publication on: `gh variable set PYPI_PUBLISH --body true`.
- **While the variable is not `true`**, the tag builds and checks the package and does not publish it, and
  the release script stops, because the guide says `pip install pyremoto`. `-no-pypi` releases anyway.
- **If the publication fails**, run the failed job again. The deploy of the site does not depend on it. A
  version on PyPI cannot be replaced: a wrong one is yanked there, and the fix is a new release.

## A DOI, or not

**A tag is a release; a DOI is an archive of it.** Every release gets a tag and goes to production.
A DOI comes only from publishing the release on GitHub, which Zenodo archives: a tag alone does not
reach Zenodo. So a release can go out without a DOI, and get one later with
`scripts/deploy.sh -doi-only vX.Y.Z`.

Give a release a DOI when someone may cite it: any release that changes results, and any version
used in a paper or a thesis. Small fixes can go without one. Keep in mind which of the two is final:
a tag can still be deleted, but a version published on Zenodo cannot.

`CITATION.cff` describes the latest archived version, so it changes only when a DOI is recorded.

## When to release

- **Release when there is something to release, and soon.** When the *Unreleased* section of
  [CHANGELOG.md](CHANGELOG.md) has a change of results or something a user would notice, cut the
  release within days, not weeks. Small releases are easy to describe and easy to cite.
- **Do not let result changes accumulate.** Each release should be describable in a few lines of
  *Results changed*. Two corrections that interact are easier to explain in two releases.
- **Unfinished work elsewhere does not block a release.** A release is cut from `master` at a commit
  where the CI is green; what is not ready simply is not in it.

## Procedure

Work in a clean checkout of `master`, at a commit where the CI is green. `PREV` below is the
previous release tag, or the commit that stands for it (see *Releases so far* for 4.0.0).

Before it, if a screen, an option of the command line, the API, pyremoto or the guide changed since
the last release, regenerate the user manual, which the site links to, and commit it:
`python scripts/docs-pdf.py` (it writes `docs/downloads/ReMoto-manual-pt.pdf` and `ReMoto-manual-en.pdf`; the chapters are in
`scripts/docs-pdf/pt/` and `en/`, one file per chapter with the same content in each language, and
`node scripts/manual-screenshots.mjs` remakes the screenshots that are only in it). The manual
served is then the one of the version online, and its cover names that version. For a release that is not the one the SNAPSHOT heads for (a patch with `-patch`), give the number: `python scripts/docs-pdf.py --version X.Y.Z`.
It also writes `scripts/docs-pdf/sections-pt.json` and `sections-en.json`, the text and page of
each section, which the search index reads; commit them with the PDFs.

The release script builds the page of the validity matrix by itself, and puts it in the release
commit (`docs/guide/validity/` and `docs/guide/pt/validity/`): `node scripts/validity-page.mjs`
reads the section *The validity matrix* of `MODEL-NOTES.md` as it is in the release and writes one
block per row, with the links of each record going to the tag, and then the works the rows cite, in
full. Nobody edits that page by hand, and
between releases it stays as the last one left it, like the rest of the site. To see the page of
the matrix as it is now, `node scripts/validity-page.mjs` writes it with its links going to
`master`; `--check` builds it without writing, which is what the CI does on every push.

Right after it, the script builds the page of the ankle model (`docs/guide/ankle-model/` and
`docs/guide/pt/ankle-model/`): `node scripts/model-page.mjs` writes it from
`scenarios/calibrated/profiles/ankle-1.profile.json`, the version the public scenarios use, and from the rows of the page of the matrix. After a change of
the profile, run it by hand and commit the two pages.

The release script also builds the index of the unified search of the site, after that page, and puts it in
the release commit (`docs/assets/search/en.json` and `pt.json`): `SearchSourcesExportTest` exports
the screens of the editor, the public scenarios and the operations of the API, and
`node scripts/search-index.mjs` joins them to the pages of the site and the sections of the manual.
Each row of the validity matrix is an entry of its own, linked to the row in the page, which is why
the page is built first; the two are built together or not at all (`SearchIndexTest`).
To build it by hand, for a look before the release:

```
./mvnw -pl remoto-web -am test -Dtest=SearchSourcesExportTest -Dsurefire.failIfNoSpecifiedTests=false -Dremoto.search.out=target/search-sources
node scripts/search-index.mjs
```

1. **Check that every change of results has its engine suffix.** Every commit that regenerated a
   reference changed a result:

   ```bash
   git log --oneline PREV..HEAD -- \
     remoto-core/src/test/resources/br/remoto/core/engine/legacy/golden-master.properties \
     remoto-core/src/test/resources/br/remoto/core/engine/legacy/public-scenarios.properties
   ```

   Each commit listed must have a matching suffix in `LegacyEngine.VERSION` and a line under
   *Results changed* in the changelog. If one does not, fix that first. A release is the moment a
   wrong label becomes permanent, because the tag is archived on Zenodo.

2. **Choose the number.** If any result changed, it is at least a MINOR release.

3. **Make the release commit**, with nothing else in it:

   ```bash
   ./mvnw versions:set -DnewVersion=X.Y.Z -DprocessAllModules=true -DgenerateBackupPoms=false
   ```

   - In `python/src/pyremoto/__init__.py`, set `__version__` to `X.Y.Z`.

   - In `CHANGELOG.md`, rename *Unreleased* to `X.Y.Z (YYYY-MM-DD, h:mm AM|PM UTC±hh:mm)`, with the
     hour in the English way, keep its engine version line, and open a new, empty *Unreleased* above
     it.
   - `CITATION.cff` is not touched here: it changes in step 7, with the DOI.
   - Commit as `Release X.Y.Z`.

4. **Check that the build says what the tag will say:**

   ```bash
   ./mvnw -q -pl remoto-cli -am package -DskipTests
   java -jar remoto-cli/target/remoto-cli.jar --version
   ```

   The first line must be `ReMoto X.Y.Z`, with no `-SNAPSHOT`.

5. **Tag and push.** The tag push is what deploys:

   ```bash
   git tag -a vX.Y.Z -m "ReMoto X.Y.Z"
   git push origin master vX.Y.Z
   ```

   Follow the run in *Actions*. The deploy ends by waiting for the health endpoint of the server.

   The same push builds the package of pyremoto and sends it to PyPI (see *pyremoto on PyPI*).

6. **Only for a DOI: publish the release on GitHub**, with its files. Zenodo archives it and mints its
   DOI:

   ```bash
   scripts/release-files.sh vX.Y.Z target/release-X.Y.Z
   gh release create vX.Y.Z --title "ReMoto X.Y.Z" --notes "<the X.Y.Z section of CHANGELOG.md>" target/release-X.Y.Z/*
   ```

   The files are the two programs, `remoto-web-X.Y.Z.jar` and `remoto-cli-X.Y.Z.jar`; the package of
   pyremoto; `THIRD-PARTY-X.Y.Z.zip`, with the licences of the libraries inside the programs and the
   source code of JFreeChart, which its licence asks for; and `SHA256SUMS.txt`. The script waits for the
   two workflows of the tag and takes the files from them, so it takes as long as the CI. GitHub keeps
   them for three days (web program) and seven (the others): for an older tag, see the top of the script.

7. **Only for a DOI: record it** in `CHANGELOG.md`, under the release, and in `CITATION.cff`: `doi`,
   `version`, `date-released` and the description of the concept DOI. Commit and push. Zenodo
   takes a few minutes; the script waits up to ten, and `-doi-only vX.Y.Z` picks up later if needed.

8. **Open the next version**, on the same day:

   ```bash
   ./mvnw versions:set -DnewVersion=X.(Y+1).0-SNAPSHOT -DprocessAllModules=true -DgenerateBackupPoms=false
   ```

   In `python/src/pyremoto/__init__.py`, `__version__` is then `X.(Y+1).0.dev0`.

   Commit as `Start X.(Y+1).0-SNAPSHOT` and push. A `master` that still says `X.Y.Z` after the
   release would claim to be the release.

9. **Only for a release that ends in .0: update the sources of the Gemini notebook** that the footer of
   the site links to. The script does not do it: the notebook has no API, and its sources are changed in
   the browser, by its owner. They are the files as they are in the tag, and `CHANGELOG.md` with the
   DOI: `CHANGELOG.md`, `MODEL-NOTES.md`, the files of `docs/model-notes/`, `README.md`, the page of the
   current version, the README of pyremoto, the manual in the two languages, the plan of the project
   and the address of the site. Add the new ones, check that they were read, and only then remove those
   of the release before: a notebook with both answers with numbers that no longer hold. A source removed
   there cannot be recovered.

## Releases so far

| release | DOI on Zenodo |
|---|---|
| concept (always the latest archived version) | [10.5281/zenodo.24488862](https://doi.org/10.5281/zenodo.24488862) |
| 4.0.0 | [10.5281/zenodo.24501093](https://doi.org/10.5281/zenodo.24501093) |
| 4.1.0 | [10.5281/zenodo.24733802](https://doi.org/10.5281/zenodo.24733802) |
| 4.1.1 to 4.1.5 | none: PATCH releases, which change no result (see *A DOI, or not*) |
| 4.2.0 | [10.5281/zenodo.24937859](https://doi.org/10.5281/zenodo.24937859) |

The dates and the content of each release are in [CHANGELOG.md](CHANGELOG.md). A release that got
a DOI has the line *Archived on Zenodo* under its heading there, written by `scripts/deploy.sh`.
Any of the releases without a DOI can still get one with `scripts/deploy.sh -doi-only vX.Y.Z`.

**One thing to know about 4.0.0.** The published history was rewritten after 4.0.0 (section 7.1 of
the constitution), and the tag `v4.0.0` still points at the history before the rewrite. A range
that starts at that release therefore uses `17eaca9`, the commit on `master` that stands for the
tagged one, and not `v4.0.0`: `v4.0.0..HEAD` would list commits that are not new.
`scripts/deploy.sh` finds that commit by itself, by author date and subject. From `v4.1.0` on,
every tag is on `master` and can be used as `PREV` directly.
