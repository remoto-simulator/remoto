package br.remoto.cli;

import br.remoto.core.engine.legacy.LegacyEngine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code remoto --version} used to print a version typed into the source, which stayed at
 * 4.0.0-SNAPSHOT while the build moved on. It now comes from the jar manifest, and the engine
 * version is printed with it, because the engine version is the one that decides whether two
 * results can be compared.
 */
class CliVersionTest {

    @Test
    void printsTheSoftwareVersionFromTheManifestAndTheEngineVersion() {
        assertThat(RemotoCli.Version.lines("4.1.0"))
                .containsExactly("ReMoto 4.1.0", "Engine " + LegacyEngine.VERSION);
    }

    /**
     * Run from compiled classes, as here, there is no manifest. The version must say it is
     * unknown, not fall back to a number that may be wrong.
     */
    @Test
    void saysTheVersionIsUnknownOutsideAJar() {
        assertThat(RemotoCli.Version.lines(null)[0]).isEqualTo("ReMoto " + RemotoCli.Version.UNKNOWN);
        assertThat(RemotoCli.Version.lines("  ")[0]).isEqualTo("ReMoto " + RemotoCli.Version.UNKNOWN);
    }
}
