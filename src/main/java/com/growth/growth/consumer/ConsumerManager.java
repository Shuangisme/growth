package com.growth.growth.consumer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;

/**
 * 消费者管理器
 * 用于统一管理所有消息消费者的状态和监控
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class ConsumerManager {

    @Autowired
    private ApplicationContext applicationContext;
    
    /**
     * 消费者实例映射
     */
    private final Map<String, Object> consumerMap = new HashMap<>();
    
    /**
     * 消费者状态映射
     */
    private final Map<String, Boolean> consumerStatusMap = new HashMap<>();

    @PostConstruct
    public void init() {
        // 初始化所有消费者
        initializeConsumers();
        
        log.info("消费者管理器初始化完成，共注册 {} 个消费者", consumerMap.size());
    }
    
    /**
     * 初始化所有消费者
     */
    private void initializeConsumers() {
        try {
            // 注册提醒调度消费者
            ReminderScheduleConsumer reminderScheduleConsumer = applicationContext.getBean(ReminderScheduleConsumer.class);
            registerConsumer("ReminderScheduleConsumer", reminderScheduleConsumer);
            
            // 注册成长礼领取消费者
            GiftReceiveConsumer giftReceiveConsumer = applicationContext.getBean(GiftReceiveConsumer.class);
            registerConsumer("GiftReceiveConsumer", giftReceiveConsumer);
            
            // 注册任务过期消费者
            TaskExpireConsumer taskExpireConsumer = applicationContext.getBean(TaskExpireConsumer.class);
            registerConsumer("TaskExpireConsumer", taskExpireConsumer);
            
            log.info("所有消费者初始化完成");
            
        } catch (Exception e) {
            log.error("初始化消费者异常", e);
        }
    }
    
    /**
     * 注册消费者
     */
    private void registerConsumer(String consumerName, Object consumer) {
        consumerMap.put(consumerName, consumer);
        consumerStatusMap.put(consumerName, true);
        log.info("成功注册消费者: {}", consumerName);
    }
    
    /**
     * 获取所有消费者状态
     */
    public Map<String, Object> getAllConsumerStatus() {
        Map<String, Object> statusInfo = new HashMap<>();
        
        for (Map.Entry<String, Boolean> entry : consumerStatusMap.entrySet()) {
            String consumerName = entry.getKey();
            Boolean status = entry.getValue();
            
            Map<String, Object> consumerInfo = new HashMap<>();
            consumerInfo.put("status", status ? "运行中" : "已停止");
            consumerInfo.put("class", consumerMap.get(consumerName).getClass().getSimpleName());
            
            statusInfo.put(consumerName, consumerInfo);
        }
        
        return statusInfo;
    }
    
    /**
     * 获取消费者统计信息
     */
    public Map<String, Object> getConsumerStatistics() {
        Map<String, Object> statistics = new HashMap<>();
        
        int totalConsumers = consumerMap.size();
        int runningConsumers = (int) consumerStatusMap.values().stream().mapToInt(status -> status ? 1 : 0).sum();
        int stoppedConsumers = totalConsumers - runningConsumers;
        
        statistics.put("totalConsumers", totalConsumers);
        statistics.put("runningConsumers", runningConsumers);
        statistics.put("stoppedConsumers", stoppedConsumers);
        statistics.put("consumerNames", consumerMap.keySet());
        
        return statistics;
    }
} 