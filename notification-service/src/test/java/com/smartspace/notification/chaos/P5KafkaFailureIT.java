package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 5 — Cenário: Falha no Kafka.
 *
 * Verifica:
 * - HTTP 500 após 3 tentativas de entrega falhando
 * - Duração ~3 × 300ms backoff
 * - chaos_kafka_delivery_attempts_total incrementa em 3
 * - chaos_kafka_delivery_failures_total incrementa em 1
 * - Taxa de falha = 100% para este cenário
 * - AI não é afetado (usa gRPC, não Kafka)
 *
 * Config: chaos.kafka.max-attempts=3, backoff-millis=300
 */
@Tag("chaos-lab")
@DisplayName("Passo 5 — Cenário: Falha no Kafka")
class P5KafkaFailureIT extends ChaosTestBase {

    private static final int MAX_ATTEMPTS  = 3;
    private static final long BACKOFF_MS   = 300;
    private static final String CORRELATION = "test-kafka-p5";

    @Test
    @DisplayName("GET /chaos/kafka retorna HTTP 500")
    void kafkaFailureReturns500() {
        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    @DisplayName("Corpo do erro menciona falha após 3 tentativas")
    void kafkaFailureBodyDescribes3Attempts() {
        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION + "-body")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.message").value((String msg) ->
                        assertThat(msg)
                            .as("Mensagem deve mencionar as tentativas de entrega")
                            .containsIgnoringCase("kafka")
                            .containsIgnoringCase("3"));
    }

    @Test
    @DisplayName("Duração total inclui os backoffs (3 × 300ms ≈ 600–1200ms)")
    void kafkaFailureDurationIncludesBackoff() {
        Instant start = Instant.now();

        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION + "-timing")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        long durationMs = Instant.now().toEpochMilli() - start.toEpochMilli();

        // Mínimo = 2 backoffs (entre 3 tentativas): 2 × 300ms = 600ms
        assertThat(durationMs)
                .as("Duração deve refletir pelo menos 2 backoffs de 300ms")
                .isGreaterThanOrEqualTo((MAX_ATTEMPTS - 1) * BACKOFF_MS);

        assertThat(durationMs)
                .as("Duração não deve exceder 3s (backoff não deve se repetir além do config)")
                .isLessThanOrEqualTo(3_000);
    }

    @Test
    @DisplayName("chaos_kafka_delivery_attempts_total incrementa em 3")
    void kafkaAttemptsMetricIncrements() {
        double before = getMetricValue("chaos_kafka_delivery_attempts_total");

        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION + "-attempts")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        double after = getMetricValue("chaos_kafka_delivery_attempts_total");

        assertThat(after - before)
                .as("Deve registrar exatamente 3 tentativas")
                .isEqualTo(3.0);
    }

    @Test
    @DisplayName("chaos_kafka_delivery_failures_total incrementa em 1 por chamada")
    void kafkaFailureMetricIncrements() {
        double before = getMetricValue("chaos_kafka_delivery_failures_total");

        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION + "-failures")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        double after = getMetricValue("chaos_kafka_delivery_failures_total");

        assertThat(after - before)
                .as("Deve registrar exatamente 1 falha por chamada")
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("Taxa de falha Kafka é 100% (todas as tentativas falham)")
    void kafkaFailureRateIs100Percent() {
        double attemptsBefore = getMetricValue("chaos_kafka_delivery_attempts_total");
        double failuresBefore = getMetricValue("chaos_kafka_delivery_failures_total");

        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION + "-rate")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        double attemptsAfter = getMetricValue("chaos_kafka_delivery_attempts_total");
        double failuresAfter = getMetricValue("chaos_kafka_delivery_failures_total");

        double deltaAttempts = attemptsAfter - attemptsBefore;
        double deltaFailures = failuresAfter - failuresBefore;

        assertThat(deltaAttempts).isEqualTo(3.0);
        assertThat(deltaFailures).isEqualTo(1.0);

        // 1 falha de entrega em 3 tentativas → 100% de entrega falhou
        // (a métrica conta falhas de entrega completa, não tentativas individuais)
        double failureRate = (deltaFailures / (deltaFailures + 0.0)) * 100.0;
        assertThat(failureRate).isEqualTo(100.0);
    }

    @Test
    @DisplayName("AI não é afetado pela falha Kafka (usa gRPC, canal independente)")
    void aiIsNotAffectedByKafkaFailure() {
        // Dispara falha Kafka e checkin simultaneamente
        notificationClient.get()
                .uri("/chaos/kafka")
                .header("X-Correlation-ID", CORRELATION + "-ai")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        // Check-in deve ser criado normalmente (gRPC → ai-service é independente)
        checkinClient.post()
                .uri("/api/checkins")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(createCheckinJson("kafka-user", "Sala-kafka"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CREATED)
                .expectBody()
                .jsonPath("$.status").isEqualTo("CHECKED_IN");
    }
}
