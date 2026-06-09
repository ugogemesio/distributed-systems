package com.smartspace.notification.exception;

import com.smartspace.notification.exception.ChaosTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotificationProcessingException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleNotificationProcessingException(NotificationProcessingException ex) {
        logger.error("Falha de processamento de notificação: {}", ex.getMessage(), ex);
        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "error", "NotificationProcessingException",
                        "message", ex.getMessage())));
    }

    @ExceptionHandler(ChaosTimeoutException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleChaosTimeoutException(ChaosTimeoutException ex) {
        logger.error("Timeout simulation detected: {}", ex.getMessage(), ex);
        return Mono.just(ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "error", "ChaosTimeoutException",
                        "message", ex.getMessage())));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleGenericException(Exception ex) {
        logger.error("Erro inesperado no serviço: {}", ex.getMessage(), ex);
        return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "error", "InternalServerError",
                        "message", ex.getMessage())));
    }
}
