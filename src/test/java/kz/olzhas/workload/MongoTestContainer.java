package kz.olzhas.workload;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Real MongoDB for tests that need one; Spring Boot points {@code spring.data.mongodb} at it.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MongoTestContainer {

    @Bean
    @ServiceConnection
    MongoDBContainer mongoDbContainer() {
        return new MongoDBContainer(DockerImageName.parse("mongo:7.0"));
    }
}
