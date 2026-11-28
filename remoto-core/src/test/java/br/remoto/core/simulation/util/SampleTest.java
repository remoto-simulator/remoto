package br.remoto.core.simulation.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A decimação das saídas.
 *
 * <p>{@code order = baseFrequency / frequency}: com a frequência de decimação fixa em 20000 Hz, o
 * passo padrão de 0,05 ms dá {@code order = 1} e tudo é guardado. Passo pela metade dá 2, um
 * quarto dá 4.
 *
 * <p>O teste que importa aqui é {@link #cadaSerieTemOSeuProprioContador}: ele falha na versão
 * anterior do {@code Sample}, que tinha um contador só para todas as séries guardadas na mesma
 * lista. Com {@code order = 2} e duas séries, uma delas nunca era amostrada.
 */
class SampleTest {

    /** 20000 Hz de decimação com passo de 0,05 ms: base de 20000 Hz, order 1. */
    private static Sample doPassoPadrao() {
        return new Sample(20000, 1000 / 0.05);
    }

    /** O mesmo com o passo pela metade: base de 40000 Hz, order 2. */
    private static Sample doPassoPelaMetade() {
        return new Sample(20000, 1000 / 0.025);
    }

    @Test
    void noPassoPadraoGuardaTudo() {
        ArrayList<Object> saida = new ArrayList<>();
        Sample sample = doPassoPadrao();

        for (int i = 0; i < 10; i++) {
            sample.sample(saida, "1", i * 0.05, i);
        }

        assertThat(saida).hasSize(10);
    }

    @Test
    void comOPassoPelaMetadeGuardaMetade() {
        DoubleSeries saida = new DoubleSeries();
        Sample sample = doPassoPelaMetade();

        for (int i = 0; i < 10; i++) {
            sample.sample(saida, i * 0.025, i);
        }

        assertThat(saida).hasSize(5);
    }

    @Test
    void cadaSerieTemOSeuProprioContador() {
        // seis unidades motoras guardadas, como no cenário 17, com o passo pela metade
        List<String> unidades = List.of("1", "65", "131", "163", "196", "228");
        ArrayList<Object> saida = new ArrayList<>();
        Sample sample = doPassoPelaMetade();

        for (int passo = 0; passo < 20; passo++) {
            for (String unidade : unidades) {
                sample.sample(saida, unidade, passo * 0.025, passo);
            }
        }

        Map<String, Integer> porUnidade = new LinkedHashMap<>();
        for (Object item : saida) {
            porUnidade.merge(((Signal) item).getType(), 1, Integer::sum);
        }

        assertThat(porUnidade.keySet())
                .as("toda unidade guardada tem de aparecer na saída; com o contador compartilhado, "
                        + "metade delas nunca era amostrada e a série simplesmente não existia")
                .containsExactlyInAnyOrderElementsOf(unidades);
        assertThat(porUnidade.values())
                .as("e todas com a mesma contagem: a decimação vale por série, não entre séries")
                .containsOnly(10);
    }

    @Test
    void aPrimeiraAmostraDeCadaSerieEntraSempre() {
        ArrayList<Object> saida = new ArrayList<>();
        Sample sample = new Sample(20000, 1000 / 0.0125);   // order 4

        sample.sample(saida, "a", 0, 1);
        sample.sample(saida, "b", 0, 2);
        sample.sample(saida, "c", 0, 3);

        assertThat(saida).hasSize(3);
    }

    @Test
    void asDuasVariantesDecimamIgual() {
        ArrayList<Object> comObjeto = new ArrayList<>();
        DoubleSeries comVetor = new DoubleSeries();
        Sample a = doPassoPelaMetade();
        Sample b = doPassoPelaMetade();

        for (int i = 0; i < 17; i++) {
            a.sample(comObjeto, "1", i * 0.025, i);
            b.sample(comVetor, i * 0.025, i);
        }

        assertThat(comObjeto).hasSameSizeAs(comVetor);
        for (int i = 0; i < comVetor.size(); i++) {
            Signal s = (Signal) comObjeto.get(i);
            assertThat(s.getTime()).isEqualTo(comVetor.get(i).getTime());
            assertThat(s.getValue()).isEqualTo(comVetor.get(i).getValue());
        }
    }
}
