package kz.olzhas.workload.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "workload.security.jwt")
public record JwtProperties(String secret) {
}
