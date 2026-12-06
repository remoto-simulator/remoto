# Contributing to ReMoto

Welcome. This page gets you from a fresh clone to a green test suite and summarizes the invariants and conventions that govern changes to ReMoto. Read [CONSTITUTION.md](CONSTITUTION.md) for the full rationale behind these rules.

## 1. Clone, build and test

**Requirement:** JDK 25. Maven is downloaded automatically by the Maven Wrapper (`./mvnw`, or `mvnw.cmd` on Windows). Python 3.12+ is needed only if you touch `python/` or NWB export.

```bash
git clone https://github.com/rogeriocisi/remoto.git
cd remoto

# Build all four modules (core, storage, web, cli) and run the full Java test suite
./mvnw -B verify

# Check the project site contact-domain helper (requires Node 18+)
node scripts/site-domain-test.mjs
```

On Windows PowerShell, use `.\mvnw.cmd -B verify`.

### Python (`pyremoto`) and NWB export

If your change affects CLI outputs, the REST API or `python/`:

```bash
./mvnw -B -q -pl remoto-cli -am package -DskipTests
pip install "./python[test]"
REMOTO_JAR=remoto-cli/target/remoto-cli.jar pytest python
REMOTO_TEST_PYTHON=python ./mvnw -B -q -pl remoto-web -am test "-Dtest=NwbExportPythonTest"
```

### Run locally

Start the embedded server (serves both the descriptive site at `/` and the simulator at `/simulator/` on port `8081` by default):

```bash
scripts/start.sh        # Linux, macOS, Git Bash (Windows: scripts\start.cmd or .\scripts\start.ps1)
```

Never run a Maven build while a JAR from this repository is running; it overwrites the JAR underneath it.

## 2. Core invariants

Every contribution must preserve two invariants:

1. **Published models remain reproducible bit for bit.**
   - A scenario run with the same configuration, random seed and engine version must produce byte-identical output across Linux, Windows (`x86-64`) and macOS (`arm64`), and with any `--threads` count.
   - Use `StrictMath` — never `Math` — in `remoto-core` so transcendental functions do not vary across architectures.
   - Public scenario outputs are pinned by characterization and golden-master tests (`remoto-core` and `remoto-web`). A failing test is a real difference, never platform noise.
   - Implementation defects in the `legacy` engine are fixed deliberately with an engine-version bump, an entry in [CHANGELOG.md](CHANGELOG.md) (under *Results changed*) and a dedicated commit regenerating golden-master references with the reason written into the reference file. Archived releases (such as `v4.0.0` on Zenodo) preserve earlier published numbers.
2. **Every new feature or model option is off by default and selectable by the scenario.**
   - A scenario JSON that does not enable a new mechanism must behave identically to before, keeping all 46 public scenarios reproducible as the simulator grows.
   - New model choices (for example continuous channels, conduction block or alternative twitch/spindle models) are exposed through the scenario schema and editor without changing the default behaviour when omitted.

Additional rules from [CONSTITUTION.md](CONSTITUTION.md):

- **Language:** code identifiers, Javadoc, code comments, commit messages, documentation (`README.md`, `CONTRIBUTING.md`, `MODEL-NOTES.md`), issues and pull requests are written in **English**. Existing Portuguese Javadoc in untouched legacy files is translated only in dedicated commits. The user interface and guide pages (`docs/`) are bilingual (English and Portuguese).
- **Tests explain why:** characterization tests document the measured numbers and link to [MODEL-NOTES.md](MODEL-NOTES.md); assertion messages explain what a failure means.
- **Public repo hygiene:** never commit secrets, correspondence, manuscripts, course materials or internal review notes (see [CONSTITUTION.md](CONSTITUTION.md#7-what-belongs-in-this-repository)).

## 3. Commit conventions

- **English, imperative or declarative subject line** that a reader can understand without opening the diff (e.g., `Core: guard leaky-charge threshold against zero tau`).
- **Explain why in the body, not what** — the diff already shows what changed. Record alternatives, reasoning and measurements when relevant.
- **One concern per commit:** keep behaviour changes, translations and golden-master regenerations in separate commits.
- If a commit changes simulation results, bump the engine version in the same commit and add a line to [CHANGELOG.md](CHANGELOG.md).
- Commits produced with assistance from Claude end with `Co-Authored-By: ...` as noted in [CONSTITUTION.md](CONSTITUTION.md#6-commits).

## 4. Pull request conventions

- **Target branch:** open pull requests against `master`.
- **Title and description in English:** explain the change, link the issue (`Closes #...` or `Refs #...`) and use the repository PR template (`.github/pull_request_template.md`).
- **Keep scope focused:** follow the single-concern rule so reviewers can verify invariants easily.
- **Green CI required:** `.github/workflows/ci.yml` runs `./mvnw -B verify` and `site-domain-test.mjs` on Linux, the `pyremoto` + `NwbExportPythonTest` suite, and the Windows portability check (`./mvnw -B verify` against the Linux-generated golden masters).
- **Model or scenario changes:** explicitly note whether golden masters moved (and why) and confirm the new option defaults to off when not declared in a scenario.

## 5. Issues and pillar labels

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

`.github/workflows/ci.yml` runs on every pull request and on every push to `master`. Each row is a job; the command is the one to run locally to reproduce a failure.

| Job | Runs on | What it checks | Run it locally |
|---|---|---|---|
| `build` | Linux | Build and tests of the four modules (`remoto-core`, `remoto-storage`, `remoto-web`, `remoto-cli`), and the site helper | `./mvnw -B verify` and `node scripts/site-domain-test.mjs` |
| `python` | Linux | `pyremoto` over the command-line runner, and the NWB export of the server | the commands under *Python* in section 1 |
| `portabilidade` | Windows on every run; macOS arm64 on release tags, once a week and on demand | The same build and tests against the references generated on Linux: a difference is a break of bit-for-bit reproducibility | `./mvnw -B verify` on that system |

The scientific reference scenarios are part of `./mvnw -B verify`, in `remoto-core`:

- **`PublicScenariosTest`** runs every scenario in `scenarios/` for 40 ms, checks that the outputs are sane (no NaN, no negative force, no spike outside the simulated window) and compares the SHA-256 of all outputs with `public-scenarios.properties`. A new public scenario fails until its reference is recorded.
- **`LegacyEngineTest`** and its reference `golden-master.properties` do the same for the 30 configurations of the original database, and for three of them (17, 24 and 42) also with the EMG and with every output switched on.
- **Characterization tests** pin behaviours with measured numbers (firing rates, forces, reflex amplitudes); their Javadoc says which behaviour and why, and points at [MODEL-NOTES.md](MODEL-NOTES.md).

To run one deterministic scenario by hand and compare two runs:

```bash
./mvnw -B -q -pl remoto-cli -am package -DskipTests
java -jar remoto-cli/target/remoto-cli.jar run scenarios/remoto-17-default-soleus-contraction.json -o out-a --duration-ms 200
java -jar remoto-cli/target/remoto-cli.jar run scenarios/remoto-17-default-soleus-contraction.json -o out-b --duration-ms 200 --threads 1
diff -r out-a/results out-b/results
```

Each `manifest.json` records the engine version and the seed, and `diff` prints nothing: the result files are identical byte for byte, whatever the number of threads. Leave `--duration-ms` out to run the scenario at its full length.

A red job names the test and prints the assertion message, which says what the failure means. If the failure is a real defect that the change did not cause, open an issue with the matching pillar label and link it from the pull request instead of weakening the test.

## 7. Review of changes to models, parameters and calculations

A change that can move a simulated number gets two reviews, and the pull request must show both.

**Technical review** (any maintainer): the invariants of section 2 hold. The checklist in the pull request template is filled in, the CI is green on Linux and Windows, any regenerated reference is in its own commit with the reason written in the reference file, and the engine version and *Results changed* in [CHANGELOG.md](CHANGELOG.md) were updated if a published result moved.

**Scientific review** (an author of the model, or a researcher the authors name): the change is right as physiology and as modelling, which no test can decide. The pull request description must give the reviewer what is needed to judge it:

1. **The source**: the paper, equation, thesis section or original code the change implements, with page or equation number.
2. **The decision, if there is one**: a parameter value the source does not give, a choice between published values, a formula clamped or left unclamped. Section 3 of [CONSTITUTION.md](CONSTITUTION.md) reserves these decisions to the authors of the model; name the choice and who made it.
3. **The measurement**: what was run, on which scenario and seed, and the numbers before and after. A claim about behaviour without a measurement is a hypothesis, and is written as one.
4. **The test that pins it**: a characterization test with those numbers, and an entry in [MODEL-NOTES.md](MODEL-NOTES.md) when the behaviour is likely to surprise a reader.

The scientific reviewer records the outcome as an approving review or a comment on the pull request, so the decision stays with the change in the history. A change to the site, the interface, the tooling or the documentation that cannot move a number needs only the technical review.
