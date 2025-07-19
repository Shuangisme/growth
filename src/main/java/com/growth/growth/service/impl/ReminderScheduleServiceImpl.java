package com.growth.growth.service.impl;

import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.MessageSendService;
import com.growth.growth.service.NotificationService;
import com.growth.growth.service.ReminderScheduleService;
import com.growth.growth.service.ReminderService;
import com.growth.growth.util.UuidUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import com.growth.growth.model.po.ReminderRecord;

/**
 * 提醒调度服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class ReminderScheduleServiceImpl implements ReminderScheduleService {

    @Autowired
    private MessageSendService messageSendService;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ReminderService reminderService;

    @Override
    public boolean sendNextStageReminder(String taskId, String userId, Integer currentStage, Integer giftLevel) {
        try {
            log.info("发送下一阶段延迟提醒: taskId={}, userId={}, currentStage={}, giftLevel={}", 
                taskId, userId, currentStage, giftLevel);

            // 1. 检查是否需要继续调度
            if (!shouldContinueSchedule(taskId, currentStage)) {
                log.info("任务不需要继续调度: taskId={}, currentStage={}", taskId, currentStage);
                return true;
            }

            // 2. 获取下一阶段
            Integer nextStage = getNextStage(currentStage);
            if (nextStage == null) {
                log.info("已是最后阶段，无需继续: taskId={}, currentStage={}", taskId, currentStage);
                return true;
            }

            // 3. 计算下一阶段延迟时间
            long delayMinutes = calculateNextStageDelayMinutes(currentStage);
            if (delayMinutes <= 0) {
                log.info("下一阶段延迟时间无效: taskId={}, currentStage={}, delayMinutes={}", 
                    taskId, currentStage, delayMinutes);
                return true;
            }

            // 4. 获取任务信息计算提醒时间
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，无法创建延迟提醒: taskId={}", taskId);
                return false;
            }

            // 5. 创建数据库中的提醒记录
            Date reminderTime = new Date(System.currentTimeMillis() + delayMinutes * 60 * 1000);
            boolean reminderCreated = reminderService.createNextChainedReminder(
                taskId, userId, nextStage, giftLevel, task.getExpireTime());

            if (!reminderCreated) {
                log.error("创建延迟提醒记录失败: taskId={}, nextStage={}", taskId, nextStage);
                return false;
            }

            // 6. 发送下一阶段的延迟消息到MQ
            boolean mqMessageSent = messageSendService.sendChainedReminderMessage(
                UuidUtil.generateId(), userId, nextStage, giftLevel, delayMinutes);

            if (mqMessageSent) {
                log.info("发送下一阶段延迟提醒成功: taskId={}, currentStage={}->{}, delayMinutes={}, reminderTime={}", 
                    taskId, currentStage, nextStage, delayMinutes, reminderTime);
            } else {
                log.error("发送下一阶段延迟消息失败: taskId={}, currentStage={}->{}", 
                    taskId, currentStage, nextStage);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("发送下一阶段延迟提醒异常: taskId={}, currentStage={}", taskId, currentStage, e);
            return false;
        }
    }

    @Override
    public boolean startReminderSchedule(String taskId, String userId, Integer giftLevel, Date expireTime) {
        try {
            log.info("启动提醒调度流程: taskId={}, userId={}, giftLevel={}", taskId, userId, giftLevel);

            // 1. 发送立即通知（阶段0）
            boolean immediateNotificationSent = notificationService.sendUpgradeNotification(
                userId, null, giftLevel, new Date());

            if (immediateNotificationSent) {
                log.info("发送立即升级通知成功: taskId={}, userId={}", taskId, userId);
            } else {
                log.warn("发送立即升级通知失败: taskId={}, userId={}", taskId, userId);
            }

            // 2. 启动第一次延迟提醒（阶段0->阶段1，7天后）
            boolean firstDelayedReminderSent = sendNextStageReminder(taskId, userId, 0, giftLevel);

            if (firstDelayedReminderSent) {
                log.info("发送第一次延迟提醒消息成功（7天后触发）: taskId={}, userId={}", taskId, userId);
            } else {
                log.warn("发送第一次延迟提醒消息失败: taskId={}, userId={}", taskId, userId);
            }

            log.info("启动提醒调度流程完成: taskId={}, immediateNotification={}, firstDelayedReminder={}", 
                taskId, immediateNotificationSent, firstDelayedReminderSent);

            return immediateNotificationSent && firstDelayedReminderSent;

        } catch (Exception e) {
            log.error("启动提醒调度流程失败: taskId={}, userId={}", taskId, userId, e);
            return false;
        }
    }

    @Override
    public boolean stopReminderSchedule(String taskId) {
        try {
            log.info("停止提醒调度流程: taskId={}", taskId);

            // 1. 取消任务的所有提醒记录
            boolean remindersStopped = reminderService.cancelTaskReminders(taskId);

            // 2. 这里可以添加取消MQ延迟消息的逻辑（如果MQ支持）
            // 目前RocketMQ不支持取消已发送的延迟消息，只能在消费时检查任务状态

            log.info("停止提醒调度流程完成: taskId={}, remindersStopped={}", taskId, remindersStopped);

            return remindersStopped;

        } catch (Exception e) {
            log.error("停止提醒调度流程失败: taskId={}", taskId, e);
            return false;
        }
    }

    @Override
    public long calculateNextStageDelayMinutes(Integer currentStage) {
        switch (currentStage) {
            case 0: // T+0 -> T+7天
                return 7 * 24 * 60;
            case 1: // T+7 -> T+23天
                return 16 * 24 * 60;
            case 2: // T+23 -> T+27天
                return 4 * 24 * 60;
            case 3: // T+27 -> T+29天
                return 2 * 24 * 60;
            case 4: // T+29，最后一次
                return -1;
            default:
                return -1;
        }
    }

    @Override
    public boolean shouldContinueSchedule(String taskId, Integer currentStage) {
        try {
            // 1. 检查任务是否存在
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，停止调度: taskId={}", taskId);
                return false;
            }

            // 2. 检查任务状态
            if (task.getTaskStatus() != 0) { // 0-待领取
                log.info("任务已完成或过期，停止调度: taskId={}, status={}", taskId, task.getTaskStatus());
                return false;
            }

            // 3. 检查是否已过期
            if (task.getExpireTime().before(new Date())) {
                log.info("任务已过期，停止调度: taskId={}, expireTime={}", taskId, task.getExpireTime());
                return false;
            }

            // 4. 检查阶段合理性
            if (currentStage >= 4) {
                log.info("已是最后阶段，停止调度: taskId={}, currentStage={}", taskId, currentStage);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("检查调度状态失败: taskId={}, currentStage={}", taskId, currentStage, e);
            return false;
        }
    }

    @Override
    public Integer getNextStage(Integer currentStage) {
        if (currentStage == null || currentStage < 0 || currentStage >= 4) {
            return null;
        }
        return currentStage + 1;
    }

    @Override
    public int compensateLostReminders() {
        try {
            log.info("开始扫描并补偿丢失的提醒消息");

            int compensatedCount = 0;
            Date currentTime = new Date();

            // 1. 查询所有应该发送但还未发送的提醒记录（过了提醒时间但状态仍是PENDING）
            List<ReminderRecord> overdueReminders = reminderService.getRemindersByTimeRange(
                new Date(currentTime.getTime() - 24 * 60 * 60 * 1000), // 24小时前
                currentTime);

            if (overdueReminders == null || overdueReminders.isEmpty()) {
                log.info("没有需要补偿的提醒记录");
                return 0;
            }

            // 2. 过滤出真正需要补偿的提醒（PENDING状态且过了提醒时间）
            for (ReminderRecord reminder : overdueReminders) {
                try {
                    // 检查提醒状态
                    if (reminder.getReminderStatus() != ReminderRecord.ReminderStatus.PENDING.getCode()) {
                        continue; // 跳过非待发送状态的提醒
                    }

                    // 检查是否过了提醒时间
                    if (reminder.getRemindTime() == null || reminder.getRemindTime().after(currentTime)) {
                        continue; // 跳过还未到时间的提醒
                    }

                    // 检查对应的任务状态
                    if (!shouldContinueSchedule(reminder.getTaskId(), null)) {
                        // 任务已完成或过期，取消这个提醒
                        reminderService.cancelTaskReminders(reminder.getTaskId());
                        log.info("任务已完成或过期，取消提醒: taskId={}, reminderId={}", 
                            reminder.getTaskId(), reminder.getId());
                        continue;
                    }

                    // 补偿发送提醒
                    boolean sent = notificationService.sendGiftReminderNotification(
                        reminder.getUserId(), 
                        extractGiftLevelFromReminder(reminder), 
                        reminder.getReminderType(), 
                        extractExpireTimeFromTask(reminder.getTaskId()));

                    if (sent) {
                        reminderService.markReminderAsSent(reminder.getId(), currentTime);
                        compensatedCount++;
                        log.info("补偿发送提醒成功: reminderId={}, taskId={}", 
                            reminder.getId(), reminder.getTaskId());
                    } else {
                        reminderService.markReminderAsFailed(reminder.getId());
                        log.warn("补偿发送提醒失败: reminderId={}, taskId={}", 
                            reminder.getId(), reminder.getTaskId());
                    }

                } catch (Exception e) {
                    log.error("补偿单个提醒失败: reminderId={}", reminder.getId(), e);
                }
            }

            log.info("扫描并补偿丢失的提醒消息完成，补偿数量: {}", compensatedCount);
            return compensatedCount;

        } catch (Exception e) {
            log.error("扫描并补偿丢失的提醒消息失败", e);
            return 0;
        }
    }

    /**
     * 从提醒记录中提取成长礼等级（简单实现，实际可以从任务中获取）
     */
    private Integer extractGiftLevelFromReminder(ReminderRecord reminder) {
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(reminder.getTaskId());
            return task != null ? task.getGiftLevel() : 1;
        } catch (Exception e) {
            log.warn("提取成长礼等级失败: taskId={}", reminder.getTaskId(), e);
            return 1; // 默认等级
        }
    }

    /**
     * 从任务中提取过期时间
     */
    private Date extractExpireTimeFromTask(String taskId) {
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            return task != null ? task.getExpireTime() : new Date();
        } catch (Exception e) {
            log.warn("提取任务过期时间失败: taskId={}", taskId, e);
            return new Date(); // 默认当前时间
        }
    }

    @Override
    public int sendUrgentRemindersForExpiringTasks() {
        try {
            log.info("开始扫描即将过期的任务并发送紧急提醒");

            int urgentReminderCount = 0;
            Date currentTime = new Date();
            Date twoDaysLater = new Date(currentTime.getTime() + 2 * 24 * 60 * 60 * 1000L);

            // 1. 查询2天内即将过期的未完成任务
            List<GrowthGiftTask> expiringTasks = growthGiftTaskService.getTasksForReminder(currentTime, twoDaysLater);

            // 2. 为每个即将过期的任务发送紧急提醒
            for (GrowthGiftTask task : expiringTasks) {
                try {
                    boolean sent = notificationService.sendGiftExpirationWarning(
                        task.getUserId(), task.getGiftLevel(), task.getExpireTime());
                    
                    if (sent) {
                        urgentReminderCount++;
                        log.info("发送紧急提醒成功: taskId={}, userId={}", task.getTaskId(), task.getUserId());
                    }
                } catch (Exception e) {
                    log.error("发送紧急提醒失败: taskId={}", task.getTaskId(), e);
                }
            }

            log.info("扫描即将过期的任务并发送紧急提醒完成，发送数量: {}", urgentReminderCount);
            return urgentReminderCount;

        } catch (Exception e) {
            log.error("扫描即将过期的任务并发送紧急提醒失败", e);
            return 0;
        }
    }
} 