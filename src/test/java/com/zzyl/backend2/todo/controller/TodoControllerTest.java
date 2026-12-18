package com.zzyl.backend2.todo.controller;

import com.zzyl.backend2.support.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TodoControllerTest extends ApiTestSupport {

    private long createTodo(Cookie cookie, String title, String content) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        if (content != null) {
            payload.put("content", content);
        }
        MvcResult result = mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long userId(Cookie cookie) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users/me").cookie(cookie))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void createTodoReturnsCreatedForCurrentUser() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        long aliceId = userId(cookie);
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Buy milk\",\"content\":\"2 liters\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.userId").value(aliceId))
                .andExpect(jsonPath("$.title").value("Buy milk"))
                .andExpect(jsonPath("$.content").value("2 liters"))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createTodoWithoutTitleReturns400() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"no title\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("title"));
    }

    @Test
    void createTodoWithTooLongTitleReturns400() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        String longTitle = "a".repeat(101);
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + longTitle + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void createTodoWithMalformedJsonReturns400() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(post("/api/todos")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void listTodosReturnsOnlyCurrentUsersTodos() throws Exception {
        Cookie alice = registerAndLogin("alice");
        createTodo(alice, "alice-first", "c1");
        createTodo(alice, "alice-second", "c2");
        Cookie bob = registerAndLogin("bob");
        createTodo(bob, "bob-only", "c3");

        mockMvc.perform(get("/api/todos").cookie(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("alice-first"))
                .andExpect(jsonPath("$[1].title").value("alice-second"));
        mockMvc.perform(get("/api/todos").cookie(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("bob-only"));
    }

    @Test
    void getTodoByIdReturnsTodo() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        long id = createTodo(cookie, "detail", "content");
        mockMvc.perform(get("/api/todos/{id}", id).cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("detail"));
    }

    @Test
    void getMissingTodoReturns404() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(get("/api/todos/{id}", 999).cookie(cookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
    }

    @Test
    void getTodoWithInvalidIdTypeReturns400() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(get("/api/todos/abc").cookie(cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void getOtherUsersTodoReturns404() throws Exception {
        Cookie alice = registerAndLogin("alice");
        long id = createTodo(alice, "secret", null);
        Cookie bob = registerAndLogin("bob");
        mockMvc.perform(get("/api/todos/{id}", id).cookie(bob))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
        mockMvc.perform(get("/api/todos/{id}", id).cookie(alice))
                .andExpect(status().isOk());
    }

    @Test
    void patchTodoUpdatesProvidedFields() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        long id = createTodo(cookie, "old", "old content");
        mockMvc.perform(patch("/api/todos/{id}", id)
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new\",\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("new"))
                .andExpect(jsonPath("$.content").value("old content"))
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    void patchTodoWithEmptyBodyReturns400() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        long id = createTodo(cookie, "t", null);
        mockMvc.perform(patch("/api/todos/{id}", id)
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void patchMissingTodoReturns404() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(patch("/api/todos/{id}", 999)
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
    }

    @Test
    void patchOtherUsersTodoReturns404AndLeavesItUnchanged() throws Exception {
        Cookie alice = registerAndLogin("alice");
        long id = createTodo(alice, "alice-todo", "original");
        Cookie bob = registerAndLogin("bob");
        mockMvc.perform(patch("/api/todos/{id}", id)
                        .cookie(bob)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"hacked\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
        mockMvc.perform(get("/api/todos/{id}", id).cookie(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("alice-todo"));
    }

    @Test
    void deleteTodoReturns204ThenGetReturns404() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        long id = createTodo(cookie, "to delete", null);
        mockMvc.perform(delete("/api/todos/{id}", id).cookie(cookie))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/todos/{id}", id).cookie(cookie))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteMissingTodoReturns404() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(delete("/api/todos/{id}", 999).cookie(cookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
    }

    @Test
    void deleteOtherUsersTodoReturns404AndLeavesItIntact() throws Exception {
        Cookie alice = registerAndLogin("alice");
        long id = createTodo(alice, "alice-todo", null);
        Cookie bob = registerAndLogin("bob");
        mockMvc.perform(delete("/api/todos/{id}", id).cookie(bob))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
        mockMvc.perform(get("/api/todos/{id}", id).cookie(alice))
                .andExpect(status().isOk());
    }

    @Test
    void loggedOutSessionCannotAccessTodos() throws Exception {
        Cookie cookie = registerAndLogin("alice");
        mockMvc.perform(post("/api/auth/logout").cookie(cookie))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/todos").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
