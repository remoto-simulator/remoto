package br.remoto.core.simulation.util;

import java.util.ArrayList;

public class Sample
{
	private double frequency;
	private double baseFrequency;
	private int it;
	private int order;

	/**
	 * Um contador de decimação por série, para a variante que guarda várias séries na mesma lista.
	 *
	 * <p>Antes havia um contador só, compartilhado: com {@code order > 1} ele era avançado pela
	 * chamada de todas as séries juntas, então a decimação se distribuía entre elas em vez de
	 * valer para cada uma. Com seis unidades motoras guardadas e {@code order = 2}, metade delas
	 * nunca era amostrada e simplesmente não saía na saída; com {@code order = 4}, três quartos.
	 *
	 * <p>Como {@code order = baseFrequency / frequency} e a frequência de decimação é fixa em
	 * 20000 Hz, {@code order} vale 1 no passo padrão de 0,05 ms — e aí o contador compartilhado
	 * guardava toda chamada, igual a um contador por série. O defeito era latente no padrão e
	 * disparava em qualquer passo mais fino, isto é, justamente em quem refina o passo para
	 * conferir convergência.
	 *
	 * <p>Chamado só da thread da simulação: a atualização paralela toca neurônios, não músculo.
	 */
	private final java.util.Map<String, int[]> itByIndex = new java.util.HashMap<>();

	public Sample (double frequency, double baseFrequency){
		this.frequency = frequency;
		this.baseFrequency = baseFrequency;

		order = (int) (baseFrequency / frequency);

		it = 0;
	}

	public void sample(ArrayList storeList, String index, double t, double y){
		int[] counter = itByIndex.computeIfAbsent(index, k -> new int[1]);

		if(counter[0] == 0 || counter[0] == order){
			storeList.add(new Signal( index, y, t));
			counter[0] = 0;
		}

		counter[0]++;
	}

	/**
	 * Mesma decimação, para uma série de um observável só: guarda em vetores primitivos,
	 * sem criar um objeto por amostra. Os instantes e os valores são idênticos aos da
	 * variante acima.
	 */
	public void sample(DoubleSeries store, double t, double y){
		if(it == 0 || it == order){
			store.add(t, y);
			it = 0;
		}

		it++;
	}
}
