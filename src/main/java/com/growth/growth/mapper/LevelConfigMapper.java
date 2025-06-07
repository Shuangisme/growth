package com.growth.growth.mapper;

import com.growth.growth.model.po.LevelConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 等级配置Mapper接口
 * @author JavaKing   VX： king_987_122
 */
@Mapper
public interface LevelConfigMapper {

    /**
     * 插入等级配置
     * @param config 等级配置对象
     * @return 影响行数
     */
    int insert(LevelConfig config);

    /**
     * 根据ID查询等级配置
     * @param id 配置ID
     * @return 等级配置对象
     */
    LevelConfig selectById(@Param("id") String id);

    /**
     * 根据等级查询配置
     * @param level 等级
     * @return 等级配置对象
     */
    LevelConfig selectByLevel(@Param("level") Integer level);

    /**
     * 查询所有启用的等级配置（按等级升序）
     * @return 等级配置列表
     */
    List<LevelConfig> selectAllEnabled();

    /**
     * 查询所有活跃的等级配置（按等级升序）- selectAllEnabled的别名方法
     * @return 等级配置列表
     */
    default List<LevelConfig> selectActiveConfigs() {
        return selectAllEnabled();
    }

    /**
     * 查询所有等级配置（按等级升序）
     * @return 等级配置列表
     */
    List<LevelConfig> selectAll();

    /**
     * 根据总积分查询对应等级配置
     * @param totalPoints 总积分（成长值）
     * @return 等级配置对象
     */
    LevelConfig selectByTotalPoints(@Param("totalPoints") Integer totalPoints);

    /**
     * 查询下一等级配置
     * @param currentLevel 当前等级
     * @return 下一等级配置，如果已是最高等级则返回null
     */
    LevelConfig selectNextLevel(@Param("currentLevel") Integer currentLevel);

    /**
     * 更新等级配置
     * @param config 等级配置对象
     * @return 影响行数
     */
    int update(LevelConfig config);

    /**
     * 更新等级配置状态
     * @param id 配置ID
     * @param status 新状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateStatus(@Param("id") String id,
                     @Param("status") Integer status,
                     @Param("updateTime") Date updateTime);

    /**
     * 更新等级配置的成长礼配置
     * @param id 配置ID
     * @param giftConfig 成长礼配置JSON
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateGiftConfig(@Param("id") String id,
                         @Param("giftConfig") String giftConfig,
                         @Param("updateTime") Date updateTime);

    /**
     * 查询指定等级范围内的配置
     * @param minLevel 最小等级
     * @param maxLevel 最大等级
     * @return 等级配置列表
     */
    List<LevelConfig> selectByLevelRange(@Param("minLevel") Integer minLevel,
                                         @Param("maxLevel") Integer maxLevel);

    /**
     * 统计启用的等级数量
     * @return 启用等级数量
     */
    int countEnabledLevels();

    /**
     * 查询最高等级配置
     * @return 最高等级配置
     */
    LevelConfig selectMaxLevel();

    /**
     * 查询最低等级配置
     * @return 最低等级配置
     */
    LevelConfig selectMinLevel();

    /**
     * 根据积分范围查询等级配置列表
     * @param minPoints 最小积分
     * @param maxPoints 最大积分
     * @return 等级配置列表
     */
    List<LevelConfig> selectByPointsRange(@Param("minPoints") Integer minPoints,
                                          @Param("maxPoints") Integer maxPoints);

    /**
     * 检查等级是否存在
     * @param level 等级
     * @return 是否存在（1-存在，0-不存在）
     */
    int existsByLevel(@Param("level") Integer level);

    /**
     * 删除等级配置（物理删除，慎用）
     * @param id 配置ID
     * @return 影响行数
     */
    int deleteById(@Param("id") String id);

    /**
     * 批量更新等级配置状态
     * @param ids 配置ID列表
     * @param status 新状态
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchUpdateStatus(@Param("ids") List<String> ids,
                          @Param("status") Integer status,
                          @Param("updateTime") Date updateTime);
} 