# MurderMystery

> 专为 CloudNet + BungeeCord 群组服架构设计的现代化密室杀手插件

[![Minecraft](https://img.shields.io/badge/Minecraft-1.18.2%2B-green)](https://www.minecraft.net)
[![Java](https://img.shields.io/badge/Java-17%2B-orange)](https://adoptium.net)
[![CloudNet](https://img.shields.io/badge/CloudNet-v4-blue)](https://cloudnetservice.eu)
[![License](https://img.shields.io/badge/License-MIT-lightgrey)](LICENSE)

---

## 简介

MurderMystery 是一个功能完整的 Minecraft 小游戏插件，复刻并扩展了经典的密室杀手玩法。插件原生支持 **CloudNet v4 动态扩容**、**Redis 跨服实时通信**与 **MySQL 数据持久化**，可直接部署在多服务器环境中开箱即用。

---

## 核心功能

### 游戏玩法

**三种角色**

| 角色 | 描述 |
|------|------|
| 凶手 | 持剑潜伏，在所有人被发现前逐一猎杀 |
| 侦探 | 持弓守护，找出凶手将其击毙 |
| 平民 | 收集地图上的金锭兑换弓箭，协助侦探或独立反杀 |

**游戏机制亮点**

- 侦探死亡后弓掉落，平民捡起可获得箭矢；全体平民获得指南针追踪弓的位置
- 最后一名平民存活时，凶手获得指南针直接锁定目标
- 死亡时自动播放玩家自定义的**遗言**
- 尸体系统：玩家死亡后在原地留下尸体，游戏结束前保留

**游戏模式**

- 经典模式：1 凶手 + 1 侦探 + 若干平民
- 多凶手模式：根据玩家数动态增加凶手数量
- 限时模式：加入时间压力，增加紧张感

### 多服务器支持

```
        CloudNet Controller
                |
  +-------------+-------------+
  |                           |
Lobby 服务器              Arena 服务器
(lobby-1, lobby-2 ...)   (arena-1, arena-2 ...)
  |                           |
  +--------  Redis  ----------+
  |                           |
  +--------  MySQL  ----------+
```

- **CloudNet v4** 自动检测服务器名称，正则匹配区分大厅与竞技场
- **Redis** 实时同步竞技场状态，支持跨服匹配与负载均衡
- **BungeeCord** 无缝跨服传送，统一大厅系统

### 商店系统

二级商店菜单，货币为游戏内**硬币**：

**刀具商店** — 6 种刀具，每种独立的击杀粒子效果与音效

| 刀具 | 价格 | 击杀特效 |
|------|------|----------|
| 铁剑（默认） | 免费 | 烟雾 |
| 木剑 | 500 | 火花 |
| 金剑 | 1500 | 金色光芒 |
| 骨头棒 | 2000 | 骨粉爆发 |
| 烈焰棒 | 2500 | 火焰 |
| 钻石剑 | 3000 | 钻石闪光 |

**遗言商店** — 40 条可购买的死亡遗言，价格从 100 到 600 硬币，支持自定义添加

### 数据统计

- MySQL/MariaDB 持久化全量玩家数据
- 完整的等级与经验值系统
- PlaceholderAPI 占位符支持（当局实时数据 + 历史统计）
- 管理员指令可直接调整玩家硬币、等级、经验

### 竞技场管理

- 四状态生命周期：`WAITING → STARTING → IN_GAME → ENDING → RESETTING`
- GUI 可视化设置出生点、金锭生成点
- 智能匹配：综合延迟、人数、服务器负载等多维度排序

### 旁观者系统

死亡后进入旁观模式，快捷栏提供：

| 槽位 | 功能 |
|------|------|
| 0 | 玩家传送菜单 |
| 4 | 旁观设置（飞行速度、夜视、可见性） |
| 7 | 再来一局 |
| 8 | 返回大厅 |

---

## 安装

### 环境要求

- Spigot / Paper 1.18.2+
- Java 17+
- Redis（多服务器必需）
- MySQL / MariaDB（数据统计必需）
- CloudNet v4（推荐，可选）

### 快速部署

```bash
# 1. 克隆并编译
git clone <repository-url>
cd MM-NEW/MurderMystery
mvn clean package

# 2. 将 target/MurderMystery-*.jar 放入服务器 plugins/ 目录
# 3. 启动服务器，生成配置文件后编辑 config.yml 填写 Redis / MySQL 连接信息
# 4. 重启服务器完成初始化
```

### 竞技场设置

```
/mm setup create <竞技场ID>    # 创建竞技场
/mm setup setlobby <竞技场ID>  # 设置大厅传送点
/mm setup addspawn <竞技场ID>  # 添加玩家出生点
/mm setup addgold <竞技场ID>   # 添加金锭生成点
```

---

## 指令 & 权限

### 玩家指令

| 指令 | 别名 | 说明 |
|------|------|------|
| `/mmarena` | `/mma` | 打开竞技场选择菜单 |
| `/mmleave` | `/mml` | 离开当前游戏 |
| `/mmstats [玩家]` | `/mms` | 查看统计数据 |

### 管理员指令

| 指令 | 说明 |
|------|------|
| `/mm setup` | 竞技场设置 |
| `/mm reload` | 重载所有配置 |
| `/mm info` | 查看插件信息 |
| `/mm forcestart` | 强制开始游戏 |
| `/mm forcestop` | 强制停止游戏 |
| `/mm setcoins <玩家> <数量>` | 设置玩家硬币 |
| `/mm setlevel <玩家> <等级>` | 设置玩家等级 |
| `/mm setexp <玩家> <经验>` | 设置玩家经验 |

**权限节点**：`murdermystery.*` 授予全部权限，`murdermystery.vip` 开启 VIP 特权（跳过满员限制等）。

---

## PlaceholderAPI 占位符

### 当局实时

```
%mm_state%           当前游戏状态
%mm_role%            当前角色
%mm_alive%           存活状态
%mm_kills%           本局击杀数
%mm_gold%            持有金锭数
%mm_countdown%       开始倒计时
%mm_players_alive%   竞技场存活人数
```

### 历史统计

```
%mm_stats_games%         总场次
%mm_stats_wins%          总胜场
%mm_stats_winrate%       胜率
%mm_stats_kd%            K/D 比
%mm_stats_level%         等级
%mm_stats_knives_owned%  已解锁刀具数
```

完整占位符列表见 [Documentation.md](MurderMystery/Documentation.md)。

---

## 配置文件

| 文件 | 说明 |
|------|------|
| `config.yml` | 主配置：服务器识别、Redis、数据库、游戏规则 |
| `messages.yml` | 全部游戏内消息，支持颜色代码与占位符 |
| `arenas.yml` | 竞技场数据（自动管理，一般无需手动编辑） |
| `shop.yml` | 商店配置：刀具、遗言、价格、GUI 布局 |
| `rewards.yml` | 胜利奖励配置 |

---

## 项目结构

```
MurderMystery/src/main/java/com/minecraft/murdermystery/
├── arena/          竞技场核心逻辑与状态机
├── commands/       指令系统
├── config/         配置管理
├── database/       MySQL 数据库层
├── gui/            所有 GUI 界面
├── integration/    PlaceholderAPI / CloudNet 集成
├── listeners/      事件监听器
├── redis/          Redis 跨服通信
└── utils/          工具类
```

---

## TODO

- [ ] 飞剑特效完整实现
- [ ] 地图投票系统
- [ ] 排行榜 GUI
- [ ] 成就系统
- [ ] VIP 皮肤特权
- [ ] 更多游戏模式

---

## 文档

- [完整文档](MurderMystery/Documentation.md) — 指令、权限、占位符详细说明
- [商店系统](MurderMystery/SHOP_SYSTEM.md) — 刀具与遗言商店配置指南
- [奖励系统](MurderMystery/REWARDS_SYSTEM.md) — 胜利奖励配置
- [部署指南](MurderMystery/DEPLOYMENT.md) — 生产环境部署说明
- [版本兼容](MurderMystery/VERSION_1.18.2_COMPATIBILITY.md) — 1.18.2 兼容性说明

---

## 许可证

[MIT](LICENSE) © CustomDev 2026
