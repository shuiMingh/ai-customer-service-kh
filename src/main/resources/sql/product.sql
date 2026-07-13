CREATE TABLE IF NOT EXISTS product (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(128) NOT NULL COMMENT '商品名称',
    category VARCHAR(64) NOT NULL COMMENT '商品分类',
    price DECIMAL(10,2) NOT NULL COMMENT '商品价格',
    stock INT NOT NULL DEFAULT 0 COMMENT '库存',
    description TEXT COMMENT '商品描述',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

INSERT INTO product (name, category, price, stock, description)
VALUES
    ('机械键盘', '电脑外设', 399.00, 20, '87键热插拔机械键盘，支持蓝牙与有线双模'),
    ('无线鼠标', '电脑外设', 129.00, 58, '轻量化办公鼠标，静音按键设计'),
    ('27寸显示器', '显示设备', 1499.00, 12, '2K分辨率，适合办公与轻度设计'),
    ('深海手机 X1', '手机数码', 2999.00, 18, '支持 IP68 级防尘防水，搭载 5000mAh 电池与 120Hz 屏幕');
