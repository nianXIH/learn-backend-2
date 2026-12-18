# 验证记录

本文记录本轮（电商第一轮：数据库、TodoList 与网页登录）实际执行过的验证：环境、浏览器操作、Apifox 调试用例、应用重启与自动化测试。所有验证均在 `2026-12-18` 本地执行，验证完成后已清理临时测试脚本与测试账号，仓库内不包含任何真实密钥或有效登录凭据。

## 1. 验证环境

| 项目 | 值 |
|---|---|
| 操作系统 | Windows 11 24H2（PowerShell 5.1） |
| JDK | Eclipse Temurin 21.0.13（Java 21） |
| 构建工具 | Maven 3.9.16 |
| 应用 | Spring Boot 3.5.16，端口 `8083` |
| 数据库 | MySQL 8.0.46（Docker Desktop + Docker Compose 容器 `backend2-mysql`，宿主 `3308` → 容器 `3306`，库 `backend2`） |
| 表结构初始化 | Flyway 启动时自动执行 `db/migration/V1__init_schema.sql` |
| 浏览器 | Microsoft Edge（headless + Chrome DevTools Protocol 驱动真实页面操作） |
| Token 密钥 | 启动前设置环境变量 `AUTH_TOKEN_SECRET`（本地演示值，未写入仓库） |

应用启动命令（PowerShell）：

```powershell
docker compose up -d          # 等待 backend2-mysql 变为 healthy
$env:AUTH_TOKEN_SECRET = "dev-only-secret-change-me-0123456789abcdef"
mvn spring-boot:run
```

## 2. 浏览器操作验证

入口：`http://localhost:8083/`（由 `src/main/resources/static/` 下的 `index.html`、`css/style.css`、`js/app.js` 提供，首页无需登录即可打开，但未登录时只显示注册/登录表单，不显示资料与待办区域）。

### 2.1 完整业务流程

在真实浏览器中按顺序完成以下操作，每步均检查页面显示与接口结果：

| 步骤 | 操作 | 预期与实际结果 |
|---|---|---|
| 1 | 打开 `http://localhost:8083/` | 返回 200，显示登录/注册页签，待办与资料区域隐藏 |
| 2 | 切换到「注册」页签，填写用户名、邮箱、密码、昵称并提交 | 提示「注册成功」，自动切回登录页签 |
| 3 | 用新账号登录 | 进入主界面，右上角显示当前用户名，加载个人资料与 Todo 列表 |
| 4 | 修改资料（邮箱、昵称）并提交 | 页面提示更新成功，资料卡显示新邮箱/昵称，刷新页面后仍为新值 |
| 5 | 修改密码（当前密码 → 新密码） | 提示修改成功；退出后用旧密码登录返回 `401 INVALID_CREDENTIALS`，新密码登录成功 |
| 6 | 创建 Todo（标题 + 内容） | 列表新增该待办（本次验证生成 id=107），计数刷新 |
| 7 | 点击「详情」 | 详情区域显示该待办的标题、内容、完成状态与时间字段 |
| 8 | 标记完成 | 待办状态变为已完成，`completed=true` |
| 9 | 编辑标题与内容（弹窗 `<dialog>`） | 保存后列表显示修改后的标题/内容 |
| 10 | 删除该待办 | 该条从列表消失，再次查看详情/接口返回 `404 TODO_NOT_FOUND` |
| 11 | 新建待办「重启后保留的待办」（本次验证生成 id=108） | 创建成功并显示在列表中，用于后续应用重启验证 |
| 12 | 点击「退出」 | 本地登录态（`localStorage` 中 Token）被清除，回到登录页；用退出前的旧 Token 直接请求受保护接口返回 `401 UNAUTHORIZED` |
| 13 | 用新密码重新登录 | 登录成功，列表中仍能看到上一步创建的待办 |
| 14 | 在浏览器 `localStorage` 写入一个伪造 Token 后刷新页面 | 刷新后请求 `GET /api/users/me` 返回 401，页面清除登录态并回到登录页，提示「登录已失效或已退出，请重新登录」 |

说明：页面通过 `fetch` 在请求头显式携带 `Authorization: Bearer <accessToken>`（Token 存于 `localStorage`，不依赖 Cookie）；任何受保护请求返回 401 时前端统一清理本地登录态并回到登录页。

### 2.2 错误提示验证

在浏览器中触发以下错误场景，页面均以红色错误信息展示后端返回的错误码/说明或本地校验提示：

| 场景 | 页面实际提示 | 说明 |
|---|---|---|
| 不存在的用户 / 错误密码登录 | `Invalid username or password（INVALID_CREDENTIALS）` | 用户名不存在与密码错误统一提示，不泄露账号是否存在 |
| 注册已存在的用户名 | `Username is already taken（USERNAME_TAKEN）` | 应用层查重 + 数据库唯一约束兜底 |
| 创建 Todo 时标题为空 | `Request validation failed（VALIDATION_ERROR）；title: title must not be blank` | 后端 Bean Validation 错误详情展示到页面 |
| 资料表单邮箱与昵称均为空 | `邮箱和昵称至少填写一项` | 前端本地校验，不发请求（后端同样对空 PATCH 返回 `400 VALIDATION_ERROR`） |
| 修改密码时当前密码错误 | `Current password is incorrect（INVALID_CURRENT_PASSWORD）` | 修改失败，原密码仍可登录 |

### 2.3 页面可访问性（未登录状态）

- `GET /`：200，返回首页（欢迎页 forward 到 `index.html`）
- `GET /index.html`：200，`text/html`，包含登录/注册/资料/改密/待办表单与 `js/app.js` 引用
- `GET /css/style.css`：200，`text/css`
- `GET /js/app.js`：200，`text/javascript`，调用 `/api/auth/login`、`/api/todos` 等接口并携带 `Authorization: Bearer`
- 以上静态资源均无需登录即可访问；受保护数据仅通过需要 Bearer Token 的 `/api/**` 接口提供

### 2.4 修复项浏览器回归验证

针对代码审查发现的页面清理与重复提交问题，在真实浏览器中重新验证：

| 验证项 | 操作 | 实际结果 |
|---|---|---|
| 防重复提交 | 在创建待办表单同一事件循环内连续触发两次 `requestSubmit()` | 只创建 1 条待办（接口查询同标题数量为 1），提交期间提交按钮被禁用 |
| 退出清理 | 用户 A 创建待办并打开编辑弹窗后点击退出 | 编辑弹窗关闭，待办列表与详情 DOM 清空，计数重置为「共 0 条」，资料字段、表单输入与右上角用户名标签均清空（首次验证发现编辑表单未重置，补上 `editForm.reset()` 后通过） |
| 换账号隔离 | 用户 A 退出后注册并登录用户 B | 用户 B 页面不显示用户 A 的待办，初始列表为空 |
| 401 清理 | 用户 B 打开编辑弹窗后使 Token 失效并提交修改 | 接口返回 401，页面回到登录页并提示「登录已失效或已退出，请重新登录」；编辑弹窗关闭，待办/资料 DOM 清空，提交按钮恢复可用，`localStorage` Token 已清除 |

验证完成后已清理临时脚本与测试账号 `web_fix_a`、`web_fix_b`。

## 3. Apifox 接口调试验证

提交物位于 `docs/apifox/`：

- `openapi.json`：由运行中的应用 `GET /v3/api-docs` 直接导出的 OpenAPI 3.1 接口定义（7 个路径、11 个接口操作、Bearer 鉴权方案、请求/响应结构）
- `learn-backend.postman_collection.json`：Postman Collection v2.1 格式的调试用例（5 个文件夹、27 个请求，含自动保存变量与后置断言）
- `README.md`：导入步骤、变量说明、27 步顺序与预期结果、手动设置凭据方法

导入与运行方式见 [docs/apifox/README.md](apifox/README.md)。

### 实际执行结果

为验证调试用例本身正确、断言与预期一致，使用 Node 脚本解析 `learn-backend.postman_collection.json`，按顺序对真实运行的应用（`http://localhost:8083`）发送全部 27 个请求，并执行每个请求的 `pm.test` / `pm.expect` 后置断言与变量写入逻辑：

- 结果：**27 / 27 个请求的断言全部通过**
- 覆盖场景：
  - 正常注册、登录、查询/修改资料、修改密码、新密码重新登录
  - 重复注册（409 `USERNAME_TAKEN`）、错误密码登录（401 `INVALID_CREDENTIALS`）、旧密码登录失败（401）
  - 未登录访问受保护接口（401 `UNAUTHORIZED`）
  - Todo 创建 / 列表 / 详情 / 更新标题并标记完成 / 删除 / 删除后再查（404 `TODO_NOT_FOUND`）
  - 非法参数创建 Todo（400 `VALIDATION_ERROR`）、查询不存在的 Todo（404 `TODO_NOT_FOUND`）
  - 多用户越权：第二个用户查询/修改/删除第一个用户的 Todo 均返回 404 `TODO_NOT_FOUND`，第一个用户确认数据未被篡改
  - 退出登录（204）后用旧 Token 访问受保护接口（401 `UNAUTHORIZED`）
- 验证完成后已清理脚本及测试账号 `demo_user`、`demo_other`

> 说明：以上执行使用了 Postman Collection 的断言脚本逻辑（Apifox 与 Postman 集合脚本 API 兼容），验证了接口与用例的正确性。实际在 Apifox 客户端导入并点击运行的操作由使用者按 `docs/apifox/README.md` 执行；如 Apifox 版本未带出后置脚本，可按 README 中「手动设置登录凭据」方式调试。整套用例重复运行前需保证示例账号不存在（重置数据库或修改变量中的用户名/邮箱）。

## 4. 应用重启验证（数据持久化）

1. 在浏览器流程创建待办「重启后保留的待办」（id=108）并修改密码成功后，停止应用进程（确认 `8083` 端口无监听）。
2. 重新设置相同的 `AUTH_TOKEN_SECRET`，再次执行 `mvn spring-boot:run` 启动应用；Flyway 检查迁移已执行，MySQL 数据卷保留。
3. 重启后验证结果：
   - 首页 `GET /` 返回 200；
   - 使用重启前注册的账号与新密码登录返回 `200` 并取得新的 `accessToken`；
   - `GET /api/todos` 返回重启前创建的待办（标题「重启后保留的待办」仍在，归属关系与完成状态正确）；
   - 说明用户资料、密码散列与 Todo 数据均持久化在 MySQL，应用重启不丢失。
4. 验证完成后已从数据库清理验证账号与待办。

（Token 撤销名单保存在进程内存，应用重启后清空，属于已知限制，见 README「未完成内容与已知问题」。）

## 5. 自动化测试

命令：

```bash
docker compose up -d   # 确保 MySQL 就绪
mvn clean test
```

结果：**107 个测试，全部通过（Failures: 0, Errors: 0, Skipped: 0）**，其中本轮新增 14 个：

- `StaticPageTest`（4 个）：`GET /` forward 到 `index.html`；`GET /index.html` 无需登录返回 200 且包含全部表单与脚本引用；CSS 静态资源 200；JS 静态资源 200 且调用受保护接口并携带 Bearer 头
- `TodoPersistenceFailureTest`（5 个，`@MockitoBean` 模拟 Repository 抛出 `DataAccessResourceFailureException`）：创建/列表/详情/更新/删除数据库操作失败时返回 `500 INTERNAL_ERROR`，响应不泄露内部错误细节，创建失败不产生数据、更新失败保留原数据、删除失败不删除数据
- `UserPersistenceFailureTest`（5 个）：注册数据库写失败返回 500 且不创建用户、登录数据库读失败返回 500 且不返回 Token、修改密码数据库写失败返回 500 且库中 `password_hash` 保持不变、查询当前用户数据库读失败返回 500、修改资料数据库写失败返回 500 且邮箱与昵称保持原值
- 说明：`TodoPersistenceFailureTest` / `UserPersistenceFailureTest` 用 `@MockitoBean` 替换 Repository 模拟数据库访问异常，Repository 写方法不会真正访问数据库，JDBC 断言用于确认失败路径没有额外写入；真实数据库唯一约束与事务回滚由 `UserRepositoryConstraintTest` 覆盖

原有 93 个测试（Todo CRUD、非法参数与不存在、注册/登录/退出/资料/改密、重复注册/错误密码/未登录、越权访问、Token 过期/篡改/撤销、数据库唯一约束与事务、重启持久化、OpenAPI 文档、静态错误路径等）继续全部通过，明细见 README「测试」一节。

## 6. 结论与备注

- 必做内容：MySQL 持久化与迁移脚本、TodoList 接口、网页注册/登录/退出/资料/改密/待办操作、鉴权与用户数据隔离、错误提示、Apifox 接口定义与调试用例、重启持久化、失败场景测试均已验证通过。
- Docker 选学：未编写应用 `Dockerfile`；仅使用 `compose.yaml` 启动 MySQL，本机应用与数据库的初始化、启动、停止步骤见 README。
- 本次验证所有请求日志只记录用户名等必要信息，未输出密码、Token 或内部错误堆栈细节。
