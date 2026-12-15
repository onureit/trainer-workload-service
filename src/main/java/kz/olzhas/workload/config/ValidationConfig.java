package kz.olzhas.workload.config;

import org.springframework.boot.autoconfigure.validation.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ValidationConfig {

    @Bean
    public ValidationConfigurationCustomizer englishValidationMessages() {
        return configuration -> configuration.messageInterpolator(
                new EnglishMessageInterpolator(configuration.getDefaultMessageInterpolator()));
    }
}
