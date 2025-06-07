package com.growth.growth.service.impl;

import com.growth.growth.mapper.GrowthGiftTaskMapper;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.LevelConfigService;
import com.growth.growth.service.MessageSendService;
import com.growth.growth.service.ReminderService;
import com.growth.growth.util.UuidUtil;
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

    @Value("${growth.gift-expire-days:30}")
    private int giftExpireDays;

    @Override
    @Transactional(rollbackFor = Exception.class)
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
            List<GrowthGiftTask> existingTasks = growthGiftTaskMapper.selectByUserIdAndToLevel(userId, toLevel);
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
            cal.add(Calendar.DAY_OF_MONTH, 30);
            task.setExpireTime(cal.getTime());

            // 5. 插入数据库
            int insertResult = growthGiftTaskMapper.insert(task);
            if (insertResult <= 0) {
                log.error("插入成长礼任务失败: userId={}, level={}", userId, toLevel);
                return false;
            }

            // 6. 创建提醒记录
            int reminderCount = reminderService.createAllRemindersForTask(task.getTaskId(), userId, toLevel, upgradeTime);
            log.info("为成长礼任务创建提醒记录: taskId={}, count={}", task.getTaskId(), reminderCount);

            // 7. 发送升级事件消息
            String upgradeEventId = messageSendService.sendUpgradeEvent(userId, fromLevel, toLevel, upgradeTime);
            if (upgradeEventId != null) {
                log.info("发送升级事件消息成功: messageId={}", upgradeEventId);
            }

            // 8. 发送成长礼任务创建事件
            String taskEventId = messageSendService.sendGiftTaskCreatedEvent(task);
            if (taskEventId != null) {
                log.info("发送成长礼任务创建事件成功: messageId={}", taskEventId);
            }

            // 9. 批量发送所有延迟提醒消息（立即+定时提醒）
            List<String> reminderMessageIds = messageSendService.sendAllTaskReminders(task);
            log.info("批量发送任务提醒消息成功: taskId={}, messageCount={}", task.getTaskId(), reminderMessageIds.size());
            
            // 10. 记录消息ID列表到数据库（更新task记录）
            if (!reminderMessageIds.isEmpty()) {
                String messageIdsJson = String.join(",", reminderMessageIds);
                // 将消息ID列表作为备注信息存储
                task.setRemark("messageIds:" + messageIdsJson);
                growthGiftTaskMapper.updateByPrimaryKeySelective(task);
                log.info("记录消息ID列表到数据库: taskId={}, messageIds={}", task.getTaskId(), messageIdsJson);
            }

            // 11. 异步发送通知消息（注释掉，由其他服务处理）
            // sendNotificationToUser(userId, toLevel, task);

            log.info("成功创建升级成长礼任务: taskId={}, userId={}, level={}", task.getTaskId(), userId, toLevel);
            return true;

        } catch (Exception e) {
            log.error("创建升级成长礼任务失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            throw e; // 抛出异常触发事务回滚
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

            // 6. 取消相关的未发送提醒
            boolean cancelResult = reminderService.cancelTaskReminders(taskId);
            log.info("取消任务提醒结果: taskId={}, result={}", taskId, cancelResult);

            // 7. 发送成长礼领取事件
            String receiveEventId = messageSendService.sendGiftReceiveEvent(
                taskId, userId, task.getGiftLevel(), task.getReceiveTime());
            if (receiveEventId != null) {
                log.info("发送成长礼领取事件成功: messageId={}", receiveEventId);
            }

            // 8. 发放奖励（注释掉，由其他服务处理）
            // issueGiftRewards(userId, task.getGiftLevel());

            log.info("用户成功领取成长礼: taskId={}, userId={}, level={}", taskId, userId, task.getGiftLevel());
            return true;

        } catch (Exception e) {
            log.error("用户领取成长礼失败: taskId={}, userId={}", taskId, userId, e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GrowthGiftTask createTask(GrowthGiftTask task) {
        try {
            // 设置默认值
            if (!StringUtils.hasText(task.getTaskId())) {
                task.setTaskId(UuidUtil.generateId());
            }
            if (task.getCreateTime() == null) {
                task.setCreateTime(new Date());
            }
            if (task.getTaskStatus() == null) {
                task.setTaskStatus(0); // 默认待领取
            }
            if (task.getExpireTime() == null && task.getUpgradeTime() != null) {
                // 默认30天后过期
                Calendar cal = Calendar.getInstance();
                cal.setTime(task.getUpgradeTime());
                cal.add(Calendar.DAY_OF_MONTH, 30);
                task.setExpireTime(cal.getTime());
            }

            // 插入数据库
            int result = growthGiftTaskMapper.insert(task);
            if (result > 0) {
                // 创建提醒记录
                reminderService.createAllRemindersForTask(
                    task.getTaskId(), 
                    task.getUserId(), 
                    task.getGiftLevel(), 
                    task.getUpgradeTime()
                );
                
                // 发送延迟提醒消息
                messageSendService.sendAllTaskReminders(task);
                
                log.info("成功创建成长礼任务: taskId={}", task.getTaskId());
                return task;
            } else {
                log.error("创建成长礼任务失败: userId={}", task.getUserId());
                return null;
            }
        } catch (Exception e) {
            log.error("创建成长礼任务异常: userId={}", task.getUserId(), e);
            throw e;
        }
    }

    @Override
    public List<GrowthGiftTask> getUserTasksByLevel(String userId, Integer level) {
        try {
            return growthGiftTaskMapper.selectByUserIdAndToLevel(userId, level);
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
            Map<String, Object> params = new HashMap<>();
            params.put("userId", userId);
            if (status != null) {
                params.put("taskStatus", status);
            }
            return growthGiftTaskMapper.selectByCondition(params);
        } catch (Exception e) {
            log.error("查询用户成长礼任务失败: userId={}, status={}", userId, status, e);
            return new ArrayList<>();
        }
    }

    @Override
    public GrowthGiftTaskService.TaskStatistics getUserTaskStatistics(String userId) {
        try {
            if (!StringUtils.hasText(userId)) {
                log.warn("获取用户任务统计参数无效: userId={}", userId);
                return new GrowthGiftTaskService.TaskStatistics();
            }

            GrowthGiftTaskService.TaskStatistics statistics = new GrowthGiftTaskService.TaskStatistics();
            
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

            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectByUserIdAndLevelRange(userId, levelFrom, levelTo);
            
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

            List<GrowthGiftTask> tasks = growthGiftTaskMapper.selectByUserId(userId);
            
            log.debug("查询用户所有任务: userId={}, 结果数量={}", userId, tasks.size());
            
            return tasks;
            
        } catch (Exception e) {
            log.error("查询用户所有任务失败: userId={}", userId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public String createGiftTask(String userId, Integer levelFrom, Integer levelTo, String giftContent) {
        try {
            log.info("开始创建成长礼任务: userId={}, {}级->{}级", userId, levelFrom, levelTo);

            // 1. 校验参数
            if (!StringUtils.hasText(userId) || levelTo == null) {
                log.error("创建成长礼任务参数不全: userId={}, levelTo={}", userId, levelTo);
                return null;
            }

            // 2. 创建任务对象
            GrowthGiftTask task = new GrowthGiftTask();
            task.setTaskId(UuidUtil.generateId());
            task.setUserId(userId);
            task.setFromLevel(levelFrom);
            task.setGiftLevel(levelTo);
            task.setUpgradeTime(new Date());
            task.setCreateTime(new Date());
            task.setTaskStatus(0); // 0-待领取
            
            // 设置过期时间（30天后）
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_MONTH, giftExpireDays);
            task.setExpireTime(cal.getTime());

            // 3. 插入数据库
            int insertResult = growthGiftTaskMapper.insert(task);
            if (insertResult <= 0) {
                log.error("插入成长礼任务失败: userId={}, level={}", userId, levelTo);
                return null;
            }

            // 4. 创建提醒记录
            int reminderCount = reminderService.createAllRemindersForTask(task.getTaskId(), userId, levelTo, task.getUpgradeTime());
            log.info("为成长礼任务创建提醒记录: taskId={}, count={}", task.getTaskId(), reminderCount);

            log.info("成功创建成长礼任务: taskId={}, userId={}, level={}", task.getTaskId(), userId, levelTo);
            return task.getTaskId();

        } catch (Exception e) {
            log.error("创建成长礼任务失败: userId={}, {}级->{}级", userId, levelFrom, levelTo, e);
            throw e; // 抛出异常触发事务回滚
        }
    }
} 