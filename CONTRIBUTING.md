# Contributing to ReMoto

Welcome. This page gets you from a fresh clone to a green test suite and summarizes the invariants and conventions that govern changes to ReMoto. Read [CONSTITUTION.md](CONSTITUTION.md) for the full rationale behind these rules.

## 1. Clone, build and test

**Requirement:** JDK 25. Maven is downloaded automatically by the Maven Wrapper (`./mvnw`, or `mvnw.cmd` on Windows). Python 3.10+ (the CI uses 3.12) is needed only if you touch `python/` or NWB export.

```bash
git clone https://github.com/remoto-simulator/remoto.git
cd remoto

# Build all four modules (core, storage, web, cli) and run the full Java test suite
./mvnw -B verify

# Check the project site contact-domain helper (requires Node 18+)
node scripts/site-domain-test.mjs

# Check that the page of the validity matrix can be built from MODEL-NOTES.md (Node 20+)
node scripts/validity-page.mjs --check

# Check that the page of the ankle profile can be built from its profile (Node 20+)
node scripts/model-page.mjs --check
```

On Windows PowerShell, use `.\mvnw.cmd -B verify`.

### Python (`pyremoto`) and NWB export

If your change affects CLI outputs, the REST API or `python/`:

```bash
./mvnw -B -q -pl remoto-cli -am package -DskipTests
pip install "./python[test]"
REMOTO_JAR=remoto-cli/target/remoto-cli.jar pytest python
REMOTO_TEST_PYTHON=python ./mvnw -B -q -pl remoto-web -am test -Dtest=NwbExportPythonTest -Dsurefire.failIfNoSpecifiedTests=false
```

### Run locally

Start the embedded server (serves both the descriptive site at `/` and the simulator at `/simulator/` on port `8081` by default):

```bash
scripts/start.sh        # Linux, macOS, Git Bash (Windows: scripts\start.cmd or .\scripts\start.ps1)
```

Never run a Maven build while a JAR from this repository is running; it overwrites the JAR underneath it.

Eclipse and the editors that use its Java support (VS Code, Antigravity) build into `target-ide/`, not `target/`, by the `ide` profile of the parent `pom.xml`, so opening the editor does not disturb a running server.

## 2. Core invariants

Every contribution must preserve two invariants:

1. **Published models remain reproducible bit for bit.**
   - A scenario run with the same configuration, random seed and engine version must produce byte-identical output across Linux, Windows (`x86-64`) and macOS (`arm64`), and with any `--threads` count.
   - Use `StrictMath` or `Exponential.exp`, the exponential of the core — never `Math` — in `remoto-core` so transcendental functions do not vary across architectures.
   - Public scenario outputs are pinned by characterization and golden-master tests (`remoto-core` and `remoto-web`). A failing test is a real difference, never platform noise.
   - Implementation defects in the `legacy` engine are fixed deliberately with an engine-version bump, an entry in [CHANGELOG.md](CHANGELOG.md) (under *Results changed*) and a dedicated commit regenerating golden-master references with the reason written into the reference file. Archived releases (such as `v4.0.0` on Zenodo) preserve earlier published numbers.
2. **Every new feature or model option is off by default and selectable by the scenario.**
   - A scenario JSON that does not enable a new mechanism must behave identically to before, keeping every public scenario reproducible as the simulator grows.
   - New model choices (for example continuous channels, conduction block or alternative twitch/spindle models) are exposed through the scenario schema and editor without changing the default behaviour when omitted.

Additional rules from [CONSTITUTION.md](CONSTITUTION.md):

- **Language:** code identifiers, Javadoc, code comments, commit messages, documentation (`README.md`, `CONTRIBUTING.md`, `MODEL-NOTES.md`, `docs/model-notes/`), issues and pull requests are written in **English** (issues #2 to #75 were written in Portuguese and are kept as they are). Existing Portuguese Javadoc in untouched legacy files is translated only in dedicated commits. The user interface and guide pages (`docs/`) are bilingual (English and Portuguese).
- **Tests explain why:** characterization tests document the measured numbers and link to [MODEL-NOTES.md](MODEL-NOTES.md); assertion messages explain what a failure means.
- **A model note goes in the file of its theme:** the numbered sections of the notes are in `docs/model-notes/`, one file per theme, and `MODEL-NOTES.md` has only the validity matrix and the index that leads from each number to its file. A new section takes the next number of all the files together, at the end of the file of its theme; a number never changes and is never used again, because the code, the tests and the scenarios cite it. Write "section 15.2 of `MODEL-NOTES.md`", without the file. Then run `node scripts/model-notes.mjs`, which writes the index again, and correct the summary that opens the file (*In short*) if the section changes what it says. `ModelNotesTest` checks the numbers, the index, the summaries and that every section the repository cites exists.
- **Every comparison with data has a row:** a change or a note that compares a measure of ReMoto with data from people or animals, or with published values, adds a row to [the validity matrix](MODEL-NOTES.md#the-validity-matrix), in `MODEL-NOTES.md`, or updates the row of that measure: the scenario, the reference and its licence, the result, the condition of the measure, the status, the origin and where the comparison is recorded. A measure that has no row, or whose status is not *reproduces*, is not a target for an inference. The matrix is written only there: the page of the site ([`docs/guide/validity/`](docs/guide/validity/) and `docs/guide/pt/validity/`) is built from that section at each release by `scripts/validity-page.mjs` and is never edited by hand. So a row keeps the shape the page is built from, which `ValidityMatrixTest` and `node scripts/validity-page.mjs --check` guard: the eight columns; a status that starts, or has a clause after `;` or `:` that starts, with one of *reproduces*, *does not reproduce*, *open*, *absent* and *not checked*; an origin that is one or more of *chosen* (a value was chosen with this measure), *source already used* and *only compared*, each after `;` and with the part it is of in parentheses, or "—" in a row with no comparison; and a record that names a section of the model notes ("section 15.2"), an issue ("issue #112"), a test class or a file. The origin agrees with the class of the source in the inventory of [section 42.1](docs/model-notes/calibration-and-person.md#421-the-data-already-used), and the test checks it: when a value is chosen with a source, its class goes to *tuned* and the rows that cite it leave *only compared*. The rows are in English in both languages; a paragraph of the opening of the section that changes needs its Portuguese under the new text in `scripts/validity-page-pt.json`. A row that cites a work not cited before adds it, in full (authors, year, title, journal, volume, pages, DOI and the open data set used), to *References of the matrix*, at the end of the section, in the order of the authors; a work that no row cites any more leaves it.
- **Every scenario entry opens with two sentences:** in the scenario guide, in English and in Portuguese, the first paragraph of an entry says what the scenario shows and then, from **Look at** (**Olhe**), what to look at in the results. It has at most 50 words, a reader who does not follow the issues understands it, and it names no issue and no section of `MODEL-NOTES.md`; the parameters, measurements, comparisons and sources come in the paragraphs after it. A calibrated clone says the task it simulates, not only the scenario it was copied from. The same text goes to `scenario-texts_en.properties` and `scenario-texts_pt.properties`, which the list of the simulator shows. `ScenarioTextsTest` checks the format and that the texts match.
- **The reserves of the gate stay reserved:** the gate of the ankle profile ran on 2026-12-30, and its twelve measures are now compared. Do not compare ReMoto with a source of the reserves of [section 42.2 of the notes](docs/model-notes/calibration-and-person.md#422-the-list-of-measures), nor choose a value with it. A value chosen with a source of the list makes that source *tuned*, and it can no longer test the model. A new source of data gets its row in the inventory of section 42.1.
- **Data from public datasets follow their licence:** what may enter the repository from a public dataset, and with which citation, is in [section 8](#8-data-from-public-datasets-and-their-licences).
- **Public repo hygiene:** never commit secrets, correspondence, manuscripts, course materials or internal review notes (see [CONSTITUTION.md](CONSTITUTION.md#7-what-belongs-in-this-repository)).

## 3. Commit conventions

- **English, imperative or declarative subject line** that a reader can understand without opening the diff (e.g., `Core: guard leaky-charge threshold against zero tau`).
- **Explain why in the body, not what** — the diff already shows what changed. Record alternatives, reasoning and measurements when relevant.
- **One concern per commit:** keep behaviour changes, translations and golden-master regenerations in separate commits.
- If a commit changes simulation results, bump the engine version in the same commit and add a line to [CHANGELOG.md](CHANGELOG.md). Then compare the change with the equations of the guide (`docs/guide/equations/`, in both languages) and write the new version on the two pages: `EquationsPageTest` fails until they have it.
- Commits produced with assistance from Claude end with `Co-Authored-By: ...` as noted in [CONSTITUTION.md](CONSTITUTION.md#6-commits).

## 4. Pull request conventions

- **Target branch:** open pull requests against `master`.
- **Title and description in English:** explain the change, link the issue (`Closes #...` or `Refs #...`) and use the repository PR template (`.github/pull_request_template.md`).
- **Keep scope focused:** follow the single-concern rule so reviewers can verify invariants easily.
- **Green CI required:** `.github/workflows/ci.yml` runs `./mvnw -B verify` and `site-domain-test.mjs` on Linux, the `pyremoto` + `NwbExportPythonTest` suite, and the Windows portability check (the tests of `remoto-core` against the Linux-generated golden masters). It runs the parts that your files can affect (section 6).
- **Model or scenario changes:** explicitly note whether golden masters moved (and why) and confirm the new option defaults to off when not declared in a scenario.

## 5. Issues and pillar labels

For a question, or an idea that is not yet a task, use the [Discussions](https://github.com/remoto-simulator/remoto/discussions).

Choose the matching issue form in `.github/ISSUE_TEMPLATE/` when opening an issue:

- **Bug report** (`bug`)
- **New model or scenario feature** (`enhancement`, `modelo`)
- **Roadmap, documentation or tooling task**

Roadmap issues are tagged with one of the repository's pillar labels:

| Label | Pillar |
|---|---|
| `pilar-01` | Cross-validation of the Java and Fortran implementations |
| `pilar-02` | Motoneuron with continuous Hodgkin-Huxley kinetics |
| `pilar-03` | Bistability, spasticity and pathologies |
| `pilar-04` | Interoperability (`pyremoto`, Neo, NWB) |
| `pilar-05` | Autonomous calibration by Bayesian optimization |
| `pilar-06` | Multimodal EMG by spatial coupling |
| `pilar-07` | Small improvements and teaching scenarios |
| `pilar-08` | Postural control manifolds |
| `pilar-09` | Presynaptic inhibition |
| `pilar-10` | Source-code governance and collaboration |

Cross-cutting labels: `modelo` (touches numerical core and requires golden-master verification) and `coordenacao` (depends on agreement outside code).

## 6. What the CI checks, and how to run each check yourself

`.github/workflows/ci.yml` runs on every pull request and on every push to `master`. The job `scope` first chooses the parts to run, by the files changed since the last green run of the branch (in a pull request, since its base): a change of text only runs `build (resto)`, whose tests read the documentation and the site; one of the interface also runs `build (editor)` and `python`; and one of the engine, the scenarios, the build or anything that no rule names runs everything below. The rules are in `scripts/ci-scope.sh`. A release tag, the weekly run (Mondays, 06:00 UTC) and *Run workflow* run every part on both systems. Each row is a job; the command is the one to run locally to reproduce a failure.

| Job | Runs on | What it checks | Run it locally |
|---|---|---|---|
| `build` | Linux | Build and tests of the four modules, in five jobs that run at the same time: `build (core-1)`, `(core-2)` and `(core-3)`, the tests of `remoto-core`; `build (editor)`, the two classes that sweep every screen of the editor; and `build (resto)`, the other tests of `remoto-storage`, `remoto-web` and `remoto-cli`; the site helper; and that the page of the validity matrix can be built | `./mvnw -B verify`, or a part as the CI runs it, such as `sh scripts/ci-tests.sh core-1`; `node scripts/site-domain-test.mjs`; and `node scripts/validity-page.mjs --check` |
| `python` | Linux | `pyremoto` over the command-line runner, and the NWB export of the server | the commands under *Python* in section 1 |
| `portabilidade` | Windows: the three parts of `remoto-core` when the engine can be affected, and `editor` and `resto` only on release tags, once a week and on demand; macOS arm64 in its own workflow, `macos.yml`, on release tags, once a week and on demand, so that a missing macOS machine does not turn the CI red | The same build and tests, in the same parts, against the references generated on Linux: a difference is a break of bit-for-bit reproducibility | `./mvnw -B verify` on that system |

The scientific reference scenarios are part of `./mvnw -B verify`, in `remoto-core`:

- **`PublicScenariosTest`** runs every scenario in `scenarios/` for 40 ms, checks that the outputs are sane (no NaN, no negative force, no spike outside the simulated window) and compares the SHA-256 of all outputs with `public-scenarios.properties`. A new public scenario fails until its reference is recorded.
- **`LegacyEngineTest`** and its reference `golden-master.properties` do the same for the 30 configurations of the original database, and for three of them (17, 24 and 42) also with the EMG and with every output switched on.
- **Characterization tests** pin behaviours with measured numbers (firing rates, forces, reflex amplitudes); their Javadoc says which behaviour and why, and points at [MODEL-NOTES.md](MODEL-NOTES.md).

To run one deterministic scenario by hand and compare two runs:

```bash
./mvnw -B -q -pl remoto-cli -am package -DskipTests
java -jar remoto-cli/target/remoto-cli.jar run scenarios/legacy-soleus-contraction.json -o out-a --duration-ms 200
java -jar remoto-cli/target/remoto-cli.jar run scenarios/legacy-soleus-contraction.json -o out-b --duration-ms 200 --threads 1
diff -r out-a/results out-b/results
```

Each `manifest.json` records the engine version and the seed, and `diff` prints nothing: the result files are identical byte for byte, whatever the number of threads. Leave `--duration-ms` out to run the scenario at its full length.

### The libraries of Maven in the CI

Every workflow takes Java and the libraries from one action, `.github/actions/maven`. It restores what earlier runs downloaded, and tells Maven to ask the copy of Maven Central that Google keeps for a file that Maven Central refused; Maven itself is downloaded in the same way. The parts `core-3` and `resto` save the set after their tests pass, when a `pom.xml` changed. A new workflow uses this action, and not `cache: maven` of `setup-java`, which keeps an incomplete set (issue #206). None of this applies to a build on your computer.

### The weekly check at full duration

`.github/workflows/full-duration.yml` runs once a week (Mondays, 07:00 UTC) and on demand (*Run workflow*), apart from the CI: it does not run on a push, on a pull request or on a release tag, and the release script does not read it.

| Job | Runs on | What it checks | Run it locally |
|---|---|---|---|
| `scenarios`, parts `1/4` to `4/4` | Linux and Windows | **`FullDurationScenariosTest`**: every scenario in `scenarios/` at the duration it declares (453 simulated seconds in all), and the SHA-256 of its outputs against `full-duration-scenarios.properties` | `./mvnw -B -pl remoto-core test -Dtest=FullDurationScenariosTest -Dremoto.full=true -Dremoto.full.shard=1/4` (leave the shard out for the whole catalog, or give `-Dremoto.full.only=<id>,<id>` for some scenarios) |
| `scenarios`, part `bistability` | Linux and Windows | **`BistabilityFullDurationTest`**: what the documentation claims about `legacy-bistability` over its 8 s. With `gammaCa` = 0.3, motoneurons fire at the trough between the two cycles and in the last second, with no command; with 0.05, nobody fires at the trough nor after the command ends | `./mvnw -B -pl remoto-core test -Dtest=BistabilityFullDurationTest -Dremoto.full=true` |

Without `-Dremoto.full=true` both tests are skipped, so `./mvnw -B verify` does not pay for them. The time and the memory of each run are in the summary of each job of the workflow, and in `remoto-core/target/full-duration/cost.csv` of a local run; a run needs little memory (the stored series go to disk while it lasts) and a few gigabytes of temporary disk for the longest scenarios.

The full-duration references follow the rule of the 40 ms ones. They are generated on Linux (the workflow, with *print* ticked, writes `references.properties` in the artifact `full-duration-hashes-ubuntu-latest-*`) and checked on Linux and Windows. A line of `full-duration-scenarios.properties` changes only in the commit of an engine correction that changes results on purpose, the one that changes the engine version and adds the line under *Results changed* in the CHANGELOG; a new public scenario gets its line in the commit that adds it.

### The weekly look at the security advisories

`.github/workflows/advisories.yml` runs once a week (Mondays, 06:30 UTC) and on demand. It lists the libraries of the JARs and of the pages, and looks each one up in [osv.dev](https://osv.dev). The run is red when one of them has an advisory, and the log says which one, what it is about and the version with the fix. No push or release waits for it. To run it locally:

```bash
./mvnw -B compile dependency:list -DincludeScope=runtime -DappendOutput=true -DoutputFile="$PWD/target/libraries.txt"
python scripts/advisories.py target/libraries.txt
```

`-DappendOutput=true` adds to the file, so delete it before running again. The way out is a newer version of the library; Spring Boot sets the version of most of them. When no release has the fix and the advisory does not reach ReMoto, it goes in `ACCEPTED`, in the script, with the reason. A folder new in `static/vendor` needs its npm name in the same script.

When this workflow is red:

1. Read the assertion message of the job: it names the scenario and says what the failure means.
2. For a hash that differs, download the two artifacts of the job: `full-duration-hashes-*` has the hash of each output (`outputs/<scenario>.sha256`), and `full-duration-outputs-*` has the outputs of the scenario that differed, one gzip file each. Run the same scenario on the last commit whose weekly run was green (`-Dremoto.full.only=<id> -Dremoto.full.keep=true`) and compare the two `outputs/<id>.sha256`, then the files of the outputs that differ.
3. If only one system is red, bit-for-bit reproducibility broke on it: that is a defect, never a reason to record a second reference.
4. Open an issue with the matching pillar label and link the commit or pull request that introduced the difference. Do not regenerate the reference to make the run green, and do not loosen a claim of `BistabilityFullDurationTest`: a reference changes only for a result change that was meant, reviewed as section 7 asks.

A red job names the test and prints the assertion message, which says what the failure means. If the failure is a real defect that the change did not cause, open an issue with the matching pillar label and link it from the pull request instead of weakening the test.

## 7. Review of changes to models, parameters and calculations

A change that can move a simulated number gets two reviews, and the pull request must show both.

**Technical review** (any maintainer): the invariants of section 2 hold. The checklist in the pull request template is filled in, the CI is green on Linux and Windows, any regenerated reference is in its own commit with the reason written in the reference file, and the engine version and *Results changed* in [CHANGELOG.md](CHANGELOG.md) were updated if a published result moved.

**Scientific review** (an author of the model, or a researcher the authors name): the change is right as physiology and as modelling, which no test can decide. The pull request description must give the reviewer what is needed to judge it:

1. **The source**: the paper, equation, thesis section or original code the change implements, with page or equation number.
2. **The decision, if there is one**: a parameter value the source does not give, a choice between published values, a formula clamped or left unclamped. Section 3 of [CONSTITUTION.md](CONSTITUTION.md) reserves these decisions to the authors of the model; name the choice and who made it.
3. **The measurement**: what was run, on which scenario and seed, and the numbers before and after. A claim about behaviour without a measurement is a hypothesis, and is written as one.
4. **The test that pins it**: a characterization test with those numbers, and a section in the [model notes](MODEL-NOTES.md) when the behaviour is likely to surprise a reader.

The scientific reviewer records the outcome as an approving review or a comment on the pull request, so the decision stays with the change in the history. A change to the site, the interface, the tooling or the documentation that cannot move a number needs only the technical review.

## 8. Data from public datasets and their licences

ReMoto is compared with public datasets of people and animals (the plan is issue #103). What enters this repository from them depends on the licence of each dataset:

- **Every dataset a comparison uses has a record in [`datasets/`](datasets/):** where it comes from, what was read, the licence as checked, and the hashes of the files that were read. No file of a dataset is committed here; the record says where to download it.
- **Derived data enter the repository only from datasets under CC0 or CC BY 4.0, and with the citation.** Derived data are what is computed from the files of a dataset and kept as data: a series a scenario imposes, a curve, a table of targets. The citation (the authors, the year, the DOI or the address of the deposit, and the licence) goes with the data, in the description of the scenario or the comment of the table, as well as in the record of the dataset. Examples: the series of the ankle that `legacy-spindle-ramp-stretch` imposes (Blum et al., 2017, CC0) and that of `legacy-ankle-perturbations` (van 't Veld et al., 2021a, CC BY 4.0), and the table `PEOPLE` of `python/examples/ankle_emg_spectrum.py` (de Freitas and Kohn, 2024, CC BY 4.0).
- **A dataset that declares no licence serves only for comparison.** Neither its files nor data derived from them are redistributed without the permission of its authors: the model notes may give the result of a comparison and the summary numbers it rests on, never a series, a curve or a table drawn from the files. Its record says *Not redistributed*; today that is Orssatto et al. (2021), Takahashi et al. (2024) and Caillet et al. (2022).
- **The licence is the one in the DataCite record of the DOI**, read from the record or from the page of the deposit, not the licence field of the figshare API, which comes back null for some records that declare CC BY 4.0 (Krenn et al., 2026). When the record of a collection is empty and its files declare a licence, the licence of the files read counts, and the record of the dataset says where it was read (van 't Veld et al., 2021a).
- **A row of the validity matrix names the licence of its reference**, in its column *Reference (licence)*.
