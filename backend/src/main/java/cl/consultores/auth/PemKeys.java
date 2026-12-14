package cl.consultores.auth;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Reads RSA keys from PEM text, as delivered by environment variables or secret managers. */
final class PemKeys {

    private PemKeys() {
    }

    static RSAPrivateKey privateKey(String pem) {
        try {
            var spec = new PKCS8EncodedKeySpec(decode(pem));
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(spec);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("app.security.jwt.private-key is not a PKCS#8 RSA PEM key", e);
        }
    }

    static RSAPublicKey publicKey(String pem) {
        try {
            var spec = new X509EncodedKeySpec(decode(pem));
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("app.security.jwt.public-key is not an X.509 RSA PEM key", e);
        }
    }

    private static byte[] decode(String pem) {
        String base64 = pem
                .replace("\\n", "\n") // single-line env vars often carry escaped newlines
                .replaceAll("-----(BEGIN|END) [A-Z ]+-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64);
    }
}
