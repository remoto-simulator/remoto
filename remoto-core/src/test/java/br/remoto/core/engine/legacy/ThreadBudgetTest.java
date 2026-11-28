package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O orçamento de threads que o hospedeiro declara no {@link br.remoto.core.engine.RunContext} tem
 * de chegar ao motor, e não apenas ser aceito em silêncio.
 *
 * <p>O que se observa são as threads que o {@code NeuronUpdater} cria, pelo nome, contadas como
 * variação sobre uma linha de base tirada antes da execução: assim uma thread remanescente de
 * outro teste não conta. Para {@code n} threads o atualizador cria {@code n − 1}, porque a thread
 * que chamou também processa blocos.
 */
class ThreadBudgetTest {

    private static final String PREFIX = "remoto-neurons-";

    private static LegacyDatabase db;

    @BeforeAll
    static void open() {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
    }

    @AfterAll
    static void close() {
        db.close();
    }

    @Test
    void oOrcamentoDoHospedeiroVenceONumeroDoMotor() {
        // motor construído com uma thread — o que o servidor fazia sempre — e orçamento de quatro
        Observer observer = run(new LegacyEngine(1), 4);

        assertThat(observer.extraThreads).isEqualTo(3);
        assertThat(observer.ticks).isGreaterThan(1);
    }

    @Test
    void semOrcamentoValeONumeroDoMotor() {
        Observer observer = run(new LegacyEngine(1), 0);

        assertThat(observer.extraThreads).isZero();
        assertThat(observer.ticks).isGreaterThan(1);
    }

    @Test
    void orcamentoMenorQueOMotorTambemVale() {
        Observer observer = run(new LegacyEngine(8), 2);

        assertThat(observer.extraThreads).isEqualTo(1);
    }

    private Observer run(LegacyEngine engine, int budget) {
        Scenario scenario = db.exportScenario(17).withDuration(100);
        Observer observer = new Observer(budget);
        engine.run(scenario, observer);
        return observer;
    }

    /** Conta, a cada aviso de progresso, quantas threads do atualizador existem a mais. */
    private static final class Observer extends Recorder {
        private final int budget;
        private final int baseline = updaterThreads();

        int extraThreads;
        int ticks;

        Observer(int budget) {
            this.budget = budget;
        }

        @Override
        public int threadBudget() {
            return budget;
        }

        @Override
        public void progress(double fraction) {
            super.progress(fraction);
            ticks++;
            extraThreads = Math.max(extraThreads, updaterThreads() - baseline);
        }

        private static int updaterThreads() {
            int n = 0;
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                if (t.isAlive() && t.getName().startsWith(PREFIX)) {
                    n++;
                }
            }
            return n;
        }
    }
}
