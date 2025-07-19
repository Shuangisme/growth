package com.growth.growth.service;

import java.util.Date;

/**
 * 提醒调度服务接口
 * 专门负责发送延迟消息和管理提醒流程
 * @author JavaKing   VX： king_987_122
 */
public interface ReminderScheduleService {

    /**
     * 发送下一阶段的延迟提醒消息
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param currentStage 当前阶段
     * @param giftLevel 成长礼等级
     * @return 是否发送成功
     */
    boolean sendNextStageReminder(String taskId, String userId, Integer currentStage, Integer giftLevel);

    /**
     * 启动完整的提醒调度流程
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param giftLevel 成长礼等级
     * @param expireTime 过期时间
     * @return 是否启动成功
     */
    boolean startReminderSchedule(String taskId, String userId, Integer giftLevel, Date expireTime);

    /**
     * 停止任务的所有延迟提醒
     * @param taskId 任务ID
     * @return 是否停止成功
     */
    boolean stopReminderSchedule(String taskId);

    /**
     * 计算下一阶段的延迟时间（分钟）
     * @param currentStage 当前阶段
     * @return 延迟时间，-1表示无下一阶段
     */
    long calculateNextStageDelayMinutes(Integer currentStage);

    /**
     * 检查提醒调度是否需要继续
     * @param taskId 任务ID
     * @param currentStage 当前阶段
     * @return 是否需要继续
     */
    boolean shouldContinueSchedule(String taskId, Integer currentStage);

    /**
     * 获取下一阶段编号
     * @param currentStage 当前阶段
     * @return 下一阶段编号，null表示无下一阶段
     */
    Integer getNextStage(Integer currentStage);

    /**
     * 扫描并补偿丢失的提醒消息
     * @return 补偿的消息数量
     */
    int compensateLostReminders();

    /**
     * 扫描即将过期的任务并发送紧急提醒
     * @return 发送的紧急提醒数量
     */
    int sendUrgentRemindersForExpiringTasks();

    // ==================== 新增：分库处理方法 ====================
    
    /**
     * 补偿指定数据库的丢失提醒消息
     * @param dbIndex 数据库索引 (0-127)
     * @return 补偿的消息数量
     */
    int compensateLostRemindersForDatabase(int dbIndex);

    /**
     * 为指定数据库发送紧急提醒
     * @param dbIndex 数据库索引 (0-127)
     * @return 发送的紧急提醒数量
     */
    int sendUrgentRemindersForDatabase(int dbIndex);

    /**
     * 统计指定数据库的过期提醒数量
     * @param dbIndex 数据库索引 (0-127)
     * @return 过期提醒数量
     */
    int countOverdueRemindersForDatabase(int dbIndex);
} 