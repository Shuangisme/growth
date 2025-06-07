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
     * 总积分(成长值)
     */
    private Integer totalPoints;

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
     * 最后更新时间
     */
    private Date lastUpdateTime;

    /**
     * 创建时间
     */
    private Date createTime;
} 