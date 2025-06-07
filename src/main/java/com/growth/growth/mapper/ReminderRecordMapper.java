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

    /**
     * 插入提醒记录
     * @param record 提醒记录对象
     * @return 影响行数
     */
    int insert(ReminderRecord record);

    /**
     * 批量插入提醒记录
     * @param records 提醒记录列表
     * @return 影响行数
     */
    int batchInsert(@Param("records") List<ReminderRecord> records);

    /**
     * 根据ID查询提醒记录
     * @param id 记录ID
     * @return 提醒记录对象
     */
    ReminderRecord selectById(@Param("id") String id);

    /**
     * 根据任务ID查询提醒记录
     * @param taskId 任务ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据用户ID查询提醒记录
     * @param userId 用户ID
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID和状态查询提醒记录
     * @param userId 用户ID
     * @param status 提醒状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByUserIdAndStatus(@Param("userId") String userId, 
                                                  @Param("status") Integer status);

    /**
     * 查询待发送的提醒记录
     * @param currentTime 当前时间
     * @param limit 限制数量
     * @return 待发送记录列表
     */
    List<ReminderRecord> selectPendingReminders(@Param("currentTime") Date currentTime,
                                                 @Param("limit") Integer limit);

    /**
     * 查询指定时间范围内需要发送的提醒
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectRemindersByTimeRange(@Param("startTime") Date startTime,
                                                     @Param("endTime") Date endTime,
                                                     @Param("status") Integer status);

    /**
     * 更新提醒状态
     * @param id 记录ID
     * @param status 新状态
     * @param sentTime 发送时间（可选）
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateStatus(@Param("id") String id,
                     @Param("status") Integer status,
                     @Param("sentTime") Date sentTime,
                     @Param("updateTime") Date updateTime);

    /**
     * 批量更新提醒状态为已发送
     * @param ids 记录ID列表
     * @param sentTime 发送时间
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchUpdateToSent(@Param("ids") List<String> ids,
                          @Param("sentTime") Date sentTime,
                          @Param("updateTime") Date updateTime);

    /**
     * 批量更新提醒状态为发送失败
     * @param ids 记录ID列表
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchUpdateToFailed(@Param("ids") List<String> ids,
                            @Param("updateTime") Date updateTime);

    /**
     * 根据任务ID和提醒类型查询是否已存在记录
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 记录数量
     */
    int countByTaskIdAndType(@Param("taskId") String taskId, 
                             @Param("reminderType") Integer reminderType);

    /**
     * 查询指定任务和类型的提醒记录
     * @param taskId 任务ID
     * @param reminderType 提醒类型
     * @return 提醒记录
     */
    ReminderRecord selectByTaskIdAndType(@Param("taskId") String taskId,
                                         @Param("reminderType") Integer reminderType);

    /**
     * 统计用户提醒记录数量
     * @param userId 用户ID
     * @param status 状态（可选）
     * @return 记录数量
     */
    int countByUserIdAndStatus(@Param("userId") String userId,
                               @Param("status") Integer status);

    /**
     * 分页查询提醒记录
     * @param offset 偏移量
     * @param limit 限制数量
     * @param status 状态（可选）
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectRemindersPaginated(@Param("offset") int offset,
                                                   @Param("limit") int limit,
                                                   @Param("status") Integer status);

    /**
     * 删除过期的提醒记录（物理删除，用于清理历史数据）
     * @param expiredBefore 过期时间之前
     * @return 删除行数
     */
    int deleteExpiredRecords(@Param("expiredBefore") Date expiredBefore);

    /**
     * 取消任务的所有提醒
     * @param taskId 任务ID
     * @param status 取消状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int cancelTaskReminders(@Param("taskId") String taskId,
                            @Param("status") Integer status,
                            @Param("updateTime") Date updateTime);

    /**
     * 根据状态查询提醒记录
     * @param status 状态
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByStatus(@Param("status") Integer status);

    /**
     * 根据时间范围查询提醒记录
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 提醒记录列表
     */
    List<ReminderRecord> selectByTimeRange(@Param("startTime") Date startTime,
                                           @Param("endTime") Date endTime);

    /**
     * 批量更新提醒状态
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
     * 删除过期提醒记录
     * @param expiredBefore 过期时间之前
     * @return 删除行数
     */
    int deleteExpiredReminders(@Param("expiredBefore") Date expiredBefore);

    /**
     * 根据状态统计提醒记录数量
     * @param status 状态
     * @return 记录数量
     */
    long countByStatus(@Param("status") Integer status);

    /**
     * 根据用户ID统计提醒记录数量
     * @param userId 用户ID
     * @return 记录数量
     */
    long countByUserId(@Param("userId") String userId);

    /**
     * 查询失败的提醒记录（用于重试）
     * @param limit 限制数量
     * @return 失败的提醒记录列表
     */
    List<ReminderRecord> selectFailedReminders(@Param("limit") int limit);

    /**
     * 更新失败提醒的失败时间
     * @param id 提醒记录ID
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateFailedTime(@Param("id") String id, @Param("updateTime") Date updateTime);
} 