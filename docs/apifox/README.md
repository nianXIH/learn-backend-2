# Apifox 接口定义与调试用例

本目录提供可导入 Apifox 的接口定义与调试用例，均使用**示例账号和占位配置**，不包含真实密码、密钥或有效登录凭据。

## 文件说明

| 文件 | 内容 | Apifox 导入方式 |
|---|---|---|
| `openapi.json` | OpenAPI 3.1 接口定义（由应用 `/v3/api-docs` 导出，含全部 11 个接口操作、请求/响应结构、错误响应与 Bearer 鉴权方案） | 项目 → 导入数据 → OpenAPI/Swagger → 选择文件 |
| `learn-backend.postman_collection.json` | Postman Collection v2.1 格式的调试用例（5 个文件夹、27 个请求，含自动保存 Token、断言脚本与正常/未登录/越权场景） | 项目 → 导入数据 → Postman Collection → 选择文件 |

> 说明：Apifox 原生支持导入 OpenAPI/Swagger 与 Postman Collection。若客户端版本对 Postman 后置脚本映射有差异，可按本文“手动设置登录凭据”方式调试，接口与断言逻辑不变。

## 前置条件

1. MySQL 已启动：`docker compose up -d`（等待 `backend2-mysql` 健康）
2. 已设置环境变量 `AUTH_TOKEN_SECRET` 并启动应用：`mvn spring-boot:run`
3. 应用监听 `http://localhost:8083`

## 导入步骤

1. 打开 Apifox，新建或进入项目。
2. 导入接口定义：项目 → 导入数据 → **OpenAPI/Swagger** → 选择 `docs/apifox/openapi.json`。
3. 导入调试用例：项目 → 导入数据 → **Postman Collection** → 选择 `docs/apifox/learn-backend.postman_collection.json`。
4. 检查集合变量 / 环境变量（导入后应自动带入，也可手动新建环境并补齐）：

| 变量 | 占位默认值 | 说明 |
|---|---|---|
| `baseUrl` | `http://localhost:8083` | 后端地址 |
| `username` / `email` | `demo_user` / `demo_user@example.com` | 第一个示例账号（占位） |
| `updatedEmail` | `demo_user_new@example.com` | 修改资料用例使用 |
| `password` / `newPassword` | `ChangeMe123` / `ChangeMe456` | 示例密码（占位，仅用于本地演示） |
| `otherUsername` / `otherEmail` | `demo_other` / `demo_other@example.com` | 第二个示例账号，用于越权验证 |
| `accessToken` | 空 | 由“登录并保存 accessToken”后置脚本写入（也可手动粘贴） |
| `otherAccessToken` | 空 | 由第二个账号登录后置脚本写入 |
| `todoId` / `user1TodoId` | 空 | 由创建 Todo 请求后置脚本写入 |

5. 登录凭据设置：集合已配置 **Bearer Token** 认证，Token 值为 `{{accessToken}}`；无需登录的请求（注册、登录、未登录访问）单独设置为 **No Auth**；越权用例单独使用 `{{otherAccessToken}}`。登录成功后后置脚本会自动写入变量，无需手动复制。
6. 若导入后未带出脚本或变量：在“登录并保存 accessToken”请求的后置操作中添加脚本（或手动复制响应中的 `accessToken` 到环境变量 `accessToken`）：
   ```js
   const json = pm.response.json();
   pm.collectionVariables.set("accessToken", json.accessToken);
   ```

## 调试顺序与预期结果

请按文件夹编号顺序运行（**首次运行前请确保示例账号不存在**；整套用例重复运行前需重置数据库 `docker compose down -v && docker compose up -d` 或修改变量中的用户名/邮箱；执行“修改密码”后示例账号密码变为 `{{newPassword}}`）：

| 顺序 | 请求 | 方法与路径 | 预期结果 | 覆盖点 |
|---|---|---|---|---|
| 1 | 注册新账号 | `POST /api/auth/register` | 201，返回 User（无密码散列） | 正常注册 |
| 2 | 重复注册同名账号 | `POST /api/auth/register` | 409 `USERNAME_TAKEN` | 重复注册 |
| 3 | 登录并保存 accessToken | `POST /api/auth/login` | 200，返回 `accessToken` 并写入变量 | 登录、设置登录凭据 |
| 4 | 错误密码登录 | `POST /api/auth/login` | 401 `INVALID_CREDENTIALS` | 错误密码 |
| 5 | 未登录访问受保护接口 | `GET /api/todos`（无 Token） | 401 `UNAUTHORIZED` | 未登录访问 |
| 6 | 查询当前用户 | `GET /api/users/me` | 200，username 匹配 | 个人信息查看 |
| 7 | 修改当前用户资料 | `PATCH /api/users/me` | 200，email/nickname 更新 | 个人信息修改 |
| 8 | 修改密码 | `PUT /api/users/me/password` | 204 | 修改密码 |
| 9 | 旧密码登录失败 | `POST /api/auth/login` | 401 `INVALID_CREDENTIALS` | 旧密码失效 |
| 10 | 新密码登录成功 | `POST /api/auth/login` | 200，刷新 accessToken | 新密码生效 |
| 11 | 创建 Todo | `POST /api/todos` | 201，`completed=false`，保存 id | Todo 创建 |
| 12 | 查询 Todo 列表 | `GET /api/todos` | 200，包含刚创建的 Todo | Todo 列表 |
| 13 | 查询 Todo 详情 | `GET /api/todos/{id}` | 200，id/title 匹配 | Todo 详情 |
| 14 | 更新 Todo（改标题并完成） | `PATCH /api/todos/{id}` | 200，字段更新生效 | Todo 修改/标记完成 |
| 15 | 非法参数创建 Todo | `POST /api/todos`（缺少 title） | 400 `VALIDATION_ERROR` | 非法参数 |
| 16 | 查询不存在的 Todo | `GET /api/todos/999999999` | 404 `TODO_NOT_FOUND` | 目标不存在 |
| 17 | 删除 Todo | `DELETE /api/todos/{id}` | 204 | Todo 删除 |
| 18 | 删除后再查 | `GET /api/todos/{id}` | 404 `TODO_NOT_FOUND` | 删除生效 |
| 19 | 注册第二个账号 | `POST /api/auth/register` | 201 | 多用户准备 |
| 20 | 第二个账号登录 | `POST /api/auth/login` | 200，保存 `otherAccessToken` | 第二个用户凭据 |
| 21 | 第一个用户创建 Todo | `POST /api/todos` | 201，保存 `user1TodoId` | 归属用户 A |
| 22 | 其他用户查询该 Todo | `GET /api/todos/{id}`（Token B） | 404 `TODO_NOT_FOUND` | 越权查询 |
| 23 | 其他用户修改该 Todo | `PATCH /api/todos/{id}`（Token B） | 404 `TODO_NOT_FOUND` | 越权修改 |
| 24 | 其他用户删除该 Todo | `DELETE /api/todos/{id}`（Token B） | 404 `TODO_NOT_FOUND` | 越权删除 |
| 25 | 第一个用户确认数据未变 | `GET /api/todos/{id}`（Token A） | 200，title/completed 未被篡改 | 越权未生效 |
| 26 | 退出登录 | `POST /api/auth/logout` | 204 | 退出撤销 Token |
| 27 | 退出后旧 Token 访问 | `GET /api/todos`（旧 Token） | 401 `UNAUTHORIZED` | 退出后需重新登录 |

## 手动设置登录凭据（不依赖脚本时）

1. 调用“登录”接口，复制响应体中的 `accessToken`（不要加 `Bearer ` 前缀）。
2. 在 Apifox 环境变量中把 `accessToken` 设为该值，或在受保护接口的“Auth → Bearer Token”中填入 `{{accessToken}}`。
3. 退出登录后，再用旧 Token 调用受保护接口，应返回 `401 UNAUTHORIZED`。

## 注意

- 所有密码、用户名、Token 均为占位/运行期变量，仓库内不保存真实密码或有效 Token。
- `openapi.json` 描述请求/响应数据结构，带 JSON 示例的接口说明见 [docs/api.md](../api.md) 与 Swagger UI；本调试集合通过后置断言校验状态码、错误码与响应字段，不内嵌固定的响应示例。
- Apifox 调试用于验证接口契约与异常场景，不能替代浏览器页面操作验证；浏览器验证记录见 [docs/verification.md](../verification.md)。
- 接口字段与错误码的完整说明见 [docs/api.md](../api.md) 与交互式文档 `http://localhost:8083/swagger-ui.html`。
