## Summary

<!-- What does this pull request change and why? -->

Closes #

## Invariants checklist

- [ ] **Reproducibility:** simulation core uses `StrictMath` or `Exponential.exp` (never `Math`), and outputs remain identical across threads and architectures.
- [ ] **Off by default:** any new model/feature is disabled by default and explicitly selected by the scenario JSON; the existing public scenarios keep their behaviour unless intentionally updated.
- [ ] **Golden masters / engine version:** if simulation results changed, the engine version was bumped, [CHANGELOG.md](CHANGELOG.md) was updated under *Results changed*, and golden-master references were regenerated in a dedicated commit.
- [ ] **Validity matrix:** a comparison of a measure with data adds or updates its row in [the validity matrix](MODEL-NOTES.md#the-validity-matrix), with its origin: whether a value was chosen with it.
- [ ] **Language:** new or modified code, Javadoc, comments and docs follow English conventions (bilingual UI/guide updates included where applicable).
- [ ] **Checks:** `./mvnw -B verify` and `node scripts/site-domain-test.mjs` pass locally (and `pytest python` / `NwbExportPythonTest` if `python/` or outputs were touched).
