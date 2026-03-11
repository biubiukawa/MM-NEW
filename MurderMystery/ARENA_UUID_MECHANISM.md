# 竞技场UUID和多节点识别机制说明

## 问题背景
在多服务器节点环境下，同一个竞技场ID（例如 `arena_1`）可能存在于不同的服务器节点上。需要确保：
1. 每个节点上的竞技场有独立的UUID
2. 地图选择器能将相同displayName的竞技场识别为同一组
3. 不同节点的竞技场不会互相覆盖

## 修复后的机制

### 1. UUID生成（动态）
**位置**: `Arena.java:65` 和 `ArenaManager.java:101-112`

```java
// 创建新竞技场时
public Arena(String id, String mapName, MurderMysteryPlugin plugin) {
    this.arenaUUID = UUID.randomUUID();  // 每个竞技场独立UUID
}

// 从配置加载时
if (uuidStr != null && !uuidStr.isEmpty()) {
    arena.setArenaUUID(UUID.fromString(uuidStr));
} else {
    arena.setArenaUUID(UUID.randomUUID());  // 没有UUID则生成新的
    Logger.info("Generated new UUID for arena " + arenaId);
}
```

**特点**：
- 每个节点上的竞技场都有**独立的UUID**
- UUID在创建时生成，保存到配置文件
- 插件重启后UUID保持不变（从配置读取）

### 2. Redis发布数据结构
**位置**: `Arena.java:171-186`

```java
public Map<String, Object> toRedisData() {
    data.put("id", id);                    // 竞技场ID（可能重复）
    data.put("serverName", serverName);    // 服务器节点名
    data.put("displayName", displayName);  // 显示名称（用于分组）
    data.put("arenaUUID", arenaUUID);      // 唯一UUID
    data.put("playerCount", players.size());
    data.put("maxPlayers", maxPlayers);
    // ... 其他数据
}
```

### 3. 远程竞技场存储（修复后）
**位置**: `ArenaManager.java:1063-1070`

```java
public void updateRemoteArenaInfo(Map<String, Object> data) {
    String arenaId = (String) data.get("id");
    String serverName = (String) data.get("serverName");
    if (arenaId != null && serverName != null) {
        String uniqueKey = serverName + ":" + arenaId;  // ✓ 使用组合key
        remoteArenas.put(uniqueKey, data);
    }
}
```

**修复前问题**：
```java
// ❌ 错误：只用arenaId作为key
remoteArenas.put(arenaId, data);
// 结果：server1:arena_1 会被 server2:arena_1 覆盖
```

**修复后效果**：
```java
// ✓ 正确：使用 serverName:arenaId 作为key
remoteArenas.put("server1:arena_1", data);
remoteArenas.put("server2:arena_1", data);
// 结果：两个竞技场都能正常存储和访问
```

### 4. 地图选择器分组逻辑
**位置**: `MapSelectorGUI.java:70-97`

```java
private void setLobbyContents(int[] slots) {
    Map<String, int[]> grouped = new LinkedHashMap<>();
    
    for (Map<String, Object> data : remoteArenas.values()) {
        String dn = (String) data.get("displayName");  // 按displayName分组
        if (dn == null) dn = (String) data.get("mapName");
        
        int[] counts = grouped.computeIfAbsent(dn, k -> new int[]{0, 0, 0});
        counts[2]++;  // 总竞技场数
        // ... 统计可用竞技场和玩家数
    }
}
```

**分组效果**：
- 所有 `displayName="天空之城"` 的竞技场会被归为一组
- 无论来自哪个服务器节点
- 显示时合并统计：空闲竞技场数、总玩家数

## 完整流程示例

### 场景：两个节点，同一地图ID

**服务器配置**：
- **Server1** (游戏服): `arena_1` (displayName="天空之城")
- **Server2** (游戏服): `arena_1` (displayName="天空之城")
- **Lobby** (大厅服): 无本地竞技场，从Redis读取

**数据流**：

1. **Server1启动**：
   ```
   Arena创建: id="arena_1", displayName="天空之城"
   UUID生成: arenaUUID="550e8400-e29b-41d4-a716-446655440000"
   Redis发布: serverName="server1", id="arena_1", displayName="天空之城"
   存储key: "server1:arena_1"
   ```

2. **Server2启动**：
   ```
   Arena创建: id="arena_1", displayName="天空之城"
   UUID生成: arenaUUID="7c9e6679-7425-40de-944b-e07fc1f90ae7"
   Redis发布: serverName="server2", id="arena_1", displayName="天空之城"
   存储key: "server2:arena_1"
   ```

3. **Lobby服接收**：
   ```
   remoteArenas = {
       "server1:arena_1": {id="arena_1", serverName="server1", displayName="天空之城", ...},
       "server2:arena_1": {id="arena_1", serverName="server2", displayName="天空之城", ...}
   }
   ```

4. **地图选择器显示**：
   ```
   分组结果:
   "天空之城" -> {
       空闲竞技场: 2个
       当前在线: 15名玩家 (server1: 8人 + server2: 7人)
   }
   ```

5. **玩家点击加入**：
   ```
   调用: joinBestArenaForMap(player, "CLASSIC", "天空之城")
   筛选: 所有displayName="天空之城"且gameMode="CLASSIC"的竞技场
   加权选择: 人多的竞技场权重更高
   连接: 通过BungeeCord连接到选中的服务器
   ```

## 关键优势

✅ **独立性**: 每个节点的竞技场有独立UUID，互不干扰
✅ **分组性**: 相同displayName的竞技场被识别为同一组
✅ **负载均衡**: 加权随机选择，人多的竞技场优先
✅ **容错性**: 节点下线后，其竞技场会在10秒后自动清理
✅ **扩展性**: 可以轻松添加更多节点，无需修改代码

## 注意事项

1. **displayName必须一致**: 如果要让不同节点的竞技场归为一组，必须确保displayName完全相同
2. **serverName必须唯一**: 每个节点的serverName必须不同，否则会互相覆盖
3. **Redis连接**: 必须确保所有节点都连接到同一个Redis服务器
4. **时间同步**: 建议服务器时间同步，避免timestamp判断出现问题

## 测试建议

1. 启动两个游戏节点，配置相同的arena_1
2. 检查Redis中是否有两条不同的记录
3. 在Lobby服打开地图选择器，确认显示为一组
4. 多次点击加入，观察是否会分配到不同节点
5. 关闭一个节点，10秒后确认GUI更新正确
