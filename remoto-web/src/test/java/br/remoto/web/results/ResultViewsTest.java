package br.remoto.web.results;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.legacy.LegacyDatabase;
import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.run.CsvGzResultSink;
import br.remoto.storage.run.ResultFiles;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A tela de resultados sobre execuções de verdade do motor original: todo gráfico que o menu
 * oferece tem de sair sem erro, e os cálculos conferem com o que a tela antiga fazia.
 */
class ResultViewsTest {

    private static final double DURATION_MS = 100;
    private static final long SEED = 17;

    @TempDir
    static Path tmp;
    private static Path soleus;
    private static Path renshaw;

    @BeforeAll
    static void run() throws Exception {
        Path repo = Path.of(System.getProperty("remoto.legacy.db")).getParent().getParent();
        JsonMapper mapper = JsonMapper.builder().build();
        @SuppressWarnings("unchecked")
        Map<String, Object> m = mapper.readValue(Files.readAllBytes(
                repo.resolve("scenarios/legacy-soleus-contraction.json")), LinkedHashMap.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> legacy = (Map<String, Object>) m.get("legacy");
        legacy.put("settings", Map.of("cdMuscleModel", "hill", "cdJointModel", "pendulum"));
        injectSineCurrent(legacy);
        JsonCodec json = new JsonCodec();
        Scenario scenario = json.fromBytes(mapper.writeValueAsBytes(m), Scenario.class).withDuration(DURATION_MS)
                .withSeed(SEED);
        soleus = Files.createDirectories(tmp.resolve("soleus"));
        new LegacyEngine(2).run(scenario, context(new CsvGzResultSink(soleus)));

        try (LegacyDatabase db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")))) {
            Scenario rc = json.fromBytes(json.toBytes(db.exportScenario(44)), Scenario.class).withDuration(DURATION_MS);
            renshaw = Files.createDirectories(tmp.resolve("renshaw"));
            new LegacyEngine(2).run(rc, context(new CsvGzResultSink(renshaw)));
        }
    }

    /** Corrente senoidal nos motoneurônios S do sóleo: 8 nA + 4 nA a 10 Hz. */
    @SuppressWarnings("unchecked")
    private static void injectSineCurrent(Map<String, Object> legacy) {
        Map<String, Object> table = (Map<String, Object>) ((Map<String, Object>) legacy.get("tables")).get("INJECTED_CURRENT");
        List<String> c = (List<String>) table.get("columns");
        for (Object o : (List<Object>) table.get("rows")) {
            List<Object> r = (List<Object>) o;
            if ("SOL".equals(r.get(c.indexOf("CD_NUCLEUS"))) && "S".equals(r.get(c.indexOf("CD_NEURON_TYPE")))) {
                r.set(c.indexOf("ACTIVE"), 1);
                r.set(c.indexOf("IMAX"), 8);
                r.set(c.indexOf("CD_SIGNAL"), "sine");
                r.set(c.indexOf("TFIN"), DURATION_MS);
                r.set(c.indexOf("AMP"), 4);
                r.set(c.indexOf("FREQ"), 10);
            }
        }
    }

    private static RunContext context(ResultSink sink) {
        return new RunContext() {
            public void progress(double fraction) {
            }

            public boolean isCancelled() {
                return false;
            }

            public ResultSink results() {
                return sink;
            }
        };
    }

    private static ResultCatalog catalog(Path dir) throws Exception {
        List<String> names = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".csv.gz"))
                    .forEach(n -> names.add(n.substring(0, n.length() - ".csv.gz".length())));
        }
        return ResultCatalog.read(dir, names);
    }

    private static ResultViews.Options options(String type, String element, String nucleus, String neuron,
                                               String graphic, String spec) {
        return new ResultViews.Options(type, element, nucleus, neuron, graphic, spec, null,
                ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, null, 0, false,
                null, null, null, null, null, null, null, null, 0);
    }

    /** Percorre o menu inteiro e pede cada gráfico, com cada neurônio e especificação. */
    private static List<String> everything(Path dir) throws Exception {
        ResultCatalog catalog = catalog(dir);
        ResultMenu.Menu menu = ResultMenu.build(catalog, dir);
        ResultViews views = new ResultViews(dir, catalog, SEED);
        List<String> problems = new ArrayList<>();
        int count = 0;
        for (ResultMenu.Option m : menu.muscles()) {
            for (ResultMenu.GraphicOption g : menu.biomechanical().get(m.value())) {
                for (ResultMenu.Option u : menu.motorUnits().get(m.value())) {
                    count += check(views, options("biomechanical", "", m.value(), u.value(), g.value(), ""), problems);
                }
            }
        }
        for (ResultMenu.Element e : menu.neural()) {
            for (ResultMenu.Option n : e.nuclei()) {
                for (ResultMenu.GraphicOption g : e.graphics().get(n.value())) {
                    for (ResultMenu.Option neuron : e.neurons().get(n.value())) {
                        if (g.stored() != neuron.value().contains(":")) {
                            continue;
                        }
                        List<ResultMenu.Option> specs = g.specs().isEmpty() ? List.of(new ResultMenu.Option("", ""))
                                : g.specs();
                        for (ResultMenu.Option spec : specs) {
                            count += check(views, options("neural", e.value(), n.value(), neuron.value(), g.value(),
                                    spec.value()), problems);
                        }
                    }
                }
            }
        }
        for (ResultMenu.Option p : menu.properties()) {
            String[] parts = p.value().split(":");
            count += check(views, options("properties", parts[0], parts[1], "", "", ""), problems);
        }
        count += check(views, options("summary", "", "", "", "", ""), problems);
        assertThat(count).isGreaterThan(50);
        return problems;
    }

    private static int check(ResultViews views, ResultViews.Options o, List<String> problems) {
        try {
            ResultViews.View v = views.view(o);
            if (v.title() == null || (v.series().isEmpty() && v.table() == null && v.message() == null)) {
                problems.add(o + ": vista vazia sem explicação");
            }
        } catch (RuntimeException e) {
            problems.add(o.type() + " " + o.element() + " " + o.nucleus() + " " + o.neuron() + " " + o.graphic() + " "
                    + o.spec() + ": " + e);
        }
        return 1;
    }

    @Test
    void todoGraficoDoMenuSaiSemErro() throws Exception {
        assertThat(everything(soleus)).isEmpty();
        assertThat(everything(renshaw)).isEmpty();
    }

    @Test
    void oMenuTemOsElementosDaExecucao() throws Exception {
        ResultMenu.Menu soleusMenu = ResultMenu.build(catalog(soleus), soleus);
        assertThat(soleusMenu.complete()).isTrue();
        assertThat(soleusMenu.neural()).extracting(ResultMenu.Element::value).contains("mns", "afs", "dts");
        assertThat(soleusMenu.biomechanical().get("SOL")).extracting(ResultMenu.GraphicOption::value)
                .contains("muscleLength", "tendonForce", "jointAngle", "jointAngleVsJointTorque", "EMG");
        assertThat(soleusMenu.types()).extracting(ResultMenu.Option::value)
                .contains("biomechanical", "neural", "properties", "summary", "preset:generalForSoleus");

        ResultMenu.Menu rcMenu = ResultMenu.build(catalog(renshaw), renshaw);
        ResultMenu.Element ins = rcMenu.neural().stream().filter(e -> e.value().equals("ins")).findFirst().orElseThrow();
        assertThat(ins.neurons().get("IN_ext")).extracting(ResultMenu.Option::value).contains("RC", "RC:1");
    }

    /** O EMG com as opções padrão é o {@code emg-SOL} do motor; refeito a partir do bruto, sai igual. */
    @Test
    void emgPadraoEOMesmoDoMotor() throws Exception {
        ResultCatalog catalog = catalog(soleus);
        ResultViews views = new ResultViews(soleus, catalog, SEED);
        ResultViews.View fromEngine = views.view(options("biomechanical", "", "SOL", "todos", "EMG", ""));
        ResultViews.View manual = new ResultViews(soleus, catalog, SEED).recomputingDefaultEmg()
                .view(options("biomechanical", "", "SOL", "todos", "EMG", ""));
        double[] a = fromEngine.series().get(0).y();
        double[] b = manual.series().get(0).y();
        assertThat(b).hasSameSizeAs(a);
        assertThat(b).containsExactly(a);
    }

    /** A run of an engine before {@code wno1} is drawn with the noise it had, and not with four times it (issue #241). */
    @Test
    void aRunOfAnEarlierEngineKeepsItsNoise() throws Exception {
        ResultCatalog catalog = catalog(soleus);
        java.util.function.BiFunction<String, Boolean, double[]> emg = (version, noise) ->
                new ResultViews(soleus, catalog, SEED, version).view(new ResultViews.Options("biomechanical", "", "SOL",
                        "todos", "EMG", "", "noFiltering", 50, 1000, noise, true, 1, null, 0, false, null, null, null, null,
                        null, null, null, null, ResultViews.ALL_POINTS)).series().get(0).y();
        String now = br.remoto.core.engine.legacy.LegacyEngine.VERSION;
        double[] raw = emg.apply(now, false);
        double[] current = emg.apply(now, true);
        double[] earlier = emg.apply(now.replace("-wno1-one1", ""), true);
        double level = 0;
        for (int i = 0; i < raw.length; i++) {
            level = Math.max(level, (4 * (earlier[i] - raw[i]) - (current[i] - raw[i])) / 2);
        }
        assertThat(level).isPositive();
        for (int i = 0; i < raw.length; i++) {
            assertThat(earlier[i] - raw[i]).isBetween(-1e-9, level + 1e-9);
            assertThat(current[i] - raw[i]).isCloseTo(4 * (earlier[i] - raw[i]) - 2 * level, org.assertj.core.data.Offset.offset(1e-9));
        }
    }

    @Test
    void correnteInjetadaEOValorQueAMembranaUsou() throws Exception {
        ResultViews views = new ResultViews(soleus, catalog(soleus), SEED);
        ResultViews.View v = views.view(options("neural", "mns", "SOL", "S:1", "injectedCurrent", ""));
        double[] t = v.series().get(0).x();
        double[] i = v.series().get(0).y();
        assertThat(t).hasSize((int) (DURATION_MS / 0.05));
        for (int k = 0; k < t.length; k += 97) {
            assertThat(i[k]).isCloseTo(8 + 4 * Math.sin(2 * Math.PI * 10 * t[k] / 1000), org.assertj.core.data.Offset.offset(1e-9));
        }
    }

    @Test
    void frequenciaIntervalosEHistogramaSaemDosMesmosDisparos() throws Exception {
        ResultViews views = new ResultViews(soleus, catalog(soleus), SEED);
        ResultViews.View isi = views.view(options("neural", "mns", "SOL", "todos", "ISI", ""));
        ResultViews.View ifr = views.view(options("neural", "mns", "SOL", "todos", "firingRate", ""));
        ResultViews.View hist = views.view(options("neural", "mns", "SOL", "todos", "histogram", ""));
        double[] intervals = isi.series().get(0).y();
        assertThat(intervals).isNotEmpty();
        double total = 0;
        for (double c : hist.series().get(0).y()) {
            total += c;
        }
        assertThat(total).isEqualTo(intervals.length);
        assertThat(ifr.series().get(0).y()).hasSize(intervals.length);
        // número de intervalos = disparos - unidades que dispararam
        ResultFiles.Columns spikes = ResultFiles.read(soleus, "disparos-SOL", Integer.MAX_VALUE);
        long units = java.util.Arrays.stream(spikes.y()).distinct().count();
        assertThat(intervals.length).isEqualTo(spikes.y().length - (int) units);
    }

    /**
     * Interface risk 8: every graphic the menu marks as not uniform must refuse the FFT with an
     * explanation, and every uniform one must still give a spectrum. A failure means the page and
     * the server disagree: either a FFT of spike times or rates is computed again, or a sampled
     * signal lost its FFT.
     */
    @Test
    void fftOnlyOnUniformlySampledGraphics() throws Exception {
        ResultCatalog catalog = catalog(soleus);
        ResultMenu.Menu menu = ResultMenu.build(catalog, soleus);
        ResultViews views = new ResultViews(soleus, catalog, SEED);
        int refused = 0;
        int computed = 0;
        for (ResultMenu.Element e : menu.neural()) {
            for (ResultMenu.Option n : e.nuclei()) {
                for (ResultMenu.GraphicOption g : e.graphics().get(n.value())) {
                    ResultMenu.Option neuron = e.neurons().get(n.value()).stream()
                            .filter(x -> g.stored() == x.value().contains(":")).findFirst().orElse(null);
                    if (neuron == null) {
                        continue;
                    }
                    String spec = g.specs().isEmpty() ? "" : g.specs().get(0).value();
                    ResultViews.View v = views.view(new ResultViews.Options("neural", e.value(), n.value(),
                            neuron.value(), g.value(), spec, null, 50, 1000, true, true, 1, "fft", 0, false,
                            null, null, null, null, null, null, null, null, 20_000));
                    if (!g.uniform()) {
                        // the histogram never takes an analysis and comes back as itself
                        assertThat(v.xLabel()).as("FFT of %s/%s must not produce a spectrum", e.value(), g.value())
                                .isNotEqualTo("Frequency [Hz]");
                        if (v.series().isEmpty()) {
                            assertThat(v.message()).as("the refusal of %s must say why", g.value()).contains("FFT");
                            refused++;
                        }
                    } else if (!v.series().isEmpty()) {
                        computed++;
                    }
                }
            }
        }
        assertThat(refused).as("the soleus run offers spike times, rates and intervals").isGreaterThan(3);
        assertThat(computed).as("the soleus run offers soma potentials and conductances").isGreaterThan(0);
    }

    /**
     * Issue #21: the layered noise of a recording, an option of the EMG screen. The noise is the
     * same whatever the muscle does, so the EMG with the layers minus the EMG without noise is the
     * same series with and without the attenuation of the MUAPs, and its RMS is the level of the
     * floor. A failure means the noise came to depend on the signal, lost its level, changed from
     * one request to the next, or took the place of the white noise as the default.
     */
    @Test
    void layeredNoiseIsAnOptionAndTheWhiteNoiseStaysTheDefault() throws Exception {
        ResultViews views = new ResultViews(soleus, catalog(soleus), SEED);
        java.util.function.BiFunction<Boolean, br.remoto.core.model.emg.LayeredEmgNoise.Profile, double[]> emg =
                (attenuation, layers) -> views.view(new ResultViews.Options("biomechanical", "", "SOL", "todos",
                        "EMG", "", "noFiltering", 50, 1000, layers != null, attenuation, 1, null, 0, false, null,
                        null, null, null, null, null, null, null, 0, layers)).series().get(0).y();
        var floorOnly = new br.remoto.core.model.emg.LayeredEmgNoise.Profile(5, -0.5, 10, 1000, 0, 60, 0, Double.NaN);
        var all = br.remoto.core.model.emg.LayeredEmgNoise.Profile.DEFAULT;

        double[] raw = emg.apply(true, null);
        double[] rawFlat = emg.apply(false, null);
        assertThat(raw).as("the attenuation changes the signal, or this test proves nothing").isNotEqualTo(rawFlat);
        double[] noisy = emg.apply(true, floorOnly);
        double[] noisyFlat = emg.apply(false, floorOnly);
        double sum = 0;
        for (int i = 0; i < raw.length; i++) {
            double n = noisy[i] - raw[i];
            assertThat(noisyFlat[i] - rawFlat[i]).isCloseTo(n, org.assertj.core.api.Assertions.within(1e-12));
            sum += n * n;
        }
        assertThat(Math.sqrt(sum / raw.length)).as("RMS of the floor, in mV")
                .isCloseTo(0.005, org.assertj.core.api.Assertions.within(1e-9));

        assertThat(emg.apply(true, all)).as("the same request, the same noise").containsExactly(emg.apply(true, all));
        // the default ratio, 20 dB: the floor a tenth of the RMS of the EMG
        double[] ratio = emg.apply(true, new br.remoto.core.model.emg.LayeredEmgNoise.Profile(5, -0.5, 10, 1000, 0, 60,
                0, 20));
        double signal = 0;
        double floor = 0;
        for (int i = 0; i < raw.length; i++) {
            signal += raw[i] * raw[i];
            floor += (ratio[i] - raw[i]) * (ratio[i] - raw[i]);
        }
        assertThat(Math.sqrt(floor / signal)).isCloseTo(0.1, org.assertj.core.api.Assertions.within(1e-9));
        assertThat(emg.apply(true, new br.remoto.core.model.emg.LayeredEmgNoise.Profile(0, -0.5, 10, 1000, 0, 60, 0, Double.NaN)))
                .as("levels of zero leave the sum of the MUAPs as it is").containsExactly(raw);

        ResultViews.Options standard = options("biomechanical", "", "SOL", "todos", "EMG", "");
        assertThat(standard.emgLayers()).isNull();
        assertThat(views.view(standard).series().get(0).y())
                .as("the default is still the EMG the engine recorded, with the white noise")
                .containsExactly(ResultFiles.read(soleus, "emg-SOL", Integer.MAX_VALUE).y());
        ResultViews.View filtered = views.view(new ResultViews.Options("biomechanical", "", "SOL", "todos", "EMG", "",
                "1st2nd", 50, 1000, true, true, 1, null, 0, false, null, null, null, null, null, null, null, null, 0,
                all));
        assertThat(java.util.Arrays.stream(filtered.series().get(0).y()).allMatch(Double::isFinite)).isTrue();
    }

    /**
     * Interface risk 15: the band of the EMG filter came from two free text fields and went into
     * the filter unchecked, so a band past half the sampling rate, a lower cut of zero or a band
     * upside down was drawn as an EMG. The run of this test has a step of 0.05 ms, 20 kHz, so the
     * upper cut must stay below 10 kHz. A failure means one of these bands is drawn again, or the
     * refusal no longer says the limit of the run.
     */
    @Test
    void emgBandMustFitTheSamplingOfTheRun() throws Exception {
        ResultViews views = new ResultViews(soleus, catalog(soleus), SEED);
        java.util.function.BiFunction<String, double[], ResultViews.Options> emg = (filter, band) ->
                new ResultViews.Options("biomechanical", "", "SOL", "todos", "EMG", "", filter, band[0], band[1],
                        true, true, 1, null, 0, false, null, null, null, null, null, null, null, null, 0);
        for (String filter : new String[] {"1st2nd", "3rd3rd"}) {
            for (double[] band : new double[][] {{50, 15000}, {50, 10000}, {0, 1000}, {-5, 1000}, {1000, 50},
                    {300, 300}, {Double.NaN, 1000}, {50, Double.POSITIVE_INFINITY}}) {
                org.assertj.core.api.Assertions.assertThatThrownBy(() -> views.view(emg.apply(filter, band)))
                        .as("%s with the band %s to %s Hz", filter, band[0], band[1])
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("10000");
            }
            ResultViews.View fine = views.view(emg.apply(filter, new double[] {20, 9000}));
            assertThat(java.util.Arrays.stream(fine.series().get(0).y()).allMatch(Double::isFinite))
                    .as("%s below the limit is drawn, every sample finite", filter).isTrue();
        }
        ResultViews.View raw = views.view(emg.apply("noFiltering", new double[] {0, 1e9}));
        assertThat(raw.series().get(0).y()).as("without filtering the band is not used, and not checked").isNotEmpty();
        assertThat(views.view(options("biomechanical", "", "SOL", "todos", "EMG", "")).series())
                .as("the default band, 50 to 1000 Hz, is drawn").isNotEmpty();

        // why a lower cut of zero is refused rather than drawn: the filter of "1st2nd" gives NaN
        br.remoto.core.model.emg.BandPassFilter zero = new br.remoto.core.model.emg.BandPassFilter(0, 1000, 5e-5);
        zero.next(1);
        assertThat(zero.next(0)).as("1st2nd with a lower cut of 0 Hz").isNaN();
    }

    @Test
    void estatisticasEFft() throws Exception {
        ResultViews views = new ResultViews(soleus, catalog(soleus), SEED);
        ResultViews.Options stats = new ResultViews.Options("biomechanical", "", "SOL", "todos", "muscleForce", "",
                null, 50, 1000, true, true, 1, "parameters", 0, false, 20.0, 80.0, null, null, null, null, null, null, 0);
        ResultViews.View v = views.view(stats);
        double[] y = v.series().get(0).y();
        double mean = java.util.Arrays.stream(y).average().orElseThrow();
        assertThat(v.stats().points()).isEqualTo(y.length);
        assertThat(v.stats().mean()).isCloseTo(mean, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(v.series()).extracting(ResultViews.Series::label).contains("Mean", "Mean - SD", "Mean + SD");

        ResultViews.Options fft = new ResultViews.Options("biomechanical", "", "SOL", "todos", "muscleForce", "",
                null, 50, 1000, true, true, 1, "fft", 1000, false, null, null, null, null, null, null, null, null, 0);
        ResultViews.View f = views.view(fft);
        assertThat(f.series().get(0).x()).hasSize(1024 / 2 + 1);
        assertThat(f.series().get(0).x()[1]).isCloseTo(20000.0 / 1024, org.assertj.core.data.Offset.offset(1e-9));
    }

    /**
     * Interface risk 9: the afferents' "Mean Firing Rate" is the output of the muscle spindle (Ia,
     * II) or Golgi tendon organ (Ib) model, one series per muscle for every afferent of the type,
     * but it was titled with the neuron chosen and read as that neuron's rate. A failure means the
     * series is again named after the selection instead of the receptor, or the page no longer says
     * what the curve is.
     */
    @Test
    void theAfferentMeanFiringRateIsNamedAfterTheReceptor() throws Exception {
        ResultCatalog catalog = catalog(soleus);
        assertThat(catalog.has("fuso-ia-SOL")).as("the soleus run records the Ia spindle output").isTrue();
        ResultViews.View v = new ResultViews(soleus, catalog, SEED)
                .view(options("neural", "afs", "SOL", "Ia", "meanFiringRate", ""));
        String receptor = br.remoto.web.i18n.Messages.msg("results.receptor.spindle", "Ia", "SOL");
        assertThat(v.series()).as("one series, the spindle's").singleElement()
                .extracting(ResultViews.Series::label).isEqualTo(receptor);
        assertThat(v.title()).as("the title names the receptor").endsWith(receptor);
        assertThat(v.message()).as("the page says the curve is the receptor's, not one afferent's")
                .isEqualTo(br.remoto.web.i18n.Messages.msg("results.receptor.note", receptor, "Ia"));
    }
}
