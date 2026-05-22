package com.databasemcp.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PaginatedQueryRequest {

    @JsonAlias("datasource_name")
    @NotBlank(message = "datasource_name 不能为空")
    private String datasourceName;

    @JsonAlias("database_name")
    private String databaseName;

    @JsonAlias("table_name")
    @NotBlank(message = "table_name 不能为空")
    private String tableName;

    private String columns = "*";

    @Valid
    private List<WhereConditionRequest> where;

    @JsonAlias("order_by")
    private String orderBy;

    @Min(value = 1, message = "page 最小为 1")
    @Max(value = 10000, message = "page 最大为 10000")
    private int page = 1;

    @JsonAlias("page_size")
    @Min(value = 1, message = "page_size 最小为 1")
    @Max(value = 100, message = "page_size 最大为 100")
    private int pageSize = 10;

    public String getDatasourceName() {
        return datasourceName;
    }

    public void setDatasourceName(String datasourceName) {
        this.datasourceName = datasourceName;
    }

    public String getDatabaseName() {
        return databaseName;
    }

    public void setDatabaseName(String databaseName) {
        this.databaseName = databaseName;
    }

    public String getTableName() {
        return tableName;
    }

    public void setTableName(String tableName) {
        this.tableName = tableName;
    }

    public String getColumns() {
        return columns;
    }

    public void setColumns(String columns) {
        this.columns = columns;
    }

    public List<WhereConditionRequest> getWhere() {
        return where;
    }

    public void setWhere(List<WhereConditionRequest> where) {
        this.where = where;
    }

    public String getOrderBy() {
        return orderBy;
    }

    public void setOrderBy(String orderBy) {
        this.orderBy = orderBy;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }
}
