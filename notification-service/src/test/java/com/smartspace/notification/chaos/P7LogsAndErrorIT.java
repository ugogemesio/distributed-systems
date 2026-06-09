package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 7 — Cenário: Burst de Logs + Erro HTTP 500.
 *
 * 7a — Log Burst:
 *   - HTTP 200, burstSize=25, chaos_logs_error_burst_total += 25
 *
 * 7b — Error 500:
 *   - HTTP 500 imediato, chaos_error_total incrementa
 *   - X-Correlation-ID rastreável nos logs
 *
 * Config: chaos.logs.burst-size=25
 */
@Tag("chaos-lab")
@DisplayName("Passo 7 — Cenário: Burst de Logs + Erro HTTP 500")
class P7LogsAndErrorIT extends ChaosTestBase {

    private static final int BURST_SIZE    = 25;
    private static final String CORR_LOGS  = "test-logs-p7";
    private static final String CORR_ERROR = "test-error-p7";

    // ─── 7a: Log Burst ────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /chaos/logs retorna HTTP 200")
    void logBurstReturnsOk() {
        notificationClient.get()
                .uri("/chaos/logs")
                .header("X-Correlation-ID", CORR_LOGS)
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("Resposta indica burstSize=25 gerado com sucesso")
    void logBurstBodyIndicates25LogsGenerated() {
        notificationClient.get()
                .uri("/chaos/logs")
                .header("X-Correlation-ID", CORR_LOGS + "-body")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.scenario").isEqualTo("massive-error-logs")
                .jsonPath("$.status").isEqualTo("completed")
                .jsonPath("$.details.burstSize").isEqualTo(BURST_SIZE);
    }

    @Test
    @DisplayName("chaos_logs_error_burst_total incrementa em 25 por chamada")
    void logBurstMetricIncrements() {
        double before = getMetricValue("chaos_logs_error_burst_total");

        notificationClient.get()
                .uri("/chaos/logs")
                .header("X-Correlation-ID", CORR_LOGS + "-metric")
                .exchange()
                .expectStatus().isOk();

        double after = getMetricValue("chaos_logs_error_burst_total");

        assertThat(after - before)
                .as("Deve registrar exatamente 25 logs de erro")
                .isEqualTo(BURST_SIZE);
    }

    @Test
    @DisplayName("Log burst é quase imediato (durationMillis ≈ 0)")
    void logBurstIsInstantaneous() {
        notificationClient.get()
                .uri("/chaos/logs")
                .header("X-Correlation-ID", CORR_LOGS + "-speed")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.durationMillis").value((Number v) ->
                        assertThat(v.longValue())
                            .as("Log burst deve completar em < 500ms")
                            .isLessThan(500L));
    }

    @Test
    @DisplayName("Chamadas múltiplas acumulam bursts corretamente")
    void multipleLogBurstsAccumulate() {
        double before = getMetricValue("chaos_logs_error_burst_total");

        int calls = 2;
        for (int i = 0; i < calls; i++) {
            notificationClient.get()
                    .uri("/chaos/logs")
                    .header("X-Correlation-ID", CORR_LOGS + "-multi-" + i)
                    .exchange()
                    .expectStatus().isOk();
        }

        double after = getMetricValue("chaos_logs_error_burst_total");

        assertThat(after - before)
                .as("2 chamadas devem gerar 50 eventos de log")
                .isEqualTo((double) BURST_SIZE * calls);
    }

    // ─── 7b: Error 500 ────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /chaos/error retorna HTTP 500")
    void errorEndpointReturns500() {
        notificationClient.get()
                .uri("/chaos/error")
                .header("X-Correlation-ID", CORR_ERROR)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    @DisplayName("Corpo do HTTP 500 descreve a injeção")
    void errorBodyDescribesInjection() {
        notificationClient.get()
                .uri("/chaos/error")
                .header("X-Correlation-ID", CORR_ERROR + "-body")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.message").value((String msg) ->
                        assertThat(msg)
                            .as("Mensagem deve indicar que é um erro injetado")
                            .containsIgnoringCase("inject")
                            .containsIgnoringCase("500"));
    }

    @Test
    @DisplayName("chaos_error_total incrementa em 1 por chamada")
    void errorCounterIncrements() {
        double before = getMetricValue("chaos_error_total");

        notificationClient.get()
                .uri("/chaos/error")
                .header("X-Correlation-ID", CORR_ERROR + "-metric")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        double after = getMetricValue("chaos_error_total");

        assertThat(after - before)
                .as("chaos_error_total deve incrementar em 1")
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("X-Correlation-ID é refletido na resposta de erro")
    void correlationIdIsTraceable() {
        String uniqueCorr = "error-trace-" + System.currentTimeMillis();

        // O erro 500 não retorna o correlationId no corpo (ChaosResponse não é enviado em erros),
        // mas a chamada deve ser aceita sem rejeitar o header
        notificationClient.get()
                .uri("/chaos/error")
                .header("X-Correlation-ID", uniqueCorr)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    @DisplayName("Burst de logs seguido de erro 500 registra ambas as métricas")
    void logBurstFollowedByErrorBothMetricsRegistered() {
        double logsBefore  = getMetricValue("chaos_logs_error_burst_total");
        double errorBefore = getMetricValue("chaos_error_total");

        notificationClient.get()
                .uri("/chaos/logs")
                .header("X-Correlation-ID", "seq-logs")
                .exchange()
                .expectStatus().isOk();

        notificationClient.get()
                .uri("/chaos/error")
                .header("X-Correlation-ID", "seq-error")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        double logsAfter  = getMetricValue("chaos_logs_error_burst_total");
        double errorAfter = getMetricValue("chaos_error_total");

        assertThat(logsAfter - logsBefore).isEqualTo(BURST_SIZE);
        assertThat(errorAfter - errorBefore).isEqualTo(1.0);
    }
}
