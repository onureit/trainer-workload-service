package kz.olzhas.workload.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProfilesTest {
    private static final List<String> ENVIRONMENTS = List.of("local", "dev", "stg", "prod", "docker");

    @Test
    void everyEnvironmentHasItsOwnKafkaClusterAndConsumerCount() throws IOException {
        Set<Object> clusters = new HashSet<>();
        for (String environment : ENVIRONMENTS) {
            PropertySource<?> profile = load("application-" + environment + ".yml");
            assertThat(profile.getProperty("spring.kafka.bootstrap-servers")).as(environment).isNotNull();
            assertThat(profile.getProperty("spring.kafka.listener.concurrency")).as(environment).isNotNull();
            clusters.add(profile.getProperty("spring.kafka.bootstrap-servers"));
        }

        assertThat(clusters).as("each environment points to its own cluster").hasSize(ENVIRONMENTS.size());
    }

    @Test
    void everyEnvironmentHasItsOwnMongoDatabaseWithoutHardcodedCredentials() throws IOException {
        Set<Object> databases = new HashSet<>();
        for (String environment : ENVIRONMENTS) {
            String uri = String.valueOf(load("application-" + environment + ".yml")
                    .getProperty("spring.data.mongodb.uri"));
            assertThat(uri).as(environment).contains("MONGO_");
            databases.add(uri);
        }

        assertThat(databases).as("each environment points to its own database").hasSize(ENVIRONMENTS.size());
        assertThat(load("application-prod.yml").getProperty("spring.data.mongodb.uri")).isEqualTo("${MONGO_URI}");
        assertThat(String.valueOf(load("application-stg.yml").getProperty("spring.data.mongodb.uri")))
                .contains("tls=true");
    }

    @Test
    void consumersShareOneGroupAndReadJsonSafely() throws IOException {
        PropertySource<?> common = load("application.yml");

        assertThat(common.getProperty("spring.profiles.default")).isEqualTo("local");
        assertThat(String.valueOf(common.getProperty("spring.kafka.consumer.group-id")))
                .contains("trainer-workload-service");
        assertThat(String.valueOf(common.getProperty("spring.kafka.consumer.value-deserializer")))
                .endsWith("ErrorHandlingDeserializer");
        assertThat(common.getProperty("workload.messaging.topic")).isNotNull();
    }

    @Test
    void stagingAndProductionAuthenticateOverTls() throws IOException {
        for (String environment : List.of("stg", "prod")) {
            PropertySource<?> profile = load("application-" + environment + ".yml");
            assertThat(profile.getProperty("spring.kafka.security.protocol")).isEqualTo("SASL_SSL");
            assertThat(profile.getProperty("workload.messaging.replicas")).isEqualTo(3);
            assertThat(String.valueOf(profile.getProperty("spring.kafka.properties.sasl.jaas.config")))
                    .contains("${KAFKA_PASSWORD}");
        }
        assertThat(load("application-prod.yml").getProperty("spring.kafka.bootstrap-servers"))
                .isEqualTo("${KAFKA_BOOTSTRAP_SERVERS}");
        assertThat(load("application-prod.yml").getProperty("springdoc.swagger-ui.enabled")).isEqualTo(false);
    }

    @Test
    void onlyTheLocalProfileReadsTheEnvFile() throws IOException {
        assertThat(String.valueOf(load("application-local.yml").getProperty("spring.config.import")))
                .contains(".env");
        for (String environment : List.of("dev", "stg", "prod", "docker")) {
            assertThat(load("application-" + environment + ".yml").getProperty("spring.config.import")).isNull();
        }
    }

    private static PropertySource<?> load(String file) throws IOException {
        return new YamlPropertySourceLoader().load(file, new ClassPathResource(file)).get(0);
    }
}
