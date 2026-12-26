package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.api.ScenarioFiles;
import br.remoto.web.editor.AllParameters;
import br.remoto.web.editor.LegacyEditor;
import br.remoto.web.editor.ParameterSheet;
import br.remoto.web.i18n.Messages;
import br.remoto.web.security.Caller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The page with every parameter on paper and in a file (issue #227), as the scenario is stored. Both open
 * with which scenario it is: a table of three thousand values says nothing once it is away from the page.
 */
@Controller
class ParameterSheetController {

    /**
     * Which scenario the sheet or the file is of.
     *
     * @param code        the code of the public scenario it is a copy of (B1), or {@code null}
     * @param original    the id of that public scenario, the name of its file, or {@code null}
     * @param subjectSeed empty when the seed draws the person too
     * @param version     the version of ReMoto, which may be empty
     */
    record Identity(String id, String name, String code, String original, String description, String seed,
                    String subjectSeed, String version, Instant when) {

        /** The code and the name, for the title of the sheet: the name of the PDF, and the foot of each page. */
        public String title() {
            return code == null ? name : code + " · " + name;
        }

        /** Where the copy came from, in one line. */
        public String origin() {
            return Stream.of(code, original).filter(s -> s != null && !s.isEmpty()).collect(Collectors.joining(" · "));
        }

        List<ParameterSheet.Fact> facts() {
            List<ParameterSheet.Fact> facts = new ArrayList<>();
            facts.add(fact("editor.scenario.name", name));
            if (original != null) {
                facts.add(fact("editor.sheet.origin", origin()));
            }
            facts.add(fact("editor.sheet.id", id));
            facts.add(fact("editor.scenario.description", description == null ? "" : description));
            facts.add(fact("editor.scenario.seed", seed));
            facts.add(fact("editor.scenario.subjectSeed", subjectSeed));
            facts.add(fact("editor.sheet.version", version));
            facts.add(fact("editor.sheet.exported", when.toString()));
            return facts;
        }

        private static ParameterSheet.Fact fact(String label, String value) {
            return new ParameterSheet.Fact(Messages.msg(label), value);
        }
    }

    private final ScenarioRepository scenarios;
    private final ScenarioTexts texts;
    private final String version;

    ParameterSheetController(ScenarioRepository scenarios, ScenarioTexts texts,
                             @Value("${remoto.version:}") String version) {
        this.scenarios = scenarios;
        this.texts = texts;
        this.version = version.trim();
    }

    /** @param idle also the fields without effect, with the reason */
    @GetMapping("/editor/{id}/all/print")
    String print(Caller caller, @PathVariable String id, @RequestParam(defaultValue = "false") boolean idle, Model model) {
        Scenario scenario = find(caller, id);
        Identity identity = identity(scenario);
        model.addAttribute("quem", identity);
        model.addAttribute("folha", ParameterSheet.of(parameters(scenario), idle));
        model.addAttribute("quando", DateTimeFormatter.ofPattern(Messages.msg("runs.created.date.pattern") + " "
                        + Messages.msg("runs.created.time.pattern"), LocaleContextHolder.getLocale())
                .withZone(ZoneId.systemDefault()).format(identity.when()));
        return "folha-parametros";
    }

    @GetMapping("/editor/{id}/all.csv")
    ResponseEntity<byte[]> csv(Caller caller, @PathVariable String id) {
        Scenario scenario = find(caller, id);
        Identity identity = identity(scenario);
        String file = Stream.of("remoto", version, Messages.msg("editor.sheet.file"), identity.code(),
                ScenarioFiles.inFileName(identity.name())).filter(s -> s != null && !s.isEmpty()).collect(Collectors.joining("-"));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file + ".csv").build().toString())
                .body(ParameterSheet.csv(identity.facts(), parameters(scenario)).getBytes(StandardCharsets.UTF_8));
    }

    private Scenario find(Caller caller, String id) {
        Scenario scenario = scenarios.find(caller.id(), id)
                .orElseThrow(() -> new NoSuchElementException(Messages.msg("scenario.notFound"))).value();
        EditorController.requireLegacy(scenario);
        return scenario;
    }

    private static AllParameters parameters(Scenario scenario) {
        return AllParameters.of(LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(),
                scenario.stepMs()));
    }

    private Identity identity(Scenario scenario) {
        String original = texts.original(scenario.name()).map(Scenario::id).orElse(null);
        String code = original == null ? "" : ScenarioGroups.codeOf(original);
        return new Identity(scenario.id(), texts.ownName(scenario.name()), code.isEmpty() ? null : code, original,
                texts.ownDescription(scenario), Long.toString(scenario.seed()),
                EditorController.subjectSeedText(scenario.legacy()), version, Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }
}
