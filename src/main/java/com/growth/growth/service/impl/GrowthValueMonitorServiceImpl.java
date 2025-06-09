package com.growth.growth.service.impl;

import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.model.po.UserLevel;
import com.growth.growth.model.po.UserPointsSummary;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.GrowthValueMonitorService;
import com.growth.growth.service.LevelConfigService;
import com.growth.growth.service.MessageSendService;
import com.growth.growth.service.UserLevelService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 成长值监控服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class GrowthValueMonitorServiceImpl implements GrowthValueMonitorService {

    @Autowired
    private UserLevelService userLevelService;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    @Autowired
    private LevelConfigService levelConfigService;

    @Autowired
    private MessageSendService messageSendService;

    @Override
    public boolean onPointsChanged(String userId, Integer oldPoints, Integer newPoints, Date changeTime) {
        try {
            log.info("处理用户积分变更: userId={}, {}分->{}分", userId, oldPoints, newPoints);

            // 1. 参数校验
            if (!StringUtils.hasText(userId) || newPoints == null || changeTime == null) {
                log.error("积分变更参数无效: userId={}, newPoints={}, changeTime={}", userId, newPoints, changeTime);
                return false;
            }

            // 2. 获取用户当前等级信息
            UserLevel currentUserLevel = userLevelService.getUserLevel(userId);
            if (currentUserLevel == null) {
                log.error("用户等级信息不存在: userId={}", userId);
                return false;
            }

            Integer currentLevel = currentUserLevel.getCurrentLevel();
            Integer totalPoints = currentUserLevel.getTotalPoints();

            // 3. 更新用户积分总值
            totalPoints = (totalPoints == null ? 0 : totalPoints) + (newPoints - (oldPoints == null ? 0 : oldPoints));
            
            // 4. 检查是否需要升级
            boolean upgradeResult = checkLevelUpgrade(userId, currentLevel, totalPoints, changeTime);
            
            // 5. 更新用户等级信息
            currentUserLevel.setTotalPoints(totalPoints);
            currentUserLevel.setLastUpdateTime(changeTime);
            
            boolean updateResult = userLevelService.updateUserLevel(currentUserLevel);
            if (!updateResult) {
                log.error("更新用户等级信息失败: userId={}", userId);
                return false;
            }

            log.info("处理用户积分变更完成: userId={}, 升级结果={}", userId, upgradeResult);
            return true;

        } catch (Exception e) {
            log.error("处理用户积分变更失败: userId={}, {}分->{}分", userId, oldPoints, newPoints, e);
            throw e;
        }
    }

    @Override
    public void onPointsChanged(UserPointsSummary before, UserPointsSummary after, String tableName) {
        try {
            if (after == null) {
                return;
            }

            String userId = after.getUserId();
            Integer oldPoints = before != null ? before.getTotalPoints() : 0;
            Integer newPoints = after.getTotalPoints();
            Date changeTime = new Date();

            // 调用新的处理方法
            onPointsChanged(userId, oldPoints, newPoints, changeTime);

        } catch (Exception e) {
            log.error("处理Canal积分变更失败: userId={}", after != null ? after.getUserId() : "unknown", e);
        }
    }

    @Override
    public boolean checkLevelUpgrade(String userId, Integer currentLevel, Integer totalPoints, Date upgradeTime) {
        try {
            log.info("检查用户升级: userId={}, 当前等级={}, 总积分={}", userId, currentLevel, totalPoints);

            // 1. 根据总积分计算应有等级
            LevelConfig targetLevelConfig = levelConfigService.getConfigByTotalPoints(totalPoints);
            if (targetLevelConfig == null) {
                log.debug("根据积分未找到对应等级配置: totalPoints={}", totalPoints);
                return false;
            }

            Integer targetLevel = targetLevelConfig.getLevel();

            // 2. 检查是否需要升级
            if (targetLevel <= currentLevel) {
                log.debug("用户无需升级: userId={}, 当前等级={}, 目标等级={}", userId, currentLevel, targetLevel);
                return false;
            }

            // 3. 检查升级合理性
            if (!isValidLevelUpgrade(currentLevel, targetLevel)) {
                log.warn("升级不合理: userId={}, {}级->{}级", userId, currentLevel, targetLevel);
                return false;
            }

            // 4. 处理连续升级情况（跨多个等级）
            boolean hasUpgrade = false;
            Integer processingLevel = currentLevel;

            // 从当前等级+1开始，逐级处理升级
            for (int level = currentLevel + 1; level <= targetLevel; level++) {
                LevelConfig levelConfig = levelConfigService.getConfigByLevel(level);
                if (levelConfig == null) {
                    log.warn("等级配置不存在，跳过升级处理: level={}", level);
                    continue;
                }

                // 检查积分是否满足该等级要求
                if (totalPoints >= levelConfig.getMinTotalPoints()) {
                    // 检查成长礼资格
                    if (checkGiftEligibility(userId, level)) {
                        // 处理升级到该等级
                        boolean upgradeResult = handleLevelUpgrade(userId, processingLevel, level, upgradeTime);
                        if (upgradeResult) {
                            processingLevel = level;
                            hasUpgrade = true;
                            log.info("用户升级成功: userId={}, {}级->{}级", userId, processingLevel - 1, level);
                        } else {
                            log.error("用户升级处理失败: userId={}, {}级->{}级", userId, processingLevel, level);
                            break;
                        }
                    } else {
                        log.info("用户不符合成长礼条件，记录升级但不创建任务: userId={}, level={}", userId, level);
                        processingLevel = level;
                        hasUpgrade = true;
                    }
                }
            }

            // 5. 更新用户最终等级
            if (hasUpgrade) {
                UserLevel userLevel = userLevelService.getUserLevel(userId);
                if (userLevel != null) {
                    userLevel.setCurrentLevel(processingLevel);
                    userLevel.setTotalPoints(totalPoints);
                    userLevel.setLastUpdateTime(upgradeTime);
                    userLevelService.updateUserLevel(userLevel);
                }
            }

            log.info("用户升级检查完成: userId={}, 原等级={}, 最终等级={}, 是否升级={}", 
                userId, currentLevel, processingLevel, hasUpgrade);

            return hasUpgrade;

        } catch (Exception e) {
            log.error("检查用户升级失败: userId={}, currentLevel={}, totalPoints={}", 
                userId, currentLevel, totalPoints, e);
            throw e;
        }
    }

    @Override
    public boolean handleLevelUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        try {
            log.info("处理用户等级升级: userId={}, {}级->{}级", userId, fromLevel, toLevel);

            // 1. 验证升级的合理性
            if (!isValidLevelUpgrade(fromLevel, toLevel)) {
                log.error("升级参数不合理: fromLevel={}, toLevel={}", fromLevel, toLevel);
                return false;
            }

            // 2. 检查目标等级配置是否存在
            LevelConfig levelConfig = levelConfigService.getConfigByLevel(toLevel);
            if (levelConfig == null) {
                log.error("目标等级配置不存在: level={}", toLevel);
                return false;
            }

            // 3. 创建成长礼任务
            boolean taskResult = growthGiftTaskService.createGiftTaskForUpgrade(userId, fromLevel, toLevel, upgradeTime);
            if (!taskResult) {
                log.error("创建成长礼任务失败: userId={}, {}级->{}级", userId, fromLevel, toLevel);
                // 不返回false，因为升级本身是成功的，只是成长礼创建失败
            }

            // 4. 触发其他升级相关的业务逻辑（如发放升级奖励等）
            triggerUpgradeRewards(userId, fromLevel, toLevel, upgradeTime);

            log.info("处理用户等级升级完成: userId={}, {}级->{}级", userId, fromLevel, toLevel);
            return true;

        } catch (Exception e) {
            log.error("处理用户等级升级失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            throw e;
        }
    }

    @Override
    public Integer calculateUserLevel(Integer totalPoints) {
        try {
            if (totalPoints == null || totalPoints < 0) {
                return 1; // 默认等级1
            }

            LevelConfig levelConfig = levelConfigService.getConfigByTotalPoints(totalPoints);
            return levelConfig != null ? levelConfig.getLevel() : 1;

        } catch (Exception e) {
            log.error("计算用户等级失败: totalPoints={}", totalPoints, e);
            return 1;
        }
    }

    @Override
    public UserLevel getCurrentUserLevel(String userId) {
        try {
            if (!StringUtils.hasText(userId)) {
                return null;
            }

            return userLevelService.getUserLevel(userId);

        } catch (Exception e) {
            log.error("获取用户当前等级失败: userId={}", userId, e);
            return null;
        }
    }

    @Override
    public boolean initializeUserLevel(String userId, Integer initialPoints) {
        try {
            log.info("初始化用户等级: userId={}, initialPoints={}", userId, initialPoints);

            // 1. 检查用户是否已存在等级记录
            UserLevel existingLevel = userLevelService.getUserLevel(userId);
            if (existingLevel != null) {
                log.warn("用户等级已存在，无需初始化: userId={}", userId);
                return true;
            }

            // 2. 计算初始等级
            Integer initialLevel = calculateUserLevel(initialPoints);

            // 3. 创建用户等级记录
            UserLevel userLevel = new UserLevel();
            userLevel.setUserId(userId);
            userLevel.setCurrentLevel(initialLevel);
            userLevel.setTotalPoints(initialPoints != null ? initialPoints : 0);
            userLevel.setCreateTime(new Date());
            userLevel.setLastUpdateTime(new Date());

            boolean result = userLevelService.createUserLevel(userLevel);
            
            log.info("初始化用户等级完成: userId={}, level={}, points={}, result={}", 
                userId, initialLevel, initialPoints, result);

            return result;

        } catch (Exception e) {
            log.error("初始化用户等级失败: userId={}, initialPoints={}", userId, initialPoints, e);
            return false;
        }
    }

    @Override
    public boolean syncUserLevelFromPoints(String userId, UserPointsSummary pointsSummary) {
        try {
            log.info("从积分同步用户等级: userId={}", userId);

            if (pointsSummary == null) {
                log.error("积分汇总信息为空: userId={}", userId);
                return false;
            }

            // 1. 获取用户当前等级
            UserLevel currentLevel = userLevelService.getUserLevel(userId);
            
            // 2. 计算新等级
            Integer totalPoints = pointsSummary.getTotalPoints();
            Integer newLevel = calculateUserLevel(totalPoints);

            if (currentLevel == null) {
                // 初始化用户等级
                return initializeUserLevel(userId, totalPoints);
            } else {
                // 检查是否需要升级
                Integer currentLevelNum = currentLevel.getCurrentLevel();
                if (newLevel > currentLevelNum) {
                    // 触发升级检查
                    return checkLevelUpgrade(userId, currentLevelNum, totalPoints, new Date());
                } else {
                    // 只更新积分，不升级
                    currentLevel.setTotalPoints(totalPoints);
                    currentLevel.setLastUpdateTime(new Date());
                    return userLevelService.updateUserLevel(currentLevel);
                }
            }

        } catch (Exception e) {
            log.error("从积分同步用户等级失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public List<UserLevel> getBatchUserLevels(List<String> userIds) {
        try {
            if (userIds == null || userIds.isEmpty()) {
                return null;
            }

            return userLevelService.batchGetUserLevels(userIds);

        } catch (Exception e) {
            log.error("批量获取用户等级失败: userIds={}", userIds, e);
            return null;
        }
    }

    @Override
    public boolean batchProcessLevelUpgrade(List<String> userIds) {
        try {
            log.info("批量处理用户升级检查: userIds.size={}", userIds.size());

            if (userIds == null || userIds.isEmpty()) {
                return true;
            }

            int successCount = 0;
            int failCount = 0;

            for (String userId : userIds) {
                try {
                    UserLevel userLevel = userLevelService.getUserLevel(userId);
                    if (userLevel != null) {
                        boolean result = checkLevelUpgrade(userId, userLevel.getCurrentLevel(), 
                            userLevel.getTotalPoints(), new Date());
                        if (result) {
                            successCount++;
                        }
                    }
                } catch (Exception e) {
                    log.error("处理单个用户升级失败: userId={}", userId, e);
                    failCount++;
                }
            }

            log.info("批量处理用户升级完成: 总数={}, 成功={}, 失败={}", 
                userIds.size(), successCount, failCount);

            return failCount == 0;

        } catch (Exception e) {
            log.error("批量处理用户升级失败: userIds.size={}", 
                userIds != null ? userIds.size() : 0, e);
            return false;
        }
    }

    @Override
    public boolean checkGiftEligibility(String userId, Integer targetLevel) {
        try {
            log.debug("检查成长礼资格: userId={}, targetLevel={}", userId, targetLevel);

            // 1. 参数校验
            if (!StringUtils.hasText(userId) || targetLevel == null || targetLevel <= 1) {
                log.debug("参数无效或等级过低，不符合成长礼条件: userId={}, targetLevel={}", userId, targetLevel);
                return false;
            }

            // 2. 检查等级配置是否存在
            LevelConfig levelConfig = levelConfigService.getConfigByLevel(targetLevel);
            if (levelConfig == null) {
                log.warn("等级配置不存在: level={}", targetLevel);
                return false;
            }

            // 3. 检查是否已有该等级的成长礼任务（避免重复创建）
            List<GrowthGiftTask> existingTasks = growthGiftTaskService.getUserTasksByLevel(userId, targetLevel);
            if (existingTasks != null && !existingTasks.isEmpty()) {
                log.info("用户已有该等级的成长礼任务: userId={}, level={}", userId, targetLevel);
                return false;
            }

            // 4. 检查用户状态（可扩展：黑名单、冻结状态等）
            if (!isUserAccountNormal(userId)) {
                log.warn("用户账户状态异常，无法获得成长礼: userId={}", userId);
                return false;
            }
            
            log.debug("成长礼资格检查通过: userId={}, targetLevel={}", userId, targetLevel);
            return true;

        } catch (Exception e) {
            log.error("检查成长礼资格失败: userId={}, targetLevel={}", userId, targetLevel, e);
            return false;
        }
    }

    /**
     * 检查用户账户状态是否正常
     * @param userId 用户ID
     * @return 是否正常
     */
    private boolean isUserAccountNormal(String userId) {
        // 这里可以扩展更多检查逻辑：
        // 1. 检查用户是否在黑名单
        // 2. 检查用户账户是否被冻结
        // 3. 检查用户是否符合地区限制
        // 4. 检查用户年龄是否符合要求
        return true; // 目前暂时返回true
    }

    @Override
    public boolean isValidLevelUpgrade(Integer fromLevel, Integer toLevel) {
        try {
            // 1. 参数校验
            if (fromLevel == null || toLevel == null) {
                return false;
            }

            // 2. 升级必须是递增的
            if (toLevel <= fromLevel) {
                return false;
            }

            // 3. 不能跨越太多等级（防止异常数据）
            int levelGap = toLevel - fromLevel;
            if (levelGap > 10) { // 最多允许跨10级
                log.warn("升级跨度过大: fromLevel={}, toLevel={}, gap={}", fromLevel, toLevel, levelGap);
                return false;
            }

            // 4. 检查等级范围合理性（1-100）
            if (fromLevel < 1 || toLevel < 1 || toLevel > 100) {
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("验证升级合理性失败: fromLevel={}, toLevel={}", fromLevel, toLevel, e);
            return false;
        }
    }

    @Override
    public Integer getPointsNeededForNextLevel(Integer currentLevel) {
        try {
            if (currentLevel == null || currentLevel < 1) {
                return null;
            }

            Integer nextLevel = currentLevel + 1;
            LevelConfig nextLevelConfig = levelConfigService.getConfigByLevel(nextLevel);
            
            if (nextLevelConfig == null) {
                // 已是最高等级
                return null;
            }

            return nextLevelConfig.getMinTotalPoints();

        } catch (Exception e) {
            log.error("获取下一等级所需积分失败: currentLevel={}", currentLevel, e);
            return null;
        }
    }

    @Override
    public boolean validateUserPointsConsistency(String userId) {
        try {
            log.info("验证用户积分数据一致性: userId={}", userId);

            // 1. 获取用户等级信息
            UserLevel userLevel = userLevelService.getUserLevel(userId);
            if (userLevel == null) {
                log.warn("用户等级信息不存在: userId={}", userId);
                return false;
            }

            // 2. 根据积分计算应有等级
            Integer currentPoints = userLevel.getTotalPoints();
            Integer calculatedLevel = calculateUserLevel(currentPoints);
            Integer actualLevel = userLevel.getCurrentLevel();

            // 3. 检查等级是否一致
            if (!calculatedLevel.equals(actualLevel)) {
                log.warn("用户等级数据不一致: userId={}, actualLevel={}, calculatedLevel={}, points={}", 
                    userId, actualLevel, calculatedLevel, currentPoints);
                return false;
            }

            log.info("用户积分数据一致性验证通过: userId={}, level={}, points={}", 
                userId, actualLevel, currentPoints);
            return true;

        } catch (Exception e) {
            log.error("验证用户积分数据一致性失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 触发升级奖励（注释掉，由其他服务处理）
     */

    private void triggerUpgradeRewards(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        try {
            // 发送升级奖励事件到其他服务
            Map<String, Object> rewardData = new HashMap<>();
            rewardData.put("userId", userId);
            rewardData.put("fromLevel", fromLevel);
            rewardData.put("toLevel", toLevel);
            rewardData.put("upgradeTime", upgradeTime);
            
            // 发送到奖励服务
            messageSendService.sendUpgradeRewardEvent(rewardData);
            
        } catch (Exception e) {
            log.error("触发升级奖励失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
        }
    }
    
    @Override
    public java.util.Map<String, Object> monitorSystemHealth() {
        try {
            java.util.Map<String, Object> healthInfo = new java.util.HashMap<>();
            
            // 检查服务依赖状态
            healthInfo.put("userLevelService", userLevelService != null ? "正常" : "异常");
            healthInfo.put("growthGiftTaskService", growthGiftTaskService != null ? "正常" : "异常");
            healthInfo.put("levelConfigService", levelConfigService != null ? "正常" : "异常");
            healthInfo.put("messageSendService", messageSendService != null ? "正常" : "异常");
            
            // 检查等级配置完整性
            try {
                List<LevelConfig> configs = levelConfigService.getAllEnabledConfigs();
                healthInfo.put("enabledLevelCount", configs != null ? configs.size() : 0);
                healthInfo.put("levelConfigStatus", "正常");
            } catch (Exception e) {
                healthInfo.put("levelConfigStatus", "异常: " + e.getMessage());
                healthInfo.put("enabledLevelCount", 0);
            }
            
            // 系统健康状态评估
            boolean isHealthy = userLevelService != null && 
                               growthGiftTaskService != null && 
                               levelConfigService != null && 
                               messageSendService != null;
            
            healthInfo.put("overallStatus", isHealthy ? "健康" : "异常");
            healthInfo.put("checkTime", new java.util.Date());
            
            log.debug("系统健康检查完成: {}", healthInfo);
            return healthInfo;
            
        } catch (Exception e) {
            log.error("系统健康检查失败", e);
            java.util.Map<String, Object> errorInfo = new java.util.HashMap<>();
            errorInfo.put("overallStatus", "检查失败");
            errorInfo.put("error", e.getMessage());
            errorInfo.put("checkTime", new java.util.Date());
            return errorInfo;
        }
    }

    @Override
    public Map<String, Object> getMonitorStatistics() {
        try {
            Map<String, Object> statistics = new HashMap<>();
            
            // 获取系统健康状态
            Map<String, Object> healthInfo = monitorSystemHealth();
            statistics.put("health", healthInfo);
            
            // 获取用户等级分布统计
            try {
                Map<String, Object> userLevelStats = userLevelService.getUserLevelStatistics();
                statistics.put("levelDistribution", userLevelStats.get("levelDistribution"));
                statistics.put("totalUsers", userLevelStats.get("totalUsers"));
            } catch (Exception e) {
                log.error("获取用户等级分布统计失败", e);
                statistics.put("levelDistribution", new HashMap<>());
                statistics.put("totalUsers", 0);
            }
            
            // 获取成长礼任务统计
            try {
                Map<String, Object> taskStats = growthGiftTaskService.getTaskStatistics();
                statistics.put("taskStatistics", taskStats);
            } catch (Exception e) {
                log.error("获取成长礼任务统计失败", e);
                statistics.put("taskStatistics", new HashMap<>());
            }
            
            // 系统运行时间等其他统计信息
            statistics.put("monitorTime", new Date());
            
            log.debug("获取监控统计完成: {}", statistics);
            return statistics;
            
        } catch (Exception e) {
            log.error("获取监控统计失败", e);
            Map<String, Object> errorStats = new HashMap<>();
            errorStats.put("error", "获取统计信息失败: " + e.getMessage());
            errorStats.put("monitorTime", new Date());
            return errorStats;
        }
    }
} 