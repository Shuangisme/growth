package com.growth.growth.task;

import com.growth.growth.listener.UserPointsChangeListener;
import com.growth.growth.mapper.UserLevelMapper;
import com.growth.growth.model.po.UserLevel;
import com.growth.growth.model.po.UserPointsSummary;
import com.growth.growth.util.ShardingUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 积分监控定时任务 - 替代Canal的轮询方案
 * 定期检查用户积分变更并触发相应业务逻辑
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class PointsMonitorTask {

    @Autowired
    private UserLevelMapper userLevelMapper;

    @Autowired
    private UserPointsChangeListener pointsChangeListener;

    /**
     * 用户积分快照缓存
     * key: userId, value: 上次记录的积分
     */
    private final Map<String, Long> pointsSnapshot = new ConcurrentHashMap<>();

    /**
     * 监控用户积分变更 - 每30秒执行一次
     */
    @Scheduled(fixedRate = 30000)
    public void monitorPointsChanges() {
        try {
            log.debug("开始监控用户积分变更...");
            
            // 获取最近更新的用户积分记录
            Date fiveMinutesAgo = new Date(System.currentTimeMillis() - 5 * 60 * 1000);
            
            String[] tableNames = ShardingUtil.getAllUserLevelTableNames();
            
            for (String tableName : tableNames) {
                try {
                    List<UserLevel> recentUpdatedUsers = userLevelMapper.selectRecentlyUpdatedFromShard(
                        tableName, fiveMinutesAgo);
                    
                    if (!CollectionUtils.isEmpty(recentUpdatedUsers)) {
                        processPointsChanges(recentUpdatedUsers);
                    }
                } catch (Exception e) {
                    log.error("监控分片积分变更异常: tableName={}", tableName, e);
                }
            }
            
        } catch (Exception e) {
            log.error("监控积分变更异常", e);
        }
    }

    /**
     * 处理积分变更
     * @param userLevels 用户等级记录列表
     */
    private void processPointsChanges(List<UserLevel> userLevels) {
        for (UserLevel userLevel : userLevels) {
            try {
                String userId = userLevel.getUserId();
                Long currentPoints = userLevel.getTotalPoints() != null ? userLevel.getTotalPoints().longValue() : 0L;
                
                // 获取上次记录的积分
                Long previousPoints = pointsSnapshot.get(userId);
                
                if (previousPoints == null) {
                    // 第一次记录，直接保存快照
                    pointsSnapshot.put(userId, currentPoints);
                    continue;
                }
                
                // 检查积分是否有变化
                if (!currentPoints.equals(previousPoints)) {
                    log.info("检测到用户积分变更: userId={}, old={}, new={}", 
                            userId, previousPoints, currentPoints);
                    
                    // 触发积分变更处理
                    pointsChangeListener.handlePointsChange(userId, previousPoints, currentPoints, 
                            "积分变更监控");
                    
                    // 更新快照
                    pointsSnapshot.put(userId, currentPoints);
                }
                
            } catch (Exception e) {
                log.error("处理用户积分变更异常: userId={}", userLevel.getUserId(), e);
            }
        }
    }

    /**
     * 清理过期的积分快照 - 每小时执行一次
     */
    @Scheduled(fixedRate = 3600000)
    public void cleanupPointsSnapshot() {
        try {
            // 保留最近活跃的用户快照，清理其他
            if (pointsSnapshot.size() > 10000) {
                log.info("清理积分快照缓存，当前大小: {}", pointsSnapshot.size());
                // 可以实现更复杂的清理策略，这里简单地清理一半
                Map<String, Long> activeUsers = new HashMap<>();
                int keepCount = 0;
                for (Map.Entry<String, Long> entry : pointsSnapshot.entrySet()) {
                    if (keepCount < 5000) {
                        activeUsers.put(entry.getKey(), entry.getValue());
                        keepCount++;
                    } else {
                        break;
                    }
                }
                pointsSnapshot.clear();
                pointsSnapshot.putAll(activeUsers);
                log.info("积分快照缓存清理完成，当前大小: {}", pointsSnapshot.size());
            }
        } catch (Exception e) {
            log.error("清理积分快照异常", e);
        }
    }

    /**
     * 手动触发全量积分同步 - 每天凌晨2点执行
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void fullPointsSync() {
        try {
            log.info("开始全量积分同步...");
            
            // 清空快照，重新建立
            pointsSnapshot.clear();
            
            String[] tableNames = ShardingUtil.getAllUserLevelTableNames();
            int totalSynced = 0;
            
            for (String tableName : tableNames) {
                try {
                    List<UserLevel> allUsers = userLevelMapper.selectAllFromShard(tableName);
                    
                    if (!CollectionUtils.isEmpty(allUsers)) {
                        for (UserLevel userLevel : allUsers) {
                            Long totalPoints = userLevel.getTotalPoints() != null ? userLevel.getTotalPoints().longValue() : 0L;
                            pointsSnapshot.put(userLevel.getUserId(), totalPoints);
                            totalSynced++;
                        }
                    }
                } catch (Exception e) {
                    log.error("全量同步分片数据异常: tableName={}", tableName, e);
                }
            }
            
            log.info("全量积分同步完成，同步用户数: {}", totalSynced);
            
        } catch (Exception e) {
            log.error("全量积分同步异常", e);
        }
    }

    /**
     * 获取当前监控的用户数量
     * @return 监控用户数量
     */
    public int getMonitoredUserCount() {
        return pointsSnapshot.size();
    }

    /**
     * 手动添加用户到监控
     * @param userId 用户ID
     * @param points 当前积分
     */
    public void addUserToMonitor(String userId, Long points) {
        if (userId != null && points != null) {
            pointsSnapshot.put(userId, points);
            log.debug("添加用户到积分监控: userId={}, points={}", userId, points);
        }
    }

    /**
     * 移除用户监控
     * @param userId 用户ID
     */
    public void removeUserFromMonitor(String userId) {
        if (userId != null) {
            pointsSnapshot.remove(userId);
            log.debug("移除用户积分监控: userId={}", userId);
        }
    }
} 