package com.growth.growth.consumer;

import com.alibaba.fastjson2.JSON;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.ReminderService;
import com.growth.growth.model.dto.ChainedReminderResult;
import com.growth.growth.model.dto.ChainedReminderMessage;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 链式延迟提醒消息消费者
 * 负责处理成长礼的延迟提醒消息链，根据任务状态决定是否继续发送下一条延迟消息
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
@RocketMQMessageListener(
    topic = "GROWTH_GIFT_REMINDER_TOPIC",
    consumerGroup = "chained-reminder-consumer-group"
)
public class ChainedReminderConsumer implements RocketMQListener<String> {

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    @Autowired
    private ReminderService reminderService;

    @Override
    public void onMessage(String message) {
        log.info("收到链式延迟提醒消息: {}", message);
        
        try {
            // 解析消息体
            ChainedReminderMessage reminderMessage = JSON.parseObject(message, ChainedReminderMessage.class);
            if (reminderMessage == null) {
                log.warn("解析链式提醒消息失败: {}", message);
                return;
            }
            
            String taskId = reminderMessage.getTaskId();
            Integer reminderStage = reminderMessage.getReminderStage();
            
            if (taskId == null || reminderStage == null) {
                log.warn("链式提醒消息缺少必要字段: taskId={}, reminderStage={}", taskId, reminderStage);
                return;
            }
            
            log.info("开始处理任务{}的第{}阶段提醒", taskId, reminderStage);
            
            // 处理链式延迟消息
            ChainedReminderResult result = 
                growthGiftTaskService.processChainedReminderMessage(taskId, reminderStage);
            
            if (!result.isSuccess()) {
                log.error("处理任务{}的第{}阶段提醒失败: {}", taskId, reminderStage, result.getMessage());
                return;
            }
            
            // 根据处理结果决定后续操作
            if (result.isShouldSendReminder()) {
                // 发送当前阶段的提醒消息
                boolean sent = sendReminderNotification(taskId, reminderStage, reminderMessage);
                if (sent) {
                    log.info("任务{}的第{}阶段提醒消息发送成功", taskId, reminderStage);
                } else {
                    log.warn("任务{}的第{}阶段提醒消息发送失败", taskId, reminderStage);
                }
            } else {
                log.info("任务{}的第{}阶段无需发送提醒消息: {}", taskId, reminderStage, result.getMessage());
            }
            
            // 判断是否需要继续链式提醒
            if (result.isShouldContinueChain() && result.getNextStage() != null) {
                // 发送下一阶段的延迟消息
                boolean nextSent = growthGiftTaskService.sendNextChainedReminderMessage(taskId, result.getNextStage());
                if (nextSent) {
                    log.info("任务{}的第{}阶段延迟消息发送成功", taskId, result.getNextStage());
                } else {
                    log.warn("任务{}的第{}阶段延迟消息发送失败", taskId, result.getNextStage());
                }
            } else {
                log.info("任务{}的链式提醒结束，状态: {}", taskId, result.getTaskStatus());
            }
            
        } catch (Exception e) {
            log.error("处理链式延迟提醒消息异常: {}", e.getMessage(), e);
            // 这里可以考虑重试机制或者发送到死信队列
            throw e; // 让RocketMQ进行重试
        }
    }

    /**
     * 发送提醒通知
     * @param taskId 任务ID
     * @param reminderStage 提醒阶段
     * @param reminderMessage 原始消息
     * @return 是否发送成功
     */
    private boolean sendReminderNotification(String taskId, Integer reminderStage, ChainedReminderMessage reminderMessage) {
        try {
            String userId = reminderMessage.getUserId();
            Integer giftLevel = reminderMessage.getGiftLevel();
            
            // 根据提醒阶段生成不同的提醒内容
            String reminderContent = generateReminderContent(reminderStage, giftLevel);
            
            // 创建提醒记录并发送即时提醒
            Date scheduledTime = new Date(); // 立即发送
            String reminderId = reminderService.createTaskReminder(taskId, userId, reminderStage, scheduledTime);
            
            if (reminderId != null) {
                // 发送提醒
                return reminderService.sendReminder(reminderId);
            }
            
            return false;
            
        } catch (Exception e) {
            log.error("发送任务{}的提醒通知失败: {}", taskId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 根据提醒阶段生成提醒内容
     * @param reminderStage 提醒阶段
     * @param giftLevel 成长礼等级
     * @return 提醒内容
     */
    private String generateReminderContent(Integer reminderStage, Integer giftLevel) {
        switch (reminderStage) {
            case 0:
                return String.format("恭喜您升级到Lv.%d！您的专属成长礼已准备好，快来领取吧！", giftLevel);
            case 1:
                return String.format("您的Lv.%d成长礼还未领取，礼包内容丰富，不要错过哦！", giftLevel);
            case 2:
                return String.format("提醒：您的Lv.%d成长礼即将过期，请尽快领取！", giftLevel);
            case 3:
                return String.format("最后提醒：您的Lv.%d成长礼还有2天过期，请及时领取！", giftLevel);
            case 4:
                return String.format("紧急提醒：您的Lv.%d成长礼明天就要过期了，千万别错过！", giftLevel);
            default:
                return String.format("您有Lv.%d的成长礼待领取", giftLevel);
        }
    }
} 