# 积木级 AI 报表与可视化引擎 (`baoqi-report`)

Vue 3 + Element Plus + ECharts 5 + Spring Boot 3.x (Java 21) 企业级报表与大屏引擎。支持 **独立微服务部署** 与 **Spring Boot Starter 一键集成** 两种模式。

---

## 目录结构

```text
report/
├── report-backend/
│   ├── report-core/                 # 报表模型、Excel 公式引擎、渲染引擎
│   ├── report-datasource/           # 30+ 数据源方言、连接池、SQL/API/JSON 执行器
│   ├── report-export/               # Excel / PDF / Word / 图片导出、条码二维码
│   ├── report-ai/                   # AI 生成报表/大屏、ChatBI 自然语言问数
│   ├── report-spring-boot-starter/  # Spring Boot Starter 自动装配与 REST API
│   └── report-demo-app/             # 独立可运行服务（含 H2 + MySQL 驱动与演示数据）
├── report-frontend/                 # Vue 3 + Vite + Element Plus 前端设计器与大屏
└── report-ai-skills/                # 内置 Claude Code 技能包 (SKILL.md)
```

---

## 模式一：独立部署（连自己的 MySQL 直接跑）

### 1. 启动后端服务
默认已配置连接 **MySQL**（启动自动建库与 `rp_*` 表）。工程已内置 Maven Wrapper（`mvnw.cmd` / `mvnw`），无需本机全局安装 Maven。

进入 `report-backend` 目录执行（首次需先 `install` 子模块）：

```powershell
cd report-backend
$env:REPORT_DB_URL="jdbc:mysql://127.0.0.1:3306/baoqi_report?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true"
$env:REPORT_DB_USER="root"
$env:REPORT_DB_PASSWORD="your_password"

.\mvnw.cmd clean install -DskipTests
.\mvnw.cmd spring-boot:run -pl report-demo-app
```

> 默认端口 `8080`。启动后在前端「数据源 & 数据集」页面可继续添加任意外部业务库（MySQL、达梦、人大金仓、PostgreSQL、Oracle 等）。

### 2. 启动前端工作台
```bash
cd report-frontend
pnpm install
pnpm dev          # 开发访问 http://localhost:5173（自动代理 /api -> 8080）
# pnpm build      # 生产构建输出至 dist/，可用 Nginx 托管或放入后端 static/
```

---

## 模式二：POM 集成到现有 Spring Boot 项目

### 1. 安装 Starter 到本地仓库（或私服）
```bash
cd report-backend
mvn clean install -DskipTests
```

### 2. 业务项目引入依赖
```xml
<dependency>
    <groupId>com.baoqi.report</groupId>
    <artifactId>report-engine-spring-boot-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 3. 最小化配置 (`application.yml`)
无需任何注解，引入依赖即自动装配（自动在业务库建 `rp_*` 表，默认挂载 `/api/report/**`）：

```yaml
baoqi:
  report:
    enabled: true
    api-prefix: /api/report       # 接口前缀
    table-prefix: rp_             # 元数据表前缀
    auto-init-schema: true        # 启动自动建表
    ai:
      base-url: https://api.openai.com/v1
      api-key: ${OPENAI_API_KEY:} # 留空则启用内置离线规则引擎
      model: gpt-4o-mini
```

### 4. 对接业务系统权限（可选）
在业务项目中注册一个 `ReportAuthProvider` Bean 即可对接 Sa-Token / Spring Security / 多租户：

```java
@Bean
public ReportAuthProvider reportAuthProvider() {
    return new ReportAuthProvider() {
        @Override
        public String getCurrentUserId() { return StpUtil.getLoginIdAsString(); }

        @Override
        public String getCurrentTenantId() { return TenantContext.getTenantId(); }
    };
}
```

---

## 常用接口速查

| 功能 | 方法 & 路径 |
| :--- | :--- |
| 数据源方言列表 (30+) | `GET /api/report/dialects` |
| 数据源增删改查 & 测试 | `GET/POST /api/report/datasources`, `POST /api/report/datasources/test` |
| 数据集管理 & 预览 | `GET/POST /api/report/datasets`, `POST /api/report/datasets/{id}/preview` |
| 报表模板 & 渲染 | `GET/POST /api/report/templates`, `POST /api/report/templates/{id}/render` |
| 在线填报回写 | `POST /api/report/templates/{id}/fill` |
| 导出 (Excel/PDF/Word/PNG) | `POST /api/report/export/{format}` |
| 可视化大屏管理 | `GET/POST /api/report/dashboards` |
| AI 建表 / ChatBI 问数 | `POST /api/report/ai/generate-report`, `POST /api/report/ai/chatbi` |

---

## 内置 Claude Code 技能包 & 信创说明

- **Claude Code 技能包**：位于 [report-ai-skills/report-engine/SKILL.md](report-ai-skills/report-engine/SKILL.md)，支持在 AI 编码工具中直接调用引擎 API 生成与调试报表。
- **信创兼容**：纯 Java 21 实现，无原生 JNI 依赖，兼容麒麟 V10 / 统信 UOS 及龙芯/鲲鹏架构；内置达梦 DM8、人大金仓、南大通用、OceanBase、TiDB 等国产库方言。
