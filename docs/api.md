# API 文档

## 基础信息

- Base URL：`http://localhost:8080`
- 请求/响应格式：`application/json`
- 时间字段：ISO-8601 UTC，例如 `2026-12-18T06:30:00Z`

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
| `VALIDATION_ERROR` | 400 | 请求体字段校验失败；PATCH 未提供任何字段；PATCH 的 title 为空白 |
| `INVALID_REQUEST` | 400 | 请求体不是合法 JSON；路径参数类型错误（如 id 非数字） |
| `TODO_NOT_FOUND` | 404 | 指定 id 的 Todo 不存在 |
| `INTERNAL_ERROR` | 500 | 服务器内部错误 |

## Todo 对象

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | number | 唯一标识（自增） |
| `title` | string | 标题，必填，1~100 字符 |
| `content` | string \| null | 内容，可选，最多 1000 字符 |
| `completed` | boolean | 是否完成，创建时默认 `false` |
| `createdAt` | string | 创建时间（ISO-8601） |
| `updatedAt` | string | 最后更新时间（ISO-8601） |

## 接口列表

### 1. 创建 Todo

`POST /api/todos`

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

### 2. 查询 Todo 列表

`GET /api/todos`

成功响应 `200 OK`（按 id 升序）：

```json
[
  {
    "id": 1,
    "title": "Buy milk",
    "content": "2 liters",
    "completed": false,
    "createdAt": "2026-12-18T06:30:00Z",
    "updatedAt": "2026-12-18T06:30:00Z"
  }
]
```

### 3. 查询 Todo 详情

`GET /api/todos/{id}`

- 成功：`200 OK`，返回 Todo 对象
- id 非数字：`400 INVALID_REQUEST`
- 不存在：`404 TODO_NOT_FOUND`

### 4. 更新 Todo（部分更新）

`PATCH /api/todos/{id}`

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
- Todo 不存在：`404 TODO_NOT_FOUND`

### 5. 删除 Todo

`DELETE /api/todos/{id}`

- 成功：`204 No Content`（无响应体）
- Todo 不存在：`404 TODO_NOT_FOUND`

## curl 示例

```bash
# 创建
curl -i -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -d "{\"title\":\"Buy milk\",\"content\":\"2 liters\"}"

# 列表
curl -i http://localhost:8080/api/todos

# 详情
curl -i http://localhost:8080/api/todos/1

# 更新
curl -i -X PATCH http://localhost:8080/api/todos/1 \
  -H "Content-Type: application/json" \
  -d "{\"completed\":true}"

# 删除
curl -i -X DELETE http://localhost:8080/api/todos/1
```
