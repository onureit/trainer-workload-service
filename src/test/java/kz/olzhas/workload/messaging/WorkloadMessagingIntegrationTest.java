package kz.olzhas.workload.messaging;

import kz.olzhas.workload.MongoTestContainer;
import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.service.TrainerWorkloadService;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.IntSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockingDetails;

/**
 * Runs the listener against an embedded Kafka broker, sending records in the same format as Gym CRM:
 * JSON value, trainer username as key, type id and transaction id in headers.
 */
@SpringBootTest(properties = {"spring.kafka.listener.auto-startup=true", "spring.kafka.admin.auto-create=true"})
@ActiveProfiles("test")
@Import(MongoTestContainer.class)
@EmbeddedKafka(partitions = 1, topics = "trainer-workload", bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class WorkloadMessagingIntegrationTest {
    private static final long WAIT_MS = Duration.ofSeconds(20).toMillis();
    private static final String TOPIC = "trainer-workload";

    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private TrainerWorkloadRepository repository;
    @SpyBean
    private TrainerWorkloadService service;
    private DefaultKafkaProducerFactory<String, String> producerFactory;
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void setUp() {
        producerFactory = new DefaultKafkaProducerFactory<>(KafkaTestUtils.producerProps(broker),
                new StringSerializer(), new StringSerializer());
        kafkaTemplate = new KafkaTemplate<>(producerFactory);
    }

    @AfterEach
    void tearDown() {
        producerFactory.destroy();
    }

    @Test
    void validMessagesUpdateTheWorkload() throws InterruptedException {
        send("Queue.Valid", json("Queue.Valid", 60, "ADD"));
        await(() -> minutes("Queue.Valid"), 60);

        send("Queue.Valid", json("Queue.Valid", 20, "DELETE"));
        await(() -> minutes("Queue.Valid"), 40);
    }

    @Test
    void invalidAndUnreadableMessagesAreSkippedWithoutBlockingThePartition() throws InterruptedException {
        send("Queue.Invalid", "{\"trainerUsername\":\"Queue.Invalid\",\"trainingDuration\":60}");
        send("Queue.Broken", "{not json");
        send("Queue.AfterInvalid", json("Queue.AfterInvalid", 15, "ADD"));

        await(() -> minutes("Queue.AfterInvalid"), 15);
        assertThat(repository.findByUsername("Queue.Invalid")).isEmpty();
    }

    @Test
    void failingMessagesAreRetriedUpToTheLimitAndThenSkipped() throws InterruptedException {
        doThrow(new IllegalStateException("storage unavailable"))
                .when(service).process(argThat(message -> "Queue.Failing".equals(message.trainerUsername())));

        send("Queue.Failing", json("Queue.Failing", 30, "ADD"));
        send("Queue.AfterFailing", json("Queue.AfterFailing", 10, "ADD"));

        await(() -> minutes("Queue.AfterFailing"), 10);
        assertThat(processCalls("Queue.Failing")).as("first attempt plus one retry").isEqualTo(2);
    }

    private void send(String key, String value) {
        ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC, key, value);
        record.headers().add("__TypeId__", "trainerWorkload".getBytes(StandardCharsets.UTF_8));
        record.headers().add(WorkloadMessageHeaders.TRANSACTION_ID, ("tx-" + key).getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(record);
    }

    private int processCalls(String trainer) {
        return (int) mockingDetails(service).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("process"))
                .filter(invocation -> trainer.equals(
                        ((TrainerWorkloadMessage) invocation.getArgument(0)).trainerUsername()))
                .count();
    }

    private int minutes(String trainer) {
        return repository.findByUsername(trainer)
                .map(workload -> workload.getMonthlyDuration(2026, 12))
                .orElse(0);
    }

    private static void await(IntSupplier actual, int expected) throws InterruptedException {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (actual.getAsInt() != expected) {
            assertThat(System.currentTimeMillis()).as("expected %d, still %d", expected, actual.getAsInt())
                    .isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    private static String json(String trainer, int minutes, String action) {
        return "{\"trainerUsername\":\"" + trainer + "\",\"trainerFirstName\":\"Jane\",\"trainerLastName\":\"Doe\","
                + "\"isActive\":true,\"trainingDate\":\"2026-12-20\",\"trainingDuration\":" + minutes
                + ",\"actionType\":\"" + action + "\"}";
    }
}
