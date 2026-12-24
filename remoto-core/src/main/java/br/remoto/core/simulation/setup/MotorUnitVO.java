package br.remoto.core.simulation.setup;

import java.io.Serializable;

public class MotorUnitVO implements Serializable
{
	private static final long serialVersionUID = 1L;

	protected double maxTension1;
	protected double maxTension2;
	protected double twitchTension1;
	protected double twitchTension2;
	protected double contractionTime1;
	protected double contractionTime2;
	protected double ampEMG1;
	protected double ampEMG2;
	protected double lambdaEMG1;
	protected double lambdaEMG2;
	protected boolean active;
	protected String type;
	protected String cdNucleus;

	protected double twitchTension1Raikova;
	protected double twitchTension2Raikova;
	protected double contractionTime1Raikova;
	protected double contractionTime2Raikova;
	protected double halfRelaxationTimeRaikova1;
	protected double halfRelaxationTimeRaikova2;

	protected double b1;
	protected double b2;
	protected double twTet1;
	protected double twTet2;

	protected double bRaikova1;
	protected double bRaikova2;
	protected double twTetRaikova1;
	protected double twTetRaikova2;

	// The model of the MUAP of the muscle (in the scenario settings, "muapModel", issue #87):
	// "fortran" for that of the Fortran ReMoto; null = that of the original
	protected String muapModel;

	// The fraction of the units of the muscle whose MUAP has the first-order curve of
	// Hermite-Rodriguez (in the scenario settings, "muapFirstOrderFraction", issue #158), from 0 to
	// 1; null = half, as in the original (0.5 is kept as null)
	protected Double muapFirstOrderFraction;

	// The activation of the Hill muscle (in the scenario settings, "hillActivation", issue #88):
	// "raikova" for that of ReMoto_AIDP, with the twitch of Raikova; null = that of the original
	protected String hillActivation;

	// The acceleration of the Hill muscle (in the scenario settings, "hillAcceleration", issue #118):
	// "fortran" for that of ReMoto_AIDP; null = that of the original
	protected String hillAcceleration;

	// The scale of the moment arm of the muscle at the ankle (in the scenario settings,
	// "momentArmScale", issue #176); null = 1, as in the original (1 is kept as null)
	protected Double momentArmScale;

	// The fatigability of the type (in the scenario settings, "muscleFatigue", issue #105): the
	// fraction of the capacity of a unit lost in one second of full activation (1/s); 0 = the unit
	// does not tire, as in the original
	protected double fatigability;

	// The short-range stiffness of the Hill muscle (in the scenario settings,
	// "hillShortRangeStiffness", issue #144): gamma, the critical stretch and the time constant of
	// the reference length (ms); null = none, as in the original
	protected double[] hillShortRangeStiffness;

	public double[] getHillShortRangeStiffness() {
		return hillShortRangeStiffness == null ? null : hillShortRangeStiffness.clone();
	}
	public void setHillShortRangeStiffness(double[] values) {
		if( values != null && (values.length != 3 || !(values[0] >= 0) || Double.isInfinite(values[0])
				|| !(values[1] > 0) || Double.isInfinite(values[1]) || !(values[2] > 0) || Double.isInfinite(values[2])) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.hillShortRangeStiffness", "the "
           + "short-range stiffness of the Hill muscle is three numbers: gamma (0 or more), the critical stretch "
           + "(more than 0) and the time constant of the reference length in ms (more than 0)"));
		this.hillShortRangeStiffness = values == null || values[0] == 0 ? null : values.clone();
	}

	// The force that resists the compression of the thick filaments of the Hill muscle at short lengths
	// (in the scenario settings, "hillCompression", issue #209): the strength over the maximal force,
	// the rate per optimal length and the length under which it acts; null = none, as in the original
	protected double[] hillCompression;

	public double[] getHillCompression() {
		return hillCompression == null ? null : hillCompression.clone();
	}
	public void setHillCompression(double[] values) {
		if( values != null && (values.length != 3 || !(values[0] >= 0) || Double.isInfinite(values[0])
				|| !(values[1] > 0) || Double.isInfinite(values[1]) || !(values[2] > 0) || Double.isInfinite(values[2])) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.hillCompression", "the "
           + "compression of the fibers of the Hill muscle is three numbers: the strength over the maximal force "
           + "(0 or more), the rate per optimal length (more than 0) and the length, over the optimal one, under "
           + "which it acts (more than 0)"));
		this.hillCompression = values == null || values[0] == 0 ? null : values.clone();
	}

	public double getFatigability() {
		return fatigability;
	}
	public void setFatigability(double fatigability) {
		if( !(fatigability >= 0) || Double.isInfinite(fatigability) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.fatigability", "the fatigability "
           + "is 0 (the unit does not tire) or more, the fraction of the capacity lost per second of full "
           + "activation"));
		this.fatigability = fatigability;
	}

	public String getMuapModel() {
		return muapModel;
	}
	public void setMuapModel(String muapModel) {
		if( muapModel != null && !MUAP_FORTRAN.equals(muapModel) && !MUAP_REMOTO.equals(muapModel) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.muapModel", "the model of the "
           + "MUAP is \"remoto\" (that of the original) or \"fortran\""));
		this.muapModel = MUAP_REMOTO.equals(muapModel) ? null : muapModel;
	}

	public Double getMuapFirstOrderFraction() {
		return muapFirstOrderFraction;
	}
	public void setMuapFirstOrderFraction(Double fraction) {
		if( fraction != null && !(fraction >= 0 && fraction <= 1) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.muapFirstOrderFraction", "the "
           + "fraction of the units with the first-order curve goes from 0 to 1 (0.5 is that of the original)"));
		this.muapFirstOrderFraction = fraction == null || fraction == 0.5 ? null : fraction;
	}

	public String getHillActivation() {
		return hillActivation;
	}
	public void setHillActivation(String hillActivation) {
		if( hillActivation != null && !HILL_RAIKOVA.equals(hillActivation) && !HILL_SOCDS.equals(hillActivation) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.hillActivation", "the activation "
           + "of the Hill muscle is \"socds\" (that of the original) or \"raikova\""));
		this.hillActivation = HILL_SOCDS.equals(hillActivation) ? null : hillActivation;
	}

	public String getHillAcceleration() {
		return hillAcceleration;
	}
	public void setHillAcceleration(String hillAcceleration) {
		if( hillAcceleration != null && !HILL_ACCELERATION_FORTRAN.equals(hillAcceleration) && !HILL_ACCELERATION_REMOTO.equals(hillAcceleration) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.hillAcceleration", "the "
           + "acceleration of the Hill muscle is \"remoto\" (that of the original) or \"fortran\""));
		this.hillAcceleration = HILL_ACCELERATION_REMOTO.equals(hillAcceleration) ? null : hillAcceleration;
	}

	public Double getMomentArmScale() {
		return momentArmScale;
	}
	public void setMomentArmScale(Double scale) {
		if( scale != null && !(scale > 0 && scale <= MOMENT_ARM_SCALE_MAX) )
			throw new IllegalArgumentException(br.remoto.core.text.Texts.text("motorUnit.momentArmScale", "the scale of "
           + "the moment arm is more than 0 and at most 3 (1 is the arm of the original)"));
		this.momentArmScale = scale == null || scale == 1 ? null : scale;
	}

	/** The largest scale of the moment arm. */
	public static final double MOMENT_ARM_SCALE_MAX = 3;

	/** The acceleration of the Hill muscle of ReMoto_AIDP, (F_T − F·cos α)/(m·cos α). */
	public static final String HILL_ACCELERATION_FORTRAN = "fortran";
	/** The acceleration of the Hill muscle of the original, the default. */
	public static final String HILL_ACCELERATION_REMOTO = "remoto";

	/** The activation of the Hill muscle of ReMoto_AIDP, with the twitch of Raikova. */
	public static final String HILL_RAIKOVA = "raikova";
	/** The activation of the Hill muscle of the original, with the twitch of second order. */
	public static final String HILL_SOCDS = "socds";

	/** The MUAP of the Fortran ReMoto, with its normalization and its draws per unit. */
	public static final String MUAP_FORTRAN = "fortran";
	/** The MUAP of the original, the default. */
	public static final String MUAP_REMOTO = "remoto";

	public MotorUnitVO()
	{
	}

	public double getAmpEMG1() {
		return ampEMG1;
	}
	public void setAmpEMG1(double ampEMG1) {
		this.ampEMG1 = ampEMG1;
	}
	public double getAmpEMG2() {
		return ampEMG2;
	}
	public void setAmpEMG2(double ampEMG2) {
		this.ampEMG2 = ampEMG2;
	}
	public double getContractionTime1() {
		return contractionTime1;
	}
	public void setContractionTime1(double contractionTime1) {
		this.contractionTime1 = contractionTime1;
	}
	public double getContractionTime2() {
		return contractionTime2;
	}
	public void setContractionTime2(double contractionTime2) {
		this.contractionTime2 = contractionTime2;
	}
	public double getLambdaEMG1() {
		return lambdaEMG1;
	}
	public void setLambdaEMG1(double lambdaEMG1) {
		this.lambdaEMG1 = lambdaEMG1;
	}
	public double getLambdaEMG2() {
		return lambdaEMG2;
	}
	public void setLambdaEMG2(double lambdaEMG2) {
		this.lambdaEMG2 = lambdaEMG2;
	}
	public double getTwitchTension1() {
		return twitchTension1;
	}
	public void setTwitchTension1(double twitchTension1) {
		this.twitchTension1 = twitchTension1;
	}
	public double getTwitchTension2() {
		return twitchTension2;
	}
	public void setTwitchTension2(double twitchTension2) {
		this.twitchTension2 = twitchTension2;
	}
	public String getType() {
		return type;
	}
	public void setType(String type) {
		this.type = type;
	}
	public boolean isActive() {
		return active;
	}
	public void setActive(boolean active) {
		this.active = active;
	}
	public String getCdNucleus() {
		return cdNucleus;
	}
	public void setCdNucleus(String cdNucleus) {
		this.cdNucleus = cdNucleus;
	}
	public double getMaxTension1() {
		return maxTension1;
	}
	public void setMaxTension1(double maxTension1) {
		this.maxTension1 = maxTension1;
	}
	public double getMaxTension2() {
		return maxTension2;
	}
	public void setMaxTension2(double maxTension2) {
		this.maxTension2 = maxTension2;
	}

	public double getTwitchTension1Raikova() {
		return twitchTension1Raikova;
	}

	public void setTwitchTension1Raikova(double twitchTension1Raikova) {
		this.twitchTension1Raikova = twitchTension1Raikova;
	}

	public double getTwitchTension2Raikova() {
		return twitchTension2Raikova;
	}

	public void setTwitchTension2Raikova(double twitchTension2Raikova) {
		this.twitchTension2Raikova = twitchTension2Raikova;
	}

	public double getContractionTime1Raikova() {
		return contractionTime1Raikova;
	}

	public void setContractionTime1Raikova(double contractionTime1Raikova) {
		this.contractionTime1Raikova = contractionTime1Raikova;
	}

	public double getContractionTime2Raikova() {
		return contractionTime2Raikova;
	}

	public void setContractionTime2Raikova(double contractionTime2Raikova) {
		this.contractionTime2Raikova = contractionTime2Raikova;
	}

	public double getHalfRelaxationTimeRaikova1() {
		return halfRelaxationTimeRaikova1;
	}

	public void setHalfRelaxationTimeRaikova1(double halfRelaxationTimeRaikova1) {
		this.halfRelaxationTimeRaikova1 = halfRelaxationTimeRaikova1;
	}

	public double getHalfRelaxationTimeRaikova2() {
		return halfRelaxationTimeRaikova2;
	}

	public void setHalfRelaxationTimeRaikova2(double halfRelaxationTimeRaikova2) {
		this.halfRelaxationTimeRaikova2 = halfRelaxationTimeRaikova2;
	}

	public double getb1() {
		return b1;
	}

	public void setb1(double b1) {
		this.b1 = b1;
	}

	public double getb2() {
		return b2;
	}

	public void setb2(double b2) {
		this.b2 = b2;
	}

	public double gettwTet1() {
		return twTet1;
	}

	public void settwTet1(double twTet1) {
		this.twTet1 = twTet1;
	}

	public double gettwTet2() {
		return twTet2;
	}

	public void settwTet2(double twTet2) {
		this.twTet2 = twTet2;
	}

	public double getbRaikova1() {
		return bRaikova1;
	}

	public void setbRaikova1(double bRaikova1) {
		this.bRaikova1 = bRaikova1;
	}

	public double getbRaikova2() {
		return bRaikova2;
	}

	public void setbRaikova2(double bRaikova2) {
		this.bRaikova2 = bRaikova2;
	}

	public double gettwTetRaikova1() {
		return twTetRaikova1;
	}

	public void settwTetRaikova1(double twTetRaikova1) {
		this.twTetRaikova1 = twTetRaikova1;
	}

	public double gettwTetRaikova2() {
		return twTetRaikova2;
	}

	public void settwTetRaikova2(double twTetRaikova2) {
		this.twTetRaikova2 = twTetRaikova2;
	}
}

