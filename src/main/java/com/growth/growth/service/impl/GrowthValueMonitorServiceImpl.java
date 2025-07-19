package com.growth.growth.service.impl;

import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.model.po.UserLevel;
import com.growth.growth.model.po.UserPointsSummary;
import com.growth.growth.service.*;
import com.growth.growth.util.UuidUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.growth.growth.model.po.GrowthGiftTask;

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

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ReminderScheduleService reminderScheduleService;

    @Override
    public boolean onPointsChanged(String userId, Integer oldPoints, Integer newPoints, Date changeTime) {
        try {
            log.info("处理用户积分变更: userId={}, {}分->{}分", userId, oldPoints, newPoints);

            // 1. 参数校验
            if (!StringUtils.hasText(userId) || newPoints == null || changeTime == null) {
                log.error("积分变更参数无效: userId={}, newPoints={}, changeTime={}", userId, newPoints, changeTime);
                return false;
            }

            // 2. 获取用户当前等级信息（带乐观锁）
            UserLevel currentUserLevel = userLevelService.getUserLevel(userId);
            if (currentUserLevel == null) {
                log.error("用户等级信息不存在: userId={}", userId);
                return false;
            }

            Integer currentLevel = currentUserLevel.getCurrentLevel();
            Integer oldTotalPoints = currentUserLevel.getTotalPoints();

            // 3. 计算新的总积分
            Integer pointsChange = newPoints - (oldPoints == null ? 0 : oldPoints);
            Integer newTotalPoints = (oldTotalPoints == null ? 0 : oldTotalPoints) + pointsChange;
            
            // 4. 根据新积分计算应有等级
            LevelConfig targetLevelConfig = levelConfigService.getConfigByTotalPoints(newTotalPoints);
            if (targetLevelConfig == null) {
                log.debug("根据积分未找到对应等级配置: totalPoints={}", newTotalPoints);
                return false;
            }

            Integer targetLevel = targetLevelConfig.getLevel();

            // 5. 检查是否发生升级
            if (targetLevel > currentLevel) {
                log.info("检测到用户升级: userId={}, {}级->{}级", userId, currentLevel, targetLevel);
                // 发生升级：一次性更新积分和等级，并处理升级逻辑
                return handleUserLevelUpgradeWithUpdate(userId, currentUserLevel, currentLevel, targetLevel, newTotalPoints, changeTime);
            } else {
                // 无升级：仅更新积分
                return updateUserLevelWithOptimisticLock(currentUserLevel, newTotalPoints, changeTime);
            }

        } catch (Exception e) {
            log.error("处理用户积分变更失败: userId={}, {}分->{}分", userId, oldPoints, newPoints, e);
            throw e;
        }
    }

    /**
     * 使用乐观锁更新用户等级信息（无升级情况）
     */
    private boolean updateUserLevelWithOptimisticLock(UserLevel userLevel, Integer newTotalPoints, Date changeTime) {
        try {
            userLevel.setTotalPoints(newTotalPoints);
            userLevel.setLastUpdateTime(changeTime);
            userLevel.setUpdateTime(new Date());
            
            boolean result = userLevelService.updateUserLevel(userLevel);
            if (result) {
                log.debug("用户积分更新完成，无升级: userId={}, totalPoints={}", userLevel.getUserId(), newTotalPoints);
            }
            return result;
            
        } catch (Exception e) {
            log.error("乐观锁更新用户等级失败: userId={}, version={}", userLevel.getUserId(), userLevel.getVersion(), e);
            return false;
        }
    }

    /**
     * 处理用户等级升级（包含一次性更新积分和等级）
     */
    private boolean handleUserLevelUpgradeWithUpdate(String userId, UserLevel currentUserLevel, Integer fromLevel, Integer toLevel, Integer totalPoints, Date upgradeTime) {
        try {
            log.info("开始处理用户等级升级: userId={}, {}级->{}级", userId, fromLevel, toLevel);

            // 1. 先一次性更新用户等级和积分（使用乐观锁）
            currentUserLevel.setCurrentLevel(toLevel);
            currentUserLevel.setTotalPoints(totalPoints);
            currentUserLevel.setLastUpdateTime(upgradeTime);
            currentUserLevel.setLevelAchieveTime(upgradeTime);
            currentUserLevel.setLastUpgradeTime(upgradeTime);
            currentUserLevel.setUpdateTime(new Date());
            
            boolean finalUpdateResult = userLevelService.updateUserLevel(currentUserLevel);
            if (!finalUpdateResult) {
                log.error("一次性更新用户等级和积分失败: userId={}, targetLevel={}", userId, toLevel);
                return false;
            }
            
            log.info("用户等级数据库更新成功: userId={}, 原等级={}, 最终等级={}, 总积分={}", 
                userId, fromLevel, toLevel, totalPoints);

            // 2. 数据库更新成功后，处理连续升级的业务逻辑（逐级处理）
            boolean hasBusinessProcessed = false;

            for (int level = fromLevel + 1; level <= toLevel; level++) {
                LevelConfig levelConfig = levelConfigService.getConfigByLevel(level);
                if (levelConfig == null) {
                    log.warn("等级配置不存在，跳过业务处理: level={}", level);
                    continue;
                }

                // 检查积分是否满足该等级要求
                if (totalPoints >= levelConfig.getMinTotalPoints()) {
                    // 检查成长礼资格
                    if (checkGiftEligibility(userId, level)) {
                        // 处理升级到该等级的业务逻辑（创建成长礼任务和发送消息）
                        boolean upgradeResult = processLevelUpgradeBusinessLogic(userId, level - 1, level, upgradeTime);
                        if (upgradeResult) {
                            hasBusinessProcessed = true;
                            log.info("用户升级业务逻辑处理成功: userId={}, {}级->{}级", userId, level - 1, level);
                        } else {
                            log.error("用户升级业务逻辑处理失败: userId={}, {}级->{}级", userId, level - 1, level);
                            // 业务逻辑失败不影响等级更新，因为数据库已经成功更新
                        }
                    } else {
                        log.info("用户不符合成长礼条件，仅记录升级: userId={}, level={}", userId, level);
                        hasBusinessProcessed = true;
                    }
                }
            }

            return hasBusinessProcessed;

        } catch (Exception e) {
            log.error("处理用户等级升级失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            throw e;
        }
    }

    /**
     * 处理单级升级的业务逻辑（数据库已更新，仅处理业务逻辑）
     */
    private boolean processLevelUpgradeBusinessLogic(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        try {
            log.info("处理单级升级业务逻辑: userId={}, {}级->{}级", userId, fromLevel, toLevel);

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
                return false; // 任务创建失败就不发送消息了
            }

            // 4. 发送升级相关的所有消息（任务创建成功后再发送）
            sendUpgradeMessages(userId, fromLevel, toLevel, upgradeTime);

            log.info("单级升级业务逻辑处理完成: userId={}, {}级->{}级", userId, fromLevel, toLevel);
            return true;

        } catch (Exception e) {
            log.error("处理单级升级业务逻辑失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            return false; // 不抛异常，避免影响其他等级的处理
        }
    }

    /**
     * 发送升级相关的完整消息（使用新的服务）
     */
    private void sendUpgradeMessages(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        try {
            log.info("发送升级相关消息: userId={}, {}级->{}级", userId, fromLevel, toLevel);

            // 1. 发送升级奖励事件（通知其他服务）
            Map<String, Object> rewardData = new HashMap<>();
            rewardData.put("userId", userId);
            rewardData.put("fromLevel", fromLevel);
            rewardData.put("toLevel", toLevel);
            rewardData.put("upgradeTime", upgradeTime);
            
            String rewardEventId = messageSendService.sendUpgradeRewardEvent(rewardData);
            if (rewardEventId != null) {
                log.info("发送升级奖励事件成功: userId={}, messageId={}", userId, rewardEventId);
            }

            // 3. 查询刚创建的成长礼任务
            List<GrowthGiftTask> userTasks = growthGiftTaskService.getUserTasksByLevel(userId, toLevel);
            GrowthGiftTask latestTask = null;
            if (userTasks != null && !userTasks.isEmpty()) {
                // 获取最新创建的任务
                latestTask = userTasks.stream()
                    .filter(task -> task.getUpgradeTime() != null)
                    .max((t1, t2) -> t1.getUpgradeTime().compareTo(t2.getUpgradeTime()))
                    .orElse(userTasks.get(userTasks.size() - 1));
            }

            if (latestTask == null) {
                log.warn("未找到对应的成长礼任务，无法启动提醒调度: userId={}, level={}", userId, toLevel);
                return;
            }

            // 4. 启动提醒调度流程（发送立即通知和第一次延迟消息）
            boolean scheduleStarted = reminderScheduleService.startReminderSchedule(
                latestTask.getTaskId(), userId, toLevel, latestTask.getExpireTime());
            
            if (scheduleStarted) {
                log.info("启动提醒调度流程成功: userId={}, level={}, taskId={}", userId, toLevel, latestTask.getTaskId());
            } else {
                log.warn("启动提醒调度流程失败: userId={}, level={}, taskId={}", userId, toLevel, latestTask.getTaskId());
            }

        } catch (Exception e) {
            log.error("发送升级相关消息失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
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
        // 此方法已被重构到onPointsChanged中，保留接口兼容性
        log.warn("checkLevelUpgrade方法已废弃，请使用onPointsChanged方法: userId={}", userId);
        return false;
    }

    @Override
    public boolean handleLevelUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        // 此方法已被重构到processLevelUpgradeBusinessLogic中，保留接口兼容性
        log.warn("handleLevelUpgrade方法已废弃，请使用onPointsChanged方法: userId={}", userId);
        return false;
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

            // 直接调用onPointsChanged方法
            return onPointsChanged(userId, 0, pointsSummary.getTotalPoints(), new Date());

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
        // 此方法功能可以通过批量调用onPointsChanged实现
        log.warn("batchProcessLevelUpgrade方法已废弃，建议使用onPointsChanged批量处理");
        return false;
    }

    @Override
    public boolean checkGiftEligibility(String userId, Integer targetLevel) {
        try {
            // 检查成长礼资格的逻辑
            if (!StringUtils.hasText(userId) || targetLevel == null) {
                return false;
            }

            // 1. 检查用户账户状态
            if (!isUserAccountNormal(userId)) {
                log.info("用户账户状态异常，不符合成长礼条件: userId={}", userId);
                return false;
            }

            // 2. 检查等级配置
            LevelConfig levelConfig = levelConfigService.getConfigByLevel(targetLevel);
            if (levelConfig == null) {
                log.info("等级配置不存在，不符合成长礼条件: level={}", targetLevel);
                return false;
            }

            // 3. 可以添加更多检查逻辑，比如检查用户是否已经领取过该等级的成长礼等

            return true;

        } catch (Exception e) {
            log.error("检查成长礼资格失败: userId={}, targetLevel={}", userId, targetLevel, e);
            return false;
        }
    }

    /**
     * 检查用户账户状态是否正常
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

    @Override
    public Map<String, Object> getMonitorStatistics() {
        Map<String, Object> statistics = new HashMap<>();
        // 添加监控统计信息
        statistics.put("timestamp", new Date());
        statistics.put("service", "GrowthValueMonitorService");
        return statistics;
    }

    @Override
    public Map<String, Object> monitorSystemHealth() {
        Map<String, Object> health = new HashMap<>();
        // 添加系统健康检查
        health.put("timestamp", new Date());
        health.put("status", "healthy");
        return health;
    }
} 