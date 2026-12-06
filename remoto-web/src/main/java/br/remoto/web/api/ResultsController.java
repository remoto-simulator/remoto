package br.remoto.web.api;

import br.remoto.core.model.emg.LayeredEmgNoise;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.web.i18n.Messages;
import br.remoto.web.results.InitialGraphic;
import br.remoto.web.results.ResultLabels;
import br.remoto.web.results.ResultCatalog;
import br.remoto.web.results.ResultMenu;
import br.remoto.web.results.ResultViews;
import br.remoto.web.security.Caller;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * A tela de resultados do motor original: os menus de uma execução e cada gráfico (ou tabela), em
 * JSON para a página e em CSV para baixar, como a opção "file" do site antigo.
 */
@Tag(name = "Results", description = "The result menu of a run, and the views built from it")
@RestController
@RequestMapping("/api/runs/{id}")
class ResultsController {

    private final RunRepository runs;

    ResultsController(RunRepository runs) {
        this.runs = runs;
    }

    /**
     * A tela de resultados é a do motor original. Execuções antigas do motor provisório (já
     * removido) gravaram saídas com os mesmos nomes, mas ficam com os gráficos simples.
     */
    @Operation(summary = "The result menu of a run",
            description = "What the run has to show, as the original engine lays it out. A run of any other engine answers with an empty menu.")
    @GetMapping("/menu")
    ResultMenu.Menu menu(Caller caller, @PathVariable String id) {
        Path dir = runs.resultsDir(caller.id(), find(caller, id).runId());
        java.util.Optional<Scenario> scenario = runs.config(caller.id(), id);
        boolean original = scenario.map(s -> Scenario.ENGINE_LEGACY.equals(s.engineOrDefault())).orElse(false);
        if (!original) {
            return ResultMenu.none();
        }
        ResultMenu.Menu menu = ResultMenu.build(catalog(caller, id, dir), dir);
        // labels in the language of the page; the values the page sends back stay as codes
        return ResultLabels.localize(menu.withInitial(InitialGraphic.choose(menu, scenario.get().legacy(), dir)));
    }

    @Operation(summary = "One view of the results: a chart, a table or its statistics",
            description = "The parameters are the fields of the original result screen; the ones left out keep its defaults. "
                    + "For the EMG, emgNoiseModel=layered replaces the white noise of that screen with the layered "
                    + "noise of a recording: emgFloorUv, emgSlope, emgAcHz, emgFloorUpToHz, emgMainsUv, emgMainsHz "
                    + "and emgDriftUv, levels in uV RMS, and emgSnrDb, which scales the three levels so that the "
                    + "floor is that many dB below the RMS of the simulated EMG (none: the levels as given). "
                    + "The ones left out take the defaults of the screen.")
    @GetMapping("/view")
    ResultViews.View view(Caller caller, @PathVariable String id, ViewParams p) {
        return ResultLabels.localize(views(caller, id).view(p.options()));
    }

    @Operation(summary = "The same view as a CSV download",
            description = "The same parameters as /view, with every point: the browser gets a reduced "
                    + "series, the file does not. The file begins with a provenance block in comment "
                    + "lines (#): run, scenario, scenario SHA-256, seed, engine version and the view "
                    + "parameters that change the numbers. Without it the file cannot be traced back "
                    + "to what produced it.")
    @GetMapping(path = "/view.csv", produces = "text/csv")
    ResponseEntity<byte[]> csv(Caller caller, @PathVariable String id, ViewParams p) {
        RunManifest manifest = find(caller, id);
        ResultViews.Options o = p.options();
        ResultViews.View v = views(caller, id).view(new ResultViews.Options(o.type(), o.element(), o.nucleus(),
                o.neuron(), o.graphic(), o.spec(), o.emgFilter(), o.fcLow(), o.fcHigh(), o.emgNoise(),
                o.emgAttenuation(), o.emgDecimation(), o.analysis(), o.fftPoints(), o.periodic(), o.xmin(), o.xmax(),
                o.ymin(), o.ymax(), o.fftXmin(), o.fftXmax(), o.fftYmin(), o.fftYmax(),
                ResultViews.ALL_POINTS, o.emgLayers()));
        // o id da execucao entra no nome: sem ele, dois downloads do mesmo grafico de execucoes
        // diferentes saem com nome identico, e quem coleta dados sobrescreve um com o outro
        String file = (fileName(o) + "-" + manifest.runId()).replaceAll("[^A-Za-z0-9_-]", "_");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body((proveniencia(manifest, o) + csv(v)).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Os parâmetros da tela (nomes em inglês, como os campos de lá); os ausentes ficam com os
     * padrões da tela antiga.
     */
    record ViewParams(String type, String element, String nucleus, String neuron, String graphic, String spec,
                      String emgFilter, Double fcLow, Double fcHigh, Boolean emgNoise, Boolean emgAttenuation,
                      Integer emgDecimation, String analysis, Integer fftPoints, Boolean periodic,
                      Double xmin, Double xmax, Double ymin, Double ymax,
                      Double fftXmin, Double fftXmax, Double fftYmin, Double fftYmax, Integer maxPoints,
                      String emgNoiseModel, Double emgFloorUv, Double emgSlope, Double emgAcHz, Double emgFloorUpToHz,
                      Double emgMainsUv, Double emgMainsHz, Double emgDriftUv, String emgSnrDb) {

        /**
         * The layered noise asked for (issue #21), or null for the white noise of the original
         * screen. A field left out takes the default of the screen; a field out of range is refused
         * with its name, as the screen shows it. {@code emgSnrDb=none} keeps the levels absolute.
         */
        LayeredEmgNoise.Profile emgLayers() {
            if (emgNoiseModel == null || emgNoiseModel.isBlank() || "white".equals(emgNoiseModel.trim())) {
                return null;
            }
            if (!"layered".equals(emgNoiseModel.trim())) {
                throw new IllegalArgumentException(Messages.msg("results.emgNoiseModel", emgNoiseModel));
            }
            LayeredEmgNoise.Profile d = LayeredEmgNoise.Profile.DEFAULT;
            double floor = or(emgFloorUv, d.floorUv());
            double slope = or(emgSlope, d.slope());
            double ac = or(emgAcHz, d.acCouplingHz());
            double upTo = or(emgFloorUpToHz, d.floorUpToHz());
            double mains = or(emgMainsUv, d.mainsUv());
            double mainsHz = or(emgMainsHz, d.mainsHz());
            double drift = or(emgDriftUv, d.driftUv());
            double snr = snrDb(d.snrDb());
            String bad = LayeredEmgNoise.Profile.invalid(floor, slope, ac, upTo, mains, mainsHz, drift, snr);
            if (bad != null) {
                throw new IllegalArgumentException(Messages.msg("results.emgLayers", Messages.msg("js.r.emgLayer." + bad)));
            }
            return new LayeredEmgNoise.Profile(floor, slope, ac, upTo, mains, mainsHz, drift, snr);
        }

        /** The ratio asked for: the default when left out, NaN for "none", refused when not a number. */
        private double snrDb(double fallback) {
            if (emgSnrDb == null || emgSnrDb.isBlank()) {
                return fallback;
            }
            String v = emgSnrDb.trim();
            if ("none".equalsIgnoreCase(v)) {
                return Double.NaN;
            }
            try {
                double snr = Double.parseDouble(v.replace(',', '.'));
                return Double.isNaN(snr) ? Double.POSITIVE_INFINITY : snr;
            } catch (NumberFormatException e) {
                return Double.POSITIVE_INFINITY;
            }
        }

        private static double or(Double value, double fallback) {
            return value == null ? fallback : value;
        }

        ResultViews.Options options() {
            return new ResultViews.Options(type, element, nucleus, neuron, graphic, spec, emgFilter,
                    fcLow == null ? ResultViews.DEFAULT_FC_LOW : fcLow,
                    fcHigh == null ? ResultViews.DEFAULT_FC_HIGH : fcHigh,
                    emgNoise == null || emgNoise, emgAttenuation == null || emgAttenuation,
                    emgDecimation == null ? 1 : emgDecimation, analysis, fftPoints == null ? 0 : fftPoints,
                    periodic != null && periodic, xmin, xmax, ymin, ymax, fftXmin, fftXmax, fftYmin, fftYmax,
                    // negativo e o pedido interno de serie inteira (ALL_POINTS), e nao pode
                    // vir de fora: o grafico sem teto serializaria milhoes de pontos
                    maxPoints == null ? 0 : Math.max(0, maxPoints), emgLayers());
        }
    }

    /**
     * O nome do arquivo baixado: o da tabela, nas telas de tabela (que não têm gráfico escolhido —
     * o nome saía com o gráfico padrão, "spikeTimes"), e o do gráfico nas outras.
     */
    static String fileName(ResultViews.Options o) {
        String neuron = "todos".equals(o.neuron()) ? "all" : o.neuron();
        return switch (o.type()) {
            case "summary" -> "summary";
            case "properties" -> "properties-" + o.element() + "-" + o.nucleus();
            default -> o.graphic() + "-" + o.nucleus() + "-" + neuron;
        };
    }

    /**
     * O bloco de proveniencia que abre o arquivo, em linhas de comentario.
     *
     * <p>Existe porque semente, versao do motor e SHA do cenario estavam no manifesto e nao saiam
     * da tela: o CSV baixado tinha apenas x e y. Um arquivo de exportacao cientifica sem
     * proveniencia nao pode ser rastreado ate o que o produziu, e quem o recebe de terceiros nao
     * tem como repetir a simulacao.
     *
     * <p>Os parametros da visao entram porque mudam os numeros: a janela em x escolhe o intervalo
     * de analise, o filtro e a decimacao mudam o EMG, e os ajustes de FFT mudam o espectro. Dois
     * arquivos do mesmo grafico com janelas diferentes contem series diferentes, e so o bloco
     * distingue um do outro.
     *
     * <p>Linhas com {@code #} sao a convencao de comentario que pandas ({@code comment='#'}) e R
     * ({@code comment.char="#"}) entendem. O cabecalho das colunas continua sendo a primeira linha
     * que nao e comentario.
     */
    static String proveniencia(RunManifest m, ResultViews.Options o) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ReMoto 4 — result export\n");
        linha(sb, "run", m.runId());
        linha(sb, "scenario", m.scenarioId());
        linha(sb, "scenario name", m.scenarioName());
        linha(sb, "scenario sha256", m.scenarioSha256());
        linha(sb, "seed", String.valueOf(m.seed()));
        linha(sb, "engine version", m.engineVersion());
        linha(sb, "finished at", m.finishedAt() == null ? null : m.finishedAt().toString());
        linha(sb, "view", fileName(o));
        if (o.xmin() != null || o.xmax() != null) {
            linha(sb, "x window", valor(o.xmin()) + " to " + valor(o.xmax()));
        }
        if (o.ymin() != null || o.ymax() != null) {
            linha(sb, "y limits (display only)", valor(o.ymin()) + " to " + valor(o.ymax()));
        }
        if ("fft".equals(o.analysis())) {
            linha(sb, "fft points", o.fftPoints() == 0 ? "all" : String.valueOf(o.fftPoints()));
            linha(sb, "fft periodic", String.valueOf(o.periodic()));
        }
        if (o.emgDecimation() != 1) {
            linha(sb, "emg decimation", String.valueOf(o.emgDecimation()));
        }
        if (o.emgFilter() != null && !o.emgFilter().isBlank()) {
            linha(sb, "emg filter", o.emgFilter() + " [" + valor(o.fcLow()) + ", " + valor(o.fcHigh()) + "] Hz");
        }
        if ("EMG".equals(o.graphic())) {
            linha(sb, "emg noise", emgNoise(o));
        }
        return sb.append("#\n").toString();
    }

    /** The noise of an EMG view, as the file must say it: it changes every number of the series. */
    static String emgNoise(ResultViews.Options o) {
        if (!o.emgNoise()) {
            return "off";
        }
        LayeredEmgNoise.Profile p = o.emgLayers();
        if (p == null) {
            return "white, uniform, mean |EMG| x noiseEMG of the scenario";
        }
        return "layered: floor " + number(p.floorUv()) + " uV RMS, slope " + number(p.slope()) + ", AC coupling "
                + number(p.acCouplingHz()) + " Hz, up to " + number(p.floorUpToHz()) + " Hz; mains "
                + number(p.mainsUv()) + " uV RMS at " + number(p.mainsHz()) + " Hz; drift " + number(p.driftUv())
                + " uV RMS; " + (p.relative() ? "levels scaled together so that the floor is " + number(p.snrDb())
                + " dB below the RMS of the simulated EMG" : "levels as given");
    }

    private static void linha(StringBuilder sb, String chave, String valor) {
        if (valor != null && !valor.isBlank()) {
            sb.append("# ").append(chave).append(": ").append(valor.replace("\n", " ")).append('\n');
        }
    }

    private static String valor(Double v) {
        return v == null ? "-" : number(v);
    }

    static String csv(ResultViews.View v) {
        StringBuilder sb = new StringBuilder();
        if (v.table() != null) {
            sb.append(String.join(",", v.table().columns())).append('\n');
            for (List<String> row : v.table().rows()) {
                sb.append(String.join(",", row.stream().map(ResultsController::cell).toList())).append('\n');
            }
            return sb.toString();
        }
        if (v.stats() != null) {
            ResultViews.Stats s = v.stats();
            // interface risk 15: the seven numbers had no unit, in the file as on the screen; the
            // quantity they describe goes first, as a comment, so the first row stays the same
            sb.append("# statistics of: ").append(v.title()).append(" - ").append(v.yLabel())
                    .append("; variance in the square of that unit; coefficient of variation = SD / mean, no unit\n");
            sb.append("Number of points,").append(s.points()).append('\n')
                    .append("Mean,").append(number(s.mean())).append('\n')
                    .append("Variance,").append(number(s.variance())).append('\n')
                    .append("Standard deviation,").append(number(s.std())).append('\n')
                    .append("Coeficient of variation,").append(number(s.cv())).append('\n')
                    .append("Minimum value,").append(number(s.min())).append('\n')
                    .append("Maximum value,").append(number(s.max())).append('\n');
            return sb.toString();
        }
        for (ResultViews.Series s : v.series()) {
            sb.append(cell(v.xLabel())).append(',').append(cell(s.label() + " - " + v.yLabel())).append('\n');
            for (int i = 0; i < s.x().length; i++) {
                sb.append(number(s.x()[i])).append(',').append(number(s.y()[i])).append('\n');
            }
        }
        return sb.toString();
    }

    private static String number(double v) {
        return Double.toString(v);
    }

    private static String cell(String text) {
        if (text.indexOf(',') < 0 && text.indexOf('"') < 0) {
            return text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    private ResultViews views(Caller caller, String id) {
        RunManifest m = find(caller, id);
        Path dir = runs.resultsDir(caller.id(), id);
        return new ResultViews(dir, catalog(caller, id, dir), m.seed());
    }

    private ResultCatalog catalog(Caller caller, String id, Path dir) {
        return ResultCatalog.read(dir, runs.resultNames(caller.id(), id));
    }

    private RunManifest find(Caller caller, String id) {
        return runs.find(caller.id(), id).orElseThrow(() -> new NoSuchElementException(Messages.msg("run.notFound")));
    }
}
