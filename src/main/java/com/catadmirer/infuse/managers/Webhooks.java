package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fire-and-forget Discord webhook sender; never blocks the server thread. */
public final class Webhooks {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "infuse-webhook");
        thread.setDaemon(true);
        return thread;
    });

    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    private Webhooks() {
    }

    public static void send(String url, String content) {
        EXECUTOR.submit(() -> {
            try {
                String payload = "{\"content\":\"" + escape(content) + "\"}";

                HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

                HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() >= 300) {
                    Infuse.LOGGER.warn("Webhook returned status {}", response.statusCode());
                }
            } catch (Exception e) {
                Infuse.LOGGER.warn("Could not deliver webhook: {}", e.getMessage());
            }
        });
    }

    private static String escape(String input) {
        return input.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "");
    }
}
