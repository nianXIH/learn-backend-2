# API 文档

## 基础信息

- Base URL：`http://localhost:8083`
- 请求/响应格式：`application/json`
- 时间字段：ISO-8601 UTC，例如 `2026-12-18T06:30:00Z`
- 交互式文档（Swagger UI）：应用启动后访问 `http://localhost:8083/swagger-ui.html`（自动跳转到 `/swagger-ui/index.html`），OpenAPI JSON 位于 `http://localhost:8083/v3/api-docs`；登录获取 `accessToken` 后点击页面右上角 **Authorize** 填入即可在线调试需登录接口
- 认证方式（JWT Access Token，最终方案）：
  - 调用 `POST /api/auth/login` 成功后，响应体返回 `accessToken`（HS256 签名 JWT，默认有效期 30 分钟），**不设置 Cookie**
  - 需要登录的接口在请求头携带：`Authorization: Bearer <accessToken>`
  - 服务端校验签名、`iss`、`exp`、`jti` 撤销状态，并确认用户存在且为 `ACTIVE`；Token 缺失、Header 格式错误、签名无效、过期、已撤销或用户被禁用统一返回 `401 UNAUTHORIZED`
  - 退出登录后当前 Token 立即失效（加入服务端内存撤销名单）
  - 认证不依赖 Cookie，不使用 CSRF 校验；客户端应在每次请求显式附加 Header
- Token 声明（最小化）：`sub`（用户 id）、`iss`（`backend2`）、`iat`、`exp`、`jti`（随机 UUID）；不包含密码、邮箱、昵称等敏感资料
- 网页页面入口：应用启动后浏览器访问 `http://localhost:8083/`（静态文件位于 `src/main/resources/static/`，页面通过 `fetch` 调用下列 `/api/**` 接口并在 `Authorization` 请求头携带 Token；操作流程与错误提示验证见 [verification.md](verification.md)）
- Apifox 可导入的接口定义与调试用例：`docs/apifox/openapi.json`、`docs/apifox/learn-backend.postman_collection.json`，导入与运行方式见 [apifox/README.md](apifox/README.md)

## 统一错误响应

所有错误均返回如下结构：

```json
{
  "code": "TODO_NOT_FOUND",
  "message": "Todo 1 not found",
  "details": [
    { "field": "title", "message": "title must not be blank" }
  ]
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `code` | string | 错误码（见下表） |
| `message` | string | 可读的错误描述 |
| `details` | array | 可选，仅参数校验失败时出现；每项为 `{field, message}` |

### 错误码

| 错误码 | HTTP 状态码 | 触发场景 |
|---|---|---|
| `VALIDATION_ERROR` | 400 | 请求体字段校验失败；PATCH 未提供任何字段；PATCH 的 title 为空白；新密码与旧密码相同 |
| `INVALID_REQUEST` | 400 | 请求体不是合法 JSON；路径参数类型错误（如 id 非数字） |
| `INVALID_CURRENT_PASSWORD` | 400 | 修改密码时当前密码不正确 |
| `UNAUTHORIZED` | 401 | 未携带 Token、Token 格式错误/签名无效/已过期/已被撤销、用户被禁用或已不存在 |
| `INVALID_CREDENTIALS` | 401 | 登录时用户名不存在或密码错误（统一返回，不区分账号是否存在） |
| `ACCOUNT_DISABLED` | 401 | 登录凭证正确但账户被禁用 |
| `NOT_FOUND` | 404 | 请求的路径/静态资源不存在（如浏览器自动请求的 `/favicon.ico` 或任何未定义路由） |
| `TODO_NOT_FOUND` | 404 | 指定 id 的 Todo 不存在，或不属于当前登录用户（越权访问不泄露资源是否存在） |
| `USERNAME_TAKEN` | 409 | 用户名已被注册（应用层查重 + 数据库唯一约束兜底） |
| `EMAIL_TAKEN` | 409 | 邮箱已被注册/被其他用户使用（应用层查重 + 数据库唯一约束兜底） |
| `USER_ALREADY_EXISTS` | 409 | 其他唯一约束冲突兜底 |
| `INTERNAL_ERROR` | 500 | 服务器内部错误（如数据库操作失败）；响应只返回通用信息，不泄露内部错误细节，详细原因仅记录服务端日志 |

## 数据对象

### User 对象

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 唯一标识（自增） |
| `username` | string | 用户名（3~50 位字母、数字、下划线），唯一 |
| `email` | string | 邮箱，唯一 |
| `nickname` | string \| null | 昵称，可选，最多 50 字符 |
| `status` | string | 账户状态，注册默认 `ACTIVE` |
| `createdAt` | string | 创建时间（ISO-8601） |
| `updatedAt` | string | 最后更新时间（ISO-8601） |

响应中永远不包含密码或密码散列。

### 登录响应对象

| 字段 | 类型 | 说明 |
|---|---|---|
| `accessToken` | string | HS256 签名 JWT，放入 `Authorization: Bearer <accessToken>` |
| `tokenType` | string | 固定为 `Bearer` |
| `expiresIn` | number | 有效期（秒），默认 `1800`（由 `app.auth.token.ttl` 决定） |
| `user` | object | 当前登录用户的 User 对象（不含密码散列） |

### Todo 对象

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 唯一标识（自增） |
| `userId` | number | 所属用户 id（由服务端按当前登录用户写入） |
| `title` | string | 标题，必填，1~100 字符 |
| `content` | string \| null | 内容，可选，最多 1000 字符 |
| `completed` | boolean | 是否完成，创建时默认 `false` |
| `createdAt` | string | 创建时间（ISO-8601） |
| `updatedAt` | string | 最后更新时间（ISO-8601） |

## 接口列表

### 认证接口

#### 1. 注册

`POST /api/auth/register`（无需登录）

请求体：

```json
{
  "username": "alice",
  "email": "alice@example.com",
  "password": "password123",
  "nickname": "Alice"
}
```

- `username`：必填，3~50 位字母、数字或下划线，唯一
- `email`：必填，合法邮箱，≤100 字符，唯一
- `password`：必填，8~72 字符（服务端只存 BCrypt 散列）
- `nickname`：可选，≤50 字符

成功响应 `201 Created`，返回 User 对象（不含密码散列）。

错误：

- 参数不合法：`400 VALIDATION_ERROR`
- 用户名已存在：`409 USERNAME_TAKEN`
- 邮箱已存在：`409 EMAIL_TAKEN`

#### 2. 登录

`POST /api/auth/login`（无需登录）

请求体：

```json
{
  "username": "alice",
  "password": "password123"
}
```

成功响应 `200 OK`（不设置 `Set-Cookie`，无响应头 Cookie）：

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiaXNzIjoiYmFja2VuZDIi...",
  "tokenType": "Bearer",
  "expiresIn": 1800,
  "user": {
    "id": 1,
    "username": "alice",
    "email": "alice@example.com",
    "nickname": "Alice",
    "status": "ACTIVE",
    "createdAt": "2026-12-18T06:30:00Z",
    "updatedAt": "2026-12-18T06:30:00Z"
  }
}
```

后续访问受保护接口时携带请求头：

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9....
```

错误：

- 参数不合法：`400 VALIDATION_ERROR`
- 用户名不存在或密码错误：`401 INVALID_CREDENTIALS`（两种情况返回相同的 `code` 与 `message`：`Invalid username or password`）
- 账户被禁用：`401 ACCOUNT_DISABLED`

#### 3. 退出登录

`POST /api/auth/logout`（无需登录，幂等）

- 若请求头携带有效的 `Authorization: Bearer <accessToken>`，服务端将该 Token 的 `jti` 加入撤销名单，使其立即失效
- 未携带 Token 或 Token 非法/已过期时不报错，无副作用
- 响应 `204 No Content`（无响应体，不设置 Cookie）
- 退出后旧 Token 再访问受保护接口返回 `401 UNAUTHORIZED`
- 说明：退出只撤销当前 Token；同一用户其他已签发的 Token 在有效期（默认 30 分钟）内仍有效。撤销名单保存在单实例进程内存，应用重启后清空

### 用户接口（均需登录）

以下接口均需在请求头携带 `Authorization: Bearer <accessToken>`；缺失、格式错误、无效、过期或已撤销统一返回 `401 UNAUTHORIZED`。

#### 4. 查询当前用户

`GET /api/users/me`

成功响应 `200 OK`，返回当前登录用户的 User 对象。

#### 5. 修改当前用户资料

`PATCH /api/users/me`

请求体可包含 `email`、`nickname` 的任意子集，至少提供一项：

```json
{
  "email": "new@example.com",
  "nickname": "NewName"
}
```

成功响应 `200 OK`，返回更新后的 User 对象。

错误：

- 未提供任何字段 / 邮箱格式非法：`400 VALIDATION_ERROR`
- 邮箱已被其他用户占用：`409 EMAIL_TAKEN`

#### 6. 修改密码

`PUT /api/users/me/password`

请求体：

```json
{
  "currentPassword": "password123",
  "newPassword": "newPassword123"
}
```

- `currentPassword`：当前密码，必填
- `newPassword`：新密码，必填，8~72 字符，且不能与当前密码相同

成功响应 `204 No Content`；此后旧密码登录失败（`401 INVALID_CREDENTIALS`），新密码可正常登录。

已知限制：修改密码不会撤销该用户已签发的其他 Token，旧 Token 在有效期内仍可访问，过期后需使用新密码重新登录。

错误：

- 当前密码错误：`400 INVALID_CURRENT_PASSWORD`
- 新密码长度不符 / 与当前密码相同：`400 VALIDATION_ERROR`

### Todo 接口（均需登录）

以下接口均需在请求头携带 `Authorization: Bearer <accessToken>`。

所有 Todo 接口仅操作当前登录用户自己的数据：

- 创建时 `userId` 由服务端从认证上下文（当前 Token 对应的用户身份）中取得，请求体不接受 `userId`
- 列表只返回当前用户的 Todo
- 查询/更新/删除他人的 Todo 与不存在同样返回 `404 TODO_NOT_FOUND`，不泄露资源是否存在
- 未登录或 Token 无效、过期、已撤销统一返回 `401 UNAUTHORIZED`

#### 7. 创建 Todo

`POST /api/todos`（需登录）

请求体：

```json
{
  "title": "Buy milk",
  "content": "2 liters"
}
```

- `title`：必填，非空白，≤100 字符
- `content`：可选，≤1000 字符

成功响应 `201 Created`：

```json
{
  "id": 1,
  "userId": 1,
  "title": "Buy milk",
  "content": "2 liters",
  "completed": false,
  "createdAt": "2026-12-18T06:30:00Z",
  "updatedAt": "2026-12-18T06:30:00Z"
}
```

错误响应 `400 Bad Request` 示例（缺少 title）：

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "details": [
    { "field": "title", "message": "title must not be blank" }
  ]
}
```

#### 8. 查询当前用户的 Todo 列表

`GET /api/todos`（需登录）

成功响应 `200 OK`（按 id 升序，仅包含当前用户的记录）：

```json
[
  {
    "id": 1,
    "userId": 1,
    "title": "Buy milk",
    "content": "2 liters",
    "completed": false,
    "createdAt": "2026-12-18T06:30:00Z",
    "updatedAt": "2026-12-18T06:30:00Z"
  }
]
```

#### 9. 查询 Todo 详情

`GET /api/todos/{id}`（需登录）

- 成功：`200 OK`，返回 Todo 对象
- id 非数字：`400 INVALID_REQUEST`
- 不存在或不属于当前用户：`404 TODO_NOT_FOUND`

#### 10. 更新 Todo（部分更新）

`PATCH /api/todos/{id}`（需登录）

请求体可包含 `title`、`content`、`completed` 的任意子集，但至少提供一个字段：

```json
{
  "title": "Buy oat milk",
  "completed": true
}
```

- `title`：若提供必须非空白，≤100 字符
- `content`：≤1000 字符
- `completed`：boolean

成功响应 `200 OK`，返回更新后的 Todo 对象（`updatedAt` 刷新，`createdAt` 不变）。

错误：

- 请求体为 `{}` 或未提供任何字段：`400 VALIDATION_ERROR`
- Todo 不存在或不属于当前用户：`404 TODO_NOT_FOUND`

#### 11. 删除 Todo

`DELETE /api/todos/{id}`（需登录）

- 成功：`204 No Content`（无响应体）
- Todo 不存在或不属于当前用户：`404 TODO_NOT_FOUND`

## curl 示例

```bash
# 注册
curl -i -X POST http://localhost:8083/api/auth/register \
  -H "Content-Type: application/json" \
  -d "{\"username\":\"alice\",\"email\":\"alice@example.com\",\"password\":\"password123\",\"nickname\":\"Alice\"}"

# 登录并提取 accessToken（需要 jq；也可直接看响应体，手动复制 accessToken）
TOKEN=$(curl -s -X POST http://localhost:8083/api/auth/login \
  -H "Content-Type: application/json" \
  -d "{\"username\":\"alice\",\"password\":\"password123\"}" | jq -r .accessToken)

# 查询当前用户
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/users/me

# 修改资料
curl -i -X PATCH http://localhost:8083/api/users/me \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"nickname\":\"NewName\"}"

# 修改密码
curl -i -X PUT http://localhost:8083/api/users/me/password \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"currentPassword\":\"password123\",\"newPassword\":\"newPassword123\"}"

# 创建 Todo
curl -i -X POST http://localhost:8083/api/todos \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"title\":\"Buy milk\",\"content\":\"2 liters\"}"

# 列表
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/todos

# 详情
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/todos/1

# 更新
curl -i -X PATCH http://localhost:8083/api/todos/1 \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"completed\":true}"

# 删除
curl -i -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/todos/1

# 退出登录（撤销当前 Token）
curl -i -X POST -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/auth/logout
```
