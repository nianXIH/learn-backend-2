# Stage 0 + Stage 1（骨架与 TodoList 内存版）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 搭建 Spring Boot 3.5.16 项目骨架并实现分层的 TodoList CRUD API（内存仓储），含自动化测试与文档。

**Architecture:** Controller（HTTP/校验）→ TodoService（业务规则）→ TodoRepository 接口 → InMemoryTodoRepository（内存实现，阶段 2 可替换为 MyBatis-Plus 实现）。统一异常处理 `GlobalExceptionHandler` 输出 `{code, message, details?}` 错误体。

**Tech Stack:** Java 21、Maven、Spring Boot 3.5.16（web + validation + test）、JUnit 5、MockMvc。

**Spec:** `docs/superpowers/specs/2026-12-18-backend2-design.md`

## Global Constraints

- Java 21；Spring Boot 3.5.16；不使用 Lombok
- 包根：`com.zzyl.backend2`；源码在 `src/main/java`，测试在 `src/test/java`
- Controller 不写 SQL、不写业务规则；Service 不依赖 HTTP 对象；Repository 不决定业务流程
- 成功响应：裸资源 + 正确 HTTP 状态码；错误响应统一 `{code, message, details?}`
- 错误码：`VALIDATION_ERROR`(400)、`INVALID_REQUEST`(400)、`TODO_NOT_FOUND`(404)、`INTERNAL_ERROR`(500)
- 每个任务完成后 `mvn test` 必须通过

---

### Task 1: Spring Boot 项目骨架

**Files:**
- Modify: `pom.xml`
- Create: `src/main/resources/application.yml`
- Create: `src/main/java/com/zzyl/backend2/Backend2Application.java`
- Test: `src/test/java/com/zzyl/backend2/Backend2ApplicationTests.java`

**Interfaces:**
- Consumes: 无
- Produces: Spring Boot 上下文可启动；后续任务可直接添加组件并被扫描

- [ ] **Step 1: 更新 pom.xml（增加 Spring Boot parent 与依赖）**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.5.16</version>
        <relativePath/>
    </parent>

    <groupId>com.zzyl</groupId>
    <artifactId>backend2</artifactId>
    <version>1.0-SNAPSHOT</version>
    <name>backend2</name>
    <description>learn-backend round 2: Web basics and user domain</description>

    <properties>
        <java.version>21</java.version>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>

</project>
```

- [ ] **Step 2: 创建 application.yml**

```yaml
spring:
  application:
    name: backend2

server:
  port: 8080
```

- [ ] **Step 3: 创建主类与 contextLoads 测试**

`Backend2Application.java`:

```java
package com.zzyl.backend2;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class Backend2Application {

    public static void main(String[] args) {
        SpringApplication.run(Backend2Application.class, args);
    }
}
```

`Backend2ApplicationTests.java`:

```java
package com.zzyl.backend2;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class Backend2ApplicationTests {

    @Test
    void contextLoads() {
    }
}
```

- [ ] **Step 4: 运行骨架测试**

Run: `mvn -q test`
Expected: BUILD SUCCESS（1 个测试通过）

- [ ] **Step 5: 提交**

```bash
git add pom.xml src
git commit -m "chore: set up Spring Boot 3.5.16 project skeleton"
```

---

### Task 2: Todo 模型与内存仓储

**Files:**
- Create: `src/main/java/com/zzyl/backend2/todo/model/Todo.java`
- Create: `src/main/java/com/zzyl/backend2/todo/repository/TodoRepository.java`
- Create: `src/main/java/com/zzyl/backend2/todo/repository/InMemoryTodoRepository.java`
- Test: `src/test/java/com/zzyl/backend2/todo/repository/InMemoryTodoRepositoryTest.java`

**Interfaces:**
- Consumes: 无
- Produces: `Todo`（POJO：id/title/content/completed/createdAt/updatedAt + `copy()`）；`TodoRepository` 接口：`Todo save(Todo)`、`Optional<Todo> findById(Long)`、`List<Todo> findAll()`、`boolean deleteById(Long)`；`InMemoryTodoRepository` 实现（含 `clear()` 供测试使用）

- [ ] **Step 1: 先写失败的仓储测试**

`InMemoryTodoRepositoryTest.java`:

```java
package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryTodoRepositoryTest {

    private InMemoryTodoRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTodoRepository();
    }

    private Todo newTodo(String title) {
        Todo todo = new Todo();
        todo.setTitle(title);
        todo.setCreatedAt(Instant.now());
        todo.setUpdatedAt(Instant.now());
        return todo;
    }

    @Test
    void saveAssignsIncrementingIds() {
        Todo first = repository.save(newTodo("first"));
        Todo second = repository.save(newTodo("second"));
        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertTrue(second.getId() > first.getId());
    }

    @Test
    void saveReturnsDefensiveCopy() {
        Todo saved = repository.save(newTodo("original"));
        saved.setTitle("mutated outside");
        Todo loaded = repository.findById(saved.getId()).orElseThrow();
        assertEquals("original", loaded.getTitle());
    }

    @Test
    void findAllReturnsSortedById() {
        repository.save(newTodo("a"));
        repository.save(newTodo("b"));
        List<Todo> all = repository.findAll();
        assertEquals(2, all.size());
        assertTrue(all.get(0).getId() < all.get(1).getId());
    }

    @Test
    void deleteByIdReturnsWhetherRemoved() {
        Todo saved = repository.save(newTodo("x"));
        assertTrue(repository.deleteById(saved.getId()));
        assertFalse(repository.deleteById(saved.getId()));
        assertTrue(repository.findById(saved.getId()).isEmpty());
    }
}
```

- [ ] **Step 2: 运行测试确认编译失败（类型不存在）**

Run: `mvn -q test-compile`
Expected: 编译失败（Todo/TodoRepository/InMemoryTodoRepository 不存在）

- [ ] **Step 3: 创建 Todo.java**

```java
package com.zzyl.backend2.todo.model;

import java.time.Instant;

public class Todo {

    private Long id;
    private String title;
    private String content;
    private boolean completed;
    private Instant createdAt;
    private Instant updatedAt;

    public Todo() {
    }

    public Todo copy() {
        Todo copy = new Todo();
        copy.setId(this.id);
        copy.setTitle(this.title);
        copy.setContent(this.content);
        copy.setCompleted(this.completed);
        copy.setCreatedAt(this.createdAt);
        copy.setUpdatedAt(this.updatedAt);
        return copy;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
```

- [ ] **Step 4: 创建 TodoRepository.java 与 InMemoryTodoRepository.java**

`TodoRepository.java`:

```java
package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;

import java.util.List;
import java.util.Optional;

public interface TodoRepository {

    /** id 为 null 时创建并分配新 id，否则覆盖已有记录 */
    Todo save(Todo todo);

    Optional<Todo> findById(Long id);

    List<Todo> findAll();

    boolean deleteById(Long id);
}
```

`InMemoryTodoRepository.java`:

```java
package com.zzyl.backend2.todo.repository;

import com.zzyl.backend2.todo.model.Todo;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class InMemoryTodoRepository implements TodoRepository {

    private final Map<Long, Todo> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Todo save(Todo todo) {
        Todo stored = todo.copy();
        if (stored.getId() == null) {
            stored.setId(sequence.incrementAndGet());
        }
        store.put(stored.getId(), stored);
        return stored.copy();
    }

    @Override
    public Optional<Todo> findById(Long id) {
        return Optional.ofNullable(store.get(id)).map(Todo::copy);
    }

    @Override
    public List<Todo> findAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(Todo::getId))
                .map(Todo::copy)
                .toList();
    }

    @Override
    public boolean deleteById(Long id) {
        return store.remove(id) != null;
    }

    public void clear() {
        store.clear();
    }
}
```

- [ ] **Step 5: 运行测试**

Run: `mvn -q test -Dtest=InMemoryTodoRepositoryTest`
Expected: 4 个测试全部 PASS

- [ ] **Step 6: 提交**

```bash
git add src/main/java/com/zzyl/backend2/todo src/test/java/com/zzyl/backend2/todo
git commit -m "feat(todo): add Todo model and in-memory repository"
```

---

### Task 3: 通用错误类型与 TodoService

**Files:**
- Create: `src/main/java/com/zzyl/backend2/common/ErrorCode.java`
- Create: `src/main/java/com/zzyl/backend2/common/BusinessException.java`
- Create: `src/main/java/com/zzyl/backend2/todo/service/TodoService.java`
- Test: `src/test/java/com/zzyl/backend2/todo/service/TodoServiceTest.java`

**Interfaces:**
- Consumes: `Todo`、`TodoRepository`、`InMemoryTodoRepository`（Task 2）
- Produces: `ErrorCode` 枚举（`getStatus()` 返回 `HttpStatus`）；`BusinessException(ErrorCode, String)`；`TodoService`：`create(String,String)`、`findAll()`、`findById(Long)`、`update(Long,String,String,Boolean)`、`delete(Long)`

- [ ] **Step 1: 先写失败的 TodoService 测试**

`TodoServiceTest.java`:

```java
package com.zzyl.backend2.todo.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.InMemoryTodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TodoServiceTest {

    private TodoService todoService;

    @BeforeEach
    void setUp() {
        todoService = new TodoService(new InMemoryTodoRepository());
    }

    @Test
    void createAssignsIdAndDefaults() {
        Todo todo = todoService.create("Buy milk", "2 liters");
        assertNotNull(todo.getId());
        assertEquals("Buy milk", todo.getTitle());
        assertEquals("2 liters", todo.getContent());
        assertFalse(todo.isCompleted());
        assertNotNull(todo.getCreatedAt());
        assertNotNull(todo.getUpdatedAt());
    }

    @Test
    void findAllReturnsAllTodos() {
        todoService.create("a", null);
        todoService.create("b", null);
        List<Todo> todos = todoService.findAll();
        assertEquals(2, todos.size());
    }

    @Test
    void findByIdReturnsTodo() {
        Todo created = todoService.create("title", null);
        Todo found = todoService.findById(created.getId());
        assertEquals(created.getId(), found.getId());
        assertEquals("title", found.getTitle());
    }

    @Test
    void findByIdThrowsNotFound() {
        BusinessException ex = assertThrows(BusinessException.class, () -> todoService.findById(999L));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void updateChangesProvidedFieldsOnly() {
        Todo created = todoService.create("old", "old content");
        Todo updated = todoService.update(created.getId(), "new", null, true);
        assertEquals("new", updated.getTitle());
        assertEquals("old content", updated.getContent());
        assertTrue(updated.isCompleted());
        assertEquals(created.getCreatedAt(), updated.getCreatedAt());
        assertNotNull(updated.getUpdatedAt());
    }

    @Test
    void updateWithNoFieldsThrowsValidationError() {
        Todo created = todoService.create("t", null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(created.getId(), null, null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateWithBlankTitleThrowsValidationError() {
        Todo created = todoService.create("t", null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(created.getId(), "   ", null, null));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
    }

    @Test
    void updateMissingTodoThrowsNotFound() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.update(999L, "x", null, null));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void deleteRemovesTodo() {
        Todo created = todoService.create("t", null);
        todoService.delete(created.getId());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> todoService.findById(created.getId()));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void deleteMissingTodoThrowsNotFound() {
        BusinessException ex = assertThrows(BusinessException.class, () -> todoService.delete(999L));
        assertEquals(ErrorCode.TODO_NOT_FOUND, ex.getErrorCode());
    }
}
```

- [ ] **Step 2: 运行测试确认编译失败**

Run: `mvn -q test-compile`
Expected: 编译失败（TodoService/ErrorCode/BusinessException 不存在）

- [ ] **Step 3: 创建 ErrorCode 与 BusinessException**

`ErrorCode.java`:

```java
package com.zzyl.backend2.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST),
    TODO_NOT_FOUND(HttpStatus.NOT_FOUND),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
```

`BusinessException.java`:

```java
package com.zzyl.backend2.common;

public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
```

- [ ] **Step 4: 创建 TodoService.java**

```java
package com.zzyl.backend2.todo.service;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.todo.model.Todo;
import com.zzyl.backend2.todo.repository.TodoRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    public Todo create(String title, String content) {
        Instant now = Instant.now();
        Todo todo = new Todo();
        todo.setTitle(title);
        todo.setContent(content);
        todo.setCompleted(false);
        todo.setCreatedAt(now);
        todo.setUpdatedAt(now);
        return todoRepository.save(todo);
    }

    public List<Todo> findAll() {
        return todoRepository.findAll();
    }

    public Todo findById(Long id) {
        return todoRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.TODO_NOT_FOUND, "Todo " + id + " not found"));
    }

    public Todo update(Long id, String title, String content, Boolean completed) {
        if (title == null && content == null && completed == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "At least one of title, content, completed must be provided");
        }
        if (title != null && title.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "title must not be blank");
        }
        Todo todo = findById(id);
        if (title != null) {
            todo.setTitle(title);
        }
        if (content != null) {
            todo.setContent(content);
        }
        if (completed != null) {
            todo.setCompleted(completed);
        }
        todo.setUpdatedAt(Instant.now());
        return todoRepository.save(todo);
    }

    public void delete(Long id) {
        if (!todoRepository.deleteById(id)) {
            throw new BusinessException(ErrorCode.TODO_NOT_FOUND, "Todo " + id + " not found");
        }
    }
}
```

- [ ] **Step 5: 运行测试**

Run: `mvn -q test -Dtest=TodoServiceTest`
Expected: 10 个测试全部 PASS

- [ ] **Step 6: 提交**

```bash
git add src
git commit -m "feat(todo): add TodoService business rules and business error types"
```

---

### Task 4: HTTP 接口、DTO、统一异常处理

**Files:**
- Create: `src/main/java/com/zzyl/backend2/common/ErrorResponse.java`
- Create: `src/main/java/com/zzyl/backend2/common/GlobalExceptionHandler.java`
- Create: `src/main/java/com/zzyl/backend2/todo/model/TodoCreateRequest.java`
- Create: `src/main/java/com/zzyl/backend2/todo/model/TodoUpdateRequest.java`
- Create: `src/main/java/com/zzyl/backend2/todo/model/TodoResponse.java`
- Create: `src/main/java/com/zzyl/backend2/todo/controller/TodoController.java`
- Test: `src/test/java/com/zzyl/backend2/todo/controller/TodoControllerTest.java`

**Interfaces:**
- Consumes: `TodoService`（Task 3）、`ErrorCode`/`BusinessException`（Task 3）、`InMemoryTodoRepository.clear()`（Task 2）
- Produces: REST 端点 `POST/GET/PATCH/DELETE /api/todos`；错误体 `{code, message, details?}`

- [ ] **Step 1: 先写失败的 Controller 集成测试**

`TodoControllerTest.java`:

```java
package com.zzyl.backend2.todo.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zzyl.backend2.todo.repository.InMemoryTodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TodoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryTodoRepository todoRepository;

    @BeforeEach
    void reset() {
        todoRepository.clear();
    }

    private long createTodo(String title, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"content\":\"" + content + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    @Test
    void createTodoReturnsCreated() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Buy milk\",\"content\":\"2 liters\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Buy milk"))
                .andExpect(jsonPath("$.content").value("2 liters"))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createTodoWithoutTitleReturns400() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"no title\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("title"));
    }

    @Test
    void createTodoWithTooLongTitleReturns400() throws Exception {
        String longTitle = "a".repeat(101);
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + longTitle + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void createTodoWithMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void listTodosReturnsCreatedTodos() throws Exception {
        createTodo("first", "c1");
        createTodo("second", "c2");
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("first"))
                .andExpect(jsonPath("$[1].title").value("second"));
    }

    @Test
    void getTodoByIdReturnsTodo() throws Exception {
        long id = createTodo("detail", "content");
        mockMvc.perform(get("/api/todos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("detail"));
    }

    @Test
    void getMissingTodoReturns404() throws Exception {
        mockMvc.perform(get("/api/todos/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
    }

    @Test
    void getTodoWithInvalidIdTypeReturns400() throws Exception {
        mockMvc.perform(get("/api/todos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void patchTodoUpdatesProvidedFields() throws Exception {
        long id = createTodo("old", "old content");
        mockMvc.perform(patch("/api/todos/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new\",\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("new"))
                .andExpect(jsonPath("$.content").value("old content"))
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    void patchTodoWithEmptyBodyReturns400() throws Exception {
        long id = createTodo("t", null);
        mockMvc.perform(patch("/api/todos/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void patchMissingTodoReturns404() throws Exception {
        mockMvc.perform(patch("/api/todos/{id}", 999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
    }

    @Test
    void deleteTodoReturns204ThenGetReturns404() throws Exception {
        long id = createTodo("to delete", null);
        mockMvc.perform(delete("/api/todos/{id}", id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/todos/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteMissingTodoReturns404() throws Exception {
        mockMvc.perform(delete("/api/todos/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TODO_NOT_FOUND"));
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `mvn -q test -Dtest=TodoControllerTest`
Expected: FAIL（404/编译失败：Controller 与 DTO 尚未创建）

- [ ] **Step 3: 创建 DTO（TodoCreateRequest / TodoUpdateRequest / TodoResponse）**

`TodoCreateRequest.java`:

```java
package com.zzyl.backend2.todo.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TodoCreateRequest(
        @NotBlank(message = "title must not be blank")
        @Size(max = 100, message = "title must be at most 100 characters")
        String title,
        @Size(max = 1000, message = "content must be at most 1000 characters")
        String content
) {
}
```

`TodoUpdateRequest.java`:

```java
package com.zzyl.backend2.todo.model;

import jakarta.validation.constraints.Size;

public record TodoUpdateRequest(
        @Size(max = 100, message = "title must be at most 100 characters")
        String title,
        @Size(max = 1000, message = "content must be at most 1000 characters")
        String content,
        Boolean completed
) {
}
```

`TodoResponse.java`:

```java
package com.zzyl.backend2.todo.model;

import java.time.Instant;

public record TodoResponse(
        Long id,
        String title,
        String content,
        boolean completed,
        Instant createdAt,
        Instant updatedAt
) {

    public static TodoResponse from(Todo todo) {
        return new TodoResponse(
                todo.getId(),
                todo.getTitle(),
                todo.getContent(),
                todo.isCompleted(),
                todo.getCreatedAt(),
                todo.getUpdatedAt()
        );
    }
}
```

- [ ] **Step 4: 创建 ErrorResponse 与 GlobalExceptionHandler**

`ErrorResponse.java`:

```java
package com.zzyl.backend2.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, List<FieldError> details) {

    public static ErrorResponse of(ErrorCode code, String message) {
        return new ErrorResponse(code.name(), message, null);
    }

    public static ErrorResponse of(ErrorCode code, String message, List<FieldError> details) {
        return new ErrorResponse(code.name(), message, details);
    }

    public record FieldError(String field, String message) {
    }
}
```

`GlobalExceptionHandler.java`:

```java
package com.zzyl.backend2.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex) {
        ErrorCode code = ex.getErrorCode();
        return ResponseEntity.status(code.getStatus()).body(ErrorResponse.of(code, ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<ErrorResponse.FieldError> details = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> new ErrorResponse.FieldError(fieldError.getField(), fieldError.getDefaultMessage()))
                .toList();
        return ResponseEntity.status(ErrorCode.VALIDATION_ERROR.getStatus())
                .body(ErrorResponse.of(ErrorCode.VALIDATION_ERROR, "Request validation failed", details));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.status(ErrorCode.INVALID_REQUEST.getStatus())
                .body(ErrorResponse.of(ErrorCode.INVALID_REQUEST, "Malformed or unreadable request body"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.status(ErrorCode.INVALID_REQUEST.getStatus())
                .body(ErrorResponse.of(ErrorCode.INVALID_REQUEST, "Invalid parameter: " + ex.getName()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.getStatus())
                .body(ErrorResponse.of(ErrorCode.INTERNAL_ERROR, "Internal server error"));
    }
}
```

- [ ] **Step 5: 创建 TodoController.java**

```java
package com.zzyl.backend2.todo.controller;

import com.zzyl.backend2.todo.model.TodoCreateRequest;
import com.zzyl.backend2.todo.model.TodoResponse;
import com.zzyl.backend2.todo.model.TodoUpdateRequest;
import com.zzyl.backend2.todo.service.TodoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    @PostMapping
    public ResponseEntity<TodoResponse> create(@Valid @RequestBody TodoCreateRequest request) {
        TodoResponse created = TodoResponse.from(todoService.create(request.title(), request.content()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public List<TodoResponse> list() {
        return todoService.findAll().stream().map(TodoResponse::from).toList();
    }

    @GetMapping("/{id}")
    public TodoResponse get(@PathVariable Long id) {
        return TodoResponse.from(todoService.findById(id));
    }

    @PatchMapping("/{id}")
    public TodoResponse update(@PathVariable Long id, @Valid @RequestBody TodoUpdateRequest request) {
        return TodoResponse.from(todoService.update(id, request.title(), request.content(), request.completed()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        todoService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

- [ ] **Step 6: 运行全部测试**

Run: `mvn -q test`
Expected: BUILD SUCCESS，全部测试 PASS（13 个 Controller 测试 + 10 个 Service 测试 + 4 个 Repository 测试 + 1 个 contextLoads）

- [ ] **Step 7: 提交**

```bash
git add src
git commit -m "feat(todo): add REST endpoints with validation and unified error handling"
```

---

### Task 5: 文档（API 文档 + README）

**Files:**
- Create: `docs/api.md`
- Create: `README.md`

**Interfaces:**
- Consumes: Task 1–4 的接口与行为
- Produces: 可交付文档

- [ ] **Step 1: 写 docs/api.md**

包含：基础信息（BASE URL `http://localhost:8080`）、统一错误格式与错误码表、Todo 字段说明、5 个接口的请求/响应/错误示例。

- [ ] **Step 2: 写 README.md**

包含：项目简介、环境要求（Java 21、Maven 3.9+）、技术选型、项目结构与分层说明、启动方式（`mvn spring-boot:run`）、测试方式（`mvn test`）、API 文档链接、已知问题（内存存储重启丢失，等阶段 2 接入 MySQL）。

- [ ] **Step 3: 提交**

```bash
git add docs/api.md README.md
git commit -m "docs: add API documentation and README"
```

---

### Task 6: 最终验证与阶段 Tag

- [ ] **Step 1: 运行完整测试**

Run: `mvn -q test`
Expected: BUILD SUCCESS

- [ ] **Step 2: 打阶段 Tag**

```bash
git tag -a stage-1-todo-memory -m "Stage 1: TodoList CRUD with layered architecture (in-memory)"
git log --oneline --decorate
```
