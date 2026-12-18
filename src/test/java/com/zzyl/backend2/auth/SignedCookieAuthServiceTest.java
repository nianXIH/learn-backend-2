package com.zzyl.backend2.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SignedCookieAuthServiceTest {

    private static final Instant START = Instant.parse("2026-12-18T00:00:00Z");
    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789abcdef";

    private static class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private AuthProperties properties(String secret) {
        AuthProperties properties = new AuthProperties();
        properties.setSecret(secret);
        properties.setTtl(Duration.ofMinutes(30));
        properties.setCookieName("AUTH_COOKIE");
        return properties;
    }

    private User user(String status) {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setStatus(status);
        return user;
    }

    private String sign(JWTClaimsSet claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }

    private String tamperSignature(String token) {
        String[] parts = token.split("\\.");
        String signature = parts[2];
        char original = signature.charAt(5);
        char replacement = original == 'A' ? 'B' : 'A';
        parts[2] = signature.substring(0, 5) + replacement + signature.substring(6);
        return parts[0] + "." + parts[1] + "." + parts[2];
    }

    @Test
    void issuedCredentialAuthenticatesUser() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = service.issue(1L);
        Optional<CurrentUser> currentUser = service.authenticate(credential);

        assertTrue(currentUser.isPresent());
        assertEquals(1L, currentUser.get().id());
    }

    @Test
    void expiredCredentialIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        MutableClock clock = new MutableClock(START);
        SignedCookieAuthService service = new SignedCookieAuthService(properties(SECRET), repository, clock);

        String credential = service.issue(1L);
        clock.advance(Duration.ofMinutes(31));

        assertTrue(service.authenticate(credential).isEmpty());
    }

    @Test
    void tamperedCredentialIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = service.issue(1L);

        assertTrue(service.authenticate(tamperSignature(credential)).isEmpty());
    }

    @Test
    void credentialSignedWithDifferentSecretIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SignedCookieAuthService issuer = new SignedCookieAuthService(
                properties("another-unit-test-secret-0123456789abcdef0123456789"),
                repository, new MutableClock(START));
        SignedCookieAuthService verifier =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = issuer.issue(1L);

        assertTrue(verifier.authenticate(credential).isEmpty());
    }

    @Test
    void unsignedOrMalformedCredentialIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("1")
                .issueTime(Date.from(START))
                .expirationTime(Date.from(START.plus(Duration.ofMinutes(30))))
                .build();
        String unsigned = new PlainJWT(claims).serialize();

        assertTrue(service.authenticate(unsigned).isEmpty());
        assertTrue(service.authenticate("not-a-credential").isEmpty());
        assertTrue(service.authenticate("").isEmpty());
        assertTrue(service.authenticate(null).isEmpty());
    }

    @Test
    void credentialWithoutExpirationIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = sign(new JWTClaimsSet.Builder()
                .subject("1")
                .issueTime(Date.from(START))
                .build());

        assertTrue(service.authenticate(credential).isEmpty());
    }

    @Test
    void credentialWithNonNumericSubjectIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = sign(new JWTClaimsSet.Builder()
                .subject("not-a-number")
                .issueTime(Date.from(START))
                .expirationTime(Date.from(START.plus(Duration.ofMinutes(30))))
                .build());

        assertTrue(service.authenticate(credential).isEmpty());
    }

    @Test
    void credentialRejectedWhenUserDisabled() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("DISABLED")));
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = service.issue(1L);

        assertTrue(service.authenticate(credential).isEmpty());
    }

    @Test
    void credentialRejectedWhenUserMissing() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.empty());
        SignedCookieAuthService service =
                new SignedCookieAuthService(properties(SECRET), repository, new MutableClock(START));

        String credential = service.issue(1L);

        assertTrue(service.authenticate(credential).isEmpty());
    }

    @Test
    void shortSecretFailsFast() {
        UserRepository repository = mock(UserRepository.class);
        assertThrows(IllegalStateException.class, () ->
                new SignedCookieAuthService(properties("too-short"), repository, new MutableClock(START)));
        assertThrows(IllegalStateException.class, () ->
                new SignedCookieAuthService(properties(null), repository, new MutableClock(START)));
    }
}
