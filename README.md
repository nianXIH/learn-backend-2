# learn-backend 电商第一轮：数据库、TodoList 与网页登录

基于 Spring Boot 的后端练习项目，按考核文档分阶段实现：TodoList 分层 CRUD → MySQL 持久化与用户域 → 签名 Cookie / Session / Token 认证方案渐进实验（最终保留 **JWT Access Token（`Authorization: Bearer`）**）→ 网页登录与 TodoList 页面 → Apifox 接口定义与调试用例。

## 当前进度

- [x] 阶段一：TodoList CRUD（内存版，分层架构）— tag `stage-1-todo-memory`
- [x] 阶段二：MySQL 持久化 + 用户注册/登录/权限 + Todo 归属用户 — tag `stage-2-user-mysql`
- [x] 阶段三：认证方案渐进实验
  - [x] 版本一：签名 Cookie — tag `auth-v1-signed-cookie`
  - [x] 版本二：Cookie + Session — tag `auth-v2-session`
  - [x] 版本三：Token（JWT）— tag `auth-v3-token`
  - [x] 最终选型：Token（JWT + Bearer）— tag `stage-3-auth-final`
- [x] 网页页面：注册/登录/退出、查看与修改资料、修改密码、登录后 TodoList 操作、结果与错误提示
- [x] Apifox 接口定义与调试用例（`docs/apifox/`，含导入与运行说明）
- [x] Bonus：交互式 API 文档（springdoc-openapi + Swagger UI）

## 环境要求

- JDK 21+
- Maven 3.9+
- MySQL 8（本项目用 Docker Compose 启动本地 MySQL，属选学方式；使用本机 MySQL 8 时创建 `backend2` 库并通过下方 `DB_*` 环境变量指向即可）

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
| Token 签发与验签 | `com.nimbusds:nimbus-jose-jwt:10.11.1` | 成熟 JOSE/JWT 库；HS256 签名与验签，不自行实现加密算法 |
| 交互式 API 文档 | `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.10.2` | 自动生成 OpenAPI 3 文档并提供 Swagger UI；Controller 注解补充接口说明 |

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

### 2. 设置 Token 密钥（必填）

Access Token 的 HMAC 签名密钥与代码分离，**不写死在代码或配置文件里，也不提交到仓库**，必须通过环境变量 `AUTH_TOKEN_SECRET` 提供，长度至少 32 字节（HS256 密钥长度下限）。未设置或过短时应用启动失败（fail-fast）。

PowerShell：

```powershell
$env:AUTH_TOKEN_SECRET = "dev-only-secret-change-me-0123456789abcdef"
```

bash：

```bash
export AUTH_TOKEN_SECRET="dev-only-secret-change-me-0123456789abcdef"
```

> 上面的值仅用于本地开发演示；可用 `openssl rand -hex 32` 生成随机密钥作为环境变量。生产环境不得使用示例值。

### 3. 启动应用

```bash
mvn spring-boot:run
```

服务默认监听 `http://localhost:8083`，启动时 Flyway 自动执行数据库迁移建表。

数据库连接可通过环境变量覆盖（默认值为本地开发配置）：

| 环境变量 | 默认值 |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `3308` |
| `DB_NAME` | `backend2` |
| `DB_USERNAME` | `backend2` |
| `DB_PASSWORD` | `backend2_pass` |

认证配置（`application.yml` 的 `app.auth.token`）：

| 配置项 | 环境变量 | 默认值 | 说明 |
|---|---|---|---|
| `app.auth.token.secret` | `AUTH_TOKEN_SECRET` | 无（必填） | HS256 签名密钥，≥32 字节；缺失或过短启动失败 |
| `app.auth.token.issuer` | — | `backend2` | JWT `iss` 声明，校验时必须匹配 |
| `app.auth.token.ttl` | — | `30m` | Access Token 有效期（秒数通过登录响应 `expiresIn` 返回） |

### 4. 网页页面

应用启动后，浏览器访问 `http://localhost:8083/` 即可使用网页版 TodoList（无需单独构建前端，页面文件在 `src/main/resources/static/`）：

1. 打开首页，切换到「注册」页签创建账号；
2. 登录后进入主界面：查看/修改自己的邮箱与昵称、修改密码、创建/查看/编辑/标记完成/删除待办；
3. 点击「退出」清除本地登录态并撤销当前 Token；
4. 页面未登录时不展示资料与待办数据，直接调用受保护接口返回 `401 UNAUTHORIZED`；登录失效（Token 过期、被撤销、伪造）后前端自动清理本地登录态并回到登录页提示重新登录。

实现说明：

- 页面使用原生 HTML/CSS/JS，通过 `fetch` 调用 `/api/**` 接口；登录后将 `accessToken` 与过期时间保存在 `localStorage`，每个受保护请求显式携带 `Authorization: Bearer <accessToken>`
- 页面操作结果通过提示条反馈，接口错误（`400/401/404/409/500`）以 `message（CODE）` 与校验详情展示，不隐藏失败
- 各表单使用 `novalidate`，不依赖浏览器原生校验气泡：用户名格式、邮箱格式、密码长度等字段规则以后端 Bean Validation 为准，接口返回的 `details` 会展示在表单下方；前端只保留“邮箱和昵称至少填写一项”等必要提示
- 表单提交期间会禁用提交按钮并忽略重复触发，避免双击产生重复待办或重复改密；退出、登录失效或切换账号时会清空已登录区域的 DOM 并关闭编辑弹窗，避免残留上一位用户的数据
- Token 不放在 Cookie 中，不依赖浏览器自动携带，因此没有 CSRF 面；相关安全取舍见「已知问题」
- 浏览器操作与错误提示的实际验证记录见 [docs/verification.md](docs/verification.md)

### 5. 交互式 API 文档（Swagger UI）

应用启动后（需先设置 `AUTH_TOKEN_SECRET`）可直接访问：

- Swagger UI：`http://localhost:8083/swagger-ui.html`（自动跳转到 `/swagger-ui/index.html`）
- OpenAPI JSON：`http://localhost:8083/v3/api-docs`（YAML：`/v3/api-docs.yaml`）

使用方式：先调用 `POST /api/auth/login` 获取 `accessToken`，点击页面右上角 **Authorize** 粘贴 Token（无需手写 `Bearer ` 前缀），之后所有需登录接口都会自动携带 `Authorization: Bearer` 请求头，可在页面上直接点击 **Try it out** 调试；注册与登录接口已标注为无需认证。

说明：Swagger 文档中的全局 `bearerAuth` 仅用于让页面携带请求头，实际鉴权仍由服务端 `CurrentUserArgumentResolver` 校验 JWT 完成；自定义 `CurrentUser` 参数通过 `@Parameter(hidden = true)` 隐藏，不会出现在接口参数列表中。文档端点默认开启，生产环境可通过 `springdoc.api-docs.enabled=false`、`springdoc.swagger-ui.enabled=false` 关闭。

### 6. Apifox 接口定义与调试

`docs/apifox/` 提供可导入 Apifox 的接口定义与调试用例（仅含示例账号与占位配置，不含真实密码或有效 Token）：

- `docs/apifox/openapi.json`：OpenAPI 3.1 接口定义（由 `/v3/api-docs` 导出）
- `docs/apifox/learn-backend.postman_collection.json`：调试用例（5 个文件夹、27 个请求，覆盖正常/未登录/越权/重复注册/错误密码/改密/非法参数/不存在/退出后失效）
- `docs/apifox/README.md`：文件说明、导入步骤、变量表、27 步执行顺序与预期结果、手动设置登录凭据方法
- 响应示例：请求/响应数据结构见 `docs/apifox/openapi.json` 与 Swagger UI；带 JSON 示例的接口说明见 [docs/api.md](docs/api.md)；Postman 集合通过后置断言校验状态码、错误码与字段，不内嵌固定响应示例

### 7. 停止与清理

```bash
docker compose down       # 停止并移除 MySQL 容器，保留数据卷
docker compose down -v    # 连同数据卷一起删除（清空全部数据，慎用）
```

应用进程用 `Ctrl+C` 停止。Token 撤销名单保存在进程内存，应用重启后清空（见“已知问题”）。首次重新启动前需要重新设置 `AUTH_TOKEN_SECRET`。

## 项目结构

```text
src/main/java/com/zzyl/backend2
├── Backend2Application.java          # 启动类
├── common/                           # 通用错误处理、OpenAPI 配置与安全上下文
│   ├── ErrorCode.java                # 错误码与 HTTP 状态码映射
│   ├── BusinessException.java        # 业务异常
│   ├── ErrorResponse.java            # 统一错误响应体
│   ├── GlobalExceptionHandler.java   # @RestControllerAdvice 统一异常处理
│   ├── config/
│   │   └── OpenApiConfig.java        # OpenAPI 基本信息与全局 Bearer JWT 安全方案
│   └── security/
│       └── CurrentUser.java          # 当前登录用户上下文（record Long id）
├── auth/                             # 认证模块：Token 签发/验签、参数解析、认证接口
│   ├── TokenProperties.java          # app.auth.token 配置绑定（secret/issuer/ttl）
│   ├── TokenAuthService.java         # JWT：签发/验签/声明与过期校验/jti 撤销名单，Clock 可注入
│   ├── BearerTokens.java             # 解析 Authorization: Bearer <token>
│   ├── LoginResponse.java            # 登录响应（accessToken/tokenType/expiresIn/user）
│   ├── CurrentUserArgumentResolver.java # 解析 CurrentUser 参数，未认证抛 401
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
├── application.yml                   # 数据源/Flyway/MyBatis-Plus/Token 配置
├── db/migration/V1__init_schema.sql  # users、todos 建表脚本（唯一约束、索引、外键）
└── static/                           # 网页页面（Spring Boot 直接托管，无需构建）
    ├── index.html                    # 登录/注册、资料、改密、TodoList、编辑弹窗
    ├── css/style.css                 # 页面样式
    └── js/app.js                     # fetch 调用接口、Bearer Token 管理、渲染与错误提示

docs/
├── api.md                            # 静态接口文档
├── verification.md                   # 浏览器 / Apifox / 重启 / 自动化测试验证记录
└── apifox/                           # Apifox 可导入的接口定义与调试用例
    ├── openapi.json                  # OpenAPI 3.1 接口定义（/v3/api-docs 导出）
    ├── learn-backend.postman_collection.json # 调试用例（27 个请求）
    └── README.md                     # 导入步骤、变量与预期结果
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
- 认证方案实验只在 `auth` 模块内部替换签发/校验/退出的实现，Todo / User Controller 始终只依赖 `CurrentUser`，三版实验均未改动业务模块的认证依赖方式；移除 Todo 模块不影响用户域与其他模块编译运行

### MVC 与代码分层的关系

MVC 是“请求处理与界面呈现”的职责划分，本项目结合页面与 JSON 接口对应如下：

| MVC 角色 | 在本项目中的体现 |
|---|---|
| Model（模型） | 业务数据与规则：`User`、`Todo` 实体与请求/响应 DTO、`UserService` / `TodoService` 中的业务规则（归属校验、默认值、时间戳、404/409 判定）；数据最终保存在 MySQL 的 `users`、`todos` 表 |
| View（视图） | 网页界面：`src/main/resources/static/index.html` + `css/style.css` + `js/app.js` 负责展示；接口返回的 JSON（`UserResponse`、`TodoResponse`、`ErrorResponse`）是给页面/客户端消费的数据视图，不是 HTML 模板 |
| Controller（控制器） | `AuthController` / `UserController` / `TodoController`：接收 HTTP 请求、做参数绑定与 `@Valid` 校验、声明 `CurrentUser` 表示需要登录、调用 Service 并返回状态码与响应体 |

一次页面操作在 MVC 中的协作：浏览器点击「创建待办」→ `app.js` 发送 `POST /api/todos`（带 `Authorization: Bearer`）→ Controller 校验请求体并解析当前用户 → Service 写入 MySQL → 返回 `201 + Todo JSON` → 页面 JS（View）用返回数据更新列表。返回 JSON 的接口没有服务端模板渲染，但“Model 数据与规则、Controller 处理请求、View 展示结果”的职责依然存在，View 前移到浏览器端。

MVC 与代码分层不能直接等同：

- Controller/Service/Mapper（Repository）是后端代码的分层：Controller 只负责 HTTP 边界，Service 承载业务规则，Repository/Mapper 负责数据访问；它们共同实现 MVC 中的 Model 与 Controller 部分，其中 Service、Mapper 不属于 MVC 三要素之一
- 本项目没有使用服务端模板引擎（如 Thymeleaf），View 由静态页面承担；Swagger UI 是接口文档页面，不属于业务 View
- `src/main/resources/static` 页面只调用 `/api/**`，页面状态来自接口响应，不在服务端生成 HTML

### 网页页面与 Cookie / Session / Token

页面登录与后续请求的实际流程（最终方案）：

1. 注册：`POST /api/auth/register` 校验参数与唯一性，密码经 BCrypt 散列后写入 `users`，响应不含密码散列
2. 登录：`POST /api/auth/login` 校验用户名与密码，签发 JWT Access Token（claims：`sub` 用户 id、`iss`、`iat`、`exp`、`jti`），响应返回 `accessToken / tokenType / expiresIn / user`，**不设置 Cookie**
3. 后续请求：页面把 Token 存入 `localStorage`，每个受保护请求携带 `Authorization: Bearer <accessToken>`；服务端验签、校验 `iss`/`exp`/`jti` 撤销状态，并查库确认用户存在且 `ACTIVE`，再注入 `CurrentUser`
4. 过期：Token 超过 `exp`（默认 30 分钟）即被拒绝，接口返回 `401 UNAUTHORIZED`；页面检测到 401 清除本地登录态并回到登录页，需要重新登录
5. 退出：`POST /api/auth/logout` 将当前 Token 的 `jti` 加入服务端内存撤销名单并返回 204；页面清空 `localStorage` 回到登录页，旧 Token 再请求受保护接口返回 `401 UNAUTHORIZED`
6. 用户数据隔离：Todo 的 `userId` 只取自 `CurrentUser`（Token 的 `sub`），不接受请求体指定；所有查询/更新/删除都带 `user_id` 条件，操作他人 Todo 与不存在同样返回 `404 TODO_NOT_FOUND`；资料查询/修改/改密也只作用于当前 Token 对应账号

三种认证凭据的作用与对比（详细演进见下一节）：

| 凭据 | 作用 | 过期处理 | 退出处理 | 用户数据隔离 |
|---|---|---|---|---|
| 签名 Cookie（v1，历史 tag） | 浏览器自动携带的 Cookie 内存放签名 JWT，作为登录凭据 | Cookie `Max-Age` 到期 + 服务端校验 `exp` | 仅下发过期 Cookie 清浏览器端，旧 Cookie 在 `exp` 前仍有效，无法撤销 | Cookie 内 `sub` 标识用户，Todo 按该用户过滤 |
| Cookie + Session（v2，历史 tag） | Cookie 只存随机 Session ID，服务端内存 Session 保存用户身份 | 服务端 Session `expiresAt` 过期即移除；应用重启会话丢失 | 删除服务端会话并清 Cookie，旧 Cookie 立即失效 | Session 记录的 `userId` 作为当前用户，Todo 按该用户过滤 |
| Token / JWT（v3，当前方案） | `Authorization: Bearer` 携带签名 JWT，服务端验签识别身份 | `exp`（默认 30 分钟）到期拒绝；前端收到 401 重新登录 | `jti` 加入内存撤销名单，当前 Token 立即失效（重启后名单清空）；页面清除 `localStorage` | Token 的 `sub` 作为当前用户，Todo 与资料操作均按该用户隔离 |

> 三个版本中业务模块始终只依赖 `CurrentUser`，因此 Cookie/Session/Token 只改变 `auth` 模块内部的凭据传递与校验方式，不影响页面接口路径与用户数据隔离规则。页面当前使用 Token 方案，不依赖 Cookie。

### 数据库设计与 MySQL

表结构定义在 `src/main/resources/db/migration/V1__init_schema.sql`，由 Flyway 在应用启动时自动执行（可重复部署，无需手工建表）：

```text
users
├── id             BIGINT PK AUTO_INCREMENT
├── username       VARCHAR(50)  NOT NULL  UNIQUE(uk_users_username)
├── email          VARCHAR(100) NOT NULL  UNIQUE(uk_users_email)
├── nickname       VARCHAR(50)  NULL
├── password_hash  VARCHAR(100) NOT NULL（只存 BCrypt 散列）
├── status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
├── created_at     DATETIME(6)  NOT NULL
└── updated_at     DATETIME(6)  NOT NULL

todos
├── id             BIGINT PK AUTO_INCREMENT
├── user_id        BIGINT NOT NULL  INDEX(idx_todos_user_id)  FK → users.id
├── title          VARCHAR(100) NOT NULL
├── content        VARCHAR(1000) NULL
├── completed      TINYINT(1) NOT NULL DEFAULT 0
├── created_at     DATETIME(6) NOT NULL
└── updated_at     DATETIME(6) NOT NULL
```

**为什么需要 MySQL**：阶段一的内存集合重启后数据丢失、无法在多实例间共享、缺少唯一约束/外键/事务、数据增多后查询与排序难以维护、并发修改容易不一致。MySQL 承担用户与 Todo 业务事实的持久化：`users` 与 `todos` 由外键保证归属关系，唯一约束兜底并发重复注册，事务与约束保证数据一致性，应用重启后数据仍在（由 `PersistenceRestartTest` 验证）。

**数据访问方案：MyBatis-Plus 3.5.19（Repository 接口 + `BaseMapper` 实现）**

- 是否需要手写 SQL：当前所有增删改查（按 `user_id` 过滤、按用户名/邮箱查重、PATCH 动态更新）都通过 `BaseMapper` 与 `LambdaQueryWrapper` / `LambdaUpdateWrapper` 构造，不手写 SQL；后续复杂查询仍可使用 MyBatis 的注解/XML 写 SQL
- 为什么适合当前项目：实体字段映射与类型安全的条件构造减少样板代码，同时生成的 SQL 直白透明，便于对照 `Preparing/Parameters` 日志学习 SQL；Repository 接口把 MyBatis-Plus 隔离在实现类内，Service 与 Controller 不感知持久化框架
- 如何管理事务：业务写入以单表单条为主（注册、资料更新、改密、Todo CRUD），依赖 Spring 声明式事务；并发唯一性冲突由数据库唯一约束兜底，仓储层捕获 `DuplicateKeyException` 翻译为业务 `409`；测试中用 `TransactionTemplate` 验证异常回滚
- 如何观察实际执行的 SQL：`application.yml` 对 `com.zzyl.backend2.user.mapper` 与 `com.zzyl.backend2.todo.mapper` 开启 `debug` 日志，启动与测试日志中可直接看到 `Preparing`（SQL）、`Parameters`（参数）、`Total`/`Updates`（结果），参数以预编译 `?` 占位符传递，避免 SQL 注入
- 相比其他方案放弃了什么：相比 JPA/Hibernate，放弃了自动脏检查、一级缓存、自动 DDL 生成等完整 ORM 便利，实体与对象图映射需要自己处理；相比原生 MyBatis，复杂多表 join 仍需手写 XML/注解；相比纯 JDBC，放弃了完全手工控制 SQL 与更细粒度批量调优，但换来了对象映射与条件构造效率

## 认证方案演进与最终选型

阶段三按考核要求在同一分支先后完成三个可运行版本（各自独立 commit + tag），版本之间只替换 `auth` 模块内部实现，对外接口路径与业务模块保持不变。最终主分支保留 **Token（JWT）** 方案。

### 版本一：签名 Cookie（tag `auth-v1-signed-cookie`）

1. 登录：校验用户名密码 → 使用 `nimbus-jose-jwt` 以 HS256 签发 `SignedJWT`（claims：`sub` 用户 id、`iat`、`exp`、`jti`）→ 通过 `Set-Cookie: AUTH_COOKIE=<jwt>; HttpOnly; SameSite=Strict; Path=/; Max-Age=1800` 下发（`Secure` 由配置控制）
2. 请求：`CurrentUserArgumentResolver` 从 Cookie 取 JWT → 解析并限定 `alg == HS256` → 验签 → 校验 `exp` 未过期、`sub` 为数字 → 查库确认用户存在且 `ACTIVE`；任何一步失败返回 `401 UNAUTHORIZED`
3. 退出：下发过期 Cookie 清空浏览器端。服务端完全无状态，旧 Cookie 在 `exp` 前仍然有效（无法真正撤销，只能等过期）
4. CSRF 处理：Cookie 会被浏览器自动携带，因此增加 `CsrfProtectionInterceptor`，对 `/api/**` 的写操作（POST/PUT/PATCH/DELETE）校验 `Origin`（缺失时回退 `Referer`）与请求同源，跨站或 `Origin: null` 返回 `403 CSRF_REJECTED`；无 `Origin`/`Referer` 的非浏览器客户端放行；与 `SameSite=Strict`、JSON 请求体共同作为防护
5. 防篡改：Cookie 值不是明文 userId，而是服务端密钥签名的 JWT；篡改签名、换密钥签名、算法不符、缺少必需声明都会被拒绝

### 版本二：Cookie + Session（tag `auth-v2-session`）

1. 登录：校验用户名密码 → 生成 32 字节 `SecureRandom` 随机数并 Base64URL 编码作为 Session ID，服务端内存 `ConcurrentHashMap` 保存 `userId + expiresAt`（创建前懒清理已过期会话）；**若请求已携带 `SESSION_ID`，先销毁旧会话再签发全新 ID（防会话固定，登录后轮换）**
2. 请求：Cookie `SESSION_ID` → 校验会话存在、未过期（过期即移除）、用户存在且 `ACTIVE` → 注入 `CurrentUser`
3. 退出：销毁服务端会话并清空 Cookie，旧 Cookie 立即失效（`401 UNAUTHORIZED`）
4. 保留版本一的 CSRF 拦截器与 Cookie 安全属性（`HttpOnly`、`SameSite=Strict`、`Path=/`、`Max-Age`、`Secure` 可配）
5. 限制：Session 保存在单实例进程内存，应用重启后所有人需重新登录；多实例部署无法共享（本轮不引入 Redis）

### 版本三：Token（JWT，tag `auth-v3-token`，最终方案）

- 选择 **JWT（HS256 签名结构化 Token）**，通过 `Authorization: Bearer <accessToken>` 传递，不使用认证 Cookie。相比不透明随机 Token，JWT 自包含用户标识与过期时间、验签即可识别身份，无需服务端会话表；也便于在网关/多实例间共享验签逻辑
- 登录流程：`POST /api/auth/login` 校验用户名密码 → 签发 HS256 JWT，claims 最小化：`sub`（用户 id）、`iss`（`backend2`）、`iat`、`exp`（默认 +30 分钟）、`jti`（随机 UUID）→ 返回 `200` 响应体 `{accessToken, tokenType: "Bearer", expiresIn: 1800, user}`，**不设置 `Set-Cookie`**
- 请求流程：客户端携带 `Authorization: Bearer <token>` → 服务端依次校验：Header 格式 → 解析 JWT → `alg == HS256` → 验签 → `iss` 匹配 → `exp` 未过期（到达到期时刻即拒绝）→ `sub`/`jti` 必填 → `jti` 不在撤销名单 → `sub` 为数字 → 查库确认用户存在且 `ACTIVE`；缺失、格式错误或任何校验失败统一返回 `401 UNAUTHORIZED`
- 退出流程：`POST /api/auth/logout` 若携带有效 Bearer Token，将其 `jti` 加入内存撤销名单（保留至该 Token 的 `exp`，期间顺带清理过期条目），幂等返回 `204 No Content` 且不设置 Cookie；非法/缺失 Token 不报错
- 密钥管理：`app.auth.token.secret` 来自环境变量 `AUTH_TOKEN_SECRET`，不写死、不入库；构造时校验长度 ≥32 字节，不满足则启动失败；日志只记录用户名，不记录密码与完整 Token
- Token 中只保留必要声明（`sub`/`iss`/`iat`/`exp`/`jti`），不放密码、邮箱、昵称等敏感资料；用户资料仍由受保护接口按当前用户查询返回
- 移除 Cookie 工具、Session 实现与 CSRF 拦截器：认证不再依赖浏览器自动携带的 Cookie，无 CSRF 攻击面

**Token 放在 `Authorization` Header 与放在 Cookie 中的安全差异**：

| 维度 | `Authorization: Bearer` Header | Cookie |
|---|---|---|
| XSS | Token 存于前端存储（如内存/localStorage）时可能被页面脚本窃取；但不会自动随请求发送，需要显式附加 | 可设 `HttpOnly` 使脚本读不到 Cookie，但 XSS 仍能冒用会话发起请求 |
| CSRF | 浏览器不会自动附加 Header，跨站页面读取不到 Token，天然规避 CSRF | 浏览器自动携带，必须额外防护（同源校验 / CSRF Token / `SameSite`） |
| 传输 | 仍需 HTTPS 防止中间人窃取；Token 泄露后可在有效期内被重放，因此用短 TTL（30 分钟）+ 撤销名单缓解 | 同样必须 HTTPS；`Secure` 属性可防明文回传 |
| 跨域/客户端 | 便于跨域 API、移动端与非浏览器客户端使用 | 受同源策略、跨域 Cookie 规则约束，更适合传统同源 Web |

**退出、撤销与状态变化限制（如实说明）**：

- 退出撤销依赖单实例内存中的 `jti → exp` 撤销名单：应用重启后名单丢失，已退出但未过期的 Token 在 `exp` 前会重新可用；多实例部署需要共享存储（如 Redis）或由网关统一校验
- 每次认证都会查库确认用户存在且 `ACTIVE`，账号被禁用/删除立即生效（代价是每请求一次数据库查询）；若采用纯无状态 JWT 不查库，禁用、改密、退出在过期前都不会生效
- 修改密码不会自动撤销该用户其他已签发的 Token（未实现 `tokenVersion` 全端下线机制）；退出只撤销当前 Token，同一用户其他已签发 Token 在有效期内仍有效
- 当前无 Refresh Token，Access Token 过期后需重新登录（Access + Refresh Token、轮换与无感刷新属于 Bonus，未实现）

### 三种认证方案对比

| 维度 | 签名 Cookie（v1） | Cookie + Session（v2） | Token / JWT（v3，最终方案） |
|---|---|---|---|
| 状态保存位置 | 客户端 Cookie（签名 JWT 自包含身份与过期时间），服务端无状态 | Cookie 只存随机 Session ID；用户身份与过期时间保存在服务端内存 Session | 客户端持有签名 JWT（自包含最小声明），服务端只保留短期 `jti` 撤销名单 |
| 验证流程 | 取 Cookie → 验签 → 校验声明与 `exp` → 查库用户状态 | 取 Cookie Session ID → 查服务端会话且未过期 → 查库用户状态 | 取 `Authorization: Bearer` → 验签 → 校验 `iss`/`exp`/声明 → 查撤销名单 → 查库用户状态 |
| 退出方式 | 仅清浏览器 Cookie；旧 Cookie 在 `exp` 前仍有效，无法撤销 | 删除服务端 Session + 清 Cookie，立即失效 | 将当前 Token 的 `jti` 加入撤销名单，立即失效；名单在内存、重启失效 |
| 安全风险 | Cookie 自动携带需防 CSRF（Origin 校验 + `SameSite`）；无法提前让已签发凭据失效；XSS 可代发请求 | 需防 CSRF 与会话固定（登录后轮换 + 不可预测 ID）；内存会话重启丢失；单实例限制 | Header 不自动携带，无 CSRF 面；Token 泄露可在有效期重放（HTTPS + 短 TTL 缓解）；密钥泄露可伪造 Token；改密不撤销旧 Token |
| 扩展成本 | 无服务端状态，易水平扩展；但无法撤销/强制下线 | 多实例需集中式会话存储（Redis/粘性会话），内存占用随在线用户增长 | 无状态易水平扩展；多实例需共享撤销名单（或接受短 TTL 纯无状态）；全端下线需 `tokenVersion` 等额外机制 |

### 最终保留方案及理由

最终保留 **版本三：Token（JWT + `Authorization: Bearer`）**：

1. **客户端解耦**：登录返回 JSON Token，不依赖 Cookie 与浏览器同源策略，天然适配前后端分离、跨域 API、移动端与其他非浏览器客户端；同时省去 CSRF 拦截器
2. **无服务端会话存储**：验签即可识别身份，应用重启不影响未过期 Token 的有效性（Session 方案重启即全员掉线），多实例部署无须共享 Session，扩展成本最低
3. **最小声明 + 状态校验**：Token 只含 `sub`/`iss`/`iat`/`exp`/`jti`，不泄露敏感资料；每次校验查库确认用户存在且 `ACTIVE`，账户禁用/删除即时生效，兼顾无状态与安全性
4. **具备基本撤销能力**：通过 `jti` 内存撤销名单实现退出即时失效，弥补了签名 Cookie 无法撤销的缺陷；多实例时可平滑替换为共享存储
5. **可控的限制**：短有效期（30 分钟）+ HTTPS 降低泄露重放风险；单实例内存撤销名单、改密不撤销旧 Token 等限制已在已知问题中如实记录

## 测试

先确保 MySQL 已启动（`docker compose up -d`），然后：

```bash
mvn test
```

测试通过 `@TestPropertySource`（单测/集成测试）和启动参数（`PersistenceRestartTest`）注入测试专用密钥，**运行测试不需要设置 `AUTH_TOKEN_SECRET` 环境变量**。

当前共 107 个测试，全部通过（master / 最终 Token 方案），实际执行记录见 [docs/verification.md](docs/verification.md)：

- `TokenAuthServiceTest`（16 个，可控 Clock + 真实 HS256 签名）：签发并可认证、过期拒绝、到期时刻边界拒绝、签名篡改拒绝、不同密钥签名拒绝、无签名/非法串拒绝、非 HS256 算法拒绝、错误 issuer 拒绝、缺 `exp` 拒绝、缺 `jti` 拒绝、非数字 `sub` 拒绝、已撤销 Token 拒绝、撤销非法 Token 无副作用、用户禁用/不存在拒绝、密钥过短启动失败
- `UserServiceTest`（13 个，Mockito + 真实 BCrypt）：注册散列与默认值、重复用户名/邮箱、登录成功/密码错/不存在用户/禁用用户、资料更新与空更新、邮箱占用、改密旧密码错/同密码拒绝
- `TodoServiceTest`（10 个，Mockito）：创建归属用户、列表/查询按用户过滤、部分更新、空更新/空白标题 400、404 场景、删除
- `AuthControllerTest`（15 个，MockMvc + 真实 MySQL）：注册 201 不含散列、重复 409、非法参数 400、登录 200 返回 Bearer Token 且无 `Set-Cookie`、登录统一 401、退出撤销后旧 Token 401、无 Token/非法 Token 退出幂等 204、受保护接口无 Token/畸形 Header/篡改 Token 均 401、账号禁用后旧 Token 401
- `UserControllerTest`（12 个）：me 查询、PATCH 资料与邮箱冲突 409、空更新/非法邮箱 400、改密（旧密码错 400、成功后旧密码 401 新密码 200）、未登录 401——均通过 `Authorization: Bearer` 认证
- `TodoControllerTest`（18 个）：未登录 401、登录后 CRUD、列表隔离、越权 GET/PATCH/DELETE 均 404 且数据不被修改/删除、退出后旧 Token 401、原有错误路径
- `UserRepositoryConstraintTest`（4 个）：重复 username/email 直接插入触发 `DuplicateKeyException`、仓储层唯一约束兜底转业务 409、`TransactionTemplate` 抛异常回滚
- `PersistenceRestartTest`（1 个）：两次独立启动 Spring 上下文（模拟重启），写入的用户与 Todo 重启后可读出
- `OpenApiDocsTest`（2 个，MockMvc）：`/v3/api-docs` 无需认证返回 OpenAPI 3 文档（含 `bearerAuth` 安全方案、公开接口不带全局鉴权、全部业务路径存在、`CurrentUser` 参数被隐藏）；`/swagger-ui/index.html` 可直接访问且 `/swagger-ui.html` 重定向到 UI
- `StaticPageTest`（4 个，MockMvc）：`GET /` 无需登录 forward 到 `index.html`；`GET /index.html` 返回 200 且包含登录/注册/资料/改密/待办表单与脚本引用；CSS 静态资源可访问；JS 静态资源可访问且调用受保护接口并携带 Bearer 头
- `TodoPersistenceFailureTest`（5 个，`@MockitoBean` 模拟 `TodoRepository` 抛出 `DataAccessResourceFailureException`）：创建/列表/详情/更新/删除数据库操作失败时接口返回 `500 INTERNAL_ERROR`，响应不泄露内部错误细节，且不产生脏数据、不覆盖原数据、不误删数据
- `UserPersistenceFailureTest`（5 个，`@MockitoBean` 模拟 `UserRepository` 抛出 `DataAccessResourceFailureException`）：注册写库失败返回 500 且不创建用户；登录读库失败返回 500 且不返回 Token；修改密码写库失败返回 500 且库中 `password_hash` 保持原值；查询当前用户读库失败返回 500；修改资料写库失败返回 500 且邮箱、昵称保持原值
- 说明：上述两个失败测试类用 `@MockitoBean` 替换 Repository 模拟数据库访问异常，Repository 写方法不会真正访问数据库，JDBC 断言用于确认失败路径没有额外写入；真实数据库唯一约束异常与 `TransactionTemplate` 事务回滚由 `UserRepositoryConstraintTest` 覆盖
- `GlobalExceptionHandlerTest`（1 个）：未知路径（如 `/favicon.ico`）返回 `404 NOT_FOUND` 而非 500
- `Backend2ApplicationTests`（1 个）：上下文加载

集成测试每个用例前清空 `todos` 与 `users` 表，依赖本地 Compose MySQL（`localhost:3308`）。

阶段三历史实验版本（各自 tag）还包含对应方案的安全测试：`auth-v1-signed-cookie` 上的 `SignedCookieAuthServiceTest`（10 个，Cookie 篡改/过期/换密钥/缺声明等）与 `CsrfProtectionTest`（3 个，跨站 Origin 403、同源放行）；`auth-v2-session` 上的 `SessionAuthServiceTest`（8 个，会话过期/销毁/会话固定轮换等）与 `CsrfProtectionTest`。检出对应 tag 即可查看并运行。

## API 文档与验证记录

- 代码阅读指南：[docs/code-reading-guide.md](docs/code-reading-guide.md)（目录地图、推荐阅读顺序、请求链路、认证/数据层/错误处理详解、测试地图与常见问题）
- 网页页面：`http://localhost:8083/`（注册、登录、资料、改密、TodoList 操作）
- 静态接口文档：[docs/api.md](docs/api.md)
- 交互式文档（Swagger UI）：应用启动后访问 `http://localhost:8083/swagger-ui.html`（OpenAPI JSON：`/v3/api-docs`）
- Apifox 接口定义与调试用例：[docs/apifox/README.md](docs/apifox/README.md)（`docs/apifox/openapi.json`、`docs/apifox/learn-backend.postman_collection.json`）
- 验证记录：[docs/verification.md](docs/verification.md)（浏览器操作与错误提示、Apifox 调试用例执行结果、应用重启持久化、自动化测试结果）

## 设计文档

- 总体设计：`docs/superpowers/specs/2026-12-18-backend2-design.md`
- 阶段一设计/计划：`docs/superpowers/specs/2026-12-18-backend2-design.md`、`docs/superpowers/plans/2026-12-18-stage-1-todo-memory.md`
- 阶段二设计：`docs/superpowers/specs/2026-12-18-stage-2-user-mysql-design.md`
- 阶段二实施计划：`docs/superpowers/plans/2026-12-18-stage-2-user-mysql.md`
- 阶段三设计：`docs/superpowers/specs/2026-12-18-stage-3-auth-experiments-design.md`
- 阶段三实施计划：`docs/superpowers/plans/2026-12-18-stage-3-auth-experiments.md`

## Git 阶段记录

- `stage-1-todo-memory`：阶段一 TodoList CRUD（内存实现）
- `stage-2-user-mysql`：阶段二 MySQL 持久化、用户域与基础 Session 认证
- `auth-v1-signed-cookie`：阶段三版本一，签名 Cookie 认证（含 CSRF 同源校验）
- `auth-v2-session`：阶段三版本二，Cookie + 内存 Session（防会话固定、登录轮换）
- `auth-v3-token`：阶段三版本三，JWT Access Token（Bearer Header + `jti` 撤销名单）
- `stage-3-auth-final`：阶段三最终收尾，文档与最终选型（Token 方案）

## 未完成内容与已知问题

- Token 撤销名单为单实例进程内存：应用重启后名单清空，已退出但未过期的 Token 在 `exp` 前会重新可用；多实例部署需共享存储（如 Redis）或网关统一校验，当前未实现
- 每次 Token 校验都会查库确认用户存在且 `ACTIVE`（换取禁用/删号立即生效）；若改为纯无状态不查库，则禁用、改密、退出在有效期内都不会生效
- 修改密码不会撤销该用户其他已签发 Token（未实现 `tokenVersion` / 全端下线）；退出只撤销当前 Token，同用户其他 Token 在有效期内仍有效
- Access Token + Refresh Token、Refresh Token 轮换、重放与撤销、无感刷新属于 Bonus，未实现
- Token 认证不依赖 Cookie，无 CSRF 面；若前端把 Token 存 localStorage 需自行防范 XSS；生产环境必须启用 HTTPS，防止 Bearer Token 在传输中被窃听重放
- 登录接口暂无失败次数限制、限速或账号锁定（Bonus），存在被暴力尝试的风险
- 本地开发数据库凭据写在 `compose.yaml` 与 `application.yml` 默认值中，仅用于本地；Token 密钥 `AUTH_TOKEN_SECRET` 必须通过环境变量注入，仓库中不含真实密钥
- 未引入完整 Spring Security，认证由自定义 `TokenAuthService` + `nimbus-jose-jwt` 实现；密码散列仅使用 `spring-security-crypto` 的 BCrypt
- Swagger UI 与 `/v3/api-docs` 默认对所有环境开放且无需认证（方便本地调试与答辩演示）；生产环境应通过 `springdoc.api-docs.enabled=false`、`springdoc.swagger-ui.enabled=false` 关闭
- Todo 列表暂无分页、过滤、排序参数（当前需求未要求）
- 网页页面把 Access Token 存在 `localStorage`，若页面存在 XSS 漏洞 Token 可被脚本读取；当前为纯静态自用页面，未引入内容安全策略（CSP）与第三方脚本，生产环境应配合 CSP、HTTPS 或改用更安全的凭据存储策略
- 网页页面只维护当前浏览器的一份登录态，不支持多账号同时登录、跨标签页登录态同步或 Refresh Token 无感刷新
- `docs/apifox/learn-backend.postman_collection.json` 含“注册示例账号”和“修改密码”步骤：重复运行前需重置数据库（或修改环境变量中的示例用户名/邮箱/密码），且需按文件顺序执行
- 未做 Docker 选学内容中的应用容器化：无应用 `Dockerfile`，仅使用 `compose.yaml` 启动 MySQL；本机启动/停止步骤见「本地启动」
