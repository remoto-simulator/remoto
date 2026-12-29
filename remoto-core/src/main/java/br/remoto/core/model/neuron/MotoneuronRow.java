package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.synapse.SynapseGroup;

import java.util.List;

import static br.remoto.core.model.neuron.SpinalMembrane.CAPACITANCE_SOMA;
import static br.remoto.core.model.neuron.SpinalMembrane.E0;
import static br.remoto.core.model.neuron.SpinalMembrane.G_LEAK_SOMA;
import static br.remoto.core.model.neuron.SpinalMembrane.SOMA_SPIKE_TIME;
import static br.remoto.core.model.neuron.SpinalMembrane.THRESHOLD;
import static br.remoto.core.model.neuron.SpinalMembrane.T_SOMA_SPIKE;
import static br.remoto.core.model.neuron.SpinalMembrane.VS;

/**
 * Motoneurons of pulse channels side by side: the numbers that a step reads and writes, those of the membrane and
 * those of its groups of synapses, are in one array, one motoneuron after the other in the order they are updated
 * (issue #254).
 *
 * <p><b>Why.</b> A motoneuron is a graph of some thirty objects, and a pool has hundreds to thousands of them. The
 * equations of a motoneuron at rest take little time, and most of the time of a run went into waiting for the memory of
 * the next object. The memory of an array read from one end to the other is there before it is asked for.
 *
 * <p>The equations are written here once. A {@link MotoneuronMembrane} just made is a row of its own, and
 * {@link #gather} puts those of a nucleus in the same one; the objects stay as they were for whoever reads or changes
 * them, and look at their place in the row. A step touches the object of a membrane, of a channel or of a group of
 * synapses only when there is something in it to do: a channel that is not at rest, a spike that arrives, a pulse that
 * ends or an injected current. The results are the same, bit for bit, in a row of one and in a row of many.
 *
 * <p>Different motoneurons of a row may be updated by different threads.
 */
public final class MotoneuronRow {

    // where the numbers of a membrane are, after those of the soma (SpinalMembrane)
    static final int VD = SpinalMembrane.SOMA;
    /** The potential of the soma at the start of the last step. */
    static final int VS_BEFORE = VD + 1;
    static final int CAPACITANCE_DEND = VD + 2;
    static final int G_LEAK_DEND = VD + 3;
    static final int G_COUPLING = VD + 4;
    static final int THRESHOLD_CA = VD + 5;
    static final int T_DENDRITE_PIC = VD + 6;
    static final int PERSISTENT_MODULATION = VD + 7;
    static final int MEMBRANE = VD + 8;

    // the groups of synapses of a membrane, in the order that each compartment adds them
    static final int DEND_EXCIT = 0;
    static final int DEND_INHIB = 1;
    static final int SOMA_EXCIT = 2;
    static final int SOMA_INHIB = 3;
    static final int GROUPS = 4;

    /** The place of a group that the membrane does not have, or that has no synapse. */
    private static final int NONE = -1;

    // what each membrane has in places: where its numbers start, where those of each group start, and its marks
    private static final int MARKS = 1 + GROUPS;
    private static final int PLACES = MARKS + 1;

    // the marks: which channels may have a conductance, and what else asks for the object of the membrane
    static final int NA_OPEN = 1;
    static final int KF_OPEN = 1 << 1;
    static final int KS_OPEN = 1 << 2;
    static final int CA_OPEN = 1 << 3;
    static final int SOMA_INJECTION = 1 << 4;
    static final int DENDRITE_INJECTION = 1 << 5;
    static final int CHANNELS = NA_OPEN | KF_OPEN | KS_OPEN | CA_OPEN;

    private final MembraneSettings settings;
    private final double[] s;
    private final int[] places;
    private final MotoneuronMembrane[] membranes;
    private final SynapseGroup[] groups;

    private MotoneuronRow(MembraneSettings settings, int size, double[] s) {
        this.settings = settings;
        this.s = s;
        this.places = new int[size * PLACES];
        this.membranes = new MotoneuronMembrane[size];
        this.groups = new SynapseGroup[size * GROUPS];
    }

    /** The row of a membrane alone, with room for its groups. */
    static MotoneuronRow of(MotoneuronMembrane membrane) {
        MotoneuronRow row = new MotoneuronRow(membrane.settings, 1, new double[MEMBRANE + GROUPS * SynapseGroup.STATE]);
        row.membranes[0] = membrane;
        for (int k = 0; k < GROUPS; k++) {
            row.places[1 + k] = NONE;
        }
        return row;
    }

    /**
     * Puts the membranes side by side in one row, each with the state it has. From here on no synapse can be added to
     * their groups.
     *
     * @return the row, with the membranes in the order given, or null if they do not share the settings
     */
    public static MotoneuronRow gather(List<MotoneuronMembrane> membranes) {
        int length = 0;
        for (MotoneuronMembrane m : membranes) {
            if (m.settings != membranes.getFirst().settings) {
                return null;
            }
            length += MEMBRANE;
            for (int k = 0; k < GROUPS; k++) {
                SynapseGroup group = m.row.groups[m.index * GROUPS + k];
                length += group != null && group.gMaxTotal() > 0 ? SynapseGroup.STATE : 0;
            }
        }
        if (length == 0) {
            return null;
        }
        MotoneuronRow row = new MotoneuronRow(membranes.getFirst().settings, membranes.size(), new double[length]);
        int at = 0;
        for (int i = 0; i < membranes.size(); i++) {
            MotoneuronMembrane m = membranes.get(i);
            MotoneuronRow old = m.row;
            int from = m.index;
            int c = i * PLACES;
            System.arraycopy(old.s, old.places[from * PLACES], row.s, at, MEMBRANE);
            row.membranes[i] = m;
            row.places[c] = at;
            row.places[c + MARKS] = old.places[from * PLACES + MARKS];
            at += MEMBRANE;
            for (int k = 0; k < GROUPS; k++) {
                SynapseGroup group = old.groups[from * GROUPS + k];
                row.groups[i * GROUPS + k] = group;
                row.places[c + 1 + k] = NONE;
                if (group != null) {
                    group.complete();
                    if (group.gMaxTotal() > 0) {
                        group.moveTo(row.s, at);
                        row.places[c + 1 + k] = at;
                        at += SynapseGroup.STATE;
                    }
                }
            }
            m.place(row, i, row.s, row.places[c]);
        }
        return row;
    }

    /** How many motoneurons the row has. */
    public int size() {
        return membranes.length;
    }

    double[] numbers() {
        return s;
    }

    void setGroup(int i, int k, SynapseGroup group) {
        if (membranes.length > 1) {
            throw new IllegalStateException("the synapses of a motoneuron changed during the run");
        }
        groups[k] = group;
        places[1 + k] = NONE;
        if (group != null) {
            places[1 + k] = MEMBRANE + k * SynapseGroup.STATE;
            group.moveTo(s, places[1 + k]);
        }
    }

    void mark(int i, int marks, boolean on) {
        int c = i * PLACES + MARKS;
        places[c] = on ? places[c] | marks : places[c] & ~marks;
    }

    /** Integra o dendrito do motoneurônio {@code i} por um passo, a partir de {@code t}. */
    public void stepDendrite(int i, double t) {
        double[] s = this.s;
        int c = i * PLACES;
        int m = places[c];
        int marks = places[c + MARKS];
        double middle = t + settings.stepByTwo();
        double end = settings.endOfStep(t);
        // the sum of the conductances (µS), and the current that they and the injection give at the resting potential
        // (nA), at the start, the middle and the end of the step
        double g1 = 0;
        double g2 = 0;
        double g3 = 0;
        double i1 = 0;
        double i2 = 0;
        double i3 = 0;

        // with the modulation at 1, gamma is the very double of γCa
        double gamma = settings.gammaCa() * s[m + PERSISTENT_MODULATION];
        if (gamma > 0 && (marks & CA_OPEN) != 0) {
            PulseChannel ca = membranes[i].ca();
            double e = ca.reversal();
            double g = gamma * ca.value(t);
            g1 += g;
            i1 += g * e;
            g = gamma * ca.value(middle);
            g2 += g;
            i2 += g * e;
            g = gamma * ca.value(end);
            g3 += g;
            i3 += g * e;
            if (ca.atRest()) {
                places[c + MARKS] = marks & ~CA_OPEN;
            }
        }
        for (int k = DEND_EXCIT; k <= DEND_INHIB; k++) {
            int at = places[c + 1 + k];
            if (at != NONE && SynapseGroup.gMaxTotal(s, at) > 0) {
                double e = SynapseGroup.reversal(s, at);
                double g = synapses(i, k, at, t);
                g1 += g;
                i1 += g * e;
                g = synapses(i, k, at, middle);
                g2 += g;
                i2 += g * e;
                g = synapses(i, k, at, end);
                g3 += g;
                i3 += g * e;
            }
        }
        double coupling = s[m + G_COUPLING];
        double fromSoma = coupling * s[m + VS];
        double leak = s[m + G_LEAK_DEND];
        double atRest = leak * E0;
        g1 = g1 + coupling + leak;
        g2 = g2 + coupling + leak;
        g3 = g3 + coupling + leak;
        i1 = i1 + fromSoma + atRest;
        i2 = i2 + fromSoma + atRest;
        i3 = i3 + fromSoma + atRest;
        if ((marks & DENDRITE_INJECTION) != 0) {
            i1 += membranes[i].dendriteInjection(t);
            i2 += membranes[i].dendriteInjection(middle);
            i3 += membranes[i].dendriteInjection(end);
        }
        s[m + VD] = SpinalMembrane.advance(s[m + VD], settings.step() / s[m + CAPACITANCE_DEND], g1, i1, g2, i2, g3, i3);
    }

    /**
     * Integra o soma do motoneurônio {@code i} por um passo, a partir de {@code t}.
     *
     * @return se o soma cruzou o limiar fora do período refratário
     */
    public boolean stepSoma(int i, double t) {
        double[] s = this.s;
        int c = i * PLACES;
        int m = places[c];
        int marks = places[c + MARKS];
        double step = settings.step();
        double middle = t + settings.stepByTwo();
        double end = settings.endOfStep(t);
        double g1 = 0;
        double g2 = 0;
        double g3 = 0;
        double i1 = 0;
        double i2 = 0;
        double i3 = 0;

        for (int mark = NA_OPEN; mark <= KS_OPEN; mark <<= 1) {
            // leaving out a conductance of 0 does not change a bit of the sums
            if ((marks & mark) != 0) {
                PulseChannel channel = membranes[i].channel(mark);
                double e = channel.reversal();
                double g = channel.value(t);
                g1 += g;
                i1 += g * e;
                g = channel.value(middle);
                g2 += g;
                i2 += g * e;
                g = channel.value(end);
                g3 += g;
                i3 += g * e;
                if (channel.atRest()) {
                    places[c + MARKS] &= ~mark;
                }
            }
        }
        double leak = s[m + G_LEAK_SOMA];
        double atRest = leak * E0;
        g1 += leak;
        g2 += leak;
        g3 += leak;
        i1 += atRest;
        i2 += atRest;
        i3 += atRest;
        for (int k = SOMA_EXCIT; k <= SOMA_INHIB; k++) {
            int at = places[c + 1 + k];
            if (at != NONE && SynapseGroup.gMaxTotal(s, at) > 0) {
                double e = SynapseGroup.reversal(s, at);
                double g = synapses(i, k, at, t);
                g1 += g;
                i1 += g * e;
                g = synapses(i, k, at, middle);
                g2 += g;
                i2 += g * e;
                g = synapses(i, k, at, end);
                g3 += g;
                i3 += g * e;
            }
        }
        double coupling = s[m + G_COUPLING];
        double fromDendrite = coupling * s[m + VD];
        g1 += coupling;
        g2 += coupling;
        g3 += coupling;
        i1 += fromDendrite;
        i2 += fromDendrite;
        i3 += fromDendrite;
        if ((marks & SOMA_INJECTION) != 0) {
            i1 += membranes[i].somaInjection(t);
            i2 += membranes[i].somaInjection(middle);
            i3 += membranes[i].somaInjection(end);
        }
        double before = s[m + VS];
        double vs = SpinalMembrane.advance(before, step / s[m + CAPACITANCE_SOMA], g1, i1, g2, i2, g3, i3);
        s[m + VS_BEFORE] = before;
        s[m + VS] = vs;

        double threshold = s[m + THRESHOLD];
        if (!(vs > threshold)) {
            return false;
        }
        double instant = Membrane.spikeInstant(t, step, before, vs, threshold,
                s[m + T_SOMA_SPIKE], settings.motoneuronSomaRefractoryPeriod());
        if (instant > end) {
            return false;   // o refratário só expira depois deste passo
        }
        s[m + SOMA_SPIKE_TIME] = instant;
        return true;
    }

    private double synapses(int i, int k, int at, double t) {
        if (SynapseGroup.eventDue(s, at, t)) {
            groups[i * GROUPS + k].runEvents(t);
        }
        return SynapseGroup.valueWithoutEvents(s, at, t);
    }

    /** After the soma of the motoneuron {@code i}: {@link MotoneuronMembrane#checkPersistentInwardCurrent}. */
    public void checkPersistentInwardCurrent(int i, double t) {
        int m = places[i * PLACES];
        if (settings.gammaCa() * s[m + PERSISTENT_MODULATION] > 0) {
            double vs = s[m + VS];
            double threshold = s[m + THRESHOLD_CA];
            // below the threshold, with the channel at rest, there is nothing to start nor to end
            if (vs > threshold || (places[i * PLACES + MARKS] & CA_OPEN) != 0) {
                membranes[i].persistentInwardCurrent(t, vs, s[m + VS_BEFORE], threshold);
            }
        }
    }
}
