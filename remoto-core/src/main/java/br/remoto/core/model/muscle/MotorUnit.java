package br.remoto.core.model.muscle;

import br.remoto.core.model.random.Rng;

/**
 * Motor unit: the spikes of the motoneuron at the end plate, the parameters of the twitch of each
 * muscle model, the state that those models advance at each step and the action potential of the unit
 * (MUAP) in the surface EMG, with the position of the unit in the cross-section of the muscle.
 *
 * <p>The MUAP is a Hermite-Rodriguez function (Lo Conte et al.): of 1st order in the units of even
 * index, of 2nd in those of odd index, widened and attenuated with the distance to the skin
 * (Fuglevand et al., 1992; Hermens et al., 1992).
 */
public final class MotorUnit {

    /** O T_MAX do original (ms). */
    private static final double T_MAX = 1000000;

    /** The spikes that reach the end plate, in the order in which they happen. */
    public interface EndPlate {

        int size();

        /** O i-ésimo disparo (ms). */
        double spike(int i);
    }

    private final int index;
    private final String type;
    private final String cd;
    private final EndPlate endPlate;
    private int hrType;

    /**
     * The MUAP of the Fortran ReMoto (scenario settings "muapModel", issue #87): the curves of
     * Hermite-Rodriguez without the normalization of the peak, {@code 1.19·A·t·exp(−(t/λ)²)/λ} and
     * {@code 0.69·A·(1 − 2(t/λ)²)·exp(−(t/λ)²)}, whose peaks are about 0.51·A and 0.69·A.
     */
    private boolean fortranMuap;

    private boolean storedSignals;

    /**
     * The factor by which reinnervation multiplies the force and the MUAP of this unit (scenario
     * settings "reinnervation", issue #91): above 1 when the unit adopted orphan fibers of the
     * motoneurons lost from its pool, 1 otherwise, the default.
     */
    private double reinnervation = 1.0;

    /** The fatigue of this unit (scenario settings "muscleFatigue", issue #105); null = none, as in the original. */
    private Fatigue fatigue;

    // abalo
    private double gpeak;
    private double gmax;
    private double tpeak;
    private double gpeakRaikova;
    private double tpeakRaikova;
    private double tHalfRaikova;
    private double b;
    private double twTet;
    private double bRaikova;
    private double twTetRaikova;

    // state of the muscle models
    private int indexSpike;
    private int iteration;
    private double tSpike;

    // EMG
    private double posY;
    private double posZ;
    private double attenuationToSkin;
    private double timeWidening;
    private double ampEMG;
    private double lambdaEMG;
    private boolean emgAttenuation;
    private int indexSpikeEmg;
    private double tSpikeEmg;

    /**
     * @param index the index of the motoneuron in the nucleus, from 1 on
     * @param type the type of the motoneuron (S, FR, FF)
     * @param cd the code of the motoneuron
     */
    public MotorUnit(int index, String type, String cd, EndPlate endPlate) {
        if (endPlate == null) {
            throw new IllegalArgumentException("the end plate is required");
        }
        this.index = index;
        this.type = type;
        this.cd = cd;
        this.endPlate = endPlate;
        this.hrType = index % 2 == 0 ? 1 : 2;
    }

    /** Starts reading the spikes for the EMG again. */
    public void resetEmg(boolean emgAttenuation) {
        this.emgAttenuation = emgAttenuation;

        indexSpikeEmg = 0;

        if (endPlate.size() > 0) {
            tSpikeEmg = endPlate.spike(0);
        } else {
            tSpikeEmg = T_MAX;
        }
    }

    /** The contribution of this unit to the EMG at {@code t} (mV). It advances one step per call. */
    public double emg(double t) {
        double out = 0;

        int count = endPlate.size();
        if (count == 0) {
            return 0;
        }

        if (t > tSpikeEmg) {
            indexSpikeEmg++;

            if (count > indexSpikeEmg) {
                tSpikeEmg = endPlate.spike(indexSpikeEmg);
            } else {
                tSpikeEmg = T_MAX;
                indexSpikeEmg = count - 1;
            }
        }

        double timeCte = lambdaEMG;

        if (emgAttenuation) {
            timeCte *= timeWidening;
        }

        for (int n = indexSpikeEmg; n >= 0; n--) {
            double tPreviousSpike = endPlate.spike(n);

            if (tPreviousSpike > t) {
                continue;
            }

            double value;

            double tA = t - tPreviousSpike - 3 * timeCte;

            // the MUAP is already back at rest
            if (tA > 6 * timeCte) {
                break;
            }

            double term = StrictMath.pow(tA / timeCte, 2);

            if (fortranMuap) {
                value = hrType == 1
                        ? 1.19 * tA * StrictMath.exp(-term) / timeCte
                        : 0.69 * (1 - 2 * term) * StrictMath.exp(-term);
            } else if (hrType == 1) {
                double tp = timeCte / Math.sqrt(2);
                double aux = tp * StrictMath.exp(-StrictMath.pow(tp / timeCte, 2));
                value = (1 / aux) * tA * StrictMath.exp(-term);
            } else {
                value = (1 - 2 * term) * StrictMath.exp(-term);
            }

            out += ampEMG * reinnervation * value;
        }

        if (emgAttenuation) {
            out *= attenuationToSkin;
        }

        return out;
    }

    /**
     * Draws the position of the unit in a circle of the cross-section of the muscle (it gives up after 11
     * attempts and stays on the horizontal diameter).
     */
    public void randomSpatialDistribution(double muscleThickness, double skinLayer, double tauAttenuation,
            double cteWidening) {
        int cont = 0;
        double y = 2;
        double z = 2;

        while (StrictMath.pow(y, 2) + StrictMath.pow(z, 2) >= 1) {
            // the position is a draw of the subject (scenario settings "subjectSeed", issue #123)
            y = 2 * (0.5 - Rng.subjectRandom());
            z = 2 * (0.5 - Rng.subjectRandom());

            cont++;

            if (cont > 10) {
                z = 0;
                break;
            }
        }

        y = y * (muscleThickness / 2) + (muscleThickness / 2) + skinLayer;
        z *= (muscleThickness / 2);

        double distance = Math.sqrt(StrictMath.pow(z, 2) + StrictMath.pow(y, 2));

        place(y, z, distance, tauAttenuation, cteWidening);
    }

    /** Spreads the units in a line, from the skin to the thickness of the muscle. */
    public void linearSpatialDistribution(double muscleThickness, double skinLayer, double tauAttenuation,
            double cteWidening, int muNumber, int muTotal) {
        double y = (double) muNumber / (muTotal - 1);
        double z = 0;

        y = y * (muscleThickness - skinLayer) + skinLayer;

        place(y, z, y, tauAttenuation, cteWidening);
    }

    /** A fixed position, from the configuration. */
    public void presetSpatialDistribution(double y, double z, double tauAttenuation, double cteWidening) {
        double distance = Math.sqrt(StrictMath.pow(y, 2) + StrictMath.pow(z, 2));

        place(y, z, distance, tauAttenuation, cteWidening);
    }

    private void place(double y, double z, double distance, double tauAttenuation, double cteWidening) {
        posY = y;
        posZ = z;

        attenuationToSkin = StrictMath.exp(-distance / tauAttenuation);
        timeWidening = 1 + cteWidening * distance;
    }

    public int index() {
        return index;
    }

    /**
     * The curve of Hermite-Rodriguez of the MUAP, 1 or 2; by default, by the parity of the index, as
     * the original. The factory changes it for the Fortran MUAP and for the scenario setting
     * "muapFirstOrderFraction" (issue #158).
     */
    public int hrType() {
        return hrType;
    }

    public void setHrType(int hrType) {
        if (hrType != 1 && hrType != 2) {
            throw new IllegalArgumentException("the curve of the MUAP is 1 or 2");
        }
        this.hrType = hrType;
    }

    public boolean fortranMuap() {
        return fortranMuap;
    }

    public void setFortranMuap(boolean fortranMuap) {
        this.fortranMuap = fortranMuap;
    }

    public String type() {
        return type;
    }

    public String cd() {
        return cd;
    }

    public EndPlate endPlate() {
        return endPlate;
    }

    public boolean storedSignals() {
        return storedSignals;
    }

    public void setStoredSignals(boolean storedSignals) {
        this.storedSignals = storedSignals;
    }

    /** The factor of reinnervation, which multiplies the force and the MUAP of the unit (issue #91). */
    public double reinnervation() {
        return reinnervation;
    }

    public void setReinnervation(double reinnervation) {
        this.reinnervation = reinnervation;
    }

    /** The fatigue of the unit (issue #105), or null when it does not tire, the default. */
    public Fatigue fatigue() {
        return fatigue;
    }

    public void setFatigue(Fatigue fatigue) {
        this.fatigue = fatigue;
    }

    public double gpeak() {
        return gpeak;
    }

    public void setGpeak(double gpeak) {
        this.gpeak = gpeak;
    }

    public double gmax() {
        return gmax;
    }

    public void setGmax(double gmax) {
        this.gmax = gmax;
    }

    public double tpeak() {
        return tpeak;
    }

    public void setTpeak(double tpeak) {
        this.tpeak = tpeak;
    }

    public double gpeakRaikova() {
        return gpeakRaikova;
    }

    public void setGpeakRaikova(double gpeakRaikova) {
        this.gpeakRaikova = gpeakRaikova;
    }

    public double tpeakRaikova() {
        return tpeakRaikova;
    }

    public void setTpeakRaikova(double tpeakRaikova) {
        this.tpeakRaikova = tpeakRaikova;
    }

    public double tHalfRaikova() {
        return tHalfRaikova;
    }

    public void setTHalfRaikova(double tHalfRaikova) {
        this.tHalfRaikova = tHalfRaikova;
    }

    public double b() {
        return b;
    }

    public void setB(double b) {
        this.b = b;
    }

    public double twTet() {
        return twTet;
    }

    public void setTwTet(double twTet) {
        this.twTet = twTet;
    }

    public double bRaikova() {
        return bRaikova;
    }

    public void setBRaikova(double bRaikova) {
        this.bRaikova = bRaikova;
    }

    public double twTetRaikova() {
        return twTetRaikova;
    }

    public void setTwTetRaikova(double twTetRaikova) {
        this.twTetRaikova = twTetRaikova;
    }

    /** The next spike to enter the twitch (index at the end plate). */
    public int indexSpike() {
        return indexSpike;
    }

    public void setIndexSpike(int indexSpike) {
        this.indexSpike = indexSpike;
    }

    /** Passos de abalo já calculados. */
    public int iteration() {
        return iteration;
    }

    public void setIteration(int iteration) {
        this.iteration = iteration;
    }

    public double tSpike() {
        return tSpike;
    }

    public void setTSpike(double tSpike) {
        this.tSpike = tSpike;
    }

    public double posY() {
        return posY;
    }

    public void setPosY(double posY) {
        this.posY = posY;
    }

    public double posZ() {
        return posZ;
    }

    public void setPosZ(double posZ) {
        this.posZ = posZ;
    }

    public double attenuationToSkin() {
        return attenuationToSkin;
    }

    public void setAttenuationToSkin(double attenuationToSkin) {
        this.attenuationToSkin = attenuationToSkin;
    }

    public double timeWidening() {
        return timeWidening;
    }

    public void setTimeWidening(double timeWidening) {
        this.timeWidening = timeWidening;
    }

    public double ampEMG() {
        return ampEMG;
    }

    public void setAmpEMG(double ampEMG) {
        this.ampEMG = ampEMG;
    }

    public double lambdaEMG() {
        return lambdaEMG;
    }

    public void setLambdaEMG(double lambdaEMG) {
        this.lambdaEMG = lambdaEMG;
    }

    public boolean emgAttenuation() {
        return emgAttenuation;
    }

    public void setEmgAttenuation(boolean emgAttenuation) {
        this.emgAttenuation = emgAttenuation;
    }
}
