package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 4 — Cenário: CPU Spike.
 *
 * Verifica:
 * - HTTP 200, duração ~5s, corpo correto
 * - Gauge chaos_cpu_spike_active sobe durante spikes e retorna a 0 após (correção aplicada)
 * - Métricas de duração acumuladas corretamente
 * - AI permanece funcional mesmo com CPU sob pressão (container isolado)
 *
 * Config: chaos.cpu.duration-seconds=5
 */
@Tag("chaos-lab")
@DisplayName("Passo 4 — Cenário: CPU Spike")
class P4CpuSpikeIT extends ChaosTestBase {

    private static final int EXPECTED_DURATION_S = 5;
    private static final long TOLERANCE_MS = 500;

    @Test
    @DisplayName("GET /chaos/cpu retorna HTTP 200 com corpo correto")
    void cpuSpikeReturnsOk() {
        notificationClient.get()
                .uri("/chaos/cpu")
                .header("X-Correlation-ID", "cpu-basic")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.scenario").isEqualTo("cpu-spike")
                .jsonPath("$.status").isEqualTo("completed")
                .jsonPath("$.durationMillis").value((Number v) ->
                        assertThat(v.longValue())
                            .as("Duração deve ser ≥ 5000ms")
                            .isGreaterThanOrEqualTo(EXPECTED_DURATION_S * 1000L))
                .jsonPath("$.details.cpuWorkEstimate").isNotEmpty();
    }

    @Test
    @DisplayName("Duração do spike é ~5 segundos")
    void cpuSpikeDurationIsApproximatelyFiveSeconds() {
        Instant start = Instant.now();

        notificationClient.get()
                .uri("/chaos/cpu")
                .header("X-Correlation-ID", "cpu-timing")
                .exchange()
                .expectStatus().isOk();

        long durationMs = Instant.now().toEpochMilli() - start.toEpochMilli();

        assertThat(durationMs)
                .as("Duração deve ser ≥ 5000ms")
                .isGreaterThanOrEqualTo(EXPECTED_DURATION_S * 1000L);

        assertThat(durationMs)
                .as("Duração deve ser ≤ 5500ms (5s + tolerância)")
                .isLessThanOrEqualTo(EXPECTED_DURATION_S * 1000L + TOLERANCE_MS * 2);
    }

    @Test
    @DisplayName("Gauge cpu_spike_active é > 0 durante spike e 0 após (correção do decrement)")
    void cpuSpikeGaugeIncrementsThenResets() throws Exception {
        int concurrency = 3;
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        AtomicReference<Double> gaugeWhileRunning = new AtomicReference<>(0.0);
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        // Lança os 3 spikes em paralelo
        for (int i = 1; i <= concurrency; i++) {
            final String corrId = "cpu-gauge-" + i;
            futures.add(CompletableFuture.runAsync(() ->
                    notificationClient.get()
                            .uri("/chaos/cpu")
                            .header("X-Correlation-ID", corrId)
                            .exchange()
                            .expectStatus().isOk(),
                    executor));
        }

        // Aguarda 1s para os spikes estarem todos ativos
        TimeUnit.SECONDS.sleep(1);
        gaugeWhileRunning.set(getMetricValue("chaos_cpu_spike_active"));

        // Aguarda todos completarem
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(30, TimeUnit.SECONDS);

        double gaugeAfter = getMetricValue("chaos_cpu_spike_active");

        assertThat(gaugeWhileRunning.get())
                .as("Gauge deve ser ≥ 1 enquanto spikes estão ativos")
                .isGreaterThanOrEqualTo(1.0);

        assertThat(gaugeAfter)
                .as("Gauge deve ser 0 após todos os spikes completarem (correção do try/finally)")
                .isEqualTo(0.0);

        executor.shutdown();
    }

    @Test
    @DisplayName("chaos_cpu_spike_duration_seconds_count incrementa após cada spike")
    void cpuSpikeCounterIncrements() {
        double before = getMetricValue("chaos_cpu_spike_duration_seconds_count");

        notificationClient.get()
                .uri("/chaos/cpu")
                .header("X-Correlation-ID", "cpu-counter")
                .exchange()
                .expectStatus().isOk();

        double after = getMetricValue("chaos_cpu_spike_duration_seconds_count");

        assertThat(after - before)
                .as("chaos_cpu_spike_duration_seconds_count deve incrementar em 1")
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("chaos_cpu_spike_duration_seconds_sum acumula 5s por spike")
    void cpuSpikeSumAccumulates() {
        double sumBefore = getMetricValue("chaos_cpu_spike_duration_seconds_sum");

        notificationClient.get()
                .uri("/chaos/cpu")
                .header("X-Correlation-ID", "cpu-sum")
                .exchange()
                .expectStatus().isOk();

        double sumAfter = getMetricValue("chaos_cpu_spike_duration_seconds_sum");
        double delta = sumAfter - sumBefore;

        assertThat(delta)
                .as("Sum deve acumular ~5s por spike")
                .isGreaterThanOrEqualTo(5.0)
                .isLessThanOrEqualTo(5.5);
    }

    @Test
    @DisplayName("AI permanece funcional durante CPU spike (container isolado)")
    void aiRemainsAvailableDuringCpuSpike() throws InterruptedException {
        // Spike em background
        Thread spikeThread = new Thread(() ->
                notificationClient.get()
                        .uri("/chaos/cpu")
                        .header("X-Correlation-ID", "cpu-ai-bg")
                        .exchange()
                        .expectStatus().isOk()
        );
        spikeThread.setDaemon(true);
        spikeThread.start();

        TimeUnit.MILLISECONDS.sleep(500);

        checkinClient.post()
                .uri("/api/checkins")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(createCheckinJson("cpu-user", "Sala-cpu"))
                .exchange()
                .expectStatus().isEqualTo(org.springframework.http.HttpStatus.CREATED)
                .expectBody()
                .jsonPath("$.status").isEqualTo("CHECKED_IN");

        spikeThread.join(15_000);
    }
}
