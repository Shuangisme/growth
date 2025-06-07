package com.growth.growth.model.po;

import lombok.Data;

import java.util.Date;

/**
 * 等级配置实体类
 * @author JavaKing   VX： king_987_122
 */
@Data
public class LevelConfig {

    /**
     * 主键ID
     */
    private String id;

    /**
     * 等级
     */
    private Integer level;

    /**
     * 等级名称
     */
    private String levelName;

    /**
     * 最小总积分(成长值)
     */
    private Integer minTotalPoints;

    /**
     * 最大总积分(成长值，最高等级为NULL)
     */
    private Integer maxTotalPoints;

    /**
     * 成长礼配置(JSON格式)
     */
    private String giftConfig;

    /**
     * 状态: 0-禁用, 1-启用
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
     * 状态枚举
     */
    public enum Status {
        DISABLED(0, "禁用"),
        ENABLED(1, "启用");

        private final int code;
        private final String description;

        Status(int code, String description) {
            this.code = code;
            this.description = description;
        }

        public int getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static Status fromCode(int code) {
            for (Status status : Status.values()) {
                if (status.code == code) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的状态码: " + code);
        }
    }
} 