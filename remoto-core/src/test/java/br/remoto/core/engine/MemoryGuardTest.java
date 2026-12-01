package br.remoto.core.engine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O vigia de memória com um heap de mentira: cada teste diz quanto está em uso depois de cada
 * coleta, e o vigia decide se a simulação continua.
 */
class MemoryGuardTest {

    private static final long MB = 1024L * 1024;

    /** Um heap de 1000 MB em que o teste escolhe as medidas. */
    private static final class FakeHeap implements MemoryGuard.Heap {
        long collections;
        long afterLast;
        long live;
        int forced;

        /** Uma coleta parcial: sobra {@code used}, do qual {@code live} está de fato vivo. */
        void collected(long used, long live) {
            collections++;
            afterLast = used;
            this.live = live;
        }

        @Override
        public long max() {
            return 1000 * MB;
        }

        @Override
        public long collections() {
            return collections;
        }

        @Override
        public long usedAfterLastCollection() {
            return afterLast;
        }

        @Override
        public long collect() {
            forced++;
            collections++;
            afterLast = live;
            return live;
        }
    }

    @Test
    void simulacaoQueCabeChegaAoFim() {
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        // 100 MB de rede e mais 4 MB a cada 1%: 500 MB no fim, abaixo do limite de 800 MB
        for (int percent = 1; percent <= 99; percent++) {
            long used = (100 + 4L * percent) * MB;
            heap.collected(used, used);
            assertThat(watch.check(percent / 100.0, true)).as("aos %d%%", percent).isNull();
        }
        assertThat(heap.forced).as("coletas forçadas").isZero();
    }

    @Test
    void simulacaoQueNaoVaiCaberParaLogoNoComeco() {
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        // 100 MB de rede e 86 MB a cada 1%: 8,7 GB no fim, como a Position Task de 30 s
        MemoryGuard.Verdict verdict = null;
        int percent = 0;
        while (verdict == null && percent < 99) {
            percent++;
            long used = (100 + 86L * percent) * MB;
            heap.collected(used, used);
            verdict = watch.check(percent / 100.0, true);
        }

        assertThat(verdict).as("o vigia interrompe").isNotNull();
        assertThat(percent).as("ainda no começo, com duas medidas").isLessThanOrEqualTo(3);
        // a reta dá 8,7 GB; o fim da simulação pede um quarto a mais (END_OVER_PROJECTION)
        assertThat(verdict.neededBytes() / MB).as("o que a simulação pediria").isBetween(10000L, 11900L);
        assertThat(verdict.limitBytes()).isEqualTo(800 * MB);
        assertThat(verdict.message(42_000_000_000L)).startsWith(MemoryGuard.PREFIX).contains("800 MB")
                .endsWith("stopped at " + percent + "% of the simulation, after 42 s");
        assertThat(verdict.fraction()).as("onde parou").isEqualTo(percent / 100.0);
    }

    @Test
    void umaRampaSoPassaDoLimiteDepoisDaMetade() {
        // 100 MB de rede e uma atividade que cresce com o tempo: 100 + 1000·f² MB, 1100 MB no fim.
        // A reta, refeita a cada medida, só passa do limite depois da metade. Medido em 2026-12-01:
        // uma rampa do comando descendente de 12 s, com 4,5 GB de heap, parou aos 80%.
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        MemoryGuard.Verdict verdict = null;
        int percent = 0;
        while (verdict == null && percent < 99) {
            percent++;
            long used = (100 + 1000L * percent * percent / 10000) * MB;
            heap.collected(used, used);
            verdict = watch.check(percent / 100.0, true);
        }

        assertThat(verdict).as("o vigia interrompe").isNotNull();
        assertThat(percent).as("tarde, não no começo").isGreaterThan(50);
        assertThat(verdict.fraction()).as("o veredito guarda onde parou").isEqualTo(percent / 100.0);
    }

    @Test
    void umaRetaQueCabeRaspandoNaoBasta() {
        // 100 MB de rede e 6 MB a cada 1%: a reta termina em 700 MB, abaixo do limite de 800 MB,
        // mas o fim pede 875 MB. Foi assim que corridas de 30 s passavam pela projeção e morriam
        // no fim: os vetores das séries crescem em degraus, e a escrita copia cada série.
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        MemoryGuard.Verdict verdict = null;
        for (int percent = 1; verdict == null && percent < 99; percent++) {
            long used = (100 + 6L * percent) * MB;
            heap.collected(used, used);
            verdict = watch.check(percent / 100.0, true);
        }

        assertThat(verdict).as("interrompida").isNotNull();
        assertThat(verdict.neededBytes() / MB).isBetween(860L, 890L);
    }

    @Test
    void umaRetaComFolgaChegaAoFim() {
        // 100 MB de rede e 5 MB a cada 1%: 600 MB na reta, 750 MB no fim, abaixo dos 800 MB
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        for (int percent = 1; percent <= 99; percent++) {
            long used = (100 + 5L * percent) * MB;
            heap.collected(used, used);
            assertThat(watch.check(percent / 100.0, true)).as("aos %d%%", percent).isNull();
        }
    }

    @Test
    void lixoAntigoNaoInterrompeNinguem() {
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        // a medida depois da coleta parcial cresce depressa, mas quase tudo é lixo de antes: a
        // coleta completa mostra 150 MB vivos, e a simulação segue
        heap.collected(300 * MB, 110 * MB);
        assertThat(watch.check(0.01, true)).isNull();
        heap.collected(700 * MB, 150 * MB);
        assertThat(watch.check(0.02, true)).isNull();
        heap.collected(900 * MB, 150 * MB);
        assertThat(watch.check(0.03, true)).as("acima do teto, mas era lixo").isNull();
        assertThat(heap.forced).as("a coleta completa confirmou antes de decidir").isPositive();
    }

    @Test
    void memoriaVivaAcimaDoTetoInterrompeMesmoComOutrasRodando() {
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        heap.collected(400 * MB, 400 * MB);
        assertThat(watch.check(0.10, false)).isNull();
        // com várias simulações a projeção não vale: o crescimento não é de uma só
        heap.collected(700 * MB, 700 * MB);
        assertThat(watch.check(0.11, false)).as("sem projeção com outras rodando").isNull();
        heap.collected(900 * MB, 900 * MB);
        MemoryGuard.Verdict verdict = watch.check(0.12, false);

        assertThat(verdict).as("900 MB vivos de 1000").isNotNull();
        assertThat(verdict.neededBytes()).isEqualTo(900 * MB);
        assertThat(verdict.fraction()).isEqualTo(0.12);
    }

    @Test
    void semColetaNovaNaoHaMedidaNova() {
        FakeHeap heap = new FakeHeap();
        MemoryGuard.Watch watch = new MemoryGuard(heap, 0.8).watch();

        heap.collected(100 * MB, 100 * MB);
        assertThat(watch.check(0.01, true)).isNull();
        heap.afterLast = 990 * MB; // sem contar coleta: o vigia nem olha
        assertThat(watch.check(0.50, true)).isNull();
    }

    @Test
    void fracaoZeroDesligaOVigia() {
        FakeHeap heap = new FakeHeap();
        MemoryGuard guard = new MemoryGuard(heap, 0);

        heap.collected(999 * MB, 999 * MB);
        assertThat(guard.enabled()).isFalse();
        assertThat(guard.watch().check(0.5, true)).isNull();
    }

    @Test
    void oHeapDestaJvmInformaAsMedidas() {
        MemoryGuard.Heap heap = MemoryGuard.JvmHeap.create();

        assertThat(heap).as("a JVM dos testes informa o uso depois das coletas").isNotNull();
        long live = heap.collect();
        assertThat(live).isPositive().isLessThan(heap.max());
        assertThat(heap.collections()).isPositive();
        assertThat(heap.usedAfterLastCollection()).isPositive().isLessThan(heap.max());
    }
}
