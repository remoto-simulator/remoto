package br.remoto.core.model.neuron;

import br.remoto.core.model.synapse.SynapseGroup;

/**
 * O que a simulação pede de qualquer membrana, independente de como os canais iônicos são
 * modelados: o potencial do soma, o limiar, o instante do último disparo, as capacitâncias e
 * condutâncias de fuga do soma, e os quatro grupos de sinapses.
 *
 * <p>Deliberadamente fora daqui: os canais de pulso ({@code na}, {@code kf}, {@code ks}), que são
 * da formulação de {@link SpinalMembrane} e não de toda membrana, e tudo que pressupõe dois
 * compartimentos, que fica em {@link MotoneuronMembraneModel}. É essa separação que permite uma
 * segunda família de membrana — com cinética contínua, por exemplo — sem herdar os campos da
 * primeira.
 *
 * <p>Interface selada: uma família nova entra aqui ou em {@link MotoneuronMembraneModel}, de modo
 * que o compilador aponte todo lugar que precise tratá-la.
 */
public sealed interface Membrane permits SpinalMembrane, MotoneuronMembraneModel {

    /**
     * O instante, dentro do passo {@code [t, t + h]}, em que o soma de fato dispara: o cruzamento
     * do limiar ou a expiração do refratário, o que vier depois.
     *
     * <p>O cruzamento é interpolado linearmente entre o potencial no início e no fim do passo. O
     * RK4 daria informação para uma Hermite cúbica, mas {@code k4} é a derivada num ponto
     * predito e não exatamente {@code v'(t + h)}; a reta é defensável e não finge precisão que
     * não há.
     *
     * <p>Quando o potencial já estava acima do limiar no início do passo não há cruzamento a
     * interpolar — o neurônio está acima desde antes, porque o modelo <b>não</b> devolve a
     * membrana ao repouso no disparo —, e aí o instante é só o do portão refratário.
     */
    static double spikeInstant(double t, double step, double vsBefore, double vsAfter,
                               double threshold, double lastSpike, double refractory) {
        double crossing = vsBefore >= threshold || vsAfter == vsBefore
                ? t
                : t + step * (threshold - vsBefore) / (vsAfter - vsBefore);
        return StrictMath.max(crossing, lastSpike + refractory);
    }

    /** Volta ao repouso: potencial em 0, nenhum disparo, canais fechados. */
    void reset();

    /** Um disparo do soma no instante {@code t}. */
    void fireSoma(double t);

    /**
     * O instante do disparo que o último {@code stepSoma} reportou, interpolado dentro do passo.
     *
     * <p>Antes o disparo era carimbado no instante da grade — o <b>início</b> do passo em que a
     * condição passou a valer, já que {@code stepSoma(t)} integra de {@code t} a {@code t + h} e
     * testa o valor final. O erro era O(h) e, pior, tinha sinal: o portão refratário
     * {@code t − último > refratário} só podia abrir num múltiplo do passo, então o intervalo
     * entre disparos saía arredondado para cima. Com refratário de 5 ms e passo de 0,05 ms,
     * 5 ÷ 0,05 = 100 exatamente e o primeiro ponto elegível é o 101º: intervalo de <b>5,05 ms</b>,
     * taxa de 198,02 Hz em vez de 200. Refinar o passo reduzia esse arredondamento, e era por isso
     * que a contagem de disparos subia monotonicamente ao refinar
     * ({@code campanha/fase2/RESUMO-2-convergencia.md}).
     */
    double somaSpikeTime();

    /** Potencial do soma, medido a partir do repouso (mV). */
    double vs();

    void setVs(double vs);

    /** Capacitância do soma (nF). */
    double capacitanceSoma();

    void setCapacitanceSoma(double c);

    /** Condutância de fuga do soma (uS). */
    double gLeakSoma();

    void setGLeakSoma(double g);

    /** Limiar de disparo do soma (mV acima do repouso). */
    double threshold();

    void setThreshold(double threshold);

    /** Instante do último disparo do soma (ms), ou o "nunca" do modelo. */
    double tSomaSpike();

    void setTSomaSpike(double t);

    SynapseGroup dendExcit();

    void setDendExcit(SynapseGroup g);

    SynapseGroup dendInhib();

    void setDendInhib(SynapseGroup g);

    SynapseGroup somaExcit();

    void setSomaExcit(SynapseGroup g);

    SynapseGroup somaInhib();

    void setSomaInhib(SynapseGroup g);
}
