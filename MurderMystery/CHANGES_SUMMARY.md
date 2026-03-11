# 更新总结

## 问题1：修改死亡消息广播逻辑 ✅

### 修改内容
- **凶手击杀**：只广播通用消息"凶手杀死了一名玩家！"，不透露受害者身份
- **侦探/好人误杀队友**：不广播，只私聊双方
- **侦探/好人击杀凶手**：广播胜利消息

### 修改文件
- `GameEndManager.java` - `sendDeathMessage`方法

---

## 问题2：修复尸体消失问题 ✅

### 修改内容
- 移除尸体的自动移除定时器
- 尸体保留到游戏结束（RESETTING状态）才清理
- 确保烟花效果正常（因为烟花需要尸体位置）

### 修改文件
- `CorpseManager.java` - `spawnCorpse`方法

---

## 问题3：添加管理员指令 ✅

### 新增指令
1. `/mm setcoins <玩家> <数量>` - 设置玩家硬币（最低0）
2. `/mm addcoins <玩家> <数量>` - 增加玩家硬币（最低0）
3. `/mm setlevel <玩家> <等级>` - 设置玩家等级（最低1）
4. `/mm addlevel <玩家> <等级>` - 增加玩家等级（最低1）
5. `/mm setexp <玩家> <经验>` - 设置玩家经验（最低0）
6. `/mm addexp <玩家> <经验>` - 增加玩家经验（最低0）

### 权限节点
- `murdermystery.admin.setcoins`
- `murdermystery.admin.addcoins`
- `murdermystery.admin.setlevel`
- `murdermystery.admin.addlevel`
- `murdermystery.admin.setexp`
- `murdermystery.admin.addexp`
- `murdermystery.admin` - 查看管理员命令帮助

### 修改文件
- `MainCommand.java` - 添加所有管理员指令处理方法

---

## 问题4：快速开始功能（进行中）

### 已完成
- 添加快速开始物品（绿色染料，槽位0）
- 添加`isQuickStartItem`检测方法
- 添加`giveWaitingItems(Player, boolean)`重载方法

### 待完成
- 更新ArenaManager中的物品发放逻辑（根据人数判断）
- 添加点击事件处理（5秒倒计时）
- 权限：`murdermystery.quickstart`

---

## 问题5：负数金币修复（待完成）

### 计划
- 在所有设置金币的地方添加`Math.max(0, amount)`检查
- 在数据库加载时自动修正负数金币
- 在DatabaseManager的loadPlayerStats中添加修正逻辑
