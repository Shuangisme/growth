package com.growth.growth.consumer;

import com.alibaba.fastjson.JSON;
import com.growth.growth.model.dto.ChainedReminderMessage;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.NotificationService;
import com.growth.growth.service.ReminderScheduleService;
import com.growth.growth.service.ReminderService;
import com.growth.growth.config.GrowthMQConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.Date;

/**
 * 链式提醒消息消费者
 * 负责处理延迟提醒消息并发送下一阶段的提醒
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
@RocketMQMessageListener(
    topic = GrowthMQConfig.Topics.REMINDER_SCHEDULE,
    consumerGroup = "chained-reminder-consumer-group"
)
public class ChainedReminderConsumer implements RocketMQListener<ChainedReminderMessage> {

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ReminderScheduleService reminderScheduleService;

    @Autowired
    private ReminderService reminderService;

    @Override
    public void onMessage(ChainedReminderMessage message) {
        log.info("收到链式延迟提醒消息: {}", message);
        
        try {
            if (message == null) {
                log.warn("链式提醒消息为空");
                return;
            }
            
            String taskId = message.getTaskId();
            Integer reminderStage = message.getReminderStage();
            String userId = message.getUserId();
            Integer giftLevel = message.getGiftLevel();
            
            if (taskId == null || reminderStage == null || userId == null || giftLevel == null) {
                log.warn("链式提醒消息参数不全: taskId={}, reminderStage={}, userId={}, giftLevel={}", 
                    taskId, reminderStage, userId, giftLevel);
                return;
            }
            
            // 1. 检查任务状态
            if (!shouldProcessReminder(userId,taskId)) {
                log.info("任务不需要处理提醒: taskId={}, reminderStage={}", taskId, reminderStage);
            
                // 取消对应的提醒记录（任务已完成或过期）
                cancelReminderRecord(taskId, userId, reminderStage);
                return;
            }
            
            // 2. 发送当前阶段的提醒通知并更新状态
            boolean reminderSent = sendCurrentStageReminder(taskId, reminderStage, userId, giftLevel);
            
            // 3. 发送下一阶段的延迟消息
            if (reminderSent) {
                boolean nextStageSent = reminderScheduleService.sendNextStageReminder(taskId, userId, reminderStage, giftLevel);
                log.info("处理链式提醒完成: taskId={}, stage={}, reminderSent={}, nextStageSent={}", 
                    taskId, reminderStage, reminderSent, nextStageSent);
                }
            
        } catch (Exception e) {
            log.error("处理链式延迟提醒消息失败: {}", message, e);
        }
            }
            
    /**
     * 检查任务是否应该处理提醒
     */
    private boolean shouldProcessReminder(String userId, String taskId) {
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(userId, taskId);
            if (task == null) {
                log.warn("任务不存在: taskId={}", taskId);
                return false;
            }

            // 检查任务状态
            if (task.getTaskStatus() != 0) { // 0-待领取
                log.info("任务已完成或过期，跳过提醒: taskId={}, status={}", taskId, task.getTaskStatus());
                return false;
            }

            // 检查是否过期
            if (task.getExpireTime() != null && task.getExpireTime().before(new java.util.Date())) {
                log.info("任务已过期，跳过提醒: taskId={}, expireTime={}", taskId, task.getExpireTime());
                return false;
            }

            return true;
            
        } catch (Exception e) {
            log.error("检查任务状态失败: taskId={}", taskId, e);
            return false;
        }
    }

    /**
     * 发送当前阶段的提醒通知并更新提醒记录状态
     */
    private boolean sendCurrentStageReminder(String taskId, Integer reminderStage, String userId, Integer giftLevel) {
        Date sendTime = new Date();
        
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(userId, taskId);
            if (task == null) {
                log.warn("任务不存在，无法发送提醒: taskId={}", taskId);
                return false;
            }

            // 发送提醒通知
            boolean sent = notificationService.sendGiftReminderNotification(
                userId, giftLevel, reminderStage, task.getExpireTime());
            
            // 更新提醒记录状态
            if (sent) {
                // 发送成功，更新状态为SENT
                boolean statusUpdated = updateReminderRecordStatus(taskId, userId, reminderStage, true, sendTime);
                log.info("发送提醒通知成功: taskId={}, userId={}, stage={}, statusUpdated={}", 
                    taskId, userId, reminderStage, statusUpdated);
            } else {
                // 发送失败，更新状态为FAILED
                boolean statusUpdated = updateReminderRecordStatus(taskId, userId, reminderStage, false, sendTime);
                log.warn("发送提醒通知失败: taskId={}, userId={}, stage={}, statusUpdated={}", 
                    taskId, userId, reminderStage, statusUpdated);
            }

            return sent;

        } catch (Exception e) {
            log.error("发送提醒通知异常: taskId={}, stage={}", taskId, reminderStage, e);
            
            // 发生异常，更新状态为FAILED
            try {
                updateReminderRecordStatus(taskId, userId, reminderStage, false, sendTime);
            } catch (Exception updateEx) {
                log.error("更新异常提醒记录状态失败: taskId={}, stage={}", taskId, reminderStage, updateEx);
            }
            
            return false;
        }
    }

    /**
     * 更新提醒记录状态
     */
    private boolean updateReminderRecordStatus(String taskId, String userId, Integer reminderStage, boolean sent, Date sendTime) {
        try {
            if (sent) {
                // 标记为已发送
                return reminderService.markReminderAsSentByTaskAndStage(taskId, userId, reminderStage, sendTime);
            } else {
                // 标记为发送失败
                return reminderService.markReminderAsFailedByTaskAndStage(taskId, userId, reminderStage);
            }
        } catch (Exception e) {
            log.error("更新提醒记录状态失败: taskId={}, stage={}, sent={}", taskId, reminderStage, sent, e);
            return false;
        }
    }

    /**
     * 取消提醒记录（任务已完成或过期时）
     */
    private void cancelReminderRecord(String taskId, String userId, Integer reminderStage) {
        try {
            boolean cancelled = reminderService.cancelReminderByTaskAndStage(taskId, userId, reminderStage);
            log.info("取消提醒记录: taskId={}, userId={}, stage={}, cancelled={}", 
                taskId, userId, reminderStage, cancelled);
        } catch (Exception e) {
            log.error("取消提醒记录失败: taskId={}, stage={}", taskId, reminderStage, e);
        }
    }
} 