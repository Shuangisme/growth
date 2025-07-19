package com.growth.growth.service.impl;

import com.growth.growth.mapper.LevelConfigMapper;
import com.growth.growth.mapper.UserLevelMapper;
import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.model.po.UserLevel;
import com.growth.growth.service.UserLevelService;
import com.growth.growth.util.UuidUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 用户等级服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class UserLevelServiceImpl implements UserLevelService {

    @Autowired
    private UserLevelMapper userLevelMapper;

    @Autowired
    private LevelConfigMapper levelConfigMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private CacheService cacheService;

    private static final String USER_LEVEL_CACHE_PREFIX = "user:level:";
    private static final String LEVEL_CONFIG_CACHE_KEY = "level:config:all";
    private static final int CACHE_EXPIRE_HOURS = 2;

    @Override
    public UserLevel getUserLevel(String userId) {
        // 使用多级缓存获取
        String cacheKey = USER_LEVEL_CACHE_PREFIX + userId;
        UserLevel userLevel = (UserLevel) cacheService.getUserLevelFromCache(cacheKey);
        
        if (userLevel == null) {
            // 缓存未命中，从数据库查询
            String tableName = "user_level_" + Math.abs(userId.hashCode() % 16);
            userLevel = userLevelMapper.selectByUserIdFromShard(tableName, userId);
            if (userLevel != null) {
                // 更新多级缓存
                cacheService.setUserLevelToCache(cacheKey, userLevel);
            }
        }
        
        return userLevel;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createUserLevel(UserLevel userLevel) {
        try {
            if (userLevel.getId() == null) {
                userLevel.setId(UuidUtil.generateUuid32());
            }
            if (userLevel.getCreateTime() == null) {
                userLevel.setCreateTime(new Date());
            }
            if (userLevel.getLastUpdateTime() == null) {
                userLevel.setLastUpdateTime(new Date());
            }
            
            int result = userLevelMapper.insert(userLevel);
            
            if (result > 0) {
                // 刷新缓存
                refreshUserLevelCache(userLevel.getUserId());
                log.info("创建用户等级记录成功: userId={}, level={}", 
                    userLevel.getUserId(), userLevel.getCurrentLevel());
            }
            
            return result > 0;
            
        } catch (Exception e) {
            log.error("创建用户等级记录失败: userLevel={}", userLevel, e);
            throw e;
        }
    }

    @Override
    public boolean updateUserLevel(UserLevel userLevel) {
        try {
            if (userLevel.getLastUpdateTime() == null) {
                userLevel.setLastUpdateTime(new Date());
            }
            
            if (userLevel.getUpdateTime() == null) {
                userLevel.setUpdateTime(new Date());
            }
            
            // 检查version字段是否存在，乐观锁必需
            if (userLevel.getVersion() == null) {
                log.warn("Version字段为空，可能存在并发问题: userId={}", userLevel.getUserId());
                userLevel.setVersion(1); // 设置默认版本号
            }
            
            String tableName = "user_level_" + Math.abs(userLevel.getUserId().hashCode() % 16);
            int result = userLevelMapper.updateByUserIdInShard(tableName, userLevel);
            
            if (result > 0) {
                // 刷新缓存
                refreshUserLevelCache(userLevel.getUserId());
                log.info("使用乐观锁更新用户等级记录成功: userId={}, level={}, version={}", 
                    userLevel.getUserId(), userLevel.getCurrentLevel(), userLevel.getVersion());
                return true;
            } else {
                // 乐观锁冲突或记录不存在
                log.warn("乐观锁更新失败，可能存在并发冲突: userId={}, version={}", 
                    userLevel.getUserId(), userLevel.getVersion());
                return false;
            }
            
        } catch (Exception e) {
            log.error("更新用户等级记录失败: userLevel={}", userLevel, e);
            throw e;
        }
    }

    @Override
    public List<UserLevel> batchGetUserLevels(List<String> userIds) {
        try {
            if (userIds == null || userIds.isEmpty()) {
                return new ArrayList<>();
            }
            
            List<UserLevel> userLevels = new ArrayList<>();
            List<String> needQueryUserIds = new ArrayList<>();
            
            // 先从缓存批量获取
            for (String userId : userIds) {
                String cacheKey = USER_LEVEL_CACHE_PREFIX + userId;
                UserLevel userLevel = (UserLevel) redisTemplate.opsForValue().get(cacheKey);
                if (userLevel != null) {
                    userLevels.add(userLevel);
                } else {
                    needQueryUserIds.add(userId);
                }
            }
            
            // 批量查询未命中缓存的数据
            if (!needQueryUserIds.isEmpty()) {
                List<UserLevel> dbUserLevels = userLevelMapper.selectByUserIds(needQueryUserIds);
                if (dbUserLevels != null && !dbUserLevels.isEmpty()) {
                    userLevels.addAll(dbUserLevels);
                    
                    // 将查询结果加入缓存
                    for (UserLevel userLevel : dbUserLevels) {
                        String cacheKey = USER_LEVEL_CACHE_PREFIX + userLevel.getUserId();
                        redisTemplate.opsForValue().set(cacheKey, userLevel, CACHE_EXPIRE_HOURS, TimeUnit.HOURS);
                    }
                }
            }
            
            return userLevels;
            
        } catch (Exception e) {
            log.error("批量获取用户等级失败: userIds={}", userIds, e);
            return new ArrayList<>();
        }
    }

    @Override
    public Map<String, Object> calculateUserLevel(Integer totalPoints) {
        Map<String, Object> result = new HashMap<>();
        
        // 获取等级配置
        List<LevelConfig> levelConfigs = getLevelConfigs();
        
        // 找到匹配的等级
        LevelConfig currentLevelConfig = null;
        LevelConfig nextLevelConfig = null;
        
        for (LevelConfig config : levelConfigs) {
            if (totalPoints >= config.getMinTotalPoints() && 
                (config.getMaxTotalPoints() == null || totalPoints <= config.getMaxTotalPoints())) {
                currentLevelConfig = config;
                break;
            }
        }
        
        // 如果没有找到匹配的等级，默认为最低等级
        if (currentLevelConfig == null) {
            currentLevelConfig = levelConfigs.get(0);
        }
        
        // 查找下一等级
        for (LevelConfig config : levelConfigs) {
            if (config.getLevel() > currentLevelConfig.getLevel()) {
                nextLevelConfig = config;
                break;
            }
        }
        
        result.put("currentLevel", currentLevelConfig.getLevel());
        result.put("levelName", currentLevelConfig.getLevelName());
        result.put("minPoints", currentLevelConfig.getMinTotalPoints());
        result.put("maxPoints", currentLevelConfig.getMaxTotalPoints());
        result.put("giftConfig", currentLevelConfig.getGiftConfig());
        
        if (nextLevelConfig != null) {
            result.put("nextLevel", nextLevelConfig.getLevel());
            result.put("nextLevelName", nextLevelConfig.getLevelName());
            result.put("nextLevelPoints", nextLevelConfig.getMinTotalPoints());
            result.put("pointsToNext", nextLevelConfig.getMinTotalPoints() - totalPoints);
        }
        
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserLevel(String userId, Integer totalPoints) {
        try {
            // 获取当前用户等级
            UserLevel currentUserLevel = getUserLevel(userId);
            
            // 计算新等级
            Map<String, Object> newLevelInfo = calculateUserLevel(totalPoints);
            Integer newLevel = (Integer) newLevelInfo.get("currentLevel");
            String newLevelName = (String) newLevelInfo.get("levelName");
            
            if (currentUserLevel == null) {
                // 用户首次创建等级记录
                createUserLevel(userId, totalPoints);
                return newLevel > 1; // 如果首次就达到2级以上，算作升级
            }
            
            boolean upgraded = newLevel > currentUserLevel.getCurrentLevel();
            
            // 更新用户等级信息
            UserLevel updateUserLevel = new UserLevel();
            updateUserLevel.setUserId(userId);
            updateUserLevel.setCurrentLevel(newLevel);
            updateUserLevel.setLevelName(newLevelName);
            updateUserLevel.setTotalPoints(totalPoints);
            updateUserLevel.setLevelPoints((Integer) newLevelInfo.get("minPoints"));
            updateUserLevel.setNextLevelPoints((Integer) newLevelInfo.get("nextLevelPoints"));
            updateUserLevel.setLevelBenefits((String) newLevelInfo.get("giftConfig"));
            
            if (upgraded) {
                updateUserLevel.setLevelAchieveTime(new Date());
                log.info("用户升级: userId={}, 从等级{}升级到等级{}, 总积分={}", 
                    userId, currentUserLevel.getCurrentLevel(), newLevel, totalPoints);
            }
            
            String tableName = "user_level_" + Math.abs(userId.hashCode() % 16);
            userLevelMapper.updateByUserIdInShard(tableName, updateUserLevel);
            
            // 刷新缓存
            refreshUserLevelCache(userId);
            
            return upgraded;
            
        } catch (Exception e) {
            log.error("更新用户等级失败: userId={}, totalPoints={}", userId, totalPoints, e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createUserLevel(String userId, Integer totalPoints) {
        try {
            // 计算初始等级
            Map<String, Object> levelInfo = calculateUserLevel(totalPoints);
            
            UserLevel userLevel = new UserLevel();
            userLevel.setId(UuidUtil.generateUuid32());
            userLevel.setUserId(userId);
            userLevel.setCurrentLevel((Integer) levelInfo.get("currentLevel"));
            userLevel.setLevelName((String) levelInfo.get("levelName"));
            userLevel.setTotalPoints(totalPoints);
            userLevel.setLevelPoints((Integer) levelInfo.get("minPoints"));
            userLevel.setNextLevelPoints((Integer) levelInfo.get("nextLevelPoints"));
            userLevel.setLevelBenefits((String) levelInfo.get("giftConfig"));
            userLevel.setLevelAchieveTime(new Date());
            userLevel.setCreateTime(new Date());
            userLevel.setUpdateTime(new Date());
            userLevel.setVersion(1); // 初始化版本号
            
            String tableName = "user_level_" + Math.abs(userId.hashCode() % 16);
            userLevelMapper.insertIntoShard(tableName, userLevel);
            
            log.info("创建用户等级记录: userId={}, level={}, totalPoints={}", 
                userId, userLevel.getCurrentLevel(), totalPoints);
                
        } catch (Exception e) {
            log.error("创建用户等级记录失败: userId={}, totalPoints={}", userId, totalPoints, e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<UserLevel> batchUpdateLevels(List<Map<String, Object>> pointsChangeList) {
        List<UserLevel> upgradedUsers = new ArrayList<>();
        
        for (Map<String, Object> pointsChange : pointsChangeList) {
            String userId = (String) pointsChange.get("userId");
            Integer totalPoints = (Integer) pointsChange.get("totalPoints");
            
            try {
                boolean upgraded = updateUserLevel(userId, totalPoints);
                if (upgraded) {
                    UserLevel userLevel = getUserLevel(userId);
                    if (userLevel != null) {
                        upgradedUsers.add(userLevel);
                    }
                }
            } catch (Exception e) {
                log.error("批量更新用户等级失败: userId={}, totalPoints={}", userId, totalPoints, e);
                // 继续处理其他用户，不中断整个批量操作
            }
        }
        
        return upgradedUsers;
    }

    @Override
    public Map<String, Object> getUserLevelStatistics() {
        Map<String, Object> statistics = new HashMap<>();
        
        try {
            // 统计各等级用户数量
            List<Map<String, Object>> levelCounts = userLevelMapper.countByLevel();
            statistics.put("levelDistribution", levelCounts);
            
            // 统计总用户数
            Long totalUsers = userLevelMapper.countTotal();
            statistics.put("totalUsers", totalUsers);
            
            // 计算平均等级
            if (totalUsers > 0 && !levelCounts.isEmpty()) {
                double avgLevel = levelCounts.stream()
                    .mapToDouble(item -> {
                        Integer level = (Integer) item.get("level");
                        Long count = (Long) item.get("count");
                        return level * count;
                    })
                    .sum() / totalUsers;
                statistics.put("averageLevel", Math.round(avgLevel * 100.0) / 100.0);
            }
            
        } catch (Exception e) {
            log.error("获取用户等级统计失败", e);
        }
        
        return statistics;
    }

    @Override
    public List<UserLevel> getUsersNeedUpgrade() {
        return userLevelMapper.selectUsersNeedUpgrade();
    }

    @Override
    public Map<String, Object> getUserLevelPage(Integer page, Integer pageSize) {
        Map<String, Object> result = new HashMap<>();
        
        int offset = (page - 1) * pageSize;
        List<UserLevel> userLevels = userLevelMapper.selectPage(offset, pageSize);
        Long total = userLevelMapper.countTotal();
        
        result.put("data", userLevels);
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("totalPages", (total + pageSize - 1) / pageSize);
        
        return result;
    }

    @Override
    public Map<String, Object> checkUpgradeEligibility(String userId, Integer newPoints) {
        Map<String, Object> result = new HashMap<>();
        
        UserLevel currentLevel = getUserLevel(userId);
        Map<String, Object> newLevelInfo = calculateUserLevel(newPoints);
        
        Integer currentLevelNum = currentLevel != null ? currentLevel.getCurrentLevel() : 0;
        Integer newLevelNum = (Integer) newLevelInfo.get("currentLevel");
        
        boolean canUpgrade = newLevelNum > currentLevelNum;
        
        result.put("canUpgrade", canUpgrade);
        result.put("fromLevel", currentLevelNum);
        result.put("toLevel", newLevelNum);
        result.put("currentPoints", currentLevel != null ? currentLevel.getTotalPoints() : Integer.valueOf(0));
        result.put("newPoints", newPoints);
        result.put("pointsChange", newPoints - (currentLevel != null ? currentLevel.getTotalPoints() : Integer.valueOf(0)));
        
        return result;
    }

    @Override
    public Integer getNextLevelPoints(String userId) {
        UserLevel userLevel = getUserLevel(userId);
        if (userLevel != null) {
            return userLevel.getNextLevelPoints();
        }
        
        // 如果用户不存在，返回第一级的最小积分
        List<LevelConfig> levelConfigs = getLevelConfigs();
        if (!levelConfigs.isEmpty()) {
            return levelConfigs.get(0).getMinTotalPoints();
        }
        
        return 0;
    }

    @Override
    public Map<String, Object> getLevelBenefits(Integer level) {
        List<LevelConfig> levelConfigs = getLevelConfigs();
        
        for (LevelConfig config : levelConfigs) {
            if (config.getLevel().equals(level)) {
                Map<String, Object> benefits = new HashMap<>();
                benefits.put("level", config.getLevel());
                benefits.put("levelName", config.getLevelName());
                benefits.put("giftConfig", config.getGiftConfig());
                benefits.put("minPoints", config.getMinTotalPoints());
                benefits.put("maxPoints", config.getMaxTotalPoints());
                return benefits;
            }
        }
        
        return new HashMap<>();
    }

    @Override
    public void refreshUserLevelCache(String userId) {
        String cacheKey = USER_LEVEL_CACHE_PREFIX + userId;
        redisTemplate.delete(cacheKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchInitUserLevels(List<Map<String, Object>> userPointsList) {
        log.info("开始批量初始化用户等级，用户数量: {}", userPointsList.size());
        
        for (Map<String, Object> userPoints : userPointsList) {
            String userId = (String) userPoints.get("userId");
            Integer totalPoints = (Integer) userPoints.get("totalPoints");
            
            try {
                // 检查用户是否已存在等级记录
                String tableName = "user_level_" + Math.abs(userId.hashCode() % 16);
                UserLevel existingLevel = userLevelMapper.selectByUserIdFromShard(tableName, userId);
                if (existingLevel == null) {
                    createUserLevel(userId, totalPoints);
                } else {
                    // 更新现有记录
                    updateUserLevel(userId, totalPoints);
                }
            } catch (Exception e) {
                log.error("批量初始化用户等级失败: userId={}, totalPoints={}", userId, totalPoints, e);
            }
        }
        
        log.info("批量初始化用户等级完成");
    }

    @Override
    public boolean checkAndUpdateUserLevel(String userId, Long newGrowthValue) {
        try {
            log.info("检查用户等级变更: userId={}, newGrowthValue={}", userId, newGrowthValue);
            
            // 获取当前用户等级
            UserLevel currentUserLevel = getUserLevel(userId);
            
            // 计算新等级
            Map<String, Object> newLevelInfo = calculateUserLevel(newGrowthValue.intValue());
            Integer newLevel = (Integer) newLevelInfo.get("currentLevel");
            
            if (currentUserLevel == null) {
                // 用户首次创建等级记录
                createUserLevel(userId, newGrowthValue.intValue());
                return newLevel > 1; // 如果首次就达到2级以上，算作升级
            }
            
            boolean upgraded = newLevel > currentUserLevel.getCurrentLevel();
            
            if (upgraded) {
                // 发生升级，更新用户等级
                updateUserLevel(userId, newGrowthValue.intValue());
                log.info("用户升级成功: userId={}, 从等级{}升级到等级{}", 
                    userId, currentUserLevel.getCurrentLevel(), newLevel);
            }
            
            return upgraded;
            
        } catch (Exception e) {
            log.error("检查用户等级变更失败: userId={}, newGrowthValue={}", userId, newGrowthValue, e);
            return false;
        }
    }

    @Override
    public Long getUserTotalPoints(String userId) {
        try {
            UserLevel userLevel = getUserLevel(userId);
            if (userLevel != null && userLevel.getTotalPoints() != null) {
                return userLevel.getTotalPoints().longValue();
            }
            return 0L;
        } catch (Exception e) {
            log.error("获取用户总积分失败: userId={}", userId, e);
            return 0L;
        }
    }

    @Override
    public boolean updateUserPoints(String userId, Long totalPoints) {
        try {
            return updateUserLevel(userId, totalPoints.intValue());
        } catch (Exception e) {
            log.error("更新用户积分失败: userId={}, totalPoints={}", userId, totalPoints, e);
            return false;
        }
    }

    /**
     * 获取等级配置（带缓存）
     */
    private List<LevelConfig> getLevelConfigs() {
        @SuppressWarnings("unchecked")
        List<LevelConfig> configs = (List<LevelConfig>) redisTemplate.opsForValue().get(LEVEL_CONFIG_CACHE_KEY);
        
        if (configs == null) {
            configs = levelConfigMapper.selectActiveConfigs();
            if (configs != null && !configs.isEmpty()) {
                // 按等级排序
                configs = configs.stream()
                    .sorted(Comparator.comparing(LevelConfig::getLevel))
                    .collect(Collectors.toList());
                
                // 缓存1小时
                redisTemplate.opsForValue().set(LEVEL_CONFIG_CACHE_KEY, configs, 1, TimeUnit.HOURS);
            }
        }
        
        return configs != null ? configs : new ArrayList<>();
    }
} 