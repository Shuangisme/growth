package com.growth.growth.util;

import java.util.UUID;

/**
 * UUID生成工具类
 * @author JavaKing   VX： king_987_122
 */
public class UuidUtil {

    /**
     * 生成32位UUID（去掉中划线）
     * @return 32位UUID字符串
     */
    public static String generateId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 生成32位UUID（去掉中划线） - 别名方法
     * @return 32位UUID字符串
     */
    public static String generateUuid32() {
        return generateId();
    }

    /**
     * 生成标准格式UUID（包含中划线）
     * @return 标准格式UUID字符串
     */
    public static String generateStandardUuid() {
        return UUID.randomUUID().toString();
    }
} 