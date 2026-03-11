# 🎁 奖励系统使用文档

## 📋 系统概述

MurderMystery插件现已集成完整的**事件驱动奖励系统**，玩家通过游戏内的各种行为获得**经验**和**硬币**奖励。

### 核心功能

- ✅ **经验系统** - 玩家通过游戏升级，等级公式：`level * 1000` 经验
- ✅ **硬币系统** - 玩家获得硬币用于购买遗言（50硬币/个）
- ✅ **事件奖励** - 每个游戏事件都可独立配置奖励
- ✅ **实时反馈** - 击杀、金锭等事件立即显示奖励
- ✅ **结算界面** - 游戏结束时展示详细的奖励明细
- ✅ **热更新** - 支持 `/mm reload` 重载配置

---

## 🎮 玩家体验流程

### 游戏中
```
[奖励] 收集金锭 +5经验 +2硬币
[奖励] 击杀 +50经验 +10硬币
[奖励] 首杀 +30经验 +15硬币
[奖励] 三连杀 +50经验 +20硬币
```

### 游戏结束
```
========== 奖励汇总 ==========

  • 击杀 → +50 经验 +10 硬币
  • 首杀 → +30 经验 +15 硬币
  • 收集金锭 → +15 经验 +6 硬币
  • 存活 3分钟 → +30 经验 +9 硬币
  • 存活到最后 → +50 经验 +20 硬币
  • 胜利 → +300 经验 +75 硬币

  总计: +475 经验 | +135 硬币

  ★ 等级提升! 5 → 6 ★

  当前等级: 6 | 经验: 475/6000
  硬币余额: 285

================================
```

---

## ⚙️ 配置文件说明

### rewards.yml 结构

```yaml
# 游戏结果奖励
GameResult:
  Win:
    Experience: 200
    Coins: 50
    RoleMultipliers:
      MURDERER: 1.5    # 杀手胜利1.5倍奖励
      DETECTIVE: 1.2
      INNOCENT: 1.0

# 击杀奖励
Combat:
  Kill:
    Experience: 50
    Coins: 10
  FirstBlood:
    Experience: 30
    Coins: 15
  KillingSpree:
    Enabled: true
    Streaks:
      3:  # 三连杀
        Experience: 50
        Coins: 20

# 金锭奖励
Gold:
  PerGold:
    Experience: 5
    Coins: 2
  Milestones:
    Enabled: true
    Thresholds:
      10:  # 收集10个金锭
        Experience: 50
        Coins: 25

# 存活奖励
Survival:
  PerMinute:
    Experience: 10
    Coins: 3
  SurviveToEnd:
    Experience: 50
    Coins: 20

# 特殊事件
Special:
  DetectiveBow:
    PickupAsBystander:
      Experience: 30
      Coins: 15
    KillMurdererWithBow:
      Experience: 100
      Coins: 50
  PerfectGame:  # 完美犯罪
    Experience: 300
    Coins: 100
  ClutchKill:  # 英雄救场
    Experience: 150
    Coins: 60

# 角色特定奖励
RoleSpecific:
  Detective:
    ProtectInnocents:
      MinInnocentsAlive: 3  # 至少3个平民存活
      Experience: 80
      Coins: 30
  Murderer:
    QuickVictory:
      MaxSeconds: 300  # 5分钟内获胜
      Experience: 100
      Coins: 40

# 惩罚系统
Penalties:
  Enabled: true
  TeamKill:
    Experience: -30
    Coins: -10
```

---

## 🎯 奖励触发事件

### 自动触发事件

| 事件 | 触发时机 | 默认奖励 |
|------|---------|---------|
| **击杀** | 击杀敌人 | +50经验 +10硬币 |
| **首杀** | 本局第一个击杀 | +30经验 +15硬币 |
| **连杀** | 连续击杀3/5/7次 | +50/100/200经验 |
| **金锭** | 每拾取1个金锭 | +5经验 +2硬币 |
| **金锭里程碑** | 收集5/10/20个 | +20/50/100经验 |
| **存活** | 每分钟存活 | +10经验 +3硬币 |
| **存活到最后** | 游戏结束时存活 | +50经验 +20硬币 |
| **胜利** | 游戏胜利 | +200经验 +50硬币 |
| **失败** | 游戏失败 | +50经验 +10硬币 |

### 条件触发事件

| 事件 | 触发条件 | 默认奖励 |
|------|---------|---------|
| **拾取侦探之弓** | 平民拾取 | +30经验 +15硬币 |
| **用弓击杀凶手** | 平民/侦探用弓击杀 | +100经验 +50硬币 |
| **完美犯罪** | 杀手全杀且不死 | +300经验 +100硬币 |
| **英雄救场** | 最后一人击杀凶手 | +150经验 +60硬币 |
| **保护平民** | 侦探胜利且3+平民存活 | +80经验 +30硬币 |
| **闪电战** | 杀手5分钟内获胜 | +100经验 +40硬币 |
| **获得弓箭** | 平民兑换弓箭 | +25经验 +10硬币 |

### 惩罚事件

| 事件 | 触发条件 | 默认惩罚 |
|------|---------|---------|
| **误杀队友** | 射杀队友 | -30经验 -10硬币 |
| **提前离开** | 游戏中退出 | -50经验 -20硬币 |

---

## 🔧 配置调整建议

### 平衡性调整

**提高金锭价值**（鼓励收集）
```yaml
Gold:
  PerGold:
    Experience: 10  # 原5
    Coins: 5        # 原2
```

**降低胜利奖励**（避免躺赢）
```yaml
GameResult:
  Win:
    Experience: 100  # 原200
    Coins: 30        # 原50
```

**增加击杀奖励**（鼓励主动）
```yaml
Combat:
  Kill:
    Experience: 80   # 原50
    Coins: 15        # 原10
```

### 关闭某些功能

**关闭连杀奖励**
```yaml
Combat:
  KillingSpree:
    Enabled: false
```

**关闭惩罚系统**
```yaml
Penalties:
  Enabled: false
```

**关闭实时奖励提示**
```yaml
Display:
  ShowInstantRewards: false
```

---

## 🛠️ 管理员命令

```bash
# 重载所有配置（包括奖励配置）
/mm reload

# 查看插件信息
/mm info
```

---

## 📊 数据库字段

### PlayerStats 表新增字段

```sql
coins INT DEFAULT 0                  -- 硬币余额
unlocked_death_words TEXT            -- 已解锁遗言ID（逗号分隔）
selected_death_word INT DEFAULT 0    -- 选中的遗言ID
level INT DEFAULT 1                  -- 玩家等级
experience INT DEFAULT 0             -- 当前经验值
```

---

## 🎨 自定义奖励事件

### 添加新的特殊事件

在 `rewards.yml` 中添加：
```yaml
Special:
  MyCustomEvent:
    Experience: 100
    Coins: 50
    Description: "自定义事件"
```

在代码中触发：
```java
plugin.getRewardManager().rewardSpecialEvent(player, "MyCustomEvent");
```

### 添加新的角色特定奖励

```yaml
RoleSpecific:
  INNOCENT:
    MyCustomReward:
      MinKills: 3  # 自定义条件
      Experience: 150
      Coins: 60
      Description: "三杀成就"
```

在代码中触发：
```java
Map<String, Object> conditions = new HashMap<>();
conditions.put("MinKills", player.getKills());
plugin.getRewardManager().rewardRoleSpecific(
    player, Role.INNOCENT, "MyCustomReward", conditions
);
```

---

## 🐛 边缘情况处理

### 已处理的鲁棒性问题

✅ **玩家中途退出** - 奖励记录自动清理，不会累积到下一局  
✅ **跨服数据同步** - 使用合并策略防止数据覆盖  
✅ **负数奖励** - 支持惩罚系统，硬币可为负数  
✅ **等级计算** - 自动处理升级，支持连续升多级  
✅ **配置热更新** - 不影响正在进行的游戏  
✅ **空指针保护** - 所有奖励方法都有null检查  
✅ **连杀重置** - 玩家死亡时自动重置连杀计数  
✅ **首杀竞争** - 使用ConcurrentHashMap防止并发问题  

---

## 📈 性能优化

- 使用 `ConcurrentHashMap` 存储玩家奖励，支持高并发
- 奖励计算在游戏结束时批量处理，减少数据库操作
- 实时奖励消息异步发送，不阻塞游戏逻辑
- 奖励记录在玩家离开时自动清理，防止内存泄漏

---

## 🎓 最佳实践

1. **定期备份** `rewards.yml` 配置文件
2. **测试调整** 在测试服调整奖励值后再应用到正式服
3. **监控经济** 定期检查玩家硬币分布，避免通货膨胀
4. **收集反馈** 根据玩家反馈调整奖励平衡性
5. **版本控制** 记录每次配置修改，便于回滚

---

## 📞 技术支持

如遇问题，请检查：
1. 控制台是否有错误日志
2. `rewards.yml` 格式是否正确（YAML语法）
3. 数据库连接是否正常
4. 是否执行了 `/mm reload`

---

**系统版本**: v2.0  
**最后更新**: 2026-03-10  
**作者**: MurderMystery开发团队
