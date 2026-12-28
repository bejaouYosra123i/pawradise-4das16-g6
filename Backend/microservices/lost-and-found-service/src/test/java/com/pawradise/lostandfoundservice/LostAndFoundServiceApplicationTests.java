package com.pawradise.lostandfoundservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=0")
class LostAndFoundServiceApplicationTests {

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> get(int port, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void contextLoads() {
    }

    @Test
    void metricsAreAvailableOnlyOnManagementPort(@Value("${local.server.port}") int api,
            @Value("${local.management.port}") int management) throws Exception {
        assertThat(management).isNotEqualTo(api);
        assertThat(get(api, "/actuator/prometheus").statusCode()).isEqualTo(401);
        assertThat(get(api, "/actuator/health").body()).isEqualTo("{\"status\":\"UP\"}");
        var scrape = get(management, "/actuator/prometheus");
        assertThat(scrape.statusCode()).isEqualTo(200);
        assertThat(scrape.body()).contains("http_server_requests_seconds_count",
                "http_server_requests_seconds_sum", "jvm_memory_used_bytes", "process_cpu_usage");
    }
}
