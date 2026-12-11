package com.baoqi.report.core.engine;

import com.baoqi.report.core.formula.FormulaEngine;
import com.baoqi.report.core.model.RenderedReport;
import com.baoqi.report.core.model.ReportTemplate;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 复杂报表渲染引擎：支持明细扩展、分组统计、横向交叉扩展、主子表、公式计算与条件预警。
 */
public class ReportRenderEngine {

    private static final Pattern EXPR_PATTERN = Pattern.compile("#\\{([a-zA-Z0-9_\\-]+)\\.([a-zA-Z0-9_\\-]+)}");
    private static final Pattern PARAM_PATTERN = Pattern.compile("\\$\\{([a-zA-Z0-9_\\-]+)}");

    private final FormulaEngine formulaEngine = new FormulaEngine();

    public RenderedReport render(ReportTemplate template,
                                 Map<String, List<Map<String, Object>>> datasetData,
                                 Map<String, Object> queryParams) {
        RenderedReport report = new RenderedReport();
        report.setTemplateId(template.getId());
        report.setTemplateName(template.getName());

        Map<String, List<Map<String, Object>>> safeData = datasetData != null ? datasetData : Collections.emptyMap();
        Map<String, Object> safeParams = queryParams != null ? queryParams : Collections.emptyMap();

        for (ReportTemplate.SheetConfig sheet : template.getSheets()) {
            report.getSheets().add(renderSheet(sheet, safeData, safeParams));
        }
        return report;
    }

    private RenderedReport.RenderedSheet renderSheet(ReportTemplate.SheetConfig sheet,
                                                     Map<String, List<Map<String, Object>>> datasetData,
                                                     Map<String, Object> queryParams) {
        Map<String, RenderedReport.RenderedCell> grid = new LinkedHashMap<>();
        int maxRow = Math.max(1, sheet.getRowCount());
        int maxCol = Math.max(1, sheet.getColCount());

        // 1. 按行扫描模板单元格，识别纵向扩展行（VERTICAL）与横向扩展列（HORIZONTAL）
        Map<Integer, List<ReportTemplate.CellConfig>> cellsByRow = new LinkedHashMap<>();
        for (ReportTemplate.CellConfig cell : sheet.getCells().values()) {
            cellsByRow.computeIfAbsent(cell.getRow(), k -> new ArrayList<>()).add(cell);
        }

        int rowOffset = 0;
        for (int r = 0; r < sheet.getRowCount(); r++) {
            List<ReportTemplate.CellConfig> rowCells = cellsByRow.get(r);
            if (rowCells == null || rowCells.isEmpty()) {
                continue;
            }

            ReportTemplate.CellConfig verticalDriver = findDriver(rowCells, "VERTICAL");
            ReportTemplate.CellConfig horizontalDriver = findDriver(rowCells, "HORIZONTAL");

            if (verticalDriver != null && horizontalDriver != null) {
                // 交叉透视表：行维度 (VERTICAL) x 列维度 (HORIZONTAL) x 聚合指标
                List<Map<String, Object>> rows = resolveBindingRows(verticalDriver.getDatasetBinding(), datasetData);
                String rowField = verticalDriver.getDatasetBinding().getFieldName();
                String colField = horizontalDriver.getDatasetBinding().getFieldName();
                List<Object> uniqueRowKeys = rows.stream().map(rw -> rw.getOrDefault(rowField, "其他")).distinct().toList();
                List<Object> uniqueColKeys = rows.stream().map(rw -> rw.getOrDefault(colField, "其他")).distinct().toList();

                int hColStart = horizontalDriver.getCol();
                int cursor = r + rowOffset;
                // 表头行输出横向列维度值
                maxRow = Math.max(maxRow, cursor + 1);
                for (int ci = 0; ci < uniqueColKeys.size(); ci++) {
                    int targetCol = hColStart + ci;
                    maxCol = Math.max(maxCol, targetCol + 1);
                    RenderedReport.RenderedCell hc = buildRenderedCell(cursor, targetCol, uniqueColKeys.get(ci), horizontalDriver);
                    grid.put(cellKey(cursor, targetCol), hc);
                }
                cursor++;

                for (Object rk : uniqueRowKeys) {
                    maxRow = Math.max(maxRow, cursor + 1);
                    RenderedReport.RenderedCell rc = buildRenderedCell(cursor, verticalDriver.getCol(), rk, verticalDriver);
                    grid.put(cellKey(cursor, verticalDriver.getCol()), rc);

                    for (int ci = 0; ci < uniqueColKeys.size(); ci++) {
                        Object ck = uniqueColKeys.get(ci);
                        List<Map<String, Object>> matched = rows.stream()
                                .filter(rw -> Objects.equals(rw.getOrDefault(rowField, "其他"), rk)
                                        && Objects.equals(rw.getOrDefault(colField, "其他"), ck))
                                .toList();
                        for (ReportTemplate.CellConfig tplCell : rowCells) {
                            if (tplCell == verticalDriver || tplCell == horizontalDriver) continue;
                            String agg = tplCell.getDatasetBinding() != null ? tplCell.getDatasetBinding().getAggregate() : "SUM";
                            String mField = tplCell.getDatasetBinding() != null ? tplCell.getDatasetBinding().getFieldName() : null;
                            Object val = mField != null ? computeAggregate("NONE".equalsIgnoreCase(agg) ? "SUM" : agg, matched, mField) : "";
                            int targetCol = hColStart + ci;
                            maxCol = Math.max(maxCol, targetCol + 1);
                            grid.put(cellKey(cursor, targetCol), buildRenderedCell(cursor, targetCol, val, tplCell));
                        }
                    }
                    cursor++;
                }
                rowOffset += Math.max(0, (cursor - (r + rowOffset)) - 1);
            } else if (verticalDriver != null) {
                List<Map<String, Object>> rows = resolveBindingRows(verticalDriver.getDatasetBinding(), datasetData);
                if (verticalDriver.getDatasetBinding().isGroupBy()) {
                    String groupField = verticalDriver.getDatasetBinding().getFieldName();
                    Map<Object, List<Map<String, Object>>> grouped = groupRowsMap(rows, groupField);
                    int cursor = r + rowOffset;
                    for (Map.Entry<Object, List<Map<String, Object>>> entry : grouped.entrySet()) {
                        List<Map<String, Object>> groupRows = entry.getValue();
                        for (int idx = 0; idx < groupRows.size(); idx++) {
                            Map<String, Object> dataRow = groupRows.get(idx);
                            maxRow = Math.max(maxRow, cursor + 1);
                            for (ReportTemplate.CellConfig tplCell : rowCells) {
                                Object val;
                                if (tplCell.getDatasetBinding() != null && tplCell.getDatasetBinding().isGroupBy()) {
                                    val = idx == 0 ? entry.getKey() : "";
                                } else {
                                    val = evaluateCellValue(tplCell, dataRow, groupRows, datasetData, queryParams, idx);
                                }
                                RenderedReport.RenderedCell rc = buildRenderedCell(cursor, tplCell.getCol(), val, tplCell);
                                grid.put(cellKey(cursor, tplCell.getCol()), rc);
                            }
                            cursor++;
                        }
                        // 自动生成分组小计行
                        maxRow = Math.max(maxRow, cursor + 1);
                        for (ReportTemplate.CellConfig tplCell : rowCells) {
                            Object subVal = "";
                            if (tplCell.getDatasetBinding() != null && tplCell.getDatasetBinding().isGroupBy()) {
                                subVal = entry.getKey() + " 小计";
                            } else if (tplCell.getDatasetBinding() != null && isNumericColumn(groupRows, tplCell.getDatasetBinding().getFieldName())) {
                                subVal = computeAggregate("SUM", groupRows, tplCell.getDatasetBinding().getFieldName());
                            }
                            RenderedReport.RenderedCell subCell = buildRenderedCell(cursor, tplCell.getCol(), subVal, tplCell);
                            ReportTemplate.CellStyleConfig subStyle = new ReportTemplate.CellStyleConfig();
                            subStyle.setBold(true);
                            subStyle.setBackgroundColor("#F1F5F9");
                            subCell.setStyle(subStyle);
                            grid.put(cellKey(cursor, tplCell.getCol()), subCell);
                        }
                        cursor++;
                    }
                    rowOffset += Math.max(0, (cursor - (r + rowOffset)) - 1);
                } else {
                    int expandedCount = Math.max(1, rows.size());
                    for (int idx = 0; idx < expandedCount; idx++) {
                        Map<String, Object> dataRow = idx < rows.size() ? rows.get(idx) : Collections.emptyMap();
                        int targetRow = r + rowOffset + idx;
                        maxRow = Math.max(maxRow, targetRow + 1);
                        for (ReportTemplate.CellConfig tplCell : rowCells) {
                            List<Map<String, Object>> targetRows = (tplCell.getDatasetBinding() != null && tplCell.getDatasetBinding().getParentCell() != null)
                                    ? resolveChildRows(tplCell.getDatasetBinding(), dataRow, datasetData)
                                    : rows;
                            Object val = evaluateCellValue(tplCell, dataRow, targetRows, datasetData, queryParams, idx);
                            RenderedReport.RenderedCell rc = buildRenderedCell(targetRow, tplCell.getCol(), val, tplCell);
                            grid.put(cellKey(targetRow, tplCell.getCol()), rc);
                        }
                    }
                    rowOffset += (expandedCount - 1);
                }
            } else if (horizontalDriver != null) {
                List<Map<String, Object>> cols = resolveBindingRows(horizontalDriver.getDatasetBinding(), datasetData);
                int expandedCount = Math.max(1, cols.size());
                int targetRow = r + rowOffset;
                maxRow = Math.max(maxRow, targetRow + 1);
                for (ReportTemplate.CellConfig tplCell : rowCells) {
                    if (tplCell.getDatasetBinding() != null && "HORIZONTAL".equalsIgnoreCase(tplCell.getDatasetBinding().getExpandDirection())) {
                        for (int idx = 0; idx < expandedCount; idx++) {
                            Map<String, Object> dataRow = idx < cols.size() ? cols.get(idx) : Collections.emptyMap();
                            int targetCol = tplCell.getCol() + idx;
                            maxCol = Math.max(maxCol, targetCol + 1);
                            Object val = evaluateCellValue(tplCell, dataRow, cols, datasetData, queryParams, idx);
                            RenderedReport.RenderedCell rc = buildRenderedCell(targetRow, targetCol, val, tplCell);
                            grid.put(cellKey(targetRow, targetCol), rc);
                        }
                    } else {
                        Object val = evaluateCellValue(tplCell, Collections.emptyMap(), Collections.emptyList(), datasetData, queryParams, 0);
                        RenderedReport.RenderedCell rc = buildRenderedCell(targetRow, tplCell.getCol(), val, tplCell);
                        grid.put(cellKey(targetRow, tplCell.getCol()), rc);
                    }
                }
            } else {
                int targetRow = r + rowOffset;
                maxRow = Math.max(maxRow, targetRow + 1);
                for (ReportTemplate.CellConfig tplCell : rowCells) {
                    List<Map<String, Object>> singleDs = tplCell.getDatasetBinding() != null
                            ? resolveBindingRows(tplCell.getDatasetBinding(), datasetData)
                            : Collections.emptyList();
                    Map<String, Object> firstRow = singleDs.isEmpty() ? Collections.emptyMap() : singleDs.get(0);
                    Object val = evaluateCellValue(tplCell, firstRow, singleDs, datasetData, queryParams, 0);
                    RenderedReport.RenderedCell rc = buildRenderedCell(targetRow, tplCell.getCol(), val, tplCell);
                    grid.put(cellKey(targetRow, tplCell.getCol()), rc);
                }
            }
        }

        // 2. 二次遍历计算公式（=SUM(...), =IF(...), =VLOOKUP(...) 等）
        FormulaEngine.CellValueResolver resolver = (r, c) -> {
            RenderedReport.RenderedCell cell = grid.get(cellKey(r, c));
            return cell != null ? cell.getValue() : null;
        };
        for (RenderedReport.RenderedCell cell : grid.values()) {
            if (cell.getValue() instanceof String s && s.startsWith("=")) {
                Object evaluated = formulaEngine.evaluate(s, resolver);
                cell.setValue(evaluated);
                cell.setDisplayText(formatValue(evaluated, null));
            }
        }

        // 3. 评估条件预警规则
        for (RenderedReport.RenderedCell cell : grid.values()) {
            ReportTemplate.CellConfig tplCell = findTemplateCell(sheet, cell);
            if (tplCell != null && tplCell.getAlertRules() != null) {
                for (ReportTemplate.AlertRule rule : tplCell.getAlertRules()) {
                    if (matchesAlert(cell.getValue(), rule)) {
                        cell.setTriggeredAlert(rule);
                        break;
                    }
                }
            }
        }

        RenderedReport.RenderedSheet out = new RenderedReport.RenderedSheet();
        out.setName(sheet.getName());
        out.setRowCount(maxRow);
        out.setColCount(maxCol);
        out.setFreezeRow(sheet.getFreezeRow());
        out.setFreezeCol(sheet.getFreezeCol());
        out.setColWidths(new HashMap<>(sheet.getColWidths()));
        out.setRowHeights(new HashMap<>(sheet.getRowHeights()));
        out.setMerges(new ArrayList<>(sheet.getMerges()));
        out.setCells(new ArrayList<>(grid.values()));
        out.setBackgroundImage(sheet.getBackgroundImage());
        out.setWatermark(sheet.getWatermark());
        return out;
    }

    private ReportTemplate.CellConfig findDriver(List<ReportTemplate.CellConfig> rowCells, String direction) {
        for (ReportTemplate.CellConfig cell : rowCells) {
            if (cell.getDatasetBinding() != null && direction.equalsIgnoreCase(cell.getDatasetBinding().getExpandDirection())) {
                return cell;
            }
        }
        return null;
    }

    private List<Map<String, Object>> resolveBindingRows(ReportTemplate.DatasetBinding binding,
                                                         Map<String, List<Map<String, Object>>> datasetData) {
        if (binding == null || binding.getDatasetId() == null) {
            return Collections.emptyList();
        }
        return datasetData.getOrDefault(binding.getDatasetId(), Collections.emptyList());
    }

    private List<Map<String, Object>> resolveChildRows(ReportTemplate.DatasetBinding binding,
                                                       Map<String, Object> parentRow,
                                                       Map<String, List<Map<String, Object>>> datasetData) {
        List<Map<String, Object>> rows = resolveBindingRows(binding, datasetData);
        String parentCell = binding != null ? binding.getParentCell() : null;
        if (parentCell == null || parentCell.isBlank() || parentRow == null || parentRow.isEmpty()) {
            return rows;
        }
        // 支持 parentCell 按同名字段进行主子表关联过滤
        Object parentVal = parentRow.get(parentCell);
        if (parentVal == null && parentRow.containsKey(binding.getFieldName())) {
            parentVal = parentRow.get(binding.getFieldName());
        }
        if (parentVal == null) return rows;
        final Object matchVal = parentVal;
        return rows.stream().filter(rw -> Objects.equals(rw.get(parentCell), matchVal)).toList();
    }

    private Map<Object, List<Map<String, Object>>> groupRowsMap(List<Map<String, Object>> rows, String fieldName) {
        Map<Object, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Object key = row.getOrDefault(fieldName, "其他");
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    private boolean isNumericColumn(List<Map<String, Object>> rows, String fieldName) {
        if (fieldName == null || rows.isEmpty()) return false;
        for (Map<String, Object> r : rows) {
            Object v = r.get(fieldName);
            if (v instanceof Number) return true;
        }
        return false;
    }

    private Object evaluateCellValue(ReportTemplate.CellConfig cell,
                                     Map<String, Object> currentRow,
                                     List<Map<String, Object>> allRows,
                                     Map<String, List<Map<String, Object>>> datasetData,
                                     Map<String, Object> queryParams,
                                     int rowIndex) {
        if (cell.getDatasetBinding() != null && cell.getDatasetBinding().getFieldName() != null) {
            String agg = cell.getDatasetBinding().getAggregate();
            String field = cell.getDatasetBinding().getFieldName();
            if (agg != null && !"NONE".equalsIgnoreCase(agg)) {
                return computeAggregate(agg, allRows, field);
            }
            if (currentRow.containsKey(field)) {
                return currentRow.get(field);
            }
        }

        Object raw = cell.getExpression() != null && !cell.getExpression().isEmpty()
                ? cell.getExpression()
                : cell.getValue();

        if (!(raw instanceof String text)) {
            return raw;
        }
        if (text.startsWith("=")) {
            return text;
        }

        // 替换 #{dataset.field}
        Matcher m = EXPR_PATTERN.matcher(text);
        if (m.matches()) {
            String dsId = m.group(1);
            String field = m.group(2);
            if (currentRow.containsKey(field)) {
                return currentRow.get(field);
            }
            List<Map<String, Object>> dsRows = datasetData.getOrDefault(dsId, Collections.emptyList());
            if (rowIndex < dsRows.size()) {
                return dsRows.get(rowIndex).get(field);
            }
            return dsRows.isEmpty() ? "" : dsRows.get(0).get(field);
        }

        StringBuffer sb = new StringBuffer();
        m.reset();
        while (m.find()) {
            String dsId = m.group(1);
            String field = m.group(2);
            Object val = currentRow.get(field);
            if (val == null) {
                List<Map<String, Object>> dsRows = datasetData.getOrDefault(dsId, Collections.emptyList());
                if (!dsRows.isEmpty()) {
                    val = dsRows.get(Math.min(rowIndex, dsRows.size() - 1)).get(field);
                }
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(val == null ? "" : String.valueOf(val)));
        }
        m.appendTail(sb);

        // 替换 ${param}
        String intermediate = sb.toString();
        Matcher pm = PARAM_PATTERN.matcher(intermediate);
        StringBuffer psb = new StringBuffer();
        while (pm.find()) {
            String paramName = pm.group(1);
            Object val = queryParams.getOrDefault(paramName, "");
            pm.appendReplacement(psb, Matcher.quoteReplacement(val == null ? "" : String.valueOf(val)));
        }
        pm.appendTail(psb);
        return psb.toString();
    }

    private Object computeAggregate(String agg, List<Map<String, Object>> rows, String field) {
        if (rows.isEmpty()) return 0;
        return switch (agg.toUpperCase()) {
            case "COUNT" -> rows.size();
            case "SUM" -> rows.stream().mapToDouble(r -> toDouble(r.get(field))).sum();
            case "AVG", "AVERAGE" -> rows.stream().mapToDouble(r -> toDouble(r.get(field))).average().orElse(0.0);
            case "MAX" -> rows.stream().mapToDouble(r -> toDouble(r.get(field))).max().orElse(0.0);
            case "MIN" -> rows.stream().mapToDouble(r -> toDouble(r.get(field))).min().orElse(0.0);
            default -> "";
        };
    }

    private RenderedReport.RenderedCell buildRenderedCell(int row, int col, Object val, ReportTemplate.CellConfig tplCell) {
        RenderedReport.RenderedCell rc = new RenderedReport.RenderedCell();
        rc.setRow(row);
        rc.setCol(col);
        rc.setValue(val);
        rc.setDisplayText(formatValue(val, tplCell.getFormat()));
        rc.setStyle(tplCell.getStyle());
        rc.setDrillDown(tplCell.getDrillDown());
        rc.setBarcode(tplCell.getBarcode());
        rc.setFillField(tplCell.getFillField());
        return rc;
    }

    private ReportTemplate.CellConfig findTemplateCell(ReportTemplate.SheetConfig sheet, RenderedReport.RenderedCell rc) {
        ReportTemplate.CellConfig exact = sheet.getCells().get(cellKey(rc.getRow(), rc.getCol()));
        if (exact != null) return exact;
        for (ReportTemplate.CellConfig c : sheet.getCells().values()) {
            if (c.getCol() == rc.getCol() && !c.getAlertRules().isEmpty()) {
                return c;
            }
        }
        return null;
    }

    private boolean matchesAlert(Object value, ReportTemplate.AlertRule rule) {
        if (value == null || rule.getOperator() == null) return false;
        String op = rule.getOperator().toUpperCase();
        if ("CONTAINS".equals(op)) {
            return String.valueOf(value).contains(String.valueOf(rule.getThreshold()));
        }
        try {
            double v = Double.parseDouble(String.valueOf(value));
            double t = Double.parseDouble(String.valueOf(rule.getThreshold()));
            return switch (op) {
                case "GT" -> v > t;
                case "LT" -> v < t;
                case "GTE" -> v >= t;
                case "LTE" -> v <= t;
                case "EQ" -> Double.compare(v, t) == 0;
                case "NEQ" -> Double.compare(v, t) != 0;
                default -> false;
            };
        } catch (NumberFormatException e) {
            return "EQ".equals(op) && Objects.equals(String.valueOf(value), rule.getThreshold());
        }
    }

    private String formatValue(Object val, String format) {
        if (val == null) return "";
        if (format != null && !format.isEmpty() && val instanceof Number n) {
            try {
                return new DecimalFormat(format).format(n);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return String.valueOf(val);
    }

    private static double toDouble(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        if (v == null) return 0.0;
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static String cellKey(int row, int col) {
        return row + ":" + col;
    }
}
