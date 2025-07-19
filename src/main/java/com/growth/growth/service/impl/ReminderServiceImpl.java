package com.growth.growth.service.impl;

import com.growth.growth.mapper.ReminderRecordMapper;
import com.growth.growth.model.po.ReminderRecord;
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
import java.util.List;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.util.ShardingUtil;

/**
 * 提醒服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class ReminderServiceImpl implements ReminderService {

    @Autowired
    private ReminderRecordMapper reminderRecordMapper;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    @Value("${growth.reminder.first-delay-days:3}")
    private int firstDelayDays;

    @Value("${growth.reminder.second-delay-days:7}")
    private int secondDelayDays;

    @Value("${growth.reminder.final-delay-days:1}")
    private int finalDelayDays;

    @Override
    public boolean sendImmediateReminder(String taskId, String userId) {
        // 此方法已废弃，请使用NotificationService.sendUpgradeNotification
        log.warn("sendImmediateReminder方法已废弃，请使用NotificationService.sendUpgradeNotification: taskId={}, userId={}", taskId, userId);
            return false;
        }


    /**
     * 链式创建下一个提醒（由延迟消息触发）
     * @param taskId 任务ID
     * @param userId 用户ID
     * @param reminderStage 提醒阶段
     * @param giftLevel 成长礼等级
     * @param expireTime 过期时间
     * @return 是否创建成功
     */
    @Override
    public boolean createNextChainedReminder(String taskId, String userId, Integer reminderStage, Integer giftLevel, Date expireTime) {
        if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || reminderStage == null) {
            log.warn("创建链式提醒参数无效，任务ID: {}, 用户ID: {}, 阶段: {}", taskId, userId, reminderStage);
        return false;
        }

        try {
            Date currentTime = new Date();
            Date reminderTime = calculateReminderTimeByStage(reminderStage, currentTime, expireTime);
            
            if (reminderTime == null || reminderTime.after(expireTime)) {
                log.info("提醒时间无效或已过期，跳过创建: taskId={}, stage={}, reminderTime={}", taskId, reminderStage, reminderTime);
                return false;
            }
            
            // 根据阶段确定提醒类型和渠道
            ReminderRecord.ReminderType reminderType = getReminderTypeByStage(reminderStage);
            ReminderRecord.ReminderChannel reminderChannel = getReminderChannelByStage(reminderStage);
            
            String reminderId = createReminderRecord(taskId, userId, reminderType, reminderChannel, reminderTime);
            
                if (StringUtils.hasText(reminderId)) {
                log.info("创建链式提醒成功: taskId={}, userId={}, stage={}, reminderTime={}", 
                    taskId, userId, reminderStage, reminderTime);
                return true;
            }
            
            return false;

        } catch (Exception e) {
            log.error("创建链式提醒异常: taskId={}, userId={}, stage={}", taskId, userId, reminderStage, e);
            return false;
        }
    }

    /**
     * 根据阶段计算提醒时间
     */
    private Date calculateReminderTimeByStage(Integer stage, Date currentTime, Date expireTime) {
        switch (stage) {
            case 1: // 3天后提醒
                return calculateReminderTime(currentTime, firstDelayDays);
            case 2: // 7天后提醒  
                return calculateReminderTime(currentTime, secondDelayDays);
            case 3: // 过期前1天提醒
                return calculateReminderTime(expireTime, -finalDelayDays);
            default:
                return null;
        }
    }

    /**
     * 根据阶段获取提醒类型
     */
    private ReminderRecord.ReminderType getReminderTypeByStage(Integer stage) {
        switch (stage) {
            case 1:
            case 2:
                return ReminderRecord.ReminderType.SCHEDULED;
            case 3:
                return ReminderRecord.ReminderType.URGENT;
            default:
                return ReminderRecord.ReminderType.SCHEDULED;
        }
    }

    /**
     * 根据阶段获取提醒渠道
     */
    private ReminderRecord.ReminderChannel getReminderChannelByStage(Integer stage) {
        switch (stage) {
            case 1:
                return ReminderRecord.ReminderChannel.IN_APP;
            case 2:
            case 3:
                return ReminderRecord.ReminderChannel.PUSH;
            default:
                return ReminderRecord.ReminderChannel.IN_APP;
        }
    }

    @Override
    public List<ReminderRecord> getPendingReminders() {
        try {
            Date currentTime = new Date();
            List<ReminderRecord> allPendingReminders = new ArrayList<>();
            
            // 查询所有128个库，1024张表的待发送提醒
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getReminderRecordTableNamesForDatabase(dbIndex);

                for (String tableName : tableNames) {
            try {
                        List<ReminderRecord> shardPendingReminders = reminderRecordMapper.selectPendingRemindersFromShard(
                            tableName, currentTime, ReminderRecord.ReminderStatus.PENDING.getCode());
                        
                        if (!CollectionUtils.isEmpty(shardPendingReminders)) {
                            allPendingReminders.addAll(shardPendingReminders);
                            log.debug("从分片{}查到{}条待发送提醒记录", tableName, shardPendingReminders.size());
                }
            } catch (Exception e) {
                        log.error("查询分片{}待发送提醒记录异常: shard={}", tableName, e);
                        // 继续查询其他分片，不因为单个分片异常而中断
                    }
                }
            }
            
            log.debug("查询待发送提醒记录完成，总记录数: {}", allPendingReminders.size());
            return allPendingReminders;
            
        } catch (Exception e) {
            log.error("查询待发送提醒异常", e);
            return new ArrayList<>();
        }
    }

    @Override
    public int processPendingReminders() {
        // 此方法已废弃，提醒处理由定时任务统一管理
        log.warn("processPendingReminders方法已废弃，提醒处理由定时任务统一管理");
            return 0;
    }

    @Override
    public boolean cancelTaskReminders(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            log.warn("取消任务提醒参数无效: taskId={}", taskId);
            return false;
        }

        try {
            log.info("开始取消任务的所有提醒: taskId={}", taskId);
            
            // 1. 通过taskId获取任务信息，从而获得userId
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，无法取消提醒: taskId={}", taskId);
                return false;
            }
            
            String userId = task.getUserId();
            if (!StringUtils.hasText(userId)) {
                log.error("任务中用户ID为空: taskId={}", taskId);
                return false;
            }

            // 2. 计算用户对应的分片表
            String tableName = calculateReminderTableName(userId);
            
            // 3. 在对应分片表中查询该任务的提醒记录
            List<ReminderRecord> taskReminders = reminderRecordMapper.selectByTaskIdFromShard(tableName, taskId);
            if (CollectionUtils.isEmpty(taskReminders)) {
                log.info("任务没有提醒记录需要取消: taskId={}, userId={}, shard={}", taskId, userId, tableName);
                return true; // 没有记录也算成功
            }

            int totalCount = taskReminders.size();
            int cancelledCount = 0;
            Date cancelTime = new Date();

            // 4. 逐条更新状态（使用乐观锁）
            for (ReminderRecord reminder : taskReminders) {
                // 只取消待发送和失败状态的提醒，已发送的不能取消
                Integer currentStatus = reminder.getReminderStatus();
                if (ReminderRecord.ReminderStatus.PENDING.getCode().equals(currentStatus) ||
                    ReminderRecord.ReminderStatus.FAILED.getCode().equals(currentStatus)) {
                    
                    try {
                        // 使用乐观锁更新单条记录状态
                        ReminderRecord updateRecord = new ReminderRecord();
                        updateRecord.setId(reminder.getId());
                        updateRecord.setStatus(ReminderRecord.ReminderStatus.CANCELLED.getCode());
                        updateRecord.setReminderStatus(ReminderRecord.ReminderStatus.CANCELLED.getCode());
                        updateRecord.setUpdateTime(cancelTime);

                        int result = reminderRecordMapper.updateByIdAndStatusInShard(
                            tableName, updateRecord, currentStatus);
            
            if (result > 0) {
                            cancelledCount++;
                            log.debug("取消提醒记录成功: reminderId={}, status={}", reminder.getId(), currentStatus);
                        } else {
                            log.warn("取消提醒记录失败（可能状态已变更）: reminderId={}, status={}", reminder.getId(), currentStatus);
            }
                        
        } catch (Exception e) {
                        log.error("取消单个提醒记录异常: reminderId={}", reminder.getId(), e);
                    }
                } else {
                    log.debug("提醒记录状态不可取消: reminderId={}, status={}", reminder.getId(), currentStatus);
                }
            }

            boolean success = cancelledCount > 0 || totalCount == 0;
            
            log.info("取消任务提醒完成: taskId={}, userId={}, shard={}, 总记录数={}, 成功取消数={}, 结果={}", 
                    taskId, userId, tableName, totalCount, cancelledCount, success ? "成功" : "失败");
            
            return success;

        } catch (Exception e) {
            log.error("取消任务提醒异常: taskId={}", taskId, e);
        return false;
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByTaskId(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            log.warn("查询任务提醒记录参数无效: taskId={}", taskId);
            return new ArrayList<>();
        }

        try {
            // 1. 通过taskId获取任务信息，从而获得userId
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，无法查询提醒记录: taskId={}", taskId);
                return new ArrayList<>();
            }
            
            String userId = task.getUserId();
            if (!StringUtils.hasText(userId)) {
                log.error("任务中用户ID为空: taskId={}", taskId);
                return new ArrayList<>();
            }

            // 2. 计算用户对应的分片表，只查询该分片
            String tableName = calculateReminderTableName(userId);
            List<ReminderRecord> reminders = reminderRecordMapper.selectByTaskIdFromShard(tableName, taskId);
            
            log.debug("查询任务提醒记录完成: taskId={}, userId={}, shard={}, 记录数={}", 
                    taskId, userId, tableName, reminders.size());
            
            return reminders != null ? reminders : new ArrayList<>();
            
        } catch (Exception e) {
            log.error("查询任务提醒记录异常: taskId={}", taskId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return null;
        }

        try {
            String tableName = ShardingUtil.getReminderRecordTableName(userId);
            return reminderRecordMapper.selectByUserIdFromShard(tableName, userId);
        } catch (Exception e) {
            log.error("查询用户提醒记录异常，用户ID: {}", userId, e);
            return null;
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByStatus(Integer status) {
        if (status == null) {
            return new ArrayList<>();
        }

        try {
            List<ReminderRecord> allReminders = new ArrayList<>();

            // 查询所有128个库，1024张表的指定状态记录
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getReminderRecordTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    try {
                        // 需要实现一个按状态查询的分片方法，暂时跳过
                        // List<ReminderRecord> shardReminders = reminderRecordMapper.selectByStatusFromShard(tableName, status);
                        // if (!CollectionUtils.isEmpty(shardReminders)) {
                        //     allReminders.addAll(shardReminders);
                        // }
                        log.debug("跳过分片{}状态查询: tableName={}, status={}", tableName, status);
        } catch (Exception e) {
                        log.error("查询分片{}指定状态记录异常: status={}, shard={}", status, tableName, e);
        }
    }
        }

            log.debug("查询指定状态提醒记录完成: status={}, 总数={}", status, allReminders.size());
            return allReminders;
        } catch (Exception e) {
            log.error("查询指定状态提醒记录异常: status={}", status, e);
            return new ArrayList<>();
        }
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateReminderStatus(String reminderId, Integer status, Date statusTime) {
        if (!StringUtils.hasText(reminderId) || status == null) {
            log.warn("更新提醒状态参数无效: reminderId={}, status={}", reminderId, status);
            return false;
        }

        try {
            // 先查找记录确定分片
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在，无法更新状态: reminderId={}", reminderId);
                return false;
            }

            // 使用乐观锁更新状态
            String tableName = calculateReminderTableName(reminder.getUserId());
            ReminderRecord updateRecord = new ReminderRecord();
            updateRecord.setId(reminderId);
            updateRecord.setStatus(status);
            updateRecord.setReminderStatus(status);
            if (statusTime != null) {
                updateRecord.setSentTime(statusTime);
            }
            updateRecord.setUpdateTime(new Date());

            int result = reminderRecordMapper.updateByIdAndStatusInShard(
                tableName, updateRecord, reminder.getStatus());
            
            if (result > 0) {
                log.debug("更新提醒状态成功: reminderId={}, status={}", reminderId, status);
                return true;
            } else {
                log.warn("更新提醒状态失败（可能状态已变更）: reminderId={}, status={}", reminderId, status);
                return false;
            }
        } catch (Exception e) {
            log.error("更新提醒状态异常: reminderId={}, status={}", reminderId, status, e);
        return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateReminderStatus(List<String> reminderIds, Integer status) {
        if (CollectionUtils.isEmpty(reminderIds) || status == null) {
            return 0;
        }

        try {
            int successCount = 0;
            Date statusTime = new Date();

            for (String reminderId : reminderIds) {
                try {
                    boolean updated = updateReminderStatus(reminderId, status, statusTime);
                    if (updated) {
                        successCount++;
                    }
                } catch (Exception e) {
                    log.error("批量更新单个提醒状态异常: reminderId={}", reminderId, e);
                }
            }

            if (successCount > 0) {
                log.info("批量更新提醒状态成功，更新数量: {}/{}, 状态: {}", successCount, reminderIds.size(), status);
            }
            return successCount;
        } catch (Exception e) {
            log.error("批量更新提醒状态异常，状态: {}", status, e);
            return 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cleanupExpiredReminders(Date beforeTime) {
        if (beforeTime == null) {
            return 0;
        }

        try {
            int totalDeleted = 0;

            // 清理所有16个分片表的过期记录
            for (int i = 0; i < 16; i++) {
                String tableName = "reminder_record_" + i;
                try {
                    int deleted = reminderRecordMapper.deleteExpiredRecordsFromShard(tableName, beforeTime);
                    totalDeleted += deleted;
                    if (deleted > 0) {
                        log.debug("清理分片{}过期提醒记录: {}", tableName, deleted);
                    }
                } catch (Exception e) {
                    log.error("清理分片{}过期提醒记录异常: shard={}", tableName, e);
                }
            }

            if (totalDeleted > 0) {
                log.info("清理过期提醒记录完成，清理数量: {}", totalDeleted);
            }
            return totalDeleted;
        } catch (Exception e) {
            log.error("清理过期提醒记录异常", e);
            return 0;
        }
    }

    @Override
    public long countRemindersByStatus(Integer status) {
        if (status == null) {
            return 0;
        }

        try {
            long totalCount = 0;

            // 统计所有16个分片表的指定状态记录数
            for (int i = 0; i < 16; i++) {
                String tableName = "reminder_record_" + i;
                try {
                    // 需要实现一个按状态统计的分片方法，暂时跳过
                    // long count = reminderRecordMapper.countByStatusFromShard(tableName, status);
                    // totalCount += count;
                    log.debug("跳过分片{}状态统计: tableName={}, status={}", tableName, status);
        } catch (Exception e) {
                    log.error("统计分片{}指定状态记录数异常: status={}, shard={}", status, tableName, e);
                }
            }

            log.debug("统计指定状态提醒记录完成: status={}, 总数={}", status, totalCount);
            return totalCount;
        } catch (Exception e) {
            log.error("统计指定状态提醒数量异常: status={}", status, e);
            return 0;
        }
    }

    @Override
    public long countRemindersByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return 0;
        }

        try {
            return reminderRecordMapper.countByUserId(userId);
        } catch (Exception e) {
            log.error("统计用户提醒数量异常，用户ID: {}", userId, e);
            return 0;
        }
    }

    /**
     * 创建提醒记录
     */
    private String createReminderRecord(String taskId, String userId, 
                                       ReminderRecord.ReminderType type,
                                       ReminderRecord.ReminderChannel channel,
                                       Date reminderTime) {
        try {
            String reminderId = UuidUtil.generateId();
            Date currentTime = new Date();

            ReminderRecord record = new ReminderRecord();
            record.setId(reminderId);
            record.setTaskId(taskId);
            record.setUserId(userId);
            record.setReminderType(type.getCode());
            record.setReminderChannel(channel.getCode());
            record.setReminderStatus(ReminderRecord.ReminderStatus.PENDING.getCode());
            record.setRemindTime(reminderTime);
            record.setCreateTime(currentTime);
            record.setUpdateTime(currentTime);

            // 使用新的分表逻辑
            String tableName = ShardingUtil.getReminderRecordTableName(userId);
            int result = reminderRecordMapper.insertIntoShard(tableName, record);
            
            if (result > 0) {
                log.debug("创建提醒记录成功，提醒ID: {}, 任务ID: {}, 类型: {}, 分表: {}", 
                        reminderId, taskId, type.name(), tableName);
                return reminderId;
            }
        } catch (Exception e) {
            log.error("创建提醒记录异常，任务ID: {}, 用户ID: {}", taskId, userId, e);
        }

        return null;
    }

    /**
     * 计算提醒记录分表名（使用新的分片逻辑）
     * @param userId 用户ID
     * @return 分表名，格式：reminder_record_{dbIndex}_{tableIndex}
     */
    private String calculateReminderTableName(String userId) {
        if (userId == null) {
            return "reminder_record_0_0"; // 默认第一个分片
        }
        return ShardingUtil.getReminderRecordTableName(userId);
    }

    /**
     * 计算提醒时间
     */
    private Date calculateReminderTime(Date baseTime, int offsetDays) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(baseTime);
        calendar.add(Calendar.DAY_OF_MONTH, offsetDays);
        return calendar.getTime();
    }

    /**
     * 生成提醒内容
     */
    private String generateReminderContent(ReminderRecord reminder) {
        ReminderRecord.ReminderType type = ReminderRecord.ReminderType.fromCode(reminder.getReminderType());
        
        switch (type) {
            case IMMEDIATE:
                return "恭喜您升级了！有新的成长礼等您领取，快来查看吧！";
            case SCHEDULED:
                return "您有未领取的成长礼，记得及时领取哦！";
            case URGENT:
                return "您的成长礼即将过期，请尽快领取！";
            default:
                return "您有新的成长礼待领取";
        }
    }

    /**
     * 发送通知（模拟实现）
     */
    private boolean sendNotification(String reminderId, String userId, String content) {
        try {
            // 这里应该根据渠道类型调用相应的通知服务
            // 比如站内信服务、推送服务、短信服务等
            log.debug("发送通知，提醒ID: {}, 用户ID: {}, 内容: {}", reminderId, userId, content);
            
            // 模拟发送成功
            return true;
        } catch (Exception e) {
            log.error("发送通知异常，提醒ID: {}, 用户ID: {}", reminderId, userId, e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int retryFailedReminders(int limit) {
        try {
            if (limit <= 0) {
                limit = 100; // 默认重试100条
            }

            // 查询失败状态的提醒记录
            List<ReminderRecord> failedReminders = getFailedReminders(limit);
            if (CollectionUtils.isEmpty(failedReminders)) {
                log.debug("没有需要重试的失败提醒记录");
                return 0;
            }

            int successCount = 0;
            Date currentTime = new Date();

            for (ReminderRecord reminder : failedReminders) {
                try {
                    // 重新发送提醒
                    String content = generateReminderContent(reminder);
                    boolean sendSuccess = sendNotification(reminder.getId(), reminder.getUserId(), content);
                    
                    if (sendSuccess) {
                        // 更新为已发送状态
                        updateReminderStatus(reminder.getId(), 
                            ReminderRecord.ReminderStatus.SENT.getCode(), currentTime);
                        successCount++;
                        log.info("重试提醒成功，提醒ID: {}, 用户ID: {}", reminder.getId(), reminder.getUserId());
                    } else {
                        // 更新失败时间，但保持失败状态
                        reminderRecordMapper.updateFailedTime(reminder.getId(), currentTime);
                        log.warn("重试提醒仍然失败，提醒ID: {}", reminder.getId());
                    }
                } catch (Exception e) {
                    log.error("重试单个提醒异常，提醒ID: {}", reminder.getId(), e);
                }
            }

            log.info("重试失败提醒完成，总数: {}, 成功: {}", failedReminders.size(), successCount);
            return successCount;

        } catch (Exception e) {
            log.error("重试失败提醒异常，限制数量: {}", limit, e);
            return 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cleanExpiredReminders(Date expiredBefore) {
        return cleanupExpiredReminders(expiredBefore);
    }

    @Override
    public int countUserReminders(String userId, Integer status) {
        try {
            if (!StringUtils.hasText(userId)) {
                log.warn("统计用户提醒记录参数无效: userId={}", userId);
                return 0;
            }

            if (status != null) {
                // 按状态统计
                return (int) countRemindersByUserIdAndStatus(userId, status);
            } else {
                // 统计所有状态
                return (int) countRemindersByUserId(userId);
            }
            
        } catch (Exception e) {
            log.error("统计用户提醒记录失败: userId={}, status={}", userId, status, e);
            return 0;
        }
    }

    @Override
    public String generateReminderContent(String taskId, String userId, Integer reminderType) {
        try {
            if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || reminderType == null) {
                log.warn("生成提醒内容参数无效: taskId={}, userId={}, reminderType={}", taskId, userId, reminderType);
                return "您有新的成长礼待领取";
            }

            ReminderRecord.ReminderType type = ReminderRecord.ReminderType.fromCode(reminderType);
            
            switch (type) {
                case IMMEDIATE:
                    return "恭喜您升级了！有新的成长礼等您领取，快来查看吧！";
                case SCHEDULED:
                    return "您有未领取的成长礼，记得及时领取哦！";
                case URGENT:
                    return "您的成长礼即将过期，请尽快领取！";
                default:
                    return "您有新的成长礼待领取";
            }
            
        } catch (Exception e) {
            log.error("生成提醒内容失败: taskId={}, userId={}, reminderType={}", taskId, userId, reminderType, e);
            return "您有新的成长礼待领取";
        }
    }

    @Override
    public boolean sendReminderByChannel(ReminderRecord reminderRecord, Integer channel) {
        // 此方法已废弃，请使用NotificationService.sendNotificationByChannel
        log.warn("sendReminderByChannel方法已废弃，请使用NotificationService.sendNotificationByChannel");
                return false;
    }

    @Override
    public boolean isReminderExists(String taskId, Integer reminderType) {
        try {
            if (!StringUtils.hasText(taskId) || reminderType == null) {
                log.warn("检查提醒是否存在参数无效: taskId={}, reminderType={}", taskId, reminderType);
                return false;
            }

            // 查询指定任务和类型的提醒记录
            ReminderRecord reminder = reminderRecordMapper.selectByTaskIdAndType(taskId, reminderType);
            
            boolean exists = reminder != null;
            log.debug("检查提醒是否存在: taskId={}, reminderType={}, exists={}", taskId, reminderType, exists);
            
            return exists;
            
        } catch (Exception e) {
            log.error("检查提醒是否存在失败: taskId={}, reminderType={}", taskId, reminderType, e);
            return false;
        }
    }

    @Override
    public List<ReminderRecord> getTaskReminders(String taskId) {
        // 直接调用已有的方法
        return getRemindersByTaskId(taskId);
    }

    @Override
    public List<ReminderRecord> getUserReminders(String userId, Integer status) {
        if (!StringUtils.hasText(userId)) {
            log.warn("获取用户提醒记录参数无效: userId={}", userId);
            return new ArrayList<>();
        }

        try {
            List<ReminderRecord> reminders;
            if (status != null) {
                // 按状态过滤
                String tableName = ShardingUtil.getReminderRecordTableName(userId);
                reminders = reminderRecordMapper.selectByUserIdAndStatusFromShard(tableName, userId, status);
            } else {
                // 查询所有状态
                String tableName = ShardingUtil.getReminderRecordTableName(userId);
                reminders = reminderRecordMapper.selectByUserIdFromShard(tableName, userId);
            }
            
            log.debug("获取用户提醒记录: userId={}, status={}, 结果数量={}", userId, status, reminders.size());
            return reminders;
            
        } catch (Exception e) {
            log.error("获取用户提醒记录异常: userId={}, status={}", userId, status, e);
            return new ArrayList<>();
        }
    }

    @Override
    public boolean markReminderAsFailed(String reminderId) {
        try {
            if (!StringUtils.hasText(reminderId)) {
                log.warn("标记提醒失败参数无效: reminderId={}", reminderId);
                return false;
            }
            
            // 先查询当前记录状态
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在: reminderId={}", reminderId);
                return false;
            }

            // 检查当前状态是否允许更新为FAILED
            Integer currentStatus = reminder.getStatus();
            if (!ReminderRecord.ReminderStatus.PENDING.getCode().equals(currentStatus)) {
                log.info("提醒记录状态不允许更新为失败: reminderId={}, currentStatus={}", reminderId, currentStatus);
                return false;
            }
            
            Date failedTime = new Date();
            int currentRetryCount = reminder.getRetryCount() != null ? reminder.getRetryCount() : 0;
            
            // 使用乐观锁更新：WHERE条件包含当前status
            ReminderRecord updateRecord = new ReminderRecord();
            updateRecord.setId(reminderId);
            updateRecord.setStatus(ReminderRecord.ReminderStatus.FAILED.getCode());
            updateRecord.setReminderStatus(ReminderRecord.ReminderStatus.FAILED.getCode());
            updateRecord.setRetryCount(currentRetryCount + 1);
            updateRecord.setUpdateTime(failedTime);

            // 调用带乐观锁的更新方法
            String tableName = calculateReminderTableName(reminder.getUserId());
            int result = reminderRecordMapper.updateByIdAndStatusInShard(
                tableName, updateRecord, currentStatus);
            
            if (result > 0) {
                log.debug("标记提醒为失败状态成功: reminderId={}, oldStatus={}, retryCount={}", 
                    reminderId, currentStatus, currentRetryCount + 1);
                return true;
            } else {
                log.warn("标记提醒为失败状态失败（可能状态已变更）: reminderId={}, currentStatus={}", 
                    reminderId, currentStatus);
                return false;
            }
            
        } catch (Exception e) {
            log.error("标记提醒为失败状态异常: reminderId={}", reminderId, e);
            return false;
        }
    }

    @Override
    public boolean markReminderAsSent(String reminderId, Date sentTime) {
        try {
            if (!StringUtils.hasText(reminderId)) {
                log.warn("标记提醒为已发送参数无效: reminderId={}", reminderId);
                return false;
            }
            
            // 先查询当前记录状态
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在: reminderId={}", reminderId);
                return false;
            }

            // 检查当前状态是否允许更新为SENT
            Integer currentStatus = reminder.getStatus();
            if (!ReminderRecord.ReminderStatus.PENDING.getCode().equals(currentStatus) && 
                !ReminderRecord.ReminderStatus.FAILED.getCode().equals(currentStatus)) {
                log.info("提醒记录状态不允许更新为已发送: reminderId={}, currentStatus={}", reminderId, currentStatus);
                return false;
            }
            
            if (sentTime == null) {
                sentTime = new Date();
            }
            
            // 使用乐观锁更新：WHERE条件包含当前status
            ReminderRecord updateRecord = new ReminderRecord();
            updateRecord.setId(reminderId);
            updateRecord.setStatus(ReminderRecord.ReminderStatus.SENT.getCode());
            updateRecord.setReminderStatus(ReminderRecord.ReminderStatus.SENT.getCode());
            updateRecord.setSentTime(sentTime);
            updateRecord.setUpdateTime(new Date());

            // 调用带乐观锁的更新方法
            String tableName = calculateReminderTableName(reminder.getUserId());
            int result = reminderRecordMapper.updateByIdAndStatusInShard(
                tableName, updateRecord, currentStatus);
            
            if (result > 0) {
                log.debug("标记提醒为已发送状态成功: reminderId={}, oldStatus={}", reminderId, currentStatus);
                return true;
            } else {
                log.warn("标记提醒为已发送状态失败（可能状态已变更）: reminderId={}, currentStatus={}", 
                    reminderId, currentStatus);
                return false;
            }
            
        } catch (Exception e) {
            log.error("标记提醒为已发送状态异常: reminderId={}", reminderId, e);
            return false;
        }
    }

    @Override
    public int batchSendReminders(List<String> reminderIds) {
        // 此方法已废弃，批量发送由定时任务处理
        log.warn("batchSendReminders方法已废弃，批量发送由定时任务处理");
                return 0;
    }

    @Override
    public boolean sendReminder(String reminderId) {
        try {
            if (!StringUtils.hasText(reminderId)) {
                log.warn("发送提醒参数无效: reminderId={}", reminderId);
                return false;
            }
            
            // 查询提醒记录（通过主键自动查找分片）
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在: reminderId={}", reminderId);
                return false;
            }
            
            // 检查提醒状态
            if (reminder.getReminderStatus() != ReminderRecord.ReminderStatus.PENDING.getCode()) {
                log.warn("提醒状态不是待发送，无法发送: reminderId={}, status={}", reminderId, reminder.getReminderStatus());
                return false;
            }
            
            // 生成提醒内容并发送
            String content = generateReminderContent(reminder);
            boolean sent = sendNotification(reminderId, reminder.getUserId(), content);
            
            Date sendTime = new Date();
            if (sent) {
                // 更新为已发送状态
                boolean updated = markReminderAsSent(reminderId, sendTime);
                if (updated) {
                    log.info("发送提醒成功: reminderId={}, userId={}", reminderId, reminder.getUserId());
                    return true;
                } else {
                    log.error("发送提醒成功但更新状态失败: reminderId={}", reminderId);
                }
            } else {
                // 更新为失败状态
                markReminderAsFailed(reminderId);
                log.warn("发送提醒失败: reminderId={}", reminderId);
            }
            
            return false;
            
        } catch (Exception e) {
            log.error("发送提醒异常: reminderId={}", reminderId, e);
            // 标记为失败状态
            try {
                markReminderAsFailed(reminderId);
            } catch (Exception markException) {
                log.error("标记提醒失败状态异常: reminderId={}", reminderId, markException);
            }
            return false;
        }
    }

    @Override
    public int processPendingReminders(int limit) {
        // 此方法已废弃，提醒处理由定时任务统一管理
        log.warn("processPendingReminders方法已废弃，提醒处理由定时任务统一管理");
                return 0;
    }

    /**
     * 处理待发送提醒（基于已存在的提醒记录）
     * 这个方法应该被调度任务调用，而不是在消费延迟消息时创建新的提醒记录
     */
    @Override
    @Transactional(rollbackFor = Exception.class) 
    public int processPendingRemindersForSchedule() {
        try {
            // 查询所有到期需要发送的提醒记录（跨所有分片）
            List<ReminderRecord> pendingReminders = getPendingReminders();
            
            if (CollectionUtils.isEmpty(pendingReminders)) {
                log.debug("没有待发送的提醒记录");
                return 0;
            }

            int successCount = 0;
            Date processTime = new Date();

            for (ReminderRecord reminder : pendingReminders) {
                try {
                    // 检查任务状态，如果任务已领取或过期，则跳过
                    if (!shouldSendReminderForTask(reminder.getTaskId())) {
                        // 取消这个提醒
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.CANCELLED.getCode(), processTime);
                        log.debug("任务已完成或过期，取消提醒，提醒ID: {}, 任务ID: {}", reminder.getId(), reminder.getTaskId());
                        continue;
                    }
                    
                    String content = generateReminderContent(reminder);
                    boolean sent = sendNotification(reminder.getId(), reminder.getUserId(), content);
                    
                    if (sent) {
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.SENT.getCode(), processTime);
                        successCount++;
                        log.debug("提醒发送成功，提醒ID: {}, 用户ID: {}", reminder.getId(), reminder.getUserId());
                    } else {
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.FAILED.getCode(), processTime);
                        log.warn("提醒发送失败，提醒ID: {}, 用户ID: {}", reminder.getId(), reminder.getUserId());
                    }
                } catch (Exception e) {
                    log.error("处理单个提醒异常，提醒ID: {}", reminder.getId(), e);
                    try {
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.FAILED.getCode(), processTime);
                    } catch (Exception updateException) {
                        log.error("更新提醒状态异常", updateException);
                    }
                }
            }

            log.info("定时处理待发送提醒完成，总数: {}, 成功: {}", pendingReminders.size(), successCount);
            return successCount;
        } catch (Exception e) {
            log.error("处理待发送提醒异常", e);
            return 0;
        }
    }

    /**
     * 检查是否应该为指定任务发送提醒
     * @param taskId 任务ID
     * @return 是否应该发送
     */
    private boolean shouldSendReminderForTask(String taskId) {
        try {
            // 这里需要调用GrowthGiftTaskService来检查任务状态
            // 为了避免循环依赖，可以考虑使用事件机制或者查询数据库
            // 暂时返回true，实际实现中需要检查任务是否已领取或过期
            return true;
        } catch (Exception e) {
            log.error("检查任务状态异常，任务ID: {}", taskId, e);
            return false;
        }
    }



    @Override
    public int resendFailedReminders(String taskId) {
        try {
            if (!StringUtils.hasText(taskId)) {
                log.warn("重新发送失败提醒参数无效: taskId={}", taskId);
                return 0;
            }

            // 查询失败的提醒记录（使用优化后的方法，只查询对应分片）
            List<ReminderRecord> failedReminders = getRemindersByTaskIdAndStatus(
                taskId, ReminderRecord.ReminderStatus.FAILED.getCode());

            if (CollectionUtils.isEmpty(failedReminders)) {
                log.debug("任务没有失败的提醒记录: taskId={}", taskId);
                return 0;
            }

            int resendCount = 0;
            for (ReminderRecord reminder : failedReminders) {
                try {
                    boolean sent = sendReminder(reminder.getId());
                    if (sent) {
                        resendCount++;
                    }
                } catch (Exception e) {
                    log.error("重新发送单个提醒失败: reminderId={}", reminder.getId(), e);
                }
            }

            log.info("重新发送失败提醒完成: taskId={}, total={}, success={}", taskId, failedReminders.size(), resendCount);
            return resendCount;

        } catch (Exception e) {
            log.error("重新发送失败提醒异常: taskId={}", taskId, e);
            return 0;
        }
    }

    @Override
    public boolean markReminderAsSentByTaskAndStage(String taskId, String userId, Integer reminderStage, Date sentTime) {
        try {
            if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || reminderStage == null || sentTime == null) {
                log.warn("根据任务和阶段标记提醒为已发送参数无效: taskId={}, userId={}, reminderStage={}, sentTime={}", 
                    taskId, userId, reminderStage, sentTime);
                return false;
            }

            // 查找对应的提醒记录
            ReminderRecord reminder = findReminderByTaskAndStage(taskId, userId, reminderStage);
            if (reminder == null) {
                log.warn("未找到对应的提醒记录: taskId={}, userId={}, reminderStage={}", taskId, userId, reminderStage);
                return false;
            }

            // 检查当前状态是否允许更新为SENT
            Integer currentStatus = reminder.getStatus();
            if (!ReminderRecord.ReminderStatus.PENDING.getCode().equals(currentStatus) && 
                !ReminderRecord.ReminderStatus.FAILED.getCode().equals(currentStatus)) {
                log.info("提醒记录状态不允许更新为已发送: taskId={}, userId={}, reminderStage={}, currentStatus={}", 
                    taskId, userId, reminderStage, currentStatus);
                return false;
            }

            // 使用乐观锁更新：WHERE条件包含当前status
            ReminderRecord updateRecord = new ReminderRecord();
            updateRecord.setId(reminder.getId());
            updateRecord.setStatus(ReminderRecord.ReminderStatus.SENT.getCode());
            updateRecord.setReminderStatus(ReminderRecord.ReminderStatus.SENT.getCode());
            updateRecord.setSentTime(sentTime);
            updateRecord.setUpdateTime(new Date());

            // 调用带乐观锁的更新方法
            String tableName = calculateReminderTableName(userId);
            int updateResult = reminderRecordMapper.updateByIdAndStatusInShard(
                tableName, updateRecord, currentStatus);

            boolean success = updateResult > 0;

            if (success) {
                log.info("根据任务和阶段标记提醒为已发送成功: taskId={}, userId={}, reminderStage={}, reminderId={}, oldStatus={}", 
                    taskId, userId, reminderStage, reminder.getId(), currentStatus);
            } else {
                log.warn("根据任务和阶段标记提醒为已发送失败（可能状态已变更）: taskId={}, userId={}, reminderStage={}, currentStatus={}", 
                    taskId, userId, reminderStage, currentStatus);
            }

            return success;

        } catch (Exception e) {
            log.error("根据任务和阶段标记提醒为已发送异常: taskId={}, userId={}, reminderStage={}", 
                taskId, userId, reminderStage, e);
            return false;
        }
    }

    @Override
    public boolean markReminderAsFailedByTaskAndStage(String taskId, String userId, Integer reminderStage) {
        try {
            if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || reminderStage == null) {
                log.warn("根据任务和阶段标记提醒为失败参数无效: taskId={}, userId={}, reminderStage={}", 
                    taskId, userId, reminderStage);
                return false;
            }

            // 查找对应的提醒记录
            ReminderRecord reminder = findReminderByTaskAndStage(taskId, userId, reminderStage);
            if (reminder == null) {
                log.warn("未找到对应的提醒记录: taskId={}, userId={}, reminderStage={}", taskId, userId, reminderStage);
                return false;
            }

            // 检查当前状态是否允许更新为FAILED
            Integer currentStatus = reminder.getStatus();
            if (!ReminderRecord.ReminderStatus.PENDING.getCode().equals(currentStatus)) {
                log.info("提醒记录状态不允许更新为失败: taskId={}, userId={}, reminderStage={}, currentStatus={}", 
                    taskId, userId, reminderStage, currentStatus);
                return false;
            }

            // 增加重试次数
            int currentRetryCount = reminder.getRetryCount() != null ? reminder.getRetryCount() : 0;
            
            // 使用乐观锁更新：WHERE条件包含当前status
            ReminderRecord updateRecord = new ReminderRecord();
            updateRecord.setId(reminder.getId());
            updateRecord.setStatus(ReminderRecord.ReminderStatus.FAILED.getCode());
            updateRecord.setReminderStatus(ReminderRecord.ReminderStatus.FAILED.getCode());
            updateRecord.setRetryCount(currentRetryCount + 1);
            updateRecord.setUpdateTime(new Date());

            // 调用带乐观锁的更新方法
            String tableName = calculateReminderTableName(userId);
            int updateResult = reminderRecordMapper.updateByIdAndStatusInShard(
                tableName, updateRecord, currentStatus);

            boolean success = updateResult > 0;

            if (success) {
                log.info("根据任务和阶段标记提醒为失败成功: taskId={}, userId={}, reminderStage={}, retryCount={}, reminderId={}, oldStatus={}", 
                    taskId, userId, reminderStage, currentRetryCount + 1, reminder.getId(), currentStatus);
            } else {
                log.warn("根据任务和阶段标记提醒为失败失败（可能状态已变更）: taskId={}, userId={}, reminderStage={}, currentStatus={}", 
                    taskId, userId, reminderStage, currentStatus);
            }

            return success;

        } catch (Exception e) {
            log.error("根据任务和阶段标记提醒为失败异常: taskId={}, userId={}, reminderStage={}", 
                taskId, userId, reminderStage, e);
            return false;
        }
    }

    @Override
    public boolean cancelReminderByTaskAndStage(String taskId, String userId, Integer reminderStage) {
        try {
            if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || reminderStage == null) {
                log.warn("根据任务和阶段取消提醒参数无效: taskId={}, userId={}, reminderStage={}", 
                    taskId, userId, reminderStage);
                return false;
            }

            // 查找对应的提醒记录
            ReminderRecord reminder = findReminderByTaskAndStage(taskId, userId, reminderStage);
            if (reminder == null) {
                log.debug("未找到对应的提醒记录，可能已被取消: taskId={}, userId={}, reminderStage={}", 
                    taskId, userId, reminderStage);
                return true; // 不存在则认为已取消
            }

            // 检查当前状态是否允许取消
            Integer currentStatus = reminder.getStatus();
            if (ReminderRecord.ReminderStatus.CANCELLED.getCode().equals(currentStatus)) {
                log.debug("提醒记录已是取消状态: taskId={}, userId={}, reminderStage={}, reminderId={}", 
                    taskId, userId, reminderStage, reminder.getId());
                return true; // 已经是取消状态，返回成功
            }

            if (ReminderRecord.ReminderStatus.SENT.getCode().equals(currentStatus)) {
                log.info("提醒记录已发送，无法取消: taskId={}, userId={}, reminderStage={}, reminderId={}", 
                    taskId, userId, reminderStage, reminder.getId());
                return false; // 已发送的不能取消
            }

            // 使用乐观锁更新：WHERE条件包含当前status（PENDING或FAILED可以取消）
            ReminderRecord updateRecord = new ReminderRecord();
            updateRecord.setId(reminder.getId());
            updateRecord.setStatus(ReminderRecord.ReminderStatus.CANCELLED.getCode());
            updateRecord.setReminderStatus(ReminderRecord.ReminderStatus.CANCELLED.getCode());
            updateRecord.setUpdateTime(new Date());

            // 调用带乐观锁的更新方法
            String tableName = calculateReminderTableName(userId);
            int updateResult = reminderRecordMapper.updateByIdAndStatusInShard(
                tableName, updateRecord, currentStatus);

            boolean success = updateResult > 0;

            if (success) {
                log.info("根据任务和阶段取消提醒成功: taskId={}, userId={}, reminderStage={}, reminderId={}, oldStatus={}", 
                    taskId, userId, reminderStage, reminder.getId(), currentStatus);
            } else {
                log.warn("根据任务和阶段取消提醒失败（可能状态已变更）: taskId={}, userId={}, reminderStage={}, currentStatus={}", 
                    taskId, userId, reminderStage, currentStatus);
            }

            return success;

        } catch (Exception e) {
            log.error("根据任务和阶段取消提醒异常: taskId={}, userId={}, reminderStage={}", 
                taskId, userId, reminderStage, e);
            return false;
        }
    }

    @Override
    public ReminderRecord findReminderByTaskAndStage(String taskId, String userId, Integer reminderStage) {
        try {
            if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || reminderStage == null) {
                log.warn("根据任务和阶段查找提醒记录参数无效: taskId={}, userId={}, reminderStage={}", 
                    taskId, userId, reminderStage);
                return null;
            }

            // 根据任务ID查找提醒记录
            List<ReminderRecord> taskReminders = getTaskReminders(taskId);
            if (CollectionUtils.isEmpty(taskReminders)) {
                log.debug("任务没有提醒记录: taskId={}", taskId);
                return null;
            }

            // 匹配用户ID和提醒阶段
            for (ReminderRecord reminder : taskReminders) {
                if (userId.equals(reminder.getUserId()) && reminderStage.equals(reminder.getReminderType())) {
                    log.debug("找到匹配的提醒记录: taskId={}, userId={}, reminderStage={}, reminderId={}", 
                        taskId, userId, reminderStage, reminder.getId());
                    return reminder;
                }
            }

            log.debug("未找到匹配的提醒记录: taskId={}, userId={}, reminderStage={}", taskId, userId, reminderStage);
            return null;

        } catch (Exception e) {
            log.error("根据任务和阶段查找提醒记录异常: taskId={}, userId={}, reminderStage={}", 
                taskId, userId, reminderStage, e);
            return null;
        }
            }

    /**
     * 根据ID查询提醒记录（跨分片查找）
     * @param id 提醒记录ID
     * @return 提醒记录
     */
    private ReminderRecord selectReminderById(String id) {
        if (!StringUtils.hasText(id)) {
            return null;
        }

        try {
            // 查询所有128个库，1024张表
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT; dbIndex++) {
                String[] tableNames = ShardingUtil.getReminderRecordTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    try {
                        // 使用分片查询方法（需要在XML中实现一个通用的分片查询）
                        List<ReminderRecord> result = reminderRecordMapper.selectByTaskIdFromShard(tableName, id);
                        // 这里复用selectByTaskIdFromShard方法，但实际上应该有一个专门的selectByIdFromShard方法
                        if (!CollectionUtils.isEmpty(result)) {
                            // 在真实场景中，应该用WHERE id = #{id}查询
                            ReminderRecord found = result.stream()
                                .filter(r -> id.equals(r.getId()))
                                .findFirst()
                                .orElse(null);
                            if (found != null) {
                                return found;
                            }
                        }
                    } catch (Exception e) {
                        log.error("查询分片{}提醒记录异常: id={}, shard={}", id, tableName, e);
                    }
                }
            }
            
            log.debug("未找到提醒记录: id={}", id);
            return null;
            
        } catch (Exception e) {
            log.error("跨分片查询提醒记录异常: id={}", id, e);
            return null;
        }
    }

    /**
     * 查询失败的提醒记录（跨所有分片）
     * @param limit 限制数量
     * @return 失败记录列表
     */
    private List<ReminderRecord> getFailedReminders(int limit) {
        try {
            List<ReminderRecord> allFailedReminders = new ArrayList<>();
            int remainingLimit = limit;
            
            // 查询所有128个库，1024张表的失败提醒
            for (int dbIndex = 0; dbIndex < ShardingUtil.DATABASE_COUNT && remainingLimit > 0; dbIndex++) {
                String[] tableNames = ShardingUtil.getReminderRecordTableNamesForDatabase(dbIndex);
                
                for (String tableName : tableNames) {
                    if (remainingLimit <= 0) break;
                    
                    try {
                        int shardLimit = Math.min(remainingLimit, limit / ShardingUtil.TOTAL_TABLE_COUNT + 1);
                        List<ReminderRecord> shardFailedReminders = reminderRecordMapper.selectFailedRemindersFromShard(
                            tableName, shardLimit);
                        
                        if (!CollectionUtils.isEmpty(shardFailedReminders)) {
                            allFailedReminders.addAll(shardFailedReminders);
                            remainingLimit -= shardFailedReminders.size();
                            log.debug("从分片{}查到{}条失败提醒记录", tableName, shardFailedReminders.size());
                        }
                    } catch (Exception e) {
                        log.error("查询分片{}失败提醒记录异常: shard={}", tableName, e);
                    }
                }
            }
            
            log.debug("查询失败提醒记录完成，总记录数: {}", allFailedReminders.size());
            return allFailedReminders;
            
        } catch (Exception e) {
            log.error("查询失败提醒记录异常", e);
            return new ArrayList<>();
        }
    }

    /**
     * 根据任务ID和状态查询提醒记录（优化版：只查询对应分片）
     * @param taskId 任务ID
     * @param status 状态
     * @return 提醒记录列表
     */
    private List<ReminderRecord> getRemindersByTaskIdAndStatus(String taskId, Integer status) {
        if (!StringUtils.hasText(taskId) || status == null) {
            return new ArrayList<>();
        }

        try {
            // 1. 通过taskId获取任务信息，从而获得userId
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                log.warn("任务不存在，无法查询提醒记录: taskId={}", taskId);
                return new ArrayList<>();
            }
            
            String userId = task.getUserId();
            if (!StringUtils.hasText(userId)) {
                log.error("任务中用户ID为空: taskId={}", taskId);
                return new ArrayList<>();
            }

            // 2. 计算用户对应的分片表，只查询该分片
            String tableName = calculateReminderTableName(userId);
            List<ReminderRecord> reminders = reminderRecordMapper.selectByTaskIdAndStatusFromShard(
                tableName, taskId, status);
            
            log.debug("查询任务状态提醒记录完成: taskId={}, userId={}, shard={}, status={}, 记录数={}", 
                    taskId, userId, tableName, status, reminders.size());
            
            return reminders != null ? reminders : new ArrayList<>();
            
        } catch (Exception e) {
            log.error("查询任务状态提醒记录异常: taskId={}, status={}", taskId, status, e);
            return new ArrayList<>();
        }
    }

    // ==================== 新增：按表查询方法实现 ====================
    
    @Override
    public List<ReminderRecord> getOverdueRemindersFromTable(String tableName, Date startTime, Date endTime) {
        try {
            if (!StringUtils.hasText(tableName) || startTime == null || endTime == null) {
                log.warn("查询过期提醒参数无效: tableName={}, startTime={}, endTime={}", 
                    tableName, startTime, endTime);
                return new ArrayList<>();
            }

            // 查询过期的待发送提醒（提醒时间在指定范围内且状态为PENDING）
            List<ReminderRecord> overdueReminders = reminderRecordMapper.selectOverdueRemindersFromShard(
                tableName, startTime, endTime, ReminderRecord.ReminderStatus.PENDING.getCode());
            
            log.debug("从表{}查询过期提醒: startTime={}, endTime={}, 数量={}", 
                tableName, startTime, endTime, overdueReminders.size());
            
            return overdueReminders != null ? overdueReminders : new ArrayList<>();
            
        } catch (Exception e) {
            log.error("从表{}查询过期提醒异常: startTime={}, endTime={}", tableName, startTime, endTime, e);
            return new ArrayList<>();
        }
    }

    @Override
    public int countOverdueRemindersFromTable(String tableName, Date currentTime) {
        try {
            if (!StringUtils.hasText(tableName) || currentTime == null) {
                log.warn("统计过期提醒参数无效: tableName={}, currentTime={}", tableName, currentTime);
                return 0;
            }

            // 统计过期的待发送提醒数量
            int count = reminderRecordMapper.countOverdueRemindersFromShard(
                tableName, currentTime, ReminderRecord.ReminderStatus.PENDING.getCode());
            
            log.debug("从表{}统计过期提醒: currentTime={}, 数量={}", tableName, currentTime, count);
            
            return count;
            
        } catch (Exception e) {
            log.error("从表{}统计过期提醒异常: currentTime={}", tableName, currentTime, e);
            return 0;
        }
    }

    @Override
    public boolean markReminderAsSent(String reminderId, Date sendTime) {
        try {
            if (!StringUtils.hasText(reminderId) || sendTime == null) {
                log.warn("标记提醒已发送参数无效: reminderId={}, sendTime={}", reminderId, sendTime);
                return false;
            }

            // 查找提醒记录所在的分片（可以优化为从reminderId中解析分片信息）
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在: reminderId={}", reminderId);
                return false;
            }

            String tableName = ShardingUtil.getReminderRecordTableName(reminder.getUserId());
            
            // 更新状态为已发送
            int result = reminderRecordMapper.updateReminderStatusInShard(
                tableName, reminderId, ReminderRecord.ReminderStatus.SENT.getCode(), sendTime);
            
            if (result > 0) {
                log.debug("标记提醒已发送成功: reminderId={}, sendTime={}", reminderId, sendTime);
                return true;
            } else {
                log.warn("标记提醒已发送失败: reminderId={}, sendTime={}", reminderId, sendTime);
                return false;
            }
            
        } catch (Exception e) {
            log.error("标记提醒已发送异常: reminderId={}, sendTime={}", reminderId, sendTime, e);
            return false;
        }
    }

    @Override
    public boolean markReminderAsCancelled(String reminderId, Date cancelTime) {
        try {
            if (!StringUtils.hasText(reminderId) || cancelTime == null) {
                log.warn("标记提醒已取消参数无效: reminderId={}, cancelTime={}", reminderId, cancelTime);
                return false;
            }

            // 查找提醒记录所在的分片
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在: reminderId={}", reminderId);
                return false;
            }

            String tableName = ShardingUtil.getReminderRecordTableName(reminder.getUserId());
            
            // 更新状态为已取消
            int result = reminderRecordMapper.updateReminderStatusInShard(
                tableName, reminderId, ReminderRecord.ReminderStatus.CANCELLED.getCode(), cancelTime);
            
            if (result > 0) {
                log.debug("标记提醒已取消成功: reminderId={}, cancelTime={}", reminderId, cancelTime);
                return true;
            } else {
                log.warn("标记提醒已取消失败: reminderId={}, cancelTime={}", reminderId, cancelTime);
                return false;
            }
            
        } catch (Exception e) {
            log.error("标记提醒已取消异常: reminderId={}, cancelTime={}", reminderId, cancelTime, e);
            return false;
        }
    }

    @Override
    public boolean markReminderAsFailed(String reminderId) {
        try {
            if (!StringUtils.hasText(reminderId)) {
                log.warn("标记提醒失败参数无效: reminderId={}", reminderId);
                return false;
            }

            // 查找提醒记录所在的分片
            ReminderRecord reminder = selectReminderById(reminderId);
            if (reminder == null) {
                log.warn("提醒记录不存在: reminderId={}", reminderId);
                return false;
            }

            String tableName = ShardingUtil.getReminderRecordTableName(reminder.getUserId());
            
            // 更新状态为失败
            int result = reminderRecordMapper.updateReminderStatusInShard(
                tableName, reminderId, ReminderRecord.ReminderStatus.FAILED.getCode(), new Date());
            
            if (result > 0) {
                log.debug("标记提醒失败成功: reminderId={}", reminderId);
                return true;
            } else {
                log.warn("标记提醒失败失败: reminderId={}", reminderId);
                return false;
            }
            
        } catch (Exception e) {
            log.error("标记提醒失败异常: reminderId={}", reminderId, e);
            return false;
        }
    }
} 