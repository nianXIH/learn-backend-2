# 阶段二（MySQL 持久化、用户域与基础 Session 认证）设计文档

- 日期：2026-12-18
- 状态：已确认
- 依据：《2-电商基础.md》第二阶段要求（现行《2-后端基础.md》的数据库、TodoList 与网页登录要求延续该内容）+ 总体设计 `docs/superpowers/specs/2026-12-18-backend2-design.md`

## 1. 范围

1. Todo 从内存存储迁移到 MySQL（MyBatis-Plus 实现 `TodoRepository`）
2. 用户域：注册、登录、退出、查询/修改基本信息、修改密码
3. 基础 Session 认证：服务端内存会话 + HttpOnly Cookie（随机 Session ID）
4. Todo 归属当前用户：userId 只来自认证上下文，越权访问不可见（404）
5. 数据库迁移脚本（Flyway）、Docker Compose MySQL、测试与文档

## 2. 基础设施

- 依赖：`mybatis-plus-spring-boot3-starter 3.5.19`、`mysql-connector-j`（runtime）、`flyway-core` + `flyway-mysql`、`spring-security-crypto`（仅 BCrypt）
- `compose.yaml`：镜像固定为本地已验证 digest（MySQL 8.0.46），端口 `3308:3306`，库 `backend2`，本地开发凭据，命名数据卷，healthcheck
- 配置分离：`application.yml` 通过环境变量读取数据库配置（本地开发默认值），无生产凭据入库
- 迁移脚本 `db/migration/V1__init_schema.sql`（Flyway 应用启动自动执行）

### 表结构

- `users`：id BIGINT PK AUTO_INCREMENT；username VARCHAR(50) NOT NULL UNIQUE；email VARCHAR(100) NOT NULL UNIQUE；nickname VARCHAR(50)；password_hash VARCHAR(100) NOT NULL；status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'；created_at / updated_at DATETIME(6) NOT NULL
- `todos`：id BIGINT PK AUTO_INCREMENT；user_id BIGINT NOT NULL（索引 `idx_todos_user_id`，外键 → users.id）；title VARCHAR(100) NOT NULL；content VARCHAR(1000)；completed TINYINT(1) NOT NULL DEFAULT 0；created_at / updated_at DATETIME(6) NOT NULL

## 3. 用户域与认证 API

| 方法 | 路径 | 说明 | 登录 |
|---|---|---|---|
| POST | `/api/auth/register` | 注册（username/email/password/nickname） | 否 |
| POST | `/api/auth/login` | 登录（username/password），成功签发会话 Cookie | 否 |
| POST | `/api/auth/logout` | 退出（销毁会话 + 清 Cookie，幂等） | 否 |
| GET | `/api/users/me` | 查询自己的信息 | 是 |
| PATCH | `/api/users/me` | 修改 email / nickname（至少一项） | 是 |
| PUT | `/api/users/me/password` | 修改密码（currentPassword/newPassword） | 是 |

- 注册：DTO 校验（username 3~50 字母数字下划线、password 8~72、email 合法）→ 查重（`USERNAME_TAKEN` / `EMAIL_TAKEN` 409）→ BCrypt 散列 → 入库（`DuplicateKeyException` 兜底转 409）→ 返回 `UserResponse`（不含 passwordHash）
- 登录：用户不存在/密码错误统一 `401 INVALID_CREDENTIALS` 且 message 相同；用户不存在时仍做一次 BCrypt 比较；日志只记录 username，不记录密码/凭据
- 会话：`SessionAuthService` 内存 `ConcurrentHashMap`；Session ID = `SecureRandom` 32 字节 Base64URL；TTL 30 分钟（`app.session.ttl`）；Clock 可注入；每次请求校验会话存在、未过期、用户存在且 `ACTIVE`
- Cookie：`SESSION_ID`，`HttpOnly`、`SameSite=Strict`、`Path=/`、`Max-Age=ttl`，`Secure` 由 `app.session.cookie-secure` 配置（本地 http 默认 false）
- 身份上下文：`common.security.CurrentUser(Long id)` + `CurrentUserArgumentResolver`（从 Cookie 解析，未登录抛 `401 UNAUTHORIZED`）；Controller 声明 `CurrentUser` 参数即受保护

## 4. Todo 改造

- `Todo` 增加 `userId` 与 MyBatis-Plus 注解（`@TableName("todos")`、`@TableId(AUTO)`）
- `TodoRepository` 接口：`save` / `findByIdAndUserId` / `findByUserId` / `deleteByIdAndUserId`；实现 `MyBatisPlusTodoRepository`（`TodoMapper`）；删除 `InMemoryTodoRepository`
- 所有 `/api/todos/**` 需要登录；创建时 userId 取自 `CurrentUser`，忽略请求体；查询/更新/删除均带 `user_id` 条件，查不到统一 `404 TODO_NOT_FOUND`（不泄露他人资源是否存在）
- `TodoResponse` 增加 `userId`
- 模块依赖方向：todo → common；auth → user；user 不依赖 todo；todo 不依赖 user

### 错误码新增

`UNAUTHORIZED`(401)、`INVALID_CREDENTIALS`(401)、`ACCOUNT_DISABLED`(401)、`USERNAME_TAKEN`(409)、`EMAIL_TAKEN`(409)、`USER_ALREADY_EXISTS`(409)、`INVALID_CURRENT_PASSWORD`(400)

## 5. 测试策略

- 单元：`TodoServiceTest`（Mockito）、`UserServiceTest`（Mockito + 真实 BCrypt）、`SessionAuthServiceTest`（可变 Clock 测过期）
- 集成（@SpringBootTest + MockMvc + MySQL，@BeforeEach 清表）：
  - `AuthControllerTest`：注册/登录/退出、重复用户名/邮箱、非法参数、统一 401、退出后会话失效、未登录 401
  - `UserControllerTest`：me 查询、资料修改、邮箱冲突 409、改密码（旧密码错 400、成功后旧密码失效新密码可登录）
  - `TodoControllerTest`：未登录 401、登录后 CRUD、列表隔离、越权访问/修改/删除他人 Todo → 404
- 数据库约束与事务：`UserRepositoryConstraintTest`（直接插重复 username/email 触发 `DuplicateKeyException`；`TransactionTemplate` 异常回滚）
- 重启持久化：`PersistenceRestartTest`（两次独立启动 Spring context，第一次写入关闭后第二次可读出）

## 6. Git 提交节奏

1. `chore: add MySQL, MyBatis-Plus and Flyway infrastructure`
2. `feat(user): add registration, login, session auth and profile APIs`
3. `feat(todo): persist todos in MySQL scoped to current user`
4. `test: cover auth, authorization, DB constraints and restart persistence`
5. `docs: update API documentation and README for stage 2`
6. tag `stage-2-user-mysql`
