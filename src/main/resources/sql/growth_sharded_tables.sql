-- Growth模块分表DDL（1024张分片表）
-- 分片策略: userId.hashCode() % 128 确定数据库，(userId.hashCode() >> 7) % 8 确定表
-- 表名格式: {table_name}_{globalTableIndex} (0-1023)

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

-- 成长礼任务表 - 分片1到1023
-- 注意：实际部署时需要为每个分片创建对应的表
-- 这里只展示前几个分片作为示例，完整的分片表创建脚本需要单独生成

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

-- 用户等级表 - 分片1到1023
-- 注意：实际部署时需要为每个分片创建对应的表

-- ================== 提醒记录表 ==================
-- 提醒记录表 - 分片0
CREATE TABLE IF NOT EXISTS reminder_record_0 (
    id VARCHAR(64) NOT NULL COMMENT '记录ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户ID',
    reminder_type TINYINT NOT NULL COMMENT '提醒类型：1-立即，2-3天后，3-7天后，4-15天后，5-25天后',
    reminder_stage TINYINT NOT NULL COMMENT '提醒阶段：0-立即，1-3天后，2-7天后，3-15天后，4-25天后',
    remind_time DATETIME NOT NULL COMMENT '提醒时间',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0-待发送，1-已发送，2-发送失败，3-已取消',
    sent_time DATETIME COMMENT '发送时间',
    message_id VARCHAR(64) COMMENT '消息ID',
    retry_count INT DEFAULT 0 COMMENT '重试次数',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_time DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_stage (task_id, reminder_stage) COMMENT '任务和提醒阶段唯一键',
    INDEX idx_task_id (task_id),
    INDEX idx_user_id (user_id),
    INDEX idx_remind_time_status (remind_time, status),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒记录表 - 分片0';

-- 提醒记录表 - 分片1到1023
-- 注意：实际部署时需要为每个分片创建对应的表

-- ================== 分片表创建脚本生成说明 ==================
-- 由于1024张表数量较大，建议使用脚本自动生成
-- 可以使用以下SQL模板批量创建：

/*
-- 成长礼任务表批量创建脚本
DELIMITER $$
CREATE PROCEDURE CreateGiftTaskTables()
BEGIN
    DECLARE i INT DEFAULT 1;
    WHILE i < 1024 DO
        SET @sql = CONCAT('CREATE TABLE IF NOT EXISTS growth_gift_task_', i, ' LIKE growth_gift_task_0');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
        
        SET @sql = CONCAT('ALTER TABLE growth_gift_task_', i, ' COMMENT=''成长礼任务表 - 分片', i, '''');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
        
        SET i = i + 1;
    END WHILE;
END$$
DELIMITER ;

CALL CreateGiftTaskTables();
DROP PROCEDURE CreateGiftTaskTables;
*/

-- ================== 分片路由说明 ==================
-- 数据库索引计算：dbIndex = userId.hashCode() % 128
-- 表索引计算：tableIndex = (userId.hashCode() >> 7) % 8  
-- 全局表索引：globalTableIndex = dbIndex * 8 + tableIndex
-- 表名生成：tableName = table_name_{globalTableIndex} 