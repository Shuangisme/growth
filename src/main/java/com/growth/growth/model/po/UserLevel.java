package com.growth.growth.model.po;

import lombok.Data;

import java.util.Date;

/**
 * 用户等级实体类
 * @author JavaKing   VX： king_987_122
 */
@Data
public class UserLevel {

    /**
     * 主键ID
     */
    private String id;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 当前等级
     */
    private Integer currentLevel;

    /**
     * 等级名称
     */
    private String levelName;

    /**
     * 总成长值
     */
    private Integer totalPoints;

    /**
     * 当月成长值
     */
    private Integer currentMonthPoints;

    /**
     * 当前等级所需积分
     */
    private Integer levelPoints;

    /**
     * 下一等级所需积分
     */
    private Integer nextLevelPoints;

    /**
     * 等级权益(JSON格式)
     */
    private String levelBenefits;

    /**
     * 等级达成时间
     */
    private Date levelAchieveTime;

    /**
     * 上次升级时间
     */
    private Date lastUpgradeTime;

    /**
     * 最后更新时间
     */
    private Date lastUpdateTime;

    /**
     * 状态：1-正常，0-冻结
     */
    private Integer status;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 版本号（幂等控制）- 存储binlog变更时间戳
     * 用于避免重复处理和乱序消息，只有当消息时间戳 >= 此版本号时才处理
     */
    private Long version;

    /**
     * 用户状态枚举
     */
    public enum UserStatus {
        FROZEN(0, "冻结"),
        ACTIVE(1, "正常");

        private final Integer code;
        private final String description;

        UserStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static UserStatus fromCode(Integer code) {
            for (UserStatus status : UserStatus.values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的用户状态码: " + code);
        }
    }
} 