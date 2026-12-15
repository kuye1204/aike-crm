USE aike_crm;

CREATE TABLE IF NOT EXISTS project (
    id            BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    customer_id   BIGINT         NOT NULL COMMENT '关联客户ID',
    project_name  VARCHAR(200)   NOT NULL COMMENT '项目名称',
    project_type  VARCHAR(50)             DEFAULT NULL COMMENT '项目类型',
    source        VARCHAR(50)             DEFAULT NULL COMMENT '项目来源',
    status        VARCHAR(20)             DEFAULT NULL COMMENT '项目状态',
    price         DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '报价金额',
    paid_amount   DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '已收金额',
    description   VARCHAR(1000)           DEFAULT NULL COMMENT '项目描述',
    remark        VARCHAR(500)            DEFAULT NULL COMMENT '备注',
    created_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_customer_id (customer_id),
    KEY idx_project_name (project_name),
    KEY idx_project_type (project_type),
    KEY idx_status (status),
    KEY idx_source (source),
    CONSTRAINT fk_project_customer FOREIGN KEY (customer_id) REFERENCES customer (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目表';
