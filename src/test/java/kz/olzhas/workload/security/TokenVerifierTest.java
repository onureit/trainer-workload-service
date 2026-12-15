package kz.olzhas.workload.security;

import kz.olzhas.workload.TestTokens;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import static org.assertj.core.api.Assertions.assertThat;

class TokenVerifierTest {
    private final TokenVerifier verifier = new TokenVerifier(new JwtProperties(TestTokens.SECRET));

    @Test
    void serviceTokenGetsTheServiceRole() {
        Authentication authentication = verifier.verify(TestTokens.service()).orElseThrow();

        assertThat(authentication.getName()).isEqualTo("gym-crm");
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_SERVICE");
    }

    @Test
    void userTokenGetsTheUserRole() {
        Authentication authentication = verifier.verify(TestTokens.user("Jane.Doe")).orElseThrow();

        assertThat(authentication.getName()).isEqualTo("Jane.Doe");
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER");
    }

    @Test
    void foreignOrMalformedTokensAreRejected() {
        assertThat(verifier.verify(TestTokens.signedWith("another-secret-key-that-is-at-least-32-bytes")))
                .isEmpty();
        assertThat(verifier.verify("not-a-token")).isEmpty();
        assertThat(verifier.verify("")).isEmpty();
    }
}
