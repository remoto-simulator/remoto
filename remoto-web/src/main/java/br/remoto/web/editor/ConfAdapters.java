package br.remoto.web.editor;

import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MiscellaneousVO;
import br.remoto.core.simulation.setup.NeuronVO;

/**
 * Small "beans" for fields that, on the old site, were properties of the form bound straight to the
 * {@code Configuration} (and not to a list of VOs).
 */
public final class ConfAdapters {

    private ConfAdapters() {
    }

    /** start.jsp: "Time step [ms]" e "Duration [ms]". */
    public static final class SimulationSettings {
        private final Configuration conf;

        SimulationSettings(Configuration conf) {
            this.conf = conf;
        }

        public double getStep() {
            return conf.getStep();
        }

        public void setStep(double step) {
            conf.setStep(step);
        }

        public double getDuration() {
            return conf.getTFin();
        }

        public void setDuration(double duration) {
            conf.setTFin(duration);
        }

        @Override
        public String toString() {
            return "Simulation";
        }
    }

    /**
     * The limb of the person on the Nerve Stimulation screen (issue #124): the temperature of the
     * skin, kept in the configuration (empty: the velocities of the tables, taken at 32 °C), and a
     * factor for the distances of every nerve, the size of the person against that of the subject
     * of the scenario. The factor is not kept: the screen applies it once, on saving, to the
     * distances of the nerves, and shows the distances it gave.
     */
    public static final class Limb {
        private final Configuration conf;
        private Double distanceScale;

        Limb(Configuration conf) {
            this.conf = conf;
        }

        public Double getSkinTemperature() {
            return conf.getSkinTemperature();
        }

        public void setSkinTemperature(Double skinTemperature) {
            conf.setSkinTemperature(skinTemperature);
        }

        /** Empty on every screen: the factor is applied once and not kept. */
        public Double getDistanceScale() {
            return distanceScale;
        }

        public void setDistanceScale(Double distanceScale) {
            this.distanceScale = distanceScale;
        }

        @Override
        public String toString() {
            return "Limb";
        }
    }

    /**
     * A constant of the table MISCELLANEOUS, on the screen of what it regulates. On the old site all of
     * them were together on the "Miscellaneous" screen, inside the biomechanical parameters, where nobody
     * looks for a refractory period or for the noise of the EMG (2026-12-01). The table and the scenarios
     * do not change: only where each value is edited.
     */
    public static final class MiscValue {
        private final Configuration conf;
        private final String property;
        private final String label;

        private MiscValue(Configuration conf, String property, String label) {
            this.conf = conf;
            this.property = property;
            this.label = label;
        }

        /** The constant, if the scenario has it; the label is its description in the table. */
        static java.util.Optional<MiscValue> of(Configuration conf, String property) {
            for (Object o : conf.getMiscellaneous()) {
                if (o instanceof MiscellaneousVO vo && property.equals(vo.getProperty())) {
                    String description = vo.getDescription();
                    if (ReMoto.tauAttenuation.equals(property) && description != null) {
                        // the scenario files say 1/mm, but the engine computes exp(-distance / tau);
                        // corrected here, so that the scenarios already saved show it too (issue #231)
                        description = description.replace("[1/mm]", "[mm]");
                    }
                    return java.util.Optional.of(new MiscValue(conf, property,
                            description == null || description.isBlank() ? property : description));
                }
            }
            return java.util.Optional.empty();
        }

        public double getValue() {
            return conf.getMiscellaneous(property);
        }

        public void setValue(double value) {
            conf.setMiscellaneous(property, value);
        }

        /** The key of the constant in the MISCELLANEOUS table. */
        public String property() {
            return property;
        }

        @Override
        public String toString() {
            return EditorTexts.label(label);
        }
    }

    /** network.jsp, "Anatomical position of spinal neurons": xIni&lt;pool&gt; / xEnd&lt;pool&gt; em MISCELLANEOUS. */
    public static final class PoolPosition {
        private final Configuration conf;
        private final String pool;
        private final String label;

        PoolPosition(Configuration conf, String pool, String label) {
            this.conf = conf;
            this.pool = pool;
            this.label = label;
        }

        static boolean exists(Configuration conf, String pool) {
            for (Object o : conf.getMiscellaneous()) {
                if (o instanceof MiscellaneousVO vo && ("xIni" + pool).equals(vo.getProperty())) {
                    return true;
                }
            }
            return false;
        }

        public double getInitial() {
            return conf.getMiscellaneous("xIni" + pool);
        }

        public void setInitial(double value) {
            conf.setMiscellaneous("xIni" + pool, value);
        }

        public double getFinal() {
            return conf.getMiscellaneous("xEnd" + pool);
        }

        public void setFinal(double value) {
            conf.setMiscellaneous("xEnd" + pool, value);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * A descending tract given spike trains made outside ReMoto (issue #106), on the Descending
     * Commands screen: whether its trains stay. Choosing {@link #REMOVED} gives the tract back its
     * point process, with the distribution, interval and modulation it shows.
     */
    /**
     * The order of the gamma process of a descending tract over time (issue #89), as text: pairs of a
     * time (ms) and an order, "0 10; 2000 1". Each order holds from its time to the next, and the Std
     * of the tract before the first. Empty: the order of the Std for the whole run.
     */
    public static final class TractOrder {
        private final NeuronVO tract;

        TractOrder(NeuronVO tract) {
            this.tract = tract;
        }

        NeuronVO tract() {
            return tract;
        }

        public String getOrderSeries() {
            return br.remoto.core.model.signal.Modulation.formatSeries(tract.getOrderSeriesPoints());
        }

        public void setOrderSeries(String text) {
            tract.setOrderSeriesPoints(pairs(text));
        }

        /** The pairs of the text, in the format of the series of the rate, one pair allowed; null when empty. */
        static double[] pairs(String text) {
            if (text == null || text.isBlank()) {
                return null;
            }
            java.util.List<Double> values = new java.util.ArrayList<>();
            for (String pair : text.trim().split("\\s*[;\\n]\\s*")) {
                if (pair.isBlank()) {
                    continue;
                }
                String[] f = pair.trim().split("\\s*:\\s*|\\s+");
                if (f.length != 2) {
                    throw new IllegalArgumentException(br.remoto.core.text.Texts.text("series.pointFormat",
                            "each point of the series is a time (ms) and a value: \"{0}\"", pair));
                }
                try {
                    values.add(Double.parseDouble(f[0]));
                    values.add(Double.parseDouble(f[1]));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(br.remoto.core.text.Texts.text("series.badNumber",
                            "invalid number in the series (use a decimal point): \"{0}\"", pair));
                }
            }
            return values.stream().mapToDouble(Double::doubleValue).toArray();
        }
    }

    /**
     * The conduction velocities of the axons of a group drawn from a truncated Gaussian (issue #86), as
     * text: the mean, the standard deviation, the minimum and the maximum, in m/s, "52 6 40 64". Empty:
     * the velocities of the original, linear along each type.
     */
    public static final class VelocityGaussian {
        private final NeuronVO neuron;

        VelocityGaussian(NeuronVO neuron) {
            this.neuron = neuron;
        }

        NeuronVO neuron() {
            return neuron;
        }

        public String getVelocityGaussian() {
            double[] d = neuron.getVelocityDistribution();
            if (d == null) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (double v : d) {
                sb.append(sb.isEmpty() ? "" : " ").append(Field.format(v));
            }
            return sb.toString();
        }

        public void setVelocityGaussian(String text) {
            if (text == null || text.isBlank()) {
                neuron.clearVelocityDistribution();
                return;
            }
            String[] f = text.trim().split("\\s*;\\s*|\\s+");
            double[] v = new double[4];
            try {
                if (f.length != 4) {
                    throw new NumberFormatException();
                }
                for (int i = 0; i < 4; i++) {
                    v[i] = Double.parseDouble(f[i].replace(',', '.'));
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(br.remoto.web.i18n.Messages.msg("editor.velocityGaussian.format"));
            }
            neuron.setVelocityDistribution(v[0], v[1], v[2], v[3]);
        }
    }

    public static final class TractTrains {
        public static final String KEPT = "kept";
        public static final String REMOVED = "removed";

        private final NeuronVO tract;

        TractTrains(NeuronVO tract) {
            this.tract = tract;
        }

        NeuronVO tract() {
            return tract;
        }

        /** The number of spikes of all the trains. */
        int spikes() {
            int spikes = 0;
            for (double[] train : tract.getSpikeTrains()) {
                spikes += train.length;
            }
            return spikes;
        }

        public String getTrains() {
            return tract.hasSpikeTrains() ? KEPT : REMOVED;
        }

        public void setTrains(String choice) {
            if (REMOVED.equals(choice)) {
                tract.setSpikeTrains(null);
            }
        }
    }

    /**
     * The recurrent discharge of a pool, and the reference of the F wave its value reproduces (issue
     * #139): Fisher (1978), the persistence from 20 µV in the soleus and in the tibialis anterior,
     * Liu et al. (2020), the persistence from 0.1 mV in the tibialis anterior, or another value. The
     * values were measured in {@code h-reflex-m-wave-published-ia} (MODEL-NOTES.md, section
     * 20), and hold for a pool with its MUAP and with the somas the reflex leaves there.
     *
     * <p>The reference is not stored: it is the one whose value the probability has. Choosing one
     * writes its value, on the page at once and here on saving; posting back the reference shown, or
     * another value, leaves the number typed beside it. A reference with no value for the pool is shown
     * disabled, and refused.
     */
    public static final class FWave implements Field.ItemOptions {
        public static final String FISHER = "fisher";
        public static final String LIU = "liu";
        public static final String OTHER = "other";

        /** The value of each reference, by pool. */
        public static final java.util.Map<String, java.util.Map<String, Double>> VALUES = java.util.Map.of(
                FISHER, java.util.Map.of(br.remoto.core.simulation.ReMoto.SOL, 0.023,
                        br.remoto.core.simulation.ReMoto.TA, 0.002),
                LIU, java.util.Map.of(br.remoto.core.simulation.ReMoto.TA, 0.0085));

        private final NeuronVO neuron;
        private final String pool;
        private final String shown;
        /** The value of the reference just chosen, which wins over the number that comes after it. */
        private Double chosen;

        FWave(NeuronVO neuron, String pool) {
            this.neuron = neuron;
            this.pool = pool;
            this.shown = reference(pool, neuron.getRecurrentDischarge());
        }

        NeuronVO neuron() {
            return neuron;
        }

        /** The reference whose value, for this pool, is {@code probability}, or {@link #OTHER}. */
        static String reference(String pool, double probability) {
            for (String r : java.util.List.of(FISHER, LIU)) {
                Double value = VALUES.get(r).get(pool);
                if (value != null && value == probability) {
                    return r;
                }
            }
            return OTHER;
        }

        public double getRecurrentDischarge() {
            return neuron.getRecurrentDischarge();
        }

        /**
         * Set after the reference. The page fills the number as the reference is chosen, but without
         * JavaScript it comes as it was, and must not take the place of the reference just chosen.
         */
        public void setRecurrentDischarge(double probability) {
            neuron.setRecurrentDischarge(chosen == null ? probability : chosen);
        }

        public String getRecurrentReference() {
            return reference(pool, neuron.getRecurrentDischarge());
        }

        public void setRecurrentReference(String reference) {
            if (reference == null || reference.equals(shown) || OTHER.equals(reference)) {
                return; // untouched, or another value: the number typed decides
            }
            Double value = VALUES.getOrDefault(reference, java.util.Map.of()).get(pool);
            if (value == null) {
                throw new IllegalArgumentException(noValue(reference));
            }
            chosen = value;
            neuron.setRecurrentDischarge(value);
        }

        /** A reference writes its value for this pool in the probability; one with none cannot be chosen. */
        @Override
        public Field.Option option(String property, Field.Option option) {
            if (!property.equals("recurrentReference") || !VALUES.containsKey(option.value())) {
                return option;
            }
            Double value = VALUES.get(option.value()).get(pool);
            return value == null ? option.withheld(noValue(option.value()))
                    : option.filling("recurrentDischarge", value);
        }

        private static String noValue(String reference) {
            return br.remoto.web.i18n.Messages.msg(
                    FISHER.equals(reference) ? "editor.fwave.noFisher" : "editor.fwave.noLiu");
        }
    }
}
