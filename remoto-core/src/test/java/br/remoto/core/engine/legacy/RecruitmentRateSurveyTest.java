package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembraneModel;
import br.remoto.core.model.random.Rng;
import br.remoto.core.protocol.MotoneuronCharacterization;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.DoubleNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The measurement behind the isolated units of section 15.1 of {@code MODEL-NOTES.md} (issue #160):
 * what sets the rate at which a slow motoneuron of the tibialis anterior starts to fire. The
 * motoneurons are five S units of the public scenario A11 ({@code recruitment-ta-trapezoid}), built by
 * the factory of the engine and driven alone by a current in the soma, with no synapse and no noise.
 * The scenario is changed one thing at a time ({@link #VARIANTS}): the slow potassium conductance
 * ({@code gKQ}: the same in every S unit, its closing rate {@code BETA} or its {@code GMAX} scaled),
 * the size and the threshold.
 *
 * <p>It asserts nothing: it writes the tables to the file named by
 * {@code -Dremoto.recruitment.survey=FILE} and is skipped without it.
 */
@EnabledIfSystemProperty(named = "remoto.recruitment.survey", matches = ".+")
class RecruitmentRateSurveyTest {

    static final double STEP_MS = 0.05;
    /** The S units of the tibialis anterior, from the first to the last of the 250. */
    static final int[] UNITS = {1, 63, 125, 188, 250};
    /** The steady rate is read at these multiples of the rheobase. */
    static final double[] ABOVE_RHEOBASE = {1.01, 1.05, 1.1, 1.5, 2};
    /** The slopes of the current ramps, in rheobases per second, from 0.9 of the rheobase. */
    static final double[] RAMPS = {0.05, 0.1, 0.2, 0.5};
    /** The rate at recruitment of pyremoto: the first three intervals, none a pause of more than 250 ms. */
    static final int INTERVALS = 3;
    static final double MAX_ISI_MS = 250;
    /** The longest ramp measured, in ms. */
    static final double RAMP_LIMIT_MS = 60_000;

    record Variant(String name, Consumer<JsonNode> edit) {
    }

    /** The columns of the size of a motoneuron in {@code NEURON_TYPE}, each with a 1 and a 2. */
    static final String[] SIZE = {"RM_SOMA", "RM_DEND", "D_DEND", "L_DEND", "D_SOMA", "L_SOMA"};

    /**
     * With {@code MERGE} 1, as in A11, a parameter of the S units goes from the value of the S row, at
     * the first unit, to the mean of the S row and the FR row, at the last (the second value of the S
     * row with the first of the FR row, for the threshold and the size; the S and the FR rows of
     * {@code MARKOV_TYPE}, for the conductances). To hold one of them over the S units, both ends
     * are set to the value of the first unit, which changes the FR row too.
     */
    static final List<Variant> VARIANTS = List.of(
            new Variant("A11 as published", tables -> { }),
            new Variant("gKQ of the first S unit in every S unit (gKQ-FR set to gKQ-S)", tables -> {
                for (String c : new String[] {"GMAX", "ALPHA", "BETA", "TPEAK"}) {
                    across(tables, "MARKOV_TYPE", "gKQ-S", c, "gKQ-FR", c);
                }
            }),
            new Variant("size of the first S unit in every S unit", tables -> {
                for (String c : SIZE) {
                    across(tables, "NEURON_TYPE", "S", c + "1", "S", c + "2");
                    across(tables, "NEURON_TYPE", "S", c + "1", "FR", c + "1");
                }
            }),
            new Variant("threshold of the first S unit in every S unit", tables -> {
                across(tables, "NEURON_TYPE", "S", "THRESHOLD1", "S", "THRESHOLD2");
                across(tables, "NEURON_TYPE", "S", "THRESHOLD1", "FR", "THRESHOLD1");
            }),
            new Variant("gKQ, size and threshold of the first S unit in every S unit", tables -> {
                for (String c : new String[] {"GMAX", "ALPHA", "BETA", "TPEAK"}) {
                    across(tables, "MARKOV_TYPE", "gKQ-S", c, "gKQ-FR", c);
                }
                for (String c : SIZE) {
                    across(tables, "NEURON_TYPE", "S", c + "1", "S", c + "2");
                    across(tables, "NEURON_TYPE", "S", c + "1", "FR", c + "1");
                }
                across(tables, "NEURON_TYPE", "S", "THRESHOLD1", "S", "THRESHOLD2");
                across(tables, "NEURON_TYPE", "S", "THRESHOLD1", "FR", "THRESHOLD1");
            }),
            new Variant("gKQ BETA x2 in the S and FR rows (0.05 to 0.075 /ms over the S units)", tables -> {
                scale(tables, "MARKOV_TYPE", "gKQ-S", "BETA", 2);
                scale(tables, "MARKOV_TYPE", "gKQ-FR", "BETA", 2);
            }),
            new Variant("gKQ BETA x0.5 in the S and FR rows (0.0125 to 0.01875 /ms)", tables -> {
                scale(tables, "MARKOV_TYPE", "gKQ-S", "BETA", 0.5);
                scale(tables, "MARKOV_TYPE", "gKQ-FR", "BETA", 0.5);
            }),
            new Variant("gKQ GMAX x0.5 in the S and FR rows (8.5 to 13.6)", tables -> {
                scale(tables, "MARKOV_TYPE", "gKQ-S", "GMAX", 0.5);
                scale(tables, "MARKOV_TYPE", "gKQ-FR", "GMAX", 0.5);
            }),
            new Variant("gKQ GMAX x2 in the S and FR rows (34 to 54.5)", tables -> {
                scale(tables, "MARKOV_TYPE", "gKQ-S", "GMAX", 2);
                scale(tables, "MARKOV_TYPE", "gKQ-FR", "GMAX", 2);
            }));

    @Test
    void survey() throws Exception {
        StringBuilder out = new StringBuilder();
        out.append("# Isolated S motoneurons of the tibialis anterior of A11 (issue #160)\n\n");
        out.append(String.format(Locale.ROOT, "Step %s ms, pulse membrane as in A11, current in the soma, no synapse.%n", STEP_MS));
        out.append("Steady rate: 1000 ms step, the spikes after 200 ms. Ramp: from 0.9 rheobase; the rate at recruitment is "
                + "1000 / the mean of the first three intervals, none longer than 250 ms (pyremoto `recruitment`).\n");
        for (Variant v : VARIANTS) {
            out.append(table(v));
        }
        Files.writeString(Path.of(System.getProperty("remoto.recruitment.survey")), out.toString());
    }

    private static String table(Variant v) throws Exception {
        List<Motoneuron> units = motoneurons(v);
        StringBuilder out = new StringBuilder(String.format(Locale.ROOT, "%n## %s%n%n", v.name()));
        out.append("unit | threshold (mV) | input resistance (MOhm) | rheobase (nA) | AHP amplitude (mV) | AHP duration (ms)");
        for (double f : ABOVE_RHEOBASE) {
            out.append(String.format(Locale.ROOT, " | rate at %.2f x (Hz)", f));
        }
        for (double r : RAMPS) {
            out.append(String.format(Locale.ROOT, " | ramp %.2f/s: rate at recruitment (Hz), first intervals (ms), current at the first spike (x rheobase)", r));
        }
        out.append('\n');
        for (Motoneuron mn : units) {
            MotoneuronMembraneModel m = mn.membrane();
            MotoneuronCharacterization c = new MotoneuronCharacterization(() -> m, STEP_MS);
            double rheobase = c.rheobase(60, 0.0002);
            double[] ahp = c.afterHyperpolarization(60, 1, 400);
            out.append(String.format(Locale.ROOT, "%d | %.3f | %.3f | %.4f | %.3f | %.2f", mn.getIndex(), m.threshold(),
                    c.inputResistance(), rheobase, ahp[0], ahp[1]));
            for (double f : ABOVE_RHEOBASE) {
                out.append(String.format(Locale.ROOT, " | %.3f", c.firingRate(f * rheobase)));
            }
            for (double r : RAMPS) {
                out.append(" | ").append(ramp(m, rheobase, r));
            }
            out.append('\n');
        }
        return out.toString();
    }

    /** The first spikes under a current that rises from 0.9 rheobase by {@code perSecond} rheobases a second. */
    static String ramp(MotoneuronMembraneModel m, double rheobase, double perSecond) {
        m.reset();
        double start = 0.9 * rheobase;
        double perMs = perSecond * rheobase / 1000;
        m.setInjection(t -> start + perMs * t, null);
        List<Double> spikes = new ArrayList<>();
        for (int i = 0; i * STEP_MS <= RAMP_LIMIT_MS && spikes.size() <= INTERVALS; i++) {
            double t = i * STEP_MS;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                m.fireSoma(m.somaSpikeTime());
                spikes.add(m.somaSpikeTime());
            }
            m.checkPersistentInwardCurrent(t);
        }
        m.setInjection(null, null);
        if (spikes.size() <= INTERVALS) {
            return String.format(Locale.ROOT, "%d spikes in %.0f s", spikes.size(), RAMP_LIMIT_MS / 1000);
        }
        double sum = 0;
        boolean pause = false;
        StringBuilder isi = new StringBuilder();
        for (int i = 1; i <= INTERVALS; i++) {
            double d = spikes.get(i) - spikes.get(i - 1);
            sum += d;
            pause |= d > MAX_ISI_MS;
            isi.append(i > 1 ? ", " : "").append(String.format(Locale.ROOT, "%.1f", d));
        }
        double rate = 1000 * INTERVALS / sum;
        double current = (start + perMs * spikes.get(0)) / rheobase;
        return String.format(Locale.ROOT, "%s (%s) %.4f", pause ? String.format(Locale.ROOT, "pause [%.2f]", rate)
                : String.format(Locale.ROOT, "%.3f", rate), isi, current);
    }

    /** The S motoneurons {@link #UNITS} of the tibialis anterior of A11, with the change of the variant. */
    static List<Motoneuron> motoneurons(Variant v) throws Exception {
        JsonMapper mapper = JsonMapper.builder().build();
        JsonNode root = mapper.readTree(Files.readAllBytes(Path.of("..", "scenarios", "recruitment-ta-trapezoid.json")));
        v.edit().accept(root.get("legacy").get("tables"));
        Scenario scenario = new JsonCodec().fromBytes(mapper.writeValueAsBytes(root), Scenario.class);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setStep(STEP_MS);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(scenario.seed());
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        List<Motoneuron> found = new ArrayList<>();
        for (int unit : UNITS) {
            for (Neuron[] nucleus : neurons) {
                if (nucleus == null) {
                    continue;
                }
                for (Neuron neuron : nucleus) {
                    if (neuron instanceof Motoneuron mn && "TA".equals(mn.getCdNucleus()) && mn.getIndex() == unit) {
                        found.add(mn);
                    }
                }
            }
        }
        if (found.size() != UNITS.length) {
            throw new IllegalStateException("found " + found.size() + " of the units " + java.util.Arrays.toString(UNITS));
        }
        return found;
    }

    /** Multiplies a column of the rows of the TA whose first column is {@code code}. */
    static void scale(JsonNode tables, String table, String code, String column, double factor) {
        edit(tables, table, code, column, (row, i) -> row.set(i, DoubleNode.valueOf(row.get(i).asDouble() * factor)));
    }

    /** Sets a cell of the TA row {@code toCode} to a cell of the TA row {@code fromCode}, in one table. */
    static void across(JsonNode tables, String table, String fromCode, String fromColumn, String toCode, String toColumn) {
        JsonNode[] value = new JsonNode[1];
        edit(tables, table, fromCode, fromColumn, (row, i) -> value[0] = row.get(i));
        edit(tables, table, toCode, toColumn, (row, i) -> row.set(i, value[0]));
    }

    private interface Cell {
        void apply(ArrayNode row, int index);
    }

    private static void edit(JsonNode tables, String table, String code, String column, Cell cell) {
        JsonNode t = tables.get(table);
        int index = indexOf(t.get("columns"), column);
        int nucleus = indexOf(t.get("columns"), "CD_NUCLEUS");
        int changed = 0;
        for (JsonNode row : t.get("rows")) {
            if (code.equals(row.get(0).asString()) && "TA".equals(row.get(nucleus).asString())) {
                cell.apply((ArrayNode) row, index);
                changed++;
            }
        }
        if (changed != 1) {
            throw new IllegalStateException(table + " " + code + " TA: " + changed + " rows");
        }
    }

    private static int indexOf(JsonNode columns, String name) {
        for (int i = 0; i < columns.size(); i++) {
            if (name.equals(columns.get(i).asString())) {
                return i;
            }
        }
        throw new IllegalArgumentException("no column " + name);
    }
}
