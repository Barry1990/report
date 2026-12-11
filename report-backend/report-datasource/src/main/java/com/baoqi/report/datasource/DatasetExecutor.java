package com.baoqi.report.datasource;

import com.baoqi.report.core.model.DataSourceConfig;
import com.baoqi.report.core.model.DatasetConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.web.client.RestClient;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 数据集执行器：支持 SQL（防注入预编译参数）、HTTP API、静态 JSON、ChatBI 只读 SQL 以及在线填报回写。
 */
public class DatasetExecutor {

    private static final Pattern PARAM_PATTERN = Pattern.compile("\\$\\{([a-zA-Z0-9_\\-]+)}");
    private static final Pattern FORBIDDEN_SQL = Pattern.compile(
            "\\b(INSERT|UPDATE|DELETE|DROP|ALTER|TRUNCATE|CREATE|REPLACE|MERGE|EXEC|CALL|GRANT|REVOKE)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final DynamicDataSourceManager dataSourceManager;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public DatasetExecutor(DynamicDataSourceManager dataSourceManager, ObjectMapper objectMapper) {
        this.dataSourceManager = dataSourceManager;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
    }

    public List<Map<String, Object>> execute(DatasetConfig dataset,
                                             DataSourceConfig dataSource,
                                             Map<String, Object> params) {
        if (dataset == null) return Collections.emptyList();
        Map<String, Object> safeParams = params != null ? params : Collections.emptyMap();
        String type = dataset.getType() != null ? dataset.getType().toUpperCase() : "SQL";
        return switch (type) {
            case "SQL" -> executeSqlDataset(dataset.getContent(), dataSource, safeParams);
            case "JSON" -> parseJsonRows(dataset.getContent());
            case "API", "HTTP_API" -> executeApiDataset(dataset.getContent(), safeParams);
            default -> Collections.emptyList();
        };
    }

    public List<Map<String, Object>> executeSqlDataset(String sqlTemplate,
                                                       DataSourceConfig dataSource,
                                                       Map<String, Object> params) {
        if (sqlTemplate == null || sqlTemplate.isBlank()) return Collections.emptyList();
        List<Object> args = new ArrayList<>();
        Matcher m = PARAM_PATTERN.matcher(sqlTemplate);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key = m.group(1);
            args.add(params.getOrDefault(key, ""));
            m.appendReplacement(sb, "?");
        }
        m.appendTail(sb);
        String finalSql = sb.toString();
        JdbcTemplate jdbc = dataSourceManager.jdbcTemplate(dataSource);
        return jdbc.queryForList(finalSql, args.toArray());
    }

    /**
     * ChatBI 专用只读 SQL 执行（强制校验仅允许 SELECT / WITH 查询）。
     */
    public List<Map<String, Object>> executeReadOnlySql(DataSourceConfig dataSource, String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("SQL 不能为空");
        }
        String trimmed = sql.trim();
        String upper = trimmed.toUpperCase();
        if (!upper.startsWith("SELECT") && !upper.startsWith("WITH")) {
            throw new SecurityException("ChatBI 仅允许执行 SELECT / WITH 只读查询");
        }
        if (FORBIDDEN_SQL.matcher(trimmed).find()) {
            throw new SecurityException("检测到非法写入/DDL 关键字，已拦截执行");
        }
        JdbcTemplate jdbc = dataSourceManager.jdbcTemplate(dataSource);
        return jdbc.queryForList(trimmed);
    }

    /**
     * 在线填报事务化回写数据库（存在主键值则 UPDATE，否则 INSERT）。
     */
    public int executeFillWriteBack(DataSourceConfig dataSource,
                                    String tableName,
                                    String primaryKey,
                                    List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) return 0;
        validateIdentifier(tableName);
        String pk = (primaryKey == null || primaryKey.isBlank()) ? "id" : primaryKey;
        validateIdentifier(pk);

        DataSource ds = dataSourceManager.resolveDataSource(dataSource);
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(ds));

        Integer affected = tx.execute(status -> {
            int count = 0;
            for (Map<String, Object> row : rows) {
                Object pkVal = row.get(pk);
                if (pkVal != null && !String.valueOf(pkVal).isBlank()) {
                    List<String> setClauses = new ArrayList<>();
                    List<Object> values = new ArrayList<>();
                    for (Map.Entry<String, Object> entry : row.entrySet()) {
                        if (pk.equals(entry.getKey())) continue;
                        validateIdentifier(entry.getKey());
                        setClauses.add(entry.getKey() + " = ?");
                        values.add(entry.getValue());
                    }
                    if (!setClauses.isEmpty()) {
                        values.add(pkVal);
                        String sql = "UPDATE " + tableName + " SET " + String.join(", ", setClauses) + " WHERE " + pk + " = ?";
                        count += jdbc.update(sql, values.toArray());
                    }
                } else {
                    List<String> cols = new ArrayList<>();
                    List<String> placeholders = new ArrayList<>();
                    List<Object> values = new ArrayList<>();
                    for (Map.Entry<String, Object> entry : row.entrySet()) {
                        if (pk.equals(entry.getKey()) && (entry.getValue() == null || String.valueOf(entry.getValue()).isBlank())) {
                            continue;
                        }
                        validateIdentifier(entry.getKey());
                        cols.add(entry.getKey());
                        placeholders.add("?");
                        values.add(entry.getValue());
                    }
                    if (!cols.isEmpty()) {
                        String sql = "INSERT INTO " + tableName + " (" + String.join(", ", cols) + ") VALUES (" + String.join(", ", placeholders) + ")";
                        count += jdbc.update(sql, values.toArray());
                    }
                }
            }
            return count;
        });
        return affected != null ? affected : 0;
    }

    private List<Map<String, Object>> parseJsonRows(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON 数据集解析失败: " + e.getMessage(), e);
        }
    }

    private List<Map<String, Object>> executeApiDataset(String urlTemplate, Map<String, Object> params) {
        if (urlTemplate == null || urlTemplate.isBlank()) return Collections.emptyList();
        String url = urlTemplate;
        for (Map.Entry<String, Object> e : params.entrySet()) {
            url = url.replace("${" + e.getKey() + "}", String.valueOf(e.getValue()));
        }
        String body = restClient.get().uri(url).retrieve().body(String.class);
        if (body == null || body.isBlank()) return Collections.emptyList();
        try {
            Object parsed = objectMapper.readValue(body, Object.class);
            if (parsed instanceof List<?> list) {
                List<Map<String, Object>> result = new ArrayList<>();
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        m.forEach((k, v) -> row.put(String.valueOf(k), v));
                        result.add(row);
                    }
                }
                return result;
            }
            if (parsed instanceof Map<?, ?> map && map.get("data") instanceof List<?> dataList) {
                List<Map<String, Object>> result = new ArrayList<>();
                for (Object item : dataList) {
                    if (item instanceof Map<?, ?> m) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        m.forEach((k, v) -> row.put(String.valueOf(k), v));
                        result.add(row);
                    }
                }
                return result;
            }
            return Collections.emptyList();
        } catch (Exception e) {
            throw new IllegalStateException("API 数据集响应解析失败: " + e.getMessage(), e);
        }
    }

    private void validateIdentifier(String ident) {
        if (ident == null || !ident.matches("^[a-zA-Z0-9_]+$")) {
            throw new IllegalArgumentException("非法表名或字段名: " + ident);
        }
    }
}
