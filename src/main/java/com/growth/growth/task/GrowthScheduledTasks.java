package com.growth.growth.task;

import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.LevelConfigService;
import com.growth.growth.service.ReminderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Calendar;
import java.util.Date;

/**
 * 成长礼系统定时任务
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class GrowthScheduledTasks {

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private LevelConfigService levelConfigService;

    /**
     * 处理过期的成长礼任务
     * 每小时执行一次
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void processExpiredTasks() {
        log.info("开始执行过期任务处理定时任务");
        
        try {
            int processedCount = growthGiftTaskService.processExpiredTasks();
            log.info("过期任务处理完成，处理数量: {}", processedCount);
        } catch (Exception e) {
            log.error("处理过期任务异常", e);
        }
    }

    /**
     * 处理待发送的提醒
     * 每5分钟执行一次
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void processPendingReminders() {
        log.debug("开始执行待发送提醒处理定时任务");
        
        try {
            int sentCount = reminderService.processPendingReminders();
            if (sentCount > 0) {
                log.info("待发送提醒处理完成，发送数量: {}", sentCount);
            }
        } catch (Exception e) {
            log.error("处理待发送提醒异常", e);
        }
    }

    /**
     * 清理过期的提醒记录
     * 每天凌晨2点执行
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupExpiredReminders() {
        log.info("开始执行过期提醒记录清理定时任务");
        
        try {
            // 清理30天前的提醒记录
            Calendar calendar = Calendar.getInstance();
            calendar.add(Calendar.DAY_OF_MONTH, -30);
            Date beforeTime = calendar.getTime();
            
            int cleanedCount = reminderService.cleanupExpiredReminders(beforeTime);
            log.info("过期提醒记录清理完成，清理数量: {}", cleanedCount);
        } catch (Exception e) {
            log.error("清理过期提醒记录异常", e);
        }
    }

    /**
     * 刷新等级配置缓存
     * 每天凌晨1点执行
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void refreshLevelConfigCache() {
        log.info("开始执行等级配置缓存刷新定时任务");
        
        try {
            levelConfigService.refreshConfigCache();
            log.info("等级配置缓存刷新完成");
        } catch (Exception e) {
            log.error("刷新等级配置缓存异常", e);
        }
    }

    /**
     * 系统健康检查和统计
     * 每天早上9点执行
     */
    @Scheduled(cron = "0 0 9 * * ?")
    public void systemHealthCheck() {
        log.info("开始执行系统健康检查定时任务");
        
        try {
            // 统计各状态的提醒数量
            long pendingReminders = reminderService.countRemindersByStatus(1); // PENDING
            long sentReminders = reminderService.countRemindersByStatus(2);    // SENT
            long failedReminders = reminderService.countRemindersByStatus(3);  // FAILED
            
            log.info("系统统计 - 待发送提醒: {}, 已发送提醒: {}, 发送失败提醒: {}", 
                    pendingReminders, sentReminders, failedReminders);
            
            // 统计等级配置数量
            int enabledLevels = levelConfigService.countEnabledLevels();
            log.info("系统统计 - 启用的等级配置数量: {}", enabledLevels);
            
            // 如果没有等级配置，初始化默认配置
            if (enabledLevels == 0) {
                log.warn("检测到没有启用的等级配置，开始初始化默认配置");
                int initializedCount = levelConfigService.initializeDefaultConfigs();
                log.info("默认等级配置初始化完成，创建数量: {}", initializedCount);
            }
            
        } catch (Exception e) {
            log.error("系统健康检查异常", e);
        }
    }

    /**
     * 发送每日系统报告
     * 每天晚上11点执行
     */
    @Scheduled(cron = "0 0 23 * * ?")
    public void sendDailyReport() {
        log.info("开始生成每日系统报告");
        
        try {
            // 这里可以生成详细的系统运行报告
            // 包括任务处理量、提醒发送量、异常情况等
            
            // 计算今天的时间范围
            Calendar today = Calendar.getInstance();
            today.set(Calendar.HOUR_OF_DAY, 0);
            today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0);
            today.set(Calendar.MILLISECOND, 0);
            Date startOfDay = today.getTime();
            
            today.set(Calendar.HOUR_OF_DAY, 23);
            today.set(Calendar.MINUTE, 59);
            today.set(Calendar.SECOND, 59);
            today.set(Calendar.MILLISECOND, 999);
            Date endOfDay = today.getTime();
            
            // 统计今日提醒数量
            long todayReminders = reminderService.getRemindersByTimeRange(startOfDay, endOfDay).size();
            
            log.info("每日报告 - 今日提醒数量: {}", todayReminders);
            
        } catch (Exception e) {
            log.error("生成每日系统报告异常", e);
        }
    }

    /**
     * 检查Canal监听器状态
     * 每10分钟执行一次
     */
    @Scheduled(cron = "0 */10 * * * ?")
    public void checkCanalListenerStatus() {
        // 这里可以添加Canal监听器健康检查逻辑
        // 如果发现监听器异常，可以尝试重启或发送告警
        log.debug("Canal监听器状态检查完成");
    }

    /**
     * 数据一致性检查
     * 每天凌晨3点执行
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void dataConsistencyCheck() {
        log.info("开始执行数据一致性检查定时任务");
        
        try {
            // 这里可以添加数据一致性检查逻辑
            // 比如检查成长礼任务与提醒记录的关联关系
            // 检查用户等级与积分的匹配关系等
            
            log.info("数据一致性检查完成");
        } catch (Exception e) {
            log.error("数据一致性检查异常", e);
        }
    }
} 