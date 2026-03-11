# Murder Mystery 插件文档

## 指令列表与权限 (Commands & Permissions)

| 指令 | 说明 | 需要的权限节点 | 默认拥有者 |
| --- | --- | --- | --- |
| `/mm reload` | 重新加载配置文件 | `murdermystery.command.reload` | OP |
| `/mm info` | 查看插件信息 | `murdermystery.admin` | OP |
| `/mm setup` | 设置竞技场和配置地图点位 | `murdermystery.command.setup` | OP |
| `/mmleave` 或 `/mml` | 退出当前游戏返回大厅 | `murdermystery.leave` | 所有玩家 |
| `/mmstats [玩家]` 或 `/mms` | 查看自己或他人的数据统计 | `murdermystery.stats` | 所有玩家 |
| `/mmarena` 或 `/mma` | 打开加入游戏的竞技场选择菜单 | `murdermystery.join` | 所有玩家 |
| `/mmservers` 或 `/mmserver` | 打开并查看所有大厅服务器的菜单 | `murdermystery.admin` | OP |

> 注意：
> `murdermystery.*` 给与所有权限。
> `murdermystery.vip` 用于授予VIP权限，比如跳过大厅加入限制等，默认为false。

---

## 占位符 (PlaceholderAPI Variables)

如果服务器安装了 **PlaceholderAPI** 插件，以下变量（PAPI占位符）可在计分板、聊天或任意支持的地方使用。

### 玩家统计数据变量 (Player Stats)
* `%mm_stats_wins%` - 玩家总获胜次数
* `%mm_stats_games%` - 玩家总游玩局数
* `%mm_stats_kills%` - 玩家总击杀数
* `%mm_stats_deaths%` - 玩家总死亡数
* `%mm_stats_gold%` - 玩家总收集金锭数
* `%mm_stats_longest_survival%` - 玩家最长存活时间
* `%mm_stats_murderer_chance%` - 玩家当前成为杀手的概率 (百分比)
* `%mm_stats_detective_chance%` - 玩家当前成为侦探的概率 (百分比)

---

## 计分板/TabList 变量 (Scoreboard / TabList Variables)

在 `messages.yml` 中配置的计分板或TabList支持以下变量：

### 全局变量
* `{arena}` - 当前竞技场的显示名称
* `{map}` - 当前竞技场使用的地图名称
* `{players}` - 当前竞技场内的玩家数量
* `{maxplayers}` - 竞技场的最大人数上限
* `{countdown}` - 开始游戏的倒计时秒数
* `{alive}` - 游戏中当前存活的人数
* `{time}` - 游戏剩余时间（格式：MM:SS）

### 玩家个人状态变量
* `{role}` - 你当前扮演的角色 (凶手/侦探/平民/旁观者)
* `{gold}` - 你当前持有的金锭数
* `{kills}` - 你在本局游戏中的击杀数
* `{bow_state}` - 侦探之弓当前的状态 ("&c已掉落" 或 "&a被持有")

---

## 游戏配置特殊机制说明

* **尸体系统**: 当玩家死亡时会在原地产生尸体，默认会在10秒后清理尸体（如果在游戏结束时，会在传送到大厅后的10秒内才清理）。
* **游戏结束传送**: 玩家在游戏结束后可以通过库存右键床或者泥土史莱姆球返回大厅或者立刻重新匹配；计时结束后会自动被强制退出竞技场传送到大厅服（如果在群组服环境下）。
* **弓掉落追踪**: 侦探死亡时掉落侦探之弓，平民捡起后会自动获得1支箭，所有平民会获得指南针来追踪侦探弓的位置。
* **最后一名平民追踪**: 如果全场只剩下一名平民存活，杀手会获得一个指南针直接追踪最后一名平民的位置（占用快捷栏 4 号槽位，即第 5 格）。
* **侦探捡金锭**: 侦探依然可以获取金锭增加统计分数（在 8 号槽位计数），但是不会消耗金锭去兑换箭矢。
* **双倍时间问题修复**: 计分板已重写为利用 `Team` 实体刷新前缀，无缝刷新，避免出现双时间行/闪烁BUG。
