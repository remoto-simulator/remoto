package br.remoto.core.simulation.setup;

import java.io.Serializable;

/**
 * The crosstalk of the surface EMG from one muscle to the electrode over another (scenario settings
 * "emgCrosstalk", issue #111): the fraction of the EMG of the source muscle that the electrode over
 * the other one picks up, as a constant fraction of the signal. "MG>SOL" with 0.1 puts a tenth of
 * the EMG of the medial gastrocnemius into the EMG at the electrode over the soleus. Without a value,
 * 0: the electrode picks up its own muscle only, as in the original.
 */
public class EmgCrosstalkVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String source;
    private final String electrode;
    private double fraction;

    public EmgCrosstalkVO(String source, String electrode) {
        this.source = source;
        this.electrode = electrode;
    }

    /** "source>electrode", the key of the settings: "MG>SOL" for the gastrocnemius at the soleus. */
    public String settingsKey() {
        return source + ">" + electrode;
    }

    /** The muscle whose EMG reaches the electrode. */
    public String getSource() {
        return source;
    }

    /** The muscle under the electrode. */
    public String getElectrode() {
        return electrode;
    }

    /** The fraction of the EMG of the source at the electrode, from 0 (none) to 1. */
    public double getFraction() {
        return fraction;
    }

    public void setFraction(double fraction) {
        if (!(fraction >= 0 && fraction <= 1)) {
            throw new IllegalArgumentException(br.remoto.core.text.Texts.text("emg.crosstalk",
                    "the fraction of the EMG of a muscle at the electrode over another goes from 0 (none) to 1"));
        }
        this.fraction = fraction;
    }
}
