package br.remoto.core.simulation.setup;

import java.io.Serializable;

/**
 * The presynaptic inhibition of the terminals of one type of afferent on the motoneurons of one
 * pool (scenario settings "presynapticInhibition", issue #92), for example the Ia terminals on the
 * motoneurons of the soleus, commanded by the spikes of a source group of neurons ("TA:Ia",
 * "DT:CM_flex", "IN_flex:IaIn"). Without a source, the default, there is none.
 */
public class PresynapticInhibitionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** The default latency (ms): a starting value, not calibrated. */
    public static final double LATENCY = 5.0;

    /** The default time constant (ms): a starting value, not calibrated. */
    public static final double TAU = 100.0;

    private final String afferentType;
    private final String cdNucleus;
    private String source = "";
    private double gain;
    private double latency = LATENCY;
    private double tau = TAU;

    public PresynapticInhibitionVO(String afferentType, String cdNucleus) {
        this.afferentType = afferentType;
        this.cdNucleus = cdNucleus;
    }

    /** "type>pool", the key of the settings: "Ia>SOL" for the Ia terminals on the soleus. */
    public String settingsKey() {
        return afferentType + ">" + cdNucleus;
    }

    public String getAfferentType() {
        return afferentType;
    }

    public String getCdNucleus() {
        return cdNucleus;
    }

    /** Whether a source commands it. */
    public boolean isActive() {
        return source != null && !source.isBlank();
    }

    /** "nucleus:type" of the neurons whose spikes inhibit the terminals; empty for none. */
    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source == null ? "" : source.trim();
    }

    /** The fraction of the release removed by one spike of every source neuron, from 0 to 1. */
    public double getGain() {
        return gain;
    }

    public void setGain(double gain) {
        if (!(gain >= 0 && gain <= 1)) {
            throw new IllegalArgumentException(br.remoto.core.text.Texts.text("presynaptic.gain",
                    "the gain of the presynaptic inhibition goes from 0 to 1"));
        }
        this.gain = gain;
    }

    /** The time (ms) from a spike of the source to its effect on the terminals. */
    public double getLatency() {
        return latency;
    }

    public void setLatency(double latency) {
        if (!(latency > 0) || Double.isInfinite(latency)) {
            throw new IllegalArgumentException(br.remoto.core.text.Texts.text("presynaptic.latency",
                    "the latency of the presynaptic inhibition must be above 0 ms"));
        }
        this.latency = latency;
    }

    /** The time constant (ms) of the decay of the inhibition. */
    public double getTau() {
        return tau;
    }

    public void setTau(double tau) {
        if (!(tau > 0) || Double.isInfinite(tau)) {
            throw new IllegalArgumentException(br.remoto.core.text.Texts.text("presynaptic.tau",
                    "the time constant of the presynaptic inhibition must be above 0 ms"));
        }
        this.tau = tau;
    }
}
