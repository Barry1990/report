package com.baoqi.report.starter.autoconfigure;

import com.baoqi.report.ai.AiReportService;
import com.baoqi.report.core.engine.ReportRenderEngine;
import com.baoqi.report.datasource.DatasetExecutor;
import com.baoqi.report.datasource.DynamicDataSourceManager;
import com.baoqi.report.export.BarcodeService;
import com.baoqi.report.export.ReportExportService;
import com.baoqi.report.starter.config.ReportEngineProperties;
import com.baoqi.report.starter.repository.JdbcMetadataRepository;
import com.baoqi.report.starter.service.ReportEngineService;
import com.baoqi.report.starter.spi.ReportAuthProvider;
import com.baoqi.report.starter.web.ReportEngineController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 报表引擎 Spring Boot 自动装配类。
 */
@AutoConfiguration
@EnableConfigurationProperties(ReportEngineProperties.class)
@ConditionalOnProperty(prefix = "baoqi.report", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReportEngineAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ReportAuthProvider reportAuthProvider() {
        return new ReportAuthProvider() {};
    }

    @Bean
    @ConditionalOnMissingBean
    public ReportRenderEngine reportRenderEngine() {
        return new ReportRenderEngine();
    }

    @Bean
    @ConditionalOnMissingBean
    public DynamicDataSourceManager dynamicDataSourceManager(DataSource dataSource) {
        return new DynamicDataSourceManager(dataSource);
    }

    @Bean
    @ConditionalOnMissingBean
    public DatasetExecutor datasetExecutor(DynamicDataSourceManager dataSourceManager, ObjectMapper objectMapper) {
        return new DatasetExecutor(dataSourceManager, objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public BarcodeService barcodeService() {
        return new BarcodeService();
    }

    @Bean
    @ConditionalOnMissingBean
    public ReportExportService reportExportService() {
        return new ReportExportService();
    }

    @Bean
    @ConditionalOnMissingBean
    public AiReportService aiReportService(ReportEngineProperties properties,
                                           DatasetExecutor datasetExecutor,
                                           ObjectMapper objectMapper) {
        return new AiReportService(properties.getAi(), datasetExecutor, objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public JdbcMetadataRepository jdbcMetadataRepository(JdbcTemplate jdbcTemplate,
                                                         ObjectMapper objectMapper,
                                                         ReportEngineProperties properties) {
        JdbcMetadataRepository repo = new JdbcMetadataRepository(jdbcTemplate, objectMapper, properties.getTablePrefix());
        if (properties.isAutoInitSchema()) {
            repo.initSchema();
        }
        return repo;
    }

    @Bean
    @ConditionalOnMissingBean
    public ReportEngineService reportEngineService(JdbcMetadataRepository repository,
                                                   DatasetExecutor datasetExecutor,
                                                   ReportRenderEngine renderEngine) {
        return new ReportEngineService(repository, datasetExecutor, renderEngine);
    }

    @Bean
    @ConditionalOnMissingBean
    public ReportEngineController reportEngineController(JdbcMetadataRepository repository,
                                                         DynamicDataSourceManager dataSourceManager,
                                                         DatasetExecutor datasetExecutor,
                                                         ReportEngineService engineService,
                                                         ReportExportService exportService,
                                                         BarcodeService barcodeService,
                                                         AiReportService aiReportService,
                                                         ReportEngineProperties properties) {
        return new ReportEngineController(repository, dataSourceManager, datasetExecutor,
                engineService, exportService, barcodeService, aiReportService, properties);
    }
}
