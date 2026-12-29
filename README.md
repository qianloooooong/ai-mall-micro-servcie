# AI Mall 微服务电商系统

AI Mall 是一个基于 Spring Boot 3 与 Spring Cloud Alibaba 的微服务电商学习项目：以 Spring Authorization Server 作为统一认证中心（OAuth2 授权码 + PKCE），Spring Cloud Gateway 作为统一入口（JWT 验签并向下游注入用户身份头），业务按领域拆分为 user / item / trade / cart / pay 等服务，并附带一个 Vue 3 登录演练 SPA。

> 登录认证全流程（接口清单、时序图、业务码、排错与配置对照）见 [`docs/api/login-api.md`](docs/api/login-api.md)。

## 技术栈

**后端**

| 类别 | 技术 / 版本 |
|---|---|
| 语言与构建 | Java 17、Maven 多模块 |
| 基础框架 | Spring Boot 3.5.16、Spring Cloud 2025.0.1、Spring Cloud Alibaba 2025.0.0.0 |
| 注册 / 配置中心 | Nacos 2.1.0 |
| 网关 | Spring Cloud Gateway（WebFlux） |
| 认证授权 | Spring Security、Spring Authorization Server（授权码 + PKCE / 刷新令牌轮换）、OAuth2 Resource Server、Nimbus JOSE+JWT 10.0.2 |
| 持久层 | MyBatis-Plus 3.5.16、MySQL 8（mysql-connector-j 8.0.33） |
| 缓存 | Redis、Redisson 3.52.0、Spring Data Redis、Spring Session Data Redis |
| 消息队列 | RabbitMQ（spring-boot-starter-amqp） |
| 搜索 | Elasticsearch 7.12.1（Spring Data Elasticsearch，IK 分词器） |
| 服务调用 | OpenFeign + OkHttp + Spring Cloud LoadBalancer |
| 工具 | Hutool 5.8.38、Lombok |

**前端**

| 类别 | 技术 / 版本 |
|---|---|
| 框架 | Vue 3.5 + vue-router 4.5 |
| 构建 | Vite 6 |

**中间件**

| 中间件 | 版本 | 用途 |
|---|---|---|
| MySQL | 8.x | 分库存储各业务数据 |
| Redis | - | 验证码、缓存、分布式锁、会话、布隆过滤器 |
| Nacos | v2.1.0-slim | 服务注册发现 + 配置中心 |
| RabbitMQ | 3.8-management | 异步消息 |
| Elasticsearch | 7.12.1 | 商品搜索 |
| Kibana | 7.12.1 | ES 可视化（可选） |
| Seata | 1.5.2 | 分布式事务（容器已部署，代码暂未接入，预留） |

## 项目结构

~~~text
ai-mall
├── aimall-common        # 公共库：统一返回 / 异常 / 状态码、缓存工具、ID 生成、MQ 工具、Lua 脚本、公共配置
├── aimall-api           # 服务间接口：Feign Client 与 DTO
├── gateway-server       # 网关服务（18080）
├── oauth-server         # 认证授权服务（18090）
├── user-server          # 用户服务（18081）
├── item-server          # 商品服务（18082）
├── trade-server         # 交易服务（18083，骨架）
├── cart-server          # 购物车服务（18084，骨架）
├── pay-server           # 支付服务（18085，骨架）
├── test-login-vue       # Vue 3 登录演练前端（5173）
└── docs                 # 接口文档、SQL、ES 索引定义、区域 CSV、设计记录
~~~

## 模块说明

| 模块 | 端口 | 职责 | 现状 |
|---|---|---|---|
| aimall-common | - | `Result` / `PageResult` 统一返回、业务状态码、全局异常、`CacheUtils`（互斥重建 / 逻辑过期异步重建 / 空值哨兵）、`RedisIdWorker`、`RabbitMQUtils`、Jackson / MyBatis / MVC / RabbitMQ / 布隆过滤器配置、Lua 脚本 | 公共库 |
| aimall-api | - | OpenFeign 客户端（`UserClient` 及 fallback）与跨服务 DTO | 公共库 |
| gateway-server | 18080 | WebFlux 网关：路由 `/auth/**`、`/oauth2/**`、`/login` → oauth-server，`/users/**` → user-server；JWT 验签与 issuer 校验；剥离伪造头后注入 `X-User-Id` / `X-User-Roles` | 可用 |
| oauth-server | 18090 | 授权服务器：授权码 + PKCE、表单登录（5 种 loginType：`up` / `mp` / `ep` / `mc` / `ec`）、密码与验证码双 Provider、JWT 签发（`sub` = 用户主键，自定义 `roles`）、JWKS / OIDC、Redis 会话 | 可用 |
| user-server | 18081 | 注册、登录查询、发码 / 验码（Lua 限流 + 一次性消费）、绑定 / 换绑手机邮箱、重置密码与昵称、收货地址、余额初始化；AES-GCM 加密 + HMAC 盲索引；布隆过滤器（启动预热 + 定时任务）；缓存 | 可用 |
| item-server | 18082 | 商品创建；基于 ES `item_search_v1` 的商品搜索（关键词 / 分类 / 品牌 / 标签 / 分页）；分类、品牌、标签管理（`ADMIN`）；SKU / 评论 / 秒杀等为预留骨架 | 部分可用 |
| trade-server | 18083 | 订单（`order` / `order_item` / `order_status`）实体与 Service 骨架 | 骨架，无 Controller |
| cart-server | 18084 | 购物车（`cart`）实体与 Service 骨架 | 骨架，无 Controller |
| pay-server | 18085 | 支付 / 退款账单实体与 Service 骨架 | 骨架，无 Controller |
| test-login-vue | 5173 | Vue 3 + Vite SPA：发起授权、渲染登录（密码 / 验证码）、回调换令牌、刷新令牌、调用业务接口 | 可用 |

## 架构与调用关系

~~~mermaid
graph LR
    SPA["test-login-vue :5173"] -->|"/oauth2 /auth"| OAUTH["oauth-server :18090"]
    SPA -->|"/users 经 Vite 代理"| GW["gateway-server :18080"]
    GW -->|"路由 /oauth2 /login 与 JWKS"| OAUTH
    GW -->|"lb://user-server"| USER["user-server :18081"]
    OAUTH -->|"OpenFeign"| USER
    OAUTH --> REDIS["Redis"]
    USER --> MYSQL["MySQL"]
    USER --> REDIS
    USER --> MQ["RabbitMQ"]
    ITEM["item-server :18082"] --> MYSQL
    ITEM --> REDIS
    ITEM --> MQ
    ITEM --> ES["Elasticsearch item_search_v1"]
    NACOS["Nacos :8848"]
    GW -.-> NACOS
    OAUTH -.-> NACOS
    USER -.-> NACOS
    ITEM -.-> NACOS
~~~

登录时序（密码登录 / 验证码登录）见 [`docs/api/login-api.md`](docs/api/login-api.md)。

## 环境要求

| 项 | 要求 |
|---|---|
| JDK | 17 |
| Maven | 3.9+ |
| Node.js | 18+（npm） |
| Docker | 用于运行中间件 |
| 中间件 | MySQL 8、Redis、Nacos 2.x、RabbitMQ 3.8、Elasticsearch 7.12.1（含 IK 分词器）、Kibana 7.12.1（可选）；Seata 1.5.2（预留） |

## 中间件部署（Docker）

### 当前环境容器清单

| 容器名 | 镜像 | 端口映射 |
|---|---|---|
| mysql | `mysql` | `3306 -> 3306` |
| nacos | `nacos/nacos-server:v2.1.0-slim` | `8848 -> 8848`、`9848-9849 -> 9848-9849` |
| seata | `seataio/seata-server:1.5.2` | `7099 -> 7099`、`8099 -> 8099`（`7091` / `8091` 未映射） |
| mq | `rabbitmq:3.8-management` | `5672 -> 5672`、`15672 -> 15672` |
| es | `elasticsearch:7.12.1` | `9200 -> 9200`、`9300 -> 9300` |
| kibana | `kibana:7.12.1` | `5601 -> 5601` |

### 参考部署命令

> 以下命令以 bash 展示，密码等环境变量为占位符，请按实际替换。Windows PowerShell 请去掉续行符 `\` 后单行执行，或使用 Git Bash / WSL。

~~~bash
# Kibana 与 Elasticsearch 需要同一网络才能按容器名互访
docker network create ai-mall

# MySQL
docker run -d --name mysql --network ai-mall -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=<YOUR_MYSQL_ROOT_PASSWORD> \
  -v ai-mall-mysql-data:/var/lib/mysql \
  mysql

# Nacos 2.1.0（单机模式）
docker run -d --name nacos --network ai-mall \
  -p 8848:8848 -p 9848:9848 -p 9849:9849 \
  -e MODE=standalone \
  nacos/nacos-server:v2.1.0-slim

# Seata Server 1.5.2（预留；当前业务代码尚未引入 Seata 依赖，端口需与容器内 Seata 配置一致）
docker run -d --name seata --network ai-mall -p 7099:7099 -p 8099:8099 \
  seataio/seata-server:1.5.2

# RabbitMQ（管理台 http://localhost:15672，默认账号 guest/guest）
docker run -d --name mq --network ai-mall -p 5672:5672 -p 15672:15672 \
  rabbitmq:3.8-management

# Elasticsearch 7.12.1（单节点）
docker run -d --name es --network ai-mall -p 9200:9200 -p 9300:9300 \
  -e discovery.type=single-node \
  -e "ES_JAVA_OPTS=-Xms512m -Xmx512m" \
  elasticsearch:7.12.1

# Kibana 7.12.1（http://localhost:5601）
docker run -d --name kibana --network ai-mall -p 5601:5601 \
  -e ELASTICSEARCH_HOSTS=http://es:9200 \
  kibana:7.12.1
~~~

说明：

- **Redis** 不在上述容器清单中，需要另行部署（默认端口 6379），并在 Nacos `shared-redis.yaml` 中配置连接信息。
- **Nacos 2.x** 除 8848 外还需暴露 gRPC 端口 9848 / 9849 客户端才能连接；需要持久化或外置 MySQL 存储时请自行补充数据卷或数据库相关参数。
- **Elasticsearch 7.12.1** 需安装同版本 IK 分词器（支持 `ik_max_word` / `ik_smart`），否则创建 `item_search_v1` 索引会失败。
- **Seata** 仅保留部署位置与端口，正式接入时需自行完成注册中心 / 事务分组配置。

## 数据库初始化

### 1. 创建数据库

~~~sql
CREATE DATABASE ai_mall_user  DEFAULT CHARACTER SET utf8mb4;
CREATE DATABASE ai_mall_item  DEFAULT CHARACTER SET utf8mb4;
CREATE DATABASE ai_mall_trade DEFAULT CHARACTER SET utf8mb4;
CREATE DATABASE ai_mall_pay   DEFAULT CHARACTER SET utf8mb4;
CREATE DATABASE ai_mall_cart  DEFAULT CHARACTER SET utf8mb4;
~~~

库名与各服务 `application-dev.yaml` 中的 `aimall.db.schema` 对应：

| 服务 | 本地配置文件 | 数据库 |
|---|---|---|
| user-server | `user-server/src/main/resources/application-dev.yaml` | `ai_mall_user` |
| item-server | `item-server/src/main/resources/application-dev.yaml` | `ai_mall_item` |
| trade-server | `trade-server/src/main/resources/application-dev.yaml` | `ai_mall_trade` |
| pay-server | `pay-server/src/main/resources/application-dev.yaml` | `ai_mall_pay` |
| cart-server | `cart-server/src/main/resources/application-dev.yaml` | `ai_mall_cart` |

### 2. 导入建表脚本

~~~bash
mysql -uroot -p --default-character-set=utf8mb4 ai_mall_user  < docs/sql/user.sql
mysql -uroot -p --default-character-set=utf8mb4 ai_mall_item  < docs/sql/item.sql
mysql -uroot -p --default-character-set=utf8mb4 ai_mall_trade < docs/sql/trade.sql
mysql -uroot -p --default-character-set=utf8mb4 ai_mall_pay   < docs/sql/pay.sql
mysql -uroot -p --default-character-set=utf8mb4 ai_mall_cart  < docs/sql/cart.sql
~~~

| 数据库 | 脚本 | 表 |
|---|---|---|
| ai_mall_user | docs/sql/user.sql | user、user_auth_mobile、user_auth_email、user_auth_credential、user_gender、user_status、role、user_role、user_address、user_default_address、region_code、user_balance、user_balance_log、user_balance_change_type、local_message、local_message_status |
| ai_mall_item | docs/sql/item.sql | item、item_status、item_sku、item_detail_page_image、item_category、item_brand、item_comment、item_sku_stock_log、item_sku_stock_change_type、item_tag、tag、item_seckill |
| ai_mall_trade | docs/sql/trade.sql | order、order_status、order_item |
| ai_mall_pay | docs/sql/pay.sql | pay_billing、pay_billing_payment_type、pay_billing_status、refund_billing、refund_billing_refund_type、refund_billing_status |
| ai_mall_cart | docs/sql/cart.sql | cart |

> `docs/sql/dump/` 为历史 dump，仅供参考，初始化请使用上表脚本。

### 3. 初始数据说明

- 建表脚本已包含基础字典数据：性别（`user_gender`）、用户状态（`user_status`）、角色（`role`：`ADMIN` / `CUSTOMER_SERVICE` / `USER`）、余额变更类型（`user_balance_change_type`）、本地消息状态（`local_message_status`）。
- 脚本中 `user_role` 为 `user_id = 1` 预置了 ADMIN / CUSTOMER_SERVICE / USER 三个角色，但 `user` 表没有初始用户。新注册用户默认只有 `USER` 角色；**商品管理等接口需要 `ADMIN` 权限**，需要管理员时请在注册后手动向 `user_role` 写入对应角色（`role_id = 1`）。
- `region_code`（省市区）可导入 `docs/csv/region_code.csv`（列：`id,pid,name`）。

## Elasticsearch 初始化

商品搜索使用索引 `item_search_v1`，其 settings / mapping 定义见 [`docs/es/es.md`](docs/es/es.md)（名称字段使用 `ik_max_word` / `ik_smart` 分词）。

在 Kibana Dev Tools（http://localhost:5601）中执行 `docs/es/es.md` 内的 `PUT item_search_v1` 请求即可创建索引，或使用 curl 将同一 JSON 作为请求体发送到 `http://localhost:9200/item_search_v1`。

> 需先为 Elasticsearch 7.12.1 安装同版本 IK 分词器，详见“中间件部署”说明。

## Nacos 配置（自行补充）

所有服务默认以 namespace `ai-mall` 接入 Nacos，并通过 `spring.config.import: optional:nacos:<dataId>` 导入配置。下表是全部需要创建的 Data ID 及用途，**具体配置内容请按实际环境自行补充**（下方每个文件均为空占位代码块）。

| Data ID | 使用方 | 用途 |
|---|---|---|
| shared-log.yaml | 所有服务 | 公共日志配置 |
| shared-database.yaml | user-server、item-server、trade-server、pay-server、cart-server | 共享数据源配置（配合各服务 `application-dev.yaml` 中的 `aimall.db.*`） |
| shared-mp.yaml | user-server、item-server、trade-server、pay-server、cart-server | MyBatis-Plus 公共配置 |
| shared-redis.yaml | oauth-server、user-server、item-server、trade-server、pay-server、cart-server | Redis / Redisson 公共连接配置 |
| shared-mq.yaml | user-server、item-server、trade-server、pay-server、cart-server | RabbitMQ 公共配置 |
| shared-es.yaml | item-server | Elasticsearch 连接配置 |
| gateway-jwt.yaml | gateway-server | 网关 JWT 验签：`ai.jwt.issuer`、`ai.jwt.jwk-set-uri` |
| oauth-jwt.yaml | oauth-server | 授权服务器 JWT：`ai.jwt.*`（密钥库 location / password / alias、tokenTTL、refreshTokenTTL、issuer） |
| frontend-url.yaml | oauth-server | 前端地址：`aimall.frontend.url`（登录页、登录失败回跳、回调重定向） |
| oauth-redis-session.yaml | oauth-server | Spring Session Redis 会话与 OAuth2 授权数据存储 |
| crypto-key.yaml | user-server | 字段加密 / 盲索引密钥：`crypto.aes.keys`、`crypto.aes.currentVersion`、`crypto.hmac.keys`、`crypto.hmac.currentVersion` |

### shared-log.yaml

~~~yaml
logging:
  level:
    com.ai: debug
  pattern:
    dateformat: HH:mm:ss:SSS
  file:
    path: "logs/${spring.application.name}"
~~~

### shared-database.yaml

~~~yaml
spring:
  datasource:
    url: jdbc:mysql://${aimall.db.host:localhost}:${aimall.db.port:3306}/${aimall.db.schema}?useUnicode=true&characterEncoding=utf-8&zeroDateTimeBehavior=convertToNull&transformedBitIsBoolean=true&allowMultiQueries=true&allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=Asia/Shanghai
    username: ${aimall.db.username}
    password: ${aimall.db.password}
~~~

### shared-mp.yaml

~~~yaml
mybatis-plus:
  type-aliases-package: com.ai.${aimall.name}.pojo.entity
  mapper-locations: "classpath*:/mapper/**/*.xml"
  configuration:
    map-underscore-to-camel-case: true
    cache-enabled: false
  global-config:
    db-config:
      update-strategy: not_null
      id-type: assign_id
~~~

### shared-redis.yaml

~~~yaml
spring:
  data:
    redis:
      host: 192.168.***.***
      port: 6379
      password: ****
      database: ****
~~~

### shared-mq.yaml

~~~yaml
spring:
  rabbitmq:
    host: 192.168.***.***
    port: 5672
    username: aimall
    password: ****
    virtual-host: /aimall
    connection-timeout: 1s
    template:
      mandatory: true
    publisher-confirm-type: correlated
    publisher-returns: true
~~~

### shared-es.yaml

~~~yaml
spring:
  elasticsearch:
    uris: http://192.168.***.***:9200
~~~

### gateway-jwt.yaml

~~~yaml
ai:
  jwt:
    issuer: http://localhost:18090
    jwk-set-uri: http://localhost:18090/oauth2/jwks
~~~

### oauth-jwt.yaml

~~~yaml
ai:
  jwt:
    location: classpath:aimall.jks
    alias: aimall
    password: ****
    tokenTTL: 30m
    refreshTokenTTL: 7d
    issuer: http://localhost:18090
~~~

### frontend-url.yaml

~~~yaml
aimall:
  frontend:
    url: http://localhost:5173
~~~

### oauth-redis-session.yaml

~~~yaml
server:
  servlet:
    session:
      tracking-modes: cookie
      timeout: 12h
      cookie:
        http-only: true
        same-site: lax
        max-age: 12h
~~~

### crypto-key.yaml

~~~yaml
crypto:
  aes:
    keys:
      v1: ${aimall.aes.keys.v1}
    current-version: ${aimall.aes.cv:v1}
  hmac:
    keys:
      v1: ${aimall.hmac.keys.v1}
    current-version: ${aimall.hmac.cv:v1}
~~~

## 启动步骤

1. 启动中间件（MySQL、Redis、Nacos、RabbitMQ、Elasticsearch，按需启动 Kibana）。
2. 完成数据库初始化与 ES 索引创建。
3. 在 Nacos（namespace `ai-mall`）创建并填写上节的全部配置。
4. 按本地环境调整各业务服务 `application-dev.yaml` 中的 `aimall.db.*`；如 Nacos 地址不是 `192.168.100.128:8848`，同步修改各服务 `application.yaml` 的 `spring.cloud.nacos.server-addr`。
5. 编译后端：

~~~bash
mvn clean package -DskipTests
~~~

6. 启动服务（在 IDEA 中运行各模块 `*ServerApplication`，或执行 `java -jar <module>/target/<module>.jar`），建议顺序：

| 顺序 | 服务 | 端口 | 说明 |
|---|---|---|---|
| 1 | user-server | 18081 | oauth-server 认证时通过 OpenFeign 调用 |
| 2 | oauth-server | 18090 | 认证中心，同时提供 JWKS 供网关验签 |
| 3 | item-server | 18082 | 依赖 ES / RabbitMQ / Redis |
| 4 | trade-server / cart-server / pay-server | 18083 / 18084 / 18085 | 目前为骨架，可选启动 |
| 5 | gateway-server | 18080 | 统一入口，需能访问 oauth-server 拉取 JWKS |

7. 启动前端：

~~~bash
cd test-login-vue
npm install
npm run dev
~~~

访问 http://localhost:5173 。前端固定端口 5173（`strictPort`），`redirect_uri` 与 oauth-server 的 `aimall.frontend.url` 需与此端口一致；开发态通过 Vite 代理访问 oauth-server（`/oauth2`、`/auth` → 18090）与网关（`/users`、`/user` → 18080）。

## 本地联调提示

- **Nacos 配置一致性**：`oauth-jwt.yaml` 的 `ai.jwt.issuer` 必须与 `gateway-jwt.yaml` 的 `ai.jwt.issuer` 完全一致，`gateway-jwt.yaml` 的 `ai.jwt.jwk-set-uri` 指向 oauth-server 的 `/oauth2/jwks`；`oauth-jwt.yaml` 的 `location` / `password` / `alias` 需与 `oauth-server/src/main/resources/aimall.jks` 匹配（仓库内为示例密钥库，生产请替换）。
- **验证码**：当前 `UserServiceImpl#generateCode()` 为临时实现，验证码固定为 `000000`，方便本地调试；接入真实短信 / 邮件发送前请恢复为随机验证码并补充防刷手段。
- 发码、注册、登录、业务状态码与排错请以 [`docs/api/login-api.md`](docs/api/login-api.md) 为准。

## 模块进度

- **已完成**：统一认证（OAuth2 授权码 + PKCE、5 种登录方式、验证码登录与新用户自动注册、刷新令牌轮换）、网关鉴权与身份头注入、用户注册 / 绑定换绑 / 重置密码 / 昵称 / 地址 / 余额初始化 / 敏感数据加密与盲索引 / 布隆过滤器、商品创建与 ES 搜索、商品分类 / 品牌 / 标签管理、通用缓存 / 异常 / 返回体系。
- **部分完成**：商品 SKU、评论、秒杀、库存日志等（仅实体 / 服务骨架）。
- **未完成**：trade-server（订单）、cart-server（购物车）、pay-server（支付 / 退款）目前仅有表结构、实体与 Service 骨架，尚无 Controller 接口。

## 文档

| 文档 | 说明 |
|---|---|
| `docs/api/login-api.md` | 登录与认证接口文档：接口清单、loginType、验证码、令牌、JWT 结构、时序图、业务状态码、排错与配置对照 |
| `docs/es/es.md` | Elasticsearch 索引 `item_search_v1` 定义 |
| `docs/sql/*.sql` | 各业务库建表与初始字典脚本 |
| `docs/csv/` | 省市区区域数据（`region_code.csv` 可直接导入 `region_code` 表） |
| `docs/redis-utils-get.md` | `CacheUtils.get` / `getWithLogicalExpire` 流程说明 |
| `docs/request_id.md` | SKU 库存与用户余额的幂等请求 ID 约定 |
| `docs/history/` | 认证流程、网关、OAuth、BFF 等设计记录 |
| `docs/jmeter/getAddress.jmx` | JMeter 压测脚本 |

## 安全与已知限制

- 未配置 CORS：前端开发态通过 Vite 代理绕过跨域，生产环境需由 Nginx 等反向代理完成同样的转发。
- `test-login-vue` 内置演示客户端 `spa-client` 及其 `client_secret` 位于前端代码 `auth.js`，仅用于本地演练；生产应改为公共客户端（仅 PKCE）或 BFF 架构。
- `user-server` 直接信任网关注入的 `X-User-Id` / `X-User-Roles`，部署时须保证只有网关与内网服务能访问其端口。
- 前端 `logout()` 目前只清理本地令牌，尚未实现服务端会话销毁与令牌吊销。
- 验证码以明文存 Redis（10 分钟有效、一次性消费、1 分钟重发限流），当前未接入图形 / 滑块等防刷手段。
- `seata` 容器当前已部署，但业务代码尚未引入 Seata 依赖，属于预留。