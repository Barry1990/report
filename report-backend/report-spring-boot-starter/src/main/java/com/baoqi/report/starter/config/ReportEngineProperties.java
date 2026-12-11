package com.baoqi.report.starter.config;

import com.baoqi.report.ai.AiClientProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring Boot Starter 外部化配置属性（前缀：baoqi.report）。
 */
@ConfigurationProperties(prefix = "baoqi.report")
public class ReportEngineProperties {
    private boolean enabled = true;
    private String apiPrefix = "/api/report";
    private String tablePrefix = "rp_";
    private boolean autoInitSchema = true;
    private AiClientProperties ai = new AiClientProperties();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getApiPrefix() { return apiPrefix; }
    public void setApiPrefix(String apiPrefix) { this.apiPrefix = apiPrefix; }
    public String getTablePrefix() { return tablePrefix; }
    public void setTablePrefix(String tablePrefix) { this.tablePrefix = tablePrefix; }
    public boolean isAutoInitSchema() { return autoInitSchema; }
    public void setAutoInitSchema(boolean autoInitSchema) { this.autoInitSchema = autoInitSchema; }
    public AiClientProperties getAi() { return ai; }
    public void setAi(AiClientProperties ai) { this.ai = ai; }
}
