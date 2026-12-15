package kz.olzhas.workload.component;

import kz.olzhas.workload.messaging.WorkloadMessageHeaders;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.awaitility.Awaitility.await;

/**
 * Plays the part of Gym CRM: publishes records in exactly the format Gym CRM's producer uses, then waits until the
 * service's consumer group has committed past the record, so the next step sees the result of processing it.
 */
public class WorkloadEventPublisher implements DisposableBean {
    public static final String TOPIC = "trainer-workload";
    private static final Duration PROCESSING_TIMEOUT = Duration.ofSeconds(20);

    private final DefaultKafkaProducerFactory<String, String> producerFactory;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Admin admin;
    private final String consumerGroup;

    WorkloadEventPublisher(EmbeddedKafkaBroker broker, String consumerGroup) {
        this.consumerGroup = consumerGroup;
        producerFactory = new DefaultKafkaProducerFactory<>(KafkaTestUtils.producerProps(broker),
                new StringSerializer(), new StringSerializer());
        kafkaTemplate = new KafkaTemplate<>(producerFactory);
        admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString()));
    }

    /** Publishes a JSON value keyed by trainer username and returns once the service has handled it. */
    public void publishAndAwaitProcessing(String trainerUsername, String value) {
        ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC, trainerUsername, value);
        record.headers().add("__TypeId__", "trainerWorkload".getBytes(StandardCharsets.UTF_8));
        record.headers().add(WorkloadMessageHeaders.TRANSACTION_ID,
                ("component-" + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8));
        RecordMetadata sent = send(record);
        TopicPartition partition = new TopicPartition(sent.topic(), sent.partition());

        await("record " + sent + " to be processed").atMost(PROCESSING_TIMEOUT)
                .until(() -> committedOffset(partition) > sent.offset());
    }

    private RecordMetadata send(ProducerRecord<String, String> record) {
        try {
            return kafkaTemplate.send(record).get(10, TimeUnit.SECONDS).getRecordMetadata();
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Could not publish to the embedded broker", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing", e);
        }
    }

    private long committedOffset(TopicPartition partition) throws ExecutionException, InterruptedException {
        OffsetAndMetadata committed = admin.listConsumerGroupOffsets(consumerGroup)
                .partitionsToOffsetAndMetadata().get().get(partition);

        return committed == null ? -1 : committed.offset();
    }

    @Override
    public void destroy() {
        admin.close();
        producerFactory.destroy();
    }
}
