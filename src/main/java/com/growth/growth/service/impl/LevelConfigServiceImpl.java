package com.growth.growth.service.impl;

import com.growth.growth.mapper.LevelConfigMapper;
import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.service.LevelConfigService;
import com.growth.growth.util.UuidUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.stream.Collectors;

/**
 * 等级配置服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class LevelConfigServiceImpl implements LevelConfigService {

    @Autowired
    private LevelConfigMapper levelConfigMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    private static final String CACHE_KEY_PREFIX = "growth:level_config:";
    private static final String CACHE_KEY_ALL = "growth:level_config:all";
    private static final long CACHE_EXPIRE_SECONDS = 3600; // 缓存1小时

    @Override
    public LevelConfig getConfigById(String id) {
        if (!StringUtils.hasText(id)) {
            return null;
        }

        String cacheKey = CACHE_KEY_PREFIX + "id:" + id;
        LevelConfig cached = (LevelConfig) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        LevelConfig config = levelConfigMapper.selectById(id);
        if (config != null) {
            redisTemplate.opsForValue().set(cacheKey, config, CACHE_EXPIRE_SECONDS, TimeUnit.SECONDS);
        }
        return config;
    }

    @Override
    public LevelConfig getConfigByLevel(Integer level) {
        if (level == null || level <= 0) {
            return null;
        }

        String cacheKey = CACHE_KEY_PREFIX + "level:" + level;
        LevelConfig cached = (LevelConfig) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        LevelConfig config = levelConfigMapper.selectByLevel(level);
        if (config != null) {
            redisTemplate.opsForValue().set(cacheKey, config, CACHE_EXPIRE_SECONDS, TimeUnit.SECONDS);
        }
        return config;
    }

    @Override
    public LevelConfig getLevelConfig(Integer level) {
        return getConfigByLevel(level);
    }

    @Override
    public List<LevelConfig> getAllEnabledConfigs() {
        String cacheKey = CACHE_KEY_ALL + ":enabled";
        @SuppressWarnings("unchecked")
        List<LevelConfig> cached = (List<LevelConfig>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        List<LevelConfig> configs = levelConfigMapper.selectAllEnabled();
        if (!CollectionUtils.isEmpty(configs)) {
            redisTemplate.opsForValue().set(cacheKey, configs, CACHE_EXPIRE_SECONDS, TimeUnit.SECONDS);
        }
        return configs;
    }

    @Override
    public List<LevelConfig> getAllConfigs() {
        String cacheKey = CACHE_KEY_ALL;
        @SuppressWarnings("unchecked")
        List<LevelConfig> cached = (List<LevelConfig>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        List<LevelConfig> configs = levelConfigMapper.selectAll();
        if (!CollectionUtils.isEmpty(configs)) {
            redisTemplate.opsForValue().set(cacheKey, configs, CACHE_EXPIRE_SECONDS, TimeUnit.SECONDS);
        }
        return configs;
    }

    @Override
    public LevelConfig getConfigByTotalPoints(Integer totalPoints) {
        if (totalPoints == null || totalPoints < 0) {
            return null;
        }

        try {
            List<LevelConfig> allConfigs = getAllConfigs();
            
            for (LevelConfig config : allConfigs) {
                // 检查积分是否在该等级范围内
                if (totalPoints >= config.getMinTotalPoints()) {
                    // 如果没有最大值限制，或者积分小于等于最大值
                    if (config.getMaxTotalPoints() == null || totalPoints <= config.getMaxTotalPoints()) {
                        return config;
                    }
                }
            }
            
            // 如果没有找到匹配的，返回最低等级配置
            return getConfigByLevel(getMinLevel());
        } catch (Exception e) {
            log.error("根据总积分获取等级配置失败: totalPoints={}", totalPoints, e);
            return null;
        }
    }

    @Override
    public LevelConfig getNextLevelConfig(Integer currentLevel) {
        if (currentLevel == null) {
            return null;
        }

        try {
            return getConfigByLevel(currentLevel + 1);
        } catch (Exception e) {
            log.error("获取下一等级配置失败: currentLevel={}", currentLevel, e);
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createLevelConfig(LevelConfig levelConfig) {
        if (levelConfig == null || !validateLevelConfig(levelConfig)) {
            log.warn("创建等级配置失败，配置无效: {}", levelConfig);
            return false;
        }

        // 检查等级是否已存在
        if (isLevelExists(levelConfig.getLevel())) {
            log.warn("创建等级配置失败，等级已存在: {}", levelConfig.getLevel());
            return false;
        }

        // 检查积分范围重叠
        if (hasPointsRangeOverlap(levelConfig)) {
            log.warn("创建等级配置失败，积分范围重叠: {}", levelConfig);
            return false;
        }

        try {
            levelConfig.setId(UuidUtil.generateId());
            levelConfig.setCreateTime(new Date());
            levelConfig.setUpdateTime(new Date());

            int result = levelConfigMapper.insert(levelConfig);
            if (result > 0) {
                refreshConfigCache();
                log.info("创建等级配置成功: {}", levelConfig);
                return true;
            }
        } catch (Exception e) {
            log.error("创建等级配置异常", e);
            throw e;
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLevelConfig(LevelConfig levelConfig) {
        if (levelConfig == null || !StringUtils.hasText(levelConfig.getId())) {
            return false;
        }

        if (!validateLevelConfig(levelConfig)) {
            log.warn("更新等级配置失败，配置无效: {}", levelConfig);
            return false;
        }

        try {
            levelConfig.setUpdateTime(new Date());
            int result = levelConfigMapper.update(levelConfig);
            if (result > 0) {
                refreshConfigCache();
                log.info("更新等级配置成功: {}", levelConfig);
                return true;
            }
        } catch (Exception e) {
            log.error("更新等级配置异常", e);
            throw e;
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateConfigStatus(String id, Integer status) {
        if (!StringUtils.hasText(id) || status == null) {
            return false;
        }

        try {
            int result = levelConfigMapper.updateStatus(id, status, new Date());
            if (result > 0) {
                refreshConfigCache();
                log.info("更新等级配置状态成功，ID: {}, 状态: {}", id, status);
                return true;
            }
        } catch (Exception e) {
            log.error("更新等级配置状态异常", e);
            throw e;
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGiftConfig(String id, String giftConfig) {
        if (!StringUtils.hasText(id) || !StringUtils.hasText(giftConfig)) {
            return false;
        }

        try {
            int result = levelConfigMapper.updateGiftConfig(id, giftConfig, new Date());
            if (result > 0) {
                refreshConfigCache();
                log.info("更新成长礼配置成功，ID: {}", id);
                return true;
            }
        } catch (Exception e) {
            log.error("更新成长礼配置异常", e);
            throw e;
        }

        return false;
    }

    @Override
    public boolean enableConfig(String id) {
        return updateConfigStatus(id, LevelConfig.Status.ENABLED.getCode());
    }

    @Override
    public boolean disableConfig(String id) {
        return updateConfigStatus(id, LevelConfig.Status.DISABLED.getCode());
    }

    @Override
    public boolean isLevelExists(Integer level) {
        if (level == null) {
            return false;
        }

        try {
            LevelConfig config = getConfigByLevel(level);
            return config != null;
        } catch (Exception e) {
            log.error("检查等级是否存在失败: level={}", level, e);
            return false;
        }
    }

    @Override
    public List<LevelConfig> getConfigsByLevelRange(Integer minLevel, Integer maxLevel) {
        if (minLevel == null || maxLevel == null || minLevel > maxLevel) {
            return new ArrayList<>();
        }

        try {
            List<LevelConfig> allConfigs = getAllConfigs();
            return allConfigs.stream()
                    .filter(config -> config.getLevel() >= minLevel && config.getLevel() <= maxLevel)
                    .sorted((a, b) -> a.getLevel().compareTo(b.getLevel()))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("获取等级范围配置失败: minLevel={}, maxLevel={}", minLevel, maxLevel, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<LevelConfig> getConfigsByPointsRange(Integer minPoints, Integer maxPoints) {
        if (minPoints == null || maxPoints == null || minPoints > maxPoints) {
            return null;
        }
        return levelConfigMapper.selectByPointsRange(minPoints, maxPoints);
    }

    @Override
    public LevelConfig getMaxLevelConfig() {
        String cacheKey = CACHE_KEY_PREFIX + "max";
        LevelConfig cached = (LevelConfig) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        LevelConfig config = levelConfigMapper.selectMaxLevel();
        if (config != null) {
            redisTemplate.opsForValue().set(cacheKey, config, CACHE_EXPIRE_SECONDS, TimeUnit.SECONDS);
        }
        return config;
    }

    @Override
    public LevelConfig getMinLevelConfig() {
        String cacheKey = CACHE_KEY_PREFIX + "min";
        LevelConfig cached = (LevelConfig) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }

        LevelConfig config = levelConfigMapper.selectMinLevel();
        if (config != null) {
            redisTemplate.opsForValue().set(cacheKey, config, CACHE_EXPIRE_SECONDS, TimeUnit.SECONDS);
        }
        return config;
    }

    @Override
    public int countEnabledLevels() {
        return levelConfigMapper.countEnabledLevels();
    }

    @Override
    public boolean validateLevelConfig(LevelConfig levelConfig) {
        if (levelConfig == null) {
            return false;
        }

        // 验证基本字段
        if (levelConfig.getLevel() == null || levelConfig.getLevel() <= 0) {
            return false;
        }

        if (!StringUtils.hasText(levelConfig.getLevelName())) {
            return false;
        }

        if (levelConfig.getMinTotalPoints() == null || levelConfig.getMinTotalPoints() < 0) {
            return false;
        }

        // 验证积分范围逻辑
        if (levelConfig.getMaxTotalPoints() != null && 
            levelConfig.getMaxTotalPoints() <= levelConfig.getMinTotalPoints()) {
            return false;
        }

        return true;
    }

    @Override
    public boolean hasPointsRangeOverlap(LevelConfig levelConfig) {
        if (levelConfig == null) {
            return false;
        }

        List<LevelConfig> allConfigs = getAllConfigs();
        if (CollectionUtils.isEmpty(allConfigs)) {
            return false;
        }

        for (LevelConfig existing : allConfigs) {
            // 跳过自身（更新时）
            if (StringUtils.hasText(levelConfig.getId()) && 
                levelConfig.getId().equals(existing.getId())) {
                continue;
            }

            // 检查积分范围重叠
            if (isPointsRangeOverlap(levelConfig, existing)) {
                return true;
            }
        }

        return false;
    }

    /**
     * 检查两个等级配置的积分范围是否重叠
     */
    private boolean isPointsRangeOverlap(LevelConfig config1, LevelConfig config2) {
        int min1 = config1.getMinTotalPoints();
        Integer max1 = config1.getMaxTotalPoints();
        int min2 = config2.getMinTotalPoints();
        Integer max2 = config2.getMaxTotalPoints();

        // 如果任一配置的最大值为null，表示无上限
        if (max1 == null) {
            return min1 <= (max2 != null ? max2 : Integer.MAX_VALUE);
        }
        if (max2 == null) {
            return min2 <= max1;
        }

        // 两个区间重叠的条件：min1 <= max2 && min2 <= max1
        return min1 <= max2 && min2 <= max1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int initializeDefaultConfigs() {
        // 检查是否已有配置
        if (countEnabledLevels() > 0) {
            log.info("等级配置已存在，跳过初始化");
            return 0;
        }

        // 初始化默认等级配置
        LevelConfig[] defaultConfigs = {
            createDefaultConfig(1, "普通会员", 0, 999, 
                "{\"points\": 100, \"coupons\": [], \"privileges\": []}"),
            createDefaultConfig(2, "银卡会员", 1000, 4999,
                "{\"points\": 500, \"coupons\": [{\"type\": \"discount\", \"value\": \"5%\"}], \"privileges\": [\"priority_service\"]}"),
            createDefaultConfig(3, "金卡会员", 5000, 19999,
                "{\"points\": 1000, \"coupons\": [{\"type\": \"discount\", \"value\": \"10%\"}], \"privileges\": [\"priority_service\", \"exclusive_products\"]}"),
            createDefaultConfig(4, "白金会员", 20000, 49999,
                "{\"points\": 2000, \"coupons\": [{\"type\": \"discount\", \"value\": \"15%\"}], \"privileges\": [\"priority_service\", \"exclusive_products\", \"birthday_gift\"]}"),
            createDefaultConfig(5, "钻石会员", 50000, null,
                "{\"points\": 5000, \"coupons\": [{\"type\": \"discount\", \"value\": \"20%\"}], \"privileges\": [\"priority_service\", \"exclusive_products\", \"birthday_gift\", \"dedicated_manager\"]}")
        };

        int count = 0;
        for (LevelConfig config : defaultConfigs) {
            try {
                if (levelConfigMapper.insert(config) > 0) {
                    count++;
                }
            } catch (Exception e) {
                log.error("初始化默认等级配置失败: {}", config, e);
            }
        }

        if (count > 0) {
            refreshConfigCache();
            log.info("初始化默认等级配置完成，共创建 {} 个配置", count);
        }

        return count;
    }

    private LevelConfig createDefaultConfig(Integer level, String name, Integer minPoints, 
                                          Integer maxPoints, String giftConfig) {
        LevelConfig config = new LevelConfig();
        config.setId(UuidUtil.generateId());
        config.setLevel(level);
        config.setLevelName(name);
        config.setMinTotalPoints(minPoints);
        config.setMaxTotalPoints(maxPoints);
        config.setGiftConfig(giftConfig);
        config.setStatus(LevelConfig.Status.ENABLED.getCode());
        config.setCreateTime(new Date());
        config.setUpdateTime(new Date());
        return config;
    }

    @Override
    public void refreshConfigCache() {
        try {
            // 清除所有相关缓存
            String pattern = CACHE_KEY_PREFIX + "*";
            redisTemplate.delete(redisTemplate.keys(pattern));
            
            // 清除全局缓存
            redisTemplate.delete(CACHE_KEY_ALL);
            redisTemplate.delete(CACHE_KEY_ALL + ":enabled");
            
            log.info("等级配置缓存已刷新");
        } catch (Exception e) {
            log.error("刷新等级配置缓存异常", e);
        }
    }

    @Override
    public boolean refreshCache() {
        try {
            refreshConfigCache();
            return true;
        } catch (Exception e) {
            log.error("刷新等级配置缓存失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteConfig(String id) {
        if (!StringUtils.hasText(id)) {
            return false;
        }

        try {
            int result = levelConfigMapper.deleteById(id);
            if (result > 0) {
                refreshConfigCache();
                log.info("删除等级配置成功，ID: {}", id);
                return true;
            }
        } catch (Exception e) {
            log.error("删除等级配置异常", e);
            throw e;
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateStatus(List<String> ids, Integer status) {
        if (CollectionUtils.isEmpty(ids) || status == null) {
            return 0;
        }

        try {
            int result = levelConfigMapper.batchUpdateStatus(ids, status, new Date());
            if (result > 0) {
                refreshConfigCache();
                log.info("批量更新等级配置状态成功，更新数量: {}", result);
            }
            return result;
        } catch (Exception e) {
            log.error("批量更新等级配置状态异常", e);
            throw e;
        }
    }

    @Override
    public Integer getMaxLevel() {
        try {
            List<LevelConfig> allConfigs = getAllConfigs();
            return allConfigs.stream()
                    .mapToInt(LevelConfig::getLevel)
                    .max()
                    .orElse(1);
        } catch (Exception e) {
            log.error("获取最高等级失败", e);
            return 1;
        }
    }

    @Override
    public Integer getMinLevel() {
        try {
            List<LevelConfig> allConfigs = getAllConfigs();
            return allConfigs.stream()
                    .mapToInt(LevelConfig::getLevel)
                    .min()
                    .orElse(1);
        } catch (Exception e) {
            log.error("获取最低等级失败", e);
            return 1;
        }
    }

    @Override
    public boolean deleteLevelConfig(String id) {
        return deleteConfig(id);
    }

    @Override
    public boolean checkLevelUpgrade(Integer currentLevel, Integer newTotalPoints) {
        try {
            if (currentLevel == null || newTotalPoints == null) {
                return false;
            }

            // 根据新积分计算应该的等级
            LevelConfig newLevelConfig = getConfigByTotalPoints(newTotalPoints);
            if (newLevelConfig == null) {
                return false;
            }

            // 比较等级是否有提升
            return newLevelConfig.getLevel() > currentLevel;
            
        } catch (Exception e) {
            log.error("检查等级升级失败: currentLevel={}, newTotalPoints={}", currentLevel, newTotalPoints, e);
            return false;
        }
    }

    @Override
    public Integer calculateUserLevel(Integer totalPoints) {
        if (totalPoints == null || totalPoints < 0) {
            return 1; // 默认最低等级
        }
        
        try {
            List<LevelConfig> configs = getAllEnabledConfigs();
            if (configs.isEmpty()) {
                return 1; // 如果没有配置，返回默认等级
            }
            
            // 按积分阈值从高到低查找等级
            for (int i = configs.size() - 1; i >= 0; i--) {
                LevelConfig config = configs.get(i);
                if (totalPoints >= config.getMinTotalPoints()) {
                    return config.getLevel();
                }
            }
            
            // 如果积分小于所有配置的最小值，返回最低等级
            return configs.get(0).getLevel();
        } catch (Exception e) {
            log.error("计算用户等级失败，totalPoints: {}, error: {}", totalPoints, e.getMessage(), e);
            return 1; // 出错时返回默认等级
        }
    }
} 