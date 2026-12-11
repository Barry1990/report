package com.baoqi.report.datasource;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 30+ 数据源方言注册中心（含国产信创数据库、大数据 OLAP、NoSQL、API/JSON/WebSocket/文件）。
 */
public class DialectRegistry {

    public record DatasourceDialect(
            String type,
            String displayName,
            String category,
            String driverClass,
            int defaultPort,
            String urlTemplate,
            String testQuery,
            String tablesQuery
    ) {}

    private static final Map<String, DatasourceDialect> DIALECTS = new LinkedHashMap<>();

    static {
        // 关系型 & 国产信创
        reg("MYSQL", "MySQL", "RELATIONAL", "com.mysql.cj.jdbc.Driver", 3306, "jdbc:mysql://{host}:{port}/{db}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai", "SELECT 1", "SHOW TABLES");
        reg("MARIADB", "MariaDB", "RELATIONAL", "org.mariadb.jdbc.Driver", 3306, "jdbc:mariadb://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("POSTGRESQL", "PostgreSQL", "RELATIONAL", "org.postgresql.Driver", 5432, "jdbc:postgresql://{host}:{port}/{db}", "SELECT 1", "SELECT tablename FROM pg_tables WHERE schemaname = 'public'");
        reg("ORACLE", "Oracle", "RELATIONAL", "oracle.jdbc.OracleDriver", 1521, "jdbc:oracle:thin:@//{host}:{port}/{db}", "SELECT 1 FROM DUAL", "SELECT table_name FROM user_tables");
        reg("SQLSERVER", "SQL Server", "RELATIONAL", "com.microsoft.sqlserver.jdbc.SQLServerDriver", 1433, "jdbc:sqlserver://{host}:{port};databaseName={db};encrypt=false", "SELECT 1", "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_TYPE='BASE TABLE'");
        reg("DB2", "IBM DB2", "RELATIONAL", "com.ibm.db2.jcc.DB2Driver", 50000, "jdbc:db2://{host}:{port}/{db}", "SELECT 1 FROM SYSIBM.SYSDUMMY1", "SELECT TABNAME FROM SYSCAT.TABLES WHERE TYPE='T'");
        reg("SQLITE", "SQLite", "RELATIONAL", "org.sqlite.JDBC", 0, "jdbc:sqlite:{db}", "SELECT 1", "SELECT name FROM sqlite_master WHERE type='table'");
        reg("H2", "H2 Database", "RELATIONAL", "org.h2.Driver", 9092, "jdbc:h2:mem:{db};DB_CLOSE_DELAY=-1", "SELECT 1", "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='PUBLIC'");
        reg("DM", "达梦数据库 (DM8)", "XINCHUANG", "dm.jdbc.driver.DmDriver", 5236, "jdbc:dm://{host}:{port}/{db}", "SELECT 1 FROM DUAL", "SELECT TABLE_NAME FROM USER_TABLES");
        reg("KINGBASE", "人大金仓 (KingbaseES)", "XINCHUANG", "com.kingbase8.Driver", 54321, "jdbc:kingbase8://{host}:{port}/{db}", "SELECT 1", "SELECT tablename FROM pg_tables WHERE schemaname = 'public'");
        reg("GBASE", "南大通用 (GBase 8s)", "XINCHUANG", "com.gbasedbt.jdbc.Driver", 9088, "jdbc:gbasedbt-sqli://{host}:{port}/{db}", "SELECT 1 FROM systables WHERE tabid=1", "SELECT tabname FROM systables WHERE tabtype='T'");
        reg("SHENTONG", "神舟通用 (Oscar)", "XINCHUANG", "com.oscar.Driver", 2003, "jdbc:oscar://{host}:{port}/{db}", "SELECT 1", "SELECT TABLE_NAME FROM USER_TABLES");
        reg("HIGHGO", "瀚高数据库 (HighGo)", "XINCHUANG", "com.highgo.jdbc.Driver", 5866, "jdbc:highgo://{host}:{port}/{db}", "SELECT 1", "SELECT tablename FROM pg_tables WHERE schemaname = 'public'");
        reg("OCEANBASE", "OceanBase", "XINCHUANG", "com.oceanbase.jdbc.Driver", 2881, "jdbc:oceanbase://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("TIDB", "TiDB", "XINCHUANG", "com.mysql.cj.jdbc.Driver", 4000, "jdbc:mysql://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("OPENGAUSS", "openGauss", "XINCHUANG", "org.opengauss.Driver", 5432, "jdbc:opengauss://{host}:{port}/{db}", "SELECT 1", "SELECT tablename FROM pg_tables WHERE schemaname = 'public'");

        // 大数据 & 分析型 OLAP
        reg("CLICKHOUSE", "ClickHouse", "BIGDATA", "com.clickhouse.jdbc.ClickHouseDriver", 8123, "jdbc:clickhouse://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("DORIS", "Apache Doris", "BIGDATA", "com.mysql.cj.jdbc.Driver", 9030, "jdbc:mysql://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("STARROCKS", "StarRocks", "BIGDATA", "com.mysql.cj.jdbc.Driver", 9030, "jdbc:mysql://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("HIVE", "Apache Hive", "BIGDATA", "org.apache.hive.jdbc.HiveDriver", 10000, "jdbc:hive2://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("PRESTO", "Presto", "BIGDATA", "io.prestosql.jdbc.PrestoDriver", 8080, "jdbc:presto://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("TRINO", "Trino", "BIGDATA", "io.trino.jdbc.TrinoDriver", 8080, "jdbc:trino://{host}:{port}/{db}", "SELECT 1", "SHOW TABLES");
        reg("GREENPLUM", "Greenplum", "BIGDATA", "org.postgresql.Driver", 5432, "jdbc:postgresql://{host}:{port}/{db}", "SELECT 1", "SELECT tablename FROM pg_tables WHERE schemaname = 'public'");
        reg("TDENGINE", "TDengine 时序库", "BIGDATA", "com.taosdata.jdbc.TSDBDriver", 6030, "jdbc:TAOS://{host}:{port}/{db}", "SELECT SERVER_VERSION()", "SHOW TABLES");
        reg("INFLUXDB", "InfluxDB", "BIGDATA", "N/A", 8086, "http://{host}:{port}", "", "");

        // NoSQL & 接口 & 文件
        reg("ELASTICSEARCH", "Elasticsearch", "NOSQL", "N/A", 9200, "http://{host}:{port}", "", "");
        reg("MONGODB", "MongoDB", "NOSQL", "N/A", 27017, "mongodb://{host}:{port}/{db}", "", "");
        reg("REDIS", "Redis", "NOSQL", "N/A", 6379, "redis://{host}:{port}", "", "");
        reg("HTTP_API", "HTTP / REST API", "API_FILE", "N/A", 80, "http://{host}:{port}", "", "");
        reg("JSON", "静态 JSON", "API_FILE", "N/A", 0, "", "", "");
        reg("WEBSOCKET", "WebSocket 实时流", "API_FILE", "N/A", 80, "ws://{host}:{port}", "", "");
        reg("EXCEL", "Excel 文件 (.xlsx)", "API_FILE", "N/A", 0, "", "", "");
        reg("CSV", "CSV 文件", "API_FILE", "N/A", 0, "", "", "");
    }

    private static void reg(String type, String displayName, String category, String driverClass,
                            int defaultPort, String urlTemplate, String testQuery, String tablesQuery) {
        DIALECTS.put(type, new DatasourceDialect(type, displayName, category, driverClass, defaultPort, urlTemplate, testQuery, tablesQuery));
    }

    public static DatasourceDialect get(String type) {
        if (type == null) return null;
        return DIALECTS.get(type.toUpperCase());
    }

    public static Collection<DatasourceDialect> listAll() {
        return Collections.unmodifiableCollection(DIALECTS.values());
    }
}
