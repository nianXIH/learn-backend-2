package com.zzyl.backend2.common;

import com.zzyl.backend2.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 网页静态资源无需登录即可访问，且包含注册/登录/资料/改密/待办等核心操作入口。
 */
class StaticPageTest extends ApiTestSupport {

    @Test
    void rootPathForwardsToIndexPageWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
    }

    @Test
    void indexPageIsServedWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("TodoList")))
                .andExpect(content().string(containsString("id=\"loginForm\"")))
                .andExpect(content().string(containsString("id=\"registerForm\"")))
                .andExpect(content().string(containsString("id=\"profileForm\"")))
                .andExpect(content().string(containsString("id=\"passwordForm\"")))
                .andExpect(content().string(containsString("id=\"todoCreateForm\"")))
                .andExpect(content().string(containsString("/js/app.js")));
    }

    @Test
    void stylesheetIsServedWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/css/style.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.valueOf("text/css")))
                .andExpect(content().string(containsString(".todo-item")));
    }

    @Test
    void scriptIsServedWithoutAuthenticationAndCallsProtectedApis() throws Exception {
        mockMvc.perform(get("/js/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.valueOf("text/javascript")))
                .andExpect(content().string(containsString("/api/auth/login")))
                .andExpect(content().string(containsString("/api/todos")))
                .andExpect(content().string(containsString("Authorization")))
                .andExpect(content().string(containsString("Bearer")));
    }
}
