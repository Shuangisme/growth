package com.growth.growth.task;

import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.ReminderScheduleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 提醒补偿定时任务
 * 负责扫描和补偿丢失的提醒消息，确保用户能及时收到成长礼领取提醒
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class ReminderCompensationTask {

    @Autowired
    private ReminderScheduleService reminderScheduleService;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    /**
     * 每天凌晨0点（24点）扫描并处理过期的成长礼任务
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void processExpiredGiftTasks() {
        try {
            log.info("开始执行过期成长礼任务处理定时任务");
            
            long startTime = System.currentTimeMillis();
            int processedCount = growthGiftTaskService.processExpiredTasks();
            long endTime = System.currentTimeMillis();
            
            log.info("过期成长礼任务处理定时任务完成，处理数量: {}, 耗时: {}ms", 
                processedCount, (endTime - startTime));
                
        } catch (Exception e) {
            log.error("过期成长礼任务处理定时任务执行失败", e);
        }
    }

    /**
     * 每天凌晨2点扫描并补偿丢失的提醒消息
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void compensateLostReminders() {
        try {
            log.info("开始执行提醒补偿定时任务");
            
            long startTime = System.currentTimeMillis();
            int compensatedCount = reminderScheduleService.compensateLostReminders();
            long endTime = System.currentTimeMillis();
            
            log.info("提醒补偿定时任务完成，补偿数量: {}, 耗时: {}ms", 
                compensatedCount, (endTime - startTime));
                
        } catch (Exception e) {
            log.error("提醒补偿定时任务执行失败", e);
        }
    }

    /**
     * 每天上午10点和下午6点扫描即将过期的任务并发送紧急提醒
     */
    @Scheduled(cron = "0 0 10,18 * * ?")
    public void sendUrgentRemindersForExpiringTasks() {
        try {
            log.info("开始执行紧急提醒定时任务");
            
            long startTime = System.currentTimeMillis();
            int urgentReminderCount = reminderScheduleService.sendUrgentRemindersForExpiringTasks();
            long endTime = System.currentTimeMillis();
            
            log.info("紧急提醒定时任务完成，发送数量: {}, 耗时: {}ms", 
                urgentReminderCount, (endTime - startTime));
                
        } catch (Exception e) {
            log.error("紧急提醒定时任务执行失败", e);
        }
    }

    /**
     * 每小时扫描一次，检查是否有需要立即发送的提醒
     */
    @Scheduled(fixedRate = 60 * 60 * 1000) // 每小时执行一次
    public void checkPendingReminders() {
        try {
            log.debug("开始检查待发送的提醒");
            
            // 这里可以添加检查逻辑，比如：
            // 1. 检查数据库中是否有应该发送但还未发送的提醒
            // 2. 检查MQ消息是否堆积
            // 3. 检查系统健康状态等
            
            // 简单的健康检查：统计过期的提醒数量
            long overdueCount = countOverdueReminders();
            if (overdueCount > 100) {
                log.warn("发现大量过期提醒，建议检查系统状态: overdueCount={}", overdueCount);
            }
            
            log.debug("检查待发送的提醒完成，过期提醒数量: {}", overdueCount);
            
        } catch (Exception e) {
            log.error("检查待发送的提醒失败", e);
        }
    }

    /**
     * 统计过期的提醒数量（用于健康检查）
     */
    private long countOverdueReminders() {
        try {
            // 这里可以调用ReminderService来统计过期提醒数量
            // 暂时返回0，实际实现时可以查询数据库
            return 0;
        } catch (Exception e) {
            log.error("统计过期提醒数量失败", e);
            return 0;
        }
    }
} 