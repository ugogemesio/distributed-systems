package com.smartspace.notification.consumer;

import com.smartspace.notification.config.NotificationProperties;
import com.smartspace.notification.dto.CheckinEventMessage;
import com.smartspace.notification.exception.NotificationProcessingException;
import com.smartspace.notification.service.NotificationService;
import com.smartspace.notification.util.TraceIdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOffset;
import reactor.kafka.receiver.ReceiverRecord;
import java.util.concurrent.TimeUnit;

@Component
public class NotificationEventConsumer {

    private static final Logger logger = LoggerFactory.getLogger(NotificationEventConsumer.class);

    private final KafkaReceiver<String, CheckinEventMessage> kafkaReceiver;
    private final NotificationService notificationService;
    private final NotificationProperties notificationProperties;
    private final MeterRegistry meterRegistry;

    public NotificationEventConsumer(KafkaReceiver<String, CheckinEventMessage> kafkaReceiver,
                                     NotificationService notificationService,
                                     NotificationProperties notificationProperties,
                                     MeterRegistry meterRegistry) {
        this.kafkaReceiver = kafkaReceiver;
        this.notificationService = notificationService;
        this.notificationProperties = notificationProperties;
        this.meterRegistry = meterRegistry;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startConsumer() {
        kafkaReceiver
                .receive()
                .concatMap(this::processRecord)
                .onErrorContinue((error, obj) -> logger.warn("Erro de processamento em um registro Kafka, continuando: {}", error.getMessage(), error))
                .doOnError(error -> logger.error("Falha crítica no consumidor Kafka: {}", error.getMessage(), error))
                .subscribe();
    }

    private Mono<Void> processRecord(ReceiverRecord<String, CheckinEventMessage> record) {
        CheckinEventMessage event = record.value();
        ReceiverOffset offset = record.receiverOffset();
        String topic = record.topic();
        long start = System.nanoTime();

        return TraceIdUtil.withTraceId(event.getTraceId(),
                notificationService.handleEvent(event)
                        .doOnSuccess(ignore -> {
                            logger.info("Evento processado com sucesso: {}", event.getEventType());
                            // increment consumed counter per topic
                            meterRegistry.counter("kafka_consumer_records_consumed_total", "topic", topic).increment();
                        })
                        .doOnError(error -> logger.error("Erro no processamento de evento {}: {}", event.getEventType(), error.getMessage(), error))
                        .then(commit(offset))
                        .doFinally(signal -> {
                            long elapsed = System.nanoTime() - start;
                            meterRegistry.timer("kafka_consumer_processing_seconds", "topic", topic).record(elapsed, java.util.concurrent.TimeUnit.NANOSECONDS);
                        })
                        .onErrorResume(error -> handleFailure(event, error, offset)));
    }

    private Mono<Void> commit(ReceiverOffset offset) {
        return Mono.defer(() -> {
            logger.debug("Confirmando offset do Kafka");
            return offset.commit();
        }).doOnSuccess(ignore -> logger.debug("Offset confirmado"));
    }

    private Mono<Void> handleFailure(CheckinEventMessage event, Throwable error, ReceiverOffset offset) {
        logger.warn("Enviando evento para DLQ em caso de falha: {}", event.getEventType(), error);
        // Commit the offset so this failing record won't be retried endlessly.
        return commit(offset)
                .doOnSuccess(ignore -> logger.info("Offset confirmado após falha do evento: {}", event.getEventType()))
                .onErrorResume(commitErr -> {
                    logger.error("Falha ao confirmar offset após erro no processamento do evento {}: {}", event.getEventType(), commitErr.getMessage(), commitErr);
                    return Mono.empty();
                });
    }
}
