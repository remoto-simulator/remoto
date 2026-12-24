package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.Nerve;
import br.remoto.core.simulation.setup.NerveVO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O pulso e o limiar do estímulo do nervo e a ordem gama dos aferentes, que o original fixava no
 * código (e o ReMoto em Fortran deixa escolher). Sem eles, nada muda (os golden masters cobrem
 * isso); com eles, o recrutamento pelo estímulo e a regularidade dos aferentes mudam.
 */
class NerveAndAfferentOptionsTest {

    private static final double STIMULUS_MS = 5;
    private static LegacyDatabase db;

    @BeforeAll
    static void open() {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
    }

    @AfterAll
    static void close() {
        db.close();
    }

    /**
     * Um pulso de 14 mA no nervo tibial posterior, em 5 ms, na configuração 17 (sóleo com
     * motoneurônios e aferentes Ia). Por corrente, a duração do pulso não muda quem dispara; por
     * carga, o pulso de 1 ms recruta quase os mesmos axônios, e o de 0,2 ms, nenhum.
     */
    @Test
    void limiarPorCargaDependeDaDuracaoDoPulso() {
        int[] current1 = recruited(null, 1);
        int[] current02 = recruited(null, 0.2);
        int[] charge1 = recruited("charge", 1);
        int[] charge02 = recruited("charge", 0.2);
        int[] none = recruited(null, 0);

        assertThat(current1[0]).isGreaterThan(100); // Ia
        assertThat(current1[1] - none[1]).isGreaterThan(100); // motoneurônios
        assertThat(current02[0]).isEqualTo(current1[0]);
        assertThat(charge1[0]).isBetween(current1[0], (int) (current1[0] * 1.1));
        assertThat(charge1[1] - none[1]).isBetween(current1[1] - none[1], (int) ((current1[1] - none[1]) * 1.1));
        assertThat(charge02[0]).isZero();
        assertThat(charge02[1]).isEqualTo(none[1]);
    }

    /**
     * O mesmo pulso com um nó de Ranvier em cada axônio (Howells et al., 2012): o de 1 ms recruta
     * quase os mesmos axônios que o limiar de corrente (os limiares valem para 1 ms), e o de 0,2 ms,
     * que precisaria de mais que o dobro da corrente, nenhum.
     */
    @Test
    void noDeRanvierNoPontoDoEstimulo() {
        int[] current1 = recruited(null, 1);
        int[] node1 = recruited("node", 1);
        int[] node02 = recruited("node", 0.2);
        int[] none = recruited(null, 0);

        assertThat(node1[0]).isBetween((int) (current1[0] * 0.95), (int) (current1[0] * 1.1));
        assertThat(node1[1] - none[1]).isBetween((int) ((current1[1] - none[1]) * 0.95),
                (int) ((current1[1] - none[1]) * 1.1));
        assertThat(node02[0]).isZero();
        assertThat(node02[1]).isEqualTo(none[1]);
    }

    /**
     * Os Ia do sóleo disparando pelo fuso (músculo de Hill, fusimotor dinâmico e estático em 50 e
     * 48 Hz), com a ordem gama do original (25) e com ordem 1 (Poisson), medidos no CV2 local
     * depois que a contração acomoda. <b>A ordem gama faz o que a teoria diz:</b> CV2 0,204 com
     * ordem 25 (teoria ~0,2) e 0,814 com Poisson (teoria ~0,75), razão de 4,0.
     *
     * <p><b>A medida é o CV2 local, e não o CV global</b>: o CV global do ISI mede o envelope da
     * taxa, que muda com o comprimento do músculo, e não a ordem do processo. O CV2 (Holt et al.,
     * 1996) compara só intervalos adjacentes.
     *
     * <p><b>Uma pergunta aos autores que este teste registrava, e que era artefato.</b> Até o motor
     * {@code hill1}, a medida era feita sem fusimotor e dava, numa janela acomodada, CV2 ~0,62 para
     * a ordem 25 e ~0,70 para Poisson — razão 1,12 —, e o teste concluía que "a ordem gama 25 quase
     * não torna o aferente mais regular". Na configuração 17 com músculo de Hill a ativação passa
     * de ~0,43 em ~200 ms, e o músculo de então, integrado por Euler explícito, oscilava com
     * período de dois passos: a aceleração que o fuso recebe alternava centenas de m/s², a saída do
     * fuso chegava a 1688 Hz, e era essa modulação, e não o gerador, que tornava os intervalos
     * irregulares. Com o músculo estável, sem fusimotor a Ia quase não dispara na contração — o
     * músculo encurta enquanto a força sobe e o fuso pausa, como deve —, e por isso o fusimotor.
     */
    @Test
    void ordemGamaDosAferentesMudaARegularidade() {
        Map<String, Object> fusimotor = Map.of("cdMuscleModel", "hill", "gammaDynamic", 50.0, "gammaStatic", 48.0);
        Map<String, Object> poissonSettings = new HashMap<>(fusimotor);
        poissonSettings.put("afferentGammaOrder", Map.of("SOL:Ia", 1));

        double original = meanCv2(run(fusimotor, CV2_RUN_MS, null), CV2_FROM_MS);
        double poisson = meanCv2(run(poissonSettings, CV2_RUN_MS, null), CV2_FROM_MS);

        assertThat(original)
                .as("ordem 25: CV2 %.3f; a teoria dá ~0,2 (medido no motor hill1: 0,204)", original)
                .isLessThan(0.35);
        assertThat(poisson)
                .as("Poisson: CV2 %.3f; a teoria dá ~0,75 (medido no motor hill1: 0,814)", poisson)
                .isGreaterThan(0.6);
    }

    /** Duração e início da janela acomodada do teste da ordem gama (ms). */
    private static final double CV2_RUN_MS = 2000;
    private static final double CV2_FROM_MS = 500;

    @Test
    void opcoesFicamNoSettingsEVoltamAoReabrir() {
        LegacyConfig original = db.export(17);
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("afferentGammaOrder", Map.of("SOL:Ia", 8));
        settings.put("nerveStimulus", Map.of("PTN", Map.of("pulseWidth", 0.5, "thresholdModel", "charge")));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        LegacyConfig stored = LegacyConfigurations.store(LegacyConfigurations.load(with), with);

        assertThat(stored.settings().get("afferentGammaOrder")).isEqualTo(Map.of("SOL:Ia", 8));
        Map<?, ?> ptn = (Map<?, ?>) ((Map<?, ?>) stored.settings().get("nerveStimulus")).get("PTN");
        assertThat(ptn.get("pulseWidth")).isEqualTo(0.5);
        assertThat(ptn.get("thresholdModel")).isEqualTo("charge");
        assertThat(ptn.get("tauMotor")).isEqualTo(0.45);
        assertThat(((Map<?, ?>) stored.settings().get("nerveStimulus")).containsKey("CPN")).isFalse();
        assertThat(ptn.containsKey("pulseSteps")).as("the rule of the original is not written").isFalse();
        // sem opções, o settings não ganha nada
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .doesNotContainKeys("afferentGammaOrder", "nerveStimulus");
    }

    /** The steps of each pulse (issue #156): kept in the settings, alone too, and read back. */
    @Test
    void theStepsOfThePulseAreKept() {
        LegacyConfig original = db.export(17);
        for (String steps : List.of("first", "width")) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("nerveStimulus", Map.of("PTN", Map.of("pulseSteps", steps))));
            LegacyConfig stored = LegacyConfigurations.store(LegacyConfigurations.load(with), with);
            Map<?, ?> ptn = (Map<?, ?>) ((Map<?, ?>) stored.settings().get("nerveStimulus")).get("PTN");
            assertThat(ptn.get("pulseSteps")).isEqualTo(steps);
        }
        LegacyConfig asOriginal = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("pulseSteps", "original"))));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(asOriginal), asOriginal).settings())
                .doesNotContainKey("nerveStimulus");
    }

    /**
     * A second pulse after the first (issue #201): kept in the settings, with the intensity of the
     * first when it has none of its own, and given at its interval; without it, a single pulse.
     */
    @Test
    void theSecondPulseIsKeptAndGiven() {
        LegacyConfig original = db.export(17);
        for (Map<String, Object> second : List.<Map<String, Object>>of(Map.of(),
                Map.of("secondPulseInterval", 10.0), Map.of("secondPulseInterval", 10.0, "secondPulsePeak", 30.0))) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("nerveStimulus", Map.of("PTN", second)));
            Configuration conf = LegacyConfigurations.load(with);
            Map<String, Object> stored = LegacyConfigurations.store(conf, with).settings();
            if (second.isEmpty()) {
                assertThat(stored).doesNotContainKey("nerveStimulus");
            } else {
                assertThat(((Map<?, ?>) ((Map<?, ?>) stored.get("nerveStimulus")).get("PTN")).entrySet().stream()
                        .filter(e -> e.getKey().toString().startsWith("secondPulse"))
                        .collect(java.util.stream.Collectors.toMap(e -> e.getKey(), e -> e.getValue()))).isEqualTo(second);
            }
            NerveVO vo = ((List<?>) conf.getNerves()).stream()
                    .map(NerveVO.class::cast)
                    .filter(n -> "PTN".equals(n.getCdNerve())).findFirst().orElseThrow();
            vo.setTini(5);
            vo.setTfin(20);
            vo.setAmp(8);
            vo.setFreq(0);
            Nerve nerve = new Nerve(vo, 0.05);
            Map<Long, Double> starts = new LinkedHashMap<>();
            double before = 0;
            for (int i = 0; i * 0.05 < 40; i++) {
                nerve.atualize(i * 0.05);
                if (nerve.getIntensity() > before) {
                    starts.put(Math.round(i * 0.05), nerve.getIntensity());
                }
                before = nerve.getIntensity();
            }
            Map<Long, Double> expected = new LinkedHashMap<>(Map.of(5L, 8.0));
            if (!second.isEmpty()) {
                expected.put(15L, second.containsKey("secondPulsePeak") ? 30.0 : 8.0);
            }
            assertThat(starts).as("%s", second).isEqualTo(expected);
        }
    }

    @Test
    void valoresInvalidosSaoRecusados() {
        LegacyConfig original = db.export(17);
        for (Map<String, Object> settings : List.<Map<String, Object>>of(
                Map.of("afferentGammaOrder", Map.of("SOL:Ia", -2)),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("pulseWidth", 0))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "voltage"))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("pulseSteps", "equal"))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("secondPulseInterval", 0))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("secondPulseInterval", 10, "secondPulsePeak", -1))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("secondPulsePeak", 30))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("tauSensory", -1))))) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> LegacyConfigurations.load(with))
                    .as("%s", settings).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /**
     * Quantos axônios o pulso fez disparar: Ia (os disparos pelo estímulo) e motoneurônios (os que
     * têm disparo no terminal até 12 ms depois do pulso, os da onda M e os do comando descendente).
     *
     * @param pulseWidth 0 = sem estímulo
     */
    private static int[] recruited(String thresholdModel, double pulseWidth) {
        Map<String, Object> settings = new HashMap<>();
        if (thresholdModel != null || pulseWidth != 1) {
            Map<String, Object> ptn = new HashMap<>();
            ptn.put("pulseWidth", pulseWidth == 0 ? 1.0 : pulseWidth);
            if (thresholdModel != null) {
                ptn.put("thresholdModel", thresholdModel);
            }
            settings.put("nerveStimulus", Map.of("PTN", ptn));
        }
        Recorder r = run(settings, 20, pulseWidth == 0 ? null : 14.0);
        return new int[] {units(r, "disparos-estimulo-SOL-Ia", 0, 20), units(r, "disparos-SOL", STIMULUS_MS, STIMULUS_MS + 12)};
    }

    /** A configuração 17 com o settings dado e, se {@code amp} não for nulo, um pulso no PTN em 5 ms. */
    private static Recorder run(Map<String, Object> settings, double durationMs, Double amp) {
        LegacyConfig original = db.export(17);
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(original.tables());
        if (amp != null) {
            LegacyConfig.Table nerve = tables.get("NERVE");
            List<List<Object>> rows = new ArrayList<>();
            for (List<Object> row : nerve.rows()) {
                List<Object> copy = new ArrayList<>(row);
                if ("PTN".equals(copy.get(nerve.columns().indexOf("CD_NERVE")))) {
                    copy.set(nerve.columns().indexOf("ACTIVE"), 1);
                    copy.set(nerve.columns().indexOf("START"), STIMULUS_MS);
                    copy.set(nerve.columns().indexOf("STOP"), STIMULUS_MS + 3);
                    copy.set(nerve.columns().indexOf("PEAK"), amp);
                    copy.set(nerve.columns().indexOf("FREQUENCY"), 1);
                }
                rows.add(copy);
            }
            tables.put("NERVE", new LegacyConfig.Table(nerve.columns(), rows));
        }
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), tables, settings);
        Scenario base = db.exportScenario(17);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), durationMs,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** As unidades com algum disparo em (from, to]. */
    private static int units(Recorder r, String name, double from, double to) {
        String csv = r.outputs.get(name);
        if (csv == null) {
            return 0;
        }
        Set<Integer> units = new HashSet<>();
        csv.lines().skip(1).forEach(l -> {
            String[] f = l.split(",");
            double t = Double.parseDouble(f[0]);
            if (t > from && t <= to) {
                units.add(Integer.parseInt(f[1]));
            }
        });
        return units.size();
    }

    /** A média, entre as fibras Ia com 10 disparos ou mais, do coeficiente de variação dos intervalos. */
    /**
     * O CV2 local (Holt et al., 1996): a media de {@code 2|ISI(i+1) - ISI(i)| / (ISI(i+1) +
     * ISI(i))} sobre os pares de intervalos adjacentes, depois sobre as fibras.
     *
     * <p>Por que não o CV global: o aferente do fuso dispara em salvas durante o estiramento e
     * silencia entre elas, então o ISI tem muitos intervalos curtos e alguns enormes. O CV global
     * mede esse envelope, não a ordem do processo — para uma ordem gama 25, cuja teoria dá CV 0,2,
     * o CV global medido vai de 0,71 numa janela de 300 ms a 1,99 em 2000 ms. O CV2 compara só
     * vizinhos, então deriva lenta de taxa quase não entra: vale ~1 para Poisson e tende a 0 para
     * um processo regular, em qualquer janela. Só entram os disparos a partir de {@code fromMs}.
     */
    private static double meanCv2(Recorder r, double fromMs) {
        double sum = 0;
        int n = 0;
        for (List<Double> all : trains(r).values()) {
            List<Double> train = new ArrayList<>(all.stream().filter(t -> t >= fromMs).toList());
            if (train.size() < 10) {
                continue;
            }
            train.sort(null);
            double soma = 0;
            int pares = 0;
            for (int i = 2; i < train.size(); i++) {
                double a = train.get(i - 1) - train.get(i - 2);
                double b = train.get(i) - train.get(i - 1);
                if (a + b > 0) {
                    soma += 2 * Math.abs(b - a) / (a + b);
                    pares++;
                }
            }
            if (pares > 0) {
                sum += soma / pares;
                n++;
            }
        }
        assertThat(n).as("fibras Ia com disparos suficientes para medir o CV2").isGreaterThan(20);
        return sum / n;
    }

    /** Os trens de disparo dos Ia do sóleo, por fibra. */
    private static Map<Integer, List<Double>> trains(Recorder r) {
        Map<Integer, List<Double>> trains = new HashMap<>();
        r.outputs.get("disparos-SOL-Ia").lines().skip(1).forEach(l -> {
            String[] f = l.split(",");
            trains.computeIfAbsent(Integer.parseInt(f[1]), k -> new ArrayList<>())
                    .add(Double.parseDouble(f[0]));
        });
        return trains;
    }

}
