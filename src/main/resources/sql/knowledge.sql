CREATE TABLE IF NOT EXISTS knowledge_document (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(128) NULL COMMENT '旧版知识标题',
    category VARCHAR(64) NULL COMMENT '旧版知识分类',
    product_name VARCHAR(128) NULL COMMENT '旧版关联商品名',
    keywords VARCHAR(255) NULL COMMENT '旧版关键字',
    content TEXT NULL COMMENT '旧版知识内容',
    file_name VARCHAR(255) NULL COMMENT '上传文件名',
    file_type VARCHAR(32) NULL COMMENT '文件类型',
    source_path VARCHAR(512) NULL COMMENT '本地存储路径',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识文档元数据表';

SET @add_file_name = (
    SELECT IF(
        EXISTS (
            SELECT 1
            FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = 'knowledge_document'
              AND column_name = 'file_name'
        ),
        'SELECT 1',
        'ALTER TABLE knowledge_document ADD COLUMN file_name VARCHAR(255) NULL COMMENT ''上传文件名'''
    )
);
PREPARE stmt FROM @add_file_name;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS user_file (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT 'Owner user id',
    file_name VARCHAR(255) NOT NULL COMMENT 'Original file name',
    file_type VARCHAR(32) NOT NULL COMMENT 'txt, md, markdown, or pdf',
    file_path VARCHAR(512) NOT NULL COMMENT 'Backend local file path',
    process_status VARCHAR(64) NULL COMMENT 'Document processing status',
    error_message VARCHAR(1024) NULL COMMENT 'Last processing error',
    page_count INT NULL COMMENT 'Detected page count',
    chunk_count INT NULL COMMENT 'Embedded chunk count',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
    update_time DATETIME NULL COMMENT 'Update time',
    KEY idx_user_file_user_id (user_id),
    KEY idx_user_file_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='User private knowledge files';

ALTER TABLE user_file
    ADD COLUMN IF NOT EXISTS process_status VARCHAR(64) NULL COMMENT 'Document processing status',
    ADD COLUMN IF NOT EXISTS error_message VARCHAR(1024) NULL COMMENT 'Last processing error',
    ADD COLUMN IF NOT EXISTS page_count INT NULL COMMENT 'Detected page count',
    ADD COLUMN IF NOT EXISTS chunk_count INT NULL COMMENT 'Embedded chunk count',
    ADD COLUMN IF NOT EXISTS update_time DATETIME NULL COMMENT 'Update time';

SET @add_file_type = (
    SELECT IF(
        EXISTS (
            SELECT 1
            FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = 'knowledge_document'
              AND column_name = 'file_type'
        ),
        'SELECT 1',
        'ALTER TABLE knowledge_document ADD COLUMN file_type VARCHAR(32) NULL COMMENT ''文件类型'''
    )
);
PREPARE stmt FROM @add_file_type;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @add_source_path = (
    SELECT IF(
        EXISTS (
            SELECT 1
            FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = 'knowledge_document'
              AND column_name = 'source_path'
        ),
        'SELECT 1',
        'ALTER TABLE knowledge_document ADD COLUMN source_path VARCHAR(512) NULL COMMENT ''本地存储路径'''
    )
);
PREPARE stmt FROM @add_source_path;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
