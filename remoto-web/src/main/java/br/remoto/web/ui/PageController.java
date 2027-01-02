package br.remoto.web.ui;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.legacy.NewScenario;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.storage.run.RunStatus;
import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.api.ScenarioFiles;
import br.remoto.web.api.ScenarioSources;
import br.remoto.web.i18n.Messages;
import br.remoto.web.i18n.RemotoLocaleResolver;
import br.remoto.web.security.Caller;
import br.remoto.web.sim.ExampleRun;
import br.remoto.web.sim.InvalidScenarioException;
import br.remoto.web.sim.NwbExport;
import br.remoto.web.sim.QuotaExceededException;
import br.remoto.web.sim.SimulationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

/**
 * Thymeleaf pages. The lists are fragments that htmx updates; the graphic of the selected run is
 * drawn with uPlot from the API (static/js/app.js).
 */
@Controller
class PageController {

    /**
     * @param durationMs how much time it simulates, as the card of its scenario shows it; {@code null}
     *                   when its configuration cannot be read
     * @param pinned     kept: the retention does not remove it
     * @param scenarioCode the id, as it is now, of the scenario the run came from: the cards of the scenarios find
     *                     their runs by it (app.js)
     * @param scenarioOrigin where that scenario is now: "mine", "public", "former", "imported" or null (gone)
     * @param code         the short code of a public scenario (B1), shown before the name, or null
     * @param copyOf       the code of the public scenario that one's own was copied from, or null
     * @param theme        the group of a public scenario ("B. Reflexos..."), for the results, or null
     * @param legacy       for a legacy scenario, the codes of its calibrated versions, or empty; or null
     * @param seed         what tells apart the runs of one scenario
     */
    record RunRow(String runId, String scenarioName, Double durationMs, RunStatus status, String statusLabel,
                  Integer percent, String createdDate, String createdTime, String createdIso, String elapsed,
                  boolean active, boolean pinned, String scenarioCode, String scenarioOrigin,
                  String code, String copyOf, String theme, String legacy, long seed) {
    }

    /**
     * A batch of repetitions as "Minhas simulações" lists it, above its runs: the page of the batch
     * was reached only from one of its runs, or by its address.
     *
     * @param batchId      the id of the batch, for its address
     * @param scenarioName the name of its scenario, as the rows of its runs show it
     * @param code         the short code of a public scenario (B1), or null
     * @param scenarioCode the id of its scenario, for the filter "Simulações deste cenário"
     * @param total        how many runs it has
     * @param finished     how many of them ended, well or not
     * @param createdIso   when its first run was created, for the time in the zone of who looks
     * @param createdDate  the date in the zone of the server
     * @param createdTime  the hour in the zone of the server
     */
    record BatchRow(String batchId, String scenarioName, String code, String scenarioCode, int total, int finished,
                    String createdIso, String createdDate, String createdTime) {
    }

    /**
     * How one's own scenario is shown. A copy of a public scenario keeps the stored name of that
     * scenario, in English, until it is renamed: while it does, the list shows the name in the
     * language of the page and says whose copy it is ("cópia de B1"), as the copy is recognized
     * when "Edit" asks about copies ({@link #isCopyName}). Nothing stored changes.
     *
     * @param name         the name to show
     * @param copyOf       the code of the public scenario it is a copy of, or null
     * @param originalName the name of that public scenario in the language of the page, or null
     * @param search       what the search of the list matches, in lower case
     * @param description  the description to show ({@link ScenarioTexts#ownDescription})
     */
    record OwnLabel(String name, String copyOf, String originalName, String search, String description) {

        /** The description in the parts the page shows it in. */
        public ScenarioReading reading() {
            return ScenarioReading.of(description);
        }
    }

    /** How many runs the home page offers to go back to ("Continue de onde parou"). */
    private static final int RECENT_RUNS = 3;

    /**
     * A rota da porta de entrada por idioma: um código de idioma e nada mais ({@code pt},
     * {@code pt-br}). O grupo é não capturante porque o Spring não aceita captura na restrição.
     */
    private static final String LANGUAGE_ROUTE = "/{lang:[a-z][a-z](?:-[a-z][a-z][a-z]?[a-z]?)?}";

    /**
     * O formato vem do idioma: a data numa linha e a hora na de baixo, {@code part} sendo
     * {@code date} ou {@code time}. Em português 30/11/2026 e 22:52:07; em inglês 11/30/2026 e
     * 10:52:07 PM, com o AM/PM do idioma da página, e não do servidor.
     */
    private static DateTimeFormatter created(String part) {
        return DateTimeFormatter.ofPattern(Messages.msg("runs.created." + part + ".pattern"),
                LocaleContextHolder.getLocale()).withZone(ZoneId.systemDefault());
    }

    private final PublicScenarioCatalog catalog;
    private final ScenarioRepository scenarios;
    private final RunRepository runs;
    private final SimulationService simulations;
    private final ScenarioSources sources;
    private final ScenarioFiles files;
    private final RemotoLocaleResolver locales;
    private final int areaDays;
    private final int runDays;
    private final ScenarioTexts texts;
    private final ExampleRun example;
    private final SimulatedDurations durations;
    private final NwbExport nwb;

    PageController(PublicScenarioCatalog catalog, ScenarioRepository scenarios, RunRepository runs,
                   SimulationService simulations, ScenarioSources sources, ScenarioFiles files,
                   RemotoLocaleResolver locales, ScenarioTexts texts, ExampleRun example,
                   SimulatedDurations durations, NwbExport nwb,
                   @Value("${remoto.retention.area-days:30}") int areaDays,
                   @Value("${remoto.retention.run-days:30}") int runDays) {
        this.durations = durations;
        this.nwb = nwb;
        this.files = files;
        this.locales = locales;
        this.areaDays = areaDays;
        this.runDays = runDays;
        this.texts = texts;
        this.example = example;
        this.catalog = catalog;
        this.scenarios = scenarios;
        this.runs = runs;
        this.simulations = simulations;
        this.sources = sources;
    }

    @GetMapping("/")
    String index(Caller caller, Model model) {
        model.addAttribute("areaDays", areaDays);
        model.addAttribute("runDays", runDays);
        // the results screen offers "Export (NWB)" when the server makes the file, and how to do
        // it in Python when it does not
        model.addAttribute("nwbExport", nwb.available());
        // the finished example the welcome panel offers, by the name the list gives its scenario
        model.addAttribute("exampleName", example.scenario().map(texts::name).orElse(null));
        // "Continue de onde parou": the last runs of who comes back, and how many there are in all
        List<RunManifest> all = runs.list(caller.id());
        model.addAttribute("runCount", all.size());
        PublicScenarios publicScenarios = publicRead();
        model.addAttribute("recentRuns", all.stream().limit(RECENT_RUNS).map(m -> row(caller, m, publicScenarios)).toList());
        return "index";
    }

    /**
     * A porta de entrada de um idioma: {@code /pt} (com o context-path, {@code /simulator/pt})
     * serve esta mesma página inicial com os textos daquele idioma e guarda a escolha no cookie,
     * de modo que o endereço seja linkável — é por ele que o site do projeto manda quem clica em
     * "Simulador" na página em português. Não há página por idioma: o que muda são os textos, que
     * saem de {@code messages_<código>.properties}.
     *
     * <p>O idioma tem de estar declarado em {@code remoto.languages}; fora dela, 404, como
     * qualquer endereço que não existe. O padrão da rota casa somente com código de idioma
     * ({@code pt}, {@code pt-br}), para não engolir o que está na raiz da aplicação (o
     * {@code favicon.ico}, as pastas estáticas): não convém criar pasta estática de duas letras.
     */
    @GetMapping({LANGUAGE_ROUTE, LANGUAGE_ROUTE + "/"})
    String indexInLanguage(@PathVariable String lang, Caller caller, Model model,
                           HttpServletRequest request, HttpServletResponse response) {
        Locale locale = locales.match(lang);
        if (locale == null) {
            // NoSuchElementException, e não ResponseStatusException: o tratador de "problem
            // details" do Spring responderia a segunda em JSON, e aqui quem navega espera a
            // página de erro do site, como em qualquer outro endereço que não existe
            throw new NoSuchElementException(Messages.msg("route.notFound"));
        }
        // a página já sai neste idioma (o resolver o lê do caminho); o cookie é para que as telas
        // internas, que não têm porta por idioma, continuem nele
        locales.setLocale(request, response, locale);
        return index(caller, model);
    }

    @GetMapping("/ui/scenarios")
    String scenarios(Caller caller, Model model) {
        List<Scenario> publicScenarios = catalog.list();
        model.addAttribute("publicScenarios", publicScenarios);
        // a lista pública sai reunida por tema; a contagem da aba continua sendo o total. In each
        // theme the calibrated scenarios come first and the legacy ones after them (issue #169); each
        // calibrated one names its original, and each original its calibrated versions
        java.util.Map<String, String> calibratedFrom = catalog.calibratedFrom();
        // the layers (issue #189): the main scenarios open the list, and in each theme come before the
        // variants, which say what they change in the person, and the others, which say why they are not main ones
        PublicScenarioCatalog.Layers layers = catalog.layers();
        model.addAttribute("publicGroups", ScenarioGroups.of(publicScenarios, texts::name, layers));
        model.addAttribute("mainScenarios", ScenarioGroups.main(publicScenarios, layers));
        model.addAttribute("variants", texts.variants(layers));
        model.addAttribute("otherReasons", texts.others(layers));
        model.addAttribute("tasks", ScenarioGroups.tasks(publicScenarios));
        model.addAttribute("themes", ScenarioGroups.themeLabels());
        model.addAttribute("calibratedFrom", calibratedFrom);
        // where each came from: the name and the title it had, and the program or the number in the
        // original database (issue #193)
        model.addAttribute("origins", publicRead().origins());
        model.addAttribute("notCompared", catalog.notCompared());
        model.addAttribute("toCompare", PublicScenarioCatalog.TO_COMPARE); // neither legacy nor calibrated (issue #194)
        model.addAttribute("calibratedVersions", ScenarioGroups.calibratedVersions(calibratedFrom));
        // the fixed short code of each public scenario (A1, B3...), shown before its name
        model.addAttribute("scenarioCodes", ScenarioGroups.codes());
        // name, description and search text in the language of the page (ScenarioTexts)
        model.addAttribute("texts", texts.of(publicScenarios));
        // one's own, first in the list ("Meus cenários"), in alphabetical order of the name they
        // show, by the order of the language of the page; a copy shows whose copy it is
        java.text.Collator collator = java.text.Collator.getInstance(LocaleContextHolder.getLocale());
        collator.setStrength(java.text.Collator.SECONDARY);
        java.util.Map<String, OwnLabel> labels = new java.util.HashMap<>();
        List<Scenario> mine = scenarios.list(caller.id());
        mine.forEach(s -> labels.put(s.id(), ownLabel(s, publicScenarios)));
        model.addAttribute("ownLabels", labels);
        model.addAttribute("mine", mine.stream()
                .sorted(java.util.Comparator.comparing((Scenario s) -> labels.get(s.id()).name(), collator)).toList());
        return "fragments :: scenarios";
    }

    /** The name, the origin and the search text of one's own scenario ({@link OwnLabel}). */
    private OwnLabel ownLabel(Scenario s, List<Scenario> publicScenarios) {
        OwnLabel label = ownLabel(s.name(), publicScenarios);
        String description = texts.ownDescription(s, publicScenarios);
        String search = String.join(" ", label.name(), String.valueOf(s.name()), s.id(),
                String.valueOf(s.description()), String.valueOf(description),
                label.copyOf() == null ? "" : label.copyOf());
        return new OwnLabel(label.name(), label.copyOf(), label.originalName(),
                search.toLowerCase(LocaleContextHolder.getLocale()), description);
    }

    /**
     * The name to show for a scenario of one's own stored under {@code name}: a copy of a public
     * scenario shows the name of that scenario in the language of the page, with the date of a
     * later copy after it, and the code of its original; any other keeps its name.
     */
    private OwnLabel ownLabel(String name, List<Scenario> publicScenarios) {
        if (name != null) {
            for (Scenario p : publicScenarios) {
                if (p.name() != null && isCopyName(p.name(), name)) {
                    String code = ScenarioGroups.codeOf(p.id());
                    String original = texts.name(p);
                    String date = ScenarioTexts.withPresentTitle(name).substring(p.name().length());
                    return new OwnLabel(original + date, code.isEmpty() ? null : code, original, null, null);
                }
            }
        }
        return new OwnLabel(name, null, null, null, null);
    }

    /** Copiar não pergunta nada, mas a segunda cópia leva a data e a hora, para não repetir o nome. */
    @PostMapping("/ui/scenarios/copy")
    String copy(Caller caller, @RequestParam String publicScenarioId, Model model) {
        catalog.find(publicScenarioId).map(NewScenario::from).ifPresentOrElse(s -> model.addAttribute("revelar",
                scenarios.create(caller.id(), copiesOf(caller, s).isEmpty() ? s
                        : withName(s, newCopyName(caller, s.name()))).value().id()),
                () -> ScenarioSources.refuseFormer(publicScenarioId)); // a list open since before the scenario left
        model.addAttribute("aba", "meus"); // mostra a cópia
        return scenarios(caller, model);
    }

    /**
     * Editar um cenário público: cenários públicos são de todos e só leitura, então o editor abre
     * numa cópia em "Meus cenários", criada aqui. O público continua intacto.
     *
     * <p>Quem já tem cópias daquele cenário costuma querer voltar para a que estava editando, e
     * não começar outra igual: nesse caso a página pergunta, em vez de criar mais uma. Começar
     * outra continua valendo — é só escolher, e aí ela sai com a data e a hora no nome, para as
     * duas não ficarem com o mesmo.
     *
     * <p>Vindo de uma simulação ({@code runId}), a cópia nova é o cenário exatamente como rodou
     * nela, guardado com a simulação, e não o público de agora, que pode ter mudado depois. Rodar
     * um cenário público não cria cópia nenhuma: ela só nasce aqui, quando se quer editar.
     */
    @PostMapping("/ui/scenarios/edit-copy")
    String editCopy(Caller caller, @RequestParam String publicScenarioId,
                    @RequestParam(defaultValue = "false") boolean novo,
                    @RequestParam(required = false) String runId, Model model,
                    HttpServletRequest request, HttpServletResponse response) {
        Optional<Scenario> original = catalog.find(publicScenarioId);
        if (original.isEmpty()) {
            ScenarioSources.refuseFormer(publicScenarioId); // a list open since before the scenario left
            return "redirect:/";
        }
        // the scenario as the run ran it, when the Edit came from a run of this public scenario
        Optional<Scenario> ran = runId == null || runId.isBlank() ? Optional.empty()
                : runs.find(caller.id(), runId).filter(m -> publicScenarioId.equals(FormerScenarios.current(m.scenarioId())))
                        .flatMap(m -> runs.config(caller.id(), m.runId()));
        Scenario base = ran.map(s -> withName(s, original.get().name())).orElse(original.get());
        List<Scenario> copies = copiesOf(caller, original.get());
        if (!novo && !copies.isEmpty()) {
            model.addAttribute("askRun", ran.isPresent() ? runId : null);
            model.addAttribute("askScenario", original.get());
            model.addAttribute("askCopies", copies);
            model.addAttribute("aba", "publicos");
            return scenarios(caller, model); // a lista volta com a pergunta no texto do cenário
        }
        Scenario copy = copies.isEmpty() ? base
                : withName(base, newCopyName(caller, original.get().name()));
        String id = scenarios.create(caller.id(), NewScenario.from(copy)).value().id();
        // a lista é trocada no lugar (htmx), então quem leva ao editor é o cabeçalho; sem htmx,
        // o formulário é comum e o redirecionamento de sempre resolve
        // the editor opens in the language of the page the click came from (issue #72, S8)
        String lang = "?lang=" + LocaleContextHolder.getLocale().getLanguage();
        if (request.getHeader("HX-Request") != null) {
            response.setHeader("HX-Redirect", request.getContextPath() + "/editor/" + id + lang);
            return "fragments :: vazio";
        }
        return "redirect:/editor/" + id + lang;
    }

    /**
     * As cópias que o usuário já tem de um cenário público: as que ainda têm o nome dele, como
     * saem daqui e do "Copiar" — o mesmo nome, ou ele seguido da data e da hora de uma cópia
     * posterior. Renomeou, deixa de ser reconhecida, e a página oferece começar outra, que é o
     * que acontecia sempre antes: o cenário guardado não registra de onde veio, e o nome é o que
     * há. O sufixo é conferido pelo formato, e não por qualquer texto depois do nome, para
     * "Position Task - Ib" não passar por cópia de "Position Task".
     */
    private List<Scenario> copiesOf(Caller caller, Scenario original) {
        return scenarios.list(caller.id()).stream()
                .filter(s -> s.name() != null && isCopyName(original.name(), s.name()))
                .toList();
    }

    /** A copy made before the titles lost the prefix of their origin keeps it, and is still a copy. */
    static boolean isCopyName(String original, String name) {
        String n = ScenarioTexts.withPresentTitle(name);
        return ScenarioTexts.isNameOrCopy(original, n);
    }

    /** O nome de mais uma cópia: o do cenário com a data e a hora, para não repetir o anterior. */
    static String copyName(String original, LocalDateTime when) {
        return original + " " + when.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm"));
    }

    /**
     * The name of one more copy in the area of the caller: with the date and the time, and, when a
     * copy of the same minute already has it, " (2)", " (3)"... Two copies made in the same minute
     * had the same name (issue #72, details).
     */
    private String newCopyName(Caller caller, String original) {
        return ScenarioFiles.uniqueName(copyName(original, LocalDateTime.now()),
                scenarios.list(caller.id()).stream().map(Scenario::name).collect(java.util.stream.Collectors.toSet()));
    }

    private static Scenario withName(Scenario s, String name) {
        return new Scenario(s.id(), name, s.description(), s.schemaVersion(), s.seed(), s.durationMs(),
                s.stepMs(), s.engine(), s.legacy());
    }

    /** Importa arquivos .json e .zip para "Meus cenários" e mostra o que entrou e o que não. */
    @PostMapping(path = "/ui/scenarios/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    String importFiles(Caller caller, @RequestParam(name = "files", required = false) List<MultipartFile> uploads,
                       Model model) {
        ScenarioFiles.Imported imported = files.importFiles(caller.id(), uploads);
        model.addAttribute("imported", imported.created().size());
        model.addAttribute("importErrors", imported.errors());
        model.addAttribute("aba", "meus");
        return scenarios(caller, model);
    }

    @PostMapping("/ui/scenarios/{id}/delete")
    String deleteScenario(Caller caller, @PathVariable String id, Model model) {
        scenarios.delete(caller.id(), id);
        model.addAttribute("aba", "meus");
        return scenarios(caller, model);
    }

    /**
     * "Delete my scenarios" of "My data" (issue #245): the scenarios of one's own that the page
     * counted in its question, by id, so that one made since in another tab stays. The public ones
     * are not in the area, and the runs keep the configuration they ran with.
     */
    @PostMapping("/ui/scenarios/delete")
    String deleteScenarios(Caller caller, @RequestParam List<String> ids, Model model) {
        ids.forEach(id -> scenarios.delete(caller.id(), id));
        model.addAttribute("aba", "meus");
        return scenarios(caller, model);
    }

    @GetMapping("/ui/runs")
    String runs(Caller caller, Model model) {
        PublicScenarios publicScenarios = publicRead();
        List<RunManifest> manifests = runs.list(caller.id());
        List<RunRow> rows = manifests.stream().map(m -> row(caller, m, publicScenarios)).toList();
        model.addAttribute("runs", rows);
        model.addAttribute("batches", batchRows(manifests, rows));
        return "fragments :: runs";
    }

    /** The batches among these runs, in the order the list has their first run met. */
    static List<BatchRow> batchRows(List<RunManifest> manifests, List<RunRow> rows) {
        Map<String, List<Integer>> byBatch = new LinkedHashMap<>();
        for (int i = 0; i < manifests.size(); i++) {
            String id = manifests.get(i).batchId();
            if (id != null) {
                byBatch.computeIfAbsent(id, k -> new ArrayList<>()).add(i);
            }
        }
        List<BatchRow> out = new ArrayList<>();
        byBatch.forEach((id, idx) -> {
            // the first run created names the batch and says when it began
            int first = idx.stream().min(Comparator.comparing(i -> manifests.get(i).createdAt())).orElseThrow();
            RunRow r = rows.get(first);
            int finished = (int) idx.stream().map(i -> manifests.get(i).status())
                    .filter(s -> s != RunStatus.QUEUED && s != RunStatus.RUNNING).count();
            out.add(new BatchRow(id, r.scenarioName(), r.code(), r.scenarioCode(), idx.size(), finished,
                    r.createdIso(), r.createdDate(), r.createdTime()));
        });
        return out;
    }

    @PostMapping("/ui/runs")
    String submit(Caller caller,
                  @RequestParam(required = false) String publicScenarioId,
                  @RequestParam(required = false) String scenarioId,
                  @RequestParam(defaultValue = "false") boolean choice,
                  @RequestParam(required = false) List<String> saved,
                  Model model, HttpServletResponse response) {
        try {
            RunManifest m = simulations.submit(caller.id(), caller.origin(), sources.resolve(caller,
                    new ScenarioSources.RunRequest(null, scenarioId, publicScenarioId)),
                    SavedOutputs.leftOut(choice, saved, Set.of()));
            // a página abre a simulação nova na área de resultados
            response.setHeader("HX-Trigger", "{\"abrir-execucao\": \"" + m.runId() + "\"}");
        } catch (QuotaExceededException | InvalidScenarioException | NoSuchElementException | IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        return runs(caller, model);
    }

    /**
     * Importa uma simulação exportada (.zip). Devolve só a mensagem; o evento "execucoes" faz a
     * lista, que se atualiza a cada poucos segundos, se atualizar na hora.
     */
    @PostMapping(path = "/ui/runs/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    String importRun(Caller caller, @RequestParam(name = "file", required = false) MultipartFile file, Model model,
                     HttpServletResponse response) {
        String fileName = file == null || file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        if (file == null || file.isEmpty() && fileName.isBlank()) {
            model.addAttribute("importError", Messages.msg("import.noFile"));
        } else if (file.isEmpty()) {
            model.addAttribute("importError", Messages.msg("import.empty", fileName));
        } else if (fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
            // a scenario sent to the import of runs read as a zip with no entries, and the answer
            // was that manifest.json or config.json was missing (issue #72, S15)
            model.addAttribute("importError", Messages.msg("import.run.isScenario", fileName));
        } else {
            try (var in = file.getInputStream()) {
                RunManifest m = runs.importZip(caller.id(), in);
                model.addAttribute("importedRun", texts.runName(m));
                response.setHeader("HX-Trigger", "execucoes");
            } catch (IllegalArgumentException | java.io.IOException | QuotaExceededException e) {
                model.addAttribute("importError", file.getOriginalFilename() + ": " + e.getMessage());
            }
        }
        return "fragments :: runImport";
    }

    /**
     * A finished run of the example scenario, copied into the area of the caller and opened at once
     * (Phase 5, "the first 60 seconds": the first visit had nothing to look at before choosing a
     * scenario and waiting for it). The copy is computed by this server for its engine version
     * ({@link ExampleRun}); while it is not ready, the scenario runs as with "Run".
     */
    @PostMapping("/ui/runs/example")
    String example(Caller caller, Model model, HttpServletResponse response) {
        try {
            Scenario scenario = example.scenario()
                    .orElseThrow(() -> new NoSuchElementException(Messages.msg("route.notFound")));
            // the copy already in the area, if any: one per area, not one per click (issue #72, S14)
            Optional<RunManifest> copy = example.copyIn(caller.id()).or(() -> example.copyTo(caller.id()));
            RunManifest m;
            if (copy.isPresent()) {
                m = copy.get();
            } else {
                example.prepareInBackground();
                m = simulations.submit(caller.id(), caller.origin(), scenario);
            }
            response.setHeader("HX-Trigger", "{\"abrir-execucao\": \"" + m.runId() + "\"}");
        } catch (QuotaExceededException | InvalidScenarioException | NoSuchElementException | IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        return runs(caller, model);
    }

    /**
     * The same run again, from the scenario it was submitted with, seed included: the result can
     * be compared bit for bit (Phase 5, "research loop": there was no way back from a run to run
     * it again, and its scenario may have been edited or deleted since).
     *
     * @param complete saves everything, whatever the run left out: what is missing from a run comes with
     *                 another one, and the rest of it is the same (issue #255)
     */
    @PostMapping("/ui/runs/{id}/rerun")
    String rerun(Caller caller, @PathVariable String id, @RequestParam(defaultValue = "false") boolean complete,
                 Model model, HttpServletResponse response) {
        return resubmit(caller, id, false, complete, model, response);
    }

    /**
     * The same run again with the next seed, the seed of the run plus one: another sample of the
     * same configuration, as repetition i of {@code remoto sweep --seeds} takes the seed plus i.
     * "Run again" repeats the seed and gives the same results, bit for bit, so the screen had no
     * way to show that a run is a sample (issue #76). The next seed is worked out here, and not in
     * the page, where a seed past 2^53 would lose its last digits.
     */
    @PostMapping("/ui/runs/{id}/rerun-next-seed")
    String rerunNextSeed(Caller caller, @PathVariable String id, Model model, HttpServletResponse response) {
        return resubmit(caller, id, true, false, model, response);
    }

    /** The run again; it leaves out what the run left out, unless {@code complete}. */
    private String resubmit(Caller caller, String id, boolean nextSeed, boolean complete, Model model,
                            HttpServletResponse response) {
        try {
            Scenario scenario = runs.config(caller.id(), id)
                    .orElseThrow(() -> new NoSuchElementException(Messages.msg("run.notFound")));
            if (nextSeed) {
                if (scenario.seed() == Long.MAX_VALUE) {
                    throw new IllegalArgumentException(Messages.msg("run.nextSeed.max"));
                }
                scenario = scenario.withSeed(scenario.seed() + 1);
            }
            Set<OutputGroup> leftOut = complete ? Set.of() : runs.find(caller.id(), id)
                    .map(run -> OutputGroup.parse(run.leftOut())).orElse(Set.of());
            RunManifest m = simulations.submit(caller.id(), caller.origin(), scenario, leftOut);
            response.setHeader("HX-Trigger", "{\"abrir-execucao\": \"" + m.runId() + "\"}");
        } catch (QuotaExceededException | InvalidScenarioException | NoSuchElementException | IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        return runs(caller, model);
    }

    /**
     * A copy of the scenario of a run, as the run ran it, in "Meus cenários" and open in the editor
     * (07/12/2026, asked by the user: when one's own scenario was deleted, its runs had no way back
     * to editing it, as the runs of a public scenario have with "Edit a copy"). The scenario comes
     * from the configuration kept with the run, seed included.
     */
    @PostMapping("/ui/runs/{id}/edit-copy")
    String editRunCopy(Caller caller, @PathVariable String id, Model model,
                       HttpServletRequest request, HttpServletResponse response) {
        Optional<Scenario> ran = runs.config(caller.id(), id);
        if (ran.isEmpty()) {
            // a 404, so that the page says the run is gone rather than "request failed (200)"
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            model.addAttribute("error", Messages.msg("run.notFound"));
            return runs(caller, model);
        }
        // Each click made one more copy, all with the same name, and the button stayed (issue #72,
        // S34 and S38): a copy of this run not edited since is opened again; when the copies there
        // are were edited, the new one has the date and the time in its name, as with "Copy".
        Scenario s = ran.get();
        List<Scenario> copies = s.name() == null ? List.of() : scenarios.list(caller.id()).stream()
                .filter(x -> x.name() != null && isCopyName(s.name(), x.name())).toList();
        String copy = copies.stream()
                .filter(x -> withName(x, s.name()).withId(null).equals(s.withId(null)))
                .map(Scenario::id).findFirst()
                .orElseGet(() -> scenarios.create(caller.id(), copies.isEmpty() ? s
                        : withName(s, newCopyName(caller, s.name()))).value().id());
        String lang = "?lang=" + LocaleContextHolder.getLocale().getLanguage();
        if (request.getHeader("HX-Request") != null) {
            response.setHeader("HX-Redirect", request.getContextPath() + "/editor/" + copy + lang);
            return "fragments :: vazio";
        }
        return "redirect:/editor/" + copy + lang;
    }

    /**
     * Keeps a run, or lets the retention take it again. A finished run is removed some days after
     * it ends whatever use its area has, unless it is kept (Phase 5, "life of the work": the page
     * said everything lasted while the area was in use, and offered no way to keep a run).
     */
    @PostMapping("/ui/runs/{id}/pin")
    String pin(Caller caller, @PathVariable String id, @RequestParam boolean pinned, Model model) {
        // a run still going is left alone: the service writes its manifest when it ends, and would
        // overwrite the pin (the list offers the pin only once the run has ended)
        if (!simulations.isActive(id)) {
            runs.find(caller.id(), id).ifPresent(m -> runs.save(caller.id(), m.withPinned(pinned)));
        }
        return runs(caller, model);
    }

    /**
     * Stops a run that is running or waiting: the "Cancel" beside the progress of the results
     * (06/12/2026, asked by the user: a run could be stopped only from its row in the list). Unlike
     * the ✕ of the row, it never deletes: a run that ended in the meantime stays as it is.
     */
    @PostMapping("/ui/runs/{id}/cancel")
    String cancel(Caller caller, @PathVariable String id, Model model) {
        simulations.cancel(caller.id(), id);
        return runs(caller, model);
    }

    @PostMapping("/ui/runs/{id}/delete")
    String deleteRun(Caller caller, @PathVariable String id, Model model) {
        if (!simulations.cancel(caller.id(), id)) {
            runs.delete(caller.id(), id);
        }
        return runs(caller, model);
    }

    /**
     * "Delete the simulations" of "My data" (issue #245): the finished runs that the page counted in
     * its question, by id. One that is waiting or running is left alone, whatever the page sent.
     */
    @PostMapping("/ui/runs/delete")
    String deleteRuns(Caller caller, @RequestParam List<String> ids, Model model) {
        ids.stream().filter(id -> !simulations.isActive(id))
                .filter(id -> runs.find(caller.id(), id).filter(m -> m.status().isTerminal()).isPresent())
                .forEach(id -> runs.delete(caller.id(), id));
        return runs(caller, model);
    }

    /**
     * The public scenarios as last read, without their configuration, with their origins, and the
     * {@link PublicScenarioCatalog#signature()} of that reading.
     */
    private record PublicScenarios(long signature, List<Scenario> scenarios, java.util.Map<String, String> calibratedFrom,
                                   java.util.Map<String, PublicScenarioCatalog.Origin> origins) {
    }

    private volatile PublicScenarios lastPublicRead;

    /**
     * The public scenarios that name the rows of the runs, read again only when the folder changes
     * (issue #54): the list of runs comes back every 4 s, and each run of one's own scenario read
     * every file again, megabytes of JSON, so that an area with a dozen such runs took more than a
     * second a poll. Only the names of these are used, so what is kept is what {@link ScenarioTexts}
     * keeps, without the configurations: with them this held some 85 MB for as long as the
     * application was up (issue #257). The calibrated clones among them come along (issue #169), to
     * say which runs are of legacy ones.
     */
    private PublicScenarios publicRead() {
        long signature = catalog.signature();
        PublicScenarios read = lastPublicRead;
        if (read == null || read.signature() != signature) {
            read = new PublicScenarios(signature, texts.titles(), catalog.calibratedFrom(), catalog.origins());
            lastPublicRead = read;
        }
        return read;
    }

    /**
     * A run as the lists show it: by the code and the name of its scenario ("B1 Curva do reflexo
     * H..."), or, for a copy of a public scenario, by the name of that scenario and whose copy it is,
     * as the card of the copy shows it. The run and the scenario are no longer named by their ids
     * here: those are in the provenance of the results.
     */
    private RunRow row(Caller caller, RunManifest m, PublicScenarios read) {
        List<Scenario> publicScenarios = read.scenarios();
        Integer percent = simulations.liveProgress(m.runId()).map(f -> (int) Math.round(f * 100)).orElse(null);
        String origin = sources.origin(caller, m);
        boolean isPublic = "public".equals(origin);
        String id = FormerScenarios.current(m.scenarioId()); // a run made before the scenario was renamed
        String code = isPublic ? ScenarioGroups.codeOf(id) : "";
        OwnLabel own = isPublic ? null : ownLabel(m.scenarioName(), publicScenarios);
        String name = own != null && own.copyOf() != null ? own.name() : texts.runName(m, publicScenarios);
        return new RunRow(m.runId(), name, durations.of(caller.id(), m), m.status(), label(m.status()),
                percent,
                created("date").format(m.createdAt()), created("time").format(m.createdAt()),
                m.createdAt().toString(), elapsed(m),
                simulations.isActive(m.runId()), m.pinned(),
                id, origin,
                code.isEmpty() ? null : code, own == null ? null : own.copyOf(),
                isPublic ? ScenarioGroups.themeLabel(id) : null,
                isPublic && !code.isEmpty() ? legacy(id, read.calibratedFrom()) : null, m.seed());
    }

    /**
     * For a legacy public scenario, the codes of its calibrated versions, or the
     * empty string when it has none; {@code null} for one that is not legacy (issue #169). The results of a
     * run of a legacy scenario say that it validates published work, and which to use for a new one.
     */
    static String legacy(String id, java.util.Map<String, String> calibratedFrom) {
        if (!PublicScenarioCatalog.isLegacy(id)) {
            return null;
        }
        return String.join(", ", ScenarioGroups.calibratedVersions(calibratedFrom).getOrDefault(id, List.of())
                .stream().map(ScenarioGroups::codeOf).toList());
    }

    static String label(RunStatus status) {
        return Messages.msg("status." + status.name());
    }

    /** Do início ao fim da simulação (ou até agora, se ainda roda); "—" se não chegou a começar. */
    static String elapsed(RunManifest m) {
        if (m.startedAt() == null) {
            return "—";
        }
        Instant end = m.finishedAt() != null ? m.finishedAt() : Instant.now();
        long s = Math.max(0, Duration.between(m.startedAt(), end).toSeconds());
        if (s < 60) {
            return s + " s";
        }
        if (s < 3600) {
            return String.format("%d min %02d s", s / 60, s % 60);
        }
        return String.format("%d h %02d min", s / 3600, (s % 3600) / 60);
    }
}
