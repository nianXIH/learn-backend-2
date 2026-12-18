package com.zzyl.backend2.auth;

import com.zzyl.backend2.support.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CsrfProtectionTest extends ApiTestSupport {

    @Test
    void crossSiteWriteRequestIsRejected() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .header("Origin", "http://evil.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"csrf\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
    }

    @Test
    void crossSiteRefererWriteRequestIsRejected() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .header("Referer", "http://evil.example/attack")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"csrf\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
    }

    @Test
    void sameOriginWriteRequestIsAllowed() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .header("Origin", "http://localhost")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"ok\"}"))
                .andExpect(status().isCreated());
    }
}
