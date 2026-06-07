package com.smartspace.notification.config;

import com.smartspace.notification.dto.CheckinEventMessage;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaConsumerConfig {

    private static final Logger logger = LoggerFactory.getLogger(KafkaConsumerConfig.class);
    private final KafkaProperties kafkaProperties;
    private final NotificationProperties notificationProperties;

    public KafkaConsumerConfig(KafkaProperties kafkaProperties, NotificationProperties notificationProperties) {
        this.kafkaProperties = kafkaProperties;
        this.notificationProperties = notificationProperties;
    }

    @Bean
    public ReceiverOptions<String, CheckinEventMessage> receiverOptions() {
        Map<String, Object> consumerProperties = new HashMap<>(kafkaProperties.buildConsumerProperties());
        consumerProperties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProperties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, org.springframework.kafka.support.serializer.JsonDeserializer.class);
        consumerProperties.put("spring.json.trusted.packages", "com.smartspace.notification.dto");
        consumerProperties.put("spring.json.value.default.type", CheckinEventMessage.class.getName());
        consumerProperties.put("spring.json.use.type.headers", false);
        consumerProperties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumerProperties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        logger.info("Configuring Kafka receiver with groupId={} and topics=[{}, {}]",
                kafkaProperties.getConsumer().getGroupId(),
                notificationProperties.getTopics().getCheckinCreated(),
                notificationProperties.getTopics().getCheckoutCreated());

        ReceiverOptions<String, CheckinEventMessage> options = ReceiverOptions.<String, CheckinEventMessage>create(consumerProperties)
                .subscription(java.util.List.of(
                        notificationProperties.getTopics().getCheckinCreated(),
                        notificationProperties.getTopics().getCheckoutCreated()));

        return options;
    }

    @Bean
    public KafkaReceiver<String, CheckinEventMessage> kafkaReceiver(ReceiverOptions<String, CheckinEventMessage> receiverOptions) {
        return KafkaReceiver.create(receiverOptions);
    }
}
