package com.zzyl.backend2.auth.controller;

import com.zzyl.backend2.support.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest extends ApiTestSupport {

    @Test
    void registerReturnsCreatedUserWithoutPasswordHash() throws Exception {
        performRegister("alice", "alice@example.com", "password123", "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.nickname").value("Alice"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void registerRejectsDuplicateUsername() throws Exception {
        performRegister("alice", "alice@example.com", "password123", null)
                .andExpect(status().isCreated());
        performRegister("alice", "other@example.com", "password123", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void registerRejectsDuplicateEmail() throws Exception {
        performRegister("alice", "alice@example.com", "password123", null)
                .andExpect(status().isCreated());
        performRegister("bob", "alice@example.com", "password123", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void registerRejectsInvalidInput() throws Exception {
        performRegister("a!", "not-an-email", "short", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItems("username", "email", "password")));
    }

    @Test
    void loginReturnsUserAndSetsHttpOnlySessionCookie() throws Exception {
        performRegister("alice", "alice@example.com", "password123", "Alice")
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("SESSION_ID="),
                        containsString("HttpOnly"),
                        containsString("SameSite=Strict"),
                        containsString("Path=/"),
                        containsString("Max-Age=1800"))));
    }

    @Test
    void loginWithWrongPasswordReturnsGeneric401() throws Exception {
        performRegister("alice", "alice@example.com", "password123", null)
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void loginWithUnknownUserReturnsSameGeneric401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ghost\",\"password\":\"password123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void loginWithMissingFieldsReturns400() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(get("/api/users/me").cookie(cookie))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/logout").cookie(cookie))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("SESSION_ID="),
                        containsString("Max-Age=0"))));
        mockMvc.perform(get("/api/users/me").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void logoutWithoutSessionIsIdempotent() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent());
    }

    @Test
    void protectedEndpointWithoutLoginReturns401() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void protectedEndpointWithUnknownSessionReturns401() throws Exception {
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("SESSION_ID", "unknown-session")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tamperedSessionCookieIsRejected() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        String value = cookie.getValue();
        char first = value.charAt(0);
        char replacement = first == 'A' ? 'B' : 'A';
        String tampered = replacement + value.substring(1);
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("SESSION_ID", tampered)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void loginIssuesFreshSessionIdAndInvalidatesPreExistingOne() throws Exception {
        performRegister("alice", "alice@example.com", "password123", null)
                .andExpect(status().isCreated());
        String fixedSessionId = "attacker-fixed-session-id";
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .cookie(new Cookie("SESSION_ID", fixedSessionId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie newCookie = extractAuthCookie(result);
        assertNotEquals(fixedSessionId, newCookie.getValue());
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("SESSION_ID", fixedSessionId)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me").cookie(newCookie))
                .andExpect(status().isOk());
    }

    @Test
    void loginRotatesSessionIdForExistingSession() throws Exception {
        Cookie firstSession = registerAndLogin("alice");
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .cookie(firstSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie secondSession = extractAuthCookie(result);
        assertNotEquals(firstSession.getValue(), secondSession.getValue());
        mockMvc.perform(get("/api/users/me").cookie(firstSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me").cookie(secondSession))
                .andExpect(status().isOk());
    }
}
