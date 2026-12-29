package br.remoto.storage.run;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.UserId;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Execuções de simulação de um usuário. */
public interface RunRepository {

    /** Cria a execução (status QUEUED) com uma cópia congelada da configuração. */
    default RunManifest create(UserId owner, Scenario scenario, String engineVersion) {
        return create(owner, scenario, engineVersion, null);
    }

    /**
     * The same, for a run of a batch of repetitions ({@link RunManifest#batchId}); {@code null}
     * for a run on its own.
     */
    default RunManifest create(UserId owner, Scenario scenario, String engineVersion, String batchId) {
        return create(owner, scenario, engineVersion, batchId, null);
    }

    /** The same, for a run that does not save the groups of outputs of {@code without} ({@link RunManifest#without}). */
    RunManifest create(UserId owner, Scenario scenario, String engineVersion, String batchId, List<String> without);

    /** Atualiza o manifesto; não faz nada se a execução foi apagada nesse meio-tempo. */
    void save(UserId owner, RunManifest manifest);

    Optional<RunManifest> find(UserId owner, String runId);

    /** Mais recentes primeiro. */
    List<RunManifest> list(UserId owner);

    Optional<Scenario> config(UserId owner, String runId);

    Path resultsDir(UserId owner, String runId);

    List<String> resultNames(UserId owner, String runId);

    /** Varre todas as sessões (recuperação após reinício, retenção). */
    List<RunManifest> findAllByStatus(Set<RunStatus> statuses);

    boolean delete(UserId owner, String runId);

    /**
     * A execução inteira num .zip: o manifesto, a configuração e os resultados em CSV (sem a
     * compressão gzip de cada arquivo). Não escreve nada se a execução não existe.
     */
    void exportZip(UserId owner, String runId, OutputStream out);

    /**
     * Brings a run back from a .zip: one written by {@link #exportZip}, with the results as
     * {@code results/<name>.csv}, or the folder of {@code remoto run} zipped as it is, with them as
     * {@code results/<name>.csv.gz}, at the top of the .zip or inside folders. A .zip with more than
     * one run in it is refused. Checks the manifest,
     * the configuration (by the hash written in the manifest) and the names of the results, and
     * writes the run in the area of {@code owner} with a new id.
     *
     * @throws IllegalArgumentException if the file is not a valid run
     */
    RunManifest importZip(UserId owner, InputStream zip);
}
