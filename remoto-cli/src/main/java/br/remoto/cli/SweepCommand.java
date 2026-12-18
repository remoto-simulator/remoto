package br.remoto.cli;

import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.Protocols;
import br.remoto.core.protocol.ScenarioParameter;
import br.remoto.core.protocol.Sweep;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.Hashing;
import br.remoto.storage.Ids;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.StorageFiles;
import br.remoto.storage.run.CsvGzResultSink;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@code remoto sweep scenario.json ...}: a batch protocol, the same scenario run for each value
 * of a parameter, with a table of the measures of each simulation (sweep.csv).
 *
 * <p>With {@code --seeds N} each value runs with N seeds, the seed of the scenario plus 0 to N - 1,
 * so that the first repetition is the run without the option; sweep.csv gets the seed of each run,
 * and {@link SweepSummary} writes the mean and the confidence interval of each measure (issue #50).
 * Without the option the files are those of before, byte for byte.
 *
 * <p>With {@code --design FILE.csv} the batch is a table with one row per simulation and one column
 * per parameter, and a column of seeds ({@link DesignFile}, issue #121): each row runs as the
 * scenario with those parameters and that seed would run alone, and sweep.csv has its parameters as
 * the file writes them, its seed, its engine and its measures. With {@code --keep-runs}, the folder
 * of each row is that of {@code remoto run}, manifest included.
 *
 * <p>With {@code --parallel P} up to P runs go at once ({@link ParallelRuns}, issue #77), each with
 * the cores divided among them unless {@code --threads} says otherwise; the files are those of the
 * runs one after another, byte for byte, since run k still goes to row k and to {@code run-k/}.
 * Without the option nothing changes.
 */
@Command(name = "sweep",
        description = {"Roda o cenário uma vez para cada valor de um parâmetro e grava as medidas de cada"
                + " simulação em sweep.csv.",
                "Protocolos prontos: --protocol hm (curva de recrutamento do reflexo H e da onda M, variando"
                        + " a intensidade do estímulo do nervo), --protocol ct (condicionamento do reflexo H,"
                        + " variando o intervalo condicionamento-teste entre o pulso de um nervo e o do outro) e"
                        + " --protocol force (variabilidade da força, variando o intervalo médio de um trato"
                        + " descendente; num trato declarado por um sinal constante, o intervalo substitui o"
                        + " sinal).",
                "Ou um lote qualquer: --param e --measure (ver abaixo).",
                "Ou um plano, com vários parâmetros por simulação: --design e --measure, uma linha do plano por"
                        + " simulação.",
                "Uma simulação é uma amostra: num cenário com entrada aleatória (tratos, aferentes, ruído),"
                        + " outra semente dá outro número. Com --seeds N cada valor roda com N sementes, e"
                        + " sweep-summary.csv traz a média, o desvio-padrão, o erro-padrão e o intervalo de"
                        + " confiança de 95%% de cada medida."},
        sortOptions = false)
final class SweepCommand implements Callable<Integer> {

    @Parameters(index = "0", description = "arquivo JSON do cenário")
    Path scenarioFile;

    @Option(names = "--protocol", description = "hm, ct ou force")
    String protocol;

    @Option(names = "--param", description = "o parâmetro que varia: TABELA:CHAVE=VALOR[,CHAVE=VALOR]:COLUNA"
            + " (ex.: NERVE:CD_NERVE=PTN:PEAK), settings.caminho (ex.: settings.nerveStimulus.PTN.pulseWidth),"
            + " seed ou durationMs")
    String param;

    @Option(names = "--measure", description = "uma medida de cada simulação: [nome=]função(saída[,de,até]),"
            + " com a janela em ms; funções p2p, max, min, mean, sd, cv (séries), latency e duration (latência"
            + " e duração de uma resposta evocada na janela, em ms), amp e area (da linha de base ao pico da"
            + " primeira fase da resposta e a área dessa fase, na unidade da série e nela vezes ms; para as"
            + " quatro, o quarto argumento é o instante do estímulo, e sem ele o estímulo é o começo da janela),"
            + " count, units (disparos) e,"
            + " unidade por unidade, rate (taxa média de disparo, Hz), isicv (CV dos intervalos entre disparos)"
            + " e cv2 (CV2 dos intervalos): o nome sozinho é a mediana entre as unidades; com _mean e _sd, a"
            + " média e o desvio-padrão entre elas; com _coverage, a cobertura geométrica (%%) de uma"
            + " distribuição de referência (--reference). Estas três aceitam um quarto argumento, o maior"
            + " intervalo que conta, em ms (acima dele é pausa); só entra a unidade com três intervalos ou"
            + " mais. coh(disparos,de,até,baixa,alta[,unidades]) é a coerência entre os trens cumulativos de"
            + " dois grupos de unidades sorteados 100 vezes (janelas de 1 s, Hann), sua média de baixa a alta"
            + " Hz, com unidades em cada grupo (sem o número, metade das ativas); com duas saídas unidas por"
            + " ':', um grupo de cada; coh_kept só com as unidades que uma decomposição guardaria (4 a 35"
            + " disparos/s, CV abaixo de 0,4). Ex.: M=p2p(emg-SOL,7,25), cv2(disparos-SOL,2000,5000,300),"
            + " coh(disparos-TA,2000,32000,1,5,12). Pode repetir.")
    List<String> measures = new ArrayList<>();

    @Option(names = "--reference", paramLabel = "GRANDEZA=ARQUIVO[:COLUNA]",
            description = "a distribuição de referência das medidas _coverage: os valores de rate, isicv ou"
                    + " cv2 de unidades registradas, um por linha de uma coluna de um CSV (a coluna pelo nome"
                    + " do cabeçalho ou pelo número, a partir de 1; sem ela, a única ou a que tem o nome da"
                    + " grandeza). No lugar da grandeza pode ir o nome de uma medida. Ex.:"
                    + " --reference rate=registros.csv:taxa. Pode repetir.")
    List<String> references = new ArrayList<>();

    @Option(names = "--values", split = ",", description = "os valores do parâmetro, separados por vírgula")
    List<Double> values;

    @Option(names = "--range", description = "os valores de DE a ATÉ de PASSO em PASSO: DE:ATÉ:PASSO (ex.: 5:40:1)")
    String range;

    @Option(names = "--design", paramLabel = "ARQUIVO.csv",
            description = "um plano: um CSV com uma linha por simulação e uma coluna por parâmetro, com o endereço"
                    + " de --param no cabeçalho (entre aspas quando tem vírgulas), e a coluna seed, opcional, com a"
                    + " semente de cada linha. Cada linha roda como o cenário com esses parâmetros e essa semente"
                    + " rodaria sozinho; sweep.csv traz os parâmetros como o plano os escreve, a seed, o motor"
                    + " (engineVersion) e as medidas, na ordem do plano, e com --keep-runs a run-k/ de cada linha tem"
                    + " o manifest.json e o config.json, como a pasta do run. O separador decimal é o ponto. Não"
                    + " combina com --protocol, --param,"
                    + " --values, --range nem --seeds; sem a coluna seed, toda linha usa a seed do cenário (ou a de"
                    + " --seed).")
    Path design;

    @Option(names = "--nerve", defaultValue = "PTN",
            description = "hm e ct: o nervo estimulado, que em ct é o do pulso teste (padrão: ${DEFAULT-VALUE})")
    String nerve;

    @Option(names = "--cond-nerve", defaultValue = "CPN",
            description = "ct: o nervo do pulso condicionante (padrão: ${DEFAULT-VALUE})")
    String condNerve;

    @Option(names = "--cond-peak", description = "ct: a intensidade do pulso condicionante (mA);"
            + " sem ela, a do cenário")
    Double condPeak;

    @Option(names = "--muscle", defaultValue = "SOL", description = "hm, ct e force: o músculo medido (padrão: ${DEFAULT-VALUE})")
    String muscle;

    @Option(names = "--m-window", description = "hm e ct: janela da onda M, em ms depois do início do estímulo: DE:ATÉ"
            + " (padrão: 2:20)")
    String mWindow;

    @Option(names = "--h-window", description = "hm e ct: janela do reflexo H: DE:ATÉ (padrão: 20:50)")
    String hWindow;

    @Option(names = "--tract", defaultValue = "CM_ext", description = "force: o trato descendente (padrão: ${DEFAULT-VALUE})")
    String tract;

    @Option(names = "--from", description = "force: início da janela das medidas (ms; padrão: metade da simulação)")
    Double from;

    @Option(names = "--to", description = "force: fim da janela (ms; padrão: fim da simulação)")
    Double to;

    @Option(names = {"-o", "--out"}, description = "diretório de saída (padrão: ./varredura)")
    Path out = Path.of("varredura");

    @Option(names = "--keep-runs", description = "grava também os resultados de cada simulação (run-1/, run-2/...)")
    boolean keepRuns;

    @Option(names = "--seed", description = "sobrescreve a seed do cenário")
    Long seed;

    @Option(names = "--seeds", paramLabel = "N",
            description = "repete cada valor com N sementes: a repetição i, de 0 a N-1, usa a seed do cenário (ou a"
                    + " de --seed) mais i, e a repetição 0 é a simulação sem --seeds. sweep.csv ganha a coluna"
                    + " seed, com uma linha por simulação, e sweep-summary.csv traz, por valor e por medida, n,"
                    + " a média, o desvio-padrão (com n-1), o erro-padrão e o intervalo de confiança de 95%% da"
                    + " média (t de Student). Cada valor é uma amostra independente: a mesma semente não emparelha"
                    + " dois valores, porque o valor pode mudar quantos sorteios a simulação faz. Não combina com"
                    + " --param seed.")
    Integer seeds;

    @Option(names = "--duration-ms", description = "sobrescreve a duração simulada (ms)")
    Double durationMs;

    @Option(names = "--threads", description = "threads do motor original em cada simulação (padrão: núcleos da"
            + " CPU; com --parallel, os núcleos divididos entre as simulações)")
    Integer threads;

    @Option(names = "--parallel", paramLabel = "P",
            description = "roda até P simulações do lote ao mesmo tempo (padrão: 1, uma depois da outra). Sem"
                    + " --threads, cada uma usa os núcleos da CPU divididos por P (ou pelo número de simulações do"
                    + " lote, se for menor), pelo menos 1. sweep.csv, sweep-summary.csv e run-k/ saem na ordem do"
                    + " lote e iguais, byte a byte, aos da execução em sequência, qualquer que seja a ordem em que as"
                    + " simulações terminem; a linha [k/total] sai quando cada uma começa, e Ctrl+C para todas. Cada"
                    + " simulação em andamento ocupa a sua memória e o seu arquivo temporário das séries, então P"
                    + " delas pedem cerca de P vezes o heap e o disco de uma; enquanto mais de uma roda, o vigia de"
                    + " memória só as para quando a memória em uso passa do limite, sem projetar o crescimento de"
                    + " cada uma.")
    Integer parallel;

    /** The Ctrl+C of the batch; visible so that a test can cancel it. */
    Cancellation cancellation;

    /** The memory guard; visible so that a test can give it a heap of its own. */
    MemoryLimit memory;

    @Override
    public Integer call() throws Exception {
        JsonCodec json = new JsonCodec();
        Scenario scenario = RemotoCli.readScenario(scenarioFile);
        if (scenario == null) {
            return 2;
        }
        double fileDurationMs = scenario.durationMs();
        if (seed != null) {
            scenario = scenario.withSeed(seed);
        }
        if (durationMs != null) {
            scenario = scenario.withDuration(durationMs);
        }
        List<String> errors = ScenarioValidator.validate(scenario);
        if (!errors.isEmpty()) {
            errors.forEach(e -> System.err.println("erro: " + e));
            return 2;
        }
        if (parallel != null && parallel < 1) {
            System.err.println("erro: --parallel é quantas simulações rodar ao mesmo tempo, 1 ou mais: " + parallel);
            return 2;
        }
        if (design != null) {
            return runDesign(json, scenario, fileDurationMs);
        }

        Scenario base;
        Sweep sweep;
        try {
            List<Double> list = values();
            if (protocol != null && !references.isEmpty()) {
                throw new IllegalArgumentException("--reference é das medidas _coverage de --measure; o protocolo "
                        + protocol + " tem as suas medidas e não a usaria");
            }
            if ("hm".equals(protocol)) {
                Protocols.Prepared p = Protocols.hmCurve(scenario, nerve, muscle, list, window(mWindow), window(hWindow));
                base = durationMs != null ? p.scenario().withDuration(durationMs) : p.scenario();
                sweep = p.sweep();
            } else if ("ct".equals(protocol)) {
                Protocols.Prepared p = Protocols.conditioningTest(scenario, nerve, condNerve, muscle, condPeak, list,
                        window(mWindow), window(hWindow));
                base = durationMs != null ? p.scenario().withDuration(durationMs) : p.scenario();
                sweep = p.sweep();
            } else if ("force".equals(protocol)) {
                Protocols.Prepared p = Protocols.forceVariability(scenario, tract, muscle, list, from, to);
                base = p.scenario();
                sweep = p.sweep();
            } else if (protocol != null) {
                throw new IllegalArgumentException("protocolo desconhecido: " + protocol + " (há hm, ct e force)");
            } else {
                if (param == null || measures.isEmpty()) {
                    throw new IllegalArgumentException("sem --protocol, dê --param e pelo menos uma --measure");
                }
                base = scenario;
                sweep = new Sweep(ScenarioParameter.parse(param), list, measures());
            }
            // checks the parameter before running
            sweep.parameter().apply(base, list.get(0));
            checkSeeds(sweep, base);
        } catch (IllegalArgumentException e) {
            System.err.println("erro: " + e.getMessage());
            return 2;
        }

        if (protocol == null) {
            inactiveNerve(param, base).ifPresent(System.err::println);
        }
        if (durationMs != null) {
            DurationCheck.warn(base, fileDurationMs);
        }

        Files.createDirectories(out);

        int repetitions = seeds == null ? 1 : seeds;
        // value by value, and each value with its seeds in a row: run k of the batch (run-k/ of
        // --keep-runs) is row k of sweep.csv, whichever order the runs end in
        List<Double> runValues = new ArrayList<>();
        List<Scenario> runSeeded = new ArrayList<>();
        for (double value : sweep.values()) {
            for (int r = 0; r < repetitions; r++) {
                runValues.add(value);
                // repetition 0 is the scenario as it is: the run without --seeds
                runSeeded.add(r == 0 ? base : base.withSeed(base.seed() + r));
            }
        }
        int total = runValues.size();
        int atOnce = atOnce(total);
        SimulationEngine engine = engine(base, atOnce);
        Cancellation cancellation = this.cancellation != null ? this.cancellation : Cancellation.onShutdown();
        MemoryLimit memory = this.memory != null ? this.memory : MemoryLimit.ofJvm();
        AtomicBoolean stop = new AtomicBoolean();
        List<Sweep.Row> rows;
        List<Long> rowSeeds = runSeeded.stream().map(Scenario::seed).toList();
        try {
            rows = ParallelRuns.run(total, atOnce, index -> {
                double value = runValues.get(index);
                Scenario run = sweep.parameter().apply(runSeeded.get(index), value);
                MemoryLimit.Run watch = memory.start();
                try {
                    if (seeds == null) {
                        System.err.printf("[%d/%d] %s = %s%n", index + 1, total, sweep.parameter().spec(), value);
                    } else {
                        System.err.printf("[%d/%d] %s = %s, seed = %d%n", index + 1, total,
                                sweep.parameter().spec(), value, runSeeded.get(index).seed());
                    }
                    ResultSink extra = keepRuns ? keep(json, index, run) : null;
                    return new Sweep.Row(value, Sweep.measure(run, engine, sweep.measures(), extra, index,
                            listener(watch, cancellation, memory, stop)));
                } finally {
                    memory.finish(watch);
                }
            }, stop);
        } catch (SimulationCancelledException cancelled) {
            if (memory.exceeded()) {
                System.err.println(memory.message());
                return MemoryLimit.EXIT_CODE;
            }
            System.err.println("varredura cancelada");
            return 130;
        } catch (OutOfMemoryError e) {
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } finally {
            cancellation.close();
        }

        StringBuilder csv = new StringBuilder();
        if (seeds == null) {
            sweep.writeCsv(rows, csv);
        } else {
            SweepSummary.writeRuns(sweep, rows, rowSeeds, csv);
        }
        StorageFiles.writeAtomically(out.resolve("sweep.csv"), csv.toString().getBytes(StandardCharsets.UTF_8));
        System.out.print(csv);
        System.err.println(out.resolve("sweep.csv").toAbsolutePath());
        if (seeds != null) {
            StringBuilder summary = new StringBuilder();
            SweepSummary.writeSummary(sweep, rows, repetitions, summary);
            Path file = out.resolve(SweepSummary.FILE);
            StorageFiles.writeAtomically(file, summary.toString().getBytes(StandardCharsets.UTF_8));
            System.err.println(file.toAbsolutePath());
        }
        return 0;
    }

    /**
     * The batch of {@code --design}: each row of the file is one simulation, the scenario with the
     * parameters and the seed of the row, run and measured as {@link Sweep#run} runs and measures
     * each value. Every row is checked before the first one runs, so that a mistake in row 900 does
     * not stop a batch hours after it started.
     */
    private int runDesign(JsonCodec json, Scenario base, double fileDurationMs) throws IOException {
        DesignFile plan;
        List<Measure> list;
        try {
            if (protocol != null || param != null || values != null || range != null || seeds != null) {
                throw new IllegalArgumentException("--design já diz o que muda em cada simulação e não combina com"
                        + " --protocol, --param, --values, --range nem --seeds. Para repetir uma linha com outras"
                        + " sementes, ponha no plano uma linha para cada semente, com a coluna seed.");
            }
            if (measures.isEmpty()) {
                throw new IllegalArgumentException("com --design, dê pelo menos uma --measure");
            }
            plan = DesignFile.read(design);
            if (seed != null && plan.seeded()) {
                throw new IllegalArgumentException("--seed e a coluna seed do plano não combinam: a coluna já dá a"
                        + " semente de cada linha");
            }
            if (durationMs != null && plan.names().contains("durationMs")) {
                throw new IllegalArgumentException("--duration-ms e a coluna durationMs do plano não combinam: a"
                        + " coluna já dá a duração de cada linha");
            }
            list = measures();
            for (Measure m : list) {
                if (plan.names().contains(m.name()) || m.name().equals(DesignFile.SEED)
                        || m.name().equals(DesignFile.ENGINE)) {
                    throw new IllegalArgumentException("a medida " + m.name() + " tem o nome de uma coluna que o"
                            + " sweep.csv do plano já tem (os parâmetros, " + DesignFile.SEED + " e "
                            + DesignFile.ENGINE + "); dê a ela outro nome");
                }
            }
            for (DesignFile.Row row : plan.rows()) {
                Scenario scenario;
                try {
                    scenario = plan.scenario(base, row);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("plano " + design + ", linha " + row.line() + ": "
                            + e.getMessage());
                }
                List<String> wrong = new ArrayList<>(ScenarioValidator.validate(scenario));
                if (wrong.isEmpty() && Scenario.ENGINE_LEGACY.equals(scenario.engineOrDefault())) {
                    // what the engine checks only when it loads the scenario, such as the points of
                    // a series in the settings, is found here, before the first row runs
                    try {
                        LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
                    } catch (RuntimeException e) {
                        wrong.add(e.getMessage() != null ? e.getMessage() : e.toString());
                    }
                }
                if (!wrong.isEmpty()) {
                    throw new IllegalArgumentException("plano " + design + ", linha " + row.line() + ": "
                            + String.join("; ", wrong));
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("erro: " + e.getMessage());
            return 2;
        }

        for (String name : plan.names()) {
            inactiveNerve(name, base).ifPresent(System.err::println);
        }
        if (durationMs != null) {
            DurationCheck.warn(base, fileDurationMs);
        }

        Files.createDirectories(out);
        int total = plan.rows().size();
        int atOnce = atOnce(total);
        SimulationEngine engine = engine(base, atOnce);
        Cancellation cancellation = this.cancellation != null ? this.cancellation : Cancellation.onShutdown();
        MemoryLimit memory = this.memory != null ? this.memory : MemoryLimit.ofJvm();
        AtomicBoolean stop = new AtomicBoolean();
        List<double[]> results;
        List<Long> rowSeeds = new ArrayList<>();
        for (DesignFile.Row row : plan.rows()) {
            rowSeeds.add(plan.scenario(base, row).seed());
        }
        try {
            results = ParallelRuns.run(total, atOnce, index -> {
                DesignFile.Row row = plan.rows().get(index);
                Scenario scenario = plan.scenario(base, row);
                MemoryLimit.Run watch = memory.start();
                Kept kept = null;
                try {
                    StringBuilder line = new StringBuilder();
                    for (int c = 0; c < plan.names().size(); c++) {
                        line.append(plan.names().get(c)).append(" = ").append(row.cells().get(c)).append(", ");
                    }
                    System.err.printf("[%d/%d] %sseed = %d%n", index + 1, total, line, scenario.seed());
                    kept = keepRuns ? keepRow(json, index, scenario, engine) : null;
                    double[] measured = Sweep.measure(scenario, engine, list, kept == null ? null : kept.sink(), index,
                            listener(watch, cancellation, memory, stop));
                    if (kept != null) {
                        kept.finish(json, RunStatus.DONE, null);
                    }
                    return measured;
                } catch (SimulationCancelledException cancelled) {
                    // the row that stopped keeps the manifest that remoto run would write; with rows
                    // side by side, the one the guard stopped fails, and the others were cancelled
                    if (kept != null) {
                        if (watch.exceeded()) {
                            kept.finish(json, RunStatus.FAILED, watch.manifestError());
                        } else {
                            kept.finish(json, RunStatus.CANCELED, "cancelada");
                        }
                    }
                    throw cancelled;
                } catch (OutOfMemoryError e) {
                    if (kept != null) {
                        kept.finish(json, RunStatus.FAILED, "memory: ran out of memory");
                    }
                    throw e;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                } finally {
                    memory.finish(watch);
                }
            }, stop);
        } catch (SimulationCancelledException cancelled) {
            if (memory.exceeded()) {
                System.err.println(memory.message());
                return MemoryLimit.EXIT_CODE;
            }
            System.err.println("varredura cancelada");
            return 130;
        } catch (OutOfMemoryError e) {
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } finally {
            cancellation.close();
        }

        StringBuilder csv = new StringBuilder();
        for (String name : plan.names()) {
            csv.append(SweepSummary.csv(name)).append(',');
        }
        csv.append(DesignFile.SEED).append(',').append(DesignFile.ENGINE);
        for (Measure m : list) {
            csv.append(',').append(SweepSummary.csv(m.name()));
        }
        csv.append('\n');
        for (int r = 0; r < results.size(); r++) {
            for (String cell : plan.rows().get(r).cells()) {
                csv.append(cell).append(',');
            }
            csv.append(rowSeeds.get(r)).append(',').append(SweepSummary.csv(engine.version()));
            for (double v : results.get(r)) {
                csv.append(',').append(SweepSummary.number(v));
            }
            csv.append('\n');
        }
        StorageFiles.writeAtomically(out.resolve("sweep.csv"), csv.toString().getBytes(StandardCharsets.UTF_8));
        System.out.print(csv);
        System.err.println(out.resolve("sweep.csv").toAbsolutePath());
        return 0;
    }

    /**
     * Refuses a {@code --seeds} that cannot run as the help says, before anything runs: fewer than
     * one seed, seeds that are already the parameter, or a last seed past the largest long.
     */
    private void checkSeeds(Sweep sweep, Scenario base) {
        if (seeds == null) {
            return;
        }
        if (seeds < 1) {
            throw new IllegalArgumentException("--seeds é quantas sementes rodar em cada valor, 1 ou mais: " + seeds);
        }
        if (sweep.parameter().spec().equals("seed")) {
            throw new IllegalArgumentException("--seeds e --param seed não combinam: com --param seed os valores já"
                    + " são as sementes. Para repetir cada valor de outro parâmetro com várias sementes, use --seeds;"
                    + " para rodar sementes escolhidas, --param seed --values.");
        }
        if (base.seed() > Long.MAX_VALUE - (seeds - 1)) {
            throw new IllegalArgumentException("com --seeds " + seeds + ", a última semente passaria do maior"
                    + " inteiro a partir da seed " + base.seed() + "; use --seed com um número menor");
        }
    }

    /** How many runs go at once: {@code --parallel}, but never more than the batch has. */
    private int atOnce(int total) {
        return parallel == null ? 1 : Math.max(1, Math.min(parallel, total));
    }

    /**
     * The engine of the batch, with the threads of each run: {@code --threads} if given, otherwise
     * the cores of the CPU divided among the runs that go at once (issue #77). The results do not
     * depend on the threads ({@code ParallelUpdateTest}), only the wait does.
     */
    private SimulationEngine engine(Scenario base, int atOnce) {
        Integer each = threads;
        if (each == null && atOnce > 1) {
            each = Math.max(1, Runtime.getRuntime().availableProcessors() / atOnce);
        }
        if (atOnce > 1) {
            System.err.printf("até %d simulações ao mesmo tempo, com %d threads cada%n", atOnce, each);
        }
        return RemotoCli.engines(each).forScenario(base);
    }

    /**
     * What a run of the batch tells and asks: its progress to its own memory watch, and whether to
     * stop, which it must when the batch is cancelled, when the heap is short for any run, or when
     * another run of the batch failed.
     */
    private static Sweep.Listener listener(MemoryLimit.Run watch, Cancellation cancellation, MemoryLimit memory,
                                           AtomicBoolean stop) {
        return new Sweep.Listener() {
            @Override
            public void progress(int i, double fraction) {
                watch.progress(fraction);
            }

            @Override
            public boolean cancelled() {
                return cancellation.cancelled() || memory.exceeded() || stop.get();
            }
        };
    }

    /** The folder of run {@code index} of the batch, for {@code --keep-runs}: its scenario and its results. */
    private ResultSink keep(JsonCodec json, int index, Scenario scenario) {
        Path dir = out.resolve("run-" + (index + 1));
        try {
            Files.createDirectories(dir.resolve("results"));
            StorageFiles.writeAtomically(dir.resolve("config.json"), json.toBytes(scenario));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new CsvGzResultSink(dir.resolve("results"));
    }

    /**
     * Row {@code index} of a design kept with {@code --keep-runs}: the folder {@code run-k/} with what
     * {@code remoto run} writes, the scenario of the row as {@code config.json}, its results and, when
     * the row ends, its manifest, whose {@code scenarioSha256} is the SHA-256 of that {@code config.json}.
     * Each kept row is thus a run like any other, which the index of a study can check.
     */
    private record Kept(Path dir, RunManifest manifest, ResultSink sink) {

        void finish(JsonCodec json, RunStatus status, String error) {
            json.writeAtomically(dir.resolve("manifest.json"), manifest.finished(status, Instant.now(), error));
        }
    }

    private Kept keepRow(JsonCodec json, int index, Scenario scenario, SimulationEngine engine) throws IOException {
        Path dir = out.resolve("run-" + (index + 1));
        Files.createDirectories(dir.resolve("results"));
        byte[] config = json.toBytes(scenario);
        StorageFiles.writeAtomically(dir.resolve("config.json"), config);
        Instant now = Instant.now();
        // with the seed of the subject, as remoto run writes it (issue #123): a design may go through subjects
        RunManifest manifest = new RunManifest(Ids.newId(), "cli", scenario.id(), scenario.name(),
                Hashing.sha256Hex(config), scenario.seed(), engine.version(), RunStatus.RUNNING, now, now, null,
                null, false, null, null, br.remoto.core.engine.legacy.LegacySettings.subjectSeedOf(scenario));
        return new Kept(dir, manifest, new CsvGzResultSink(dir.resolve("results")));
    }

    /** The measures of the batch, each coverage with the reference given for it. */
    private List<Measure> measures() {
        Map<String, ReferenceFile> files = new LinkedHashMap<>();
        for (String reference : references) {
            int equals = reference.indexOf('=');
            if (equals <= 0 || equals == reference.length() - 1) {
                throw new IllegalArgumentException("--reference é GRANDEZA=ARQUIVO[:COLUNA], por exemplo"
                        + " rate=registros.csv:taxa (grandezas: rate, isicv, cv2): " + reference);
            }
            String key = reference.substring(0, equals).trim();
            String quantity = key.toLowerCase(Locale.ROOT);
            if (files.put(key, ReferenceFile.read(reference.substring(equals + 1), quantity)) != null) {
                throw new IllegalArgumentException("--reference dada duas vezes para " + key);
            }
        }
        Set<String> used = new HashSet<>();
        List<Measure> result = new ArrayList<>();
        for (String text : measures) {
            Measure m = Measure.parse(text);
            if (m.needsReference()) {
                String function = m.function().text();
                String quantity = function.substring(0, function.length() - "_coverage".length());
                // the reference of this very measure first, then the one of its quantity
                String key = files.containsKey(m.name()) ? m.name() : quantity;
                ReferenceFile file = files.get(key);
                if (file == null) {
                    throw new IllegalArgumentException("a medida " + m.name() + " precisa de uma distribuição de"
                            + " referência: --reference " + quantity + "=ARQUIVO[:COLUNA]");
                }
                used.add(key);
                m = m.withReference(file.values());
            }
            result.add(m);
        }
        for (Map.Entry<String, ReferenceFile> e : files.entrySet()) {
            if (!used.contains(e.getKey())) {
                throw new IllegalArgumentException("--reference " + e.getKey() + " não serve a nenhuma medida: as"
                        + " grandezas são rate, isicv e cv2, das medidas rate_coverage, isicv_coverage e"
                        + " cv2_coverage");
            }
            System.err.printf("referência de %s: %s, coluna %s, %d valores%n", e.getKey(), e.getValue().file(),
                    e.getValue().column(), e.getValue().values().length);
        }
        return result;
    }

    private List<Double> values() {
        if (values != null && range != null) {
            throw new IllegalArgumentException("use --values ou --range, não os dois");
        }
        if (values != null && !values.isEmpty()) {
            return values;
        }
        if (range != null) {
            String[] f = range.split(":");
            if (f.length != 3) {
                throw new IllegalArgumentException("--range é DE:ATÉ:PASSO, por exemplo 5:40:1");
            }
            return Sweep.range(Double.parseDouble(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]));
        }
        throw new IllegalArgumentException("dê os valores do parâmetro com --values ou --range");
    }

    private static double[] window(String text) {
        if (text == null) {
            return null;
        }
        String[] f = text.split(":");
        if (f.length != 2) {
            throw new IllegalArgumentException("janela inválida: " + text + " (use DE:ATÉ, em ms)");
        }
        return new double[] {Double.parseDouble(f[0]), Double.parseDouble(f[1])};
    }

    /**
     * The warning for a {@code --param} on a column of a nerve that is off in the scenario: the
     * value changes, the nerve sends no pulse whatever it is, and every row of the table comes out
     * the same (issue #60: the example of the guide swept the intensity of the PTN of remoto-17,
     * where it is off, over 36 runs of 5 s). Only the first nerve that matches the keys is looked
     * at, as {@link ScenarioParameter#read} does.
     */
    static Optional<String> inactiveNerve(String param, Scenario scenario) {
        String[] parts = param == null ? new String[0] : param.trim().split(":");
        if (parts.length != 3 || !parts[0].trim().equals("NERVE") || parts[2].trim().equals("ACTIVE")) {
            return Optional.empty();
        }
        Object active;
        try {
            active = ScenarioParameter.parse(parts[0] + ":" + parts[1] + ":ACTIVE").read(scenario);
        } catch (RuntimeException e) {
            return Optional.empty(); // the parameter itself was checked before
        }
        boolean off = active instanceof Number n ? n.doubleValue() == 0 : Boolean.FALSE.equals(active);
        if (!off) {
            return Optional.empty();
        }
        return Optional.of("aviso: o nervo de " + param.trim() + " está desligado (ACTIVE=0) no cenário, e --param"
                + " só muda o valor: todas as linhas vão sair iguais. Ligue o nervo no cenário ("
                + parts[0] + ":" + parts[1] + ":ACTIVE) ou use --protocol hm ou ct, que o ligam.");
    }
}
