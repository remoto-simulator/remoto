package br.remoto.core.simulation.neuron;

import br.remoto.core.model.neuron.AfferentFiber;
import br.remoto.core.model.neuron.ThresholdFluctuation;
import br.remoto.core.simulation.Nerve;
import br.remoto.core.simulation.proprioceptor.GolgiTendonOrgan;
import br.remoto.core.simulation.proprioceptor.MuscleSpindle;
import br.remoto.core.simulation.setup.NeuronVO;

/**
 * An afferent fiber of the original model (Ia, II, Ib): identity, receptor and spike train. The
 * axon (stimulation by the nerve, firing driven by the spindle or the tendon organ, conduction to
 * the spinal cord) is br.remoto.core.model.neuron.AfferentFiber.
 */
public class SensoryFiber extends Neuron
{
	private static final long serialVersionUID = 1L;

	protected Nerve nerve;

	protected GolgiTendonOrgan gto;
	protected MuscleSpindle spindle;

	private final AfferentFiber fiber;

	/**
	 * Whether this fiber was lost from its type (scenario settings "afferentLoss", issue #107). A
	 * lost fiber is built and updated like the others, so it takes the same random draws and the
	 * fibers that stay are those of the type without the loss, but its spikes go nowhere: they
	 * reach no synapse and are not recorded.
	 */
	private boolean lost;

	/** The fluctuation of the threshold of the axon (issue #127); null: one threshold for the whole run. */
	private ThresholdFluctuation fluctuation;

	public SensoryFiber(NeuronVO neu, int index, Miscellaneous misc)
	{
		super(neu, index, misc);

		this.fiber = new AfferentFiber(AfferentFiber.Kind.of( getType() ), misc, t -> {
			if( lost )
				return;
			propagateSpike(t);
			terminalSpikeTrain.add( Double.valueOf(t) );
		}, Math.max(0, neu.getGammaOrder()));

		reset();
	}

	/** The axon of this fiber, in br.remoto.core.model.neuron. */
	public AfferentFiber fiber()
	{
		return fiber;
	}

	public void reset()
	{
		super.reset();

		fiber.reset();
	}

	public void ensureCapacity(int size)
	{
		super.ensureCapacity(size);

		fiber.ensureCapacity(size);
	}

	public void atualize(double t)
	{
		try
		{
			// Propagate spike to all post-synaptic neurons
			fiber.deliver(t);

			// A node of Ranvier at the stimulus site, when the nerve uses them
			if( nerve.isActive() && nerve.usesAxonNodes() && fiber.axonNode() == null )
				fiber.useAxonNode(nerve.nodeCelsius());

			// Stimulation by the nerve and firing driven by the receptor
			double stimulus = nerve.getSensoryIntensity();
			fiber.generate(t, fluctuation == null ? stimulus : fluctuation.seen(stimulus, nerve.getStimuli()));
		}
		catch (RuntimeException e)
		{
			throw new IllegalStateException("Error while atualizing AF: " + cd + ": " + e.getMessage(), e);
		}
	}

	/** Spikes at the stimulus point of the axon (ms): stimulus-evoked and receptor-driven; none if lost. */
	public double[] getAxonSpikeTimes()
	{
		return lost ? new double[0] : fiber.axonSpikeTimes();
	}

	public boolean isLost() {
		return lost;
	}

	public void setLost(boolean lost) {
		this.lost = lost;
	}

	public void setLatency(double axonVelocity, double stimulusSpinalDistance, double stimulusEndPlateDistance)
	{
		fiber.setLatency(axonVelocity, stimulusSpinalDistance, stimulusEndPlateDistance);
	}

	public void setAxonThreshold(double axonThreshold) {
		super.setAxonThreshold(axonThreshold);
		fiber.setAxonThreshold(axonThreshold);
	}

	/** The fluctuation of the threshold of the axon from one stimulus to the next; null for none. */
	public void setThresholdFluctuation(ThresholdFluctuation fluctuation) {
		this.fluctuation = fluctuation;
	}

	public Nerve getNerve() {
		return nerve;
	}

	public void setNerve(Nerve nerve) {
		this.nerve = nerve;
	}

	// Ib fibers fire with the tendon organ
	public void setGTO(GolgiTendonOrgan golgiTendonOrgan) {
		gto = golgiTendonOrgan;

		if( fiber.kind() == AfferentFiber.Kind.IB )
			fiber.setFiringRate( gto == null ? null : gto::getIbFiringRate );
	}

	// Ia and II fibers fire with the spindle
	public void setSpindle(MuscleSpindle spindle) {
		this.spindle = spindle;

		if( fiber.kind() == AfferentFiber.Kind.IA )
			fiber.setFiringRate( spindle == null ? null : spindle::getIaFiringRate );
		else if( fiber.kind() == AfferentFiber.Kind.II )
			fiber.setFiringRate( spindle == null ? null : spindle::getIIFiringRate );
	}

	public double getRecruitmentThreshold() {
		return fiber.recruitmentThreshold();
	}

	public void setRecruitmentThreshold(double recruitmentThreshold) {
		fiber.setRecruitmentThreshold(recruitmentThreshold);
	}
}
