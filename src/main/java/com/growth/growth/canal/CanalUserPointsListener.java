package com.growth.growth.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.client.CanalConnectors;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import com.growth.growth.model.po.UserPointsSummary;
import com.growth.growth.service.GrowthValueMonitorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * Canal用户积分监听器
 * 监听points-summary系统的用户积分变化，触发成长礼系统处理
 * @author JavaKing   VX： king_987_122
 */
@Slf4j
@Component
public class CanalUserPointsListener {

    @Autowired
    private GrowthValueMonitorService growthValueMonitorService;

    @Value("${canal.server.host:localhost}")
    private String canalHost;

    @Value("${canal.server.port:11111}")
    private int canalPort;

    @Value("${canal.destination:growth}")
    private String destination;

    @Value("${canal.username:}")
    private String username;

    @Value("${canal.password:}")
    private String password;

    @Value("${canal.batch-size:1000}")
    private int batchSize;

    private CanalConnector connector;
    private ExecutorService executorService;
    private volatile boolean running = false;

    @PostConstruct
    public void init() {
        // 创建Canal连接器
        connector = CanalConnectors.newSingleConnector(
                new InetSocketAddress(canalHost, canalPort), 
                destination, username, password);

        // 创建监听线程池
        executorService = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "canal-listener");
            thread.setDaemon(true);
            return thread;
        });

        // 启动监听
        startListening();
    }

    @PreDestroy
    public void destroy() {
        // 停止监听
        stopListening();
        
        // 关闭连接器
        if (connector != null) {
            connector.disconnect();
        }
        
        // 关闭线程池
        if (executorService != null) {
            executorService.shutdown();
        }
    }

    /**
     * 启动Canal监听
     */
    public void startListening() {
        if (running) {
            log.warn("Canal监听器已在运行中");
            return;
        }

        running = true;
        executorService.submit(() -> {
            try {
                // 连接Canal服务器
                connector.connect();
                
                // 订阅所有points_summary表
                String filter = ".*\\.points_summary_\\d+";
                connector.subscribe(filter);
                connector.rollback();

                log.info("Canal监听器启动成功，订阅过滤器: {}", filter);

                while (running) {
                    try {
                        // 获取消息
                        Message message = connector.getWithoutAck(batchSize);
                        long batchId = message.getId();
                        int size = message.getEntries().size();

                        if (batchId == -1 || size == 0) {
                            // 没有数据，休眠一下
                            Thread.sleep(1000);
                            continue;
                        }

                        // 处理消息
                        processMessage(message);

                        // 确认消息处理完成
                        connector.ack(batchId);

                    } catch (InterruptedException e) {
                        log.info("Canal监听器被中断");
                        break;
                    } catch (Exception e) {
                        log.error("Canal监听器处理消息异常", e);
                        // 回滚消息
                        connector.rollback();
                        
                        // 休眠后重试
                        try {
                            Thread.sleep(5000);
                        } catch (InterruptedException ie) {
                            break;
                        }
                    }
                }

            } catch (Exception e) {
                log.error("Canal监听器运行异常", e);
            } finally {
                try {
                    connector.disconnect();
                } catch (Exception e) {
                    log.error("关闭Canal连接异常", e);
                }
                running = false;
                log.info("Canal监听器已停止");
            }
        });
    }

    /**
     * 停止Canal监听
     */
    public void stopListening() {
        if (!running) {
            return;
        }
        
        running = false;
        log.info("正在停止Canal监听器...");
    }

    /**
     * 处理Canal消息
     */
    private void processMessage(Message message) {
        List<CanalEntry.Entry> entries = message.getEntries();
        
        for (CanalEntry.Entry entry : entries) {
            // 跳过事务开始和结束标记
            if (entry.getEntryType() == CanalEntry.EntryType.TRANSACTIONBEGIN ||
                entry.getEntryType() == CanalEntry.EntryType.TRANSACTIONEND) {
                continue;
            }

            // 只处理ROW数据变更
            if (entry.getEntryType() != CanalEntry.EntryType.ROWDATA) {
                continue;
            }

            try {
                // 解析行变更数据
                CanalEntry.RowChange rowChange = CanalEntry.RowChange.parseFrom(entry.getStoreValue());
                CanalEntry.EventType eventType = rowChange.getEventType();

                // 只处理INSERT和UPDATE事件
                if (eventType != CanalEntry.EventType.INSERT && 
                    eventType != CanalEntry.EventType.UPDATE) {
                    continue;
                }

                String tableName = entry.getHeader().getTableName();
                String schemaName = entry.getHeader().getSchemaName();

                log.debug("监听到数据变更，库: {}, 表: {}, 事件类型: {}", 
                        schemaName, tableName, eventType);

                // 处理行数据
                for (CanalEntry.RowData rowData : rowChange.getRowDatasList()) {
                    processRowData(rowData, eventType, tableName);
                }

            } catch (Exception e) {
                log.error("解析Canal消息异常", e);
            }
        }
    }

    /**
     * 处理行数据变更
     */
    private void processRowData(CanalEntry.RowData rowData, CanalEntry.EventType eventType, String tableName) {
        try {
            UserPointsSummary beforeData = null;
            UserPointsSummary afterData = null;

            // 获取变更前数据
            if (eventType == CanalEntry.EventType.UPDATE && !rowData.getBeforeColumnsList().isEmpty()) {
                beforeData = parseUserPointsSummary(rowData.getBeforeColumnsList());
            }

            // 获取变更后数据
            if (!rowData.getAfterColumnsList().isEmpty()) {
                afterData = parseUserPointsSummary(rowData.getAfterColumnsList());
            }

            // 调用成长值监听服务处理
            if (afterData != null) {
                growthValueMonitorService.onPointsChanged(beforeData, afterData, tableName);
            }

        } catch (Exception e) {
            log.error("处理行数据变更异常，表: {}, 事件类型: {}", tableName, eventType, e);
        }
    }

    /**
     * 解析用户积分汇总数据
     */
    private UserPointsSummary parseUserPointsSummary(List<CanalEntry.Column> columns) {
        UserPointsSummary summary = new UserPointsSummary();
        
        for (CanalEntry.Column column : columns) {
            String columnName = column.getName();
            String columnValue = column.getValue();
            
            if (columnValue == null || columnValue.equals("null")) {
                continue;
            }

            try {
                switch (columnName) {
                    case "id":
                        summary.setId(columnValue);
                        break;
                    case "user_id":
                        summary.setUserId(columnValue);
                        break;
                    case "total_points":
                        summary.setTotalPoints(Integer.parseInt(columnValue));
                        break;
                    case "available_points":
                        summary.setAvailablePoints(Integer.parseInt(columnValue));
                        break;
                    case "frozen_points":
                        summary.setFrozenPoints(Integer.parseInt(columnValue));
                        break;
                    case "used_points":
                        summary.setUsedPoints(Integer.parseInt(columnValue));
                        break;
                    case "expired_points":
                        summary.setExpiredPoints(Integer.parseInt(columnValue));
                        break;
                    case "level":
                        summary.setLevel(Integer.parseInt(columnValue));
                        break;
                    default:
                        // 忽略其他字段
                        break;
                }
            } catch (NumberFormatException e) {
                log.warn("解析字段数值异常，字段: {}, 值: {}", columnName, columnValue);
            }
        }
        
        return summary;
    }

    /**
     * 检查监听状态
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * 检查监听器健康状态
     */
    public boolean isHealthy() {
        return running && connector != null;
    }

    /**
     * 获取监听器统计信息
     */
    public Map<String, Object> getListenerStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("running", running);
        stats.put("canalHost", canalHost);
        stats.put("canalPort", canalPort);
        stats.put("destination", destination);
        stats.put("batchSize", batchSize);
        stats.put("connectorStatus", connector != null ? "connected" : "disconnected");
        return stats;
    }

    /**
     * 重启监听器
     */
    public void restart() {
        log.info("重启Canal监听器");
        stopListening();
        
        // 等待停止完成
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        startListening();
    }
} 