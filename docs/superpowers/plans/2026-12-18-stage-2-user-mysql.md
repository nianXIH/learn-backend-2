# Stage 2（MySQL 持久化、用户域与基础 Session 认证）实施计划

> **For agentic workers:** Execute task-by-task, verify with `mvn -ntp test` after each task, commit per task.

**Goal:** Todo 迁移到 MySQL，新增用户域（注册/登录/退出/资料/改密）与基础 Session 认证，Todo 归属当前用户并隔离越权访问。

**Architecture:** Controller → Service → Repository 接口 → MyBatis-Plus 实现 → MySQL。认证：`SessionAuthService`（内存会话 Map） + HttpOnly Cookie + `CurrentUser` 参数解析器。Todo 只依赖 `common.security.CurrentUser`，不依赖 user 模块。

**Tech Stack:** Spring Boot 3.5.16、MyBatis-Plus 3.5.19、Flyway、MySQL 8.0（Docker Compose 3308）、spring-security-crypto（BCrypt）、JUnit5/MockMvc/Mockito。

**Spec:** `docs/superpowers/specs/2026-12-18-stage-2-user-mysql-design.md`

## Global Constraints

- 包根 `com.zzyl.backend2`；错误响应体 `{code, message, details?}`；错误码见 spec
- 密码只存 BCrypt 散列；日志不得记录明文密码/凭据
- 所有 /api/todos/** 与 /api/users/me 必须登录（Cookie `SESSION_ID`）
- 越权访问他人 Todo 统一 `404 TODO_NOT_FOUND`
- 测试需 MySQL 已通过 `docker compose up -d` 启动（localhost:3308，库 backend2）
- 不 push 远程；保持本地分任务提交

---

### Task 1: 数据库基础设施

**Files:**
- Modify: `pom.xml`
- Create: `compose.yaml`
- Modify: `src/main/resources/application.yml`
- Create: `src/main/resources/db/migration/V1__init_schema.sql`

**Steps:**
- [ ] pom 增加依赖：`com.baomidou:mybatis-plus-spring-boot3-starter:3.5.19`、`com.mysql:mysql-connector-j`(runtime)、`org.flywaydb:flyway-core`、`org.flywaydb:flyway-mysql`、`org.springframework.security:spring-security-crypto`
- [ ] compose.yaml：`mysql:8.0@sha256:7dcddc01f13bab2f15cde676d44d01f61fc9f99fe7785e86196dfc07d358ae2b`，容器名 backend2-mysql，环境 `MYSQL_DATABASE=backend2 MYSQL_USER=backend2 MYSQL_PASSWORD=backend2_pass MYSQL_ROOT_PASSWORD=root_local_dev`，端口 `3308:3306`，卷 `backend2_mysql_data:/var/lib/mysql`，healthcheck（mysqladmin ping）
- [ ] application.yml：datasource url `jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3308}/${DB_NAME:backend2}?sslMode=DISABLED&allowPublicKeyRetrieval=true&characterEncoding=utf8`，username/password 环境变量默认 backend2/backend2_pass；flyway enabled；mybatis-plus `map-underscore-to-camel-case: true`；`app.session`（ttl 30m, cookie-name SESSION_ID, cookie-secure false）；logging 对两个 mapper 包 debug 以观察 SQL
- [ ] V1__init_schema.sql：建 users（uk_users_username/uk_users_email）与 todos（idx_todos_user_id、fk_todos_user）表，utf8mb4/InnoDB
- [ ] `docker compose up -d` 并等待 healthy；`docker compose ps` 验证
- [ ] `mvn -ntp test`（旧测试仍通过，Flyway 完成建表）
- [ ] Commit: `chore: add MySQL, MyBatis-Plus and Flyway infrastructure`

---

### Task 2: 用户域 + Session 认证

**Files:**
- Modify: `src/main/java/com/zzyl/backend2/common/ErrorCode.java`（新增 UNAUTHORIZED / INVALID_CREDENTIALS / ACCOUNT_DISABLED / USERNAME_TAKEN / EMAIL_TAKEN / USER_ALREADY_EXISTS / INVALID_CURRENT_PASSWORD）
- Create: `common/security/CurrentUser.java`（record Long id）
- Create: `user/model/User.java`（@TableName("users")，@TableId(AUTO)，含 isActive()）
- Create: `user/model/RegisterRequest.java`（username 3-50 字母数字下划线；email @Email；password 8-72；nickname ≤50）
- Create: `user/model/LoginRequest.java`、`UpdateProfileRequest.java`、`ChangePasswordRequest.java`、`UserResponse.java`
- Create: `user/mapper/UserMapper.java`（@Mapper extends BaseMapper<User>）
- Create: `user/repository/UserRepository.java`（findById/findByUsername/findByEmail/save）
- Create: `user/repository/MyBatisPlusUserRepository.java`（save 捕获 DuplicateKeyException → USERNAME_TAKEN/EMAIL_TAKEN/USER_ALREADY_EXISTS）
- Create: `user/config/PasswordConfig.java`（BCryptPasswordEncoder bean）
- Create: `user/service/UserService.java`（register/authenticate/getById/updateProfile/changePassword；不存在的用户也做 dummy BCrypt matches；统一 401 INVALID_CREDENTIALS）
- Create: `auth/SessionProperties.java`（@ConfigurationProperties app.session）
- Create: `auth/SessionAuthService.java`（createSession/authenticate/destroy；SecureRandom 32 字节 Base64URL；TTL；Clock 可注入；校验用户存在且 ACTIVE）
- Create: `auth/SessionCookies.java`（extractSessionId/create/expired：HttpOnly、SameSite=Strict、Path=/、Max-Age）
- Create: `auth/CurrentUserArgumentResolver.java`（解析 CurrentUser 参数，未登录抛 BusinessException(UNAUTHORIZED)）
- Create: `auth/WebMvcConfig.java`（@EnableConfigurationProperties(SessionProperties) + 注册 resolver）
- Create: `auth/controller/AuthController.java`（POST /api/auth/register、/login、/logout）
- Create: `user/controller/UserController.java`（GET/PATCH /api/users/me、PUT /api/users/me/password）
- Test: `auth/SessionAuthServiceTest.java`（MutableClock：创建可认证、过期拒绝、销毁拒绝、用户禁用/不存在拒绝、未知会话拒绝）
- Test: `user/service/UserServiceTest.java`（Mockito + BCryptPasswordEncoder(4)：注册散列与默认值、重复用户名/邮箱、登录成功/密码错/不存在用户/禁用用户、资料更新、改密）
- Test: `auth/AuthControllerTest.java`（集成：注册 201 无 passwordHash；重复 409；非法 400；登录 200 + Set-Cookie(HttpOnly, SameSite=Strict, SESSION_ID)；密码错与不存在用户同为 401 INVALID_CREDENTIALS；退出后旧 Cookie 访问 401；未登录 me 401）
- Test: `user/UserControllerTest.java`（集成：me；PATCH 资料；邮箱被占用 409；改密旧密码错 400；改密成功后旧密码登录 401、新密码 200；{} → 400）
- [ ] Commit: `feat(user): add registration, login, session auth and profile APIs`

---

### Task 3: Todo 改造 + 越权隔离 + 剩余测试

**Files:**
- Modify: `todo/model/Todo.java`（+userId、@TableName("todos")、@TableId(AUTO)）
- Modify: `todo/model/TodoResponse.java`（+userId）
- Modify: `todo/repository/TodoRepository.java`（save/findByIdAndUserId/findByUserId/deleteByIdAndUserId）
- Create: `todo/mapper/TodoMapper.java`（@Mapper extends BaseMapper<Todo>）
- Create: `todo/repository/MyBatisPlusTodoRepository.java`
- Delete: `todo/repository/InMemoryTodoRepository.java`、`src/test/.../InMemoryTodoRepositoryTest.java`
- Modify: `todo/service/TodoService.java`（所有方法带 userId）
- Modify: `todo/controller/TodoController.java`（所有方法加 CurrentUser 参数）
- Rewrite: `src/test/.../todo/service/TodoServiceTest.java`（Mockito）
- Rewrite: `src/test/.../todo/controller/TodoControllerTest.java`（集成：未登录 401；登录后 CRUD；列表隔离；越权 GET/PATCH/DELETE → 404；原有错误路径；退出后旧 cookie 401）
- Create: `user/repository/UserRepositoryConstraintTest.java`（重复 username/email 直接 insert → DuplicateKeyException；TransactionTemplate 抛异常回滚验证）
- Create: `PersistenceRestartTest.java`（SpringApplicationBuilder web NONE 两次启动 context，写入关闭后第二次可读出）
- [ ] 运行完整 `mvn -ntp test` 全部通过
- [ ] Commit: `feat(todo): persist todos in MySQL scoped to current user`
- [ ] Commit: `test: cover authorization boundaries, DB constraints and restart persistence`（如与上一提交合并亦可，按实际文件拆分）

---

### Task 4: 文档与收尾

**Files:**
- Modify: `docs/api.md`（认证/用户接口、Todo 需登录、userId 字段、错误码更新）
- Modify: `README.md`（阶段二进度、结构、MySQL 说明与选型、compose 使用、测试说明、已知问题）
- [ ] `mvn -ntp test` 最终全量通过
- [ ] Commit: `docs: update API documentation and README for stage 2`
- [ ] Tag: `stage-2-user-mysql`
