package com.baoqi.report.core.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 可视化大屏与 24 列栅格仪表盘配置模型。
 */
public class DashboardConfig {
    private String id;
    private String name;
    private String layoutMode = "CANVAS";
    private int width = 1920;
    private int height = 1080;
    private String backgroundColor = "#0b1120";
    private String backgroundImage;
    private List<DashboardComponent> components = new ArrayList<>();
    private List<ComponentLinkage> linkages = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLayoutMode() { return layoutMode; }
    public void setLayoutMode(String layoutMode) { this.layoutMode = layoutMode; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }
    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
    public String getBackgroundImage() { return backgroundImage; }
    public void setBackgroundImage(String backgroundImage) { this.backgroundImage = backgroundImage; }
    public List<DashboardComponent> getComponents() { return components; }
    public void setComponents(List<DashboardComponent> components) { this.components = components; }
    public List<ComponentLinkage> getLinkages() { return linkages; }
    public void setLinkages(List<ComponentLinkage> linkages) { this.linkages = linkages; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public static class DashboardComponent {
        private String id;
        private String title;
        private String type;
        private int x;
        private int y;
        private int w = 480;
        private int h = 320;
        private int zIndex = 1;
        private int gridX;
        private int gridY;
        private int gridW = 12;
        private int gridH = 6;
        private String datasetId;
        private List<String> dimensionFields = new ArrayList<>();
        private List<String> metricFields = new ArrayList<>();
        private Map<String, Object> echartsOption = new HashMap<>();
        private Map<String, Object> style = new HashMap<>();

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public int getX() { return x; }
        public void setX(int x) { this.x = x; }
        public int getY() { return y; }
        public void setY(int y) { this.y = y; }
        public int getW() { return w; }
        public void setW(int w) { this.w = w; }
        public int getH() { return h; }
        public void setH(int h) { this.h = h; }
        public int getZIndex() { return zIndex; }
        public void setZIndex(int zIndex) { this.zIndex = zIndex; }
        public int getGridX() { return gridX; }
        public void setGridX(int gridX) { this.gridX = gridX; }
        public int getGridY() { return gridY; }
        public void setGridY(int gridY) { this.gridY = gridY; }
        public int getGridW() { return gridW; }
        public void setGridW(int gridW) { this.gridW = gridW; }
        public int getGridH() { return gridH; }
        public void setGridH(int gridH) { this.gridH = gridH; }
        public String getDatasetId() { return datasetId; }
        public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
        public List<String> getDimensionFields() { return dimensionFields; }
        public void setDimensionFields(List<String> dimensionFields) { this.dimensionFields = dimensionFields; }
        public List<String> getMetricFields() { return metricFields; }
        public void setMetricFields(List<String> metricFields) { this.metricFields = metricFields; }
        public Map<String, Object> getEchartsOption() { return echartsOption; }
        public void setEchartsOption(Map<String, Object> echartsOption) { this.echartsOption = echartsOption; }
        public Map<String, Object> getStyle() { return style; }
        public void setStyle(Map<String, Object> style) { this.style = style; }
    }

    public static class ComponentLinkage {
        private String sourceId;
        private String targetId;
        private String sourceField;
        private String targetParam;

        public String getSourceId() { return sourceId; }
        public void setSourceId(String sourceId) { this.sourceId = sourceId; }
        public String getTargetId() { return targetId; }
        public void setTargetId(String targetId) { this.targetId = targetId; }
        public String getSourceField() { return sourceField; }
        public void setSourceField(String sourceField) { this.sourceField = sourceField; }
        public String getTargetParam() { return targetParam; }
        public void setTargetParam(String targetParam) { this.targetParam = targetParam; }
    }
}
