CREATE TABLE IF NOT EXISTS crm_quote_revision (
 quotation_id BIGINT NOT NULL,
 version INT NOT NULL,
 snapshot LONGTEXT NOT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY (quotation_id, version),
 CONSTRAINT fk_revision_quote FOREIGN KEY (quotation_id) REFERENCES quotation(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS crm_quote_confirmation (
 quotation_id BIGINT PRIMARY KEY,
 version INT NOT NULL,
 reference_note VARCHAR(500) NOT NULL,
 confirmed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_confirmation_revision FOREIGN KEY (quotation_id,version) REFERENCES crm_quote_revision(quotation_id,version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS crm_quote_payment_plan (
 quotation_id BIGINT PRIMARY KEY,
 deposit_amount DECIMAL(10,2) NOT NULL,
 deposit_due DATE NOT NULL,
 balance_due DATE NOT NULL,
 version INT NOT NULL DEFAULT 1,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_plan_confirmation FOREIGN KEY (quotation_id) REFERENCES crm_quote_confirmation(quotation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
