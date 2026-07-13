CREATE TABLE IF NOT EXISTS orders (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(64) NOT NULL COMMENT '订单号',
    user_id BIGINT NOT NULL COMMENT '下单用户ID',
    product_id BIGINT NULL COMMENT '商品ID',
    product_name VARCHAR(128) NOT NULL COMMENT '商品名称',
    quantity INT NOT NULL DEFAULT 1 COMMENT '购买数量',
    pay_amount DECIMAL(10,2) NOT NULL COMMENT '支付金额',
    order_status VARCHAR(32) NOT NULL COMMENT '订单状态',
    delivery_status VARCHAR(32) NOT NULL COMMENT '物流状态',
    logistics_no VARCHAR(64) NULL COMMENT '物流单号',
    estimated_delivery_time DATETIME NULL COMMENT '预计送达时间',
    refund_status VARCHAR(32) NULL COMMENT '退款状态',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_orders_order_no (order_no),
    KEY idx_orders_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

SET @add_product_id = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'product_id') = 0,
    'ALTER TABLE orders ADD COLUMN product_id BIGINT NULL COMMENT ''商品ID''',
    'SELECT 1'
);
PREPARE stmt_product_id FROM @add_product_id;
EXECUTE stmt_product_id;
DEALLOCATE PREPARE stmt_product_id;

SET @add_quantity = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'orders' AND COLUMN_NAME = 'quantity') = 0,
    'ALTER TABLE orders ADD COLUMN quantity INT NOT NULL DEFAULT 1 COMMENT ''购买数量''',
    'SELECT 1'
);
PREPARE stmt_quantity FROM @add_quantity;
EXECUTE stmt_quantity;
DEALLOCATE PREPARE stmt_quantity;

INSERT INTO orders (order_no, user_id, product_id, product_name, quantity, pay_amount, order_status, delivery_status, logistics_no, estimated_delivery_time, refund_status)
SELECT 'ORD202607080001', 1, (SELECT id FROM product WHERE name = '机械键盘' LIMIT 1), '机械键盘', 1, 399.00, 'SHIPPED', 'IN_TRANSIT', 'SF1234567890', DATE_ADD(NOW(), INTERVAL 1 DAY), 'NONE'
WHERE EXISTS (SELECT 1 FROM user WHERE id = 1)
  AND NOT EXISTS (SELECT 1 FROM orders WHERE order_no = 'ORD202607080001');

INSERT INTO orders (order_no, user_id, product_id, product_name, quantity, pay_amount, order_status, delivery_status, logistics_no, estimated_delivery_time, refund_status)
SELECT 'ORD202607080002', 1, (SELECT id FROM product WHERE name = '深海手机 X1' LIMIT 1), '深海手机 X1', 1, 2999.00, 'PAID', 'NOT_SHIPPED', NULL, NULL, 'NONE'
WHERE EXISTS (SELECT 1 FROM user WHERE id = 1)
  AND NOT EXISTS (SELECT 1 FROM orders WHERE order_no = 'ORD202607080002');
