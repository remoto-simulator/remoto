package br.remoto.core.protocol;

import br.remoto.core.model.neuron.MotoneuronMembraneModel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

/**
 * As medidas eletrofisiológicas de um motoneurônio isolado, sem rede em volta: resistência de
 * entrada, constante de tempo de membrana, reobase, curva f–I e a AHP. São as grandezas com que
 * um modelo de motoneurônio é caracterizado na literatura, e é por elas que duas implementações
 * do mesmo modelo se comparam.
 *
 * <p>Funciona com qualquer membrana de motoneurônio, de pulso ou de cinética contínua, porque
 * fala pela interface: a mesma régua serve para as duas, que é o ponto.
 *
 * <p><b>Unidades.</b> Correntes em nA, potenciais em mV a partir do repouso, tempos em ms. Daí a
 * resistência sair em MΩ e as frequências em disparos por segundo.
 *
 * <p><b>O protocolo não está fixado aqui.</b> Cada medida recebe os seus parâmetros, e os valores
 * padrão são só um ponto de partida razoável. A comparação entre implementações depende de os
 * dois lados usarem os mesmos, e é isso que o protocolo acordado define.
 */
public final class MotoneuronCharacterization {

    /** Corrente de teste subliminar para a resistência de entrada e a constante de tempo (nA). */
    public static final double PROBE_CURRENT = 0.5;
    /** Tempo de acomodação antes de ler um estado estacionário (ms). */
    public static final double SETTLE_MS = 500;
    /** Duração padrão de um degrau de corrente na curva f–I (ms). */
    public static final double STEP_MS = 1000;
    /** Trecho inicial do degrau descartado antes de contar disparos (ms). */
    public static final double TRANSIENT_MS = 200;
    /**
     * Início da janela em que a constante de tempo é ajustada, contado do degrau (ms): tarde o
     * bastante para que a carga rápida do soma já tenha se apagado.
     */
    public static final double TAU_FIT_FROM_MS = 20;
    /** Fim dessa janela (ms). Precisa ficar muito antes de {@link #SETTLE_MS}. */
    public static final double TAU_FIT_TO_MS = 80;

    private final Supplier<MotoneuronMembraneModel> membranes;
    private final double stepMs;

    /**
     * @param membranes fábrica de membranas já configuradas: cada medida começa com uma nova,
     *                  porque medir muda o estado
     * @param stepMs    o passo de integração, o mesmo que a simulação usa
     */
    public MotoneuronCharacterization(Supplier<MotoneuronMembraneModel> membranes, double stepMs) {
        this.membranes = membranes;
        this.stepMs = stepMs;
    }

    /** Um ponto da curva f–I. */
    public record Point(double currentNa, double rateHz) {
    }

    /**
     * O conjunto das medidas de um motoneurônio. {@code timeConstantMs} é a componente lenta,
     * a de {@link #timeConstant()}.
     */
    public record Result(double inputResistanceMOhm, double timeConstantMs, double rheobaseNa,
                         double ahpAmplitudeMv, double ahpDurationMs, List<Point> fiCurve) {
    }

    /**
     * Resistência de entrada: a razão entre o deslocamento do potencial do soma no estado
     * estacionário e a corrente que o produziu, com a corrente abaixo do limiar.
     */
    public double inputResistance() {
        double v = steadyVoltage(PROBE_CURRENT);
        return v / PROBE_CURRENT;
    }

    /**
     * Constante de tempo da membrana, a que a eletrofisiologia mede: a componente mais lenta do
     * transiente de carga sob um degrau de corrente subliminar, o τ0 de Rall que Zengel et al.
     * (1985) tabelam e que a Tabela 5 de Cisi e Kohn (2008) reproduz. É o inverso da inclinação de
     * ln(V∞ − V) contra o tempo, ajustada por mínimos quadrados entre {@link #TAU_FIT_FROM_MS} e
     * {@link #TAU_FIT_TO_MS} depois do degrau, quando as componentes rápidas já se apagaram.
     *
     * <p>Num compartimento só, é o mesmo que {@link #chargingTime63()}. Com soma e dendrito
     * acoplados, não: o motoneurônio do ReMoto tem o soma de resistência específica baixa (o
     * modelo <i>step</i> de Fleshman, Segev e Burke, 1988), que carrega primeiro e depressa, e o
     * tempo até 63% sai de 3 a 20 vezes abaixo da constante de tempo. Medidas por simulação no
     * sóleo do cenário 17: a componente lenta dá 10,6–11,5 ms nas S, 8,1–9,5 nas FR e 6,1–6,5 nas
     * FF (a Tabela 5 dá 10,4, 8,0 e 5,9), e os 63% dão 0,3 a 3,3 ms.
     *
     * @return em ms, ou NaN se o transiente não decai na janela
     */
    public double timeConstant() {
        return timeConstant(TAU_FIT_FROM_MS, TAU_FIT_TO_MS);
    }

    /**
     * A constante de tempo com a janela de ajuste dada, em ms contados do degrau. A janela tem de
     * começar depois das componentes rápidas e terminar antes de o transiente se perder no erro
     * numérico; o estado estacionário é lido em {@link #SETTLE_MS}, que precisa ser muitas
     * constantes de tempo.
     */
    public double timeConstant(double fitFromMs, double fitToMs) {
        double vInf = steadyVoltage(PROBE_CURRENT);
        MotoneuronMembraneModel m = fresh();
        m.setInjection(t -> PROBE_CURRENT, null);
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i * stepMs <= fitToMs; i++) {
            double t = i * stepMs;
            m.stepDendrite(t);
            m.stepSoma(t);
            double gap = vInf - m.vs();
            if (t >= fitFromMs && gap > Math.abs(vInf) * 1e-9) {
                points.add(new double[] {t, StrictMath.log(gap)});
            }
        }
        if (points.size() < 3) {
            return Double.NaN;
        }
        // mínimos quadrados em torno das médias, sem a forma que se cancela
        double mt = points.stream().mapToDouble(p -> p[0]).average().orElseThrow();
        double my = points.stream().mapToDouble(p -> p[1]).average().orElseThrow();
        double stt = 0;
        double sty = 0;
        for (double[] p : points) {
            stt += (p[0] - mt) * (p[0] - mt);
            sty += (p[0] - mt) * (p[1] - my);
        }
        double slope = sty / stt;
        return slope < 0 ? -1 / slope : Double.NaN;
    }

    /**
     * O tempo que o soma leva para percorrer 63,2% do caminho até o estado estacionário, sob um
     * degrau de corrente subliminar. É a constante de tempo só numa membrana de um compartimento;
     * com o dendrito acoplado, mede a carga rápida do soma. Ver {@link #timeConstant()}.
     */
    public double chargingTime63() {
        double target = steadyVoltage(PROBE_CURRENT) * (1 - 1 / Math.E);
        MotoneuronMembraneModel m = fresh();
        m.setInjection(t -> PROBE_CURRENT, null);
        for (int i = 0; i * stepMs <= SETTLE_MS; i++) {
            double t = i * stepMs;
            m.stepDendrite(t);
            m.stepSoma(t);
            if (m.vs() >= target) {
                return t;
            }
        }
        return Double.NaN;
    }

    /**
     * Reobase: a menor corrente sustentada que ainda produz disparo, por bisseção. {@code maxNa}
     * limita a busca; sem disparo até lá, devolve NaN.
     */
    public double rheobase(double maxNa, double toleranceNa) {
        if (countSpikes(maxNa, STEP_MS) == 0) {
            return Double.NaN;
        }
        double low = 0;
        double high = maxNa;
        while (high - low > toleranceNa) {
            double mid = (low + high) / 2;
            if (countSpikes(mid, STEP_MS) > 0) {
                high = mid;
            } else {
                low = mid;
            }
        }
        return high;
    }

    /**
     * Frequência de disparo estacionária sob um degrau de corrente, descartando o transiente
     * inicial. Zero quando não há dois disparos no trecho medido.
     */
    public double firingRate(double currentNa) {
        List<Double> spikes = spikeTimes(currentNa, STEP_MS);
        List<Double> steady = spikes.stream().filter(t -> t >= TRANSIENT_MS).toList();
        if (steady.size() < 2) {
            return 0;
        }
        double span = steady.get(steady.size() - 1) - steady.get(0);
        return span <= 0 ? 0 : 1000.0 * (steady.size() - 1) / span;
    }

    /** A curva f–I: a frequência estacionária em cada corrente da lista. */
    public List<Point> fiCurve(double fromNa, double toNa, double byNa) {
        List<Point> points = new ArrayList<>();
        for (double i = fromNa; i <= toNa + 1e-9; i += byNa) {
            points.add(new Point(i, firingRate(i)));
        }
        return points;
    }

    /**
     * A AHP de um disparo isolado, provocado por um pulso curto de corrente: a amplitude é o
     * quanto o soma passa abaixo do repouso depois do disparo, e a duração é o tempo do disparo
     * até o potencial voltar a {@code 10%} dessa amplitude. The persistent calcium current takes part, as in
     * the other measures.
     *
     * @return {@code {amplitude (mV), duração (ms)}}, ou NaN quando o pulso não provoca disparo
     */
    public double[] afterHyperpolarization(double pulseNa, double pulseMs, double windowMs) {
        MotoneuronMembraneModel m = fresh();
        m.setInjection(t -> t <= pulseMs ? pulseNa : 0, null);

        double spike = Double.NaN;
        double minV = 0;
        double back = Double.NaN;
        for (int i = 0; i * stepMs <= windowMs; i++) {
            double t = i * stepMs;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                double tSpike = m.somaSpikeTime();
                m.fireSoma(tSpike);
                if (Double.isNaN(spike)) {
                    spike = tSpike;
                }
            }
            m.checkPersistentInwardCurrent(t);
            if (!Double.isNaN(spike) && t > spike) {
                if (m.vs() < minV) {
                    minV = m.vs();
                    back = Double.NaN;
                } else if (Double.isNaN(back) && minV < 0 && m.vs() >= 0.1 * minV) {
                    back = t + stepMs;      // the potential is that of the end of the step
                }
            }
        }
        if (Double.isNaN(spike)) {
            return new double[] {Double.NaN, Double.NaN};
        }
        return new double[] {-minV, Double.isNaN(back) ? Double.NaN : back - spike};
    }

    /** Todas as medidas de uma vez, com os parâmetros padrão para a curva f–I. */
    public Result all(double maxRheobaseNa, double fiFromNa, double fiToNa, double fiByNa) {
        double[] ahp = afterHyperpolarization(20, 1, 200);
        return new Result(inputResistance(), timeConstant(), rheobase(maxRheobaseNa, 0.01),
                ahp[0], ahp[1], fiCurve(fiFromNa, fiToNa, fiByNa));
    }

    // --- acionamento da membrana ----------------------------------------------------------

    /** Potencial do soma depois de acomodar sob uma corrente constante. */
    private double steadyVoltage(double currentNa) {
        MotoneuronMembraneModel m = drive(fresh(), t -> currentNa, SETTLE_MS, null);
        return m.vs();
    }

    private int countSpikes(double currentNa, double durationMs) {
        return spikeTimes(currentNa, durationMs).size();
    }

    private List<Double> spikeTimes(double currentNa, double durationMs) {
        List<Double> spikes = new ArrayList<>();
        drive(fresh(), t -> currentNa, durationMs, spikes);
        return spikes;
    }

    /**
     * Integra a membrana, como a simulação faz: o dendrito primeiro, depois o soma, e o disparo
     * registrado por quem aciona.
     */
    private MotoneuronMembraneModel drive(MotoneuronMembraneModel m, DoubleUnaryOperator injection,
                                          double durationMs, List<Double> spikes) {
        m.setInjection(injection, null);
        for (int i = 0; i * stepMs <= durationMs; i++) {
            double t = i * stepMs;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                double tSpike = m.somaSpikeTime();
                m.fireSoma(tSpike);
                if (spikes != null) {
                    spikes.add(tSpike);
                }
            }
            m.checkPersistentInwardCurrent(t);
        }
        return m;
    }

    private MotoneuronMembraneModel fresh() {
        MotoneuronMembraneModel m = membranes.get();
        m.reset();
        return m;
    }
}
