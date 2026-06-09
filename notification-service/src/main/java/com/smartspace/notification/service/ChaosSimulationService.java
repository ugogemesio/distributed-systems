package com.smartspace.notification.service;

import com.smartspace.notification.dto.ChaosResponse;
import reactor.core.publisher.Mono;

public interface ChaosSimulationService {

    Mono<ChaosResponse> simulateError(String correlationId);

    Mono<ChaosResponse> simulateLatency(String correlationId);

    Mono<ChaosResponse> simulateCpu(String correlationId);

    Mono<ChaosResponse> simulateKafka(String correlationId);

    Mono<ChaosResponse> simulateMassiveLogs(String correlationId);

    Mono<ChaosResponse> simulateTimeout(String correlationId);
}
