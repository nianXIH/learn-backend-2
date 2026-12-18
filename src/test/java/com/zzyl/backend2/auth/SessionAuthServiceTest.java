package com.zzyl.backend2.auth;

import com.zzyl.backend2.common.security.CurrentUser;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SessionAuthServiceTest {

    private static final Instant START = Instant.parse("2026-12-18T00:00:00Z");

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

    private SessionProperties properties() {
        SessionProperties properties = new SessionProperties();
        properties.setTtl(Duration.ofMinutes(30));
        properties.setCookieName("SESSION_ID");
        return properties;
    }

    private User user(String status) {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setStatus(status);
        return user;
    }

    @Test
    void createdSessionAuthenticatesUser() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        String sessionId = service.createSession(1L);
        Optional<CurrentUser> currentUser = service.authenticate(sessionId);

        assertTrue(currentUser.isPresent());
        assertEquals(1L, currentUser.get().id());
    }

    @Test
    void expiredSessionIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        MutableClock clock = new MutableClock(START);
        SessionAuthService service = new SessionAuthService(properties(), repository, clock);

        String sessionId = service.createSession(1L);
        clock.advance(Duration.ofMinutes(31));

        assertTrue(service.authenticate(sessionId).isEmpty());
        assertTrue(service.authenticate(sessionId).isEmpty());
    }

    @Test
    void destroyedSessionIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        String sessionId = service.createSession(1L);
        service.destroy(sessionId);

        assertTrue(service.authenticate(sessionId).isEmpty());
    }

    @Test
    void unknownSessionIsRejected() {
        UserRepository repository = mock(UserRepository.class);
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        assertTrue(service.authenticate("unknown-session-id").isEmpty());
        assertTrue(service.authenticate(null).isEmpty());
        assertTrue(service.authenticate("").isEmpty());
    }

    @Test
    void sessionRejectedWhenUserDisabled() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("DISABLED")));
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        String sessionId = service.createSession(1L);

        assertTrue(service.authenticate(sessionId).isEmpty());
    }

    @Test
    void sessionRejectedWhenUserMissing() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.empty());
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        String sessionId = service.createSession(1L);

        assertTrue(service.authenticate(sessionId).isEmpty());
    }

    @Test
    void renewSessionInvalidatesPreviousSessionAndIssuesFreshId() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        String previousSessionId = service.createSession(1L);
        String renewedSessionId = service.renewSession(previousSessionId, 1L);

        assertNotEquals(previousSessionId, renewedSessionId);
        assertTrue(service.authenticate(previousSessionId).isEmpty());
        assertTrue(service.authenticate(renewedSessionId).isPresent());
    }

    @Test
    void renewSessionWithoutPreviousSessionCreatesFreshId() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user("ACTIVE")));
        SessionAuthService service = new SessionAuthService(properties(), repository, new MutableClock(START));

        String sessionId = service.renewSession(null, 1L);

        assertTrue(service.authenticate(sessionId).isPresent());
    }
}
