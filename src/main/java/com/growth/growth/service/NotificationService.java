package com.growth.growth.service;

import java.util.Date;

/**
 * 通知服务接口
 * 专门负责向用户发送各种通知消息
 * @author JavaKing   VX： king_987_122
 */
public interface NotificationService {

    /**
     * 发送升级恭喜通知
     * @param userId 用户ID
     * @param fromLevel 原等级
     * @param toLevel 新等级
     * @param upgradeTime 升级时间
     * @return 是否发送成功
     */
    boolean sendUpgradeNotification(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime);

    /**
     * 发送成长礼领取提醒通知
     * @param userId 用户ID
     * @param giftLevel 成长礼等级
     * @param reminderStage 提醒阶段
     * @param expireTime 过期时间
     * @return 是否发送成功
     */
    boolean sendGiftReminderNotification(String userId, Integer giftLevel, Integer reminderStage, Date expireTime);

    /**
     * 发送成长礼过期警告通知
     * @param userId 用户ID
     * @param giftLevel 成长礼等级
     * @param expireTime 过期时间
     * @return 是否发送成功
     */
    boolean sendGiftExpirationWarning(String userId, Integer giftLevel, Date expireTime);

    /**
     * 发送成长礼领取成功通知
     * @param userId 用户ID
     * @param giftLevel 成长礼等级
     * @param receiveTime 领取时间
     * @return 是否发送成功
     */
    boolean sendGiftReceiveConfirmation(String userId, Integer giftLevel, Date receiveTime);

    /**
     * 生成提醒通知内容
     * @param userId 用户ID
     * @param giftLevel 成长礼等级
     * @param reminderStage 提醒阶段
     * @param expireTime 过期时间
     * @return 通知内容
     */
    String generateReminderContent(String userId, Integer giftLevel, Integer reminderStage, Date expireTime);

    /**
     * 根据通知渠道发送消息
     * @param userId 用户ID
     * @param content 通知内容
     * @param channel 通知渠道（1-站内信，2-推送，3-短信）
     * @return 是否发送成功
     */
    boolean sendNotificationByChannel(String userId, String content, Integer channel);
} 