package com.growth.growth.consumer;

import com.alibaba.fastjson2.JSON;
import com.growth.growth.config.GrowthMQConfig;
import com.growth.growth.model.mq.GiftReceiveMessage;
import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import com.growth.growth.service.ReminderService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 任务过期消息消费者
 * 处理任务到期后的自动过期逻辑
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
@RocketMQMessageListener(
        topic = GrowthMQConfig.Topics.TASK_EXPIRE,
        consumerGroup = "task-expire-consumer-group",
        consumeMode = org.apache.rocketmq.spring.annotation.ConsumeMode.CONCURRENTLY,
        consumeThreadMax = 4
)
public class TaskExpireConsumer implements RocketMQListener<String> {

    @Autowired
    private GrowthGiftTaskService giftTaskService;
    
    @Autowired
    private ReminderService reminderService;

    @Override
    public void onMessage(String message) {
        log.info("收到任务过期消息: {}", message);
        
        try {
            // 解析消息体
            GiftReceiveMessage expireMessage = JSON.parseObject(message, GiftReceiveMessage.class);
            if (expireMessage == null) {
                log.warn("解析任务过期消息失败: {}", message);
                return;
            }
            
            // 参数验证
            if (!validateMessage(expireMessage)) {
                log.warn("任务过期消息参数验证失败: {}", expireMessage);
                return;
            }
            
            // 处理任务过期
            processTaskExpire(expireMessage);
            
        } catch (Exception e) {
            log.error("处理任务过期消息异常: {}", e.getMessage(), e);
            // 抛出异常让RocketMQ进行重试
            throw new RuntimeException("处理任务过期消息失败", e);
        }
    }
    
    /**
     * 验证消息参数
     */
    private boolean validateMessage(GiftReceiveMessage expireMessage) {
        if (expireMessage.getTaskId() == null || expireMessage.getTaskId().trim().isEmpty()) {
            log.warn("任务过期消息缺少任务ID");
            return false;
        }
        
        if (expireMessage.getUserId() == null || expireMessage.getUserId().trim().isEmpty()) {
            log.warn("任务过期消息缺少用户ID");
            return false;
        }
        
        return true;
    }
    
    /**
     * 处理任务过期
     */
    private void processTaskExpire(GiftReceiveMessage expireMessage) {
        String taskId = expireMessage.getTaskId();
        String userId = expireMessage.getUserId();
        
        log.info("开始处理任务过期，任务ID: {}, 用户ID: {}", taskId, userId);
        
        // 1. 查询任务当前状态
        GrowthGiftTask task = giftTaskService.getTaskById(taskId);
        if (task == null) {
            log.warn("任务不存在，任务ID: {}", taskId);
            return;
        }
        
        // 2. 验证任务归属
        if (!userId.equals(task.getUserId())) {
            log.warn("任务用户不匹配，任务用户ID: {}, 消息用户ID: {}", task.getUserId(), userId);
            return;
        }
        
        // 3. 检查任务是否需要过期处理
        if (!shouldExpireTask(task)) {
            log.info("任务无需过期处理，任务ID: {}, 状态: {}", taskId, task.getTaskStatus());
            return;
        }
        
        // 4. 执行过期处理
        boolean expireResult = executeTaskExpire(task);
        
        if (expireResult) {
            log.info("任务过期处理成功，任务ID: {}, 用户ID: {}", taskId, userId);
        } else {
            log.warn("任务过期处理失败，任务ID: {}, 用户ID: {}", taskId, userId);
        }
    }
    
    /**
     * 检查任务是否需要过期处理
     */
    private boolean shouldExpireTask(GrowthGiftTask task) {
        Integer taskStatus = task.getTaskStatus();
        
        // 如果任务已经是已领取或已过期状态，不需要处理
        if (GrowthGiftTask.TaskStatus.RECEIVED.getCode().equals(taskStatus) ||
            GrowthGiftTask.TaskStatus.EXPIRED.getCode().equals(taskStatus)) {
            log.debug("任务已经是最终状态，无需过期处理，任务ID: {}, 状态: {}", task.getTaskId(), taskStatus);
            return false;
        }
        
        // 检查过期时间
        Date expireTime = task.getExpireTime();
        if (expireTime == null) {
            log.warn("任务缺少过期时间，任务ID: {}", task.getTaskId());
            return false;
        }
        
        Date currentTime = new Date();
        boolean isExpired = expireTime.before(currentTime);
        
        if (!isExpired) {
            log.debug("任务尚未到期，任务ID: {}, 过期时间: {}, 当前时间: {}", 
                    task.getTaskId(), expireTime, currentTime);
            return false;
        }
        
        return true;
    }
    
    /**
     * 执行任务过期处理
     */
    private boolean executeTaskExpire(GrowthGiftTask task) {
        String taskId = task.getTaskId();
        
        try {
            Date expireTime = new Date();
            
            // 1. 更新任务状态为已过期
            boolean updateResult = updateTaskToExpired(task, expireTime);
            if (!updateResult) {
                log.error("更新任务状态为过期失败，任务ID: {}", taskId);
                return false;
            }
            
            // 2. 记录过期日志
            recordExpireLog(task, expireTime);
            
            // 注意：不需要取消延迟消息，因为每次判断是否提醒时会检查数据库的任务状态
            log.info("任务过期处理完成，任务ID: {}", taskId);
            
            return true;
            
        } catch (Exception e) {
            log.error("执行任务过期处理异常，任务ID: {}", taskId, e);
            return false;
        }
    }
    
    /**
     * 更新任务状态为已过期
     */
    private boolean updateTaskToExpired(GrowthGiftTask task, Date expireTime) {
        try {
            task.setTaskStatus(GrowthGiftTask.TaskStatus.EXPIRED.getCode());
            task.setUpdateTime(expireTime);
            
            // 调用服务层的更新方法
            boolean result = giftTaskService.updateTask(task);
            
            if (result) {
                log.info("更新任务状态为过期成功，任务ID: {}, 过期时间: {}", task.getTaskId(), expireTime);
            } else {
                log.error("更新任务状态为过期失败，任务ID: {}", task.getTaskId());
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("更新任务状态为过期异常，任务ID: {}", task.getTaskId(), e);
            return false;
        }
    }
    
    /**
     * 记录过期日志
     */
    private void recordExpireLog(GrowthGiftTask task, Date expireTime) {
        try {
            log.info("任务过期记录：任务ID={}, 用户ID={}, 等级={}, 过期时间={}, 原过期时间={}", 
                    task.getTaskId(), 
                    task.getUserId(), 
                    task.getGiftLevel(), 
                    expireTime, 
                    task.getExpireTime());
                    
            // 这里可以记录到专门的过期日志表或者监控系统
            
        } catch (Exception e) {
            log.error("记录任务过期日志异常，任务ID: {}", task.getTaskId(), e);
        }
    }
} 