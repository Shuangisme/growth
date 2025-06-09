package com.growth.growth.model.dto;

/**
 * 链式提醒消息体
 * @author JavaKing   VX： king_987_122
 */
public class ChainedReminderMessage {
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 用户ID
     */
    private String userId;
    
    /**
     * 提醒阶段：0-立即, 1-T+7, 2-T+23, 3-T+27, 4-T+29
     */
    private Integer reminderStage;
    
    /**
     * 成长礼等级
     */
    private Integer giftLevel;
    
    /**
     * 任务创建时间（用于计算延迟时间）
     */
    private Long createTimestamp;

    // Getters and Setters
    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Integer getReminderStage() {
        return reminderStage;
    }

    public void setReminderStage(Integer reminderStage) {
        this.reminderStage = reminderStage;
    }

    public Integer getGiftLevel() {
        return giftLevel;
    }

    public void setGiftLevel(Integer giftLevel) {
        this.giftLevel = giftLevel;
    }

    public Long getCreateTimestamp() {
        return createTimestamp;
    }

    public void setCreateTimestamp(Long createTimestamp) {
        this.createTimestamp = createTimestamp;
    }
} 