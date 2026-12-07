package com.quickskin.mod.client.sync;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerCertificateTest {
    private static String pem(String type, byte[] der) {
        return "-----BEGIN RSA " + type + " KEY-----\n"
                + Base64.getMimeEncoder(76, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der)
                + "\n-----END RSA " + type + " KEY-----\n";
    }

    /** Shaped like Mojang's {@code POST /player/certificates} answer. */
    private static JsonObject answer(KeyPair pair, String expiresAt) {
        JsonObject keys = new JsonObject();
        keys.addProperty("privateKey", pem("PRIVATE", pair.getPrivate().getEncoded()));
        keys.addProperty("publicKey", pem("PUBLIC", pair.getPublic().getEncoded()));
        JsonObject answer = new JsonObject();
        answer.add("keyPair", keys);
        answer.addProperty("publicKeySignatureV2", Base64.getEncoder().encodeToString(new byte[512]));
        answer.addProperty("publicKeySignature", "legacy");
        answer.addProperty("expiresAt", expiresAt);
        answer.addProperty("refreshedAfter", "2026-11-09T12:00:00.123456Z");
        return answer;
    }

    private static KeyPair rsa() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    @Test
    void mojangsAnswerSignsTheChallengeWithTheCertificateKey() throws Exception {
        KeyPair pair = rsa();
        PlayerCertificate certificate = PlayerCertificate.parse(answer(pair, "2026-11-10T12:34:56.789123Z"));
        assertNotNull(certificate);
        assertArrayEquals(pair.getPublic().getEncoded(), certificate.publicKey());
        // Mojang signs the expiry at the millisecond, as Minecraft reads it
        assertEquals(java.time.Instant.parse("2026-11-10T12:34:56.789Z").toEpochMilli(), certificate.expiresAt());
        assertEquals(512, certificate.keySignature().length);

        byte[] message = PlayerCertificate.loginMessage("032787a029eb4c7ea7ab7e3125ec0754", "AkaNebur",
                "a".repeat(40), 1794141518445L);
        Signature verify = Signature.getInstance("SHA256withRSA");
        verify.initVerify(pair.getPublic());
        verify.update(message);
        assertTrue(verify.verify(certificate.sign(message)));
    }

    @Test
    void theLoginMessageIsTheOneTheWebsiteChecks() {
        assertEquals("quickskin-sync-login-v1\nabc\nSteve\n0123\n42",
                new String(PlayerCertificate.loginMessage("abc", "Steve", "0123", 42), StandardCharsets.UTF_8));
    }

    @Test
    void anAnswerThatIsNotACertificateIsRefused() throws Exception {
        assertNull(PlayerCertificate.parse(new JsonObject()));
        JsonObject broken = answer(rsa(), "2026-11-10T12:34:56Z");
        broken.getAsJsonObject("keyPair").addProperty("privateKey", "-----BEGIN RSA PRIVATE KEY-----\nnot base64!\n");
        assertNull(PlayerCertificate.parse(broken));
        JsonObject badDate = answer(rsa(), "tomorrow");
        assertNull(PlayerCertificate.parse(badDate));
    }
}
