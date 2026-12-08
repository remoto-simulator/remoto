package br.remoto.core.engine;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Interrompe uma simulação antes que ela esgote a memória do servidor.
 *
 * <p>Serves both hosts: the web application, where several runs share one heap, and the command
 * line, where a run has its JVM to itself and would otherwise print progress for hours before
 * dying of {@code OutOfMemoryError} near the end (a 30 s force task needed about 8 GB, more than
 * the default heap of a 16 GB machine, before the stored series went to disk in 4.1.0). It moved
 * here from {@code remoto-web} for that reason.
 *
 * <p>Since 4.1.0 the stored series go to disk while the run lasts ({@code SpillScope}), so the
 * memory of a run no longer grows in a straight line with the simulated time; what stays in memory
 * is the network and the last few thousand samples of each series, and in the web application
 * several runs share one heap. Without this guard, the JVM throws {@code OutOfMemoryError} on
 * whichever thread is allocating at that moment, which may be someone else's opening a page, and
 * the run is left stuck as "running".
 *
 * <p>O que se mede é a memória em uso logo depois de cada coleta de lixo, que é o que está de fato
 * vivo. Duas regras, e nas duas uma coleta completa confirma a medida antes de interromper:
 * <ul>
 *   <li><b>projeção</b>: com duas medidas ao longo da simulação, a reta diz quanto ela vai pedir
 *       no fim; passando do limite, ela para já, em vez de rodar muito tempo para falhar depois.
 *       A reta é refeita a cada medida: com atividade constante ela passa do limite nos primeiros
 *       por cento, mas quando a atividade cresce ao longo da simulação (uma rampa), só mais tarde.
 *       Medido em 2026-12-01: uma rampa do comando descendente de 12 s, com 4,5 GB de heap, foi
 *       interrompida aos 80%, depois de 8 minutos. Só vale com uma simulação por vez, porque com
 *       várias o crescimento não é de uma só;</li>
 *   <li><b>teto</b>: memória viva acima do limite, com qualquer número de simulações.</li>
 * </ul>
 */
public final class MemoryGuard {

    /** A memória da JVM, atrás de uma interface para os testes simularem um heap. */
    public interface Heap {
        /** O tamanho máximo do heap, em bytes. */
        long max();

        /** Quantas coletas de lixo já aconteceram. */
        long collections();

        /** O heap em uso logo depois da coleta mais recente, em bytes. */
        long usedAfterLastCollection();

        /** Faz uma coleta completa e devolve o heap em uso depois dela. */
        long collect();
    }

    /**
     * Por que a simulação foi interrompida.
     *
     * @param neededBytes a memória que a simulação pediria até o fim (ou a que já ocupa, no teto)
     * @param limitBytes  a memória que o servidor deixa uma simulação ocupar
     * @param fraction    quanto da simulação já tinha sido feito quando ela foi interrompida, de 0
     *                    a 1: perto de 0 com atividade constante, bem mais com uma rampa
     */
    public record Verdict(long neededBytes, long limitBytes, double fraction) {

        /**
         * O texto que vai para o manifesto da execução; a página o traduz pelo prefixo e lê os
         * números de "about N MB", "allows N MB" e de {@link #stopped(long)}.
         *
         * @param elapsedNanos o tempo de relógio desde o começo da simulação até a interrupção
         */
        public String message(long elapsedNanos) {
            return PREFIX + " needs about " + megabytes(neededBytes) + " MB, this server allows "
                    + megabytes(limitBytes) + " MB; " + stopped(elapsedNanos);
        }

        /**
         * Onde a simulação parou e depois de quanto tempo, em inglês, como o manifesto o grava:
         * "stopped at 80% of the simulation, after 8 min 3 s".
         */
        public String stopped(long elapsedNanos) {
            return "stopped at " + Math.round(fraction * 100) + "% of the simulation, after "
                    + duration(elapsedNanos);
        }

        private static long megabytes(long bytes) {
            return Math.round(bytes / (1024.0 * 1024.0));
        }
    }

    /** Começo do erro de falta de memória no manifesto (ver app.js). */
    public static final String PREFIX = "memory:";

    /**
     * Um tempo de relógio ao segundo, em inglês: "less than 1 s", "42 s", "8 min 3 s",
     * "1 h 45 min". As unidades valem nas duas línguas; a página só traduz o "less than 1 s".
     */
    public static String duration(long nanos) {
        long s = nanos / 1_000_000_000L;
        if (s < 1) {
            return "less than 1 s";
        }
        if (s < 60) {
            return s + " s";
        }
        if (s < 3600) {
            return s / 60 + " min " + s % 60 + " s";
        }
        return s / 3600 + " h " + s % 3600 / 60 + " min";
    }

    /** Acima do limite da projeção, um pouco de folga antes de parar pelo teto. */
    private static final double CEILING_OVER_LIMIT = 1.06;
    /**
     * What the end of a run needs over the straight line through the simulation, measured on
     * 2026-11-30. The line understates it for two reasons. The stores grow their arrays by half
     * again when full, and every series of a run has the same number of samples, so they all grow
     * at the same step: live memory climbs in stairs of up to 50% on that share, which was about
     * 30% of what grows in a force task (the rest is one object per sample, which grows in a
     * straight line). A line through two points of one stair ends below the last stair, by up to
     * about 15%. And writing the results copies each series once more, which added 1% on a 1 s
     * force task. Measured independently by the test campaign, on a 30 s force task at 82% of the
     * maximal voluntary contraction: a line through that run's point at 8 s (2069 MB live), with the
     * fixed cost of the network (256 MB) taken from two measured points of a run at 39%, ends 11%
     * below the live heap measured at the end (7055 MB against 7849 MB), which agrees with the
     * estimate. The line is a reconstruction, from one measured point and a borrowed intercept;
     * the 7849 MB, and a peak of 9290 MB before collection in a 10240 MB heap, were measured.
     * 1.25 leaves room above it. (The campaign's first figure, 24%, compared a line from a lower
     * force level, whose runs fire less and keep shorter spike lists; the guard fits its line on
     * the run it watches, so that difference does not apply to it.)
     */
    static final double END_OVER_PROJECTION = 1.25;
    /** A reta só vale com as duas medidas separadas por este tanto da simulação... */
    private static final double MIN_SPAN = 0.005;
    /** ...e por este tanto de memória; abaixo disso é ruído. */
    private static final long MIN_GROWTH = 32L * 1024 * 1024;
    /** Depois de uma projeção desmentida pela coleta completa, espera-se este tanto para outra. */
    private static final double RETRY_SPAN = 0.05;

    private final Heap heap;
    private final long limit;
    private final long ceiling;

    /**
     * @param fraction a fração do heap que uma simulação pode ocupar; 0 (ou menos) desliga o vigia
     */
    public MemoryGuard(Heap heap, double fraction) {
        this.heap = heap;
        boolean on = heap != null && fraction > 0 && heap.max() > 0 && heap.max() != Long.MAX_VALUE;
        this.limit = on ? (long) (heap.max() * Math.min(fraction, 0.94)) : Long.MAX_VALUE;
        this.ceiling = on ? (long) (limit * CEILING_OVER_LIMIT) : Long.MAX_VALUE;
    }

    public static MemoryGuard ofJvm(double fraction) {
        return new MemoryGuard(JvmHeap.create(), fraction);
    }

    public boolean enabled() {
        return limit != Long.MAX_VALUE;
    }

    public long limitBytes() {
        return limit;
    }

    /** O acompanhamento de uma simulação; cada uma tem o seu. */
    public Watch watch() {
        return new Watch();
    }

    public final class Watch {
        private long seen = -1;
        private double firstFraction = -1;
        private long firstUsed;
        private double nextProjection;
        private double confirmedFraction = -1;
        private long confirmedLive;

        /**
         * Chamado a cada aviso de progresso.
         *
         * @param fraction quanto da simulação já foi feito, de 0 a 1
         * @param alone    se esta é a única simulação rodando
         * @return por que interromper, ou null para continuar
         */
        public Verdict check(double fraction, boolean alone) {
            if (!enabled()) {
                return null;
            }
            long collections = heap.collections();
            if (collections == seen) {
                return null; // sem coleta nova, não há medida nova
            }
            seen = collections;
            long used = heap.usedAfterLastCollection();

            if (used > ceiling) {
                long live = confirm();
                if (live > ceiling) {
                    return new Verdict(live, limit, fraction);
                }
                used = live;
            }
            if (!alone || fraction <= 0 || fraction >= 1) {
                return null;
            }
            if (firstFraction < 0) {
                firstFraction = fraction;
                firstUsed = used;
                return null;
            }
            if (fraction - firstFraction < MIN_SPAN || used - firstUsed < MIN_GROWTH || fraction < nextProjection) {
                return null;
            }
            double slope = (used - firstUsed) / (fraction - firstFraction);
            if ((used + slope * (1 - fraction)) * END_OVER_PROJECTION <= limit) {
                return null;
            }
            // A medida depois de uma coleta parcial ainda conta lixo, e a reta sairia inclinada
            // demais. Na suspeita, a decisão é refeita só com coletas completas: a primeira marca
            // um ponto, a segunda, um pouco adiante, dá a inclinação de verdade.
            long live = confirm();
            if (confirmedFraction < 0) {
                confirmedFraction = fraction;
                confirmedLive = live;
                nextProjection = fraction + MIN_SPAN;
                return null;
            }
            double growth = live - confirmedLive;
            double projected = (live + growth / (fraction - confirmedFraction) * (1 - fraction)) * END_OVER_PROJECTION;
            if (growth >= MIN_GROWTH && projected > limit) {
                return new Verdict((long) projected, limit, fraction);
            }
            confirmedFraction = fraction;
            confirmedLive = live;
            nextProjection = fraction + RETRY_SPAN;
            return null;
        }

        private long confirm() {
            long live = heap.collect();
            seen = heap.collections();
            return live;
        }
    }

    /** O heap desta JVM, lido dos MXBeans; funciona com qualquer coletor. */
    public static final class JvmHeap implements Heap {
        private final Set<String> heapPools;

        private JvmHeap(Set<String> heapPools) {
            this.heapPools = heapPools;
        }

        /** @return null se esta JVM não informa o uso depois das coletas (o vigia fica desligado) */
        public static JvmHeap create() {
            try {
                Set<String> pools = ManagementFactory.getMemoryPoolMXBeans().stream()
                        .filter(p -> p.getType() == MemoryType.HEAP)
                        .map(MemoryPoolMXBean::getName)
                        .collect(Collectors.toUnmodifiableSet());
                boolean informs = ManagementFactory.getGarbageCollectorMXBeans().stream()
                        .anyMatch(b -> b instanceof com.sun.management.GarbageCollectorMXBean);
                return informs && !pools.isEmpty() ? new JvmHeap(pools) : null;
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        @Override
        public long max() {
            return Runtime.getRuntime().maxMemory();
        }

        @Override
        public long collections() {
            long total = 0;
            for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
                total += Math.max(0, bean.getCollectionCount());
            }
            return total;
        }

        @Override
        public long usedAfterLastCollection() {
            com.sun.management.GcInfo last = null;
            for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
                if (bean instanceof com.sun.management.GarbageCollectorMXBean sun) {
                    com.sun.management.GcInfo info = sun.getLastGcInfo();
                    if (info != null && (last == null || info.getEndTime() > last.getEndTime())) {
                        last = info;
                    }
                }
            }
            if (last == null) {
                return 0;
            }
            long used = 0;
            for (Map.Entry<String, MemoryUsage> pool : last.getMemoryUsageAfterGc().entrySet()) {
                if (heapPools.contains(pool.getKey())) {
                    used += pool.getValue().getUsed();
                }
            }
            return used;
        }

        @Override
        public long collect() {
            System.gc();
            Runtime runtime = Runtime.getRuntime();
            return runtime.totalMemory() - runtime.freeMemory();
        }
    }
}
