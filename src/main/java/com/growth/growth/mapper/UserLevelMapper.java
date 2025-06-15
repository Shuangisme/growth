package com.growth.growth.mapper;

import com.growth.growth.model.po.UserLevel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 用户等级数据访问接口
 * @author JavaKing   VX： king_987_122
 */
@Mapper
public interface UserLevelMapper {

    // ==================== 分表操作方法 ====================
    
    /**
     * 从指定分片表根据用户ID查询用户等级
     * @param tableName 分片表名
     * @param userId 用户ID
     * @return 用户等级
     */
    UserLevel selectByUserIdFromShard(@Param("tableName") String tableName, @Param("userId") String userId);

    /**
     * 向指定分片表插入用户等级记录
     * @param tableName 分片表名
     * @param userLevel 用户等级对象
     * @return 影响行数
     */
    int insertIntoShard(@Param("tableName") String tableName, @Param("userLevel") UserLevel userLevel);

    /**
     * 从指定分片表更新用户等级
     * @param tableName 分片表名
     * @param userLevel 用户等级对象
     * @return 影响行数
     */
    int updateByUserIdInShard(@Param("tableName") String tableName, @Param("userLevel") UserLevel userLevel);

    /**
     * 从指定分片表删除用户等级记录
     * @param tableName 分片表名
     * @param userId 用户ID
     * @return 影响行数
     */
    int deleteByUserIdFromShard(@Param("tableName") String tableName, @Param("userId") String userId);

    // ==================== 跨分片操作方法 ====================
    
    /**
     * 批量查询用户等级
     * @param userIds 用户ID列表
     * @return 用户等级列表
     */
    List<UserLevel> selectByUserIds(@Param("userIds") List<String> userIds);

    /**
     * 批量更新用户等级（跨分片）
     * @param userLevels 用户等级列表
     * @return 影响行数
     */
    int batchUpdate(@Param("userLevels") List<UserLevel> userLevels);

    /**
     * 根据等级查询用户列表（跨所有分片）
     * @param level 等级
     * @return 用户等级列表
     */
    List<UserLevel> selectByLevel(@Param("level") Integer level);

    /**
     * 查询积分范围内的用户（跨所有分片）
     * @param minPoints 最小积分
     * @param maxPoints 最大积分
     * @return 用户等级列表
     */
    List<UserLevel> selectByPointsRange(@Param("minPoints") Integer minPoints, 
                                        @Param("maxPoints") Integer maxPoints);

    /**
     * 统计各等级用户数量（跨所有分片）
     * @return 等级统计结果
     */
    List<Map<String, Object>> countByLevel();

    /**
     * 查询需要升级的用户（积分超过当前等级上限）（跨所有分片）
     * @return 需要升级的用户列表
     */
    List<UserLevel> selectUsersNeedUpgrade();

    /**
     * 分页查询用户等级列表（跨所有分片）
     * @param offset 偏移量
     * @param pageSize 分页大小
     * @return 用户等级列表
     */
    List<UserLevel> selectPage(@Param("offset") Integer offset, 
                               @Param("pageSize") Integer pageSize);

    /**
     * 统计用户总数（跨所有分片）
     * @return 用户总数
     */
    Long countTotal();

    /**
     * 统计用户等级分布（跨所有分片）
     * @return 等级分布统计
     */
    List<Map<String, Object>> countUsersByLevel();

    /**
     * 获取等级统计信息（跨所有分片）
     * @return 统计信息
     */
    Map<String, Object> getUserLevelStatistics();

    /**
     * 分页查询用户等级（跨所有分片）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 用户等级列表
     */
    List<UserLevel> selectUserLevelsPaginated(@Param("offset") int offset, @Param("limit") int limit);

    /**
     * 统计总用户数（跨所有分片）
     * @return 总用户数
     */
    long countAllUsers();

    // ==================== 核心业务方法 ====================
    
    /**
     * 插入用户等级（自动分片）
     * @param userLevel 用户等级对象
     * @return 影响行数
     */
    int insert(UserLevel userLevel);

    /**
     * 从指定分片表查询最近更新的用户等级记录
     * @param tableName 分片表名
     * @param sinceTime 开始时间
     * @return 最近更新的用户等级列表
     */
    List<UserLevel> selectRecentlyUpdatedFromShard(@Param("tableName") String tableName, 
                                                  @Param("sinceTime") java.util.Date sinceTime);

    /**
     * 从指定分片表查询所有用户等级记录
     * @param tableName 分片表名
     * @return 所有用户等级列表
     */
    List<UserLevel> selectAllFromShard(@Param("tableName") String tableName);
} 