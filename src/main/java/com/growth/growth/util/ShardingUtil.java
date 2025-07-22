package com.growth.growth.util;

/**
 * 分表工具类
 * 提供统一的分片逻辑：128个库，1024张表（每个库8张表）
 * @author JavaKing   VX： king_987_122
 */
public class ShardingUtil {

    /**
     * 数据库数量
     */
    public static final int DATABASE_COUNT = 128;
    
    /**
     * 每个数据库中的表数量
     */
    public static final int TABLES_PER_DATABASE = 8;
    
    /**
     * 总表数量
     */
    public static final int TOTAL_TABLE_COUNT = DATABASE_COUNT * TABLES_PER_DATABASE; // 1024

    /**
     * 根据用户ID计算数据库索引
     * @param userId 用户ID
     * @return 数据库索引 (0-127)
     */
    public static int getDatabaseIndex(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        
        // 使用userId的hashCode取绝对值后对128取模
        return Math.abs(userId.hashCode()) % DATABASE_COUNT;
    }

    /**
     * 根据用户ID计算表索引（在单个数据库内）
     * @param userId 用户ID
     * @return 表索引 (0-7)
     */
    public static int getTableIndex(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        return Math.abs(userId.hashCode()) % TABLES_PER_DATABASE;
    }

    /**
     * 根据用户ID计算全局表索引
     * @param userId 用户ID
     * @return 全局表索引 (0-1023)
     */
    public static int getGlobalTableIndex(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        
        int dbIndex = getDatabaseIndex(userId);
        int tableIndex = getTableIndex(userId);
        return dbIndex * TABLES_PER_DATABASE + tableIndex;
    }

    /**
     * 根据用户ID获取成长礼任务表名
     * @param userId 用户ID
     * @return 分片表名，格式：growth_gift_task_{globalTableIndex}
     */
    public static String getGiftTaskTableName(String userId) {
        int globalTableIndex = getGlobalTableIndex(userId);
        return String.format("growth_gift_task_%d", globalTableIndex);
    }

    /**
     * 根据用户ID获取用户等级表名
     * @param userId 用户ID
     * @return 分片表名，格式：user_level_{globalTableIndex}
     */
    public static String getUserLevelTableName(String userId) {
        int globalTableIndex = getGlobalTableIndex(userId);
        return String.format("user_level_%d", globalTableIndex);
    }

    /**
     * 根据用户ID获取提醒记录表名
     * @param userId 用户ID
     * @return 分片表名，格式：reminder_record_{globalTableIndex}
     */
    public static String getReminderRecordTableName(String userId) {
        int globalTableIndex = getGlobalTableIndex(userId);
        return String.format("reminder_record_%d", globalTableIndex);
    }





    /**
     * 获取指定数据库的所有提醒记录表名
     * @param dbIndex 数据库索引 (0-127)
     * @return 该数据库的所有分片表名
     */
    public static String[] getReminderRecordTableNamesForDatabase(int dbIndex) {
        if (dbIndex < 0 || dbIndex >= DATABASE_COUNT) {
            throw new IllegalArgumentException("数据库索引无效: " + dbIndex);
        }
        String[] tableNames = new String[TABLES_PER_DATABASE];
        for (int i = 0; i < TABLES_PER_DATABASE; i++) {
            int globalTableIndex = dbIndex * TABLES_PER_DATABASE + i;
            tableNames[i] = String.format("reminder_record_%d", globalTableIndex);
        }
        return tableNames;
    }


} 