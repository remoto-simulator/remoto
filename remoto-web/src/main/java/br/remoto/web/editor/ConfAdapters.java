package br.remoto.web.editor;

import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MiscellaneousVO;
import br.remoto.core.simulation.setup.NeuronVO;

/**
 * Pequenos "beans" para campos que, no site antigo, eram propriedades do formulário ligadas
 * direto à {@code Configuration} (e não a uma lista de VOs).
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
     * Uma constante da tabela MISCELLANEOUS, na tela do que ela regula. No site antigo todas
     * ficavam juntas na tela "Miscellaneous", dentro de Parâmetros biomecânicos, onde um período
     * refratário ou o ruído do EMG não se procuram (01/12/2026). A tabela e os cenários não mudam:
     * só onde cada valor é editado.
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

        /** A constante, se o cenário a tem; o rótulo é a descrição dela na tabela. */
        static java.util.Optional<MiscValue> of(Configuration conf, String property) {
            for (Object o : conf.getMiscellaneous()) {
                if (o instanceof MiscellaneousVO vo && property.equals(vo.getProperty())) {
                    String description = vo.getDescription();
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
}
