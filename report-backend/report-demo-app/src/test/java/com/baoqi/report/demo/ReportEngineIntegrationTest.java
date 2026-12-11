package com.baoqi.report.demo;

import com.baoqi.report.ai.AiReportService;
import com.baoqi.report.core.model.RenderedReport;
import com.baoqi.report.export.ReportExportService;
import com.baoqi.report.starter.repository.JdbcMetadataRepository;
import com.baoqi.report.starter.service.ReportEngineService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class ReportEngineIntegrationTest {

    @Autowired
    private ReportEngineService engineService;

    @Autowired
    private ReportExportService exportService;

    @Autowired
    private AiReportService aiReportService;

    @Autowired
    private JdbcMetadataRepository repository;

    @Test
    void testRenderAndMultiFormatExportAndChatBi() {
        RenderedReport rendered = engineService.renderById("rpt-sales-detail", Collections.emptyMap());
        assertNotNull(rendered);
        assertFalse(rendered.getSheets().isEmpty());
        assertTrue(rendered.getSheets().get(0).getCells().size() > 10);

        byte[] xlsx = exportService.exportExcel(rendered);
        byte[] pdf = exportService.exportPdf(rendered);
        byte[] docx = exportService.exportWord(rendered);
        byte[] png = exportService.exportImage(rendered);

        assertTrue(xlsx.length > 500);
        assertTrue(pdf.length > 500);
        assertTrue(docx.length > 500);
        assertTrue(png.length > 200);

        AiReportService.ChatBiResult bi = aiReportService.chatBi("按大区统计销售额", repository.getDataSource("LOCAL"), "sales_order");
        assertNotNull(bi.sql());
        assertFalse(bi.rows().isEmpty());
    }
}
