package com.baoqi.report.starter.spi;

/**
 * 权限与多租户扩展 SPI，宿主 Spring Boot 系统可实现此接口并注册为 Bean。
 */
public interface ReportAuthProvider {

    default String getCurrentUserId() {
        return "admin";
    }

    default String getCurrentTenantId() {
        return "default";
    }

    default boolean hasPermission(String resourceType, String resourceId, String action) {
        return true;
    }
}
