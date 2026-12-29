package br.remoto.core.engine.legacy;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.Seeds;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.EmgCrosstalkVO;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.joint.Joint;
import br.remoto.core.simulation.musculotendon.ExtrafusalMuscleSuperClass;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.model.emg.BandPassFilter;
import br.remoto.core.model.emg.WhiteEmgNoise;
import br.remoto.core.simulation.util.Signal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Extrai os resultados de uma {@code Simulation} original para o formato da nova plataforma.
 *
 * <ul>
 *   <li>{@code forca-<núcleo>}: força muscular (N), como em "muscleForce / All MUs" do site antigo;</li>
 *   <li>{@code disparos-<núcleo>}: disparos dos motoneurônios (instante no terminal × índice);</li>
 *   <li>{@code torque}: torque na articulação (N·m);</li>
 *   <li>{@code emg-<núcleo>}: EMG como a tela de resultados do site antigo mostrava por padrão
 *       (soma dos MUAPs com atenuação, ruído e passa-banda de 1ª/2ª ordem de 50 a 1000 Hz), em mV;</li>
 *   <li>{@code emg-bruto-<núcleo>}: a soma dos MUAPs, sem ruído nem filtro, em mV;</li>
 *   <li>{@code emg-eletrodo-<núcleo>} e {@code emg-eletrodo-bruto-<núcleo>}: os dois de cima no
 *       eletrodo sobre o músculo, com as frações dos outros músculos que o ajuste "emgCrosstalk"
 *       der (issue #111); só para um músculo que recebe alguma.</li>
 * </ul>
 */
final class LegacyOutputs {

    static final List<String> MOTOR_NUCLEI = List.of(ReMoto.SOL, ReMoto.MG, ReMoto.LG, ReMoto.TA);

    /** Padrões de ResultVO no site antigo (tela de resultados). */
    static final double EMG_FC_LOW_HZ = 50;
    static final double EMG_FC_HIGH_HZ = 1000;
    static final boolean EMG_ATTENUATION = true;

    private LegacyOutputs() {
    }

    /** @param leftOut the groups that this run does not save ({@link OutputGroup}) */
    static void write(Simulation sim, Configuration conf, long seed, ResultSink sink, Set<OutputGroup> leftOut) {
        boolean force = !leftOut.contains(OutputGroup.FORCE);
        for (String nucleus : MOTOR_NUCLEI) {
            ExtrafusalMuscleSuperClass muscle = quietly(() -> sim.getMuscle(nucleus));
            if (muscle != null && force) {
                series(sink, "forca-" + nucleus, "N", muscle.getForceStore());
            }
            Neuron[] neurons = quietly(() -> sim.getNeuronsByNucleus(nucleus));
            if (neurons != null) {
                motoneuronSpikes(sink, "disparos-" + nucleus, neurons);
            }
        }
        Joint joint = quietly(sim::getJoint);
        if (joint != null && force) {
            series(sink, "torque", "N.m", joint.getJointTorqueStore());
        }
        if (leftOut.contains(OutputGroup.EMG)) {
            return;
        }
        // EMG por último: muscle.reset(...) reinicia o estado de leitura dos MUAPs das unidades motoras
        Map<String, double[]> sums = new LinkedHashMap<>();
        for (String nucleus : MOTOR_NUCLEI) {
            ExtrafusalMuscleSuperClass muscle = quietly(() -> sim.getMuscle(nucleus));
            double[] sum = muscle == null ? null : muapSum(muscle, conf);
            if (sum != null) {
                sums.put(nucleus, sum.clone());
                emg(sink, "emg-", "emg-bruto-", nucleus, sum, conf, seed);
            }
        }
        electrodes(sink, sums, conf, seed);
    }

    /**
     * The EMG at the electrode over each muscle that picks up some of the others (issue #111): the
     * sum of the MUAPs of its muscle plus, for each other muscle, the fraction of the settings times
     * the sum of the MUAPs of that muscle, written as {@code emg-eletrodo-bruto-<núcleo>}, and the
     * same with the noise and the filter of {@link #emg}, from the stream of the noise of the muscle
     * under the electrode, as {@code emg-eletrodo-<núcleo>}. A muscle whose EMG is not written
     * adds nothing. Without a fraction above 0 onto a muscle, it has no electrode output, so a
     * scenario without the setting writes what it wrote before.
     */
    private static void electrodes(ResultSink sink, Map<String, double[]> sums, Configuration conf, long seed) {
        Map<String, Map<String, Double>> onto = new LinkedHashMap<>();
        for (EmgCrosstalkVO vo : conf.getEmgCrosstalks()) {
            if (vo.getFraction() > 0) {
                onto.computeIfAbsent(vo.getElectrode(), k -> new LinkedHashMap<>()).put(vo.getSource(), vo.getFraction());
            }
        }
        for (String electrode : MOTOR_NUCLEI) {
            if (!onto.containsKey(electrode) || !sums.containsKey(electrode)) {
                continue;
            }
            double[] sum = sums.get(electrode).clone();
            for (String source : MOTOR_NUCLEI) {
                Double fraction = onto.get(electrode).get(source);
                double[] other = sums.get(source);
                if (fraction == null || other == null) {
                    continue;
                }
                for (int i = 0; i < sum.length; i++) {
                    sum[i] += fraction * other[i];
                }
            }
            emg(sink, "emg-eletrodo-", "emg-eletrodo-bruto-", electrode, sum, conf, seed);
        }
    }

    /** The sum of the MUAPs of the muscle at each step, with attenuation; null for a run without steps. */
    private static double[] muapSum(ExtrafusalMuscleSuperClass muscle, Configuration conf) {
        double step = conf.getStep();
        int totSteps = (int) (conf.getTFin() / step);
        if (totSteps <= 0) {
            return null;
        }
        muscle.reset(step, EMG_ATTENUATION);
        double[] raw = new double[totSteps];
        for (int i = 0; i < totSteps; i++) {
            raw[i] = muscle.instantMuscleEMG(step * i);
        }
        return raw;
    }

    /**
     * Mesmo cálculo do ramo "EMG" de {@code ResultDisplay} (site antigo), com os padrões da tela de
     * resultados: atenuação ligada, ruído de média absoluta igual à média de |EMG| × noiseEMG, filtro "1st2nd"
     * ({@link BandPassFilter}, o {@code ButterworthImpulseInvariance} original) de 50 a 1000 Hz. A diferença é o ruído: vem de
     * um gerador com a seed do cenário em vez de {@code Math.random()} e, desde o motor {@code wno1}
     * (issue #241), tem média zero ({@link WhiteEmgNoise}).
     *
     * @param raw the sum of the MUAPs; its first two samples are set to 0 here
     */
    private static void emg(ResultSink sink, String filtered, String bare, String nucleus, double[] raw,
                            Configuration conf, long seed) {
        double step = conf.getStep();
        int totSteps = raw.length;
        double[] t = new double[totSteps];
        for (int i = 0; i < totSteps; i++) {
            t[i] = step * i;
        }
        double level = WhiteEmgNoise.level(raw, conf.getMiscellaneous(ReMoto.noiseEMG));

        // O filtro original zerava as duas primeiras amostras do próprio vetor de entrada, que é o
        // EMG bruto gravado logo abaixo; mantido para o resultado não mudar.
        raw[0] = 0;
        raw[1] = 0;
        BandPassFilter filter = new BandPassFilter(EMG_FC_LOW_HZ, EMG_FC_HIGH_HZ, step * 1e-3);
        RandomGenerator noise = Seeds.stream(seed, "emg-ruido/" + nucleus);
        double[] emg = new double[totSteps];
        for (int i = 0; i < totSteps; i++) {
            emg[i] = filter.next(raw[i] + WhiteEmgNoise.next(level, noise));
        }
        sink.series(filtered + nucleus, "mV", t, emg);
        sink.series(bare + nucleus, "mV", t, raw);
    }

    private static void series(ResultSink sink, String name, String unit, List<?> store) {
        if (store == null || store.isEmpty()) {
            return;
        }
        double[] t = new double[store.size()];
        double[] v = new double[store.size()];
        int n = 0;
        for (Object item : store) {
            if (item instanceof Signal s) {
                t[n] = s.getTime();
                v[n] = s.getValue();
                n++;
            }
        }
        if (n > 0) {
            sink.series(name, unit, Arrays.copyOf(t, n), Arrays.copyOf(v, n));
        }
    }

    private static void motoneuronSpikes(ResultSink sink, String name, Neuron[] neurons) {
        record Spike(double time, int unit) {
        }
        List<Spike> spikes = new ArrayList<>();
        for (Neuron neuron : neurons) {
            if (neuron == null || !ReMoto.MN.equals(neuron.getCategory())) {
                continue;
            }
            List<?> train = neuron.getTerminalSpikeTrain();
            if (train == null) {
                continue;
            }
            for (Object time : train) {
                if (time instanceof Number number) {
                    spikes.add(new Spike(number.doubleValue(), neuron.getIndex()));
                }
            }
        }
        if (spikes.isEmpty()) {
            return;
        }
        spikes.sort(Comparator.comparingDouble(Spike::time).thenComparingInt(Spike::unit));
        int[] units = new int[spikes.size()];
        double[] times = new double[spikes.size()];
        for (int i = 0; i < spikes.size(); i++) {
            units[i] = spikes.get(i).unit();
            times[i] = spikes.get(i).time();
        }
        sink.spikes(name, units, times);
    }

    /** O código original lança NullPointerException para núcleos ausentes na configuração. */
    private static <T> T quietly(Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
