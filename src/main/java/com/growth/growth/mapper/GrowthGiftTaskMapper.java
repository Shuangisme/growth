package com.growth.growth.mapper;

import com.growth.growth.model.po.GrowthGiftTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 成长礼任务Mapper接口（已清理，只保留实际使用的方法）
 * @author JavaKing   VX： king_987_122
 */
@Mapper
public interface GrowthGiftTaskMapper {

    // ==================== 核心分片操作方法 ====================
    
    /**
     * 向指定分片表插入任务
     * @param tableName 分片表名
     * @param task 任务对象
     * @return 影响行数
     */
    int insertIntoShard(@Param("tableName") String tableName, @Param("task") GrowthGiftTask task);

    /**
     * 从指定分片表根据主键查询任务
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @return 任务对象
     */
    GrowthGiftTask selectByPrimaryKeyFromShard(@Param("tableName") String tableName, @Param("taskId") String taskId);

    /**
     * 从指定分片表根据主键选择性更新任务
     * @param tableName 分片表名
     * @param task 任务对象
     * @return 影响行数
     */
    int updateByPrimaryKeySelectiveInShard(@Param("tableName") String tableName, @Param("task") GrowthGiftTask task);

    /**
     * 从指定分片表根据用户ID查询所有任务
     * @param tableName 分片表名
     * @param userId 用户ID
     * @return 任务列表
     */
    List<GrowthGiftTask> selectByUserIdFromShard(@Param("tableName") String tableName, @Param("userId") String userId);

    /**
     * 从指定分片表根据用户ID和状态查询任务
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param status 任务状态
     * @return 任务列表
     */
    List<GrowthGiftTask> selectByUserIdAndStatusFromShard(@Param("tableName") String tableName, 
                                                           @Param("userId") String userId, 
                                                           @Param("status") Integer status);

    /**
     * 从指定分片表根据用户ID和目标等级查询任务
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param toLevel 目标等级
     * @return 任务列表
     */
    List<GrowthGiftTask> selectByUserIdAndToLevelFromShard(@Param("tableName") String tableName,
                                                           @Param("userId") String userId,
                                                           @Param("toLevel") Integer toLevel);

    /**
     * 根据等级区间查询用户任务（分片版本）
     * @param tableName 分表名
     * @param userId 用户ID
     * @param levelFrom 起始等级
     * @param levelTo 目标等级
     * @return 任务列表
     */
    List<GrowthGiftTask> selectByUserIdAndLevelRangeFromShard(@Param("tableName") String tableName,
                                                             @Param("userId") String userId,
                                                             @Param("levelFrom") Integer levelFrom,
                                                             @Param("levelTo") Integer levelTo);

    /**
     * 从指定分片表统计用户任务数量
     * @param tableName 分片表名
     * @param userId 用户ID
     * @return 任务数量
     */
    long countByUserIdFromShard(@Param("tableName") String tableName, @Param("userId") String userId);

    /**
     * 从指定分片表根据用户ID和状态统计任务数量
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param status 任务状态
     * @return 任务数量
     */
    long countByUserIdAndStatusFromShard(@Param("tableName") String tableName, 
                                        @Param("userId") String userId, 
                                        @Param("status") Integer status);

    /**
     * 从指定分片表查询即将过期的任务（用于提醒）
     * @param tableName 分片表名
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param status 任务状态
     * @return 任务列表
     */
    List<GrowthGiftTask> selectTasksForReminderFromShard(@Param("tableName") String tableName,
                                                         @Param("startTime") Date startTime,
                                                         @Param("endTime") Date endTime,
                                                         @Param("status") Integer status);

    /**
     * 从指定分片表根据状态统计任务数量
     * @param tableName 分片表名
     * @param status 任务状态
     * @return 任务数量
     */
    long countByStatusFromShard(@Param("tableName") String tableName, @Param("status") Integer status);

    // ==================== 新增：补偿逻辑相关方法 ====================
    
    /**
     * 从指定分片表查询过期的任务
     * @param tableName 分片表名
     * @param currentTime 当前时间
     * @param status 任务状态
     * @return 过期任务列表
     */
    List<GrowthGiftTask> selectExpiredTasksFromShard(@Param("tableName") String tableName,
                                                    @Param("currentTime") Date currentTime,
                                                    @Param("status") Integer status);
} 