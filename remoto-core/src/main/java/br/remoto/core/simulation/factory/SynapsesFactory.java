package br.remoto.core.simulation.factory;

import br.remoto.core.model.random.Rng;

import java.util.ArrayList;
import java.util.List;

import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.neuron.Interneuron;
import br.remoto.core.simulation.neuron.NeuralTract;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.neuron.SpinalNeuron;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.setup.ConductanceVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.setup.DynamicVO;

import br.remoto.core.model.synapse.PresynapticInhibition;
import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.simulation.setup.PresynapticInhibitionVO;
import br.remoto.core.model.synapse.SynapticDynamics;
import br.remoto.core.simulation.setup.DynamicVO;

// The draws of the connections are draws of the subject (Rng.subjectRandom): with a seed of the
// subject (scenario settings "subjectSeed", issue #123) they follow it; without one, the sequence
// of the simulation, as always
public class SynapsesFactory
{
	// the delays drawn for the synapses of the tracts (issue #166), created at the first one
	private java.util.Random delays;

	// the presynaptic inhibition of the terminals of the afferents on the motoneurons, by "type>pool" (issue #92)
	private java.util.Map<String, PresynapticInhibition> presynaptic = java.util.Map.of();

	// ??? teste para saber o numero de sinapses de uma simulacao de larga escala

	public void createSynapses(Configuration conf, Neuron neurons[][])
	{
		placeAfferentsAndTracts(neurons);

		presynaptic = presynapticInhibitions(conf, neurons);

		List nt = new ArrayList();
		List in = new ArrayList();
		List rc = new ArrayList();
		List noises = new ArrayList();

		// Store NT, IN and Noises to use bellow
		for(int x = 0; x < neurons.length; x++)
		{
			for(int n = 0; n < neurons[x].length; n++)
			{
				Neuron neu = neurons[x][n];

				if( neu.getCategory().equals( ReMoto.TR ) )
					nt.add( neu );
				else if( neu.getCategory().equals( ReMoto.IN ) )
					in.add( neu );
				else if( neu.getCategory().equals( ReMoto.Noise ) )
					noises.add( neu );

				if( neu.getType().equals( ReMoto.RC ) )
					rc.add( neu );
			}
		}

		// The loop begins with the index of the first regular nucleus
		for(int x = ReMoto.indDT + 1; x < neurons.length; x++)
		{
			// MNs, INs and Noises of each nucleus
			List mnNucleus = new ArrayList();
			List rcNucleus = new ArrayList();
			List inNucleus = new ArrayList();

			Neuron neu = null;

			// Collect neurons of this nucleus and put on the lists
			for(int n = 0; n < neurons[x].length; n++)
			{
				neu = neurons[x][n];

				if( neu.getCategory().equals( ReMoto.MN ) )
					mnNucleus.add( neu );
				else if( neu.getType().equals( ReMoto.RC ) )
					rcNucleus.add( neu );
				else if( neu.getType().equals( ReMoto.IaIn ) || neu.getType().equals( ReMoto.IbIn ) || neu.getType().equals( ReMoto.gII ) )
					inNucleus.add( neu );
			}

			// ---------------------------------
			// 1) MNï¿½s synapses inside a nucleus
			// 		a) DT over MN
			// 		b) Noises over MN
			// 		c) IaIn/IbIn/PS over MN
			// 		d) RC over MN
			// 		e) MN over RC
			// ---------------------------------

			// The weight of the synapses of the tracts by the size of each motoneuron (issue #159)
			double[] tractWeights = tractSizeWeights(conf, mnNucleus);

			for(int m = 0; m < mnNucleus.size(); m++)
			{
				Neuron mnNeu = (Neuron)mnNucleus.get(m);

				// --------------
				// a) DTs and MNs
				for(int d = 0; d < nt.size(); d++)
				{
					Neuron dtNeu = (Neuron)nt.get(d);

					// Place DTs equaly distributed in relation to MN pool
					ConductanceVO g = conf.getSynapseType(dtNeu, mnNeu);
					double connectivity = conf.getSynapticConnectivity(g);
					double rand = Rng.subjectRandom();

					if( connectivity < rand || connectivity < 0.01 )
						continue;

					createSynapticConductance(conf, g, dtNeu, mnNeu, tractWeights[m], tractDelay(conf, dtNeu));
				}

				// -----------------
				// b) Noises and MNs
				if( noises != null )
				{
					for(int d = 0; d < noises.size(); d++)
					{
						Neuron noise = (Neuron)noises.get(d);

				    	if( !noise.getType().equals( ReMoto.NoiseExcitatoryMN ) && !noise.getType().equals( ReMoto.NoiseInhibitoryMN ) )
				    		continue;

						// b) Synapses Noises over MN
						// Make synapse only between MN and its respectively noise (issue #168)
						if( !isNoiseOf( noise, mnNeu ) )
							continue;

			    		ConductanceVO g = conf.getSynapseType(noise, mnNeu);
						double connectivity = conf.getSynapticConnectivity(g);

						if( connectivity < 0.01 )
							continue;

						createSynapticConductance(conf, g, noise, mnNeu, connectivity);
					}
				}

				// --------------------
				// c) IaIn/IbIn/gII and MNs
				for(int ins = 0; ins < in.size(); ins++)
				{
					neu = (Neuron)in.get(ins);

					// RC synapses are considered bellow
					if( neu.getType().equals( ReMoto.RC ) )
						continue;

					// Place Ins equaly distributed in relation to MN pool
					ConductanceVO g = conf.getSynapseType(neu, mnNeu);
					double connectivity = conf.getSynapticConnectivity(g);
					double rand = Rng.subjectRandom();

					if( connectivity < rand || connectivity < 0.01 )
						continue;

					createSynapticConductance(conf, g, neu, mnNeu, 1);
				}

				// ------------------------------------------------------------------
				// RCs and MNs: all RCs and MNs of any nucleus can change connections
				for(int r = 0; r < rc.size(); r++)
				{
					Neuron rcNeu = (Neuron)rc.get(r);

					// ----------------------
					// d) Synapses RC over MN

					ConductanceVO g = conf.getSynapseType(rcNeu, mnNeu);
					double connectivity = conf.getSynapticConnectivity(g);
					double distance = Math.abs( rcNeu.getXPosition() - mnNeu.getXPosition() );
					double rand = Rng.subjectRandom();

					if( connectivity > 0.01 && rand < connectivity)
					{
						double declining = declining(conf, g, ReMoto.decliningRCtoMN);
						double weight = declining / (declining + distance * distance);

						if( weight >= 0.01 )
						{
							createSynapticConductance(conf, g, rcNeu, mnNeu, weight);
						}
					}

					// ----------------------
					// e) Synapses MN over RC

					g = conf.getSynapseType(mnNeu, rcNeu);
					connectivity = conf.getSynapticConnectivity(g);
					rand = Rng.subjectRandom();

					if( connectivity > 0.01 && rand < connectivity)
					{
						double declining = declining(conf, g, ReMoto.decliningMNtoRC);
						double weight = declining / (declining + distance * distance);

						if( weight >= 0.01 )
						{
							createSynapticConductance(conf, g, mnNeu, rcNeu, weight);
						}
					}
				}
			}

			// ---------------------------------
			// 2) Noises over RC
			// ---------------------------------

			for(int r = 0; r < rcNucleus.size(); r++)
			{
				Neuron rcNeu = (Neuron)rcNucleus.get(r);

				// teste de gMaxTot

				// --------------
				// Noises and RCs

				if( noises != null )
				{
					for(int d = 0; d < noises.size(); d++)
					{
						Neuron noise = (Neuron)noises.get(d);

				    	if( !noise.getType().equals( ReMoto.NoiseExcitatoryRC ) && !noise.getType().equals( ReMoto.NoiseInhibitoryRC ) )
				    		continue;

						// Synapses Noises over RC
						// Make synapse only between RC and its respectively noise (issue #168)
						if( !isNoiseOf( noise, rcNeu ) )
							continue;

			    		ConductanceVO g = conf.getSynapseType(noise, rcNeu);
						double connectivity = conf.getSynapticConnectivity(g);

						if( connectivity < 0.01 )
							continue;

						createSynapticConductance(conf, g, noise, rcNeu, connectivity);
					}
				}
			}

			// ---------------------------------
			// 2b) DTs over RC (issue #78)
			// ---------------------------------
			// The original builds no synapse from a descending tract to a Renshaw cell, although every
			// scenario has a line for each (TR CM-IN RC, TR RBE-IN RC, TR RBI-IN RC, all off). A line
			// that is on is now built as the tracts over the other interneurons below. A line that is
			// off, or connects under 1% of the cells, draws no random number: the draw comes after the
			// check, unlike the loop below, so a scenario with the six lines off draws the same numbers
			// as before and gives the same result. A line on draws one number per pair of tract cell and
			// Renshaw cell, which moves every draw after it.

			for(int r = 0; r < rcNucleus.size(); r++)
			{
				Neuron rcNeu = (Neuron)rcNucleus.get(r);

				for(int d = 0; d < nt.size(); d++)
				{
					Neuron dtNeu = (Neuron)nt.get(d);

					ConductanceVO g = conf.getSynapseType(dtNeu, rcNeu);

					// nothing is drawn for a line that connects no cell either (on, but below 1%)
					double connectivity = g == null || !g.isActive() ? 0 : conf.getSynapticConnectivity(g);

					if( connectivity < 0.01 || connectivity < Rng.subjectRandom() )
						continue;

					createSynapticConductance(conf, g, dtNeu, rcNeu, 1.0);
				}
			}

			// ---------------------------------
			// 3) Other Ins synapses
			// ---------------------------------

			for(int i = 0; i < inNucleus.size(); i++)
			{
				Neuron inNeu = (Neuron)inNucleus.get(i);

				// DTs over Ins
				for(int d = 0; d < nt.size(); d++)
				{
					Neuron dtNeu = (Neuron)nt.get(d);

					// Place DTs equaly distributed in relation to In pool
					ConductanceVO g = conf.getSynapseType(dtNeu, inNeu);
					double connectivity = conf.getSynapticConnectivity(g);
					double rand = Rng.subjectRandom();

					if( connectivity < rand || connectivity < 0.01 )
						continue;

					createSynapticConductance(conf, g, dtNeu, inNeu, 1.0);
				}

				// Ins over Ins
				for(int ins = 0; ins < in.size(); ins++)
				{
					neu = (Neuron)in.get(ins);

					ConductanceVO g = conf.getSynapseType(neu, inNeu);
					double connectivity = conf.getSynapticConnectivity(g);
					double rand = Rng.subjectRandom();

					if( connectivity < rand || connectivity < 0.01 )
						continue;

					createSynapticConductance(conf, g, neu, inNeu, 1.0);
				}
			}
		}

		// --------------------------------------
		// 4) Ia's/Ib's/II's synapses among the nuclei
		// 		a) Ia over MN
		// 		b) Ia over IaIn
		//		c) Ia over gII
		//		d) Ib over MN
		// 		e) Ib over IbIn
		//		f) II over MN
		//		g) II over IaIn
		//		h) II over gII
		// --------------------------------------

		// The loop begins with the index of the first regular nucleus
		for(int y = 1; y < neurons.length; y++)
		{
			List iaNucleus = new ArrayList();
			List ibNucleus = new ArrayList();
			List iiNucleus = new ArrayList();

			// Collect neurons of this nucleus and put on the lists
			for(int n = 0; n < neurons[y].length; n++)
			{
				Neuron neu = neurons[y][n];

				if( neu.getType().equals( ReMoto.Ia ) )
					iaNucleus.add( neu );
				else if( neu.getType().equals( ReMoto.Ib ) )
					ibNucleus.add( neu );
				else if( neu.getType().equals( ReMoto.II) )
					iiNucleus.add( neu );
			}

			// There is no synapse to create
			if( iaNucleus.size() == 0 && ibNucleus.size() == 0 && iiNucleus.size() == 0 )
				continue;

			// For the nucleus y, make synapses of afferences over other cells, in all nucleus
			for(int x = 1; x < neurons.length; x++)
			{
				List mnNucleus = new ArrayList();
				List iaInNucleus = new ArrayList();
				List ibInNucleus = new ArrayList();
				List gIINucleus = new ArrayList();

				// Collect neurons of this nucleus and put on the lists
				for(int n = 0; n < neurons[x].length; n++)
				{
					Neuron neu = neurons[x][n];

					if( neu.getCategory().equals( ReMoto.MN ) )
						mnNucleus.add( neu );
					else if( neu.getType().equals( ReMoto.IaIn ) )
						iaInNucleus.add( neu );
					else if( neu.getType().equals( ReMoto.IbIn ) )
						ibInNucleus.add( neu );
					else if( neu.getType().equals( ReMoto.gII ) )
						gIINucleus.add( neu );
				}

				// There is no synapse to create
				if( mnNucleus.size() == 0 && iaInNucleus.size() == 0 && ibInNucleus.size() == 0 && gIINucleus.size() == 0 )
					continue;

				// The weight of the synapses of the Ia afferents by the size of each motoneuron (issue #249)
				double[] iaWeights = iaSizeWeights(conf, mnNucleus);

				for(int ia = 0; ia < iaNucleus.size(); ia++)
				{
					Neuron iafNeu = (Neuron)iaNucleus.get(ia);

					// ------------------------
					// a) Synapses: Ia over MNs
					for(int a = 0; a < mnNucleus.size(); a++)
					{
						Neuron mnNeu = (Neuron)mnNucleus.get(a);

						ConductanceVO g = conf.getSynapseType(iafNeu, mnNeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity <= rand )
							continue;

						createSynapticConductance(conf, g, iafNeu, mnNeu, iaWeights[a]);
					}

					// ------------------------
					// b) Synapses Ia over IaIn
					for(int a = 0; a < iaInNucleus.size(); a++)
					{
						Neuron iaInNeu = (Neuron)iaInNucleus.get(a);

						ConductanceVO g = conf.getSynapseType(iafNeu, iaInNeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity < rand )
							continue;

						createSynapticConductance(conf, g, iafNeu, iaInNeu, 1);
					}

					// ------------------------
					// c) Synapses Ia over gII
					for(int a = 0; a < gIINucleus.size(); a++)
					{
						Neuron gIINeu = (Neuron)gIINucleus.get(a);

						ConductanceVO g = conf.getSynapseType(iafNeu, gIINeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity < rand )
							continue;

						createSynapticConductance(conf, g, iafNeu, gIINeu, 1);
					}
				}

				for(int ib = 0; ib < ibNucleus.size(); ib++)
				{
					Neuron ibNeu = (Neuron)ibNucleus.get(ib);

					// ------------------------
					// d) Synapses: Ib over MNs
					for(int mn = 0; mn < mnNucleus.size(); mn++)
					{
						Neuron mnNeu = (Neuron)mnNucleus.get(mn);

						ConductanceVO g = conf.getSynapseType(ibNeu, mnNeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity <= rand )
							continue;

						createSynapticConductance(conf, g, ibNeu, mnNeu, 1);
					}

					// ------------------------
					// e) Synapses Ib over IbIn
					for(int ibin = 0; ibin < ibInNucleus.size(); ibin++)
					{
						Neuron ibInNeu = (Neuron)ibInNucleus.get(ibin);

						ConductanceVO g = conf.getSynapseType(ibNeu, ibInNeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity < rand )
							continue;

						createSynapticConductance(conf, g, ibNeu, ibInNeu, 1);
					}
				}

				for(int ii = 0; ii < iiNucleus.size(); ii++)
				{
					Neuron iiNeu = (Neuron)iiNucleus.get(ii);

					// ------------------------
					// f) Synapses: II over MNs
					for(int mn = 0; mn < mnNucleus.size(); mn++)
					{
						Neuron mnNeu = (Neuron)mnNucleus.get(mn);

						ConductanceVO g = conf.getSynapseType(iiNeu, mnNeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity <= rand )
							continue;

						createSynapticConductance(conf, g, iiNeu, mnNeu, 1);
					}

					// ------------------------
					// g) Synapses II over IaIn
					for(int iain = 0; iain < iaInNucleus.size(); iain++)
					{
						Neuron iaInNeu = (Neuron)iaInNucleus.get(iain);

						ConductanceVO g = conf.getSynapseType(iiNeu, iaInNeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity < rand )
							continue;

						createSynapticConductance(conf, g, iiNeu, iaInNeu, 1);
					}

					// ------------------------
					// h) Synapses II over gIIn
					for(int gii = 0; gii < gIINucleus.size(); gii++)
					{
						Neuron gIINeu = (Neuron)gIINucleus.get(gii);

						ConductanceVO g = conf.getSynapseType(iiNeu, gIINeu);
						double connectivity = conf.getSynapticConnectivity(g);
						double rand = Rng.subjectRandom();

						if( connectivity < rand )
							continue;

						createSynapticConductance(conf, g, iiNeu, gIINeu, 1);
					}
				}
			}
		}
	}

	/**
	 * The weight of the synapses of the descending tracts on each motoneuron of a nucleus (scenario
	 * settings "tractSizeWeight", issue #159): max(1, (Rn0 / Rn)^k), with Rn the input resistance of the
	 * motoneuron and Rn0 the lowest among the S units of the nucleus, that of its last S unit. The S units
	 * keep the weight 1 and the FR and FF units get more as they grow. Without the setting, or without S
	 * units, every weight is 1, as in the original. The power is that of {@link StrictMath}, the same
	 * bits on every machine: with {@link Math#pow} (engine {@code tsw1}) about one weight in ten came
	 * out one ulp apart on x86-64 and on arm64, and the scenarios with the setting parted.
	 *
	 * @param mnNucleus the motoneurons of one nucleus, in the order of the pool
	 */
	static double[] tractSizeWeights(Configuration conf, List mnNucleus)
	{
		double[] weights = new double[mnNucleus.size()];
		java.util.Arrays.fill(weights, 1.0);
		if( mnNucleus.isEmpty() )
			return weights;

		Neuron first = (Neuron)mnNucleus.get(0);
		NeuronVO reference = conf.getNeuronType(first.getCdNucleus(), first.getType());
		double k = reference == null ? 0 : reference.getTractSizeWeight();
		if( k <= 0 )
			return weights;

		double[] rn = new double[weights.length];
		double rn0 = Double.POSITIVE_INFINITY;
		for(int m = 0; m < weights.length; m++)
		{
			Motoneuron mn = (Motoneuron)mnNucleus.get(m);
			rn[m] = mn.getRn();
			if( ReMoto.S.equals(mn.getType()) )
				rn0 = Math.min(rn0, rn[m]);
		}
		if( Double.isInfinite(rn0) )
			return weights;

		for(int m = 0; m < weights.length; m++)
			weights[m] = Math.max(1.0, StrictMath.pow(rn0 / rn[m], k));
		return weights;
	}

	/**
	 * The weight of the synapses of the Ia afferents on each motoneuron of a nucleus (scenario settings
	 * "iaSizeWeight", issue #249): (Rn / Rn0)^k, with Rn the input resistance of the motoneuron and Rn0
	 * the lowest among the S units of the nucleus. Without the setting, or without S units, every weight
	 * is 1, as in the original.
	 *
	 * @param mnNucleus the motoneurons of one nucleus, in the order of the pool
	 */
	static double[] iaSizeWeights(Configuration conf, List mnNucleus)
	{
		double[] weights = new double[mnNucleus.size()];
		java.util.Arrays.fill(weights, 1.0);
		if( mnNucleus.isEmpty() )
			return weights;

		Neuron first = (Neuron)mnNucleus.get(0);
		NeuronVO reference = conf.getNeuronType(first.getCdNucleus(), first.getType());
		double k = reference == null ? 0 : reference.getIaSizeWeight();
		if( k <= 0 )
			return weights;

		double rn0 = Double.POSITIVE_INFINITY;
		for(Object o : mnNucleus)
			if( ReMoto.S.equals(((Motoneuron)o).getType()) )
				rn0 = Math.min(rn0, ((Motoneuron)o).getRn());
		if( Double.isInfinite(rn0) )
			return weights;

		for(int m = 0; m < weights.length; m++)
			weights[m] = StrictMath.pow(((Motoneuron)mnNucleus.get(m)).getRn() / rn0, k);
		return weights;
	}

	/**
	 * The delay added to a synapse of a tract on a motoneuron (scenario settings "tractSynapticDelay",
	 * issue #166): uniform from 0 to the spread of the tract, drawn once per synapse from a generator of
	 * its own, so the draws of the connections do not change; 0 without the setting, and then nothing is
	 * drawn.
	 */
	private double tractDelay(Configuration conf, Neuron tract)
	{
		NeuronVO vo = conf.getNeuronType(tract.getCdNucleus(), tract.getType());
		double spread = vo == null ? 0 : vo.getSynapticDelaySpread();
		if( spread <= 0 )
			return 0;
		if( delays == null )
			delays = Rng.subjectIndependent("tractSynapticDelay");
		return spread * delays.nextDouble();
	}

	public void createSynapticConductance(Configuration conf, ConductanceVO gType, Neuron neuronPre, Neuron neuronPos, double weight)
	{
		createSynapticConductance(conf, gType, neuronPre, neuronPos, weight, 0);
	}

	/**
	 * @param extraDelay added to the delay of the type (ms); when it is not 0 the group of the synapse
	 *                   takes the spikes in the order of their arrival
	 */
	public void createSynapticConductance(Configuration conf, ConductanceVO gType, Neuron neuronPre, Neuron neuronPos, double weight, double extraDelay)
	{
		if( gType == null )
			return;

		if( gType.isActive() == false )
			return;

		// Weight falling with the distance, when the synapse type has a decay (the Renshaw-motoneuron
		// synapses have their own rule above; the noises have no position)
		if( gType.getDistanceDecay() > 0 && !renshawPair(neuronPre, neuronPos)
				&& !ReMoto.Noise.equals(neuronPre.getCategory()) )
		{
			double distance = Math.abs( neuronPre.getXPosition() - neuronPos.getXPosition() );
			double factor = gType.getDistanceDecay() / (gType.getDistanceDecay() + distance * distance);

			// As the Renshaw synapses of the original: too weak, no synapse
			if( factor < 0.01 )
				return;

			weight = weight * factor;
		}

		// ??? teste para saber o numero de sinapses de uma simulacao de larga escala

		// Set dynamics type (depressing, facilitating or none)  ????
		DynamicVO dynamics = conf.getDynamicType(gType.getCdConductanceType(), gType.getCdNucleusPre(), gType.getCdNucleus());
		gType.setDynamics( dynamics );

		String cd = neuronPre.getSynapseKey();

		// Only the motoneuron has two compartments. The interneuron has one, and its membrane
		// (InterneuronMembrane) integrates the dendritic groups alone, so a synapse put in the
		// somatic group of an interneuron would never reach it. In the original database the
		// compartment is empty for every synapse onto an interneuron, which already lands here;
		// this keeps a scenario that says "S" there working instead of silently losing the synapse.
		boolean soma = ReMoto.somaCompartment.equals( gType.getCompartment() ) && neuronPos instanceof Motoneuron;

		Synapse synapse;

		// Verify synapse polarity and location (which compartment the synapse is located)
		if( gType.getE() > 0 )
		{
			if( soma )
			{
				synapse = addSynapse( ((SpinalNeuron)neuronPos).getSomaExcitSynapses(), gType, weight, cd, conf, extraDelay );
				neuronPre.getTransmittingSynapses().add( ((SpinalNeuron)neuronPos).getSomaExcitSynapses() );
			}
			else
			{
				synapse = addSynapse( ((SpinalNeuron)neuronPos).getDendExcitSynapses(), gType, weight, cd, conf, extraDelay );
				neuronPre.getTransmittingSynapses().add( ((SpinalNeuron)neuronPos).getDendExcitSynapses() );
			}
		}
		else
		{
			if( soma )
			{
				synapse = addSynapse( ((SpinalNeuron)neuronPos).getSomaInhibSynapses(), gType, weight, cd, conf, extraDelay );
				neuronPre.getTransmittingSynapses().add( ((SpinalNeuron)neuronPos).getSomaInhibSynapses() );
			}
			else
			{
				synapse = addSynapse( ((SpinalNeuron)neuronPos).getDendInhibSynapses(), gType, weight, cd, conf, extraDelay );
				neuronPre.getTransmittingSynapses().add( ((SpinalNeuron)neuronPos).getDendInhibSynapses() );
			}
		}

		// The terminal of an afferent on a motoneuron may be inhibited presynaptically (issue #92)
		if( neuronPos instanceof Motoneuron && ReMoto.AF.equals( neuronPre.getCategory() ) )
		{
			PresynapticInhibition inhibition = presynaptic.get( neuronPre.getType() + ">" + neuronPos.getCdNucleus() );
			if( inhibition != null )
				synapse.setPresynapticInhibition( inhibition );
		}
	}

	/**
	 * The presynaptic inhibitions with a source (issue #92), each driven by the spikes of every neuron of
	 * its source. A source without neurons in this simulation (turned off, or none of the type) inhibits
	 * nothing. Nothing is drawn here, so the other draws stay the same.
	 */
	private static java.util.Map<String, PresynapticInhibition> presynapticInhibitions(Configuration conf, Neuron neurons[][])
	{
		java.util.Map<String, PresynapticInhibition> map = new java.util.HashMap<>();
		for( PresynapticInhibitionVO vo : conf.getPresynapticInhibitions() )
		{
			if( !vo.isActive() )
				continue;

			List<Neuron> sources = new ArrayList<>();
			for( Neuron nucleus[] : neurons )
				if( nucleus != null )
					for( Neuron neu : nucleus )
						if( neu != null && vo.getSource().equals( neu.getCdNucleus() + ":" + neu.getType() ) )
							sources.add( neu );

			if( sources.isEmpty() )
				continue;

			PresynapticInhibition inhibition = new PresynapticInhibition( vo.getGain(), sources.size(), vo.getLatency(), vo.getTau() );
			for( Neuron neu : sources )
				neu.getPresynapticTargets().add( inhibition );
			map.put( vo.settingsKey(), inhibition );
		}
		return map;
	}

	/**
	 * Whether a noise was made for this neuron (issue #168, engine {@code nsw1}). NeuralTractFactory
	 * makes, for each motoneuron and each Renshaw cell, one noise of each type that is on, and the
	 * spontaneous firing of each Renshaw cell, with the index of that neuron and its nucleus. The
	 * original matched a motoneuron with the noise at its own place in its nucleus, counted among the
	 * noises of every nucleus, and a Renshaw cell with every noise of its index: with more than one
	 * nucleus the motoneurons of the second and later nuclei took the noises of the first, which still
	 * reached their own motoneurons, while the noises made for them reached no one; the Renshaw cells
	 * of each nucleus took the noises of the cells with their index in the other; and with both noises
	 * of the motoneurons on, the list mixed the two, so that each motoneuron took one noise only, made
	 * for another. The Fortran
	 * of the model connects noise unit i to unit i of its own pool.
	 */
	static boolean isNoiseOf(Neuron noise, Neuron target)
	{
		return noise instanceof NeuralTract tract
				&& noise.getIndex() == target.getIndex()
				&& target.getCdNucleus().equals( tract.getTargetNucleus() );
	}

	// The declining factor of a Renshaw-motoneuron synapse: the one of the synapse type, when set,
	// or the one of the Miscellaneous screen (the original)
	private static double declining(Configuration conf, ConductanceVO g, String miscellaneous)
	{
		return g != null && g.getDistanceDecay() > 0 ? g.getDistanceDecay() : conf.getMiscellaneous( miscellaneous );
	}

	private static boolean renshawPair(Neuron pre, Neuron pos)
	{
		return ( ReMoto.RC.equals(pre.getType()) && ReMoto.MN.equals(pos.getCategory()) )
				|| ( ReMoto.MN.equals(pre.getCategory()) && ReMoto.RC.equals(pos.getType()) );
	}

	/**
	 * Positions (mm) in the caudal-rostral column for the cells the original did not place, used
	 * only by the synapses with a distance decay: the afferents of a muscle spread over its
	 * motoneuron pool (xIni to xEnd of the nucleus), each type in the order of its fibers, and the
	 * descending axons spread over the whole column (the first xIni to the last xEnd).
	 */
	static void placeAfferentsAndTracts(Neuron neurons[][])
	{
		double columnIni = Double.POSITIVE_INFINITY;
		double columnEnd = Double.NEGATIVE_INFINITY;

		for(int x = ReMoto.indDT + 1; x < neurons.length; x++)
		{
			java.util.Map<String, List> afferents = new java.util.LinkedHashMap<>();
			double ini = Double.POSITIVE_INFINITY;
			double end = Double.NEGATIVE_INFINITY;

			for(int n = 0; n < neurons[x].length; n++)
			{
				Neuron neu = neurons[x][n];

				if( ReMoto.MN.equals(neu.getCategory()) )
				{
					ini = Math.min(ini, neu.getXPosition());
					end = Math.max(end, neu.getXPosition());
				}
				else if( ReMoto.AF.equals(neu.getCategory()) )
				{
					afferents.computeIfAbsent(neu.getType(), k -> new ArrayList()).add(neu);
				}
				if( ReMoto.MN.equals(neu.getCategory()) || ReMoto.IN.equals(neu.getCategory()) )
				{
					columnIni = Math.min(columnIni, neu.getXPosition());
					columnEnd = Math.max(columnEnd, neu.getXPosition());
				}
			}

			if( ini > end )
				continue; // afferents of a muscle without motoneurons keep position 0

			for(List fibers : afferents.values())
				spread(fibers, ini, end);
		}

		if( columnIni > columnEnd || neurons[ReMoto.indDT] == null )
			return;

		java.util.Map<String, List> tracts = new java.util.LinkedHashMap<>();
		for(Neuron neu : neurons[ReMoto.indDT])
		{
			if( ReMoto.TR.equals(neu.getCategory()) )
				tracts.computeIfAbsent(neu.getType(), k -> new ArrayList()).add(neu);
		}
		for(List axons : tracts.values())
			spread(axons, columnIni, columnEnd);
	}

	private static void spread(List cells, double ini, double end)
	{
		int n = cells.size();
		for(int k = 0; k < n; k++)
		{
			double x = n == 1 ? (ini + end) / 2 : ini + (end - ini) * k / (n - 1);
			((Neuron)cells.get(k)).setXPosition(x);
		}
	}

	// One synapse of br.remoto.core.model.synapse: gmax goes from nS to uS, scaled by the weight
	private static Synapse addSynapse(SynapseGroup group, ConductanceVO g, double weight, String cd, Configuration conf,
			double extraDelay)
	{
		return group.add(cd, (g.getGmax() * weight) / 1000.0, g.getDelay() + extraDelay, dynamics(g.getDynamics(), conf));
	}

	// Same reading as the original DynamicProperties: no VO means no dynamics, an unknown type too.
	// A depressing synapse takes the fast component of the scenario, if it has one (issue #163).
	private static SynapticDynamics dynamics(DynamicVO vo, Configuration conf)
	{
		if( vo == null )
			vo = new DynamicVO();

		SynapticDynamics.Kind kind = SynapticDynamics.Kind.NONE;
		if( vo.getDynamicType().equals( ReMoto.depressing ) )
			kind = SynapticDynamics.Kind.DEPRESSING;
		else if( vo.getDynamicType().equals( ReMoto.facilitating ) )
			kind = SynapticDynamics.Kind.FACILITATING;

		if( kind == SynapticDynamics.Kind.DEPRESSING && conf.getFastDepressionVariation() > 0 )
			return new SynapticDynamics(kind, vo.getTau(), vo.getVariation(),
					conf.getFastDepressionTau(), conf.getFastDepressionVariation());
		return new SynapticDynamics(kind, vo.getTau(), vo.getVariation());
	}
}
