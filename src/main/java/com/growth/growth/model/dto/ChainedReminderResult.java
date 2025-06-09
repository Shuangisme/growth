package com.growth.growth.model.dto;

import lombok.Data;

/**
 * 链式提醒处理结果
 * @author JavaKing   VX： king_987_122
 */
@Data
public class ChainedReminderResult {
    /**
     * 是否处理成功
     */
    private boolean success;
    
    /**
     * 是否需要发送提醒消息
     */
    private boolean shouldSendReminder;
    
    /**
     * 是否需要继续下一阶段提醒
     */
    private boolean shouldContinueChain;
    
    /**
     * 下一阶段提醒阶段
     */
    private Integer nextStage;
    
    /**
     * 处理消息
     */
    private String message;
    
    /**
     * 任务当前状态
     */
    private Integer taskStatus;
} 