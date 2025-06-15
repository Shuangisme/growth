package com.growth.growth.listener;

import com.growth.growth.service.UserLevelService;
import com.growth.growth.service.GrowthGiftTaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 用户积分变更监听器 - 替代Canal的解决方案
 * 通过应用层事件监听来处理积分变更
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class UserPointsChangeListener {

    @Autowired
    private UserLevelService userLevelService;

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    /**
     * 处理用户积分变更事件
     * @param userId 用户ID
     * @param oldPoints 原积分
     * @param newPoints 新积分
     * @param changeReason 变更原因
     */
    public void handlePointsChange(String userId, Long oldPoints, Long newPoints, String changeReason) {
        if (userId == null || newPoints == null) {
            log.warn("积分变更参数无效: userId={}, newPoints={}", userId, newPoints);
            return;
        }

        try {
            log.info("处理用户积分变更: userId={}, oldPoints={}, newPoints={}, reason={}", 
                    userId, oldPoints, newPoints, changeReason);

            // 检查是否升级
            boolean levelChanged = userLevelService.checkAndUpdateUserLevel(userId, newPoints);
            
            if (levelChanged) {
                log.info("用户升级成功，触发成长礼创建: userId={}", userId);
                // 升级后自动创建成长礼任务在UserLevelService中已处理
            }
        } catch (Exception e) {
            log.error("处理积分变更异常: userId={}, newPoints={}", userId, newPoints, e);
        }
    }

    /**
     * 处理用户积分增加事件
     * @param userId 用户ID  
     * @param pointsAdded 增加的积分
     * @param source 积分来源
     */
    public void handlePointsAdd(String userId, Long pointsAdded, String source) {
        if (userId == null || pointsAdded == null || pointsAdded <= 0) {
            log.warn("积分增加参数无效: userId={}, pointsAdded={}", userId, pointsAdded);
            return;
        }

        try {
            // 获取当前积分
            Long currentPoints = userLevelService.getUserTotalPoints(userId);
            if (currentPoints == null) {
                currentPoints = 0L;
            }
            
            Long newTotalPoints = currentPoints + pointsAdded;
            
            log.info("用户积分增加: userId={}, added={}, total={}, source={}", 
                    userId, pointsAdded, newTotalPoints, source);
                    
            handlePointsChange(userId, currentPoints, newTotalPoints, "积分增加: " + source);
        } catch (Exception e) {
            log.error("处理积分增加异常: userId={}, pointsAdded={}", userId, pointsAdded, e);
        }
    }

    /**
     * 处理用户积分减少事件
     * @param userId 用户ID
     * @param pointsDeducted 减少的积分
     * @param reason 减少原因
     */
    public void handlePointsDeduct(String userId, Long pointsDeducted, String reason) {
        if (userId == null || pointsDeducted == null || pointsDeducted <= 0) {
            log.warn("积分减少参数无效: userId={}, pointsDeducted={}", userId, pointsDeducted);
            return;
        }

        try {
            // 获取当前积分
            Long currentPoints = userLevelService.getUserTotalPoints(userId);
            if (currentPoints == null) {
                currentPoints = 0L;
            }
            
            Long newTotalPoints = Math.max(0L, currentPoints - pointsDeducted);
            
            log.info("用户积分减少: userId={}, deducted={}, total={}, reason={}", 
                    userId, pointsDeducted, newTotalPoints, reason);
                    
            handlePointsChange(userId, currentPoints, newTotalPoints, "积分减少: " + reason);
        } catch (Exception e) {
            log.error("处理积分减少异常: userId={}, pointsDeducted={}", userId, pointsDeducted, e);
        }
    }
} 