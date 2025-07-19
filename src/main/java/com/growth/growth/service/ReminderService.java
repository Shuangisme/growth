package com.growth.growth.service;

import com.growth.growth.model.po.ReminderRecord;

import java.util.Date;
import java.util.List;

/**
 * 提醒服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface ReminderService {



    /**
     * 链式创建下一个提醒（由延迟消息触发）
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @param giftLevel 成长礼等级
     * @param expireTime 过期时间
     * @return 是否创建成功
     */
    boolean createNextChainedReminder(String taskId, String userId, Integer reminderStage, Integer giftLevel, Date expireTime);

    /**
     * 发送即时提醒（升级后立即提醒）
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 是否发送成功
     */
    boolean sendImmediateReminder(String taskId, String userId);

    /**
     * 处理待发送的提醒
     * @param limit 处理数量限制
     * @return 处理的提醒数量
     */
    int processPendingReminders(int limit);

    /**
     * 发送单个提醒
     * @param reminderId 提醒记录ID
     * @return 是否发送成功
     */
    boolean sendReminder(String reminderId);

    /**
     * 批量发送提醒
     * @param reminderIds 提醒记录ID列表
     * @return 成功发送的数量
     */
    int batchSendReminders(List<String> reminderIds);

    /**
     * 更新提醒状态为已发送
     * @param reminderId 提醒记录ID
     * @param sentTime 发送时间
     * @return 是否更新成功
     */
    boolean markReminderAsSent(String reminderId, Date sentTime);

    /**
     * 更新提醒状态为发送失败
     * @param reminderId 提醒记录ID
     * @return 是否更新成功
     */
    boolean markReminderAsFailed(String reminderId);

    /**
     * 获取用户的提醒记录
     * @param userId 用户ID
     * @param status 状态过滤（可选）
     * @return 提醒记录列表
     */
    List<ReminderRecord> getUserReminders(String userId, Integer status);

    /**
     * 获取任务的提醒记录
     * @param taskId 任务ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> getTaskReminders(String taskId);

    /**
     * 检查任务是否已创建指定类型的提醒
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 是否已存在
     */
    boolean isReminderExists(String taskId, Integer reminderType);

    /**
     * 取消任务的所有提醒（任务被领取时调用）
     * @param taskId 任务ID
     * @return 是否取消成功
     */
    boolean cancelTaskReminders(String taskId);

    /**
     * 根据渠道发送提醒
     * @param reminderRecord 提醒记录
     * @param channel 提醒渠道
     * @return 是否发送成功
     */
    boolean sendReminderByChannel(ReminderRecord reminderRecord, Integer channel);

    /**
     * 生成提醒内容
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderType 提醒类型
     * @return 提醒内容
     */
    String generateReminderContent(String taskId, String userId, Integer reminderType);

    /**
     * 统计用户提醒数量
     * @param userId 用户ID
     * @param status 状态（可选）
     * @return 提醒数量
     */
    int countUserReminders(String userId, Integer status);

    /**
     * 清理过期的提醒记录
     * @param expiredBefore 过期时间之前
     * @return 清理的记录数量
     */
    int cleanExpiredReminders(Date expiredBefore);

    /**
     * 重新发送失败的提醒
     * @param limit 处理数量限制
     * @return 重新发送的数量
     */
    int retryFailedReminders(int limit);

    /**
     * 获取待发送的提醒记录
     * @return 待发送记录列表
     */
    List<ReminderRecord> getPendingReminders();

    /**
     * 处理待发送的提醒（无参数版本）
     * @return 处理的提醒数量
     */
    int processPendingReminders();

    /**
     * 处理待发送提醒（基于已存在的提醒记录，推荐使用）
     * 这个方法应该被调度任务调用，而不是在消费延迟消息时创建新的提醒记录
     * @return 处理的提醒数量
     */
    int processPendingRemindersForSchedule();

    /**
     * 根据任务ID获取提醒记录
     * @param taskId 任务ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> getRemindersByTaskId(String taskId);

    /**
     * 根据用户ID获取提醒记录
     * @param userId 用户ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> getRemindersByUserId(String userId);

    /**
     * 根据状态获取提醒记录
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> getRemindersByStatus(Integer status);

    /**
     * 更新提醒状态
     * @param reminderId 提醒ID
     * @param status 新状态
     * @param statusTime 状态时间
     * @return 是否更新成功
     */
    boolean updateReminderStatus(String reminderId, Integer status, Date statusTime);

    /**
     * 批量更新提醒状态
     * @param reminderIds 提醒ID列表
     * @param status 新状态
     * @return 更新的数量
     */
    int batchUpdateReminderStatus(List<String> reminderIds, Integer status);

    /**
     * 清理过期提醒记录
     * @param beforeTime 过期时间之前
     * @return 清理的数量
     */
    int cleanupExpiredReminders(Date beforeTime);

    /**
     * 根据状态统计提醒记录数量
     * @param status 状态
     * @return 记录数量
     */
    long countRemindersByStatus(Integer status);

    /**
     * 根据用户ID统计提醒记录数量
     * @param userId 用户ID
     * @return 记录数量
     */
    long countRemindersByUserId(String userId);

    /**
     * 根据用户ID和状态查询提醒记录，支持分页
     * @param userId 用户ID
     * @param status 状态（可选，null表示查询所有状态）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 提醒记录列表
     */
    List<ReminderRecord> getUserRemindersPaginated(String userId, Integer status, int offset, int limit);

    /**
     * 重新发送失败的提醒
     * @param taskId 任务ID
     * @return 重新发送的数量
     */
    int resendFailedReminders(String taskId);

    /**
     * 根据任务ID和提醒阶段标记提醒为已发送
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @param sentTime 发送时间
     * @return 是否更新成功
     */
    boolean markReminderAsSentByTaskAndStage(String taskId, String userId, Integer reminderStage, Date sentTime);

    /**
     * 根据任务ID和提醒阶段标记提醒为发送失败
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @return 是否更新成功
     */
    boolean markReminderAsFailedByTaskAndStage(String taskId, String userId, Integer reminderStage);

    /**
     * 根据任务ID和提醒阶段取消提醒
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @return 是否取消成功
     */
    boolean cancelReminderByTaskAndStage(String taskId, String userId, Integer reminderStage);

    /**
     * 通过提醒记录ID和阶段查找提醒记录
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @return 提醒记录
     */
    ReminderRecord findReminderByTaskAndStage(String taskId, String userId, Integer reminderStage);

    // ==================== 新增：按表查询方法 ====================
    
    /**
     * 从指定表查询过期的提醒记录
     * @param tableName 表名
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 过期提醒记录列表
     */
    List<ReminderRecord> getOverdueRemindersFromTable(String tableName, Date startTime, Date endTime);

    /**
     * 从指定表统计过期的提醒数量
     * @param tableName 表名
     * @param currentTime 当前时间
     * @return 过期提醒数量
     */
    int countOverdueRemindersFromTable(String tableName, Date currentTime);

    /**
     * 标记提醒为已发送状态
     * @param reminderId 提醒ID
     * @param sendTime 发送时间
     * @return 是否成功
     */
    boolean markReminderAsSent(String reminderId, Date sendTime);

    /**
     * 标记提醒为已取消状态
     * @param reminderId 提醒ID
     * @param cancelTime 取消时间
     * @return 是否成功
     */
    boolean markReminderAsCancelled(String reminderId, Date cancelTime);

    /**
     * 标记提醒为失败状态
     * @param reminderId 提醒ID
     * @return 是否成功
     */
    boolean markReminderAsFailed(String reminderId);

} 