package kz.olzhas.workload.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component
public class TokenVerifier {
    public static final String ROLE_CLAIM = "role";
    public static final String SERVICE_ROLE = "SERVICE";
    private static final Logger LOGGER = LoggerFactory.getLogger(TokenVerifier.class);

    private final JwtParser parser;

    public TokenVerifier(JwtProperties properties) {
        this.parser = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8)))
                .build();
    }

    public Optional<Authentication> verify(String token) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();
            String role = SERVICE_ROLE.equals(claims.get(ROLE_CLAIM, String.class)) ? SERVICE_ROLE : "USER";

            return Optional.of(UsernamePasswordAuthenticationToken.authenticated(claims.getSubject(), null,
                    AuthorityUtils.createAuthorityList("ROLE_" + role)));
        } catch (JwtException | IllegalArgumentException e) {
            LOGGER.debug("Rejected token: {}", e.getClass().getSimpleName());

            return Optional.empty();
        }
    }
}
