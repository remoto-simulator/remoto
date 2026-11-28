package br.remoto.cli;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;

/**
 * Diz se o resultado de um cenário depende do passo de integração.
 *
 * <p>Por que existe: o ReMoto é um sistema híbrido — equações contínuas integradas por
 * Runge-Kutta de 4ª ordem, mais eventos discretos de limiar detectados só na fronteira do passo.
 * O erro da integração é pequeno; o da detecção de evento não é. Um disparo cujo pico cruza o
 * limiar entre duas amostras não existe, e mudar o passo muda quais cruzamentos marginais são
 * vistos. Perto do limiar, o passo decide se o neurônio dispara.
 *
 * <p>Isso não é defeito que se conserte baixando o passo: refinar rebaralha quais cruzamentos
 * aparecem, em vez de convergir. O que dá para fazer é <b>tornar a propriedade visível</b>, para
 * que ninguém publique um número sensível ao passo sem saber que ele é sensível.
 *
 * <p>O comando roda o mesmo cenário com o passo do arquivo, a metade e assim por diante, e
 * compara: força média por núcleo, contagem de disparos e instante do primeiro disparo. Devolve 0
 * quando as medidas são estáveis dentro da tolerância e 3 quando não são.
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

    Cancellation cancellation;

    @Override
    public Integer call() {
        if (refinements < 2) {
            System.err.println("--refinements tem de ser ao menos 2: sem dois passos não há o que comparar");
            return 2;
        }
        if (cancellation == null) {
            cancellation = Cancellation.onShutdown();
        }

        Scenario base = new JsonCodec().read(file, Scenario.class);
        if (durationMs != null) {
            base = base.withDuration(durationMs);
        }
        if (seed != null) {
            base = base.withSeed(seed);
        }

        SimulationEngine engine = RemotoCli.engines(threads).forScenario(base);

        System.out.printf("cenário %s, %.0f ms simulados, seed %d%n",
                base.id() == null ? file.getFileName() : base.id(), base.durationMs(), base.seed());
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
                System.err.println("cancelado");
                return 130;
            }
            System.out.printf("passo %-9s %6.1f s de parede%n", trim(passo), (System.nanoTime() - ini) / 1e9);
            passo /= 2;
        }

        return report(passos, porPasso);
    }

    // ----------------------------------------------------------------- comparação

    private Integer report(List<Double> passos, Map<Double, Measures> porPasso) {
        List<String> sensiveis = new ArrayList<>();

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
                    if (rel > tolerance) {
                        sensiveis.add("%s: força média varia %+.3g%% de %s para %s"
                                .formatted(nucleo, rel, trim(grosso), trim(fino)));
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
                    sensiveis.add("%s: contagem de disparos varia %+.3g%% de %s para %s"
                            .formatted(nucleo, relativo(da, dbq), trim(grosso), trim(fino)));
                }

                Double pa = a.primeiro.get(nucleo);
                Double pb = b.primeiro.get(nucleo);
                if (pa != null && pb != null && StrictMath.abs(pb - pa) > grosso) {
                    sensiveis.add("%s: o primeiro disparo anda %.4g ms de %s para %s, mais que um passo"
                            .formatted(nucleo, StrictMath.abs(pb - pa), trim(grosso), trim(fino)));
                }
            }
        }

        System.out.println();
        if (sensiveis.isEmpty()) {
            System.out.println("ESTÁVEL: nenhuma medida variou além da tolerância ao refinar o passo.");
            return 0;
        }
        System.out.println("SENSÍVEL AO PASSO:");
        sensiveis.forEach(s -> System.out.println("  - " + s));
        System.out.println();
        System.out.println("O resultado deste cenário depende do passo de integração. Antes de publicar,");
        System.out.println("declare o passo usado e trate como incerto o que varia com ele. Disparo que");
        System.out.println("aparece ou desaparece costuma ser cruzamento de limiar bem na fronteira do");
        System.out.println("passo, e não imprecisão da integração.");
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

    private static Measures measure(SimulationEngine engine, Scenario scenario) {
        Map<String, Double> forca = new TreeMap<>();
        Map<String, Integer> disparos = new TreeMap<>();
        Map<String, Double> primeiro = new TreeMap<>();

        engine.run(scenario, new RunContext() {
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
                        // só a força do músculo inteiro: a de cada unidade depende de quais
                        // unidades o cenário manda guardar, e não é comparável entre cenários
                        if (!name.startsWith("forca-") || name.startsWith("forca-um-")) {
                            return;
                        }
                        double soma = 0;
                        for (double v : values) {
                            soma += v;
                        }
                        forca.put(name.substring("forca-".length()),
                                values.length == 0 ? Double.NaN : soma / values.length);
                    }

                    @Override
                    public void spikes(String name, int[] units, double[] timeMs) {
                        if (!name.startsWith("disparos-")) {
                            return;
                        }
                        String nucleo = name.substring("disparos-".length());
                        disparos.put(nucleo, timeMs.length);
                        if (timeMs.length > 0) {
                            double menor = timeMs[0];
                            for (double t : timeMs) {
                                menor = StrictMath.min(menor, t);
                            }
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
