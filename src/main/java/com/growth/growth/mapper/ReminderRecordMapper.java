package com.growth.growth.mapper;

import com.growth.growth.model.po.ReminderRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 提醒记录Mapper接口
 * @author JavaKing   VX： king_987_122
 */
@Mapper
public interface ReminderRecordMapper {

    // ==================== 核心分片操作方法 ====================
    
    /**
     * 向指定分片表插入提醒记录
     * @param tableName 分片表名
     * @param record 提醒记录对象
     * @return 影响行数
     */
    int insertIntoShard(@Param("tableName") String tableName, @Param("record") ReminderRecord record);

    /**
     * 从指定分片表根据任务ID查询提醒记录
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTaskIdFromShard(@Param("tableName") String tableName, @Param("taskId") String taskId);

    /**
     * 从指定分片表根据用户ID查询提醒记录
     * @param tableName 分片表名
     * @param userId 用户ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByUserIdFromShard(@Param("tableName") String tableName, @Param("userId") String userId);

    /**
     * 从指定分片表根据任务ID和提醒类型查询提醒记录
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 提醒记录
     */
    ReminderRecord selectByTaskIdAndTypeFromShard(@Param("tableName") String tableName,
                                                 @Param("taskId") String taskId,
                                                 @Param("reminderType") Integer reminderType);

    /**
     * 向指定分片表使用乐观锁更新提醒记录状态
     * @param tableName 分片表名
     * @param record 要更新的记录信息
     * @param originalStatus 原状态（用于乐观锁控制）
     * @return 影响行数（0表示更新失败，可能状态已被其他线程修改）
     */
    int updateByIdAndStatusInShard(@Param("tableName") String tableName, 
                                   @Param("record") ReminderRecord record, 
                                   @Param("originalStatus") Integer originalStatus);

    /**
     * 从指定分片表取消任务的所有提醒
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @param cancelStatus 取消状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int cancelTaskRemindersInShard(@Param("tableName") String tableName,
                                  @Param("taskId") String taskId,
                                  @Param("cancelStatus") Integer cancelStatus,
                                  @Param("updateTime") Date updateTime);

    /**
     * 从指定分片表查询待发送的提醒记录
     * @param tableName 分片表名
     * @param currentTime 当前时间
     * @param pendingStatus 待发送状态
     * @return 待发送记录列表
     */
    List<ReminderRecord> selectPendingRemindersFromShard(@Param("tableName") String tableName,
                                                         @Param("currentTime") Date currentTime,
                                                         @Param("pendingStatus") Integer pendingStatus);

    // ==================== 清理方法 ====================
    
    /**
     * 删除指定分片表中的过期提醒记录
     * @param tableName 分片表名
     * @param expiredBefore 过期时间之前
     * @return 删除行数
     */
    int deleteExpiredRecordsFromShard(@Param("tableName") String tableName, 
                                     @Param("expiredBefore") Date expiredBefore);

    // ==================== 其他查询方法 ====================

    /**
     * 根据ID查询提醒记录（自动跨分片查找）
     * @param id 提醒记录ID
     * @return 提醒记录
     */
    ReminderRecord selectById(@Param("id") String id);

    /**
     * 从指定分片表根据用户ID和状态查询提醒记录
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByUserIdAndStatusFromShard(@Param("tableName") String tableName,
                                                          @Param("userId") String userId,
                                                          @Param("status") Integer status);

    /**
     * 从指定分片表根据任务ID和状态查询提醒记录
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTaskIdAndStatusFromShard(@Param("tableName") String tableName,
                                                          @Param("taskId") String taskId,
                                                          @Param("status") Integer status);

    /**
     * 从指定分片表查询失败的提醒记录
     * @param tableName 分片表名
     * @param limit 限制数量
     * @return 失败的提醒记录列表
     */
    List<ReminderRecord> selectFailedRemindersFromShard(@Param("tableName") String tableName,
                                                        @Param("limit") int limit);

    /**
     * 统计指定分片表中用户的提醒记录数量
     * @param tableName 分片表名
     * @param userId 用户ID
     * @return 记录数量
     */
    long countByUserIdFromShard(@Param("tableName") String tableName, @Param("userId") String userId);

    /**
     * 统计指定分片表中用户指定状态的提醒记录数量
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param status 状态
     * @return 记录数量
     */
    long countByUserIdAndStatusFromShard(@Param("tableName") String tableName,
                                        @Param("userId") String userId,
                                        @Param("status") Integer status);

    // ==================== 新增：补偿逻辑相关方法 ====================
    
    /**
     * 从指定分片表查询过期的提醒记录
     * @param tableName 分片表名
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param status 提醒状态
     * @return 过期提醒记录列表
     */
    List<ReminderRecord> selectOverdueRemindersFromShard(@Param("tableName") String tableName,
                                                        @Param("startTime") Date startTime,
                                                        @Param("endTime") Date endTime,
                                                        @Param("status") Integer status);

    /**
     * 从指定分片表统计过期的提醒数量
     * @param tableName 分片表名
     * @param currentTime 当前时间
     * @param status 提醒状态
     * @return 过期提醒数量
     */
    int countOverdueRemindersFromShard(@Param("tableName") String tableName,
                                      @Param("currentTime") Date currentTime,
                                      @Param("status") Integer status);

    /**
     * 从指定分片表更新提醒状态
     * @param tableName 分片表名
     * @param reminderId 提醒ID
     * @param status 新状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateReminderStatusInShard(@Param("tableName") String tableName,
                                   @Param("reminderId") String reminderId,
                                   @Param("status") Integer status,
                                   @Param("updateTime") Date updateTime);
} 