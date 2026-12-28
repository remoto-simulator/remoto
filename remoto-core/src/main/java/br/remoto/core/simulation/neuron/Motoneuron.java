package br.remoto.core.simulation.neuron;

import java.util.ArrayList;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.neuron.ContinuousMotoneuronMembrane;
import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.neuron.MotoneuronMembraneModel;
import br.remoto.core.model.neuron.AxonNode;
import br.remoto.core.model.neuron.AxonSegment;
import br.remoto.core.model.neuron.ThresholdFluctuation;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.simulation.Nerve;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.util.Signal;

/**
 * A motoneuron of the original model: identity, spike trains and the axon (stimulation by the
 * nerve, conduction latencies, collision of antidromic and orthodromic spikes). The two
 * compartment membrane is br.remoto.core.model.neuron.MotoneuronMembrane.
 */
public class Motoneuron extends SpinalNeuron
{
	private static final long serialVersionUID = 1L;

	protected double tAxonSpike;

	protected double latencyStimulusSpinal;
	protected double latencyStimulusEndPlate;
	protected double latencySpinalEndPlate;

	// The conduction block in one stretch of the axon (scenario settings "axonSegment", issue #126):
	// a spike of a blocked axon that would cross the stretch stops there, on its way between the
	// point of the stimulus and the spinal cord or between it and the end plate. Both false
	// without the setting, and the block of the whole axon is that of the original
	protected boolean blockedToSpinal;
	protected boolean blockedToEndPlate;

	protected ArrayList orthodromicSpikeTrain;
	protected ArrayList antidromicSpikeTrain;

	protected int indexAntidromicSpike;
	protected int indexOrthodromicSpike;

	protected Miscellaneous misc;

	protected Nerve nerve;

	// The node of Ranvier at the stimulus site, when the nerve uses them (created at the first step)
	private AxonNode axonNode;

	/** The membrane, of the family the scenario chose; the pulse one is the default. */
	private final MotoneuronMembraneModel membrane;

	/**
	 * Lost from the pool (scenario settings "motoneuronLoss", issue #80): the motoneuron is built
	 * like the others, with the same draws, so that the units that stay are the same with and
	 * without the loss, but it is not updated. It never fires, at the soma or at the axon, so it
	 * makes no twitch and no MUAP, excites no Renshaw cell and does not answer the stimulus of the
	 * nerve; the signals it stores stay at rest.
	 */
	private boolean lost;

	/**
	 * The F wave (scenario settings "recurrentDischarge", issue #125): the probability that an
	 * antidromic invasion of the soma sends a discharge back down the axon, and the generator of its
	 * own that draws it, derived from the seed of the run, so that its draws change no other number
	 * of the simulation. 0 and null: the invasion stops at the soma, as in the original.
	 */
	private double recurrentDischarge;
	private java.util.Random backfiring;

	/**
	 * The time from the antidromic invasion of the soma to the departure of the recurrent discharge
	 * down the axon, the turnaround of the F wave: the 1 ms that the conduction velocity of the F
	 * wave subtracts, never measured directly in humans (Fisher, 2007, ScientificWorldJournal
	 * 7:144), and close to the shortest interval, 1.05 to 1.35 ms, between the two impulses that a
	 * re-excited motoneuron of the cat sends down its axon (Gogan, Gustafsson, Jankowska and
	 * Tyc-Dumont, 1984, J Physiol 350:81).
	 */
	public static final double TURNAROUND_MS = 1.0;

	/**
	 * Fasciculations (scenario settings "fasciculationRate" and "fasciculationOrigin", issue #129):
	 * the mean rate, in Hz, of the ectopic discharges of this motoneuron, which come at random, as a
	 * Poisson process, and the generator of its own that draws their intervals, derived from the seed
	 * of the run, so that its draws change no other number of the simulation. 0 and null: no
	 * discharge, as in the original.
	 */
	private double fasciculationRate;
	private java.util.Random fasciculating;

	/**
	 * Where the ectopic discharges start: at the soma end of the axon when true, where they fire the
	 * soma and go down the axon as a spike of the soma does; at the terminal of the axon, in the
	 * muscle, when false, where they reach the muscle at once and go up the whole axon to the soma.
	 */
	private boolean fasciculationProximal;

	/** The time of the next ectopic discharge; NaN until the first step draws it. */
	private double tFasciculation = Double.NaN;

	/**
	 * The ectopic discharges of the terminal on their way up the stretch between the end plate and
	 * the point of the stimulus, by the time they left the terminal, the oldest first: on reaching the
	 * point of the stimulus they go on to the soma as a spike of the stimulus does, and a spike on its
	 * way down that stretch meets the oldest of them, and both stop. Null without fasciculations.
	 */
	private ArrayList ectopicSpikeTrain;

	/** The fluctuation of the threshold of the axon (issue #127); null: one threshold for the whole run. */
	private ThresholdFluctuation fluctuation;

	public Motoneuron(NeuronVO neu, int index, int indexCategory, Miscellaneous misc)
	{
		super(neu, index, misc);

		this.index = indexCategory;
		this.misc = misc;
		if( !ReMoto.MOTONEURON_MODELS.contains(misc.getMotoneuronModel()) )
			throw ReMoto.unknownModel("cdMotoneuronModel", misc.getMotoneuronModel(), ReMoto.MOTONEURON_MODELS);
		this.membrane = ReMoto.mnModelContinuous.equals(misc.getMotoneuronModel())
				? new ContinuousMotoneuronMembrane(misc)
				: new MotoneuronMembrane(misc);

		reset();
	}

	/**
	 * The membrane as the simulation sees it. The field keeps the concrete type because the
	 * calcium pulse channel below belongs to the original formulation, not to the contract.
	 */
	public MotoneuronMembraneModel membrane()
	{
		return membrane;
	}

	public void reset()
	{
		super.reset();

		tAxonSpike = -ReMoto.T_MAX;

		if( orthodromicSpikeTrain != null )
			orthodromicSpikeTrain.clear();
		else
			orthodromicSpikeTrain = new ArrayList();

		if( antidromicSpikeTrain != null )
			antidromicSpikeTrain.clear();
		else
			antidromicSpikeTrain = new ArrayList();

		indexAntidromicSpike = 0;
		indexOrthodromicSpike = 0;

		tFasciculation = Double.NaN;
		if( ectopicSpikeTrain != null )
			ectopicSpikeTrain.clear();
	}

	protected void injectionChanged()
	{
		if( current == null )
		{
			membrane.setInjection(null, null);
			return;
		}

		boolean soma = ReMoto.somaCompartment.equals( current.getCompartment() );
		boolean dendrite = ReMoto.dendriteCompartment.equals( current.getCompartment() );

		membrane.setInjection(soma ? injection() : null, dendrite ? injection() : null);
	}

	public void atualize(double t)
	{
		if( lost )
		{
			super.atualize(t);
			if( storedSignals )
				signalStore.add( ReMoto.gCa, membrane.calciumConductance(), t );
			for( SynapseGroup g : new SynapseGroup[] { membrane.dendExcit(), membrane.dendInhib(), membrane.somaExcit(), membrane.somaInhib() } )
				if( g != null )
					g.discardReceived();
			return;
		}

		try
		{
			super.atualize(t);

			// Store signals as marked
			if( storedSignals == true )
			{
				signalStore.add( ReMoto.gCa, membrane.calciumConductance(), t );
			}

			atualizeDendrite(t);
			atualizeSoma(t);
			atualizeAfterMembrane(t);
		}
		catch (RuntimeException e)
		{
			throw new IllegalStateException("Error while atualizing MN: " + cd + ": " + e.getMessage(), e);
		}
	}

	/**
	 * Whether a step of this motoneuron is only that of the membrane, as long as its nerve is not active and it does
	 * not fire: nothing to store, to inject or to draw, and no spike in the axon ({@link NeuronLoop}, issue #254).
	 */
	boolean onlyMembrane()
	{
		return !lost && !storedSignals && current == null && fasciculating == null
				&& indexAntidromicSpike >= antidromicSpikeTrain.size()
				&& indexOrthodromicSpike >= orthodromicSpikeTrain.size();
	}

	/** The error of a step of the membrane that was made outside {@link #atualize}, with the same message. */
	IllegalStateException failed(String where, RuntimeException e)
	{
		IllegalStateException step = new IllegalStateException(where + e.getMessage(), e);
		return new IllegalStateException("Error while atualizing MN: " + cd + ": " + step.getMessage(), step);
	}

	/** The part of a step that comes after the membrane: the axon, and the spikes that go up and down it. */
	void atualizeAfterMembrane(double t)
	{
		// before the stimulus, so that a discharge that passes the point of the stimulus in this
		// step leaves the axon there refractory to it (issue #129)
		if( fasciculating != null )
			fasciculate(t);
		atualizeAxon(t);

		double tAntidromicSpike = ReMoto.T_MAX;
		double tOrthodromicSpike = -ReMoto.T_MAX;

		// Verify antidromic propagation of axonal spikes and collision
		if( indexAntidromicSpike < antidromicSpikeTrain.size() )
		{
			tAntidromicSpike = ((Double)antidromicSpikeTrain.get(indexAntidromicSpike)).doubleValue();

			if( t > tAntidromicSpike + latencyStimulusSpinal )
			{
				// Verify collision between soma spike and axon spike
				if( t - membrane.tSomaSpike() >= miscellaneous.getMnSomaRefractoryPeriod() - ReMoto.T_TOLERANCE )
				{
					addSomaSpike(t);

					// The recurrent discharge, the F wave (issue #125): it leaves the soma after the
					// turnaround and goes down the axon as a spike of the soma does, with the same
					// collisions; without the option nothing is drawn
					if( backfiring != null && backfiring.nextDouble() < recurrentDischarge )
						addOrthodromicSpike( t + TURNAROUND_MS );
				}

				indexAntidromicSpike++;
			}
		}

		// Verify orthodromic propagation of soma spikes and collision
		if( indexOrthodromicSpike < orthodromicSpikeTrain.size() )
		{
			tOrthodromicSpike = ((Double)orthodromicSpikeTrain.get(indexOrthodromicSpike)).doubleValue();

			if( t > tOrthodromicSpike + latencyStimulusSpinal )
			{
				// Verify collision between soma spike and axon spike
				if( t - tAxonSpike >= miscellaneous.getMnAxonRefractoryPeriod() - ReMoto.T_TOLERANCE )
				{
					addAxonSpike(t);
				}

				indexOrthodromicSpike++;
			}
		}

		// Verify collision in the middle of the axon
		if( Math.abs( tAntidromicSpike - tOrthodromicSpike ) < latencyStimulusSpinal )
		{
			// Increase indexes in order to collide both spikes
			indexAntidromicSpike++;
			indexOrthodromicSpike++;
		}
	}

	protected void atualizeDendrite(double t)
	{
		try
		{
			membrane.stepDendrite(t);
		}
		catch (RuntimeException e)
		{
			throw new IllegalStateException("MN.atualizeDendrite: " + e.getMessage(), e);
		}
	}

	protected void atualizeSoma(double t)
	{
		try
		{
			// Verify soma spike generation
			if( membrane.stepSoma(t) )
			{
				somaFired();
			}

			// Verify PIC activation
			membrane.checkPersistentInwardCurrent(t);
		}
		catch (RuntimeException e)
		{
			throw new IllegalStateException("MN.atualizeSoma: " + e.getMessage(), e);
		}
	}

	/** The soma fired in the step just made: the spike goes down the axon. */
	void somaFired()
	{
		// o instante interpolado, e não o da grade: ver Membrane.somaSpikeTime
		double tSpike = membrane.somaSpikeTime();
		addSomaSpike(tSpike);
		if( !blockedToSpinal )
			orthodromicSpikeTrain.add( new Double(tSpike) );
	}

	public void atualizeAxon(double t)
	{
		if( nerve == null || nerve.isActive() == false )
			return;

		// A node of Ranvier at the stimulus site: the model decides when the axon fires
		if( nerve.usesAxonNodes() )
		{
			if( axonNode == null )
				axonNode = new AxonNode(AxonNode.Kind.MOTOR, miscellaneous.step(), Math.max(axonThreshold, 1e-9), nerve.nodeCelsius());

			if( axonNode.step(seen(nerve.getIntensity())) )
			{
				addAxonSpike(t);
				if( !blockedToSpinal )
					antidromicSpikeTrain.add( new Double(t) );
			}
			return;
		}

		// Verify axon spike generation
		// Verify colision between axon and soma spikes
		if( seen(nerve.getMotorIntensity()) > axonThreshold &&
			t - tAxonSpike > miscellaneous.getMnAxonRefractoryPeriod() )
		{
			addAxonSpike(t);
			if( !blockedToSpinal )
				antidromicSpikeTrain.add( new Double(t) );
		}
	}

	/** The stimulus as this axon meets it: as it is without a fluctuation of the threshold. */
	private double seen(double intensity)
	{
		return fluctuation == null ? intensity : fluctuation.seen(intensity, nerve.getStimuli());
	}

	/** The fluctuation of the threshold of the axon from one stimulus to the next; null for none. */
	public void setThresholdFluctuation(ThresholdFluctuation fluctuation)
	{
		this.fluctuation = fluctuation;
	}

	/**
	 * Puts a spike that leaves the soma at {@code tSpike} in the train that goes down the axon, in
	 * the order of time, after the spikes already sent: the recurrent discharge leaves after the
	 * turnaround, and a spike of the soma may come in between when the refractory period of the soma
	 * is shorter than it.
	 */
	private void addOrthodromicSpike(double tSpike)
	{
		int i = orthodromicSpikeTrain.size();
		while( i > indexOrthodromicSpike && ((Double)orthodromicSpikeTrain.get(i - 1)).doubleValue() > tSpike )
			i--;
		orthodromicSpikeTrain.add( i, Double.valueOf(tSpike) );
	}

	public void addDendritePIC(double t)
	{
		membrane.startPersistentInwardCurrent(t);
	}

	public void addSomaSpike(double t)
	{
		membrane.fireSoma(t);
		somaSpikeTrain.add(new Double(t));

		propagateSpike(t);
	}

	public void addAxonSpike(double t)
	{
		tAxonSpike = t;

		// The spike goes down the stretch to the end plate, where the oldest ectopic discharge on its
		// way up meets it, and both stop (issue #129)
		if( ectopicSpikeTrain != null && !ectopicSpikeTrain.isEmpty() )
		{
			ectopicSpikeTrain.remove(0);
			return;
		}

		if( !blockedToEndPlate )
			terminalSpikeTrain.add(new Double(t + latencyStimulusEndPlate));
	}

	/**
	 * The ectopic discharges of this step (issue #129). Those of the terminal that reach the point of
	 * the stimulus leave the axon there refractory, as a spike of the stimulus does, and go on to the
	 * soma by its train, with its collisions and, with the F wave, its recurrent discharge. Then, when
	 * the time of the next discharge has come, it fires, unless the place where it starts is still
	 * refractory, and the interval to the next one is drawn.
	 */
	private void fasciculate(double t)
	{
		while( !ectopicSpikeTrain.isEmpty() )
		{
			double tPoint = ((Double)ectopicSpikeTrain.get(0)).doubleValue() + latencyStimulusEndPlate;
			if( t < tPoint - ReMoto.T_TOLERANCE )
				break;
			ectopicSpikeTrain.remove(0);
			tAxonSpike = tPoint;
			if( !blockedToSpinal )
				antidromicSpikeTrain.add( Double.valueOf(tPoint) );
		}

		if( Double.isNaN(tFasciculation) )
			tFasciculation = t + fasciculationInterval();

		while( t >= tFasciculation - ReMoto.T_TOLERANCE )
		{
			if( fasciculationProximal )
				fireProximal(t);
			else
				fireDistal(t);
			tFasciculation += fasciculationInterval();
		}
	}

	/** The interval to the next ectopic discharge, in ms: exponential, of mean 1000 / rate. */
	private double fasciculationInterval()
	{
		return -StrictMath.log(1.0 - fasciculating.nextDouble()) * 1000.0 / fasciculationRate;
	}

	/**
	 * An ectopic discharge at the soma end of the axon: unless the soma is refractory, it fires the
	 * soma and goes down the axon as a spike of the soma does.
	 */
	private void fireProximal(double t)
	{
		if( t - membrane.tSomaSpike() < miscellaneous.getMnSomaRefractoryPeriod() - ReMoto.T_TOLERANCE )
			return;
		addSomaSpike(t);
		if( !blockedToSpinal )
			addOrthodromicSpike(t);
	}

	/**
	 * An ectopic discharge at the terminal of the axon: unless the terminal is refractory after the
	 * last spike that reached it, it reaches the muscle at once and goes up the axon. A spike on its
	 * way down to the terminal meets it, and both stop there: the muscle gets the discharge in the
	 * place of that spike, and nothing goes up.
	 */
	private void fireDistal(double t)
	{
		int coming = terminalSpikeTrain.size();
		while( coming > 0 && ((Double)terminalSpikeTrain.get(coming - 1)).doubleValue() > t + ReMoto.T_TOLERANCE )
			coming--;

		if( coming > 0 && t - ((Double)terminalSpikeTrain.get(coming - 1)).doubleValue()
				< miscellaneous.getMnAxonRefractoryPeriod() - ReMoto.T_TOLERANCE )
			return;

		if( coming < terminalSpikeTrain.size() )
		{
			terminalSpikeTrain.set( coming, Double.valueOf(t) );
			return;
		}

		terminalSpikeTrain.add( Double.valueOf(t) );
		if( !blockedToEndPlate )
			ectopicSpikeTrain.add( Double.valueOf(t) );
	}

	public void setLatencies(double  axonVelocity, double stimulusSpinalDistance, double stimulusEndPlateDistance)
	{
		if( axonVelocity < 0.01 )
			axonVelocity = 0.01;

		latencyStimulusSpinal = (stimulusSpinalDistance/axonVelocity) * 1000.0;
		latencyStimulusEndPlate = (stimulusEndPlateDistance/axonVelocity) * 1000.0;
		latencySpinalEndPlate = ((stimulusSpinalDistance + stimulusEndPlateDistance)/axonVelocity) * 1000.0;

		latencyStimulusSpinal = Math.round(latencyStimulusSpinal/misc.getStep())*misc.getStep();
		latencyStimulusEndPlate = Math.round(latencyStimulusEndPlate/misc.getStep())*misc.getStep();
		latencySpinalEndPlate = Math.round(latencySpinalEndPlate/misc.getStep())*misc.getStep();
	}

	/**
	 * The latencies of an axon with a stretch of its own (scenario settings "axonSegment", issue
	 * #126): the time of each way is the length outside the stretch at {@code axonVelocity} plus
	 * the length inside at the velocity of the stretch, rounded to the step as in
	 * {@link #setLatencies(double, double, double)}. A {@code blocked} axon conducts at its own
	 * velocity outside the stretch, and a spike of it that would cross the stretch stops there: the
	 * spike of the stimulus does not reach the soma, nor the muscle, when the stretch lies on that
	 * way, and the spike of the soma does not get past it. Its latencies are the times the spike
	 * would take, were it not stopped.
	 *
	 * @param segment the stretch, in m from the end plate along the nerve, which ends at the spinal
	 *                entry, {@code stimulusEndPlateDistance + stimulusSpinalDistance} from it
	 */
	public void setLatencies(double axonVelocity, double stimulusSpinalDistance, double stimulusEndPlateDistance,
			AxonSegment segment, boolean blocked)
	{
		if( axonVelocity < 0.01 )
			axonVelocity = 0.01;

		double stimulus = stimulusEndPlateDistance;
		double spinal = stimulusEndPlateDistance + stimulusSpinalDistance;

		latencyStimulusSpinal = segment.conductionMs(stimulus, spinal, axonVelocity);
		latencyStimulusEndPlate = segment.conductionMs(0, stimulus, axonVelocity);
		latencySpinalEndPlate = segment.conductionMs(0, spinal, axonVelocity);

		latencyStimulusSpinal = Math.round(latencyStimulusSpinal/misc.getStep())*misc.getStep();
		latencyStimulusEndPlate = Math.round(latencyStimulusEndPlate/misc.getStep())*misc.getStep();
		latencySpinalEndPlate = Math.round(latencySpinalEndPlate/misc.getStep())*misc.getStep();

		blockedToSpinal = blocked && segment.blocks(stimulus, spinal);
		blockedToEndPlate = blocked && segment.blocks(0, stimulus);
	}

	/** Whether a spike of the stimulus is stopped on its way to the soma (scenario settings "axonSegment", issue #126). */
	public boolean isBlockedToSpinal()
	{
		return blockedToSpinal;
	}

	/** Whether a spike of the stimulus is stopped on its way to the muscle (scenario settings "axonSegment", issue #126). */
	public boolean isBlockedToEndPlate()
	{
		return blockedToEndPlate;
	}

	public double getLatencySpinalEndPlate() {
		return latencySpinalEndPlate;
	}

	public void setLatencySpinalEndPlate(double latencySpinalEndPlate) {
		this.latencySpinalEndPlate = latencySpinalEndPlate;
	}

	public double getLatencyStimulusEndPlate() {
		return latencyStimulusEndPlate;
	}

	public void setLatencyStimulusEndPlate(double latencyStimulusEndPlate) {
		this.latencyStimulusEndPlate = latencyStimulusEndPlate;
	}

	public double getLatencyStimulusSpinal() {
		return latencyStimulusSpinal;
	}

	public void setLatencyStimulusSpinal(double latencyStimulusSpinal) {
		this.latencyStimulusSpinal = latencyStimulusSpinal;
	}

	public double getAxonThreshold() {
		return axonThreshold;
	}

	public void setAxonThreshold(double axonThreshold) {
		this.axonThreshold = axonThreshold;
	}

	public Nerve getNerve() {
		return nerve;
	}

	public void setNerve(Nerve nerve) {
		this.nerve = nerve;
	}

	public boolean isLost() {
		return lost;
	}

	public void setLost(boolean lost) {
		this.lost = lost;
	}

	public double getRecurrentDischarge() {
		return recurrentDischarge;
	}

	/**
	 * The F wave of this motoneuron (issue #125): {@code probability} of a recurrent discharge at each
	 * antidromic invasion of the soma, drawn from {@code draws}; 0 or a null generator turn it off.
	 */
	public void setRecurrentDischarge(double probability, java.util.Random draws) {
		this.recurrentDischarge = probability;
		this.backfiring = probability > 0 ? draws : null;
	}

	public double getFasciculationRate() {
		return fasciculationRate;
	}

	public boolean isFasciculationProximal() {
		return fasciculationProximal;
	}

	/**
	 * The fasciculations of this motoneuron (issue #129): ectopic discharges at {@code rate} Hz, a
	 * Poisson process whose intervals {@code draws} gives, at the soma end of the axon when
	 * {@code proximal} and at its terminal otherwise; a rate of 0 or a null generator turn them off.
	 */
	public void setFasciculation(double rate, boolean proximal, java.util.Random draws) {
		boolean on = rate > 0 && draws != null;
		this.fasciculationRate = on ? rate : 0;
		this.fasciculationProximal = proximal;
		this.fasciculating = on ? draws : null;
		this.ectopicSpikeTrain = on ? new ArrayList() : null;
		this.tFasciculation = Double.NaN;
	}

	/** The calcium pulse channel, when the membrane is the pulse one; null otherwise. */
	public PulseChannel getGCa() {
		return membrane instanceof MotoneuronMembrane m ? m.ca() : null;
	}

	public void setGCa(PulseChannel gCa){
		if( membrane instanceof MotoneuronMembrane m )
			m.setCa(gCa);
	}
}
