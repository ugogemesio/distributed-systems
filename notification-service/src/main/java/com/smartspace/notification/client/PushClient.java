package com.smartspace.notification.client;

import com.smartspace.notification.dto.CheckinEventMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class PushClient {

    private static final Logger logger = LoggerFactory.getLogger(PushClient.class);

    public Mono<Void> sendPush(CheckinEventMessage event) {
        logger.debug("Simulando push notification para userId={} traceId={}", event.getPayload().getUserId(), event.getTraceId());
        return Mono.delay(Duration.ofMillis(120))
                .then(Mono.fromRunnable(() -> logger.debug("Push notification processado para evento {}", event.getEventType())));
    }
}
