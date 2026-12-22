package com.rdev.hris.identity.infrastructure.security;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Error messages name the file, never its content. */
final class PemKeys {

    private PemKeys() {
    }

    static ECPrivateKey readPrivate(Resource pem) {
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC")
                    .generatePrivate(new PKCS8EncodedKeySpec(decode(pem, "PRIVATE KEY")));
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            throw new IllegalStateException("Not a PKCS#8 EC private key in PEM format: " + pem.getDescription());
        }
    }

    static ECPublicKey readPublic(Resource pem) {
        try {
            return (ECPublicKey) KeyFactory.getInstance("EC")
                    .generatePublic(new X509EncodedKeySpec(decode(pem, "PUBLIC KEY")));
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            throw new IllegalStateException("Not an EC public key in PEM format: " + pem.getDescription());
        }
    }

    private static byte[] decode(Resource pem, String label) throws IOException {
        String begin = "-----BEGIN " + label + "-----";
        String end = "-----END " + label + "-----";
        String text = pem.getContentAsString(StandardCharsets.US_ASCII);
        return Base64.getMimeDecoder().decode(text.substring(text.indexOf(begin) + begin.length(), text.indexOf(end)));
    }
}
