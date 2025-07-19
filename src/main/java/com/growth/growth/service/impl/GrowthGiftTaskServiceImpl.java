package com.growth.growth.service.impl;

import com.growth.growth.mapper.GrowthGiftTaskMapper;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.model.dto.ChainedReminderResult;
import com.growth.growth.model.dto.TaskStatistics;
import com.growth.growth.service.*;
import com.growth.growth.util.UuidUtil;
import com.growth.growth.util.ShardingUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 成长礼任务服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class GrowthGiftTaskServiceImpl implements GrowthGiftTaskService {

    @Autowired
    private GrowthGiftTaskMapper growthGiftTaskMapper;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private LevelConfigService levelConfigService;

    @Autowired
    private MessageSendService messageSendService;

    @Autowired
    private ReminderScheduleService reminderScheduleService;

    @Autowired
    private NotificationService notificationService;

    @Value("${growth.gift-expire-days:30}")
    private int giftExpireDays;

    @Override
    public boolean createGiftTaskForUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        try {
            log.info("开始为用户创建升级成长礼任务: userId={}, {}级->{}级", userId, fromLevel, toLevel);

            // 1. 校验参数
            if (!StringUtils.hasText(userId) || toLevel == null || upgradeTime == null) {
                log.error("创建成长礼任务参数不全: userId={}, toLevel={}, upgradeTime={}", userId, toLevel, upgradeTime);
                return false;
            }

            // 2. 检查等级配置是否存在
            LevelConfig levelConfig = levelConfigService.getConfigByLevel(toLevel);
            if (levelConfig == null) {
                log.warn("等级配置不存在，无法创建成长礼任务: level={}", toLevel);
                return false;
            }

            // 3. 检查是否已存在该等级的成长礼任务
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            List<GrowthGiftTask> existingTasks = growthGiftTaskMapper.selectByUserIdAndToLevelFromShard(tableName, userId, toLevel);
            if (!existingTasks.isEmpty()) {
                log.warn("用户已存在该等级的成长礼任务: userId={}, level={}", userId, toLevel);
                return false;
            }

            // 4. 创建成长礼任务
            GrowthGiftTask task = new GrowthGiftTask();
            task.setTaskId(UuidUtil.generateId());
            task.setUserId(userId);
            task.setFromLevel(fromLevel);
            task.setGiftLevel(toLevel);
            task.setUpgradeTime(upgradeTime);
            task.setCreateTime(new Date());
            task.setTaskStatus(0); // 0-待领取
            
            // 设置过期时间（升级后30天）
            Calendar cal = Calendar.getInstance();
            cal.setTime(upgradeTime);
            cal.add(Calendar.DAY_OF_MONTH, giftExpireDays);
            task.setExpireTime(cal.getTime());

            // 5. 插入数据库
            int insertResult = growthGiftTaskMapper.insertIntoShard(tableName, task);
            if (insertResult <= 0) {
                log.error("插入成长礼任务失败: userId={}, level={}", userId, toLevel);
                return false;
            }

            // 6. 发送成长礼任务创建事件
            String taskEventId = messageSendService.sendGiftTaskCreatedEvent(task);
            if (taskEventId != null) {
                log.info("发送成长礼任务创建事件成功: messageId={}", taskEventId);
            }

            log.info("成功创建成长礼任务: taskId={}, userId={}, level={}", task.getTaskId(), userId, toLevel);
            return true;

        } catch (Exception e) {
            log.error("创建升级成长礼任务失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean claimGift(String taskId, String userId) {
        try {
            log.info("用户开始领取成长礼: taskId={}, userId={}", taskId, userId);

            // 1. 查询任务
            GrowthGiftTask task = growthGiftTaskMapper.selectByPrimaryKey(taskId);
            if (task == null) {
                log.error("成长礼任务不存在: taskId={}", taskId);
                return false;
            }

            // 2. 验证任务归属
            if (!userId.equals(task.getUserId())) {
                log.error("用户无权限领取该成长礼: taskId={}, userId={}, taskUserId={}", 
                    taskId, userId, task.getUserId());
                return false;
            }

            // 3. 检查任务状态
            if (task.getTaskStatus() != 0) {
                log.warn("成长礼任务状态不正确: taskId={}, status={}", taskId, task.getTaskStatus());
                return false;
            }

            // 4. 检查是否过期
            if (task.getExpireTime().before(new Date())) {
                log.warn("成长礼任务已过期: taskId={}, expireTime={}", taskId, task.getExpireTime());
                return false;
            }

            // 5. 更新任务状态为已领取
            task.setTaskStatus(1); // 1-已领取
            task.setReceiveTime(new Date());
            task.setUpdateTime(new Date());

            int updateResult = growthGiftTaskMapper.updateByPrimaryKeySelective(task);
            if (updateResult <= 0) {
                log.error("更新成长礼任务状态失败: taskId={}", taskId);
                return false;
            }

            // 6. 停止链式提醒（使用ReminderScheduleService）
            boolean remindersStopped = reminderScheduleService.stopReminderSchedule(taskId);
            if (remindersStopped) {
                log.info("停止提醒调度成功: taskId={}", taskId);
            }

            // 7. 发送成长礼领取确认通知（使用NotificationService）
            boolean confirmationSent = notificationService.sendGiftReceiveConfirmation(
                userId, task.getGiftLevel(), task.getReceiveTime());
            if (confirmationSent) {
                log.info("发送领取确认通知成功: taskId={}, userId={}", taskId, userId);
            }

            // 8. 发送成长礼领取事件
            String receiveEventId = messageSendService.sendGiftReceiveEvent(
                taskId, userId, task.getGiftLevel(), task.getReceiveTime());
            if (receiveEventId != null) {
                log.info("发送成长礼领取事件成功: messageId={}", receiveEventId);
            }

            log.info("用户成功领取成长礼: taskId={}, userId={}, level={}", taskId, userId, task.getGiftLevel());
            return true;

        } catch (Exception e) {
            log.error("用户领取成长礼失败: taskId={}, userId={}", taskId, userId, e);
            throw e;
        }
    }

    @Override
    public List<GrowthGiftTask> getUserTasksByLevel(String userId, Integer level) {
        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            return growthGiftTaskMapper.selectByUserIdAndToLevelFromShard(tableName, userId, level);
        } catch (Exception e) {
            log.error("查询用户指定等级任务失败: userId={}, level={}", userId, level, e);
            return new ArrayList<>();
        }
    }

    @Override
    public Map<String, Object> getTaskStatistics() {
        Map<String, Object> statistics = new HashMap<>();
        
        try {
            // 统计各种状态的任务数量
            long unclaimedCount = growthGiftTaskMapper.countByStatus(GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
            long claimedCount = growthGiftTaskMapper.countByStatus(GrowthGiftTask.TaskStatus.RECEIVED.getCode());
            long expiredCount = growthGiftTaskMapper.countByStatus(GrowthGiftTask.TaskStatus.EXPIRED.getCode());
            long totalCount = unclaimedCount + claimedCount + expiredCount;
            
            statistics.put("unclaimedCount", unclaimedCount);
            statistics.put("claimedCount", claimedCount);
            statistics.put("expiredCount", expiredCount);
            statistics.put("totalCount", totalCount);
            
            // 添加时间信息
            statistics.put("queryTime", new Date());
            
            log.debug("任务统计信息：未领取={}, 已领取={}, 已过期={}, 总计={}", 
                    unclaimedCount, claimedCount, expiredCount, totalCount);
            
        } catch (Exception e) {
            log.error("获取任务统计信息失败: {}", e.getMessage(), e);
            throw new RuntimeException("获取任务统计信息失败", e);
        }
        
        return statistics;
    }

    @Override
    public GrowthGiftTask getTaskById(String taskId) {
        try {
            return growthGiftTaskMapper.selectByPrimaryKey(taskId);
        } catch (Exception e) {
            log.error("查询成长礼任务失败: taskId={}", taskId, e);
            return null;
        }
    }

    @Override
    public List<GrowthGiftTask> getTasksByUserIdAndStatus(String userId, Integer status) {
        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            return growthGiftTaskMapper.selectByUserIdAndStatusFromShard(tableName, userId, status);
        } catch (Exception e) {
            log.error("查询用户成长礼任务失败: userId={}, status={}", userId, status, e);
            return new ArrayList<>();
        }
    }

    @Override
    public TaskStatistics getUserTaskStatistics(String userId) {
        try {
            if (!StringUtils.hasText(userId)) {
                log.warn("获取用户任务统计参数无效: userId={}", userId);
                return new TaskStatistics();
            }

            TaskStatistics statistics = new TaskStatistics();
            
            // 统计各种状态的任务数量
            long unclaimedCount = growthGiftTaskMapper.countByUserIdAndStatus(userId, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
            long claimedCount = growthGiftTaskMapper.countByUserIdAndStatus(userId, GrowthGiftTask.TaskStatus.RECEIVED.getCode());
            long expiredCount = growthGiftTaskMapper.countByUserIdAndStatus(userId, GrowthGiftTask.TaskStatus.EXPIRED.getCode());
            long totalCount = growthGiftTaskMapper.countByUserId(userId);
            
            statistics.setUnclaimedCount(unclaimedCount);
            statistics.setClaimedCount(claimedCount);
            statistics.setExpiredCount(expiredCount);
            statistics.setTotalCount(totalCount);
            
            // 获取时间信息
            Date latestTaskTime = growthGiftTaskMapper.selectLatestCreateTimeByUserId(userId);
            Date latestClaimTime = growthGiftTaskMapper.selectLatestClaimTimeByUserId(userId);
            
            statistics.setLatestTaskTime(latestTaskTime);
            statistics.setLatestClaimTime(latestClaimTime);
            
            log.debug("用户任务统计信息：userId={}, 未领取={}, 已领取={}, 已过期={}, 总计={}", 
                    userId, unclaimedCount, claimedCount, expiredCount, totalCount);
            
            return statistics;
            
        } catch (Exception e) {
            log.error("获取用户任务统计信息失败: userId={}", userId, e);
            throw new RuntimeException("获取用户任务统计信息失败", e);
        }
    }

    public List<GrowthGiftTask> getExpiredTasks() {
        try {
            Date now = new Date();
            Map<String, Object> params = new HashMap<>();
            params.put("taskStatus", 0); // 待领取状态
            params.put("expireTimeBefore", now);
            return growthGiftTaskMapper.selectByCondition(params);
        } catch (Exception e) {
            log.error("查询过期任务失败", e);
            return new ArrayList<>();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int processExpiredTasks() {
        try {
            List<GrowthGiftTask> expiredTasks = getExpiredTasks();
            if (expiredTasks.isEmpty()) {
                return 0;
            }

            int processedCount = 0;
            Date now = new Date();

            for (GrowthGiftTask task : expiredTasks) {
                try {
                    // 更新任务状态为已过期
                    task.setTaskStatus(2);
                    task.setUpdateTime(now);
                    
                    int updateResult = growthGiftTaskMapper.updateByPrimaryKeySelective(task);
                    if (updateResult > 0) {
                        processedCount++;
                        
                        // 取消相关提醒
                        reminderService.cancelTaskReminders(task.getTaskId());
                        
                        log.info("处理过期任务成功: taskId={}, userId={}", task.getTaskId(), task.getUserId());
                    }
                } catch (Exception e) {
                    log.error("处理过期任务失败: taskId={}", task.getTaskId(), e);
                }
            }

            log.info("批量处理过期任务完成: 总数={}, 成功处理={}", expiredTasks.size(), processedCount);
            return processedCount;
            
        } catch (Exception e) {
            log.error("批量处理过期任务失败", e);
            throw e;
        }
    }

    /**
     * 发送通知给用户（注释掉，由通知服务处理）
     */
    /*
    private void sendNotificationToUser(String userId, Integer level, GrowthGiftTask task) {
        try {
            // 构建通知消息
            Map<String, Object> notificationData = new HashMap<>();
            notificationData.put("userId", userId);
            notificationData.put("level", level);
            notificationData.put("taskId", task.getTaskId());
            notificationData.put("title", "恭喜升级！成长礼等您领取");
            notificationData.put("content", String.format("恭喜您升级到%d级！专属成长礼已为您准备好，快来领取吧！", level));
            notificationData.put("expireTime", task.getExpireTime());
            
            // 发送到通知服务
            messageSendService.sendNotification(notificationData);
            
        } catch (Exception e) {
            log.error("发送用户通知失败: userId={}, level={}", userId, level, e);
        }
    }
    */

    /**
     * 发放成长礼奖励（注释掉，由优惠券服务等处理）
     */
    /*
    private void issueGiftRewards(String userId, Integer level) {
        try {
            // 获取等级配置的奖励信息
            LevelConfig levelConfig = levelConfigService.getConfigByLevel(level);
            if (levelConfig == null) {
                return;
            }
            
            // 发放优惠券
            if (levelConfig.getCouponRewards() != null) {
                Map<String, Object> couponData = new HashMap<>();
                couponData.put("userId", userId);
                couponData.put("level", level);
                couponData.put("coupons", levelConfig.getCouponRewards());
                
                messageSendService.sendCouponIssue(couponData);
            }
            
            // 发放其他奖励...
            
        } catch (Exception e) {
            log.error("发放成长礼奖励失败: userId={}, level={}", userId, level, e);
        }
    }
    */

    @Override
    public List<GrowthGiftTask> getTasksByLevelRange(String userId, Integer levelFrom, Integer levelTo) {
        try {
            if (!StringUtils.hasText(userId) || levelFrom == null || levelTo == null) {
                log.warn("根据等级区间查询用户任务参数无效: userId={}, levelFrom={}, levelTo={}", 
                        userId, levelFrom, levelTo);
                return new ArrayList<>();
            }

            // 确保等级范围合理
            if (levelFrom > levelTo) {
                log.warn("等级范围无效: levelFrom={} > levelTo={}", levelFrom, levelTo);
                return new ArrayList<>();
            }

            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectByUserIdAndLevelRangeFromShard(tableName, userId, levelFrom, levelTo);
            
            log.debug("根据等级区间查询用户任务: userId={}, levelFrom={}, levelTo={}, 结果数量={}", 
                    userId, levelFrom, levelTo, tasks.size());
            
            return tasks != null ? tasks : new ArrayList<>();
            
        } catch (Exception e) {
            log.error("根据等级区间查询用户任务失败: userId={}, levelFrom={}, levelTo={}", 
                    userId, levelFrom, levelTo, e);
            return new ArrayList<>();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTask(GrowthGiftTask task) {
        try {
            if (task == null || !StringUtils.hasText(task.getTaskId())) {
                log.warn("更新任务参数无效: task={}", task);
                return false;
            }

            // 设置更新时间
            task.setUpdateTime(new Date());

            // 更新任务
            int result = growthGiftTaskMapper.updateByPrimaryKeySelective(task);
            
            if (result > 0) {
                log.info("更新任务成功: taskId={}", task.getTaskId());
                return true;
            } else {
                log.warn("更新任务失败，可能任务不存在: taskId={}", task.getTaskId());
                return false;
            }
            
        } catch (Exception e) {
            log.error("更新任务异常: taskId={}", task != null ? task.getTaskId() : null, e);
            return false;
        }
    }

    @Override
    public GrowthGiftTask getLatestUnclaimedTask(String userId) {
        try {
            if (!StringUtils.hasText(userId)) {
                log.warn("查询最新未领取任务参数无效: userId={}", userId);
                return null;
            }

            // 查询用户所有未领取的任务
            List<GrowthGiftTask> unclaimedTasks = getTasksByUserIdAndStatus(userId, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
            
            if (unclaimedTasks == null || unclaimedTasks.isEmpty()) {
                log.debug("用户没有未领取的成长礼任务: userId={}", userId);
                return null;
            }
            
            // 按升级时间倒序排列，获取最新的未领取任务
            GrowthGiftTask latestTask = unclaimedTasks.stream()
                .filter(task -> task.getUpgradeTime() != null)
                .max(java.util.Comparator.comparing(GrowthGiftTask::getUpgradeTime))
                .orElse(unclaimedTasks.get(0));
            
            log.debug("获取用户最新未领取任务: userId={}, taskId={}, giftLevel={}", 
                userId, latestTask.getTaskId(), latestTask.getGiftLevel());
            
            return latestTask;
            
        } catch (Exception e) {
            log.error("查询用户最新未领取任务失败: userId={}", userId, e);
            return null;
        }
    }

    @Override
    public boolean hasUnclaimedGifts(String userId) {
        try {
            if (!StringUtils.hasText(userId)) {
                return false;
            }

            // 查询用户未领取的任务
            List<GrowthGiftTask> unclaimedTasks = getTasksByUserIdAndStatus(userId, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
            
            // 过滤掉已过期的任务
            Date now = new Date();
            long validUnclaimedCount = unclaimedTasks.stream()
                .filter(task -> task.getExpireTime() == null || task.getExpireTime().after(now))
                .count();
            
            boolean hasUnclaimed = validUnclaimedCount > 0;
            log.debug("检查用户是否有未领取成长礼: userId={}, hasUnclaimed={}, validCount={}", 
                userId, hasUnclaimed, validUnclaimedCount);
            
            return hasUnclaimed;
            
        } catch (Exception e) {
            log.error("检查用户未领取成长礼失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public List<GrowthGiftTask> getTasksPaginated(int pageNum, int pageSize, Integer status) {
        try {
            // 计算偏移量（pageNum从1开始）
            int offset = (pageNum - 1) * pageSize;
            
            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectTasksPaginated(offset, pageSize, status);
            
            log.debug("分页查询任务：页码={}, 页大小={}, 状态={}, 结果数量={}", 
                    pageNum, pageSize, status, tasks.size());
            
            return tasks;
        } catch (Exception e) {
            log.error("分页查询任务失败：页码={}, 页大小={}, 状态={}, error: {}", 
                    pageNum, pageSize, status, e.getMessage(), e);
            throw new RuntimeException("分页查询任务失败", e);
        }
    }

    @Override
    public List<GrowthGiftTask> getTasksForReminder(Date startTime, Date endTime) {
        try {
            if (startTime == null || endTime == null) {
                log.warn("获取提醒任务参数无效: startTime={}, endTime={}", startTime, endTime);
                return new ArrayList<>();
            }

            if (startTime.after(endTime)) {
                log.warn("时间范围参数无效: startTime={} > endTime={}", startTime, endTime);
                return new ArrayList<>();
            }

            // 查询即将过期的任务（用于发送提醒）
            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectTasksForReminder(
                startTime, endTime, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
            
            log.debug("查询提醒时间范围内的任务: startTime={}, endTime={}, 结果数量={}", 
                startTime, endTime, tasks.size());
            
            return tasks;
            
        } catch (Exception e) {
            log.error("查询提醒时间范围内的任务失败: startTime={}, endTime={}", startTime, endTime, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<GrowthGiftTask> getTasksByUserId(String userId) {
        try {
            if (!StringUtils.hasText(userId)) {
                log.warn("查询用户任务参数无效: userId={}", userId);
                return new ArrayList<>();
            }

            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectByUserIdFromShard(tableName, userId);
            
            log.debug("查询用户所有任务: userId={}, 结果数量={}", userId, tasks.size());
            
            return tasks;
            
        } catch (Exception e) {
            log.error("查询用户所有任务失败: userId={}", userId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public String createGiftTask(String userId, Integer levelFrom, Integer levelTo, String giftContent) {
        // 此方法已废弃，请使用createGiftTaskForUpgrade方法
        log.warn("createGiftTask方法已废弃，建议使用createGiftTaskForUpgrade方法: userId={}, levelTo={}", userId, levelTo);
        
        try {
            boolean result = createGiftTaskForUpgrade(userId, levelFrom, levelTo, new Date());
            if (result) {
                // 需要查询刚创建的任务ID，这里简化处理
                List<GrowthGiftTask> tasks = getUserTasksByLevel(userId, levelTo);
                if (!tasks.isEmpty()) {
                    return tasks.get(tasks.size() - 1).getTaskId();
                }
            }
            return null;
        } catch (Exception e) {
            log.error("创建成长礼任务失败: userId={}, {}级->{}级", userId, levelFrom, levelTo, e);
            return null;
        }
    }

    // ==================== 跨分片聚合方法实现 ====================
    
    /**
     * 根据主键查询任务（自动查找分片）
     * 通过解析taskId中的信息或查询所有分片来找到任务
     */
    public GrowthGiftTask selectByPrimaryKey(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            return null;
        }

        try {
            // 方法1：如果taskId中包含分片信息（推荐）
            // 这里假设taskId格式包含可识别的分片信息，如果没有则使用方法2
            
            // 方法2：遍历所有分片查找（当前实现）
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getGiftTaskTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    try {
                        GrowthGiftTask task = growthGiftTaskMapper.selectByPrimaryKeyFromShard(tableName, taskId);
                        if (task != null) {
                            log.debug("在分片{}找到任务: taskId={}", tableName, taskId);
                            return task;
                        }
                    } catch (Exception e) {
                        log.debug("查询分片{}失败: taskId={}", tableName, taskId, e);
                    }
                }
            }
            
            log.warn("未找到任务: taskId={}", taskId);
            return null;
            
        } catch (Exception e) {
            log.error("根据主键查询任务失败: taskId={}", taskId, e);
            return null;
        }
    }

    /**
     * 根据主键选择性更新任务（自动查找分片）
     */
    public int updateByPrimaryKeySelective(GrowthGiftTask task) {
        if (task == null || !StringUtils.hasText(task.getTaskId())) {
            return 0;
        }

        try {
            // 首先查找任务所在的分片
            GrowthGiftTask existingTask = getTaskById(task.getTaskId());
            if (existingTask == null) {
                log.warn("任务不存在，无法更新: taskId={}", task.getTaskId());
                return 0;
            }

            // 根据userId确定分片
            String tableName = ShardingUtil.getGiftTaskTableName(existingTask.getUserId());
            return growthGiftTaskMapper.updateByPrimaryKeySelectiveInShard(tableName, task);
            
        } catch (Exception e) {
            log.error("根据主键更新任务失败: taskId={}", task.getTaskId(), e);
            return 0;
        }
    }

    /**
     * 根据状态统计任务数量（跨所有分片聚合）
     */
    public long countByStatus(Integer status) {
        try {
            long totalCount = 0;
            
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getGiftTaskTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    try {
                        long shardCount = growthGiftTaskMapper.countByStatusFromShard(tableName, status);
                        totalCount += shardCount;
                    } catch (Exception e) {
                        log.error("统计分片{}状态任务数量失败: status={}", tableName, status, e);
                    }
                }
            }
            
            log.debug("跨分片统计状态任务数量: status={}, totalCount={}", status, totalCount);
            return totalCount;
            
        } catch (Exception e) {
            log.error("跨分片统计状态任务数量失败: status={}", status, e);
            return 0;
        }
    }

    /**
     * 根据用户ID统计任务数量（跨分片聚合）
     */
    public long countByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return 0;
        }

        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            return growthGiftTaskMapper.countByUserIdFromShard(tableName, userId);
        } catch (Exception e) {
            log.error("统计用户任务数量失败: userId={}", userId, e);
            return 0;
        }
    }

    /**
     * 根据用户ID和状态统计任务数量（跨分片聚合）
     */
    public long countByUserIdAndStatus(String userId, Integer status) {
        if (!StringUtils.hasText(userId)) {
            return 0;
        }

        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            return growthGiftTaskMapper.countByUserIdAndStatusFromShard(tableName, userId, status);
        } catch (Exception e) {
            log.error("统计用户状态任务数量失败: userId={}, status={}", userId, status, e);
            return 0;
        }
    }

    /**
     * 获取用户最新任务创建时间（跨分片聚合）
     */
    public Date selectLatestCreateTimeByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return null;
        }

        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectByUserIdFromShard(tableName, userId);
            
            return tasks.stream()
                .filter(task -> task.getCreateTime() != null)
                .map(GrowthGiftTask::getCreateTime)
                .max(Date::compareTo)
                .orElse(null);
                
        } catch (Exception e) {
            log.error("获取用户最新任务创建时间失败: userId={}", userId, e);
            return null;
        }
    }

    /**
     * 获取用户最新任务领取时间（跨分片聚合）
     */
    public Date selectLatestClaimTimeByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return null;
        }

        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectByUserIdFromShard(tableName, userId);
            
            return tasks.stream()
                .filter(task -> task.getReceiveTime() != null)
                .map(GrowthGiftTask::getReceiveTime)
                .max(Date::compareTo)
                .orElse(null);
                
        } catch (Exception e) {
            log.error("获取用户最新任务领取时间失败: userId={}", userId, e);
            return null;
        }
    }

    /**
     * 查询即将过期的任务（跨所有分片聚合，用于提醒）
     */
    public List<GrowthGiftTask> selectTasksForReminder(Date startTime, Date endTime, Integer status) {
        try {
            List<GrowthGiftTask> allTasks = new ArrayList<>();
            
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getGiftTaskTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    try {
                        List<GrowthGiftTask> shardTasks = growthGiftTaskMapper.selectTasksForReminderFromShard(
                            tableName, startTime, endTime, status);
                        if (!CollectionUtils.isEmpty(shardTasks)) {
                            allTasks.addAll(shardTasks);
                        }
                    } catch (Exception e) {
                        log.error("查询分片{}提醒任务失败: startTime={}, endTime={}, status={}", 
                                tableName, startTime, endTime, status, e);
                    }
                }
            }
            
            // 按过期时间排序
            allTasks.sort((t1, t2) -> {
                if (t1.getExpireTime() == null && t2.getExpireTime() == null) return 0;
                if (t1.getExpireTime() == null) return 1;
                if (t2.getExpireTime() == null) return -1;
                return t1.getExpireTime().compareTo(t2.getExpireTime());
            });
            
            log.debug("跨分片查询提醒任务: startTime={}, endTime={}, status={}, totalCount={}", 
                    startTime, endTime, status, allTasks.size());
            
            return allTasks;
            
        } catch (Exception e) {
            log.error("跨分片查询提醒任务失败: startTime={}, endTime={}, status={}", startTime, endTime, status, e);
            return new ArrayList<>();
        }
    }

    /**
     * 分页查询任务（跨所有分片聚合）
     */
    public List<GrowthGiftTask> selectTasksPaginated(int offset, int limit, Integer status) {
        try {
            List<GrowthGiftTask> allTasks = new ArrayList<>();
            
            // 查询所有分片的数据
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getGiftTaskTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    try {
                        // 由于需要跨分片分页，这里先查询所有符合条件的数据
                        List<GrowthGiftTask> shardTasks = new ArrayList<>();
                        
                        // 简化实现：查询每个分片的所有符合状态条件的任务
                        // 在实际生产环境中，这种方式可能效率较低，建议优化
                        if (status != null) {
                            // 这里需要实现一个简单的按状态查询所有任务的方法
                            // 由于XML中没有直接的方法，暂时跳过此分片
                            continue;
                        } else {
                            // 查询分片中的所有任务，由于没有直接方法，暂时跳过
                            continue;
                        }
                        
                    } catch (Exception e) {
                        log.error("查询分片{}分页任务失败: offset={}, limit={}, status={}", 
                                tableName, offset, limit, status, e);
                    }
                }
            }
            
            // 按创建时间倒序排序
            allTasks.sort((t1, t2) -> {
                if (t1.getCreateTime() == null && t2.getCreateTime() == null) return 0;
                if (t1.getCreateTime() == null) return 1;
                if (t2.getCreateTime() == null) return -1;
                return t2.getCreateTime().compareTo(t1.getCreateTime());
            });
            
            // 执行分页
            int fromIndex = Math.min(offset, allTasks.size());
            int toIndex = Math.min(offset + limit, allTasks.size());
            
            List<GrowthGiftTask> pagedTasks = fromIndex < allTasks.size() ? 
                allTasks.subList(fromIndex, toIndex) : new ArrayList<>();
            
            log.debug("跨分片分页查询任务: offset={}, limit={}, status={}, totalCount={}, pagedCount={}", 
                    offset, limit, status, allTasks.size(), pagedTasks.size());
            
            return pagedTasks;
            
        } catch (Exception e) {
            log.error("跨分片分页查询任务失败: offset={}, limit={}, status={}", offset, limit, status, e);
            return new ArrayList<>();
        }
    }

    /**
     * 根据条件查询任务（支持复杂查询条件，跨所有分片聚合）
     */
    public List<GrowthGiftTask> selectByCondition(Map<String, Object> params) {
        try {
            List<GrowthGiftTask> allTasks = new ArrayList<>();
            
            // 解析查询参数
            Integer taskStatus = (Integer) params.get("taskStatus");
            Date expireTimeBefore = (Date) params.get("expireTimeBefore");
            Date expireTimeAfter = (Date) params.get("expireTimeAfter");
            String userId = (String) params.get("userId");
            
            // 如果有userId，只查询对应分片
            if (StringUtils.hasText(userId)) {
                String tableName = ShardingUtil.getGiftTaskTableName(userId);
                List<GrowthGiftTask> userTasks = growthGiftTaskMapper.selectByUserIdFromShard(tableName, userId);
                allTasks.addAll(filterTasksByCondition(userTasks, params));
            } else {
                // 查询所有分片
                for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                    String[] tableNames = ShardingUtil.getGiftTaskTableNamesForDatabase(dbIndex);
                    
                    for (String tableName : tableNames) {
                        try {
                            // 这里需要一个查询分片所有任务的方法，由于没有，暂时使用其他方式
                            if (taskStatus != null && expireTimeBefore != null) {
                                // 查询过期任务的特殊处理
                                Date startTime = new Date(0); // 很早的时间
                                List<GrowthGiftTask> shardTasks = growthGiftTaskMapper.selectTasksForReminderFromShard(
                                    tableName, startTime, expireTimeBefore, taskStatus);
                                allTasks.addAll(filterTasksByCondition(shardTasks, params));
                            }
                        } catch (Exception e) {
                            log.error("按条件查询分片{}任务失败: params={}", tableName, params, e);
                        }
                    }
                }
            }
            
            log.debug("跨分片按条件查询任务: params={}, totalCount={}", params, allTasks.size());
            return allTasks;
            
        } catch (Exception e) {
            log.error("跨分片按条件查询任务失败: params={}", params, e);
            return new ArrayList<>();
        }
    }

    /**
     * 根据条件过滤任务
     */
    private List<GrowthGiftTask> filterTasksByCondition(List<GrowthGiftTask> tasks, Map<String, Object> params) {
        if (CollectionUtils.isEmpty(tasks)) {
            return new ArrayList<>();
        }

        return tasks.stream()
            .filter(task -> {
                // 按状态过滤
                Integer taskStatus = (Integer) params.get("taskStatus");
                if (taskStatus != null && !taskStatus.equals(task.getTaskStatus())) {
                    return false;
                }

                // 按过期时间过滤
                Date expireTimeBefore = (Date) params.get("expireTimeBefore");
                if (expireTimeBefore != null && task.getExpireTime() != null && 
                    task.getExpireTime().after(expireTimeBefore)) {
                    return false;
                }

                Date expireTimeAfter = (Date) params.get("expireTimeAfter");
                if (expireTimeAfter != null && task.getExpireTime() != null && 
                    task.getExpireTime().before(expireTimeAfter)) {
                    return false;
                }

                return true;
            })
            .collect(java.util.stream.Collectors.toList());
    }

    // ==================== 新增：按表/按数据库查询方法实现 ====================
    
    @Override
    public List<GrowthGiftTask> getExpiringTasksFromTable(String tableName, Date startTime, Date endTime) {
        try {
            if (!StringUtils.hasText(tableName) || startTime == null || endTime == null) {
                log.warn("查询即将过期任务参数无效: tableName={}, startTime={}, endTime={}", 
                    tableName, startTime, endTime);
                return new ArrayList<>();
            }

            // 查询即将过期的未完成任务
            List<GrowthGiftTask> expiringTasks = growthGiftTaskMapper.selectTasksForReminderFromShard(
                tableName, startTime, endTime, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
            
            log.debug("从表{}查询即将过期任务: startTime={}, endTime={}, 数量={}", 
                tableName, startTime, endTime, expiringTasks.size());
            
            return expiringTasks != null ? expiringTasks : new ArrayList<>();
            
        } catch (Exception e) {
            log.error("从表{}查询即将过期任务异常: startTime={}, endTime={}", tableName, startTime, endTime, e);
            return new ArrayList<>();
        }
    }

    @Override
    public int processExpiredTasksForDatabase(int dbIndex) {
        try {
            if (!ShardingUtil.isValidDatabaseIndex(dbIndex)) {
                log.warn("数据库索引无效: dbIndex={}", dbIndex);
                return 0;
            }
            
            log.debug("开始处理数据库{}的过期任务: dbIndex={}", dbIndex, dbIndex);
            
            int processedCount = 0;
            Date currentTime = new Date();
            
            // 获取该数据库的所有成长礼任务表
            String[] tableNames = ShardingUtil.getGiftTaskTableNamesForDatabase(dbIndex);
            
            for (String tableName : tableNames) {
                try {
                    // 1. 查询已过期但状态仍为待领取的任务
                    List<GrowthGiftTask> expiredTasks = growthGiftTaskMapper.selectExpiredTasksFromShard(
                        tableName, currentTime, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
                    
                    if (CollectionUtils.isEmpty(expiredTasks)) {
                        log.debug("表{}没有过期的待领取任务", tableName);
                        continue;
                    }
                    
                    log.info("表{}发现{}个过期任务，开始处理", tableName, expiredTasks.size());
                    
                    // 2. 批量更新任务状态为已过期
                    for (GrowthGiftTask task : expiredTasks) {
                        try {
                            // 更新任务状态为已过期
                            task.setTaskStatus(GrowthGiftTask.TaskStatus.EXPIRED.getCode());
                            task.setUpdateTime(currentTime);
                            
                            int result = growthGiftTaskMapper.updateByPrimaryKeySelectiveInShard(tableName, task);
                            if (result > 0) {
                                processedCount++;
                                
                                // 取消该任务的所有待发送提醒
                                try {
                                    reminderService.cancelTaskReminders(task.getTaskId());
                                    log.debug("取消过期任务的提醒: taskId={}", task.getTaskId());
                                } catch (Exception e) {
                                    log.error("取消过期任务提醒失败: taskId={}", task.getTaskId(), e);
                                }
                                
                                log.debug("处理过期任务成功: taskId={}, userId={}, tableName={}", 
                                    task.getTaskId(), task.getUserId(), tableName);
                            } else {
                                log.warn("更新过期任务状态失败: taskId={}, tableName={}", 
                                    task.getTaskId(), tableName);
                            }
                            
                        } catch (Exception e) {
                            log.error("处理过期任务异常: taskId={}, tableName={}", task.getTaskId(), tableName, e);
                        }
                    }
                    
                } catch (Exception e) {
                    log.error("处理表{}过期任务失败: tableName={}", tableName, e);
                }
            }
            
            log.debug("完成处理数据库{}的过期任务: dbIndex={}, 处理数量={}", dbIndex, processedCount);
            return processedCount;
            
        } catch (Exception e) {
            log.error("处理数据库{}过期任务异常: dbIndex={}", dbIndex, e);
            return 0;
        }
    }

    // ==================== 已有方法保持不变 ====================
} 