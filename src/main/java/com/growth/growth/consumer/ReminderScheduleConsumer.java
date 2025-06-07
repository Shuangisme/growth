package com.growth.growth.consumer;

import com.alibaba.fastjson2.JSON;
import com.growth.growth.config.GrowthMQConfig;
import com.growth.growth.model.mq.ReminderMessage;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.po.ReminderRecord;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.ReminderService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 提醒调度消息消费者
 * 处理延迟消息到期后的提醒发送逻辑
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
@RocketMQMessageListener(
        topic = GrowthMQConfig.Topics.REMINDER_SCHEDULE,
        consumerGroup = "reminder-schedule-consumer-group",
        consumeMode = org.apache.rocketmq.spring.annotation.ConsumeMode.CONCURRENTLY,
        consumeThreadMax = 8
)
public class ReminderScheduleConsumer implements RocketMQListener<String> {

    @Autowired
    private ReminderService reminderService;
    
    @Autowired
    private GrowthGiftTaskService giftTaskService;

    @Override
    public void onMessage(String message) {
        log.info("收到延迟提醒消息: {}", message);
        
        try {
            // 解析消息体
            ReminderMessage reminderMessage = JSON.parseObject(message, ReminderMessage.class);
            if (reminderMessage == null) {
                log.warn("解析提醒消息失败: {}", message);
                return;
            }
            
            // 参数验证
            if (!validateMessage(reminderMessage)) {
                log.warn("提醒消息参数验证失败: {}", reminderMessage);
                return;
            }
            
            // 处理延迟提醒消息
            processReminderMessage(reminderMessage);
            
        } catch (Exception e) {
            log.error("处理延迟提醒消息异常: {}", e.getMessage(), e);
            // 抛出异常让RocketMQ进行重试
            throw new RuntimeException("处理提醒消息失败", e);
        }
    }
    
    /**
     * 验证消息参数
     */
    private boolean validateMessage(ReminderMessage reminderMessage) {
        if (reminderMessage.getTaskId() == null || reminderMessage.getTaskId().trim().isEmpty()) {
            log.warn("提醒消息缺少任务ID");
            return false;
        }
        
        if (reminderMessage.getUserId() == null || reminderMessage.getUserId().trim().isEmpty()) {
            log.warn("提醒消息缺少用户ID");
            return false;
        }
        
        if (reminderMessage.getReminderType() == null) {
            log.warn("提醒消息缺少提醒类型");
            return false;
        }
        
        return true;
    }
    
    /**
     * 处理延迟提醒消息
     */
    private void processReminderMessage(ReminderMessage reminderMessage) {
        String taskId = reminderMessage.getTaskId();
        String userId = reminderMessage.getUserId();
        
        log.info("开始处理延迟提醒，任务ID: {}, 用户ID: {}, 提醒类型: {}", 
                taskId, userId, reminderMessage.getReminderType());
        
        // 1. 查询任务当前状态
        GrowthGiftTask task = giftTaskService.getTaskById(taskId);
        if (task == null) {
            log.warn("任务不存在，忽略提醒消息，任务ID: {}", taskId);
            return;
        }
        
        // 2. 判断是否需要执行提醒
        if (!shouldSendReminder(task, reminderMessage)) {
            log.info("任务状态不需要提醒，任务ID: {}, 状态: {}", taskId, task.getTaskStatus());
            return;
        }
        
        // 3. 发送提醒消息
        boolean sendSuccess = sendReminderNotification(task, reminderMessage);
        
        // 4. 记录提醒日志到reminder_record表
        recordReminderLog(reminderMessage, sendSuccess);
        
        log.info("延迟提醒处理完成，任务ID: {}, 发送结果: {}", taskId, sendSuccess);
    }
    
    /**
     * 判断是否需要发送提醒
     */
    private boolean shouldSendReminder(GrowthGiftTask task, ReminderMessage reminderMessage) {
        // 任务状态检查
        Integer taskStatus = task.getTaskStatus();
        
        // 任务已完成或过期，不需要提醒
        if (GrowthGiftTask.TaskStatus.RECEIVED.getCode().equals(taskStatus) ||
            GrowthGiftTask.TaskStatus.EXPIRED.getCode().equals(taskStatus)) {
            log.info("任务已完成或过期，无需提醒，任务ID: {}, 状态: {}", task.getTaskId(), taskStatus);
            return false;
        }
        
        // 检查任务是否过期
        if (task.getExpireTime() != null && task.getExpireTime().before(new java.util.Date())) {
            log.info("任务已过期，无需提醒，任务ID: {}, 过期时间: {}", task.getTaskId(), task.getExpireTime());
            return false;
        }
        
        // 只对未领取状态的任务发送提醒
        return GrowthGiftTask.TaskStatus.UNCLAIMED.getCode().equals(taskStatus);
    }
    
    /**
     * 发送提醒通知
     */
    private boolean sendReminderNotification(GrowthGiftTask task, ReminderMessage reminderMessage) {
        try {
            // 生成提醒内容
            String content = generateReminderContent(task, reminderMessage);
            
            // 根据提醒渠道发送通知
            boolean sendResult = sendNotificationByChannel(
                    reminderMessage.getUserId(),
                    content,
                    reminderMessage.getReminderChannel()
            );
            
            if (sendResult) {
                log.info("提醒通知发送成功，任务ID: {}, 用户ID: {}, 渠道: {}", 
                        task.getTaskId(), reminderMessage.getUserId(), reminderMessage.getReminderChannel());
            } else {
                log.warn("提醒通知发送失败，任务ID: {}, 用户ID: {}, 渠道: {}", 
                        task.getTaskId(), reminderMessage.getUserId(), reminderMessage.getReminderChannel());
            }
            
            return sendResult;
            
        } catch (Exception e) {
            log.error("发送提醒通知异常，任务ID: {}", task.getTaskId(), e);
            return false;
        }
    }
    
    /**
     * 生成提醒内容
     */
    private String generateReminderContent(GrowthGiftTask task, ReminderMessage reminderMessage) {
        Integer reminderType = reminderMessage.getReminderType();
        
        if (reminderType.equals(ReminderRecord.ReminderType.IMMEDIATE.getCode())) {
            return String.format("恭喜您升级到%d级！有新的成长礼等您领取，快来查看吧！", task.getGiftLevel());
        } else if (reminderType.equals(ReminderRecord.ReminderType.SCHEDULED.getCode())) {
            return String.format("您有%d级的成长礼未领取，记得及时领取哦！", task.getGiftLevel());
        } else if (reminderType.equals(ReminderRecord.ReminderType.URGENT.getCode())) {
            return String.format("您的%d级成长礼即将过期，请尽快领取！", task.getGiftLevel());
        }
        
        return "您有新的成长礼待领取";
    }
    
    /**
     * 根据渠道发送通知
     */
    private boolean sendNotificationByChannel(String userId, String content, Integer channel) {
        try {
            // 这里应该根据渠道类型调用相应的通知服务
            // 比如站内信服务、推送服务、短信服务等
            log.info("发送通知，用户ID: {}, 内容: {}, 渠道: {}", userId, content, channel);
            
            // 模拟发送成功
            return true;
        } catch (Exception e) {
            log.error("发送通知异常，用户ID: {}, 渠道: {}", userId, channel, e);
            return false;
        }
    }
    
    /**
     * 记录提醒日志
     */
    private void recordReminderLog(ReminderMessage reminderMessage, boolean sendSuccess) {
        try {
            // 更新或创建提醒记录
            String reminderId = reminderMessage.getMessageId();
            Integer status = sendSuccess ? 
                    ReminderRecord.ReminderStatus.SENT.getCode() : 
                    ReminderRecord.ReminderStatus.FAILED.getCode();
            
            boolean updateResult = reminderService.updateReminderStatus(
                    reminderId, status, new java.util.Date()
            );
            
            if (updateResult) {
                log.debug("提醒记录状态更新成功，提醒ID: {}, 状态: {}", reminderId, status);
            } else {
                log.warn("提醒记录状态更新失败，提醒ID: {}, 状态: {}", reminderId, status);
            }
            
        } catch (Exception e) {
            log.error("记录提醒日志异常，消息ID: {}", reminderMessage.getMessageId(), e);
        }
    }
} 