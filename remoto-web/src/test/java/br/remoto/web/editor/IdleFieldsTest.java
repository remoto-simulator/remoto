package br.remoto.web.editor;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ModulatingSignal;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The engine as the judge of the fields that the editor shows as without effect.
 *
 * <p>A field declares the model choices under which the engine reads it ({@link Field#onlyWith}),
 * and the screen dims it under any other. The declaration is a claim about the engine, so the engine
 * checks it, in both directions: under a choice the field does not list, changing it leaves every
 * output of a simulation as it was; under each choice it lists, the same change moves them. The
 * second direction is the control of the first: without it, a field that changes nothing because
 * the scenario never exercises it would pass as "without effect".
 *
 * <p>The outputs compared are what the simulation computes, every series and every spike train. The
 * tables are left out: they list parameters as they were given (the half relaxation time of each
 * unit, whatever the muscle model), and would change with a field the engine never used.
 */
class IdleFieldsTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "legacy-full-model.json");

    /** Long enough for two stimuli on the nerves and for the reflex loop to answer the first. */
    private static final double DURATION_MS = 100;

    private static final double STEP_MS = 0.05;

    /** The screens of the survey: those whose fields belong to a model that the scenario chooses. */
    private static final List<String> SCREENS = List.of("motorunit", "musculotendon", "proprioceptors", "joint",
            "stimulation", "motoneuron", "conductance", "markov");

    /** A model choice of the scenario set straight on the configuration. */
    private record Context(String name, Consumer<Configuration> set) {
    }

    private static final List<Context> CONTEXTS = List.of(
            new Context("base", conf -> { }),
            new Context("muscle=SOCDS", conf -> conf.setCdMuscleModel(ReMoto.SOCDS)),
            new Context("muscle=Raikova", conf -> conf.setCdMuscleModel(ReMoto.Raikova)),
            new Context("muscle=DM", conf -> conf.setCdMuscleModel(ReMoto.DistributionMoments)),
            new Context("spindle=Prochazka", conf -> conf.setCdSpindleModel(ReMoto.spindleModelProchazka)),
            new Context("joint=isometric", conf -> conf.setCdJointModel("isometric")),
            new Context("joint=position", conf -> conf.setCdJointModel("position")),
            new Context("joint=imposed", conf -> conf.setCdJointModel(ReMoto.imposedAngle)),
            new Context("threshold=charge", conf -> nerves(conf, NerveVO.CHARGE_THRESHOLD)),
            new Context("threshold=node", conf -> nerves(conf, NerveVO.NODE_THRESHOLD)),
            new Context("calcium=sustained", conf -> conf.setPersistentCalcium("sustained")),
            new Context("motoneuron=continuous", conf -> conf.setCdMotoneuronModel(ReMoto.mnModelContinuous)));

    private static void nerves(Configuration conf, String thresholdModel) {
        for (Object o : conf.getNerves()) {
            ((NerveVO) o).setThresholdModel(thresholdModel);
        }
    }

    /**
     * The complete model with a handful of cells of each type, every element on: the Hill muscle on
     * the inverted pendulum, the Mileusnic spindle with a fusimotor drive that changes over time, an
     * imposed angle ready for the joint model that reads it, and both nerves stimulated with a pulse
     * shorter than 1 ms (with 1 ms the threshold by charge is the one by current, whatever the time
     * constant), at a rate whose period is not a whole number of steps (with one, every pulse of the
     * train lasts as long as the first, and the steps of each pulse change nothing), and a steady
     * current in the soma of the slow motoneurons.
     */
    private static LegacyConfig small(Consumer<Configuration> choice) {
        Scenario scenario = new JsonCodec().read(SCENARIO, Scenario.class);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), DURATION_MS, STEP_MS);
        Configuration conf = editor.configuration();
        for (Object o : conf.getNeuronTypes()) {
            NeuronVO n = (NeuronVO) o;
            n.setQuantity(Math.min(n.getQuantity(), ReMoto.DT.equals(n.getCdNucleus()) ? 40 : 6));
        }
        conf.setCdMuscleModel(ReMoto.Hill);
        conf.setCdSpindleModel(ReMoto.spindleModelMileusnic);
        conf.setCdJointModel("pendulum");
        sine(conf.getGammaDynamicSignal(), 20);
        sine(conf.getGammaStaticSignal(), 20);
        sine(conf.getJointAngleSignal(), 5);
        for (Object o : conf.getNerves()) {
            NerveVO nerve = (NerveVO) o;
            nerve.setActive(true);
            nerve.setTini(20);
            nerve.setTfin(DURATION_MS);
            nerve.setAmp(14);
            nerve.setFreq(19);   // 52.6 ms: the second pulse starts between two steps (issue #156)
            nerve.setPulseWidth(0.5);
            nerve.setThresholdModel(NerveVO.CURRENT_THRESHOLD);
        }
        // a steady current in the soma of the slow motoneurons, at the level of their thresholds:
        // without it no motoneuron fires through its soma in so short a run, and the thresholds of
        // the pulse membrane would move nothing
        for (Object o : conf.getInjectedCurrents()) {
            br.remoto.core.simulation.Current current = (br.remoto.core.simulation.Current) o;
            if (ReMoto.S.equals(current.getCdNeuronType())) {
                current.setActive(true);
                current.setCompartment(ReMoto.somaCompartment);
                current.setImax(7);
                current.setCdSignal("constant");
                current.setIni(0);
                current.setFin(DURATION_MS);
                current.setAmp(0);
            }
        }
        // and some neuromodulation, or the calcium current that the dendrite threshold starts is zero
        conf.setMiscellaneous(ReMoto.gammaCa, 0.3);
        choice.accept(conf);
        return editor.save().config();
    }

    private static void sine(ModulatingSignal signal, double amplitude) {
        signal.setCdSignal("sine");
        signal.setTini(10);
        signal.setTfin(DURATION_MS - 50);
        signal.setAmp(amplitude);
        signal.setFreq(20);
    }

    /** What the simulation computes: every series and every spike train. The tables echo parameters. */
    private static Map<String, String> outputs(LegacyConfig config, Map<String, Integer> sizes) {
        Scenario scenario = new Scenario(null, "idle fields", "", Scenario.CURRENT_SCHEMA_VERSION, 3, DURATION_MS,
                STEP_MS, Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Map<String, String> digests = new TreeMap<>();
        new LegacyEngine(1).run(scenario, new RunContext() {
            @Override
            public void progress(double fraction) {
            }

            @Override
            public boolean isCancelled() {
                return false;
            }

            @Override
            public ResultSink results() {
                return new ResultSink() {
                    @Override
                    public void series(String name, String unit, double[] timeMs, double[] values) {
                        digests.put(name, digest(timeMs, values));
                    }

                    @Override
                    public void spikes(String name, int[] units, double[] timeMs) {
                        double[] u = new double[units.length];
                        for (int i = 0; i < u.length; i++) {
                            u[i] = units[i];
                        }
                        digests.put(name, digest(timeMs, u));
                        if (sizes != null) {
                            sizes.put(name, timeMs.length);
                        }
                    }
                };
            }
        });
        return digests;
    }

    /** The outputs that are not the same in the two runs. */
    private static List<String> changed(Map<String, String> before, Map<String, String> after) {
        java.util.Set<String> names = new java.util.TreeSet<>(before.keySet());
        names.addAll(after.keySet());
        return names.stream().filter(n -> !java.util.Objects.equals(before.get(n), after.get(n))).toList();
    }

    private static String digest(double[] a, double[] b) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            ByteBuffer buffer = ByteBuffer.allocate(8 * (a.length + b.length));
            for (double v : a) {
                buffer.putDouble(v);
            }
            for (double v : b) {
                buffer.putDouble(v);
            }
            md.update(buffer.array());
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ the declared fields

    /**
     * Fields of a signal that its shape does not read: the control uses a sine, which has no width
     * and no modulating wave. They are without effect for another reason than the model choice, and
     * only the first direction is checked for them.
     */
    private static final java.util.Set<String> NOT_READ_BY_A_SINE = java.util.Set.of("width", "modFreq", "modFactor");

    /**
     * The half relaxation time under the distributed-moments muscle: that model reads it as the window
     * in which a spike still counts, ten times its value, and the shortest of the scenario (650 ms)
     * is longer than this run. The declaration rests on the code (DistributionMomentsMuscle), and only
     * the first direction is checked.
     */
    private static boolean windowLongerThanTheRun(Declared declared, Choices choices) {
        return declared.target().name().endsWith(".halfRelaxationTimeRaikova1")
                && choices.toString().contains("Distributed-Moments");
    }

    /**
     * A number that declares the choices it depends on: its place on the screen, one condition of its
     * declaration and the item it is checked on.
     */
    private record Declared(String screen, int part, Field field, Field.Need need, Target target) {

        @Override
        public String toString() {
            return target.screen() + ": " + target.label();
        }
    }

    /**
     * Every number and every choice of every screen with a declared dependency, one condition at a
     * time, on the first item that the condition concerns (the membrane of the motoneurons says
     * nothing about the channels of an interneuron on the same list), and "from" of a pair. A box and
     * a text are not checked.
     */
    static List<Declared> declared() {
        LegacyConfig config = small(conf -> { });
        LegacyEditor editor = LegacyEditor.open(config, DURATION_MS, STEP_MS);
        Configuration conf = editor.configuration();
        List<Declared> all = new ArrayList<>();
        for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
            for (LegacyScreens.MenuItem item : group.items()) {
                LegacyScreen screen = LegacyScreens.find(item.id()).orElseThrow();
                ScreenView view = editor.view(item.id(), Map.of());
                Map<String, String> selection = new LinkedHashMap<>();
                view.selectors().forEach(s -> selection.put(s.name(), s.selected()));
                for (int p = 0; p < screen.parts().size(); p++) {
                    List<?> items = screen.parts().get(p).items().apply(conf, selection);
                    for (Field field : screen.parts().get(p).fields()) {
                        boolean number = field.kind() == Field.Kind.NUMBER || field.kind() == Field.Kind.INTEGER;
                        boolean choice = field.kind() == Field.Kind.CHOICE && field.options().size() > 1;
                        for (Field.Need need : field.needs()) {
                            int i = 0;
                            while (i < items.size() && !concerns(need, items.get(i))) {
                                i++;
                            }
                            String name = LegacyScreen.name(p, i, field.accessors().get(0));
                            ScreenView.Cell cell = cell(view, name);
                            if ((number || choice) && cell != null) {
                                all.add(new Declared(item.id(), p, field, need, new Target(item.id(), selection,
                                        String.valueOf(view.sections().get(p).title()), cell.label(), name,
                                        choice ? cell.selected() : cell.value(),
                                        choice ? field.options() : List.of(), cell.range())));
                            }
                        }
                    }
                }
            }
        }
        return all;
    }

    private static boolean concerns(Field.Need need, Object item) {
        if (need.never() != null) {
            return need.never().test(item);
        }
        return need.alternatives().stream().allMatch(a -> a.choice().appliesTo().test(item));
    }

    private static ScreenView.Cell cell(ScreenView view, String name) {
        return view.sections().stream().flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream())
                .filter(c -> c.name().equals(name)).findFirst().orElse(null);
    }

    /** The scenario with a model choice set, on the scenario or on every item of the block of the field. */
    private static void choose(Configuration conf, Declared declared, ModelChoice choice, String value) {
        Field.Accessor accessor = choice.field().accessors().get(0);
        if (!choice.ofItem()) {
            accessor.set(conf, value, Field.Kind.CHOICE);
            return;
        }
        LegacyScreen screen = LegacyScreens.find(declared.screen()).orElseThrow();
        for (Object item : screen.parts().get(declared.part()).items().apply(conf, declared.target().selection())) {
            accessor.set(item, value, Field.Kind.CHOICE);
        }
    }

    /** The models a scenario of the test chooses, in the order they are set. */
    private static final class Choices {

        private final Map<ModelChoice, String> values = new LinkedHashMap<>();

        Choices with(ModelChoice choice, String value) {
            values.put(choice, value);
            return this;
        }

        /** The choices that make the field count: the first value of the first alternative of each condition. */
        static Choices inEffect(Declared declared) {
            Choices choices = new Choices();
            declared.field().needs().stream().filter(n -> !n.alternatives().isEmpty())
                    .forEach(n -> choices.with(n.alternatives().get(0).choice(),
                            n.alternatives().get(0).values().get(0)));
            return choices;
        }

        LegacyConfig scenario(Declared declared) {
            return small(conf -> values.forEach((choice, value) -> choose(conf, declared, choice, value)));
        }

        @Override
        public String toString() {
            Map<String, String> named = new TreeMap<>();
            values.forEach((choice, value) -> named.put(choice.field().label(), choice.label(value)));
            return named.toString();
        }
    }

    /** The outputs of each scenario already run: the fields of one model share the scenario without the edit. */
    private static final Map<String, Map<String, String>> RUNS = new java.util.concurrent.ConcurrentHashMap<>();

    private static Map<String, String> outputsOf(Choices choices, LegacyConfig config) {
        return RUNS.computeIfAbsent(choices.toString(), key -> outputs(config, null));
    }

    private static List<String> values(ModelChoice choice, boolean listed, List<String> list) {
        return choice.field().options().stream().map(Field.Option::value)
                .filter(v -> list.contains(v) == listed).toList();
    }

    /** Every way of leaving a condition unmet: one value that is not listed for each of its alternatives. */
    private static List<Choices> unmet(Declared declared, Field.Need need) {
        List<Map<ModelChoice, String>> combinations = new ArrayList<>();
        combinations.add(new LinkedHashMap<>());
        for (Field.Among among : need.alternatives()) {
            List<Map<ModelChoice, String>> next = new ArrayList<>();
            for (Map<ModelChoice, String> sofar : combinations) {
                for (String value : values(among.choice(), false, among.values())) {
                    Map<ModelChoice, String> one = new LinkedHashMap<>(sofar);
                    one.put(among.choice(), value);
                    next.add(one);
                }
            }
            combinations = next;
        }
        List<Choices> all = new ArrayList<>();
        for (Map<ModelChoice, String> combination : combinations) {
            Choices choices = Choices.inEffect(declared);
            combination.forEach(choices::with);
            all.add(choices);
        }
        return all;
    }

    /**
     * Every way of meeting a condition by one alternative alone: each value it lists, with the other
     * alternatives on a value they do not list, the first that keeps the other conditions of the field
     * met; a way that breaks them is left out.
     */
    private static List<Choices> met(Declared declared, Field.Need need) {
        List<Choices> all = new ArrayList<>();
        for (Field.Among among : need.alternatives()) {
            for (String value : among.values()) {
                Choices choices = Choices.inEffect(declared).with(among.choice(), value);
                for (Field.Among other : need.alternatives()) {
                    List<String> out = values(other.choice(), false, other.values());
                    if (other != among && !out.isEmpty()) {
                        // the first value it does not list that keeps the other conditions met
                        String chosen = out.get(0);
                        for (String candidate : out) {
                            if (meetTheOthers(declared, need, choices.with(other.choice(), candidate))) {
                                chosen = candidate;
                                break;
                            }
                        }
                        choices.with(other.choice(), chosen);
                    }
                }
                if (meetTheOthers(declared, need, choices)) {
                    all.add(choices);
                }
            }
        }
        return all;
    }

    /**
     * Whether the choices meet every other condition of the field: a field may depend twice on the
     * same choice (the Raikova parameters count under the Raikova muscle, and under the Hill one
     * with the Raikova activation), and meeting one condition by one alternative can then break the
     * other.
     */
    private static boolean meetTheOthers(Declared declared, Field.Need need, Choices choices) {
        for (Field.Need other : declared.field().needs()) {
            if (other != need && !other.alternatives().isEmpty() && other.alternatives().stream()
                    .noneMatch(a -> a.values().contains(choices.values.get(a.choice())))) {
                return false;
            }
        }
        return true;
    }

    private static boolean dimmed(LegacyConfig config, Declared declared) {
        ScreenView view = LegacyEditor.open(config, DURATION_MS, STEP_MS)
                .view(declared.screen(), declared.target().selection());
        return cell(view, declared.target().name()).idle() != null;
    }

    @Test
    void theScreensDeclareTheKnownDependencies() {
        assertThat(declared().stream().map(d -> d.screen()).distinct().toList())
                .as("the screens with fields that declare the model choice they depend on: the twitch and"
                        + " the Hill parameters, the spindle and its fusimotor drive, the task load and the"
                        + " imposed angle, the time constants of the axons, the thresholds of the pulse"
                        + " membrane of the motoneurons and the rates of its channels")
                .contains("motorunit", "musculotendon", "proprioceptors", "joint", "stimulation", "motoneuron",
                        "conductance");
    }

    @ParameterizedTest
    @MethodSource("declared")
    void aFieldShownAsWithoutEffectDoesNotChangeTheOutputs(Declared declared) {
        for (Field.Need need : List.of(declared.need())) {
            for (Choices choices : unmet(declared, need)) {
                LegacyConfig config = choices.scenario(declared);
                assertThat(dimmed(config, declared))
                        .as("%s is shown as without effect with %s", declared, choices).isTrue();
                assertThat(changed(outputsOf(choices, config), outputs(edited(config, declared.target()), null)))
                        .as("%s is shown as without effect with %s, but changing it from %s to %s changed"
                                        + " these outputs of the simulation: the engine reads the field under"
                                        + " those choices, and the declaration next to the field is wrong",
                                declared, choices, declared.target().value(), declared.target().changed())
                        .isEmpty();
            }
        }
    }

    @ParameterizedTest
    @MethodSource("declared")
    void aFieldShownAsInEffectChangesTheOutputs(Declared declared) {
        String property = declared.target().name().substring(declared.target().name().lastIndexOf('.') + 1);
        boolean ofASignal = LegacyScreens.find(declared.screen()).orElseThrow().parts().get(declared.part()).fields()
                .stream().anyMatch(f -> f.accessors().get(0).name().equals("cdSignal"));
        org.junit.jupiter.api.Assumptions.assumeFalse(ofASignal && NOT_READ_BY_A_SINE.contains(property),
                "a field of a signal that the sine of the control does not read");
        for (Field.Need need : List.of(declared.need())) {
            for (Choices choices : met(declared, need)) {
                if (windowLongerThanTheRun(declared, choices)) {
                    continue;
                }
                LegacyConfig config = choices.scenario(declared);
                assertThat(dimmed(config, declared))
                        .as("%s is shown as in effect with %s", declared, choices).isFalse();
                assertThat(changed(outputsOf(choices, config), outputs(edited(config, declared.target()), null)))
                        .as("%s is shown as in effect with %s, but changing it from %s to %s changed no"
                                        + " output of the simulation: either the engine does not read the field"
                                        + " under those choices, and the declaration is wrong, or the scenario of"
                                        + " this test does not exercise it, and the other direction proves"
                                        + " nothing for this field",
                                declared, choices, declared.target().value(), declared.target().changed())
                        .isNotEmpty();
            }
        }
    }

    /**
     * The velocity by type under the truncated Gaussian, which is a text and not a model choice, and so
     * is not in {@link #declared()}: with the Gaussian the field is dimmed and moves nothing, and
     * without it the field counts.
     */
    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"motoneuron, MN", "sensory, AF"})
    void theVelocityByTypeCountsOnlyWithoutTheTruncatedGaussian(String screen, String category) {
        for (boolean gaussian : List.of(true, false)) {
            LegacyConfig config = small(conf -> {
                for (Object o : conf.getNeuronTypes(ReMoto.SOL, category)) {
                    if (gaussian) {
                        ((NeuronVO) o).setVelocityDistribution(50, 4, 40, 60);
                    }
                }
            });
            LegacyEditor editor = LegacyEditor.open(config, DURATION_MS, STEP_MS);
            Map<String, String> pool = Map.of("pool", ReMoto.SOL);
            ScreenView.Cell velocity = editor.view(screen, pool).sections().stream()
                    .flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream())
                    .filter(c -> c.name().endsWith(".axonVelocity1")).findFirst().orElseThrow();
            Target target = new Target(screen, pool, "", velocity.label(), velocity.name(), velocity.value(),
                    List.of(), velocity.range());
            assertThat(velocity.idle() != null).as("dimmed, with the Gaussian: %s", gaussian).isEqualTo(gaussian);
            assertThat(changed(outputs(config, null), outputs(edited(config, target), null)).isEmpty())
                    .as("%s: moves nothing, with the Gaussian: %s", screen, gaussian).isEqualTo(gaussian);
        }
    }

    /** One number of a screen: where it is and what the form sends to change it. */
    private record Target(String screen, Map<String, String> selection, String section, String label, String name,
                          String value, List<Field.Option> options, Field.Range range) {

        /**
         * A quarter more for a number (1 for a zero), the next option for a choice. An empty number,
         * a value the scenario does not have (the temperature of the nodes), gets the middle of the
         * values the field accepts, or 1.25 when it has no upper limit.
         */
        String changed() {
            if (!options.isEmpty()) {
                int current = 0;
                for (int i = 0; i < options.size(); i++) {
                    current = options.get(i).value().equals(value) ? i : current;
                }
                return options.get((current + 1) % options.size()).value();
            }
            if (value == null || value.isBlank()) {
                return range != null && range.min() != null && range.max() != null
                        ? Field.formatNumber((range.min() + range.max()) / 2) : "1.25";
            }
            double v = Double.parseDouble(value);
            return Field.formatNumber(v == 0 ? 1 : v * 1.25);
        }
    }

    /** The first number of each field of each screen: the first item, and "from" of a pair. */
    private static List<Target> targets(LegacyConfig config) {
        LegacyEditor editor = LegacyEditor.open(config, DURATION_MS, STEP_MS);
        List<Target> targets = new ArrayList<>();
        for (String screen : SCREENS) {
            ScreenView view = editor.view(screen, Map.of());
            Map<String, String> selection = new LinkedHashMap<>();
            view.selectors().forEach(s -> selection.put(s.name(), s.selected()));
            for (ScreenView.Section section : view.sections()) {
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (ScreenView.Row row : section.rows()) {
                    for (ScreenView.Cell cell : row.cells()) {
                        String property = cell.name().substring(cell.name().lastIndexOf('.') + 1);
                        boolean number = cell.kind() == Field.Kind.NUMBER || cell.kind() == Field.Kind.INTEGER;
                        boolean first = section.layout() == ScreenView.Layout.MATRIX
                                ? cell == row.cells().get(0) : seen.add(property);
                        if (number && first) {
                            targets.add(new Target(screen, selection, String.valueOf(section.title()), cell.label(),
                                    cell.name(), cell.value(), List.of(), cell.range()));
                        }
                    }
                }
            }
        }
        return targets;
    }

    /** The scenario with one number changed through the screen, as the browser posts the form. */
    private static LegacyConfig edited(LegacyConfig config, Target target) {
        LegacyEditor editor = LegacyEditor.open(config, DURATION_MS, STEP_MS);
        ScreenView view = editor.view(target.screen(), target.selection());
        Map<String, String> form = new LinkedHashMap<>();
        for (ScreenView.Section section : view.sections()) {
            for (ScreenView.Row row : section.rows()) {
                for (ScreenView.Cell cell : row.cells()) {
                    if (cell.kind() != Field.Kind.BOOLEAN || cell.checked()) {
                        form.put(cell.name(), cell.kind() == Field.Kind.CHOICE ? cell.selected() : cell.value());
                    }
                }
            }
        }
        if (!form.containsKey(target.name())) {
            throw new IllegalStateException("the screen " + target.screen() + " has no field " + target.name());
        }
        form.put(target.name(), target.changed());
        List<String> errors = editor.apply(target.screen(), target.selection(), form);
        if (!errors.isEmpty()) {
            throw new IllegalStateException(target.label() + ": " + errors);
        }
        return editor.save().config();
    }

    /**
     * The survey the marks came from: every number of the screens of the models, changed under each
     * model choice, one choice away from the base at a time. A field that changes the outputs under
     * one choice and not under another depends on that choice.
     *
     * <p>{@code -Dremoto.idle.survey=FILE} writes the table: one line per field, one column per choice,
     * {@code E} where changing the field changed the outputs. {@code -Dremoto.idle.survey.screens=a,b}
     * keeps those screens, and {@code -Dremoto.idle.survey.only=text} the base and the choices with
     * that text in the name.
     */
    @Test
    @EnabledIfSystemProperty(named = "remoto.idle.survey", matches = ".+")
    void survey() throws Exception {
        StringBuilder out = new StringBuilder();
        List<LegacyConfig> configs = new ArrayList<>();
        List<Map<String, String>> baselines = new ArrayList<>();
        String only = System.getProperty("remoto.idle.survey.only", "");
        List<Context> contexts = CONTEXTS.stream().filter(c -> c.name().equals("base") || c.name().contains(only))
                .toList();
        for (Context context : contexts) {
            LegacyConfig config = small(context.set());
            Map<String, Integer> sizes = new TreeMap<>();
            configs.add(config);
            baselines.add(outputs(config, sizes));
            out.append(context.name()).append(": ").append(sizes).append('\n');
        }
        List<Target> targets = targets(configs.get(0)).stream()
                .filter(t -> System.getProperty("remoto.idle.survey.screens", t.screen()).contains(t.screen())).toList();
        Path file = Path.of(System.getProperty("remoto.idle.survey"));
        for (Target target : targets) {
            StringBuilder line = new StringBuilder();
            StringBuilder which = new StringBuilder();
            for (int c = 0; c < contexts.size(); c++) {
                try {
                    List<String> names = changed(baselines.get(c), outputs(edited(configs.get(c), target), null));
                    line.append(names.isEmpty() ? '.' : 'E');
                    if (!names.isEmpty() && names.size() <= 6) {
                        which.append(System.lineSeparator()).append("      ").append(contexts.get(c).name())
                                .append(": ").append(names);
                    }
                } catch (RuntimeException e) {
                    line.append('!');
                    which.append(System.lineSeparator()).append("      ").append(contexts.get(c).name())
                            .append(": ").append(e.getMessage());
                }
            }
            out.append(line).append("  ").append(target.screen()).append(" | ").append(target.section()).append(" | ")
                    .append(target.label()).append(" = ").append(target.value()).append(which).append('\n');
            Files.writeString(file, out.toString());
        }
        Files.writeString(file, out.toString());
    }
}
