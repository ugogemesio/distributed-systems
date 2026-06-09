package com.smartspace.notification.chaos;

import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;
import java.util.Arrays;

/**
 * Base class shared by all chaos scenario integration tests.
 *
 * Tests target the running containers directly — they are NOT @SpringBootTest.
 * Run only when the full docker-compose stack is up.
 *
 * Tag: "chaos-lab" — run with: ./gradlew test -Dtag=chaos-lab
 */
public abstract class ChaosTestBase {

    protected static final String NOTIFICATION_URL = "http://localhost:8085";
    protected static final String CHECKIN_URL      = "http://localhost:8082";

    // 15s covers the worst-case latency (10s) and timeout (7s) scenarios
    protected final WebTestClient notificationClient = WebTestClient
            .bindToServer()
            .baseUrl(NOTIFICATION_URL)
            .responseTimeout(Duration.ofSeconds(15))
            .build();

    protected final WebTestClient checkinClient = WebTestClient
            .bindToServer()
            .baseUrl(CHECKIN_URL)
            .responseTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * Returns the full Prometheus text exposition from the notification-service.
     * Reflects the real-time MeterRegistry state (not the Prometheus scrape interval).
     */
    protected String fetchPrometheusOutput() {
        return notificationClient.get()
                .uri("/actuator/prometheus")
                .accept(MediaType.TEXT_PLAIN)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();
    }

    /**
     * Sums all values for {@code metricName} across all label combinations.
     * Safe to use for counters and gauges. For timers, prefer _count/_sum/_max variants.
     */
    protected double getMetricValue(String metricName) {
        return extractMetricValue(fetchPrometheusOutput(), metricName);
    }

    protected double extractMetricValue(String prometheusText, String metricName) {
        if (prometheusText == null) return 0.0;
        return Arrays.stream(prometheusText.split("\n"))
                .filter(line -> !line.startsWith("#"))
                .filter(line -> line.startsWith(metricName + "{") || line.startsWith(metricName + " "))
                .mapToDouble(line -> {
                    String token = line.substring(line.lastIndexOf(' ') + 1).trim();
                    try {
                        return Double.parseDouble(token);
                    } catch (NumberFormatException e) {
                        return 0.0;
                    }
                })
                .sum();
    }

    protected String createCheckinJson(String userId, String location) {
        return String.format("{\"userId\":\"%s\",\"location\":\"%s\"}", userId, location);
    }
}
