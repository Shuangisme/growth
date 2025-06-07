package com.growth.growth.service;

import com.growth.growth.model.po.GrowthGiftTask;

import java.util.Date;
import java.util.List;

/**
 * 消息发送服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface MessageSendService {

    /**
     * 发送用户升级事件消息
     * @param userId 用户ID
     * @param oldLevel 原等级
     * @param newLevel 新等级
     * @param upgradeTime 升级时间
     * @return 消息ID
     */
    String sendUpgradeEvent(String userId, Integer oldLevel, Integer newLevel, Date upgradeTime);

    /**
     * 发送成长礼任务创建事件
     * @param task 成长礼任务
     * @return 消息ID
     */
    String sendGiftTaskCreatedEvent(GrowthGiftTask task);

    /**
     * 发送立即提醒消息
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param level 等级
     * @return 消息ID
     */
    String sendImmediateReminder(String taskId, String userId, Integer level);

    /**
     * 发送延迟提醒消息
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param level 等级
     * @param reminderType 提醒类型
     * @param delayTime 延迟时间（毫秒）
     * @return 消息ID
     */
    String sendDelayedReminder(String taskId, String userId, Integer level, 
                              String reminderType, long delayTime);

    /**
     * 批量发送任务的所有延迟提醒消息
     * @param task 成长礼任务
     * @return 消息ID列表
     */
    List<String> sendAllTaskReminders(GrowthGiftTask task);

    /**
     * 发送任务过期处理消息
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param expireTime 过期时间
     * @return 消息ID
     */
    String sendTaskExpireMessage(String taskId, String userId, Date expireTime);

    /**
     * 发送成长礼领取事件
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param level 等级
     * @param receiveTime 领取时间
     * @return 消息ID
     */
    String sendGiftReceiveEvent(String taskId, String userId, Integer level, Date receiveTime);

    /**
     * 发送升级奖励事件
     * @param rewardData 奖励数据
     * @return 消息ID
     */
    String sendUpgradeRewardEvent(java.util.Map<String, Object> rewardData);

    /**
     * 撤销延迟消息
     * @param messageId 消息ID
     * @return 是否撤销成功
     */
    boolean cancelDelayedMessage(String messageId);

    /**
     * 批量撤销延迟消息
     * @param messageIds 消息ID列表
     * @return 撤销成功的数量
     */
    int batchCancelDelayedMessages(List<String> messageIds);
} 