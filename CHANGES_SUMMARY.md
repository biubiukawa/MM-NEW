# MurderMystery Plugin - Bug Fixes and Updates

## 修复的Bug

### Bug 1: 杀手退出游戏显示"杀手：无"
**问题描述**: 当杀手退出游戏时，结算信息中显示"杀手：无"而不是显示退出玩家的名称。

**根本原因**: `displayGameSummary` 方法从 `arena.getPlayers()` 获取玩家列表，但退出的玩家已经从这个列表中移除。

**解决方案**:
- 在 `Arena` 类中添加了 `allGamePlayers` Map，用于跟踪游戏开始时的所有玩家
- 在游戏开始时（`startGame` 方法）填充 `allGamePlayers`
- 在 `endGame` 方法中使用 `allGamePlayers` 而不是 `players` 来显示结算信息
- 在 `resetArena` 方法中清理 `allGamePlayers` 防止内存泄漏

**修改的文件**:
- `Arena.java`: 添加 `allGamePlayers` 字段
- `ArenaManager.java`: 在游戏开始时填充 `allGamePlayers`，重置时清理
- `GameEndManager.java`: 使用 `allGamePlayers` 显示结算信息

### Bug 2: 双倍模式职业显示格式问题
**问题描述**: 双倍模式下多个相同职业的玩家需要显示为"侦探：xxx  yyy"格式，死亡玩家需要独立显示删除线。

**解决方案**:
- 修改了 `displayGameSummary` 方法中的职业列表格式化逻辑
- 每个玩家名称独立处理删除线格式（`&m玩家名&r&7`）
- 使用双空格分隔多个玩家名称，使显示更清晰

**修改的文件**:
- `GameEndManager.java`: 更新 `displayGameSummary` 方法的格式化逻辑

### Bug 3: 存活时间奖励计算错误（包含等待时间）
**问题描述**: 玩家在结算时显示的存活时间包含了在等待大厅的时间。例如：在大厅等待5分钟，游戏进行2分钟，显示"存活7分钟"。

**根本原因**: 
1. `GamePlayer` 的 `joinTime` 在玩家**加入竞技场**时设置（构造函数中）
2. 存活时间计算为 `当前时间 - joinTime`
3. 这导致存活时间包含了等待大厅的等待时间，而不是实际游戏时间

**解决方案**:
- 修改 `GamePlayer` 构造函数：`joinTime` 初始化为 0，不在加入竞技场时设置
- 在游戏开始时（`startGame` 方法）为所有玩家设置 `joinTime = gameStartTime`
- 这样存活时间只计算实际游戏时间，不包含等待时间
- 添加 `getSurvivalTime()` 方法自动计算存活时间（处理玩家仍存活的情况）
- 对退出玩家标记为死亡并应用退出惩罚

**修改的文件**:
- `GamePlayer.java`: 构造函数中 `joinTime` 初始化为 0，添加 `getSurvivalTime()` 方法
- `ArenaManager.java`: 在 `startGame()` 中设置所有玩家的 `joinTime`，在 `handlePlayerLeaveInGame` 中标记退出玩家死亡并应用惩罚

## 新增功能

### 占位符: 在线玩家总数
**功能描述**: 添加 `%mm_total_online%` 占位符，显示所有竞技场中的玩家总数。

**使用场景**: 可以在大厅显示当前有多少玩家正在游玩。

**实现方式**:
- 在 `PlaceholderAPIIntegration` 类中添加 `total_online` case
- 遍历所有竞技场并累加玩家数量

**修改的文件**:
- `PlaceholderAPIIntegration.java`: 添加 `total_online` 占位符

## 奖励系统逻辑审查

### 当前奖励事件处理逻辑

1. **击杀奖励** (`Combat.Kill`): 
   - 触发时机: 玩家击杀敌人时
   - 逻辑正确: ✓ 通过 `rewardKill` 方法处理，区分队友误杀

2. **首杀奖励** (`Combat.FirstBlood`):
   - 触发时机: 竞技场内第一个击杀
   - 逻辑正确: ✓ 使用 `firstBloodTracker` 跟踪每个竞技场

3. **连杀奖励** (`Combat.KillingSpree`):
   - 触发时机: 连续击杀不死亡
   - 逻辑正确: ✓ 玩家死亡时重置连杀数

4. **金锭奖励** (`Gold.PerGold`, `Gold.Milestones`):
   - 触发时机: 收集金锭时
   - 逻辑正确: ✓ 每次收集和里程碑都正确触发

5. **存活奖励** (`Survival.PerMinute`, `Survival.SurviveToEnd`):
   - 触发时机: 游戏结束时计算
   - 逻辑正确: ✓ 只对在游戏结束时仍在竞技场的玩家计算
   - 退出玩家: ✓ 不会获得存活奖励（已从玩家列表移除）

6. **游戏结果奖励** (`GameResult.Win/Loss/Draw`):
   - 触发时机: 游戏结束时
   - 逻辑正确: ✓ 根据玩家职业应用倍率

7. **特殊事件奖励** (`Special.*`):
   - 触发时机: 特定事件发生时
   - 逻辑正确: ✓ 各种特殊事件都有对应的触发条件

8. **角色特定奖励** (`RoleSpecific.*`):
   - 触发时机: 游戏结束时检查条件
   - 逻辑正确: ✓ 条件检查正确（如侦探保护平民数量、杀手快速胜利等）

9. **惩罚系统** (`Penalties.*`):
   - 队友误杀: ✓ 在 `rewardKill` 中正确处理
   - 提前离开: ✓ 新增逻辑，在 `handlePlayerLeaveInGame` 中应用

### 奖励系统总结
所有奖励事件的监听逻辑都符合预期，没有发现逻辑错误。退出玩家现在会：
- 被标记为死亡
- 应用退出惩罚
- 不会获得正常的游戏奖励（存活、胜利等）

## 技术细节

### 修改的类和方法

1. **Arena.java**
   - 新增字段: `allGamePlayers`
   - 修改构造函数: 初始化 `allGamePlayers`

2. **ArenaManager.java**
   - 修改 `startGame()`: 填充 `allGamePlayers`
   - 修改 `handlePlayerLeaveInGame()`: 标记退出玩家死亡，应用惩罚
   - 修改 `resetArena()`: 清理 `allGamePlayers`

3. **GamePlayer.java**
   - 新增方法: `getSurvivalTime()` - 自动计算存活时间

4. **GameEndManager.java**
   - 修改 `endGame()`: 使用 `allGamePlayers` 获取玩家列表
   - 修改 `displayGameSummary()`: 改进职业列表格式化

5. **PlaceholderAPIIntegration.java**
   - 新增占位符: `total_online`

## 测试建议

1. **测试杀手退出**:
   - 启动游戏，分配杀手角色
   - 杀手退出游戏
   - 验证结算信息显示杀手名称（带删除线）

2. **测试双倍模式**:
   - 启动双倍模式游戏（MULTI）
   - 验证结算信息显示多个侦探/杀手名称
   - 验证死亡玩家显示删除线

3. **测试退出惩罚**:
   - 玩家在游戏中途退出
   - 验证不会获得存活时间奖励
   - 验证应用了退出惩罚（-50经验，-20硬币）

4. **测试占位符**:
   - 在大厅使用 `%mm_total_online%` 占位符
   - 验证显示正确的在线玩家总数

## 兼容性

所有修改都是向后兼容的，不会影响现有功能。新增的字段和方法都有适当的初始化和清理逻辑。
