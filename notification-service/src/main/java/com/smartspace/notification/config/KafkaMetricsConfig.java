package com.smartspace.notification.config;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.Metric;
import org.apache.kafka.common.MetricName;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Configuration for Kafka Consumer metrics integration with Micrometer.
 * 
 * This implementation:
 * - Uses only public APIs (no reflection)
 * - Registers Kafka client native metrics to Micrometer via Gauges
 * - Thread-safe and lazy-initializes metrics binding
 * - Compatible with Reactor Kafka + Spring Boot Actuator/Prometheus
 */
@Configuration
public class KafkaMetricsConfig {

    private static final Logger logger = LoggerFactory.getLogger(KafkaMetricsConfig.class);
    private static final AtomicBoolean metricsRegistered = new AtomicBoolean(false);

    /**
     * Create a Kafka Consumer for metrics registration.
     * This consumer is created once at application startup and used only to read metrics.
     */
    @Bean(name = "metricsConsumer")
    public Consumer<String, String> metricsConsumer(
            KafkaProperties kafkaProperties,
            MeterRegistry meterRegistry) {

        Map<String, Object> props = kafkaProperties.buildConsumerProperties();
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "metrics-reader-group");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        Consumer<String, String> metricsConsumer = new KafkaConsumer<>(props);

        // Register metrics once at startup
        registerKafkaClientMetrics(metricsConsumer, meterRegistry, props);

        logger.info("Kafka consumer metrics initialized and bound to Micrometer");
        return metricsConsumer;
    }

    /**
     * Register all native Kafka client metrics as Micrometer Gauges.
     * Metrics are read from the public consumer.metrics() API (no reflection).
     */
    private void registerKafkaClientMetrics(
            Consumer<?, ?> consumer,
            MeterRegistry meterRegistry,
            Map<String, Object> consumerProps) {

        if (!metricsRegistered.compareAndSet(false, true)) {
            logger.debug("Kafka metrics already registered, skipping duplicate registration");
            return;
        }

        try {
            String groupId = (String) consumerProps.get(ConsumerConfig.GROUP_ID_CONFIG);
            Tags tags = Tags.of(
                    Tag.of("consumer_group", groupId),
                    Tag.of("client_id", String.valueOf(consumerProps.get(ConsumerConfig.CLIENT_ID_CONFIG)))
            );

            // Snapshot consumer metrics and register as Gauges
            Map<MetricName, ? extends Metric> metrics = consumer.metrics();

            for (Map.Entry<MetricName, ? extends Metric> entry : metrics.entrySet()) {
                MetricName metricName = entry.getKey();
                Metric metric = entry.getValue();

                try {
                    String normalizedName = normalizeMetricName(metricName.name());
                    String meterName = "kafka_consumer_" + normalizedName;

                    Gauge.builder(meterName, metric, m -> toDouble(m.metricValue()))
                            .description(metricName.description())
                            .tags(tags)
                            .register(meterRegistry);

                } catch (IllegalArgumentException e) {
                    // Meter already registered (e.g., on application restart), skip silently
                    logger.debug("Skipping already-registered metric: {}", metricName.name());
                } catch (Exception e) {
                    logger.warn("Failed to register metric {}: {}", metricName.name(), e.getMessage());
                }
            }

            logger.info("Registered {} Kafka consumer metrics", metrics.size());

        } catch (Exception e) {
            logger.error("Error registering Kafka consumer metrics", e);
        }
    }

    /**
     * Normalize Kafka metric names to Micrometer conventions.
     * Example: "fetch-manager.records.lag" -> "fetch_manager_records_lag"
     */
    private String normalizeMetricName(String name) {
        return name
                .replaceAll("[-\\s]+", "_")
                .replaceAll("[^a-zA-Z0-9_]", "")
                .toLowerCase();
    }

    /**
     * Convert a metric value to double for Micrometer.
     */
    private double toDouble(Object value) {
        if (value == null) return 0.0;
        if (value instanceof Number) return ((Number) value).doubleValue();
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            logger.debug("Could not convert metric value to double: {}", value);
            return 0.0;
        }
    }
}
