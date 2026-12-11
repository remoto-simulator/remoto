package br.remoto.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

import java.time.Duration;

import java.util.List;

/**
 * Configurações {@code remoto.*} (application.yml ou variáveis de ambiente REMOTO_*).
 *
 * @param languages os idiomas em que as páginas saem, na ordem: o primeiro é o padrão (para quem
 *                  não escolheu e não pede nenhum dos outros) e fica na raiz da aplicação; cada um
 *                  dos outros ganha uma porta de entrada com o seu código ({@code /pt}), servindo
 *                  a mesma página com os textos do seu {@code messages_<código>.properties}.
 *                  Acrescentar um idioma é acrescentar o código aqui e o arquivo de textos
 *                  completo — o {@code MessagesTest} falha enquanto faltar uma chave —, sem página
 *                  nem rota nova.
 * @param contactEmail endereço de contato que as páginas do site mostram. Vazio, que é o padrão,
 *                  deixa como sempre foi: o site monta {@code remoto@<domínio>} a partir do
 *                  domínio em que está servido, e não mostra nada em localhost, em endereço IP ou
 *                  numa cópia no GitHub Pages, que não têm caixa postal. Preencher é de quem
 *                  instala: serve para quem publica num domínio cuja caixa não é essa, ou para
 *                  quem prefere não publicar endereço nenhum e aponta só as issues do GitHub.
 */
@ConfigurationProperties("remoto")
public record RemotoProperties(
        @DefaultValue("./data") String dataDir,
        @DefaultValue("./scenarios") String publicScenariosDir,
        @DefaultValue("./docs") String siteDir,
        @DefaultValue("") String contactEmail,
        @DefaultValue({"en", "pt"}) List<String> languages,
        @DefaultValue Simulation simulation,
        @DefaultValue Retention retention,
        @DefaultValue Storage storage,
        @DefaultValue Limits limits,
        @DefaultValue Python python) {

    /**
     * @param slots            simulações simultâneas no servidor; 0 = número de núcleos da CPU
     * @param maxActivePerUser quantas uma mesma sessão pode ter rodando ao mesmo tempo
     * @param maxQueuedPerUser quantas uma mesma sessão pode ter esperando na fila
     * @param maxPerOrigin     quantas um mesmo endereço de origem pode ter rodando ou na fila,
     *                         somando as sessões (sem login, abrir outra sessão é fácil); 0 = sem limite
     * @param maxQueuedTotal   quantas o servidor aceita esperando na fila, somando todos; 0 = sem limite
     * @param threadsPerRun    threads do motor original em cada simulação; 0, o padrão, divide os
     *                         núcleos entre as simulações em andamento no instante em que cada
     *                         uma começa (ver {@link Simulation#threadsFor(int)})
     * @param maxRepetitions   the most runs one batch of repetitions may ask for (issue #76); each
     *                         one still takes a place in the queue and counts in the limits above
     */
    public record Simulation(
            @DefaultValue("0") int slots,
            @DefaultValue("2") int maxActivePerUser,
            @DefaultValue("20") int maxQueuedPerUser,
            @DefaultValue("20") int maxPerOrigin,
            @DefaultValue("200") int maxQueuedTotal,
            @DefaultValue("0") int threadsPerRun,
            @DefaultValue("0.8") double memoryFraction,
            @DefaultValue("20") int maxRepetitions) {

        @org.springframework.boot.context.properties.bind.ConstructorBinding
        public Simulation {
        }

        public Simulation(int slots, int maxActivePerUser, int maxQueuedPerUser, int maxPerOrigin,
                          int maxQueuedTotal, int threadsPerRun, double memoryFraction) {
            this(slots, maxActivePerUser, maxQueuedPerUser, maxPerOrigin, maxQueuedTotal, threadsPerRun,
                    memoryFraction, 20);
        }

        public int effectiveSlots() {
            return slots > 0 ? slots : Runtime.getRuntime().availableProcessors();
        }

        /**
         * Threads para uma simulação que começa agora, com {@code running} em andamento (ela
         * inclusa). Configurado explicitamente, vale o que foi configurado.
         *
         * <p>No padrão, os núcleos são divididos entre as simulações em andamento: sozinha, uma
         * simulação usa a máquina toda; com todos os slots ocupados, cada uma fica com a sua
         * fatia. A conta antiga dividia sempre pelo número de slots, que no padrão é o número de
         * núcleos — ou seja, entregava uma thread por simulação mesmo com a máquina vazia, que é
         * o caso de longe mais comum. Acertava só o pior caso.
         */
        public int threadsFor(int running) {
            if (threadsPerRun > 0) {
                return threadsPerRun;
            }
            int dividing = Math.min(Math.max(1, running), effectiveSlots());
            return Math.max(1, Runtime.getRuntime().availableProcessors() / dividing);
        }
    }

    /**
     * @param runDays    execuções terminadas (e não fixadas) são apagadas depois deste prazo
     * @param areaDays   áreas sem uso (cenários e simulações de um navegador) são apagadas depois
     *                   deste prazo; o cookie que identifica a área dura o mesmo
     */
    public record Retention(@DefaultValue("30") int runDays, @DefaultValue("30") int areaDays) {
    }

    /**
     * Quanto o disco pode crescer (ver {@code StorageQuota}). Zero, o padrão, é sem limite: num
     * computador pessoal não faz sentido limitar. Num servidor aberto faz, e aí os dois valem
     * juntos — o primeiro segura o uso exagerado de quem está de boa-fé, e o segundo protege a
     * máquina de quem não está, já que um cookie novo é uma área nova.
     *
     * @param maxAreaBytes  o que uma área (um navegador) pode ocupar; 0 = sem limite
     * @param maxTotalBytes o que todas as áreas somadas podem ocupar; 0 = sem limite
     */
    public record Storage(
            @DefaultValue("0") DataSize maxAreaBytes,
            @DefaultValue("0") DataSize maxTotalBytes) {
    }

    /**
     * Limites por endereço de quem chama, e não por área: sem login, trocar de cookie é trocar
     * de área, mas o endereço continua o mesmo (ver {@code ApiWriteRateFilter}).
     *
     * @param apiWritesPerMinute escritas da API aceitas por minuto do mesmo endereço; 0 = sem limite
     */
    public record Limits(@DefaultValue("0") int apiWritesPerMinute) {
    }

    /**
     * The Python that exports runs to NWB (see {@code NwbExport}).
     *
     * @param command a Python with {@code pyremoto[nwb]} installed, such as
     *                {@code /opt/remoto/venv/bin/python} or {@code py -3}; empty, the default,
     *                turns the export off, and the results screen shows how to do it in Python
     * @param timeout how long one export may take before it is stopped
     */
    public record Python(@DefaultValue("") String command, @DefaultValue("10m") Duration timeout) {
    }
}
