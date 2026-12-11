package com.baoqi.report.demo;

import com.baoqi.report.core.model.DashboardConfig;
import com.baoqi.report.core.model.DataSourceConfig;
import com.baoqi.report.core.model.DatasetConfig;
import com.baoqi.report.core.model.ReportTemplate;
import com.baoqi.report.starter.repository.JdbcMetadataRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 演示数据初始化器：创建示例销售业务表并预置数据源、数据集、复杂报表模板及可视化大屏。
 */
@Component
public class DemoDataInitializer implements CommandLineRunner {

    private final JdbcTemplate jdbc;
    private final JdbcMetadataRepository repository;

    public DemoDataInitializer(JdbcTemplate jdbc, JdbcMetadataRepository repository) {
        this.jdbc = jdbc;
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        jdbc.execute("CREATE TABLE IF NOT EXISTS sales_order ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, "
                + "order_no VARCHAR(32), "
                + "region VARCHAR(32), "
                + "category VARCHAR(32), "
                + "product_name VARCHAR(64), "
                + "qty INT, "
                + "amount DECIMAL(12,2), "
                + "order_month VARCHAR(16))");

        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM sales_order", Integer.class);
        if (count == null || count == 0) {
            jdbc.update("INSERT INTO sales_order (order_no, region, category, product_name, qty, amount, order_month) VALUES "
                    + "('SO-202601', '华东', '智能终端', '旗舰手机 Pro', 120, 684000.00, '2026-01'),"
                    + "('SO-202602', '华东', '办公设备', '轻薄笔记本 X1', 85, 595000.00, '2026-01'),"
                    + "('SO-202603', '华南', '智能终端', '旗舰手机 Pro', 95, 541500.00, '2026-01'),"
                    + "('SO-202604', '华北', '云服务', '企业数据中台', 12, 480000.00, '2026-02'),"
                    + "('SO-202605', '西南', '办公设备', '护眼显示器 4K', 150, 285000.00, '2026-02'),"
                    + "('SO-202606', '华东', '云服务', 'AI 报表引擎授权', 18, 720000.00, '2026-02'),"
                    + "('SO-202607', '华南', '办公设备', '轻薄笔记本 X1', 64, 448000.00, '2026-03'),"
                    + "('SO-202608', '华北', '智能终端', '平板电脑 Air', 110, 352000.00, '2026-03'),"
                    + "('SO-202609', '西南', '云服务', 'AI 报表引擎授权', 9, 360000.00, '2026-03')");
        }

        if (repository.getDataSource("LOCAL") == null) {
            DataSourceConfig localDs = new DataSourceConfig();
            localDs.setId("LOCAL");
            localDs.setName("内置演示数据库 (H2)");
            localDs.setType("H2");
            localDs.setDatabaseName("report_demo");
            repository.saveDataSource(localDs);
        }

        if (repository.getDataset("dset-sales") == null) {
            DatasetConfig dset = new DatasetConfig();
            dset.setId("dset-sales");
            dset.setName("区域销售明细数据集");
            dset.setDatasourceId("LOCAL");
            dset.setType("SQL");
            dset.setContent("SELECT order_no, region, category, product_name, qty, amount, order_month FROM sales_order ORDER BY id");
            dset.setFields(List.of(
                    new DatasetConfig.DatasetField("order_no", "订单号", "STRING"),
                    new DatasetConfig.DatasetField("region", "大区", "STRING"),
                    new DatasetConfig.DatasetField("category", "品类", "STRING"),
                    new DatasetConfig.DatasetField("product_name", "产品名称", "STRING"),
                    new DatasetConfig.DatasetField("qty", "销量", "NUMBER"),
                    new DatasetConfig.DatasetField("amount", "销售额", "NUMBER"),
                    new DatasetConfig.DatasetField("order_month", "月份", "STRING")
            ));
            repository.saveDataset(dset);
        }

        if (repository.getDataset("dset-region-summary") == null) {
            DatasetConfig dset = new DatasetConfig();
            dset.setId("dset-region-summary");
            dset.setName("各大区销售汇总");
            dset.setDatasourceId("LOCAL");
            dset.setType("SQL");
            dset.setContent("SELECT region, SUM(qty) AS total_qty, SUM(amount) AS total_amount FROM sales_order GROUP BY region ORDER BY total_amount DESC");
            dset.setFields(List.of(
                    new DatasetConfig.DatasetField("region", "大区", "STRING"),
                    new DatasetConfig.DatasetField("total_qty", "总销量", "NUMBER"),
                    new DatasetConfig.DatasetField("total_amount", "总销售额", "NUMBER")
            ));
            repository.saveDataset(dset);
        }

        if (repository.getTemplate("rpt-sales-detail") == null) {
            ReportTemplate tpl = new ReportTemplate();
            tpl.setId("rpt-sales-detail");
            tpl.setCode("RPT_SALES_001");
            tpl.setName("2026年全国销售业绩明细表");
            tpl.setCategory("销售分析");

            ReportTemplate.SheetConfig sheet = new ReportTemplate.SheetConfig();
            sheet.setId("sheet-1");
            sheet.setName("销售明细");
            sheet.setRowCount(25);
            sheet.setColCount(10);
            sheet.setFreezeRow(2);
            sheet.getMerges().add(new ReportTemplate.MergeRange(0, 0, 0, 6));

            ReportTemplate.CellConfig title = new ReportTemplate.CellConfig();
            title.setRow(0); title.setCol(0);
            title.setValue("2026年全国销售业绩明细表");
            ReportTemplate.CellStyleConfig ts = new ReportTemplate.CellStyleConfig();
            ts.setBold(true); ts.setFontSize(16); ts.setAlign("center");
            ts.setBackgroundColor("#1E40AF"); ts.setColor("#FFFFFF");
            title.setStyle(ts);
            sheet.getCells().put("0:0", title);

            String[] headers = {"订单号", "大区", "品类", "产品名称", "销量", "销售额(元)", "月份"};
            String[] fields = {"order_no", "region", "category", "product_name", "qty", "amount", "order_month"};
            for (int c = 0; c < headers.length; c++) {
                ReportTemplate.CellConfig h = new ReportTemplate.CellConfig();
                h.setRow(1); h.setCol(c); h.setValue(headers[c]);
                ReportTemplate.CellStyleConfig hs = new ReportTemplate.CellStyleConfig();
                hs.setBold(true); hs.setAlign("center"); hs.setBackgroundColor("#EFF6FF");
                h.setStyle(hs);
                sheet.getCells().put("1:" + c, h);

                ReportTemplate.CellConfig d = new ReportTemplate.CellConfig();
                d.setRow(2); d.setCol(c);
                d.setValue("#{dset-sales." + fields[c] + "}");
                ReportTemplate.DatasetBinding b = new ReportTemplate.DatasetBinding();
                b.setDatasetId("dset-sales");
                b.setFieldName(fields[c]);
                b.setExpandDirection("VERTICAL");
                d.setDatasetBinding(b);

                if ("amount".equals(fields[c])) {
                    ReportTemplate.AlertRule alert = new ReportTemplate.AlertRule();
                    alert.setOperator("GTE");
                    alert.setThreshold("600000");
                    alert.setColor("#15803D");
                    alert.setBackgroundColor("#DCFCE7");
                    d.getAlertRules().add(alert);
                }
                sheet.getCells().put("2:" + c, d);
            }

            ReportTemplate.CellConfig totalLabel = new ReportTemplate.CellConfig();
            totalLabel.setRow(3); totalLabel.setCol(0); totalLabel.setValue("合计");
            ReportTemplate.CellStyleConfig bold = new ReportTemplate.CellStyleConfig();
            bold.setBold(true); bold.setBackgroundColor("#F8FAFC");
            totalLabel.setStyle(bold);
            sheet.getCells().put("3:0", totalLabel);

            ReportTemplate.CellConfig totalQty = new ReportTemplate.CellConfig();
            totalQty.setRow(3); totalQty.setCol(4); totalQty.setValue("=SUM(E3:E11)");
            totalQty.setStyle(bold);
            sheet.getCells().put("3:4", totalQty);

            ReportTemplate.CellConfig totalAmt = new ReportTemplate.CellConfig();
            totalAmt.setRow(3); totalAmt.setCol(5); totalAmt.setValue("=SUM(F3:F11)");
            totalAmt.setStyle(bold);
            sheet.getCells().put("3:5", totalAmt);

            tpl.getSheets().add(sheet);
            repository.saveTemplate(tpl);
        }

        if (repository.getDashboard("dash-exec") == null) {
            DashboardConfig dc = new DashboardConfig();
            dc.setId("dash-exec");
            dc.setName("集团经营分析可视化大屏");
            dc.setLayoutMode("GRID");
            dc.setBackgroundColor("#0f172a");

            DashboardConfig.DashboardComponent c1 = new DashboardConfig.DashboardComponent();
            c1.setId("c-bar"); c1.setTitle("各大区销售额对比"); c1.setType("bar");
            c1.setGridX(0); c1.setGridY(0); c1.setGridW(12); c1.setGridH(8);
            c1.setDatasetId("dset-region-summary");
            c1.setDimensionFields(List.of("region"));
            c1.setMetricFields(List.of("total_amount"));

            DashboardConfig.DashboardComponent c2 = new DashboardConfig.DashboardComponent();
            c2.setId("c-pie"); c2.setTitle("各大区销售占比"); c2.setType("pie");
            c2.setGridX(12); c2.setGridY(0); c2.setGridW(12); c2.setGridH(8);
            c2.setDatasetId("dset-region-summary");
            c2.setDimensionFields(List.of("region"));
            c2.setMetricFields(List.of("total_amount"));

            dc.setComponents(List.of(c1, c2));
            repository.saveDashboard(dc);
        }

        if (repository.getDashboard("dash-gallery-28") == null) {
            DashboardConfig gallery = new DashboardConfig();
            gallery.setId("dash-gallery-28");
            gallery.setName("28+ 图表全量示例模板库 (参考范例)");
            gallery.setLayoutMode("GRID");
            gallery.setBackgroundColor("#0f172a");

            String[][] specs = {
                    {"bar", "01. 柱状图"}, {"horizontalBar", "02. 条形图"}, {"stackedBar", "03. 堆叠柱图"},
                    {"line", "04. 折线图"}, {"smoothLine", "05. 平滑折线图"}, {"area", "06. 面积图"},
                    {"dualAxis", "07. 双轴图"}, {"pie", "08. 饼图"}, {"donut", "09. 环形图"},
                    {"rose", "10. 玫瑰图"}, {"radar", "11. 雷达图"}, {"funnel", "12. 漏斗图"},
                    {"gauge", "13. 仪表盘"}, {"scatter", "14. 散点图"}, {"bubble", "15. 气泡图"},
                    {"heatmap", "16. 热力图"}, {"treemap", "17. 矩形树图"}, {"sunburst", "18. 旭日图"},
                    {"sankey", "19. 桑基图"}, {"candlestick", "20. K线图"}, {"graph", "21. 关系图"},
                    {"pictorialBar", "22. 象形柱图"}, {"boxplot", "23. 箱线图"}, {"parallel", "24. 平行坐标"},
                    {"themeRiver", "25. 主题河流图"}, {"map", "26. 区域分布图"}, {"kpi", "27. KPI 指标卡"},
                    {"progress", "28. 进度条"}, {"table", "29. 数据表格"}, {"clock", "30. 实时时钟"}
            };
            java.util.ArrayList<DashboardConfig.DashboardComponent> comps = new java.util.ArrayList<>();
            for (int i = 0; i < specs.length; i++) {
                DashboardConfig.DashboardComponent comp = new DashboardConfig.DashboardComponent();
                comp.setId("g-" + i);
                comp.setType(specs[i][0]);
                comp.setTitle(specs[i][1]);
                comp.setGridX((i % 3) * 8);
                comp.setGridY((i / 3) * 6);
                comp.setGridW(8);
                comp.setGridH(6);
                comp.setDatasetId("dset-region-summary");
                comp.setDimensionFields(List.of("region"));
                comp.setMetricFields(List.of("total_amount"));
                comps.add(comp);
            }
            gallery.setComponents(comps);
            repository.saveDashboard(gallery);
        }
    }
}
