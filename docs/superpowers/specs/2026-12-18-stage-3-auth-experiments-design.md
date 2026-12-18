# 阶段三（认证方案渐进实验）设计文档

- 日期：2026-12-18
- 状态：已确认
- 依据：《2-电商基础.md》第三阶段要求（现行《2-后端基础.md》对 Cookie/Session/Token 的考察目标延续该内容）+ 总体设计 `docs/superpowers/specs/2026-12-18-backend2-design.md`

## 1. 目标与版本节奏

在同一分支（master）按顺序完成三个认证实验版本，每个版本独立 commit + tag、可运行、测试全绿：

1. **v1 签名 Cookie** → tag `auth-v1-signed-cookie`
2. **v2 Cookie + Session** → tag `auth-v2-session`
3. **v3 Token（JWT）** → tag `auth-v3-token`

三版实验完成后，主分支最终保留 **Token（JWT + Authorization: Bearer）** 作为最终方案，收尾提交后打 tag `stage-3-auth-final`。

模块边界保持稳定：Todo / User Controller 只依赖 `common.security.CurrentUser`，不感知认证方案；`auth` 模块内部按版本替换凭据签发、校验、退出实现。

## 2. 公共约定

- 签名/验签使用成熟库 `com.nimbusds:nimbus-jose-jwt:10.11.1`（HS256），不自行实现加密算法
- 密钥与代码分离：v1 读取环境变量 `AUTH_SECRET`，v3 读取 `AUTH_TOKEN_SECRET`；均要求 ≥32 字节，缺失或过短时应用启动失败（fail-fast）；不在仓库中提交任何真实密钥
- 测试通过测试专用属性注入假密钥；`PersistenceRestartTest` 通过启动参数传入
- 对外错误码沿用 `{code, message}` 结构；v1/v2 新增 `CSRF_REJECTED`(403)，v3 移除
- 日志只记录用户名，不记录明文密码、Cookie 值或 Token

## 3. 版本一：签名 Cookie（`auth-v1-signed-cookie`）

- 新增依赖 `nimbus-jose-jwt`
- 配置 `app.auth`：`secret`（`${AUTH_SECRET}`）、`ttl`（30m）、`cookie-name`（`AUTH_COOKIE`）、`cookie-secure`（false）
- `SignedCookieAuthService`
  - `issue(userId)`：生成 HS256 `SignedJWT`，claims 为 `sub`(userId)、`iat`、`exp`、`jti`（随机 UUID），序列化后作为 Cookie 值
  - `authenticate(value)`：解析 `SignedJWT` → 校验 `alg == HS256` → 验签 → 校验 `exp` 未过期 → `sub` 解析为 Long → 查库确认用户存在且 `ACTIVE`；任何一步失败返回 empty
  - 无服务端会话状态
- Cookie 属性：`HttpOnly`、`SameSite=Strict`、`Path=/`、`Max-Age=ttl`、`Secure` 由配置控制
- CSRF 处理（`CsrfProtectionInterceptor`，拦截 `/api/**` 的非安全方法 POST/PUT/PATCH/DELETE）：
  - 校验 `Origin`（缺失时回退 `Referer`）与当前请求同源（scheme + host + 规范化端口）；跨站或 `Origin: null` 返回 `403 CSRF_REJECTED`
  - 无 `Origin`/`Referer`（如 curl、非浏览器客户端）放行
  - 配合 `SameSite=Strict` 与 JSON 请求体作为纵深防御
- 退出：仅下发过期 Cookie 清空浏览器端；服务端无状态，旧 Cookie 在 `exp` 前仍有效（凭据撤销限制，README 说明并在集成测试中如实覆盖）
- `AuthController`：登录成功 `200` + `Set-Cookie` + 用户信息；退出幂等 `204` + 过期 Cookie
- 单元测试 `SignedCookieAuthServiceTest`：有效、过期、篡改、换密钥、无签名/非法串、缺声明、禁用/不存在用户、短密钥启动失败
- 集成测试：登录 Cookie 属性、篡改/伪造 Cookie 401、跨站 Origin 写操作 403、同源 Origin 放行、退出清 Cookie 但无状态限制、原 Todo/User 测试适配 Cookie 名

## 4. 版本二：Cookie + Session（`auth-v2-session`）

- 移除 nimbus 依赖；恢复 `app.session` 配置：`ttl`(30m)、`cookie-name`(`SESSION_ID`)、`cookie-secure`(false)
- `SessionAuthService`
  - `createSession(userId)`：先清理已过期会话，再生成 32 字节 `SecureRandom` Base64URL Session ID，内存 `ConcurrentHashMap` 保存 `userId + expiresAt`
  - `renewSession(previousSessionId, userId)`：**防会话固定**——若客户端已携带 SESSION_ID，先销毁旧会话，再签发全新 Session ID
  - `authenticate(sessionId)`：校验存在、未过期（过期即移除）、用户存在且 ACTIVE
  - `destroy(sessionId)`：删除会话
- `AuthController.login`：调用 `renewSession` 签发新 Session ID 并写 Cookie；`logout` 销毁服务端会话 + 清 Cookie（幂等）
- 保留 `CsrfProtectionInterceptor` 与 `CSRF_REJECTED`
- Cookie 属性同 v1（HttpOnly / SameSite=Strict / Path=/ / Max-Age / Secure 可配）
- 明确限制：内存会话重启丢失、多实例不共享（README 说明）
- 单元测试 `SessionAuthServiceTest`：可认证、过期拒绝、销毁拒绝、未知/空拒绝、禁用/不存在用户拒绝、`renewSession` 使旧 ID 失效且新 ID 不同
- 集成测试恢复：退出后旧 Cookie 401、Todo 退出后 401；新增：登录时携带攻击者预置 Session ID 会被替换且旧 ID 失效、已有会话再次登录会轮换并作废旧 ID；保留 CSRF 与 Cookie 篡改测试

## 5. 版本三：Token（`auth-v3-token`）

- 重新引入 `nimbus-jose-jwt`
- 选择 **JWT（HS256 签名结构化 Token）**：无服务端会话存储，验签即可识别身份；相较不透明随机 Token 无需查表，代价是无法天然撤销（用 `jti` 撤销名单缓解）
- 配置 `app.auth.token`：`secret`（`${AUTH_TOKEN_SECRET}`）、`issuer`（`backend2`）、`ttl`（30m）
- `TokenAuthService`
  - `issue(userId)` → `IssuedToken(value, expiresAt)`：HS256 `SignedJWT`，claims 最小化：`sub`(userId)、`iss`、`iat`、`exp`、`jti`；不含密码、邮箱等敏感信息
  - `authenticate(token)`：解析 → `alg == HS256` → 验签 → `iss` 匹配 → `exp` 未过期 → `sub`/`jti` 必填 → `jti` 不在撤销名单 → 查库确认用户存在且 ACTIVE
  - `revoke(token)`：仅对验签通过的 Token 提取 `jti` 加入内存撤销名单直到其 `exp`（顺带清理已过期条目）；非法 Token 静默忽略
  - 限制说明：撤销名单为单实例内存（重启失效、多实例需共享存储如 Redis）；每次校验用户状态会多一次 DB 查询，换取禁用/删除账号立即生效；纯无状态实现则旧 Token 在过期前仍有效
- `BearerTokens.extract(request)`：解析 `Authorization: Bearer <token>`（scheme 兼容大小写，token 非空）
- `CurrentUserArgumentResolver`：从 Authorization Header 解析 Token，缺失/格式错误/校验失败统一 `401 UNAUTHORIZED`
- `AuthController`
  - `POST /api/auth/login` → `200` 响应体 `{accessToken, tokenType: "Bearer", expiresIn, user}`，不设置 Cookie
  - `POST /api/auth/logout` → 携带 Bearer Token 时撤销当前 Token；幂等 `204`
- 移除 Cookie 工具、Session 实现与 CSRF 拦截器（Authorization Header 不会被浏览器自动携带，无 CSRF 面）
- 单测 `TokenAuthServiceTest`：有效、过期、篡改、换密钥、无签名/非 HS256、缺声明/错 issuer/非法 subject、已撤销、非法 Token 撤销无副作用、禁用/不存在用户、短密钥失败
- 集成测试：登录返回 Token 且无 Set-Cookie、Bearer 访问受保护接口、篡改 Token 401、畸形/缺失 Header 401、退出后旧 Token 401、幂等退出、禁用用户后旧 Token 401；Todo/User 测试全部改用 Bearer Header

## 6. 文档与最终收尾

- 更新 `docs/api.md`：Token 认证流程、登录响应结构、Authorization Header、错误码表、curl 示例
- 更新 `README.md`：
  - 当前进度（三阶段完成）
  - 三种方案流程与对比（状态保存位置、验证流程、退出方式、安全风险、扩展成本）
  - 最终保留 Token 的理由
  - 启动前设置 `AUTH_TOKEN_SECRET` 环境变量说明；测试与清理说明
  - 测试清单、Git tag 记录、已知问题与限制
- 最终全量 `mvn -ntp test` 通过后提交文档，打 tag `stage-3-auth-final`

## 7. Git 提交节奏（仅本地，不 push）

1. `docs: add stage 3 design spec and implementation plan`
2. `feat(auth): add signed-cookie authentication experiment (v1)` + tag `auth-v1-signed-cookie`
3. `feat(auth): add cookie + session authentication experiment (v2)` + tag `auth-v2-session`
4. `feat(auth): add JWT token authentication experiment (v3)` + tag `auth-v3-token`
5. `docs: update API documentation and README for stage 3` + tag `stage-3-auth-final`
