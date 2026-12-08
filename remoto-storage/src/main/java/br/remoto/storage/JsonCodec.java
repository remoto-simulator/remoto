package br.remoto.storage;

import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Formato dos arquivos JSON, independente da configuração da camada web. Arquivos gravados por
 * versões novas continuam legíveis por versões antigas (campos desconhecidos são ignorados).
 */
public final class JsonCodec {

    /**
     * The lines end in "\n" on every system. The default ended them in the line separator of the
     * system, so config.json and its SHA-256 (the scenarioSha256 of a run) differed between Windows
     * and Linux for the same scenario (issue #73, G27). On Linux and macOS the bytes are the same as
     * before.
     */
    private final JsonMapper mapper = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .defaultPrettyPrinter(new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")))
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public byte[] toBytes(Object value) {
        return mapper.writeValueAsBytes(value);
    }

    public <T> T fromBytes(byte[] content, Class<T> type) {
        return mapper.readValue(content, type);
    }

    /** Lê e converte; a leitura tolera a troca de um arquivo regravado ({@link StorageFiles#readAllBytes}). */
    public <T> T read(Path file, Class<T> type) {
        return mapper.readValue(StorageFiles.readAllBytes(file), type);
    }

    public void writeAtomically(Path file, Object value) {
        StorageFiles.writeAtomically(file, toBytes(value));
    }
}
