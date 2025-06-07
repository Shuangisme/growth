package com.growth.growth.model.mq;

import lombok.Data;

import java.util.Date;

/**
 * 提醒消息模型
 * @author JavaKing   VX： king_987_122
 */
@Data
public class ReminderMessage {
    
    /**
     * 消息ID（用于延迟消息撤销）
     */
    private String messageId;
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 用户ID
     */
    private String userId;
    
    /**
     * 成长礼等级
     */
    private Integer giftLevel;
    
    /**
     * 提醒类型（1-即时提醒，2-延迟提醒，3-紧急提醒）
     */
    private Integer reminderType;
    
    /**
     * 提醒渠道（1-站内信，2-push，3-短信）
     */
    private Integer reminderChannel;
    
    /**
     * 预计发送时间
     */
    private Date scheduledTime;
    
    /**
     * 过期时间
     */
    private Date expireTime;
    
    /**
     * 提醒内容
     */
    private String content;
    
    /**
     * 创建时间
     */
    private Date createTime;
    
    /**
     * 重试次数
     */
    private Integer retryCount;
    
    /**
     * 最大重试次数
     */
    private Integer maxRetry;
} 