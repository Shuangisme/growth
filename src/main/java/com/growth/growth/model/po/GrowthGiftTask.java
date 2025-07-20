package com.growth.growth.model.po;

import lombok.Data;

import java.util.Date;

/**
 * 成长礼任务实体类
 * 
 * 业务规则：
 * 1. 每个用户每个等级终身只能触发一次成长礼（通过uk_user_level_lifetime唯一约束保证）
 * 2. 升级年份字段用于统计分析和可能的年度约束
 * 3. 30天过期机制，过期后自动清理
 * 
 * @author JavaKing   VX： king_987_122
 */
@Data
public class GrowthGiftTask {

    /**
     * 任务ID（主键）
     */
    private String taskId;

    /**
     * 用户ID （分表键）
     */
    private String userId;

    /**
     * 升级前等级
     */
    private Integer fromLevel;

    /**
     * 成长礼等级（升级后等级）
     */
    private Integer giftLevel;

    /**
     * 升级时间
     */
    private Date upgradeTime;

    /**
     * 升级年份（自动维护，用于唯一性控制和统计分析）
     */
    private Integer upgradeYear;

    /**
     * 任务状态: 0-待领取, 1-已领取, 2-已过期
     */
    private Integer taskStatus;

    /**
     * 成长礼内容(JSON格式)
     */
    private String giftContent;

    /**
     * 过期时间
     */
    private Date expireTime;

    /**
     * 领取时间
     */
    private Date receiveTime;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 备注信息（存储消息ID等）
     */
    private String remark;

    /**
     * 任务状态枚举
     */
    public enum TaskStatus {
        UNCLAIMED(0, "待领取"),
        RECEIVED(1, "已领取"),
        EXPIRED(2, "已过期");

        private final Integer code;
        private final String description;

        TaskStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static TaskStatus fromCode(Integer code) {
            for (TaskStatus status : TaskStatus.values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的任务状态码: " + code);
        }
    }

    /**
     * 检查任务是否已过期
     * @return true表示已过期
     */
    public boolean isExpired() {
        return expireTime != null && System.currentTimeMillis() > expireTime.getTime();
    }

    /**
     * 检查任务是否可以领取
     * @return true表示可以领取
     */
    public boolean isClaimable() {
        return TaskStatus.UNCLAIMED.getCode().equals(taskStatus) && !isExpired();
    }

    /**
     * 获取剩余有效天数
     * @return 剩余天数，负数表示已过期
     */
    public long getRemainingDays() {
        if (expireTime == null) {
            return -1;
        }
        long remainingMs = expireTime.getTime() - System.currentTimeMillis();
        return remainingMs / (24 * 60 * 60 * 1000);
    }
} 