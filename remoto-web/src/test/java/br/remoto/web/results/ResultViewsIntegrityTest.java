package br.remoto.web.results;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dois defeitos de interface com consequência científica, e os testes que impedem a volta deles.
 *
 * <p><b>1. A redução de pontos escondia pico.</b> Para o gráfico, a série era decimada pegando uma
 * amostra a cada {@code stride}: num EMG ou num potencial de ação a amostra escolhida raramente é
 * a do pico, então quem olhava via amplitude menor do que o dado tem. Agora cada balde contribui
 * com o mínimo e o máximo, na ordem em que ocorrem.
 *
 * <p><b>2. O recorte do eixo y entrava na estatística e na FFT.</b> Limitar o eixo x é escolher a
 * janela de análise. Limitar o eixo y é escolha de exibição — e apertar o eixo vertical descartava
 * as amostras fora da faixa, mudando média, desvio, CV, mínimo e máximo, e alimentando a FFT com
 * uma série cheia de buracos numa transformada que pressupõe espaçamento constante.
 */
class ResultViewsIntegrityTest {

    /**
     * Um dente de serra com o pico em {@code i % 10 == 5}.
     *
     * <p>A posição não é arbitrária: com 10.000 pontos e teto de 1.000, a decimação antiga usava
     * {@code stride = 10} e amostrava {@code i = 0, 10, 20, ...}, que nunca é congruente a 5
     * módulo 10 — então ela perdia <b>todos</b> os picos. É o que torna este teste capaz de
     * distinguir as duas versões, e {@link #aReducaoParaOGraficoPreservaOPico} confere isso
     * explicitamente em vez de confiar na aritmética.
     */
    private static ResultViews.Series denteDeSerra(int n, double pico) {
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = i * 0.05;
            y[i] = (i % 10 == 5) ? pico : 0;
        }
        return new ResultViews.Series("teste", x, y);
    }

    /** A decimação antiga, para o teste provar que ele distingue as duas versões. */
    private static double maximoComDecimacaoAntiga(ResultViews.Series s, int maxPoints) {
        int n = s.x().length;
        int stride = (n + maxPoints - 1) / maxPoints;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i += stride) {
            max = Math.max(max, s.y()[i]);
        }
        return max;
    }

    @Test
    void aReducaoParaOGraficoPreservaOPico() throws Exception {
        double pico = 12.5;
        ResultViews.Series s = denteDeSerra(10_000, pico);

        // primeiro: o teste distingue mesmo as duas versões
        assertThat(maximoComDecimacaoAntiga(s, 1_000))
                .as("a decimação antiga tem de perder o pico, senão este teste passaria nas duas "
                        + "versões e não seria rede nenhuma")
                .isZero();

        ResultViews.Series reduzida = reduce(s, 1_000);

        assertThat(reduzida.x().length)
                .as("a série reduzida não pode passar do teto de pontos")
                .isLessThanOrEqualTo(1_000);
        assertThat(maximo(reduzida))
                .as("o pico de %.1f tem de sobreviver à redução: era este o defeito", pico)
                .isEqualTo(pico);
        assertThat(minimo(reduzida))
                .as("o mínimo também, porque o envelope guarda os dois")
                .isEqualTo(0.0);
    }

    @Test
    void aReducaoMantemAOrdemTemporal() throws Exception {
        ResultViews.Series reduzida = reduce(denteDeSerra(10_000, 3), 500);

        for (int i = 1; i < reduzida.x().length; i++) {
            assertThat(reduzida.x()[i])
                    .as("instante %d não pode vir antes do anterior", i)
                    .isGreaterThanOrEqualTo(reduzida.x()[i - 1]);
        }
    }

    @Test
    void serieDentroDoTetoNaoEhTocada() throws Exception {
        ResultViews.Series s = denteDeSerra(300, 3);

        ResultViews.Series reduzida = reduce(s, 1_000);

        assertThat(reduzida.x()).isEqualTo(s.x());
        assertThat(reduzida.y()).isEqualTo(s.y());
    }

    @Test
    void oCsvPedeASerieInteira() {
        assertThat(ResultViews.ALL_POINTS)
                .as("o pedido de série inteira tem de ser distinguível de 'sem valor' (0) e de um "
                        + "teto qualquer, senão o CSV volta a ser reduzido")
                .isNegative();
    }

    @Test
    void aEstatisticaNaoDependeDoRecorteEmY() {
        // uma rampa de 0 a 100: apertar o eixo y em [0, 50] cortaria metade das amostras
        int n = 1001;
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            y[i] = i * 100.0 / (n - 1);
        }
        ResultViews.Options semLimite = opcoes(null, null);
        ResultViews.Options comLimite = opcoes(0.0, 50.0);

        ResultViews.Stats a = ResultViews.stats(semLimite, y);
        ResultViews.Stats b = ResultViews.stats(comLimite, y);

        assertThat(b.mean()).as("a média não é do que está visível, é da janela de análise")
                .isEqualTo(a.mean());
        assertThat(b.std()).isEqualTo(a.std());
        assertThat(b.max()).isEqualTo(a.max());
    }

    /**
     * A series with a mean of exactly zero has no coefficient of variation: NaN, not the
     * Infinity that std / mean gives for symmetric values, nor a sign that depends on rounding.
     */
    @Test
    void theCvOfASeriesWithAMeanOfZeroIsUndefined() {
        ResultViews.Options all = opcoes(null, null);
        assertThat(ResultViews.stats(all, new double[] {-1, 1}).cv()).isNaN();
        assertThat(ResultViews.stats(all, new double[] {0, 0, 0}).cv()).isNaN();
        assertThat(ResultViews.stats(all, new double[] {1, 3}).cv()).isEqualTo(0.5);
    }

    // ----------------------------------------------------------------- apoio

    /** {@code reduce} é privado: o teste chega nele por reflexão para não alargar a API. */
    private static ResultViews.Series reduce(ResultViews.Series s, int maxPoints) throws Exception {
        Method m = ResultViews.class.getDeclaredMethod("reduce", ResultViews.Series.class,
                ResultViews.Options.class);
        m.setAccessible(true);
        return (ResultViews.Series) m.invoke(null, s, opcoesComTeto(maxPoints));
    }

    private static ResultViews.Options opcoesComTeto(int maxPoints) {
        return new ResultViews.Options(null, null, null, null, null, null, null,
                ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, null, 0, false,
                null, null, null, null, null, null, null, null, maxPoints);
    }

    private static ResultViews.Options opcoes(Double ymin, Double ymax) {
        return new ResultViews.Options(null, null, null, null, null, null, null,
                ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, null, 0, false,
                null, null, ymin, ymax, null, null, null, null, 20_000);
    }

    private static double maximo(ResultViews.Series s) {
        double max = Double.NEGATIVE_INFINITY;
        for (double v : s.y()) {
            max = Math.max(max, v);
        }
        return max;
    }

    private static double minimo(ResultViews.Series s) {
        double min = Double.POSITIVE_INFINITY;
        for (double v : s.y()) {
            min = Math.min(min, v);
        }
        return min;
    }
}
