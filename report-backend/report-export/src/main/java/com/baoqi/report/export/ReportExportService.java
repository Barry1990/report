package com.baoqi.report.export;

import com.baoqi.report.core.model.RenderedReport;
import com.baoqi.report.core.model.ReportTemplate;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 多格式报表导出服务：支持 Excel (.xlsx)、PDF (.pdf)、Word (.docx) 及 PNG 图片导出。
 */
public class ReportExportService {

    public byte[] exportExcel(RenderedReport report) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (RenderedReport.RenderedSheet rSheet : report.getSheets()) {
                String sheetName = rSheet.getName() != null && !rSheet.getName().isBlank() ? rSheet.getName() : "Sheet1";
                Sheet sheet = wb.createSheet(sheetName);
                if (rSheet.getFreezeRow() > 0 || rSheet.getFreezeCol() > 0) {
                    sheet.createFreezePane(rSheet.getFreezeCol(), rSheet.getFreezeRow());
                }

                Map<String, RenderedReport.RenderedCell> cellMap = indexCells(rSheet);
                int maxRow = computeUsedMaxRow(rSheet);
                int maxCol = computeUsedMaxCol(rSheet);

                for (int r = 0; r <= maxRow; r++) {
                    Row row = sheet.createRow(r);
                    Integer rh = rSheet.getRowHeights().get(r);
                    if (rh != null && rh > 0) {
                        row.setHeightInPoints(rh * 0.75f);
                    }
                    for (int c = 0; c <= maxCol; c++) {
                        RenderedReport.RenderedCell rc = cellMap.get(r + ":" + c);
                        if (rc == null) continue;
                        Cell cell = row.createCell(c);
                        if (rc.getValue() instanceof Number n) {
                            cell.setCellValue(n.doubleValue());
                        } else {
                            cell.setCellValue(rc.getDisplayText() != null ? rc.getDisplayText() : "");
                        }
                        XSSFCellStyle style = buildPoiStyle(wb, rc);
                        cell.setCellStyle(style);
                    }
                }

                for (int c = 0; c <= maxCol; c++) {
                    Integer w = rSheet.getColWidths().get(c);
                    sheet.setColumnWidth(c, (w != null && w > 0 ? w / 7 : 16) * 256);
                }

                for (ReportTemplate.MergeRange m : rSheet.getMerges()) {
                    if (m.getEndRow() > m.getStartRow() || m.getEndCol() > m.getStartCol()) {
                        sheet.addMergedRegion(new CellRangeAddress(m.getStartRow(), m.getEndRow(), m.getStartCol(), m.getEndCol()));
                    }
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出 Excel 失败: " + e.getMessage(), e);
        }
    }

    public byte[] exportPdf(RenderedReport report) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 20, 20, 20, 20);
            PdfWriter.getInstance(doc, out);
            doc.open();

            BaseFont bf = resolvePdfBaseFont();
            Font titleFont = new Font(bf, 14, Font.BOLD);
            Font bodyFont = new Font(bf, 9, Font.NORMAL);
            Font boldFont = new Font(bf, 9, Font.BOLD);

            for (RenderedReport.RenderedSheet rSheet : report.getSheets()) {
                Paragraph title = new Paragraph(report.getTemplateName() != null ? report.getTemplateName() : rSheet.getName(), titleFont);
                title.setSpacingAfter(10f);
                doc.add(title);

                int maxRow = computeUsedMaxRow(rSheet);
                int maxCol = computeUsedMaxCol(rSheet);
                int cols = Math.max(1, maxCol + 1);
                PdfPTable table = new PdfPTable(cols);
                table.setWidthPercentage(100);

                Map<String, RenderedReport.RenderedCell> cellMap = indexCells(rSheet);
                for (int r = 0; r <= maxRow; r++) {
                    for (int c = 0; c <= maxCol; c++) {
                        RenderedReport.RenderedCell rc = cellMap.get(r + ":" + c);
                        String text = rc != null && rc.getDisplayText() != null ? rc.getDisplayText() : "";
                        boolean isBold = rc != null && rc.getStyle() != null && rc.getStyle().isBold();
                        PdfPCell pdfCell = new PdfPCell(new Phrase(text, isBold ? boldFont : bodyFont));
                        pdfCell.setPadding(4f);
                        if (rc != null && rc.getTriggeredAlert() != null && rc.getTriggeredAlert().getBackgroundColor() != null) {
                            pdfCell.setBackgroundColor(parseAwtColor(rc.getTriggeredAlert().getBackgroundColor(), Color.WHITE));
                        } else if (rc != null && rc.getStyle() != null && rc.getStyle().getBackgroundColor() != null) {
                            pdfCell.setBackgroundColor(parseAwtColor(rc.getStyle().getBackgroundColor(), Color.WHITE));
                        }
                        if (rc != null && rc.getStyle() != null) {
                            if ("center".equalsIgnoreCase(rc.getStyle().getAlign())) pdfCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                            else if ("right".equalsIgnoreCase(rc.getStyle().getAlign())) pdfCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                        }
                        table.addCell(pdfCell);
                    }
                }
                doc.add(table);
            }
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出 PDF 失败: " + e.getMessage(), e);
        }
    }

    public byte[] exportWord(RenderedReport report) {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph heading = doc.createParagraph();
            XWPFRun run = heading.createRun();
            run.setBold(true);
            run.setFontSize(14);
            run.setText(report.getTemplateName() != null ? report.getTemplateName() : "报表导出");

            for (RenderedReport.RenderedSheet rSheet : report.getSheets()) {
                int maxRow = computeUsedMaxRow(rSheet);
                int maxCol = computeUsedMaxCol(rSheet);
                XWPFTable table = doc.createTable(maxRow + 1, maxCol + 1);
                Map<String, RenderedReport.RenderedCell> cellMap = indexCells(rSheet);
                for (int r = 0; r <= maxRow; r++) {
                    XWPFTableRow row = table.getRow(r);
                    for (int c = 0; c <= maxCol; c++) {
                        XWPFTableCell cell = row.getCell(c);
                        RenderedReport.RenderedCell rc = cellMap.get(r + ":" + c);
                        cell.setText(rc != null && rc.getDisplayText() != null ? rc.getDisplayText() : "");
                    }
                }
            }
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出 Word 失败: " + e.getMessage(), e);
        }
    }

    public byte[] exportImage(RenderedReport report) {
        if (report.getSheets().isEmpty()) {
            return new byte[0];
        }
        RenderedReport.RenderedSheet rSheet = report.getSheets().get(0);
        int maxRow = computeUsedMaxRow(rSheet);
        int maxCol = computeUsedMaxCol(rSheet);
        int cellW = 120;
        int cellH = 32;
        int width = Math.max(400, (maxCol + 1) * cellW + 20);
        int height = Math.max(200, (maxRow + 1) * cellH + 20);

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);

        Map<String, RenderedReport.RenderedCell> cellMap = indexCells(rSheet);
        for (int r = 0; r <= maxRow; r++) {
            for (int c = 0; c <= maxCol; c++) {
                int x = 10 + c * cellW;
                int y = 10 + r * cellH;
                RenderedReport.RenderedCell rc = cellMap.get(r + ":" + c);
                if (rc != null && rc.getStyle() != null && rc.getStyle().getBackgroundColor() != null) {
                    g.setColor(parseAwtColor(rc.getStyle().getBackgroundColor(), Color.WHITE));
                    g.fillRect(x, y, cellW, cellH);
                }
                g.setColor(new Color(220, 223, 230));
                g.drawRect(x, y, cellW, cellH);
                if (rc != null && rc.getDisplayText() != null) {
                    g.setColor(new Color(48, 49, 51));
                    g.setFont(new java.awt.Font("SansSerif", rc.getStyle() != null && rc.getStyle().isBold() ? java.awt.Font.BOLD : java.awt.Font.PLAIN, 12));
                    g.drawString(rc.getDisplayText(), x + 6, y + 20);
                }
            }
        }
        g.dispose();

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出图片失败: " + e.getMessage(), e);
        }
    }

    private XSSFCellStyle buildPoiStyle(XSSFWorkbook wb, RenderedReport.RenderedCell rc) {
        XSSFCellStyle style = wb.createCellStyle();
        ReportTemplate.CellStyleConfig sc = rc.getStyle();
        XSSFFont font = wb.createFont();
        if (sc != null) {
            font.setBold(sc.isBold());
            font.setItalic(sc.isItalic());
            font.setFontHeightInPoints((short) Math.max(8, sc.getFontSize()));
            if (sc.getColor() != null && sc.getColor().startsWith("#") && sc.getColor().length() == 7) {
                font.setColor(new XSSFColor(parseAwtColor(sc.getColor(), Color.BLACK), null));
            }
            if ("center".equalsIgnoreCase(sc.getAlign())) style.setAlignment(HorizontalAlignment.CENTER);
            else if ("right".equalsIgnoreCase(sc.getAlign())) style.setAlignment(HorizontalAlignment.RIGHT);
            else style.setAlignment(HorizontalAlignment.LEFT);

            style.setVerticalAlignment(VerticalAlignment.CENTER);
            style.setWrapText(sc.isWrapText());

            String bg = rc.getTriggeredAlert() != null && rc.getTriggeredAlert().getBackgroundColor() != null
                    ? rc.getTriggeredAlert().getBackgroundColor()
                    : sc.getBackgroundColor();
            if (bg != null && bg.startsWith("#") && bg.length() == 7) {
                style.setFillForegroundColor(new XSSFColor(parseAwtColor(bg, Color.WHITE), null));
                style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
        }
        style.setFont(font);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private BaseFont resolvePdfBaseFont() throws Exception {
        String[] candidates = {
                "C:/Windows/Fonts/msyh.ttc,0",
                "C:/Windows/Fonts/simhei.ttf",
                "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc,0"
        };
        for (String path : candidates) {
            try {
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            } catch (Exception ignored) {
            }
        }
        return BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
    }

    private Map<String, RenderedReport.RenderedCell> indexCells(RenderedReport.RenderedSheet sheet) {
        Map<String, RenderedReport.RenderedCell> map = new HashMap<>();
        for (RenderedReport.RenderedCell c : sheet.getCells()) {
            map.put(c.getRow() + ":" + c.getCol(), c);
        }
        return map;
    }

    private int computeUsedMaxRow(RenderedReport.RenderedSheet sheet) {
        int max = 0;
        for (RenderedReport.RenderedCell c : sheet.getCells()) {
            max = Math.max(max, c.getRow());
        }
        return max;
    }

    private int computeUsedMaxCol(RenderedReport.RenderedSheet sheet) {
        int max = 0;
        for (RenderedReport.RenderedCell c : sheet.getCells()) {
            max = Math.max(max, c.getCol());
        }
        return max;
    }

    private Color parseAwtColor(String hex, Color fallback) {
        try {
            return Color.decode(hex);
        } catch (Exception e) {
            return fallback;
        }
    }
}
