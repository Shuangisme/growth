package com.growth.growth.config;

import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 成长系统RocketMQ配置
 * @author JavaKing   VX： king_987_122
 */
@Configuration
public class GrowthMQConfig {

    @Value("${rocketmq.name-server:127.0.0.1:9876}")
    private String nameServer;
    
    @Value("${rocketmq.producer.group:growth-producer-group}")
    private String producerGroup;

    /**
     * 消息主题定义
     */
    public static class Topics {
        /** 成长值变更（Canal监听） */
        public static final String POINTS_GROWTH_CHANGE = "POINTS_GROWTH_CHANGE";
        
        /** 用户升级事件 */
        public static final String GROWTH_UPGRADE = "GROWTH_UPGRADE";
        
        /** 提醒调度事件（延迟消息） */
        public static final String REMINDER_SCHEDULE = "growth_reminder_schedule";
        
        /** 任务过期事件（延迟消息） */
        public static final String TASK_EXPIRE = "growth_task_expire";
        
        /** 成长礼领取事件 */
        public static final String GIFT_RECEIVE = "growth_gift_receive";
        
        /** 通知发送主题（对接通知服务） */
        public static final String NOTIFICATION_SEND = "NOTIFICATION_SEND";
        
        /** 优惠券发放主题（对接优惠券服务） */
        public static final String COUPON_ISSUE = "COUPON_ISSUE";

        /**
         * 用户升级奖励Topic
         */
        public static final String UPGRADE_REWARD = "growth_upgrade_reward";
        
        /**
         * 积分变更监听Topic（用于Canal数据同步）
         */
        public static final String POINTS_CHANGE = "growth_points_change";
    }

    /**
     * 消息标签定义
     */
    public static class Tags {
        // 升级相关
        public static final String LEVEL_UPGRADE = "LEVEL_UPGRADE";
        public static final String UPGRADE_REWARD = "UPGRADE_REWARD";
        public static final String GIFT_TASK_CREATED = "GIFT_TASK_CREATED";
        
        // 提醒相关
        public static final String IMMEDIATE_REMINDER = "IMMEDIATE_REMINDER";
        public static final String NORMAL_REMINDER = "NORMAL_REMINDER";
        public static final String URGENT_REMINDER = "URGENT_REMINDER";
        public static final String FINAL_REMINDER = "FINAL_REMINDER";
        
        // 任务相关
        public static final String TASK_EXPIRED = "TASK_EXPIRED";
        public static final String GIFT_RECEIVED = "GIFT_RECEIVED";
        
        // 通知相关
        public static final String PUSH_NOTIFICATION = "PUSH_NOTIFICATION";
        public static final String SMS_NOTIFICATION = "SMS_NOTIFICATION";
        public static final String EMAIL_NOTIFICATION = "EMAIL_NOTIFICATION";
        
        // 优惠券相关
        public static final String LEVEL_COUPON = "LEVEL_COUPON";
        public static final String REMIND_COUPON = "REMIND_COUPON";
    }

    /**
     * RocketMQ延迟级别定义
     * "1s 5s 10s 30s 1m 2m 3m 4m 5m 6m 7m 8m 9m 10m 20m 30m 1h 2h"
     */
    public static class DelayLevels {
        public static final int LEVEL_1S = 1;   // 1秒
        public static final int LEVEL_5S = 2;   // 5秒
        public static final int LEVEL_10S = 3;  // 10秒
        public static final int LEVEL_30S = 4;  // 30秒
        public static final int LEVEL_1M = 5;   // 1分钟
        public static final int LEVEL_2M = 6;   // 2分钟
        public static final int LEVEL_3M = 7;   // 3分钟
        public static final int LEVEL_4M = 8;   // 4分钟
        public static final int LEVEL_5M = 9;   // 5分钟
        public static final int LEVEL_6M = 10;  // 6分钟
        public static final int LEVEL_7M = 11;  // 7分钟
        public static final int LEVEL_8M = 12;  // 8分钟
        public static final int LEVEL_9M = 13;  // 9分钟
        public static final int LEVEL_10M = 14; // 10分钟
        public static final int LEVEL_20M = 15; // 20分钟
        public static final int LEVEL_30M = 16; // 30分钟
        public static final int LEVEL_1H = 17;  // 1小时
        public static final int LEVEL_2H = 18;  // 2小时
    }

    /**
     * 创建成长系统专用的RocketMQ生产者
     */
    @Bean("growthMQProducer")
    public DefaultMQProducer growthMQProducer() throws Exception {
        DefaultMQProducer producer = new DefaultMQProducer();
        producer.setProducerGroup(producerGroup);
        producer.setNamesrvAddr(nameServer);
        
        // 发送消息超时时间
        producer.setSendMsgTimeout(10000);
        
        // 消息最大重试次数
        producer.setRetryTimesWhenSendFailed(3);
        producer.setRetryTimesWhenSendAsyncFailed(3);
        
        // 消息最大大小 4MB
        producer.setMaxMessageSize(4 * 1024 * 1024);
        
        // 启动生产者
        producer.start();
        
        return producer;
    }

    /**
     * Consumer Group定义
     */
    public static class ConsumerGroups {
        /**
         * 提醒调度消费者组
         */
        public static final String REMINDER_SCHEDULE = "reminder-schedule-consumer-group";
        
        /**
         * 成长礼领取消费者组
         */
        public static final String GIFT_RECEIVE = "gift-receive-consumer-group";
        
        /**
         * 任务过期消费者组
         */
        public static final String TASK_EXPIRE = "task-expire-consumer-group";
        
        /**
         * 积分变更监听消费者组
         */
        public static final String POINTS_CHANGE = "points-change-consumer-group";
    }

    /**
     * 延迟时间配置（毫秒）
     */
    public static class DelayTime {
        /**
         * 3天延迟（3 * 24 * 60 * 60 * 1000）
         */
        public static final long THREE_DAYS = 3 * 24 * 60 * 60 * 1000L;
        
        /**
         * 7天延迟（7 * 24 * 60 * 60 * 1000）
         */
        public static final long SEVEN_DAYS = 7 * 24 * 60 * 60 * 1000L;
        
        /**
         * 1天延迟（24 * 60 * 60 * 1000）
         */
        public static final long ONE_DAY = 24 * 60 * 60 * 1000L;
        
        /**
         * 1小时延迟（60 * 60 * 1000）
         */
        public static final long ONE_HOUR = 60 * 60 * 1000L;
        
        /**
         * 10分钟延迟（10 * 60 * 1000）
         */
        public static final long TEN_MINUTES = 10 * 60 * 1000L;
    }

    /**
     * 消息优先级定义
     */
    public static class Priority {
        /**
         * 高优先级（紧急提醒）
         */
        public static final int HIGH = 10;
        
        /**
         * 中优先级（正常提醒）
         */
        public static final int MEDIUM = 5;
        
        /**
         * 低优先级（批量处理）
         */
        public static final int LOW = 1;
    }

    /**
     * 重试配置
     */
    public static class Retry {
        /**
         * 最大重试次数
         */
        public static final int MAX_RETRY_COUNT = 3;
        
        /**
         * 重试间隔（毫秒）
         */
        public static final long RETRY_INTERVAL = 5000L;
    }
} 