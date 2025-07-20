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

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import com.growth.growth.model.po.ReminderRecord;
import com.growth.growth.mapper.GrowthGiftTaskMapper;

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

    @Autowired
    private GrowthGiftTaskMapper growthGiftTaskMapper;

    @Override
    public boolean sendNextStageReminder(String taskId, String userId, Integer currentStage, Integer giftLevel) {
        try {
            log.info("发送下一阶段延迟提醒: taskId={}, userId={}, currentStage={}, giftLevel={}", 
                taskId, userId, currentStage, giftLevel);

            // 1. 检查是否需要继续调度
            if (!shouldContinueSchedule(taskId, userId, currentStage)) {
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
            GrowthGiftTask task = growthGiftTaskService.getTaskById(userId, taskId);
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

            // 由于无法从taskId直接获取userId，这里需要遍历分片查找
            String userId = null;
            for (int shardIndex = 0; shardIndex < 16; shardIndex++) {
                String tableName = "growth_gift_task_" + shardIndex;
                GrowthGiftTask task = growthGiftTaskMapper.selectByPrimaryKeyFromShard(tableName, taskId);
                if (task != null) {
                    userId = task.getUserId();
                    break;
                }
            }
            
            if (userId == null) {
                log.warn("未找到任务对应的用户ID: taskId={}", taskId);
                return false;
            }

            // 1. 取消任务的所有提醒记录
            boolean remindersStopped = reminderService.cancelTaskReminders(taskId, userId);

            // 2. 这里可以添加取消MQ延迟消息的逻辑（如果MQ支持）
            // 目前RocketMQ不支持取消已发送的延迟消息，只能在消费时检查任务状态

            log.info("停止提醒调度流程完成: taskId={}, userId={}, remindersStopped={}", taskId, userId, remindersStopped);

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
    public boolean shouldContinueSchedule(String taskId, String userId, Integer currentStage) {
        try {
            // 1. 检查任务是否存在
            GrowthGiftTask task = growthGiftTaskService.getTaskById(userId, taskId);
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
        switch (currentStage) {
            case 0: return 1;
            case 1: return 2;
            case 2: return 3;
            case 3: return 4;
            case 4: return null;
            default: return null;
        }
    }

    // ==================== 新增：分库处理方法实现 ====================
    
    @Override
    public int compensateLostRemindersForDatabase(int dbIndex) {
        try {
            // 参数验证
            if (dbIndex < 0 || dbIndex >= 128) {
                log.warn("数据库索引无效: dbIndex={}", dbIndex);
                return 0;
            }
            
            log.info("开始补偿数据库{}的丢失提醒", dbIndex);
            
            int totalCompensated = 0;
            Date currentTime = new Date();
            Date oneDayAgo = new Date(currentTime.getTime() - 24 * 60 * 60 * 1000L);
            
            // 遍历该数据库下的8个表
            for (int tableIndex = 0; tableIndex < 8; tableIndex++) {
                String tableName = String.format("reminder_record_%03d_%d", dbIndex, tableIndex);
                
                try {
                    // 1. 查询该表中过期的待发送提醒
                    List<ReminderRecord> overdueReminders = reminderService.getOverdueRemindersFromTable(
                        tableName, oneDayAgo, currentTime);
                    
                    if (overdueReminders == null || overdueReminders.isEmpty()) {
                        log.debug("表{}没有过期的待发送提醒", tableName);
                        continue;
                    }
                    
                    log.info("表{}发现{}条过期提醒，开始补偿", tableName, overdueReminders.size());
                    
                    // 2. 处理每个过期提醒
                    for (ReminderRecord reminder : overdueReminders) {
                        try {
                            // 检查提醒状态，只处理待发送状态的提醒
                            if (reminder.getReminderStatus() != 0) { // 0-待发送
                                log.debug("跳过非待发送状态的提醒: reminderId={}, status={}", 
                                    reminder.getId(), reminder.getReminderStatus());
                                continue;
                            }
                            
                            // 检查任务状态
                            GrowthGiftTask task = growthGiftTaskService.getTaskById(reminder.getUserId(), reminder.getTaskId());
                            if (task == null) {
                                log.warn("任务不存在，标记提醒为失败: reminderId={}, taskId={}", 
                                    reminder.getId(), reminder.getTaskId());
                                reminderService.markReminderAsFailed(reminder.getId());
                                continue;
                            }
                            
                            // 如果任务已完成或过期，取消提醒
                            if (task.getTaskStatus() != 0 || task.getExpireTime().before(currentTime)) {
                                log.info("任务已完成或过期，取消提醒: reminderId={}, taskId={}, status={}", 
                                    reminder.getId(), reminder.getTaskId(), task.getTaskStatus());
                                reminderService.markReminderAsCancelled(reminder.getId(), currentTime);
                                continue;
                            }
                            
                            // 发送通知
                            boolean sent = notificationService.sendUpgradeNotification(
                                reminder.getUserId(), reminder.getReminderType(), 
                                extractGiftLevelFromReminder(reminder), currentTime);
                            
                            if (sent) {
                                reminderService.markReminderAsSent(reminder.getId(), currentTime);
                                totalCompensated++;
                                log.info("补偿提醒发送成功: reminderId={}, userId={}", 
                                    reminder.getId(), reminder.getUserId());
                            } else {
                                reminderService.markReminderAsFailed(reminder.getId());
                                log.warn("补偿提醒发送失败: reminderId={}, userId={}", 
                                    reminder.getId(), reminder.getUserId());
                            }
                            
                        } catch (Exception e) {
                            log.error("处理过期提醒异常: reminderId={}", reminder.getId(), e);
                            try {
                                reminderService.markReminderAsFailed(reminder.getId());
                            } catch (Exception ex) {
                                log.error("标记提醒失败状态异常: reminderId={}", reminder.getId(), ex);
                            }
                        }
                    }
                    
                } catch (Exception e) {
                    log.error("处理表{}补偿异常: tableName={}", tableName, e);
                }
            }
            
            log.info("数据库{}补偿完成，补偿数量: {}", dbIndex, totalCompensated);
            return totalCompensated;
            
        } catch (Exception e) {
            log.error("补偿数据库{}丢失提醒异常: dbIndex={}", dbIndex, e);
            return 0;
        }
    }



    // ==================== 私有辅助方法 ====================

    private Integer extractGiftLevelFromReminder(ReminderRecord reminder) {
        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(reminder.getUserId(), reminder.getTaskId());
            if (task != null) {
                log.debug("从任务中获取成长礼等级: taskId={}, giftLevel={}", task.getTaskId(), task.getGiftLevel());
                return task.getGiftLevel();
            } else {
                log.warn("任务不存在，无法获取成长礼等级: taskId={}", reminder.getTaskId());
                // 如果任务不存在，返回默认等级1作为备选
                return 1;
            }
        } catch (Exception e) {
            log.error("获取成长礼等级异常: reminderId={}, taskId={}", reminder.getId(), reminder.getTaskId(), e);
            // 异常情况下返回默认等级1作为备选
            return 1;
        }
    }


} 