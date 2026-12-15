package kz.olzhas.workload.messaging;

import jakarta.validation.ConstraintViolationException;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class KafkaConfig {

    /**
     * Created on startup by Spring's KafkaAdmin, before the listeners subscribe, when it does not exist yet.
     * Gym CRM declares the same topic, so whichever service starts first creates it.
     */
    @Bean
    public NewTopic workloadTopic(WorkloadMessagingProperties properties) {
        return TopicBuilder.name(properties.topic())
                .partitions(properties.partitions())
                .replicas(properties.replicas())
                .build();
    }

    /**
     * Picked up by Spring Boot's listener container factory. A failed record is retried with an exponential
     * back-off; after the last retry it is logged and skipped so the partition is not blocked. Records that
     * cannot be deserialized, or documents that fail validation, are not retried at all.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(WorkloadMessagingProperties properties,
            FailedMessageLogger failedMessageLogger) {
        WorkloadMessagingProperties.Retry retry = properties.retry();
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(retry.maxRetries());
        backOff.setInitialInterval(retry.initialInterval().toMillis());
        backOff.setMultiplier(retry.multiplier());
        backOff.setMaxInterval(retry.maxInterval().toMillis());
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(failedMessageLogger, backOff);
        errorHandler.setRetryListeners(failedMessageLogger);
        errorHandler.addNotRetryableExceptions(ConstraintViolationException.class);

        return errorHandler;
    }
}
