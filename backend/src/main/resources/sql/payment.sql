USE aike_crm;

CREATE TABLE IF NOT EXISTS payment (
    id             BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    customer_id    BIGINT         NOT NULL COMMENT '关联客户ID',
    project_id     BIGINT         NOT NULL COMMENT '关联项目ID',
    quotation_id   BIGINT                  DEFAULT NULL COMMENT '关联报价ID',
    payment_no     VARCHAR(50)    NOT NULL COMMENT '收款单号',
    amount         DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '收款金额',
    payment_method VARCHAR(50)             DEFAULT NULL COMMENT '付款方式',
    status         VARCHAR(20)             DEFAULT NULL COMMENT '收款状态',
    payment_time   DATETIME                DEFAULT NULL COMMENT '收款时间',
    remark         VARCHAR(500)            DEFAULT NULL COMMENT '备注',
    created_at     DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at     DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_no (payment_no),
    KEY idx_customer_id (customer_id),
    KEY idx_project_id (project_id),
    KEY idx_quotation_id (quotation_id),
    KEY idx_status (status),
    CONSTRAINT fk_payment_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_payment_project FOREIGN KEY (project_id) REFERENCES project (id),
    CONSTRAINT fk_payment_quotation FOREIGN KEY (quotation_id) REFERENCES quotation (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='收款表';
