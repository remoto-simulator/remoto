package br.remoto.web;

import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fluxos de ponta a ponta, uma sessão do navegador por pessoa (não há login), com o armazenamento em arquivos num diretório temporário. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ApiIntegrationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    private static final JsonCodec CODEC = new JsonCodec();
    /** Um cenário público, encurtado para 20 ms. */
    private static final Scenario BASE = CODEC.read(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"),
            Scenario.class).withDuration(20).withSeed(7);
    private static final String SCENARIO = json("rápido", BASE.durationMs(), BASE.engine());

    @Autowired
    MockMvc mvc;

    @Autowired
    Environment env;

    /**
     * The .zip downloads are streamed, and a streamed answer ends at the async timeout, 30 s by
     * default: past it the browser got a cut file with status 200 (issue #51). MockMvc has no such
     * timeout, so the setting itself is what can be checked here.
     */
    @Test
    void streamedDownloadsOutliveTheDefaultThirtySeconds() {
        assertThat(env.getProperty("spring.mvc.async.request-timeout", Duration.class))
                .isGreaterThanOrEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void qualquerSessaoVeOsCenariosPublicos() throws Exception {
        mvc.perform(get("/api/scenarios/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem("remoto-17-default-soleus-contraction")));
    }

    @Test
    void cenarioDeUmUsuarioNaoApareceParaOutro() throws Exception {
        String id = createScenarioAs("ana");

        mvc.perform(get("/api/scenarios/" + id).session(session("ana"))).andExpect(status().isOk());
        mvc.perform(get("/api/scenarios/" + id).session(session("bruno"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/scenarios").session(session("bruno"))).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void edicaoComEtagDesatualizadoEhRecusada() throws Exception {
        var created = mvc.perform(post("/api/scenarios").session(session("ana")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(SCENARIO))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn().getResponse();
        String id = JsonPath.read(created.getContentAsString(), "$.id");
        String etag = created.getHeader(HttpHeaders.ETAG);

        mvc.perform(put("/api/scenarios/" + id).session(session("ana")).with(csrf()).header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON).content(json("editado", BASE.durationMs(), BASE.engine())))
                .andExpect(status().isOk());
        mvc.perform(put("/api/scenarios/" + id).session(session("ana")).with(csrf()).header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON).content(SCENARIO))
                .andExpect(status().isPreconditionFailed());
    }

    /**
     * The messages come in the language of the request (interface risk 18). They used to be
     * Portuguese for everyone, because the validator had them written in the code.
     */
    @Test
    void cenarioInvalidoDevolveAsMensagens() throws Exception {
        mvc.perform(post("/api/scenarios").session(session("ana")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("rápido", -1, BASE.engine())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", hasItem("durationMs: must be greater than zero")));
        mvc.perform(post("/api/scenarios").session(session("ana")).with(csrf())
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR")
                        .contentType(MediaType.APPLICATION_JSON).content(json("rápido", -1, BASE.engine())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", hasItem("durationMs: deve ser maior que zero")));
    }

    @Test
    void gravacaoSemTokenCsrfEhRecusada() throws Exception {
        mvc.perform(post("/api/scenarios").session(session("ana")).contentType(MediaType.APPLICATION_JSON).content(SCENARIO)
                        .header("Accept-Language", "en"))
                .andExpect(status().isForbidden())
                // a problem that says why, as the other errors of the API (issue #73, G28)
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail", containsString("X-XSRF-TOKEN")));
    }

    @Test
    void sessaoRodaSimulacaoEBaixaResultadosSoParaSi() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String body = mvc.perform(post("/api/runs").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scenario\":" + SCENARIO + "}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.engineVersion").value(LegacyEngine.VERSION))
                .andReturn().getResponse().getContentAsString();
        String runId = JsonPath.read(body, "$.runId");

        assertThat(waitUntilFinished(session, runId)).isEqualTo("DONE");
        mvc.perform(get("/api/runs/" + runId).session(session))
                .andExpect(jsonPath("$.results", hasItem("forca-SOL")))
                .andExpect(jsonPath("$.results", hasItem("torque")));
        mvc.perform(get("/api/runs/" + runId + "/results/forca-SOL.csv").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(startsWith("t_ms,valor")));
        mvc.perform(get("/api/runs/" + runId + "/results/forca-SOL.png").session(session))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
        mvc.perform(get("/api/runs/" + runId + "/results/forca-SOL/preview?max=100").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPoints").value(400))
                .andExpect(jsonPath("$.x", hasSize(100)));
        // a table has no figure nor preview: the answer says so, not the message of the Java parser
        mvc.perform(get("/api/runs/" + runId + "/results/tabela-resumo/preview").session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", startsWith("tabela-resumo is not a series of two numeric columns")));
        mvc.perform(get("/api/runs/" + runId + "/results/tabela-resumo.png").session(session))
                .andExpect(status().isBadRequest());
        // the EMG is of a muscle: without type=biomechanical the answer says so (issue #73, G29)
        mvc.perform(get("/api/runs/" + runId + "/view?graphic=EMG").session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("type=biomechanical")));
        mvc.perform(get("/api/runs/" + runId + "/results/..%2F..%2Fmanifest.csv").session(session))
                .andExpect(status().is4xxClientError());
        byte[] zip = download(get("/api/runs/" + runId + "/export.zip").session(session));
        assertThat(zipEntries(zip)).contains("manifest.json", "config.json", "results/forca-SOL.csv");

        // a simulação exportada volta em outra sessão, com id novo e os mesmos resultados
        String imported = mvc.perform(multipart("/api/runs/import")
                        .file(new MockMultipartFile("file", "simulacao.zip", "application/zip", zip))
                        .session(session("bruno")).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andReturn().getResponse().getContentAsString();
        String importedId = JsonPath.read(imported, "$.runId");
        assertThat(importedId).isNotEqualTo(runId);
        String original = mvc.perform(get("/api/runs/" + runId + "/results/forca-SOL.csv").session(session))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/runs/" + importedId + "/results/forca-SOL.csv").session(session("bruno")))
                .andExpect(status().isOk())
                .andExpect(content().string(original));
        mvc.perform(get("/api/runs/" + importedId + "/menu").session(session("bruno")))
                .andExpect(jsonPath("$.complete").value(true));
        // the folder remoto run writes, zipped as it is (each result a .csv.gz, the folder itself in
        // the .zip), comes in too; it was refused with "the simulation has no results"
        String fromFolder = mvc.perform(multipart("/api/runs/import")
                        .file(new MockMultipartFile("file", "pasta.zip", "application/zip", asCommandLineFolder(zip, "rapido/")))
                        .session(session("bruno")).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andReturn().getResponse().getContentAsString();
        String fromFolderId = JsonPath.read(fromFolder, "$.runId");
        mvc.perform(get("/api/runs/" + fromFolderId + "/results/forca-SOL.csv").session(session("bruno")))
                .andExpect(status().isOk())
                .andExpect(content().string(original));
        mvc.perform(get("/api/runs/" + fromFolderId + "/menu").session(session("bruno")))
                .andExpect(jsonPath("$.complete").value(true));
        // an imported run says so, and its scenario, of another area, is not called deleted (issue
        // #72, S37); a run made here writes no such field
        mvc.perform(get("/api/runs/" + importedId).session(session("bruno")))
                .andExpect(jsonPath("$.run.imported").value(true))
                .andExpect(jsonPath("$.scenarioOrigin").value("imported"));
        mvc.perform(get("/api/runs/" + runId).session(session))
                .andExpect(jsonPath("$.run.imported").doesNotExist());
        mvc.perform(get("/api/runs/" + runId + "/menu").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.types[*].value", hasItem("neural")));
        mvc.perform(get("/api/runs/" + runId + "/view").session(session)
                        .param("type", "neural").param("element", "mns").param("nucleus", "SOL")
                        .param("neuron", "todos").param("graphic", "spikeTimes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("pontos"));

        // outras sessões não enxergam a execução
        mvc.perform(get("/api/runs/" + runId).session(new MockHttpSession())).andExpect(status().isNotFound());
        mvc.perform(get("/api/runs/" + runId).session(session("ana"))).andExpect(status().isNotFound());
    }

    @Test
    void motorDesconhecidoEhRecusado() throws Exception {
        mvc.perform(post("/api/runs").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":" + json("rápido", BASE.durationMs(), "outro") + "}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void cenarioExportadoPorUmaSessaoEhImportadoPorOutra() throws Exception {
        String id = createScenarioAs("ana");
        var exported = mvc.perform(get("/api/scenarios/" + id + "/export").session(session("ana")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("rapido.json")))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andReturn().getResponse().getContentAsByteArray();

        mvc.perform(multipart("/api/scenarios/import").file(new MockMultipartFile("files", "rapido.json",
                                MediaType.APPLICATION_JSON_VALUE, exported))
                        .session(session("bruno")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created", hasSize(1)))
                .andExpect(jsonPath("$.created[0].name").value("rápido"))
                .andExpect(jsonPath("$.errors", hasSize(0)));
        mvc.perform(get("/api/scenarios").session(session("bruno"))).andExpect(jsonPath("$", hasSize(1)));

        // the same file again comes in once more, with a name of its own (issue #72, details)
        mvc.perform(multipart("/api/scenarios/import").file(new MockMultipartFile("files", "rapido.json",
                                MediaType.APPLICATION_JSON_VALUE, exported))
                        .session(session("bruno")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created[0].name").value("rápido (2)"));
        mvc.perform(get("/api/scenarios").session(session("bruno"))).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void exportaTodosNumZipEImportaOZipDeVolta() throws Exception {
        createScenarioAs("ana");
        createScenarioAs("ana");
        byte[] zip = download(get("/api/scenarios/export").session(session("ana")));
        assertThat(zipEntries(zip)).containsExactly("rapido.json", "rapido-2.json");

        mvc.perform(multipart("/api/scenarios/import").file(new MockMultipartFile("files", "meus.zip",
                                "application/zip", zip))
                        .session(session("bruno")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created", hasSize(2)))
                .andExpect(jsonPath("$.created[1].name").value("rápido (2)"));
    }

    @Test
    void importacaoDeSimulacaoRecusaZipQueNaoEhSimulacao() throws Exception {
        createScenarioAs("ana");
        byte[] scenarios = download(get("/api/scenarios/export").session(session("ana")));
        mvc.perform(multipart("/api/runs/import")
                        .file(new MockMultipartFile("file", "cenarios.zip", "application/zip", scenarios))
                        .session(session("ana")).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("manifest.json")));
        mvc.perform(get("/api/runs").session(session("ana"))).andExpect(jsonPath("$", hasSize(0)));
    }

    /**
     * An empty file, a .zip with no scenario in it and a file that is not a zip each say what they
     * are; they all answered "no file sent" (issue #72, S15). So does a scenario sent to the import
     * of runs, which answered that manifest.json or config.json was missing.
     */
    @Test
    void importSaysWhatIsWrongWithTheFile() throws Exception {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(bytes)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("notes.txt"));
            zip.write("nothing".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        mvc.perform(multipart("/api/scenarios/import")
                        .file(new MockMultipartFile("files", "empty.json", MediaType.APPLICATION_JSON_VALUE, new byte[0]))
                        .file(new MockMultipartFile("files", "notes.zip", "application/zip", bytes.toByteArray()))
                        .file(new MockMultipartFile("files", "photo.zip", "application/zip",
                                "not a zip".getBytes(StandardCharsets.UTF_8)))
                        .header("Accept-Language", "en-US")
                        .session(session("ana")).with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", hasSize(3)))
                .andExpect(jsonPath("$.errors[0]").value("empty.json: the file is empty"))
                .andExpect(jsonPath("$.errors[1]").value("notes.zip: the .zip has no scenario (.json) in it"))
                .andExpect(jsonPath("$.errors[2]").value("photo.zip: not a .zip that can be read"));

        mvc.perform(multipart("/ui/runs/import")
                        .file(new MockMultipartFile("file", "rapido.json", MediaType.APPLICATION_JSON_VALUE,
                                "{}".getBytes(StandardCharsets.UTF_8)))
                        .header("Accept-Language", "pt-BR")
                        .session(session("ana")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rapido.json: isto é um cenário, não uma simulação")));
    }

    @Test
    void importacaoRecusaArquivoQueNaoEhCenario() throws Exception {
        mvc.perform(multipart("/api/scenarios/import")
                        .file(new MockMultipartFile("files", "notas.json", MediaType.APPLICATION_JSON_VALUE,
                                "{\"nada\": 1}".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("files", "foto.json", MediaType.APPLICATION_JSON_VALUE,
                                new byte[] {1, 2, 3}))
                        .session(session("ana")).with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[0]", startsWith("notas.json: ")))
                .andExpect(jsonPath("$.errors[1]", startsWith("foto.json: ")));
        mvc.perform(get("/api/scenarios").session(session("ana"))).andExpect(jsonPath("$", hasSize(0)));
    }

    /**
     * A área é do navegador, pelo cookie de 30 dias: sobrevive a uma sessão nova (o que acontece
     * depois de um reinício do servidor ou ao fechar o navegador).
     */
    @Test
    void areaSobreviveASessaoPeloCookie() throws Exception {
        var first = mvc.perform(post("/api/scenarios").session(new MockHttpSession()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(SCENARIO))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("remoto-area=g-")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=2592000")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
                .andReturn().getResponse();
        jakarta.servlet.http.Cookie area = first.getCookie("remoto-area");

        mvc.perform(get("/api/scenarios").session(new MockHttpSession()).cookie(area))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/scenarios").session(new MockHttpSession()))
                .andExpect(jsonPath("$", hasSize(0)));
        // um cookie adulterado não dá acesso a nada: vira uma área nova
        mvc.perform(get("/api/scenarios").cookie(new jakarta.servlet.http.Cookie("remoto-area", "../../etc")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void semLoginASessaoBaixaEApagaSuaArea() throws Exception {
        createScenarioAs("ana");
        byte[] zip = download(get("/api/me/export").session(session("ana")));
        assertThat(zipEntries(zip)).anyMatch(e -> e.startsWith("scenarios/"));

        mvc.perform(delete("/api/me").session(session("ana")).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE, hasItem(containsString("Max-Age=0"))));
        assertThat(session("ana").isInvalid()).isTrue();
    }

    /** An exported run as the folder of remoto run zipped: each result a .csv.gz, all inside {@code folder}. */
    private static byte[] asCommandLineFolder(byte[] exported, String folder) throws Exception {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(exported));
             var out = new java.util.zip.ZipOutputStream(bytes)) {
            for (java.util.zip.ZipEntry e; (e = in.getNextEntry()) != null; ) {
                boolean result = e.getName().endsWith(".csv");
                out.putNextEntry(new java.util.zip.ZipEntry(folder + e.getName() + (result ? ".gz" : "")));
                if (result) {
                    var gz = new java.util.zip.GZIPOutputStream(out);
                    in.transferTo(gz);
                    gz.finish();
                } else {
                    in.transferTo(out);
                }
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static java.util.List<String> zipEntries(byte[] zip) throws Exception {
        java.util.List<String> names = new java.util.ArrayList<>();
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (java.util.zip.ZipEntry e; (e = in.getNextEntry()) != null; ) {
                names.add(e.getName());
            }
        }
        return names;
    }

    private static String json(String name, double durationMs, String engine) {
        Scenario s = new Scenario(null, name, "", Scenario.CURRENT_SCHEMA_VERSION, BASE.seed(), durationMs,
                BASE.stepMs(), engine, BASE.legacy());
        return new String(CODEC.toBytes(s), StandardCharsets.UTF_8);
    }

    private String createScenarioAs(String username) throws Exception {
        String body = mvc.perform(post("/api/scenarios").session(session(username)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(SCENARIO))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String waitUntilFinished(MockHttpSession session, String runId) throws Exception {
        String status = "";
        for (int i = 0; i < 600; i++) {
            String body = mvc.perform(get("/api/runs/" + runId).session(session)).andReturn().getResponse().getContentAsString();
            status = JsonPath.read(body, "$.run.status");
            if (status.equals("DONE") || status.equals("FAILED") || status.equals("CANCELED")) {
                return status;
            }
            Thread.sleep(50);
        }
        return status;
    }

    /** Uma sessão do navegador por nome, como se cada pessoa usasse o seu (não há login). */
    private final java.util.Map<String, MockHttpSession> sessions = new java.util.HashMap<>();

    private MockHttpSession session(String who) {
        return sessions.computeIfAbsent(who, k -> new MockHttpSession());
    }

    /** Baixa um arquivo em fluxo (StreamingResponseBody), que no MockMvc termina num despacho assíncrono. */
    private byte[] download(org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        var started = mvc.perform(request).andReturn();
        var result = started.getRequest().isAsyncStarted() ? mvc.perform(asyncDispatch(started)).andReturn() : started;
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return result.getResponse().getContentAsByteArray();
    }
}
