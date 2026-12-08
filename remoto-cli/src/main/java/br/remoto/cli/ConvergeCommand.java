package br.remoto.cli;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.engine.legacy.LegacyCommandWindows;
import br.remoto.core.scenario.Scenario;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.concurrent.Callable;

/**
 * Diz se o resultado de um cenário depende do passo de integração.
 *
 * <p>Por que existe: o ReMoto é um sistema híbrido — equações contínuas integradas por
 * Runge-Kutta de 4ª ordem, mais eventos discretos de limiar detectados só na fronteira do passo.
 * Um disparo cujo pico cruza o limiar entre duas amostras não existe, e mudar o passo muda quais
 * cruzamentos marginais são vistos.
 *
 * <p><b>Mas o motor converge, e a maior parte do que esta ferramenta mede não é isso.</b> Medido
 * em 29/11/2026 com um cenário de realização fixa de propósito — trato descendente gaussiano, que
 * sorteia por disparo em vez de por passo, e sem aferentes —, a convergência é de <b>ordem
 * 1,01</b> e o erro de discretização no passo padrão de 0,05 ms é de <b>0,15%</b>. No cenário
 * equivalente com Poisson e aferentes, a primeira divisão do passo dá <b>1,71% ± 1,20</b>: vinte
 * e duas vezes maior, com dispersão cento e cinquenta vezes maior.
 *
 * <p>A diferença é que os geradores estocásticos sorteiam <b>uma vez por passo</b>
 * ({@code TractSpikeGenerator.poisson}, {@code AfferentFiber.generate}), então dividir o passo
 * dobra os sorteios e <b>troca a realização</b>. Cada degrau da escada é uma amostra diferente, e
 * não uma aproximação melhor da mesma trajetória.
 *
 * <p>Por isso o comando mede também o <b>piso de ruído</b>: a mesma configuração, no mesmo passo,
 * com sementes diferentes ({@code --seeds}). Variação que não passa desse piso é sorteio, não
 * passo, e é reportada à parte. Sem ele — como esta ferramenta era até 29/11/2026 — o veredito
 * "SENSÍVEL AO PASSO" saía para cenários cujo motor converge bem.
 *
 * <p>O comando roda o mesmo cenário com o passo do arquivo, a metade e assim por diante, e
 * compara: força média por núcleo, contagem de disparos e instante do primeiro disparo. Devolve 0
 * quando as medidas são estáveis dentro da tolerância e 3 quando não são.
 *
 * <p><b>The measurement window is the scenario's.</b> Every measure is taken from the moment the
 * first timed input of the scenario starts (a descending command, an injected current, a nerve
 * stimulation, an imposed signal: {@link LegacyCommandWindows#firstStart}) to the end of the run.
 * Until December 2026 the window was the whole run for every scenario, and in Phase 2 a fixed
 * first second: scenario 42, whose command starts at 3 s, was compared over two empty windows, and
 * a scenario with a late command averaged its force over the silence before it. The end stays at
 * the end of the run, because a response follows its input: the H reflex comes after a 5 ms
 * stimulus ends. A scenario with no timed input (tracts firing for the whole run) is measured over
 * the whole run, as before; {@code --window-ms} sets the window by hand.
 */
@Command(name = "converge",
        description = "Roda o cenário com passos cada vez menores e diz se o resultado é estável.")
final class ConvergeCommand implements Callable<Integer> {

    @Parameters(arity = "1", description = "arquivo JSON do cenário")
    Path file;

    @Option(names = "--duration-ms", description = "sobrescreve a duração simulada (ms)")
    Double durationMs;

    @Option(names = "--refinements", description = "quantos passos comparar, cada um a metade do "
            + "anterior (padrão: ${DEFAULT-VALUE})")
    int refinements = 3;

    @Option(names = "--tolerance", description = "variação relativa aceita entre dois passos, em "
            + "por cento (padrão: ${DEFAULT-VALUE})")
    double tolerance = 1.0;

    @Option(names = "--threads", description = "threads do motor (padrão: núcleos da CPU)")
    Integer threads;

    @Option(names = "--seed", description = "sobrescreve a seed do cenário")
    Long seed;

    @Option(names = "--seeds", description = "quantas sementes rodar no passo mais grosso para "
            + "medir o piso de ruído de realização; 1 desliga (padrão: ${DEFAULT-VALUE})")
    int seeds = 3;

    @Option(names = "--window-ms", paramLabel = "INÍCIO:FIM",
            description = "janela de medição em ms, como 2000:12000 ou 2000: (até o fim); padrão: do início "
                    + "da primeira entrada com janela do cenário até o fim da execução")
    String windowMs;

    Cancellation cancellation;

    /** Where the measures are taken, in ms, [from, to), and why there. */
    record Window(double from, double to, String reason) {
        boolean contains(double t) {
            return t >= from && t < to;
        }
    }

    private Window window;

    private final MemoryLimit memory = MemoryLimit.ofJvm();

    @Override
    public Integer call() {
        try {
            return converge();
        } catch (SimulationCancelledException e) {
            // only the memory guard gets here: a Ctrl+C is handled where each run is started
            System.err.println(memory.message());
            return MemoryLimit.EXIT_CODE;
        } catch (OutOfMemoryError e) {
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        }
    }

    private Integer converge() {
        if (refinements < 2) {
            System.err.println("--refinements tem de ser ao menos 2: sem dois passos não há o que comparar");
            return 2;
        }
        if (cancellation == null) {
            cancellation = Cancellation.onShutdown();
        }

        Scenario base = RemotoCli.readScenario(file);
        if (base == null) {
            return 2;
        }
        double fileDurationMs = base.durationMs();
        if (durationMs != null) {
            base = base.withDuration(durationMs);
        }
        if (seed != null) {
            base = base.withSeed(seed);
        }

        if (durationMs != null) {
            DurationCheck.warn(base, fileDurationMs);
        }

        SimulationEngine engine = RemotoCli.engines(threads).forScenario(base);

        try {
            window = window(base, windowMs);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            return 2;
        }

        System.out.printf("cenário %s, %.0f ms simulados, seed %d%n",
                base.id() == null ? file.getFileName() : base.id(), base.durationMs(), base.seed());
        System.out.printf("janela de medição: %s a %s ms (%s)%n", trim(window.from()), trim(window.to()),
                window.reason());
        System.out.printf("tolerância: %s%% entre dois passos consecutivos%n%n", trim(tolerance));

        List<Double> passos = new ArrayList<>();
        Map<Double, Measures> porPasso = new LinkedHashMap<>();
        double passo = base.stepMs();
        for (int i = 0; i < refinements; i++) {
            if (cancellation.cancelled()) {
                System.err.println("cancelado");
                return 130;
            }
            passos.add(passo);
            long ini = System.nanoTime();
            try {
                porPasso.put(passo, measure(engine, base.withStep(passo)));
            } catch (SimulationCancelledException e) {
                if (memory.exceeded()) {
                    throw e;
                }
                System.err.println("cancelado");
                return 130;
            }
            System.out.printf("passo %-9s %6.1f s de parede%n", trim(passo), (System.nanoTime() - ini) / 1e9);
            passo /= 2;
        }

        return report(passos, porPasso, piso(engine, base, passos.get(0)));
    }

    /**
     * O piso de ruído de realização: a mesma configuração, no mesmo passo, com sementes
     * diferentes. Devolve a dispersão relativa da força de cada núcleo, em por cento.
     *
     * <p><b>Por que isto existe.</b> Refinar o passo não compara duas aproximações da mesma
     * trajetória: os geradores estocásticos do ReMoto sorteiam uma vez por passo
     * ({@code TractSpikeGenerator.poisson}, {@code AfferentFiber.generate}), então dividir o passo
     * dobra os sorteios e <b>troca a realização</b>. Cada degrau da escada é uma amostra
     * diferente, e sem este piso a ferramenta reportava como "sensível ao passo" uma variação que
     * é, na maior parte, o sorteio sendo redesenhado.
     *
     * <p>Medido em 29/11/2026: num cenário com realização fixa de propósito — trato gaussiano,
     * que sorteia por disparo, e sem aferentes — a convergência é de ordem 1,01 e o erro de
     * discretização no passo padrão é de 0,15%. No mesmo cenário com Poisson e aferentes, a
     * primeira divisão dá 1,71% ± 1,20. Vinte e duas vezes maior, e quase tudo realização.
     */
    private record Piso(Map<String, Double> forca, Map<String, Double> primeiro) {
    }

    private Piso piso(SimulationEngine engine, Scenario base, double passo) {
        Map<String, Double> dispersao = new TreeMap<>();
        Map<String, Double> dispersaoPrimeiro = new TreeMap<>();
        if (seeds <= 1) {
            return new Piso(dispersao, dispersaoPrimeiro);
        }
        System.out.printf("%npiso de ruído: %d sementes no passo %s%n", seeds, trim(passo));

        Map<String, List<Double>> amostras = new TreeMap<>();
        Map<String, List<Double>> amostrasPrimeiro = new TreeMap<>();
        for (int i = 0; i < seeds; i++) {
            if (cancellation.cancelled()) {
                return new Piso(dispersao, dispersaoPrimeiro);
            }
            Scenario amostra = base.withStep(passo).withSeed(base.seed() + i * 1000L + 1);
            try {
                Measures m = measure(engine, amostra);
                m.forca().forEach((n, f) -> amostras.computeIfAbsent(n, k -> new ArrayList<>()).add(f));
                m.primeiro().forEach((n, f) ->
                        amostrasPrimeiro.computeIfAbsent(n, k -> new ArrayList<>()).add(f));
            } catch (SimulationCancelledException e) {
                if (memory.exceeded()) {
                    throw e;
                }
                return new Piso(dispersao, dispersaoPrimeiro);
            }
        }
        amostras.forEach((nucleo, valores) -> {
            double media = valores.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            if (media == 0) {
                return;
            }
            double menor = valores.stream().mapToDouble(Double::doubleValue).min().orElse(0);
            double maior = valores.stream().mapToDouble(Double::doubleValue).max().orElse(0);
            dispersao.put(nucleo, (maior - menor) / StrictMath.abs(media) * 100);
        });
        amostrasPrimeiro.forEach((nucleo, valores) -> {
            double menor = valores.stream().mapToDouble(Double::doubleValue).min().orElse(0);
            double maior = valores.stream().mapToDouble(Double::doubleValue).max().orElse(0);
            dispersaoPrimeiro.put(nucleo, maior - menor);
        });
        dispersao.forEach((n, d) -> System.out.printf(
                "  %-6s dispersão entre sementes: %+.3g%% na força, %.4g ms no primeiro disparo%n",
                n, d, dispersaoPrimeiro.getOrDefault(n, Double.NaN)));
        return new Piso(dispersao, dispersaoPrimeiro);
    }

    // ----------------------------------------------------------------- comparação

    private Integer report(List<Double> passos, Map<Double, Measures> porPasso, Piso pisos) {
        Map<String, Double> piso = pisos.forca();
        List<String> sensiveis = new ArrayList<>();
        List<String> abafados = new ArrayList<>();

        for (int i = 1; i < passos.size(); i++) {
            double grosso = passos.get(i - 1);
            double fino = passos.get(i);
            Measures a = porPasso.get(grosso);
            Measures b = porPasso.get(fino);

            System.out.printf("%n%s -> %s%n", trim(grosso), trim(fino));
            System.out.printf("  %-6s %14s %14s %10s %12s%n",
                    "núcleo", "força (grosso)", "força (fino)", "variação", "disparos");

            for (String nucleo : a.forca.keySet()) {
                double fa = a.forca.get(nucleo);
                Double fb = b.forca.get(nucleo);
                int da = a.disparos.getOrDefault(nucleo, 0);
                int dbq = b.disparos.getOrDefault(nucleo, 0);

                String variacao;
                if (fb == null) {
                    variacao = "série ausente";
                    sensiveis.add("%s: a série de força desaparece com passo %s".formatted(nucleo, trim(fino)));
                } else if (fa == 0 && fb == 0) {
                    variacao = "0 = 0";
                } else {
                    double rel = relativo(fa, fb);
                    variacao = "%+.3g%%".formatted(rel);
                    Double ruido = piso.get(nucleo);
                    if (rel > tolerance) {
                        String frase = "%s: força média varia %+.3g%% de %s para %s"
                                .formatted(nucleo, rel, trim(grosso), trim(fino));
                        if (ruido != null && rel <= ruido) {
                            abafados.add(frase + ", abaixo do piso de %+.3g%%".formatted(ruido));
                        } else {
                            sensiveis.add(ruido == null ? frase
                                    : frase + " (piso de ruído: %+.3g%%)".formatted(ruido));
                        }
                    }
                }

                System.out.printf("  %-6s %14.6g %14s %10s %12s%n", nucleo, fa,
                        fb == null ? "-" : "%.6g".formatted(fb), variacao, "%d -> %d".formatted(da, dbq));

                // Aparecer ou desaparecer disparo é categórico: não é variação pequena, é outro
                // resultado. É o caso que mais importa, e nenhuma tolerância o cobre.
                if ((da == 0) != (dbq == 0)) {
                    sensiveis.add(("%s: há %d disparo(s) com passo %s e %d com %s — o passo "
                            + "decide se o neurônio dispara")
                            .formatted(nucleo, da, trim(grosso), dbq, trim(fino)));
                } else if (da > 0 && relativo(da, dbq) > tolerance) {
                    String frase = "%s: contagem de disparos varia %+.3g%% de %s para %s"
                            .formatted(nucleo, relativo(da, dbq), trim(grosso), trim(fino));
                    Double ruidoDisparos = piso.get(nucleo);
                    if (ruidoDisparos != null && relativo(da, dbq) <= ruidoDisparos) {
                        abafados.add(frase + ", abaixo do piso de %+.3g%%".formatted(ruidoDisparos));
                    } else {
                        sensiveis.add(frase);
                    }
                }

                Double pa = a.primeiro.get(nucleo);
                Double pb = b.primeiro.get(nucleo);
                if (pa != null && pb != null && StrictMath.abs(pb - pa) > grosso) {
                    double anda = StrictMath.abs(pb - pa);
                    Double pisoPrimeiro = pisos.primeiro().get(nucleo);
                    String frase = "%s: o primeiro disparo anda %.4g ms de %s para %s, mais que um passo"
                            .formatted(nucleo, anda, trim(grosso), trim(fino));
                    if (pisoPrimeiro != null && anda <= pisoPrimeiro) {
                        abafados.add(frase + ", abaixo do piso de %.4g ms".formatted(pisoPrimeiro));
                    } else {
                        sensiveis.add(pisoPrimeiro == null ? frase
                                : frase + " (piso de ruído: %.4g ms)".formatted(pisoPrimeiro));
                    }
                }
            }
        }

        System.out.println();
        if (!abafados.isEmpty()) {
            System.out.println("DENTRO DO RUÍDO DE REALIZAÇÃO (não é sensibilidade ao passo):");
            abafados.forEach(s -> System.out.println("  - " + s));
            System.out.println();
        }
        if (sensiveis.isEmpty()) {
            System.out.println(abafados.isEmpty()
                    ? "ESTÁVEL: nenhuma medida variou além da tolerância ao refinar o passo."
                    : "ESTÁVEL: o que variou não passa do piso de ruído entre sementes.");
            return 0;
        }
        System.out.println("SENSÍVEL AO PASSO:");
        sensiveis.forEach(s -> System.out.println("  - " + s));
        System.out.println();
        System.out.println("O resultado deste cenário varia com o passo ALÉM do que a troca de semente");
        System.out.println("já explica. Antes de publicar, declare o passo usado e trate como incerto o");
        System.out.println("que varia com ele. Disparo que aparece ou desaparece costuma ser cruzamento");
        System.out.println("de limiar bem na fronteira do passo, e não imprecisão da integração.");
        if (seeds <= 1) {
            System.out.println();
            System.out.println("ATENÇÃO: --seeds 1 desligou o piso de ruído. Refinar o passo dobra os");
            System.out.println("sorteios dos geradores estocásticos e TROCA a realização, então parte do");
            System.out.println("que está acima pode ser sorteio e não discretização. Rode sem --seeds 1.");
        }
        return 3;
    }

    private static double relativo(double a, double b) {
        return a == 0 ? Double.POSITIVE_INFINITY : StrictMath.abs(b - a) / StrictMath.abs(a) * 100;
    }

    // ----------------------------------------------------------------- medição

    private record Measures(Map<String, Double> forca,
                            Map<String, Integer> disparos,
                            Map<String, Double> primeiro) {
    }

    private Measures measure(SimulationEngine engine, Scenario scenario) {
        memory.next();
        Map<String, Double> forca = new TreeMap<>();
        Map<String, Integer> disparos = new TreeMap<>();
        Map<String, Double> primeiro = new TreeMap<>();

        engine.run(scenario, new RunContext() {
            @Override
            public void progress(double fraction) {
                memory.progress(fraction);
            }

            @Override
            public boolean isCancelled() {
                return memory.exceeded();
            }

            @Override
            public ResultSink results() {
                return new ResultSink() {
                    @Override
                    public void series(String name, String unit, double[] timeMs, double[] values) {
                        // só a força do músculo inteiro: a de cada unidade depende de quais
                        // unidades o cenário manda guardar, e não é comparável entre cenários
                        if (!name.startsWith("forca-") || name.startsWith("forca-um-")) {
                            return;
                        }
                        // only the samples inside the measurement window
                        double soma = 0;
                        int n = 0;
                        for (int i = 0; i < values.length; i++) {
                            if (window.contains(timeMs[i])) {
                                soma += values[i];
                                n++;
                            }
                        }
                        forca.put(name.substring("forca-".length()), n == 0 ? Double.NaN : soma / n);
                    }

                    @Override
                    public void spikes(String name, int[] units, double[] timeMs) {
                        if (!name.startsWith("disparos-")) {
                            return;
                        }
                        // spikes inside the window; the first one is the first after the window opens
                        String nucleo = name.substring("disparos-".length());
                        int n = 0;
                        double menor = Double.POSITIVE_INFINITY;
                        for (double t : timeMs) {
                            if (window.contains(t)) {
                                n++;
                                menor = StrictMath.min(menor, t);
                            }
                        }
                        disparos.put(nucleo, n);
                        if (n > 0) {
                            primeiro.put(nucleo, menor);
                        }
                    }

                    @Override
                    public void table(String name, List<Column> columns) {
                    }
                };
            }
        });
        return new Measures(forca, disparos, primeiro);
    }

    /**
     * The measurement window of {@code scenario}: the one given with {@code --window-ms}, or from
     * the start of its first timed input to the end of the run, or the whole run.
     *
     * @throws IllegalArgumentException with the message for the user, when the window is malformed
     *                                  or falls outside the run (there would be nothing to measure)
     */
    static Window window(Scenario scenario, String option) {
        double end = scenario.durationMs();
        Window w;
        if (option != null) {
            String[] parts = option.split(":", -1);
            if (parts.length != 2 || parts[0].isBlank()) {
                throw new IllegalArgumentException("--window-ms espera INÍCIO:FIM em ms, como 2000:12000, ou INÍCIO:"
                        + " para ir até o fim; veio \"" + option + "\"");
            }
            double from;
            double to;
            try {
                from = Double.parseDouble(parts[0].trim());
                to = parts[1].isBlank() ? end : Double.parseDouble(parts[1].trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("--window-ms: \"" + option + "\" não são dois números em ms");
            }
            if (from < 0 || to <= from) {
                throw new IllegalArgumentException("--window-ms: o fim (" + trim(to) + " ms) tem de vir depois do"
                        + " início (" + trim(from) + " ms), e o início não pode ser negativo");
            }
            if (to > end) {
                throw new IllegalArgumentException("--window-ms: a janela vai até " + trim(to) + " ms, depois do fim"
                        + " da execução (" + trim(end) + " ms); aumente --duration-ms ou encurte a janela");
            }
            w = new Window(from, to, "dada em --window-ms");
        } else {
            OptionalDouble start = LegacyCommandWindows.firstStart(scenario);
            if (start.isPresent() && start.getAsDouble() > 0) {
                w = new Window(start.getAsDouble(), end,
                        "do cenário: a primeira entrada com janela começa em " + trim(start.getAsDouble()) + " ms");
            } else {
                w = new Window(0, end, start.isPresent() ? "do cenário: as entradas começam em 0 ms"
                        : "a execução inteira: o cenário não tem entrada com janela");
            }
        }
        if (w.from() >= end) {
            throw new IllegalArgumentException(("a janela de medição começa em %s ms (%s), e a execução termina em"
                    + " %s ms: não há o que medir. Aumente --duration-ms ou dê a janela em --window-ms.")
                    .formatted(trim(w.from()), w.reason(), trim(end)));
        }
        return w;
    }

    /**
     * O passo como a pessoa o escreveu, e não a expansão binária exata dele.
     *
     * <p>{@code new BigDecimal(0.05)} dá 0.05000000000000000277555756156289135105907917022705078125,
     * que é o valor binário verdadeiro e deixa o relatório ilegível.
     * {@code BigDecimal.valueOf} passa pelo {@code Double.toString} e dá "0.05".
     */
    private static String trim(double v) {
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
}
