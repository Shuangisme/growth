package com.growth.growth.model.mq;

import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 成长礼领取消息模型
 * @author JavaKing   VX： king_987_122
 */
@Data
public class GiftReceiveMessage {
    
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
     * 成长礼内容
     */
    private String giftContent;
    
    /**
     * 领取时间
     */
    private Date receiveTime;
    
    /**
     * 需要撤销的延迟消息ID列表
     */
    private List<String> messageIdsToCancel;
    
    /**
     * 操作类型（1-领取，2-过期）
     */
    private Integer operationType;
    
    /**
     * 扩展信息
     */
    private String extraInfo;
} 