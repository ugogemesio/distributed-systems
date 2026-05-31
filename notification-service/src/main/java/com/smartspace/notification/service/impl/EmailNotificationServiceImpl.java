package com.smartspace.notification.service.impl;

import com.smartspace.notification.client.EmailClient;
import com.smartspace.notification.dto.CheckinEventMessage;
import com.smartspace.notification.service.EmailNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class EmailNotificationServiceImpl implements EmailNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);
    private final EmailClient emailClient;

    public EmailNotificationServiceImpl(EmailClient emailClient) {
        this.emailClient = emailClient;
    }

    @Override
    public Mono<Void> sendNotification(CheckinEventMessage event) {
        logger.info("Preparando notificação por e-mail para traceId={}", event.getTraceId());
        return emailClient.sendEmail(event)
                .doOnSuccess(ignore -> logger.info("E-mail simulado enviado para evento {}", event.getEventType()))
                .doOnError(error -> logger.error("Falha ao enviar e-mail: {}", error.getMessage(), error));
    }
}
