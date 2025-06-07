package com.growth.growth.model.po;

import lombok.Data;

import java.util.Date;

/**
 * 提醒记录实体类
 * @author JavaKing   VX： king_987_122
 */
@Data
public class ReminderRecord {

    /**
     * 主键ID
     */
    private String id;

    /**
     * 任务ID
     */
    private String taskId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 提醒类型: 1-即时提醒, 2-三天提醒, 3-七天提醒, 4-最后一天提醒
     */
    private Integer reminderType;

    /**
     * 提醒渠道: 1-站内信, 2-推送, 3-短信
     */
    private Integer reminderChannel;

    /**
     * 提醒状态: 0-待发送, 1-已发送, 2-发送失败
     */
    private Integer reminderStatus;

    /**
     * 提醒内容
     */
    private String reminderContent;

    /**
     * 计划发送时间
     */
    private Date scheduledTime;

    /**
     * 实际发送时间
     */
    private Date sentTime;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 设置提醒时间（实际是设置发送时间）
     */
    public void setReminderTime(Date reminderTime) {
        this.sentTime = reminderTime;
    }

    /**
     * 获取提醒时间（实际是获取发送时间）
     */
    public Date getReminderTime() {
        return this.sentTime;
    }

    /**
     * 提醒类型枚举
     */
    public enum ReminderType {
        IMMEDIATE(1, "即时提醒"),
        SCHEDULED(2, "定时提醒"),
        URGENT(3, "紧急提醒"),
        LAST_DAY(4, "最后一天提醒");

        private final int code;
        private final String description;

        ReminderType(int code, String description) {
            this.code = code;
            this.description = description;
        }

        public int getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ReminderType fromCode(int code) {
            for (ReminderType type : ReminderType.values()) {
                if (type.code == code) {
                    return type;
                }
            }
            throw new IllegalArgumentException("无效的提醒类型码: " + code);
        }
    }

    /**
     * 提醒渠道枚举
     */
    public enum ReminderChannel {
        IN_APP(1, "站内信"),
        PUSH(2, "推送"),
        SMS(3, "短信");

        private final int code;
        private final String description;

        ReminderChannel(int code, String description) {
            this.code = code;
            this.description = description;
        }

        public int getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ReminderChannel fromCode(int code) {
            for (ReminderChannel channel : ReminderChannel.values()) {
                if (channel.code == code) {
                    return channel;
                }
            }
            throw new IllegalArgumentException("无效的提醒渠道码: " + code);
        }
    }

    /**
     * 提醒状态枚举
     */
    public enum ReminderStatus {
        PENDING(0, "待发送"),
        SENT(1, "已发送"),
        FAILED(2, "发送失败"),
        CANCELLED(3, "已取消");

        private final int code;
        private final String description;

        ReminderStatus(int code, String description) {
            this.code = code;
            this.description = description;
        }

        public int getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ReminderStatus fromCode(int code) {
            for (ReminderStatus status : ReminderStatus.values()) {
                if (status.code == code) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的提醒状态码: " + code);
        }
    }
} 