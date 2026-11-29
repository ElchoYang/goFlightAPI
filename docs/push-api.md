# goFlight Push API 设计与使用（Spring Boot 4.1.3）

## 1. 先回答：记账该记 deviceToken 还是 pushToken？

**记 pushToken（`ExponentPushToken[...]`），同时用一个 deviceId 做归属与幂等。**

原因是两者语义不同：

| 概念 | 谁产生 | 生命周期 | 在系统里的角色 |
| --- | --- | --- | --- |
| APNs deviceToken / FCM registration token | Apple / Google | 重装、清数据、系统升级都可能轮换 | 底层通道凭证，只有"直连 APNs/FCM"时才用得上 |
| **Expo Push Token** | Expo SDK 用原生 token 换出来 | 同样会轮换，但格式统一、跨平台一致 | **发送地址**，Expo Push API 的 `to` 字段 |
| deviceId（安装实例 ID） | 客户端自己生成并持久化 | 相对稳定，重装才变 | 认人 / 去重 / 幂等更新 |

所以真正的表结构是：`device_id` 做唯一键（认人），`push_token` 做发送地址（发信），`native_token` 留空占位（将来绕开 Expo 时才填）。

三个具体理由：

1. **发信只需要 pushToken**。你现在的链路是 Expo Push API，`to` 只认 `ExponentPushToken`，存 deviceToken 反而没法直接用。
2. **只用 token 当主键会写出脏数据**。token 一刷新，同一台机器就变成两行，然后一条推送发两遍。
3. **只用 deviceId 也不行**。deviceId 是客户端自报的，服务端没有 token 就无法真正投递。

实际落库时又补了一条规则：**push_token 相同、device_id 不同（重装）时复用同一行**，只把 device_id 改掉。否则同一条推送会被发两遍（实测验证：连续上报 `old-install-01` / `new-install-02`，库里仍是 1 行）。

## 2. 鉴权（本轮已接上）

除换 token 接口外，所有 `/api/**` 都要求 `Authorization: Bearer <jwt>`，否则返回：

```json
{"status":401,"error":"UNAUTHORIZED","message":"缺少或无效的 Bearer token，先 POST /api/auth/token 换取"}
```

换 token（唯一公开的接口，用 API Key 换）：

```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"apiKey":"dev-goflight-key"}'
# → {"token":"eyJhbGciOiJIUzM4NCJ9...","tokenType":"Bearer","expiresIn":86400}
```

- API Key 在 `application.properties` 的 `app.auth.api-key`（默认 `dev-goflight-key`），与 RN 端 `src/config/api.ts` 的 `API_KEY` 对应，两边必须一致。
- JWT 用 pom 里已有的 JJWT 0.12（`app.jwt.secret` 签名、`app.jwt.expiration-ms` 有效期，默认 24h），无状态、不落库。
- 代码分工：`JwtService`（签发/验签，纯 Java 可单测）、`JwtAuthenticationFilter`（解析 Bearer 写入 SecurityContext）、`SecurityConfig`（白名单 + 无状态 + JSON 401）。
- 白名单：`/api/auth/token`、`/swagger-ui/**`、`/v3/api-docs/**`、`/h2-console/**`，其余全部要 token。
- `GET /api/auth/me` 回显 token 身份，排障用。
- Swagger UI 右上角 **Authorize** 填上一步返回的 token，即可调试其它接口。

注意：这是"客户端凭证"级别的鉴权，token 的 subject 固定为 `goflight-client`。真实项目应换成登录后按用户签发，JWT 里带 userId，才能做"只给自己设备发推送"。

## 3. 接口

| 方法 | 路径 | 鉴权 | 用途 |
| --- | --- | --- | --- |
| POST | `/api/auth/token` | 否 | 用 API Key 换 JWT |
| GET | `/api/auth/me` | 是 | 查看 token 身份 |
| POST | `/api/devices` | 是 | 上报/更新设备（幂等：deviceId 或 pushToken 命中即更新） |
| GET | `/api/devices` | 是 | 列出设备（调试） |
| DELETE | `/api/devices/{deviceId}` | 是 | 逻辑停用 |
| POST | `/api/push/test` | 是 | 给指定 deviceId 或全部启用设备发测试推送 |
| POST | `/api/push/send` | 是 | 按 token 数组直接发（调试） |
| POST | `/api/push/receipts` | 是 | 查送达回执 |

请求示例：

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" -d '{"apiKey":"dev-goflight-key"}' \
  | python3 -c "import json,sys;print(json.load(sys.stdin)['token'])")

# 上报
curl -X POST http://localhost:8080/api/devices \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{
  "deviceId":"pixel-emulator-01",
  "pushToken":"ExponentPushToken[SPVa2CK8qu_tMxeyEBH1e5]",
  "platform":"ANDROID",
  "appVersion":"1.0"
}'

# 发测试推送（deviceId 留空 = 群发给所有 enabled 设备）
curl -X POST http://localhost:8080/api/push/test \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{
  "title":"来自 goFlightAPI",
  "body":"服务端链路通了",
  "deviceId":"pixel-emulator-01",
  "data":{"screen":"MyTripsTab"}
}'

# 查回执（用上一步 tickets[0].id）
curl -X POST http://localhost:8080/api/push/receipts \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"ids":["01a2xxxx"]}'
```

## 4. 表结构（自动建表，`device_token`）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT PK | 自增 |
| device_id | VARCHAR(64) UNIQUE | 安装实例 ID，客户端生成 |
| push_token | VARCHAR(255) | `ExponentPushToken[...]`，建索引 |
| native_token | VARCHAR(255) NULL | FCM/APNs 原生 token，可选 |
| platform | VARCHAR(16) | ANDROID / IOS |
| enabled | BOOLEAN | 收到 `DeviceNotRegistered` 时置 false |
| app_version | VARCHAR(32) NULL | 便于灰度/排查 |
| created_at / updated_at | TIMESTAMP | 自动维护 |

## 5. 启动方式

```bash
# 本地（H2 内存库，无需 MySQL，重启数据清空）
mvn spring-boot:run

# 连 MySQL（先把 application-mysql.properties 里的密码改掉）
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

- Swagger UI：<http://localhost:8080/swagger-ui/index.html>
- OpenAPI JSON：<http://localhost:8080/v3/api-docs>
- H2 控制台（仅 dev）：<http://localhost:8080/h2-console>，JDBC URL `jdbc:h2:mem:goflight`

## 6. 端到端流程（客户端已按此改造）

```
App 启动
  └─ registerForPushNotificationsAsync() → ExponentPushToken
       └─ POST /api/devices { deviceId, pushToken, platform, appVersion }   ← 只登记地址
业务事件（订票成功等）
  └─ 后端 POST /api/push/test / 业务内部调 ExpoPushService
       └─ Expo Push API → FCM/APNs → 设备
            └─ App 展示横幅 / 点击跳转（useNotifications 的 responseListener）
```

客户端**不再**直接调 Expo：`ProfileScreen` 上的 "Send Push Notification" 现在走 `POST /api/push/test`，并且整个按钮只在 `__DEV__` 下渲染。

## 7. RN 端接入清单（本轮改动，可复用）

- [x] `src/config/api.ts`：`API_BASE_URL` 按平台分流（Android 模拟器 `http://10.0.2.2:8080`，iOS 模拟器 `http://localhost:8080`，真机改局域网 IP）；`API_KEY` 与后端 `app.auth.api-key` 一致
- [x] `src/services/apiClient.ts`：`getApiToken()` 用 API Key 换 JWT 并缓存到 AsyncStorage（提前 60 秒视为过期）；`apiFetch()` 自动带 Bearer，遇 401 清缓存重换一次
- [x] `src/services/deviceService.ts`：`getDeviceId()` 首次生成并持久化（`goflight.deviceId`）；`registerDevice(pushToken)` 调 `POST /api/devices`
- [x] `src/services/notificationService.ts`：拿到 token 后立刻 `syncDeviceToken()`（失败只 warn，不阻断启动）；`PushNotification()` 改为调后端 `/api/push/test`
- [x] `src/screens/ProfileScreen.tsx`：顶部显示 API / DeviceId / PushToken 便于排障；新增 "Sync Token to API"；两个发送类按钮包在 `__DEV__` 里
- [ ] 真机联调时把 `API_BASE_URL` 换成 Mac 的局域网 IP，并确认 Android 明文 HTTP 允许（debug 包默认允许，release 包必须走 HTTPS）

排障口诀：App 里看到 DeviceId 且 `[api] 设备已上报`，就说明"客户端 → 后端"这段通了；剩下收不到就是 FCM/系统通知层的问题（见 `goflight/notification-test-checklist.md`）。

## 8. 上线前还要补的

- [x] **鉴权**：已接 JWT（API Key 换 token），但还不是"按用户签发"
- [ ] **Expo access token**：Expo 控制台开启 Enhanced Security，配到 `app.expo.push.access-token`
- [ ] **回执巡检**：定时任务批量查 receipts，`DeviceNotRegistered` 自动 `enabled=false`
- [ ] **限流与审计**：按用户/设备维度限制发送频率，记录谁在何时发了什么（合规要求）
- [ ] **API Key 进环境变量**：`app.auth.api-key` 和 `app.jwt.secret` 都不能留在仓库里

## 9. 本机构建 / 运行（无 mvn 时照这个抄）

本机（macOS，JDK 17 Zulu）**没有装 mvn**，且直连 Maven Central 拉 surefire 插件会 `Remote host terminated the handshake`，所以用独立 Maven + 阿里云镜像：

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)

# 一次性准备（已存在就跳过）
curl -LO https://dlcdn.apache.org/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.tar.gz
tar -xzf apache-maven-3.9.9-bin.tar.gz -C /tmp
# /tmp/mvn-settings.xml 里给 central 配 https://maven.aliyun.com/repository/central

# 编译 + 跑测试
/tmp/apache-maven-3.9.9/bin/mvn -B -s /tmp/mvn-settings.xml package

# 起服务（默认 dev / H2）
nohup $JAVA_HOME/bin/java -jar target/goFlightWebAPI-1.0-SNAPSHOT.jar > /tmp/goflightapi-run.log 2>&1 &

# 覆盖 jar 后必须重启：端口被旧进程占着会抛 NoClassDefFoundError
lsof -ti :8080 | xargs -r kill -9
```

坑：`brew install maven` 会连坐拉 openjdk 依赖链（harfbuzz/glib/pcre2…），很慢，不值得等。

## 10. 验收记录（2026-11-28 实测）

| 步骤 | 命令 | 结果 |
| --- | --- | --- |
| 单测 | `mvn package` | `Tests run: 4, Failures: 0`（3 个 JwtServiceTest + contextLoads）/ BUILD SUCCESS |
| 未带 token 访问 | `GET /api/devices` | 401 + JSON 提示 |
| 错误 apiKey | `POST /api/auth/token` | 401 `INVALID_API_KEY` |
| 换 token | `POST /api/auth/token` | 返回 JWT，`expiresIn=86400` |
| token 身份 | `GET /api/auth/me` | `goflight-client` / `[ROLE_CLIENT]` |
| 上报设备 | `POST /api/devices` | 201；同 token 换 deviceId 再上报仍是同一行（1 行） |
| 发推送 | `POST /api/push/test` | `{"targets":1,"tickets":[{"status":"ok"}]}` |
| 安卓收到 | 模拟器通知栏 | 「来自 goFlightAPI / 服务端链路验证」走 `default` 渠道 |
| 查回执 | `POST /api/push/receipts` | `{"data":{"…":{"status":"ok"}}}` |
| 端上自测 | Profile 点 Send Push Notification | 日志 `[push] 服务端发送结果: {"targets":1,…}` |
| 端上自动上报 | 冷启 App | 日志 `[api] 设备已上报: android-mx0kcaqv-c4s4ke`，服务端列表 1 行 |

四个必踩的坑（已改掉）：

1. **Spring Boot 4 默认 Jackson 3**（`tools.jackson`），用 `com.fasterxml.jackson.databind.JsonNode` 会 500：`Type definition error: [simple type, class com.fasterxml.jackson.databind.JsonNode]`。解法：内部数据一律用 `Map<String,Object>`，手工解析 Expo 的 `data`（数组或对象两种形态）。
2. **覆盖 jar 但旧 JVM 还在跑**：报 `NoClassDefFoundError: org/hibernate/event/spi/ClearEvent`、`tools/jackson/core/util/InternalJacksonUtil`，看着像代码错，其实是旧进程懒加载不到新 jar 里的类。先 `lsof -ti :8080 | xargs -r kill -9` 再起。
3. **加 Spring Security 后忘了放行 Swagger/OpenAPI**：`/swagger-ui/index.html` 会 401 空页，必须在 `requestMatchers(...).permitAll()` 里加上 `/swagger-ui/**` 和 `/v3/api-docs/**`（H2 控制台还要开 `frameOptions.sameOrigin()`）。
4. Expo 的票据 `status=ok` 只代表"已受理"，真正确认送达要看 receipts；FCM 到安卓模拟器常有 **1–5 分钟延迟**，别以为是失败。

## 11. 代码结构（按层分包）

最初是按功能分包（`device/` 一个包里塞 controller+service+repository+entity+dto），demo 阶段看不出问题，但类一多就不容易找到"这层有哪些类"。已改为按层分包：

```
com.goFlight.api
├── GoFlightApiApplication.java      启动类（@ConfigurationPropertiesScan）
├── controller/                     只做 HTTP 入参出参，不写业务
│   ├── AuthController.java         /api/auth/token、/api/auth/me
│   ├── DeviceController.java       /api/devices
│   └── PushController.java         /api/push/test|send|receipts
├── service/                         业务与事务边界
│   ├── DeviceService.java          设备 upsert / 停用
│   └── ExpoPushService.java        调 Expo Push API + 解析票据/回执
├── repository/                      Spring Data JPA 接口
│   └── DeviceTokenRepository.java
├── entity/                          数据库映射与枚举
│   ├── DeviceToken.java
│   └── Platform.java
├── dto/                             请求/响应对象（record）
│   ├── auth/    TokenRequest, TokenResponse
│   ├── device/  DeviceRegisterRequest, DeviceResponse
│   └── push/    ExpoMessage, PushTicket, PushTestRequest, PushSendRequest, ReceiptRequest, PushResponse
├── config/                          @Configuration / @ConfigurationProperties
│   ├── ExpoPushConfig, ExpoPushProperties, JwtProperties
│   ├── OpenApiConfig（含 bearerAuth）、SecurityConfig、WebConfig
├── security/                        鉴权基础设施
│   ├── JwtService.java              签发/验签（无 Spring 依赖，可单测）
│   └── JwtAuthenticationFilter.java 解析 Bearer
└── common/
    └── GlobalExceptionHandler.java  统一错误体
```

分层规则（写新代码照这个放）：

1. Controller 里不出现 `Repository`、不写事务，只做参数校验和组装响应
2. Service 承担事务（`@Transactional`）和业务判断，返回 entity 或 DTO
3. Repository 只声明查询方法，复杂查询用 `@Query` 或 Specification
4. DTO 一律 record，且放在 `dto/<业务域>/` 下，不直接暴露 entity 给前端
5. 配置类放 `config/`，与安全基建相关的"会跑的类"（filter/service）放 `security/`

这次调整只动了 `package` 声明和 import，URL、表结构、配置项都没变；改名后 `mvn package` 通过（4 个测试全绿），7 个接口在 `/v3/api-docs` 里照旧，`/api/push/test` 仍返回 `tickets[0].status=ok`。

移动文件用的是普通 `mv` 而不是 `git mv`：`api/` 目录本身还没被 git 跟踪（init 提交里只有旧的 `com/goFlight/demo`），所以不存在历史丢失问题；等你把这次重构提交后再加文件就自然记为新文件。
