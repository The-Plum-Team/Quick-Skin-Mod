package com.quickskin.mod.client.sync;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SkinSyncApiFallbackTest {
    /** A local port nothing listens on, so a connection to it is refused at once. */
    private static int closedPort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void anUnreachableRelayFallsBackToTheWebsiteAndKeepsUsingIt() throws Exception {
        HttpServer website = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        website.createContext("/api/sync/v1/library", exchange -> {
            calls.incrementAndGet();
            byte[] body = "{\"rev\":7,\"reset\":false,\"entries\":[]}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        website.start();
        try {
            String relay = "http://127.0.0.1:" + closedPort() + "/api/sync/v1";
            String fallback = "http://127.0.0.1:" + website.getAddress().getPort() + "/api/sync/v1";
            SkinSyncApi api = new SkinSyncApi(relay, fallback, "http://127.0.0.1:1/certificates", "test");
            assertEquals(7, api.library("token", 0).rev());
            assertEquals(7, api.library("token", 0).rev());
            assertEquals(2, calls.get());
        } finally {
            website.stop(0);
        }
    }

    @Test
    void withoutAFallbackAnUnreachableAddressIsANetworkFailure() throws Exception {
        SkinSyncApi api = new SkinSyncApi("http://127.0.0.1:" + closedPort() + "/api/sync/v1",
                "http://127.0.0.1:1/certificates", "test");
        SkinSyncApi.ApiException failure = assertThrows(SkinSyncApi.ApiException.class, () -> api.library("t", 0));
        assertEquals(0, failure.status());
    }
}
