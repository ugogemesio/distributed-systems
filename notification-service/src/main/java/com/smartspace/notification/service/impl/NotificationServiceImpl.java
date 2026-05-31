package com.smartspace.notification.service.impl;

import com.smartspace.notification.dto.CheckinEventMessage;
import com.smartspace.notification.service.EmailNotificationService;
import com.smartspace.notification.service.NotificationService;
import com.smartspace.notification.service.PushNotificationService;
import com.smartspace.notification.service.WebhookNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class NotificationServiceImpl implements NotificationService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final EmailNotificationService emailNotificationService;
    private final WebhookNotificationService webhookNotificationService;
    private final PushNotificationService pushNotificationService;

    public NotificationServiceImpl(EmailNotificationService emailNotificationService,
                                   WebhookNotificationService webhookNotificationService,
                                   PushNotificationService pushNotificationService) {
        this.emailNotificationService = emailNotificationService;
        this.webhookNotificationService = webhookNotificationService;
        this.pushNotificationService = pushNotificationService;
    }

    @Override
    public Mono<Void> handleEvent(CheckinEventMessage event) {
        logger.debug("Iniciando processamento de notificação para evento {}", event.getEventType());

        return Flux.merge(
                        emailNotificationService.sendNotification(event),
                        webhookNotificationService.sendNotification(event),
                        pushNotificationService.sendNotification(event))
                .doOnError(error -> logger.error("Falha em pelo menos um canal de notificação", error))
                .then();
    }
}
