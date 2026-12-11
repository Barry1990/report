package com.baoqi.report.core.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 报表模板定义，包含多 Sheet 设计、查询条件、填报与套打配置。
 */
public class ReportTemplate {
    private String id;
    private String code;
    private String name;
    private String category;
    private String description;
    private List<SheetConfig> sheets = new ArrayList<>();
    private List<QueryParamConfig> queryParams = new ArrayList<>();
    private FillConfig fillConfig;
    private PrintConfig printConfig;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<SheetConfig> getSheets() { return sheets; }
    public void setSheets(List<SheetConfig> sheets) { this.sheets = sheets; }
    public List<QueryParamConfig> getQueryParams() { return queryParams; }
    public void setQueryParams(List<QueryParamConfig> queryParams) { this.queryParams = queryParams; }
    public FillConfig getFillConfig() { return fillConfig; }
    public void setFillConfig(FillConfig fillConfig) { this.fillConfig = fillConfig; }
    public PrintConfig getPrintConfig() { return printConfig; }
    public void setPrintConfig(PrintConfig printConfig) { this.printConfig = printConfig; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public static class SheetConfig {
        private String id;
        private String name = "Sheet1";
        private int rowCount = 50;
        private int colCount = 26;
        private int freezeRow = 0;
        private int freezeCol = 0;
        private Map<Integer, Integer> colWidths = new HashMap<>();
        private Map<Integer, Integer> rowHeights = new HashMap<>();
        private List<MergeRange> merges = new ArrayList<>();
        private Map<String, CellConfig> cells = new HashMap<>();
        private String backgroundImage;
        private String watermark;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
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
        public List<MergeRange> getMerges() { return merges; }
        public void setMerges(List<MergeRange> merges) { this.merges = merges; }
        public Map<String, CellConfig> getCells() { return cells; }
        public void setCells(Map<String, CellConfig> cells) { this.cells = cells; }
        public String getBackgroundImage() { return backgroundImage; }
        public void setBackgroundImage(String backgroundImage) { this.backgroundImage = backgroundImage; }
        public String getWatermark() { return watermark; }
        public void setWatermark(String watermark) { this.watermark = watermark; }
    }

    public static class MergeRange {
        private int startRow;
        private int startCol;
        private int endRow;
        private int endCol;

        public MergeRange() {}
        public MergeRange(int startRow, int startCol, int endRow, int endCol) {
            this.startRow = startRow;
            this.startCol = startCol;
            this.endRow = endRow;
            this.endCol = endCol;
        }

        public int getStartRow() { return startRow; }
        public void setStartRow(int startRow) { this.startRow = startRow; }
        public int getStartCol() { return startCol; }
        public void setStartCol(int startCol) { this.startCol = startCol; }
        public int getEndRow() { return endRow; }
        public void setEndRow(int endRow) { this.endRow = endRow; }
        public int getEndCol() { return endCol; }
        public void setEndCol(int endCol) { this.endCol = endCol; }
    }

    public static class CellConfig {
        private int row;
        private int col;
        private Object value;
        private String expression;
        private String format;
        private CellStyleConfig style;
        private DatasetBinding datasetBinding;
        private List<AlertRule> alertRules = new ArrayList<>();
        private DrillDownConfig drillDown;
        private BarcodeConfig barcode;
        private FillFieldConfig fillField;

        public int getRow() { return row; }
        public void setRow(int row) { this.row = row; }
        public int getCol() { return col; }
        public void setCol(int col) { this.col = col; }
        public Object getValue() { return value; }
        public void setValue(Object value) { this.value = value; }
        public String getExpression() { return expression; }
        public void setExpression(String expression) { this.expression = expression; }
        public String getFormat() { return format; }
        public void setFormat(String format) { this.format = format; }
        public CellStyleConfig getStyle() { return style; }
        public void setStyle(CellStyleConfig style) { this.style = style; }
        public DatasetBinding getDatasetBinding() { return datasetBinding; }
        public void setDatasetBinding(DatasetBinding datasetBinding) { this.datasetBinding = datasetBinding; }
        public List<AlertRule> getAlertRules() { return alertRules; }
        public void setAlertRules(List<AlertRule> alertRules) { this.alertRules = alertRules; }
        public DrillDownConfig getDrillDown() { return drillDown; }
        public void setDrillDown(DrillDownConfig drillDown) { this.drillDown = drillDown; }
        public BarcodeConfig getBarcode() { return barcode; }
        public void setBarcode(BarcodeConfig barcode) { this.barcode = barcode; }
        public FillFieldConfig getFillField() { return fillField; }
        public void setFillField(FillFieldConfig fillField) { this.fillField = fillField; }
    }

    public static class CellStyleConfig {
        private String fontFamily = "Microsoft YaHei";
        private int fontSize = 12;
        private boolean bold;
        private boolean italic;
        private boolean underline;
        private String color = "#303133";
        private String backgroundColor;
        private String align = "left";
        private String verticalAlign = "middle";
        private String borderTop;
        private String borderRight;
        private String borderBottom;
        private String borderLeft;
        private boolean wrapText;

        public String getFontFamily() { return fontFamily; }
        public void setFontFamily(String fontFamily) { this.fontFamily = fontFamily; }
        public int getFontSize() { return fontSize; }
        public void setFontSize(int fontSize) { this.fontSize = fontSize; }
        public boolean isBold() { return bold; }
        public void setBold(boolean bold) { this.bold = bold; }
        public boolean isItalic() { return italic; }
        public void setItalic(boolean italic) { this.italic = italic; }
        public boolean isUnderline() { return underline; }
        public void setUnderline(boolean underline) { this.underline = underline; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
        public String getBackgroundColor() { return backgroundColor; }
        public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
        public String getAlign() { return align; }
        public void setAlign(String align) { this.align = align; }
        public String getVerticalAlign() { return verticalAlign; }
        public void setVerticalAlign(String verticalAlign) { this.verticalAlign = verticalAlign; }
        public String getBorderTop() { return borderTop; }
        public void setBorderTop(String borderTop) { this.borderTop = borderTop; }
        public String getBorderRight() { return borderRight; }
        public void setBorderRight(String borderRight) { this.borderRight = borderRight; }
        public String getBorderBottom() { return borderBottom; }
        public void setBorderBottom(String borderBottom) { this.borderBottom = borderBottom; }
        public String getBorderLeft() { return borderLeft; }
        public void setBorderLeft(String borderLeft) { this.borderLeft = borderLeft; }
        public boolean isWrapText() { return wrapText; }
        public void setWrapText(boolean wrapText) { this.wrapText = wrapText; }
    }

    public static class DatasetBinding {
        private String datasetId;
        private String fieldName;
        private String expandDirection = "VERTICAL";
        private String aggregate = "NONE";
        private boolean groupBy;
        private String parentCell;

        public String getDatasetId() { return datasetId; }
        public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
        public String getFieldName() { return fieldName; }
        public void setFieldName(String fieldName) { this.fieldName = fieldName; }
        public String getExpandDirection() { return expandDirection; }
        public void setExpandDirection(String expandDirection) { this.expandDirection = expandDirection; }
        public String getAggregate() { return aggregate; }
        public void setAggregate(String aggregate) { this.aggregate = aggregate; }
        public boolean isGroupBy() { return groupBy; }
        public void setGroupBy(boolean groupBy) { this.groupBy = groupBy; }
        public String getParentCell() { return parentCell; }
        public void setParentCell(String parentCell) { this.parentCell = parentCell; }
    }

    public static class AlertRule {
        private String operator;
        private String threshold;
        private String color;
        private String backgroundColor;
        private String icon;

        public String getOperator() { return operator; }
        public void setOperator(String operator) { this.operator = operator; }
        public String getThreshold() { return threshold; }
        public void setThreshold(String threshold) { this.threshold = threshold; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
        public String getBackgroundColor() { return backgroundColor; }
        public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
        public String getIcon() { return icon; }
        public void setIcon(String icon) { this.icon = icon; }
    }

    public static class DrillDownConfig {
        private String targetType;
        private String targetId;
        private Map<String, String> paramMappings = new HashMap<>();

        public String getTargetType() { return targetType; }
        public void setTargetType(String targetType) { this.targetType = targetType; }
        public String getTargetId() { return targetId; }
        public void setTargetId(String targetId) { this.targetId = targetId; }
        public Map<String, String> getParamMappings() { return paramMappings; }
        public void setParamMappings(Map<String, String> paramMappings) { this.paramMappings = paramMappings; }
    }

    public static class BarcodeConfig {
        private String type = "QRCODE";
        private int width = 80;
        private int height = 80;

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public int getWidth() { return width; }
        public void setWidth(int width) { this.width = width; }
        public int getHeight() { return height; }
        public void setHeight(int height) { this.height = height; }
    }

    public static class FillFieldConfig {
        private boolean editable;
        private String controlType = "INPUT";
        private boolean required;
        private String regex;
        private List<String> options = new ArrayList<>();
        private String targetColumn;

        public boolean isEditable() { return editable; }
        public void setEditable(boolean editable) { this.editable = editable; }
        public String getControlType() { return controlType; }
        public void setControlType(String controlType) { this.controlType = controlType; }
        public boolean isRequired() { return required; }
        public void setRequired(boolean required) { this.required = required; }
        public String getRegex() { return regex; }
        public void setRegex(String regex) { this.regex = regex; }
        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }
        public String getTargetColumn() { return targetColumn; }
        public void setTargetColumn(String targetColumn) { this.targetColumn = targetColumn; }
    }

    public static class FillConfig {
        private boolean enabled;
        private String datasourceId;
        private String tableName;
        private String primaryKey = "id";
        private List<FillColumnMapping> mappings = new ArrayList<>();

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getDatasourceId() { return datasourceId; }
        public void setDatasourceId(String datasourceId) { this.datasourceId = datasourceId; }
        public String getTableName() { return tableName; }
        public void setTableName(String tableName) { this.tableName = tableName; }
        public String getPrimaryKey() { return primaryKey; }
        public void setPrimaryKey(String primaryKey) { this.primaryKey = primaryKey; }
        public List<FillColumnMapping> getMappings() { return mappings; }
        public void setMappings(List<FillColumnMapping> mappings) { this.mappings = mappings; }
    }

    public static class FillColumnMapping {
        private String cellRef;
        private String columnName;

        public String getCellRef() { return cellRef; }
        public void setCellRef(String cellRef) { this.cellRef = cellRef; }
        public String getColumnName() { return columnName; }
        public void setColumnName(String columnName) { this.columnName = columnName; }
    }

    public static class PrintConfig {
        private String paperSize = "A4";
        private String orientation = "PORTRAIT";
        private int marginTop = 10;
        private int marginRight = 10;
        private int marginBottom = 10;
        private int marginLeft = 10;
        private String backgroundImage;
        private boolean hideBackgroundOnPrint = true;
        private double offsetX;
        private double offsetY;

        public String getPaperSize() { return paperSize; }
        public void setPaperSize(String paperSize) { this.paperSize = paperSize; }
        public String getOrientation() { return orientation; }
        public void setOrientation(String orientation) { this.orientation = orientation; }
        public int getMarginTop() { return marginTop; }
        public void setMarginTop(int marginTop) { this.marginTop = marginTop; }
        public int getMarginRight() { return marginRight; }
        public void setMarginRight(int marginRight) { this.marginRight = marginRight; }
        public int getMarginBottom() { return marginBottom; }
        public void setMarginBottom(int marginBottom) { this.marginBottom = marginBottom; }
        public int getMarginLeft() { return marginLeft; }
        public void setMarginLeft(int marginLeft) { this.marginLeft = marginLeft; }
        public String getBackgroundImage() { return backgroundImage; }
        public void setBackgroundImage(String backgroundImage) { this.backgroundImage = backgroundImage; }
        public boolean isHideBackgroundOnPrint() { return hideBackgroundOnPrint; }
        public void setHideBackgroundOnPrint(boolean hideBackgroundOnPrint) { this.hideBackgroundOnPrint = hideBackgroundOnPrint; }
        public double getOffsetX() { return offsetX; }
        public void setOffsetX(double offsetX) { this.offsetX = offsetX; }
        public double getOffsetY() { return offsetY; }
        public void setOffsetY(double offsetY) { this.offsetY = offsetY; }
    }

    public static class QueryParamConfig {
        private String name;
        private String label;
        private String type = "INPUT";
        private String defaultValue;
        private String optionsDatasetId;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getDefaultValue() { return defaultValue; }
        public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
        public String getOptionsDatasetId() { return optionsDatasetId; }
        public void setOptionsDatasetId(String optionsDatasetId) { this.optionsDatasetId = optionsDatasetId; }
    }
}
