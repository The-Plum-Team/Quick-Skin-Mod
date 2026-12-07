package com.quickskin.mod.client.sync;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * The account's Mojang player certificate, the chat-signing key Minecraft 1.19+ uses: Mojang
 * signs the player's public key, UUID and expiry. The website checks that signature without
 * asking Mojang, which refuses every request from its host, and this key signs its challenge.
 */
record PlayerCertificate(PrivateKey privateKey, byte[] publicKey, long expiresAt, byte[] keySignature) {
    private static final int MAX_KEY_BYTES = 1024 * 4;
    private static final Pattern PEM_ARMOR = Pattern.compile("-----(BEGIN|END) [A-Z ]+-----|\\s");

    /** Parses {@code POST /player/certificates}; null when the answer is not a usable certificate. */
    static PlayerCertificate parse(JsonObject response) {
        if (response == null) return null;
        JsonObject pair = object(response, "keyPair");
        String privatePem = pair == null ? null : string(pair, "privateKey");
        String publicPem = pair == null ? null : string(pair, "publicKey");
        String signature = string(response, "publicKeySignatureV2");
        String expires = string(response, "expiresAt");
        if (privatePem == null || publicPem == null || signature == null || expires == null) return null;
        try {
            byte[] privateDer = pem(privatePem);
            byte[] publicDer = pem(publicPem);
            byte[] keySignature = Base64.getDecoder().decode(signature.trim());
            if (privateDer.length == 0 || publicDer.length == 0 || keySignature.length == 0
                    || privateDer.length > MAX_KEY_BYTES || publicDer.length > MAX_KEY_BYTES
                    || keySignature.length > MAX_KEY_BYTES) {
                return null;
            }
            PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(privateDer));
            // The instant Mojang signed, at the millisecond, as Minecraft reads it
            long expiresAt = Instant.parse(expires).toEpochMilli();
            return new PlayerCertificate(key, publicDer, expiresAt, keySignature);
        } catch (IllegalArgumentException | DateTimeParseException | GeneralSecurityException invalid) {
            return null;
        }
    }

    /** The text the website expects signed; it binds the challenge, the account and the protocol. */
    static byte[] loginMessage(String uuid, String name, String serverId, long issuedAt) {
        return ("quickskin-sync-login-v1\n" + uuid + "\n" + name + "\n" + serverId + "\n" + issuedAt)
                .getBytes(StandardCharsets.UTF_8);
    }

    byte[] sign(byte[] message) throws GeneralSecurityException {
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(message);
        return signature.sign();
    }

    private static byte[] pem(String text) {
        if (text.length() > MAX_KEY_BYTES * 2) throw new IllegalArgumentException("key too long");
        return Base64.getDecoder().decode(PEM_ARMOR.matcher(text).replaceAll(""));
    }

    private static JsonObject object(JsonObject object, String field) {
        JsonElement value = object.get(field);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }

    private static String string(JsonObject object, String field) {
        JsonElement value = object.get(field);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? value.getAsString() : null;
    }
}
