# learn-backend 第二轮：Web 基础与用户域

基于 Spring Boot 的后端练习项目，按考核文档分阶段实现：TodoList 分层 CRUD → MySQL 持久化与用户域 → 签名 Cookie / Session / Token 认证方案实验。

## 当前进度

- [x] 阶段一：TodoList CRUD（内存版，分层架构）
- [ ] 阶段二：Todo 接入 MySQL + 用户注册/登录/权限 + Todo 归属用户
- [ ] 阶段三：认证方案渐进实验（签名 Cookie → Cookie + Session → Token）

## 环境要求

- JDK 21+
- Maven 3.9+

## 技术选型

| 项目 | 选择 | 说明 |
|---|---|---|
| 语言/构建 | Java 21 / Maven | |
| Web 框架 | Spring Boot 3.5.16 | `spring-boot-starter-web` |
| 参数校验 | `spring-boot-starter-validation` | Jakarta Bean Validation |
| 测试 | JUnit 5 + MockMvc | `spring-boot-starter-test` |
| 数据访问 | 阶段一：内存实现；阶段二：MyBatis-Plus 3.5.19 | |
| 数据库 | 阶段二：MySQL | |

## 项目结构

```text
src/main/java/com/zzyl/backend2
├── Backend2Application.java          # 启动类
├── common/                           # 通用错误处理
│   ├── ErrorCode.java                # 错误码与 HTTP 状态码映射
│   ├── BusinessException.java        # 业务异常
│   ├── ErrorResponse.java            # 统一错误响应体
│   └── GlobalExceptionHandler.java   # @RestControllerAdvice 统一异常处理
└── todo/                             # Todo 模块（独立模块边界）
    ├── controller/
    │   └── TodoController.java       # HTTP 接入与参数校验
    ├── service/
    │   └── TodoService.java          # 业务规则
    ├── repository/
    │   ├── TodoRepository.java       # 仓储接口
    │   └── InMemoryTodoRepository.java # 阶段一内存实现
    └── model/
        ├── Todo.java                 # 领域模型
        ├── TodoCreateRequest.java    # 创建请求 DTO
        ├── TodoUpdateRequest.java    # 部分更新请求 DTO
        └── TodoResponse.java         # 响应 DTO
```

### 分层与解耦

```text
HTTP 请求
   ↓
TodoController  （接收请求、@Valid 参数校验、返回响应）
   ↓
TodoService     （业务规则：默认值、时间戳、404 判断、部分更新规则）
   ↓
TodoRepository  （数据读写接口）
   ↓
InMemoryTodoRepository（阶段一：ConcurrentHashMap 内存存储）
```

- `TodoController` 不包含业务规则，也不接触数据访问实现
- `TodoService` 只依赖 `TodoRepository` 接口，不依赖任何 HTTP 对象
- `TodoRepository` 只负责读写，不决定业务流程
- 阶段二接入 MySQL 时，只需提供新的 `TodoRepository` 实现（MyBatis-Plus），Service 与 Controller 无需修改
- Todo 模块只依赖 `common`，后续用户模块不会反向依赖 Todo 模块

## 启动

```bash
mvn spring-boot:run
```

服务默认监听 `http://localhost:8080`。

## 测试

```bash
mvn test
```

当前测试覆盖：

- `InMemoryTodoRepositoryTest`（4 个）：自增 ID、防御性拷贝、排序、删除返回值
- `TodoServiceTest`（10 个）：创建默认值、查询、部分更新、空更新 400、空白 title 400、404 场景、删除
- `TodoControllerTest`（13 个，MockMvc）：全部接口成功路径 + 非法参数/不存在/非法 JSON/空 PATCH 等错误路径
- `Backend2ApplicationTests`（1 个）：上下文加载

## API 文档

见 [docs/api.md](docs/api.md)。

## 设计文档

- 总体设计：`docs/superpowers/specs/2026-12-18-backend2-design.md`
- 阶段一实施计划：`docs/superpowers/plans/2026-12-18-stage-1-todo-memory.md`

## Git 阶段记录

- `stage-1-todo-memory`：阶段一 TodoList CRUD（内存实现）

## 未完成内容与已知问题

- 阶段一使用内存存储：应用重启后数据丢失、无法多实例共享、无数据库约束（阶段二接入 MySQL 解决）
- 用户注册/登录/权限、认证方案实验尚未实现（阶段二、三）
- Todo 列表暂无分页、过滤、排序参数（当前需求未要求）
- 暂无应用 Dockerfile 与 Compose 配置（阶段二补充 MySQL Compose）
