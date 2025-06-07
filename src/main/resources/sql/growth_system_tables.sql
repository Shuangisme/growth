-- 成长礼系统数据库表DDL
-- 基于JDK 17 + Spring Boot 3.1.5
-- 注意：total_points字段即为成长值，无需添加额外字段

-- 1. 成长礼任务表（核心业务表）
CREATE TABLE IF NOT EXISTS growth_gift_task (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    level_from TINYINT NOT NULL COMMENT '升级前等级',
    level_to TINYINT NOT NULL COMMENT '升级后等级',
    task_status TINYINT NOT NULL DEFAULT 0 COMMENT '任务状态: 0-未领取, 1-已领取, 2-已过期',
    gift_content TEXT COMMENT '成长礼内容(JSON格式)',
    expire_time DATETIME NOT NULL COMMENT '过期时间',
    claim_time DATETIME NULL COMMENT '领取时间',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    INDEX idx_user_id_status (user_id, task_status),
    INDEX idx_create_time (create_time),
    INDEX idx_expire_time (expire_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成长礼任务表';

-- 2. 提醒记录表（日志审计表）
CREATE TABLE IF NOT EXISTS reminder_record (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    reminder_type TINYINT NOT NULL COMMENT '提醒类型: 1-即时提醒, 2-三天提醒, 3-七天提醒, 4-最后一天提醒',
    reminder_channel TINYINT NOT NULL DEFAULT 1 COMMENT '提醒渠道: 1-站内信, 2-推送, 3-短信',
    reminder_status TINYINT NOT NULL DEFAULT 0 COMMENT '提醒状态: 0-待发送, 1-已发送, 2-发送失败',
    reminder_content TEXT COMMENT '提醒内容',
    scheduled_time DATETIME NOT NULL COMMENT '计划发送时间',
    sent_time DATETIME NULL COMMENT '实际发送时间',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    INDEX idx_task_id (task_id),
    INDEX idx_user_id_status (user_id, reminder_status),
    INDEX idx_scheduled_time (scheduled_time),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒记录表';

-- 3. 等级配置表
CREATE TABLE IF NOT EXISTS level_config (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    level TINYINT NOT NULL COMMENT '等级',
    level_name VARCHAR(32) NOT NULL COMMENT '等级名称',
    min_total_points INT NOT NULL COMMENT '最小总积分(成长值)',
    max_total_points INT NULL COMMENT '最大总积分(成长值，最高等级为NULL)',
    gift_config TEXT COMMENT '成长礼配置(JSON格式)',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE INDEX idx_level (level),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='等级配置表';

-- 4. 用户等级表
CREATE TABLE IF NOT EXISTS user_level (
    id VARCHAR(64) NOT NULL COMMENT '主键ID，使用UUID',
    user_id VARCHAR(32) NOT NULL COMMENT '用户ID',
    current_level INT NOT NULL COMMENT '当前等级',
    level_name VARCHAR(50) NOT NULL COMMENT '等级名称',
    total_points INT NOT NULL DEFAULT 0 COMMENT '总积分(成长值)',
    level_points INT NOT NULL DEFAULT 0 COMMENT '当前等级所需积分',
    next_level_points INT NULL COMMENT '下一等级所需积分',
    level_benefits TEXT COMMENT '等级权益(JSON格式)',
    level_achieve_time DATETIME NOT NULL COMMENT '等级达成时间',
    last_update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    INDEX idx_level (current_level),
    INDEX idx_points (total_points),
    INDEX idx_achieve_time (level_achieve_time),
    INDEX idx_update_time (last_update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户等级表';

-- 插入初始等级配置数据
INSERT INTO level_config (id, level, level_name, min_total_points, max_total_points, gift_config, create_time, update_time) VALUES
('1', 1, '普通会员', 0, 999, '{"points": 100, "coupons": [], "privileges": []}', NOW(), NOW()),
('2', 2, '银卡会员', 1000, 4999, '{"points": 500, "coupons": [{"type": "discount", "value": "5%"}], "privileges": ["priority_service"]}', NOW(), NOW()),
('3', 3, '金卡会员', 5000, 19999, '{"points": 1000, "coupons": [{"type": "discount", "value": "10%"}], "privileges": ["priority_service", "exclusive_products"]}', NOW(), NOW()),
('4', 4, '白金会员', 20000, 49999, '{"points": 2000, "coupons": [{"type": "discount", "value": "15%"}], "privileges": ["priority_service", "exclusive_products", "birthday_gift"]}', NOW(), NOW()),
('5', 5, '钻石会员', 50000, NULL, '{"points": 5000, "coupons": [{"type": "discount", "value": "20%"}], "privileges": ["priority_service", "exclusive_products", "birthday_gift", "dedicated_manager"]}', NOW(), NOW())
ON DUPLICATE KEY UPDATE
level_name = VALUES(level_name),
min_total_points = VALUES(min_total_points),
max_total_points = VALUES(max_total_points),
gift_config = VALUES(gift_config),
update_time = NOW(); 