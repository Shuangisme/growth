package com.growth.growth.model.dto;

import lombok.Data;
import java.util.Date;

/**
 * 任务统计信息
 * @author JavaKing   VX： king_987_122
 */
@Data
public class TaskStatistics {
    /**
     * 未领取任务数量
     */
    private long unclaimedCount;

    /**
     * 已领取任务数量
     */
    private long claimedCount;

    /**
     * 已过期任务数量
     */
    private long expiredCount;

    /**
     * 总任务数量
     */
    private long totalCount;

    /**
     * 最新任务创建时间
     */
    private Date latestTaskTime;

    /**
     * 最近领取时间
     */
    private Date latestClaimTime;
} 