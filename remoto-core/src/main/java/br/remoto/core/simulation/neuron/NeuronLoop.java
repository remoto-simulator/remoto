package br.remoto.core.simulation.neuron;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.neuron.MotoneuronRow;
import br.remoto.core.simulation.Nerve;

/**
 * The neurons of a run in the order they are updated. The motoneurons of pulse channels stand side by side in a
 * {@link MotoneuronRow}, and one with nothing to do in a step but the membrane advances there, without a look at the
 * object of the neuron, whose memory costs more than the equations (issue #254). Every other neuron, and a motoneuron
 * with a spike in the axon, a stimulated nerve, an injected current or signals to store, is updated by its own
 * {@link Neuron#atualize}. The order and the results are those of calling it for each one.
 */
public final class NeuronLoop
{
	private final Neuron neurons[];

	// The place of each neuron in the row, or -1
	private final int places[];
	private final MotoneuronRow row;

	// By place in the row: the nerve of the axon, and whether the motoneuron has more to do than the membrane
	private final Nerve nerves[];
	private final boolean whole[];

	/** Takes the membranes of these neurons to a row, with the state they have. */
	public NeuronLoop(Neuron neurons[])
	{
		this.neurons = neurons;
		this.places = new int[neurons.length];

		List<MotoneuronMembrane> membranes = new ArrayList<>();

		for( int n = 0; n < neurons.length; n++ )
			places[n] = neurons[n].getClass() == Motoneuron.class
					&& ((Motoneuron)neurons[n]).membrane() instanceof MotoneuronMembrane m && membranes.add(m)
					? membranes.size() - 1 : -1;

		this.row = MotoneuronRow.gather(membranes);

		if( row == null )
			Arrays.fill(places, -1);

		this.nerves = new Nerve[membranes.size()];
		this.whole = new boolean[membranes.size()];

		for( int n = 0; n < neurons.length; n++ )
		{
			if( places[n] < 0 )
				continue;

			nerves[places[n]] = ((Motoneuron)neurons[n]).getNerve();
			whole[places[n]] = !((Motoneuron)neurons[n]).onlyMembrane();
		}
	}

	public int size()
	{
		return neurons.length;
	}

	/** Updates the n-th neuron at the time t. */
	public void atualize(int n, double t)
	{
		int i = places[n];

		if( i < 0 )
		{
			neurons[n].atualize(t);
			return;
		}

		if( whole[i] || nerves[i] != null && nerves[i].isActive() )
		{
			Motoneuron neu = (Motoneuron)neurons[n];
			neu.atualize(t);
			whole[i] = !neu.onlyMembrane();
			return;
		}

		try
		{
			row.stepDendrite(i, t);
		}
		catch( RuntimeException e )
		{
			throw ((Motoneuron)neurons[n]).failed("MN.atualizeDendrite: ", e);
		}

		boolean fired;

		try
		{
			fired = row.stepSoma(i, t);

			if( fired )
				((Motoneuron)neurons[n]).somaFired();

			row.checkPersistentInwardCurrent(i, t);
		}
		catch( RuntimeException e )
		{
			throw ((Motoneuron)neurons[n]).failed("MN.atualizeSoma: ", e);
		}

		if( fired )
		{
			Motoneuron neu = (Motoneuron)neurons[n];
			neu.atualizeAfterMembrane(t);
			whole[i] = !neu.onlyMembrane();
		}
	}
}
