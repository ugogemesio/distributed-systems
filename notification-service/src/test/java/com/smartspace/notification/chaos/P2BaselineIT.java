package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 2 — Baseline: estado normal do sistema.
 *
 * Verifica que check-ins são criados corretamente, que o notification-service
 * está saudável e que nenhum contador de chaos está elevado antes dos cenários.
 */
@Tag("chaos-lab")
@DisplayName("Passo 2 — Baseline")
class P2BaselineIT extends ChaosTestBase {

    @Test
    @DisplayName("notification-service responde UP no health check")
    void notificationServiceIsHealthy() {
        notificationClient.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    @DisplayName("checkin-service responde UP no health check (porta 8083)")
    void checkinServiceIsHealthy() {
        WebTestClient mgmt = WebTestClient
                .bindToServer()
                .baseUrl("http://localhost:8083")
                .build();

        mgmt.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP")
                .jsonPath("$.components.mongo.status").isEqualTo("UP");
    }

    @Test
    @DisplayName("POST /api/checkins cria check-in com status CHECKED_IN")
    void checkinCreatedWithCorrectStatus() {
        checkinClient.post()
                .uri("/api/checkins")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(createCheckinJson("alice", "Sala-101"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CREATED)
                .expectBody()
                .jsonPath("$.id").isNotEmpty()
                .jsonPath("$.userId").isEqualTo("alice")
                .jsonPath("$.location").isEqualTo("Sala-101")
                .jsonPath("$.status").isEqualTo("CHECKED_IN")
                .jsonPath("$.checkinTime").isNotEmpty();
    }

    @ParameterizedTest(name = "check-in userId={0} location={1}")
    @CsvSource({
        "alice,  Sala-101",
        "bob,    Lab-A",
        "carol,  Auditório"
    })
    @DisplayName("Múltiplos check-ins para usuários distintos são aceitos")
    void multipleCheckinsSucceed(String userId, String location) {
        checkinClient.post()
                .uri("/api/checkins")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(createCheckinJson(userId.strip(), location.strip()))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CREATED)
                .expectBody()
                .jsonPath("$.status").isEqualTo("CHECKED_IN")
                .jsonPath("$.userId").isEqualTo(userId.strip());
    }

    @Test
    @DisplayName("Endpoint /actuator/prometheus está acessível no notification-service")
    void prometheusEndpointAccessible() {
        String output = fetchPrometheusOutput();
        assertThat(output)
                .isNotBlank()
                .contains("# HELP")
                .contains("# TYPE");
    }

    @Test
    @DisplayName("Contadores de chaos começam em zero (sem interações prévias na sessão)")
    void chaosCountersStartAtZero() {
        // Verifica que o endpoint de prometheus está expondo as métricas corretas.
        // Os valores absolutos podem não ser zero se outros testes rodaram antes,
        // mas a métrica DEVE estar presente no registry.
        String output = fetchPrometheusOutput();

        assertThat(output)
                .as("Deve expor o gauge de CPU spikes ativos")
                .contains("chaos_cpu_spike_active");

        // Gauge de CPU deve ser 0 quando não há spikes em andamento
        double activeSpikes = extractMetricValue(output, "chaos_cpu_spike_active");
        assertThat(activeSpikes)
                .as("Nenhum spike de CPU deve estar ativo no baseline")
                .isEqualTo(0.0);
    }
}
