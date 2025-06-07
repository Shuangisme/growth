package com.growth.growth.model.po;

import lombok.Data;

import java.util.Date;

/**
 * 积分汇总实体类（从points-summary系统获取数据用于监听）
 * 用于Canal监听total_points变化，total_points即为成长值
 * @author JavaKing   VX： king_987_122
 */
@Data
public class UserPointsSummary {

    /**
     * 主键ID
     */
    private String id;

    /**
     * 用户ID --分表键
     */
    private String userId;

    /**
     * 总积分（即成长值）
     */
    private Integer totalPoints;

    /**
     * 可用积分
     */
    private Integer availablePoints;

    /**
     * 冻结积分
     */
    private Integer frozenPoints;

    /**
     * 已使用积分
     */
    private Integer usedPoints;

    /**
     * 已过期积分
     */
    private Integer expiredPoints;

    /**
     * 等级
     */
    private Integer level;

    /**
     * 每月总积分
     */
    private Integer monthlyTotalPoints;

    /**
     * 状态: 0-正常, 1-冻结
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
} 