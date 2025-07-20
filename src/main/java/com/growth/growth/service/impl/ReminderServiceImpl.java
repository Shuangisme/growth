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
import com.growth.growth.mapper.GrowthGiftTaskMapper;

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

    @Autowired
    private GrowthGiftTaskMapper growthGiftTaskMapper;

    @Value("${growth.reminder.first-delay-days:3}")
    private int firstDelayDays;

    @Value("${growth.reminder.second-delay-days:7}")
    private int secondDelayDays;

    @Value("${growth.reminder.final-delay-days:1}")
    private int finalDelayDays;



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
            
            String reminderId = createReminderRecord(taskId, userId, reminderStage, reminderType, reminderChannel, reminderTime);
            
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
    public boolean cancelTaskReminders(String taskId, String userId) {
        if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId)) {
            log.warn("取消任务提醒参数无效: taskId={}, userId={}", taskId, userId);
            return false;
        }

        try {
            log.info("开始取消任务的所有提醒: taskId={}, userId={}", taskId, userId);
            
            // 1. 通过taskId和userId获取任务信息
            GrowthGiftTask task = growthGiftTaskService.getTaskById(userId, taskId);
            if (task == null) {
                log.warn("任务不存在，无法取消提醒: taskId={}", taskId);
                return false;
            }
            
            // 验证userId是否匹配
            if (!userId.equals(task.getUserId())) {
                log.error("用户ID不匹配: taskId={}, 参数userId={}, 任务userId={}", taskId, userId, task.getUserId());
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
            log.error("取消任务提醒异常: taskId={}, userId={}", taskId, userId, e);
            return false;
        }
    }

    @Override
    public List<ReminderRecord> getRemindersByTaskId(String taskId, String userId) {
        if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId)) {
            log.warn("查询任务提醒记录参数无效: taskId={}, userId={}", taskId, userId);
            return new ArrayList<>();
        }

        try {
            // 1. 通过taskId和userId获取任务信息
            GrowthGiftTask task = growthGiftTaskService.getTaskById(userId, taskId);
            if (task == null) {
                log.warn("任务不存在，无法查询提醒记录: taskId={}", taskId);
                return new ArrayList<>();
            }
            
            // 验证userId是否匹配
            if (!userId.equals(task.getUserId())) {
                log.error("用户ID不匹配: taskId={}, 参数userId={}, 任务userId={}", taskId, userId, task.getUserId());
                return new ArrayList<>();
            }

            // 2. 计算用户对应的分片表，只查询该分片
            String tableName = calculateReminderTableName(userId);
            List<ReminderRecord> reminders = reminderRecordMapper.selectByTaskIdFromShard(tableName, taskId);
            
            log.debug("查询任务提醒记录完成: taskId={}, userId={}, shard={}, 记录数={}", 
                    taskId, userId, tableName, reminders.size());
            
            return reminders != null ? reminders : new ArrayList<>();
            
        } catch (Exception e) {
            log.error("查询任务提醒记录异常: taskId={}, userId={}", taskId, userId, e);
            return new ArrayList<>();
        }
    }


    /**
     * 创建提醒记录
     */
    private String createReminderRecord(String taskId, String userId,
                                       int reminderStage,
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
            record.setReminderStage(reminderStage);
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
    public List<ReminderRecord> getTaskReminders(String taskId) {
        // 由于无法从taskId直接获取userId，这里需要遍历分片查找
        for (int shardIndex = 0; shardIndex < 16; shardIndex++) {
            String tableName = "growth_gift_task_" + shardIndex;
            GrowthGiftTask task = growthGiftTaskMapper.selectByPrimaryKeyFromShard(tableName, taskId);
            if (task != null) {
                String userId = task.getUserId();
                if (StringUtils.hasText(userId)) {
                    return getRemindersByTaskId(taskId, userId);
                }
            }
        }
        log.warn("未找到任务对应的用户ID: taskId={}", taskId);
        return new ArrayList<>();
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
            // 由于无法从taskId直接获取userId，这里需要遍历分片查找
            // 这是一个性能问题，但在当前架构下是必要的
            for (int shardIndex = 0; shardIndex < 16; shardIndex++) {
                String tableName = "growth_gift_task_" + shardIndex;
                GrowthGiftTask task = growthGiftTaskMapper.selectByPrimaryKeyFromShard(tableName, taskId);
                if (task != null) {
                    String userId = task.getUserId();
                    if (StringUtils.hasText(userId)) {
                        // 2. 计算用户对应的分片表，只查询该分片
                        String reminderTableName = calculateReminderTableName(userId);
                        List<ReminderRecord> reminders = reminderRecordMapper.selectByTaskIdAndStatusFromShard(
                            reminderTableName, taskId, status);
                        
                        log.debug("查询任务状态提醒记录完成: taskId={}, userId={}, shard={}, status={}, 记录数={}", 
                                taskId, userId, reminderTableName, status, reminders.size());
                        
                        return reminders != null ? reminders : new ArrayList<>();
                    }
                }
            }
            
            log.warn("任务不存在，无法查询提醒记录: taskId={}", taskId);
            return new ArrayList<>();
            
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

}