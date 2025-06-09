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
     * 记录ID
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
     * 提醒类型：1-立即，2-3天后，3-7天后，4-15天后，5-25天后
     */
    private Integer reminderType;

    /**
     * 提醒渠道：1-站内信，2-推送，3-短信
     */
    private Integer reminderChannel;

    /**
     * 提醒时间
     */
    private Date remindTime;

    /**
     * 状态：0-待发送，1-已发送，2-发送失败，3-已取消
     */
    private Integer status;

    /**
     * 提醒状态（向下兼容字段）
     */
    private Integer reminderStatus;

    /**
     * 发送时间
     */
    private Date sentTime;

    /**
     * 消息ID
     */
    private String messageId;

    /**
     * 重试次数
     */
    private Integer retryCount;

    /**
     * 提醒内容
     */
    private String reminderContent;

    /**
     * 计划发送时间
     */
    private Date scheduledTime;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 设置提醒时间（兼容方法）
     */
    public void setReminderTime(Date reminderTime) {
        this.sentTime = reminderTime;
    }

    /**
     * 获取提醒时间（兼容方法）
     */
    public Date getReminderTime() {
        return this.sentTime;
    }

    /**
     * 获取提醒状态（兼容方法）
     */
    public Integer getReminderStatus() {
        return this.status;
    }

    /**
     * 设置提醒状态（兼容方法）
     */
    public void setReminderStatus(Integer reminderStatus) {
        this.status = reminderStatus;
        this.reminderStatus = reminderStatus;
    }

    /**
     * 提醒类型枚举
     */
    public enum ReminderType {
        IMMEDIATE(1, "立即提醒"),
        SCHEDULED(2, "定时提醒"),
        AFTER_3_DAYS(3, "3天后提醒"),
        URGENT(4, "紧急提醒"),
        AFTER_7_DAYS(7, "7天后提醒"),
        AFTER_15_DAYS(15, "15天后提醒"),
        AFTER_25_DAYS(25, "25天后提醒");

        private final Integer code;
        private final String description;

        ReminderType(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ReminderType fromCode(Integer code) {
            for (ReminderType type : ReminderType.values()) {
                if (type.code.equals(code)) {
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

        private final Integer code;
        private final String description;

        ReminderChannel(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ReminderChannel fromCode(Integer code) {
            for (ReminderChannel channel : ReminderChannel.values()) {
                if (channel.code.equals(code)) {
                    return channel;
                }
            }
            throw new IllegalArgumentException("无效的提醒渠道码: " + code);
        }
    }

    /**
     * 提醒状态枚举
     */
    public enum Status {
        PENDING(0, "待发送"),
        SENT(1, "已发送"),
        FAILED(2, "发送失败"),
        CANCELLED(3, "已取消");

        private final Integer code;
        private final String description;

        Status(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static Status fromCode(Integer code) {
            for (Status status : Status.values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的提醒状态码: " + code);
        }
    }

    /**
     * 提醒状态枚举（向下兼容）
     */
    public enum ReminderStatus {
        PENDING(0, "待发送"),
        SENT(1, "已发送"),
        FAILED(2, "发送失败"),
        CANCELLED(3, "已取消");

        private final Integer code;
        private final String description;

        ReminderStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ReminderStatus fromCode(Integer code) {
            for (ReminderStatus status : ReminderStatus.values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的提醒状态码: " + code);
        }
    }
} 