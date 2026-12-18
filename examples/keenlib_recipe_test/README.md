# KeenLib 世界配方测试数据包（`keenlib_recipe_test`）

配合 KeenLib 世界配方 API 使用的测试数据包：5 类世界配方各 2 个，共 10 个，全部落在命名空间 `keenlib_test` 下。  
面向 Minecraft 26.4（数据包格式 129）；配方 JSON 字段与 `com.huziyang520.keenlib.recipe` 的 Codec 一一对应。

- 配方类型：`keenlib:anvil_smashing`、`keenlib:lightning`、`keenlib:fluid_crafting`、`keenlib:fire_transmutation`、`keenlib:explosion_transmutation`
- 配方 id：`keenlib_test:<文件名>`，例如 `keenlib_test:anvil_iron_crush`
- 本包只含数据，不含 Java；需要安装带本 API 的 KeenLib 构建（含上述 5 个序列化器与对应 Mixin）。

```
keenlib_recipe_test/
├── pack.mcmeta
├── README.md
└── data/keenlib_test/recipe/
    ├── anvil_iron_crush.json
    ├── anvil_emerald_diamond.json
    ├── lightning_gold_glowstone.json
    ├── lightning_copper_amethyst.json
    ├── fluid_water_clay_brick.json
    ├── fluid_water_magma_lava.json
    ├── fire_ancient_debris_nether_brick.json
    ├── fire_egg_cake.json
    ├── explosion_gunpowder_fire_charge.json
    └── explosion_multi_compression.json
```

---

## 1. 安装与加载

1. 把整个 `keenlib_recipe_test` 目录放到存档的数据包目录：`saves/<世界名>/datapacks/keenlib_recipe_test/`（确保 `pack.mcmeta` 直接位于该目录下，不要多套一层）。
2. 进入世界后执行 **`/reload`**（或保存退出后重新进入世界）。
3. 检查是否已启用：

   ```
   /datapack list enabled
   ```

   列表里应出现 `file/keenlib_recipe_test`。如果没有出现但 `available` 里有，执行：

   ```
   /datapack enable "file/keenlib_recipe_test"
   ```

4. 若 `/reload` 后聊天栏提示配方加载失败，查看日志中 `Parsing error loading recipe keenlib_test:...` 的具体字段报错。也可执行 `/recipe give @s keenlib_test:anvil_iron_crush` 粗查：若提示未知配方，说明配方没加载成功（本包配方是自定义类型，不能在工作台合成，`/recipe give` 只用于确认注册）。

`pack.mcmeta` 内容（与 26.4 原版内置数据包 `data/minecraft/datapacks/*/pack.mcmeta` 的字段写法一致）：

```json
{"pack":{"description":"KeenLib recipe API test datapack","min_format":129,"max_format":129}}
```

---

## 2. 测试前准备与约定

**先做一次**（创造模式可免疫雷击、火焰、铁砧砸伤、TNT 爆炸伤害；方便拾取产物）：

```
/gamemode creative
/weather clear
/kill @e[type=item,distance=..16]
/tp @s ~ ~ ~
```

- 站在**平坦地面**上一块完整方块的顶面（不要站半砖、台阶、水面或方块边缘）；`/tp @s ~ ~ ~` 不会移动你，只是站定并确认站位；执行指令期间不要走动、跳跃。
- **测试格** = 你脚下站的那一格，即所有指令里的 `~ ~ ~`。下文每条指令块都假设你**正站在测试格内**；指令块内的 `~2`、`~4`、`~-2` 等偏移都是相对你当时的位置。
- **逐行执行**：下面每块指令可逐行复制到聊天栏回车执行（原版聊天栏一次只发送一行；若你的客户端支持多行粘贴，可整块粘贴——这一点待实机确认）。也可以把一块指令放进命令方块/函数一次执行。**逐行慢慢敲时注意各配方标出的时间窗口**（例如铁砧要等落地、火焰 R1 要先退开再投料）。
- **输入物品带 `PickupDelay:32767s`**：`/summon minecraft:item` 生成的物品默认 `PickupDelay=0`，站在测试格里会立刻被捡走；这里给输入物品加上 26.4 `ItemEntity` 的无限拾取延迟（`32767` 即 `INFINITE_PICKUP_DELAY`），所以输入不会被误拾取，配方照常按物品种类/数量匹配。**产物**由模组生成，使用默认 10 tick 拾取延迟（约 0.5 秒后可拾取）。
- 会危及站位的测试，指令块内会先把你挪开：
  - 铁砧：退到测试格**东侧 2 格**（`/tp @s ~2 ~ ~`），铁砧落到原测试格（`~-2`），约 1 秒后落地；
  - 雷霆：退到**东侧 4 格**（`/tp @s ~4 ~ ~`），再对原测试格落雷（`~-4`）；雷击伤害半径 3.0，4 格外安全；
  - 火焰 R1/R2：先在测试格点火，再退到东侧 2 格，从 `~-2` 投料（避免自动拾取产物、也不站在火里）；
  - 爆炸：先站在测试格放输入、召唤 TNT，再立刻退到**东侧 8 格**（`/tp @s ~8 ~ ~`）；原版爆炸的伤害/击退范围是 `2 × 威力 = 8` 格，站到 8.0 格处不会被炸飞或受伤（创造模式下不飞行的玩家仍会被爆炸击退）。TNT 约 1 秒后爆炸；**强烈建议先铺黑曜石地面**，见 §5.5。
- 每条配方末尾都有“复位”指令块，把玩家带回原测试格并清掉掉落物/铁砧/火/水/岩浆，方便原地测下一条。若你中途走开过，`~-N` 就不再指向原测试格，请直接换一处新空地站定后重跑整块。
- 清理：`/kill @e[type=item,distance=..16]` 只清附近 16 格内的掉落物（包括带无限拾取延迟的输入与未拾取的产物）。

### 26.4 指令语法核对

以下 NBT 字段与命令参数均从本地 26.4 客户端 jar（`模组测试26.4Fabric.jar`，官方命名）的类字节码或实例 `command_history.txt` 核对；未实机运行的部分单列“待实机确认”。

| 指令片段 | 核对依据（26.4） | 状态 |
|---|---|---|
| `summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:iron_ingot",count:1},PickupDelay:32767s}` | `ItemEntity.readAdditionalSaveData`：`Item` → `ItemStack.CODEC`（键 `id` / `count` / `components`，`ItemStack` 字节码）；`PickupDelay` → `ValueInput.getShortOr`（short，故写 `32767s`）；`ItemEntity.DEFAULT_PICKUP_DELAY=0`、`INFINITE_PICKUP_DELAY=32767`。旧的 `{Item:{id:"...",Count:1b}}` 写法不适用于 26.4 | 已核对 |
| `summon minecraft:falling_block ~ ~5 ~ {BlockState:{Name:"minecraft:anvil"},Time:1}` | `FallingBlockEntity.readAdditionalSaveData`：`BlockState` → `BlockState.CODEC`（`{Name:"minecraft:anvil"}`）；`Time` → int（默认 0）；`getStartPos()` 返回 `DATA_START_POS`（生成时的 `blockPosition()`） | 已核对 |
| `summon minecraft:lightning_bolt ~ ~ ~` | 26.4 实例 `command_history.txt` 中实际执行过的同款指令 | 已核对 |
| `summon minecraft:tnt ~ ~1 ~ {fuse:20}` | `PrimedTnt`：NBT 键 `fuse`（int，默认 `DEFAULT_FUSE_TIME=80`），`fuse<=0` 时爆炸；`DEFAULT_EXPLOSION_POWER=4.0f` | 已核对 |
| `setblock ~ ~ ~ minecraft:water` / `minecraft:fire` | 原版常规语法；`water` 默认状态即源方块（`level=0`），`fire` 默认 `age=0` | 常规语法 |
| `/execute if block ~ ~ ~ minecraft:lava[level=0]` | `ExecuteCommand` 的 `if block` 使用 `BlockPredicateArgument.blockPredicate`，支持 `ns:id[state=value]` | 已核对 |
| `/data get entity @e[type=item,limit=1,sort=nearest] Item` | `DataCommands` 提供 `data get entity <target> [<path>]`；物品实体的 `Item` 复合标签即 `ItemStack`（含 `components`） | 已核对；输出文本格式待实机确认 |
| `/tp @s ~2 ~ ~`、`/fill ~-4 ~-1 ~-4 ~4 ~-1 ~4 minecraft:obsidian`、`/datapack list enabled`、`/datapack enable "file/..."` | 原版常规语法（`DataPackCommand` 含 `list` / `enabled` / `available` / `enable` 字面量） | 常规语法 |

**待实机确认**（由代码推导合理，但本任务无法启动游戏，未实测）：

1. 铁砧落点就是原测试格：`summon falling_block ~-2 ~5 ~` 落在地面后，`AnvilBlock.onLand` 的 `pos` 即原测试格（玩家脚下格），`fall = getStartPos().y - pos.y = 5`。
2. 1×1 水格中，物品浮到水面后 `blockPosition()` 仍稳定等于测试格（水面高度约 8/9 格，物品底部不会越过 `Y+1`）。
3. 产物/输入在铁砧落地、雷击、火中的具体位置与自动拾取时机（例如 A1 产物落在铁砧顶面；A2 失败时绿宝石被落下的铁砧挤到相邻格）。
4. `/data get entity ... Item` 的显示文本（应能在 `components` 的 `"minecraft:custom_data"` 下看到 `keenlib:stormproof`）。
5. 火焰自然熄灭时间（字节码推导：火在不可燃地面每 30~39 tick 结算一次、`age` 每次 +0 或 +1、`age>3` 即熄灭，通常约 10~25 秒，最短约 6 秒；下雨会更快熄灭，故先 `/weather clear`）。
6. 聊天栏一次粘贴多行的行为因客户端而异；下面按“一行一条命令”给出。

---

## 3. 覆盖矩阵

| # | 配方 id（`keenlib_test:` 前缀省略时见文件名） | 类 | 输入 | 主产物（几率） | 副产物（几率） | 成功率 | 失败消耗 | 保护 | 形态 | 关键字段 |
|---|---|---|---|---|---|---|---|---|---|---|
| A1 | `anvil_iron_crush` | 铁砧 | 铁锭 ×1 | 铁粒 ×3（100%） | 沙砾 ×1（25%） | 1.0 | true | 配方级 `"none"` | 1→多 | `min_fall_distance: 2.0`、`radius: 0.25` |
| A2 | `anvil_emerald_diamond` | 铁砧 | 绿宝石 ×2 | 钻石 ×1（100%） | — | **0.5** | **false** | 配方级 `{"mode":"none"}` | 多→1 | `radius: 0.5`（非默认） |
| L1 | `lightning_gold_glowstone` | 雷霆 | 金锭 ×1 | 萤石粉 ×2（100%，`timed` 200 tick） | 金粒 ×1（50%，`infinite`） | 1.0 | true | 输出级覆盖（配方未写，默认 `until_picked_up`） | 1→多 | `radius: 3.0` |
| L2 | `lightning_copper_amethyst` | 雷霆 | 铜锭 ×2 + 红石 ×1 | 紫水晶碎片 ×2（100%） | 下界石英 ×1（50%） | **0.75** | true | 配方级 `"until_picked_up"` | 多→多 | `radius: 3.0` |
| F1 | `fluid_water_clay_brick` | 流体 | 水（源）+ 黏土球 ×1 | 红砖 ×1（100%） | — | 1.0 | true | 默认 none | 1→1，流体→物品 | `fluid: "minecraft:water"`、`source_only: true`、`consume_fluid: true`、`duration: 0` |
| F2 | `fluid_water_magma_lava` | 流体 | `#minecraft:water`（源）+ 岩浆膏 ×1 | 熔岩源流体（100%，`fluid` 输出） | — | 1.0 | true | 默认 none | 1→1，流体→流体 | `fluid: "#minecraft:water"`、`source_only: true`、`consume_fluid: false`、`duration: 0` |
| R1 | `fire_ancient_debris_nether_brick` | 火焰 | 远古残骸 ×1（耐火） | 下界砖 ×1（100%，`timed` 100 tick） | — | 1.0 | true | 输出级覆盖（配方未写，默认 `until_picked_up`） | 1→1 | `duration: 0`（瞬间） |
| R2 | `fire_egg_cake` | 火焰 | 鸡蛋 ×2 + 小麦 ×2 | 蛋糕 ×1（100%） | 面包 ×1（50%） | 1.0 | true | 配方级 `"infinite"` | 多→多 | `duration: 0`（默认） |
| E1 | `explosion_gunpowder_fire_charge` | 爆炸 | 火药 ×1 | 火焰弹 ×1（100%） | — | 1.0 | true | 配方级 `"until_picked_up"` | 1→1 | `min_power`/`max_power` 默认 |
| E2 | `explosion_multi_compression` | 爆炸 | 圆石 ×2 + 煤炭 ×1 | 石头 ×2（100%） | 燧石 ×1（50%） | 1.0 | true | 配方级 `"until_picked_up"` | 多→多 | `min_power: 4.0`、`max_power: 4.0` |

### 要求 → 配方对照

| 要求 | 落在哪些配方 |
|---|---|
| 1→1 | F1（水+黏土球→红砖）、R1（远古残骸→下界砖）、E1（火药→火焰弹） |
| 1→多 | A1（1 铁锭→3 铁粒+沙砾）、L1（1 金锭→2 萤石粉+金粒） |
| 多→1 | A2（2 绿宝石→1 钻石） |
| 多→多 | L2（2 铜锭+1 红石→2 紫水晶碎片+石英）、R2（2 鸡蛋+2 小麦→蛋糕+面包）、E2（2 圆石+1 煤炭→2 石头+燧石） |
| 成功率 < 1 | A2（0.5，失败不消耗）、L2（0.75，失败消耗） |
| 副产物与独立几率 | A1（25%）、L1（50%）、L2（50%）、R2（50%）、E2（50%）；主产物与副产物各自独立掷骰 |
| `consume_on_failure` true / false | true：L2（可观察：25% 失败时 3 个输入全消失）；false：A2（可观察：50% 失败时绿宝石保留）；其余为 true |
| `protection` timed | L1 萤石粉 200 tick（10 秒）、R1 下界砖 100 tick（5 秒） |
| `protection` infinite | L1 金粒、R2 蛋糕/面包 |
| `protection` until_picked_up | L2 紫水晶碎片、下界石英；E1 火焰弹；E2 石头/燧石（均为配方级） |
| `protection` none | A1、A2 显式写 `none`（字符串 / 对象两种写法）；F1/F2 走默认 none 未显式写 |
| 流体→物品 | F1 |
| 流体→流体 | F2（水→熔岩源方块；输入用 `#minecraft:water` 标签写法） |
| 铁砧 `min_fall_distance` | A1 = 2.0（负例：只落 1 格不触发）；A2 默认 0 |
| 火焰瞬间转化 | R1、R2 均为 `duration: 0`（落火后下一 tick 立即结算）；API 仍支持 `duration > 0` |
| 爆炸单对单 | E1；E2 额外覆盖 `min_power`/`max_power` 与多对多 |
| `radius` 字段 | A1 显式 0.25（默认）、A2 0.5（非默认）、L1/L2 显式 3.0（默认） |
| 输入物品互不冲突 | 全包 13 种输入互不重复：铁锭、绿宝石、金锭、铜锭、红石、黏土球、岩浆膏、远古残骸、鸡蛋、小麦、火药、圆石、煤炭；输出均与自身输入不同物品 |

---

## 4. 关键机制速查（写指令/看现象前先读）

字段默认值（与 `KeenConversionRecipe.codec` 一致）：`outputs`、`byproducts` 可省略（但两者至少一个非空）；`chance` 默认 `1.0`；`consume_on_failure` 默认 `true`；`protection` 默认——雷霆/火焰/爆炸 = `until_picked_up`，铁砧/流体 = `none`；`duration` 默认 `0`；`radius` 默认——铁砧 `0.25`、雷霆 `3.0`；`min_fall_distance` 默认 `0`；`fluid` 仅 `fluid_crafting` 必填；`source_only` 默认 `true`；`consume_fluid` 默认 `false`（可写布尔或 0..1 数值）；`min_power` 默认 `0`、`max_power` 默认极大。

保护写法：`"none"` / `"infinite"` / `"until_picked_up"` 字符串，或 `{"mode":"timed","ticks":200}` 对象（`timed` 必须带 `ticks>0`，不能写成字符串 `"timed"`）。配方级 `protection` 是默认值，单个输出可写自己的 `protection` 覆盖。

| 触发 | 运行时行为（`KeenRecipeRuntime` / Mixin 源码结论） |
|---|---|
| **铁砧** `onAnvilLand` | 落下的铁砧落地放置方块后触发；落点 `pos` 即铁砧最终占据的格；`fall = max(getStartPos().y − pos.y, fallDistance)`，`fall < min_fall_distance` 跳过；在 `AABB(pos).inflate(radius)` 内找物品实体；**区域内所有可匹配批次一次全部转化**；产物生成在 `(pos.x+0.5, pos.y+1.05, pos.z+0.5)`，即铁砧顶面，并向上跳出。 |
| **雷霆** `prepareLightning` / `finishLightning` | 闪电实体 `life == 2` 的 tick 开头**批量**消耗所有匹配批次并挂起产物（同时给本次涉及但未被消耗的原料挂上事件保护），同一 tick 结尾生成产物；匹配范围是**原版闪电伤害盒**：以雷击点为中心，水平 `max(radius, 3.0)`（默认 3.0）、垂直下方 3 格到上方 6 格（`x±r, y-3..y+6, z±r`）；凡是会被这次雷劈到的物品都在盒内，能正常转化而不是只认“刚好劈中”。产物生成在雷击点（原测试格）并轻轻跳出。受保护/事件保护的物品为 `invulnerable` 并清零火焰 tick，不会被这次雷击或其引发火焰销毁。 |
| **火焰** `onItemTick` | 物品实体在火方块内（`BaseFireBlock` 子类）或火方块紧邻小范围内即可匹配；范围是火方块为中心的 `x±0.75`、`z±0.75`、`y-0.5..y+1.5`，因此丢进火里的多原料即使散在火格边缘/相邻格、先后入火，也会在火伤结算前**一次性批量匹配并转化**。`duration` 以（维度、火方块坐标、配方 id）计时：第一次匹配记起点，经过 `duration` tick 后结算；测试包 `duration` 均为 0（下一 tick 立即）。产物生成在触发物品位置并轻轻跳出。**不会给输入物品加防火**：单独一个鸡蛋丢进火里仍会烧毁。 |
| **流体** `onItemTick` | 物品实体所在方块必须是匹配 `fluid` 的流体；`source_only: true` 时只认源方块（流动水不匹配）；方块为火时只走火焰配方。同一格内所有匹配物品一次批量结算。`duration` 同上。`consume_fluid` 可写布尔或 0..1 概率，只在**成功且没有**流体输出时判定（`false`/`0` 不消耗、`true`/`1` 必消耗、小数按概率把源方块置空）；有流体输出时，成功则把该格替换为对应源流体。 |
| **爆炸** `prepareExplosion` / `finishExplosion` | `ServerExplosion.explode` 开头**批量**消耗所有匹配批次、并把本场涉及但未被消耗的原料标记为事件保护（`invulnerable`），结尾生成产物（所以产物不会被这次爆炸炸掉）；`power = explosion.radius()`，需 `min_power ≤ power ≤ max_power`；在距爆炸中心 `2 × power`（原版爆炸实际波及范围）内匹配物品；产物生成在爆炸中心并跳出。原版 TNT 的威力为 **4.0**。 |
| **保护** | `infinite`：在物品 `minecraft:custom_data` 写入 `keenlib:stormproof: true`，拾取/重新丢弃后仍有效。`timed` / `until_picked_up`：只挂在当前物品实体上，拾取后失效。保护生效期间实体设为 `invulnerable` 且每 tick 清零 `remainingFireTicks`，因此雷击、火焰/岩浆、爆炸都不会销毁它；到期/事件结束后恢复。雷击/爆炸中未被消耗的原料在事件结束后继续受保护直到被捡起。 |

> **关于火焰输入**：26.4 的火方块对非耐火物品**每 tick**造成 1.0 `inFire` 伤害（普通物品约 5 tick 烧毁）。现在测试包 R1、R2 都改为 `duration: 0`，物品 tick 开头就结算并消耗；火焰匹配范围扩大到火方块周围一小圈，所以丢进火里的 2 鸡蛋 + 2 小麦即使落点有偏差也能一起匹配。R1 仍用耐火的 `minecraft:ancient_debris` 作为火焰配方输入的稳定示例。若将来写 `duration > 0` 的火焰配方，请使用耐火输入或给足保护。**输入本身没有防火**，不要把材料单个丢进火里等。

---

## 5. 逐条配方与指令

> 每条指令块都从“**你正站在测试格内**（脚下就是 `~ ~ ~`）”开始。`/kill @e[type=item,distance=..16]` 在复位时会把附近掉落物清掉。

### 5.1 铁砧 `keenlib:anvil_smashing`（A1、A2）

默认 `radius = 0.25`、`protection = none`、`min_fall_distance = 0`。铁砧需要从高处落到测试格；输入物品在测试格内，产物落在铁砧顶面（原测试格上方一格）。

#### A1 `keenlib_test:anvil_iron_crush` — 铁锭 → 铁粒×3 + 沙砾(25%)，`min_fall_distance: 2.0`

- 输入：`minecraft:iron_ingot` ×1
- 主产物：`minecraft:iron_nugget` ×3（100%）
- 副产物：`minecraft:gravel` ×1（25%，仅成功时独立掷骰）
- 成功率 1.0，`consume_on_failure: true`，保护 `none`，`radius: 0.25`，`min_fall_distance: 2.0`
- 触发：铁砧从 ≥2 格高落到测试格。

```
# [A1] anvil_iron_crush —— 站在测试格时执行
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:iron_ingot",count:1},PickupDelay:32767s}
/tp @s ~2 ~ ~
/summon minecraft:falling_block ~-2 ~5 ~ {BlockState:{Name:"minecraft:anvil"},Time:1}
```

预期：约 1 秒后铁砧落在原测试格（你站在其东侧 2 格，不会受伤）。铁锭被消耗，**铁砧顶面出现 3 个铁粒**；约 25% 的概率额外出现 1 个沙砾。可多测几次观察沙砾的 25%。

复位（仍在东侧 2 格时执行；想拾取产物可先走近/跳上铁砧，再按 F3 或 `/tp` 回到原位，或直接换新空地）：

```
# [A1 复位] 仍在测试格东侧 2 格时执行
/kill @e[type=item,distance=..16]
/setblock ~-2 ~ ~ minecraft:air
/tp @s ~-2 ~ ~
```

负例（验证 `min_fall_distance: 2.0`，在**另一处新的测试格**执行；铁砧只落 1 格）：

```
# [A1 负例] 站在新测试格时执行：铁砧从 1 格高落下（fall = 1.0 < 2.0），不应触发
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:iron_ingot",count:1},PickupDelay:32767s}
/tp @s ~2 ~ ~
/summon minecraft:falling_block ~-2 ~1 ~ {BlockState:{Name:"minecraft:anvil"},Time:1}
# 复位：/kill @e[type=item,distance=..16]  →  /setblock ~-2 ~ ~ minecraft:air  →  /tp @s ~-2 ~ ~
```

预期：铁砧落到测试格后**没有**铁粒/沙砾；铁锭保留（会被落下的铁砧挤开，通常到旁边一格，可见）。

#### A2 `keenlib_test:anvil_emerald_diamond` — 2 绿宝石 → 钻石，成功率 50%，失败不消耗

- 输入：`minecraft:emerald` ×2（一摞 2 个，或两个各 1 个的物品实体都可以）
- 主产物：`minecraft:diamond` ×1（100%）
- 成功率 **0.5**，`consume_on_failure: false`，保护 `{"mode":"none"}`，`radius: 0.5`（非默认），`min_fall_distance` 默认 0
- 触发：铁砧落到测试格（2 格以上即可；这里从 5 格落下）。

```
# [A2] anvil_emerald_diamond —— 站在测试格时执行（一摞 2 个绿宝石）
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:emerald",count:2},PickupDelay:32767s}
/tp @s ~2 ~ ~
/summon minecraft:falling_block ~-2 ~5 ~ {BlockState:{Name:"minecraft:anvil"},Time:1}
```

预期（约 1 秒后落地）：
- **成功（50%）**：2 个绿宝石消失，铁砧顶面出现 **1 个钻石**。
- **失败（50%）**：**没有**钻石，**绿宝石保留**（会被落下的铁砧挤开，通常到旁边一格，可见）——这就是 `consume_on_failure: false`。失败时由于铁砧已占住测试格，直接复位后重跑整块即可（每次独立 50%）；多跑几次应能看到两种结果。

复位（仍在东侧 2 格时执行）：

```
# [A2 复位]
/kill @e[type=item,distance=..16]
/setblock ~-2 ~ ~ minecraft:air
/tp @s ~-2 ~ ~
```

---

### 5.2 雷霆 `keenlib:lightning`（L1、L2）

默认 `radius = 3.0`、`protection = until_picked_up`、`duration = 0`。输入放在测试格；你退到东侧 4 格后对测试格落雷（`~-4 ~ ~`）。匹配范围是原版闪电伤害盒（水平 ±3、垂直 −3..+6），所以不必“刚好劈中”物品——只要物品会被这次雷劈到，就会在结算时转化。落雷点可能起火（晴天时原版雷击会点燃落点）；产物带保护，不会被这次火/雷毁掉。**不要站在测试格里落雷**（3 格内会被劈中）。

#### L1 `keenlib_test:lightning_gold_glowstone` — 金锭 → 萤石粉×2（timed 10 秒）+ 金粒(50%，infinite)

- 输入：`minecraft:gold_ingot` ×1
- 主产物：`minecraft:glowstone_dust` ×2（100%），保护 `{"mode":"timed","ticks":200}`（200 tick = 10 秒）
- 副产物：`minecraft:gold_nugget` ×1（50%），保护 `"infinite"`
- 配方级未写 `protection`（雷霆默认 `until_picked_up`），两个输出各自覆盖 → 同时验证“输出级覆盖配方默认”
- 成功率 1.0，`consume_on_failure: true`，`radius: 3.0`

```
# [L1] lightning_gold_glowstone —— 站在测试格时执行
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:gold_ingot",count:1},PickupDelay:32767s}
/tp @s ~4 ~ ~
/summon minecraft:lightning_bolt ~-4 ~ ~
```

预期：雷落后原测试格出现 **2 个萤石粉**，约 50% 额外出现 **1 个金粒**；金锭被消耗。若测试格起火，两个产物都带保护，不会烧掉。

**保护验证（timed 200 tick / infinite）**——你此时仍在东侧 4 格，接着执行：

```
# [L1-保护 ①] 落雷后 10 秒内立刻再劈一次：萤石粉(timed 未到期)与金粒(infinite)都应存活
/summon minecraft:lightning_bolt ~-4 ~ ~

# 等 10 秒以上（从第一次转化算起，让 timed 200 tick 到期）再劈一次：
# 萤石粉应被这次雷击（或测试格的火）摧毁；金粒（若掉了）仍应存活
/summon minecraft:lightning_bolt ~-4 ~ ~
```

- 说明：未保护的物品被雷劈中受 5.0 闪电伤害（物品 5 点耐久 → 直接销毁）；受保护则伤害被拦截。如果“10 秒内补劈”那一次之后萤石粉就不见了，说明你补劈时已经超过 10 秒（保护已到期）——重测时补劈要更快。若保护到期时火已熄灭、萤石粉还在，那么第三次雷劈会把它摧毁（金粒仍存活）。
- 可选用 `/data get entity @e[type=item,limit=1,sort=nearest] Item` 查看金粒是否带 `keenlib:stormproof`（见 §6 保护验证）。

复位（仍在东侧 4 格时执行）：

```
# [L1 复位] 仍在测试格东侧 4 格时执行
/kill @e[type=item,distance=..16]
/fill ~-6 ~ ~-2 ~-2 ~ ~2 minecraft:air
/tp @s ~-4 ~ ~
```

（`fill` 把原测试格及其周围 5×5、脚部高度这一层清成空气，用来灭掉落点的火与可能蔓延到旁边的小火；只在测试平台脚边这一层本来就是空气/火时使用。）

#### L2 `keenlib_test:lightning_copper_amethyst` — 2 铜锭 + 红石 → 紫水晶碎片×2 + 石英(50%)，成功率 75%

- 输入：`minecraft:copper_ingot` ×2、`minecraft:redstone` ×1（共 2 种 3 个）
- 主产物：`minecraft:amethyst_shard` ×2（100%）
- 副产物：`minecraft:quartz` ×1（50%）
- 成功率 **0.75**，`consume_on_failure: true`，保护 `"until_picked_up"`（配方级，两个输出继承），`radius: 3.0`
- 触发：落雷时 3 个输入都在原版闪电伤害盒内（本包指令都放在测试格）。

```
# [L2] lightning_copper_amethyst —— 站在测试格时执行
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:copper_ingot",count:2},PickupDelay:32767s}
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:redstone",count:1},PickupDelay:32767s}
/tp @s ~4 ~ ~
/summon minecraft:lightning_bolt ~-4 ~ ~
```

预期：
- **成功（75%）**：3 个输入全部消耗，测试格出现 **2 个紫水晶碎片**，约 50% 额外出现 **1 个下界石英**。
- **失败（25%）**：**什么都不产出，且 3 个输入全部消失**（`consume_on_failure: true`）。多试几次可看到两种结果。

**保护验证（until_picked_up）**——你此时仍在东侧 4 格：

```
# [L2-保护 ①] 趁物品实体还在地上，立刻再劈一次：紫水晶碎片/石英应存活
/summon minecraft:lightning_bolt ~-4 ~ ~
```

然后验证“拾取后失效”：

1. 走回测试格（或 `/tp @s ~-4 ~ ~`），把紫水晶碎片捡进背包（创造模式可直接走进火里捡；若火还在，先 `/setblock ~ ~ ~ minecraft:air` 熄火也行）。
2. 走到一处**新的空地**站定（低头看脚下），按 `Q` 把紫水晶碎片丢在脚下。
3. 退到东侧 4 格并落雷：

   ```
   /tp @s ~4 ~ ~
   /summon minecraft:lightning_bolt ~-4 ~ ~
   ```

   预期：重新丢出的紫水晶碎片**没有保护**，被雷劈中后直接消失（而配方刚产出时劈一次不会消失）。这就是 `until_picked_up`：保护只在当前物品实体存活期间有效，拾取即失效。

复位 L2（仍在东侧 4 格时执行）：

```
# [L2 复位]
/kill @e[type=item,distance=..16]
/fill ~-6 ~ ~-2 ~-2 ~ ~2 minecraft:air
/tp @s ~-4 ~ ~
```

---

### 5.3 流体 `keenlib:fluid_crafting`（F1、F2）

默认 `source_only = true`、`consume_fluid = false`、`duration = 0`、`protection = none`。物品实体的 `blockPosition()` 必须与流体方块同格（`summon item ~ ~0.2 ~` 放在脚下即可）。

> 下面先在你脚下围一圈 1×1 的石头四壁再放水：这样水不会向外流（`consume_fluid` / 换成熔岩时能干净地观察源方块变化）。创造模式下你站在水/熔岩里也不会受伤；测完记得拆掉四壁。

#### F1 `keenlib_test:fluid_water_clay_brick` — 水 + 黏土球 → 红砖，`consume_fluid: true`

- 流体输入：`minecraft:water`（源方块）
- 输入：`minecraft:clay_ball` ×1
- 主产物：`minecraft:brick` ×1（100%）
- 成功率 1.0，`consume_on_failure: true`，`source_only: true`，`consume_fluid: true`，`duration: 0`
- 触发：黏土球掉进水（源）格，下一 tick 立即结算；水被消耗（该格变空气）。

```
# [F1] fluid_water_clay_brick —— 站在测试格时执行
/setblock ~1 ~ ~ minecraft:stone
/setblock ~-1 ~ ~ minecraft:stone
/setblock ~ ~ ~1 minecraft:stone
/setblock ~ ~ ~-1 minecraft:stone
/setblock ~ ~ ~ minecraft:water
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:clay_ball",count:1},PickupDelay:32767s}
```

预期（下一 tick）：黏土球被消耗；**测试格的水源消失变成空气**；测试格中心出现 **1 个红砖**（约 0.5 秒后你会自动拾取它，打开背包可见；拾取前也能看到地上的红砖）。可执行检查：

```
# 水已被消耗：测试格应为空气（成功时显示 Test passed）
/execute if block ~ ~ ~ minecraft:air
```

复位（仍在测试格内执行）：

```
# [F1 复位] 站在测试格时执行：清掉落物 + 拆四壁
/kill @e[type=item,distance=..16]
/setblock ~ ~ ~ minecraft:air
/setblock ~1 ~ ~ minecraft:air
/setblock ~-1 ~ ~ minecraft:air
/setblock ~ ~ ~1 minecraft:air
/setblock ~ ~ ~-1 minecraft:air
```

#### F2 `keenlib_test:fluid_water_magma_lava` — 水 + 岩浆膏 → 熔岩（流体→流体）

- 流体输入：`#minecraft:water`（标签写法；26.4 中该标签只含 `minecraft:water`，源水匹配）
- 输入：`minecraft:magma_cream` ×1
- 主输出：`{"fluid":"minecraft:lava","chance":1.0}`（**流体输出**，无物品产物）
- 成功率 1.0，`consume_on_failure: true`，`source_only: true`，`consume_fluid: false`（有流体输出时忽略：成功总是把该格替换为熔岩源方块），`duration: 0`
- 触发：岩浆膏掉进水（源）格，下一 tick 立即结算。

```
# [F2] fluid_water_magma_lava —— 站在测试格时执行
/setblock ~1 ~ ~ minecraft:stone
/setblock ~-1 ~ ~ minecraft:stone
/setblock ~ ~ ~1 minecraft:stone
/setblock ~ ~ ~-1 minecraft:stone
/setblock ~ ~ ~ minecraft:water
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:magma_cream",count:1},PickupDelay:32767s}
```

预期（下一 tick）：岩浆膏被消耗；**测试格的水源变成熔岩源方块**（你站在熔岩里，创造模式不受伤；四壁挡住它不外流）；**没有任何物品产出**。检查：

```
# 测试格应变成熔岩源（level=0，成功时显示 Test passed）
/execute if block ~ ~ ~ minecraft:lava[level=0]
```

复位（仍在测试格内执行；先清熔岩源再拆四壁，避免熔岩外流）：

```
# [F2 复位] 站在测试格时执行
/kill @e[type=item,distance=..16]
/setblock ~ ~ ~ minecraft:air
/setblock ~1 ~ ~ minecraft:air
/setblock ~-1 ~ ~ minecraft:air
/setblock ~ ~ ~1 minecraft:air
/setblock ~ ~ ~-1 minecraft:air
```

---

### 5.4 火焰 `keenlib:fire_transmutation`（R1、R2）

默认 `duration = 0`、`protection = until_picked_up`。物品实体的 `blockPosition()` 必须是火方块所在格。火会自然熄灭（通常约 10~25 秒，最短约 6 秒；`/weather clear` 后更稳定）；若中途熄灭，重新 `setblock` 点火即可。**火焰配方产物生成在火格中**，所以带保护的产物能留在火里，未保护的会被烧掉。

> 为了不站在火里、也不在产物生成时自动拾取，下面 R1/R2 的流程是：站在测试格 → `setblock ~ ~ ~ minecraft:fire` → 退到东侧 2 格（`~2`）→ 从 `~-2` 向原测试格投料。投料行里的 `~-2 ~0.2 ~` 就是原测试格。

#### R1 `keenlib_test:fire_ancient_debris_nether_brick` — 远古残骸落火瞬间 → 下界砖（timed 5 秒）

- 输入：`minecraft:ancient_debris` ×1（26.4 中带火焰伤害抗性，作为火焰输入的稳定示例）
- 主产物：`minecraft:nether_brick` ×1（100%），保护 `{"mode":"timed","ticks":100}`（100 tick = 5 秒）
- 配方级未写 `protection`（火焰默认 `until_picked_up`），输出覆盖为 `timed`
- 成功率 1.0，`consume_on_failure: true`，**`duration: 0`**（瞬间：落火后下一 tick 立即结算）

```
# [R1] fire_ancient_debris_nether_brick —— 站在测试格时执行
/setblock ~ ~ ~ minecraft:fire
/tp @s ~2 ~ ~
# 以下 ~-2 指向原测试格：落火后下一 tick 立即结算
/summon minecraft:item ~-2 ~0.2 ~ {Item:{id:"minecraft:ancient_debris",count:1},PickupDelay:32767s}
```

预期（你站在东侧 2 格观察）：
- 投料后**立即**（下一 tick）远古残骸消失，火里出现 **1 个下界砖**并向上跳出；
- 下界砖带 `timed` 100 tick 保护：出现后约 **5 秒内**它留在火里不烧；保护到期后（约再 0.25 秒，物品 5 点耐久 × 每 tick 1 点火焰伤害）**被火烧毁消失**。总计约在点火后 7~8 秒消失。
- 若砖一直没被烧掉：多半是火先自然熄灭了（无火则不掉血，保护到期也不受影响）。重新执行 `/setblock ~-2 ~ ~ minecraft:fire` 再等几秒，砖（已无保护）就会被烧掉。
- 可选：`/data get entity @e[type=item,limit=1,sort=nearest] Item` 在砖出现后、保护到期前查看；保护是实体级的，不会写入物品数据。

复位（仍在东侧 2 格时执行）：

```
# [R1 复位] 仍在测试格东侧 2 格时执行
/kill @e[type=item,distance=..16]
/fill ~-4 ~ ~-2 ~0 ~ ~2 minecraft:air
/tp @s ~-2 ~ ~
```

#### R2 `keenlib_test:fire_egg_cake` — 2 鸡蛋 + 2 小麦 → 蛋糕 + 面包(50%)，产物 infinite 保护

- 输入：`minecraft:egg` ×2、`minecraft:wheat` ×2（2 种 4 个）
- 主产物：`minecraft:cake` ×1（100%）
- 副产物：`minecraft:bread` ×1（50%）
- 成功率 1.0，`consume_on_failure: true`，保护 `"infinite"`（配方级，两个输出继承），`duration: 0`（默认，立即）

```
# [R2] fire_egg_cake —— 站在测试格时执行
/setblock ~ ~ ~ minecraft:fire
/tp @s ~2 ~ ~
# 以下 ~-2 指向原测试格：下一 tick 立即转化
/summon minecraft:item ~-2 ~0.2 ~ {Item:{id:"minecraft:egg",count:2},PickupDelay:32767s}
/summon minecraft:item ~-2 ~0.2 ~ {Item:{id:"minecraft:wheat",count:2},PickupDelay:32767s}
```

> 如果不用指令而是手工按 `Q` 投掷：请把 2 个鸡蛋 + 2 个小麦**一次性连续丢进同一处火焰附近**（火格周围约 0.75 格内）。模组不会让鸡蛋/小麦防火；单独一个鸡蛋丢进火里仍然会烧毁，只有凑齐 4 个原料才会瞬间转化。

预期：投料后**立即**（下一 tick）4 个输入全部消失，火里出现 **1 个蛋糕**，约 50% 额外出现 **1 个面包**。两个产物都带 `infinite` 保护：**在火里永远不会被烧毁**（等 10 秒以上仍然在）。可查看物品数据：

```
# 你仍在东侧 2 格；查看最近的掉落物（应能看到 components 下 minecraft:custom_data 里的 keenlib:stormproof）
/data get entity @e[type=item,limit=1,sort=nearest] Item
```

**保护验证（infinite：拾取并重新丢弃后仍有效）**：

1. 走进测试格把蛋糕/面包捡起（创造模式，站在火里无妨；火若已灭，物品就留在地上）。
2. 在任意新测试格站定，低头看脚下，执行 `/setblock ~ ~ ~ minecraft:fire`，然后按 `Q` 把蛋糕/面包丢进火里。
3. 等 5~10 秒：它们**仍在火里没有烧毁**；再捡起、再丢进火里仍不烧。`/data get entity @e[type=item,limit=1,sort=nearest] Item` 应显示 `keenlib:stormproof`（这是 `infinite` 写在物品 `custom_data` 上的标记，跟随物品栈，拾取不丢）。
4. 清理：`/kill @e[type=item,distance=..16]`、`/setblock ~ ~ ~ minecraft:air`。

复位（若你还站在东侧 2 格；若已走进测试格，直接清掉落物和火即可）：

```
# [R2 复位] 仍在测试格东侧 2 格时执行
/kill @e[type=item,distance=..16]
/fill ~-4 ~ ~-2 ~0 ~ ~2 minecraft:air
/tp @s ~-2 ~ ~
```

---

### 5.5 爆炸 `keenlib:explosion_transmutation`（E1、E2）

默认 `protection = until_picked_up`、`min_power = 0`、`max_power` 极大。原版 TNT 爆炸威力 `power = 4.0`（`PrimedTnt.DEFAULT_EXPLOSION_POWER = 4.0f`）；`ServerExplosion.explode` 开头**批量**消耗所有匹配批次，并给本次涉及但未被消耗的原料挂事件保护（`invulnerable`），结尾生成产物（产物不会被这次爆炸炸掉），产物生成在爆炸中心（约测试格地面）并跳出。TNT 从 `~ ~1 ~` 召唤后落到测试格，`fuse:20` 即约 1 秒后爆炸。

> **爆炸会破坏地形**（还会波及周围方块）。强烈建议先铺黑曜石地面（TNT 炸不坏），并先做完前面的 F1/F2 复位（拆掉石头四壁）：

```
# 爆炸测试前（站在测试格时执行）：把脚下 9×9 的地面换成黑曜石
/fill ~-4 ~-1 ~-4 ~4 ~-1 ~4 minecraft:obsidian
```

不铺也可以：但地面会被炸出坑，爆炸结束后你走回测试格时会掉进坑里，导致后续相对坐标偏移，产物也可能掉进坑底。测试完可用 `/fill` 填回地面。

> 原版爆炸会对 `2 × 威力 = 8` 格内的实体造成伤害与击退；创造模式玩家不受伤，但**不飞行时仍会被击退**（`Player.isPushedByExplosions`）。所以下面指令块在召唤 TNT 后立刻 `/tp @s ~8 ~ ~`，站在 8.0 格处（恰在范围外）等爆炸；爆炸结束后走回测试格（或执行 `/tp @s ~-8 ~ ~`）查看/拾取产物。

#### E1 `keenlib_test:explosion_gunpowder_fire_charge` — 火药 → 火焰弹（单对单）

- 输入：`minecraft:gunpowder` ×1
- 主产物：`minecraft:fire_charge` ×1（100%）
- 成功率 1.0，`consume_on_failure: true`，保护 `"until_picked_up"`；`min_power`/`max_power` 未写（默认 0 ~ 极大，任何爆炸都匹配）

```
# [E1] explosion_gunpowder_fire_charge —— 站在测试格时执行
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:gunpowder",count:1},PickupDelay:32767s}
/summon minecraft:tnt ~ ~1 ~ {fuse:20}
# 立刻退到东侧 8 格（爆炸伤害/击退范围 = 2 × 4.0 = 8 格）
/tp @s ~8 ~ ~
```

预期：约 1 秒后 TNT 在测试格爆炸（你在东侧 8 格，不会被炸飞）；火药在爆炸前被消耗（不是被炸没的）；爆炸结束后爆炸中心出现 **1 个火焰弹**并跳出（约 0.5 秒后可拾取，带 `until_picked_up` 保护）。等听到爆炸后走回测试格（或 `/tp @s ~-8 ~ ~`）查看：应看到 1 个火焰弹；若没铺黑曜石，它可能掉在坑底。

复位（回到测试格后执行）：

```
# [E1 复位]
/kill @e[type=item,distance=..16]
```

#### E2 `keenlib_test:explosion_multi_compression` — 2 圆石 + 煤炭 → 2 石头 + 燧石(50%)，威力限定 4.0

- 输入：`minecraft:cobblestone` ×2、`minecraft:coal` ×1
- 主产物：`minecraft:stone` ×2（100%）
- 副产物：`minecraft:flint` ×1（50%）
- 成功率 1.0，`consume_on_failure: true`，保护 `"until_picked_up"`，**`min_power: 4.0`、`max_power: 4.0`**（只匹配威力恰为 4.0 的爆炸；原版 TNT 正好是 4.0）
- 触发：TNT 爆炸时 3 个输入都在爆炸中心 `power`（4.0）格内（测试格就在中心）。

```
# [E2] explosion_multi_compression —— 站在测试格时执行
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:cobblestone",count:2},PickupDelay:32767s}
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:coal",count:1},PickupDelay:32767s}
/summon minecraft:tnt ~ ~1 ~ {fuse:20}
# 立刻退到东侧 8 格
/tp @s ~8 ~ ~
```

预期：约 1 秒后 TNT 爆炸；3 个输入全部消耗（原料在爆炸期间受事件保护，不会被炸没）；走回测试格后可见爆炸中心有 **2 个石头**并跳出，约 50% 额外出现 **1 个燧石**。E1 与 E2 输入物品互不重叠，所以同一场爆炸只会触发输入齐全的那一条（两条输入都在时两条都会触发）。

复位（回到测试格后执行）：

```
# [E2 复位]
/kill @e[type=item,distance=..16]
```

（若没铺黑曜石，爆炸后可用 `/fill ~-4 ~-1 ~-4 ~4 ~-1 ~4 minecraft:stone` 之类把脚下填平；注意相对坐标要以你仍站在原测试格为前提。）

### 5.6 批量处理验证

一次事件 / 一次方块 tick 会把区域内**所有可匹配批次**全部转化，不会一个一个慢慢来；产物会轻轻向上跳出。下面每个示例都放在新测试格执行（先复位）。

**雷霆批量**（3 个金锭一次雷击 → 6 个萤石粉，另每个金锭独立 50% 掉 1 个金粒）：

```
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:gold_ingot",count:3},PickupDelay:32767s}
/tp @s ~4 ~ ~
/summon minecraft:lightning_bolt ~-4 ~ ~
```

**铁砧批量**（3 个铁锭一次落地 → 9 个铁粒；3 个铁锭各自 25% 掉沙砾）：

```
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:iron_ingot",count:3},PickupDelay:32767s}
/tp @s ~2 ~ ~
/summon minecraft:falling_block ~-2 ~5 ~ {BlockState:{Name:"minecraft:anvil"},Time:1}
```

**流体批量**（3 个黏土球同一 tick 全变 3 个红砖；水消耗一次）：

```
/setblock ~1 ~ ~ minecraft:stone
/setblock ~-1 ~ ~ minecraft:stone
/setblock ~ ~ ~1 minecraft:stone
/setblock ~ ~ ~-1 minecraft:stone
/setblock ~ ~ ~ minecraft:water
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:clay_ball",count:3},PickupDelay:32767s}
```

**火焰批量**（3 个远古残骸瞬间全变 3 个下界砖；3 个鸡蛋 + 3 个小麦一次全变 3 个蛋糕，各 50% 掉面包）：

```
/setblock ~ ~ ~ minecraft:fire
/tp @s ~2 ~ ~
/summon minecraft:item ~-2 ~0.2 ~ {Item:{id:"minecraft:ancient_debris",count:3},PickupDelay:32767s}
```

**爆炸批量**（3 个火药一次爆炸全变 3 个火焰弹，且原料不会在爆炸中丢失）：

```
/summon minecraft:item ~ ~0.2 ~ {Item:{id:"minecraft:gunpowder",count:3},PickupDelay:32767s}
/summon minecraft:tnt ~ ~1 ~ {fuse:20}
/tp @s ~8 ~ ~
```

---

## 6. 保护模式验证汇总

| 模式 | 配方 / 产物 | 验证方法 | 预期 |
|---|---|---|---|
| `none` | A1 铁粒、A2 钻石（显式）；F1/F2 默认 | 例：A1 落地后你站在东侧 2 格，再 `/tp @s ~2 ~ ~`（到东侧 4 格）后 `/summon minecraft:lightning_bolt ~-4 ~ ~`，雷劈在铁砧顶面的铁粒上 | 铁粒（无保护）被雷击直接销毁；`/data get` 查不到 `keenlib:stormproof` |
| `timed` | L1 萤石粉 200 tick；R1 下界砖 100 tick | L1：落雷后 10 秒内补劈一次 → 存活；超过 10 秒再劈 → 销毁。R1：下界砖出现后约 5 秒内留在火里，到期后被火烧毁 | 到点前免疫雷/火，到点后正常受伤 |
| `infinite` | L1 金粒；R2 蛋糕、面包 | 拾取后再丢进火里 / 再被雷劈；`/data get entity @e[type=item,limit=1,sort=nearest] Item` | 一直存活；`Item` 的 `components` 里 `"minecraft:custom_data"` 含 `keenlib:stormproof` |
| `until_picked_up` | L2 紫水晶碎片、下界石英；E1 火焰弹；E2 石头/燧石（配方级） | L2：产出后立刻再劈一次 → 存活；拾取后在别处重新丢下 → 再劈 → 销毁。E1/E2：爆炸后产物带保护，可再 `/summon minecraft:tnt ~ ~1 ~ {fuse:20}` 炸一次验证存活 | 保护随物品实体存在，拾取即失效 |

> 提示：`/data get entity @e[type=item,limit=1,sort=nearest] Item` 需要附近有物品实体；`sort=nearest` 取离你最近的一个。输出里应能看到类似 `components:{"minecraft:custom_data":{...keenlib:stormproof...}}` 的内容（具体文本格式待实机确认）。

---

## 7. 清理与排障

**一键清理（物品 + 脚边火/水/岩浆 + 四壁；按需取用）：**

```
/kill @e[type=item,distance=..16]
/setblock ~ ~ ~ minecraft:air
/setblock ~1 ~ ~ minecraft:air
/setblock ~-1 ~ ~ minecraft:air
/setblock ~ ~ ~1 minecraft:air
/setblock ~ ~ ~-1 minecraft:air
```

**常见问题：**

- **完全没反应**：确认 `/datapack list enabled` 有 `file/keenlib_recipe_test`，且已 `/reload`；确认装的是带本 API 的 KeenLib（旧版 KeenLib 不认识 `keenlib:*` 配方类型，会报解析错误）。看日志里的 `Parsing error loading recipe keenlib_test:...`。
- **输入不见了但没产物**：可能是概率失败（A2 50% 失败保留输入；L2 25% 失败消耗输入）。L2 失败时输入确实会全部消失，这是 `consume_on_failure: true`。
- **铁砧没触发**：确认输入就在测试格（`~ ~0.2 ~` 落点）；A1 需要落距 ≥2 格（`~5` 可以，`~1` 不行）；铁砧要真的落下（`falling_block` 而非静态 `setblock`）；落点若已被上一块铁砧占住，新铁砧会叠在上面，建议先复位。
- **雷霆没触发**：输入必须在本次雷击的完整伤害盒内（水平默认 3.0 格、下方 3 格到上方 6 格；本包指令都在测试格）；别站在测试格里落雷（你被劈中且物品可能被雷击伤害——不过配方在 `life==2` 时先结算，输入已被消耗）。
- **流体/火焰没触发**：流体要求物品与流体方块同格，且水必须是源方块（流动水不匹配 `source_only: true`）；火焰匹配火方块周围一小圈（x/z ±0.75、y −0.5..+1.5），R1/R2 都是 `duration: 0` 瞬间结算；若 4 个原料没有同时在火焰附近（例如只丢了一个鸡蛋等它烧），仍然不会转化。若将来写 `duration > 0`，普通输入会约 0.25 秒烧毁，请改用耐火物品。火若已自然熄灭或下雨浇灭，重新 `setblock ~ ~ ~ minecraft:fire`。
- **产物被自动拾取/不见了**：产物约 0.5 秒后可拾取；未受保护的产物（none / 保护已到期）在火里约 0.25 秒烧毁、被雷劈中直接销毁，属正常现象。
- **爆炸后坐标乱了**：TNT 炸掉了脚下地面，你掉进坑里。换一处新空地（或铺黑曜石地面后）重测。
- **想确认配方是否加载**：`/recipe give @s keenlib_test:anvil_iron_crush` 若提示未知配方，说明配方没加载成功（本包配方不能工作台合成，只是用来确认注册）。

**待实机确认清单（汇总）**：见 §2 末尾 6 条——铁砧落点/输入与产物位置、水格中物品 `blockPosition` 稳定性、`/data get` 的显示文本、火自然熄灭时间、聊天栏多行粘贴行为、`/execute if block` 的提示文案。
