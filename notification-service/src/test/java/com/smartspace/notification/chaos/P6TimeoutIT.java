package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 6 — Cenário: Timeout (mais crítico).
 *
 * Verifica:
 * - HTTP 504 (Gateway Timeout)
 * - Sleep de 7s > threshold de 5s
 * - chaos_timeout_total incrementa
 * - chaos_timeout_duration_seconds_max = 7s
 * - chaos_timeout_duration_seconds p50/p95 ≥ 5s (threshold violado)
 * - Resposta contém "ChaosTimeoutException"
 *
 * Config: chaos.timeout.duration-seconds=7, threshold-millis=5000
 */
@Tag("chaos-lab")
@DisplayName("Passo 6 — Cenário: Timeout")
class P6TimeoutIT extends ChaosTestBase {

    private static final int DURATION_S      = 7;
    private static final int THRESHOLD_MS    = 5_000;
    private static final String CORRELATION   = "test-timeout-p6";

    @Test
    @DisplayName("GET /chaos/timeout retorna HTTP 504 (Gateway Timeout)")
    void timeoutReturns504() {
        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
    }

    @Test
    @DisplayName("Duração da resposta é ≥ 7s (sleep configurado)")
    void timeoutDurationExceedsThreshold() {
        Instant start = Instant.now();

        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION + "-timing")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT);

        long durationMs = Instant.now().toEpochMilli() - start.toEpochMilli();

        assertThat(durationMs)
                .as("Duração deve ser ≥ 7000ms (sleep configurado)")
                .isGreaterThanOrEqualTo(DURATION_S * 1000L);

        assertThat(durationMs)
                .as("Duração não deve exceder 8s (apenas sleep, sem lógica adicional)")
                .isLessThanOrEqualTo(8_000L);

        assertThat(durationMs)
                .as("Threshold de 5s deve ser violado")
                .isGreaterThan(THRESHOLD_MS);
    }

    @Test
    @DisplayName("Corpo da resposta indica ChaosTimeoutException")
    void timeoutBodyContainsException() {
        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION + "-body")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT)
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.error").value((String err) ->
                        assertThat(err)
                            .as("Erro deve referenciar ChaosTimeoutException")
                            .containsIgnoringCase("timeout"))
                .jsonPath("$.message").value((String msg) ->
                        assertThat(msg)
                            .as("Mensagem deve indicar os milissegundos do sleep")
                            .contains("7000"));
    }

    @Test
    @DisplayName("chaos_timeout_total incrementa em 1 por chamada")
    void timeoutCounterIncrements() {
        double before = getMetricValue("chaos_timeout_total");

        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION + "-counter")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT);

        double after = getMetricValue("chaos_timeout_total");

        assertThat(after - before)
                .as("chaos_timeout_total deve incrementar em 1")
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("chaos_timeout_duration_seconds_max reflete sleep de 7s")
    void timeoutDurationMaxIs7Seconds() {
        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION + "-max")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT);

        double maxSeconds = getMetricValue("chaos_timeout_duration_seconds_max");

        assertThat(maxSeconds)
                .as("Max deve ser ≥ 7s")
                .isGreaterThanOrEqualTo(7.0);
    }

    @Test
    @DisplayName("chaos_timeout_duration_seconds_count incrementa em 1")
    void timeoutDurationCountIncrements() {
        double before = getMetricValue("chaos_timeout_duration_seconds_count");

        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION + "-count")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT);

        double after = getMetricValue("chaos_timeout_duration_seconds_count");

        assertThat(after - before)
                .as("chaos_timeout_duration_seconds_count deve incrementar em 1")
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("chaos_timeout_duration_seconds_sum acumula ~7s por chamada")
    void timeoutDurationSumAccumulates() {
        double before = getMetricValue("chaos_timeout_duration_seconds_sum");

        notificationClient.get()
                .uri("/chaos/timeout")
                .header("X-Correlation-ID", CORRELATION + "-sum")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.GATEWAY_TIMEOUT);

        double after = getMetricValue("chaos_timeout_duration_seconds_sum");
        double delta = after - before;

        assertThat(delta)
                .as("Sum deve acumular ≥ 7s (threshold violado)")
                .isGreaterThanOrEqualTo(7.0)
                .isLessThanOrEqualTo(8.0);
    }
}
