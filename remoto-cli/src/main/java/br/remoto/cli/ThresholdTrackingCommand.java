package br.remoto.cli;

import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.model.neuron.AxonNode.Kind;
import br.remoto.core.model.neuron.ThresholdTracking;
import br.remoto.storage.JsonCodec;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * {@code remoto threshold-tracking --axon motor --temperature 34 -o tracking.json}: the four protocols of
 * threshold tracking on the node of Ranvier of the model ({@link ThresholdTracking}, issue #128). The
 * measures go to the screen and, with {@code -o}, the curves and the measures to a JSON file, which is
 * what {@code pyremoto.threshold_tracking} reads. The user-facing text is in Portuguese, like the other
 * commands.
 */
@Command(name = "threshold-tracking",
        description = "Threshold tracking on the node of Ranvier of the model: strength-duration, threshold "
                + "electrotonus, current-threshold and recovery cycle.")
final class ThresholdTrackingCommand implements Callable<Integer> {

    /** The JSON file. */
    record Report(String engine, List<ThresholdTracking.Result> axons) {
    }

    enum Axon {
        motor(Kind.MOTOR), sensory(Kind.SENSORY), both(Kind.MOTOR, Kind.SENSORY);

        private final List<Kind> kinds;

        Axon(Kind... kinds) {
            this.kinds = List.of(kinds);
        }
    }

    @Spec
    CommandSpec spec;

    @Option(names = "--axon", defaultValue = "both", description = "motor, sensory or both (default: ${DEFAULT-VALUE})")
    Axon axon;

    @Option(names = "--temperature", defaultValue = "36", description = "temperature of the node, in °C (default: 36, that "
            + "of the parameters of the paper; in people, that of the skin at the point of the stimulus)")
    double temperature;

    @Option(names = "--test-width", defaultValue = "1", description = "width of the test pulse, in ms (default: 1)")
    double testWidth;

    @Option(names = "--conditioning", defaultValue = "3", description = "conditioning pulse of the recovery cycle, "
            + "in multiples of the threshold (default: 3)")
    double conditioning;

    @Option(names = "--step", defaultValue = "0.05", description = "step, in ms (default: 0.05)")
    double step;

    @Option(names = {"-o", "--out"}, description = "JSON file with the curves and the measures")
    Path file;

    @Override
    public Integer call() {
        PrintWriter out = spec.commandLine().getOut();
        List<ThresholdTracking.Result> results;
        try {
            results = axon.kinds.stream()
                    .map(k -> new ThresholdTracking(k, temperature, step, testWidth, conditioning).run()).toList();
        } catch (IllegalArgumentException e) {
            spec.commandLine().getErr().println("error: " + e.getMessage());
            return 2;
        }
        for (ThresholdTracking.Result r : results) {
            out.printf(Locale.ROOT, "%s axon, %s °C, test pulse of %s ms, conditioning pulse of %s times the threshold%n",
                    r.kind() == Kind.MOTOR ? "Motor" : "Sensory", EmgNoiseCommand.n(r.celsius()),
                    EmgNoiseCommand.n(r.testWidthMs()), EmgNoiseCommand.n(r.supramaximal()));
            for (ThresholdTracking.Measure m : r.measures()) {
                out.printf(Locale.ROOT, "  %-30s %10s %s%n", m.name(),
                        m.value() == null ? "—" : EmgNoiseCommand.n(m.value()), m.unit());
            }
        }
        if (file != null) {
            new JsonCodec().writeAtomically(file, new Report(LegacyEngine.VERSION, results));
            out.println("Curves and measures in " + file);
        }
        out.flush();
        return 0;
    }
}
