package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.GatedChannel;
import br.remoto.core.model.channel.SodiumChannel;
import br.remoto.core.model.synapse.SynapseGroup;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** A membrana dos neurônios espinhais, sem rede em volta: repouso, carga por corrente e disparo. */
class SpinalMembraneTest {

    private static final double STEP = 0.05;

    private static final MembraneSettings SETTINGS = new MembraneSettings() {
        public double step() { return STEP; }
        public double stepByTwo() { return STEP / 2; }
        public double stepBySix() { return STEP / 6; }
        public double gammaCa() { return 0; }
        public double motoneuronSomaRefractoryPeriod() { return 5; }
    };

    @Test
    void semEntradaOMotoneuronioFicaEmRepouso() {
        MotoneuronMembrane mn = motoneuron(null);
        for (int i = 0; i < 2000; i++) {
            double t = i * STEP;
            mn.stepDendrite(t);
            assertThat(mn.stepSoma(t)).isFalse();
        }
        assertThat(mn.vs()).isZero();
        assertThat(mn.vd()).isZero();
    }

    @Test
    void abaixoDoLimiarOSomaCarregaAteOEquilibrio() {
        // corrente de 1 nA no soma: no equilíbrio, I = gLeakSoma·Vs + gCoupling·(Vs − Vd) e
        // gCoupling·(Vs − Vd) = gLeakDend·Vd
        MotoneuronMembrane mn = motoneuron(t -> 1.0);
        mn.setThreshold(1000);
        for (int i = 0; i < 40_000; i++) {
            double t = i * STEP;
            mn.stepDendrite(t);
            mn.stepSoma(t);
        }
        double gs = 0.1;
        double gd = 0.05;
        double gc = 0.2;
        double vd = gc / (gc + gd);
        double vs = 1.0 / (gs + gc - gc * vd);
        assertThat(mn.vs()).isCloseTo(vs, within(1e-6));
        assertThat(mn.vd()).isCloseTo(vd * vs, within(1e-6));
    }

    @Test
    void acimaDoLimiarDisparaERespeitaORefratario() {
        MotoneuronMembrane mn = motoneuron(t -> 20.0);
        mn.setThreshold(10);
        // O instante do disparo vem de somaSpikeTime(), interpolado dentro do passo, e não do t
        // da grade — é o que Motoneuron e Interneuron passam a addSomaSpike. Lendo o t da grade o
        // intervalo apareceria como 4,95 ms, porque stepSoma volta true no passo cujo FIM alcança o
        // fim do refratário; lendo o instante registrado ele é exatamente o refratário, que é a
        // melhoria que a interpolação traz (antes era 5,05 ms, o primeiro ponto da grade DEPOIS dele).
        double lastSpike = Double.NEGATIVE_INFINITY;
        int spikes = 0;
        for (int i = 0; i < 4000; i++) {
            double t = i * STEP;
            mn.stepDendrite(t);
            if (mn.stepSoma(t)) {
                double instante = mn.somaSpikeTime();
                if (spikes > 0) {
                    // O trem tem os dois regimes: o primeiro intervalo é dado pelo LIMIAR
                    // (~5,88 ms, porque no modelo de pulsos a pós-hiperpolarização do potássio
                    // lento leva o soma abaixo do limiar e ele precisa voltar), e os seguintes
                    // pelo TETO do refratário, batendo nele exatamente — 5,00 ms.
                    //
                    // Daí o >= e não o >. Antes da interpolação o teto era inatingível: o portão
                    // refratário só podia abrir num múltiplo do passo, e com 5 ÷ 0,05 = 100 o
                    // primeiro ponto elegível era o 101º, dando 5,05 ms. Nenhum intervalo podia
                    // valer 5,00, e por isso o > bastava. Agora o piso é atingido, e exigir
                    // estritamente maior seria proibir justamente a melhoria.
                    // A comparação é sobre o INSTANTE e não sobre a diferença: spikeInstant
                    // devolve max(cruzamento, último + refratário), o que garante
                    // instante >= último + 5 exatamente, mas a subtração (último + 5) - último
                    // perde um bit e dá 4,999999999999999. Comparar a diferença com 5 testaria a
                    // aritmética de ponto flutuante, não o modelo.
                    assertThat(instante)
                            .as("o refratário de 5 ms é um piso: o disparo não pode ser registrado "
                                    + "antes de último + refratário, e com o instante interpolado "
                                    + "esse piso é atingido exatamente em vez de 5,05")
                            .isGreaterThanOrEqualTo(lastSpike + 5);
                }
                mn.fireSoma(instante);
                lastSpike = instante;
                spikes++;
            }
        }
        assertThat(spikes).isGreaterThan(3);
    }

    @Test
    void interneuronioUsaORefratarioDoProprioTipo() {
        InterneuronMembrane in = new InterneuronMembrane(SETTINGS);
        in.setSomaRefractoryPeriod(15);
        configure(in);
        in.setInjection(t -> 20.0);
        in.setThreshold(10);
        in.reset();
        double lastSpike = Double.NEGATIVE_INFINITY;
        int disparos = 0;
        for (int i = 0; i < 4000; i++) {
            double t = i * STEP;
            if (in.stepSoma(t)) {
                double instante = in.somaSpikeTime();
                if (disparos > 0) {
                    assertThat(instante - lastSpike)
                            .as("o interneurônio usa o refratário do próprio tipo, 15 ms, e com o "
                                    + "instante interpolado o intervalo é exatamente esse")
                            .isCloseTo(15.0, within(1e-9));
                }
                in.fireSoma(instante);
                lastSpike = instante;
                disparos++;
            }
        }
        assertThat(lastSpike).isPositive();
        assertThat(disparos).isGreaterThan(1);
    }

    private static MotoneuronMembrane motoneuron(java.util.function.DoubleUnaryOperator somaInjection) {
        MotoneuronMembrane mn = new MotoneuronMembrane(SETTINGS);
        configure(mn);
        mn.setCapacitanceDend(1.0);
        mn.setGLeakDend(0.05);
        mn.setGCoupling(0.2);
        mn.setThresholdCa(1000);
        mn.setCa(GatedChannel.calcium(0.1, 140, 1, 1, 1));
        mn.setInjection(somaInjection, null);
        mn.reset();
        return mn;
    }

    private static void configure(SpinalMembrane m) {
        m.setCapacitanceSoma(1.0);
        m.setGLeakSoma(0.1);
        m.setNa(new SodiumChannel(10, 120, 0.6, 22, 13, 0.5, 4));
        m.setKf(GatedChannel.fastPotassium(5, -10, 0.6, 1.5, 0.1));
        m.setKs(GatedChannel.slowPotassium(1, -10, 0.6, 1.5, 0.025));
        SynapseGroup none = new SynapseGroup(70, 1, 1, 1.1, 0.19, false);
        m.setDendExcit(none);
        m.setDendInhib(none);
        m.setSomaExcit(none);
        m.setSomaInhib(none);
    }
}
