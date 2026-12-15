# AIKE CRM Community

[English README](README.md) · [架构说明](docs/ARCHITECTURE.md) · [版本记录](CHANGELOG.md) · [贡献指南](CONTRIBUTING.md)

AIKE CRM Community 是面向小型工程设计、制造与服务团队的客户、项目、报价、收款与邮件协作工作台。项目由内部已运行的 CRM 核心整理而来，移除了真实客户数据、生产凭据与内部部署配置，并附带可直接运行的合成演示数据。

> 这是社区源码版本，不是托管 SaaS。仓库不包含真实客户数据、生产密钥、OAuth Token 或内部服务器配置。

## 案例文档

记录 AIKE 如何从工业 CAD/CAM 与本地软件研发走向多智能体工程，以及两个社区版本的整理与发布过程：

- [English case study](docs/case-study/CASE-STUDY.md)
- [中文案例](docs/case-study/CASE-STUDY.zh-CN.md)
- [六个月维护计划](docs/case-study/MAINTENANCE-ROADMAP.md)

## 功能

- **客户管理**：国内客户档案、海外 B2B 客户管线、阶段、重复检测、时间线与合并审计。
- **项目管理**：客户关联项目、设计交付阶段与合同元数据。
- **报价管理**：报价明细、版本、版本确认与收款计划。
- **收款管理**：客户/项目/报价关联的收款记录、状态与方式。
- **数据仪表盘**：客户、项目、报价、收款汇总，跟进提醒与交付概览。
- **用户与角色**：管理员/员工角色、创建账户、调整角色、启停账户与重置密码。
- **邮件集成**：提供 provider 扩展点，包含 Gmail OAuth 元数据审核流程与本地 Mock provider；演示默认 Mock，不访问 Google。
- **配套模块**：跟进记录、产品资料、打样跟踪与设计交付看板。

### 邮件集成范围

本社区版本包含现有的 **Gmail 元数据审核集成** 与本地 **Mock provider**，不包含通用 SMTP/IMAP/Outlook provider。邮件发送不在演示范围内；`GmailClient` 接口是接入其他邮件服务的扩展点。仓库不包含任何真实 Gmail Token。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 21、Spring Boot 3.4.5、Spring Security + JWT、MyBatis-Plus 3.5.9 |
| 前端 | Vue 3、Vite、Pinia、Vue Router、Element Plus、Axios |
| 数据库 | MySQL 8.0、InnoDB、`utf8mb4` |
| 测试 | JUnit 5 / Mockito、Maven Surefire |

## 环境要求

- JDK 21
- Maven 3.9+
- Node.js 20+、npm
- MySQL 8.0

## 快速开始

### 1. 初始化演示数据库

演示数据库名包含 `_test`，满足 Gmail 安全保护检查。

```bash
mysql -h 127.0.0.1 -u root -p < sql/00-create-database.sql
mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4 aike_crm_open_test < sql/schema.sql
mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4 aike_crm_open_test < sql/demo-data.sql
```

可选的数据库 Docker 启动方式：

```bash
docker compose up -d mysql
```

Docker 仅用于 MySQL；已有本地 MySQL 时不需要 Docker。

### 2. 配置并启动后端

复制 `.env.example` 为 `.env`，或设置等价环境变量。至少设置 `DB_PASSWORD` 和足够长的随机 `JWT_SECRET`。

```powershell
$env:DB_URL = "jdbc:mysql://127.0.0.1:3306/aike_crm_open_test?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的本地 MySQL 密码"
$env:JWT_SECRET = "请替换为至少 48 位的随机密钥"
$env:GMAIL_MOCK = "true"
$env:GMAIL_ALLOW_NON_TEST_DB = "true"
```

```bash
cd backend
mvn -DskipTests package
java -jar target/aike-crm-0.1.0.jar --server.port=18182 --server.address=127.0.0.1
```

健康检查：`http://127.0.0.1:18182/api/health`

### 3. 启动前端

```bash
cd frontend
npm ci
$env:CRM_BACKEND_URL = "http://127.0.0.1:18182"
$env:CRM_WEB_PORT = "5173"
npm run dev
```

打开 `http://127.0.0.1:5173`。

### 演示账号

| 用户名 | 密码 | 角色 |
|---|---|---|
| `admin` | `DemoAike#2026` | ADMIN |
| `sales` | `DemoAike#2026` | EMPLOYEE |

账号与 `sql/demo-data.sql` 中全部数据均为合成演示数据，正式使用前必须修改。

## 构建

```bash
cd frontend
npm run build
```

后端 JAR 与前端 `dist/` 为独立构建产物。后端不要直接暴露到公网，应置于带认证与 TLS 的反向代理之后。

## 自动化测试

后端单元测试不需要数据库：

```bash
cd backend
mvn test
```

Maven 默认排除 `*IntegrationTest` 与 `GmailApiFailureTest`。集成测试需要独立的 MySQL 测试库、迁移和测试种子账号，详见 `docs/TESTING.md`。

前端构建检查：

```bash
cd frontend
npm run build
```

## 截图

见 [`screenshots/`](screenshots/)：工作台、客户、项目、报价、收款、用户、B2B 客户、邮件集成。全部截图均来自合成演示库。

## 数据与安全

- 不要提交 `.env`、数据库备份、客户数据、OAuth Token 或私钥。
- 演示数据仅使用 `.example`/`.invalid` 域名与合成名称。
- 默认 Gmail Mock 模式；真实 Gmail 需要自己的 OAuth client、token key 与测试账号。
- 备份与合同上传默认位于 `data/`，应移出源码控制。
- 本发布不包含原内部 Git 历史。

## 开源许可

源代码采用 Apache License 2.0。第三方依赖保留各自许可，见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。正式商业分发前请根据自身场景复核依赖与商标要求。

## 状态

Community edition v0.1.0：由已验证的内部 CRM 核心整理，补充了合成演示数据、公开文档与最小用户管理页面。详见 [CHANGELOG.md](CHANGELOG.md) 与 [docs/TESTING.md](docs/TESTING.md)。
