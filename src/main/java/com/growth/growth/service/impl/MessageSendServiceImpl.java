package com.growth.growth.service.impl;

import com.alibaba.fastjson2.JSON;
import com.growth.growth.config.GrowthMQConfig;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.MessageSendService;
import com.growth.growth.util.UuidUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 消息发送服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class MessageSendServiceImpl implements MessageSendService {

    @Autowired
    @Qualifier("growthMQProducer")
    private DefaultMQProducer mqProducer;

    @Override
    public String sendUpgradeEvent(String userId, Integer oldLevel, Integer newLevel, Date upgradeTime) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("userId", userId);
            messageData.put("oldLevel", oldLevel);
            messageData.put("newLevel", newLevel);
            messageData.put("upgradeTime", upgradeTime);
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            Message message = new Message(
                GrowthMQConfig.Topics.GROWTH_UPGRADE,
                GrowthMQConfig.Tags.LEVEL_UPGRADE,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(userId); // 设置消息Key为用户ID

            SendResult result = mqProducer.send(message);
            log.info("发送用户升级事件成功: userId={}, {}级->{}级, messageId={}", 
                userId, oldLevel, newLevel, result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送用户升级事件失败: userId={}, {}级->{}级", userId, oldLevel, newLevel, e);
            return null;
        }
    }

    @Override
    public String sendGiftTaskCreatedEvent(GrowthGiftTask task) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("taskId", task.getTaskId());
            messageData.put("userId", task.getUserId());
            messageData.put("giftLevel", task.getGiftLevel());
            messageData.put("createTime", task.getCreateTime());
            messageData.put("expireTime", task.getExpireTime());
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            Message message = new Message(
                GrowthMQConfig.Topics.GROWTH_UPGRADE,
                GrowthMQConfig.Tags.GIFT_TASK_CREATED,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(task.getUserId());

            SendResult result = mqProducer.send(message);
            log.info("发送成长礼任务创建事件成功: taskId={}, userId={}, level={}, messageId={}", 
                task.getTaskId(), task.getUserId(), task.getGiftLevel(), result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送成长礼任务创建事件失败: taskId={}", task.getTaskId(), e);
            return null;
        }
    }

    @Override
    public String sendImmediateReminder(String taskId, String userId, Integer level) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("taskId", taskId);
            messageData.put("userId", userId);
            messageData.put("level", level);
            messageData.put("reminderType", "IMMEDIATE");
            messageData.put("reminderDay", 0);
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            Message message = new Message(
                GrowthMQConfig.Topics.REMINDER_SCHEDULE,
                GrowthMQConfig.Tags.IMMEDIATE_REMINDER,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(userId);
            // 立即提醒设置5秒延迟（防止事务还未提交）
            message.setDelayTimeLevel(GrowthMQConfig.DelayLevels.LEVEL_5S);

            SendResult result = mqProducer.send(message);
            log.info("发送立即提醒消息成功: taskId={}, userId={}, level={}, messageId={}", 
                taskId, userId, level, result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送立即提醒消息失败: taskId={}, userId={}", taskId, userId, e);
            return null;
        }
    }

    @Override
    public String sendDelayedReminder(String taskId, String userId, Integer level, 
                                    String reminderType, long delayTime) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("taskId", taskId);
            messageData.put("userId", userId);
            messageData.put("level", level);
            messageData.put("reminderType", reminderType);
            messageData.put("delayTime", delayTime);
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            String tag = getTagByReminderType(reminderType);
            
            Message message = new Message(
                GrowthMQConfig.Topics.REMINDER_SCHEDULE,
                tag,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(userId);
            
            // 根据延迟时间计算延迟级别
            int delayLevel = calculateDelayLevel(delayTime);
            if (delayLevel > 0) {
                message.setDelayTimeLevel(delayLevel);
            }

            SendResult result = mqProducer.send(message);
            log.info("发送延迟提醒消息成功: taskId={}, userId={}, reminderType={}, delayTime={}ms, messageId={}", 
                taskId, userId, reminderType, delayTime, result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送延迟提醒消息失败: taskId={}, userId={}, reminderType={}", 
                taskId, userId, reminderType, e);
            return null;
        }
    }

    @Override
    public List<String> sendAllTaskReminders(GrowthGiftTask task) {
        List<String> messageIds = new ArrayList<>();
        
        try {
            // 1. 立即提醒（T+0，5秒延迟等事务提交）
            String immediateId = sendImmediateReminder(task.getTaskId(), task.getUserId(), task.getGiftLevel());
            if (immediateId != null) {
                messageIds.add(immediateId);
            }

            // 2. 发送延迟提醒
            Date upgradeTime = task.getUpgradeTime();
            
            // T+7天: 常规提醒
            long day7Delay = TimeUnit.DAYS.toMillis(7);
            String day7Id = sendDelayedReminder(task.getTaskId(), task.getUserId(), 
                task.getGiftLevel(), "NORMAL", day7Delay);
            if (day7Id != null) {
                messageIds.add(day7Id);
            }

            // T+23天: 紧急提醒1
            long day23Delay = TimeUnit.DAYS.toMillis(23);
            String day23Id = sendDelayedReminder(task.getTaskId(), task.getUserId(), 
                task.getGiftLevel(), "URGENT", day23Delay);
            if (day23Id != null) {
                messageIds.add(day23Id);
            }

            // T+27天: 紧急提醒2
            long day27Delay = TimeUnit.DAYS.toMillis(27);
            String day27Id = sendDelayedReminder(task.getTaskId(), task.getUserId(), 
                task.getGiftLevel(), "URGENT", day27Delay);
            if (day27Id != null) {
                messageIds.add(day27Id);
            }

            // T+29天: 最后提醒
            long day29Delay = TimeUnit.DAYS.toMillis(29);
            String day29Id = sendDelayedReminder(task.getTaskId(), task.getUserId(), 
                task.getGiftLevel(), "FINAL", day29Delay);
            if (day29Id != null) {
                messageIds.add(day29Id);
            }

            // T+30天: 任务过期处理
            String expireId = sendTaskExpireMessage(task.getTaskId(), task.getUserId(), task.getExpireTime());
            if (expireId != null) {
                messageIds.add(expireId);
            }

            log.info("批量发送任务提醒完成: taskId={}, 共发送{}条消息", task.getTaskId(), messageIds.size());
            
        } catch (Exception e) {
            log.error("批量发送任务提醒失败: taskId={}", task.getTaskId(), e);
        }
        
        return messageIds;
    }

    @Override
    public String sendTaskExpireMessage(String taskId, String userId, Date expireTime) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("taskId", taskId);
            messageData.put("userId", userId);
            messageData.put("expireTime", expireTime);
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            Message message = new Message(
                GrowthMQConfig.Topics.TASK_EXPIRE,
                GrowthMQConfig.Tags.TASK_EXPIRED,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(userId);
            
            // 计算到过期时间的延迟
            long delay = expireTime.getTime() - System.currentTimeMillis();
            int delayLevel = calculateDelayLevel(delay);
            if (delayLevel > 0) {
                message.setDelayTimeLevel(delayLevel);
            }

            SendResult result = mqProducer.send(message);
            log.info("发送任务过期消息成功: taskId={}, expireTime={}, messageId={}", 
                taskId, expireTime, result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送任务过期消息失败: taskId={}", taskId, e);
            return null;
        }
    }

    @Override
    public String sendGiftReceiveEvent(String taskId, String userId, Integer level, Date receiveTime) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("taskId", taskId);
            messageData.put("userId", userId);
            messageData.put("level", level);
            messageData.put("receiveTime", receiveTime);
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            Message message = new Message(
                GrowthMQConfig.Topics.GROWTH_UPGRADE,
                GrowthMQConfig.Tags.GIFT_RECEIVED,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(userId);

            SendResult result = mqProducer.send(message);
            log.info("发送成长礼领取事件成功: taskId={}, userId={}, level={}, messageId={}", 
                taskId, userId, level, result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送成长礼领取事件失败: taskId={}, userId={}", taskId, userId, e);
            return null;
        }
    }

    @Override
    public String sendUpgradeRewardEvent(Map<String, Object> rewardData) {
        try {
            Map<String, Object> messageData = new HashMap<>(rewardData);
            messageData.put("messageId", UuidUtil.generateId());
            messageData.put("timestamp", System.currentTimeMillis());

            Message message = new Message(
                GrowthMQConfig.Topics.GROWTH_UPGRADE,
                GrowthMQConfig.Tags.UPGRADE_REWARD,
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            String userId = (String) rewardData.get("userId");
            if (userId != null) {
                message.setKeys(userId);
            }

            SendResult result = mqProducer.send(message);
            log.info("发送升级奖励事件成功: userId={}, messageId={}", userId, result.getMsgId());
            
            return result.getMsgId();
        } catch (Exception e) {
            log.error("发送升级奖励事件失败: rewardData={}", rewardData, e);
            return null;
        }
    }

    @Override
    public boolean cancelDelayedMessage(String messageId) {
        // 注意：RocketMQ目前不支持直接撤销已发送的延迟消息
        // 这里可以通过在消费端检查任务状态来实现逻辑撤销
        log.warn("RocketMQ不支持直接撤销延迟消息，消息ID: {}", messageId);
        return false;
    }

    @Override
    public int batchCancelDelayedMessages(List<String> messageIds) {
        // 批量撤销暂时不支持，记录日志
        log.warn("RocketMQ不支持批量撤销延迟消息，消息数量: {}", messageIds.size());
        return 0;
    }

    /**
     * 根据提醒类型获取对应的Tag
     */
    private String getTagByReminderType(String reminderType) {
        return switch (reminderType.toUpperCase()) {
            case "IMMEDIATE" -> GrowthMQConfig.Tags.IMMEDIATE_REMINDER;
            case "NORMAL" -> GrowthMQConfig.Tags.NORMAL_REMINDER;
            case "URGENT" -> GrowthMQConfig.Tags.URGENT_REMINDER;
            case "FINAL" -> GrowthMQConfig.Tags.FINAL_REMINDER;
            default -> GrowthMQConfig.Tags.NORMAL_REMINDER;
        };
    }

    /**
     * 根据延迟时间计算RocketMQ延迟级别
     * 注意：RocketMQ只支持固定的18个延迟级别，这里做近似映射
     */
    private int calculateDelayLevel(long delayTimeMs) {
        long delaySeconds = delayTimeMs / 1000;
        
        if (delaySeconds <= 1) return GrowthMQConfig.DelayLevels.LEVEL_1S;
        if (delaySeconds <= 5) return GrowthMQConfig.DelayLevels.LEVEL_5S;
        if (delaySeconds <= 10) return GrowthMQConfig.DelayLevels.LEVEL_10S;
        if (delaySeconds <= 30) return GrowthMQConfig.DelayLevels.LEVEL_30S;
        if (delaySeconds <= 60) return GrowthMQConfig.DelayLevels.LEVEL_1M;
        if (delaySeconds <= 120) return GrowthMQConfig.DelayLevels.LEVEL_2M;
        if (delaySeconds <= 180) return GrowthMQConfig.DelayLevels.LEVEL_3M;
        if (delaySeconds <= 240) return GrowthMQConfig.DelayLevels.LEVEL_4M;
        if (delaySeconds <= 300) return GrowthMQConfig.DelayLevels.LEVEL_5M;
        if (delaySeconds <= 360) return GrowthMQConfig.DelayLevels.LEVEL_6M;
        if (delaySeconds <= 420) return GrowthMQConfig.DelayLevels.LEVEL_7M;
        if (delaySeconds <= 480) return GrowthMQConfig.DelayLevels.LEVEL_8M;
        if (delaySeconds <= 540) return GrowthMQConfig.DelayLevels.LEVEL_9M;
        if (delaySeconds <= 600) return GrowthMQConfig.DelayLevels.LEVEL_10M;
        if (delaySeconds <= 1200) return GrowthMQConfig.DelayLevels.LEVEL_20M;
        if (delaySeconds <= 1800) return GrowthMQConfig.DelayLevels.LEVEL_30M;
        if (delaySeconds <= 3600) return GrowthMQConfig.DelayLevels.LEVEL_1H;
        if (delaySeconds <= 7200) return GrowthMQConfig.DelayLevels.LEVEL_2H;
        
        // 超过2小时的延迟，使用最大级别
        return GrowthMQConfig.DelayLevels.LEVEL_2H;
    }
} 