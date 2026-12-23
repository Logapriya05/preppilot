package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;

import com.preppilot.IntegrationTest;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The single container for a free host: the app also serves the pages. */
@IntegrationTest
@ActiveProfiles({"prod", "free"})
class PagesIntegrationTest {
    @TempDir static Path pages;
    @LocalServerPort int port;

    @DynamicPropertySource
    static void folder(DynamicPropertyRegistry registry) throws IOException {
        Files.writeString(pages.resolve("index.html"), "<title>PrepPilot</title>");
        Files.createDirectory(pages.resolve("assets"));
        Files.writeString(pages.resolve("assets/app-1.js"), "let app;");
        registry.add("preppilot.pages", pages::toString);
    }

    @Test
    void everyPageAddressGivesTheClientWithSafeHeadersAndNoSession() throws Exception {
        for (String path : new String[] {"/", "/home", "/plan/versions/1"}) {
            HttpResponse<String> page = get(path);
            assertThat(page.statusCode()).as(path).isEqualTo(200);
            assertThat(page.body()).contains("PrepPilot");
            assertThat(page.headers().firstValue("Content-Security-Policy").orElse("")).contains("default-src 'self'");
            assertThat(page.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
            assertThat(page.headers().firstValue("Cache-Control")).contains("no-cache");
            assertThat(page.headers().firstValue("Set-Cookie")).isEmpty();
        }
    }

    @Test
    void assetsAreCachedForAYearAndMissingOnesAreNotThePage() throws Exception {
        assertThat(get("/assets/app-1.js").headers().firstValue("Cache-Control").orElse("")).contains("max-age=31536000");
        assertThat(get("/assets/old.js").statusCode()).isEqualTo(404);
    }

    @Test
    void theApiAndMetricsStayClosed() throws Exception {
        assertThat(get("/api/v1/me").statusCode()).isEqualTo(401);
        assertThat(get("/actuator/metrics").statusCode()).isEqualTo(401);
        assertThat(get("/actuator/health/liveness").statusCode()).isEqualTo(200);
        assertThat(get("/actuator/info").body()).isEqualTo("{\"version\":\"local\"}");
        assertThat(get("/assets/..%2f..%2fetc/passwd").body()).doesNotContain("root:");
    }

    @Test
    void theVisitorsAddressComesFromTheHostAndNotFromTheVisitor() throws Exception {
        for (int i = 0; i < 25; i++) {
            tryReset("203.0.113.9", "198.51.100." + i);
        }
        assertThat(tryReset("203.0.113.9", "198.51.100.99")).isEqualTo(429);
        assertThat(tryReset("203.0.113.10", "198.51.100.99")).isNotEqualTo(429);
    }

    /** Resets have a limit for each address. The token is made up, so nothing is reset. */
    private int tryReset(String fromHost, String fromVisitor) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/password/reset"))
                    .header("CF-Connecting-IP", fromHost).header("X-Forwarded-For", fromVisitor)
                    .header("Content-Type", "application/json")
                    .header("Cookie", "XSRF-TOKEN=a").header("X-XSRF-TOKEN", "a")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"token\":\"made-up\",\"password\":\"correct-horse-9\"}")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode();
        }
    }

    private HttpResponse<String> get(String path) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }
}
