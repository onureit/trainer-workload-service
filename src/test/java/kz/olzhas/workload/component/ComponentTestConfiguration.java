package kz.olzhas.workload.component;

import io.cucumber.spring.ScenarioScope;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.kafka.test.EmbeddedKafkaBroker;

@TestConfiguration(proxyBeanMethods = false)
class ComponentTestConfiguration {

    @Bean
    WorkloadApiClient workloadApiClient(Environment environment) {
        return new WorkloadApiClient(environment);
    }

    @Bean
    WorkloadEventPublisher workloadEventPublisher(EmbeddedKafkaBroker broker, Environment environment) {
        return new WorkloadEventPublisher(broker, environment.getRequiredProperty("spring.kafka.consumer.group-id"));
    }

    @Bean
    @ScenarioScope
    ScenarioState scenarioState() {
        return new ScenarioState();
    }
}
