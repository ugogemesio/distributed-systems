package com.smartspace.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ChaosResponse", description = "Resposta de uma simulação de cenário de caos")
public record ChaosResponse(
        @Schema(description = "Nome do cenário simulado", example = "ERROR")
        String scenario,
        @Schema(description = "Status da simulação", example = "COMPLETED", allowableValues = {"COMPLETED", "FAILED"})
        String status,
        @Schema(description = "Mensagem descritiva da simulação", example = "Erro simulado com sucesso")
        String message,
        @Schema(description = "Duração da simulação em milissegundos", example = "5000")
        long durationMillis,
        @Schema(description = "ID de correlação para rastrear a requisição", example = "123e4567-e89b-12d3-a456-426614174000")
        String correlationId,
        @Schema(description = "Detalhes adicionais específicos do cenário", example = "{}")
        Object details
) {
}
