package com.growth.growth.service;

import java.util.Date;

/**
 * 通知服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface NotificationService {

    /**
     * 发送升级通知
     * @param userId 用户ID
     * @param reminderType 提醒类型
     * @param giftLevel 成长礼等级
     * @param sendTime 发送时间
     * @return 是否发送成功
     */
    boolean sendUpgradeNotification(String userId, Integer reminderType, Integer giftLevel, Date sendTime);

    /**
     * 发送成长礼提醒通知
     * @param userId 用户ID
     * @param giftLevel 成长礼等级
     * @param reminderType 提醒类型
     * @param expireTime 过期时间
     * @return 是否发送成功
     */
    boolean sendGiftReminderNotification(String userId, Integer giftLevel, Integer reminderType, Date expireTime);

    String generateReminderContent(String userId, Integer giftLevel, Integer reminderStage, Date expireTime);

    boolean sendNotificationByChannel(String userId, String content, Integer channel);
} 