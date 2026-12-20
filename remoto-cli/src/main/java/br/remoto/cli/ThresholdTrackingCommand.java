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
        description = "Rastreamento de limiar no nó de Ranvier do modelo: intensidade-duração, eletrotônus de "
                + "limiar, corrente-limiar e ciclo de recuperação.")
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

    @Option(names = "--axon", defaultValue = "both", description = "motor, sensory ou both (padrão: ${DEFAULT-VALUE})")
    Axon axon;

    @Option(names = "--temperature", defaultValue = "36", description = "temperatura do nó, em °C (padrão: 36, a dos "
            + "parâmetros do artigo; nas pessoas, a da pele no ponto do estímulo)")
    double temperature;

    @Option(names = "--test-width", defaultValue = "1", description = "duração do pulso de teste, em ms (padrão: 1)")
    double testWidth;

    @Option(names = "--conditioning", defaultValue = "3", description = "pulso condicionante do ciclo de recuperação, "
            + "em múltiplos do limiar (padrão: 3)")
    double conditioning;

    @Option(names = "--step", defaultValue = "0.05", description = "passo, em ms (padrão: 0.05)")
    double step;

    @Option(names = {"-o", "--out"}, description = "arquivo JSON com as curvas e as medidas")
    Path file;

    @Override
    public Integer call() {
        PrintWriter out = spec.commandLine().getOut();
        List<ThresholdTracking.Result> results;
        try {
            results = axon.kinds.stream()
                    .map(k -> new ThresholdTracking(k, temperature, step, testWidth, conditioning).run()).toList();
        } catch (IllegalArgumentException e) {
            spec.commandLine().getErr().println("erro: " + e.getMessage());
            return 2;
        }
        for (ThresholdTracking.Result r : results) {
            out.printf(Locale.ROOT, "Axônio %s, %s °C, pulso de teste de %s ms, condicionante de %s vezes o limiar%n",
                    r.kind() == Kind.MOTOR ? "motor" : "sensitivo", EmgNoiseCommand.n(r.celsius()),
                    EmgNoiseCommand.n(r.testWidthMs()), EmgNoiseCommand.n(r.supramaximal()));
            for (ThresholdTracking.Measure m : r.measures()) {
                out.printf(Locale.ROOT, "  %-30s %10s %s%n", m.name(),
                        m.value() == null ? "—" : EmgNoiseCommand.n(m.value()), m.unit());
            }
        }
        if (file != null) {
            new JsonCodec().writeAtomically(file, new Report(LegacyEngine.VERSION, results));
            out.println("Curvas e medidas em " + file);
        }
        out.flush();
        return 0;
    }
}
