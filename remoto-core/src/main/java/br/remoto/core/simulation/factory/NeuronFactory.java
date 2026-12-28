package br.remoto.core.simulation.factory;

import br.remoto.core.model.random.Draws;
import br.remoto.core.model.random.Gradient;
import br.remoto.core.model.random.Rng;
import br.remoto.core.model.neuron.Temperature;

import java.util.List;

import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.channel.GatedChannel;
import br.remoto.core.model.channel.SodiumChannel;
import br.remoto.core.model.neuron.ContinuousMotoneuronMembrane;
import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.simulation.neuron.Interneuron;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.SensoryFiber;
import br.remoto.core.simulation.neuron.SpinalNeuron;
import br.remoto.core.simulation.neuron.Miscellaneous;
import br.remoto.core.model.random.TruncatedGaussian;
import br.remoto.core.simulation.setup.ConductanceVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.util.ElectroCalculation;

public class NeuronFactory
{
	// The velocities of each pool, drawn once for all its neurons
	private final java.util.Map<String, double[]> velocities = new java.util.HashMap<>();

	/**
	 * The stretch of the axons of a pool (scenario settings "axonSegment", issue #126), which has to
	 * lie on the nerve: from the end plate to the spinal entry, {@code length} m from it.
	 */
	private static br.remoto.core.model.neuron.AxonSegment segment(NeuronVO pool, double length)
	{
		br.remoto.core.model.neuron.AxonSegment segment = pool.getAxonSegment();
		if( segment.to() > length + 1e-12 )
			throw new IllegalArgumentException("axonSegment." + pool.getCdNucleus() + ": the stretch ends at "
					+ segment.to() + " m from the end plate, past the spinal entry, at " + length + " m");
		return segment;
	}

	private double[] velocities(String pool, int size, double[] d)
	{
		String key = pool + "|" + size + "|" + java.util.Arrays.toString(d);
		// With a seed of the subject (issue #123) the velocities follow it; without one, the fixed seed
		java.util.Random subject = Rng.subjectGenerator( "velocity " + pool );
		return velocities.computeIfAbsent( key, k -> subject == null
				? TruncatedGaussian.sorted( size, d[0], d[1], d[2], d[3] )
				: TruncatedGaussian.sorted( subject, size, d[0], d[1], d[2], d[3] ) );
	}

	public Neuron create(List listNucleus, Configuration conf, Miscellaneous misc, NeuronVO reference, NeuronVO referenceS, NeuronVO referenceFR, NeuronVO referenceFF, int index)
	{
		// Bias is used for properties that have two values
		double bias = Gradient.MIDDLE;

		if( reference.getQuantity() > 1 )
			bias = (double)(index)/(double)(reference.getQuantity() - 1);

		// Verify which category of neuron will be created
		if( reference.getCategory().equals( ReMoto.AF ) )
		{
			SensoryFiber sf = new SensoryFiber(reference, index, misc);

			String distribution = ReMoto.gradualGaussian;

			double axonVelocity = 0;
			double stimulusSpinalDistance = conf.getNerve( reference.getCdNerve() ).getStimulusSpinalEntry();
			double stimulusEndPlateDistance = conf.getNerve( reference.getCdNerve() ).getStimulusEndPlate();

			double recruitmentThreshold = 0;

			if(sf.getType().equals("Ia")){
				recruitmentThreshold = Gradient.linear(conf.getInitialRecruitmentThresholdIa(), conf.getFinalRecruitmentThresholdIa(), bias);
			}
			else if(sf.getType().equals("II")){
				recruitmentThreshold = Gradient.linear(conf.getInitialRecruitmentThresholdII(), conf.getFinalRecruitmentThresholdII(), bias);
			}
			else if(sf.getType().equals("Ib")){
				recruitmentThreshold = Gradient.linear(conf.getInitialRecruitmentThresholdIb(), conf.getFinalRecruitmentThresholdIb(), bias);
			}

			sf.setRecruitmentThreshold(recruitmentThreshold);

			// Draws of the subject (scenario settings "subjectSeed", issue #123)
			try( Rng.Scope subject = Rng.subject() )
			{
				if( distribution.equals( ReMoto.uniform ) )
				{
					sf.setAxonThreshold( Draws.uniform(reference.getAxonThreshold1(), reference.getAxonThreshold2() ) );
					axonVelocity = Draws.uniform(reference.getAxonVelocity1(), reference.getAxonVelocity2() );
				}
				else if( distribution.equals( ReMoto.gradualGaussian ) )
				{
					sf.setAxonThreshold( Gradient.linearWithNoise(reference.getAxonThreshold1(), reference.getAxonThreshold2(), bias, conf.getMiscellaneous( ReMoto.axonThresholdCv ) ) );
					axonVelocity = Gradient.linearWithNoise(reference.getAxonVelocity1(), reference.getAxonVelocity2(), bias, conf.getMiscellaneous( ReMoto.axonVelocityCv ) );
				}
				else
				{
					sf.setAxonThreshold( Gradient.linear(reference.getAxonThreshold1(), reference.getAxonThreshold2(), bias ) );
					axonVelocity = Gradient.linear(reference.getAxonVelocity1(), reference.getAxonVelocity2(), bias );
				}
			}

			// The truncated Gaussian of the velocities (scenario settings "axonVelocityDistribution",
			// issue #86) replaces the value only after the draws above, so the random sequence of the
			// scenario stays the same
			if( reference.getVelocityDistribution() != null )
				axonVelocity = velocities( reference.getCdNucleus() + ":" + reference.getType(), reference.getQuantity(), reference.getVelocityDistribution() )[index];

			// The temperature of the skin (scenario settings "skinTemperature", issue #124), after
			// every draw, so the sequence stays the same
			if( conf.getSkinTemperature() != null )
				axonVelocity = Temperature.velocity( axonVelocity, conf.getSkinTemperature(), false );

			sf.setAxonConductionVelocity(axonVelocity);
			sf.setLatency( axonVelocity, stimulusSpinalDistance, stimulusEndPlateDistance  );

			// Loss of afferents, counted from the largest fiber down, the last of the type, the fastest
			// and the one with the lowest threshold in the original's gradients (scenario settings
			// "afferentLoss", issue #107): the fiber is built and updated with every draw of the
			// others, so the fibers that stay are the same, and its spikes go nowhere (SensoryFiber.isLost)
			sf.setLost( index >= reference.getQuantity() - (int)( reference.getQuantity() * reference.getAfferentLoss() ) );

			return sf;
		}
		else if( reference.getCategory().equals( ReMoto.MN ) || reference.getCategory().equals( ReMoto.IN ) )
		{
			SpinalNeuron neu = null;
			ElectroCalculation calc = new ElectroCalculation();
			int indexCategory = index + 1;

			if( reference.getCategory().equals( ReMoto.MN ) )
			{
				if( reference.getType().equals( ReMoto.FR ) )
					indexCategory += referenceS.getQuantity();
				else if( reference.getType().equals( ReMoto.FF ) )
					indexCategory += referenceS.getQuantity() + referenceFR.getQuantity();

				neu = new Motoneuron(reference, index, indexCategory, misc);

				NeuronVO pattern = null;

				// Always true: no more used
				if( conf.isMerge() == true )
				{
					pattern = calc.getPatternMerged(conf, reference, referenceS, referenceFR, referenceFF, bias);
				}
				else
				{
					pattern = calc.getPattern(conf, reference, referenceS, referenceFF, bias);
				}

				double axonVelocity = pattern.getAxonVelocity1();
				double axonThreshold = pattern.getAxonThreshold1();
				double dSoma = pattern.getDsoma1();
				double dDend = pattern.getDdend1();
				double lSoma = pattern.getLsoma1();
				double lDend = pattern.getLdend1();
				double rmSoma = pattern.getRmSoma1();
				double rmDend = pattern.getRmDend1();
				double ri = pattern.getRi();
				double cm = pattern.getCm();
				double areaDend = Math.PI * dDend * lDend;
				double areaSoma = Math.PI * dSoma * lSoma;

				double gCoupling = calc.calcGCoupling(ri, lDend, dDend, lSoma, dSoma);
				double gLeakSoma = calc.calcGLeak(areaSoma, rmSoma);
				double gLeakDend = calc.calcGLeak(areaDend, rmDend);
				double rn = calc.calcRn(gCoupling, gLeakSoma, gLeakDend);

				double cd = calc.calcCapacitance(cm, areaDend);
				double cs = calc.calcCapacitance(cm, areaSoma);

				// Draws of the subject (scenario settings "subjectSeed", issue #123)
				double threshold;
				double thresholdCa;
				// The threshold of the calcium current: that of the tables or, with the setting
				// "persistentCalcium" (issue #186), that of the spike less 5.2 to 4 mV. The draws are the same
				boolean sustained = PersistentCalcium.SUSTAINED.code().equals( conf.getPersistentCalcium() );
				double calciumMean = sustained
						? PersistentCalcium.threshold( pattern.getThreshold1(), reference.getType(), bias )
						: pattern.getThresholdCa1();
				try( Rng.Scope subject = Rng.subject() )
				{
					threshold = Draws.gaussian(pattern.getThreshold1(), pattern.getThreshold1() * conf.getMiscellaneous( ReMoto.thresholdCv ));
					thresholdCa = Draws.gaussian(calciumMean, calciumMean * conf.getMiscellaneous( ReMoto.thresholdCaCv ) );
				}

				// Set capacitances - converted to nF
				neu.setCapacitanceDend( cd );
				neu.setCapacitanceSoma( cs );

				// Set coupling conductance between soma and dendrites - converted to uS
				neu.setGCoupling( gCoupling );

				// Set leak conductances - converted to uS
				neu.setGLeakSoma( gLeakSoma );
				neu.setGLeakDend( gLeakDend );

				// Set threshold according to rheobase, gLeakSoma, gLeakDend and gCoupling
				neu.setThreshold( threshold );
				neu.setThresholdCa( thresholdCa );
				neu.setRn( rn );

				double stimulusSpinalDistance = conf.getNerve( reference.getCdNerve() ).getStimulusSpinalEntry();
				double stimulusEndPlateDistance = conf.getNerve( reference.getCdNerve() ).getStimulusEndPlate();

				// Set axon threshold and latencies

				if(conf.getRecruitmentOrderFES().equals("linear")){
					((Motoneuron)neu).setAxonThreshold( axonThreshold );
				}

				// Conduction block of the slowest axons of the pool (scenario settings
				// "axonConductionBlock"), as in the demyelinating version of the Fortran ReMoto: the
				// velocity 0 becomes the minimum of 0.01 m/s, a latency of tens of seconds, so the spike
				// of the soma never reaches the terminal and the motor unit makes no force.
				int poolSize = referenceS.getQuantity() + referenceFR.getQuantity() + referenceFF.getQuantity();

				// The truncated Gaussian of the velocities of the pool (scenario settings
				// "axonVelocityDistribution", issue #86): sorted, the slowest to the first S unit
				if( reference.getVelocityDistribution() != null )
					axonVelocity = velocities( reference.getCdNucleus(), poolSize, reference.getVelocityDistribution() )[indexCategory - 1];

				// With a stretch of its own (scenario settings "axonSegment", issue #126) the blocked
				// axon keeps its velocity, and the block sits in the stretch
				boolean blocked = indexCategory <= (int)( poolSize * reference.getBlockedAxons() );
				if( blocked && reference.getAxonSegment() == null )
					axonVelocity = 0;

				// Loss of motoneurons, counted from the largest one down (scenario settings
				// "motoneuronLoss", issue #80): the motoneuron is built with every draw of the others,
				// so the units that stay are the same, and is not updated (Motoneuron.isLost)
				((Motoneuron)neu).setLost( indexCategory > poolSize - (int)( poolSize * reference.getMotoneuronLoss() ) );

				// The F wave (scenario settings "recurrentDischarge", issue #125): each motoneuron draws
				// its recurrent discharges from a generator of its own, derived from the seed of the run
				// and not from its sequence, so no other draw changes; none without the option
				if( reference.getRecurrentDischarge() > 0 )
					((Motoneuron)neu).setRecurrentDischarge( reference.getRecurrentDischarge(),
							br.remoto.core.model.random.Rng.independent( "recurrent discharge " + reference.getCdNucleus(), indexCategory ) );

				// Fasciculations (scenario settings "fasciculationRate" and "fasciculationOrigin",
				// issue #129): each motoneuron draws the intervals of its ectopic discharges from a
				// generator of its own, derived from the seed of the run and not from its sequence, so
				// no other draw changes; none without the option
				if( reference.getFasciculationRate() > 0 )
					((Motoneuron)neu).setFasciculation( reference.getFasciculationRate(),
							NeuronVO.FASCICULATION_PROXIMAL.equals( reference.getFasciculationOrigin() ),
							br.remoto.core.model.random.Rng.independent( "fasciculation " + reference.getCdNucleus(), indexCategory ) );

				// The temperature of the skin (scenario settings "skinTemperature", issue #124): a
				// blocked axon stays blocked
				if( conf.getSkinTemperature() != null )
					axonVelocity = Temperature.velocity( axonVelocity, conf.getSkinTemperature(), true );

				((Motoneuron)neu).setAxonConductionVelocity( axonVelocity );
				if( reference.getAxonSegment() == null )
					((Motoneuron)neu).setLatencies( axonVelocity, stimulusSpinalDistance, stimulusEndPlateDistance );
				else
					((Motoneuron)neu).setLatencies( axonVelocity, stimulusSpinalDistance, stimulusEndPlateDistance,
							segment( reference, stimulusSpinalDistance + stimulusEndPlateDistance ), blocked );

				// Set gMax according to the soma area and put in nS

				pattern.getGNaMVO().setGmax( pattern.getGNaMVO().getGmax() * 1e6 * areaSoma );
				pattern.getGNaHVO().setGmax( pattern.getGNaHVO().getGmax() * 1e6 * areaSoma );
				pattern.getGKNVO().setGmax( pattern.getGKNVO().getGmax() * 1e6 * areaSoma );
				pattern.getGKQVO().setGmax( pattern.getGKQVO().getGmax() * 1e6 * areaSoma );
				pattern.getGCaPVO().setGmax( pattern.getGCaPVO().getGmax() * 1e6 * areaDend );

				// Create Na and K conductances for somatic compartment
				neu.setGNa( sodium( pattern.getGNaMVO(), pattern.getGNaHVO() ) );
				neu.setGKf( fastPotassium( pattern.getGKNVO() ) );
				neu.setGKs( slowPotassium( pattern.getGKQVO() ) );

				// Create Ca conductances for dendritic compartment
				((Motoneuron)neu).setGCa( calcium( pattern.getGCaPVO() ) );

				// The continuous-kinetics membrane has no pulse channels: it takes the same
				// maximal conductances and reversal potentials directly
				if( ((Motoneuron)neu).membrane() instanceof ContinuousMotoneuronMembrane c )
					continuousConductances( c, pattern, reference, indexCategory - 1 - index, poolSize, bias, areaSoma );

				if( sustained && ((Motoneuron)neu).membrane() instanceof MotoneuronMembrane pulses )
					pulses.setCalciumSustained( true );

				// the modulation of the persistent currents of the pool (issue #108), 1 by default
				((Motoneuron)neu).membrane().setPersistentModulation( reference.getPersistentModulation() );
			}
			else
			{
				neu = new Interneuron(reference, index, indexCategory, misc);

				double cm = reference.getCm();
				double area = reference.getTotalArea() / 1e8;
				// Set leak conductances - convert to uS
				neu.setGLeakSoma( calc.calcGLeak(area, reference.getRmSoma1()) );

				// Set capacitances - convert to nF
				neu.setCapacitanceSoma( calc.calcCapacitance(cm, area) );

				double threshold = Gradient.linear(reference.getThreshold1(), reference.getThreshold2(), bias );

				// Set threshold according to rheobase and gLeakSoma
				neu.setThreshold( threshold );

				neu.setRn( 1 / neu.getGLeakSoma() );

				// Set gMax according to the soma area and put in nS
				ConductanceVO gNaMVO = new ConductanceVO( reference.getGNaMVO() );
				ConductanceVO gNaHVO = new ConductanceVO( reference.getGNaHVO() );
				ConductanceVO gKNVO = new ConductanceVO( reference.getGKNVO() );
				ConductanceVO gKQVO = new ConductanceVO( reference.getGKQVO() );

				gNaMVO.setGmax( reference.getGNaMVO().getGmax() * 1e6 * area );
				gNaHVO.setGmax( reference.getGNaHVO().getGmax() * 1e6 * area );
				gKNVO.setGmax( reference.getGKNVO().getGmax() * 1e6 * area );
				gKQVO.setGmax( reference.getGKQVO().getGmax() * 1e6 * area );

				// Create Na and K conductances for somatic compartment
				neu.setGNa( sodium( gNaMVO, gNaHVO ) );
				neu.setGKf( fastPotassium( gKNVO ) );
				neu.setGKs( slowPotassium( gKQVO ) );
			}

			// The spike trains grow on demand. The original reserved one entry per millisecond of
			// simulation for every neuron (a firing rate of 1000 spikes/s): in a 30 s scenario with
			// thousands of neurons that was hundreds of megabytes before the first step.

		    // Create synapses
			ConductanceVO gExc = conf.getMarcovType(neu.getCdNucleus(), neu.getType(), ReMoto.excitatory);
			ConductanceVO gInh = conf.getMarcovType(neu.getCdNucleus(), neu.getType(), ReMoto.inhibitory);

			neu.setDendExcitSynapses( synapseGroup(gExc) );
			neu.setDendInhibSynapses( synapseGroup(gInh) );
			neu.setSomaExcitSynapses( synapseGroup(gExc) );
			neu.setSomaInhibSynapses( synapseGroup(gInh) );

			return neu;
		}

		// If reference is not AF, MN or IN, return null
		return null;
	}

	// Ionic channels of br.remoto.core.model.channel, from the conductance types of the
	// configuration: gmax goes from nS to uS, and the pulse lasts TPEAK
	private static SodiumChannel sodium(ConductanceVO m, ConductanceVO h)
	{
		return new SodiumChannel(m.getGmax() / 1000, m.getE(), m.getTpeak(),
				m.getAlpha(), m.getBeta(), h.getAlpha(), h.getBeta());
	}

	private static GatedChannel fastPotassium(ConductanceVO g)
	{
		return GatedChannel.fastPotassium(g.getGmax() / 1000, g.getE(), g.getTpeak(), g.getAlpha(), g.getBeta());
	}

	private static GatedChannel slowPotassium(ConductanceVO g)
	{
		return GatedChannel.slowPotassium(g.getGmax() / 1000, g.getE(), g.getTpeak(), g.getAlpha(), g.getBeta());
	}

	/**
	 * The maximal conductances of the continuous-kinetics membrane, in uS: the ones the pulse
	 * channels share come from the same values (already scaled by area, in nS here), and the
	 * persistent sodium, which the original model does not have, from its own gradient.
	 *
	 * <p>The persistent sodium comes from the parameter set that the MyoGen simulator calls NERLab
	 * (section 43 of the model notes): it has a gradient of its own, which is why it is not a fraction
	 * of the fast sodium. MyoGen grades it along a curve; here the interpolation is linear, like every other
	 * per-unit parameter of the ReMoto, until the comparison of the f-I curve says whether the curve
	 * shape matters. Its two ends are those of the type, in mS/cm² ({@link NeuronVO#getPersistentSodium1},
	 * scenario settings "persistentSodium"); divided by 1000 they are S/cm². An end the type does not
	 * have (a configuration that did not go through the loader) is the default, that of the position
	 * where the type starts or ends in the pool, so the default runs along the pool (engine
	 * {@code gnp1}, issue #79). Before it, the ends were 0.00043 and 0.00067 S/cm² in every type,
	 * fixed here: 0.43 and 0.67 in the settings, divided by 1000, are those very doubles. From S/cm²
	 * and an area in cm² the conductance in uS is {@code value * area * 1e6} (engine {@code nap1}, issue #221); it
	 * was {@code value * area / 100}, the conversion of an area in µm², 1e8 times too small. (The
	 * configuration's gmax is in mS/cm², which is what makes {@code gmax * 1e6 * area} come out in nS.)
	 *
	 * @param type     the type of the motoneuron (S, FR or FF), with the two ends of its persistent sodium
	 * @param first    the position of the first motoneuron of the type in the pool, counted from 0
	 * @param poolSize the motoneurons of the pool, S, FR and FF
	 * @param bias     where this neuron sits in its type, 0 at the first and 1 at the last
	 * @param areaSoma the soma area in cm², the same one the other conductances were scaled by
	 */
	private static void continuousConductances(ContinuousMotoneuronMembrane c, NeuronVO pattern,
			NeuronVO type, int first, int poolSize, double bias, double areaSoma)
	{
		c.setGNaBar( pattern.getGNaMVO().getGmax() / 1000 );
		c.setGKfBar( pattern.getGKNVO().getGmax() / 1000 );
		c.setGKsBar( pattern.getGKQVO().getGmax() / 1000 );
		c.setGCaLBar( pattern.getGCaPVO().getGmax() / 1000 );

		double from = type.getPersistentSodium1();
		double to = type.getPersistentSodium2();
		if( Double.isNaN( from ) )
			from = NeuronVO.persistentSodiumAlongThePool( first, poolSize );
		if( Double.isNaN( to ) )
			to = NeuronVO.persistentSodiumAlongThePool( first + Math.max( type.getQuantity() - 1, 0 ), poolSize );
		double gNap = Gradient.linear( from / 1000, to / 1000, bias );
		c.setGNapBar( gNap * areaSoma * 1e6 );

		// The half-activation of the slow potassium, from the first to the last of the type (issue #90).
		// With the two ends equal, the default, the interpolation returns that very value
		c.setSlowPotassiumActivation( interpolate( type.getSlowPotassiumActivation1(), type.getSlowPotassiumActivation2(), bias ) );

		c.setENa( pattern.getGNaMVO().getE() );
		c.setEK( pattern.getGKNVO().getE() );
		c.setECaL( pattern.getGCaPVO().getE() );
		c.reset();
	}

	/** From {@code first} at bias 0 to {@code last} at bias 1; unlike {@link Gradient#linear}, a negative value stays negative. */
	private static double interpolate(double first, double last, double bias)
	{
		return first == last ? first : first + (last - first) * bias;
	}

	private static GatedChannel calcium(ConductanceVO g)
	{
		return GatedChannel.calcium(g.getGmax() / 1000, g.getE(), g.getTpeak(), g.getAlpha(), g.getBeta());
	}

	// Synapses of one kind on one compartment (br.remoto.core.model.synapse), with the kinetics of
	// the MARKOV_TYPE of the neuron
	private static SynapseGroup synapseGroup(ConductanceVO g)
	{
		return new SynapseGroup(g.getE(), g.getTpeak(), g.getTmax(), g.getAlpha(), g.getBeta(), g.isActive());
	}
}
