package com.zzyl.backend2.common;

import com.zzyl.backend2.support.ApiTestSupport;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 全局异常处理回归：不存在的静态资源（如 /favicon.ico）应返回 404 而不是 500 */
class GlobalExceptionHandlerTest extends ApiTestSupport {

    @Test
    void unknownPathLikeFaviconReturns404InsteadOf500() throws Exception {
        mockMvc.perform(get("/favicon.ico"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
