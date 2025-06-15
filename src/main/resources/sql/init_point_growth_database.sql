-- ========================================
-- point_growth 数据库初始化脚本
-- 支持3亿用户的成长礼系统
-- 分表策略: 16个分片，使用userId.hashCode() % 16
-- @author JavaKing   VX： king_987_122
-- ========================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS point_growth
    DEFAULT CHARACTER SET utf8mb4 
    DEFAULT COLLATE utf8mb4_unicode_ci
    COMMENT '成长礼系统数据库';

USE point_growth;

-- ==================== 1. 等级配置表 ====================
-- 等级配置表（无需分表，数据量小且查询频繁）
CREATE TABLE IF NOT EXISTS level_config (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    level INT NOT NULL COMMENT '等级数值',
    level_name VARCHAR(50) NOT NULL COMMENT '等级名称',
    min_total_points INT NOT NULL COMMENT '最小成长值',
    max_total_points INT COMMENT '最大成长值，最高等级为NULL',
    gift_config JSON COMMENT '成长礼配置',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-启用，0-禁用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_level (level),
    KEY idx_points_range (min_total_points, max_total_points),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='等级配置表';

-- ==================== 2. 用户等级表（分16个分片） ====================
-- 用户等级表 - 分片0
CREATE TABLE IF NOT EXISTS user_level_0 (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    current_level INT NOT NULL DEFAULT 1 COMMENT '当前等级',
    level_name VARCHAR(50) COMMENT '等级名称',
    total_points INT NOT NULL DEFAULT 0 COMMENT '总成长值',
    current_month_points INT NOT NULL DEFAULT 0 COMMENT '当月成长值',
    level_points INT COMMENT '当前等级所需积分',
    next_level_points INT COMMENT '下一等级所需积分',
    level_benefits TEXT COMMENT '等级权益(JSON格式)',
    level_achieve_time DATETIME COMMENT '等级达成时间',
    last_upgrade_time DATETIME COMMENT '上次升级时间',
    last_update_time DATETIME COMMENT '最后更新时间',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-正常，0-冻结',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_level (current_level),
    KEY idx_total_points (total_points),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户等级表 - 分片0';

-- 创建剩余15个用户等级分片表
CREATE TABLE IF NOT EXISTS user_level_1 LIKE user_level_0;
ALTER TABLE user_level_1 COMMENT='用户等级表 - 分片1';

CREATE TABLE IF NOT EXISTS user_level_2 LIKE user_level_0;
ALTER TABLE user_level_2 COMMENT='用户等级表 - 分片2';

CREATE TABLE IF NOT EXISTS user_level_3 LIKE user_level_0;
ALTER TABLE user_level_3 COMMENT='用户等级表 - 分片3';

CREATE TABLE IF NOT EXISTS user_level_4 LIKE user_level_0;
ALTER TABLE user_level_4 COMMENT='用户等级表 - 分片4';

CREATE TABLE IF NOT EXISTS user_level_5 LIKE user_level_0;
ALTER TABLE user_level_5 COMMENT='用户等级表 - 分片5';

CREATE TABLE IF NOT EXISTS user_level_6 LIKE user_level_0;
ALTER TABLE user_level_6 COMMENT='用户等级表 - 分片6';

CREATE TABLE IF NOT EXISTS user_level_7 LIKE user_level_0;
ALTER TABLE user_level_7 COMMENT='用户等级表 - 分片7';

CREATE TABLE IF NOT EXISTS user_level_8 LIKE user_level_0;
ALTER TABLE user_level_8 COMMENT='用户等级表 - 分片8';

CREATE TABLE IF NOT EXISTS user_level_9 LIKE user_level_0;
ALTER TABLE user_level_9 COMMENT='用户等级表 - 分片9';

CREATE TABLE IF NOT EXISTS user_level_10 LIKE user_level_0;
ALTER TABLE user_level_10 COMMENT='用户等级表 - 分片10';

CREATE TABLE IF NOT EXISTS user_level_11 LIKE user_level_0;
ALTER TABLE user_level_11 COMMENT='用户等级表 - 分片11';

CREATE TABLE IF NOT EXISTS user_level_12 LIKE user_level_0;
ALTER TABLE user_level_12 COMMENT='用户等级表 - 分片12';

CREATE TABLE IF NOT EXISTS user_level_13 LIKE user_level_0;
ALTER TABLE user_level_13 COMMENT='用户等级表 - 分片13';

CREATE TABLE IF NOT EXISTS user_level_14 LIKE user_level_0;
ALTER TABLE user_level_14 COMMENT='用户等级表 - 分片14';

CREATE TABLE IF NOT EXISTS user_level_15 LIKE user_level_0;
ALTER TABLE user_level_15 COMMENT='用户等级表 - 分片15';

-- ==================== 3. 成长礼任务表（分16个分片） ====================
-- 成长礼任务表 - 分片0
CREATE TABLE IF NOT EXISTS growth_gift_task_0 (
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    from_level INT COMMENT '升级前等级',
    gift_level INT NOT NULL COMMENT '成长礼等级',
    upgrade_time DATETIME COMMENT '升级时间',
    expire_time DATETIME NOT NULL COMMENT '过期时间',
    task_status TINYINT NOT NULL DEFAULT 0 COMMENT '任务状态：0-待领取，1-已领取，2-已过期',
    gift_content TEXT COMMENT '成长礼内容(JSON格式)',
    receive_time DATETIME COMMENT '领取时间',
    remark VARCHAR(255) COMMENT '备注信息',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (task_id),
    KEY idx_user_id (user_id),
    KEY idx_user_level (user_id, gift_level),
    KEY idx_status_expire (task_status, expire_time),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成长礼任务表 - 分片0';

-- 创建剩余15个成长礼任务分片表
CREATE TABLE IF NOT EXISTS growth_gift_task_1 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_1 COMMENT='成长礼任务表 - 分片1';

CREATE TABLE IF NOT EXISTS growth_gift_task_2 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_2 COMMENT='成长礼任务表 - 分片2';

CREATE TABLE IF NOT EXISTS growth_gift_task_3 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_3 COMMENT='成长礼任务表 - 分片3';

CREATE TABLE IF NOT EXISTS growth_gift_task_4 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_4 COMMENT='成长礼任务表 - 分片4';

CREATE TABLE IF NOT EXISTS growth_gift_task_5 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_5 COMMENT='成长礼任务表 - 分片5';

CREATE TABLE IF NOT EXISTS growth_gift_task_6 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_6 COMMENT='成长礼任务表 - 分片6';

CREATE TABLE IF NOT EXISTS growth_gift_task_7 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_7 COMMENT='成长礼任务表 - 分片7';

CREATE TABLE IF NOT EXISTS growth_gift_task_8 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_8 COMMENT='成长礼任务表 - 分片8';

CREATE TABLE IF NOT EXISTS growth_gift_task_9 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_9 COMMENT='成长礼任务表 - 分片9';

CREATE TABLE IF NOT EXISTS growth_gift_task_10 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_10 COMMENT='成长礼任务表 - 分片10';

CREATE TABLE IF NOT EXISTS growth_gift_task_11 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_11 COMMENT='成长礼任务表 - 分片11';

CREATE TABLE IF NOT EXISTS growth_gift_task_12 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_12 COMMENT='成长礼任务表 - 分片12';

CREATE TABLE IF NOT EXISTS growth_gift_task_13 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_13 COMMENT='成长礼任务表 - 分片13';

CREATE TABLE IF NOT EXISTS growth_gift_task_14 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_14 COMMENT='成长礼任务表 - 分片14';

CREATE TABLE IF NOT EXISTS growth_gift_task_15 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_15 COMMENT='成长礼任务表 - 分片15';

-- ==================== 4. 提醒记录表（分16个分片） ====================
-- 提醒记录表 - 分片0
CREATE TABLE IF NOT EXISTS reminder_record_0 (
    id VARCHAR(64) NOT NULL COMMENT '记录ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    reminder_type TINYINT NOT NULL COMMENT '提醒类型：1-立即，2-3天后，3-7天后，4-15天后，5-25天后',
    remind_time DATETIME NOT NULL COMMENT '提醒时间',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0-待发送，1-已发送，2-发送失败，3-已取消',
    sent_time DATETIME COMMENT '发送时间',
    message_id VARCHAR(64) COMMENT '消息ID',
    retry_count INT DEFAULT 0 COMMENT '重试次数',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_task_id (task_id),
    KEY idx_user_id (user_id),
    KEY idx_remind_time_status (remind_time, status),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒记录表 - 分片0';

-- 创建剩余15个提醒记录分片表
CREATE TABLE IF NOT EXISTS reminder_record_1 LIKE reminder_record_0;
ALTER TABLE reminder_record_1 COMMENT='提醒记录表 - 分片1';

CREATE TABLE IF NOT EXISTS reminder_record_2 LIKE reminder_record_0;
ALTER TABLE reminder_record_2 COMMENT='提醒记录表 - 分片2';

CREATE TABLE IF NOT EXISTS reminder_record_3 LIKE reminder_record_0;
ALTER TABLE reminder_record_3 COMMENT='提醒记录表 - 分片3';

CREATE TABLE IF NOT EXISTS reminder_record_4 LIKE reminder_record_0;
ALTER TABLE reminder_record_4 COMMENT='提醒记录表 - 分片4';

CREATE TABLE IF NOT EXISTS reminder_record_5 LIKE reminder_record_0;
ALTER TABLE reminder_record_5 COMMENT='提醒记录表 - 分片5';

CREATE TABLE IF NOT EXISTS reminder_record_6 LIKE reminder_record_0;
ALTER TABLE reminder_record_6 COMMENT='提醒记录表 - 分片6';

CREATE TABLE IF NOT EXISTS reminder_record_7 LIKE reminder_record_0;
ALTER TABLE reminder_record_7 COMMENT='提醒记录表 - 分片7';

CREATE TABLE IF NOT EXISTS reminder_record_8 LIKE reminder_record_0;
ALTER TABLE reminder_record_8 COMMENT='提醒记录表 - 分片8';

CREATE TABLE IF NOT EXISTS reminder_record_9 LIKE reminder_record_0;
ALTER TABLE reminder_record_9 COMMENT='提醒记录表 - 分片9';

CREATE TABLE IF NOT EXISTS reminder_record_10 LIKE reminder_record_0;
ALTER TABLE reminder_record_10 COMMENT='提醒记录表 - 分片10';

CREATE TABLE IF NOT EXISTS reminder_record_11 LIKE reminder_record_0;
ALTER TABLE reminder_record_11 COMMENT='提醒记录表 - 分片11';

CREATE TABLE IF NOT EXISTS reminder_record_12 LIKE reminder_record_0;
ALTER TABLE reminder_record_12 COMMENT='提醒记录表 - 分片12';

CREATE TABLE IF NOT EXISTS reminder_record_13 LIKE reminder_record_0;
ALTER TABLE reminder_record_13 COMMENT='提醒记录表 - 分片13';

CREATE TABLE IF NOT EXISTS reminder_record_14 LIKE reminder_record_0;
ALTER TABLE reminder_record_14 COMMENT='提醒记录表 - 分片14';

CREATE TABLE IF NOT EXISTS reminder_record_15 LIKE reminder_record_0;
ALTER TABLE reminder_record_15 COMMENT='提醒记录表 - 分片15';

-- ==================== 5. 初始化基础配置数据 ====================

-- 插入会员等级配置
INSERT INTO level_config (id, level, level_name, min_total_points, max_total_points, gift_config, status, create_time, update_time) VALUES
('level_001', 1, '青铜会员', 0, 999, '{
    "giftType": "BRONZE",
    "description": "青铜会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 100, "description": "100积分奖励"},
        {"type": "COUPON", "code": "BRONZE_WELCOME", "description": "新手优惠券"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为青铜会员！点击领取专属成长礼",
            "day3": "您的青铜会员成长礼还有27天过期，记得领取哦",
            "day7": "您的青铜会员成长礼还有23天过期，不要错过",
            "day15": "您的青铜会员成长礼还有15天过期，快来领取",
            "day25": "您的青铜会员成长礼还有5天过期，最后提醒"
        }
    }
}', 1, NOW(), NOW()),

('level_002', 2, '白银会员', 1000, 4999, '{
    "giftType": "SILVER",
    "description": "白银会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 300, "description": "300积分奖励"},
        {"type": "COUPON", "code": "SILVER_EXCLUSIVE", "description": "白银专享优惠券"},
        {"type": "PRIVILEGE", "code": "FREE_SHIPPING", "description": "包邮特权"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为白银会员！点击领取丰厚成长礼",
            "day3": "您的白银会员成长礼还有27天过期，内含300积分",
            "day7": "您的白银会员成长礼还有23天过期，包邮特权等您领取",
            "day15": "您的白银会员成长礼还有15天过期，不要错过丰厚奖励",
            "day25": "您的白银会员成长礼还有5天过期，最后机会"
        }
    }
}', 1, NOW(), NOW()),

('level_003', 3, '黄金会员', 5000, 19999, '{
    "giftType": "GOLD",
    "description": "黄金会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 800, "description": "800积分奖励"},
        {"type": "COUPON", "code": "GOLD_PREMIUM", "description": "黄金尊享优惠券"},
        {"type": "PRIVILEGE", "code": "PRIORITY_SERVICE", "description": "优先客服特权"},
        {"type": "GIFT", "code": "GOLD_GIFT_BOX", "description": "黄金会员专属礼盒"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为黄金会员！点击领取豪华成长礼",
            "day3": "您的黄金会员成长礼还有27天过期，内含800积分和专属礼盒",
            "day7": "您的黄金会员成长礼还有23天过期，优先客服特权等您激活",
            "day15": "您的黄金会员成长礼还有15天过期，豪华奖励不容错过",
            "day25": "您的黄金会员成长礼还有5天过期，珍贵奖励即将过期"
        }
    }
}', 1, NOW(), NOW()),

('level_004', 4, '铂金会员', 20000, 99999, '{
    "giftType": "PLATINUM",
    "description": "铂金会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 2000, "description": "2000积分奖励"},
        {"type": "COUPON", "code": "PLATINUM_VIP", "description": "铂金VIP优惠券"},
        {"type": "PRIVILEGE", "code": "VIP_SERVICE", "description": "VIP专属客服"},
        {"type": "PRIVILEGE", "code": "BIRTHDAY_GIFT", "description": "生日专属礼品"},
        {"type": "GIFT", "code": "PLATINUM_GIFT_BOX", "description": "铂金会员限量礼盒"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为铂金会员！点击领取顶级成长礼",
            "day3": "您的铂金会员成长礼还有27天过期，内含2000积分和限量礼盒",
            "day7": "您的铂金会员成长礼还有23天过期，VIP专属服务等您体验",
            "day15": "您的铂金会员成长礼还有15天过期，顶级奖励即将失效",
            "day25": "您的铂金会员成长礼还有5天过期，限量礼盒即将错过"
        }
    }
}', 1, NOW(), NOW()),

('level_005', 5, '黑钻会员', 100000, NULL, '{
    "giftType": "DIAMOND",
    "description": "黑钻会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 5000, "description": "5000积分奖励"},
        {"type": "COUPON", "code": "DIAMOND_SUPREME", "description": "黑钻至尊优惠券"},
        {"type": "PRIVILEGE", "code": "EXCLUSIVE_SERVICE", "description": "专属客户经理"},
        {"type": "PRIVILEGE", "code": "ANNUAL_GIFT", "description": "年度专属大礼"},
        {"type": "PRIVILEGE", "code": "CUSTOM_SERVICE", "description": "定制化服务"},
        {"type": "GIFT", "code": "DIAMOND_COLLECTION", "description": "黑钻典藏限定版"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜成为黑钻会员！点击领取至尊成长礼",
            "day3": "您的黑钻会员成长礼还有27天过期，内含5000积分和典藏限定版",
            "day7": "您的黑钻会员成长礼还有23天过期，专属客户经理为您服务",
            "day15": "您的黑钻会员成长礼还有15天过期，至尊奖励不容错过",
            "day25": "您的黑钻会员成长礼还有5天过期，典藏限定版即将失效"
        }
    }
}', 1, NOW(), NOW());

-- ==================== 6. 初始化系统数据完成 ====================

SELECT 'point_growth数据库初始化完成' AS result;
SELECT '共创建了48个分片表（user_level_0-15, growth_gift_task_0-15, reminder_record_0-15）' AS shard_info;
SELECT '初始化了5个等级配置（青铜、白银、黄金、铂金、黑钻）' AS level_info;
SELECT '支持3亿用户，每天2000积分上限，避免一次升级多级的情况' AS capacity_info; 
-- point_growth 数据库初始化脚本
-- 支持3亿用户的成长礼系统
-- 分表策略: 16个分片，使用userId.hashCode() % 16
-- @author JavaKing   VX： king_987_122
-- ========================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS point_growth
    DEFAULT CHARACTER SET utf8mb4 
    DEFAULT COLLATE utf8mb4_unicode_ci
    COMMENT '成长礼系统数据库';

USE point_growth;

-- ==================== 1. 等级配置表 ====================
-- 等级配置表（无需分表，数据量小且查询频繁）
CREATE TABLE IF NOT EXISTS level_config (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    level INT NOT NULL COMMENT '等级数值',
    level_name VARCHAR(50) NOT NULL COMMENT '等级名称',
    min_total_points INT NOT NULL COMMENT '最小成长值',
    max_total_points INT COMMENT '最大成长值，最高等级为NULL',
    gift_config JSON COMMENT '成长礼配置',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-启用，0-禁用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_level (level),
    KEY idx_points_range (min_total_points, max_total_points),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='等级配置表';

-- ==================== 2. 用户等级表（分16个分片） ====================
-- 用户等级表 - 分片0
CREATE TABLE IF NOT EXISTS user_level_0 (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    current_level INT NOT NULL DEFAULT 1 COMMENT '当前等级',
    level_name VARCHAR(50) COMMENT '等级名称',
    total_points INT NOT NULL DEFAULT 0 COMMENT '总成长值',
    current_month_points INT NOT NULL DEFAULT 0 COMMENT '当月成长值',
    level_points INT COMMENT '当前等级所需积分',
    next_level_points INT COMMENT '下一等级所需积分',
    level_benefits TEXT COMMENT '等级权益(JSON格式)',
    level_achieve_time DATETIME COMMENT '等级达成时间',
    last_upgrade_time DATETIME COMMENT '上次升级时间',
    last_update_time DATETIME COMMENT '最后更新时间',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-正常，0-冻结',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_level (current_level),
    KEY idx_total_points (total_points),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户等级表 - 分片0';

-- 创建剩余15个用户等级分片表
CREATE TABLE IF NOT EXISTS user_level_1 LIKE user_level_0;
ALTER TABLE user_level_1 COMMENT='用户等级表 - 分片1';

CREATE TABLE IF NOT EXISTS user_level_2 LIKE user_level_0;
ALTER TABLE user_level_2 COMMENT='用户等级表 - 分片2';

CREATE TABLE IF NOT EXISTS user_level_3 LIKE user_level_0;
ALTER TABLE user_level_3 COMMENT='用户等级表 - 分片3';

CREATE TABLE IF NOT EXISTS user_level_4 LIKE user_level_0;
ALTER TABLE user_level_4 COMMENT='用户等级表 - 分片4';

CREATE TABLE IF NOT EXISTS user_level_5 LIKE user_level_0;
ALTER TABLE user_level_5 COMMENT='用户等级表 - 分片5';

CREATE TABLE IF NOT EXISTS user_level_6 LIKE user_level_0;
ALTER TABLE user_level_6 COMMENT='用户等级表 - 分片6';

CREATE TABLE IF NOT EXISTS user_level_7 LIKE user_level_0;
ALTER TABLE user_level_7 COMMENT='用户等级表 - 分片7';

CREATE TABLE IF NOT EXISTS user_level_8 LIKE user_level_0;
ALTER TABLE user_level_8 COMMENT='用户等级表 - 分片8';

CREATE TABLE IF NOT EXISTS user_level_9 LIKE user_level_0;
ALTER TABLE user_level_9 COMMENT='用户等级表 - 分片9';

CREATE TABLE IF NOT EXISTS user_level_10 LIKE user_level_0;
ALTER TABLE user_level_10 COMMENT='用户等级表 - 分片10';

CREATE TABLE IF NOT EXISTS user_level_11 LIKE user_level_0;
ALTER TABLE user_level_11 COMMENT='用户等级表 - 分片11';

CREATE TABLE IF NOT EXISTS user_level_12 LIKE user_level_0;
ALTER TABLE user_level_12 COMMENT='用户等级表 - 分片12';

CREATE TABLE IF NOT EXISTS user_level_13 LIKE user_level_0;
ALTER TABLE user_level_13 COMMENT='用户等级表 - 分片13';

CREATE TABLE IF NOT EXISTS user_level_14 LIKE user_level_0;
ALTER TABLE user_level_14 COMMENT='用户等级表 - 分片14';

CREATE TABLE IF NOT EXISTS user_level_15 LIKE user_level_0;
ALTER TABLE user_level_15 COMMENT='用户等级表 - 分片15';

-- ==================== 3. 成长礼任务表（分16个分片） ====================
-- 成长礼任务表 - 分片0
CREATE TABLE IF NOT EXISTS growth_gift_task_0 (
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    from_level INT COMMENT '升级前等级',
    gift_level INT NOT NULL COMMENT '成长礼等级',
    upgrade_time DATETIME COMMENT '升级时间',
    expire_time DATETIME NOT NULL COMMENT '过期时间',
    task_status TINYINT NOT NULL DEFAULT 0 COMMENT '任务状态：0-待领取，1-已领取，2-已过期',
    gift_content TEXT COMMENT '成长礼内容(JSON格式)',
    receive_time DATETIME COMMENT '领取时间',
    remark VARCHAR(255) COMMENT '备注信息',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (task_id),
    KEY idx_user_id (user_id),
    KEY idx_user_level (user_id, gift_level),
    KEY idx_status_expire (task_status, expire_time),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成长礼任务表 - 分片0';

-- 创建剩余15个成长礼任务分片表
CREATE TABLE IF NOT EXISTS growth_gift_task_1 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_1 COMMENT='成长礼任务表 - 分片1';

CREATE TABLE IF NOT EXISTS growth_gift_task_2 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_2 COMMENT='成长礼任务表 - 分片2';

CREATE TABLE IF NOT EXISTS growth_gift_task_3 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_3 COMMENT='成长礼任务表 - 分片3';

CREATE TABLE IF NOT EXISTS growth_gift_task_4 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_4 COMMENT='成长礼任务表 - 分片4';

CREATE TABLE IF NOT EXISTS growth_gift_task_5 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_5 COMMENT='成长礼任务表 - 分片5';

CREATE TABLE IF NOT EXISTS growth_gift_task_6 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_6 COMMENT='成长礼任务表 - 分片6';

CREATE TABLE IF NOT EXISTS growth_gift_task_7 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_7 COMMENT='成长礼任务表 - 分片7';

CREATE TABLE IF NOT EXISTS growth_gift_task_8 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_8 COMMENT='成长礼任务表 - 分片8';

CREATE TABLE IF NOT EXISTS growth_gift_task_9 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_9 COMMENT='成长礼任务表 - 分片9';

CREATE TABLE IF NOT EXISTS growth_gift_task_10 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_10 COMMENT='成长礼任务表 - 分片10';

CREATE TABLE IF NOT EXISTS growth_gift_task_11 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_11 COMMENT='成长礼任务表 - 分片11';

CREATE TABLE IF NOT EXISTS growth_gift_task_12 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_12 COMMENT='成长礼任务表 - 分片12';

CREATE TABLE IF NOT EXISTS growth_gift_task_13 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_13 COMMENT='成长礼任务表 - 分片13';

CREATE TABLE IF NOT EXISTS growth_gift_task_14 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_14 COMMENT='成长礼任务表 - 分片14';

CREATE TABLE IF NOT EXISTS growth_gift_task_15 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_15 COMMENT='成长礼任务表 - 分片15';

-- ==================== 4. 提醒记录表（分16个分片） ====================
-- 提醒记录表 - 分片0
CREATE TABLE IF NOT EXISTS reminder_record_0 (
    id VARCHAR(64) NOT NULL COMMENT '记录ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    reminder_type TINYINT NOT NULL COMMENT '提醒类型：1-立即，2-3天后，3-7天后，4-15天后，5-25天后',
    remind_time DATETIME NOT NULL COMMENT '提醒时间',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0-待发送，1-已发送，2-发送失败，3-已取消',
    sent_time DATETIME COMMENT '发送时间',
    message_id VARCHAR(64) COMMENT '消息ID',
    retry_count INT DEFAULT 0 COMMENT '重试次数',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_task_id (task_id),
    KEY idx_user_id (user_id),
    KEY idx_remind_time_status (remind_time, status),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒记录表 - 分片0';

-- 创建剩余15个提醒记录分片表
CREATE TABLE IF NOT EXISTS reminder_record_1 LIKE reminder_record_0;
ALTER TABLE reminder_record_1 COMMENT='提醒记录表 - 分片1';

CREATE TABLE IF NOT EXISTS reminder_record_2 LIKE reminder_record_0;
ALTER TABLE reminder_record_2 COMMENT='提醒记录表 - 分片2';

CREATE TABLE IF NOT EXISTS reminder_record_3 LIKE reminder_record_0;
ALTER TABLE reminder_record_3 COMMENT='提醒记录表 - 分片3';

CREATE TABLE IF NOT EXISTS reminder_record_4 LIKE reminder_record_0;
ALTER TABLE reminder_record_4 COMMENT='提醒记录表 - 分片4';

CREATE TABLE IF NOT EXISTS reminder_record_5 LIKE reminder_record_0;
ALTER TABLE reminder_record_5 COMMENT='提醒记录表 - 分片5';

CREATE TABLE IF NOT EXISTS reminder_record_6 LIKE reminder_record_0;
ALTER TABLE reminder_record_6 COMMENT='提醒记录表 - 分片6';

CREATE TABLE IF NOT EXISTS reminder_record_7 LIKE reminder_record_0;
ALTER TABLE reminder_record_7 COMMENT='提醒记录表 - 分片7';

CREATE TABLE IF NOT EXISTS reminder_record_8 LIKE reminder_record_0;
ALTER TABLE reminder_record_8 COMMENT='提醒记录表 - 分片8';

CREATE TABLE IF NOT EXISTS reminder_record_9 LIKE reminder_record_0;
ALTER TABLE reminder_record_9 COMMENT='提醒记录表 - 分片9';

CREATE TABLE IF NOT EXISTS reminder_record_10 LIKE reminder_record_0;
ALTER TABLE reminder_record_10 COMMENT='提醒记录表 - 分片10';

CREATE TABLE IF NOT EXISTS reminder_record_11 LIKE reminder_record_0;
ALTER TABLE reminder_record_11 COMMENT='提醒记录表 - 分片11';

CREATE TABLE IF NOT EXISTS reminder_record_12 LIKE reminder_record_0;
ALTER TABLE reminder_record_12 COMMENT='提醒记录表 - 分片12';

CREATE TABLE IF NOT EXISTS reminder_record_13 LIKE reminder_record_0;
ALTER TABLE reminder_record_13 COMMENT='提醒记录表 - 分片13';

CREATE TABLE IF NOT EXISTS reminder_record_14 LIKE reminder_record_0;
ALTER TABLE reminder_record_14 COMMENT='提醒记录表 - 分片14';

CREATE TABLE IF NOT EXISTS reminder_record_15 LIKE reminder_record_0;
ALTER TABLE reminder_record_15 COMMENT='提醒记录表 - 分片15';

-- ==================== 5. 初始化基础配置数据 ====================

-- 插入会员等级配置
INSERT INTO level_config (id, level, level_name, min_total_points, max_total_points, gift_config, status, create_time, update_time) VALUES
('level_001', 1, '青铜会员', 0, 999, '{
    "giftType": "BRONZE",
    "description": "青铜会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 100, "description": "100积分奖励"},
        {"type": "COUPON", "code": "BRONZE_WELCOME", "description": "新手优惠券"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为青铜会员！点击领取专属成长礼",
            "day3": "您的青铜会员成长礼还有27天过期，记得领取哦",
            "day7": "您的青铜会员成长礼还有23天过期，不要错过",
            "day15": "您的青铜会员成长礼还有15天过期，快来领取",
            "day25": "您的青铜会员成长礼还有5天过期，最后提醒"
        }
    }
}', 1, NOW(), NOW()),

('level_002', 2, '白银会员', 1000, 4999, '{
    "giftType": "SILVER",
    "description": "白银会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 300, "description": "300积分奖励"},
        {"type": "COUPON", "code": "SILVER_EXCLUSIVE", "description": "白银专享优惠券"},
        {"type": "PRIVILEGE", "code": "FREE_SHIPPING", "description": "包邮特权"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为白银会员！点击领取丰厚成长礼",
            "day3": "您的白银会员成长礼还有27天过期，内含300积分",
            "day7": "您的白银会员成长礼还有23天过期，包邮特权等您领取",
            "day15": "您的白银会员成长礼还有15天过期，不要错过丰厚奖励",
            "day25": "您的白银会员成长礼还有5天过期，最后机会"
        }
    }
}', 1, NOW(), NOW()),

('level_003', 3, '黄金会员', 5000, 19999, '{
    "giftType": "GOLD",
    "description": "黄金会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 800, "description": "800积分奖励"},
        {"type": "COUPON", "code": "GOLD_PREMIUM", "description": "黄金尊享优惠券"},
        {"type": "PRIVILEGE", "code": "PRIORITY_SERVICE", "description": "优先客服特权"},
        {"type": "GIFT", "code": "GOLD_GIFT_BOX", "description": "黄金会员专属礼盒"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为黄金会员！点击领取豪华成长礼",
            "day3": "您的黄金会员成长礼还有27天过期，内含800积分和专属礼盒",
            "day7": "您的黄金会员成长礼还有23天过期，优先客服特权等您激活",
            "day15": "您的黄金会员成长礼还有15天过期，豪华奖励不容错过",
            "day25": "您的黄金会员成长礼还有5天过期，珍贵奖励即将过期"
        }
    }
}', 1, NOW(), NOW()),

('level_004', 4, '铂金会员', 20000, 99999, '{
    "giftType": "PLATINUM",
    "description": "铂金会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 2000, "description": "2000积分奖励"},
        {"type": "COUPON", "code": "PLATINUM_VIP", "description": "铂金VIP优惠券"},
        {"type": "PRIVILEGE", "code": "VIP_SERVICE", "description": "VIP专属客服"},
        {"type": "PRIVILEGE", "code": "BIRTHDAY_GIFT", "description": "生日专属礼品"},
        {"type": "GIFT", "code": "PLATINUM_GIFT_BOX", "description": "铂金会员限量礼盒"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为铂金会员！点击领取顶级成长礼",
            "day3": "您的铂金会员成长礼还有27天过期，内含2000积分和限量礼盒",
            "day7": "您的铂金会员成长礼还有23天过期，VIP专属服务等您体验",
            "day15": "您的铂金会员成长礼还有15天过期，顶级奖励即将失效",
            "day25": "您的铂金会员成长礼还有5天过期，限量礼盒即将错过"
        }
    }
}', 1, NOW(), NOW()),

('level_005', 5, '黑钻会员', 100000, NULL, '{
    "giftType": "DIAMOND",
    "description": "黑钻会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 5000, "description": "5000积分奖励"},
        {"type": "COUPON", "code": "DIAMOND_SUPREME", "description": "黑钻至尊优惠券"},
        {"type": "PRIVILEGE", "code": "EXCLUSIVE_SERVICE", "description": "专属客户经理"},
        {"type": "PRIVILEGE", "code": "ANNUAL_GIFT", "description": "年度专属大礼"},
        {"type": "PRIVILEGE", "code": "CUSTOM_SERVICE", "description": "定制化服务"},
        {"type": "GIFT", "code": "DIAMOND_COLLECTION", "description": "黑钻典藏限定版"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜成为黑钻会员！点击领取至尊成长礼",
            "day3": "您的黑钻会员成长礼还有27天过期，内含5000积分和典藏限定版",
            "day7": "您的黑钻会员成长礼还有23天过期，专属客户经理为您服务",
            "day15": "您的黑钻会员成长礼还有15天过期，至尊奖励不容错过",
            "day25": "您的黑钻会员成长礼还有5天过期，典藏限定版即将失效"
        }
    }
}', 1, NOW(), NOW());

-- ==================== 6. 初始化系统数据完成 ====================

SELECT 'point_growth数据库初始化完成' AS result;
SELECT '共创建了48个分片表（user_level_0-15, growth_gift_task_0-15, reminder_record_0-15）' AS shard_info;
SELECT '初始化了5个等级配置（青铜、白银、黄金、铂金、黑钻）' AS level_info;
SELECT '支持3亿用户，每天2000积分上限，避免一次升级多级的情况' AS capacity_info; 
-- point_growth 数据库初始化脚本
-- 支持3亿用户的成长礼系统
-- 分表策略: 16个分片，使用userId.hashCode() % 16
-- @author JavaKing   VX： king_987_122
-- ========================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS point_growth
    DEFAULT CHARACTER SET utf8mb4 
    DEFAULT COLLATE utf8mb4_unicode_ci
    COMMENT '成长礼系统数据库';

USE point_growth;

-- ==================== 1. 等级配置表 ====================
-- 等级配置表（无需分表，数据量小且查询频繁）
CREATE TABLE IF NOT EXISTS level_config (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    level INT NOT NULL COMMENT '等级数值',
    level_name VARCHAR(50) NOT NULL COMMENT '等级名称',
    min_total_points INT NOT NULL COMMENT '最小成长值',
    max_total_points INT COMMENT '最大成长值，最高等级为NULL',
    gift_config JSON COMMENT '成长礼配置',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-启用，0-禁用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_level (level),
    KEY idx_points_range (min_total_points, max_total_points),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='等级配置表';

-- ==================== 2. 用户等级表（分16个分片） ====================
-- 用户等级表 - 分片0
CREATE TABLE IF NOT EXISTS user_level_0 (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    current_level INT NOT NULL DEFAULT 1 COMMENT '当前等级',
    level_name VARCHAR(50) COMMENT '等级名称',
    total_points INT NOT NULL DEFAULT 0 COMMENT '总成长值',
    current_month_points INT NOT NULL DEFAULT 0 COMMENT '当月成长值',
    level_points INT COMMENT '当前等级所需积分',
    next_level_points INT COMMENT '下一等级所需积分',
    level_benefits TEXT COMMENT '等级权益(JSON格式)',
    level_achieve_time DATETIME COMMENT '等级达成时间',
    last_upgrade_time DATETIME COMMENT '上次升级时间',
    last_update_time DATETIME COMMENT '最后更新时间',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-正常，0-冻结',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_level (current_level),
    KEY idx_total_points (total_points),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户等级表 - 分片0';

-- 创建剩余15个用户等级分片表
CREATE TABLE IF NOT EXISTS user_level_1 LIKE user_level_0;
ALTER TABLE user_level_1 COMMENT='用户等级表 - 分片1';

CREATE TABLE IF NOT EXISTS user_level_2 LIKE user_level_0;
ALTER TABLE user_level_2 COMMENT='用户等级表 - 分片2';

CREATE TABLE IF NOT EXISTS user_level_3 LIKE user_level_0;
ALTER TABLE user_level_3 COMMENT='用户等级表 - 分片3';

CREATE TABLE IF NOT EXISTS user_level_4 LIKE user_level_0;
ALTER TABLE user_level_4 COMMENT='用户等级表 - 分片4';

CREATE TABLE IF NOT EXISTS user_level_5 LIKE user_level_0;
ALTER TABLE user_level_5 COMMENT='用户等级表 - 分片5';

CREATE TABLE IF NOT EXISTS user_level_6 LIKE user_level_0;
ALTER TABLE user_level_6 COMMENT='用户等级表 - 分片6';

CREATE TABLE IF NOT EXISTS user_level_7 LIKE user_level_0;
ALTER TABLE user_level_7 COMMENT='用户等级表 - 分片7';

CREATE TABLE IF NOT EXISTS user_level_8 LIKE user_level_0;
ALTER TABLE user_level_8 COMMENT='用户等级表 - 分片8';

CREATE TABLE IF NOT EXISTS user_level_9 LIKE user_level_0;
ALTER TABLE user_level_9 COMMENT='用户等级表 - 分片9';

CREATE TABLE IF NOT EXISTS user_level_10 LIKE user_level_0;
ALTER TABLE user_level_10 COMMENT='用户等级表 - 分片10';

CREATE TABLE IF NOT EXISTS user_level_11 LIKE user_level_0;
ALTER TABLE user_level_11 COMMENT='用户等级表 - 分片11';

CREATE TABLE IF NOT EXISTS user_level_12 LIKE user_level_0;
ALTER TABLE user_level_12 COMMENT='用户等级表 - 分片12';

CREATE TABLE IF NOT EXISTS user_level_13 LIKE user_level_0;
ALTER TABLE user_level_13 COMMENT='用户等级表 - 分片13';

CREATE TABLE IF NOT EXISTS user_level_14 LIKE user_level_0;
ALTER TABLE user_level_14 COMMENT='用户等级表 - 分片14';

CREATE TABLE IF NOT EXISTS user_level_15 LIKE user_level_0;
ALTER TABLE user_level_15 COMMENT='用户等级表 - 分片15';

-- ==================== 3. 成长礼任务表（分16个分片） ====================
-- 成长礼任务表 - 分片0
CREATE TABLE IF NOT EXISTS growth_gift_task_0 (
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    from_level INT COMMENT '升级前等级',
    gift_level INT NOT NULL COMMENT '成长礼等级',
    upgrade_time DATETIME COMMENT '升级时间',
    expire_time DATETIME NOT NULL COMMENT '过期时间',
    task_status TINYINT NOT NULL DEFAULT 0 COMMENT '任务状态：0-待领取，1-已领取，2-已过期',
    gift_content TEXT COMMENT '成长礼内容(JSON格式)',
    receive_time DATETIME COMMENT '领取时间',
    remark VARCHAR(255) COMMENT '备注信息',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (task_id),
    KEY idx_user_id (user_id),
    KEY idx_user_level (user_id, gift_level),
    KEY idx_status_expire (task_status, expire_time),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成长礼任务表 - 分片0';

-- 创建剩余15个成长礼任务分片表
CREATE TABLE IF NOT EXISTS growth_gift_task_1 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_1 COMMENT='成长礼任务表 - 分片1';

CREATE TABLE IF NOT EXISTS growth_gift_task_2 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_2 COMMENT='成长礼任务表 - 分片2';

CREATE TABLE IF NOT EXISTS growth_gift_task_3 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_3 COMMENT='成长礼任务表 - 分片3';

CREATE TABLE IF NOT EXISTS growth_gift_task_4 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_4 COMMENT='成长礼任务表 - 分片4';

CREATE TABLE IF NOT EXISTS growth_gift_task_5 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_5 COMMENT='成长礼任务表 - 分片5';

CREATE TABLE IF NOT EXISTS growth_gift_task_6 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_6 COMMENT='成长礼任务表 - 分片6';

CREATE TABLE IF NOT EXISTS growth_gift_task_7 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_7 COMMENT='成长礼任务表 - 分片7';

CREATE TABLE IF NOT EXISTS growth_gift_task_8 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_8 COMMENT='成长礼任务表 - 分片8';

CREATE TABLE IF NOT EXISTS growth_gift_task_9 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_9 COMMENT='成长礼任务表 - 分片9';

CREATE TABLE IF NOT EXISTS growth_gift_task_10 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_10 COMMENT='成长礼任务表 - 分片10';

CREATE TABLE IF NOT EXISTS growth_gift_task_11 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_11 COMMENT='成长礼任务表 - 分片11';

CREATE TABLE IF NOT EXISTS growth_gift_task_12 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_12 COMMENT='成长礼任务表 - 分片12';

CREATE TABLE IF NOT EXISTS growth_gift_task_13 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_13 COMMENT='成长礼任务表 - 分片13';

CREATE TABLE IF NOT EXISTS growth_gift_task_14 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_14 COMMENT='成长礼任务表 - 分片14';

CREATE TABLE IF NOT EXISTS growth_gift_task_15 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_15 COMMENT='成长礼任务表 - 分片15';

-- ==================== 4. 提醒记录表（分16个分片） ====================
-- 提醒记录表 - 分片0
CREATE TABLE IF NOT EXISTS reminder_record_0 (
    id VARCHAR(64) NOT NULL COMMENT '记录ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    reminder_type TINYINT NOT NULL COMMENT '提醒类型：1-立即，2-3天后，3-7天后，4-15天后，5-25天后',
    remind_time DATETIME NOT NULL COMMENT '提醒时间',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0-待发送，1-已发送，2-发送失败，3-已取消',
    sent_time DATETIME COMMENT '发送时间',
    message_id VARCHAR(64) COMMENT '消息ID',
    retry_count INT DEFAULT 0 COMMENT '重试次数',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_task_id (task_id),
    KEY idx_user_id (user_id),
    KEY idx_remind_time_status (remind_time, status),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒记录表 - 分片0';

-- 创建剩余15个提醒记录分片表
CREATE TABLE IF NOT EXISTS reminder_record_1 LIKE reminder_record_0;
ALTER TABLE reminder_record_1 COMMENT='提醒记录表 - 分片1';

CREATE TABLE IF NOT EXISTS reminder_record_2 LIKE reminder_record_0;
ALTER TABLE reminder_record_2 COMMENT='提醒记录表 - 分片2';

CREATE TABLE IF NOT EXISTS reminder_record_3 LIKE reminder_record_0;
ALTER TABLE reminder_record_3 COMMENT='提醒记录表 - 分片3';

CREATE TABLE IF NOT EXISTS reminder_record_4 LIKE reminder_record_0;
ALTER TABLE reminder_record_4 COMMENT='提醒记录表 - 分片4';

CREATE TABLE IF NOT EXISTS reminder_record_5 LIKE reminder_record_0;
ALTER TABLE reminder_record_5 COMMENT='提醒记录表 - 分片5';

CREATE TABLE IF NOT EXISTS reminder_record_6 LIKE reminder_record_0;
ALTER TABLE reminder_record_6 COMMENT='提醒记录表 - 分片6';

CREATE TABLE IF NOT EXISTS reminder_record_7 LIKE reminder_record_0;
ALTER TABLE reminder_record_7 COMMENT='提醒记录表 - 分片7';

CREATE TABLE IF NOT EXISTS reminder_record_8 LIKE reminder_record_0;
ALTER TABLE reminder_record_8 COMMENT='提醒记录表 - 分片8';

CREATE TABLE IF NOT EXISTS reminder_record_9 LIKE reminder_record_0;
ALTER TABLE reminder_record_9 COMMENT='提醒记录表 - 分片9';

CREATE TABLE IF NOT EXISTS reminder_record_10 LIKE reminder_record_0;
ALTER TABLE reminder_record_10 COMMENT='提醒记录表 - 分片10';

CREATE TABLE IF NOT EXISTS reminder_record_11 LIKE reminder_record_0;
ALTER TABLE reminder_record_11 COMMENT='提醒记录表 - 分片11';

CREATE TABLE IF NOT EXISTS reminder_record_12 LIKE reminder_record_0;
ALTER TABLE reminder_record_12 COMMENT='提醒记录表 - 分片12';

CREATE TABLE IF NOT EXISTS reminder_record_13 LIKE reminder_record_0;
ALTER TABLE reminder_record_13 COMMENT='提醒记录表 - 分片13';

CREATE TABLE IF NOT EXISTS reminder_record_14 LIKE reminder_record_0;
ALTER TABLE reminder_record_14 COMMENT='提醒记录表 - 分片14';

CREATE TABLE IF NOT EXISTS reminder_record_15 LIKE reminder_record_0;
ALTER TABLE reminder_record_15 COMMENT='提醒记录表 - 分片15';

-- ==================== 5. 初始化基础配置数据 ====================

-- 插入会员等级配置
INSERT INTO level_config (id, level, level_name, min_total_points, max_total_points, gift_config, status, create_time, update_time) VALUES
('level_001', 1, '青铜会员', 0, 999, '{
    "giftType": "BRONZE",
    "description": "青铜会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 100, "description": "100积分奖励"},
        {"type": "COUPON", "code": "BRONZE_WELCOME", "description": "新手优惠券"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为青铜会员！点击领取专属成长礼",
            "day3": "您的青铜会员成长礼还有27天过期，记得领取哦",
            "day7": "您的青铜会员成长礼还有23天过期，不要错过",
            "day15": "您的青铜会员成长礼还有15天过期，快来领取",
            "day25": "您的青铜会员成长礼还有5天过期，最后提醒"
        }
    }
}', 1, NOW(), NOW()),

('level_002', 2, '白银会员', 1000, 4999, '{
    "giftType": "SILVER",
    "description": "白银会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 300, "description": "300积分奖励"},
        {"type": "COUPON", "code": "SILVER_EXCLUSIVE", "description": "白银专享优惠券"},
        {"type": "PRIVILEGE", "code": "FREE_SHIPPING", "description": "包邮特权"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为白银会员！点击领取丰厚成长礼",
            "day3": "您的白银会员成长礼还有27天过期，内含300积分",
            "day7": "您的白银会员成长礼还有23天过期，包邮特权等您领取",
            "day15": "您的白银会员成长礼还有15天过期，不要错过丰厚奖励",
            "day25": "您的白银会员成长礼还有5天过期，最后机会"
        }
    }
}', 1, NOW(), NOW()),

('level_003', 3, '黄金会员', 5000, 19999, '{
    "giftType": "GOLD",
    "description": "黄金会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 800, "description": "800积分奖励"},
        {"type": "COUPON", "code": "GOLD_PREMIUM", "description": "黄金尊享优惠券"},
        {"type": "PRIVILEGE", "code": "PRIORITY_SERVICE", "description": "优先客服特权"},
        {"type": "GIFT", "code": "GOLD_GIFT_BOX", "description": "黄金会员专属礼盒"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为黄金会员！点击领取豪华成长礼",
            "day3": "您的黄金会员成长礼还有27天过期，内含800积分和专属礼盒",
            "day7": "您的黄金会员成长礼还有23天过期，优先客服特权等您激活",
            "day15": "您的黄金会员成长礼还有15天过期，豪华奖励不容错过",
            "day25": "您的黄金会员成长礼还有5天过期，珍贵奖励即将过期"
        }
    }
}', 1, NOW(), NOW()),

('level_004', 4, '铂金会员', 20000, 99999, '{
    "giftType": "PLATINUM",
    "description": "铂金会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 2000, "description": "2000积分奖励"},
        {"type": "COUPON", "code": "PLATINUM_VIP", "description": "铂金VIP优惠券"},
        {"type": "PRIVILEGE", "code": "VIP_SERVICE", "description": "VIP专属客服"},
        {"type": "PRIVILEGE", "code": "BIRTHDAY_GIFT", "description": "生日专属礼品"},
        {"type": "GIFT", "code": "PLATINUM_GIFT_BOX", "description": "铂金会员限量礼盒"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜升级为铂金会员！点击领取顶级成长礼",
            "day3": "您的铂金会员成长礼还有27天过期，内含2000积分和限量礼盒",
            "day7": "您的铂金会员成长礼还有23天过期，VIP专属服务等您体验",
            "day15": "您的铂金会员成长礼还有15天过期，顶级奖励即将失效",
            "day25": "您的铂金会员成长礼还有5天过期，限量礼盒即将错过"
        }
    }
}', 1, NOW(), NOW()),

('level_005', 5, '黑钻会员', 100000, NULL, '{
    "giftType": "DIAMOND",
    "description": "黑钻会员成长礼",
    "rewards": [
        {"type": "POINTS", "amount": 5000, "description": "5000积分奖励"},
        {"type": "COUPON", "code": "DIAMOND_SUPREME", "description": "黑钻至尊优惠券"},
        {"type": "PRIVILEGE", "code": "EXCLUSIVE_SERVICE", "description": "专属客户经理"},
        {"type": "PRIVILEGE", "code": "ANNUAL_GIFT", "description": "年度专属大礼"},
        {"type": "PRIVILEGE", "code": "CUSTOM_SERVICE", "description": "定制化服务"},
        {"type": "GIFT", "code": "DIAMOND_COLLECTION", "description": "黑钻典藏限定版"}
    ],
    "reminderConfig": {
        "templates": {
            "immediate": "恭喜成为黑钻会员！点击领取至尊成长礼",
            "day3": "您的黑钻会员成长礼还有27天过期，内含5000积分和典藏限定版",
            "day7": "您的黑钻会员成长礼还有23天过期，专属客户经理为您服务",
            "day15": "您的黑钻会员成长礼还有15天过期，至尊奖励不容错过",
            "day25": "您的黑钻会员成长礼还有5天过期，典藏限定版即将失效"
        }
    }
}', 1, NOW(), NOW());

-- ==================== 6. 初始化系统数据完成 ====================

SELECT 'point_growth数据库初始化完成' AS result;
SELECT '共创建了48个分片表（user_level_0-15, growth_gift_task_0-15, reminder_record_0-15）' AS shard_info;
SELECT '初始化了5个等级配置（青铜、白银、黄金、铂金、黑钻）' AS level_info;
SELECT '支持3亿用户，每天2000积分上限，避免一次升级多级的情况' AS capacity_info; 