# MurderMystery - 现代化密室杀手插件

## 📋 简介

这是一个专为 CloudNet + BungeeCord 架构设计的现代化 Murder Mystery (密室杀手) Minecraft 游戏插件。支持多服务器动态扩容、Redis 跨服通信、完整的数据统计系统。

## ✨ 核心特性

### 🎮 游戏玩法
- **三种角色系统**
  - 凶手 (Murderer): 使用剑击杀所有玩家
  - 侦探 (Detective): 使用弓箭保护平民
  - 平民 (Innocent): 收集金锭换取弓箭
  
- **多种游戏模式**
  - 经典模式：1凶手 + 1侦探 + 平民
  - 多凶手模式：根据玩家数量动态分配
  - 自定义模式：完全可配置的角色分配
  - 限时模式：添加时间限制增加紧张感

### 🌐 多服务器支持
- **CloudNet v4 集成**
  - 自动检测服务器名称
  - 支持动态服务器扩容
  - 正则匹配区分 Lobby 和 Arena 服务器
  
- **Redis 跨服通信**
  - 竞技场状态实时同步
  - 跨服玩家匹配
  - 分布式数据共享
  
- **BungeeCord 支持**
  - 无缝跨服传送
  - 统一大厅系统
  - 智能负载均衡

### 📊 数据统计系统
- **MySQL/MariaDB 持久化**
  - 完整的玩家统计数据
  - 游戏历史记录
  - 成就系统
  - 等级经验系统
  
- **PlaceholderAPI 支持**
  - 丰富的占位符
  - 实时数据展示
  - 支持第三方插件集成

### 🎯 竞技场管理
- **四状态生命周期**
  - A. 等待/空闲状态 (WAITING)
  - B. 游戏中状态 (IN_GAME)
  - C. 结算状态 (ENDING)
  - D. 重置状态 (RESETTING)
  
- **智能匹配算法**
  - 综合算法：考虑延迟、人数、负载等
  - 优先同服务器匹配
  - 动态负载均衡
  - 地图偏好支持

### 👻 旁观者系统
- **功能完善**
  - 玩家传送菜单 (槽位0)
  - 旁观者设置 (槽位4)
  - 再来一局 (槽位7)
  - 返回大厅 (槽位8)
  
- **可自定义设置**
  - 4级飞行速度
  - 夜视开关
  - 旁观者可见性

### 💰 金锭经济系统
- **动态生成**
  - 定时生成金锭
  - 单点或全点生成模式
  - 可限制总数量
  
- **多重用途**
  - 平民换取弓箭
  - 侦探获得额外箭矢
  - 特殊道具购买（可扩展）

## 📦 安装

### 环境要求
- Minecraft 1.20.4+
- Java 17+
- Spigot/Paper 服务器
- CloudNet v4 (推荐)
- Redis (多服务器必需)
- MySQL/MariaDB (数据统计功能)

### 安装步骤

1. **下载插件**
   ```bash
   # 克隆仓库
   git clone <repository-url>
   cd MurderMystery
   
   # 使用 Maven 编译
   mvn clean package
   ```

2. **安装依赖**
   - 确保 Redis 服务器运行中
   - 创建 MySQL 数据库
   - 安装 PlaceholderAPI (可选)

3. **配置插件**
   - 将生成的 jar 文件放入 `plugins` 文件夹
   - 首次启动后编辑 `config.yml`
   - 配置 Redis 和数据库连接信息

4. **配置 CloudNet**
   - 创建 Lobby 服务器组 (例如: lobby-1, lobby-2)
   - 创建 Arena 服务器组 (例如: arena-1, arena-2)
   - 在两种服务器上都安装此插件

5. **设置竞技场**
   ```
   /mm setup create <竞技场ID>
   /mm setup setlobby <竞技场ID>
   /mm setup addspawn <竞技场ID>
   /mm setup addgold <竞技场ID>
   ```

## ⚙️ 配置

### config.yml
主配置文件，包含：
- 服务器识别设置
- Redis 连接配置
- 数据库配置
- 游戏规则设置
- 角色分配模式
- 物品设置

### messages.yml
所有游戏内消息的配置文件：
- 支持颜色代码 (&)
- 支持占位符 ({player}, {arena} 等)
- 完全可自定义

### arenas.yml
竞技场配置文件：
- 地图信息
- 出生点坐标
- 金锭生成点
- 游戏模式设置

## 🎮 命令

### 玩家命令
- `/mmjoin [竞技场]` - 加入游戏
- `/mmleave` - 离开游戏
- `/mmstats [玩家]` - 查看统计

### 管理员命令
- `/mm info` - 查看插件信息
- `/mm reload` - 重载配置
- `/mm setup` - 竞技场设置
- `/mm forcestart` - 强制开始游戏
- `/mm forcestop` - 强制停止游戏

## 🔌 占位符

使用 PlaceholderAPI:

### 当局游戏状态（实时）
```
%mm_state%          - 当前游戏状态（等待中/游戏中等）
%mm_arena%          - 所在竞技场地图名称
%mm_role%           - 当前角色（凶手/侦探/平民）
%mm_alive%          - 存活状态（存活 / 死亡）
%mm_kills%          - 本局击杀数
%mm_deaths%         - 本局死亡数
%mm_gold%           - 当前持有金锭数（可消费）
%mm_gold_collected% - 本局累计收集金锭总数
%mm_arrows%         - 当前持有箭矢数
%mm_score%          - 当前局分数（实时计算）
%mm_survival%       - 当前存活时长（秒）
%mm_players%        - 竞技场当前总玩家数
%mm_players_alive%  - 竞技场当前存活玩家数
%mm_bow_dropped%    - 侦探之弓是否已掉落（是 / 否）
%mm_countdown%      - 开始倒计时秒数（游戏中时显示"游戏中"）
```

### 历史统计数据
```
%mm_stats_games%              - 总游戏场次
%mm_stats_wins%               - 总胜利次数
%mm_stats_winrate%            - 胜率（如 56.3%）
%mm_stats_kills%              - 总击杀数
%mm_stats_deaths%             - 总死亡数
%mm_stats_kd%                 - K/D 比率
%mm_stats_gold%               - 历史累计收集金锭总数
%mm_stats_longest_survival%   - 最长存活时长（秒）
%mm_stats_level%              - 玩家等级
%mm_stats_exp%                - 当前经验值
%mm_stats_exp_next%           - 升至下一级所需经验值
%mm_stats_murderer_games%     - 凶手身份游戏场次
%mm_stats_murderer_wins%      - 凶手身份胜利次数
%mm_stats_detective_games%    - 侦探身份游戏场次
%mm_stats_detective_wins%     - 侦探身份胜利次数
%mm_stats_innocent_games%     - 平民身份游戏场次
%mm_stats_innocent_wins%      - 平民身份胜利次数
```

## 🏗️ 架构设计

### 多服务器架构
```
          CloudNet Controller
                  |
    +-------------+-------------+
    |                           |
Lobby Servers            Arena Servers
(lobby-1, lobby-2)      (arena-1, arena-2)
    |                           |
    +--------Redis--------------+
    |                           |
    +-------MySQL---------------+
```

### 竞技场状态机
```
WAITING -> STARTING -> IN_GAME -> ENDING -> RESETTING -> WAITING
   ↑                                                          |
   +----------------------------------------------------------+
```

## 🛠️ 开发

### 项目结构
```
src/main/java/com/minecraft/murdermystery/
├── arena/              # 竞技场核心逻辑
├── commands/           # 命令系统
├── config/             # 配置管理
├── database/           # 数据库层
├── integration/        # 第三方集成
├── listeners/          # 事件监听器
├── redis/              # Redis 通信
├── utils/              # 工具类
└── MurderMysteryPlugin.java
```

### API 使用
```java
// 获取 API 实例
MurderMysteryAPI api = plugin.getApi();

// 检查玩家是否在游戏中
boolean inGame = api.isInGame(player);

// 获取玩家数据
GamePlayer gamePlayer = api.getGamePlayer(player);

// 让玩家加入竞技场
api.joinArena(player, "arena_id");
```

## 📝 TODO

- [ ] 更多特殊道具（许愿台、神秘炼药锅等）
- [ ] 飞剑效果完整实现
- [ ] 尸体躺地系统 (PacketEvents)
- [ ] GUI 菜单系统
- [ ] 成就系统实现
- [ ] 更多游戏模式
- [ ] 地图投票系统
- [ ] 排行榜系统
- [ ] 皮肤系统
- [ ] VIP 特权系统

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

## 📄 许可证

MIT License

## 👥 作者

CustomDev - 2026

---

**注意**: 这是一个功能完整的插件框架，部分高级功能（如尸体系统、飞剑效果）需要进一步实现。插件已包含所有核心功能，可直接使用。
