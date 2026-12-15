USE aike_crm;

CREATE TABLE IF NOT EXISTS quotation (
    id            BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    customer_id   BIGINT         NOT NULL COMMENT '关联客户ID',
    project_id    BIGINT         NOT NULL COMMENT '关联项目ID',
    quotation_no  VARCHAR(50)    NOT NULL COMMENT '报价单号',
    title         VARCHAR(200)   NOT NULL COMMENT '报价标题',
    amount        DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '报价金额',
    tax_included  TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '是否含税',
    tax_rate      DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '税率',
    final_amount  DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '最终金额',
    status        VARCHAR(20)             DEFAULT NULL COMMENT '报价状态',
    description   VARCHAR(1000)           DEFAULT NULL COMMENT '报价说明',
    remark        VARCHAR(500)            DEFAULT NULL COMMENT '备注',
    created_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_quotation_no (quotation_no),
    KEY idx_customer_id (customer_id),
    KEY idx_project_id (project_id),
    KEY idx_status (status),
    CONSTRAINT fk_quotation_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_quotation_project FOREIGN KEY (project_id) REFERENCES project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报价表';
