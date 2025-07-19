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

    // ==================== 分表操作方法 ====================
    
    /**
     * 向指定分片表插入提醒记录
     * @param tableName 分片表名
     * @param record 提醒记录对象
     * @return 影响行数
     */
    int insertIntoShard(@Param("tableName") String tableName, @Param("record") ReminderRecord record);

    /**
     * 向指定分片表批量插入提醒记录
     * @param tableName 分片表名
     * @param records 提醒记录列表
     * @return 影响行数
     */
    int batchInsertIntoShard(@Param("tableName") String tableName, @Param("records") List<ReminderRecord> records);

    /**
     * 从指定分片表根据ID查询提醒记录
     * @param tableName 分片表名
     * @param id 记录ID
     * @return 提醒记录对象
     */
    ReminderRecord selectByIdFromShard(@Param("tableName") String tableName, @Param("id") String id);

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
     * 从指定分片表根据用户ID和状态查询提醒记录
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param status 提醒状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByUserIdAndStatusFromShard(@Param("tableName") String tableName,
                                                          @Param("userId") String userId, 
                                                          @Param("status") Integer status);

    /**
     * 从指定分片表查询指定时间范围内需要发送的提醒
     * @param tableName 分片表名
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectRemindersByTimeRangeFromShard(@Param("tableName") String tableName,
                                                             @Param("startTime") Date startTime,
                                                             @Param("endTime") Date endTime,
                                                             @Param("status") Integer status);

    /**
     * 从指定分片表更新提醒状态
     * @param tableName 分片表名
     * @param id 记录ID
     * @param status 新状态
     * @param sentTime 发送时间（可选）
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateStatusInShard(@Param("tableName") String tableName,
                           @Param("id") String id,
                           @Param("status") Integer status,
                           @Param("sentTime") Date sentTime,
                           @Param("updateTime") Date updateTime);

    /**
     * 从指定分片表根据任务ID和提醒类型查询是否已存在记录
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 记录数量
     */
    int countByTaskIdAndTypeFromShard(@Param("tableName") String tableName,
                                     @Param("taskId") String taskId, 
                                     @Param("reminderType") Integer reminderType);

    /**
     * 从指定分片表查询指定任务和类型的提醒记录
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 提醒记录
     */
    ReminderRecord selectByTaskIdAndTypeFromShard(@Param("tableName") String tableName,
                                                 @Param("taskId") String taskId,
                                                 @Param("reminderType") Integer reminderType);

    /**
     * 从指定分片表统计用户提醒记录数量
     * @param tableName 分片表名
     * @param userId 用户ID
     * @param status 状态（可选）
     * @return 记录数量
     */
    int countByUserIdAndStatusFromShard(@Param("tableName") String tableName,
                                       @Param("userId") String userId,
                                       @Param("status") Integer status);

    /**
     * 从指定分片表取消任务的所有提醒
     * @param tableName 分片表名
     * @param taskId 任务ID
     * @param status 取消状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int cancelTaskRemindersInShard(@Param("tableName") String tableName,
                                  @Param("taskId") String taskId,
                                  @Param("status") Integer status,
                                  @Param("updateTime") Date updateTime);

    // ==================== 跨分片操作方法 ====================
    
    /**
     * 查询待发送的提醒记录（跨所有分片）
     * @param currentTime 当前时间
     * @param limit 限制数量
     * @return 待发送记录列表
     */
    List<ReminderRecord> selectPendingReminders(@Param("currentTime") Date currentTime,
                                                 @Param("limit") Integer limit);

    /**
     * 批量更新提醒状态为已发送（跨分片）
     * @param ids 记录ID列表
     * @param sentTime 发送时间
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchUpdateToSent(@Param("ids") List<String> ids,
                          @Param("sentTime") Date sentTime,
                          @Param("updateTime") Date updateTime);

    /**
     * 批量更新提醒状态为发送失败（跨分片）
     * @param ids 记录ID列表
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchUpdateToFailed(@Param("ids") List<String> ids,
                            @Param("updateTime") Date updateTime);

    /**
     * 分页查询提醒记录（跨所有分片）
     * @param offset 偏移量
     * @param limit 限制数量
     * @param status 状态（可选）
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectRemindersPaginated(@Param("offset") int offset,
                                                   @Param("limit") int limit,
                                                   @Param("status") Integer status);

    /**
     * 删除过期的提醒记录（物理删除，用于清理历史数据）（跨所有分片）
     * @param expiredBefore 过期时间之前
     * @return 删除行数
     */
    int deleteExpiredRecords(@Param("expiredBefore") Date expiredBefore);

    /**
     * 根据状态查询提醒记录（跨所有分片）
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByStatus(@Param("status") Integer status);

    /**
     * 根据时间范围查询提醒记录（跨所有分片）
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTimeRange(@Param("startTime") Date startTime,
                                           @Param("endTime") Date endTime);

    /**
     * 批量更新提醒状态（跨分片）
     * @param reminderIds 提醒ID列表
     * @param status 新状态
     * @param sentTime 发送时间
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchUpdateStatus(@Param("reminderIds") List<String> reminderIds,
                          @Param("status") Integer status,
                          @Param("sentTime") Date sentTime,
                          @Param("updateTime") Date updateTime);

    /**
     * 根据状态统计提醒记录数量（跨所有分片）
     * @param status 状态
     * @return 记录数量
     */
    long countByStatus(@Param("status") Integer status);

    /**
     * 查询失败的提醒记录（用于重试）（跨所有分片）
     * @param limit 限制数量
     * @return 失败的提醒记录列表
     */
    List<ReminderRecord> selectFailedReminders(@Param("limit") int limit);

    // ==================== 核心业务方法 ====================
    
    /**
     * 插入提醒记录（自动分片）
     * @param record 提醒记录对象
     * @return 影响行数
     */
    int insert(ReminderRecord record);

    /**
     * 根据ID查询提醒记录（自动查找分片）
     * @param id 记录ID
     * @return 提醒记录对象
     */
    ReminderRecord selectById(@Param("id") String id);

    /**
     * 根据任务ID查询提醒记录（自动查找分片）
     * @param taskId 任务ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTaskId(@Param("taskId") String taskId);

    /**
     * 取消任务相关的提醒
     * @param taskId 任务ID
     * @param status 取消状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int cancelTaskReminders(@Param("taskId") String taskId, 
                           @Param("status") Integer status, 
                           @Param("updateTime") Date updateTime);

    /**
     * 更新提醒状态
     * @param id 记录ID
     * @param status 新状态
     * @param sentTime 发送时间
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateStatus(@Param("id") String id, 
                    @Param("status") Integer status, 
                    @Param("sentTime") Date sentTime, 
                    @Param("updateTime") Date updateTime);

    /**
     * 删除过期的提醒记录（跨所有分片）
     * @param expiredBefore 过期时间之前
     * @return 删除行数
     */
    int deleteExpiredReminders(@Param("expiredBefore") Date expiredBefore);

    /**
     * 根据用户ID统计提醒记录数量（自动查找分片）
     * @param userId 用户ID
     * @return 记录数量
     */
    long countByUserId(@Param("userId") String userId);

    /**
     * 更新失败时间
     * @param id 记录ID
     * @param failedTime 失败时间
     * @return 影响行数
     */
    int updateFailedTime(@Param("id") String id, @Param("failedTime") Date failedTime);

    /**
     * 根据用户ID和状态统计记录数量（自动查找分片）
     * @param userId 用户ID
     * @param status 状态
     * @return 记录数量
     */
    long countByUserIdAndStatus(@Param("userId") String userId, @Param("status") Integer status);

    /**
     * 根据任务ID和提醒类型查询记录（自动查找分片）
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 提醒记录
     */
    ReminderRecord selectByTaskIdAndType(@Param("taskId") String taskId, 
                                        @Param("reminderType") Integer reminderType);

    /**
     * 根据任务ID和状态查询提醒记录（自动查找分片）
     * @param taskId 任务ID
     * @param status 提醒状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTaskIdAndStatus(@Param("taskId") String taskId, 
                                               @Param("status") Integer status);

    /**
     * 使用乐观锁根据ID和原状态更新提醒记录
     * @param record 要更新的记录信息
     * @param originalStatus 原状态（用于乐观锁控制）
     * @return 影响行数（0表示更新失败，可能状态已被其他线程修改）
     */
    int updateByIdAndStatus(@Param("record") ReminderRecord record, @Param("originalStatus") Integer originalStatus);

    /**
     * 向指定分片表使用乐观锁更新提醒记录
     * @param tableName 分片表名
     * @param record 要更新的记录信息
     * @param originalStatus 原状态（用于乐观锁控制）
     * @return 影响行数（0表示更新失败，可能状态已被其他线程修改）
     */
    int updateByIdAndStatusInShard(@Param("tableName") String tableName, 
                                   @Param("record") ReminderRecord record, 
                                   @Param("originalStatus") Integer originalStatus);
} 