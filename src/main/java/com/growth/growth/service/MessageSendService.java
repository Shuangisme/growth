package com.growth.growth.service;

import com.growth.growth.model.po.GrowthGiftTask;

import java.util.Date;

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
     * 发送链式延迟提醒消息
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @param giftLevel 成长礼等级
     * @param delayMinutes 延迟分钟数
     * @return 是否发送成功
     */
    boolean sendChainedReminderMessage(String taskId, String userId, Integer reminderStage, 
                                     Integer giftLevel, long delayMinutes);
} 