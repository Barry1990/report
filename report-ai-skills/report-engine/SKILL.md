---
name: baoqi-report-engine
description: 使用积木级 AI 报表引擎 REST API 创建、修改、渲染和导出复杂报表、可视化大屏与 ChatBI 问数。当用户需要在 Claude Code 中自动化生成报表模板、配置数据集或执行 ChatBI 查询时使用此技能。
---

# 报表引擎 AI 技能包 (Claude Code Skill)

## 基础端点
默认 API 前缀为 `http://localhost:8080/api/report`（可通过宿主应用 `baoqi.report.api-prefix` 自定义）。

## 常用操作指令

### 1. 探测可用数据源与数据集
- 获取 30+ 支持的数据库方言：`GET /api/report/dialects`
- 获取已配置数据源：`GET /api/report/datasources`
- 获取已配置数据集：`GET /api/report/datasets`

### 2. 一句话生成并保存报表
```bash
curl -X POST http://localhost:8080/api/report/ai/generate-report \
  -H "Content-Type: application/json" \
  -d '{"prompt":"生成2026年各区域销售汇总报表","datasetId":"dset-sales","fields":["region","category","product_name","qty","amount"]}'
```
将返回的 `ReportTemplate` JSON 提交至 `POST /api/report/templates` 即可持久化。

### 3. 对话式修改已有报表
`POST /api/report/ai/modify-report` 传入 `{"prompt": "添加红色预警并冻结前两行", "template": <ReportTemplate>}`。

### 4. ChatBI 自然语言问数
```bash
curl -X POST http://localhost:8080/api/report/ai/chatbi \
  -H "Content-Type: application/json" \
  -d '{"question":"按大区统计销售额和销量","datasourceId":"LOCAL"}'
```
返回可复核只读 SQL、推荐 ECharts 图表类型及查询结果集。
