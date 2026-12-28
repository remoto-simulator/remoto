package br.remoto.core.simulation.factory;

import br.remoto.core.model.random.Gradient;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.MotorUnit;
import br.remoto.core.simulation.joint.Joint;
import br.remoto.core.simulation.joint.AnkleIsometricModel;
import br.remoto.core.simulation.joint.InvertedPendulumModel;
import br.remoto.core.simulation.joint.PositionTaskModel;
import br.remoto.core.simulation.musculotendon.MusculotendonSuperClass;
import br.remoto.core.simulation.musculotendon.ExtrafusalMuscleSuperClass;
import br.remoto.core.simulation.musculotendon.DistributionMoments;
import br.remoto.core.simulation.musculotendon.Hill;
import br.remoto.core.simulation.musculotendon.Raikova;
import br.remoto.core.simulation.musculotendon.SecondOrderCriticallyDampedSystem;
import br.remoto.core.simulation.musculotendon.NonInnervatedTendon;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.neuron.Interneuron;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Miscellaneous;
import br.remoto.core.simulation.proprioceptor.GolgiTendonOrgan;
import br.remoto.core.simulation.proprioceptor.MuscleSpindle;
import br.remoto.core.simulation.setup.ConductanceVO;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.MuscleVO;
import br.remoto.core.simulation.setup.Nucleus;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.util.Point;

public class JointFactory
{
	Configuration conf;
	String JointModel;

	int numActiveMuscles = 0;

	public JointFactory(Configuration conf){
		this.conf = conf;
		this.JointModel = conf.getCdJointModel();;
	}

	public void createMusculotendons(Configuration conf, Neuron neurons[][], MuscleSpindle[] spindles,
			GolgiTendonOrgan[] gtos, MusculotendonSuperClass musculotendons[])
	{
		int ind = 0;

		String muscle_model = 	conf.getCdMuscleModel();
		String gto_model = 		conf.getCdGtoModel();
		String spindle_model = 	conf.getCdSpindleModel();

		for(int x = 1; x < neurons.length; x++)
		{
			if( neurons[x].length == 0 )
				continue;

			Neuron neu = neurons[x][0];

			if( neu == null )
				continue;

			String cdNucleus = neu.getCdNucleus();

			if( cdNucleus.equals( ReMoto.DT ) || cdNucleus.equals( ReMoto.IN_ext ) || cdNucleus.equals( ReMoto.IN_flex ) )
				continue;

			numActiveMuscles++;

			int numMNs = 0;

			if( conf.getNeuronType(cdNucleus, ReMoto.S).isActive() )
				numMNs = conf.getNeuronType(cdNucleus, ReMoto.S).getQuantity();

			if( conf.getNeuronType(cdNucleus, ReMoto.FR).isActive() )
				numMNs += conf.getNeuronType(cdNucleus, ReMoto.FR).getQuantity();

			if( conf.getNeuronType(cdNucleus, ReMoto.FF).isActive() )
				numMNs += conf.getNeuronType(cdNucleus, ReMoto.FF).getQuantity();

			MotorUnit[] motorunits = new MotorUnit[numMNs];

			int auxIndex = 0;

			// Search for all MNs of the nucleus
			for(int y = 0; y < neurons[x].length; y++)
			{
		    	String category = neurons[x][y].getCategory();

				if( !category.equals( ReMoto.MN ) )
					continue;

				neu = neurons[x][y];

				if( cdNucleus.equals( neu.getCdNucleus() ) &&
					neu.getCategory().equals(ReMoto.MN) )
				{
					motorunits[auxIndex++] = new MotorUnit( (Motoneuron)neu , muscle_model);
				}
			}

			// Set motor-units characteristics according to their sizes
			configureMotorUnits(conf, cdNucleus, motorunits);

			ExtrafusalMuscleSuperClass muscle = null;

			if(muscle_model.equals(ReMoto.Raikova)){
				muscle = new Raikova(conf, cdNucleus, motorunits, muscle_model);
			}
			else if(muscle_model.equals(ReMoto.Hill)){
				muscle = new Hill(conf, cdNucleus, motorunits, muscle_model);
			}
			else if(muscle_model.equals(ReMoto.DistributionMoments)){
				muscle = new DistributionMoments(conf, cdNucleus, motorunits, muscle_model);
			}
			else if(muscle_model.equals(ReMoto.SOCDS)){
				muscle = new SecondOrderCriticallyDampedSystem(conf, cdNucleus, motorunits, muscle_model);
			}
			else{
				throw ReMoto.unknownModel("cdMuscleModel", muscle_model, ReMoto.MUSCLE_MODELS);
			}

				double gammaDynamic = conf.getGammaDynamic();
				double gammaStatic = conf.getGammaStatic();


				NonInnervatedTendon tendon = new NonInnervatedTendon(conf, muscle.getOptimalLength(), muscle.getMaximumMuscleForce(), muscle.getSlackTendonLength(), muscle.getC_T(), muscle.getK_T(), muscle.getLR_T());

				MuscleSpindle spindle = new MuscleSpindle(cdNucleus, neurons, conf, gammaDynamic, gammaStatic, spindle_model);

				GolgiTendonOrgan gto = new GolgiTendonOrgan(cdNucleus, neurons, conf, gto_model);

				MusculotendonSuperClass musculotendon = new MusculotendonSuperClass(conf, muscle, tendon, spindle, gto);

				muscle.setAssociatedMusculotendon(musculotendon);

				spindles[ind] = spindle;
				gtos[ind] = gto;
				musculotendons[ind] = musculotendon;
				ind++;
		}
	}

	public void configureMotorUnits(Configuration conf, String cdNucleus, MotorUnit[] motorunits)
	{
		// Always true: no more used
		boolean isMerged = conf.isMerge();

		double thickness = conf.getMiscellaneous( ReMoto.thickness + cdNucleus );
		double skinLayer = conf.getMiscellaneous( ReMoto.skinLayer );
		double tauAttenuation = conf.getMiscellaneous( ReMoto.tauAttenuation );
		double cteEnlargement = conf.getMiscellaneous( ReMoto.cteEnlargement );

		double gPeak1 = 0, gPeak2 = 0;
		double gMax1 = 0, gMax2 = 0;
		double tPeak1 = 0, tPeak2 = 0;
		double gPeak1Raikova = 0, gPeak2Raikova = 0;
		double tPeak1Raikova = 0, tPeak2Raikova = 0;
		double tHalf1Raikova = 0, tHalf2Raikova = 0;
		double ampEMG1 = 0, ampEMG2 = 0;
		double lambdaEMG1 = 0, lambdaEMG2 = 0;
		double b1 = 0, b2 = 0;
		double twTet1 = 0, twTet2 = 0;
		double bRaikova1 = 0, bRaikova2 = 0;
		double twTetRaikova1 = 0, twTetRaikova2 = 0;

		Hashtable muPresetPosition = conf.getMuPresetPosition();

		MotorUnitVO muS = conf.getMotorUnitType(cdNucleus, ReMoto.S);
		MotorUnitVO muFR = conf.getMotorUnitType(cdNucleus, ReMoto.FR);
		MotorUnitVO muFF = conf.getMotorUnitType(cdNucleus, ReMoto.FF);
		NeuronVO referenceS = conf.getCompleteNeuronType(cdNucleus, ReMoto.S);
		NeuronVO referenceFR = conf.getCompleteNeuronType(cdNucleus, ReMoto.FR);
		NeuronVO referenceFF = conf.getCompleteNeuronType(cdNucleus, ReMoto.FF);
		MotorUnitVO muType;

		// The MUAP of the Fortran ReMoto (scenario settings "muapModel", issue #87): its draws come
		// from a generator of their own, so they change the EMG and nothing else; it is a property of
		// the subject, and follows the seed of the subject when there is one (issue #123)
		java.util.Random muapDraws = muS != null && MotorUnitVO.MUAP_FORTRAN.equals( muS.getMuapModel() )
				? br.remoto.core.model.random.Rng.subjectIndependent( "muap " + cdNucleus ) : null;

		// The fraction of the units with the first-order curve (scenario settings
		// "muapFirstOrderFraction", issue #158); null = half, as in the original
		Double firstOrder = muS != null ? muS.getMuapFirstOrderFraction() : null;

		for(int n = 0; n < motorunits.length; n++)
		{
			String type = motorunits[n].getType();
			String cd = motorunits[n].getCd();
			int index = motorunits[n].getIndex();

			// Bias is used for properties that have two values
			double bias = Gradient.MIDDLE;
			int quantity = 0;

			if( type.equals( ReMoto.S ) )
			{
				quantity = referenceS.getQuantity();
			}
			else if( type.equals( ReMoto.FR ) )
			{
				quantity = referenceFR.getQuantity();
				index -= referenceS.getQuantity();
			}
			else
			{
				quantity = referenceFF.getQuantity();
				index -= ( referenceS.getQuantity() + referenceFR.getQuantity() );
			}

			if( quantity > 1 )
				bias = (double)(index - 1)/(double)(quantity - 1);

			// Set order by the FB size and type for the parameters below.
			// Other parameters assume the default value

			// Always true: no more used
			if( isMerged )
			{
				if( type.equals( ReMoto.S ) )
				{
					gPeak1 = muS.getTwitchTension1();
					gMax1 = muS.getMaxTension1();
					tPeak1 = muS.getContractionTime1();
					gPeak1Raikova = muS.getTwitchTension1Raikova();
					tPeak1Raikova = muS.getContractionTime1Raikova();
					tHalf1Raikova = muS.getHalfRelaxationTimeRaikova1();
					ampEMG1 = muS.getAmpEMG1();
					lambdaEMG1 = muS.getLambdaEMG1();
					b1 = muS.getb1();
					twTet1 = muS.gettwTet1();
					bRaikova1 = muS.getbRaikova1();
					twTetRaikova1 = muS.gettwTetRaikova1();

					gPeak2 = ( muS.getTwitchTension2() + muFR.getTwitchTension1() ) / 2;
					gMax2 = ( muS.getMaxTension2() + muFR.getMaxTension1() ) / 2;
					tPeak2 = ( muS.getContractionTime2() + muFR.getContractionTime1() ) / 2;
					gPeak2Raikova = ( muS.getTwitchTension2Raikova() + muFR.getTwitchTension1Raikova() ) / 2;
					tPeak2Raikova = ( muS.getContractionTime2Raikova() + muFR.getContractionTime1Raikova() ) / 2;
					tHalf2Raikova = (muS.getHalfRelaxationTimeRaikova2() + muFR.getHalfRelaxationTimeRaikova1()) / 2;
					ampEMG2 = ( muS.getAmpEMG2() + muFR.getAmpEMG1() ) / 2;
					lambdaEMG2 = ( muS.getLambdaEMG2() + muFR.getLambdaEMG1() ) / 2;
					b2 = ( muS.getb2() + muFR.getb1() ) / 2;
					twTet2 = ( muS.gettwTet2() + muFR.gettwTet1() ) / 2;
					bRaikova2 = ( muS.getbRaikova2() + muFR.getbRaikova1() ) / 2;
					twTetRaikova2 = ( muS.gettwTetRaikova2() + muFR.gettwTetRaikova1() ) / 2;
				}
				else if( type.equals( ReMoto.FR ) )
				{
					gPeak1 = ( muS.getTwitchTension2() + muFR.getTwitchTension1() ) / 2;
					gMax1 = ( muS.getMaxTension2() + muFR.getMaxTension1() ) / 2;
					tPeak1 = ( muS.getContractionTime2() + muFR.getContractionTime1() ) / 2;
					gPeak1Raikova = ( muS.getTwitchTension2Raikova() + muFR.getTwitchTension1Raikova() ) / 2;
					tPeak1Raikova = ( muS.getContractionTime2Raikova() + muFR.getContractionTime1Raikova() ) / 2;
					tHalf1Raikova = ( muS.getHalfRelaxationTimeRaikova2() + muFR.getHalfRelaxationTimeRaikova1()) / 2;
					ampEMG1 = ( muS.getAmpEMG2() + muFR.getAmpEMG1() ) / 2;
					lambdaEMG1 = ( muS.getLambdaEMG2() + muFR.getLambdaEMG1() ) / 2;
					b1 = ( muS.getb2() + muFR.getb1() ) / 2;
					twTet1 = ( muS.gettwTet2() + muFR.gettwTet1() ) / 2;
					bRaikova1 = ( muS.getbRaikova2() + muFR.getbRaikova1() ) / 2;
					twTetRaikova1 = ( muS.gettwTetRaikova2() + muFR.gettwTetRaikova1() ) / 2;

					gPeak2 = ( muFR.getTwitchTension2() + muFF.getTwitchTension1() ) / 2;
					gMax2 = ( muFR.getMaxTension2() + muFF.getMaxTension1() ) / 2;
					tPeak2 = ( muFR.getContractionTime2() + muFF.getContractionTime1() ) / 2;
					gPeak2Raikova = ( muFR.getTwitchTension2Raikova() + muFF.getTwitchTension1Raikova() ) / 2;
					tPeak2Raikova = ( muFR.getContractionTime2Raikova() + muFF.getContractionTime1Raikova() ) / 2;
					tHalf2Raikova = ( muFR.getHalfRelaxationTimeRaikova2() + muFF.getHalfRelaxationTimeRaikova1() ) / 2;
					ampEMG2 = ( muFR.getAmpEMG2() + muFF.getAmpEMG1() ) / 2;
					lambdaEMG2 = ( muFR.getLambdaEMG2() + muFF.getLambdaEMG1() ) / 2;
					b2 = ( muFR.getb2() + muFF.getb1() ) / 2;
					twTet2 = ( muFR.gettwTet2() + muFF.gettwTet1() ) / 2;
					bRaikova2 = ( muFR.getbRaikova2() + muFF.getbRaikova1() ) / 2;
					twTetRaikova2 = ( muFR.gettwTetRaikova2() + muFF.gettwTetRaikova1() ) / 2;
				}
				else
				{
					gPeak1 = ( muFR.getTwitchTension2() + muFF.getTwitchTension1() ) / 2;
					gMax1 = ( muFR.getMaxTension2() + muFF.getMaxTension1() ) / 2;
					tPeak1 = ( muFR.getContractionTime2() + muFF.getContractionTime1() ) / 2;
					gPeak1Raikova = ( muFR.getTwitchTension2Raikova() + muFF.getTwitchTension1Raikova() ) / 2;
					tPeak1Raikova = ( muFR.getContractionTime2Raikova() + muFF.getContractionTime1Raikova() ) / 2;
					tHalf1Raikova = ( muFR.getHalfRelaxationTimeRaikova2() + muFF.getHalfRelaxationTimeRaikova1() ) / 2;
					ampEMG1 = ( muFR.getAmpEMG2() + muFF.getAmpEMG1() ) / 2;
					lambdaEMG1 = ( muFR.getLambdaEMG2() + muFF.getLambdaEMG1() ) / 2;
					b1 = ( muFR.getb2() + muFF.getb1() ) / 2;
					twTet1 = ( muFR.gettwTet2() + muFF.gettwTet1() ) / 2;
					bRaikova1 = ( muFR.getbRaikova2() + muFF.getbRaikova1() ) / 2;
					twTetRaikova1 = ( muFR.gettwTetRaikova2() + muFF.gettwTetRaikova1() ) / 2;

					gPeak2 = muFF.getTwitchTension2();
					gMax2 = muFF.getMaxTension2();
					tPeak2 = muFF.getContractionTime2();
					gPeak2Raikova = muFF.getTwitchTension2Raikova();
					tPeak2Raikova = muFF.getContractionTime2Raikova();
					tHalf2Raikova = muFF.getHalfRelaxationTimeRaikova2();
					ampEMG2 = muFF.getAmpEMG2();
					lambdaEMG2 = muFF.getLambdaEMG2();
					b2 = muFF.getb2();
					twTet2 = muFF.gettwTet2();
					bRaikova2 = muFF.getbRaikova2();
					twTetRaikova2 = muFF.gettwTetRaikova2();
				}

				motorunits[n].setGpeak( Gradient.linear(gPeak1, gPeak2, bias ) );
				motorunits[n].setGmax( Gradient.linear(gMax1, gMax2, bias ) );
				motorunits[n].setTpeak( Gradient.linear(tPeak1, tPeak2, bias ) );

				motorunits[n].setGpeakRaikova( Gradient.linear(gPeak1Raikova, gPeak2Raikova, bias ) );
				motorunits[n].setTpeakRaikova( Gradient.linear(tPeak1Raikova, tPeak2Raikova, bias ) );
				motorunits[n].setTHalfRaikova( Gradient.linear(tHalf1Raikova, tHalf2Raikova, bias ) );

				motorunits[n].setB(Gradient.linear(b1, b2, bias));
				motorunits[n].setTwTet(Gradient.linear(twTet1, twTet2, bias));

				motorunits[n].setBRaikova(Gradient.linear(bRaikova1, bRaikova2, bias));
				motorunits[n].setTwTetRaikova(Gradient.linear(twTetRaikova1, twTetRaikova2, bias));

				motorunits[n].setAmpEMG( Gradient.linear(ampEMG1, ampEMG2, bias ) );
				motorunits[n].setLambdaEMG( Gradient.linear(lambdaEMG1, lambdaEMG2, bias ) );
			}
			else
			{
				if( type.equals( ReMoto.S ) )
					muType = muS;
				else if( type.equals( ReMoto.FR ) )
					muType = muFR;
				else
					muType = muFF;

				motorunits[n].setGpeak( Gradient.linear(muType.getTwitchTension1(), muType.getTwitchTension2(), bias ) );
				motorunits[n].setGmax( Gradient.linear(muType.getMaxTension1(), muType.getMaxTension2(), bias ) );
				motorunits[n].setTpeak( Gradient.linear(muType.getContractionTime1(), muType.getContractionTime2(), bias ) );

				motorunits[n].setGpeakRaikova( Gradient.linear(muType.getTwitchTension1Raikova(), muType.getTwitchTension2Raikova(), bias ) );
				motorunits[n].setTpeakRaikova( Gradient.linear(muType.getContractionTime1Raikova(), muType.getContractionTime2Raikova(), bias ) );
				motorunits[n].setTHalfRaikova( Gradient.linear(muType.getHalfRelaxationTimeRaikova1(), muType.getHalfRelaxationTimeRaikova2(), bias ) );

				motorunits[n].setB(Gradient.linear(muType.getb1(), muType.getb2(), bias));
				motorunits[n].setTwTet(Gradient.linear(muType.gettwTet1(), muType.gettwTet2(), bias));

				motorunits[n].setBRaikova(Gradient.linear(muType.getbRaikova1(), muType.getbRaikova2(), bias));
				motorunits[n].setTwTetRaikova(Gradient.linear(muType.gettwTetRaikova1(), muType.gettwTetRaikova2(), bias));

				motorunits[n].setAmpEMG( Gradient.linear(muType.getAmpEMG1(), muType.getAmpEMG2(), bias ) );
				motorunits[n].setLambdaEMG( Gradient.linear(muType.getLambdaEMG1(), muType.getLambdaEMG2(), bias ) );
			}

			// The fatigue of the unit (scenario settings "muscleFatigue", issue #105): the fatigability
			// of its own type, the same in every unit of the type; a unit of a type without one does
			// not tire, as in the original
			MotorUnitVO own = type.equals( ReMoto.S ) ? muS : type.equals( ReMoto.FR ) ? muFR : muFF;
			if( own != null && own.getFatigability() > 0 )
				motorunits[n].unit().setFatigue( new br.remoto.core.model.muscle.Fatigue( own.getFatigability() ) );

			if( conf.getMuDistribution() == ReMoto.muDistributionPreset )
			{
				Point point = (Point)muPresetPosition.get( cdNucleus + cd );

				if( point != null )
				{
					// Place motor-unit center in a preset position inside the muscle
					motorunits[n].presetSpatialDistribution( point.getY(), point.getZ(), thickness, skinLayer, tauAttenuation, cteEnlargement, n, motorunits.length );
				}
				else
				{
					// Place motor-unit center in a random position inside the muscle
					motorunits[n].randomSpatialDistribution( thickness, skinLayer, tauAttenuation, cteEnlargement );
				}
			}
			else if( conf.getMuDistribution() == ReMoto.muDistributionLinear )
			{
				// Place motor-unit center in a linear position inside the muscle
				motorunits[n].linearSpatialDistribution( thickness, skinLayer, tauAttenuation, cteEnlargement, n, motorunits.length );
			}
			else
			{
				// Place motor-unit center in a random position inside the muscle
				motorunits[n].randomSpatialDistribution( thickness, skinLayer, tauAttenuation, cteEnlargement );
			}

			// As MotorUnit.f90 of ReMoto_AIDP, in its order: the curve of Hermite-Rodriguez,
			// int(u + 1.5), and 5% of Gaussian dispersion on the amplitude and on the duration
			if( muapDraws != null )
			{
				motorunits[n].unit().setFortranMuap( true );
				motorunits[n].unit().setHrType( muapDraws.nextDouble() < ( firstOrder == null ? 0.5 : firstOrder ) ? 1 : 2 );
				motorunits[n].setAmpEMG( motorunits[n].getAmpEMG() * ( 1 + 0.05 * muapDraws.nextGaussian() ) );
				motorunits[n].setLambdaEMG( motorunits[n].getLambdaEMG() * ( 1 + 0.05 * muapDraws.nextGaussian() ) );
			}
			else if( firstOrder != null )
			{
				motorunits[n].unit().setHrType( firstOrderCurve( motorunits[n].unit().index(), firstOrder ) ? 1 : 2 );
			}
		}

		reinnervate( conf, cdNucleus, referenceS, motorunits );
	}

	/**
	 * Whether the unit of this index has the first-order curve of Hermite-Rodriguez in the MUAP of the
	 * original, given the fraction of the units that have it (scenario settings
	 * "muapFirstOrderFraction", issue #158): those whose index carries floor(index · fraction) one step
	 * up, so floor(N · fraction) of the units 1 to N have it, spread evenly along the pool. With 0.5,
	 * the units of even index, as the original.
	 */
	static boolean firstOrderCurve( int index, double fraction )
	{
		return Math.floor( index * fraction + 1e-9 ) > Math.floor( ( index - 1 ) * fraction + 1e-9 );
	}

	/**
	 * Reinnervation (scenario settings "reinnervation", issue #91): the units that stay after a loss of
	 * motoneurons adopt the given fraction of the fibers of the lost ones. Every unit that stays takes
	 * the same share, so its force and its MUAP are multiplied by the same factor,
	 * {@code 1 + fraction · (maximum of the lost units) / (maximum of the units that stay)}. The maximum
	 * of a unit is what the muscle in use sums as the maximum of the pool: the peak of the twitch times
	 * its twitch–tetanus ratio, those of Raikova when the muscle uses that twitch, and 1 for each unit
	 * in the muscle of distribution moments, whose activation has no amplitude. With the whole fraction,
	 * the units that stay reach the maximum of the whole pool.
	 *
	 * <p>The sums the muscles normalize by are not changed: they stand for the capacity of the whole
	 * muscle, whose fibers are the same. Nothing is drawn, so every other unit and draw is the same.
	 * Without a loss, or without the setting, every factor stays 1 and nothing changes.
	 *
	 * <p>With the rule {@code "neighbors"} (scenario settings "reinnervationRule", issue #122) the same
	 * fibers are adopted in all, but not in the same share: see {@link #adoptedByNeighbors}.
	 */
	private static void reinnervate( Configuration conf, String cdNucleus, NeuronVO reference, MotorUnit[] motorunits )
	{
		double fraction = reference == null ? 0 : reference.getReinnervation();
		if( fraction <= 0 || motorunits.length == 0 )
			return;

		String model = motorunits[0].getCdMuscleModel();
		MotorUnitVO typeS = conf.getMotorUnitType( cdNucleus, ReMoto.S );
		boolean raikova = ReMoto.Raikova.equals( model ) || ( ReMoto.Hill.equals( model ) && typeS != null
				&& MotorUnitVO.HILL_RAIKOVA.equals( typeS.getHillActivation() ) );

		double lost = 0;
		double kept = 0;
		for( MotorUnit mu : motorunits )
		{
			double maximum = ReMoto.DistributionMoments.equals( model ) ? 1
					: raikova ? mu.getGpeakRaikova() * mu.getTwTetRaikova() : mu.getGpeak() * mu.getTwTet();
			if( mu.isLost() )
				lost += maximum;
			else
				kept += maximum;
		}
		if( lost == 0 || kept == 0 )
			return;

		if( NeuronVO.REINNERVATION_NEIGHBORS.equals( reference.getReinnervationRule() ) )
		{
			double[] maxima = new double[motorunits.length];
			boolean[] lostUnits = new boolean[motorunits.length];
			for( int n = 0; n < motorunits.length; n++ )
			{
				MotorUnit mu = motorunits[n];
				maxima[n] = ReMoto.DistributionMoments.equals( model ) ? 1
						: raikova ? mu.getGpeakRaikova() * mu.getTwTetRaikova() : mu.getGpeak() * mu.getTwTet();
				lostUnits[n] = mu.isLost();
			}
			// a property of the subject, from a generator of its own: no other draw changes
			java.util.Random draws = br.remoto.core.model.random.Rng.subjectIndependent( "reinnervation " + cdNucleus );
			double[] adopted = adoptedByNeighbors( maxima, lostUnits, fraction, draws );
			for( int n = 0; n < motorunits.length; n++ )
				if( !lostUnits[n] )
					motorunits[n].setReinnervation( 1 + adopted[n] / maxima[n] );
			return;
		}

		double factor = 1 + fraction * lost / kept;
		for( MotorUnit mu : motorunits )
			if( !mu.isLost() )
				mu.setReinnervation( factor );
	}

	/**
	 * The shares of the adopted fibers by the rule of the model of motor unit loss and collateral
	 * reinnervation of Sleutjes et al. (2023, J Neural Eng 20:056039), issue #122. There, each unit
	 * that degenerates hands its potential, times the efficacy of the reinnervation, to at most eight
	 * neighbors drawn at random among the units whose territory overlaps its own; the eight are
	 * ranked from the largest to the smallest and take the weights 0.35, 0.35, 0.1, 0.1, 0.03, 0.03,
	 * 0.02 and 0.02. Here each lost unit, in the order of the pool, hands {@code fraction} times its
	 * maximum to eight units that stay, drawn without replacement, ranked by their maximum (the lower
	 * index first among equals), with those weights; with fewer than eight units that stay, all of
	 * them, with the first weights scaled to sum to 1, so the fibers adopted in all are always
	 * {@code fraction} times the maximum of the lost units, as with the uniform rule.
	 *
	 * <p>Three choices differ from that model. Every unit that stays is a neighbor: the units of
	 * ReMoto have a position but no territory, and the cut-off of overlap of the model, 40%, barely
	 * restricts the neighbors until few units remain. The lost units are handed out at once, from
	 * their own fibers, where the model loses one unit at a time and a unit that had adopted fibers
	 * hands them on when it is lost. And no fiber is left unadopted for want of a neighbor.
	 *
	 * @param maxima the maximum of each unit, the measure of its fibers
	 * @param lost which units are lost
	 * @param fraction the fraction of the fibers of the lost units that is adopted
	 * @param draws the generator of the neighbors
	 * @return the maximum each unit adopts, 0 for the lost units
	 */
	static double[] adoptedByNeighbors( double[] maxima, boolean[] lost, double fraction, java.util.Random draws )
	{
		int kept = 0;
		for( boolean l : lost )
			if( !l )
				kept++;
		int[] staying = new int[kept];
		for( int n = 0, k = 0; n < lost.length; n++ )
			if( !lost[n] )
				staying[k++] = n;

		int neighbors = Math.min( NEIGHBOR_WEIGHTS.length, kept );
		double scale = 0;
		for( int k = 0; k < neighbors; k++ )
			scale += NEIGHBOR_WEIGHTS[k];

		double[] adopted = new double[maxima.length];
		Integer[] chosen = new Integer[neighbors];
		for( int n = 0; n < maxima.length; n++ )
		{
			if( !lost[n] )
				continue;
			// a partial shuffle draws the neighbors without replacement, whatever the order it left
			for( int k = 0; k < neighbors; k++ )
			{
				int r = k + draws.nextInt( kept - k );
				int swap = staying[k];
				staying[k] = staying[r];
				staying[r] = swap;
				chosen[k] = staying[k];
			}
			java.util.Arrays.sort( chosen, ( a, b ) -> maxima[a] != maxima[b] ? Double.compare( maxima[b], maxima[a] ) : Integer.compare( a, b ) );
			for( int k = 0; k < neighbors; k++ )
				adopted[chosen[k]] += fraction * maxima[n] * NEIGHBOR_WEIGHTS[k] / scale;
		}
		return adopted;
	}

	/** The weights of the eight neighbors, from the largest to the smallest (Sleutjes et al., 2023). */
	private static final double[] NEIGHBOR_WEIGHTS = { 0.35, 0.35, 0.1, 0.1, 0.03, 0.03, 0.02, 0.02 };

	public void createJoint(Configuration conf, Neuron[][] neurons,
			MusculotendonSuperClass[] musculotendons, MuscleSpindle[] spindles,
			GolgiTendonOrgan[] gtos, Joint joint) {
		createMusculotendons(conf, neurons, spindles, gtos, musculotendons);

		if(ReMoto.isometricAnkle(JointModel)){
			AnkleIsometricModel ankleIsometricModel = new AnkleIsometricModel(conf, musculotendons);
			joint.setAnkleModel(ankleIsometricModel);


			for(int i = 0; i < numActiveMuscles; i++){
				musculotendons[i].setAssociatedJoint(joint.getAnkleModel());
			}
		}
		else if(JointModel.equals("pendulum")){
			InvertedPendulumModel invertedPendulumModel = new InvertedPendulumModel(conf, musculotendons);
			joint.setAnkleModel2(invertedPendulumModel);


			for(int i = 0; i < numActiveMuscles; i++){
				musculotendons[i].setAssociatedJoint2(joint.getAnkleModel2());
			}
		}
		else if(JointModel.equals("position")){
			PositionTaskModel positionTaskModel = new PositionTaskModel(conf, musculotendons);
			joint.setAnkleModel3(positionTaskModel);


			for(int i = 0; i < numActiveMuscles; i++){
				musculotendons[i].setAssociatedJoint3(joint.getAnkleModel3());
			}
		}
		else{
			throw ReMoto.unknownModel("cdJointModel", JointModel, ReMoto.JOINT_MODELS);
		}
	}
}
