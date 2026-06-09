package com.smartspace.notification.controller;

import com.smartspace.notification.dto.ChaosResponse;
import com.smartspace.notification.service.ChaosSimulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping(path = "/chaos", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Chaos Engineering", description = "Endpoints para simular cenários de falha controlados (chaos engineering)")
public class ChaosController {

    private final ChaosSimulationService chaosSimulationService;

    public ChaosController(ChaosSimulationService chaosSimulationService) {
        this.chaosSimulationService = chaosSimulationService;
    }

    @GetMapping("/error")
    @Operation(summary = "Simular HTTP 500", description = "Gera uma exceção para simular um erro no serviço")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "500", description = "Erro simulado com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class)))
    })
    public Mono<ChaosResponse> error(@RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return chaosSimulationService.simulateError(resolveCorrelationId(correlationId));
    }

    @GetMapping("/latency")
    @Operation(summary = "Simular alta latência", description = "Injeta um delay aleatório entre minSeconds e maxSeconds (configuráveis)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Latência simulada com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class)))
    })
    public Mono<ChaosResponse> latency(@RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return chaosSimulationService.simulateLatency(resolveCorrelationId(correlationId));
    }

    @GetMapping("/cpu")
    @Operation(summary = "Simular spike de CPU", description = "Gera um loop de cálculo matemático intensivo durante durationSeconds")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Spike de CPU simulado com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class)))
    })
    public Mono<ChaosResponse> cpu(@RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return chaosSimulationService.simulateCpu(resolveCorrelationId(correlationId));
    }

    @GetMapping("/kafka")
    @Operation(summary = "Simular falha de entrega Kafka", description = "Simula retries de entrega de mensagens Kafka até falhar")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Falha Kafka simulada com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class)))
    })
    public Mono<ChaosResponse> kafka(@RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return chaosSimulationService.simulateKafka(resolveCorrelationId(correlationId));
    }

    @GetMapping("/logs")
    @Operation(summary = "Simular burst de logs", description = "Gera burstSize (padrão: 25) logs de erro em sequência para sobrecarregar o sistema de logs")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Burst de logs simulado com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class)))
    })
    public Mono<ChaosResponse> logs(@RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return chaosSimulationService.simulateMassiveLogs(resolveCorrelationId(correlationId));
    }

    @GetMapping("/timeout")
    @Operation(summary = "Simular timeout", description = "Simula um sleep acima do thresholdMillis (padrão: 5000ms) e lança ChaosTimeoutException")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "504", description = "Timeout simulado (Gateway Timeout)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class))),
            @ApiResponse(responseCode = "200", description = "Timeout recuperado com sucesso",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ChaosResponse.class)))
    })
    public Mono<ChaosResponse> timeout(@RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return chaosSimulationService.simulateTimeout(resolveCorrelationId(correlationId));
    }

    private String resolveCorrelationId(String headerValue) {
        return headerValue == null || headerValue.isBlank() ? UUID.randomUUID().toString() : headerValue;
    }
}
