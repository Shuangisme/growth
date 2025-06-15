package com.growth.growth.controller;

import com.growth.growth.service.PointsOperationService;
import com.growth.growth.service.PointsOperationService.PointsOperation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 积分操作API控制器 - 替代Canal的API触发方案
 * 提供积分操作的REST接口供其他系统调用
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/points")
@Tag(name = "积分操作", description = "用户积分增减操作API")
public class PointsController {

    @Autowired
    private PointsOperationService pointsOperationService;

    /**
     * 增加用户积分
     */
    @PostMapping("/add")
    @Operation(summary = "增加用户积分", description = "为指定用户增加积分并触发相关业务逻辑")
    public Map<String, Object> addPoints(@RequestBody AddPointsRequest request) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            boolean success = pointsOperationService.addPoints(
                request.getUserId(), 
                request.getPoints(), 
                request.getSource(), 
                request.getBizId()
            );
            
            result.put("success", success);
            result.put("message", success ? "积分增加成功" : "积分增加失败");
            
            if (success) {
                Long currentPoints = pointsOperationService.getUserPoints(request.getUserId());
                result.put("currentPoints", currentPoints);
            }
            
        } catch (Exception e) {
            log.error("增加积分API异常", e);
            result.put("success", false);
            result.put("message", "系统异常：" + e.getMessage());
        }
        
        return result;
    }

    /**
     * 减少用户积分
     */
    @PostMapping("/deduct")
    @Operation(summary = "减少用户积分", description = "为指定用户减少积分并触发相关业务逻辑")
    public Map<String, Object> deductPoints(@RequestBody DeductPointsRequest request) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            boolean success = pointsOperationService.deductPoints(
                request.getUserId(), 
                request.getPoints(), 
                request.getReason(), 
                request.getBizId()
            );
            
            result.put("success", success);
            result.put("message", success ? "积分减少成功" : "积分减少失败");
            
            if (success) {
                Long currentPoints = pointsOperationService.getUserPoints(request.getUserId());
                result.put("currentPoints", currentPoints);
            }
            
        } catch (Exception e) {
            log.error("减少积分API异常", e);
            result.put("success", false);
            result.put("message", "系统异常：" + e.getMessage());
        }
        
        return result;
    }

    /**
     * 设置用户积分
     */
    @PostMapping("/set")
    @Operation(summary = "设置用户积分", description = "设置指定用户的积分值并触发相关业务逻辑")
    public Map<String, Object> setPoints(@RequestBody SetPointsRequest request) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            boolean success = pointsOperationService.setPoints(
                request.getUserId(), 
                request.getPoints(), 
                request.getReason()
            );
            
            result.put("success", success);
            result.put("message", success ? "积分设置成功" : "积分设置失败");
            result.put("points", request.getPoints());
            
        } catch (Exception e) {
            log.error("设置积分API异常", e);
            result.put("success", false);
            result.put("message", "系统异常：" + e.getMessage());
        }
        
        return result;
    }

    /**
     * 获取用户当前积分
     */
    @GetMapping("/{userId}")
    @Operation(summary = "获取用户积分", description = "查询指定用户的当前积分")
    public Map<String, Object> getUserPoints(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            Long points = pointsOperationService.getUserPoints(userId);
            
            result.put("success", true);
            result.put("userId", userId);
            result.put("points", points != null ? points : 0L);
            
        } catch (Exception e) {
            log.error("获取用户积分API异常", e);
            result.put("success", false);
            result.put("message", "系统异常：" + e.getMessage());
        }
        
        return result;
    }

    /**
     * 批量增加用户积分
     */
    @PostMapping("/batch/add")
    @Operation(summary = "批量增加积分", description = "批量为多个用户增加积分")
    public Map<String, Object> batchAddPoints(@RequestBody BatchAddPointsRequest request) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            int successCount = pointsOperationService.batchAddPoints(request.getOperations());
            
            result.put("success", true);
            result.put("totalCount", request.getOperations().size());
            result.put("successCount", successCount);
            result.put("failureCount", request.getOperations().size() - successCount);
            
        } catch (Exception e) {
            log.error("批量增加积分API异常", e);
            result.put("success", false);
            result.put("message", "系统异常：" + e.getMessage());
        }
        
        return result;
    }

    // ==================== 请求对象定义 ====================

    /**
     * 增加积分请求
     */
    public static class AddPointsRequest {
        private String userId;
        private Long points;
        private String source;
        private String bizId;

        // Getters and Setters
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public Long getPoints() { return points; }
        public void setPoints(Long points) { this.points = points; }
        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
        public String getBizId() { return bizId; }
        public void setBizId(String bizId) { this.bizId = bizId; }
    }

    /**
     * 减少积分请求
     */
    public static class DeductPointsRequest {
        private String userId;
        private Long points;
        private String reason;
        private String bizId;

        // Getters and Setters
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public Long getPoints() { return points; }
        public void setPoints(Long points) { this.points = points; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        public String getBizId() { return bizId; }
        public void setBizId(String bizId) { this.bizId = bizId; }
    }

    /**
     * 设置积分请求
     */
    public static class SetPointsRequest {
        private String userId;
        private Long points;
        private String reason;

        // Getters and Setters
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public Long getPoints() { return points; }
        public void setPoints(Long points) { this.points = points; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }

    /**
     * 批量增加积分请求
     */
    public static class BatchAddPointsRequest {
        private List<PointsOperation> operations;

        // Getters and Setters
        public List<PointsOperation> getOperations() { return operations; }
        public void setOperations(List<PointsOperation> operations) { this.operations = operations; }
    }
} 