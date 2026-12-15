package kz.olzhas.workload.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param topic      Kafka topic Gym CRM publishes workload changes to
 * @param partitions partitions of the topic; the upper limit of consumers working in parallel
 * @param replicas   replication factor of the topic
 * @param retry      how often and how fast a record whose processing failed is retried
 */
@ConfigurationProperties(prefix = "workload.messaging")
public record WorkloadMessagingProperties(String topic, int partitions, short replicas, Retry retry) {

    public record Retry(int maxRetries, Duration initialInterval, double multiplier, Duration maxInterval) {
    }
}
