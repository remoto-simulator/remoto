package br.remoto.core.simulation.util;

import java.util.ArrayList;

public class Sample
{
	private double frequency;
	private double baseFrequency;
	private int it;
	private int order;

	/**
	 * One decimation counter per series, for the variant that keeps several series in one list.
	 *
	 * <p>There used to be a single, shared counter: with {@code order > 1} the calls of all the
	 * series together advanced it, so the decimation was spread among them instead of holding for
	 * each one. With six stored motor units and {@code order = 2}, half of them were never sampled
	 * and were simply missing from the output; with {@code order = 4}, three quarters.
	 *
	 * <p>As {@code order = baseFrequency / frequency} and the decimation frequency is fixed at
	 * 20000 Hz, {@code order} is 1 at the default step of 0.05 ms, and there the shared counter kept
	 * every call, the same as one counter per series. The defect was latent at the default and
	 * showed at any finer step, that is, exactly for whoever refines the step to check convergence.
	 *
	 * <p>Called only from the thread of the simulation: the parallel update touches neurons, not
	 * muscle.
	 */
	private final java.util.Map<String, int[]> itByIndex = new java.util.HashMap<>();

	public Sample (double frequency, double baseFrequency){
		this.frequency = frequency;
		this.baseFrequency = baseFrequency;

		// at least 1: with a step above 0.05 ms the ratio is below 1, there is nothing to thin, and an
		// order of 0 kept the first sample only, because the counter never came back to it (engine dec1)
		order = Math.max(1, (int) (baseFrequency / frequency));

		it = 0;
	}

	public void sample(SignalLog storeList, String index, double t, double y){
		int[] counter = itByIndex.computeIfAbsent(index, k -> new int[1]);

		if(counter[0] == 0 || counter[0] == order){
			storeList.add(index, y, t);
			counter[0] = 0;
		}

		counter[0]++;
	}

	/**
	 * The same decimation, for a series of one observable: it keeps the samples in primitive arrays,
	 * without an object per sample. The instants and the values are identical to those of the variant
	 * above.
	 */
	public void sample(DoubleSeries store, double t, double y){
		if(it == 0 || it == order){
			store.add(t, y);
			it = 0;
		}

		it++;
	}
}
