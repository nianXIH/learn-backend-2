package com.zzyl.backend2.auth.controller;

import com.zzyl.backend2.support.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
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
    void loginReturnsUserAndSetsSignedHttpOnlyCookie() throws Exception {
        performRegister("alice", "alice@example.com", "password123", "Alice")
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("AUTH_COOKIE="),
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
    void logoutClearsCookieButStatelessCredentialRemainsValidUntilExpiry() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(get("/api/users/me").cookie(cookie))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/logout").cookie(cookie))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString("AUTH_COOKIE="),
                        containsString("Max-Age=0"))));
        // 签名 Cookie 无服务端状态，旧凭据在过期前仍然有效——这是该方案的已知撤销限制
        mockMvc.perform(get("/api/users/me").cookie(cookie))
                .andExpect(status().isOk());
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
    void protectedEndpointWithInvalidCookieReturns401() throws Exception {
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("AUTH_COOKIE", "not-a-valid-credential")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tamperedCookieIsRejected() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        String[] parts = cookie.getValue().split("\\.");
        String signature = parts[2];
        char original = signature.charAt(5);
        char replacement = original == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + parts[1] + "."
                + signature.substring(0, 5) + replacement + signature.substring(6);
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("AUTH_COOKIE", tampered)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void forgedUnsignedCookieIsRejected() throws Exception {
        // alg=none 的未签名 JWT，试图伪造 sub=1
        String unsigned = "eyJhbGciOiJub25lIn0.eyJzdWIiOiIxIn0.";
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("AUTH_COOKIE", unsigned)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
