package com.growth.growth.controller;

import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.service.GrowthGiftTaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 成长礼控制器 - 核心接口
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@RestController
@RequestMapping("/api/growth/gift")
public class GrowthGiftController {

    @Autowired
    private GrowthGiftTaskService growthGiftTaskService;

    /**
     * 获取用户的成长礼任务列表 - 核心接口
     */
    @GetMapping("/tasks")
    public ResponseEntity<Map<String, Object>> getUserGiftTasks(
            @RequestParam String userId,
            @RequestParam(required = false) Integer status) {
        
        Map<String, Object> result = new HashMap<>();
        
        if (!StringUtils.hasText(userId)) {
            result.put("success", false);
            result.put("message", "用户ID不能为空");
            return ResponseEntity.badRequest().body(result);
        }

        try {
            List<GrowthGiftTask> tasks;
            if (status != null) {
                tasks = growthGiftTaskService.getTasksByUserIdAndStatus(userId, status);
            } else {
                tasks = growthGiftTaskService.getTasksByUserId(userId);
            }

            result.put("success", true);
            result.put("data", tasks);
            result.put("count", tasks != null ? tasks.size() : 0);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("获取用户成长礼任务异常，用户ID: {}", userId, e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * 获取指定成长礼任务详情 - 核心接口
     */
    @GetMapping("/task/{taskId}")
    public ResponseEntity<Map<String, Object>> getGiftTaskDetail(@PathVariable String taskId) {
        Map<String, Object> result = new HashMap<>();
        
        if (!StringUtils.hasText(taskId)) {
            result.put("success", false);
            result.put("message", "任务ID不能为空");
            return ResponseEntity.badRequest().body(result);
        }

        try {
            GrowthGiftTask task = growthGiftTaskService.getTaskById(taskId);
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务不存在");
                return ResponseEntity.notFound().build();
            }

            result.put("success", true);
            result.put("data", task);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("获取成长礼任务详情异常，任务ID: {}", taskId, e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * 领取成长礼 - 核心接口
     */
    @PostMapping("/claim")
    public ResponseEntity<Map<String, Object>> claimGift(
            @RequestParam String taskId,
            @RequestParam String userId) {
        
        Map<String, Object> result = new HashMap<>();
        
        if (!StringUtils.hasText(taskId) || !StringUtils.hasText(userId)) {
            result.put("success", false);
            result.put("message", "任务ID和用户ID不能为空");
            return ResponseEntity.badRequest().body(result);
        }

        try {
            boolean success = growthGiftTaskService.claimGift(taskId, userId);
            
            result.put("success", success);
            if (success) {
                result.put("message", "成长礼领取成功");
            } else {
                result.put("message", "成长礼领取失败，请检查任务状态");
            }
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("领取成长礼异常，任务ID: {}, 用户ID: {}", taskId, userId, e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * 检查用户是否有未领取的成长礼 - 核心接口
     */
    @GetMapping("/check-unclaimed")
    public ResponseEntity<Map<String, Object>> checkUnclaimedGifts(@RequestParam String userId) {
        Map<String, Object> result = new HashMap<>();
        
        if (!StringUtils.hasText(userId)) {
            result.put("success", false);
            result.put("message", "用户ID不能为空");
            return ResponseEntity.badRequest().body(result);
        }

        try {
            boolean hasUnclaimed = growthGiftTaskService.hasUnclaimedGifts(userId);
            GrowthGiftTask latestTask = null;
            
            if (hasUnclaimed) {
                latestTask = growthGiftTaskService.getLatestUnclaimedTask(userId);
            }

            result.put("success", true);
            result.put("hasUnclaimed", hasUnclaimed);
            result.put("latestTask", latestTask);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("检查用户未领取成长礼异常，用户ID: {}", userId, e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }
} 