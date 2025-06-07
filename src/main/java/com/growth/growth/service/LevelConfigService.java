package com.growth.growth.service;

import com.growth.growth.model.po.LevelConfig;

import java.util.List;

/**
 * 等级配置服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface LevelConfigService {

    /**
     * 根据ID获取等级配置
     * @param id 配置ID
     * @return 等级配置对象
     */
    LevelConfig getConfigById(String id);

    /**
     * 根据等级获取配置
     * @param level 等级
     * @return 等级配置对象
     */
    LevelConfig getConfigByLevel(Integer level);

    /**
     * 根据等级获取配置（别名方法）
     * @param level 等级
     * @return 等级配置对象
     */
    LevelConfig getLevelConfig(Integer level);

    /**
     * 获取所有启用的等级配置
     * @return 等级配置列表（按等级升序）
     */
    List<LevelConfig> getAllEnabledConfigs();

    /**
     * 获取所有等级配置
     * @return 等级配置列表（按等级升序）
     */
    List<LevelConfig> getAllConfigs();

    /**
     * 根据总积分获取对应等级配置
     * @param totalPoints 总积分（成长值）
     * @return 等级配置对象
     */
    LevelConfig getConfigByTotalPoints(Integer totalPoints);

    /**
     * 获取下一等级配置
     * @param currentLevel 当前等级
     * @return 下一等级配置，如果已是最高等级则返回null
     */
    LevelConfig getNextLevelConfig(Integer currentLevel);

    /**
     * 创建等级配置
     * @param levelConfig 等级配置对象
     * @return 是否创建成功
     */
    boolean createLevelConfig(LevelConfig levelConfig);

    /**
     * 更新等级配置
     * @param levelConfig 等级配置对象
     * @return 是否更新成功
     */
    boolean updateLevelConfig(LevelConfig levelConfig);

    /**
     * 更新等级配置状态
     * @param id 配置ID
     * @param status 新状态
     * @return 是否更新成功
     */
    boolean updateConfigStatus(String id, Integer status);

    /**
     * 更新成长礼配置
     * @param id 配置ID
     * @param giftConfig 成长礼配置JSON
     * @return 是否更新成功
     */
    boolean updateGiftConfig(String id, String giftConfig);

    /**
     * 启用等级配置
     * @param id 配置ID
     * @return 是否操作成功
     */
    boolean enableConfig(String id);

    /**
     * 禁用等级配置
     * @param id 配置ID
     * @return 是否操作成功
     */
    boolean disableConfig(String id);

    /**
     * 检查等级是否存在
     * @param level 等级
     * @return 是否存在
     */
    boolean isLevelExists(Integer level);

    /**
     * 获取等级范围内的配置
     * @param minLevel 最小等级
     * @param maxLevel 最大等级
     * @return 等级配置列表
     */
    List<LevelConfig> getConfigsByLevelRange(Integer minLevel, Integer maxLevel);

    /**
     * 获取积分范围内的等级配置
     * @param minPoints 最小积分
     * @param maxPoints 最大积分
     * @return 等级配置列表
     */
    List<LevelConfig> getConfigsByPointsRange(Integer minPoints, Integer maxPoints);

    /**
     * 获取最高等级配置
     * @return 最高等级配置
     */
    LevelConfig getMaxLevelConfig();

    /**
     * 获取最低等级配置
     * @return 最低等级配置
     */
    LevelConfig getMinLevelConfig();

    /**
     * 统计启用的等级数量
     * @return 启用等级数量
     */
    int countEnabledLevels();

    /**
     * 验证等级配置的完整性
     * @param levelConfig 等级配置对象
     * @return 验证结果
     */
    boolean validateLevelConfig(LevelConfig levelConfig);

    /**
     * 检查等级配置是否有重叠
     * @param levelConfig 要检查的等级配置
     * @return 是否有重叠
     */
    boolean hasPointsRangeOverlap(LevelConfig levelConfig);

    /**
     * 初始化默认等级配置（如果不存在）
     * @return 初始化的配置数量
     */
    int initializeDefaultConfigs();

    /**
     * 刷新等级配置缓存
     */
    void refreshConfigCache();

    /**
     * 刷新缓存（别名方法）
     * @return 是否刷新成功
     */
    boolean refreshCache();

    /**
     * 删除等级配置（物理删除，慎用）
     * @param id 配置ID
     * @return 是否删除成功
     */
    boolean deleteConfig(String id);

    /**
     * 批量更新等级配置状态
     * @param ids 配置ID列表
     * @param status 新状态
     * @return 更新的数量
     */
    int batchUpdateStatus(List<String> ids, Integer status);

    /**
     * 获取最高等级
     * @return 最高等级
     */
    Integer getMaxLevel();

    /**
     * 获取最低等级
     * @return 最低等级
     */
    Integer getMinLevel();

    /**
     * 根据积分计算用户等级
     * @param totalPoints 总积分
     * @return 用户等级
     */
    Integer calculateUserLevel(Integer totalPoints);

    /**
     * 检查等级升级
     * @param fromLevel 原等级
     * @param toLevel 目标等级
     * @return 是否为有效升级
     */
    boolean checkLevelUpgrade(Integer fromLevel, Integer toLevel);

    /**
     * 删除等级配置
     * @param configId 配置ID
     * @return 是否删除成功
     */
    boolean deleteLevelConfig(String configId);
} 