package com.growth.growth.controller;

import com.growth.growth.model.po.LevelConfig;
import com.growth.growth.service.LevelConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 等级配置控制器 - 核心接口
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@RestController
@RequestMapping("/api/growth/level")
public class LevelConfigController {

    @Autowired
    private LevelConfigService levelConfigService;

    /**
     * 获取所有启用的等级配置 - 核心接口
     */
    @GetMapping("/configs")
    public ResponseEntity<Map<String, Object>> getAllEnabledConfigs() {
        Map<String, Object> result = new HashMap<>();
        
        try {
            List<LevelConfig> configs = levelConfigService.getAllEnabledConfigs();
            
            result.put("success", true);
            result.put("data", configs);
            result.put("count", configs != null ? configs.size() : 0);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("获取启用等级配置异常", e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * 获取指定等级的配置 - 核心接口
     */
    @GetMapping("/config/{level}")
    public ResponseEntity<Map<String, Object>> getConfigByLevel(@PathVariable Integer level) {
        Map<String, Object> result = new HashMap<>();
        
        if (level == null || level < 1) {
            result.put("success", false);
            result.put("message", "等级参数无效");
            return ResponseEntity.badRequest().body(result);
        }

        try {
            LevelConfig config = levelConfigService.getConfigByLevel(level);
            if (config == null) {
                result.put("success", false);
                result.put("message", "等级配置不存在");
                return ResponseEntity.notFound().build();
            }

            result.put("success", true);
            result.put("data", config);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("获取等级配置异常，等级: {}", level, e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * 根据成长值计算用户等级 - 核心接口
     */
    @GetMapping("/calculate")
    public ResponseEntity<Map<String, Object>> calculateUserLevel(@RequestParam Integer totalPoints) {
        Map<String, Object> result = new HashMap<>();
        
        if (totalPoints == null || totalPoints < 0) {
            result.put("success", false);
            result.put("message", "成长值参数无效");
            return ResponseEntity.badRequest().body(result);
        }

        try {
            LevelConfig config = levelConfigService.getConfigByTotalPoints(totalPoints);
            
            result.put("success", true);
            result.put("data", config);
            result.put("totalPoints", totalPoints);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("计算用户等级异常，成长值: {}", totalPoints, e);
            result.put("success", false);
            result.put("message", "系统异常");
            return ResponseEntity.internalServerError().body(result);
        }
    }
} 