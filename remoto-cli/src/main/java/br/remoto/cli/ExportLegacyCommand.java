package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.engine.legacy.LegacyDatabase;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.StorageFiles;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * {@code remoto export-legacy --db legacy-db/remoto --out exported} converts configurations of
 * the HSQLDB database of the original ReMoto into JSON scenarios of the present platform.
 *
 * <p>The files are named as the public scenarios of the repository that came from the same
 * configurations (legacy-soleus-contraction...), and those were corrected after the
 * export: names, descriptions, and the distribution of CM_ext in 24 and 42 (MODEL-NOTES.md). So the
 * folder is ./exported by default, not ./scenarios, and a file that exists is kept unless
 * {@code --force} (issue #61: exporting into scenarios/ overwrote three of them without a word).
 */
@Command(name = "export-legacy",
        description = "Converts configurations of the database of the original ReMoto into JSON scenarios.")
final class ExportLegacyCommand implements Callable<Integer> {

    @Option(names = "--db", required = true,
            description = "legacy database, without the extension (e.g. legacy-db/remoto)")
    Path database;

    @Option(names = "--out", description = "output folder (default: ./exported)")
    Path out = Path.of("exported");

    @Option(names = "--force", description = "overwrites the files that already exist in the output folder")
    boolean force;

    @Option(names = "--id", split = ",", description = "IDs of the configurations (e.g. 17,24,42)")
    List<Integer> ids;

    @Option(names = "--owner", description = "only the configurations of this user of the old site (e.g. guest)")
    String owner;

    @Option(names = "--list", description = "only lists the configurations, without exporting")
    boolean list;

    @Override
    public Integer call() {
        JsonCodec json = new JsonCodec();
        try (LegacyDatabase db = LegacyDatabase.open(database)) {
            List<LegacyDatabase.ConfigurationInfo> selected = db.configurations().stream()
                    .filter(c -> ids == null || ids.contains(c.id()))
                    .filter(c -> owner == null || owner.equals(c.owner()))
                    .toList();
            if (!list && !force) {
                // nothing is written while any file would be overwritten
                List<Path> existing = new ArrayList<>();
                for (LegacyDatabase.ConfigurationInfo info : selected) {
                    Path file = out.resolve(slug(info.id(), info.name()) + ".json");
                    if (Files.exists(file)) {
                        existing.add(file);
                    }
                }
                if (!existing.isEmpty()) {
                    existing.forEach(f -> System.err.println("already exists: " + f));
                    System.err.println("nothing was written; use another folder (--out), or --force to overwrite");
                    return 2;
                }
            }
            for (LegacyDatabase.ConfigurationInfo info : selected) {
                if (list) {
                    System.out.printf("%4d  %-12s %8.0f ms  %s%n", info.id(), info.owner(), info.durationMs(), info.name());
                    continue;
                }
                Scenario scenario = db.exportScenario(info.id());
                Path file = out.resolve(slug(info.id(), info.name()) + ".json");
                StorageFiles.writeAtomically(file, json.toBytes(scenario));
                System.out.println(file);
            }
            if (selected.isEmpty()) {
                System.err.println("no configuration found with these filters");
                return 2;
            }
            return 0;
        }
    }

    /** "JN - Watanabe and Kohn (2015)" → "legacy-command-20-hz-modulated". */
    static String slug(int id, String name) {
        String ascii = Normalizer.normalize(name == null ? "" : name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        String base = "remoto-" + id + (ascii.isEmpty() ? "" : "-" + ascii);
        return base.length() > 64 ? base.substring(0, 64).replaceAll("-$", "") : base;
    }
}
