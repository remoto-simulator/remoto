package br.remoto.web.sim;

import br.remoto.storage.UserId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class FairQueueTest {

    private final UserId a = new UserId("g-" + "a".repeat(32));
    private final UserId b = new UserId("g-" + "b".repeat(32));
    private final UserId c = new UserId("g-" + "c".repeat(32));

    @Test
    void loteGrandeDeUmUsuarioNaoBloqueiaOsOutros() {
        FairQueue<String> queue = new FairQueue<>();
        for (int i = 0; i < 50; i++) {
            queue.offer(a, "A" + i);
        }
        queue.offer(b, "B0");
        queue.offer(c, "C0");
        queue.offer(c, "C1");

        // sem limite por usuário: rodízio A, B, C, A, C, A, A...
        List<String> order = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            order.add(queue.poll(u -> 0, Integer.MAX_VALUE).orElseThrow().job());
        }
        assertThat(order).containsExactly("A0", "B0", "C0", "A1", "C1", "A2", "A3");
    }

    @Test
    void respeitaOLimiteDeAtivasPorUsuario() {
        FairQueue<String> queue = new FairQueue<>();
        queue.offer(a, "A0");
        queue.offer(a, "A1");
        queue.offer(b, "B0");
        Map<UserId, Integer> active = new HashMap<>();

        Optional<FairQueue.Entry<String>> first = queue.poll(u -> active.getOrDefault(u, 0), 1);
        active.merge(first.orElseThrow().user(), 1, Integer::sum);
        Optional<FairQueue.Entry<String>> second = queue.poll(u -> active.getOrDefault(u, 0), 1);
        active.merge(second.orElseThrow().user(), 1, Integer::sum);

        assertThat(first.get().job()).isEqualTo("A0");
        assertThat(second.get().job()).isEqualTo("B0");
        // A já tem 1 ativa e B não tem mais nada: ninguém pode ser despachado
        assertThat(queue.poll(u -> active.getOrDefault(u, 0), 1)).isEmpty();
        assertThat(queue.queued(a)).isEqualTo(1);
    }

    /**
     * The page tells a waiting run how many runs of the same browser come before it, and how many
     * wait in all (Phase 5, "progress and queue"). The queue serves browsers in turns, so the
     * place is counted only among the runs of the same browser: a global position would not be
     * the order in which runs start.
     */
    @Test
    void placeOfAWaitingRunCountsOnlyTheRunsOfTheSameBrowser() {
        FairQueue<String> queue = new FairQueue<>();
        queue.offer(a, "A0");
        queue.offer(b, "B0");
        queue.offer(a, "A1");
        queue.offer(a, "A2");

        assertThat(queue.positionOf(a, "A2"::equals))
                .as("two runs of the same browser wait before A2; B0 of another browser is not counted")
                .isEqualTo(2);
        assertThat(queue.positionOf(b, "B0"::equals)).as("B0 is the first of its browser").isZero();
        assertThat(queue.positionOf(b, "A0"::equals)).as("a run of another browser is not found").isEqualTo(-1);
        assertThat(queue.positionOf(c, x -> true)).as("a browser with nothing waiting").isEqualTo(-1);
        assertThat(queue.size()).as("every waiting run, of every browser").isEqualTo(4);
    }

    @Test
    void removerJobDaFila() {
        FairQueue<String> queue = new FairQueue<>();
        queue.offer(a, "A0");

        assertThat(queue.remove(a, "A0"::equals)).isTrue();
        assertThat(queue.isEmpty()).isTrue();
        assertThat(queue.poll(u -> 0, 1)).isEmpty();
    }
}
