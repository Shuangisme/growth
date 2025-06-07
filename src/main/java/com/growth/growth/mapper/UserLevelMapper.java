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

    /**
     * 根据用户ID查询用户等级
     */
    UserLevel selectByUserId(@Param("userId") String userId);

    /**
     * 批量根据用户ID查询用户等级
     */
    List<UserLevel> selectByUserIds(@Param("userIds") List<String> userIds);

    /**
     * 插入用户等级记录
     */
    int insert(UserLevel userLevel);

    /**
     * 更新用户等级
     */
    int updateByUserId(UserLevel userLevel);

    /**
     * 批量更新用户等级
     */
    int batchUpdate(@Param("userLevels") List<UserLevel> userLevels);

    /**
     * 删除用户等级记录
     */
    int deleteByUserId(@Param("userId") String userId);

    /**
     * 根据等级查询用户列表
     */
    List<UserLevel> selectByLevel(@Param("level") Integer level);

    /**
     * 查询积分范围内的用户
     */
    List<UserLevel> selectByPointsRange(@Param("minPoints") Integer minPoints, 
                                        @Param("maxPoints") Integer maxPoints);

    /**
     * 统计各等级用户数量
     */
    List<Map<String, Object>> countByLevel();

    /**
     * 查询需要升级的用户（积分超过当前等级上限）
     */
    List<UserLevel> selectUsersNeedUpgrade();

    /**
     * 分页查询用户等级列表
     */
    List<UserLevel> selectPage(@Param("offset") Integer offset, 
                               @Param("pageSize") Integer pageSize);

    /**
     * 统计用户总数
     */
    Long countTotal();
} 