package com.quickskin.mod.client.services;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.quickskin.mod.client.concurrent.ClientIoExecutor;
import com.quickskin.mod.common.util.BoundedFileReader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Account capes only. Never send launcher credentials or account data to a game server. */
public final class AccountCapes {
    private static final String PROFILE = "https://api.minecraftservices.com/minecraft/profile";
    private static final int MAX_BYTES = 64 * 1024;

    private AccountCapes() {}

    public record Cape(UUID id, String alias, boolean active) {}
    public record Result(List<Cape> capes, String error) {
        static Result failed(String reason) { return new Result(List.of(), "quickskin.account." + reason); }
    }

    public static CompletableFuture<Result> load() {
        return request("GET", null);
    }

    /** Called only by the confirmation button. No local or built-in cape is an account entitlement. */
    public static CompletableFuture<Result> change(UUID expectedAccount, Cape choice) {
        if (!expectedAccount.equals(Minecraft.getInstance().getUser().getProfileId())) {
            return CompletableFuture.completedFuture(Result.failed("auth"));
        }
        return request(choice == null ? "DELETE" : "PUT", choice);
    }

    private static CompletableFuture<Result> request(String method, Cape choice) {
        var user = Minecraft.getInstance().getUser();
        String token = user.getAccessToken();
        UUID account = user.getProfileId();
        if (account == null || token == null || token.isBlank() || token.equals("0")) {
            return CompletableFuture.completedFuture(Result.failed("auth"));
        }
        return ClientIoExecutor.supplyAsync(() -> exchange(method, choice, account, token,
                uri -> (HttpURLConnection) uri.toURL().openConnection()));
    }

    @FunctionalInterface
    interface Connections {
        HttpURLConnection open(URI uri) throws IOException;
    }

    static boolean matches(List<Cape> capes, Cape choice) {
        UUID active = capes.stream().filter(Cape::active).map(Cape::id).findFirst().orElse(null);
        return choice == null ? active == null : choice.id().equals(active);
    }

    static Result exchange(String method, Cape choice, UUID account, String token, Connections connections) {
        boolean listing = method.equals("GET");
        HttpURLConnection connection = null;
        try {
            URI uri = URI.create(PROFILE + (listing ? "" : "/capes/active"));
            connection = connections.open(uri);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            connection.setRequestMethod(method);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            if (choice != null) {
                byte[] data = ("{\"capeId\":\"" + choice.id() + "\"}").getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(data.length);
                connection.setRequestProperty("Content-Type", "application/json");
                try (var output = connection.getOutputStream()) {
                    output.write(data);
                }
            }
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NO_CONTENT && !listing) {
                // Some services acknowledge a successful change without returning a profile.
                connection.disconnect();
                connection = null;
                return checkChoice(exchange("GET", null, account, token, connections), choice);
            }
            if (status != HttpURLConnection.HTTP_OK) return Result.failed(reason(status));
            try (var input = connection.getInputStream()) {
                String json = new String(BoundedFileReader.readBytes(input, MAX_BYTES), StandardCharsets.UTF_8);
                Result profile = new Result(parse(json, account), null);
                return listing ? profile : checkChoice(profile, choice);
            }
        } catch (IOException | RuntimeException failure) {
            return Result.failed("network");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static Result checkChoice(Result profile, Cape choice) {
        return profile.error() != null || matches(profile.capes(), choice)
                ? profile : Result.failed("unavailable");
    }

    static String reason(int status) {
        return switch (status) {
            case 401, 403 -> "auth";
            case 400, 404 -> "unavailable";
            case 429 -> "rate";
            default -> "network";
        };
    }

    static List<Cape> parse(String json, UUID account) throws IOException {
        if (json.length() > MAX_BYTES) throw new IOException();
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setLenient(false);
            var root = new Gson().getAdapter(JsonElement.class).read(reader).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || !account.equals(id(string(root, "id")))) {
                throw new IOException();
            }
            var entries = root.getAsJsonArray("capes");
            if (entries == null || entries.size() > 256) throw new IOException();
            var capes = new ArrayList<Cape>();
            var ids = new HashSet<UUID>();
            boolean hasActive = false;
            for (var entry : entries) {
                var object = entry.getAsJsonObject();
                UUID id = id(string(object, "id"));
                String alias = string(object, "alias");
                String state = string(object, "state");
                boolean active = "ACTIVE".equals(state);
                if (!ids.add(id) || alias.isBlank() || alias.length() > 64
                        || alias.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 167)
                        || (active ? hasActive : !"INACTIVE".equals(state))) throw new IOException();
                capes.add(new Cape(id, alias, active));
                hasActive |= active;
            }
            return List.copyOf(capes);
        } catch (RuntimeException invalid) {
            throw new IOException("Malformed account profile");
        }
    }

    private static UUID id(String text) throws IOException {
        if (text.matches("[a-fA-F0-9]{32}")) {
            text = text.substring(0, 8) + "-" + text.substring(8, 12) + "-" + text.substring(12, 16)
                    + "-" + text.substring(16, 20) + "-" + text.substring(20);
        }
        var result = UUID.fromString(text);
        if (!result.toString().equalsIgnoreCase(text)) throw new IOException();
        return result;
    }

    private static String string(JsonObject object, String field) throws IOException {
        var value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IOException();
        return value.getAsString();
    }
}
