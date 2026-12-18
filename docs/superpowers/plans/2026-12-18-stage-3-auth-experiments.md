# Stage 3（认证方案渐进实验）实施计划

> **For agentic workers:** Execute task-by-task, verify with `mvn -ntp test` after each task, commit + tag per experiment version.

**Goal:** 依次实现并保存三个可运行认证版本（签名 Cookie → Cookie+Session → Token JWT），最终在主分支保留 Token(JWT) 方案并完善文档。

**Architecture:** 保持 `common.security.CurrentUser` 与 Todo/User Controller 不变，仅在 `auth` 模块替换凭据的签发/校验/退出实现与 `CurrentUserArgumentResolver` 的凭据来源。使用 `nimbus-jose-jwt 10.11.1` 做 HS256 签名/验签。

**Tech Stack:** Spring Boot 3.5.16、nimbus-jose-jwt 10.11.1、MyBatis-Plus 3.5.19、MySQL 8.0、JUnit5/MockMvc/Mockito。

**Spec:** `docs/superpowers/specs/2026-12-18-stage-3-auth-experiments-design.md`

## Global Constraints

- 包根 `com.zzyl.backend2`；错误响应 `{code, message, details?}`
- 密钥不得写入仓库：v1 用环境变量 `AUTH_SECRET`，v3 用 `AUTH_TOKEN_SECRET`，≥32 字节，启动时 fail-fast；测试用测试属性注入
- 日志不得记录明文密码、Cookie 值或 Token
- 每个版本测试必须全绿后才能 commit + tag；不 push 远程
- 测试依赖 `docker compose up -d` 启动的 MySQL（localhost:3308，库 backend2）

---

### Task 0: 设计文档与计划

- [x] 写 `docs/superpowers/specs/2026-12-18-stage-3-auth-experiments-design.md`
- [x] 写 `docs/superpowers/plans/2026-12-18-stage-3-auth-experiments.md`
- [ ] Commit: `docs: add stage 3 design spec and implementation plan`

---

### Task 1: v1 签名 Cookie

**Files:**
- Modify: `pom.xml`（+ `com.nimbusds:nimbus-jose-jwt:10.11.1`）
- Modify: `src/main/resources/application.yml`（`app.auth.secret: ${AUTH_SECRET}`、`ttl: 30m`、`cookie-name: AUTH_COOKIE`、`cookie-secure: false`）
- Modify: `common/ErrorCode.java`（+ `CSRF_REJECTED(403)`）
- Delete: `auth/SessionAuthService.java`、`auth/SessionProperties.java`、`auth/SessionCookies.java`
- Create: `auth/AuthProperties.java`、`auth/SignedCookieAuthService.java`、`auth/AuthCookies.java`、`auth/CsrfProtectionInterceptor.java`
- Modify: `auth/CurrentUserArgumentResolver.java`、`auth/WebMvcConfig.java`、`auth/controller/AuthController.java`
- Test: delete `auth/SessionAuthServiceTest.java`；create `auth/SignedCookieAuthServiceTest.java`、`auth/CsrfProtectionTest.java`；修改 `support/ApiTestSupport.java`（`@TestPropertySource` 注入 `app.auth.secret`，cookie 名动态解析）、`auth/controller/AuthControllerTest.java`、`todo/controller/TodoControllerTest.java`、`Backend2ApplicationTests.java`、`user/repository/UserRepositoryConstraintTest.java`、`PersistenceRestartTest.java`（启动参数带 `--app.auth.secret=...`）

**关键实现:**
- `SignedCookieAuthService.issue`: HS256 `SignedJWT` claims `sub`(userId)、`iat`、`exp`、`jti`（UUID）
- `SignedCookieAuthService.authenticate`: 校验 `alg==HS256`、验签、`exp` 未过期、`sub` 解析 Long、用户存在且 ACTIVE；异常/失败返回 empty
- 密钥：`secret.getBytes(UTF_8)` < 32 字节抛 `IllegalStateException`；`MACSigner`/`MACVerifier`
- `CsrfProtectionInterceptor`: 非 GET/HEAD/OPTIONS/TRACE 时校验 `Origin`（缺失回退 `Referer`）与请求同源（scheme+host+端口规范化）；不匹配或 `null` 抛 `BusinessException(CSRF_REJECTED)`；无来源头放行
- `AuthController.login`: issue → Set-Cookie（`AuthCookies.create`）；`logout`: 清 Cookie（幂等 204），无服务端撤销

- [ ] 实现主代码 + 更新测试使其适配 v1（退出测试体现无状态限制：旧 Cookie 在过期前仍有效；Todo 退出测试调整）
- [ ] `mvn -ntp test` 全绿
- [ ] Commit: `feat(auth): add signed-cookie authentication experiment (v1)` + tag `auth-v1-signed-cookie`

---

### Task 2: v2 Cookie + Session

**Files:**
- Modify: `pom.xml`（移除 nimbus 依赖）
- Modify: `src/main/resources/application.yml`（`app.session.ttl: 30m`、`cookie-name: SESSION_ID`、`cookie-secure: false`；移除 `app.auth`）
- Delete: `auth/SignedCookieAuthService.java`、`auth/AuthProperties.java`
- Create: `auth/SessionAuthService.java`（含 `renewSession`）、`auth/SessionProperties.java`
- Keep: `auth/AuthCookies.java`、`auth/CsrfProtectionInterceptor.java`（ErrorCode 保留 `CSRF_REJECTED`）
- Modify: `auth/CurrentUserArgumentResolver.java`、`auth/WebMvcConfig.java`、`auth/controller/AuthController.java`
- Test: delete `auth/SignedCookieAuthServiceTest.java`、`auth/CsrfProtectionTest.java`? 保留 `CsrfProtectionTest`；create `auth/SessionAuthServiceTest.java`；修改 `support/ApiTestSupport.java`（移除 test property）、`AuthControllerTest.java`（恢复退出失效、新增固定/轮换测试）、`TodoControllerTest.java`（恢复退出后 401）、`Backend2ApplicationTests.java`、`UserRepositoryConstraintTest.java`、`PersistenceRestartTest.java`（移除 secret 参数）

**关键实现:**
- `createSession`: 先 `removeIf` 清理过期会话；32 字节 SecureRandom Base64URL；存入 `ConcurrentHashMap<String, Session(userId, expiresAt)>`
- `renewSession(previousSessionId, userId)`: 若 previous 非空先 remove，再 createSession
- `authenticate`: 存在、未过期（过期移除）、用户存在且 ACTIVE
- `AuthController.login`: 提取现有 Cookie → `renewSession` → Set-Cookie；`logout`: destroy + 过期 Cookie

- [ ] 实现 + 测试（含：携带预置 Session ID 登录被替换且旧 ID 失效；已有会话再次登录轮换并作废旧 ID）
- [ ] `mvn -ntp test` 全绿
- [ ] Commit: `feat(auth): add cookie + session authentication experiment (v2)` + tag `auth-v2-session`

---

### Task 3: v3 Token（JWT）

**Files:**
- Modify: `pom.xml`（重新加入 `nimbus-jose-jwt:10.11.1`）
- Modify: `src/main/resources/application.yml`（`app.auth.token.secret: ${AUTH_TOKEN_SECRET}`、`issuer: backend2`、`ttl: 30m`）
- Modify: `common/ErrorCode.java`（移除 `CSRF_REJECTED`）
- Delete: `auth/SessionAuthService.java`、`auth/SessionProperties.java`、`auth/AuthCookies.java`、`auth/CsrfProtectionInterceptor.java`
- Create: `auth/TokenProperties.java`、`auth/TokenAuthService.java`、`auth/BearerTokens.java`、`auth/LoginResponse.java`
- Modify: `auth/CurrentUserArgumentResolver.java`、`auth/WebMvcConfig.java`、`auth/controller/AuthController.java`
- Test: delete `auth/SessionAuthServiceTest.java`、`auth/CsrfProtectionTest.java`；create `auth/TokenAuthServiceTest.java`；修改 `support/ApiTestSupport.java`（token secret 属性；`login` 返回 accessToken）、`AuthControllerTest.java`、`UserControllerTest.java`、`TodoControllerTest.java`（Bearer Header）、`Backend2ApplicationTests.java`、`UserRepositoryConstraintTest.java`、`PersistenceRestartTest.java`

**关键实现:**
- `TokenAuthService.issue`: HS256 JWT，claims `sub`、`iss`、`iat`、`exp`、`jti`；返回 `IssuedToken(value, expiresAt)`
- `authenticate`: `SignedJWT.parse` → `alg==HS256` → 验签 → `iss` 匹配 → `exp` 未过期 → `sub`/`jti` 非空 → `jti` 不在 `revokedTokens` → 用户存在且 ACTIVE
- `revoke`: 验签通过才提取 `jti` 加入 `ConcurrentHashMap<String, Instant>` 至 `exp`，并清理过期条目；非法 Token 忽略
- `BearerTokens.extract`: `Authorization` 以 `Bearer `（忽略大小写）开头，取 trim 后非空部分
- `AuthController.login` → `{accessToken, tokenType:"Bearer", expiresIn: ttl 秒, user}` 无 Set-Cookie；`logout` → 有 Token 则 revoke，幂等 204

- [ ] 实现 + 测试（篡改/过期/缺声明/错 issuer/非 HS256/撤销/禁用用户/退出失效/无 Cookie）
- [ ] `mvn -ntp test` 全绿
- [ ] Commit: `feat(auth): add JWT token authentication experiment (v3)` + tag `auth-v3-token`

---

### Task 4: 文档与最终收尾

**Files:**
- Modify: `docs/api.md`（Token 认证、登录响应、Authorization Header、错误码、curl）
- Modify: `README.md`（进度、技术选型、环境变量 `AUTH_TOKEN_SECRET`、三方案对比与最终选择理由、测试清单、Git tag、已知问题）

- [ ] 更新文档
- [ ] `mvn -ntp test` 最终全量通过
- [ ] Commit: `docs: update API documentation and README for stage 3`
- [ ] Tag: `stage-3-auth-final`
