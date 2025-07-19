package com.growth.growth.model.po;

import lombok.Data;

import java.util.Date;

/**
 * 等级配置实体类
 * 
 * 系统支持5个成长等级：
 * 1. 青铜会员 (Level 1): 0-999积分
 * 2. 白银会员 (Level 2): 1000-4999积分  
 * 3. 黄金会员 (Level 3): 5000-19999积分
 * 4. 铂金会员 (Level 4): 20000-99999积分
 * 5. 黑钻会员 (Level 5): 100000+积分
 * 
 * @author JavaKing   VX： king_987_122
 */
@Data
public class LevelConfig {

    /**
     * 主键ID
     */
    private String id;

    /**
     * 等级
     */
    private Integer level;

    /**
     * 等级名称
     */
    private String levelName;

    /**
     * 最小总积分(成长值)
     */
    private Integer minTotalPoints;

    /**
     * 最大总积分(成长值，最高等级为NULL)
     */
    private Integer maxTotalPoints;

    /**
     * 成长礼配置(JSON格式)
     */
    private String giftConfig;

    /**
     * 状态: 0-禁用, 1-启用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 状态枚举
     */
    public enum Status {
        DISABLED(0, "禁用"),
        ENABLED(1, "启用");

        private final int code;
        private final String description;

        Status(int code, String description) {
            this.code = code;
            this.description = description;
        }

        public int getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static Status fromCode(int code) {
            for (Status status : Status.values()) {
                if (status.code == code) {
                    return status;
                }
            }
            throw new IllegalArgumentException("无效的状态码: " + code);
        }
    }

    /**
     * 等级枚举定义
     * 定义了系统中所有支持的会员等级及其成长值范围
     */
    public enum Level {
        BRONZE(1, "青铜会员", 0, 999, "初级会员，享受基础权益"),
        SILVER(2, "白银会员", 1000, 4999, "进阶会员，享受优先服务"),
        GOLD(3, "黄金会员", 5000, 19999, "高级会员，享受专属产品"),
        PLATINUM(4, "铂金会员", 20000, 99999, "顶级会员，享受生日礼品"),
        DIAMOND(5, "黑钻会员", 100000, null, "至尊会员，享受专属客户经理");

        private final int level;
        private final String levelName;
        private final int minPoints;
        private final Integer maxPoints; // 最高等级为null
        private final String description;

        Level(int level, String levelName, int minPoints, Integer maxPoints, String description) {
            this.level = level;
            this.levelName = levelName;
            this.minPoints = minPoints;
            this.maxPoints = maxPoints;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getLevelName() {
            return levelName;
        }

        public int getMinPoints() {
            return minPoints;
        }

        public Integer getMaxPoints() {
            return maxPoints;
        }

        public String getDescription() {
            return description;
        }

        /**
         * 根据等级数值获取等级枚举
         * @param level 等级数值
         * @return 等级枚举
         */
        public static Level fromLevel(int level) {
            for (Level l : Level.values()) {
                if (l.level == level) {
                    return l;
                }
            }
            throw new IllegalArgumentException("无效的等级: " + level);
        }

        /**
         * 根据成长值计算等级
         * @param totalPoints 总成长值
         * @return 对应的等级枚举
         */
        public static Level fromTotalPoints(int totalPoints) {
            // 从高等级往低等级查找
            for (Level level : new Level[]{DIAMOND, PLATINUM, GOLD, SILVER, BRONZE}) {
                if (totalPoints >= level.minPoints && 
                    (level.maxPoints == null || totalPoints <= level.maxPoints)) {
                    return level;
                }
            }
            // 如果都不符合，返回最低等级
            return BRONZE;
        }

        /**
         * 获取下一等级
         * @return 下一等级，如果已是最高等级则返回null
         */
        public Level getNextLevel() {
            switch (this) {
                case BRONZE: return SILVER;
                case SILVER: return GOLD;
                case GOLD: return PLATINUM;
                case PLATINUM: return DIAMOND;
                case DIAMOND: return null; // 最高等级
                default: return null;
            }
        }

        /**
         * 是否可以升级到下一等级
         * @return true表示可以升级
         */
        public boolean canUpgrade() {
            return getNextLevel() != null;
        }
    }
} 