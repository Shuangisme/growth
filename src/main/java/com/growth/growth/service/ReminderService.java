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
     * 获取任务的提醒记录
     * @param taskId 任务ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> getTaskReminders(String taskId);

    /**
     * 取消任务的所有提醒（任务被领取时调用）
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 是否取消成功
     */
    boolean cancelTaskReminders(String taskId, String userId);

    /**
     * 根据任务ID获取提醒记录
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> getRemindersByTaskId(String taskId, String userId);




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
     * 标记提醒为已发送状态
     * @param reminderId 提醒ID
     * @param sendTime 发送时间
     * @return 是否成功
     */

    /**
     * 标记提醒为已取消状态
     * @param reminderId 提醒ID
     * @param cancelTime 取消时间
     * @return 是否成功
     */
    boolean markReminderAsCancelled(String reminderId, Date cancelTime);


} 