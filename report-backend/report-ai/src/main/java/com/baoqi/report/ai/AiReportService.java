package com.baoqi.report.ai;

import com.baoqi.report.core.model.DashboardConfig;
import com.baoqi.report.core.model.DataSourceConfig;
import com.baoqi.report.core.model.ReportTemplate;
import com.baoqi.report.datasource.DatasetExecutor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AI 智能报表生成、对话式修改与 ChatBI 自然语言问数服务。
 * 当未配置外部大模型 API Key 时，自动启用内置本地语义规则引擎保证离线可用。
 */
public class AiReportService {

    private final AiClientProperties properties;
    private final DatasetExecutor datasetExecutor;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public AiReportService(AiClientProperties properties,
                           DatasetExecutor datasetExecutor,
                           ObjectMapper objectMapper) {
        this.properties = properties;
        this.datasetExecutor = datasetExecutor;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
    }

    public record ChatBiResult(
            String question,
            String sql,
            String explanation,
            String recommendedChartType,
            List<String> columns,
            List<Map<String, Object>> rows
    ) {}

    public ReportTemplate generateReport(String prompt, String datasetId, List<String> fields) {
        if (hasRemoteLlm()) {
            try {
                String sysPrompt = "你是企业级报表架构师。请根据用户需求与字段列表，输出合法的 ReportTemplate JSON。"
                        + "字段: " + fields + "，数据集ID: " + datasetId + "。只返回 JSON，不要 markdown 代码块。";
                String json = callChatCompletion(sysPrompt, prompt);
                ReportTemplate tpl = objectMapper.readValue(stripCodeFence(json), ReportTemplate.class);
                if (tpl.getId() == null) tpl.setId("rpt-" + UUID.randomUUID().toString().substring(0, 8));
                return tpl;
            } catch (Exception ignored) {
            }
        }
        return buildHeuristicReport(prompt, datasetId, fields);
    }

    public ReportTemplate modifyReport(String prompt, ReportTemplate current) {
        if (current == null) {
            return generateReport(prompt, "ds-sales", List.of("region", "product", "amount", "qty"));
        }
        if (hasRemoteLlm()) {
            try {
                String sysPrompt = "你是报表修改助手。请根据用户指令修改以下 ReportTemplate JSON 并返回完整 JSON，不要 markdown 代码块:\n"
                        + objectMapper.writeValueAsString(current);
                String json = callChatCompletion(sysPrompt, prompt);
                return objectMapper.readValue(stripCodeFence(json), ReportTemplate.class);
            } catch (Exception ignored) {
            }
        }
        // 本地对话式规则修改
        String lower = prompt != null ? prompt : "";
        if (!current.getSheets().isEmpty()) {
            ReportTemplate.SheetConfig sheet = current.getSheets().get(0);
            if (lower.contains("红") || lower.contains("预警")) {
                sheet.getCells().values().forEach(c -> {
                    if (c.getRow() >= 2 && c.getDatasetBinding() != null) {
                        ReportTemplate.AlertRule rule = new ReportTemplate.AlertRule();
                        rule.setOperator("LT");
                        rule.setThreshold("10000");
                        rule.setColor("#F56C6C");
                        rule.setBackgroundColor("#FEF0F0");
                        c.getAlertRules().add(rule);
                    }
                });
            }
            if (lower.contains("冻结")) {
                sheet.setFreezeRow(2);
            }
            if (lower.contains("标题") && lower.contains("改")) {
                ReportTemplate.CellConfig titleCell = sheet.getCells().get("0:0");
                if (titleCell != null) {
                    titleCell.setValue(prompt.replace("把标题改为", "").replace("标题改为", "").trim());
                }
            }
        }
        return current;
    }

    public DashboardConfig generateDashboard(String prompt, String datasetId, List<String> fields) {
        DashboardConfig dc = new DashboardConfig();
        dc.setId("dash-" + UUID.randomUUID().toString().substring(0, 8));
        dc.setName(prompt != null && !prompt.isBlank() ? prompt : "AI 智能经营驾驶舱");
        dc.setLayoutMode(prompt != null && prompt.contains("栅格") ? "GRID" : "CANVAS");
        dc.setBackgroundColor("#0b1120");

        String dim = (fields != null && !fields.isEmpty()) ? fields.get(0) : "region";
        String metric = (fields != null && fields.size() > 1) ? fields.get(fields.size() - 1) : "amount";

        DashboardConfig.DashboardComponent kpi = new DashboardConfig.DashboardComponent();
        kpi.setId("comp-kpi");
        kpi.setTitle("核心指标总览");
        kpi.setType("kpi");
        kpi.setX(24); kpi.setY(24); kpi.setW(440); kpi.setH(180);
        kpi.setGridX(0); kpi.setGridY(0); kpi.setGridW(6); kpi.setGridH(4);
        kpi.setDatasetId(datasetId);
        kpi.setMetricFields(List.of(metric));

        DashboardConfig.DashboardComponent bar = new DashboardConfig.DashboardComponent();
        bar.setId("comp-bar");
        bar.setTitle("各维度对比柱状图");
        bar.setType("bar");
        bar.setX(488); bar.setY(24); bar.setW(680); bar.setH(340);
        bar.setGridX(6); bar.setGridY(0); bar.setGridW(10); kpi.setGridH(6);
        bar.setDatasetId(datasetId);
        bar.setDimensionFields(List.of(dim));
        bar.setMetricFields(List.of(metric));

        DashboardConfig.DashboardComponent pie = new DashboardConfig.DashboardComponent();
        pie.setId("comp-pie");
        pie.setTitle("结构占比饼图");
        pie.setType("pie");
        pie.setX(1192); pie.setY(24); pie.setW(680); pie.setH(340);
        pie.setGridX(16); pie.setGridY(0); pie.setGridW(8); pie.setGridH(6);
        pie.setDatasetId(datasetId);
        pie.setDimensionFields(List.of(dim));
        pie.setMetricFields(List.of(metric));

        dc.setComponents(List.of(kpi, bar, pie));
        return dc;
    }

    public ChatBiResult chatBi(String question, DataSourceConfig dataSource, String schemaDescription) {
        String sql = null;
        String explanation = "已根据您的问题生成可复核只读 SQL 并完成数据查询。";
        String chartType = "bar";

        if (hasRemoteLlm()) {
            try {
                String sysPrompt = "你是资深数据分析师。根据以下数据库 Schema 生成一条标准只读 SELECT SQL（禁止任何写入操作），"
                        + "并以 JSON 返回: {\"sql\":\"...\",\"explanation\":\"...\",\"chartType\":\"bar|line|pie|table\"}。\nSchema:\n"
                        + schemaDescription;
                String resp = callChatCompletion(sysPrompt, question);
                JsonNode node = objectMapper.readTree(stripCodeFence(resp));
                sql = node.path("sql").asText(null);
                explanation = node.path("explanation").asText(explanation);
                chartType = node.path("chartType").asText("bar");
            } catch (Exception ignored) {
            }
        }

        if (sql == null || sql.isBlank()) {
            // 本地智能 Text2SQL 回退（优先感知实际 Schema 表结构）
            String q = question != null ? question : "";
            String targetTable = detectTable(schemaDescription, q);
            if ("sales_order".equalsIgnoreCase(targetTable)) {
                if (q.contains("趋势") || q.contains("月") || q.contains("时间")) {
                    sql = "SELECT order_month AS 维度, SUM(amount) AS 销售额, SUM(qty) AS 销量 FROM sales_order GROUP BY order_month ORDER BY order_month";
                    chartType = "line";
                } else if (q.contains("占比") || q.contains("分布") || q.contains("品类") || q.contains("产品")) {
                    sql = "SELECT category AS 维度, SUM(amount) AS 销售额 FROM sales_order GROUP BY category ORDER BY 销售额 DESC";
                    chartType = "pie";
                } else if (q.contains("明细") || q.contains("列表") || q.contains("订单")) {
                    sql = "SELECT order_no, region, category, product_name, qty, amount, order_month FROM sales_order ORDER BY amount DESC";
                    chartType = "table";
                } else {
                    sql = "SELECT region AS 维度, SUM(amount) AS 销售额, SUM(qty) AS 销量 FROM sales_order GROUP BY region ORDER BY 销售额 DESC";
                    chartType = "bar";
                }
            } else {
                sql = "SELECT * FROM " + targetTable + " LIMIT 100";
                chartType = "table";
            }
        }

        List<Map<String, Object>> rows = datasetExecutor.executeReadOnlySql(dataSource, sql);
        List<String> cols = rows.isEmpty() ? List.of() : new ArrayList<>(rows.get(0).keySet());
        return new ChatBiResult(question, sql, explanation, chartType, cols, rows);
    }

    private String detectTable(String schemaDescription, String question) {
        if (schemaDescription == null || schemaDescription.isBlank()) {
            return "sales_order";
        }
        String firstNonMeta = null;
        for (String line : schemaDescription.split("\n")) {
            if (line.startsWith("Table ")) {
                int colon = line.indexOf(':');
                if (colon > 6) {
                    String t = line.substring(6, colon).trim();
                    if (t.startsWith("rp_")) continue;
                    if (question != null && question.toLowerCase().contains(t.toLowerCase())) {
                        return t;
                    }
                    if ("sales_order".equalsIgnoreCase(t)) return t;
                    if (firstNonMeta == null) firstNonMeta = t;
                }
            }
        }
        return firstNonMeta != null ? firstNonMeta : "sales_order";
    }

    private ReportTemplate buildHeuristicReport(String prompt, String datasetId, List<String> fields) {
        ReportTemplate tpl = new ReportTemplate();
        tpl.setId("rpt-ai-" + UUID.randomUUID().toString().substring(0, 6));
        tpl.setCode("AI_" + System.currentTimeMillis() % 10000);
        tpl.setName(prompt != null && !prompt.isBlank() ? prompt : "AI 智能生成报表");
        tpl.setCategory("AI生成");

        ReportTemplate.SheetConfig sheet = new ReportTemplate.SheetConfig();
        sheet.setId("sheet-1");
        sheet.setName("明细表");
        sheet.setFreezeRow(2);

        List<String> useFields = (fields == null || fields.isEmpty())
                ? List.of("region", "category", "product_name", "qty", "amount")
                : fields;
        int colCount = Math.max(useFields.size(), 4);
        sheet.setColCount(Math.max(12, colCount));
        sheet.setRowCount(30);
        sheet.getMerges().add(new ReportTemplate.MergeRange(0, 0, 0, useFields.size() - 1));

        ReportTemplate.CellConfig titleCell = new ReportTemplate.CellConfig();
        titleCell.setRow(0);
        titleCell.setCol(0);
        titleCell.setValue(tpl.getName());
        ReportTemplate.CellStyleConfig titleStyle = new ReportTemplate.CellStyleConfig();
        titleStyle.setBold(true);
        titleStyle.setFontSize(16);
        titleStyle.setAlign("center");
        titleStyle.setBackgroundColor("#ECF5FF");
        titleStyle.setColor("#1D4ED8");
        titleCell.setStyle(titleStyle);
        sheet.getCells().put("0:0", titleCell);

        for (int c = 0; c < useFields.size(); c++) {
            String field = useFields.get(c);
            ReportTemplate.CellConfig header = new ReportTemplate.CellConfig();
            header.setRow(1);
            header.setCol(c);
            header.setValue(field);
            ReportTemplate.CellStyleConfig hs = new ReportTemplate.CellStyleConfig();
            hs.setBold(true);
            hs.setAlign("center");
            hs.setBackgroundColor("#F5F7FA");
            header.setStyle(hs);
            sheet.getCells().put("1:" + c, header);

            ReportTemplate.CellConfig dataCell = new ReportTemplate.CellConfig();
            dataCell.setRow(2);
            dataCell.setCol(c);
            dataCell.setValue("#{" + datasetId + "." + field + "}");
            ReportTemplate.DatasetBinding binding = new ReportTemplate.DatasetBinding();
            binding.setDatasetId(datasetId);
            binding.setFieldName(field);
            binding.setExpandDirection("VERTICAL");
            dataCell.setDatasetBinding(binding);
            sheet.getCells().put("2:" + c, dataCell);
        }

        tpl.getSheets().add(sheet);
        return tpl;
    }

    private boolean hasRemoteLlm() {
        return properties.isEnabled() && properties.getApiKey() != null && !properties.getApiKey().isBlank();
    }

    private String callChatCompletion(String systemPrompt, String userPrompt) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.getModel());
        body.put("temperature", 0.2);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));
        String resp = restClient.post()
                .uri(properties.getBaseUrl() + "/chat/completions")
                .header("Authorization", "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(resp);
        return root.path("choices").get(0).path("message").path("content").asText("");
    }

    private String stripCodeFence(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            if (firstNewline > 0) t = t.substring(firstNewline + 1);
            if (t.endsWith("```")) t = t.substring(0, t.length() - 3);
        }
        return t.trim();
    }
}
