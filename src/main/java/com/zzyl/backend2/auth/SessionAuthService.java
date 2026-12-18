package com.zzyl.backend2.auth;

import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cookie + Session authentication: the cookie carries only an unpredictable session id,
 * while user identity and expiration live in this server-side in-memory store.
 * Restarting the application loses all sessions and multiple instances do not share state.
 */
@Service
public class SessionAuthService {

    private record Session(Long userId, Instant expiresAt) {
    }

    private final SessionProperties properties;
    private final UserRepository userRepository;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    public SessionAuthService(SessionProperties properties, UserRepository userRepository, Clock clock) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    public String createSession(Long userId) {
        Instant now = clock.instant();
        // Lazy cleanup keeps the in-memory store from growing without bound.
        sessions.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().expiresAt()));
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String sessionId = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(sessionId, new Session(userId, now.plus(properties.getTtl())));
        return sessionId;
    }

    /**
     * Session fixation defense: discard any session id presented before login and always issue a fresh one.
     */
    public String renewSession(String previousSessionId, Long userId) {
        if (previousSessionId != null && !previousSessionId.isBlank()) {
            sessions.remove(previousSessionId);
        }
        return createSession(userId);
    }

    public Optional<CurrentUser> authenticate(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        Session session = sessions.get(sessionId);
        if (session == null) {
            return Optional.empty();
        }
        if (!clock.instant().isBefore(session.expiresAt())) {
            sessions.remove(sessionId, session);
            return Optional.empty();
        }
        Optional<User> user = userRepository.findById(session.userId());
        if (user.isEmpty() || !user.get().isActive()) {
            sessions.remove(sessionId, session);
            return Optional.empty();
        }
        return Optional.of(new CurrentUser(session.userId()));
    }

    public void destroy(String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
    }
}
