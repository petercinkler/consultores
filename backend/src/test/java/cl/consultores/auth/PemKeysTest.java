package cl.consultores.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class PemKeysTest {

    @Test
    void readsPemKeysIncludingEscapedNewlinesFromEnvVars() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();

        String privatePem = pem("PRIVATE KEY", pair.getPrivate().getEncoded());
        String publicPemOnOneLine = pem("PUBLIC KEY", pair.getPublic().getEncoded()).replace("\n", "\\n");

        assertThat(PemKeys.privateKey(privatePem).getEncoded()).isEqualTo(pair.getPrivate().getEncoded());
        assertThat(PemKeys.publicKey(publicPemOnOneLine).getEncoded()).isEqualTo(pair.getPublic().getEncoded());
    }

    @Test
    void rejectsGarbageWithAClearMessage() {
        assertThatThrownBy(() -> PemKeys.publicKey("not a key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("public-key");
    }

    private static String pem(String type, byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        return "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
    }
}
