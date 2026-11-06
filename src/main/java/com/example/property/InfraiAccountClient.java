package com.example.property;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class InfraiAccountClient {
    private static final String BASE_URL = "https://api.infrai.cc/v1";
    private static final String AUTH_HEADER_PATTERN = "Authorization: Bearer";
    private final String key;
    private final HttpClient http;

    public InfraiAccountClient(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("INFRAI_API_KEY is required");
        this.key = key;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public String createKey(String name, String scope, String idempotencyKey) throws IOException, InterruptedException {
        return request("POST", "/account/keys/create", "{\"name\":\"" + json(name) + "\",\"scopes\":[\"" + json(scope) + "\"],\"idempotency_key\":\"" + json(idempotencyKey) + "\"}", idempotencyKey);
    }

    public String createUser(String email, String password, String name, String idempotencyKey) throws IOException, InterruptedException {
        return request("POST", "/auth/user/create", "{\"email\":\"" + json(email) + "\",\"password\":\"" + json(password) + "\",\"name\":\"" + json(name) + "\",\"idempotency_key\":\"" + json(idempotencyKey) + "\"}", idempotencyKey);
    }

    public String deleteUser(String userId) throws IOException, InterruptedException {
        return request("DELETE", "/auth/user/delete/" + encode(userId), "", "");
    }

    public String revokeKey(String keyId) throws IOException, InterruptedException {
        return request("DELETE", "/account/keys/revoke/" + encode(keyId), "", "");
    }

    private String request(String method, String path, String body, String idempotencyKey) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                    .timeout(Duration.ofSeconds(20)).header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json");
            if (!idempotencyKey.isBlank()) builder.header("Idempotency-Key", idempotencyKey);
            HttpRequest request = builder.method(method, HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String payload = response.body();
            if (payload.contains("\"ok\":false")) throw new InfraiException(payload, response.statusCode());
            if (response.statusCode() == 429 && attempt < 3) {
                long delay = retryAfter(response, attempt);
                Thread.sleep(delay);
                continue;
            }
            if (response.statusCode() >= 500) throw new IOException("transport status " + response.statusCode());
            if (response.statusCode() >= 400) throw new InfraiException(payload, response.statusCode());
            if (!payload.contains("\"ok\":true")) throw new InfraiException("invalid envelope", response.statusCode());
            return payload;
        }
        throw new IOException("retry limit reached");
    }

    private static long retryAfter(HttpResponse<String> response, int attempt) {
        return response.headers().firstValue("Retry-After").map(v -> Long.parseLong(v) * 1000L).orElse(250L * (1L << attempt));
    }

    private static String json(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
    private static String encode(String value) { return value.replace("/", "%2F"); }

    public static final class InfraiException extends IOException {
        public InfraiException(String message, int status) { super("Infrai envelope rejected request (HTTP " + status + "): " + message); }
    }
}
