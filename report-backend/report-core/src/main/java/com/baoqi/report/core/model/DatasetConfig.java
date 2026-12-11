package com.baoqi.report.core.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 数据集定义，支持 SQL / API / JSON / WebSocket / 文件多源绑定。
 */
public class DatasetConfig {
    private String id;
    private String name;
    private String datasourceId;
    private String type = "SQL";
    private String content;
    private List<DatasetParam> params = new ArrayList<>();
    private List<DatasetField> fields = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDatasourceId() { return datasourceId; }
    public void setDatasourceId(String datasourceId) { this.datasourceId = datasourceId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public List<DatasetParam> getParams() { return params; }
    public void setParams(List<DatasetParam> params) { this.params = params; }
    public List<DatasetField> getFields() { return fields; }
    public void setFields(List<DatasetField> fields) { this.fields = fields; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public static class DatasetParam {
        private String name;
        private String type = "STRING";
        private String defaultValue;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getDefaultValue() { return defaultValue; }
        public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
    }

    public static class DatasetField {
        private String name;
        private String label;
        private String dataType = "STRING";

        public DatasetField() {}
        public DatasetField(String name, String label, String dataType) {
            this.name = name;
            this.label = label;
            this.dataType = dataType;
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getDataType() { return dataType; }
        public void setDataType(String dataType) { this.dataType = dataType; }
    }
}
