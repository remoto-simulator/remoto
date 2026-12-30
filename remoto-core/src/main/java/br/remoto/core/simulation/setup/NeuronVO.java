package br.remoto.core.simulation.setup;

import br.remoto.core.model.random.Gradient;
import br.remoto.core.text.Texts;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.neuron.NeuronProperties;

//Modified in 05-10-11 by L. A. Elias

public class NeuronVO extends NeuronProperties implements Comparable
{

	/** Reinnervation: every unit that stays adopts the same share, the rule of issue #91 (the default). */
	public static final String REINNERVATION_UNIFORM = "uniform";

	/**
	 * Reinnervation: the fibers of each lost unit go to eight units that stay, drawn at random and
	 * ranked by size, as in the model of Sleutjes et al. (2023, J Neural Eng 20:056039), issue #122.
	 */
	public static final String REINNERVATION_NEIGHBORS = "neighbors";

	/** Fasciculations: the ectopic discharges start at the terminal of the axon, in the muscle (the default, issue #129). */
	public static final String FASCICULATION_DISTAL = "distal";

	/** Fasciculations: the ectopic discharges start at the soma end of the axon, and fire the soma (issue #129). */
	public static final String FASCICULATION_PROXIMAL = "proximal";

	/**
	 * The highest rate of fasciculations of a motoneuron, in Hz, far above any measured; it keeps the
	 * draws of a step few.
	 */
	public static final double FASCICULATION_MAX_HZ = 100;

	/** The highest exponent of the weight of the tract synapses by size (issue #159). */
	public static final double TRACT_SIZE_WEIGHT_MAX = 4;

	/** The widest spread of the delays drawn for the synapses of a tract (ms, issue #166). */
	public static final double TRACT_SYNAPTIC_DELAY_MAX = 20;

	private static final long serialVersionUID = 1L;

	// Variable properties
	private double threshold1;
	private double threshold2;
	private double thresholdCa1;
	private double thresholdCa2;
	private double axonThreshold1;
	private double axonThreshold2;
	private double axonVelocity1;
	private double axonVelocity2;

	// Neural tracts properties
	protected double mean;
	protected double std;
	protected int order;
	protected String distribution;

	// Afferent fibers: the order of the gamma process of the receptor-driven firing, not stored by
	// the original DAO (in the scenario settings, "afferentGammaOrder"); 0 = the original (25, 30, 400)
	protected int gammaOrder;

	// Descending tracts: the points of the "series" modulation (time [ms] and value alternated), not
	// stored by the original DAO (in the scenario settings, "tractSeries")
	protected double[] rateSeries;

	// Descending tracts: the order of the gamma process over time (time [ms] and order alternated),
	// which the original did not have (in the scenario settings, "tractOrderSeries", issue #89);
	// null = the order of the Std for the whole run
	protected double[] orderSeries;

	// Descending tracts: the spike trains given in place of those of the gamma process, one per axon,
	// each with times (ms) from 0 that only go forward, which the original did not have (in the
	// scenario settings, "tractSpikeTrains", issue #106); null = the generator fires, as in the original
	protected double[][] spikeTrains;

	// Motoneurons: the fraction of the axons of the pool whose conduction is blocked, counted from the
	// slowest one (in the scenario settings, "axonConductionBlock"); 0 = none, as in the original
	protected double blockedAxons;

	// Motoneurons: the stretch of the axons of the pool where the conduction block sits and where
	// they all conduct at a fraction of their velocity, in m from the end plate along the nerve (in
	// the scenario settings, "axonSegment", issue #126); null = no stretch, the block holds along
	// the whole axon, as in the original
	protected br.remoto.core.model.neuron.AxonSegment axonSegment;

	// Motoneurons: the fraction of the pool that was lost, counted from the largest motoneuron down
	// (in the scenario settings, "motoneuronLoss"); 0 = none, as in the original
	protected double motoneuronLoss;

	// Motoneurons: the fraction of the fibers of the lost motoneurons that the ones that stay adopt
	// (in the scenario settings, "reinnervation"); 0 = none, as in the original
	protected double reinnervation;

	// Motoneurons: how the fibers of the lost motoneurons are shared among the ones that stay (in the
	// scenario settings, "reinnervationRule", issue #122); null = the same factor for every unit that
	// stays (REINNERVATION_UNIFORM), as in issue #91
	protected String reinnervationRule;

	// Motoneurons: the probability that an antidromic invasion of the soma sends a discharge back
	// down the axon, the F wave (in the scenario settings, "recurrentDischarge", issue #125); 0 =
	// never, as in the original
	protected double recurrentDischarge;

	// Motoneurons: the mean rate, in Hz, of the ectopic discharges of each motoneuron, the
	// fasciculations (in the scenario settings, "fasciculationRate", issue #129); 0 = none, as in the
	// original
	protected double fasciculationRate;

	// Motoneurons: where those discharges start (in the scenario settings, "fasciculationOrigin",
	// issue #129); null = at the terminal of the axon (FASCICULATION_DISTAL)
	protected String fasciculationOrigin;

	// Motoneurons: the exponent k of the weight of the synapses of the descending tracts by the size of
	// the motoneuron (in the scenario settings, "tractSizeWeight", issue #159): a synapse on a
	// motoneuron of input resistance Rn weighs max(1, (Rn of the last S unit of the pool / Rn)^k), so
	// the S units keep their weight and the FR and FF units get more as they grow; 0 = every synapse
	// weighs 1, as in the original
	protected double tractSizeWeight;

	// Motoneurons: the exponent k of the weight of the synapses of the Ia afferents by the size of the
	// motoneuron (in the scenario settings, "iaSizeWeight", issue #249): a synapse on a motoneuron of
	// input resistance Rn weighs (Rn / Rn of the last S unit of the pool)^k; 0 = every synapse weighs 1,
	// as in the original
	protected double iaSizeWeight;

	// Tracts: the spread of the delays of their synapses on the motoneurons (in the scenario settings,
	// "tractSynapticDelay", issue #166): each synapse gets the delay of its type plus a number drawn
	// once, uniform from 0 to this spread (ms); 0 = every synapse has the delay of its type, as in the
	// original
	protected double synapticDelaySpread;

	// Afferents: the fraction of the fibers of the type that was lost, counted from the largest
	// fiber down (in the scenario settings, "afferentLoss"); 0 = none, as in the original
	protected double afferentLoss;

	// Motoneurons: the factor that scales the persistent currents of the pool together, the
	// modulation by the monoamines of the brainstem (in the scenario settings,
	// "persistentModulation"); 1 = none, as in the original
	protected double persistentModulation = 1.0;

	// Motoneuron pools and afferents: the truncated Gaussian of the conduction velocities of the
	// axons, {mean, sd, min, max} in m/s, drawn as in the Fortran ReMoto for demyelinating diseases
	// (in the scenario settings, "axonVelocityDistribution", issue #86); null = the velocities of
	// the original, linear along each type
	protected double[] velocityDistribution;

	/**
	 * Motoneurons, continuous-kinetics membrane: the maximal conductance of the somatic persistent
	 * sodium at the first and at the last motoneuron of the pool (mS/cm²). It is the range of the
	 * parameter set that the MyoGen simulator calls NERLab, 0.00043 to 0.00067 S/cm² (section 43 of
	 * the model notes), which grades it along the whole pool; by default it runs along the pool here too
	 * ({@link #persistentSodiumAlongThePool}). Until engine {@code gnp1} each type ran over the whole
	 * range, so it started over at the first motoneuron of each type (issue #79).
	 */
	public static final double PERSISTENT_SODIUM_FIRST = 0.43;
	public static final double PERSISTENT_SODIUM_LAST = 0.67;

	// Motoneurons, continuous-kinetics membrane: the persistent sodium from the first to the last of
	// the type (mS/cm²; in the scenario settings, "persistentSodium"); the pulse membrane has none.
	// Not a number until the loader puts the default there, where the type starts and ends in the pool
	protected double persistentSodium1 = Double.NaN;
	protected double persistentSodium2 = Double.NaN;

	/**
	 * Motoneurons, continuous-kinetics membrane: the default potential at which the opening rate of
	 * the slow potassium gate is half its maximum (mV above the reference of the gates), the value
	 * of the MyoGen simulator, where the equations of the membrane come from (section 43 of the model
	 * notes), which the engine had fixed in the code (issue #90).
	 */
	public static final double SLOW_POTASSIUM_ACTIVATION = 55.0;

	// Motoneurons, continuous-kinetics membrane: the half-activation of the slow potassium from the
	// first to the last of the type (mV; in the scenario settings, "slowPotassiumActivation"); the
	// pulse membrane does not read it
	protected double slowPotassiumActivation1 = SLOW_POTASSIUM_ACTIVATION;
	protected double slowPotassiumActivation2 = SLOW_POTASSIUM_ACTIVATION;

	// Pool properties
	protected int quantity;

	// Electrotonic properties
	private double ri;
	private double cm;
	private double rmDend1;
	private double rmDend2;
	private double rmSoma1;
	private double rmSoma2;

	// Geometrical properties
	private double ddend1;
	private double ddend2;
	private double ldend1;
	private double ldend2;
	private double dsoma1;
	private double dsoma2;
	private double lsoma1;
	private double lsoma2;
	private double totalArea;

	// Ionic conductances
	private ConductanceVO gNaVO = new ConductanceVO();
	private ConductanceVO gKsVO = new ConductanceVO();
	private ConductanceVO gKfVO = new ConductanceVO();
	private ConductanceVO gCaVO = new ConductanceVO();

	// For pulse based conductances
	private ConductanceVO gNaMVO = new ConductanceVO();
	private ConductanceVO gNaHVO = new ConductanceVO();
	private ConductanceVO gKNVO = new ConductanceVO();
	private ConductanceVO gKQVO = new ConductanceVO();
	private ConductanceVO gCaPVO = new ConductanceVO();

	// For modulating signals
    private String cdSignal;
    private String modType;
    private double ini;
    private double fin;
    private double amp;
    private double freq;
    private double width;
    private double delay;
    private double modFreq;
    private double modFactor;

	protected String cdNerve;
	protected String nameNucleus;

	public NeuronVO()
	{
		indexStoreVm1 = -1;
		indexStoreVm2 = -1;
	}

	// -------------------------
	// Gk specific gets and sets

	public String getCategoryType()
	{
		if( ReMoto.ALL.equals(type) || ReMoto.ALL.equals(category) )
			return ReMoto.ALL;
		else if( ReMoto.ACTIVE.equals(type) || ReMoto.ACTIVE.equals(category) )
			return ReMoto.ACTIVE;

		return category + " " + type;
	}

	public String getCategoryTypeForSynapse()
	{
		if( ReMoto.ALL.equals(type) || ReMoto.ALL.equals(category) )
			return ReMoto.ALL;
		else if( ReMoto.ACTIVE.equals(type) || ReMoto.ACTIVE.equals(category) )
			return ReMoto.ACTIVE;

		if( category.equals( ReMoto.Noise ) )
			return convertName( type, false );

		return category + " " + convertName( type, false );
	}

	public String getTractName()
	{
		return convertName( type, true );
	}

	public static String convertName(String name, boolean completeName)
	{
		if( completeName == true )
		{
			if( name.equals( ReMoto.CM_ext ) )
				return ReMoto.completeName_CM_ext;
			else if( name.equals( ReMoto.RBE_ext ) )
				return ReMoto.completeName_RBE_ext;
			else if( name.equals( ReMoto.RBI_ext ) )
				return ReMoto.completeName_RBI_ext;
			else if( name.equals( ReMoto.CM_flex ) )
				return ReMoto.completeName_CM_flex;
			else if( name.equals( ReMoto.RBE_flex ) )
				return ReMoto.completeName_RBE_flex;
			else if( name.equals( ReMoto.RBI_flex ) )
				return ReMoto.completeName_RBI_flex;
			else if( name.equals( ReMoto.NoiseExcitatoryMN ) )
				return ReMoto.completeName_NoiseExcitatoryMN;
			else if( name.equals( ReMoto.NoiseInhibitoryMN ) )
				return ReMoto.completeName_NoiseInhibitoryMN;
			else if( name.equals( ReMoto.NoiseExcitatoryRC ) )
				return ReMoto.completeName_NoiseExcitatoryRC;
			else if( name.equals( ReMoto.NoiseInhibitoryRC ) )
				return ReMoto.completeName_NoiseInhibitoryRC;
		}
		else
		{
			if( name.equals( ReMoto.CM_ext ) )
				return ReMoto.name_CM_ext;
			else if( name.equals( ReMoto.RBE_ext ) )
				return ReMoto.name_RBE_ext;
			else if( name.equals( ReMoto.RBI_ext ) )
				return ReMoto.name_RBI_ext;
			else if( name.equals( ReMoto.CM_flex ) )
				return ReMoto.name_CM_flex;
			else if( name.equals( ReMoto.RBE_flex ) )
				return ReMoto.name_RBE_flex;
			else if( name.equals( ReMoto.RBI_flex ) )
				return ReMoto.name_RBI_flex;
			else if( name.equals( ReMoto.NoiseExcitatoryMN ) )
				return ReMoto.name_NoiseExcitatoryMN;
			else if( name.equals( ReMoto.NoiseInhibitoryMN ) )
				return ReMoto.name_NoiseInhibitoryMN;
			else if( name.equals( ReMoto.NoiseExcitatoryRC ) )
				return ReMoto.name_NoiseExcitatoryRC;
			else if( name.equals( ReMoto.NoiseInhibitoryRC ) )
				return ReMoto.name_NoiseInhibitoryRC;
		}

		return name;
	}

	/** The indexes as set by the user; -1 is the default (the first and the middle neuron of the type). */
	public int[] storedIndexes()
	{
		return new int[] { indexStoreVm1, indexStoreVm2 };
	}

	public int getIndexStoreVm1()
	{
		if( indexStoreVm1 < 1 )
		{
			return 1;
		}
		else if( indexStoreVm1 > quantity )
		{
			return quantity;
		}
		else
			return indexStoreVm1;
	}

	public int getIndexStoreVm2()
	{
		if( indexStoreVm2 < 1 )
		{
			if( quantity % 2 == 0 )
				return quantity / 2;
			else
				return quantity / 2 + 1;
		}
		else if( indexStoreVm1 > quantity )
		{
			return quantity;
		}
		else
			return indexStoreVm2;
	}

	public int compareTo(Object arg0)
	{
		NeuronVO intern = this;
		NeuronVO extern  = (NeuronVO)arg0;

		return intern.getType().compareTo( extern.getType() );
	}

	public ConductanceVO getGKfVO() {
		return gKfVO;
	}
	public void setGKfVO(ConductanceVO kfVO) {
		gKfVO = kfVO;
	}
	public ConductanceVO getGKNVO() {
		return gKNVO;
	}
	public void setGKNVO(ConductanceVO gknvo) {
		gKNVO = gknvo;
	}
	public ConductanceVO getGKQVO() {
		return gKQVO;
	}
	public void setGKQVO(ConductanceVO gkqvo) {
		gKQVO = gkqvo;
	}
	public ConductanceVO getGKsVO() {
		return gKsVO;
	}
	public void setGKsVO(ConductanceVO ksVO) {
		gKsVO = ksVO;
	}
	public ConductanceVO getGNaHVO() {
		return gNaHVO;
	}
	public void setGNaHVO(ConductanceVO naHVO) {
		gNaHVO = naHVO;
	}
	public ConductanceVO getGNaMVO() {
		return gNaMVO;
	}
	public void setGNaMVO(ConductanceVO naMVO) {
		gNaMVO = naMVO;
	}
	public ConductanceVO getGNaVO() {
		return gNaVO;
	}
	public void setGNaVO(ConductanceVO naVO) {
		gNaVO = naVO;
	}
	public ConductanceVO getGCaPVO() {
		return gCaPVO;
	}
	public void setGCaPVO(ConductanceVO caPVO) {
		gCaPVO = caPVO;
	}
	public ConductanceVO getGCaVO() {
		return gCaVO;
	}
	public void setGCaVO(ConductanceVO caVO) {
		gCaVO = caVO;
	}
	public double getAxonThreshold1() {
		return axonThreshold1;
	}
	public double getDelay() {
		return delay;
	}

	public void setDelay(double delay) {
		this.delay = delay;
	}

	public void setAxonThreshold1(double axonThreshold1) {
		this.axonThreshold1 = axonThreshold1;
	}
	public double getAxonThreshold2() {
		return axonThreshold2;
	}
	public void setAxonThreshold2(double axonThreshold2) {
		this.axonThreshold2 = axonThreshold2;
	}
	public double getAxonVelocity1() {
		return axonVelocity1;
	}
	public void setAxonVelocity1(double axonVelocity1) {
		this.axonVelocity1 = axonVelocity1;
	}
	public double getAxonVelocity2() {
		return axonVelocity2;
	}
	public void setAxonVelocity2(double axonVelocity2) {
		this.axonVelocity2 = axonVelocity2;
	}

	public double getThresholdCa1() {
		return thresholdCa1;
	}
	public void setThresholdCa1(double thresholdCa1) {
		this.thresholdCa1 = thresholdCa1;
	}
	public double getThresholdCa2() {
		return thresholdCa2;
	}
	public void setThresholdCa2(double thresholdCa2) {
		this.thresholdCa2 = thresholdCa2;
	}
	public int getQuantity() {
		return quantity;
	}
	public void setQuantity(int quantity) {
		this.quantity = quantity;
	}
	public double getCm() {
		return cm;
	}
	public void setCm(double cm) {
		this.cm = cm;
	}
	public double getRi() {
		return ri;
	}
	public void setRi(double ri) {
		this.ri = ri;
	}
	public String getDistribution() {
		return distribution;
	}
	public void setDistribution(String distribution) {
		this.distribution = distribution;
	}
	public double getMean() {
		return mean;
	}
	public void setMean(double mean) {
		this.mean = mean;
	}
	public double getStd() {
		return std;
	}
	/** The points of the "series" modulation as text ("0 20; 1000 40"), for the editor. */
	public String getRateSeries() {
		return br.remoto.core.model.signal.Modulation.formatSeries(rateSeries);
	}
	public void setRateSeries(String text) {
		this.rateSeries = br.remoto.core.model.signal.Modulation.parseSeries(text);
	}
	public double[] getRateSeriesPoints() {
		return rateSeries;
	}
	public void setRateSeriesPoints(double[] points) {
		if( points != null )
			br.remoto.core.model.signal.Modulation.checkSeries(points);
		this.rateSeries = points;
	}
	public double[] getOrderSeriesPoints() {
		return orderSeries == null ? null : orderSeries.clone();
	}
	public void setOrderSeriesPoints(double[] points) {
		if( points != null )
		{
			boolean valid = points.length >= 2 && points.length % 2 == 0;
			for( int i = 0; valid && i < points.length; i += 2 )
				valid = Double.isFinite(points[i]) && points[i + 1] > 0 && Double.isFinite(points[i + 1])
						&& (i == 0 || points[i] >= points[i - 2]);
			if( !valid )
				throw new IllegalArgumentException(Texts.text("neuron.orderSeries", "the series of orders is a list of pairs "
            + "[time, order], with times that do not go back and positive orders"));
		}
		this.orderSeries = points == null ? null : points.clone();
	}
	/** Whether spike trains were given to this tract in place of those of its generator. */
	public boolean hasSpikeTrains() {
		return spikeTrains != null;
	}
	/** The number of trains given, or 0 when there are none. */
	public int getSpikeTrainCount() {
		return spikeTrains == null ? 0 : spikeTrains.length;
	}
	/** The spike times (ms) given to one axon, a copy; the axon must be below {@link #getSpikeTrainCount()}. */
	public double[] getSpikeTrain(int axon) {
		return spikeTrains[axon].clone();
	}
	/** Every train given, a copy, or null. */
	public double[][] getSpikeTrains() {
		if( spikeTrains == null )
			return null;
		double[][] copy = new double[spikeTrains.length][];
		for( int i = 0; i < spikeTrains.length; i++ )
			copy[i] = spikeTrains[i].clone();
		return copy;
	}
	public void setSpikeTrains(double[][] trains) {
		double[][] copy = null;
		if( trains != null )
		{
			copy = new double[trains.length][];
			for( int i = 0; i < trains.length; i++ )
			{
				double[] train = trains[i];
				boolean valid = train != null;
				for( int k = 0; valid && k < train.length; k++ )
					valid = Double.isFinite(train[k]) && train[k] >= 0 && (k == 0 || train[k] > train[k - 1]);
				if( !valid )
					throw new IllegalArgumentException(Texts.text("neuron.spikeTrains", "each train is a list of times (ms) "
             + "from 0 that only go forward"));
				copy[i] = train.clone();
			}
		}
		this.spikeTrains = copy;
	}
	public int getGammaOrder() {
		return gammaOrder;
	}
	public void setGammaOrder(int gammaOrder) {
		if( gammaOrder < 0 )
			throw new IllegalArgumentException(Texts.text("neuron.gammaOrder", "the gamma order must be 0 (the original) "
           + "or positive"));
		this.gammaOrder = gammaOrder;
	}
	public double getBlockedAxons() {
		return blockedAxons;
	}
	public void setBlockedAxons(double blockedAxons) {
		if( blockedAxons < 0 || blockedAxons > 1 )
			throw new IllegalArgumentException(Texts.text("neuron.blockedAxons", "the blocked fraction goes from 0 (none) "
           + "to 1 (the whole pool)"));
		this.blockedAxons = blockedAxons;
	}
	public br.remoto.core.model.neuron.AxonSegment getAxonSegment() {
		return axonSegment;
	}
	public void setAxonSegment(br.remoto.core.model.neuron.AxonSegment axonSegment) {
		this.axonSegment = axonSegment;
	}
	public double getPersistentSodium1() {
		return persistentSodium1;
	}
	public void setPersistentSodium1(double persistentSodium1) {
		this.persistentSodium1 = persistentSodium(persistentSodium1);
	}
	public double getPersistentSodium2() {
		return persistentSodium2;
	}
	public void setPersistentSodium2(double persistentSodium2) {
		this.persistentSodium2 = persistentSodium(persistentSodium2);
	}
	/**
	 * The default persistent sodium of the motoneuron at {@code position} in its pool, counted from 0,
	 * in mS/cm²: from {@link #PERSISTENT_SODIUM_FIRST} at the first to {@link #PERSISTENT_SODIUM_LAST}
	 * at the last, linear in the position. The pool is the S, the FR and the FF of a nucleus, in this
	 * order, which is the order of the index of the motoneurons in it. The source grades it along a
	 * curve; the interpolation is linear, like every other per-unit parameter of the ReMoto, until the
	 * comparison of the f-I curve says whether the shape matters.
	 */
	public static double persistentSodiumAlongThePool(int position, int poolSize) {
		if( poolSize < 2 )
			return PERSISTENT_SODIUM_FIRST;
		return Gradient.linear(PERSISTENT_SODIUM_FIRST, PERSISTENT_SODIUM_LAST, (double) position / (poolSize - 1));
	}

	/**
	 * Puts the default persistent sodium in the ends this type has not set: those of the positions
	 * where the type starts and ends in its pool. A type that sets both ends keeps them.
	 *
	 * @param first    the position of the first motoneuron of the type in the pool, counted from 0
	 * @param poolSize the motoneurons of the pool, S, FR and FF
	 */
	public void fillPersistentSodium(int first, int poolSize) {
		if( Double.isNaN(persistentSodium1) )
			persistentSodium1 = persistentSodiumAlongThePool(first, poolSize);
		if( Double.isNaN(persistentSodium2) )
			persistentSodium2 = persistentSodiumAlongThePool(first + Math.max(quantity - 1, 0), poolSize);
	}
	private static double persistentSodium(double value) {
		if( !(value >= 0) || Double.isInfinite(value) )
			throw new IllegalArgumentException(Texts.text("neuron.persistentSodium", "the persistent sodium conductance "
           + "is a number equal to or greater than zero"));
		return value;
	}
	public double getSlowPotassiumActivation1() {
		return slowPotassiumActivation1;
	}
	public void setSlowPotassiumActivation1(double slowPotassiumActivation1) {
		this.slowPotassiumActivation1 = slowPotassiumActivation(slowPotassiumActivation1);
	}
	public double getSlowPotassiumActivation2() {
		return slowPotassiumActivation2;
	}
	public void setSlowPotassiumActivation2(double slowPotassiumActivation2) {
		this.slowPotassiumActivation2 = slowPotassiumActivation(slowPotassiumActivation2);
	}
	/** Whether the half-activation of the slow potassium of this type is the default one, which the settings do not store. */
	public boolean hasDefaultSlowPotassiumActivation() {
		return slowPotassiumActivation1 == SLOW_POTASSIUM_ACTIVATION && slowPotassiumActivation2 == SLOW_POTASSIUM_ACTIVATION;
	}
	private static double slowPotassiumActivation(double value) {
		if( Double.isNaN(value) || Double.isInfinite(value) )
			throw new IllegalArgumentException(Texts.text("neuron.slowPotassiumActivation", "the activation potential of "
           + "the slow potassium is a number"));
		return value;
	}
	public double getMotoneuronLoss() {
		return motoneuronLoss;
	}
	public void setMotoneuronLoss(double motoneuronLoss) {
		if( !(motoneuronLoss >= 0 && motoneuronLoss <= 1) )
			throw new IllegalArgumentException(Texts.text("neuron.motoneuronLoss", "the lost fraction goes from 0 (none) "
           + "to 1 (the whole pool)"));
		this.motoneuronLoss = motoneuronLoss;
	}
	public double getReinnervation() {
		return reinnervation;
	}
	public void setReinnervation(double reinnervation) {
		if( !(reinnervation >= 0 && reinnervation <= 1) )
			throw new IllegalArgumentException(Texts.text("neuron.reinnervation", "the reinnervated fraction goes from 0 "
           + "(none) to 1 (every fiber of the lost ones)"));
		this.reinnervation = reinnervation;
	}
	/** The rule of the reinnervation: null for {@link #REINNERVATION_UNIFORM}, or {@link #REINNERVATION_NEIGHBORS}. */
	public String getReinnervationRule() {
		return reinnervationRule;
	}
	public void setReinnervationRule(String reinnervationRule) {
		if( reinnervationRule != null && !REINNERVATION_UNIFORM.equals(reinnervationRule)
				&& !REINNERVATION_NEIGHBORS.equals(reinnervationRule) )
			throw new IllegalArgumentException(Texts.text("neuron.reinnervationRule", "the rule of the reinnervation is "
           + "\"uniform\" (the same factor in every unit) or \"neighbors\""));
		this.reinnervationRule = REINNERVATION_UNIFORM.equals(reinnervationRule) ? null : reinnervationRule;
	}
	public double getRecurrentDischarge() {
		return recurrentDischarge;
	}
	public void setRecurrentDischarge(double recurrentDischarge) {
		if( !(recurrentDischarge >= 0 && recurrentDischarge <= 1) )
			throw new IllegalArgumentException(Texts.text("neuron.recurrentDischarge", "the probability of the recurrent "
           + "discharge goes from 0 (never, no F wave) to 1 (at every invasion)"));
		this.recurrentDischarge = recurrentDischarge;
	}
	public double getFasciculationRate() {
		return fasciculationRate;
	}
	public void setFasciculationRate(double fasciculationRate) {
		if( !(fasciculationRate >= 0 && fasciculationRate <= FASCICULATION_MAX_HZ) )
			throw new IllegalArgumentException(Texts.text("neuron.fasciculationRate", "the rate of the fasciculations of "
           + "each motoneuron goes from 0 (none) to 100 Hz"));
		this.fasciculationRate = fasciculationRate;
	}
	public String getFasciculationOrigin() {
		return fasciculationOrigin;
	}
	public void setFasciculationOrigin(String fasciculationOrigin) {
		if( fasciculationOrigin != null && !FASCICULATION_DISTAL.equals(fasciculationOrigin)
				&& !FASCICULATION_PROXIMAL.equals(fasciculationOrigin) )
			throw new IllegalArgumentException(Texts.text("neuron.fasciculationOrigin", "the fasciculations start at the "
           + "terminal of the axon (\"distal\") or at its soma end (\"proximal\")"));
		this.fasciculationOrigin = FASCICULATION_DISTAL.equals(fasciculationOrigin) ? null : fasciculationOrigin;
	}
	public double getTractSizeWeight() {
		return tractSizeWeight;
	}
	public void setTractSizeWeight(double tractSizeWeight) {
		if( !(tractSizeWeight >= 0 && tractSizeWeight <= TRACT_SIZE_WEIGHT_MAX) )
			throw new IllegalArgumentException(Texts.text("neuron.tractSizeWeight", "the exponent of the weight of the "
           + "tract by size goes from 0 (none, as in the original) to 4"));
		this.tractSizeWeight = tractSizeWeight;
	}
	public double getIaSizeWeight() {
		return iaSizeWeight;
	}
	public void setIaSizeWeight(double iaSizeWeight) {
		if( !(iaSizeWeight >= 0 && iaSizeWeight <= TRACT_SIZE_WEIGHT_MAX) )
			throw new IllegalArgumentException(Texts.text("neuron.iaSizeWeight", "the exponent of the weight of the "
           + "Ia synapses by size goes from 0 (none, as in the original) to 4"));
		this.iaSizeWeight = iaSizeWeight;
	}
	public double getSynapticDelaySpread() {
		return synapticDelaySpread;
	}
	public void setSynapticDelaySpread(double synapticDelaySpread) {
		if( !(synapticDelaySpread >= 0 && synapticDelaySpread <= TRACT_SYNAPTIC_DELAY_MAX) )
			throw new IllegalArgumentException(Texts.text("neuron.synapticDelaySpread", "the spread of the delays of the "
           + "synapses of the tract goes from 0 (none, as in the original) to 20 ms"));
		this.synapticDelaySpread = synapticDelaySpread;
	}
	public double getAfferentLoss() {
		return afferentLoss;
	}
	public void setAfferentLoss(double afferentLoss) {
		if( !(afferentLoss >= 0 && afferentLoss <= 1) )
			throw new IllegalArgumentException(Texts.text("neuron.afferentLoss", "the lost fraction goes from 0 (none) to "
           + "1 (every fiber of the type)"));
		this.afferentLoss = afferentLoss;
	}
	public double getPersistentModulation() {
		return persistentModulation;
	}
	public void setPersistentModulation(double persistentModulation) {
		if( !(persistentModulation >= 0 && Double.isFinite(persistentModulation)) )
			throw new IllegalArgumentException(Texts.text("neuron.persistentModulation", "the factor of the persistent "
           + "currents goes from 0 (none) up; 1 leaves them as they are"));
		this.persistentModulation = persistentModulation;
	}
	/** {mean, sd, min, max} of the truncated Gaussian of the axon velocities (m/s), or null. */
	public double[] getVelocityDistribution() {
		return velocityDistribution == null ? null : velocityDistribution.clone();
	}
	public void setVelocityDistribution(double mean, double sd, double min, double max) {
		try {
			br.remoto.core.model.random.TruncatedGaussian.check(mean, sd, min, max);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException(Texts.text("neuron.velocityDistribution", "the truncated Gaussian of the "
           + "velocities needs a positive standard deviation, a minimum below the maximum and the window within "
           + "six standard deviations of the mean"), e);
		}
		this.velocityDistribution = new double[] {mean, sd, min, max};
	}
	public void clearVelocityDistribution() {
		this.velocityDistribution = null;
	}
	public void setStd(double std) {
		this.std = std;
	}
	public String getCdNerve() {
		return cdNerve;
	}
	public void setCdNerve(String nerve) {
		this.cdNerve = nerve;
	}
	public String getNameNucleus() {
		return nameNucleus;
	}
	public void setNameNucleus(String nameNucleus) {
		this.nameNucleus = nameNucleus;
	}
	public double getTotalArea() {
		return totalArea;
	}
	public void setTotalArea(double totalArea) {
		this.totalArea = totalArea;
	}

	public double getDdend1() {
		return ddend1;
	}

	public void setDdend1(double ddend1) {
		this.ddend1 = ddend1;
	}

	public double getDdend2() {
		return ddend2;
	}

	public void setDdend2(double ddend2) {
		this.ddend2 = ddend2;
	}

	public double getDsoma1() {
		return dsoma1;
	}

	public void setDsoma1(double dsoma1) {
		this.dsoma1 = dsoma1;
	}

	public double getDsoma2() {
		return dsoma2;
	}

	public void setDsoma2(double dsoma2) {
		this.dsoma2 = dsoma2;
	}

	public double getLdend1() {
		return ldend1;
	}

	public void setLdend1(double ldend1) {
		this.ldend1 = ldend1;
	}

	public double getLdend2() {
		return ldend2;
	}

	public void setLdend2(double ldend2) {
		this.ldend2 = ldend2;
	}

	public double getLsoma1() {
		return lsoma1;
	}

	public void setLsoma1(double lsoma1) {
		this.lsoma1 = lsoma1;
	}

	public double getLsoma2() {
		return lsoma2;
	}

	public void setLsoma2(double lsoma2) {
		this.lsoma2 = lsoma2;
	}

	public double getRmDend1() {
		return rmDend1;
	}

	public void setRmDend1(double rmDend1) {
		this.rmDend1 = rmDend1;
	}

	public double getRmDend2() {
		return rmDend2;
	}

	public void setRmDend2(double rmDend2) {
		this.rmDend2 = rmDend2;
	}

	public double getRmSoma1() {
		return rmSoma1;
	}

	public void setRmSoma1(double rmSoma1) {
		this.rmSoma1 = rmSoma1;
	}

	public double getRmSoma2() {
		return rmSoma2;
	}

	public void setRmSoma2(double rmSoma2) {
		this.rmSoma2 = rmSoma2;
	}

	public double getAmp() {
		return amp;
	}

	public void setAmp(double amp) {
		this.amp = amp;
	}

	public String getCdSignal() {
		return cdSignal;
	}

	public void setCdSignal(String cdSignal) {
		this.cdSignal = cdSignal;
	}

	public double getFreq() {
		return freq;
	}

	public void setModFreq(double modFreq) {
		this.modFreq = modFreq;
	}

	public double getModFreq() {
		return modFreq;
	}

	public void setModFactor(double modFactor) {
		this.modFactor = modFactor;
	}

	public double getModFactor() {
		return modFactor;
	}

	public void setFreq(double freq) {
		this.freq = freq;
	}

	public String getModType() {
		return modType;
	}

	public void setModType(String type) {
		this.modType = type;
	}

	public double getWidth() {
		return width;
	}

	public void setWidth(double width) {
		this.width = width;
	}

	public double getFin() {
		return fin;
	}

	public void setFin(double fin) {
		this.fin = fin;
	}

	public double getIni() {
		return ini;
	}

	public void setIni(double ini) {
		this.ini = ini;
	}

	public double getThreshold1() {
		return threshold1;
	}

	public void setThreshold1(double threshold1) {
		this.threshold1 = threshold1;
	}

	public double getThreshold2() {
		return threshold2;
	}

	public void setThreshold2(double threshold2) {
		this.threshold2 = threshold2;
	}

	public int getOrder() {
		return order;
	}

	public void setOrder(int order) {
		this.order = order;
	}
}
