# 金锭和弓箭系统修复总结

## 修复的问题

### 1. ✅ 重复弓箭问题
**问题描述**：普通玩家已经有正义之弓或侦探之弓时，凑齐10个金锭仍会再获得一套正义之弓。

**修复位置**：`GoldListener.java:82-117`

**修复方案**：
```java
// 检查玩家是否已经拥有弓（正义之弓或侦探之弓）
boolean hasBow = false;
for (ItemStack invItem : player.getInventory().getContents()) {
    if (invItem != null && invItem.getType() == Material.BOW) {
        if (plugin.getGameItemManager().isInnocentBow(invItem) || 
            plugin.getGameItemManager().isDetectiveBow(invItem)) {
            hasBow = true;
            break;
        }
    }
}

// 只有在没有弓的情况下才给予新弓
if (!hasBow) {
    // 给予正义之弓和箭
}
```

**效果**：
- ✅ 玩家有正义之弓时，凑齐10金锭不会再给弓
- ✅ 玩家有侦探之弓时，凑齐10金锭不会再给弓
- ✅ 金锭仍然会被扣除（避免无限囤积）

### 2. ✅ 侦探之弓覆盖逻辑
**问题描述**：需要确认捡起侦探之弓后能正确覆盖正义之弓。

**验证位置**：`GameListener.java:528-533`

**现有逻辑**（已正确）：
```java
// 移除背包中的正义之弓（如果有的话），确保只使用侦探之弓
for (ItemStack invItem : player.getInventory().getContents()) {
    if (invItem != null && plugin.getGameItemManager().isInnocentBow(invItem)) {
        player.getInventory().remove(invItem);
    }
}
```

**效果**：
- ✅ 捡起侦探之弓时自动移除正义之弓
- ✅ 确保玩家只使用侦探之弓（无限箭）
- ✅ 自动给予1支箭（无限附魔需要至少1支箭）

### 3. ✅ 杀手可以捡起金锭
**问题描述**：杀手无法捡起金锭，会暴露身份。需要让杀手也能捡金锭但不能兑换。

**修复位置**：`GoldListener.java:35-77`

**修复方案**：
```java
// 移除了原来阻止杀手捡金锭的代码
// if (gp.getRole() == Role.MURDERER) {
//     event.setCancelled(true);
//     return;
// }

// 为杀手显示特殊的金锭说明
if (gp.getRole() == Role.MURDERER) {
    meta.setLore(java.util.Arrays.asList(
        ChatColor.translateAlternateColorCodes('&', "&7收集的金锭"),
        ChatColor.translateAlternateColorCodes('&', "&c杀手无法兑换物品")
    ));
}

// 只有平民才能兑换弓箭
if (gp.getRole() == Role.INNOCENT && gp.getGoldIngots() >= bowCost) {
    // 兑换逻辑
}
```

**效果**：
- ✅ 杀手可以捡起金锭（不暴露身份）
- ✅ 金锭显示在8号槽位，带有"杀手无法兑换物品"提示
- ✅ 杀手无法用金锭兑换弓箭
- ✅ 为未来金锭多用途开发预留空间

### 4. ✅ 游戏结束时保留杀手的刀
**问题描述**：游戏结束时发放"再来一局"和"返回大厅"物品时，杀手0号槽位的刀会被清空。

**修复位置**：`GameItemManager.java:178-221`

**修复方案**：
```java
private void giveSpectatorItems(Player player) {
    // 保存杀手的刀（如果存在）
    ItemStack slot0Item = player.getInventory().getItem(0);
    boolean hasMurdererKnife = slot0Item != null && isMurdererSword(slot0Item);
    
    // ... 创建物品 ...
    
    // 不覆盖杀手的刀
    if (!hasMurdererKnife) {
        player.getInventory().setItem(0, compass);
    }
    player.getInventory().setItem(4, settings);
    player.getInventory().setItem(7, playAgain);
    player.getInventory().setItem(8, returnLobby);
}
```

**效果**：
- ✅ 杀手游戏结束时0号槽位的刀不会被清空
- ✅ 其他玩家正常获得指南针（0号槽位）
- ✅ 所有玩家都能正常获得其他结束游戏物品

## 金锭配置说明

### 配置文件位置
`config.yml:85-97`

### 金锭生成配置
```yaml
Gold:
  SpawnInterval: 10  # 金锭生成间隔（秒）
  SpawnMode: "single"  # 生成模式：single（单点随机）/ all（所有点）
  LimitEnabled: true   # 限制：已有金锭的点不再生成
  MultipleAtSamePoint: false  # 允许同一点多个金锭（覆盖LimitEnabled）
```

### 金锭兑换配置
```yaml
Gold:
  BowCost: 10  # 兑换弓箭需要的金锭数量
  BowArrows: 3  # 兑换弓箭时获得的箭数量
```

### 配置说明

**SpawnInterval（生成间隔）**
- 默认：10秒
- 说明：每隔多少秒生成一次金锭
- 建议：5-15秒之间

**SpawnMode（生成模式）**
- `single`：每次在一个随机点生成1个金锭
- `all`：每次在所有生成点生成金锭
- 建议：使用 `single` 避免金锭过多

**LimitEnabled（限制已有金锭的点）**
- `true`：已有金锭的点不会再生成
- `false`：所有点都可能生成
- 建议：设为 `true` 避免金锭堆积

**MultipleAtSamePoint（同点多个金锭）**
- `true`：允许同一点生成多个金锭
- `false`：同一点只能有一个金锭
- 说明：此选项会覆盖 `LimitEnabled`

**BowCost（弓箭成本）**
- 默认：10个金锭
- 说明：平民兑换弓箭需要的金锭数量
- 建议：8-12之间

**BowArrows（箭数量）**
- 默认：3支箭
- 说明：兑换弓箭时获得的箭数量
- 注意：正义之弓没有无限附魔，箭用完就没了

## 金锭系统工作流程

### 平民（INNOCENT）
1. 捡起金锭 → 8号槽位显示金锭数量
2. 凑齐10个 → 自动检查是否已有弓
3. 没有弓 → 扣除10金锭，给予正义之弓+3支箭
4. 已有弓 → 不给弓，金锭继续累积
5. 捡起侦探之弓 → 自动移除正义之弓

### 侦探（DETECTIVE）
1. 开局获得侦探之弓（无限箭）
2. 可以捡金锭（计入分数）
3. 不能兑换物品

### 杀手（MURDERER）
1. 可以捡起金锭（不暴露身份）
2. 金锭显示"杀手无法兑换物品"
3. 不能兑换弓箭
4. 游戏结束时刀不会被清空

## 测试建议

### 测试场景1：重复弓箭
1. 作为平民收集10个金锭获得正义之弓
2. 继续收集10个金锭
3. **预期**：不会再获得弓，金锭继续累积

### 测试场景2：侦探之弓覆盖
1. 作为平民收集10个金锭获得正义之弓
2. 捡起侦探之弓
3. **预期**：正义之弓被移除，只保留侦探之弓

### 测试场景3：杀手捡金锭
1. 作为杀手捡起金锭
2. 收集10个金锭
3. **预期**：可以捡起，8号槽位显示金锭，但不会兑换弓箭

### 测试场景4：杀手刀保留
1. 作为杀手进入游戏
2. 游戏结束（任何结果）
3. **预期**：0号槽位的刀仍然存在，其他槽位正常显示结束游戏物品

## 未来扩展建议

### 金锭多用途
- 杀手可以用金锭购买特殊能力（加速、隐身等）
- 平民可以用金锭购买防护道具
- 侦探可以用金锭换取额外箭矢

### 配置扩展
```yaml
Gold:
  MurdererCanExchange: true  # 杀手是否可以兑换物品
  MurdererExchangeItems:     # 杀手可兑换的物品
    - type: "SPEED"
      cost: 5
    - type: "INVISIBILITY"
      cost: 10
```
