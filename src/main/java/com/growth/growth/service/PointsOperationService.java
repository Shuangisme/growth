package com.growth.growth.service;

/**
 * 积分操作服务接口 - 替代Canal的主动触发方案
 * 其他系统通过调用此服务来触发积分变更和相关业务逻辑
 * @author JavaKing   VX： king_987_122
 */
public interface PointsOperationService {

    /**
     * 增加用户积分
     * @param userId 用户ID
     * @param points 增加的积分数
     * @param source 积分来源
     * @param bizId 业务ID（防重复）
     * @return 操作是否成功
     */
    boolean addPoints(String userId, Long points, String source, String bizId);

    /**
     * 减少用户积分
     * @param userId 用户ID
     * @param points 减少的积分数
     * @param reason 减少原因
     * @param bizId 业务ID（防重复）
     * @return 操作是否成功
     */
    boolean deductPoints(String userId, Long points, String reason, String bizId);

    /**
     * 设置用户积分
     * @param userId 用户ID
     * @param points 设置的积分数
     * @param reason 设置原因
     * @return 操作是否成功
     */
    boolean setPoints(String userId, Long points, String reason);

    /**
     * 获取用户当前积分
     * @param userId 用户ID
     * @return 当前积分
     */
    Long getUserPoints(String userId);

    /**
     * 批量增加用户积分
     * @param operations 积分操作列表
     * @return 操作成功的数量
     */
    int batchAddPoints(java.util.List<PointsOperation> operations);

    /**
     * 积分操作记录
     */
    class PointsOperation {
        private String userId;
        private Long points;
        private String source;
        private String bizId;

        // Getters and Setters
        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public Long getPoints() {
            return points;
        }

        public void setPoints(Long points) {
            this.points = points;
        }

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }

        public String getBizId() {
            return bizId;
        }

        public void setBizId(String bizId) {
            this.bizId = bizId;
        }
    }
} 