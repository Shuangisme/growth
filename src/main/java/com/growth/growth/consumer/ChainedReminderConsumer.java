package com.growth.growth.consumer;

import com.alibaba.fastjson.JSON;
import com.growth.growth.model.dto.ChainedReminderMessage;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.NotificationService;
import com.growth.growth.service.ReminderScheduleService;
import com.growth.growth.config.GrowthMQConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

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
            if (!shouldProcessReminder(taskId)) {
                log.info("任务不需要处理提醒: taskId={}, reminderStage={}", taskId, reminderStage);
                return;
            }

            // 2. 发送当前阶段的提醒通知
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
    private boolean shouldProcessReminder(String taskId) {
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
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
     * 发送当前阶段的提醒通知
     */
    private boolean sendCurrentStageReminder(String taskId, Integer reminderStage, String userId, Integer giftLevel) {
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，无法发送提醒: taskId={}", taskId);
                return false;
            }

            // 发送提醒通知
            boolean sent = notificationService.sendGiftReminderNotification(
                userId, giftLevel, reminderStage, task.getExpireTime());

            if (sent) {
                log.info("发送提醒通知成功: taskId={}, userId={}, stage={}", taskId, userId, reminderStage);
            } else {
                log.warn("发送提醒通知失败: taskId={}, userId={}, stage={}", taskId, userId, reminderStage);
            }

            return sent;

        } catch (Exception e) {
            log.error("发送提醒通知异常: taskId={}, stage={}", taskId, reminderStage, e);
            return false;
        }
    }
} 