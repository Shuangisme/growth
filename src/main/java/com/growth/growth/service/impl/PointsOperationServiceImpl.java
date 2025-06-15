package com.growth.growth.service.impl;

import com.growth.growth.listener.UserPointsChangeListener;
import com.growth.growth.service.PointsOperationService;
import com.growth.growth.service.UserLevelService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 积分操作服务实现类 - 替代Canal的主动触发方案
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Service
public class PointsOperationServiceImpl implements PointsOperationService {

    @Autowired
    private UserLevelService userLevelService;

    @Autowired
    private UserPointsChangeListener pointsChangeListener;

    /**
     * 业务ID防重复缓存
     */
    private final Set<String> processedBizIds = ConcurrentHashMap.newKeySet();

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addPoints(String userId, Long points, String source, String bizId) {
        if (!StringUtils.hasText(userId) || points == null || points <= 0) {
            log.warn("增加积分参数无效: userId={}, points={}, source={}", userId, points, source);
            return false;
        }

        // 防重复检查
        if (StringUtils.hasText(bizId) && processedBizIds.contains(bizId)) {
            log.warn("重复的业务ID: bizId={}, userId={}", bizId, userId);
            return false;
        }

        try {
            // 获取当前积分
            Long currentPoints = userLevelService.getUserTotalPoints(userId);
            if (currentPoints == null) {
                currentPoints = 0L;
            }

            Long newPoints = currentPoints + points;

            // 更新积分到数据库
            boolean updated = userLevelService.updateUserPoints(userId, newPoints);
            
            if (updated) {
                // 记录业务ID
                if (StringUtils.hasText(bizId)) {
                    processedBizIds.add(bizId);
                }

                // 触发积分变更监听
                pointsChangeListener.handlePointsAdd(userId, points, source);
                
                log.info("增加用户积分成功: userId={}, added={}, total={}, source={}", 
                        userId, points, newPoints, source);
                return true;
            }
        } catch (Exception e) {
            log.error("增加用户积分异常: userId={}, points={}", userId, points, e);
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deductPoints(String userId, Long points, String reason, String bizId) {
        if (!StringUtils.hasText(userId) || points == null || points <= 0) {
            log.warn("减少积分参数无效: userId={}, points={}, reason={}", userId, points, reason);
            return false;
        }

        // 防重复检查
        if (StringUtils.hasText(bizId) && processedBizIds.contains(bizId)) {
            log.warn("重复的业务ID: bizId={}, userId={}", bizId, userId);
            return false;
        }

        try {
            // 获取当前积分
            Long currentPoints = userLevelService.getUserTotalPoints(userId);
            if (currentPoints == null) {
                currentPoints = 0L;
            }

            // 检查积分是否足够
            if (currentPoints < points) {
                log.warn("用户积分不足: userId={}, current={}, deduct={}", userId, currentPoints, points);
                return false;
            }

            Long newPoints = currentPoints - points;

            // 更新积分到数据库
            boolean updated = userLevelService.updateUserPoints(userId, newPoints);
            
            if (updated) {
                // 记录业务ID
                if (StringUtils.hasText(bizId)) {
                    processedBizIds.add(bizId);
                }

                // 触发积分变更监听
                pointsChangeListener.handlePointsDeduct(userId, points, reason);
                
                log.info("减少用户积分成功: userId={}, deducted={}, total={}, reason={}", 
                        userId, points, newPoints, reason);
                return true;
            }
        } catch (Exception e) {
            log.error("减少用户积分异常: userId={}, points={}", userId, points, e);
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setPoints(String userId, Long points, String reason) {
        if (!StringUtils.hasText(userId) || points == null || points < 0) {
            log.warn("设置积分参数无效: userId={}, points={}, reason={}", userId, points, reason);
            return false;
        }

        try {
            // 获取当前积分
            Long currentPoints = userLevelService.getUserTotalPoints(userId);
            if (currentPoints == null) {
                currentPoints = 0L;
            }

            // 更新积分到数据库
            boolean updated = userLevelService.updateUserPoints(userId, points);
            
            if (updated) {
                // 触发积分变更监听
                pointsChangeListener.handlePointsChange(userId, currentPoints, points, 
                        "积分设置: " + reason);
                
                log.info("设置用户积分成功: userId={}, old={}, new={}, reason={}", 
                        userId, currentPoints, points, reason);
                return true;
            }
        } catch (Exception e) {
            log.error("设置用户积分异常: userId={}, points={}", userId, points, e);
        }

        return false;
    }

    @Override
    public Long getUserPoints(String userId) {
        if (!StringUtils.hasText(userId)) {
            return null;
        }

        try {
            return userLevelService.getUserTotalPoints(userId);
        } catch (Exception e) {
            log.error("获取用户积分异常: userId={}", userId, e);
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchAddPoints(List<PointsOperation> operations) {
        if (CollectionUtils.isEmpty(operations)) {
            log.warn("批量增加积分操作列表为空");
            return 0;
        }

        int successCount = 0;
        for (PointsOperation operation : operations) {
            try {
                boolean success = addPoints(operation.getUserId(), operation.getPoints(), 
                        operation.getSource(), operation.getBizId());
                if (success) {
                    successCount++;
                }
            } catch (Exception e) {
                log.error("批量增加积分操作异常: userId={}, points={}", 
                        operation.getUserId(), operation.getPoints(), e);
            }
        }

        log.info("批量增加积分完成: 总数={}, 成功数={}", operations.size(), successCount);
        return successCount;
    }

    /**
     * 清理过期的业务ID缓存
     */
    public void cleanupBizIdCache() {
        // 简单的清理策略：当缓存大小超过10000时，清空缓存
        if (processedBizIds.size() > 10000) {
            processedBizIds.clear();
            log.info("清理业务ID缓存，清理数量: 10000+");
        }
    }

    /**
     * 获取已处理的业务ID数量
     * @return 已处理业务ID数量
     */
    public int getProcessedBizIdCount() {
        return processedBizIds.size();
    }
} 