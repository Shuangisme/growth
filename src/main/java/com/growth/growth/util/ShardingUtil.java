package com.growth.growth.util;

/**
 * 分表工具类
 * 提供统一的分片逻辑
 * @author JavaKing   VX： king_987_122
 */
public class ShardingUtil {

    /**
     * 分片数量
     */
    public static final int SHARD_COUNT = 16;

    /**
     * 根据用户ID计算分片索引
     * @param userId 用户ID
     * @return 分片索引 (0-15)
     */
    public static int getShardIndex(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        
        // 使用userId的hashCode取绝对值后对16取模
        return Math.abs(userId.hashCode()) % SHARD_COUNT;
    }

    /**
     * 根据用户ID获取成长礼任务表名
     * @param userId 用户ID
     * @return 分片表名
     */
    public static String getGiftTaskTableName(String userId) {
        int shardIndex = getShardIndex(userId);
        return "growth_gift_task_" + shardIndex;
    }

    /**
     * 根据用户ID获取用户等级表名
     * @param userId 用户ID
     * @return 分片表名
     */
    public static String getUserLevelTableName(String userId) {
        int shardIndex = getShardIndex(userId);
        return "user_level_" + shardIndex;
    }

    /**
     * 根据用户ID获取提醒记录表名
     * @param userId 用户ID
     * @return 分片表名
     */
    public static String getReminderRecordTableName(String userId) {
        int shardIndex = getShardIndex(userId);
        return "reminder_record_" + shardIndex;
    }

    /**
     * 获取所有成长礼任务表名
     * @return 所有分片表名
     */
    public static String[] getAllGiftTaskTableNames() {
        String[] tableNames = new String[SHARD_COUNT];
        for (int i = 0; i < SHARD_COUNT; i++) {
            tableNames[i] = "growth_gift_task_" + i;
        }
        return tableNames;
    }

    /**
     * 获取所有用户等级表名
     * @return 所有分片表名
     */
    public static String[] getAllUserLevelTableNames() {
        String[] tableNames = new String[SHARD_COUNT];
        for (int i = 0; i < SHARD_COUNT; i++) {
            tableNames[i] = "user_level_" + i;
        }
        return tableNames;
    }

    /**
     * 获取所有提醒记录表名
     * @return 所有分片表名
     */
    public static String[] getAllReminderRecordTableNames() {
        String[] tableNames = new String[SHARD_COUNT];
        for (int i = 0; i < SHARD_COUNT; i++) {
            tableNames[i] = "reminder_record_" + i;
        }
        return tableNames;
    }
} 