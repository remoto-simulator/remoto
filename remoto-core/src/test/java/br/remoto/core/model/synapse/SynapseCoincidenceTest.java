package br.remoto.core.model.synapse;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dois eventos sinápticos que caem no mesmo passo de integração têm de entregar a mesma carga que
 * dois eventos em passos vizinhos.
 *
 * <p><b>Por que este teste existe.</b> {@link SynapseGroup#value(double)} calcula {@code sumOn} e
 * {@code sumOff} uma vez no topo da chamada e depois percorre a fila de chegadas chamando
 * {@code start} para cada evento cuja hora passou. Até 29/11/2026, dentro de {@code start},
 * {@code ron} recebia uma <b>atribuição</b> a partir de {@code sumOn}, que não era recalculado
 * entre as chamadas: com dois ou mais eventos no mesmo passo, a segunda atribuição sobrescrevia a
 * primeira e descartava a contribuição dela para a condição inicial da exponencial. {@code non}
 * acumulava certo — é o alvo assintótico —, e por isso a perda era parcial em vez de total.
 *
 * <p>O déficit medido era de 6,53% com dois eventos coincidentes e 11,42% com oito, exatamente
 * {@code (N-1) × 0,005005}: cada evento além do primeiro perdia uma quantidade fixa de carga.
 *
 * <p><b>Por que importa.</b> Numa rede, as coincidências por passo são proporcionais ao passo, de
 * modo que refinar o passo recuperava carga e aumentava a força — era a causa do viés do passo
 * medido na Fase 2. No cenário 24 a força média do sóleo subiu 17,3% com a correção, e a varredura
 * H/M passou a recrutar motoneurônios num reflexo H que era nulo. Ver
 * {@code campanha/ACHADOS-PARA-OS-AUTORES.md}, seção 4.3b.
 *
 * <p>O golden master cobre isto de lado, porque qualquer mudança nele aparece; este teste cobre a
 * invariante <b>pelo nome</b>, para que uma regressão diga o que quebrou em vez de só apontar um
 * hash diferente.
 */
class SynapseCoincidenceTest {

    /** Sinapse excitatória do cenário 24, núcleo SOL. */
    private static final double E = 70;
    private static final double TPEAK = 0.2;
    private static final double TMAX = 1;
    private static final double ALPHA = 0.5;
    private static final double BETA = 2.5;

    private static final double ATRASO = 0.3;
    private static final double PASSO = 0.05;
    private static final double JANELA = 30;

    @Test
    void eventosNoMesmoPassoEntregamAMesmaCargaQueEventosEmPassosSeparados() {
        for (int n = 1; n <= 8; n++) {
            double juntos = carga(n, 0);
            double separados = carga(n, PASSO * 3);

            assertThat(juntos)
                    .as("%d eventos no mesmo passo contra %d em passos separados: a carga entregue "
                            + "tem de ser a mesma. Se este teste falhar com os coincidentes "
                            + "entregando MENOS, start() ou stop() voltaram a atribuir ron a partir "
                            + "de um sumOn que não foi recalculado entre as chamadas", n, n)
                    .isCloseTo(separados, org.assertj.core.data.Offset.offset(separados * 1e-9));
        }
    }

    @Test
    void aCargaEProporcionalAoNumeroDeEventos() {
        double um = carga(1, 0);
        for (int n = 2; n <= 8; n++) {
            assertThat(carga(n, 0))
                    .as("%d eventos coincidentes têm de entregar %d vezes a carga de um", n, n)
                    .isCloseTo(n * um, org.assertj.core.data.Offset.offset(um * 1e-9));
        }
    }

    @Test
    void aCargaDeUmaSalvaNaoDependeDoPasso() {
        // oito eventos espalhados em 0,1 ms: no passo grosso caem juntos, no fino separados.
        // Antes da correção esta série ia de 0,2766 a 0,3068 — mais de 5% de variação, que
        // desaparecia só quando o passo ficava fino o bastante para separá-los (0,1/8 = 0,0125).
        double referencia = cargaComPasso(8, 0.1 / 8, 0.003125);
        for (double h : new double[] {0.2, 0.1, 0.05, 0.025, 0.0125}) {
            assertThat(cargaComPasso(8, 0.1 / 8, h))
                    .as("carga de uma salva de 8 eventos em 0,1 ms, com passo de %s ms: não pode "
                            + "depender do passo além do erro de amostragem da integral", h)
                    .isCloseTo(referencia, org.assertj.core.data.Percentage.withPercentage(0.5));
        }
    }

    private static double carga(int n, double espacamento) {
        return cargaComPasso(n, espacamento, PASSO);
    }

    /** Integral da condutância de {@code n} eventos espaçados de {@code espacamento} ms. */
    private static double cargaComPasso(int n, double espacamento, double h) {
        SynapseGroup g = new SynapseGroup(E, TPEAK, TMAX, ALPHA, BETA, false);
        List<Synapse> sinapses = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            sinapses.add(g.add("pre" + k, 1.0, ATRASO, SynapticDynamics.NONE));
        }
        for (int k = 0; k < n; k++) {
            g.receiveSpike(1.0 + k * espacamento, sinapses.get(k));
        }

        double integral = 0;
        double anterior = 0;
        for (int i = 0; i * h <= JANELA; i++) {
            double t = i * h;
            double v = g.value(t);
            // o padrão de chamadas do Runge-Kutta de 4ª ordem da membrana: t, t+h/2, t+h/2, t+h
            g.value(t + h / 2);
            g.value(t + h / 2);
            g.value(t + h);
            if (i > 0) {
                integral += h * (v + anterior) / 2;
            }
            anterior = v;
        }
        return integral;
    }
}
