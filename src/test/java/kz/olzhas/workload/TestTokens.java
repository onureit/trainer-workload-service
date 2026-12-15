package kz.olzhas.workload;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

public final class TestTokens {
    public static final String SECRET = "test-only-secret-key-with-at-least-32-bytes";

    private TestTokens() {
    }

    public static String service() {
        return builder("gym-crm", SECRET).claim("role", "SERVICE").compact();
    }

    public static String user(String username) {
        return builder(username, SECRET).compact();
    }

    public static String signedWith(String secret) {
        return builder("gym-crm", secret).claim("role", "SERVICE").compact();
    }

    private static JwtBuilder builder(String subject, String secret) {
        Instant now = Instant.now();

        return Jwts.builder()
                .subject(subject)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)));
    }
}
