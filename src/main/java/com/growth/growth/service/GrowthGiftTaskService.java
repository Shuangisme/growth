package com.growth.growth.service;

import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.dto.ChainedReminderResult;
import com.growth.growth.model.dto.TaskStatistics;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 成长礼任务服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface GrowthGiftTaskService {
    /**
     * 为升级创建成长礼任务
     * @param userId 用户ID
     * @param fromLevel 原等级
     * @param toLevel 目标等级
     * @param upgradeTime 升级时间
     * @return 是否创建成功
     */
    boolean createGiftTaskForUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime);

    /**
     * 创建成长礼任务并发送首次延迟提醒消息
     * @param userId 用户ID
     * @param levelFrom 升级前等级
     * @param levelTo 升级后等级
     * @param giftContent 成长礼内容
     * @return 任务ID
     */
    String createGiftTask(String userId, Integer levelFrom, Integer levelTo, String giftContent);

    /**
     * 根据ID获取任务
     * @param taskId 任务ID
     * @return 任务对象
     */
    GrowthGiftTask getTaskById(String taskId);

    /**
     * 根据用户ID获取所有任务
     * @param userId 用户ID
     * @return 任务列表
     */
    List<GrowthGiftTask> getTasksByUserId(String userId);

    /**
     * 根据用户ID和状态获取任务
     * @param userId 用户ID
     * @param status 任务状态
     * @return 任务列表
     */
    List<GrowthGiftTask> getTasksByUserIdAndStatus(String userId, Integer status);

    /**
     * 根据用户ID和等级获取任务
     * @param userId 用户ID
     * @param level 等级
     * @return 任务列表
     */
    List<GrowthGiftTask> getUserTasksByLevel(String userId, Integer level);

    /**
     * 用户领取成长礼
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 是否领取成功
     */
    boolean claimGift(String taskId, String userId);

    /**
     * 处理过期的成长礼任务
     * @return 处理的任务数量
     */
    int processExpiredTasks();

    // ==================== 新增：按表/按数据库查询方法 ====================
    
    /**
     * 从指定表查询即将过期的任务
     * @param tableName 表名
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 即将过期的任务列表
     */
    List<GrowthGiftTask> getExpiringTasksFromTable(String tableName, Date startTime, Date endTime);

    /**
     * 处理指定数据库的过期任务
     * @param dbIndex 数据库索引 (0-127)
     * @return 处理的任务数量
     */
    int processExpiredTasksForDatabase(int dbIndex);

    /**
     * 获取即将过期的任务（用于提醒）
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 任务列表
     */
    List<GrowthGiftTask> getTasksForReminder(Date startTime, Date endTime);

    /**
     * 获取用户任务统计信息
     * @param userId 用户ID
     * @return 统计信息
     */
    TaskStatistics getUserTaskStatistics(String userId);

    /**
     * 获取任务统计信息
     * @return 统计信息
     */
    Map<String, Object> getTaskStatistics();

    /**
     * 分页查询任务
     * @param pageNum 页码（从1开始）
     * @param pageSize 页大小
     * @param status 状态过滤（可选）
     * @return 任务列表
     */
    List<GrowthGiftTask> getTasksPaginated(int pageNum, int pageSize, Integer status);

    /**
     * 检查用户是否有未领取的成长礼
     * @param userId 用户ID
     * @return 是否有未领取的成长礼
     */
    boolean hasUnclaimedGifts(String userId);

    /**
     * 获取用户最新的未领取任务
     * @param userId 用户ID
     * @return 最新未领取任务，没有则返回null
     */
    GrowthGiftTask getLatestUnclaimedTask(String userId);

    /**
     * 根据等级区间查询用户任务
     * @param userId 用户ID
     * @param levelFrom 起始等级
     * @param levelTo 目标等级
     * @return 任务列表
     */
    List<GrowthGiftTask> getTasksByLevelRange(String userId, Integer levelFrom, Integer levelTo);

    /**
     * 更新任务信息
     * @param task 任务对象
     * @return 是否更新成功
     */
    boolean updateTask(GrowthGiftTask task);

    // ==================== 链式延迟消息处理方法 ====================
    
    /**
     * 发送下一条链式延迟提醒消息
     * 根据当前提醒阶段计算下次提醒时间并发送延迟消息
     * @param taskId 任务ID
     * @param currentStage 当前提醒阶段（0-立即, 1-T+7, 2-T+23, 3-T+27, 4-T+29）
     * @return 是否发送成功
     */
    boolean sendNextChainedReminderMessage(String taskId, Integer currentStage);
    
    /**
     * 处理链式延迟消息
     * 消费延迟消息时调用，检查任务状态决定是否继续发送下一条延迟消息
     * @param taskId 任务ID
     * @param reminderStage 当前提醒阶段
     * @return 处理结果
     */
    ChainedReminderResult processChainedReminderMessage(String taskId, Integer reminderStage);
    
    /**
     * 立即发送升级通知并启动链式提醒
     * @param taskId 任务ID
     * @return 是否发送成功
     */
    boolean sendImmediateUpgradeNotification(String taskId);
    
    /**
     * 停止任务的所有后续延迟消息
     * 当用户领取成长礼后调用，避免继续发送提醒
     * @param taskId 任务ID
     * @return 是否停止成功
     */
    boolean stopChainedReminders(String taskId);
} 