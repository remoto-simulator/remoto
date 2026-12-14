package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A triangular contraction of the tibialis anterior, the protocol with which the paired-unit
 * estimate of the persistent inward currents (ΔF) is measured in people (issue #96): the torque
 * rises to 20 % of the maximal one in 10 s and comes back down in 10 s (Orssatto et al. 2021; the
 * open dataset OSF 3maut). The pool and its tract are those of {@link RecruitmentExamples}:
 * configuration 24 with the 350 motoneurons of the tibialis anterior and the 400 axons of the
 * {@code CM_flex} tract in a gamma process of order 4.
 *
 * <p>The rate of the tract and the torque are not proportional, so a triangle of rate would not give a
 * triangle of torque. The rate follows a series instead: each point of the calibration of issue #94
 * (constant commands of 5 s, the torque averaged from 2 to 5 s over seeds 1 to 3, in % of the torque
 * of the maximal contraction of the model) is placed at the instant at which a torque rising at 2 %
 * of the maximal one per second reaches its level, and the series comes back down through the same
 * points. Between the points the rate is linear. The base, 62.5 spikes/s, is the rate at which the
 * pool is silent. The torque is that of a steady command at each instant; in a ramp it lags.
 *
 * <p>The file is scenarios/delta-f-ta-triangle.json; {@code DeltaFExamplesTest} checks that it is
 * what this generator produces, and writes it with {@code -Dremoto.gerar.cenarios=<folder>}.
 */
final class DeltaFExamples {

    /** The rest before the ramp up and after the ramp down (ms). */
    static final double REST_MS = 1000;

    /** The duration of the ramp up and of the ramp down (ms). */
    static final double RAMP_MS = 10000;

    /** The peak of the triangle, in % of the maximal torque of the model. */
    static final double PEAK_PERCENT = 20;

    /**
     * The calibration of the tract of the tibialis anterior up to the peak: the rate of each axon
     * (spikes/s) and the torque it gives (% of the maximal one, 18.97 N·m). The first point is the
     * silent base; the last is the rate of 20 %, interpolated on the grid.
     */
    static final double[][] CALIBRATION = {
        {62.5, 0}, {80, 0.1093}, {100, 2.5378}, {120, 9.0449}, {140, 19.1318}, {141.579, 20},
    };

    private DeltaFExamples() {
    }

    static double durationMs() {
        return 2 * REST_MS + 2 * RAMP_MS;
    }

    /** The points of the series: time (ms) and rate (spikes/s), alternated. */
    static double[] series() {
        List<Double> p = new ArrayList<>(List.of(0.0, CALIBRATION[0][0]));
        for (double[] c : CALIBRATION) {
            p.add(REST_MS + RAMP_MS * c[1] / PEAK_PERCENT);
            p.add(c[0]);
        }
        for (int i = CALIBRATION.length - 2; i >= 0; i--) {
            p.add(REST_MS + 2 * RAMP_MS - RAMP_MS * CALIBRATION[i][1] / PEAK_PERCENT);
            p.add(CALIBRATION[i][0]);
        }
        p.add(durationMs());
        p.add(CALIBRATION[0][0]);
        return p.stream().mapToDouble(Double::doubleValue).map(x -> Math.round(x * 1000) / 1000.0).toArray();
    }

    static List<ScenarioEdit.Example> build(Path scenariosDir) {
        Scenario base = new JsonCodec().read(scenariosDir.resolve("remoto-24-isb-2013-stretch-reflex.json"),
                Scenario.class);
        ScenarioEdit c = new ScenarioEdit(base);
        c.active("TA:S=250", "TA:FR=50", "TA:FF=50", "DT:CM_flex=400");
        c.seriesTract("CM_flex", RecruitmentExamples.ORDER, series(), durationMs());
        c.pool("TA");
        String description = String.format(Locale.ROOT, "A triangular isometric contraction of the tibialis"
                + " anterior, the protocol with which the persistent inward currents of motor units are estimated"
                + " in people by the paired-unit method (ΔF): the torque rises to %.0f %% of the maximal one in"
                + " %.0f s and comes back down in %.0f s, after %.0f s of rest and before %.0f s more (Orssatto et"
                + " al. 2021; the open dataset OSF 3maut). The 350 motoneurons of the tibialis anterior (250 S, 50"
                + " FR and 50 FF) receive the 400 axons of the CM_flex tract, in a gamma process of order %d, as"
                + " in recruitment-ta-trapezoid. The rate of each axon follows a series from %.1f spikes/s, at"
                + " which the pool is silent, to %.4g spikes/s at the peak: the rate and the torque are not"
                + " proportional, so each point of the series is a rate of the calibration of that scenario"
                + " (constant commands of 5 s, the torque averaged from 2 to 5 s over seeds 1 to 3) placed when a"
                + " torque rising at 2 %% of the maximal one per second reaches its level. The torque of the"
                + " maximal contraction of the model is 18.97 N·m (the tract in a Poisson process at 250"
                + " spikes/s). ΔF of each unit is delta_f(run.spikes(\"disparos-TA\")) of pyremoto (issue #96).",
                PEAK_PERCENT, RAMP_MS / 1000, RAMP_MS / 1000, REST_MS / 1000, REST_MS / 1000,
                RecruitmentExamples.ORDER, CALIBRATION[0][0], CALIBRATION[CALIBRATION.length - 1][0]);
        return List.of(c.example("delta-f-ta-triangle", "Triangular contraction of the tibialis anterior",
                durationMs(), 0.05, description));
    }
}
