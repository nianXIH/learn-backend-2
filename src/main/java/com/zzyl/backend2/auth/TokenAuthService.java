package com.zzyl.backend2.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token authentication using HMAC-SHA256 signed JWTs (HS256).
 * Tokens are carried in the Authorization: Bearer header and contain only minimal claims:
 * sub (user id), iss, iat, exp and jti.
 * <p>
 * Revocation keeps an in-memory denylist of jti values until their expiry. That list is local to a
 * single instance and disappears on restart; a multi-instance deployment would need a shared store.
 */
@Service
public class TokenAuthService {

    public record IssuedToken(String value, Instant expiresAt) {
    }

    private final TokenProperties properties;
    private final UserRepository userRepository;
    private final Clock clock;
    private final MACSigner signer;
    private final MACVerifier verifier;
    private final ConcurrentHashMap<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public TokenAuthService(TokenProperties properties, UserRepository userRepository, Clock clock) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.clock = clock;
        byte[] secret = properties.getSecret() == null
                ? new byte[0]
                : properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("app.auth.token.secret must be at least 32 bytes");
        }
        try {
            this.signer = new MACSigner(secret);
            this.verifier = new MACVerifier(secret);
        } catch (JOSEException e) {
            throw new IllegalStateException("Invalid app.auth.token.secret", e);
        }
    }

    public IssuedToken issue(Long userId) {
        purgeExpiredRevocations();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.getTtl());
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(userId))
                .issuer(properties.getIssuer())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .jwtID(UUID.randomUUID().toString())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("Failed to sign access token", e);
        }
        return new IssuedToken(jwt.serialize(), expiresAt);
    }

    public Optional<CurrentUser> authenticate(String token) {
        Optional<JWTClaimsSet> parsed = parseAndVerify(token);
        if (parsed.isEmpty()) {
            return Optional.empty();
        }
        JWTClaimsSet claims = parsed.get();
        if (revokedTokens.containsKey(claims.getJWTID())) {
            return Optional.empty();
        }
        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        Optional<User> user = userRepository.findById(userId);
        if (user.isEmpty() || !user.get().isActive()) {
            return Optional.empty();
        }
        return Optional.of(new CurrentUser(userId));
    }

    public void revoke(String token) {
        Optional<JWTClaimsSet> parsed = parseAndVerify(token);
        if (parsed.isEmpty()) {
            return;
        }
        JWTClaimsSet claims = parsed.get();
        revokedTokens.put(claims.getJWTID(), claims.getExpirationTime().toInstant());
        purgeExpiredRevocations();
    }

    private void purgeExpiredRevocations() {
        Instant now = clock.instant();
        revokedTokens.entrySet().removeIf(entry -> !now.isBefore(entry.getValue()));
    }

    private Optional<JWTClaimsSet> parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            if (!jwt.verify(verifier)) {
                return Optional.empty();
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (!properties.getIssuer().equals(claims.getIssuer())) {
                return Optional.empty();
            }
            Date expiration = claims.getExpirationTime();
            if (expiration == null || !clock.instant().isBefore(expiration.toInstant())) {
                return Optional.empty();
            }
            String subject = claims.getSubject();
            if (subject == null || subject.isBlank()) {
                return Optional.empty();
            }
            String jwtId = claims.getJWTID();
            if (jwtId == null || jwtId.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(claims);
        } catch (ParseException | JOSEException e) {
            return Optional.empty();
        }
    }
}
