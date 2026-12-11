package com.baoqi.report.starter.service;

import com.baoqi.report.core.engine.ReportRenderEngine;
import com.baoqi.report.core.model.DataSourceConfig;
import com.baoqi.report.core.model.DatasetConfig;
import com.baoqi.report.core.model.RenderedReport;
import com.baoqi.report.core.model.ReportTemplate;
import com.baoqi.report.datasource.DatasetExecutor;
import com.baoqi.report.starter.repository.JdbcMetadataRepository;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 报表核心编排服务：负责数据集加载、报表渲染与在线填报回写。
 */
public class ReportEngineService {

    private final JdbcMetadataRepository repository;
    private final DatasetExecutor datasetExecutor;
    private final ReportRenderEngine renderEngine;

    public ReportEngineService(JdbcMetadataRepository repository,
                               DatasetExecutor datasetExecutor,
                               ReportRenderEngine renderEngine) {
        this.repository = repository;
        this.datasetExecutor = datasetExecutor;
        this.renderEngine = renderEngine;
    }

    public RenderedReport renderById(String templateId, Map<String, Object> params) {
        ReportTemplate template = repository.getTemplate(templateId);
        if (template == null) {
            throw new IllegalArgumentException("报表模板不存在: " + templateId);
        }
        return renderTemplate(template, params);
    }

    public RenderedReport renderTemplate(ReportTemplate template, Map<String, Object> params) {
        Set<String> datasetIds = collectDatasetIds(template);
        Map<String, List<Map<String, Object>>> datasetData = new LinkedHashMap<>();
        for (String dsId : datasetIds) {
            DatasetConfig dataset = repository.getDataset(dsId);
            if (dataset != null) {
                DataSourceConfig ds = dataset.getDatasourceId() != null
                        ? repository.getDataSource(dataset.getDatasourceId())
                        : null;
                datasetData.put(dsId, datasetExecutor.execute(dataset, ds, params));
            }
        }
        return renderEngine.render(template, datasetData, params);
    }

    public int submitFill(String templateId, List<Map<String, Object>> rows) {
        ReportTemplate template = repository.getTemplate(templateId);
        if (template == null || template.getFillConfig() == null || !template.getFillConfig().isEnabled()) {
            throw new IllegalStateException("该报表未开启在线填报功能");
        }
        ReportTemplate.FillConfig fc = template.getFillConfig();
        DataSourceConfig ds = fc.getDatasourceId() != null ? repository.getDataSource(fc.getDatasourceId()) : null;
        return datasetExecutor.executeFillWriteBack(ds, fc.getTableName(), fc.getPrimaryKey(), rows);
    }

    private Set<String> collectDatasetIds(ReportTemplate template) {
        Set<String> ids = new HashSet<>();
        for (ReportTemplate.SheetConfig sheet : template.getSheets()) {
            for (ReportTemplate.CellConfig cell : sheet.getCells().values()) {
                if (cell.getDatasetBinding() != null && cell.getDatasetBinding().getDatasetId() != null) {
                    ids.add(cell.getDatasetBinding().getDatasetId());
                }
            }
        }
        return ids;
    }
}
