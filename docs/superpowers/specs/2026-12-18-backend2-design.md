# learn-backend 第二轮（Web 基础与用户域）设计文档

- 日期：2026-12-18
- 状态：已确认
- 依据：仓库根目录《2-电商基础.md》（现行要求已更新为《2-后端基础.md》，本轮按其补齐网页页面与 Apifox 接口定义/调试用例）

## 1. 目标与范围

按考核文档分阶段完成一个 Spring Boot 后端项目：

1. TodoList CRUD（内存版，分层架构）
2. Todo 接入 MySQL + 用户注册/登录/权限 + Todo 归属用户
3. 认证方案渐进实验：签名 Cookie → Cookie + Session → Token，最后选定最终方案

每个阶段以清晰的 Git Commit / Tag 留存可运行版本。

## 2. 技术选型

| 项目 | 选择 |
|---|---|
| JDK | Java 21 |
| 构建 | Maven（系统 Maven 3.9.16） |
| Web 框架 | Spring Boot 3.5.16（spring-boot-starter-web） |
| 参数校验 | spring-boot-starter-validation（Jakarta Bean Validation） |
| 数据访问（阶段 2） | MyBatis-Plus 3.5.19（mybatis-plus-spring-boot3-starter） |
| 数据库（阶段 2） | MySQL（Docker Compose 或本地实例） |
| 测试 | JUnit 5 + MockMvc（spring-boot-starter-test） |
| 其他 | 不使用 Lombok；不使用完整 Spring Security（认证方案按阶段自行实现并实验） |

## 3. 包结构与模块边界

```text
com.zzyl.backend2
├── Backend2Application.java
├── common/                 # 通用：ErrorCode / BusinessException / GlobalExceptionHandler
├── todo/                   # Todo 模块（后续可整体移除而不影响其他模块）
│   ├── controller/TodoController.java
│   ├── service/TodoService.java
│   ├── repository/TodoRepository.java（接口）
│   ├── repository/InMemoryTodoRepository.java（阶段 1 实现；阶段 2 换 MySQL 实现）
│   └── model/Todo.java, TodoCreateRequest.java, TodoUpdateRequest.java, TodoResponse.java
└── user/                    # 阶段 2 新增，不反向依赖 todo
```

分层约束：

- Controller：接收请求、参数校验（@Valid）、返回响应，不写业务规则、不接触数据访问
- Service：业务规则，不依赖 HTTP 请求/响应对象；依赖 Repository 接口
- Repository：数据读写，不决定业务流程
- 数据访问实现可替换：阶段 1 为内存实现，阶段 2 替换为 MyBatis-Plus 实现，Service 与 Controller 不变

## 4. 第一阶段：TodoList API 设计

领域模型 `Todo`：`id: Long`、`title: String`（必填，≤100）、`content: String`（可选，≤1000）、`completed: boolean`（默认 false）、`createdAt / updatedAt: Instant`。

| 方法 | 路径 | 说明 | 成功响应 | 错误 |
|---|---|---|---|---|
| POST | `/api/todos` | 创建 | 201 + Todo | 400 |
| GET | `/api/todos` | 列表 | 200 + Todo[] | - |
| GET | `/api/todos/{id}` | 详情 | 200 + Todo | 404 |
| PATCH | `/api/todos/{id}` | 部分更新 title/content/completed，至少一个字段 | 200 + Todo | 400 / 404 |
| DELETE | `/api/todos/{id}` | 删除 | 204 | 404 |

统一错误响应体：

```json
{ "code": "TODO_NOT_FOUND", "message": "Todo 1 not found" }
```

校验失败时附加 `details` 数组（字段级错误信息）。

错误码：`VALIDATION_ERROR`（400）、`INVALID_REQUEST`（400，路径参数类型错误/JSON 无法解析）、`TODO_NOT_FOUND`（404）、`INTERNAL_ERROR`（500）。

错误处理统一走 `GlobalExceptionHandler`（@RestControllerAdvice），覆盖：`BusinessException`、`MethodArgumentNotValidException`、`HttpMessageNotReadableException`、`MethodArgumentTypeMismatchException`、兜底 `Exception`。

内存实现：`ConcurrentHashMap<Long, Todo>` + `AtomicLong` ID 生成；存/取均做防御性拷贝，避免外部修改内部状态。

## 5. 测试策略（TDD）

- 先写测试（预期失败），再实现，再通过
- `TodoServiceTest`：Service 业务规则单元测试（创建、查询、更新、删除、不存在 404）
- `TodoControllerTest`（MockMvc）：全部接口成功路径 + 错误路径（非法参数 400、PATCH 空请求体 400、不存在 404、删除后再查 404）
- 阶段 2 起逐步补齐：注册/登录/越权/认证凭据篡改与过期/数据库约束与事务等

## 6. 文档与提交物

- `docs/api.md`：接口文档（随阶段补充）
- `README.md`：环境、选型、启动/测试方式、分层说明、已知问题（随阶段补充）
- `docs/superpowers/specs/`：设计文档（本文件）
- Git 提交计划：
  - `chore: init repository with assessment docs and design spec`
  - `chore: set up Spring Boot 3.5.16 project skeleton`
  - `feat(todo): layered TodoList CRUD API (in-memory)` + tag `stage-1-todo-memory`
  - 阶段 2：`feat(user): ...`、`feat(todo): ...` + tag `stage-2-user-mysql`
  - 阶段 3：`feat(auth): ...` 三个实验各一个提交 + tag `stage-3-cookie` / `stage-3-session` / `stage-3-token`
