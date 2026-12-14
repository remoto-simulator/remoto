package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Trapezoidal contractions of the tibialis anterior and of the triceps surae, the protocol of the
 * decompositions of high-density EMG with which issue #94 compares the recruitment of the pool.
 * Each scenario is configuration 24 of the original database (the four muscles of the ankle and all
 * the tables) with one pool on and its descending tract driving it: 400 axons in a gamma process of
 * order 4, as in {@code projectfr-force-variability}. The rate of each axon starts at a base, at
 * which the pool is silent, and follows a trapezoid above it (a ramp up, a plateau and a ramp down
 * of the same width, the "trapezoid" shape of the modulating signal) after a second of rest, with a
 * second of rest at the end. The ankle stays isometric.
 *
 * <p>The rate of the plateau is the one that gives 30 % of the torque of the maximal contraction of
 * the model (the tract in a Poisson process at 250 spikes/s, the rule of Watanabe et al. 2013),
 * found on a grid of constant commands of 5 s, the torque averaged from 2 to 5 s over seeds 1 to 3;
 * the base is the highest of the constant rates tried (mean intervals of 18 to 13 ms for the
 * tibialis anterior, 25 to 16 ms for the triceps surae) at which no motoneuron fired from 1 to 5 s
 * in seeds 1 and 2. The widths follow the protocols of the datasets: ramps of 5 % of the
 * maximal torque per second for the tibialis anterior (Caillet et al. 2023, Avrillon et al. 2024),
 * ramps of 5 s for the triceps surae (Hug et al. 2021). The calibration is in the description.
 *
 * <p>The files are scenarios/recruitment-*.json; {@code RecruitmentExamplesTest} checks that they
 * are what this generator produces, and writes them with {@code -Dremoto.gerar.cenarios=<folder>}.
 */
final class RecruitmentExamples {

    /** The rest before the ramp up and after the ramp down (ms). */
    static final double REST_MS = 1000;

    /** The gamma order of the axons of the tract, that of {@code projectfr-force-variability}. */
    static final int ORDER = 4;

    /** The level of the plateau, in % of the maximal torque of the model. */
    static final double LEVEL_PERCENT = 30;

    /**
     * A pool and its tract: the mean interval of the base rate (ms), the rate of the plateau at
     * {@link #LEVEL_PERCENT} (spikes/s per axon), the torque of the maximal contraction (N·m) and the
     * width of each ramp and of the plateau (ms).
     */
    record Pool(String tract, int baseMeanMs, double plateauHz, double maximalTorqueNm, double widthMs) {

        double baseHz() {
            return 1000.0 / baseMeanMs;
        }

        double durationMs() {
            return 2 * REST_MS + 3 * widthMs;
        }
    }

    /** The tibialis anterior: ramps of 5 % of the maximal torque per second, 6 s to 30 %. */
    static final Pool TIBIALIS_ANTERIOR = new Pool("CM_flex", 16, 159.768, 18.9717, 1000 * LEVEL_PERCENT / 5);

    /** The triceps surae: ramps of 5 s. */
    static final Pool TRICEPS_SURAE = new Pool("CM_ext", 25, 117.864, 180.739, 5000);

    private RecruitmentExamples() {
    }

    static List<ScenarioEdit.Example> build(Path scenariosDir) {
        Scenario base = new JsonCodec().read(scenariosDir.resolve("remoto-24-isb-2013-stretch-reflex.json"),
                Scenario.class);
        return List.of(tibialisAnterior(base), tricepsSurae(base));
    }

    private static void drive(ScenarioEdit c, Pool p) {
        c.shapedTract(p.tract(), ORDER, p.baseMeanMs(), "trapezoid", p.plateauHz() - p.baseHz(), REST_MS,
                p.widthMs(), REST_MS + 3 * p.widthMs());
    }

    private static ScenarioEdit.Example tibialisAnterior(Scenario base) {
        Pool p = TIBIALIS_ANTERIOR;
        ScenarioEdit c = new ScenarioEdit(base);
        c.active("TA:S=250", "TA:FR=50", "TA:FF=50", "DT:CM_flex=400");
        drive(c, p);
        c.pool("TA");
        return c.example("recruitment-ta-trapezoid", "Trapezoidal contraction of the tibialis anterior",
                p.durationMs(), 0.05, description("tibialis anterior", "the 350 motoneurons of the tibialis"
                        + " anterior (250 S, 50 FR and 50 FF),", p, "ramps of 5 % of the maximal torque per second,"
                        + " those of Caillet et al. 2023 and Avrillon et al. 2024", "disparos-TA",
                        "1000·level/5"));
    }

    private static ScenarioEdit.Example tricepsSurae(Scenario base) {
        Pool p = TRICEPS_SURAE;
        ScenarioEdit c = new ScenarioEdit(base);
        c.active("SOL:S=800", "SOL:FR=50", "SOL:FF=50", "MG:S=300", "MG:FR=150", "MG:FF=150",
                "LG:S=130", "LG:FR=65", "LG:FF=65", "DT:CM_ext=400");
        drive(c, p);
        return c.example("recruitment-triceps-trapezoid", "Trapezoidal contraction of the triceps surae",
                p.durationMs(), 0.05, description("triceps surae", "the motoneurons of the soleus, of the medial"
                        + " gastrocnemius and of the lateral one, as in projectfr-force-variability,", p,
                        "ramps of 5 s at every level, those of Hug et al. 2021", "disparos-SOL", "5000"));
    }

    private static String description(String muscle, String pool, Pool p, String ramps, String spikes,
            String width) {
        String cell = "DESCENDING_COMMANDS:CD_NUCLEUS=DT,CD_NEURON_TYPE=" + p.tract();
        return String.format(Locale.ROOT, "A trapezoidal isometric contraction of the %s, the protocol of the"
                + " decompositions of high-density EMG that report the recruitment threshold of each motor unit:"
                + " %s receive the %d axons of the %s tract, in a gamma process of order %d. The rate of each axon"
                + " starts at %.1f spikes/s (a mean interval of %d ms), at which the pool is silent, rises to %.4g"
                + " spikes/s in %.0f s after %.0f s of rest, stays there for %.0f s and comes back down in %.0f s"
                + " (%s). That plateau gives %.0f %% of the torque of the maximal contraction of the model, %.4g"
                + " N·m (the tract in a Poisson process at 250 spikes/s); the rate and the torque are not"
                + " proportional, so the torque does not rise in a straight line. The recruitment of each unit,"
                + " against the torque in %% of the maximal one, is recruitment(run.spikes(\"%s\"), ...) of"
                + " pyremoto. Other levels: remoto sweep with a design whose columns are \"%s:AMP\" (the rate of"
                + " the plateau minus the base), \"%s:WIDTH\" (the width of each phase, ms: %s), \"%s:TFIN\""
                + " (%.0f + 3 widths), durationMs (%.0f + 3 widths) and seed (issue #94).",
                muscle, pool, 400, p.tract(), ORDER, p.baseHz(), p.baseMeanMs(), p.plateauHz(),
                p.widthMs() / 1000, REST_MS / 1000, p.widthMs() / 1000, p.widthMs() / 1000, ramps, LEVEL_PERCENT,
                p.maximalTorqueNm(), spikes, cell, cell, width, cell, REST_MS, 2 * REST_MS);
    }
}
