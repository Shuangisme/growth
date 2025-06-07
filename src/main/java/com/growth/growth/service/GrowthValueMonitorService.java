package com.growth.growth.service;

import com.growth.growth.model.po.UserLevel;
import com.growth.growth.model.po.UserPointsSummary;

import java.util.Date;
import java.util.List;

/**
 * 成长值监控服务接口
 * 监听用户积分变化，检测等级升级，触发成长礼任务创建
 * @author JavaKing   VX： king_987_122
 */
public interface GrowthValueMonitorService {

    /**
     * 处理用户积分变更事件
     * @param userId 用户ID
     * @param oldPoints 旧积分
     * @param newPoints 新积分
     * @param changeTime 变更时间
     * @return 处理结果
     */
    boolean onPointsChanged(String userId, Integer oldPoints, Integer newPoints, Date changeTime);

    /**
     * 处理Canal监听的积分变更（兼容旧版本）
     * @param before 变化前的数据
     * @param after 变化后的数据
     * @param tableName 表名
     */
    void onPointsChanged(UserPointsSummary before, UserPointsSummary after, String tableName);

    /**
     * 检查用户等级升级
     * @param userId 用户ID
     * @param currentLevel 当前等级
     * @param totalPoints 总积分
     * @param upgradeTime 升级时间
     * @return 是否发生升级
     */
    boolean checkLevelUpgrade(String userId, Integer currentLevel, Integer totalPoints, Date upgradeTime);

    /**
     * 处理用户等级升级
     * @param userId 用户ID
     * @param fromLevel 原等级
     * @param toLevel 目标等级
     * @param upgradeTime 升级时间
     * @return 处理结果
     */
    boolean handleLevelUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime);

    /**
     * 根据总积分计算用户等级
     * @param totalPoints 总积分
     * @return 用户等级
     */
    Integer calculateUserLevel(Integer totalPoints);

    /**
     * 获取用户当前等级信息
     * @param userId 用户ID
     * @return 用户等级信息
     */
    UserLevel getCurrentUserLevel(String userId);

    /**
     * 初始化用户等级
     * @param userId 用户ID
     * @param initialPoints 初始积分
     * @return 初始化结果
     */
    boolean initializeUserLevel(String userId, Integer initialPoints);

    /**
     * 从积分同步用户等级
     * @param userId 用户ID
     * @param pointsSummary 积分汇总信息
     * @return 同步结果
     */
    boolean syncUserLevelFromPoints(String userId, UserPointsSummary pointsSummary);

    /**
     * 批量获取用户等级
     * @param userIds 用户ID列表
     * @return 用户等级列表
     */
    List<UserLevel> getBatchUserLevels(List<String> userIds);

    /**
     * 批量处理用户等级升级检查
     * @param userIds 用户ID列表
     * @return 处理结果
     */
    boolean batchProcessLevelUpgrade(List<String> userIds);

    /**
     * 检查成长礼资格
     * @param userId 用户ID
     * @param targetLevel 目标等级
     * @return 是否符合成长礼条件
     */
    boolean checkGiftEligibility(String userId, Integer targetLevel);

    /**
     * 检查用户等级升级的合理性
     * @param fromLevel 原等级
     * @param toLevel 目标等级
     * @return 是否为合理升级
     */
    boolean isValidLevelUpgrade(Integer fromLevel, Integer toLevel);

    /**
     * 获取升级到下一等级所需积分
     * @param currentLevel 当前等级
     * @return 所需积分，如果已是最高等级返回null
     */
    Integer getPointsNeededForNextLevel(Integer currentLevel);

    /**
     * 验证用户积分数据一致性
     * @param userId 用户ID
     * @return 是否一致
     */
    boolean validateUserPointsConsistency(String userId);

    /**
     * 获取监控统计信息
     * @return 统计信息Map
     */
    java.util.Map<String, Object> getMonitorStatistics();

    /**
     * 监控系统健康状态
     * @return 健康状态信息
     */
    java.util.Map<String, Object> monitorSystemHealth();
} 