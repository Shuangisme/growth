package com.growth.growth.task;

import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.ReminderScheduleService;
import com.growth.growth.service.ReminderService;
import com.growth.growth.util.ShardingUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 提醒补偿定时任务（多线程优化版）
 * 负责扫描和补偿丢失的提醒消息，确保用户能及时收到成长礼领取提醒
 * 架构：128个库，1024张表，一个库一个线程并发扫描
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class ReminderCompensationTask {

    @Autowired
    private ReminderScheduleService reminderScheduleService;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;
    
    @Autowired
    private ReminderService reminderService;

    /**
     * 多线程线程池，128个线程对应128个库
     */
    private final ThreadPoolExecutor compensationExecutor = new ThreadPoolExecutor(
        ShardingUtil.DATABASE_COUNT, // 核心线程数：128
        ShardingUtil.DATABASE_COUNT, // 最大线程数：128
        60L, TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(1024),
        new ThreadFactory() {
            private final AtomicInteger threadNumber = new AtomicInteger(1);
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "reminder-compensation-" + threadNumber.getAndIncrement());
                t.setDaemon(true);
                return t;
            }
        },
        new ThreadPoolExecutor.CallerRunsPolicy()
    );

    /**
     * 每天凌晨0点（24点）扫描并处理过期的成长礼任务
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void processExpiredGiftTasks() {
        try {
            log.info("开始执行过期成长礼任务处理定时任务（多线程版）");
            
            long startTime = System.currentTimeMillis();
            int processedCount = processExpiredTasksMultiThread();
            long endTime = System.currentTimeMillis();
            
            log.info("过期成长礼任务处理定时任务完成，处理数量: {}, 耗时: {}ms", 
                processedCount, (endTime - startTime));
                
        } catch (Exception e) {
            log.error("过期成长礼任务处理定时任务执行失败", e);
        }
    }

    /**
     * 每天凌晨2点扫描并补偿丢失的提醒消息（多线程版）
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void compensateLostReminders() {
        try {
            log.info("开始执行提醒补偿定时任务（多线程版）");
            
            long startTime = System.currentTimeMillis();
            int compensatedCount = compensateLostRemindersMultiThread();
            long endTime = System.currentTimeMillis();
            
            log.info("提醒补偿定时任务完成，补偿数量: {}, 耗时: {}ms", 
                compensatedCount, (endTime - startTime));
                
        } catch (Exception e) {
            log.error("提醒补偿定时任务执行失败", e);
        }
    }

    /**
     * 每天上午10点和下午6点扫描即将过期的任务并发送紧急提醒（多线程版）
     */
    @Scheduled(cron = "0 0 10,18 * * ?")
    public void sendUrgentRemindersForExpiringTasks() {
        try {
            log.info("开始执行紧急提醒定时任务（多线程版）");
            
            long startTime = System.currentTimeMillis();
            int urgentReminderCount = sendUrgentRemindersMultiThread();
            long endTime = System.currentTimeMillis();
            
            log.info("紧急提醒定时任务完成，发送数量: {}, 耗时: {}ms", 
                urgentReminderCount, (endTime - startTime));
                
        } catch (Exception e) {
            log.error("紧急提醒定时任务执行失败", e);
        }
    }

    /**
     * 每小时扫描一次，检查是否有需要立即发送的提醒（多线程版）
     */
    @Scheduled(fixedRate = 60 * 60 * 1000) // 每小时执行一次
    public void checkPendingReminders() {
        try {
            log.debug("开始检查待发送的提醒（多线程版）");
            
            // 这里可以添加检查逻辑，比如：
            // 1. 检查数据库中是否有应该发送但还未发送的提醒
            // 2. 检查MQ消息是否堆积
            // 3. 检查系统健康状态等
            
            // 简单的健康检查：统计过期的提醒数量
            long overdueCount = countOverdueRemindersMultiThread();
            if (overdueCount > 100) {
                log.warn("发现大量过期提醒，建议检查系统状态: overdueCount={}", overdueCount);
            }
            
            log.debug("检查待发送的提醒完成，过期提醒数量: {}", overdueCount);
            
        } catch (Exception e) {
            log.error("检查待发送的提醒失败", e);
        }
    }

    /**
     * 多线程处理过期成长礼任务
     */
    private int processExpiredTasksMultiThread() {
        try {
            AtomicInteger totalProcessed = new AtomicInteger(0);
            List<Future<Integer>> futures = new ArrayList<>();
            
            // 为每个数据库创建一个处理任务
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                final int currentDbIndex = dbIndex;
                
                Future<Integer> future = compensationExecutor.submit(() -> {
                    try {
                        return processExpiredTasksForDatabase(currentDbIndex);
                    } catch (Exception e) {
                        log.error("处理数据库{}过期任务失败: dbIndex={}", currentDbIndex, e);
                        return 0;
                    }
                });
                
                futures.add(future);
            }
            
            // 等待所有任务完成并汇总结果
            for (Future<Integer> future : futures) {
                try {
                    int processedCount = future.get(30, TimeUnit.SECONDS); // 30秒超时
                    totalProcessed.addAndGet(processedCount);
                } catch (TimeoutException e) {
                    log.error("处理过期任务超时", e);
                    future.cancel(true);
                } catch (Exception e) {
                    log.error("获取处理结果失败", e);
                }
            }
            
            return totalProcessed.get();
            
        } catch (Exception e) {
            log.error("多线程处理过期任务失败", e);
            return 0;
        }
    }

    /**
     * 多线程补偿丢失的提醒消息
     */
    private int compensateLostRemindersMultiThread() {
        try {
            AtomicInteger totalCompensated = new AtomicInteger(0);
            List<Future<Integer>> futures = new ArrayList<>();
            
            // 为每个数据库创建一个补偿任务
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                final int currentDbIndex = dbIndex;
                
                Future<Integer> future = compensationExecutor.submit(() -> {
                    try {
                        return compensateRemindersForDatabase(currentDbIndex);
                    } catch (Exception e) {
                        log.error("补偿数据库{}提醒失败: dbIndex={}", currentDbIndex, e);
                        return 0;
                    }
                });
                
                futures.add(future);
            }
            
            // 等待所有任务完成并汇总结果
            for (Future<Integer> future : futures) {
                try {
                    int compensatedCount = future.get(60, TimeUnit.SECONDS); // 60秒超时
                    totalCompensated.addAndGet(compensatedCount);
                } catch (TimeoutException e) {
                    log.error("补偿提醒超时", e);
                    future.cancel(true);
                } catch (Exception e) {
                    log.error("获取补偿结果失败", e);
                }
            }
            
            return totalCompensated.get();
            
        } catch (Exception e) {
            log.error("多线程补偿提醒失败", e);
            return 0;
        }
    }

    /**
     * 多线程发送紧急提醒
     */
    private int sendUrgentRemindersMultiThread() {
        try {
            AtomicInteger totalSent = new AtomicInteger(0);
            List<Future<Integer>> futures = new ArrayList<>();
            
            // 为每个数据库创建一个紧急提醒任务
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                final int currentDbIndex = dbIndex;
                
                Future<Integer> future = compensationExecutor.submit(() -> {
                    try {
                        return sendUrgentRemindersForDatabase(currentDbIndex);
                    } catch (Exception e) {
                        log.error("发送数据库{}紧急提醒失败: dbIndex={}", currentDbIndex, e);
                        return 0;
                    }
                });
                
                futures.add(future);
            }
            
            // 等待所有任务完成并汇总结果
            for (Future<Integer> future : futures) {
                try {
                    int sentCount = future.get(45, TimeUnit.SECONDS); // 45秒超时
                    totalSent.addAndGet(sentCount);
                } catch (TimeoutException e) {
                    log.error("发送紧急提醒超时", e);
                    future.cancel(true);
                } catch (Exception e) {
                    log.error("获取发送结果失败", e);
                }
            }
            
            return totalSent.get();
            
        } catch (Exception e) {
            log.error("多线程发送紧急提醒失败", e);
            return 0;
        }
    }

    /**
     * 多线程统计过期提醒数量
     */
    private long countOverdueRemindersMultiThread() {
        try {
            AtomicInteger totalOverdue = new AtomicInteger(0);
            List<Future<Integer>> futures = new ArrayList<>();
            
            // 为每个数据库创建一个统计任务
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                final int currentDbIndex = dbIndex;
                
                Future<Integer> future = compensationExecutor.submit(() -> {
                    try {
                        return countOverdueRemindersForDatabase(currentDbIndex);
                    } catch (Exception e) {
                        log.error("统计数据库{}过期提醒失败: dbIndex={}", currentDbIndex, e);
                        return 0;
                    }
                });
                
                futures.add(future);
            }
            
            // 等待所有任务完成并汇总结果
            for (Future<Integer> future : futures) {
                try {
                    int overdueCount = future.get(15, TimeUnit.SECONDS); // 15秒超时
                    totalOverdue.addAndGet(overdueCount);
                } catch (TimeoutException e) {
                    log.error("统计过期提醒超时", e);
                    future.cancel(true);
                } catch (Exception e) {
                    log.error("获取统计结果失败", e);
                }
            }
            
            return totalOverdue.get();
            
        } catch (Exception e) {
            log.error("多线程统计过期提醒失败", e);
            return 0;
        }
    }

    /**
     * 处理单个数据库的过期任务
     */
    private int processExpiredTasksForDatabase(int dbIndex) {
        try {
            log.debug("开始处理数据库{}的过期任务: dbIndex={}", dbIndex, dbIndex);
            
            // 调用GrowthGiftTaskService的分库处理方法
            int processedCount = growthGiftTaskService.processExpiredTasksForDatabase(dbIndex);
            
            log.debug("完成处理数据库{}的过期任务: dbIndex={}, 处理数量={}", dbIndex, processedCount);
            return processedCount;
            
        } catch (Exception e) {
            log.error("处理数据库{}过期任务异常: dbIndex={}", dbIndex, e);
            return 0;
        }
    }

    /**
     * 补偿单个数据库的提醒消息
     */
    private int compensateRemindersForDatabase(int dbIndex) {
        try {
            log.debug("开始补偿数据库{}的提醒消息: dbIndex={}", dbIndex, dbIndex);
            
            // 调用ReminderScheduleService的分库补偿方法
            int compensatedCount = reminderScheduleService.compensateLostRemindersForDatabase(dbIndex);
            
            log.debug("完成补偿数据库{}的提醒消息: dbIndex={}, 补偿数量={}", dbIndex, compensatedCount);
            return compensatedCount;
            
        } catch (Exception e) {
            log.error("补偿数据库{}提醒消息异常: dbIndex={}", dbIndex, e);
            return 0;
        }
    }

    /**
     * 发送单个数据库的紧急提醒
     */
    private int sendUrgentRemindersForDatabase(int dbIndex) {
        try {
            log.debug("开始发送数据库{}的紧急提醒: dbIndex={}", dbIndex, dbIndex);
            
            // 调用ReminderScheduleService的分库紧急提醒方法
            int sentCount = reminderScheduleService.sendUrgentRemindersForDatabase(dbIndex);
            
            log.debug("完成发送数据库{}的紧急提醒: dbIndex={}, 发送数量={}", dbIndex, sentCount);
            return sentCount;
            
        } catch (Exception e) {
            log.error("发送数据库{}紧急提醒异常: dbIndex={}", dbIndex, e);
            return 0;
        }
    }

    /**
     * 统计单个数据库的过期提醒数量
     */
    private int countOverdueRemindersForDatabase(int dbIndex) {
        try {
            log.debug("开始统计数据库{}的过期提醒: dbIndex={}", dbIndex, dbIndex);
            
            // 调用ReminderScheduleService的分库统计方法
            int overdueCount = reminderScheduleService.countOverdueRemindersForDatabase(dbIndex);
            
            log.debug("完成统计数据库{}的过期提醒: dbIndex={}, 过期数量={}", dbIndex, overdueCount);
            return overdueCount;
            
        } catch (Exception e) {
            log.error("统计数据库{}过期提醒异常: dbIndex={}", dbIndex, e);
            return 0;
        }
    }

    /**
     * 获取线程池状态信息（用于监控）
     */
    public String getThreadPoolStatus() {
        return String.format(
            "ThreadPool[active=%d, core=%d, max=%d, queue=%d, completed=%d]",
            compensationExecutor.getActiveCount(),
            compensationExecutor.getCorePoolSize(),
            compensationExecutor.getMaximumPoolSize(),
            compensationExecutor.getQueue().size(),
            compensationExecutor.getCompletedTaskCount()
        );
    }

} 