package com.growth.growth.service.impl;

import com.growth.growth.mapper.GrowthGiftTaskMapper;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.model.dto.ChainedReminderResult;
import com.growth.growth.model.dto.TaskStatistics;
import com.growth.growth.service.*;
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
import com.growth.growth.util.ShardingUtil;
import org.springframework.data.redis.core.RedisTemplate;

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

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Value("${growth.gift-expire-days:30}")
    private int giftExpireDays;

    /**
     * 分布式锁的key前缀
     */
    private static final String GIFT_TASK_LOCK_PREFIX = "gift_task:";
    
    /**
     * 分布式锁过期时间（秒）
     */
    private static final int LOCK_EXPIRE_SECONDS = 30;

    @Override
    public boolean createGiftTaskForUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime) {
        String lockKey = GIFT_TASK_LOCK_PREFIX + userId + ":" + toLevel;
        String lockValue = UuidUtil.generateId();
        
        try {
            log.info("开始为用户创建升级成长礼任务: userId={}, {}级->{}级", userId, fromLevel, toLevel);

            // 1. 校验参数
            if (!StringUtils.hasText(userId) || toLevel == null || upgradeTime == null) {
                log.error("创建成长礼任务参数不全: userId={}, toLevel={}, upgradeTime={}", userId, toLevel, upgradeTime);
                return false;
            }

            // 2. 获取分布式锁
            boolean lockAcquired = tryLock(lockKey, lockValue, LOCK_EXPIRE_SECONDS);
            if (!lockAcquired) {
                log.warn("获取分布式锁失败，可能有并发处理: userId={}, level={}", userId, toLevel);
                return false;
            }

            try {
                // 3. 检查等级配置是否存在
                LevelConfig levelConfig = levelConfigService.getConfigByLevel(toLevel);
                if (levelConfig == null) {
                    log.warn("等级配置不存在，无法创建成长礼任务: level={}", toLevel);
                    return false;
                }

                // 4. 检查是否已存在该等级的成长礼任务
                String tableName = ShardingUtil.getGiftTaskTableName(userId);
                List<GrowthGiftTask> existingTasks = growthGiftTaskMapper.selectByUserIdAndToLevelFromShard(tableName, userId, toLevel);
                if (!existingTasks.isEmpty()) {
                    log.warn("用户已存在该等级的成长礼任务: userId={}, level={}", userId, toLevel);
                    return false;
                }
                //调用营销系统RPC 接口创建对应的优惠券等

                // 5. 创建成长礼任务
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

                // 6. 插入数据库
                int insertResult = growthGiftTaskMapper.insertIntoShard(tableName, task);
                if (insertResult <= 0) {
                    log.error("插入成长礼任务失败: userId={}, level={}", userId, toLevel);
                    return false;
                }

                // 7. 发送成长礼任务创建事件
                String taskEventId = messageSendService.sendGiftTaskCreatedEvent(task);
                if (taskEventId != null) {
                    log.info("发送成长礼任务创建事件成功: messageId={}", taskEventId);
                }

                log.info("成功创建成长礼任务: taskId={}, userId={}, level={}", task.getTaskId(), userId, toLevel);
                return true;
                
            } finally {
                // 释放分布式锁
                releaseLock(lockKey, lockValue);
            }

        } catch (Exception e) {
            log.error("创建升级成长礼任务失败: userId={}, {}级->{}级", userId, fromLevel, toLevel, e);
            throw e;
        }
    }

    /**
     * 尝试获取分布式锁
     */
    private boolean tryLock(String key, String value, int expireSeconds) {
        try {
            Boolean success = redisTemplate.opsForValue().setIfAbsent(key, value, 
                java.time.Duration.ofSeconds(expireSeconds));
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            log.error("获取分布式锁异常: key={}", key, e);
            return false;
        }
    }

    /**
     * 释放分布式锁
     */
    private void releaseLock(String key, String value) {
        try {
            String script = "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                           "return redis.call('del', KEYS[1]) " +
                           "else return 0 end";
            redisTemplate.execute(new org.springframework.data.redis.core.script.DefaultRedisScript<>(script, Long.class),
                java.util.Collections.singletonList(key), value);
        } catch (Exception e) {
            log.error("释放分布式锁异常: key={}", key, e);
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
    public GrowthGiftTask getTaskById(String userId, String taskId) {
        try {
            String tableName = ShardingUtil.getGiftTaskTableName(userId);
            return growthGiftTaskMapper.selectByPrimaryKeyFromShard(tableName,taskId);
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
    public int processExpiredTasksForDatabase(int dbIndex) {
        try {
            log.info("开始处理数据库{}的过期任务", dbIndex);
            
            int totalProcessed = 0;
            Date currentTime = new Date();
            
            // 遍历该数据库下的8个表
            for (int tableIndex = 0; tableIndex < 8; tableIndex++) {
                try {
                    String tableName = String.format("growth_gift_task_%03d_%d", dbIndex, tableIndex);
                    
                    // 查询该表中过期的任务
                    List<GrowthGiftTask> expiredTasks = growthGiftTaskMapper.selectExpiredTasksFromShard(
                        tableName, currentTime, GrowthGiftTask.TaskStatus.UNCLAIMED.getCode());
                    
                    if (expiredTasks.isEmpty()) {
                        continue;
                    }
                    
                    log.info("表{}发现{}个过期任务，开始处理", tableName, expiredTasks.size());
                    
                    // 处理每个过期任务
                    for (GrowthGiftTask task : expiredTasks) {
                        try {
                            // 更新任务状态为过期
                            task.setTaskStatus(GrowthGiftTask.TaskStatus.EXPIRED.getCode());
                            task.setUpdateTime(currentTime);
                            
                            int updateResult = growthGiftTaskMapper.updateByPrimaryKeySelectiveInShard(tableName, task);
                            
                            if (updateResult > 0) {
                                // 取消相关的提醒
                                reminderService.cancelTaskReminders(task.getTaskId(), task.getUserId());
                                totalProcessed++;
                                
                                log.info("任务过期处理成功: taskId={}, userId={}", task.getTaskId(), task.getUserId());
                            } else {
                                log.warn("更新任务状态失败: taskId={}", task.getTaskId());
                            }
                            
                        } catch (Exception e) {
                            log.error("处理过期任务异常: taskId={}", task.getTaskId(), e);
                        }
                    }
                    
                } catch (Exception e) {
                    log.error("处理表{}过期任务异常", "tableName", e);
                }
            }
            
            log.info("数据库{}过期任务处理完成，处理数量: {}", dbIndex, totalProcessed);
            return totalProcessed;
            
        } catch (Exception e) {
            log.error("处理数据库{}过期任务异常", dbIndex, e);
            return 0;
        }
    }

} 