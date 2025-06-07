package com.growth.growth.consumer;

import com.alibaba.fastjson2.JSON;
import com.growth.growth.config.GrowthMQConfig;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.ReminderService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 成长系统消息消费者
 * 处理延迟提醒消息和任务过期消息
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class GrowthMessageConsumer {

    @Value("${rocketmq.name-server:127.0.0.1:9876}")
    private String nameServer;

    @Value("${rocketmq.consumer.group:growth-consumer-group}")
    private String consumerGroup;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    private DefaultMQPushConsumer reminderConsumer;
    private DefaultMQPushConsumer taskExpireConsumer;

    /**
     * 初始化消费者
     */
    @PostConstruct
    public void initConsumers() {
        try {
            // 初始化提醒消息消费者
            initReminderConsumer();
            
            // 初始化任务过期消息消费者
            initTaskExpireConsumer();
            
            log.info("成长系统消息消费者初始化完成");
            
        } catch (Exception e) {
            log.error("初始化成长系统消息消费者失败", e);
        }
    }

    /**
     * 初始化提醒消息消费者
     */
    private void initReminderConsumer() throws Exception {
        reminderConsumer = new DefaultMQPushConsumer();
        reminderConsumer.setConsumerGroup(consumerGroup + "-reminder");
        reminderConsumer.setNamesrvAddr(nameServer);
        
        // 订阅提醒相关消息
        reminderConsumer.subscribe(GrowthMQConfig.Topics.REMINDER_SCHEDULE, "*");
        
        // 设置消费者参数
        reminderConsumer.setConsumeMessageBatchMaxSize(1);
        reminderConsumer.setConsumeThreadMin(2);
        reminderConsumer.setConsumeThreadMax(5);
        
        // 设置消息监听器
        reminderConsumer.registerMessageListener(new ReminderMessageListener());
        
        // 启动消费者
        reminderConsumer.start();
        
        log.info("提醒消息消费者启动成功");
    }

    /**
     * 初始化任务过期消息消费者
     */
    private void initTaskExpireConsumer() throws Exception {
        taskExpireConsumer = new DefaultMQPushConsumer();
        taskExpireConsumer.setConsumerGroup(consumerGroup + "-expire");
        taskExpireConsumer.setNamesrvAddr(nameServer);
        
        // 订阅任务过期消息
        taskExpireConsumer.subscribe(GrowthMQConfig.Topics.TASK_EXPIRE, "*");
        
        // 设置消费者参数
        taskExpireConsumer.setConsumeMessageBatchMaxSize(1);
        taskExpireConsumer.setConsumeThreadMin(1);
        taskExpireConsumer.setConsumeThreadMax(3);
        
        // 设置消息监听器
        taskExpireConsumer.registerMessageListener(new TaskExpireMessageListener());
        
        // 启动消费者
        taskExpireConsumer.start();
        
        log.info("任务过期消息消费者启动成功");
    }

    /**
     * 销毁消费者
     */
    @PreDestroy
    public void destroyConsumers() {
        try {
            if (reminderConsumer != null) {
                reminderConsumer.shutdown();
                log.info("提醒消息消费者已关闭");
            }
            
            if (taskExpireConsumer != null) {
                taskExpireConsumer.shutdown();
                log.info("任务过期消息消费者已关闭");
            }
            
        } catch (Exception e) {
            log.error("关闭消费者失败", e);
        }
    }

    /**
     * 提醒消息监听器
     */
    private class ReminderMessageListener implements MessageListenerConcurrently {

        @Override
        public ConsumeConcurrentlyStatus consumeMessage(
                List<MessageExt> messages,
                ConsumeConcurrentlyContext context) {
            
            for (MessageExt message : messages) {
                try {
                    processReminderMessage(message);
                } catch (Exception e) {
                    log.error("处理提醒消息失败: msgId={}, topic={}, tags={}", 
                        message.getMsgId(), message.getTopic(), message.getTags(), e);
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
            }
            
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        }
    }

    /**
     * 任务过期消息监听器
     */
    private class TaskExpireMessageListener implements MessageListenerConcurrently {

        @Override
        public ConsumeConcurrentlyStatus consumeMessage(
                List<MessageExt> messages,
                ConsumeConcurrentlyContext context) {
            
            for (MessageExt message : messages) {
                try {
                    processTaskExpireMessage(message);
                } catch (Exception e) {
                    log.error("处理任务过期消息失败: msgId={}, topic={}, tags={}", 
                        message.getMsgId(), message.getTopic(), message.getTags(), e);
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
            }
            
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        }
    }

    /**
     * 处理提醒消息
     * @param message 提醒消息
     */
    private void processReminderMessage(MessageExt message) {
        try {
            String content = new String(message.getBody(), "UTF-8");
            Map<String, Object> messageData = JSON.parseObject(content, Map.class);
            
            String taskId = (String) messageData.get("taskId");
            String userId = (String) messageData.get("userId");
            Integer reminderType = (Integer) messageData.get("reminderType");
            String tags = message.getTags();
            
            log.info("处理提醒消息: taskId={}, userId={}, reminderType={}, tags={}", 
                taskId, userId, reminderType, tags);

            // 1. 查询任务详情
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("成长礼任务不存在，跳过提醒: taskId={}", taskId);
                return;
            }

            // 2. 检查任务状态
            if (task.getTaskStatus() != 0) { // 0-待领取
                log.info("任务已不是待领取状态，跳过提醒: taskId={}, status={}", taskId, task.getTaskStatus());
                return;
            }

            // 3. 检查任务是否过期
            if (task.getExpireTime().before(new Date())) {
                log.info("任务已过期，跳过提醒: taskId={}, expireTime={}", taskId, task.getExpireTime());
                return;
            }

            // 4. 根据提醒类型处理
            boolean reminderResult = false;
            switch (reminderType) {
                case 1: // 立即提醒
                    reminderResult = handleImmediateReminder(task, messageData);
                    break;
                case 2: // 常规提醒
                    reminderResult = handleNormalReminder(task, messageData);
                    break;
                case 3: // 紧急提醒
                    reminderResult = handleUrgentReminder(task, messageData);
                    break;
                case 4: // 最后提醒
                    reminderResult = handleFinalReminder(task, messageData);
                    break;
                default:
                    log.warn("未知的提醒类型: tags={}", tags);
                    break;
            }

            if (reminderResult) {
                log.info("提醒处理成功: taskId={}, reminderType={}", taskId, reminderType);
            } else {
                log.error("提醒处理失败: taskId={}, reminderType={}", taskId, reminderType);
            }

        } catch (Exception e) {
            log.error("处理提醒消息异常: msgId={}", message.getMsgId(), e);
            throw new RuntimeException("处理提醒消息失败", e);
        }
    }

    /**
     * 处理任务过期消息
     * @param message 过期消息
     */
    private void processTaskExpireMessage(MessageExt message) {
        try {
            String content = new String(message.getBody(), "UTF-8");
            Map<String, Object> messageData = JSON.parseObject(content, Map.class);
            
            String taskId = (String) messageData.get("taskId");
            String userId = (String) messageData.get("userId");
            
            log.info("处理任务过期消息: taskId={}, userId={}", taskId, userId);

            // 1. 检查任务是否存在
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，跳过过期处理: taskId={}", taskId);
                return;
            }

            // 2. 检查任务状态
            if (task.getTaskStatus() != 0) { // 0-待领取
                log.info("任务已不是待领取状态，跳过过期处理: taskId={}, status={}", taskId, task.getTaskStatus());
                return;
            }

            // 3. 检查是否真的过期
            if (!task.getExpireTime().before(new Date())) {
                log.info("任务尚未过期，跳过过期处理: taskId={}, expireTime={}", taskId, task.getExpireTime());
                return;
            }

            // 4. 处理任务过期
            boolean expireResult = handleTaskExpire(task);
            
            if (expireResult) {
                log.info("任务过期处理成功: taskId={}", taskId);
            } else {
                log.error("任务过期处理失败: taskId={}", taskId);
            }

        } catch (Exception e) {
            log.error("处理任务过期消息异常: msgId={}", message.getMsgId(), e);
            throw new RuntimeException("处理任务过期消息失败", e);
        }
    }

    /**
     * 处理立即提醒
     * @param task 任务
     * @param messageData 消息数据
     * @return 处理结果
     */
    private boolean handleImmediateReminder(GrowthGiftTask task, Map<String, Object> messageData) {
        try {
            // 发送立即提醒通知（注释掉，由通知服务处理）
            /*
            Map<String, Object> notificationData = new HashMap<>();
            notificationData.put("userId", task.getUserId());
            notificationData.put("title", "恭喜升级！成长礼等您领取");
            notificationData.put("content", String.format("恭喜您升级到%d级！专属成长礼已为您准备好，快来领取吧！", task.getGiftLevel()));
            notificationData.put("type", "immediate");
            notificationData.put("taskId", task.getTaskId());
            
            // 发送推送通知
            messageSendService.sendPushNotification(notificationData);
            */
            
            log.info("立即提醒处理: taskId={}, userId={}, level={}", 
                task.getTaskId(), task.getUserId(), task.getGiftLevel());
            
            return true;
            
        } catch (Exception e) {
            log.error("处理立即提醒失败: taskId={}", task.getTaskId(), e);
            return false;
        }
    }

    /**
     * 处理常规提醒
     * @param task 任务
     * @param messageData 消息数据
     * @return 处理结果
     */
    private boolean handleNormalReminder(GrowthGiftTask task, Map<String, Object> messageData) {
        try {
            // 发送常规提醒通知（注释掉，由通知服务处理）
            /*
            Map<String, Object> notificationData = new HashMap<>();
            notificationData.put("userId", task.getUserId());
            notificationData.put("title", "成长礼提醒");
            notificationData.put("content", String.format("您的%d级成长礼还未领取，有效期至%s", 
                task.getGiftLevel(), 
                new SimpleDateFormat("yyyy-MM-dd").format(task.getExpireTime())));
            notificationData.put("type", "normal");
            notificationData.put("taskId", task.getTaskId());
            
            // 发送推送通知
            messageSendService.sendPushNotification(notificationData);
            */
            
            log.info("常规提醒处理: taskId={}, userId={}, level={}", 
                task.getTaskId(), task.getUserId(), task.getGiftLevel());
            
            return true;
            
        } catch (Exception e) {
            log.error("处理常规提醒失败: taskId={}", task.getTaskId(), e);
            return false;
        }
    }

    /**
     * 处理紧急提醒
     * @param task 任务
     * @param messageData 消息数据
     * @return 处理结果
     */
    private boolean handleUrgentReminder(GrowthGiftTask task, Map<String, Object> messageData) {
        try {
            // 发送紧急提醒通知（注释掉，由通知服务处理）
            /*
            Map<String, Object> notificationData = new HashMap<>();
            notificationData.put("userId", task.getUserId());
            notificationData.put("title", "成长礼即将过期！");
            notificationData.put("content", String.format("您的%d级成长礼即将过期，请尽快领取！有效期至%s", 
                task.getGiftLevel(),
                new SimpleDateFormat("yyyy-MM-dd").format(task.getExpireTime())));
            notificationData.put("type", "urgent");
            notificationData.put("taskId", task.getTaskId());
            
            // 发送推送通知+短信提醒
            messageSendService.sendPushNotification(notificationData);
            messageSendService.sendSmsNotification(notificationData);
            */
            
            log.info("紧急提醒处理: taskId={}, userId={}, level={}", 
                task.getTaskId(), task.getUserId(), task.getGiftLevel());
            
            return true;
            
        } catch (Exception e) {
            log.error("处理紧急提醒失败: taskId={}", task.getTaskId(), e);
            return false;
        }
    }

    /**
     * 处理最后提醒
     * @param task 任务
     * @param messageData 消息数据
     * @return 处理结果
     */
    private boolean handleFinalReminder(GrowthGiftTask task, Map<String, Object> messageData) {
        try {
            // 发送最后提醒通知（注释掉，由通知服务处理）
            /*
            Map<String, Object> notificationData = new HashMap<>();
            notificationData.put("userId", task.getUserId());
            notificationData.put("title", "最后机会！成长礼即将失效");
            notificationData.put("content", String.format("您的%d级成长礼明天就要过期了，这是最后的领取机会！", task.getGiftLevel()));
            notificationData.put("type", "final");
            notificationData.put("taskId", task.getTaskId());
            
            // 发送所有通知渠道
            messageSendService.sendPushNotification(notificationData);
            messageSendService.sendSmsNotification(notificationData);
            messageSendService.sendEmailNotification(notificationData);
            */
            
            log.info("最后提醒处理: taskId={}, userId={}, level={}", 
                task.getTaskId(), task.getUserId(), task.getGiftLevel());
            
            return true;
            
        } catch (Exception e) {
            log.error("处理最后提醒失败: taskId={}", task.getTaskId(), e);
            return false;
        }
    }

    /**
     * 处理任务过期
     * @param task 过期任务
     * @return 处理结果
     */
    private boolean handleTaskExpire(GrowthGiftTask task) {
        try {
            // 1. 更新任务状态为过期
            task.setTaskStatus(2); // 2-已过期
            task.setUpdateTime(new Date());
            
            // 2. 取消相关提醒
            reminderService.cancelTaskReminders(task.getTaskId());
            
            // 3. 记录过期事件（注释掉，由统计服务处理）
            /*
            Map<String, Object> expireEventData = new HashMap<>();
            expireEventData.put("taskId", task.getTaskId());
            expireEventData.put("userId", task.getUserId());
            expireEventData.put("level", task.getGiftLevel());
            expireEventData.put("expireTime", new Date());
            
            messageSendService.sendTaskExpireEvent(expireEventData);
            */
            
            log.info("任务过期处理完成: taskId={}, userId={}, level={}", 
                task.getTaskId(), task.getUserId(), task.getGiftLevel());
            
            return true;
            
        } catch (Exception e) {
            log.error("处理任务过期失败: taskId={}", task.getTaskId(), e);
            return false;
        }
    }
} 