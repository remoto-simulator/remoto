package br.remoto.core.protocol;

import br.remoto.core.model.channel.GatedChannel;
import br.remoto.core.model.channel.SodiumChannel;
import br.remoto.core.model.neuron.MembraneSettings;
import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One motoneuron of {@code python/neuron/cells.json}, with the pulse membrane of the engine, measured by the
 * protocol of {@code python/neuron/protocol.json} (issue #218). The same protocol, on the same values, is
 * in {@code python/neuron/measure.py} for the NEURON simulator.
 */
final class PulseCell {

    private final JsonNode cell;
    private final JsonNode protocol;
    private final double step;
    private double lowest;
    private double highest;

    PulseCell(JsonNode cell, JsonNode protocol, double step) {
        this.cell = cell;
        this.protocol = protocol;
        this.step = step;
    }

    /** What happened in a run: the spikes, and the potential of the soma after each step. */
    record Run(List<Double> spikes, double[] vs) {
    }

    /** All the measures, by name; the lists of spikes are in ms. */
    Map<String, Object> measures(JsonNode currents, double synapticGmax) {
        lowest = 0;
        highest = 0;
        Map<String, Object> q = new LinkedHashMap<>();
        double probe = protocol.get("probe").asDouble();
        double[] v = run(probe, Double.POSITIVE_INFINITY, protocol.get("probeMs").asDouble(), 0).vs();
        double steady = v[v.length - 1];
        q.put("inputResistance", steady / probe);
        q.put("timeConstant", timeConstant(v, steady));
        q.put("rheobase", rheobase());
        ahp(q);
        List<Object> trains = new ArrayList<>();
        for (JsonNode current : currents) {
            trains.add(run(current.asDouble(), Double.POSITIVE_INFINITY, protocol.get("trainMs").asDouble(), 0).spikes());
        }
        q.put("trains", trains);
        q.put("synaptic", run(0, 0, protocol.get("trainMs").asDouble(), synapticGmax).spikes());
        q.put("lowest", lowest);
        q.put("highest", highest);
        return q;
    }

    double rheobase() {
        double low = 0;
        double high = protocol.get("rheobaseMax").asDouble();
        while (high - low > protocol.get("rheobaseTolerance").asDouble()) {
            double mid = (low + high) / 2;
            if (run(mid, Double.POSITIVE_INFINITY, protocol.get("trainMs").asDouble(), 0).spikes().isEmpty()) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return high;
    }

    private double timeConstant(double[] v, double steady) {
        double from = protocol.get("tauFromMs").asDouble();
        double to = protocol.get("tauToMs").asDouble();
        double n = 0;
        double st = 0;
        double sy = 0;
        double stt = 0;
        double sty = 0;
        for (int i = 0; i < v.length; i++) {
            double t = (i + 1) * step;
            if (t >= from && t <= to) {
                double y = StrictMath.log(steady - v[i]);
                n++;
                st += t;
                sy += y;
                stt += t * t;
                sty += t * y;
            }
        }
        return -(n * stt - st * st) / (n * sty - st * sy);
    }

    private void ahp(Map<String, Object> q) {
        Run r = run(protocol.get("ahpCurrent").asDouble(), protocol.get("ahpPulseMs").asDouble(),
                protocol.get("ahpWindowMs").asDouble(), 0);
        q.put("ahpSpikes", r.spikes());
        double min = 0;
        int at = 0;
        for (int i = 0; i < r.vs().length; i++) {
            if (r.vs()[i] < min) {
                min = r.vs()[i];
                at = i;
            }
        }
        int back = at;
        while (back < r.vs().length && r.vs()[back] < 0.1 * min) {
            back++;
        }
        q.put("ahpAmplitude", -min);
        q.put("ahpDuration", back == r.vs().length ? Double.NaN : (back + 1) * step - r.spikes().getFirst());
    }

    /** A step of current in the soma from 0 to {@code untilMs}, and the synaptic input when it has a conductance. */
    Run run(double current, double untilMs, double durationMs, double synapticGmax) {
        MotoneuronMembrane m = membrane();
        if (synapticGmax > 0) {
            JsonNode trains = protocol.get("synapticInstants");
            for (int k = 0; k < trains.size(); k++) {
                Synapse s = m.dendExcit().add("axon" + k, synapticGmax, 0, SynapticDynamics.NONE);
                synapses.add(s);
            }
        }
        m.reset();
        m.setInjection(t -> t <= untilMs ? current : 0, null);
        if (synapticGmax > 0) {
            m.dendExcit().orderByArrival();
            for (int k = 0; k < synapses.size(); k++) {
                for (JsonNode instant : protocol.get("synapticInstants").get(k)) {
                    m.dendExcit().receiveSpike(instant.asDouble(), synapses.get(k));
                }
            }
            synapses.clear();
        }
        int steps = (int) Math.round(durationMs / step);
        double[] vs = new double[steps];
        List<Double> spikes = new ArrayList<>();
        for (int i = 0; i < steps; i++) {
            double t = i * step;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                m.fireSoma(m.somaSpikeTime());
                spikes.add(m.somaSpikeTime());
            }
            m.checkPersistentInwardCurrent(t);
            vs[i] = m.vs();
            lowest = Math.min(lowest, vs[i]);
            highest = Math.max(highest, vs[i]);
        }
        return new Run(spikes, vs);
    }

    private final List<Synapse> synapses = new ArrayList<>();

    private MotoneuronMembrane membrane() {
        boolean calcium = cell.has("persistentCalcium");
        double gammaCa = calcium ? protocol.get("gammaCa").asDouble() : 0;
        MotoneuronMembrane m = new MotoneuronMembrane(new MembraneSettings() {
            public double step() { return step; }
            public double stepByTwo() { return step / 2; }
            public double stepBySix() { return step / 6; }
            public double gammaCa() { return gammaCa; }
            public double motoneuronSomaRefractoryPeriod() { return protocol.get("refractoryMs").asDouble(); }
        });
        m.setThreshold(d(cell, "threshold"));
        m.setCapacitanceSoma(d(cell, "capacitanceSoma"));
        m.setCapacitanceDend(d(cell, "capacitanceDend"));
        m.setGLeakSoma(d(cell, "gLeakSoma"));
        m.setGLeakDend(d(cell, "gLeakDend"));
        m.setGCoupling(d(cell, "gCoupling"));
        JsonNode na = cell.get("sodium");
        m.setNa(new SodiumChannel(d(na, "gmax"), d(na, "e"), d(na, "pulse"),
                d(na, "alphaM"), d(na, "betaM"), d(na, "alphaH"), d(na, "betaH")));
        JsonNode kf = cell.get("fastPotassium");
        m.setKf(GatedChannel.fastPotassium(d(kf, "gmax"), d(kf, "e"), d(kf, "pulse"), d(kf, "alpha"), d(kf, "beta")));
        JsonNode ks = cell.get("slowPotassium");
        m.setKs(GatedChannel.slowPotassium(d(ks, "gmax"), d(ks, "e"), d(ks, "pulse"), d(ks, "alpha"), d(ks, "beta")));
        if (calcium) {
            JsonNode ca = cell.get("persistentCalcium");
            m.setThresholdCa(d(cell, "thresholdCa"));
            m.setCa(GatedChannel.calcium(d(ca, "gmax"), d(ca, "e"), d(ca, "pulse"), d(ca, "alpha"), d(ca, "beta")));
            m.setCalciumSustained(true);
        }
        JsonNode ex = cell.get("dendriticExcitation");
        // Tmax is 1 here: the product alphaTmax is what the equation has
        m.setDendExcit(new SynapseGroup(d(ex, "e"), d(ex, "pulse"), 1, d(ex, "alphaTmax"), d(ex, "beta"), false));
        m.setDendInhib(new SynapseGroup(0, 1, 1, 1, 1, false));
        m.setSomaExcit(new SynapseGroup(0, 1, 1, 1, 1, false));
        m.setSomaInhib(new SynapseGroup(0, 1, 1, 1, 1, false));
        return m;
    }

    private static double d(JsonNode node, String name) {
        return node.get(name).asDouble();
    }
}
