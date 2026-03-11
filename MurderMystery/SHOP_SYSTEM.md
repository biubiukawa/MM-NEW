# 🛒 商店系统完整文档

## 📋 系统概述

MurderMystery插件现已重构为**完整的二级商店系统**，包含**刀具商店**和**遗言商店**两大模块。

### 核心功能

- ✅ **二级菜单** - 主商店 → 刀具商店/遗言商店
- ✅ **刀具系统** - 6种刀具，每种都有独特的击杀粒子效果和音效
- ✅ **遗言系统** - 40条遗言，从配置文件加载，价格可调
- ✅ **完全配置化** - 所有刀具、遗言、价格都在shop.yml中配置
- ✅ **数据持久化** - 购买记录和选择保存到数据库
- ✅ **兼容旧数据** - 自动兼容已购买遗言的玩家
- ✅ **热更新支持** - `/mm reload` 重载所有配置

---

## 🎮 玩家使用流程

### 打开商店
```
方式1: 使用大厅物品（如果配置了商店物品）
方式2: 使用命令（如果配置了商店命令）
方式3: 旁观者物品栏中的商店按钮
```

### 商店导航
```
主商店
├── 刀具商店 (左侧按钮)
│   ├── 木剑 (500硬币)
│   ├── 铁剑 (默认免费)
│   ├── 金剑 (1500硬币)
│   ├── 钻石剑 (3000硬币)
│   ├── 骨头棒 (2000硬币)
│   └── 烈焰棒 (2500硬币)
│
└── 遗言商店 (右侧按钮)
    ├── 遗言 #0 (默认免费)
    ├── 遗言 #1-10 (100-200硬币)
    ├── 遗言 #11-20 (250-350硬币)
    ├── 遗言 #21-30 (400-450硬币)
    └── 遗言 #31-39 (500-600硬币)
```

---

## 🔪 刀具系统详解

### 刀具列表

| 刀具 | 材质 | 价格 | 粒子效果 | 音效 | 特点 |
|------|------|------|---------|------|------|
| **木剑** | WOOD_SWORD | 500 | 火花 | 木头碰撞 | 基础刀具 |
| **铁剑** | IRON_SWORD | 0 | 烟雾 | 金属碰撞 | 默认刀具 |
| **金剑** | GOLD_SWORD | 1500 | 金色光芒 | 金属共鸣 | 华丽刀具 |
| **钻石剑** | DIAMOND_SWORD | 3000 | 钻石闪光 | 水晶碰撞 | 高级刀具 |
| **骨头棒** | BONE | 2000 | 骨粉 | 骨头断裂 | 特殊刀具 |
| **烈焰棒** | BLAZE_ROD | 2500 | 火焰 | 烈焰燃烧 | 传奇刀具 |

### 刀具效果展示

**击杀效果触发时机**：
- 凶手使用刀具击杀玩家时
- 在受害者位置生成30个粒子
- 播放对应的音效给附近玩家

**粒子效果范围**：
- 粒子扩散范围：0.5格
- 音效播放范围：默认音效范围

### 刀具购买流程

1. 打开主商店 → 点击"刀具商店"
2. 查看刀具列表，每个刀具显示：
   - 刀具名称和材质
   - 击杀粒子效果说明
   - 击杀音效说明
   - 价格（硬币）
   - 拥有状态
3. 点击未拥有的刀具购买
4. 点击已拥有的刀具装备

---

## 💬 遗言系统详解

### 遗言分类

**默认遗言** (免费)
- ID 0: "我死了..."

**基础遗言** (100-150硬币)
- ID 1-7: 基础提示类遗言
- 例如："凶手是谁？"、"救命啊！"

**进阶遗言** (200-300硬币)
- ID 8-19: 进阶推理类遗言
- 例如："凶手就在你们中间！"、"我看到了真相..."

**高级遗言** (350-450硬币)
- ID 20-31: 高级诅咒类遗言
- 例如："凶手，你逃不掉的！"、"我的灵魂会追随凶手..."

**传奇遗言** (500-600硬币)
- ID 32-39: 传奇警告类遗言
- 例如："凶手就在你们身边！快跑！"、"我用生命换来了真相..."

### 遗言购买流程

1. 打开主商店 → 点击"遗言商店"
2. 浏览遗言列表（支持翻页）
3. 点击未解锁的遗言购买
4. 点击已解锁的遗言装备
5. 死亡时自动显示装备的遗言

---

## ⚙️ 配置文件详解

### shop.yml 结构

```yaml
# 刀具商店配置
Knives:
  Types:
    WOOD_SWORD:
      DisplayName: "&6木剑"
      Material: WOOD_SWORD
      Price: 500
      Lore:
        - "&7基础刀具"
        - "&7击杀粒子: &e火花"
        - "&7击杀音效: &e木头碰撞"
      Particle: "VILLAGER_HAPPY"
      Sound: "BLOCK_WOOD_HIT"

# 遗言商店配置
DeathWords:
  Words:
    0:
      Text: "我死了..."
      Price: 0
      Default: true
    1:
      Text: "凶手是谁？"
      Price: 100

# GUI配置
GUI:
  MainShop:
    Title: "&6&l商店"
    Size: 27
    Items:
      Knives:
        Slot: 11
        Material: IRON_SWORD
        DisplayName: "&c&l刀具商店"
```

### 配置说明

**刀具配置项**：
- `DisplayName`: 显示名称（支持颜色代码）
- `Material`: 材质类型（必须是有效的Minecraft材质）
- `Price`: 价格（0表示免费/默认）
- `Lore`: 物品描述
- `Particle`: 粒子效果名称（兼容1.8-1.18.2）
- `Sound`: 音效名称（兼容1.8-1.18.2）

**遗言配置项**：
- `Text`: 遗言文本（支持颜色代码）
- `Price`: 价格（0表示免费）
- `Default`: 是否为默认遗言（true/false）

---

## 💾 数据库字段

### 新增字段

```sql
-- 刀具相关
unlocked_knives TEXT              -- 已解锁刀具ID（逗号分隔）
selected_knife VARCHAR(32)        -- 选中的刀具ID

-- 遗言相关（已存在，无需修改）
unlocked_death_words TEXT         -- 已解锁遗言ID（逗号分隔）
selected_death_word INT           -- 选中的遗言ID
```

### 数据迁移

**自动兼容**：
- 旧玩家数据会自动添加新字段
- `unlocked_knives` 默认为空
- `selected_knife` 默认为 "IRON_SWORD"
- 已购买的遗言数据完全兼容

---

## 🎯 占位符支持

### 新增占位符

| 占位符 | 说明 | 示例输出 |
|--------|------|---------|
| `%mm_stats_knives_owned%` | 拥有的刀具数量 | `3` |
| `%mm_stats_death_words_owned%` | 拥有的遗言数量 | `15` |
| `%mm_stats_selected_knife%` | 当前装备的刀具ID | `DIAMOND_SWORD` |
| `%mm_stats_selected_death_word%` | 当前装备的遗言ID | `25` |

### 使用示例

**在记分板中显示**：
```yaml
scoreboard:
  lines:
    - "&6刀具: &e%mm_stats_knives_owned%&7/&e6"
    - "&e遗言: &f%mm_stats_death_words_owned%&7/&f40"
    - "&7当前刀具: &f%mm_stats_selected_knife%"
```

---

## 🔧 管理员操作

### 热更新配置

```bash
/mm reload
```

**重载内容**：
- ✅ shop.yml 配置文件
- ✅ 刀具列表（6种）
- ✅ 遗言列表（40条）
- ✅ GUI配置
- ✅ 价格配置

**输出示例**：
```
§a配置文件已重新加载！
§7已重载: config.yml, messages.yml, rewards.yml, shop.yml
§7已重载刀具: 6 种
§7已重载遗言: 40 条
```

### 添加新刀具

1. 编辑 `shop.yml`
2. 在 `Knives.Types` 下添加新刀具：
```yaml
NETHERITE_SWORD:
  DisplayName: "&5下界合金剑"
  Material: NETHERITE_SWORD
  Price: 5000
  Lore:
    - "&7终极刀具"
    - "&7击杀粒子: &5紫色光芒"
    - "&7击杀音效: &5下界之音"
  Particle: "PORTAL"
  Sound: "BLOCK_PORTAL_AMBIENT"
```
3. 执行 `/mm reload`

### 添加新遗言

1. 编辑 `shop.yml`
2. 在 `DeathWords.Words` 下添加新遗言：
```yaml
40:
  Text: "这是新的遗言..."
  Price: 700
```
3. 执行 `/mm reload`

### 调整价格

**刀具价格调整**：
```yaml
Knives:
  Types:
    DIAMOND_SWORD:
      Price: 5000  # 原3000，提高到5000
```

**遗言价格调整**：
```yaml
DeathWords:
  Words:
    25:
      Price: 500  # 原400，提高到500
```

---

## 🎨 版本兼容性

### 粒子效果兼容

**1.18.2 版本**：
- `BONE_MEAL` - 骨粉粒子
- `FIREWORKS_SPARK` - 烟花火花
- `VILLAGER_HAPPY` - 村民高兴
- `SMOKE_NORMAL` - 普通烟雾
- `FLAME` - 火焰

**1.8 版本回退**：
- `BONE_MEAL` → `VILLAGER_HAPPY`
- 其他粒子保持兼容

### 音效兼容

**1.18.2 版本**：
- `BLOCK_WOOD_HIT` - 木头击打
- `BLOCK_ANVIL_LAND` - 铁砧落地
- `BLOCK_BELL_USE` - 钟声
- `BLOCK_AMETHYST_BLOCK_HIT` - 紫水晶击打
- `ENTITY_SKELETON_HURT` - 骷髅受伤
- `ENTITY_BLAZE_SHOOT` - 烈焰人射击

**1.8 版本回退**：
- `BLOCK_WOOD_HIT` → `DIG_WOOD`
- `BLOCK_ANVIL_LAND` → `ANVIL_LAND`
- `BLOCK_BELL_USE` → `BLOCK_ANVIL_LAND`
- `BLOCK_AMETHYST_BLOCK_HIT` → `BLOCK_GLASS_HIT`
- `ENTITY_SKELETON_HURT` → `SKELETON_HURT`
- `ENTITY_BLAZE_SHOOT` → `BLAZE_BREATH`

---

## 🐛 常见问题

### Q: 刀具效果不显示？
**A**: 检查以下几点：
1. 确认击杀方式是近战（MURDERED）而非弓箭
2. 检查粒子效果名称是否正确
3. 确认服务器版本支持该粒子效果
4. 查看控制台是否有错误日志

### Q: 遗言价格修改后不生效？
**A**: 执行 `/mm reload` 重载配置文件

### Q: 玩家购买后数据丢失？
**A**: 检查数据库连接是否正常，查看控制台日志

### Q: 如何重置玩家的刀具和遗言？
**A**: 直接修改数据库：
```sql
UPDATE mm_players SET unlocked_knives = '', selected_knife = 'IRON_SWORD' WHERE uuid = '玩家UUID';
UPDATE mm_players SET unlocked_death_words = '', selected_death_word = 0 WHERE uuid = '玩家UUID';
```

### Q: 商店GUI打不开？
**A**: 检查：
1. shop.yml 是否正确加载
2. 控制台是否有错误
3. GUI管理器是否正常初始化

---

## 📊 系统架构

### 核心类

```
商店系统
├── ShopGUI.java           # 主商店GUI（二级菜单入口）
├── KnifeShopGUI.java      # 刀具商店GUI
├── DeathWordsGUI.java     # 遗言商店GUI（重构）
├── KnifeManager.java      # 刀具管理器
├── DeathWordManager.java  # 遗言管理器（重构）
└── shop.yml               # 商店配置文件
```

### 数据流

```
玩家打开商店
    ↓
ShopGUI显示主菜单
    ↓
选择刀具商店/遗言商店
    ↓
KnifeShopGUI/DeathWordsGUI显示商品
    ↓
玩家购买/装备
    ↓
更新PlayerStats
    ↓
保存到数据库
    ↓
刷新GUI显示
```

---

## 🎓 最佳实践

1. **定期备份** `shop.yml` 配置文件
2. **测试调整** 在测试服调整价格后再应用到正式服
3. **监控经济** 定期检查玩家硬币分布和购买情况
4. **收集反馈** 根据玩家反馈调整刀具和遗言的价格
5. **版本控制** 记录每次配置修改，便于回滚

---

## 📈 未来扩展

### 可扩展功能

- [ ] 刀具皮肤系统（不同外观）
- [ ] 刀具特效升级（更炫酷的粒子）
- [ ] 遗言分类标签
- [ ] 限时刀具/遗言
- [ ] 刀具租赁系统
- [ ] 成就解锁特殊刀具

---

**系统版本**: v3.0  
**最后更新**: 2026-03-10  
**作者**: MurderMystery开发团队

---

## 🎉 更新日志

### v3.0 (2026-03-10)
- ✅ 重构商店为二级菜单系统
- ✅ 添加刀具商店（6种刀具）
- ✅ 刀具击杀粒子效果和音效
- ✅ 遗言从配置文件加载（40条）
- ✅ 遗言价格可配置（100-600硬币）
- ✅ 数据库支持刀具数据
- ✅ 兼容旧玩家遗言数据
- ✅ 添加刀具和遗言数量占位符
- ✅ 热更新支持shop.yml
- ✅ 版本兼容1.8-1.18.2
