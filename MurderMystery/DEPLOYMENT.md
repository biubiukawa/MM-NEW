# MurderMystery 插件部署说明

## 📋 前置依赖

### 必需依赖
- **Spigot/Paper/Purpur** 1.18.2 或更高版本
- **Java** 17 或更高版本

### 可选依赖
- **PlaceholderAPI** 2.11.5+ - 用于变量占位符支持
- **PacketEvents** 2.11.2+ - 用于尸体系统（强烈推荐）

### 外部服务（可选）
- **MySQL** 8.0+ - 用于持久化玩家数据
- **Redis** 6.0+ - 用于多服务器同步
- **CloudNet v4** - 用于多服务器网络支持

---

## 🚀 快速部署

### 1. 基础单服部署（最小配置）

**适用场景**：单个服务器测试或小型服务器

1. 将 `MurderMystery-1.0.0-SNAPSHOT.jar` 放入 `plugins/` 文件夹
2. 启动服务器，插件会自动生成配置文件
3. **可选**：安装 PacketEvents 插件以启用尸体系统
4. 重启服务器

**注意**：
- 没有 MySQL/Redis 时，插件将以**独立模式**运行
- 玩家数据不会持久化保存
- 不支持多服务器同步

---

### 2. 完整生产部署（推荐）

**适用场景**：生产环境、多服务器网络

#### 步骤 1：安装依赖插件

```bash
plugins/
├── packetevents-spigot-2.11.2.jar    # 尸体系统支持
├── PlaceholderAPI-2.11.5.jar         # 变量占位符（可选）
└── MurderMystery-1.0.0-SNAPSHOT.jar
```

#### 步骤 2：配置 MySQL 数据库

创建数据库：
```sql
CREATE DATABASE murdermystery CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'mm_user'@'localhost' IDENTIFIED BY 'your_password';
GRANT ALL PRIVILEGES ON murdermystery.* TO 'mm_user'@'localhost';
FLUSH PRIVILEGES;
```

#### 步骤 3：配置 Redis（多服务器）

确保 Redis 服务运行：
```bash
redis-server --port 6379
```

#### 步骤 4：编辑配置文件

编辑 `plugins/MurderMystery/config.yml`：

```yaml
# 数据库配置
Database:
  Enabled: true
  Host: "localhost"
  Port: 3306
  Database: "murdermystery"
  Username: "mm_user"
  Password: "your_password"

# Redis 配置（多服务器）
Redis:
  Enabled: true
  Host: "localhost"
  Port: 6379
  Password: ""  # 如果有密码则填写
  
# 服务器类型配置
Server:
  Name: "arena-1"  # 服务器名称
  LobbyPattern: "(?i)lobby-.*"   # 大厅服务器匹配模式
  ArenaPattern: "(?i)arena-.*"   # 游戏服务器匹配模式
```

#### 步骤 5：启动服务器

```bash
# 首次启动会自动创建数据库表
java -jar server.jar
```

---

## ⚙️ 配置说明

### config.yml 关键配置

```yaml
# 游戏设置
Game:
  MinPlayers: 4          # 最少开始人数
  MaxPlayers: 16         # 最大玩家数
  WaitingTime: 30        # 等待时间（秒）
  GameTime: 300          # 游戏时长（秒）
  
# 角色配置
Roles:
  MurdererSpeed: 1.1     # 杀手速度倍率
  DetectiveSpeed: 1.0    # 侦探速度倍率
  InnocentSpeed: 1.0     # 平民速度倍率
  
# 金锭系统
Gold:
  SpawnInterval: 10      # 刷新间隔（秒）
  BowCost: 10           # 平民购买弓的金锭数
  BowArrows: 3          # 每次获得箭矢数
  DetectiveGoldToArrows: true  # 侦探拾取金锭转换箭矢
  ArrowsPerGold: 3      # 每个金锭转换箭矢数
  
# 飞剑系统
Sword:
  Speed: 0.65           # 飞行速度
  Range: 20             # 最大射程（格）
  HitRadius: 0.5        # 命中半径
```

---

## 🐛 常见问题排查

### 1. PacketEvents 类找不到

**错误**：`NoClassDefFoundError: com/github/retrooper/packetevents/wrapper/PacketWrapper`

**解决方案**：
- 下载并安装 [PacketEvents](https://modrinth.com/plugin/packetevents) 插件
- 或者插件会自动禁用尸体系统继续运行

### 2. 数据库连接失败

**错误**：`Communications link failure`

**检查项**：
1. MySQL 服务是否运行？
   ```bash
   systemctl status mysql
   ```
2. 配置文件中的 Host/Port/用户名/密码是否正确？
3. 防火墙是否阻止连接？
4. 如果不需要数据库，设置 `Database.Enabled: false`

### 3. Redis 连接失败

**错误**：`Failed to connect to any host resolved for DNS name`

**解决方案**：
1. 确认 Redis 服务运行中
2. 检查 Host 和 Port 配置
3. 如果单服运行，设置 `Redis.Enabled: false`

### 4. 插件无法加载

**检查**：
- Java 版本是否为 17+
- 服务器版本是否为 1.18.2+
- 查看完整错误日志

---

## 📊 性能优化建议

### 单服务器（< 100 玩家）
```yaml
Database:
  Enabled: true
Redis:
  Enabled: false  # 单服不需要
```

### 多服务器网络（> 100 玩家）
```yaml
Database:
  Enabled: true
Redis:
  Enabled: true
  
# HikariCP 连接池优化
# 在 DatabaseManager 中已配置：
MaximumPoolSize: 10
MinimumIdle: 2
```

---

## 🔄 更新流程

1. 备份配置文件夹：`plugins/MurderMystery/`
2. 停止服务器
3. 替换 jar 文件
4. 启动服务器，检查日志
5. 恢复配置（如有新配置项需手动添加）

---

## 📞 技术支持

- **日志位置**：`logs/latest.log`
- **配置位置**：`plugins/MurderMystery/`
- **数据库表**：`mm_players`, `mm_achievements`, `mm_game_history`

### 调试模式

启用详细日志输出（开发中可用）：
```yaml
Debug: true
```

---

## 🎮 首次设置游戏

1. 进入服务器
2. 执行命令：`/mm setup`
3. 按照提示设置：
   - 游戏区域
   - 玩家出生点
   - 金锭刷新点
   - 特殊物品位置
4. 保存配置：`/mm save`
5. 测试游戏：`/mmjoin example_arena`

---

## ⚠️ 安全提示

1. **密码安全**：不要在配置文件中使用弱密码
2. **权限管理**：正确配置 `plugin.yml` 中的权限节点
3. **备份**：定期备份数据库和配置文件
4. **更新**：及时更新插件和依赖以修复安全漏洞

---

**祝您游戏愉快！** 🎉
