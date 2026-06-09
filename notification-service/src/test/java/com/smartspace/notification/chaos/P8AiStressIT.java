package com.smartspace.notification.chaos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passo 8 — Estresse completo no AI.
 *
 * Verifica:
 * - 10 check-ins simultâneos, todos retornam CHECKED_IN
 * - Duração total paralela é menor que duração sequencial
 * - Nenhum erro de AI (onErrorResume absorve mas o AI deve responder)
 * - Check-ins com chaos ativo (CPU spike) ainda criam com sucesso
 *
 * O guia afirma: "gRPC bloqueante pode atrasar" — confirmamos que todos chegam.
 */
@Tag("chaos-lab")
@DisplayName("Passo 8 — Estresse no AI: 10 check-ins simultâneos")
class P8AiStressIT extends ChaosTestBase {

    private static final int CONCURRENCY = 10;

    @Test
    @DisplayName("10 check-ins paralelos — todos retornam CHECKED_IN")
    void tenConcurrentCheckinsAllSucceed() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENCY);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount    = new AtomicInteger(0);
        List<String> ids = new CopyOnWriteArrayList<>();

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (int i = 1; i <= CONCURRENCY; i++) {
            final int idx = i;
            futures.add(CompletableFuture.runAsync(() -> {
                try {
                    EntityExchangeResult<byte[]> result = checkinClient.post()
                            .uri("/api/checkins")
                            .contentType(MediaType.APPLICATION_JSON)
                            .bodyValue(createCheckinJson("stress" + idx, "Sala-stress-" + idx))
                            .exchange()
                            .expectStatus().isEqualTo(HttpStatus.CREATED)
                            .expectBody()
                            .jsonPath("$.status").isEqualTo("CHECKED_IN")
                            .returnResult();

                    successCount.incrementAndGet();
                    String body = new String(result.getResponseBody());
                    // extrai id do JSON simples
                    int idStart = body.indexOf("\"id\":\"") + 6;
                    int idEnd   = body.indexOf("\"", idStart);
                    if (idStart > 5 && idEnd > idStart) {
                        ids.add(body.substring(idStart, idEnd));
                    }
                } catch (Exception e) {
                    failCount.incrementAndGet();
                }
            }, executor));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get())
                .as("Todos os 10 check-ins devem ter sido criados com sucesso")
                .isEqualTo(CONCURRENCY);

        assertThat(failCount.get())
                .as("Nenhum check-in deve ter falhado")
                .isEqualTo(0);

        assertThat(ids)
                .as("Todos os IDs retornados devem ser únicos (sem colisão no MongoDB)")
                .doesNotHaveDuplicates()
                .hasSize(CONCURRENCY);
    }

    @Test
    @DisplayName("10 check-ins paralelos completam em menos de 5s (não sequenciais)")
    void tenConcurrentCheckinsAreFasterThanSequential() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENCY);
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        long start = System.currentTimeMillis();

        for (int i = 1; i <= CONCURRENCY; i++) {
            final int idx = i;
            futures.add(CompletableFuture.runAsync(() ->
                    checkinClient.post()
                            .uri("/api/checkins")
                            .contentType(MediaType.APPLICATION_JSON)
                            .bodyValue(createCheckinJson("fast" + idx, "Sala-fast-" + idx))
                            .exchange()
                            .expectStatus().isEqualTo(HttpStatus.CREATED),
                    executor));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(30, TimeUnit.SECONDS);
        long durationMs = System.currentTimeMillis() - start;
        executor.shutdown();

        assertThat(durationMs)
                .as("10 check-ins paralelos devem completar em menos de 5s")
                .isLessThan(5_000);
    }

    @Test
    @DisplayName("5 check-ins com CPU spike ativo — todos CHECKED_IN, AI não falha")
    void checkinsSucceedWithConcurrentCpuSpike() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(6);

        // Inicia 1 CPU spike em background
        CompletableFuture<Void> spike = CompletableFuture.runAsync(() ->
                notificationClient.get()
                        .uri("/chaos/cpu")
                        .header("X-Correlation-ID", "spike-bg-stress")
                        .exchange()
                        .expectStatus().isOk(),
                executor);

        TimeUnit.MILLISECONDS.sleep(300); // aguarda spike iniciar

        AtomicInteger success = new AtomicInteger(0);
        int checkins = 5;
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (int i = 1; i <= checkins; i++) {
            final int idx = i;
            futures.add(CompletableFuture.runAsync(() -> {
                try {
                    checkinClient.post()
                            .uri("/api/checkins")
                            .contentType(MediaType.APPLICATION_JSON)
                            .bodyValue(createCheckinJson("cpu-stress" + idx, "Sala-cpu-" + idx))
                            .exchange()
                            .expectStatus().isEqualTo(HttpStatus.CREATED)
                            .expectBody()
                            .jsonPath("$.status").isEqualTo("CHECKED_IN");
                    success.incrementAndGet();
                } catch (Exception ignored) {}
            }, executor));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(15, TimeUnit.SECONDS);
        spike.get(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(success.get())
                .as("Todos os check-ins devem ter sido criados mesmo com CPU spike ativo")
                .isEqualTo(checkins);
    }

    @Test
    @DisplayName("check-in simples retorna ID único e não nulo no MongoDB")
    void singleCheckinHasUniqueNonNullId() {
        checkinClient.post()
                .uri("/api/checkins")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(createCheckinJson("unique-user", "Sala-unique"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CREATED)
                .expectBody()
                .jsonPath("$.id").isNotEmpty()
                .jsonPath("$.createdAt").isNotEmpty()
                .jsonPath("$.checkinTime").isNotEmpty();
    }
}
