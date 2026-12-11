package com.baoqi.report.starter.web;

import com.baoqi.report.ai.AiReportService;
import com.baoqi.report.core.model.DashboardConfig;
import com.baoqi.report.core.model.DataSourceConfig;
import com.baoqi.report.core.model.DatasetConfig;
import com.baoqi.report.core.model.RenderedReport;
import com.baoqi.report.core.model.ReportTemplate;
import com.baoqi.report.datasource.DatasetExecutor;
import com.baoqi.report.datasource.DialectRegistry;
import com.baoqi.report.datasource.DynamicDataSourceManager;
import com.baoqi.report.export.BarcodeService;
import com.baoqi.report.export.ReportExportService;
import com.baoqi.report.starter.repository.JdbcMetadataRepository;
import com.baoqi.report.starter.service.ReportEngineService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.web.multipart.MultipartFile;

/**
 * 报表引擎统一 REST API 控制器，随 Starter 自动装配挂载到宿主 Spring Boot 应用。
 */
@RestController
@CrossOrigin(origins = "*")
@RequestMapping("${baoqi.report.api-prefix:/api/report}")
public class ReportEngineController {

    private final JdbcMetadataRepository repository;
    private final DynamicDataSourceManager dataSourceManager;
    private final DatasetExecutor datasetExecutor;
    private final ReportEngineService engineService;
    private final ReportExportService exportService;
    private final BarcodeService barcodeService;
    private final AiReportService aiReportService;
    private final com.baoqi.report.ai.AiClientProperties aiProperties;

    public ReportEngineController(JdbcMetadataRepository repository,
                                  DynamicDataSourceManager dataSourceManager,
                                  DatasetExecutor datasetExecutor,
                                  ReportEngineService engineService,
                                  ReportExportService exportService,
                                  BarcodeService barcodeService,
                                  AiReportService aiReportService,
                                  com.baoqi.report.starter.config.ReportEngineProperties properties) {
        this.repository = repository;
        this.dataSourceManager = dataSourceManager;
        this.datasetExecutor = datasetExecutor;
        this.engineService = engineService;
        this.exportService = exportService;
        this.barcodeService = barcodeService;
        this.aiReportService = aiReportService;
        this.aiProperties = properties.getAi();
    }

    // --- 方言 & 数据源 ---
    @GetMapping("/dialects")
    public Collection<DialectRegistry.DatasourceDialect> listDialects() {
        return DialectRegistry.listAll();
    }

    @GetMapping("/datasources")
    public List<DataSourceConfig> listDataSources() {
        return repository.listDataSources();
    }

    @PostMapping("/datasources")
    public DataSourceConfig saveDataSource(@RequestBody DataSourceConfig config) {
        if (config.getId() != null) {
            dataSourceManager.evict(config.getId());
        }
        return repository.saveDataSource(config);
    }

    @DeleteMapping("/datasources/{id}")
    public void deleteDataSource(@PathVariable String id) {
        dataSourceManager.evict(id);
        repository.deleteDataSource(id);
    }

    @PostMapping("/datasources/test")
    public Map<String, Object> testDataSource(@RequestBody DataSourceConfig config) {
        boolean ok = dataSourceManager.testConnection(config);
        return Map.of("success", ok, "message", ok ? "连接成功" : "连接失败");
    }

    @GetMapping("/datasources/{id}/tables")
    public List<String> listTables(@PathVariable String id) {
        return dataSourceManager.listTables(repository.getDataSource(id));
    }

    @GetMapping("/datasources/{id}/columns")
    public List<Map<String, String>> listColumns(@PathVariable String id, @RequestParam String tableName) {
        return dataSourceManager.listColumns(repository.getDataSource(id), tableName);
    }

    // --- 数据集 ---
    @GetMapping("/datasets")
    public List<DatasetConfig> listDatasets() {
        return repository.listDatasets();
    }

    @PostMapping("/datasets")
    public DatasetConfig saveDataset(@RequestBody DatasetConfig config) {
        if (config.getFields() == null || config.getFields().isEmpty()) {
            try {
                DataSourceConfig ds = config.getDatasourceId() != null
                        ? repository.getDataSource(config.getDatasourceId())
                        : null;
                List<Map<String, Object>> rows = datasetExecutor.execute(config, ds, Collections.emptyMap());
                config.setFields(extractFieldsFromRows(rows));
            } catch (Exception ignored) {
            }
        }
        return repository.saveDataset(config);
    }

    @DeleteMapping("/datasets/{id}")
    public void deleteDataset(@PathVariable String id) {
        repository.deleteDataset(id);
    }

    @PostMapping("/datasets/upload-file")
    public DatasetConfig uploadFileDataset(@RequestParam("file") MultipartFile file,
                                           @RequestParam(required = false) String name) throws Exception {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.csv";
        List<Map<String, Object>> rows = new ArrayList<>();
        if (filename.toLowerCase().endsWith(".xlsx") || filename.toLowerCase().endsWith(".xls")) {
            try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
                Sheet sheet = wb.getSheetAt(0);
                DataFormatter fmt = new DataFormatter();
                Row headerRow = sheet.getRow(0);
                if (headerRow != null) {
                    List<String> headers = new ArrayList<>();
                    for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                        Cell cell = headerRow.getCell(c);
                        headers.add(cell != null ? fmt.formatCellValue(cell).trim() : "col_" + c);
                    }
                    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                        Row row = sheet.getRow(r);
                        if (row == null) continue;
                        Map<String, Object> item = new LinkedHashMap<>();
                        for (int c = 0; c < headers.size(); c++) {
                            Cell cell = row.getCell(c);
                            item.put(headers.get(c), cell != null ? fmt.formatCellValue(cell) : "");
                        }
                        rows.add(item);
                    }
                }
            }
        } else {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                String headerLine = reader.readLine();
                if (headerLine != null) {
                    String[] headers = headerLine.split(",");
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.isBlank()) continue;
                        String[] vals = line.split(",", -1);
                        Map<String, Object> item = new LinkedHashMap<>();
                        for (int c = 0; c < headers.length; c++) {
                            item.put(headers[c].trim(), c < vals.length ? vals[c].trim() : "");
                        }
                        rows.add(item);
                    }
                }
            }
        }
        DatasetConfig ds = new DatasetConfig();
        ds.setName(name != null && !name.isBlank() ? name : filename);
        ds.setType("JSON");
        ds.setContent(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(rows));
        ds.setFields(extractFieldsFromRows(rows));
        return repository.saveDataset(ds);
    }

    @PostMapping("/datasets/{id}/preview")
    public List<Map<String, Object>> previewDataset(@PathVariable String id,
                                                    @RequestBody(required = false) Map<String, Object> params) {
        DatasetConfig dataset = repository.getDataset(id);
        DataSourceConfig ds = dataset != null && dataset.getDatasourceId() != null
                ? repository.getDataSource(dataset.getDatasourceId())
                : null;
        List<Map<String, Object>> rows = datasetExecutor.execute(dataset, ds, params);
        if (dataset != null && (dataset.getFields() == null || dataset.getFields().isEmpty()) && !rows.isEmpty()) {
            dataset.setFields(extractFieldsFromRows(rows));
            repository.saveDataset(dataset);
        }
        return rows;
    }

    private List<DatasetConfig.DatasetField> extractFieldsFromRows(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) return Collections.emptyList();
        return rows.get(0).entrySet().stream()
                .map(e -> new DatasetConfig.DatasetField(
                        e.getKey(),
                        e.getKey(),
                        e.getValue() instanceof Number ? "NUMBER" : "STRING"
                ))
                .toList();
    }

    @PostMapping("/datasets/execute-inline")
    public List<Map<String, Object>> executeInlineDataset(@RequestBody Map<String, Object> payload) {
        DatasetConfig dsConfig = new DatasetConfig();
        dsConfig.setType(String.valueOf(payload.getOrDefault("type", "SQL")));
        dsConfig.setContent(String.valueOf(payload.getOrDefault("content", "")));
        dsConfig.setDatasourceId((String) payload.get("datasourceId"));
        DataSourceConfig ds = dsConfig.getDatasourceId() != null
                ? repository.getDataSource(dsConfig.getDatasourceId())
                : null;
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) payload.getOrDefault("params", Collections.emptyMap());
        return datasetExecutor.execute(dsConfig, ds, params);
    }

    // --- 报表模板 & 渲染 & 填报 ---
    @GetMapping("/templates")
    public List<ReportTemplate> listTemplates() {
        return repository.listTemplates();
    }

    @GetMapping("/templates/{id}")
    public ReportTemplate getTemplate(@PathVariable String id) {
        return repository.getTemplate(id);
    }

    @PostMapping("/templates")
    public ReportTemplate saveTemplate(@RequestBody ReportTemplate template) {
        return repository.saveTemplate(template);
    }

    @DeleteMapping("/templates/{id}")
    public void deleteTemplate(@PathVariable String id) {
        repository.deleteTemplate(id);
    }

    @GetMapping("/templates/{id}/versions")
    public List<Map<String, Object>> listTemplateVersions(@PathVariable String id) {
        return repository.listTemplateVersions(id);
    }

    @PostMapping("/templates/{id}/rollback/{versionId}")
    public ReportTemplate rollbackTemplateVersion(@PathVariable String id, @PathVariable String versionId) {
        return repository.rollbackTemplateVersion(id, versionId);
    }

    @PostMapping("/templates/{id}/render")
    public RenderedReport renderTemplate(@PathVariable String id,
                                         @RequestBody(required = false) Map<String, Object> params) {
        return engineService.renderById(id, params);
    }

    @PostMapping("/templates/render-inline")
    public RenderedReport renderInline(@RequestBody Map<String, Object> body) {
        ReportTemplate tpl = new com.fasterxml.jackson.databind.ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
                .convertValue(body.get("template"), ReportTemplate.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) body.getOrDefault("params", Collections.emptyMap());
        return engineService.renderTemplate(tpl, params);
    }

    @PostMapping("/templates/{id}/fill")
    public Map<String, Object> submitFill(@PathVariable String id,
                                          @RequestBody List<Map<String, Object>> rows) {
        int affected = engineService.submitFill(id, rows);
        return Map.of("success", true, "affectedRows", affected);
    }

    // --- 导出 & 条码 ---
    @PostMapping("/export/{format}")
    public ResponseEntity<byte[]> exportReport(@PathVariable String format, @RequestBody RenderedReport rendered) {
        byte[] bytes;
        String ext;
        MediaType mediaType;
        switch (format.toLowerCase()) {
            case "pdf" -> {
                bytes = exportService.exportPdf(rendered);
                ext = "pdf";
                mediaType = MediaType.APPLICATION_PDF;
            }
            case "word", "docx" -> {
                bytes = exportService.exportWord(rendered);
                ext = "docx";
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }
            case "png", "image" -> {
                bytes = exportService.exportImage(rendered);
                ext = "png";
                mediaType = MediaType.IMAGE_PNG;
            }
            default -> {
                bytes = exportService.exportExcel(rendered);
                ext = "xlsx";
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }
        }
        String name = (rendered.getTemplateName() != null ? rendered.getTemplateName() : "report") + "." + ext;
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(mediaType)
                .body(bytes);
    }

    @GetMapping(value = "/barcode", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] barcode(@RequestParam String content,
                          @RequestParam(defaultValue = "QRCODE") String type,
                          @RequestParam(defaultValue = "120") int width,
                          @RequestParam(defaultValue = "120") int height) {
        return barcodeService.generatePng(content, type, width, height);
    }

    // --- 可视化大屏 & 仪表盘 ---
    @GetMapping("/dashboards")
    public List<DashboardConfig> listDashboards() {
        return repository.listDashboards();
    }

    @GetMapping("/dashboards/{id}")
    public DashboardConfig getDashboard(@PathVariable String id) {
        return repository.getDashboard(id);
    }

    @PostMapping("/dashboards")
    public DashboardConfig saveDashboard(@RequestBody DashboardConfig dashboard) {
        return repository.saveDashboard(dashboard);
    }

    @DeleteMapping("/dashboards/{id}")
    public void deleteDashboard(@PathVariable String id) {
        repository.deleteDashboard(id);
    }

    // --- AI 智能生成 & ChatBI ---
    @PostMapping("/ai/generate-report")
    public ReportTemplate aiGenerateReport(@RequestBody Map<String, Object> req) {
        String prompt = String.valueOf(req.getOrDefault("prompt", ""));
        String datasetId = String.valueOf(req.getOrDefault("datasetId", "dset-sales"));
        @SuppressWarnings("unchecked")
        List<String> fields = (List<String>) req.getOrDefault("fields", Collections.emptyList());
        return aiReportService.generateReport(prompt, datasetId, fields);
    }

    @PostMapping("/ai/modify-report")
    public ReportTemplate aiModifyReport(@RequestBody Map<String, Object> req) {
        String prompt = String.valueOf(req.getOrDefault("prompt", ""));
        ReportTemplate current = new com.fasterxml.jackson.databind.ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
                .convertValue(req.get("template"), ReportTemplate.class);
        return aiReportService.modifyReport(prompt, current);
    }

    @PostMapping("/ai/generate-dashboard")
    public DashboardConfig aiGenerateDashboard(@RequestBody Map<String, Object> req) {
        String prompt = String.valueOf(req.getOrDefault("prompt", ""));
        String datasetId = String.valueOf(req.getOrDefault("datasetId", "dset-sales"));
        @SuppressWarnings("unchecked")
        List<String> fields = (List<String>) req.getOrDefault("fields", Collections.emptyList());
        return aiReportService.generateDashboard(prompt, datasetId, fields);
    }

    @PostMapping("/ai/chatbi")
    public AiReportService.ChatBiResult chatBi(@RequestBody Map<String, Object> req) {
        String question = String.valueOf(req.getOrDefault("question", ""));
        String datasourceId = String.valueOf(req.getOrDefault("datasourceId", "LOCAL"));
        DataSourceConfig ds = repository.getDataSource(datasourceId);
        List<String> tables = dataSourceManager.listTables(ds);
        StringBuilder schema = new StringBuilder();
        for (String t : tables) {
            schema.append("Table ").append(t).append(": ").append(dataSourceManager.listColumns(ds, t)).append("\n");
        }
        return aiReportService.chatBi(question, ds, schema.toString());
    }

    @GetMapping("/ai/config")
    public Map<String, Object> getAiConfig() {
        return Map.of(
                "enabled", aiProperties.isEnabled(),
                "baseUrl", aiProperties.getBaseUrl() != null ? aiProperties.getBaseUrl() : "",
                "model", aiProperties.getModel() != null ? aiProperties.getModel() : "",
                "hasApiKey", aiProperties.getApiKey() != null && !aiProperties.getApiKey().isBlank()
        );
    }

    @PostMapping("/ai/config")
    public Map<String, Object> updateAiConfig(@RequestBody Map<String, Object> req) {
        if (req.containsKey("enabled")) aiProperties.setEnabled(Boolean.parseBoolean(String.valueOf(req.get("enabled"))));
        if (req.containsKey("baseUrl")) aiProperties.setBaseUrl(String.valueOf(req.get("baseUrl")));
        if (req.containsKey("model")) aiProperties.setModel(String.valueOf(req.get("model")));
        if (req.get("apiKey") != null && !String.valueOf(req.get("apiKey")).isBlank()) {
            aiProperties.setApiKey(String.valueOf(req.get("apiKey")));
        }
        return getAiConfig();
    }

    @GetMapping("/ai/sessions")
    public List<Map<String, Object>> listAiSessions() {
        return repository.listAiSessions();
    }

    @PostMapping("/ai/sessions")
    public Map<String, Object> saveAiSession(@RequestBody Map<String, Object> req) {
        return repository.saveAiSession(
                (String) req.get("id"),
                String.valueOf(req.getOrDefault("sessionType", "CHATBI")),
                String.valueOf(req.getOrDefault("title", "未命名会话")),
                req.getOrDefault("messages", Collections.emptyList())
        );
    }

    @DeleteMapping("/ai/sessions/{id}")
    public void deleteAiSession(@PathVariable String id) {
        repository.deleteAiSession(id);
    }
}
