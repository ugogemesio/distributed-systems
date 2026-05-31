package com.smartspace.notification.client;

import com.smartspace.notification.dto.CheckinEventMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class EmailClient {

    private static final Logger logger = LoggerFactory.getLogger(EmailClient.class);

    public Mono<Void> sendEmail(CheckinEventMessage event) {
        logger.debug("Simulando envio de e-mail para userId={} traceId={}", event.getPayload().getUserId(), event.getTraceId());
        return Mono.delay(Duration.ofMillis(150))
                .then(Mono.fromRunnable(() -> logger.debug("E-mail processado para evento {}", event.getEventType())));
    }
}
