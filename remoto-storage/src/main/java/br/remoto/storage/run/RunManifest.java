package br.remoto.storage.run;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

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
        @JsonInclude(JsonInclude.Include.NON_NULL) String batchId) {

    public RunManifest(String runId, String ownerId, String scenarioId, String scenarioName, String scenarioSha256,
                       long seed, String engineVersion, RunStatus status, Instant createdAt, Instant startedAt,
                       Instant finishedAt, String error, boolean pinned) {
        this(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion, status, createdAt,
                startedAt, finishedAt, error, pinned, null, null);
    }

    public RunManifest(String runId, String ownerId, String scenarioId, String scenarioName, String scenarioSha256,
                       long seed, String engineVersion, RunStatus status, Instant createdAt, Instant startedAt,
                       Instant finishedAt, String error, boolean pinned, Boolean imported) {
        this(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion, status, createdAt,
                startedAt, finishedAt, error, pinned, imported, null);
    }

    /** Whether the run came from an exported .zip ({@code imported} is null for the others). */
    public boolean wasImported() {
        return Boolean.TRUE.equals(imported);
    }

    public RunManifest running(Instant now) {
        return new RunManifest(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion,
                RunStatus.RUNNING, createdAt, now, null, null, pinned, imported, batchId);
    }

    public RunManifest finished(RunStatus newStatus, Instant now, String newError) {
        if (!newStatus.isTerminal()) {
            throw new IllegalArgumentException("status final esperado: " + newStatus);
        }
        return new RunManifest(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion,
                newStatus, createdAt, startedAt, now, newError, pinned, imported, batchId);
    }

    public RunManifest withPinned(boolean newPinned) {
        return new RunManifest(runId, ownerId, scenarioId, scenarioName, scenarioSha256, seed, engineVersion,
                status, createdAt, startedAt, finishedAt, error, newPinned, imported, batchId);
    }
}
