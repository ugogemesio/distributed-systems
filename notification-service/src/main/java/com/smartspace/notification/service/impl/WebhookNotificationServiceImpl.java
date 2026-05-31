package com.smartspace.notification.service.impl;

import com.smartspace.notification.client.WebhookClient;
import com.smartspace.notification.dto.CheckinEventMessage;
import com.smartspace.notification.service.WebhookNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class WebhookNotificationServiceImpl implements WebhookNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(WebhookNotificationServiceImpl.class);
    private final WebhookClient webhookClient;

    public WebhookNotificationServiceImpl(WebhookClient webhookClient) {
        this.webhookClient = webhookClient;
    }

    @Override
    public Mono<Void> sendNotification(CheckinEventMessage event) {
        logger.info("Preparando notificação via webhook para traceId={}", event.getTraceId());
        return webhookClient.postEvent(event)
                .doOnSuccess(ignore -> logger.info("Webhook simulado enviado para evento {}", event.getEventType()))
                .doOnError(error -> logger.error("Falha ao enviar webhook: {}", error.getMessage(), error));
    }
}
