package com.growth.growth.controller;

import com.growth.growth.model.po.UserLevel;
import com.growth.growth.service.UserLevelService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户等级管理控制器 - 核心接口
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@RestController
@RequestMapping("/api/user-level")
public class UserLevelController {

    @Autowired
    private UserLevelService userLevelService;

    /**
     * 查询用户等级信息 - 核心接口
     */
    @GetMapping("/info/{userId}")
    public Map<String, Object> getUserLevelInfo(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            UserLevel userLevel = userLevelService.getUserLevel(userId);
            
            if (userLevel != null) {
                result.put("success", true);
                result.put("data", userLevel);
                
                // 添加下一等级所需积分
                Integer nextLevelPoints = userLevelService.getNextLevelPoints(userId);
                Map<String, Object> additionalInfo = new HashMap<>();
                additionalInfo.put("nextLevelPoints", nextLevelPoints);
                additionalInfo.put("pointsToNext", (nextLevelPoints != null && userLevel.getTotalPoints() != null) ? 
                    nextLevelPoints - userLevel.getTotalPoints() : null);
                result.put("additional", additionalInfo);
                
            } else {
                result.put("success", false);
                result.put("message", "用户等级信息不存在");
            }
            
        } catch (Exception e) {
            log.error("查询用户等级信息失败: userId={}", userId, e);
            result.put("success", false);
            result.put("message", "查询失败：" + e.getMessage());
        }
        
        return result;
    }

    /**
     * 检查用户升级资格 - 核心接口
     */
    @GetMapping("/check-upgrade/{userId}")
    public Map<String, Object> checkUpgradeEligibility(@PathVariable String userId, 
                                                       @RequestParam Integer newPoints) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            Map<String, Object> upgradeInfo = userLevelService.checkUpgradeEligibility(userId, newPoints);
            result.put("success", true);
            result.put("data", upgradeInfo);
            
        } catch (Exception e) {
            log.error("检查用户升级资格失败: userId={}, newPoints={}", userId, newPoints, e);
            result.put("success", false);
            result.put("message", "检查失败：" + e.getMessage());
        }
        
        return result;
    }
} 