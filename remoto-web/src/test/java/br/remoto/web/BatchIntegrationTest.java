package br.remoto.web;

import br.remoto.core.engine.Engines;
import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.SampleStats;
import br.remoto.core.protocol.ScenarioParameter;
import br.remoto.core.protocol.Sweep;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * A batch of repetitions on the web (issue #76), end to end: it runs the scenario with the seeds of
 * {@code remoto sweep --seeds}, each run in the queue with its seed and the id of the batch, and its
 * summary has the same numbers as the summary of the command line for the same scenario, seeds and
 * measures.
 *
 * <p>The scenario is the public H reflex and M wave (50 ms), short enough to run three times in a
 * test; its afferent thresholds and its noise come from the seed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class BatchIntegrationTest {

    private static final String SCENARIO = "projectfr-h-reflex-m-wave";
    private static final int REPETITIONS = 3;
    private static final List<String> MEASURES = List.of("M=p2p(emg-SOL,7,25)", "count(disparos-SOL)",
            "rate(disparos-SOL-Ia)", "max(forca-SOL)");

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
        registry.add("remoto.simulation.max-repetitions", () -> "5");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    Engines engines;

    @Autowired
    PublicScenarioCatalog catalog;

    @Test
    void theSummaryOfABatchIsTheSummaryOfTheSweepWithSeeds() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String answer = mvc.perform(post("/api/batches").session(session).with(csrf())
                        .contentType("application/json")
                        .content("{\"publicScenarioId\":\"" + SCENARIO + "\",\"repetitions\":" + REPETITIONS + "}"))
                .andReturn().getResponse().getContentAsString();
        String batchId = JsonPath.read(answer, "$.batchId");
        List<Number> seeds = JsonPath.read(answer, "$.runs[*].seed");
        Scenario base = catalog.find(SCENARIO).orElseThrow();
        assertThat(seeds.stream().map(Number::longValue).toList()).as("the seed of the scenario plus 0, 1 and 2")
                .containsExactly(base.seed(), base.seed() + 1, base.seed() + 2);
        List<String> batchIds = JsonPath.read(answer, "$.runs[*].batchId");
        assertThat(batchIds).as("each run carries the id of its batch").containsOnly(batchId);

        for (int i = 0; i < 2400; i++) {
            List<String> status = JsonPath.read(body(session, "/api/batches/" + batchId), "$.runs[*].status");
            if (status.stream().allMatch(s -> s.equals("DONE") || s.equals("FAILED") || s.equals("CANCELED"))) {
                assertThat(status).as("every run of the batch ends").containsOnly("DONE");
                break;
            }
            Thread.sleep(50);
        }

        String csv = body(session, "/api/batches/" + batchId + "/summary.csv", MEASURES.toArray(String[]::new));
        List<String> lines = csv.lines().filter(l -> !l.startsWith("#")).toList();
        assertThat(lines.get(0)).isEqualTo(SampleStats.HEADER);

        // the command line: remoto sweep --seeds 3, as SweepCommand runs it (repetition r with the
        // seed plus r) and as SweepSummary sums it up
        List<Measure> measures = MEASURES.stream().map(Measure::parse).toList();
        List<double[]> rows = new ArrayList<>();
        for (int r = 0; r < REPETITIONS; r++) {
            Scenario seeded = r == 0 ? base : base.withSeed(base.seed() + r);
            Sweep one = new Sweep(ScenarioParameter.parse("seed"), List.of((double) seeded.seed()), measures);
            rows.add(one.run(seeded, engines.forScenario(seeded), null, null).get(0).measures());
        }
        assertThat(rows.stream().map(java.util.Arrays::toString).distinct().count())
                .as("the seeds give different runs, or the comparison would not see a mix-up of seeds")
                .isEqualTo(REPETITIONS);
        List<String> expected = new ArrayList<>();
        expected.add(SampleStats.HEADER);
        for (int k = 0; k < measures.size(); k++) {
            double[] samples = new double[REPETITIONS];
            for (int r = 0; r < REPETITIONS; r++) {
                samples[r] = rows.get(r)[k];
            }
            expected.add(SampleStats.csv(measures.get(k).name()) + "," + SampleStats.of(samples).cells());
        }
        assertThat(lines).as("the summary of the web, line by line, is that of remoto sweep --seeds")
                .isEqualTo(expected);
        assertThat(csv).as("the provenance block names the batch, the engine and each run with its seed")
                .contains("# batch: " + batchId).contains("# engine version: ").contains(": seed " + (base.seed() + 2));

        String json = body(session, "/api/batches/" + batchId + "/summary", "count(disparos-SOL)");
        assertThat((Integer) JsonPath.read(json, "$.summary[0].n")).isEqualTo(REPETITIONS);
        assertThat((Boolean) JsonPath.read(json, "$.pending")).isFalse();
        String units = body(session, "/api/batches/" + batchId + "/summary", "mean(forca-SOL)", "rate(disparos-SOL)",
                "cv(forca-SOL)", "isicv(disparos-SOL)");
        assertThat((List<String>) JsonPath.read(units, "$.summary[*].unit")).as("the unit of each measure")
                .containsExactly("N", "Hz", "1", "1");
        assertThat(body(session, "/api/batches/" + batchId + "/summary.csv", "mean(forca-SOL)"))
                .contains("# unit of mean(forca-SOL): N");

        String page = body(session, "/batches/" + batchId);
        assertThat(page).as("the page of the batch, with its summary and its runs").contains("id=\"resumo-lote\"")
                .contains("id=\"execucoes-lote\"").contains("summary.csv")
                .as("the unit beside each measure").contains("<td class=\"lote-unidade\">N</td>")
                .as("what each measure reads, in words, beside its name")
                .containsAnyOf("Muscle force · SOL", "Força do músculo · SOL")
                .as("the outputs a measure can read, from the catalog of the runs").contains("id=\"saidas-lote\"")
                .contains("<code>forca-SOL</code>").contains("<code>disparos-SOL</code>")
                .as("in an H reflex each unit fires once, and a rate has no value: the count is proposed")
                .contains("count(disparos-SOL)").doesNotContain("rate(disparos-SOL)");
        var noTorque = mvc.perform(get("/batches/" + batchId).session(session).param("measures", "mean(forca-SOL)"))
                .andReturn().getResponse().getContentAsString();
        assertThat(noTorque).as("no torque measured, no note on its sign")
                .doesNotContain("id=\"nota-torque\"");
        var withTorque = mvc.perform(get("/batches/" + batchId).session(session).param("measures", "mean(torque)"))
                .andReturn().getResponse().getContentAsString();
        assertThat(withTorque).as("with the torque, the page says which sign is plantar flexion")
                .contains("id=\"nota-torque\"");

        String list = body(session, "/ui/runs");
        assertThat(list).as("\"Minhas simulações\" has an entry of the batch, a link to its page, once")
                .contains("class=\"linha-lote\"").contains("href=\"/batches/" + batchId + "\"");
        assertThat(list.split("id=\"lote-" + batchId + "\"", -1)).hasSize(2);
    }

    @Test
    void aBatchBeyondTheLimitIsRefusedWhole() throws Exception {
        MockHttpSession session = new MockHttpSession();
        var response = mvc.perform(post("/api/batches").session(session).with(csrf()).contentType("application/json")
                .content("{\"publicScenarioId\":\"" + SCENARIO + "\",\"repetitions\":6}")).andReturn().getResponse();
        assertThat(response.getStatus()).as("6 repetitions with a limit of 5").isEqualTo(400);
        String runs = body(session, "/api/runs");
        assertThat((List<?>) JsonPath.read(runs, "$")).as("no run of the refused batch was created").isEmpty();
    }

    private String body(MockHttpSession session, String path, String... measures) throws Exception {
        var request = get(path).session(session);
        if (measures.length > 0) {
            request.param("measure", measures);
        }
        var started = mvc.perform(request).andReturn();
        var result = started.getRequest().isAsyncStarted()
                ? mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch(started)).andReturn()
                : started;
        result.getResponse().setCharacterEncoding("UTF-8");
        assertThat(result.getResponse().getStatus()).as("GET %s: %s", path, result.getResponse().getContentAsString())
                .isEqualTo(200);
        return result.getResponse().getContentAsString();
    }
}
