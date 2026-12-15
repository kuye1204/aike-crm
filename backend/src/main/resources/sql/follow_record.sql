USE aike_crm;

CREATE TABLE IF NOT EXISTS follow_record (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    customer_id      BIGINT       NOT NULL COMMENT '关联客户ID',
    project_id       BIGINT                DEFAULT NULL COMMENT '关联项目ID',
    follow_type      VARCHAR(50)           DEFAULT NULL COMMENT '跟进方式',
    content          TEXT         NOT NULL COMMENT '跟进内容',
    next_follow_time DATETIME              DEFAULT NULL COMMENT '下次跟进时间',
    result           VARCHAR(50)           DEFAULT NULL COMMENT '跟进结果',
    operator_name    VARCHAR(50)           DEFAULT NULL COMMENT '跟进人',
    remark           VARCHAR(500)          DEFAULT NULL COMMENT '备注',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_customer_id (customer_id),
    KEY idx_project_id (project_id),
    KEY idx_follow_type (follow_type),
    KEY idx_result (result),
    KEY idx_operator_name (operator_name),
    CONSTRAINT fk_follow_record_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_follow_record_project FOREIGN KEY (project_id) REFERENCES project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='跟进记录表';
