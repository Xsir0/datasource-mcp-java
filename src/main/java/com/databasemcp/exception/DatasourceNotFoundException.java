package com.databasemcp.exception;

public class DatasourceNotFoundException extends AppException {

    public DatasourceNotFoundException(String datasourceName) {
        super("数据源 '" + datasourceName + "' 未配置", "DATASOURCE_NOT_FOUND");
    }
}
