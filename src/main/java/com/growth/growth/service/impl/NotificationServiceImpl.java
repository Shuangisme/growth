package com.growth.growth.service.impl;

import com.growth.growth.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * 通知服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class NotificationServiceImpl implements NotificationService {

    @Override
    public boolean sendUpgradeNotification(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        try {
            String content = String.format("恭喜您升级到Lv.%d！您的专属成长礼已准备好，快来领取吧！", toLevel);
            
            // 升级通知使用站内信+推送双重通知
            boolean inAppSent = sendNotificationByChannel(userId, content, 1);
            boolean pushSent = sendNotificationByChannel(userId, content, 2);
            
            log.info("发送升级通知: userId={}, {}级->{}级, 站内信={}, 推送={}", 
                userId, fromLevel, toLevel, inAppSent, pushSent);
            
            return inAppSent || pushSent; // 任意一种方式发送成功即可
            
        } catch (Exception e) {
            log.error("发送升级通知失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            return false;
        }
    }

    @Override
    public boolean sendGiftReminderNotification(String userId, Integer giftLevel, Integer reminderStage, Date expireTime) {
        try {
            String content = generateReminderContent(userId, giftLevel, reminderStage, expireTime);
            Integer channel = getChannelByReminderStage(reminderStage);
            
            boolean sent = sendNotificationByChannel(userId, content, channel);
            
            log.info("发送成长礼提醒通知: userId={}, level={}, stage={}, sent={}", 
                userId, giftLevel, reminderStage, sent);
            
            return sent;
            
        } catch (Exception e) {
            log.error("发送成长礼提醒通知失败: userId={}, level={}, stage={}", 
                userId, giftLevel, reminderStage, e);
            return false;
        }
    }

    @Override
    public boolean sendGiftExpirationWarning(String userId, Integer giftLevel, Date expireTime) {
        try {
            long daysLeft = TimeUnit.MILLISECONDS.toDays(expireTime.getTime() - System.currentTimeMillis());
            String content = String.format("紧急提醒：您的Lv.%d成长礼还有%d天过期，请尽快领取！", giftLevel, daysLeft);
            
            // 过期警告使用推送+短信双重通知
            boolean pushSent = sendNotificationByChannel(userId, content, 2);
            boolean smsSent = sendNotificationByChannel(userId, content, 3);
            
            log.info("发送成长礼过期警告: userId={}, level={}, daysLeft={}, 推送={}, 短信={}", 
                userId, giftLevel, daysLeft, pushSent, smsSent);
            
            return pushSent || smsSent;
            
        } catch (Exception e) {
            log.error("发送成长礼过期警告失败: userId={}, level={}", userId, giftLevel, e);
            return false;
        }
    }

    @Override
    public boolean sendGiftReceiveConfirmation(String userId, Integer giftLevel, Date receiveTime) {
        try {
            String content = String.format("恭喜您成功领取Lv.%d成长礼！奖励已发放到您的账户中。", giftLevel);
            
            boolean sent = sendNotificationByChannel(userId, content, 1); // 使用站内信
            
            log.info("发送成长礼领取确认: userId={}, level={}, sent={}", userId, giftLevel, sent);
            
            return sent;
            
        } catch (Exception e) {
            log.error("发送成长礼领取确认失败: userId={}, level={}", userId, giftLevel, e);
            return false;
        }
    }

    @Override
    public String generateReminderContent(String userId, Integer giftLevel, Integer reminderStage, Date expireTime) {
        try {
            long daysLeft = TimeUnit.MILLISECONDS.toDays(expireTime.getTime() - System.currentTimeMillis());
            
            switch (reminderStage) {
                case 0:
                    return String.format("恭喜您升级到Lv.%d！您的专属成长礼已准备好，快来领取吧！", giftLevel);
                case 1:
                    return String.format("您的Lv.%d成长礼还未领取，礼包内容丰富，不要错过哦！", giftLevel);
                case 2:
                    return String.format("提醒：您的Lv.%d成长礼即将过期，请尽快领取！", giftLevel);
                case 3:
                    return String.format("最后提醒：您的Lv.%d成长礼还有%d天过期，请及时领取！", giftLevel, daysLeft);
                case 4:
                    return String.format("紧急提醒：您的Lv.%d成长礼明天就要过期了，千万别错过！", giftLevel);
                default:
                    return String.format("您有Lv.%d的成长礼待领取", giftLevel);
            }
            
        } catch (Exception e) {
            log.error("生成提醒内容失败: userId={}, level={}, stage={}", userId, giftLevel, reminderStage, e);
            return String.format("您有Lv.%d的成长礼待领取", giftLevel);
        }
    }

    @Override
    public boolean sendNotificationByChannel(String userId, String content, Integer channel) {
        try {
            switch (channel) {
                case 1: // 站内信
                    return sendInAppNotification(userId, content);
                case 2: // 推送
                    return sendPushNotification(userId, content);
                case 3: // 短信
                    return sendSmsNotification(userId, content);
                default:
                    log.warn("未知的通知渠道: channel={}", channel);
                    return false;
            }
        } catch (Exception e) {
            log.error("发送通知失败: userId={}, channel={}, content={}", userId, channel, content, e);
            return false;
        }
    }

    /**
     * 根据提醒阶段获取通知渠道
     */
    private Integer getChannelByReminderStage(Integer stage) {
        switch (stage) {
            case 0:
            case 1:
                return 1; // 站内信
            case 2:
            case 3:
                return 2; // 推送
            case 4:
                return 3; // 短信
            default:
                return 1; // 默认站内信
        }
    }

    /**
     * 发送站内信通知
     */
    private boolean sendInAppNotification(String userId, String content) {
        try {
            // 这里应该调用站内信服务
            log.info("发送站内信通知: userId={}, content={}", userId, content);
            // 模拟发送成功
            return true;
        } catch (Exception e) {
            log.error("发送站内信通知失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 发送推送通知
     */
    private boolean sendPushNotification(String userId, String content) {
        try {
            // 这里应该调用推送服务
            log.info("发送推送通知: userId={}, content={}", userId, content);
            // 模拟发送成功
            return true;
        } catch (Exception e) {
            log.error("发送推送通知失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 发送短信通知
     */
    private boolean sendSmsNotification(String userId, String content) {
        try {
            // 这里应该调用短信服务
            log.info("发送短信通知: userId={}, content={}", userId, content);
            // 模拟发送成功
            return true;
        } catch (Exception e) {
            log.error("发送短信通知失败: userId={}", userId, e);
            return false;
        }
    }
} 