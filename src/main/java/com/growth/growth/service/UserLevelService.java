package com.growth.growth.service;

import com.growth.growth.model.po.UserLevel;

import java.util.List;
import java.util.Map;

/**
 * 用户等级服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface UserLevelService {

    /**
     * 根据用户ID查询用户等级
     * @param userId 用户ID
     * @return 用户等级信息
     */
    UserLevel getUserLevel(String userId);

    /**
     * 创建用户等级记录
     * @param userLevel 用户等级对象
     * @return 是否创建成功
     */
    boolean createUserLevel(UserLevel userLevel);

    /**
     * 更新用户等级信息
     * @param userLevel 用户等级对象
     * @return 是否更新成功
     */
    boolean updateUserLevel(UserLevel userLevel);

    /**
     * 批量获取用户等级
     * @param userIds 用户ID列表
     * @return 用户等级列表
     */
    List<UserLevel> batchGetUserLevels(List<String> userIds);

    /**
     * 根据积分计算用户等级
     * @param totalPoints 总积分
     * @return 等级信息
     */
    Map<String, Object> calculateUserLevel(Integer totalPoints);

    /**
     * 更新用户等级和积分
     * @param userId 用户ID
     * @param totalPoints 总积分
     * @return 是否升级
     */
    boolean updateUserLevel(String userId, Integer totalPoints);

    /**
     * 创建用户等级记录
     * @param userId 用户ID
     * @param totalPoints 总积分
     */
    void createUserLevel(String userId, Integer totalPoints);

    /**
     * 批量处理积分变更
     * @param pointsChangeList 积分变更列表 [{userId, totalPoints}]
     * @return 升级用户列表
     */
    List<UserLevel> batchUpdateLevels(List<Map<String, Object>> pointsChangeList);

    /**
     * 获取用户等级统计
     */
    Map<String, Object> getUserLevelStatistics();

    /**
     * 查询需要升级的用户
     */
    List<UserLevel> getUsersNeedUpgrade();

    /**
     * 分页查询用户等级列表
     */
    Map<String, Object> getUserLevelPage(Integer page, Integer pageSize);

    /**
     * 检查用户是否可以升级
     * @param userId 用户ID
     * @param newPoints 新积分
     * @return 升级信息 {canUpgrade: true/false, fromLevel: 1, toLevel: 2}
     */
    Map<String, Object> checkUpgradeEligibility(String userId, Integer newPoints);

    /**
     * 获取用户下一等级需要的积分
     */
    Integer getNextLevelPoints(String userId);

    /**
     * 获取等级权益信息
     */
    Map<String, Object> getLevelBenefits(Integer level);

    /**
     * 刷新用户等级缓存
     */
    void refreshUserLevelCache(String userId);

    /**
     * 批量初始化用户等级
     * @param userPointsList 用户积分列表
     */
    void batchInitUserLevels(List<Map<String, Object>> userPointsList);

    /**
     * 检查并更新用户等级
     * @param userId 用户ID
     * @param newGrowthValue 新成长值
     * @return 是否发生升级
     */
    boolean checkAndUpdateUserLevel(String userId, Long newGrowthValue);

    /**
     * 获取用户总积分
     * @param userId 用户ID
     * @return 用户总积分
     */
    Long getUserTotalPoints(String userId);

    /**
     * 更新用户积分
     * @param userId 用户ID
     * @param totalPoints 总积分
     * @return 是否更新成功
     */
    boolean updateUserPoints(String userId, Long totalPoints);
} 