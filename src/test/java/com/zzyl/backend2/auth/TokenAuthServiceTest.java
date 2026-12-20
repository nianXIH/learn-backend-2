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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * TokenAuthService 单元测试：不启动 Spring，用 Mockito 模拟仓储、
 * 用可推进的 MutableClock 精确控制时间，覆盖签发/过期边界/篡改/错误密钥/
 * 错误算法/错误 iss/撤销名单/禁用用户等认证分支。
 */
class TokenAuthServiceTest {

    private static final Instant START = Instant.parse("2026-12-18T00:00:00Z");
    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789abcdef";
    private static final String OTHER_SECRET = "another-unit-test-secret-0123456789abcdef0123456789";
    private static final String ISSUER = "backend2";

    /** 可手动推进的时钟，用于验证“刚好过期”等时间边界 */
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

    private TokenProperties properties(String secret) {
        TokenProperties properties = new TokenProperties();
        properties.setSecret(secret);
        properties.setIssuer(ISSUER);
        properties.setTtl(Duration.ofMinutes(30));
        return properties;
    }

    private User user(String status) {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setStatus(status);
        return user;
    }

    private JWTClaimsSet.Builder validClaims() {
        return new JWTClaimsSet.Builder()
                .subject("1")
                .issuer(ISSUER)
                .issueTime(Date.from(START))
                .expirationTime(Date.from(START.plus(Duration.ofMinutes(30))))
                .jwtID("jti-1");
    }

    private String sign(JWTClaimsSet claims) throws JOSEException {
        return sign(JWSAlgorithm.HS256, claims);
    }

    private String sign(JWSAlgorithm algorithm, JWTClaimsSet claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(algorithm), claims);
        jwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }

    /** 篡改签名段的一个字符，模拟伪造 Token */
    private String tamperSignature(String token) {
        String[] parts = token.split("\\.");
        String signature = parts[2];
        char original = signature.charAt(5);
        char replacement = original == 'A' ? 'B' : 'A';
        parts[2] = signature.substring(0, 5) + replacement + signature.substring(6);
        return parts[0] + "." + parts[1] + "." + parts[2];
    }

    @Test
    void issuedTokenAuthenticatesUser() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        TokenAuthService.IssuedToken issued = service.issue(1L);
        Optional<CurrentUser> currentUser = service.authenticate(issued.value());

        assertTrue(currentUser.isPresent());
        assertEquals(1L, currentUser.get().id());
        assertEquals(START.plus(Duration.ofMinutes(30)), issued.expiresAt());
    }

    @Test
    void expiredTokenIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        MutableClock clock = new MutableClock(START);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, clock);

        String token = service.issue(1L).value();
        clock.advance(Duration.ofMinutes(31));

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void tokenAtExactExpiryIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        MutableClock clock = new MutableClock(START);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, clock);

        String token = service.issue(1L).value();
        clock.advance(Duration.ofMinutes(30));

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void tamperedTokenIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = service.issue(1L).value();

        assertTrue(service.authenticate(tamperSignature(token)).isEmpty());
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        TokenAuthService issuer =
                new TokenAuthService(properties(OTHER_SECRET), repository, new MutableClock(START));
        TokenAuthService verifier =
                new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = issuer.issue(1L).value();

        assertTrue(verifier.authenticate(token).isEmpty());
    }

    @Test
    void unsignedOrMalformedTokenIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String unsigned = new PlainJWT(validClaims().build()).serialize();

        assertTrue(service.authenticate(unsigned).isEmpty());
        assertTrue(service.authenticate("not-a-token").isEmpty());
        assertTrue(service.authenticate("").isEmpty());
        assertTrue(service.authenticate(null).isEmpty());
    }

    @Test
    void tokenWithWrongAlgorithmIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String hs384Token = sign(JWSAlgorithm.HS384, validClaims().build());

        assertTrue(service.authenticate(hs384Token).isEmpty());
    }

    @Test
    void tokenWithWrongIssuerIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = sign(validClaims().issuer("someone-else").build());

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void tokenWithoutExpirationIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = sign(new JWTClaimsSet.Builder()
                .subject("1")
                .issuer(ISSUER)
                .issueTime(Date.from(START))
                .jwtID("jti-1")
                .build());

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void tokenWithoutJwtIdIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = sign(new JWTClaimsSet.Builder()
                .subject("1")
                .issuer(ISSUER)
                .issueTime(Date.from(START))
                .expirationTime(Date.from(START.plus(Duration.ofMinutes(30))))
                .build());

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void tokenWithNonNumericSubjectIsRejected() throws JOSEException {
        UserRepository repository = mock(UserRepository.class);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = sign(validClaims().subject("not-a-number").build());

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void revokedTokenIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = service.issue(1L).value();
        assertTrue(service.authenticate(token).isPresent());

        service.revoke(token);

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void revokeIgnoresInvalidTokens() {
        UserRepository repository = mock(UserRepository.class);
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        assertDoesNotThrow(() -> service.revoke("not-a-token"));
        assertDoesNotThrow(() -> service.revoke(null));
        assertDoesNotThrow(() -> service.revoke(""));
    }

    @Test
    void tokenRejectedWhenUserDisabled() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("DISABLED")));
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = service.issue(1L).value();

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void tokenRejectedWhenUserMissing() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.empty());
        TokenAuthService service = new TokenAuthService(properties(SECRET), repository, new MutableClock(START));

        String token = service.issue(1L).value();

        assertTrue(service.authenticate(token).isEmpty());
    }

    @Test
    void shortSecretFailsFast() {
        UserRepository repository = mock(UserRepository.class);
        assertThrows(IllegalStateException.class, () ->
                new TokenAuthService(properties("too-short"), repository, new MutableClock(START)));
        assertThrows(IllegalStateException.class, () ->
                new TokenAuthService(properties(null), repository, new MutableClock(START)));
    }
}
