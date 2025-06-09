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
    public boolean sendChainedReminderMessage(String taskId, String userId, Integer reminderStage, 
                                            Integer giftLevel, long delayMinutes) {
        try {
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("taskId", taskId);
            messageData.put("userId", userId);
            messageData.put("reminderStage", reminderStage);
            messageData.put("giftLevel", giftLevel);
            messageData.put("createTimestamp", System.currentTimeMillis());
            messageData.put("messageId", UuidUtil.generateId());

            Message message = new Message(
                "GROWTH_GIFT_REMINDER_TOPIC",  // 与ChainedReminderConsumer监听的Topic一致
                "CHAINED_REMINDER",
                JSON.toJSONString(messageData).getBytes(StandardCharsets.UTF_8)
            );
            
            message.setKeys(userId);
            
            // 根据延迟时间设置延迟级别
            if (delayMinutes > 0) {
                long delayTimeMs = delayMinutes * 60 * 1000; // 转换为毫秒
                int delayLevel = calculateDelayLevel(delayTimeMs);
                if (delayLevel > 0) {
                    message.setDelayTimeLevel(delayLevel);
                }
            }

            SendResult result = mqProducer.send(message);
            log.info("发送链式延迟提醒消息成功: taskId={}, userId={}, stage={}, delayMinutes={}, messageId={}", 
                taskId, userId, reminderStage, delayMinutes, result.getMsgId());
            
            return true;
        } catch (Exception e) {
            log.error("发送链式延迟提醒消息失败: taskId={}, userId={}, stage={}", 
                taskId, userId, reminderStage, e);
            return false;
        }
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