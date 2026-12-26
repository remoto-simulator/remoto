package br.remoto.web.api;

import br.remoto.core.engine.Engines;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.i18n.Messages;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Cenários como arquivos, para guardá-los fora do site (não há contas): um .json por cenário, o
 * mesmo que a CLI roda, ou vários num .zip. A importação confere cada cenário como o editor e a
 * fila conferem, e põe os válidos na área da sessão.
 */
@Component
public class ScenarioFiles {

    /** Arquivos .json aceitos numa importação, somando os de dentro dos .zip. */
    static final int MAX_SCENARIOS = 100;
    /** Tamanho máximo de um cenário descompactado (um cenário do banco antigo tem ~140 kB). */
    static final int MAX_SCENARIO_BYTES = 5 * 1024 * 1024;

    /** O que entrou e o que foi recusado, com o nome do arquivo em cada erro. */
    public record Imported(List<Scenario> created, List<String> errors) {
    }

    private final JsonCodec json;
    private final ScenarioRepository scenarios;
    private final Engines engines;

    ScenarioFiles(JsonCodec json, ScenarioRepository scenarios, Engines engines) {
        this.json = json;
        this.scenarios = scenarios;
        this.engines = engines;
    }

    /** O cenário como arquivo: sem o id, que é da área de quem exportou. */
    public byte[] toJson(Scenario scenario) {
        return json.toBytes(scenario.withId(null));
    }

    /** "Position Task - IIa no Ia" → "position-task-iia-no-ia.json". */
    public static String fileName(Scenario scenario) {
        String ascii = inFileName(scenario.name());
        return (ascii.isEmpty() ? "cenario" : ascii) + ".json";
    }

    /** A name as part of the name of a file: "Position Task - IIa no Ia" → "position-task-iia-no-ia"; may be empty. */
    public static String inFileName(String name) {
        String ascii = Normalizer.normalize(name == null ? "" : name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (ascii.length() > 60) {
            ascii = ascii.substring(0, 60).replaceAll("-$", "");
        }
        return ascii;
    }

    /** Vários cenários num .zip, um .json cada, sem nomes repetidos. */
    public void writeZip(List<Scenario> list, OutputStream out) {
        Set<String> used = new HashSet<>();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Scenario s : list) {
                String base = fileName(s);
                String name = base;
                for (int n = 2; !used.add(name); n++) {
                    name = base.substring(0, base.length() - ".json".length()) + "-" + n + ".json";
                }
                zip.putNextEntry(new ZipEntry(name));
                zip.write(toJson(s));
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Importa arquivos .json e .zip (com .json dentro) para a área de {@code owner}. */
    public Imported importFiles(UserId owner, List<MultipartFile> files) {
        List<Scenario> created = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> taken = new HashSet<>();
        scenarios.list(owner).forEach(s -> taken.add(s.name()));
        int[] count = {0};
        for (MultipartFile file : files == null ? List.<MultipartFile>of() : files) {
            String name = file.getOriginalFilename() == null ? "arquivo" : file.getOriginalFilename();
            if (file.isEmpty()) {
                // a chosen file with nothing in it is not "no file sent" (issue #72, S15); a part
                // with no name is the empty field of a form, and that one is
                if (file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank()) {
                    errors.add(Messages.msg("import.empty", name));
                }
                continue;
            }
            try (InputStream in = file.getInputStream()) {
                if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    importZip(owner, name, in, count, created, errors, taken);
                } else {
                    importOne(owner, name, readLimited(in), count, created, errors, taken);
                }
            } catch (IOException | IllegalStateException e) {
                errors.add(Messages.msg("import.unreadable", name, e.getMessage()));
            }
        }
        if (created.isEmpty() && errors.isEmpty()) {
            errors.add(Messages.msg("import.noFile"));
        }
        return new Imported(List.copyOf(created), List.copyOf(errors));
    }

    private void importZip(UserId owner, String zipName, InputStream in, int[] count,
                           List<Scenario> created, List<String> errors, Set<String> taken) throws IOException {
        int entries = 0;
        int scenarioFiles = 0;
        try (ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                entries++;
                String entryName = entry.getName();
                String base = entryName.substring(entryName.lastIndexOf('/') + 1);
                if (entry.isDirectory() || base.startsWith(".") || entryName.startsWith("__MACOSX/")
                        || !base.toLowerCase(Locale.ROOT).endsWith(".json")) {
                    continue;
                }
                scenarioFiles++;
                importOne(owner, zipName + "/" + entryName, readLimited(zip), count, created, errors, taken);
            }
        }
        // A file that is not a zip reads as one with no entries, and a zip with no .json inside
        // imported nothing: both ended in "no file sent" (issue #72, S15).
        if (entries == 0) {
            errors.add(Messages.msg("import.zip.corrupt", zipName));
        } else if (scenarioFiles == 0) {
            errors.add(Messages.msg("import.zip.noJson", zipName));
        }
    }

    private void importOne(UserId owner, String name, byte[] content, int[] count,
                           List<Scenario> created, List<String> errors, Set<String> taken) {
        if (++count[0] > MAX_SCENARIOS) {
            if (count[0] == MAX_SCENARIOS + 1) {
                errors.add(Messages.msg("import.tooMany", MAX_SCENARIOS));
            }
            return;
        }
        Scenario scenario;
        try {
            scenario = json.fromBytes(content, Scenario.class);
        } catch (RuntimeException e) {
            errors.add(Messages.msg("import.notScenario", name));
            return;
        }
        List<String> problems = new ArrayList<>(ScenarioValidator.validate(scenario));
        if (problems.isEmpty()) {
            try {
                engines.forScenario(scenario);
                LegacyJson.toConfig(scenario.legacy());
            } catch (RuntimeException e) {
                problems.add(e.getMessage() == null ? e.toString() : e.getMessage());
            }
        }
        if (!problems.isEmpty()) {
            errors.add(name + ": " + String.join("; ", problems));
            return;
        }
        // Importing the same file again gave a second scenario with the same name (issue #72,
        // details): it still comes in, with " (2)", " (3)"... after the name.
        String unique = uniqueName(scenario.name(), taken);
        Scenario stored = java.util.Objects.equals(unique, scenario.name()) ? scenario.withId(null)
                : new Scenario(null, unique, scenario.description(), scenario.schemaVersion(), scenario.seed(),
                        scenario.durationMs(), scenario.stepMs(), scenario.engine(), scenario.legacy());
        try {
            created.add(scenarios.create(owner, stored).value());
            taken.add(unique);
        } catch (br.remoto.web.sim.QuotaExceededException e) {
            // the area filled up: this file and the next say so, and those already in stay
            // (issue #72, S36)
            errors.add(name + ": " + e.getMessage());
        }
    }

    /**
     * The name itself when no scenario of the area has it yet, otherwise it with the first free
     * " (n)", from 2; a scenario with no name keeps none.
     */
    public static String uniqueName(String name, Set<String> taken) {
        if (name == null) {
            return null;
        }
        String unique = name;
        for (int n = 2; taken.contains(unique); n++) {
            unique = name + " (" + n + ")";
        }
        return unique;
    }

    /** Lê até {@link #MAX_SCENARIO_BYTES}; um arquivo maior não é um cenário (nem uma bomba de zip). */
    private static byte[] readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0; ) {
            if (out.size() + n > MAX_SCENARIO_BYTES) {
                throw new IllegalStateException(Messages.msg("import.fileTooLarge", MAX_SCENARIO_BYTES / (1024 * 1024)));
            }
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }
}
