#!/bin/bash

# ========================================
# point_growth 数据库初始化脚本
# @author JavaKing   VX： king_987_122
# ========================================

echo "============================================"
echo "正在初始化 point_growth 数据库..."
echo "============================================"

# 检查MySQL是否安装
if ! command -v mysql &> /dev/null; then
    echo "❌ MySQL客户端未安装，请先安装MySQL"
    echo "macOS: brew install mysql"
    echo "或者使用Docker: docker exec -it mysql_container mysql -u root -p"
    exit 1
fi

# 获取MySQL连接信息
read -p "请输入MySQL用户名 (默认: root): " mysql_user
mysql_user=${mysql_user:-root}

read -s -p "请输入MySQL密码: " mysql_password
echo

read -p "请输入MySQL主机 (默认: localhost): " mysql_host
mysql_host=${mysql_host:-localhost}

read -p "请输入MySQL端口 (默认: 3306): " mysql_port
mysql_port=${mysql_port:-3306}

# 检查SQL文件是否存在
sql_file="src/main/resources/sql/init_point_growth_database.sql"
if [ ! -f "$sql_file" ]; then
    echo "❌ SQL文件不存在: $sql_file"
    exit 1
fi

echo "✅ 找到SQL文件: $sql_file"

# 执行SQL脚本
echo "🚀 正在执行数据库初始化..."
mysql -h "$mysql_host" -P "$mysql_port" -u "$mysql_user" -p"$mysql_password" < "$sql_file"

if [ $? -eq 0 ]; then
    echo "✅ 数据库初始化成功!"
    echo "============================================"
    echo "🎉 point_growth 数据库已创建完成"
    echo "📊 共创建了48个分片表"
    echo "⚙️  初始化了5个等级配置"
    echo "🌟 支持3亿用户规模"
    echo "============================================"
    
    # 验证初始化结果
    echo "🔍 正在验证初始化结果..."
    mysql -h "$mysql_host" -P "$mysql_port" -u "$mysql_user" -p"$mysql_password" -e "
        USE point_growth;
        SELECT '✅ 等级配置表' as status, COUNT(*) as count FROM level_config;
        SELECT '✅ 用户等级分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'user_level_%';
        SELECT '✅ 成长礼任务分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'growth_gift_task_%';
        SELECT '✅ 提醒记录分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'reminder_record_%';
    "
    
    echo "============================================"
    echo "🎯 下一步："
    echo "1. 更新 application.yml 数据库配置"
    echo "2. 启动Spring Boot应用"
    echo "3. 运行单元测试验证功能"
    echo "============================================"
    
else
    echo "❌ 数据库初始化失败，请检查错误信息"
    exit 1
fi 

# ========================================
# point_growth 数据库初始化脚本
# @author JavaKing   VX： king_987_122
# ========================================

echo "============================================"
echo "正在初始化 point_growth 数据库..."
echo "============================================"

# 检查MySQL是否安装
if ! command -v mysql &> /dev/null; then
    echo "❌ MySQL客户端未安装，请先安装MySQL"
    echo "macOS: brew install mysql"
    echo "或者使用Docker: docker exec -it mysql_container mysql -u root -p"
    exit 1
fi

# 获取MySQL连接信息
read -p "请输入MySQL用户名 (默认: root): " mysql_user
mysql_user=${mysql_user:-root}

read -s -p "请输入MySQL密码: " mysql_password
echo

read -p "请输入MySQL主机 (默认: localhost): " mysql_host
mysql_host=${mysql_host:-localhost}

read -p "请输入MySQL端口 (默认: 3306): " mysql_port
mysql_port=${mysql_port:-3306}

# 检查SQL文件是否存在
sql_file="src/main/resources/sql/init_point_growth_database.sql"
if [ ! -f "$sql_file" ]; then
    echo "❌ SQL文件不存在: $sql_file"
    exit 1
fi

echo "✅ 找到SQL文件: $sql_file"

# 执行SQL脚本
echo "🚀 正在执行数据库初始化..."
mysql -h "$mysql_host" -P "$mysql_port" -u "$mysql_user" -p"$mysql_password" < "$sql_file"

if [ $? -eq 0 ]; then
    echo "✅ 数据库初始化成功!"
    echo "============================================"
    echo "🎉 point_growth 数据库已创建完成"
    echo "📊 共创建了48个分片表"
    echo "⚙️  初始化了5个等级配置"
    echo "🌟 支持3亿用户规模"
    echo "============================================"
    
    # 验证初始化结果
    echo "🔍 正在验证初始化结果..."
    mysql -h "$mysql_host" -P "$mysql_port" -u "$mysql_user" -p"$mysql_password" -e "
        USE point_growth;
        SELECT '✅ 等级配置表' as status, COUNT(*) as count FROM level_config;
        SELECT '✅ 用户等级分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'user_level_%';
        SELECT '✅ 成长礼任务分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'growth_gift_task_%';
        SELECT '✅ 提醒记录分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'reminder_record_%';
    "
    
    echo "============================================"
    echo "🎯 下一步："
    echo "1. 更新 application.yml 数据库配置"
    echo "2. 启动Spring Boot应用"
    echo "3. 运行单元测试验证功能"
    echo "============================================"
    
else
    echo "❌ 数据库初始化失败，请检查错误信息"
    exit 1
fi 

# ========================================
# point_growth 数据库初始化脚本
# @author JavaKing   VX： king_987_122
# ========================================

echo "============================================"
echo "正在初始化 point_growth 数据库..."
echo "============================================"

# 检查MySQL是否安装
if ! command -v mysql &> /dev/null; then
    echo "❌ MySQL客户端未安装，请先安装MySQL"
    echo "macOS: brew install mysql"
    echo "或者使用Docker: docker exec -it mysql_container mysql -u root -p"
    exit 1
fi

# 获取MySQL连接信息
read -p "请输入MySQL用户名 (默认: root): " mysql_user
mysql_user=${mysql_user:-root}

read -s -p "请输入MySQL密码: " mysql_password
echo

read -p "请输入MySQL主机 (默认: localhost): " mysql_host
mysql_host=${mysql_host:-localhost}

read -p "请输入MySQL端口 (默认: 3306): " mysql_port
mysql_port=${mysql_port:-3306}

# 检查SQL文件是否存在
sql_file="src/main/resources/sql/init_point_growth_database.sql"
if [ ! -f "$sql_file" ]; then
    echo "❌ SQL文件不存在: $sql_file"
    exit 1
fi

echo "✅ 找到SQL文件: $sql_file"

# 执行SQL脚本
echo "🚀 正在执行数据库初始化..."
mysql -h "$mysql_host" -P "$mysql_port" -u "$mysql_user" -p"$mysql_password" < "$sql_file"

if [ $? -eq 0 ]; then
    echo "✅ 数据库初始化成功!"
    echo "============================================"
    echo "🎉 point_growth 数据库已创建完成"
    echo "📊 共创建了48个分片表"
    echo "⚙️  初始化了5个等级配置"
    echo "🌟 支持3亿用户规模"
    echo "============================================"
    
    # 验证初始化结果
    echo "🔍 正在验证初始化结果..."
    mysql -h "$mysql_host" -P "$mysql_port" -u "$mysql_user" -p"$mysql_password" -e "
        USE point_growth;
        SELECT '✅ 等级配置表' as status, COUNT(*) as count FROM level_config;
        SELECT '✅ 用户等级分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'user_level_%';
        SELECT '✅ 成长礼任务分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'growth_gift_task_%';
        SELECT '✅ 提醒记录分片表' as status, COUNT(*) as count FROM information_schema.tables WHERE table_schema='point_growth' AND table_name LIKE 'reminder_record_%';
    "
    
    echo "============================================"
    echo "🎯 下一步："
    echo "1. 更新 application.yml 数据库配置"
    echo "2. 启动Spring Boot应用"
    echo "3. 运行单元测试验证功能"
    echo "============================================"
    
else
    echo "❌ 数据库初始化失败，请检查错误信息"
    exit 1
fi 