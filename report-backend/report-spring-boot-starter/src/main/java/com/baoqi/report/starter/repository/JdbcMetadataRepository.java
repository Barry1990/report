package com.baoqi.report.starter.repository;

import com.baoqi.report.core.model.DashboardConfig;
import com.baoqi.report.core.model.DataSourceConfig;
import com.baoqi.report.core.model.DatasetConfig;
import com.baoqi.report.core.model.ReportTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 基于 JDBC 的通用元数据仓储，自动建表并兼容主流及国产信创数据库。
 */
public class JdbcMetadataRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final String prefix;

    public JdbcMetadataRepository(JdbcTemplate jdbc, ObjectMapper mapper, String prefix) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.prefix = (prefix != null && prefix.matches("^[a-zA-Z0-9_]+$")) ? prefix : "rp_";
    }

    public void initSchema() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + prefix + "datasource ("
                + "id VARCHAR(64) PRIMARY KEY, name VARCHAR(128) NOT NULL, type VARCHAR(32) NOT NULL, "
                + "config_json TEXT NOT NULL, updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + prefix + "dataset ("
                + "id VARCHAR(64) PRIMARY KEY, name VARCHAR(128) NOT NULL, datasource_id VARCHAR(64), "
                + "type VARCHAR(32) NOT NULL, config_json TEXT NOT NULL, updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + prefix + "template ("
                + "id VARCHAR(64) PRIMARY KEY, code VARCHAR(64), name VARCHAR(128) NOT NULL, "
                + "category VARCHAR(64), config_json TEXT NOT NULL, updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + prefix + "dashboard ("
                + "id VARCHAR(64) PRIMARY KEY, name VARCHAR(128) NOT NULL, layout_mode VARCHAR(32), "
                + "config_json TEXT NOT NULL, updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + prefix + "ai_session ("
                + "id VARCHAR(64) PRIMARY KEY, session_type VARCHAR(32), title VARCHAR(255), "
                + "messages_json TEXT NOT NULL, updated_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS " + prefix + "template_version ("
                + "id VARCHAR(64) PRIMARY KEY, template_id VARCHAR(64) NOT NULL, version_no INT NOT NULL, "
                + "remark VARCHAR(255), config_json TEXT NOT NULL, created_at TIMESTAMP)");
    }

    // --- Datasource ---
    public List<DataSourceConfig> listDataSources() {
        return jdbc.query("SELECT config_json FROM " + prefix + "datasource ORDER BY updated_at DESC",
                (rs, i) -> readJson(rs.getString("config_json"), DataSourceConfig.class));
    }

    public DataSourceConfig getDataSource(String id) {
        List<DataSourceConfig> list = jdbc.query("SELECT config_json FROM " + prefix + "datasource WHERE id = ?",
                (rs, i) -> readJson(rs.getString("config_json"), DataSourceConfig.class), id);
        return list.isEmpty() ? null : list.get(0);
    }

    public DataSourceConfig saveDataSource(DataSourceConfig ds) {
        if (ds.getId() == null || ds.getId().isBlank()) ds.setId("ds-" + shortUuid());
        if (ds.getCreatedAt() == null) ds.setCreatedAt(LocalDateTime.now());
        ds.setUpdatedAt(LocalDateTime.now());
        String json = writeJson(ds);
        int updated = jdbc.update("UPDATE " + prefix + "datasource SET name=?, type=?, config_json=?, updated_at=? WHERE id=?",
                ds.getName(), ds.getType(), json, Timestamp.valueOf(ds.getUpdatedAt()), ds.getId());
        if (updated == 0) {
            jdbc.update("INSERT INTO " + prefix + "datasource (id, name, type, config_json, updated_at) VALUES (?, ?, ?, ?, ?)",
                    ds.getId(), ds.getName(), ds.getType(), json, Timestamp.valueOf(ds.getUpdatedAt()));
        }
        return ds;
    }

    public void deleteDataSource(String id) {
        jdbc.update("DELETE FROM " + prefix + "datasource WHERE id = ?", id);
    }

    // --- Dataset ---
    public List<DatasetConfig> listDatasets() {
        return jdbc.query("SELECT config_json FROM " + prefix + "dataset ORDER BY updated_at DESC",
                (rs, i) -> readJson(rs.getString("config_json"), DatasetConfig.class));
    }

    public DatasetConfig getDataset(String id) {
        List<DatasetConfig> list = jdbc.query("SELECT config_json FROM " + prefix + "dataset WHERE id = ?",
                (rs, i) -> readJson(rs.getString("config_json"), DatasetConfig.class), id);
        return list.isEmpty() ? null : list.get(0);
    }

    public DatasetConfig saveDataset(DatasetConfig ds) {
        if (ds.getId() == null || ds.getId().isBlank()) ds.setId("dset-" + shortUuid());
        if (ds.getCreatedAt() == null) ds.setCreatedAt(LocalDateTime.now());
        ds.setUpdatedAt(LocalDateTime.now());
        String json = writeJson(ds);
        int updated = jdbc.update("UPDATE " + prefix + "dataset SET name=?, datasource_id=?, type=?, config_json=?, updated_at=? WHERE id=?",
                ds.getName(), ds.getDatasourceId(), ds.getType(), json, Timestamp.valueOf(ds.getUpdatedAt()), ds.getId());
        if (updated == 0) {
            jdbc.update("INSERT INTO " + prefix + "dataset (id, name, datasource_id, type, config_json, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                    ds.getId(), ds.getName(), ds.getDatasourceId(), ds.getType(), json, Timestamp.valueOf(ds.getUpdatedAt()));
        }
        return ds;
    }

    public void deleteDataset(String id) {
        jdbc.update("DELETE FROM " + prefix + "dataset WHERE id = ?", id);
    }

    // --- ReportTemplate ---
    public List<ReportTemplate> listTemplates() {
        return jdbc.query("SELECT config_json FROM " + prefix + "template ORDER BY updated_at DESC",
                (rs, i) -> readJson(rs.getString("config_json"), ReportTemplate.class));
    }

    public ReportTemplate getTemplate(String id) {
        List<ReportTemplate> list = jdbc.query("SELECT config_json FROM " + prefix + "template WHERE id = ?",
                (rs, i) -> readJson(rs.getString("config_json"), ReportTemplate.class), id);
        return list.isEmpty() ? null : list.get(0);
    }

    public ReportTemplate saveTemplate(ReportTemplate tpl) {
        if (tpl.getId() == null || tpl.getId().isBlank()) tpl.setId("rpt-" + shortUuid());
        if (tpl.getCreatedAt() == null) tpl.setCreatedAt(LocalDateTime.now());
        tpl.setUpdatedAt(LocalDateTime.now());
        String json = writeJson(tpl);
        int updated = jdbc.update("UPDATE " + prefix + "template SET code=?, name=?, category=?, config_json=?, updated_at=? WHERE id=?",
                tpl.getCode(), tpl.getName(), tpl.getCategory(), json, Timestamp.valueOf(tpl.getUpdatedAt()), tpl.getId());
        if (updated == 0) {
            jdbc.update("INSERT INTO " + prefix + "template (id, code, name, category, config_json, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                    tpl.getId(), tpl.getCode(), tpl.getName(), tpl.getCategory(), json, Timestamp.valueOf(tpl.getUpdatedAt()));
        }
        saveTemplateVersion(tpl.getId(), json, "自动保存快照");
        return tpl;
    }

    public void saveTemplateVersion(String templateId, String configJson, String remark) {
        Integer maxVer = jdbc.queryForObject(
                "SELECT COALESCE(MAX(version_no), 0) FROM " + prefix + "template_version WHERE template_id = ?",
                Integer.class, templateId);
        int nextVer = (maxVer != null ? maxVer : 0) + 1;
        jdbc.update("INSERT INTO " + prefix + "template_version (id, template_id, version_no, remark, config_json, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                "ver-" + shortUuid(), templateId, nextVer, remark, configJson, Timestamp.valueOf(LocalDateTime.now()));
    }

    public List<java.util.Map<String, Object>> listTemplateVersions(String templateId) {
        return jdbc.queryForList(
                "SELECT id, template_id, version_no, remark, created_at FROM " + prefix + "template_version WHERE template_id = ? ORDER BY version_no DESC",
                templateId);
    }

    public ReportTemplate rollbackTemplateVersion(String templateId, String versionId) {
        List<String> list = jdbc.query(
                "SELECT config_json FROM " + prefix + "template_version WHERE id = ? AND template_id = ?",
                (rs, i) -> rs.getString("config_json"), versionId, templateId);
        if (list.isEmpty()) {
            throw new IllegalArgumentException("版本不存在: " + versionId);
        }
        ReportTemplate tpl = readJson(list.get(0), ReportTemplate.class);
        return saveTemplate(tpl);
    }

    // --- AI Session ---
    public List<java.util.Map<String, Object>> listAiSessions() {
        return jdbc.queryForList("SELECT id, session_type, title, messages_json, updated_at FROM " + prefix + "ai_session ORDER BY updated_at DESC");
    }

    public java.util.Map<String, Object> saveAiSession(String id, String sessionType, String title, Object messages) {
        String sid = (id != null && !id.isBlank()) ? id : ("ais-" + shortUuid());
        String msgJson = writeJson(messages);
        LocalDateTime now = LocalDateTime.now();
        int updated = jdbc.update("UPDATE " + prefix + "ai_session SET session_type=?, title=?, messages_json=?, updated_at=? WHERE id=?",
                sessionType, title, msgJson, Timestamp.valueOf(now), sid);
        if (updated == 0) {
            jdbc.update("INSERT INTO " + prefix + "ai_session (id, session_type, title, messages_json, updated_at) VALUES (?, ?, ?, ?, ?)",
                    sid, sessionType, title, msgJson, Timestamp.valueOf(now));
        }
        return java.util.Map.of("id", sid, "sessionType", sessionType, "title", title, "updatedAt", now.toString());
    }

    public void deleteAiSession(String id) {
        jdbc.update("DELETE FROM " + prefix + "ai_session WHERE id = ?", id);
    }

    public void deleteTemplate(String id) {
        jdbc.update("DELETE FROM " + prefix + "template WHERE id = ?", id);
    }

    // --- Dashboard ---
    public List<DashboardConfig> listDashboards() {
        return jdbc.query("SELECT config_json FROM " + prefix + "dashboard ORDER BY updated_at DESC",
                (rs, i) -> readJson(rs.getString("config_json"), DashboardConfig.class));
    }

    public DashboardConfig getDashboard(String id) {
        List<DashboardConfig> list = jdbc.query("SELECT config_json FROM " + prefix + "dashboard WHERE id = ?",
                (rs, i) -> readJson(rs.getString("config_json"), DashboardConfig.class), id);
        return list.isEmpty() ? null : list.get(0);
    }

    public DashboardConfig saveDashboard(DashboardConfig dc) {
        if (dc.getId() == null || dc.getId().isBlank()) dc.setId("dash-" + shortUuid());
        if (dc.getCreatedAt() == null) dc.setCreatedAt(LocalDateTime.now());
        dc.setUpdatedAt(LocalDateTime.now());
        String json = writeJson(dc);
        int updated = jdbc.update("UPDATE " + prefix + "dashboard SET name=?, layout_mode=?, config_json=?, updated_at=? WHERE id=?",
                dc.getName(), dc.getLayoutMode(), json, Timestamp.valueOf(dc.getUpdatedAt()), dc.getId());
        if (updated == 0) {
            jdbc.update("INSERT INTO " + prefix + "dashboard (id, name, layout_mode, config_json, updated_at) VALUES (?, ?, ?, ?, ?)",
                    dc.getId(), dc.getName(), dc.getLayoutMode(), json, Timestamp.valueOf(dc.getUpdatedAt()));
        }
        return dc;
    }

    public void deleteDashboard(String id) {
        jdbc.update("DELETE FROM " + prefix + "dashboard WHERE id = ?", id);
    }

    private <T> T readJson(String json, Class<T> clazz) {
        try {
            return mapper.readValue(json, clazz);
        } catch (Exception e) {
            throw new IllegalStateException("反序列化元数据失败: " + e.getMessage(), e);
        }
    }

    private String writeJson(Object obj) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("序列化元数据失败: " + e.getMessage(), e);
        }
    }

    private String shortUuid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
