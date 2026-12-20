package com.quickskin.mod.client.services;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountCapesTest {
    private static final UUID OWNER = UUID.randomUUID();
    private static final String PROFILE = "{\"id\":\"" + OWNER.toString().replace("-", "")
            + "\",\"capes\":[{\"id\":\"" + UUID.randomUUID()
            + "\",\"state\":\"ACTIVE\",\"alias\":\"Migrator\"},{\"id\":\""
            + UUID.randomUUID() + "\",\"state\":\"INACTIVE\",\"alias\":\"Vanilla\"}]}";

    @Test void parsesOnlyTheSignedInAccountAndMarksItsActiveCape() throws Exception {
        var list = AccountCapes.parse(PROFILE, OWNER);
        assertEquals(2, list.size());
        assertTrue(list.get(0).active());
        assertFalse(list.get(1).active());
        assertEquals("Vanilla", list.get(1).alias());
        assertTrue(AccountCapes.matches(list, list.get(0)));
        assertFalse(AccountCapes.matches(list, list.get(1)));
        assertFalse(AccountCapes.matches(list, null));
        assertTrue(AccountCapes.matches(AccountCapes.parse(PROFILE.replace("\"ACTIVE\"", "\"INACTIVE\""), OWNER), null));
        assertThrows(IOException.class, () -> AccountCapes.parse(PROFILE, UUID.randomUUID()));
        assertThrows(IOException.class, () -> AccountCapes.parse(PROFILE.replace("INACTIVE", "ACTIVE"), OWNER));
        assertThrows(IOException.class, () -> AccountCapes.parse(PROFILE + "{}", OWNER));
        assertThrows(IOException.class, () -> AccountCapes.parse("{}", OWNER));
    }

    @Test void usesOnlyTheAccountEndpointAndChecksTheReturnedSelection() throws Exception {
        String base = "https://api.minecraftservices.com/minecraft/profile";
        var listed = new Reply(200, PROFILE);
        var selected = new Reply(200, PROFILE);
        String hidden = PROFILE.replace("\"ACTIVE\"", "\"INACTIVE\"");
        var deleted = new Reply(204, "");
        var refreshed = new Reply(200, hidden);
        var redirect = new Reply(302, "");
        var wrong = new Reply(200, PROFILE);
        var responses = new ArrayDeque<>(java.util.List.of(listed, selected, deleted, refreshed, redirect, wrong));
        AccountCapes.Connections calls = uri -> {
            Reply reply = responses.remove();
            reply.endpoint = uri;
            return reply;
        };

        var capes = AccountCapes.exchange("GET", null, OWNER, "test", calls).capes();
        assertEquals(2, capes.size());
        assertEquals(URI.create(base), listed.endpoint);
        assertEquals("GET", listed.getRequestMethod());
        assertFalse(listed.getInstanceFollowRedirects());
        assertEquals("Bearer test", listed.getRequestProperty("Authorization"));

        var active = capes.get(0);
        assertNull(AccountCapes.exchange("PUT", active, OWNER, "test", calls).error());
        assertEquals("PUT", selected.getRequestMethod());
        assertEquals(URI.create(base + "/capes/active"), selected.endpoint);
        assertEquals("{\"capeId\":\"" + active.id() + "\"}", selected.bytes.toString(StandardCharsets.UTF_8));
        assertNull(AccountCapes.exchange("DELETE", null, OWNER, "test", calls).error());
        assertEquals("DELETE", deleted.getRequestMethod());
        assertEquals(selected.endpoint, deleted.endpoint);
        assertEquals(0, deleted.bytes.size());
        assertEquals(listed.endpoint, refreshed.endpoint);
        assertEquals("quickskin.account.network", AccountCapes.exchange("GET", null, OWNER, "test", calls).error());
        assertEquals("quickskin.account.unavailable",
                AccountCapes.exchange("PUT", capes.get(1), OWNER, "test", calls).error());
        assertTrue(responses.isEmpty());
    }

    private static final class Reply extends HttpURLConnection {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final String body;
        URI endpoint;

        Reply(int status, String body) {
            super(null);
            this.responseCode = status;
            this.body = body;
        }

        @Override public int getResponseCode() { return responseCode; }
        @Override public ByteArrayOutputStream getOutputStream() { return bytes; }
        @Override public ByteArrayInputStream getInputStream() {
            return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
        }
        @Override public void connect() {}
        @Override public boolean usingProxy() { return false; }
        @Override public void disconnect() {}
    }

    @Test void mapsFailuresWithoutShowingServiceMessages() {
        assertEquals("auth", AccountCapes.reason(401));
        assertEquals("rate", AccountCapes.reason(429));
        assertEquals("unavailable", AccountCapes.reason(400));
        assertEquals("network", AccountCapes.reason(500));
    }
}
