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

/**
 * 提醒服务实现类
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class ReminderServiceImpl implements ReminderService {

    @Autowired
    private ReminderRecordMapper reminderRecordMapper;

    @Value("${growth.reminder.first-delay-days:3}")
    private int firstDelayDays;

    @Value("${growth.reminder.second-delay-days:7}")
    private int secondDelayDays;

    @Value("${growth.reminder.final-delay-days:1}")
    private int finalDelayDays;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sendImmediateReminder(String taskId, String userId) {
        if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId)) {
            return false;
        }

        try {
            String reminderId = createReminderRecord(taskId, userId, 
                    ReminderRecord.ReminderType.IMMEDIATE, 
                    ReminderRecord.ReminderChannel.IN_APP, 
                    new Date());

            if (StringUtils.hasText(reminderId)) {
                // 发送即时提醒通知
                Date processTime = new Date();
                boolean sent = sendNotification(reminderId, userId, "恭喜您升级了！有新的成长礼等您领取");
                if (sent) {
                    updateReminderStatus(reminderId, ReminderRecord.ReminderStatus.SENT.getCode(), processTime);
                    log.info("即时提醒发送成功，任务ID: {}, 用户ID: {}", taskId, userId);
                    return true;
                } else {
                    updateReminderStatus(reminderId, ReminderRecord.ReminderStatus.FAILED.getCode(), processTime);
                    log.warn("即时提醒发送失败，任务ID: {}, 用户ID: {}", taskId, userId);
                }
            }
        } catch (Exception e) {
            log.error("发送即时提醒异常，任务ID: {}, 用户ID: {}", taskId, userId, e);
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createAllRemindersForTask(String taskId, String userId, Integer giftLevel, Date expireTime) {
        if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || expireTime == null) {
            log.warn("创建任务提醒参数无效，任务ID: {}, 用户ID: {}, 过期时间: {}", taskId, userId, expireTime);
            return 0;
        }

        try {
            Date currentTime = new Date();
            int createdCount = 0;
            
            // 计算各种提醒时间
            Date firstReminderTime = calculateReminderTime(currentTime, firstDelayDays);
            Date secondReminderTime = calculateReminderTime(currentTime, secondDelayDays);
            Date finalReminderTime = calculateReminderTime(expireTime, -finalDelayDays);

            // 创建3天后提醒
            if (firstReminderTime.before(expireTime)) {
                String reminderId = createReminderRecord(taskId, userId, 
                        ReminderRecord.ReminderType.SCHEDULED, 
                        ReminderRecord.ReminderChannel.IN_APP, 
                        firstReminderTime);
                if (StringUtils.hasText(reminderId)) {
                    createdCount++;
                }
            }

            // 创建7天后提醒
            if (secondReminderTime.before(expireTime)) {
                String reminderId = createReminderRecord(taskId, userId, 
                        ReminderRecord.ReminderType.SCHEDULED, 
                        ReminderRecord.ReminderChannel.PUSH, 
                        secondReminderTime);
                if (StringUtils.hasText(reminderId)) {
                    createdCount++;
                }
            }

            // 创建过期前1天提醒
            if (finalReminderTime.after(currentTime)) {
                String reminderId = createReminderRecord(taskId, userId, 
                        ReminderRecord.ReminderType.URGENT, 
                        ReminderRecord.ReminderChannel.PUSH, 
                        finalReminderTime);
                if (StringUtils.hasText(reminderId)) {
                    createdCount++;
                }
            }

            log.info("为任务创建所有提醒完成，任务ID: {}, 用户ID: {}, 等级: {}, 创建数量: {}", taskId, userId, giftLevel, createdCount);
            return createdCount;
        } catch (Exception e) {
            log.error("为任务创建提醒异常，任务ID: {}, 用户ID: {}", taskId, userId, e);
            throw e;
        }
    }

    @Override
    public List<ReminderRecord> getPendingReminders() {
        try {
            Date currentTime = new Date();
            return reminderRecordMapper.selectPendingReminders(currentTime, 
                    ReminderRecord.ReminderStatus.PENDING.getCode());
        } catch (Exception e) {
            log.error("查询待发送提醒异常", e);
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int processPendingReminders() {
        List<ReminderRecord> pendingReminders = getPendingReminders();
        if (CollectionUtils.isEmpty(pendingReminders)) {
            return 0;
        }

        int successCount = 0;
        Date processTime = new Date();

        for (ReminderRecord reminder : pendingReminders) {
            try {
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

        log.info("批量处理待发送提醒完成，总数: {}, 成功: {}", pendingReminders.size(), successCount);
        return successCount;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTaskReminders(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            return false;
        }

        try {
            Date cancelTime = new Date();
            int result = reminderRecordMapper.cancelTaskReminders(taskId, 
                    ReminderRecord.ReminderStatus.CANCELLED.getCode(), cancelTime);
            
            if (result > 0) {
                log.info("取消任务提醒成功，任务ID: {}, 取消数量: {}", taskId, result);
                return true;
            }
        } catch (Exception e) {
            log.error("取消任务提醒异常，任务ID: {}", taskId, e);
        }

        return false;
    }

    @Override
    public List<ReminderRecord> getRemindersByTaskId(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            return null;
        }

        try {
            return reminderRecordMapper.selectByTaskId(taskId);
        } catch (Exception e) {
            log.error("查询任务提醒记录异常，任务ID: {}", taskId, e);
            return null;
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return null;
        }

        try {
            String tableName = "reminder_record_" + Math.abs(userId.hashCode() % 16);
            return reminderRecordMapper.selectByUserIdFromShard(tableName, userId);
        } catch (Exception e) {
            log.error("查询用户提醒记录异常，用户ID: {}", userId, e);
            return null;
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByStatus(Integer status) {
        if (status == null) {
            return null;
        }

        try {
            return reminderRecordMapper.selectByStatus(status);
        } catch (Exception e) {
            log.error("查询指定状态提醒记录异常，状态: {}", status, e);
            return null;
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByTimeRange(Date startTime, Date endTime) {
        if (startTime == null || endTime == null || startTime.after(endTime)) {
            return null;
        }

        try {
            return reminderRecordMapper.selectByTimeRange(startTime, endTime);
        } catch (Exception e) {
            log.error("查询时间范围内提醒记录异常，时间范围: {} - {}", startTime, endTime, e);
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateReminderStatus(String reminderId, Integer status, Date statusTime) {
        if (!StringUtils.hasText(reminderId) || status == null) {
            return false;
        }

        try {
            // 通过主键查找分片并更新状态
            int result = reminderRecordMapper.updateStatus(reminderId, status, statusTime, new Date());
            if (result > 0) {
                log.debug("更新提醒状态成功，提醒ID: {}, 状态: {}", reminderId, status);
                return true;
            }
        } catch (Exception e) {
            log.error("更新提醒状态异常，提醒ID: {}, 状态: {}", reminderId, status, e);
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateReminderStatus(List<String> reminderIds, Integer status) {
        if (CollectionUtils.isEmpty(reminderIds) || status == null) {
            return 0;
        }

        try {
            Date statusTime = new Date();
            int result = reminderRecordMapper.batchUpdateStatus(reminderIds, status, statusTime, statusTime);
            if (result > 0) {
                log.info("批量更新提醒状态成功，更新数量: {}, 状态: {}", result, status);
            }
            return result;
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
            int result = reminderRecordMapper.deleteExpiredReminders(beforeTime);
            if (result > 0) {
                log.info("清理过期提醒记录完成，清理数量: {}", result);
            }
            return result;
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
            return reminderRecordMapper.countByStatus(status);
        } catch (Exception e) {
            log.error("统计指定状态提醒数量异常，状态: {}", status, e);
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

            // 使用分表插入
            String tableName = calculateReminderTableName(userId);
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
     * 计算提醒记录分表名
     * @param userId 用户ID
     * @return 分表名
     */
    private String calculateReminderTableName(String userId) {
        if (userId == null) {
            return "reminder_record_0";
        }
        // 根据用户ID哈希值取模分片（16个分片）
        int shardIndex = Math.abs(userId.hashCode() % 16);
        return "reminder_record_" + shardIndex;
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
            List<ReminderRecord> failedReminders = reminderRecordMapper.selectFailedReminders(limit);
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
                return (int) reminderRecordMapper.countByUserIdAndStatus(userId, status);
            } else {
                // 统计所有状态
                return (int) reminderRecordMapper.countByUserId(userId);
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
        try {
            if (reminderRecord == null || channel == null) {
                log.warn("发送提醒参数无效: reminderRecord={}, channel={}", reminderRecord, channel);
                return false;
            }

            String content = generateReminderContent(reminderRecord);
            
            // 根据渠道类型发送提醒
            ReminderRecord.ReminderChannel channelType = ReminderRecord.ReminderChannel.fromCode(channel);
            
            switch (channelType) {
                case IN_APP:
                    // 发送站内信
                    return sendInAppNotification(reminderRecord, content);
                case PUSH:
                    // 发送推送通知
                    return sendPushNotification(reminderRecord, content);
                case SMS:
                    // 发送短信
                    return sendSmsNotification(reminderRecord, content);
                default:
                    log.warn("不支持的提醒渠道: {}", channel);
                    return false;
            }
            
        } catch (Exception e) {
            log.error("根据渠道发送提醒失败: reminderId={}, channel={}", 
                reminderRecord != null ? reminderRecord.getId() : null, channel, e);
            return false;
        }
    }

    /**
     * 发送站内信通知
     */
    private boolean sendInAppNotification(ReminderRecord reminder, String content) {
        try {
            // 这里应该调用站内信服务
            log.debug("发送站内信通知: userId={}, content={}", reminder.getUserId(), content);
            return true; // 模拟发送成功
        } catch (Exception e) {
            log.error("发送站内信通知失败: reminderId={}", reminder.getId(), e);
            return false;
        }
    }

    /**
     * 发送推送通知
     */
    private boolean sendPushNotification(ReminderRecord reminder, String content) {
        try {
            // 这里应该调用推送服务
            log.debug("发送推送通知: userId={}, content={}", reminder.getUserId(), content);
            return true; // 模拟发送成功
        } catch (Exception e) {
            log.error("发送推送通知失败: reminderId={}", reminder.getId(), e);
            return false;
        }
    }

    /**
     * 发送短信通知
     */
    private boolean sendSmsNotification(ReminderRecord reminder, String content) {
        try {
            // 这里应该调用短信服务
            log.debug("发送短信通知: userId={}, content={}", reminder.getUserId(), content);
            return true; // 模拟发送成功
        } catch (Exception e) {
            log.error("发送短信通知失败: reminderId={}", reminder.getId(), e);
            return false;
        }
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
                String tableName = "reminder_record_" + Math.abs(userId.hashCode() % 16);
                reminders = reminderRecordMapper.selectByUserIdAndStatusFromShard(tableName, userId, status);
            } else {
                // 查询所有状态
                String tableName = "reminder_record_" + Math.abs(userId.hashCode() % 16);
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
            
            Date failedTime = new Date();
            
            // 更新状态和失败时间
            int result = reminderRecordMapper.updateStatus(reminderId, 
                ReminderRecord.ReminderStatus.FAILED.getCode(), failedTime, failedTime);
            
            if (result > 0) {
                log.debug("标记提醒为失败状态成功: reminderId={}", reminderId);
                return true;
            } else {
                log.warn("标记提醒为失败状态失败，可能记录不存在: reminderId={}", reminderId);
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
            
            if (sentTime == null) {
                sentTime = new Date();
            }
            
            // 更新状态和发送时间
            int result = reminderRecordMapper.updateStatus(reminderId, 
                ReminderRecord.ReminderStatus.SENT.getCode(), sentTime, new Date());
            
            if (result > 0) {
                log.debug("标记提醒为已发送状态成功: reminderId={}", reminderId);
                return true;
            } else {
                log.warn("标记提醒为已发送状态失败，可能记录不存在: reminderId={}", reminderId);
                return false;
            }
            
        } catch (Exception e) {
            log.error("标记提醒为已发送状态异常: reminderId={}", reminderId, e);
            return false;
        }
    }

    @Override
    public int batchSendReminders(List<String> reminderIds) {
        try {
            if (CollectionUtils.isEmpty(reminderIds)) {
                log.warn("批量发送提醒参数无效: reminderIds为空");
                return 0;
            }
            
            int successCount = 0;
            Date sendTime = new Date();
            
            for (String reminderId : reminderIds) {
                try {
                    // 查询提醒记录（通过主键自动查找分片）
                    ReminderRecord reminder = reminderRecordMapper.selectById(reminderId);
                    if (reminder == null) {
                        log.warn("提醒记录不存在: reminderId={}", reminderId);
                        continue;
                    }
                    
                    // 生成提醒内容并发送
                    String content = generateReminderContent(reminder);
                    boolean sent = sendNotification(reminderId, reminder.getUserId(), content);
                    
                    if (sent) {
                        // 更新为已发送状态
                        boolean updated = markReminderAsSent(reminderId, sendTime);
                        if (updated) {
                            successCount++;
                            log.debug("批量发送提醒成功: reminderId={}", reminderId);
                        }
                    } else {
                        // 更新为失败状态
                        markReminderAsFailed(reminderId);
                        log.warn("批量发送提醒失败: reminderId={}", reminderId);
                    }
                } catch (Exception e) {
                    log.error("批量发送单个提醒异常: reminderId={}", reminderId, e);
                    // 标记为失败状态
                    try {
                        markReminderAsFailed(reminderId);
                    } catch (Exception markException) {
                        log.error("标记提醒失败状态异常: reminderId={}", reminderId, markException);
                    }
                }
            }
            
            log.info("批量发送提醒完成: 总数={}, 成功={}", reminderIds.size(), successCount);
            return successCount;
            
        } catch (Exception e) {
            log.error("批量发送提醒异常: reminderIds.size={}", reminderIds != null ? reminderIds.size() : 0, e);
            return 0;
        }
    }

    @Override
    public boolean sendReminder(String reminderId) {
        try {
            if (!StringUtils.hasText(reminderId)) {
                log.warn("发送提醒参数无效: reminderId={}", reminderId);
                return false;
            }
            
            // 查询提醒记录（通过主键自动查找分片）
            ReminderRecord reminder = reminderRecordMapper.selectById(reminderId);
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
        try {
            if (limit <= 0) {
                limit = 100; // 默认处理100条
            }
            
            // 获取待发送的提醒记录，限制数量
            List<ReminderRecord> pendingReminders = getPendingReminders();
            if (CollectionUtils.isEmpty(pendingReminders)) {
                log.debug("没有待发送的提醒记录");
                return 0;
            }
            
            // 限制处理数量
            if (pendingReminders.size() > limit) {
                pendingReminders = pendingReminders.subList(0, limit);
            }
            
            int successCount = 0;
            Date processTime = new Date();

            for (ReminderRecord reminder : pendingReminders) {
                try {
                    String content = generateReminderContent(reminder);
                    boolean sent = sendNotification(reminder.getId(), reminder.getUserId(), content);
                    
                    if (sent) {
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.SENT.getCode(), processTime);
                        successCount++;
                        log.debug("带限制处理提醒发送成功，提醒ID: {}, 用户ID: {}", reminder.getId(), reminder.getUserId());
                    } else {
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.FAILED.getCode(), processTime);
                        log.warn("带限制处理提醒发送失败，提醒ID: {}, 用户ID: {}", reminder.getId(), reminder.getUserId());
                    }
                } catch (Exception e) {
                    log.error("带限制处理单个提醒异常，提醒ID: {}", reminder.getId(), e);
                    try {
                        updateReminderStatus(reminder.getId(), ReminderRecord.ReminderStatus.FAILED.getCode(), processTime);
                    } catch (Exception updateException) {
                        log.error("更新提醒状态异常", updateException);
                    }
                }
            }

            log.info("带限制批量处理待发送提醒完成，限制数量: {}, 实际处理: {}, 成功: {}", 
                    limit, pendingReminders.size(), successCount);
            return successCount;
            
        } catch (Exception e) {
            log.error("带限制处理待发送提醒异常，限制数量: {}", limit, e);
            return 0;
        }
    }

    @Override
    public String createTaskReminder(String taskId, String userId, Integer reminderType, Date scheduledTime) {
        try {
            if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId) || 
                reminderType == null || scheduledTime == null) {
                log.warn("创建任务提醒参数无效: taskId={}, userId={}, reminderType={}, scheduledTime={}", 
                        taskId, userId, reminderType, scheduledTime);
                return null;
            }

            // 转换为枚举类型并选择默认渠道
            ReminderRecord.ReminderType type = ReminderRecord.ReminderType.fromCode(reminderType);
            ReminderRecord.ReminderChannel channel;
            
            // 根据提醒类型选择合适的渠道
            switch (type) {
                case IMMEDIATE:
                    channel = ReminderRecord.ReminderChannel.IN_APP;
                    break;
                case URGENT:
                    channel = ReminderRecord.ReminderChannel.PUSH;
                    break;
                default:
                    channel = ReminderRecord.ReminderChannel.IN_APP;
                    break;
            }

            // 调用现有的创建提醒记录方法
            String reminderId = createReminderRecord(taskId, userId, type, channel, scheduledTime);
            
            if (StringUtils.hasText(reminderId)) {
                log.info("创建任务提醒成功: taskId={}, userId={}, reminderType={}, reminderId={}", 
                        taskId, userId, reminderType, reminderId);
            } else {
                log.error("创建任务提醒失败: taskId={}, userId={}, reminderType={}", taskId, userId, reminderType);
            }
            
            return reminderId;
            
        } catch (Exception e) {
            log.error("创建任务提醒异常: taskId={}, userId={}, reminderType={}", taskId, userId, reminderType, e);
            return null;
        }
    }
} 