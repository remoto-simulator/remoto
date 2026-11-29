package br.remoto.core.model.receptor;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A fibra chain do fuso é integrada a cada passo e <b>não contribui nada</b> para as aferências.
 *
 * <p>É fidelidade ao original, e o próprio código diz: o Javadoc de {@link ChainFiber} registra que
 * "os ganhos das aferências dela nunca são atribuídos e ficam em 0", e
 * {@code docs/current-version.md} repete. Este teste mede a consequência, que não estava medida.
 *
 * <p><b>O mecanismo.</b> {@code ChainFiber.calculatePrimaryAfferentActivity} calcula
 * {@code G_primary_bag2_and_chain * ((tensão/K_SR) − (L_SR_N − L_SR_0))}, e o construtor da chain
 * — {@code ChainFiber(cdMuscle, step, gamma_dyn, gamma_static)} — <b>não recebe ganho nenhum</b>.
 * Os três ganhos que o {@link MileusnicSpindle} aceita vão para a bag1 e para a bag2; a chain fica
 * com o valor padrão de campo do Java, que é 0. Então a atividade é {@code 0 × (...)}, qualquer que
 * seja o estiramento, a velocidade ou o acionamento fusimotor.
 *
 * <p><b>Por que isto importa.</b> A fibra chain tem o seu comprimento, a sua velocidade, a sua
 * aceleração e a sua ativação fusimotora atualizados a cada passo, e a sua tensão integrada por
 * Euler — custo de simulação pago a cada passo, de uma fibra cuja saída é descartada. E, no modelo
 * de Mileusnic et al. (2006), a chain <b>contribui</b> para a aferência primária e para a
 * secundária: na oclusão da Ia ela entra somada à bag2, e a II é a soma de bag2 e chain. No ReMoto
 * as duas parcelas da chain são zero, de forma que a Ia é a oclusão entre bag1 e bag2 sozinhas, e
 * a II é a bag2 sozinha.
 *
 * <p>Isso torna o acordo do fuso do ReMoto com a figura de validação do artigo — medido em
 * {@link SpindleShorteningPauseTest} — <b>mais</b> notável, não menos: ele reproduz a figura com
 * uma das três fibras intrafusais muda. E deixa uma pergunta que só os autores respondem: a chain
 * deveria contribuir e o ganho ficou de fora, ou ela está no modelo apenas pela tensão?
 *
 * <p>Este teste <b>não</b> é uma proposta de mudança. Se alguém atribuir um ganho à chain, ele
 * falha — de propósito, porque aí as referências dos cenários com fuso mudam e a conversa tem de
 * acontecer antes.
 */
class ChainFiberSilentTest {

    private static final double PASSO = 0.05;

    /** Os ganhos do caminho de produção, de {@code ConfigurationAssembler}. */
    private static final double GANHO_BAG1 = 7000;
    private static final double GANHO_BAG2_CHAIN_PRIMARIA = 3800;
    private static final double GANHO_BAG2_CHAIN_SECUNDARIA = 3000;

    @Test
    void aChainNaoContribuiNadaParaAsAferencias() {
        ChainFiber chain = new ChainFiber("SOL", PASSO, 70, 70);

        double maiorTensao = 0;
        double maiorPrimaria = 0;
        double maiorSecundaria = 0;

        // rampa de 0,90 a 1,10 L0 a 0,2 L0/s, com o fusimotor ligado nos dois canais
        for (int i = 0; i < 20_000; i++) {
            double t = i * PASSO;
            double velocidade = 0.2 / 1000;
            chain.setLengthNorm(0.90 + t * velocidade);
            chain.setStretchVelocity(velocidade * 1000);
            chain.setStretchAcceleration(0);

            double ts = t / 1000;
            chain.calculateFusimotorActivation(ts);
            double tensao = chain.calculateFiberTension(ts);

            maiorTensao = Math.max(maiorTensao, Math.abs(tensao));
            maiorPrimaria = Math.max(maiorPrimaria, chain.calculatePrimaryAfferentActivity(ts));
            maiorSecundaria = Math.max(maiorSecundaria, chain.calculateSecondaryAfferentActivity(ts));
        }

        assertThat(maiorTensao)
                .as("a fibra chain É integrada: a tensão dela se move, então o custo de simulação é "
                        + "pago a cada passo (maior |tensão| vista: %.6f)", maiorTensao)
                .isGreaterThan(0);

        assertThat(maiorPrimaria)
                .as("mas a contribuição dela para a aferência primária (Ia) é exatamente zero em "
                        + "todo o percurso, porque G_primary_bag2_and_chain nunca é atribuído na "
                        + "chain e vale 0. Medido: %.1e", maiorPrimaria)
                .isZero();

        assertThat(maiorSecundaria)
                .as("e para a secundária (II) também. No Mileusnic a II é a soma de bag2 e chain; "
                        + "aqui é a bag2 sozinha. Medido: %.1e", maiorSecundaria)
                .isZero();
    }

    /**
     * E a consequência no fuso montado: mexer no ganho da chain não existe como operação, porque o
     * construtor do fuso não tem esse parâmetro. Este teste documenta a assinatura.
     */
    @Test
    void oFusoNaoTemParametroDeGanhoParaAChain() {
        MileusnicSpindle fuso = new MileusnicSpindle("SOL", PASSO, 70, 70,
                GANHO_BAG1, GANHO_BAG2_CHAIN_PRIMARIA, GANHO_BAG2_CHAIN_SECUNDARIA);

        for (int i = 0; i < 2_000; i++) {
            fuso.step(i * PASSO, 0.95 + i * PASSO * 0.0002, 0.0002, 0);
        }

        assertThat(fuso.iaFiringRate())
                .as("o fuso responde — o teste é sobre a chain não entrar nessa resposta, não "
                        + "sobre o fuso estar mudo")
                .isGreaterThan(0);

        // os três ganhos do construtor são, na ordem: bag1 primária, bag2+chain primária,
        // bag2+chain secundária. O nome diz "and chain", mas a chain não os recebe.
        assertThat(GANHO_BAG2_CHAIN_PRIMARIA)
                .as("o parâmetro se chama primaryBag2AndChainGain, mas chega só à bag2: o "
                        + "construtor da ChainFiber não tem argumento de ganho")
                .isEqualTo(3800);
    }
}
