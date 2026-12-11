package com.baoqi.report.datasource;

import com.baoqi.report.core.model.DataSourceConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 动态数据源连接池管理器，负责连接池缓存、连通性测试及表结构元数据探测。
 */
public class DynamicDataSourceManager {

    private final DataSource primaryDataSource;
    private final Map<String, HikariDataSource> poolCache = new ConcurrentHashMap<>();

    public DynamicDataSourceManager(DataSource primaryDataSource) {
        this.primaryDataSource = primaryDataSource;
    }

    public DataSource resolveDataSource(DataSourceConfig config) {
        if (config == null || "LOCAL".equalsIgnoreCase(config.getId()) || "default".equalsIgnoreCase(config.getId())) {
            return primaryDataSource;
        }
        return poolCache.computeIfAbsent(config.getId(), id -> createHikariDataSource(config));
    }

    public void evict(String datasourceId) {
        HikariDataSource ds = poolCache.remove(datasourceId);
        if (ds != null && !ds.isClosed()) {
            ds.close();
        }
    }

    private HikariDataSource createHikariDataSource(DataSourceConfig config) {
        DialectRegistry.DatasourceDialect dialect = DialectRegistry.get(config.getType());
        HikariConfig hc = new HikariConfig();
        String url = config.getJdbcUrl();
        if ((url == null || url.isBlank()) && dialect != null) {
            url = dialect.urlTemplate()
                    .replace("{host}", config.getHost() != null ? config.getHost() : "localhost")
                    .replace("{port}", String.valueOf(config.getPort() != null ? config.getPort() : dialect.defaultPort()))
                    .replace("{db}", config.getDatabaseName() != null ? config.getDatabaseName() : "");
        }
        hc.setJdbcUrl(url);
        if (config.getUsername() != null) hc.setUsername(config.getUsername());
        if (config.getPassword() != null) hc.setPassword(config.getPassword());
        String driver = config.getDriverClass();
        if ((driver == null || driver.isBlank()) && dialect != null && !"N/A".equals(dialect.driverClass())) {
            driver = dialect.driverClass();
        }
        if (driver != null && !driver.isBlank()) {
            hc.setDriverClassName(driver);
        }
        hc.setMaximumPoolSize(10);
        hc.setMinimumIdle(1);
        hc.setConnectionTimeout(8000);
        return new HikariDataSource(hc);
    }

    public boolean testConnection(DataSourceConfig config) {
        if (config == null) return false;
        DialectRegistry.DatasourceDialect dialect = DialectRegistry.get(config.getType());
        if (dialect != null && ("API_FILE".equals(dialect.category()) || "NOSQL".equals(dialect.category()))) {
            return true;
        }
        DataSource ds = "LOCAL".equalsIgnoreCase(config.getId()) ? primaryDataSource : createHikariDataSource(config);
        try (Connection conn = ds.getConnection()) {
            return conn.isValid(5);
        } catch (Exception e) {
            throw new IllegalStateException("连接失败: " + e.getMessage(), e);
        } finally {
            if (!"LOCAL".equalsIgnoreCase(config.getId()) && ds instanceof HikariDataSource hds) {
                hds.close();
            }
        }
    }

    public List<String> listTables(DataSourceConfig config) {
        DataSource ds = resolveDataSource(config);
        List<String> tables = new ArrayList<>();
        try (Connection conn = ds.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rs = meta.getTables(conn.getCatalog(), null, "%", new String[]{"TABLE", "VIEW"})) {
                while (rs.next()) {
                    String schema = rs.getString("TABLE_SCHEM");
                    String table = rs.getString("TABLE_NAME");
                    if (schema != null && (schema.equalsIgnoreCase("INFORMATION_SCHEMA") || schema.equalsIgnoreCase("SYS"))) {
                        continue;
                    }
                    tables.add(table);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("获取表列表失败: " + e.getMessage(), e);
        }
        return tables;
    }

    public List<Map<String, String>> listColumns(DataSourceConfig config, String tableName) {
        DataSource ds = resolveDataSource(config);
        List<Map<String, String>> cols = new ArrayList<>();
        try (Connection conn = ds.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, tableName, "%")) {
                while (rs.next()) {
                    Map<String, String> col = new LinkedHashMap<>();
                    col.put("name", rs.getString("COLUMN_NAME"));
                    col.put("type", rs.getString("TYPE_NAME"));
                    col.put("remarks", rs.getString("REMARKS"));
                    cols.add(col);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("获取字段列表失败: " + e.getMessage(), e);
        }
        return cols;
    }

    public JdbcTemplate jdbcTemplate(DataSourceConfig config) {
        return new JdbcTemplate(resolveDataSource(config));
    }
}
