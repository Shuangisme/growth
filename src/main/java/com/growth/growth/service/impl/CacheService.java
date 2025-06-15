package com.growth.growth.service.impl;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 多级缓存服务 - 本地缓存+Redis缓存
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class CacheService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    // 用户等级信息：本地缓存5分钟
    private final Cache<String, Object> userLevelLocalCache = CacheBuilder.newBuilder()
            .maximumSize(10000)
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .recordStats()
            .build();

    // 系统配置信息：本地缓存30分钟
    private final Cache<String, Object> configLocalCache = CacheBuilder.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .recordStats()
            .build();

    /**
     * 获取用户等级信息（多级缓存）
     * 本地缓存5分钟，Redis缓存1小时
     */
    public Object getUserLevelFromCache(String key) {
        try {
            // 1. 先从本地缓存获取
            Object value = userLevelLocalCache.getIfPresent(key);
            if (value != null) {
                log.debug("用户等级本地缓存命中: {}", key);
                return value;
            }

            // 2. 本地缓存未命中，从Redis获取
            value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                // 放入本地缓存
                userLevelLocalCache.put(key, value);
                log.debug("用户等级Redis缓存命中: {}", key);
                return value;
            }

            log.debug("用户等级缓存未命中: {}", key);
            return null;
        } catch (Exception e) {
            log.error("获取用户等级缓存异常: {}", key, e);
            return null;
        }
    }

    /**
     * 设置用户等级信息到多级缓存
     */
    public void setUserLevelToCache(String key, Object value) {
        try {
            // 设置到本地缓存（5分钟）
            userLevelLocalCache.put(key, value);
            
            // 设置到Redis缓存（1小时）
            redisTemplate.opsForValue().set(key, value, 1, TimeUnit.HOURS);
            
            log.debug("用户等级信息已设置到多级缓存: {}", key);
        } catch (Exception e) {
            log.error("设置用户等级缓存异常: {}", key, e);
        }
    }

    /**
     * 获取系统配置信息（多级缓存）
     * 本地缓存30分钟，Redis缓存6小时
     */
    public Object getConfigFromCache(String key) {
        try {
            // 1. 先从本地缓存获取
            Object value = configLocalCache.getIfPresent(key);
            if (value != null) {
                log.debug("系统配置本地缓存命中: {}", key);
                return value;
            }

            // 2. 本地缓存未命中，从Redis获取
            value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                // 放入本地缓存
                configLocalCache.put(key, value);
                log.debug("系统配置Redis缓存命中: {}", key);
                return value;
            }

            log.debug("系统配置缓存未命中: {}", key);
            return null;
        } catch (Exception e) {
            log.error("获取系统配置缓存异常: {}", key, e);
            return null;
        }
    }

    /**
     * 设置系统配置信息到多级缓存
     */
    public void setConfigToCache(String key, Object value) {
        try {
            // 设置到本地缓存（30分钟）
            configLocalCache.put(key, value);
            
            // 设置到Redis缓存（6小时）
            redisTemplate.opsForValue().set(key, value, 6, TimeUnit.HOURS);
            
            log.debug("系统配置信息已设置到多级缓存: {}", key);
        } catch (Exception e) {
            log.error("设置系统配置缓存异常: {}", key, e);
        }
    }

    /**
     * 清除用户等级缓存
     */
    public void evictUserLevelCache(String key) {
        try {
            userLevelLocalCache.invalidate(key);
            redisTemplate.delete(key);
            log.debug("已清除用户等级缓存: {}", key);
        } catch (Exception e) {
            log.error("清除用户等级缓存异常: {}", key, e);
        }
    }

    /**
     * 清除系统配置缓存
     */
    public void evictConfigCache(String key) {
        try {
            configLocalCache.invalidate(key);
            redisTemplate.delete(key);
            log.debug("已清除系统配置缓存: {}", key);
        } catch (Exception e) {
            log.error("清除系统配置缓存异常: {}", key, e);
        }
    }

    /**
     * 清空所有本地缓存
     */
    public void clearAllLocalCache() {
        try {
            userLevelLocalCache.invalidateAll();
            configLocalCache.invalidateAll();
            log.info("已清空所有本地缓存");
        } catch (Exception e) {
            log.error("清空本地缓存异常", e);
        }
    }

    /**
     * 获取缓存统计信息
     */
    public String getCacheStats() {
        try {
            StringBuilder stats = new StringBuilder();
            stats.append("用户等级本地缓存: ");
            stats.append("大小=").append(userLevelLocalCache.size());
            stats.append(", 命中率=").append(String.format("%.2f%%", userLevelLocalCache.stats().hitRate() * 100));
            stats.append("\n");
            
            stats.append("系统配置本地缓存: ");
            stats.append("大小=").append(configLocalCache.size());
            stats.append(", 命中率=").append(String.format("%.2f%%", configLocalCache.stats().hitRate() * 100));
            
            return stats.toString();
        } catch (Exception e) {
            log.error("获取缓存统计信息异常", e);
            return "缓存统计信息获取失败";
        }
    }
} 