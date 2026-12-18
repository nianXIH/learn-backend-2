package com.zzyl.backend2.todo.controller;

import com.zzyl.backend2.support.ApiTestSupport;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.TodoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 数据库操作失败时，Todo 接口必须返回 500 INTERNAL_ERROR，不能伪造成功，
 * 响应不得泄露底层异常细节，数据库中也不能留下错误数据。
 *
 * <p>说明：测试用 @MockitoBean 替换 TodoRepository 模拟数据库访问异常，Repository.save/delete 不会真正访问数据库，
 * 因此测试中的 JDBC 断言用于确认失败路径没有额外写入或删除，并保留回归价值；
 * 真实数据库约束异常与事务回滚由 UserRepositoryConstraintTest 验证。</p>
 */
class TodoPersistenceFailureTest extends ApiTestSupport {

    @MockitoBean
    private TodoRepository todoRepository;

    private Long userId(String username) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = ?", Long.class, username);
    }

    private Long insertTodo(Long userId, String title) {
        jdbcTemplate.update("INSERT INTO todos (user_id, title, content, completed, created_at, updated_at) "
                + "VALUES (?, ?, ?, 0, NOW(6), NOW(6))", userId, title, "original content");
        return jdbcTemplate.queryForObject(
                "SELECT id FROM todos WHERE user_id = ? AND title = ?", Long.class, userId, title);
    }

    private int countTodos() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM todos", Integer.class);
        return count == null ? 0 : count;
    }

    @Test
    void createReturns500AndPersistsNothingWhenDatabaseWriteFails() throws Exception {
        String token = registerAndLogin("db_create_user");
        when(todoRepository.save(any(Todo.class)))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));

        mockMvc.perform(post("/api/todos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("title", "new todo", "content", "content"))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("jdbc connection refused"))));

        verify(todoRepository).save(any(Todo.class));
        assertEquals(0, countTodos());
    }

    @Test
    void listReturns500WhenDatabaseReadFails() throws Exception {
        String token = registerAndLogin("db_list_user");
        when(todoRepository.findByUserId(anyLong()))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));

        mockMvc.perform(get("/api/todos").header("Authorization", bearer(token)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("jdbc connection refused"))));
    }

    @Test
    void detailReturns500WhenDatabaseReadFails() throws Exception {
        String token = registerAndLogin("db_detail_user");
        Long userId = userId("db_detail_user");
        Long todoId = insertTodo(userId, "detail todo");
        when(todoRepository.findByIdAndUserId(todoId, userId))
                .thenThrow(new DataAccessResourceFailureException("jdbc connection refused"));

        mockMvc.perform(get("/api/todos/" + todoId).header("Authorization", bearer(token)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("jdbc connection refused"))));
    }

    @Test
    void updateReturns500AndKeepsOriginalRowWhenDatabaseWriteFails() throws Exception {
        String token = registerAndLogin("db_update_user");
        Long userId = userId("db_update_user");
        Long todoId = insertTodo(userId, "original title");

        Todo existing = new Todo();
        existing.setId(todoId);
        existing.setUserId(userId);
        existing.setTitle("original title");
        existing.setContent("original content");
        existing.setCompleted(false);
        existing.setCreatedAt(Instant.now());
        existing.setUpdatedAt(Instant.now());
        when(todoRepository.findByIdAndUserId(todoId, userId)).thenReturn(Optional.of(existing));
        when(todoRepository.save(any(Todo.class)))
                .thenThrow(new DataAccessResourceFailureException("update failed"));

        mockMvc.perform(patch("/api/todos/" + todoId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "changed title"))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"));

        verify(todoRepository).save(any(Todo.class));
        String storedTitle = jdbcTemplate.queryForObject(
                "SELECT title FROM todos WHERE id = ?", String.class, todoId);
        assertEquals("original title", storedTitle);
    }

    @Test
    void deleteReturns500AndKeepsRowWhenDatabaseWriteFails() throws Exception {
        String token = registerAndLogin("db_delete_user");
        Long userId = userId("db_delete_user");
        Long todoId = insertTodo(userId, "keep me");
        when(todoRepository.deleteByIdAndUserId(todoId, userId))
                .thenThrow(new DataAccessResourceFailureException("delete failed"));

        mockMvc.perform(delete("/api/todos/" + todoId).header("Authorization", bearer(token)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"));

        Integer remaining = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM todos WHERE id = ?", Integer.class, todoId);
        assertEquals(1, remaining);
    }
}
