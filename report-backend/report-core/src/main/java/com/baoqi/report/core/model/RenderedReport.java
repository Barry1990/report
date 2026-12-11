package com.baoqi.report.core.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 报表渲染后的输出结果模型，供前端预览、打印及多格式导出使用。
 */
public class RenderedReport {
    private String templateId;
    private String templateName;
    private List<RenderedSheet> sheets = new ArrayList<>();

    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public List<RenderedSheet> getSheets() { return sheets; }
    public void setSheets(List<RenderedSheet> sheets) { this.sheets = sheets; }

    public static class RenderedSheet {
        private String name;
        private int rowCount;
        private int colCount;
        private int freezeRow;
        private int freezeCol;
        private Map<Integer, Integer> colWidths = new HashMap<>();
        private Map<Integer, Integer> rowHeights = new HashMap<>();
        private List<ReportTemplate.MergeRange> merges = new ArrayList<>();
        private List<RenderedCell> cells = new ArrayList<>();
        private String backgroundImage;
        private String watermark;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getRowCount() { return rowCount; }
        public void setRowCount(int rowCount) { this.rowCount = rowCount; }
        public int getColCount() { return colCount; }
        public void setColCount(int colCount) { this.colCount = colCount; }
        public int getFreezeRow() { return freezeRow; }
        public void setFreezeRow(int freezeRow) { this.freezeRow = freezeRow; }
        public int getFreezeCol() { return freezeCol; }
        public void setFreezeCol(int freezeCol) { this.freezeCol = freezeCol; }
        public Map<Integer, Integer> getColWidths() { return colWidths; }
        public void setColWidths(Map<Integer, Integer> colWidths) { this.colWidths = colWidths; }
        public Map<Integer, Integer> getRowHeights() { return rowHeights; }
        public void setRowHeights(Map<Integer, Integer> rowHeights) { this.rowHeights = rowHeights; }
        public List<ReportTemplate.MergeRange> getMerges() { return merges; }
        public void setMerges(List<ReportTemplate.MergeRange> merges) { this.merges = merges; }
        public List<RenderedCell> getCells() { return cells; }
        public void setCells(List<RenderedCell> cells) { this.cells = cells; }
        public String getBackgroundImage() { return backgroundImage; }
        public void setBackgroundImage(String backgroundImage) { this.backgroundImage = backgroundImage; }
        public String getWatermark() { return watermark; }
        public void setWatermark(String watermark) { this.watermark = watermark; }
    }

    public static class RenderedCell {
        private int row;
        private int col;
        private Object value;
        private String displayText;
        private ReportTemplate.CellStyleConfig style;
        private ReportTemplate.AlertRule triggeredAlert;
        private ReportTemplate.DrillDownConfig drillDown;
        private ReportTemplate.BarcodeConfig barcode;
        private ReportTemplate.FillFieldConfig fillField;

        public int getRow() { return row; }
        public void setRow(int row) { this.row = row; }
        public int getCol() { return col; }
        public void setCol(int col) { this.col = col; }
        public Object getValue() { return value; }
        public void setValue(Object value) { this.value = value; }
        public String getDisplayText() { return displayText; }
        public void setDisplayText(String displayText) { this.displayText = displayText; }
        public ReportTemplate.CellStyleConfig getStyle() { return style; }
        public void setStyle(ReportTemplate.CellStyleConfig style) { this.style = style; }
        public ReportTemplate.AlertRule getTriggeredAlert() { return triggeredAlert; }
        public void setTriggeredAlert(ReportTemplate.AlertRule triggeredAlert) { this.triggeredAlert = triggeredAlert; }
        public ReportTemplate.DrillDownConfig getDrillDown() { return drillDown; }
        public void setDrillDown(ReportTemplate.DrillDownConfig drillDown) { this.drillDown = drillDown; }
        public ReportTemplate.BarcodeConfig getBarcode() { return barcode; }
        public void setBarcode(ReportTemplate.BarcodeConfig barcode) { this.barcode = barcode; }
        public ReportTemplate.FillFieldConfig getFillField() { return fillField; }
        public void setFillField(ReportTemplate.FillFieldConfig fillField) { this.fillField = fillField; }
    }
}
