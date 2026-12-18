package com.zzyl.backend2;

import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.service.TodoService;
import com.zzyl.backend2.user.model.User;
import com.zzyl.backend2.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PersistenceRestartTest {

    private static final String USERNAME = "restart_user";
    private static final String EMAIL = "restart_user@example.com";

    private ConfigurableApplicationContext startContext() {
        return new SpringApplicationBuilder(Backend2Application.class)
                .web(WebApplicationType.NONE)
                .run("--spring.main.banner-mode=off", "--logging.level.root=WARN",
                        "--app.auth.token.secret=test-only-token-secret-0123456789abcdef0123456789abcdef");
    }

    @Test
    void userAndTodoSurviveApplicationRestart() {
        long userId;
        long todoId;
        try (ConfigurableApplicationContext first = startContext()) {
            JdbcTemplate jdbc = first.getBean(JdbcTemplate.class);
            jdbc.update("DELETE FROM todos WHERE user_id IN (SELECT id FROM users WHERE username = ?)", USERNAME);
            jdbc.update("DELETE FROM users WHERE username = ? OR email = ?", USERNAME, EMAIL);

            User user = first.getBean(UserService.class)
                    .register(USERNAME, EMAIL, "password123", "Restart");
            userId = user.getId();
            assertNotNull(userId);

            Todo todo = first.getBean(TodoService.class)
                    .create(userId, "survives restart", "persisted in mysql");
            todoId = todo.getId();
            assertNotNull(todoId);
        }

        try (ConfigurableApplicationContext second = startContext()) {
            User loaded = second.getBean(UserService.class).getById(userId);
            assertEquals(USERNAME, loaded.getUsername());
            assertEquals(EMAIL, loaded.getEmail());

            Todo loadedTodo = second.getBean(TodoService.class).findById(userId, todoId);
            assertEquals("survives restart", loadedTodo.getTitle());
            assertEquals("persisted in mysql", loadedTodo.getContent());
            assertEquals(userId, loadedTodo.getUserId());
        }
    }
}
