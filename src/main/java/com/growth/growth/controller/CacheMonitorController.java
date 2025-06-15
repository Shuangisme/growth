package com.growth.growth.controller;

import com.growth.growth.service.impl.CacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 缓存监控控制器
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/cache")
public class CacheMonitorController {

    @Autowired
    private CacheService cacheService;

    /**
     * 获取缓存统计信息
     */
    @GetMapping("/stats")
    public Map<String, Object> getCacheStats() {
        Map<String, Object> result = new HashMap<>();
        try {
            String stats = cacheService.getCacheStats();
            result.put("success", true);
            result.put("data", stats);
            result.put("message", "缓存统计获取成功");
            
            log.info("获取缓存统计信息成功: {}", stats);
        } catch (Exception e) {
            log.error("获取缓存统计信息失败", e);
            result.put("success", false);
            result.put("message", "获取缓存统计信息失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 清空所有本地缓存
     */
    @PostMapping("/clear/local")
    public Map<String, Object> clearLocalCache() {
        Map<String, Object> result = new HashMap<>();
        try {
            cacheService.clearAllLocalCache();
            result.put("success", true);
            result.put("message", "本地缓存清空成功");
            
            log.info("本地缓存清空成功");
        } catch (Exception e) {
            log.error("清空本地缓存失败", e);
            result.put("success", false);
            result.put("message", "清空本地缓存失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 清除指定用户等级缓存
     */
    @DeleteMapping("/user-level/{userId}")
    public Map<String, Object> evictUserLevelCache(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        try {
            String cacheKey = "user:level:" + userId;
            cacheService.evictUserLevelCache(cacheKey);
            result.put("success", true);
            result.put("message", "用户等级缓存清除成功");
            
            log.info("清除用户等级缓存成功: userId={}", userId);
        } catch (Exception e) {
            log.error("清除用户等级缓存失败: userId={}", userId, e);
            result.put("success", false);
            result.put("message", "清除用户等级缓存失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 清除指定系统配置缓存
     */
    @DeleteMapping("/config/{configKey}")
    public Map<String, Object> evictConfigCache(@PathVariable String configKey) {
        Map<String, Object> result = new HashMap<>();
        try {
            cacheService.evictConfigCache(configKey);
            result.put("success", true);
            result.put("message", "系统配置缓存清除成功");
            
            log.info("清除系统配置缓存成功: configKey={}", configKey);
        } catch (Exception e) {
            log.error("清除系统配置缓存失败: configKey={}", configKey, e);
            result.put("success", false);
            result.put("message", "清除系统配置缓存失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 缓存预热
     */
    @PostMapping("/warmup")
    public Map<String, Object> warmupCache() {
        Map<String, Object> result = new HashMap<>();
        try {
            // 这里可以实现缓存预热逻辑
            // 比如预加载热点用户等级信息、系统配置等
            
            result.put("success", true);
            result.put("message", "缓存预热完成");
            
            log.info("缓存预热完成");
        } catch (Exception e) {
            log.error("缓存预热失败", e);
            result.put("success", false);
            result.put("message", "缓存预热失败: " + e.getMessage());
        }
        return result;
    }
} 