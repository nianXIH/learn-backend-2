# learn-backend 第二轮：Web 基础与用户域

基于 Spring Boot 的后端练习项目，按考核文档分阶段实现：TodoList 分层 CRUD → MySQL 持久化与用户域 → 签名 Cookie / Session / Token 认证方案实验。

## 当前进度

- [x] 阶段一：TodoList CRUD（内存版，分层架构）
- [x] 阶段二：Todo 接入 MySQL + 用户注册/登录/权限 + Todo 归属用户
- [ ] 阶段三：认证方案渐进实验（签名 Cookie → Cookie + Session → Token）

## 环境要求

- JDK 21+
- Maven 3.9+
- Docker（含 Docker Compose），用于启动 MySQL

## 技术选型

| 项目 | 选择 | 说明 |
|---|---|---|
| 语言/构建 | Java 21 / Maven | |
| Web 框架 | Spring Boot 3.5.16 | `spring-boot-starter-web` |
| 参数校验 | `spring-boot-starter-validation` | Jakarta Bean Validation |
| 测试 | JUnit 5 + MockMvc + Mockito | `spring-boot-starter-test` |
| 数据访问 | MyBatis-Plus 3.5.19 | `BaseMapper` + `LambdaQueryWrapper`，Repository 接口隔离实现 |
| 数据库 | MySQL 8.0（Docker Compose） | 本地映射 `3308:3306`，库名 `backend2` |
| 数据库迁移 | Flyway | `db/migration/V1__init_schema.sql`，应用启动自动执行 |
| 密码散列 | `spring-security-crypto`（BCrypt） | 仅引入加密模块，未引入完整 Spring Security |
| 会话认证 | 基础 Session（服务端内存会话 + HttpOnly Cookie） | 阶段三在此基线上做方案实验 |

## 本地启动

### 1. 启动 MySQL（Docker Compose）

```bash
docker compose up -d
docker compose ps   # 等待 backend2-mysql 状态变为 healthy
```

- 容器：`backend2-mysql`（镜像 digest 固定在 `compose.yaml`，实际为 MySQL 8.0.46）
- 端口：本机 `3308` → 容器 `3306`（避开本机 3306 已有 MySQL；若 3308 也被占用可自行修改 `compose.yaml` 与 `DB_PORT`）
- 数据库：`backend2`；本地开发账号/密码见 `compose.yaml`（仅用于本地，生产环境不得复用）
- 数据卷：`backend2_mysql_data`（命名卷，容器重建数据仍保留）

停止与清理：

```bash
docker compose down       # 停止并移除容器，保留数据卷
docker compose down -v    # 连同数据卷一起删除（清空全部数据，慎用）
```

### 2. 启动应用

```bash
mvn spring-boot:run
```

服务默认监听 `http://localhost:8080`，启动时 Flyway 自动执行数据库迁移建表。

数据库连接可通过环境变量覆盖（默认值为本地开发配置）：

| 环境变量 | 默认值 |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `3308` |
| `DB_NAME` | `backend2` |
| `DB_USERNAME` | `backend2` |
| `DB_PASSWORD` | `backend2_pass` |

其他会话配置（`application.yml` 的 `app.session`）：

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `app.session.ttl` | `30m` | 会话有效期 |
| `app.session.cookie-name` | `SESSION_ID` | 会话 Cookie 名称 |
| `app.session.cookie-secure` | `false` | 是否要求 HTTPS（本地 http 为 false） |

## 项目结构

```text
src/main/java/com/zzyl/backend2
├── Backend2Application.java          # 启动类
├── common/                           # 通用错误处理与安全上下文
│   ├── ErrorCode.java                # 错误码与 HTTP 状态码映射
│   ├── BusinessException.java        # 业务异常
│   ├── ErrorResponse.java            # 统一错误响应体
│   ├── GlobalExceptionHandler.java   # @RestControllerAdvice 统一异常处理
│   └── security/
│       └── CurrentUser.java          # 当前登录用户上下文（record Long id）
├── auth/                             # 认证模块：会话、Cookie、参数解析、认证接口
│   ├── SessionProperties.java        # app.session 配置绑定
│   ├── SessionAuthService.java       # 内存会话：签发/校验/销毁，TTL，Clock 可注入
│   ├── SessionCookies.java           # Cookie 读取与构造（HttpOnly/SameSite/Path/Max-Age）
│   ├── CurrentUserArgumentResolver.java # 解析 CurrentUser 参数，未登录抛 401
│   ├── WebMvcConfig.java             # 注册参数解析器
│   ├── ClockConfig.java              # Clock bean（便于测试替换）
│   └── controller/
│       └── AuthController.java       # 注册/登录/退出
├── user/                             # 用户模块（不依赖 todo）
│   ├── config/PasswordConfig.java    # BCryptPasswordEncoder bean
│   ├── controller/UserController.java # 查询/修改自己信息、修改密码
│   ├── service/UserService.java      # 注册/登录校验/资料/改密业务规则
│   ├── repository/
│   │   ├── UserRepository.java       # 仓储接口
│   │   └── MyBatisPlusUserRepository.java # MyBatis-Plus 实现，唯一约束兜底转 409
│   ├── mapper/UserMapper.java        # BaseMapper<User>
│   └── model/                        # User 实体与请求/响应 DTO
└── todo/                             # Todo 模块（不依赖 user，仅依赖 common）
    ├── controller/TodoController.java
    ├── service/TodoService.java      # 所有操作按 userId 隔离
    ├── repository/
    │   ├── TodoRepository.java       # 按用户归属的仓储接口
    │   └── MyBatisPlusTodoRepository.java
    ├── mapper/TodoMapper.java        # BaseMapper<Todo>
    └── model/                        # Todo 实体（@TableName/@TableId）与 DTO

src/main/resources
├── application.yml                   # 数据源/Flyway/MyBatis-Plus/会话配置
└── db/migration/V1__init_schema.sql  # users、todos 建表脚本（唯一约束、索引、外键）
```

### 分层与解耦

```text
HTTP 请求
   ↓
Controller（@Valid 参数校验；声明 CurrentUser 参数 = 需要登录）
   ↓
Service（业务规则：默认值、时间戳、归属校验、404/409/401 判定）
   ↓
Repository 接口
   ↓
MyBatis-Plus 实现（Mapper → MySQL）
```

- Controller 不包含业务规则，也不接触数据访问实现；Service 只依赖 Repository 接口与领域模型
- 阶段一的内存实现 `InMemoryTodoRepository` 已替换为 `MyBatisPlusTodoRepository`，`TodoService` 面向接口无感知存储切换
- 模块依赖方向：`todo → common`；`auth → user`；`user` 不依赖 `todo`；`todo` 不依赖 `user`（只使用 `common.security.CurrentUser`）
- Todo 的 `userId` 只来自认证上下文，不信任请求体；查询/更新/删除均带 `user_id` 条件，越权与不存在统一返回 `404 TODO_NOT_FOUND`
- 数据库层用唯一约束（`uk_users_username`、`uk_users_email`）兜底并发注册冲突，仓储层将 `DuplicateKeyException` 转为业务 `409`

### 认证说明（阶段二基线）

- 登录成功：生成 32 字节 `SecureRandom` 随机数并 Base64URL 编码作为 Session ID，保存在服务端内存 `ConcurrentHashMap` 中（含用户 id 与过期时间），通过 `Set-Cookie: SESSION_ID=...; HttpOnly; SameSite=Strict; Path=/; Max-Age=1800` 下发
- 每次请求：`CurrentUserArgumentResolver` 从 Cookie 取 Session ID，校验会话存在、未过期、用户存在且 `ACTIVE`，否则抛出 `401 UNAUTHORIZED`
- 密码仅保存 BCrypt 散列；登录失败不区分“用户不存在”与“密码错误”（且对不存在用户同样执行一次 BCrypt 比较，避免账号枚举与时序泄露）
- 退出登录销毁服务端会话并清空 Cookie；会话保存在单实例内存，重启后失效（阶段三将对比签名 Cookie / Session / Token 方案）

## 测试

先确保 MySQL 已启动（`docker compose up -d`），然后：

```bash
mvn test
```

当前共 77 个测试，全部通过：

- `SessionAuthServiceTest`（6 个，可控 Clock）：创建可认证、过期拒绝、销毁拒绝、未知/空会话拒绝、用户禁用/不存在拒绝
- `UserServiceTest`（13 个，Mockito + 真实 BCrypt）：注册散列与默认值、重复用户名/邮箱、登录成功/密码错/不存在用户/禁用用户、资料更新与空更新、邮箱占用、改密旧密码错/同密码拒绝
- `TodoServiceTest`（10 个，Mockito）：创建归属用户、列表/查询按用户过滤、部分更新、空更新/空白标题 400、404 场景、删除
- `AuthControllerTest`（12 个，MockMvc + 真实 MySQL）：注册 201 不含散列、重复 409、非法参数 400、登录 200 + Cookie 属性（HttpOnly/SameSite=Strict/Max-Age）、统一 401、退出后旧 Cookie 失效、未登录/未知会话 401
- `UserControllerTest`（12 个）：me 查询、PATCH 资料与邮箱冲突 409、空更新/非法邮箱 400、改密（旧密码错 400、成功后旧密码 401 新密码 200）、未登录 401
- `TodoControllerTest`（18 个）：未登录 401、登录后 CRUD、列表隔离、越权 GET/PATCH/DELETE 均 404 且数据不被修改/删除、退出后旧 Cookie 401、原有错误路径
- `UserRepositoryConstraintTest`（4 个）：重复 username/email 直接插入触发 `DuplicateKeyException`、仓储层唯一约束兜底转业务 409、`TransactionTemplate` 抛异常回滚
- `PersistenceRestartTest`（1 个）：两次独立启动 Spring 上下文（模拟重启），写入的用户与 Todo 重启后可读出
- `Backend2ApplicationTests`（1 个）：上下文加载

集成测试每个用例前清空 `todos` 与 `users` 表，依赖本地 Compose MySQL（`localhost:3308`）。

## API 文档

见 [docs/api.md](docs/api.md)。

## 设计文档

- 总体设计：`docs/superpowers/specs/2026-12-18-backend2-design.md`
- 阶段一设计/计划：`docs/superpowers/specs/2026-12-18-backend2-design.md`、`docs/superpowers/plans/2026-12-18-stage-1-todo-memory.md`
- 阶段二设计：`docs/superpowers/specs/2026-12-18-stage-2-user-mysql-design.md`
- 阶段二实施计划：`docs/superpowers/plans/2026-12-18-stage-2-user-mysql.md`

## Git 阶段记录

- `stage-1-todo-memory`：阶段一 TodoList CRUD（内存实现）
- `stage-2-user-mysql`：阶段二 MySQL 持久化、用户域与基础 Session 认证

## 未完成内容与已知问题

- 会话存储在单实例内存：应用重启后所有人需重新登录，多实例部署无法共享；阶段三将对比签名 Cookie / Session / Token 方案择优
- 本地开发数据库凭据写在 `compose.yaml` 与 `application.yml` 默认值中，仅用于本地；其他环境须通过环境变量覆盖
- 未引入完整 Spring Security，认证由自定义 Session 方案实现；CSRF 依赖 `SameSite=Strict` Cookie 缓解
- Todo 列表暂无分页、过滤、排序参数（当前需求未要求）
- 无应用 Dockerfile（仅 MySQL 使用 Compose）
