package com.smartspace.notification.service.impl;

import com.smartspace.notification.client.PushClient;
import com.smartspace.notification.dto.CheckinEventMessage;
import com.smartspace.notification.service.PushNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class PushNotificationServiceImpl implements PushNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(PushNotificationServiceImpl.class);
    private final PushClient pushClient;

    public PushNotificationServiceImpl(PushClient pushClient) {
        this.pushClient = pushClient;
    }

    @Override
    public Mono<Void> sendNotification(CheckinEventMessage event) {
        logger.info("Preparando notificação push para traceId={}", event.getTraceId());
        return pushClient.sendPush(event)
                .doOnSuccess(ignore -> logger.info("Push simulado enviado para evento {}", event.getEventType()))
                .doOnError(error -> logger.error("Falha no push notification: {}", error.getMessage(), error));
    }
}
