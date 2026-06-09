package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 3 — Cenário: Latência.
 *
 * Injeta um delay aleatório de 3–10s e verifica:
 * - HTTP 200 com corpo ChaosResponse correto
 * - Duração medida dentro do intervalo configurado
 * - Métrica chaos_latency_duration_seconds_count incrementada
 * - AI (checkin-service) permanece funcional durante a latência (caminho independente)
 *
 * Config em application.yaml: chaos.latency.min-seconds=3, max-seconds=10
 */
@Tag("chaos-lab")
@DisplayName("Passo 3 — Cenário: Latência")
class P3LatencyIT extends ChaosTestBase {

    private static final int MIN_DELAY_MS  = 3_000;
    private static final int MAX_DELAY_MS  = 10_500; // 10s + 500ms de overhead
    private static final String CORRELATION = "test-latency-p3";

    @Test
    @DisplayName("GET /chaos/latency retorna HTTP 200")
    void latencyEndpointReturnsOk() {
        notificationClient.get()
                .uri("/chaos/latency")
                .header("X-Correlation-ID", CORRELATION)
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("Duração do delay está entre 3s e 10s (+ tolerância)")
    void latencyDurationIsWithinConfiguredRange() {
        Instant start = Instant.now();

        notificationClient.get()
                .uri("/chaos/latency")
                .header("X-Correlation-ID", CORRELATION + "-timing")
                .exchange()
                .expectStatus().isOk();

        long durationMs = Instant.now().toEpochMilli() - start.toEpochMilli();

        assertThat(durationMs)
                .as("Delay deve ser ≥ 3000ms (min configurado)")
                .isGreaterThanOrEqualTo(MIN_DELAY_MS);

        assertThat(durationMs)
                .as("Delay deve ser ≤ 10500ms (max configurado + tolerância)")
                .isLessThanOrEqualTo(MAX_DELAY_MS);
    }

    @Test
    @DisplayName("Resposta contém campos obrigatórios do ChaosResponse")
    void latencyResponseBodyIsCorrect() {
        notificationClient.get()
                .uri("/chaos/latency")
                .header("X-Correlation-ID", CORRELATION + "-body")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.scenario").isEqualTo("high-latency")
                .jsonPath("$.status").isEqualTo("completed")
                .jsonPath("$.message").isNotEmpty()
                .jsonPath("$.durationMillis").value((Number v) ->
                        assertThat(v.longValue())
                            .as("durationMillis no corpo deve ser ≥ 3000ms")
                            .isGreaterThanOrEqualTo(MIN_DELAY_MS))
                .jsonPath("$.correlationId").isEqualTo(CORRELATION + "-body")
                .jsonPath("$.details.requestedDelaySeconds").isNotEmpty();
    }

    @Test
    @DisplayName("Métrica chaos_latency_duration_seconds_count é incrementada")
    void latencyMetricIsIncremented() {
        double before = getMetricValue("chaos_latency_duration_seconds_count");

        notificationClient.get()
                .uri("/chaos/latency")
                .header("X-Correlation-ID", CORRELATION + "-metric")
                .exchange()
                .expectStatus().isOk();

        double after = getMetricValue("chaos_latency_duration_seconds_count");

        assertThat(after - before)
                .as("chaos_latency_duration_seconds_count deve incrementar em 1")
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("chaos_latency_duration_seconds_max reflete o delay registrado")
    void latencyMaxMetricReflectsDelay() {
        notificationClient.get()
                .uri("/chaos/latency")
                .header("X-Correlation-ID", CORRELATION + "-max")
                .exchange()
                .expectStatus().isOk();

        double maxSeconds = getMetricValue("chaos_latency_duration_seconds_max");

        assertThat(maxSeconds)
                .as("Max de latência deve ser ≥ 3s")
                .isGreaterThanOrEqualTo(3.0);

        assertThat(maxSeconds)
                .as("Max de latência deve ser ≤ 10s")
                .isLessThanOrEqualTo(10.0);
    }

    @Test
    @DisplayName("AI permanece funcional durante latência (caminho independente via gRPC)")
    void aiRemainsAvailableDuringLatency() {
        // Dispara latência em background
        Thread latencyThread = new Thread(() ->
                notificationClient.get()
                        .uri("/chaos/latency")
                        .header("X-Correlation-ID", CORRELATION + "-bg")
                        .exchange()
                        .expectStatus().isOk()
        );
        latencyThread.setDaemon(true);
        latencyThread.start();

        // Enquanto a latência está ativa, cria um check-in
        // O AI deve responder via gRPC independentemente
        checkinClient.post()
                .uri("/api/checkins")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(createCheckinJson("dave-latency", "Sala-latency"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CREATED)
                .expectBody()
                .jsonPath("$.status").isEqualTo("CHECKED_IN");

        latencyThread.interrupt();
    }
}
