package com.growth.growth.service;

import com.growth.growth.model.po.GrowthGiftTask;
import com.growth.growth.model.dto.ChainedReminderResult;
import com.growth.growth.model.dto.TaskStatistics;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 成长礼任务服务接口
 * @author JavaKing   VX： king_987_122
 */
public interface GrowthGiftTaskService {
    /**
     * 为升级创建成长礼任务
     * @param userId 用户ID
     * @param fromLevel 原等级
     * @param toLevel 目标等级
     * @param upgradeTime 升级时间
     * @return 是否创建成功
     */
    boolean createGiftTaskForUpgrade(String userId, Integer fromLevel, Integer toLevel, Date upgradeTime);

    /**
     * 根据ID获取任务
     * @param taskId 任务ID
     * @return 任务对象
     */
    GrowthGiftTask getTaskById(String userId, String taskId);


    /**
     * 根据用户ID和状态获取任务
     * @param userId 用户ID
     * @param status 任务状态
     * @return 任务列表
     */
    List<GrowthGiftTask> getTasksByUserIdAndStatus(String userId, Integer status);

    /**
     * 根据用户ID和等级获取任务
     * @param userId 用户ID
     * @param level 等级
     * @return 任务列表
     */
    List<GrowthGiftTask> getUserTasksByLevel(String userId, Integer level);


    /**
     * 处理指定数据库的过期任务
     * @param dbIndex 数据库索引
     * @return 处理的过期任务数量
     */
    int processExpiredTasksForDatabase(int dbIndex);

} 