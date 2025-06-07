# 成长礼智能使用引导系统

## 项目概述

本项目是基于Spring Boot的成长礼智能使用引导系统，与points-summary积分系统共享数据库，通过Canal监听积分变化，实现智能成长礼推送和提醒功能。

## 技术架构

- **Java版本**: JDK 17
- **框架**: Spring Boot 3.1.5
- **数据库**: MySQL 8.0
- **ORM**: MyBatis Plus
- **缓存**: Redis
- **消息队列**: RocketMQ
- **数据同步**: Canal
- **构建工具**: Maven

## 项目特性

### 核心功能
1. **成长值监听**: 通过Canal监听points-summary系统的用户积分变化
2. **等级计算**: 基于成长值（total_points）自动计算用户等级
3. **成长礼任务**: 用户等级升级时自动创建成长礼任务
4. **智能提醒**: 多种提醒机制（即时、定时、过期前提醒）
5. **多渠道推送**: 支持站内信、推送、短信等多种提醒渠道

### 系统组件
- **Canal监听器**: 实时监听积分变化
- **定时任务**: 处理过期任务和提醒发送
- **缓存机制**: Redis缓存等级配置，提升性能
- **异步处理**: 异步处理提醒发送，保证系统响应速度

## 数据库设计

### 核心表结构

#### 1. growth_gift_task (成长礼任务表)
```sql
CREATE TABLE growth_gift_task (
    id VARCHAR(32) PRIMARY KEY,
    user_id VARCHAR(32) NOT NULL,
    level_from INT NOT NULL,
    level_to INT NOT NULL,
    task_status TINYINT NOT NULL DEFAULT 1,
    gift_content TEXT,
    expire_time DATETIME NOT NULL,
    claim_time DATETIME,
    create_time DATETIME NOT NULL,
    update_time DATETIME NOT NULL
);
```

#### 2. reminder_record (提醒记录表)
```sql
CREATE TABLE reminder_record (
    id VARCHAR(32) PRIMARY KEY,
    task_id VARCHAR(32) NOT NULL,
    user_id VARCHAR(32) NOT NULL,
    reminder_type TINYINT NOT NULL,
    reminder_channel TINYINT NOT NULL,
    reminder_status TINYINT NOT NULL DEFAULT 1,
    reminder_time DATETIME NOT NULL,
    status_time DATETIME,
    create_time DATETIME NOT NULL,
    update_time DATETIME NOT NULL
);
```

#### 3. level_config (等级配置表)
```sql
CREATE TABLE level_config (
    id VARCHAR(32) PRIMARY KEY,
    level INT NOT NULL UNIQUE,
    level_name VARCHAR(50) NOT NULL,
    min_total_points INT NOT NULL,
    max_total_points INT,
    gift_config TEXT,
    status TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME NOT NULL,
    update_time DATETIME NOT NULL
);
```

## 项目结构

```
growth/
├── src/main/java/com/growth/growth/
│   ├── GrowthApplication.java              # 主启动类
│   ├── canal/
│   │   └── CanalUserPointsListener.java    # Canal监听器
│   ├── controller/
│   │   ├── GrowthGiftController.java       # 成长礼API控制器
│   │   └── LevelConfigController.java      # 等级配置API控制器
│   ├── mapper/
│   │   ├── GrowthGiftTaskMapper.java       # 成长礼任务Mapper
│   │   ├── ReminderRecordMapper.java       # 提醒记录Mapper
│   │   └── LevelConfigMapper.java          # 等级配置Mapper
│   ├── model/po/
│   │   ├── GrowthGiftTask.java             # 成长礼任务实体
│   │   ├── ReminderRecord.java             # 提醒记录实体
│   │   ├── LevelConfig.java                # 等级配置实体
│   │   └── UserPointsSummary.java          # 用户积分汇总实体
│   ├── service/
│   │   ├── GrowthGiftTaskService.java      # 成长礼任务服务接口
│   │   ├── GrowthValueMonitorService.java  # 成长值监听服务接口
│   │   ├── ReminderService.java            # 提醒服务接口
│   │   ├── LevelConfigService.java         # 等级配置服务接口
│   │   └── impl/                           # 服务实现类
│   ├── task/
│   │   └── GrowthScheduledTasks.java       # 定时任务
│   └── util/
│       └── UuidUtil.java                   # UUID工具类
├── src/main/resources/
│   ├── application.yml                     # 应用配置
│   ├── mapper/                             # MyBatis映射文件
│   └── sql/
│       └── growth_system_tables.sql        # 数据库初始化脚本
└── pom.xml                                 # Maven依赖配置
```

## API接口

### 成长礼相关接口

#### 获取用户成长礼任务列表
```
GET /api/growth/gift/tasks?userId={userId}&status={status}
```

#### 领取成长礼
```
POST /api/growth/gift/claim?taskId={taskId}&userId={userId}
```

#### 检查未领取成长礼
```
GET /api/growth/gift/check-unclaimed?userId={userId}
```

#### 获取任务统计
```
GET /api/growth/gift/statistics?userId={userId}
```

### 等级配置相关接口

#### 获取所有启用的等级配置
```
GET /api/growth/level/configs
```

#### 计算用户等级
```
GET /api/growth/level/calculate?totalPoints={totalPoints}
```

#### 检查等级升级
```
GET /api/growth/level/check-upgrade?currentLevel={level}&newTotalPoints={points}
```

## 业务流程

### 1. 成长值变化监听流程
1. Canal监听器检测到points_summary表的total_points字段变化
2. 解析变更数据，获取用户ID和新的成长值
3. 调用成长值监听服务处理变化
4. 计算用户新等级，判断是否升级
5. 如果升级，创建成长礼任务并发送即时提醒

### 2. 成长礼任务生命周期
1. **创建**: 用户等级升级时自动创建
2. **提醒**: 多种提醒机制（即时、3天后、7天后、过期前1天）
3. **领取**: 用户主动领取成长礼
4. **过期**: 超过30天未领取自动过期

### 3. 提醒发送流程
1. 定时任务扫描待发送提醒
2. 根据提醒类型生成相应内容
3. 根据渠道类型发送提醒
4. 更新提醒状态

## 配置说明

### 应用配置 (application.yml)
```yaml
# 数据库配置
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/points_summary
    username: root
    password: password

# Canal配置
canal:
  server:
    host: localhost
    port: 11111
  destination: growth

# 成长礼配置
growth:
  gift-expire-days: 30
  reminder:
    first-delay-days: 3
    second-delay-days: 7
    final-delay-days: 1
```

## 部署指南

### 1. 环境准备
- JDK 17
- MySQL 8.0
- Redis
- Canal Server
- RocketMQ (可选)

### 2. 数据库初始化
```bash
# 执行数据库脚本
mysql -u root -p points_summary < src/main/resources/sql/growth_system_tables.sql
```

### 3. 配置Canal
确保Canal Server已启动并配置监听points_summary数据库

### 4. 启动应用
```bash
# 编译打包
mvn clean package -DskipTests

# 启动应用
java -jar target/growth-1.0.0.jar
```

## 监控和运维

### 定时任务
- **过期任务处理**: 每小时执行一次
- **提醒发送**: 每5分钟执行一次
- **系统健康检查**: 每天早上9点执行
- **缓存刷新**: 每天凌晨1点执行

### 日志监控
系统关键操作均有详细日志记录，便于问题排查和系统监控。

### 性能优化
- Redis缓存等级配置，减少数据库查询
- 异步处理提醒发送，提升系统响应速度
- Canal监听器异常重试机制，保证数据一致性

## 注意事项

1. **数据一致性**: 系统依赖Canal监听器保证数据一致性，需确保Canal服务稳定运行
2. **幂等性**: 等级升级检测具有幂等性，重复处理不会产生副作用
3. **事务管理**: 关键操作使用数据库事务，保证数据完整性
4. **扩展性**: 系统支持多种提醒渠道，可根据需要扩展新的推送方式

## 技术支持

如有技术问题，请联系：
- 作者：JavaKing
- 微信：king_987_122 