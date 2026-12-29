package br.remoto.storage.run;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Metadados de uma execução, gravados em {@code runs/<runId>/manifest.json}. Com a cópia da
 * configuração ({@code config.json}), a seed e a versão do motor, a execução é reprodutível.
 *
 * <p>{@code imported} is {@code true} for a run brought back from an exported .zip, and absent
 * otherwise (it is not written when null, so the manifests of other runs do not change). Its
 * scenario may belong to another area, and the page must not call it deleted (issue #72, S37).
 *
 * <p>{@code batchId} groups the runs of a batch of repetitions, the same scenario with the seeds
 * of {@code remoto sweep --seeds} (issue #76); absent, and not written, for a run on its own.
 *
 * <p>{@code subjectSeed} is the seed of the subject of the scenario (its settings "subjectSeed",
 * issue #123), which the draws of the build follow while {@code seed} keeps those of the trial; it
 * tells two runs of different subjects apart without opening the scenario. Absent, and not written,
 * for a scenario without one, so the manifests of the other runs do not change.
 *
 * <p>{@code without} has the groups of outputs that the run did not save (issue #255), by the names of
 * {@code br.remoto.core.engine.OutputGroup}: {@code force}, {@code emg}, {@code membrane}. Absent, and not
 * written, for a complete run. The outputs that are there have the bits of the complete run.
 */
public record RunManifest(
        String runId,
        String ownerId,
        String scenarioId,
        String scenarioName,
        String scenarioSha256,
        long seed,
        String engineVersion,
        RunStatus status,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt,
        String error,
        boolean pinned,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean imported,
        @JsonInclude(JsonInclude.Include.NON_NULL) String batchId,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long subjectSeed,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<String> without) {

    public RunManifest {
        // a run that left nothing out has no field, whichever way it is said
        without = without == null || without.isEmpty() ? null : List.copyOf(without);
    }

    public RunManifest(String runId, String ownerId, String scenarioId, String scenarioName, String scenarioSha256,
                       long seed, String engineVersion, RunStatus status, Instant createdAt, Instant startedAt,
                       Instant finishedAt, String error, boolean pinned) {
        this(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion, status, createdAt,
                startedAt, finishedAt, error, pinned, null, null, null, null);
    }

    public RunManifest(String runId, String ownerId, String scenarioId, String scenarioName, String scenarioSha256,
                       long seed, String engineVersion, RunStatus status, Instant createdAt, Instant startedAt,
                       Instant finishedAt, String error, boolean pinned, Boolean imported) {
        this(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion, status, createdAt,
                startedAt, finishedAt, error, pinned, imported, null, null, null);
    }

    public RunManifest(String runId, String ownerId, String scenarioId, String scenarioName, String scenarioSha256,
                       long seed, String engineVersion, RunStatus status, Instant createdAt, Instant startedAt,
                       Instant finishedAt, String error, boolean pinned, Boolean imported, String batchId) {
        this(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion, status, createdAt,
                startedAt, finishedAt, error, pinned, imported, batchId, null, null);
    }

    public RunManifest(String runId, String ownerId, String scenarioId, String scenarioName, String scenarioSha256,
                       long seed, String engineVersion, RunStatus status, Instant createdAt, Instant startedAt,
                       Instant finishedAt, String error, boolean pinned, Boolean imported, String batchId,
                       Long subjectSeed) {
        this(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion, status, createdAt,
                startedAt, finishedAt, error, pinned, imported, batchId, subjectSeed, null);
    }

    /** The groups of outputs that the run did not save; empty for a complete run. */
    public List<String> leftOut() {
        return without == null ? List.of() : without;
    }

    /** Whether the run came from an exported .zip ({@code imported} is null for the others). */
    public boolean wasImported() {
        return Boolean.TRUE.equals(imported);
    }

    public RunManifest running(Instant now) {
        return new RunManifest(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion,
                RunStatus.RUNNING, createdAt, now, null, null, pinned, imported, batchId, subjectSeed, without);
    }

    public RunManifest finished(RunStatus newStatus, Instant now, String newError) {
        if (!newStatus.isTerminal()) {
            throw new IllegalArgumentException("status final esperado: " + newStatus);
        }
        return new RunManifest(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion,
                newStatus, createdAt, startedAt, now, newError, pinned, imported, batchId, subjectSeed, without);
    }

    public RunManifest withPinned(boolean newPinned) {
        return new RunManifest(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion,
                status, createdAt, startedAt, finishedAt, error, newPinned, imported, batchId, subjectSeed, without);
    }
}
