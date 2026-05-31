package com.smartspace.notification.client;

import com.smartspace.notification.config.NotificationProperties;
import com.smartspace.notification.dto.CheckinEventMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class WebhookClient {

    private static final Logger logger = LoggerFactory.getLogger(WebhookClient.class);
    private final NotificationProperties notificationProperties;

    public WebhookClient(NotificationProperties notificationProperties) {
        this.notificationProperties = notificationProperties;
    }

    public Mono<Void> postEvent(CheckinEventMessage event) {
        logger.debug("Simulando webhook para url={} traceId={}", notificationProperties.getWebhook().getUrl(), event.getTraceId());
        return Mono.delay(Duration.ofMillis(200))
                .then(Mono.fromRunnable(() -> logger.debug("Webhook processado para evento {}", event.getEventType())));
    }
}
