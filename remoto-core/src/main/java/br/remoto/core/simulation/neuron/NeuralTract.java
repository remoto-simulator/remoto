package br.remoto.core.simulation.neuron;

import br.remoto.core.model.tract.TractSpikeGenerator;
import br.remoto.core.simulation.ModulatingSignal;
import br.remoto.core.simulation.setup.NeuronVO;

/**
 * A descending tract or a noise source of the original model: identity and spike train. The
 * spikes come from br.remoto.core.model.tract.TractSpikeGenerator, modulated by the signal of the
 * tract, or, for a descending tract given spike trains (scenario settings "tractSpikeTrains", issue
 * #106), from the train of its axon. The generator then still runs and takes its draws, so that the
 * random sequence of the rest of the run does not move, but its spikes, the record of its reset and
 * its mean interval are left out.
 *
 * @author RRCisi
 */
public class NeuralTract extends Neuron
{
	private static final long serialVersionUID = 1L;

	// Noises have no signal of their own: this one never modulates
	protected ModulatingSignal signal = new ModulatingSignal();

	private final TractSpikeGenerator generator;

	// The spike times (ms) given to this axon, or null; the next one to deliver; half a step
	private final double[] givenTrain;
	private int nextGiven;
	private final double halfStep;

	// The first tract of each type keeps the mean interval it used at each step (ISI mean value
	// of the results screen): with a random modulation, it cannot be recomputed afterwards
	private final boolean recordsMean;
	private double[] meanTimes = new double[0];
	private double[] meanValues = new double[0];
	private int meanCount;

	// The nucleus of the neuron a noise was made for (issue #168): the noise reaches the neuron
	// of that nucleus with its index, and no other. Null for a descending tract
	private String targetNucleus;

	public NeuralTract(NeuronVO neu, int index, Miscellaneous misc, boolean createSignal)
	{
		super(neu, index, misc);

		if( createSignal && neu.hasSpikeTrains() )
		{
			if( index >= neu.getSpikeTrainCount() )
				throw new IllegalArgumentException( br.remoto.core.engine.legacy.LegacySettings.trainCountMessage(
						neu.getCdNucleus() + ":" + neu.getType(), neu.getQuantity(), neu.getSpikeTrainCount() ) );
			this.givenTrain = neu.getSpikeTrain( index );
		}
		else
			this.givenTrain = null;
		this.halfStep = misc.getStep() / 2;

		this.recordsMean = givenTrain == null && index == 0 && br.remoto.core.simulation.ReMoto.TR.equals( neu.getCategory() );

		if( createSignal == true )
		{
			signal = new ModulatingSignal();

			signal.setAmp( neu.getAmp() );
			signal.setCdSignal( neu.getCdSignal() );
			signal.setFreq( neu.getFreq() );
			signal.setModFreq( neu.getModFreq() );
			signal.setTini( neu.getIni() );
			signal.setTfin( neu.getFin() );
			signal.setModType( neu.getModType() );
			signal.setWidth( neu.getWidth() );
			signal.setDelay( neu.getDelay() );
			signal.setModFactor( neu.getModFactor() );
			signal.setSeries( neu.getRateSeriesPoints() );
		}

		this.generator = new TractSpikeGenerator(
				TractSpikeGenerator.Distribution.of( neu.getDistribution() ),
				neu.getMean(), neu.getStd(), signal.modulation(),
				"rate".equals( signal.getModType() ), misc.getStep(),
				new TractSpikeGenerator.Output()
				{
					public void fire(double t)
					{
						if( givenTrain == null )
							propagateSpike(t);
					}

					public void record(double t)
					{
						if( givenTrain == null )
							terminalSpikeTrain.add( Double.valueOf(t) );
					}

					public void unrecordFirst()
					{
						if( givenTrain == null )
							terminalSpikeTrain.remove(0);
					}

					public void mean(double t, double mean)
					{
						if( recordsMean )
							recordMean(t, mean);
					}
				},
				createSignal ? neu.getOrderSeriesPoints() : null);

		reset();
	}

	public void reset()
	{
		super.reset();

		meanCount = 0;
		nextGiven = 0;

		generator.reset();
	}

	private void recordMean(double t, double mean)
	{
		if( meanCount == meanTimes.length )
		{
			int size = Math.max(1024, meanCount * 2);
			meanTimes = java.util.Arrays.copyOf(meanTimes, size);
			meanValues = java.util.Arrays.copyOf(meanValues, size);
		}
		meanTimes[meanCount] = t;
		meanValues[meanCount] = mean;
		meanCount++;
	}

	/** The nucleus of the neuron this noise was made for, or null for a descending tract. */
	public String getTargetNucleus() {
		return targetNucleus;
	}

	public void setTargetNucleus(String targetNucleus) {
		this.targetNucleus = targetNucleus;
	}

	/** Whether this tract kept the mean interval it used (the first tract of each type). */
	public boolean isRecordingMean() {
		return recordsMean;
	}

	/** Instants (ms) at which the generator evaluated the mean interval. */
	public double[] getMeanTimes() {
		return java.util.Arrays.copyOf(meanTimes, meanCount);
	}

	/** The mean interval (ms) used at each of those instants. */
	public double[] getMeanValues() {
		return java.util.Arrays.copyOf(meanValues, meanCount);
	}

	public void atualize(double t)
	{
		try
		{
			generator.step(t);

			// the spikes given up to half a step ahead go out now, at the time of the step, as the
			// generator would fire them
			while( givenTrain != null && nextGiven < givenTrain.length && givenTrain[nextGiven] <= t + halfStep )
			{
				nextGiven++;
				propagateSpike(t);
				terminalSpikeTrain.add( Double.valueOf(t) );
			}
		}
		catch (RuntimeException e)
		{
			throw new IllegalStateException("Error while atualizing TR: " + cd + ": " + e.getMessage(), e);
		}
	}

	/** Whether this tract fires the spike trains it was given instead of those of its generator. */
	public boolean firesGivenTrain() {
		return givenTrain != null;
	}

	public double meanValue(double time)
	{
		return generator.meanValue(time);
	}

	public ModulatingSignal getSignal() {
		return signal;
	}
}
