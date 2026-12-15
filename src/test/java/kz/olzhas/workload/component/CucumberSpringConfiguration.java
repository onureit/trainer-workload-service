package kz.olzhas.workload.component;

import io.cucumber.spring.CucumberContextConfiguration;

import kz.olzhas.workload.MongoTestContainer;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;

/**
 * The service under test runs as a whole (HTTP server, security, Kafka listener, MongoDB) and only its
 * surroundings are replaced: an embedded Kafka broker stands in for the cluster Gym CRM publishes to, and MongoDB
 * runs in a Testcontainer.
 */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.kafka.listener.auto-startup=true", "spring.kafka.admin.auto-create=true"})
@ActiveProfiles("test")
@Import({MongoTestContainer.class, ComponentTestConfiguration.class})
@EmbeddedKafka(partitions = 1, topics = WorkloadEventPublisher.TOPIC,
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
public class CucumberSpringConfiguration {
}
