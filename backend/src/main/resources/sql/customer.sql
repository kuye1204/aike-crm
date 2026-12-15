CREATE DATABASE IF NOT EXISTS aike_crm DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE aike_crm;

CREATE TABLE IF NOT EXISTS customer (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    customer_name VARCHAR(100) NOT NULL COMMENT '客户名称',
    contact_name  VARCHAR(50)           DEFAULT NULL COMMENT '联系人',
    phone         VARCHAR(20)           DEFAULT NULL COMMENT '手机号',
    wechat        VARCHAR(50)           DEFAULT NULL COMMENT '微信',
    source        VARCHAR(50)           DEFAULT NULL COMMENT '客户来源',
    level         VARCHAR(10)           DEFAULT NULL COMMENT '客户等级',
    status        VARCHAR(20)           DEFAULT NULL COMMENT '客户状态',
    remark        VARCHAR(500)          DEFAULT NULL COMMENT '备注',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_customer_name (customer_name),
    KEY idx_status (status),
    KEY idx_level (level),
    KEY idx_source (source)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户表';
