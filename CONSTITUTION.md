# Constitution

Rules this repository holds itself to. They exist because each one was learned the hard way: every
section below names the concrete thing that went wrong, or could go wrong, when the rule is not
followed. Read it before a first contribution, and when a rule gets in the way, change the rule here
rather than working around it silently.

## 1. Language: English

**Everything a reader outside Brazil might read is written in English.** That means commit messages,
Javadoc and code comments, identifiers, documentation, the README, scenario names and descriptions,
and anything posted to issues or pull requests.

The reason is reach. ReMoto is cited in the international literature and the simulator is used by
people who do not read Portuguese; a commit message or a Javadoc that explains *why* a decision was
made is worth nothing to a reader who cannot read it.

**The current state is mixed, and that is acknowledged rather than hidden.** At the time this file
was written, most Javadoc in `remoto-core` was in Portuguese (about 124 of 227 files under `main`,
and 84 of 95 under `test`), and so were essentially all commit messages. The rule therefore applies
in two speeds:

- **New and modified code is English.** If you touch a class, its Javadoc leaves your hands in
  English. This includes test method names.
- **Existing Portuguese text is translated in dedicated commits**, not opportunistically mixed into
  behaviour changes, so that a diff is either a translation or a change — never both at once, where
  a reviewer cannot tell them apart.

Three deliberate exceptions:

- **The user interface is bilingual by design**, English and Portuguese, and its message bundles
  stay that way. The editor screens and the results menus are translated from the English labels of
  the original site — the ones the papers cite —, which stay as the keys of the translation.
- **Private working material is not bound by this rule.** See section 7.
- **The issues written so far are in Portuguese**: #2 to #75, those of the 2026 modernization and of
  the reviews of its releases, comments included. They are kept as they were written; new issues
  follow the rule.

## 2. Reproducibility is a contract, not an aspiration

**The same scenario, with the same seed and the same engine version, must produce byte-identical
output on any architecture.** This is tested in CI on Linux and Windows on every push that
changes more than the documentation, the interface or the Python package, and, whatever changed, on
every release tag and once a week, on macOS arm64 too.

- **Use `StrictMath` or the exponential of the core, never `Math`, in the simulation core.** `Math.pow`
  and `Math.exp` are allowed 1 to 2 ulp of error with a platform-specific implementation, and the JVM
  uses architecture intrinsics. Before the migration, the engine suite scored 59/59 on x86-64 and
  50/59 on arm64. The migration cost 11.8% in simulation time and that price is paid on purpose.
- **A function of our own needs two things: only plain arithmetic, and a test of its exact bits on
  the three systems.** Since Java 17 additions, multiplications and divisions of `double` give the
  same bits on every machine. `Exponential.exp` (engine `exp1`, issue #253) is the one there is, for
  the channels and the synapses, and `ExponentialTest` holds its bits. `Math.fma` and the vector
  instructions stay out until a measure shows that they are worth a rule of their own.
- **A red suite after a code change is not platform noise.** Do not re-run hoping for green. The
  reproducibility contract means a difference is a real difference.
- **Regenerating golden-master references is a deliberate act.** It happens in a single commit that
  touches nothing else, and **the reason is written into the reference file itself**, next to the
  values, so that a reader a year later knows why the numbers moved.

## 3. Fidelity to the original model comes before improving it

This is a modernisation of a published simulator. Published results were produced with the original
behaviour, including where that behaviour is surprising or wrong.

- **When the original surprises, reproduce it and pin it with a characterization test** whose
  Javadoc shows the arithmetic and says where the behaviour comes from. Do not silently fix it. A
  test that pins a known-odd behaviour must say so, so that a future contributor who "fixes" it sees
  a failure that explains itself.
- **A change that requires a modelling decision is not a maintenance decision.** Choosing a
  parameter value that the original never recorded, clamping a formula that the source left
  unclamped, or picking which of several published values applies — these belong to the authors of
  the model. Document the finding, name the choice that has to be made, and leave the behaviour
  alone.
- **Do not change the integration step casually.** The default is 0.05 ms with fourth-order
  Runge-Kutta, which is the value of the published work. Lowering it does not make a hybrid system
  more accurate on its own, and it invalidates parameters that were fitted with it.
- **A defect of implementation is corrected in the `legacy` engine; a different model gets a new
  engine id.** The two are not the same kind of change. Charge lost when two synaptic events share
  an integration step is a defect: nobody would choose it, so it is fixed where it is. An
  integrate-and-fire motoneuron is another model: someone may want either one, so it is added under
  a new id, with its own version string and a written table of what it deliberately does not do,
  and the `engine` field of the scenario selects it. A correction that needs a modelling decision
  is neither of these. It stays a question for the authors, as the bullet above says.
- **Every correction that changes the output is deliberate, versioned and recorded.** It changes
  the engine version in the same commit, it gets a line in `CHANGELOG.md` saying what moved and by
  how much, and the references are regenerated as section 2 requires. Without the version change,
  two runs that record the same engine give different results, and the record stops meaning
  anything.
- **The published behaviour is kept by the archived releases, not by freezing the branch.**
  Release 4.0.0, deposited on Zenodo, is the engine as the published work used it, and whoever
  needs those numbers runs that release. What is owed to a reader is reproducibility of an archived
  release. A `master` that could never correct a defect would carry every inherited defect into
  every later version.
- **This was first decided the other way, and reversed on evidence.** For a few hours this section
  said that no correction goes into `legacy` and that all of them belong to a second engine. The
  two corrections that prompted the rule were already in `legacy`, with their references
  regenerated, and separating them would have meant two sets of references and a flag through the
  core so that someone could select a defect. Separating later stays cheap, because the corrections
  are small and the earlier references are in the history, if the authors ask for the published
  behaviour to be selectable in the same build.


## 4. Tests carry the reason, not just the assertion

- **Every characterization test says in its Javadoc what it pins and why**, with the measured
  numbers. What does not fit in a Javadoc goes to [MODEL-NOTES.md](MODEL-NOTES.md), and the
  test points at the section.
- **Assertion messages state what a failure means**, not what was expected. "If this fails, someone
  clamped the force at zero, and that is a conversation" is useful; "expected 0.35" is not.
- **Do not freeze today's numbers as tolerances when today's state is not known to be correct.**
  Pin the property that must hold — that a set of output series does not depend on the integration
  step, say — and leave the values free. A tolerance around an unvalidated number turns the current
  state into the specification.
- **A test that passes without running is worse than no test.** `-Dtest=A+B` is not surefire syntax,
  and with `failIfNoSpecifiedTests=false` it runs nothing and exits 0. Always check that the test
  count is non-zero.

## 5. Measure before claiming

- **Never conclude from one or two samples.** Scenario output varies with the seed by as much as the
  effect being measured. `remoto converge` takes `--seeds` for this reason, and a claim about a
  trend needs enough runs that the spread is visible.
- **A claim of absence requires having looked everywhere.** "This parameter is not stored anywhere"
  is only true after checking every place that writes it — a value absent from a database column can
  live in a settings map applied on top of it.
- **Check exit status correctly.** After a pipe, `$?` is the status of the last command in the
  pipeline, not of the build: use `${PIPESTATUS[0]}`. A build that failed can still leave class
  files behind, and tests will then run against stale or broken code.
- **Never run a Maven build while a jar from this project is running.** The build overwrites the jar
  under it. Copy the jar elsewhere if a long measurement has to run during a build.

## 6. Commits

- **English, in the imperative or as a statement of what changed**, with a subject line that a
  stranger can read without the diff.
- **The body says why, not what.** The diff already says what. If a decision was made, the body
  records the alternatives and the reason, and the measurement that settled it when there was one.
- **One concern per commit.** A behaviour change, a translation and a reference regeneration are
  three commits, not one.
- **Never commit files that may hold secrets** — `.env`, credentials, deploy keys, local settings.
- **Commits made with assistance from Claude end with the attribution line**
  `Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>`, so that the record is honest about how
  the work was produced.
- **Public history is append-only in practice.** Rewriting it is possible only while nothing has
  been cloned, it invalidates every commit hash, and it is done — if at all — as an explicit,
  announced decision, never as cleanup.

## 7. What belongs in this repository

This repository is public. It holds **the simulator and the documentation of what the simulator
does**: code, tests, public scenarios, the model notes, deployment configuration without secrets.

It does **not** hold working material that happens to live alongside the work:

- correspondence, including reports addressed to named people and drafts of messages to them;
- manuscripts, theses and course material;
- evidence and intermediate measurements from internal review work;
- notes that assess other people's published work before they have seen the assessment.

Those live in the private companion repository, `remoto-aux`. The test for which side something
belongs on is not whether it is sensitive, but whether it documents the simulator or documents a
conversation. A finding about the model, written neutrally and verifiable by running the code, is
documentation and belongs here. The same finding, addressed to a colleague and framed as a question
to them, is correspondence and does not.

### 7.1 The history was rewritten once, and three consequences are deliberate

On 2026-11-29 the published history was rewritten to remove two directories that had been moved to
`remoto-aux`: `campanha/` (internal review material, including a report addressed to named
colleagues) and `paper/` (an unpublished manuscript). Fourteen already-merged branches were deleted
and `master` was force-pushed. The rewrite changed every commit identifier from 2026-11-28 onward;
`remoto-aux/campanha/mapa-de-commits-29-11.tsv` maps old to new.

Three things look like mistakes and are not. Do not "fix" them without reading this:

1. **The tag `v4.0.0` points at a pre-rewrite commit, on purpose.** Zenodo archives each
   release, and the deposit records `isSupplementTo
   https://github.com/remoto-simulator/remoto/tree/v4.0.0`. Rewriting that tag would make the DOI point
   at a tree that differs from the archived zip, breaking the citation record. The tag does not
   contain `campanha/`, so leaving it costs nothing that the rewrite was meant to achieve.

2. **Never merge a branch based on pre-rewrite history into `master`.** A merge brings the
   ancestors along, which would silently restore the removed directories and undo the rewrite. Use
   `git cherry-pick`, or `git rebase --onto master <old-base> <branch>`. The one branch in that
   situation, `inventario/modelos-remoto-core`, was resolved by moving its single file to
   `remoto-aux` and deleting the branch.

3. **`paper/` is still reachable and that is not an oversight.** It survives in thirteen
   `refs/pull/N/head` refs, which GitHub maintains and a push cannot delete or rewrite, and in the
   two Zenodo deposits, which are immutable by design. Removing it from the Git history was worth
   doing for tidiness; it was never going to make the manuscript unpublished. `campanha/`, by
   contrast, was created after both releases and never entered a pull request, so for it the
   removal is complete.

A rewrite of published history is a last resort, not a tool. It invalidates every clone and every
commit identifier anyone has written down. The reason it was acceptable here is narrow: the
repository had no forks, no stars and no watchers, the exposure was two days old, and the content
was correspondence that should not have been committed in the first place. The durable lesson is
the one in section 7 — decide which side something belongs on *before* committing it.

## 8. The public interface is a promise

- **No login and no personal data.** A browser area identified by a cookie, deleted after 30 days
  of disuse. Anything that would require storing personal data needs a better reason than
  convenience.
- **The public scenarios are a reference set**, and the names and labels the published papers
  cite do not change without a migration path for people following those papers.
- **Where a public scenario came from says whether its values may change** (decided by the
  maintainer on 30 December 2026, issue #269). The field `origin.source` of its file has it.
  - **Those published before 4.0.0 do not change.** They are 41: 19 of the original database
    (`ReMoto`), 16 of projectFR (`projectFR, ...`) and 6 of ReMoto_AIDP (`ReMoto_AIDP, S0` to `S2`).
    Other people compare their results with them. A better value, a new version of a profile and an
    option of the engine do not enter them. A correction of the engine still reaches them, with a
    new engine version (section 3). If it gives a key of the file another meaning, the file is
    written again only so that the scenario keeps what it had, as in issue #241.
  - **Those added in 4.0.0 or after it may change**, without a migration path, because ReMoto 4 has
    not been formally announced yet. Their source starts with `ReMoto 4`, or is `ReMoto_AIDP` with
    the number of an issue. No option and no second scenario is made only to keep one of them as it
    was: the scenario is corrected.
  - **`CHANGELOG.md` names each scenario whose results changed**, and the references of the tests are
    made again as section 2 requires.
  - **The prefix `legacy-` is not the criterion.** Some of the scenarios that may change have it too.
- **Scenario behaviour is covered by golden-master tests**, so a change in what a public scenario
  produces is always visible in a diff.

## 9. The specification is the golden master, not a document

**Do not write retrospective specifications for the model code.** The original program is the
specification of this port, and the golden masters are that specification in executable form. A
prose document cannot outrank a digest: it can only agree with it or be wrong.

- **For a port whose contract is fidelity (section 3), a written specification has no honest
  form.** It must choose between describing the intended model and describing the code, and the two
  differ on purpose — the refractory gate is written one way in the motoneuron and another in the
  interneuron, the Mileusnic chain-fibre gains are never assigned, `DistributionMomentsMuscle`
  never computed force. A document that describes the intended model is false; one that describes
  the code is a transcription with no authority. Those behaviours belong in
  [MODEL-NOTES.md](MODEL-NOTES.md), as findings with the arithmetic shown, not in a specification
  that pretends to govern them.
- **Specification-first applies only where there is no original to characterize**: a new engine
  id, a data-driven mechanism, the Python client. There, write the contract — and, for a new
  engine, the table of what it deliberately does not support — before the implementation, because
  nothing else can decide what correct means.
- **The specification this project actually lacks is a strict scenario schema.** Its absence
  produces silent error rather than a failure: a misspelled name runs with the default and reports
  success. The names are now strict. The validator refuses a table, a column or a key of the
  settings that the engine does not read, and a batch parameter on a settings path that does not
  exist, and the known names are derived from what the engine reads, not listed by hand
  (`LegacyJson.problems`). The entries of the maps of the settings, a "nucleus:type" or a nerve,
  are checked against the tables of the scenario as the engine assembles them.
  The simulation core has no runtime dependencies, so strictness there is hand-written or enforced
  in the layer above it; that is a design choice to make deliberately.
- **Prose that states a number about the code should fail a test when it is wrong.** A
  specification that only a human compares against reality drifts, and drifted documentation is
  more dangerous than none, because it is trusted. Where a document claims a count, a limit or a
  measured gain, prefer an assertion that the CI checks over a sentence that nobody re-reads.

## 10. Versions are released, not drifted into

Release 4.0.0 was tagged while the pom still said `4.0.0-SNAPSHOT`, and the archive on Zenodo
carries that label for good. Master then kept the same label through three changes of results, and
every push went to the public server. These rules exist so that the version a reader sees always
means one thing. The procedure is in [RELEASING.md](RELEASING.md).

- **Two numbers, two jobs.** The software version in the pom says whether the interface stayed
  compatible — scenario format, REST API, command line. The engine version says whether two results
  can be compared (sections 2 and 3). Neither stands in for the other.
- **Production runs tagged releases, and nothing else.** A push to `master` runs the tests; a tag
  `vX.Y.Z` deploys. Whatever someone used on the public server can be named, cited and rebuilt.
- **Between releases, `master` carries the next version with `-SNAPSHOT`.** The release commit is
  the only commit with an exact version, and the next commit opens the next SNAPSHOT on the same
  day. The CI refuses to deploy a tag that is not exactly the version in the pom, or any SNAPSHOT.
- **A patch release never changes a simulation result.** Any change of results makes the release
  at least minor, so that the last digit alone always means "your numbers still hold".
- **Release small and often.** A release that can be described in a few lines of the changelog can
  be cited; one that bundles many changes of results cannot be explained.
- **Tests read versions from the build, never as literals.** A test that expected "4.0" turned
  `master` red at the bump to 4.1.0-SNAPSHOT, for a reason unrelated to what it checked. If a test
  needs the version, it asks the build for it.

## 11. Every change to the simulator starts from an issue

Changes to the simulator are made only from a specification written in an issue. The issue says
what is wrong or missing, what the change must do and how to know it is done (its "done when" list);
the work implements that, and nothing beyond it. Work started from a conversation, a hunch or a
finding in passing used to grow scope silently, and a reader of the history could not tell what a
commit was meant to achieve, nor whether it achieved it.

- **What counts as the simulator**: the code of every module (`remoto-core`, `remoto-storage`,
  `remoto-web`, `remoto-cli`, the Python client), the public scenarios, the data the engine reads,
  the scenario format, the REST API and the command line. A correction of wording in documentation
  that changes no behaviour needs no issue.
- **The issue comes first and is the specification.** It is written, and agreed on, before the
  implementation starts. If the work shows that the specification is wrong or incomplete, the issue
  is updated first, saying what changed and why, and the work follows the updated text.
- **Findings outside the issue become issues of their own**, not extra changes in the same work.
- **Every commit names its issue** (`(#123)` in the subject), and the issue is closed only when each
  item of its "done when" list is met, with a comment that says where.
