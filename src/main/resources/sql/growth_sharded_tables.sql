-- Growth模块分表DDL（16个分片表）
-- 分片策略: userId.hashCode() % 16

-- ================== 成长礼任务表 ==================
-- 成长礼任务表 - 分片0
CREATE TABLE IF NOT EXISTS growth_gift_task_0 (
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    from_level INT COMMENT '升级前等级',
    gift_level INT NOT NULL COMMENT '成长礼等级',
    upgrade_time DATETIME COMMENT '升级时间',
    expire_time DATETIME NOT NULL COMMENT '过期时间',
    task_status TINYINT NOT NULL DEFAULT 0 COMMENT '任务状态：0-待领取，1-已领取，2-已过期',
    receive_time DATETIME COMMENT '领取时间',
    remark VARCHAR(255) COMMENT '备注',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (task_id),
    INDEX idx_user_id (user_id),
    INDEX idx_status_expire (task_status, expire_time),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成长礼任务表 - 分片0';

-- 成长礼任务表 - 分片1
CREATE TABLE IF NOT EXISTS growth_gift_task_1 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_1 COMMENT='成长礼任务表 - 分片1';

-- 成长礼任务表 - 分片2
CREATE TABLE IF NOT EXISTS growth_gift_task_2 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_2 COMMENT='成长礼任务表 - 分片2';

-- 成长礼任务表 - 分片3
CREATE TABLE IF NOT EXISTS growth_gift_task_3 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_3 COMMENT='成长礼任务表 - 分片3';

-- 成长礼任务表 - 分片4
CREATE TABLE IF NOT EXISTS growth_gift_task_4 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_4 COMMENT='成长礼任务表 - 分片4';

-- 成长礼任务表 - 分片5
CREATE TABLE IF NOT EXISTS growth_gift_task_5 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_5 COMMENT='成长礼任务表 - 分片5';

-- 成长礼任务表 - 分片6
CREATE TABLE IF NOT EXISTS growth_gift_task_6 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_6 COMMENT='成长礼任务表 - 分片6';

-- 成长礼任务表 - 分片7
CREATE TABLE IF NOT EXISTS growth_gift_task_7 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_7 COMMENT='成长礼任务表 - 分片7';

-- 成长礼任务表 - 分片8
CREATE TABLE IF NOT EXISTS growth_gift_task_8 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_8 COMMENT='成长礼任务表 - 分片8';

-- 成长礼任务表 - 分片9
CREATE TABLE IF NOT EXISTS growth_gift_task_9 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_9 COMMENT='成长礼任务表 - 分片9';

-- 成长礼任务表 - 分片10
CREATE TABLE IF NOT EXISTS growth_gift_task_10 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_10 COMMENT='成长礼任务表 - 分片10';

-- 成长礼任务表 - 分片11
CREATE TABLE IF NOT EXISTS growth_gift_task_11 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_11 COMMENT='成长礼任务表 - 分片11';

-- 成长礼任务表 - 分片12
CREATE TABLE IF NOT EXISTS growth_gift_task_12 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_12 COMMENT='成长礼任务表 - 分片12';

-- 成长礼任务表 - 分片13
CREATE TABLE IF NOT EXISTS growth_gift_task_13 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_13 COMMENT='成长礼任务表 - 分片13';

-- 成长礼任务表 - 分片14
CREATE TABLE IF NOT EXISTS growth_gift_task_14 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_14 COMMENT='成长礼任务表 - 分片14';

-- 成长礼任务表 - 分片15
CREATE TABLE IF NOT EXISTS growth_gift_task_15 LIKE growth_gift_task_0;
ALTER TABLE growth_gift_task_15 COMMENT='成长礼任务表 - 分片15';

-- ================== 用户等级表 ==================
-- 用户等级表 - 分片0
CREATE TABLE IF NOT EXISTS user_level_0 (
    id VARCHAR(64) NOT NULL COMMENT '主键ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    current_level INT NOT NULL DEFAULT 1 COMMENT '当前等级',
    total_points INT NOT NULL DEFAULT 0 COMMENT '总成长值',
    current_month_points INT NOT NULL DEFAULT 0 COMMENT '当月成长值',
    last_upgrade_time DATETIME COMMENT '上次升级时间',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1-正常，0-冻结',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE INDEX idx_user_id (user_id),
    INDEX idx_level (current_level),
    INDEX idx_total_points (total_points)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户等级表 - 分片0';

-- 用户等级表 - 分片1到15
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

-- ================== 提醒记录表 ==================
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
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    INDEX idx_task_id (task_id),
    INDEX idx_user_id (user_id),
    INDEX idx_remind_time_status (remind_time, status),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒记录表 - 分片0';

-- 提醒记录表 - 分片1到15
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

-- ==================== 数据库升级脚本 ====================
-- 为支持乐观锁，添加version字段到所有user_level分片表

-- 为user_level_0到user_level_15添加version字段
ALTER TABLE user_level_0 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_1 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_2 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_3 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_4 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_5 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_6 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_7 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_8 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_9 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_10 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_11 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_12 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_13 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_14 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）';
ALTER TABLE user_level_15 ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '版本号（乐观锁）'; 