package com.example.property;

import java.util.UUID;

public final class PropertyExample {
    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("INFRAI_API_KEY");
        String email = required("TENANT_EMAIL");
        String password = required("TENANT_PASSWORD");
        InfraiAccountClient client = new InfraiAccountClient(apiKey);
        String suffix = UUID.randomUUID().toString();
        String keyId = null;
        String userId = null;
        try {
            String keyResult = client.createKey("tenant-42-temporary", "property.tenant", "tenant-key-" + suffix);
            keyId = idFrom(keyResult, "key_id", "id");
            System.out.println(keyResult + " Store the returned plaintext key now; it is shown once.");
            String userResult = client.createUser(email, password, "Tenant 42", "tenant-user-" + suffix);
            userId = idFrom(userResult, "user_id", "id");
            System.out.println(userResult);
        } finally {
            if (userId != null) client.deleteUser(userId);
            if (keyId != null) client.revokeKey(keyId);
        }
        System.out.println("Tenant offboarding completed.");
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
        return value;
    }

    private static String idFrom(String json, String... names) {
        for (String name : names) {
            String marker = "\"" + name + "\"";
            int start = json.indexOf(marker);
            if (start >= 0) {
                int quote = json.indexOf('"', json.indexOf(':', start) + 1);
                int end = quote < 0 ? -1 : json.indexOf('"', quote + 1);
                if (end > quote) return json.substring(quote + 1, end);
            }
        }
        throw new IllegalStateException("create response did not contain a resource id");
    }
}
