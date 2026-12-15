-- Synthetic demo data for AIKE CRM Community.
-- No real customers, contact details, prices or business records are included.
-- Demo password for both accounts: DemoAike#2026

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

INSERT INTO sys_user (id, username, password, real_name, role, status) VALUES
  (1, 'admin', '$2a$10$JamXW9e4aVuUrQXO.vH.K.vOfIopqdugEeGV5q.bl0KMZArdcej1C', 'Demo Admin', 'ADMIN', 1),
  (2, 'sales', '$2a$10$JamXW9e4aVuUrQXO.vH.K.vOfIopqdugEeGV5q.bl0KMZArdcej1C', 'Demo Sales', 'EMPLOYEE', 1);

-- Core/domestic customer records used by project, quotation, payment and follow-up pages.
INSERT INTO customer
  (id, customer_name, contact_name, phone, wechat, source, level, status, remark,
   business_type, country, email, website, public_contact_channel, pipeline_stage,
   email_status, owner_name, last_contact_at, normalized_email, normalized_company)
VALUES
  (1, 'Riverside Moto Lab', 'Alex Morgan', '000-0000-0001', 'demo-riverside',
   'demo', 'A', 'Active', 'Synthetic B2C customer for local demos.',
   'B2C', 'United Kingdom', 'alex@riverside.example', 'https://riverside.example',
   'demo contact form', 'QUALIFIED', 'CONTACTED', 'sales', NOW() - INTERVAL 2 DAY,
   'alex@riverside.example', 'riverside moto lab'),
  (2, 'Summit Design Studio', 'Jamie Chen', '000-0000-0002', 'demo-summit',
   'demo', 'B', 'Active', 'Synthetic B2C customer for local demos.',
   'B2C', 'Canada', 'jamie@summit.example', 'https://summit.example',
   'demo dealer page', 'QUOTED', 'CONTACTED', 'admin', NOW() - INTERVAL 5 DAY,
   'jamie@summit.example', 'summit design studio'),
  (3, 'Harbor Fleet Workshop', 'Taylor Reed', '000-0000-0003', 'demo-harbor',
   'demo', 'B', 'Active', 'Synthetic B2C customer for local demos.',
   'B2C', 'Australia', 'taylor@harbor.example', 'https://harbor.example',
   'demo form', 'LEAD', 'NOT_CONTACTED', 'sales', NULL,
   'taylor@harbor.example', 'harbor fleet workshop');

-- Overseas B2B customer records used by the B2B pipeline page.
INSERT INTO customer
  (id, customer_name, contact_name, phone, wechat, source, level, status, remark,
   business_type, country, email, website, public_contact_channel, pipeline_stage,
   email_status, owner_name, last_contact_at, normalized_email, normalized_company)
VALUES
  (4, 'Northstar Adventure Parts', 'Morgan Lee', '000-0000-0004', 'demo-northstar',
   'demo', 'A', 'Active', 'Synthetic B2B distributor for local demos.',
   'B2B', 'United Kingdom', 'morgan@northstar.example', 'https://northstar.example',
   'demo contact form', 'QUALIFIED', 'CONTACTED', 'sales', NOW() - INTERVAL 2 DAY,
   'morgan@northstar.example', 'northstar adventure parts'),
  (5, 'Alpine Moto Works', 'Casey Lin', '000-0000-0005', 'demo-alpine',
   'demo', 'B', 'Active', 'Synthetic B2B dealer for local demos.',
   'B2B', 'Canada', 'casey@alpine-moto.example', 'https://alpine-moto.example',
   'demo dealer page', 'QUOTED', 'CONTACTED', 'admin', NOW() - INTERVAL 5 DAY,
   'casey@alpine-moto.example', 'alpine moto works'),
  (6, 'Horizon Fleet Solutions', 'Jordan Patel', '000-0000-0006', 'demo-horizon',
   'demo', 'B', 'Prospect', 'Synthetic B2B fleet prospect for local demos.',
   'B2B', 'Australia', 'jordan@horizon-fleet.example', 'https://horizon-fleet.example',
   'demo form', 'LEAD', 'NOT_CONTACTED', 'sales', NULL,
   'jordan@horizon-fleet.example', 'horizon fleet solutions');

INSERT INTO project
  (id, customer_id, project_name, project_type, source, status, price, paid_amount, description, remark)
VALUES
  (1, 1, 'Navigation Mount Fitment Study', '结构设计', '线下介绍', '进行中', 4800.00, 2400.00,
   'Synthetic engineering project: bracket fitment study and drawing package.', 'Demo project'),
  (2, 2, 'Rear Rack Prototype Batch', '3D打印', '线下介绍', '待报价', 7600.00, 0.00,
   'Synthetic prototype project: rack prototype and fitment review.', 'Demo project'),
  (3, 3, 'Fleet Bracket Development', '机械设计', '其他', '已完成', 12500.00, 12500.00,
   'Synthetic completed project for dashboard history.', 'Demo project');

INSERT INTO quotation
  (id, customer_id, project_id, quotation_no, title, amount, tax_included, tax_rate, final_amount, status, description, remark)
VALUES
  (1, 1, 1, 'DEMO-Q-0001', 'Navigation Mount Engineering Quote', 4800.00, 0, 0.00, 4800.00,
   '已发送', 'Synthetic quotation for fitment study and drawing release.', 'Demo quotation'),
  (2, 2, 2, 'DEMO-Q-0002', 'Rear Rack Prototype Quote', 7600.00, 0, 0.00, 7600.00,
   '草稿', 'Synthetic quotation for prototype batch.', 'Demo quotation'),
  (3, 3, 3, 'DEMO-Q-0003', 'Fleet Bracket Development Quote', 12500.00, 0, 0.00, 12500.00,
   '已接受', 'Synthetic completed quotation.', 'Demo quotation');

INSERT INTO payment
  (id, customer_id, project_id, quotation_id, payment_no, amount, payment_method, status, payment_time, remark)
VALUES
  (1, 1, 1, 1, 'DEMO-P-0001', 2400.00, 'PayPal', '已收款', NOW() - INTERVAL 10 DAY, 'Synthetic deposit'),
  (2, 2, 2, 2, 'DEMO-P-0002', 0.00, '微信', '待确认', NULL, 'Synthetic pending payment'),
  (3, 3, 3, 3, 'DEMO-P-0003', 12500.00, 'PayPal', '已收款', NOW() - INTERVAL 30 DAY, 'Synthetic final payment');

INSERT INTO follow_record
  (id, customer_id, project_id, follow_type, content, next_follow_time, result, operator_name, remark)
VALUES
  (1, 1, 1, '邮件', 'Sent synthetic fitment questions and requested reference photos.', NOW() + INTERVAL 3 DAY,
   '待回复', 'sales', 'Demo follow-up'),
  (2, 2, 2, '电话', 'Reviewed synthetic prototype quantity and delivery assumptions.', NOW() + INTERVAL 7 DAY,
   '已沟通', 'admin', 'Demo follow-up'),
  (3, 3, 3, '微信', 'Collected synthetic project feedback for archive.', NULL,
   '已完成', 'sales', 'Demo follow-up');

INSERT INTO crm_product
  (id, sku, name, specification, unit, reference_price, moq, lead_days, active, document_url, remark)
VALUES
  (1, 'DEMO-NAV-001', 'Aluminum Navigation Bracket (Demo)', '6061-T6, black anodized, demo dimensions', '件', 35.00, 10, 15, 1, '', 'Synthetic product for demo only'),
  (2, 'DEMO-RACK-001', 'Rear Luggage Rack (Demo)', 'Steel tube, powder coated, demo dimensions', '件', 68.00, 10, 20, 1, '', 'Synthetic product for demo only');

INSERT INTO crm_quote_item
  (id, quotation_id, product_id, sku, product_name, specification, unit, quantity, unit_price, line_amount)
VALUES
  (1, 1, 1, 'DEMO-NAV-001', 'Aluminum Navigation Bracket (Demo)', '6061-T6, black anodized, demo dimensions', '件', 2, 2400.00, 4800.00),
  (2, 2, 2, 'DEMO-RACK-001', 'Rear Luggage Rack (Demo)', 'Steel tube, powder coated, demo dimensions', '件', 2, 3800.00, 7600.00);

SET FOREIGN_KEY_CHECKS = 1;
