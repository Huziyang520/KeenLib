# KeenLib

> A shared library for Huziyang520's Minecraft mods · Fabric + NeoForge

KeenLib provides functions on **both the client and the server**, and may be **installed on the client only**. It extracts the boilerplate Huziyang520's mods would otherwise repeat: loader platform abstraction, JSON config handling, a business-mod config registry rendered on the loader's **native configuration screen**, GUI helpers (including the "ESC means save" abstraction), localization utilities with fallbacks, and a **join-notice library** for chat messages.

---

## English

### Features

| Capability | Entry point | Description |
|---|---|---|
| Platform abstraction | `platform.Services.PLATFORM` / `platform.services.IPlatformHelper` | Unified Fabric / NeoForge differences via `ServiceLoader`: platform name, mod-loaded check, dev-environment check, `config` directory |
| JSON config | `config.KeenConfig` | One instance per mod, reads/writes `config/<modId>.json`; typed `get*` / `set` with fault-tolerant loading |
| Business config registry | `config.KeenConfigApi` / `KeenBusinessConfig` | Business mods register their own options in a few lines; KeenLib turns them into a config spec and attaches the native screen. **No UI types leak into business mods** |
| Config screens | `client.KeenConfigScreenHook` | Every screen is the loader's **native** one (NeoForge built-in; on Fabric through Forge Config API Port; on 1.20.1 through Neo Configuration Screen Port). Each business mod's entry opens its own options, and its join-notice switch lives there too |
| Notice settings | `notice.KeenNoticePreferences` | Per-mod on/off for join notices, edited from the config screen, stored in `config/keenlib.json` |
| Languages | `assets/keenlib/lang` | The config screen is fully localized (`en_us`, `zh_cn`); business mods supply their own keys |
| GUI helpers | `gui.AutoSaveScreen` / `gui.KeenScreenHelper` | Shared abstraction for "ESC saves and exits", reused by feature mods via Mixin |
| Join notices | `notice.KeenNoticeApi` | A mod registers a chat message; KeenLib sends it locally when the player enters a world (`EVERY_JOIN` or `ONCE_PER_WORLD`) |
| Content registration | `registry.KeenRegistry` / `platform.services.IRegistryHelper` | Items, sound events, data component types and creative tabs registered the same way on Fabric and NeoForge |
| In-world recipes | `recipe.KeenRecipes` / `recipe.KeenConversionRecipe` | Datapack-driven anvil smashing, lightning, single-block fluid crafting, fire transmutation and explosion transmutation; item inputs/outputs support one-to-one, one-to-many, many-to-one and many-to-many, with success chance, byproducts, output chance and output protection |
| Accessory wearables | `accessory.KeenAccessories` / `accessory.AccessorySlot` | Optional Curios / Trinkets Updated bridge: adds the Trinkets equipment component and registers a head renderer that reuses vanilla's head-layer placement |
| Mob equipment | `mob.KeenMobEquipment` | Gives matching mobs (for example humanoid monsters) equipment once when they spawn; the chance is read at spawn time |
| Mob headwear | `headwear.KeenHeadwear` / `headwear.HeadwearTuning` | Draws any item worn in a living entity's head slot on that entity, including mobs whose renderer has no vanilla `CustomHeadLayer`; placement is fitted to the model's head geometry, with an optional per-entity-type tuning override |
| Localization | `text.KeenText` | Translatable component factory with `fallback` text |
| Logging | `Constants.LOG` | Single SLF4J logger entry |

### Optional integrations (never required)

| Mod | What it adds | Behaviour when absent |
|---|---|---|
| **Mod Menu** (Fabric only) | A "Config" button in the Fabric mod list | On Fabric, no in-game entry to the config screen |
| **Forge Config API Port** (Fabric only) | The native configuration screen and the config backend behind it | No config screen (options stay at their defaults) |
| **JEI** (Fabric / NeoForge) | Five recipe categories with vanilla recipe arrows (lightning recipes show a looping charging bolt instead), fluid previews, input/output counts, chances and protection tooltips | Recipes still work; no recipe lookup screen |
| **Curios** (NeoForge) | Lets items declared as head wearables be equipped in the Curios `head` slot and drawn on the player's head | Wearables stay limited to vanilla equipment slots |
| **Trinkets Updated** (Fabric / NeoForge) | Lets items declared as head wearables carry the Trinkets equipment component for `head/hat` and be drawn on the player's head | Wearables stay limited to vanilla equipment slots |

None of these is declared as a dependency (`depends`); each is checked at runtime and ignored when absent.

### Compatibility

| Item | Value |
|---|---|
| Side | **Client & server** (may be installed client-side only) |
| Dependencies | None |
| Optional | Mod Menu (Fabric), Forge Config API Port (Fabric), Neo Configuration Screen Port (Forge), JEI, Curios (NeoForge), Trinkets Updated (Fabric / NeoForge) |

### Installation

1. Install a Minecraft instance with the loader this build targets (see the file name).
2. Put the jar for your loader into the instance `mods` folder.
3. Optional: on Fabric install **Forge Config API Port** and on 1.20.1 **Neo Configuration Screen Port** for the config screens (NeoForge needs nothing extra); **Mod Menu** (Fabric) adds the buttons in the mod list.

### For Developers — config

Business mods never touch a screen class; they only describe their options:

```java
// In your mod constructor (the screen backend needs the spec registered there)
KeenConfigApi.business("mymod", "My Mod")
        .booleanToggle("enabled", true,
                Component.literal("Enable feature"),
                Component.literal("Tooltip line"))
        .submit();   // registers the options; values live in config/mymod-client.toml
```

The option then appears under **KeenLib → 纯客户端业务模组 → My Mod** in the config screen.

### For Developers — join notices

```java
KeenNoticeApi.register(
        Identifier.fromNamespaceAndPath("mymod", "welcome"),
        KeenNoticeMode.ONCE_PER_WORLD,
        Component.literal("My Mod is active"));
```

Notices are sent **locally on the client**, so client-only mods can use them too. `ONCE_PER_WORLD` remembers each world save / server address in `config/keenlib/notices.json`.

### For Developers — accessory wearables

`KeenAccessories` bridges a wearable item into accessory slots when the matching mod is installed. Neither mod is required; without them the calls simply do nothing and the item keeps working in its vanilla slot.

```java
// While building item properties (before registration)
KeenAccessories.wearable(properties.stacksTo(1), AccessorySlot.HEAD);

// In the loader's client entry point, after the item is registered
KeenAccessories.registerHeadRenderer(FESTIVE_HAT.value());
```

- `wearable` adds the Trinkets Updated equipment component for the slot (the mod is detected at runtime, so no compile dependency is needed). It also hides Trinkets Updated's "equippable in slot" tooltip line for the item.
- `registerHeadRenderer` registers a head renderer with Curios and Trinkets Updated when present. It reuses the vanilla head-layer transform, so the accessory slot places the model exactly like the helmet slot. On Curios it also registers the item as a curio whose slot tooltip adds no extra line.
- `AccessorySlot.HEAD` maps to Curios `head` and Trinkets Updated `head/hat`.
- Data packs stay owned by the mod: add the item to `data/curios/tags/item/head.json`, grant the slot with `data/<namespace>/curios/entities/<name>.json` (`"entities": ["minecraft:player"], "slots": ["head"]`) and `data/trinkets/entities/<name>.json` (`"entities": ["player"], "slots": ["head/hat"]`).

### For Developers — mob equipment

`KeenMobEquipment` gives mobs equipment right after they spawn, without re-applying it when chunks reload or the mob joins from disk.

```java
KeenMobEquipment.register(
        KeenMobEquipment::isHumanoidMonster,          // which mobs
        EquipmentSlot.HEAD,                           // which slot
        () -> new ItemStack(HAT.value()),             // what to give
        () -> 0.05);                                  // chance 0..1, read at spawn time
```

`isHumanoidMonster` matches vanilla zombies, skeletons, illagers, piglins and witches. Rules only fill an empty slot, so options added by other mods or by the vanilla spawn logic are kept.

### For Developers — mob headwear

`KeenHeadwear` makes any item worn in a living entity's `HEAD` slot visible on that entity, without registering a renderer per mob. Renderers that already add vanilla's `CustomHeadLayer` keep the vanilla placement; every other living renderer gets the item fitted to its model: models implementing `HeadedModel` reuse the vanilla transform chain, other models use the bounding box of their `head` part, and models without one (slimes, squids, ghasts) fall back to the entity's bounding box. No call is needed for the common case.

```java
// Optional: nudge one entity type on top of the automatic fit.
// Offsets are in blocks in the head's local frame (x right, y up, z front); scale multiplies the
// fitted size; yaw is in degrees.
KeenHeadwear.register(EntityType.COW, new HeadwearTuning(0.0F, 0.0F, 0.0F, 1.0F, 0.0F));
KeenHeadwear.clear(EntityType.COW);
```

### For Developers — in-world recipes

KeenLib adds five datapack recipe types. Put JSON files in `data/<namespace>/recipe/<name>.json` and set `"type"` to one of:

| Type | Trigger |
|---|---|
| `keenlib:anvil_smashing` | A falling anvil lands on item entities |
| `keenlib:lightning` | A lightning bolt's full damage box (horizontal radius, 3 blocks below to 6 above) covers item entities |
| `keenlib:fluid_crafting` | Item entities are inside one source fluid block (optionally for a duration) |
| `keenlib:fire_transmutation` | Item entities are in or immediately around a fire block (optionally for a duration) |
| `keenlib:explosion_transmutation` | An explosion reaches item entities |

All five share the same item conversion model:

```json
{
  "type": "keenlib:lightning",
  "inputs": [
    { "ingredient": "minecraft:iron_ingot", "count": 2 }
  ],
  "outputs": [
    { "item": "minecraft:gold_ingot", "count": 1, "chance": 0.75 }
  ],
  "byproducts": [
    { "item": "minecraft:iron_nugget", "count": 2, "chance": 0.5 }
  ],
  "chance": 0.9,
  "consume_on_failure": true,
  "protection": { "mode": "timed", "ticks": 200 }
}
```

- `inputs` is a non-empty list; each entry is a vanilla ingredient plus `count`. Inputs are matched by item kind and consumed from one or more item entities. All matching batches in range are converted in one event (or one block tick for fire/fluid), and outputs pop upward.
- `outputs` and `byproducts` are rolled independently with their own `chance`. A fluid output (`{ "fluid": "minecraft:water", "chance": 1.0 }`) is valid only for `fluid_crafting` and replaces the single fluid block; at most one fluid output is allowed.
- `chance` is the recipe success chance. On failure inputs are consumed when `consume_on_failure` is true (the default) and kept otherwise.
- `protection` controls lightning, fire/lava and explosion immunity for outputs: `none`, `infinite`, `until_picked_up`, or `{"mode":"timed","ticks":N}`. The default is `until_picked_up` for lightning, fire and explosion recipes, and `none` for anvil and fluid recipes. A single output entry can override the recipe-level value. `infinite` marks the stack so it stays protected after being dropped again; `until_picked_up` only covers the current item entity. Inputs involved in a lightning or explosion conversion are protected while the event resolves, so they are converted rather than destroyed.
- Kind-specific fields: anvil `min_fall_distance` and `radius`; lightning `radius`; fluid `fluid`, `source_only`, `consume_fluid` and `duration`; fire `duration`; explosion `min_power` and `max_power`. `duration` is measured in ticks.
- Lightning matches the same box vanilla lightning damages (horizontal `max(radius, 3)` around the bolt, from 3 blocks below to 6 above), so every item the strike can destroy is converted. Fire matches a small area around the fire block, so a multi-input recipe is not lost when thrown items land on an adjacent block or enter the fire on different ticks; the inputs themselves are not made fire-immune.
- For fluid recipes, `consume_fluid` accepts a boolean or a 0..1 probability and is rolled only on success when the recipe has no fluid output: `false`/`0` leaves the fluid block in place, `true`/`1` always clears it. When a fluid output is rolled, the source block is replaced by that output instead.

`KeenRecipes.recipes(serverLevel, kind)` returns the loaded recipes for one kind, `KeenRecipes.type(kind)` / `serializer(kind)` expose the registered objects, and `KeenRecipes.matches(recipe, stacks)` checks item inputs. The bundled `examples/keenlib_recipe_test` datapack contains two test recipes per kind with commands.

### Links

- GitHub: <https://github.com/Huziyang520/KeenLib>
- Issues: <https://github.com/Huziyang520/KeenLib/issues>
- Backup feedback: <https://issue.mengcai.online/>

### License

Released under [CC0 1.0 Universal](https://github.com/Huziyang520/KeenLib/blob/master/LICENSE).

---

## 中文

### 简介

KeenLib 是 Huziyang520 系列模组共用的**通用共享库**，在**客户端与服务端均有功能**，且允许**仅客户端安装**。它把各功能模组反复重写的样板代码抽成公共能力：加载器平台抽象、JSON 配置读写、**业务模组配置注册（渲染到加载器原生配置界面）**、GUI 辅助（含「ESC 即保存」抽象）、本地化兜底工具，以及**进入世界的聊天框提示库**。

### 功能特性

| 能力 | 入口类 | 说明 |
|---|---|---|
| 平台抽象 | `platform.Services.PLATFORM` / `platform.services.IPlatformHelper` | 用 ServiceLoader 统一 Fabric / NeoForge 差异：平台名、模组加载判定、开发环境判定、`config` 目录 |
| JSON 配置 | `config.KeenConfig` | 每个模组一个实例，读写 `config/<modId>.json`；带类型化 `get*` / `set` 与容错加载 |
| 业务配置注册 | `config.KeenConfigApi` / `KeenBusinessConfig` | 业务模组几行代码即可登记自己的选项，由 KeenLib 生成 spec 并挂上原生界面；**业务模组不接触任何界面类型** |
| 配置界面 | `client.KeenConfigScreenHook` | 全部使用加载器**原生**界面（NeoForge 自带；Fabric 经 Forge Config API Port；1.20.1 经 Neo Configuration Screen Port）。每个业务模组的条目打开它自己的选项，进入世界提示开关也在这里 |
| 通知开关 | `notice.KeenNoticePreferences` | 每个模组的进入世界提示开关，在配置界面里改，存 `config/keenlib.json` |
| 多语言 | `assets/keenlib/lang` | 配置界面文案全部走语言键（内置 `en_us` / `zh_cn`）；业务模组提供自己的键 |
| GUI 辅助 | `gui.AutoSaveScreen` / `gui.KeenScreenHelper` | 「ESC 即保存并退出」的统一抽象，供功能模组以 Mixin 复用 |
| 进入世界提示 | `notice.KeenNoticeApi` | 注册一条聊天框提示，玩家进入世界时由客户端本地发送（`EVERY_JOIN` / `ONCE_PER_WORLD`） |
| 内容注册 | `registry.KeenRegistry` / `platform.services.IRegistryHelper` | 物品、声音事件、数据组件与创造模式标签页在 Fabric / NeoForge 上用同一套调用注册 |
| 世界配方 | `recipe.KeenRecipes` / `recipe.KeenConversionRecipe` | 数据包驱动的铁砧下砸、雷霆、单格流体内合成、火焰转化与爆炸转化；物品输入输出支持一对一、一对多、多对一、多对多，可配置成功率、副产物、产物几率与产物保护 |
| 饰品槽位兼容 | `accessory.KeenAccessories` / `accessory.AccessorySlot` | 可选的 Curios / Trinkets Updated 桥接：添加 Trinkets 装备组件，并注册沿用原版头部层级定位的头部渲染器 |
| 怪物装备 | `mob.KeenMobEquipment` | 让匹配的怪物（例如人形怪物）在生成时获得一次装备，概率在生成时读取 |
| 生物头饰 | `headwear.KeenHeadwear` / `headwear.HeadwearTuning` | 让任意生物头部槽位里的物品显示在该生物头上，包括渲染器没有原版 `CustomHeadLayer` 的生物；位置按模型头部几何自动拟合，可按实体类型单独微调 |
| 本地化 | `text.KeenText` | 可翻译组件创建，支持 `fallback` 兜底文案 |
| 日志 | `Constants.LOG` | 统一 SLF4J 日志入口 |

### 可选联动（都不是依赖）

| 模组 | 作用 | 未安装时 |
|---|---|---|
| **Mod Menu**（仅 Fabric） | Fabric 模组列表里的「配置」按钮 | Fabric 侧没有打开配置界面的入口 |
| **Forge Config API Port**（仅 Fabric） | 原生配置界面与其配置后端 | 没有界面（选项保持默认值） |
| **JEI**（Fabric / NeoForge） | 五个配方分类，使用原版配方箭头（雷霆分类改为循环充能的闪电图标）、流体预览、输入/产物数量、几率与保护提示 | 配方仍可正常触发，只是没有配方查询界面 |
| **Curios**（NeoForge） | 声明为头部饰品的物品可放入 Curios `head` 槽，并绘制在玩家头上 | 仍只能在原版装备槽佩戴 |
| **Trinkets Updated**（Fabric / NeoForge） | 声明为头部饰品的物品带 `head/hat` 的 Trinkets 装备组件，并绘制在玩家头上 | 仍只能在原版装备槽佩戴 |

这些都不写进 `depends`：运行期检测，未安装时自动跳过。

### 兼容性

| 项 | 值 |
|---|---|
| 运行环境 | **客户端与服务端**（允许仅客户端安装） |
| 前置依赖 | 无 |
| 可选联动 | Mod Menu（Fabric）、Forge Config API Port（Fabric）、Neo Configuration Screen Port（Forge）、JEI、Curios（NeoForge）、Trinkets Updated（Fabric / NeoForge） |

### 安装

1. 安装与本构建对应的 Minecraft 实例（版本见文件名）。
2. 把对应加载器端的 jar 放入实例 `mods` 目录。
3. 可选：Fabric 端装 **Forge Config API Port**、1.20.1 装 **Neo Configuration Screen Port** 以获得配置界面（NeoForge 端无需额外前置）；**Mod Menu**（Fabric）提供模组列表里的配置按钮。

### 面向开发者 —— 配置

业务模组不需要接触任何界面类，只描述自己的选项：

```java
// 在模组构造期调用（spec 必须在这个时机注册）
KeenConfigApi.business("mymod", "My Mod")
        .booleanToggle("enabled", true,
                Component.literal("启用功能"),
                Component.literal("提示文字"))
        .submit();   // 登记选项；值落在 config/mymod-client.toml
```

之后该选项会出现在配置界面的 **KeenLib → 纯客户端业务模组 → My Mod** 二级菜单中。

### 面向开发者 —— 进入世界提示

```java
KeenNoticeApi.register(
        Identifier.fromNamespaceAndPath("mymod", "welcome"),
        KeenNoticeMode.ONCE_PER_WORLD,
        Component.literal("My Mod 已启用"));
```

提示由**客户端本地发送**，因此纯客户端模组也能使用；`ONCE_PER_WORLD` 会按世界（存档名 / 服务器地址）记录在 `config/keenlib/notices.json`。

### 面向开发者 —— 饰品槽位兼容

`KeenAccessories` 在装有对应联动模组时把可穿戴物品接入饰品槽；两个模组都不是依赖，未安装时这些调用直接跳过，物品在原版槽位照常工作。

```java
// 构造物品属性时（注册之前）
KeenAccessories.wearable(properties.stacksTo(1), AccessorySlot.HEAD);

// 加载器的客户端入口里，物品注册之后
KeenAccessories.registerHeadRenderer(FESTIVE_HAT.value());
```

- `wearable` 为该槽位添加 Trinkets Updated 的装备组件（运行期检测模组，无需编译依赖），同时隐藏该物品在 Trinkets Updated 里的「可装备于饰品槽」提示行。
- `registerHeadRenderer` 在对应模组存在时向 Curios 与 Trinkets Updated 注册头部渲染器；它沿用原版头部层级的变换链，因此饰品槽与头盔槽的模型定位一致。在 Curios 上还会把物品登记为 curio，其槽位提示不额外加行。
- `AccessorySlot.HEAD` 对应 Curios 的 `head` 与 Trinkets Updated 的 `head/hat`。
- 数据包仍由业务模组自己提供：把物品加入 `data/curios/tags/item/head.json`，并用 `data/<命名空间>/curios/entities/<名称>.json`（`"entities": ["minecraft:player"], "slots": ["head"]`）与 `data/trinkets/entities/<名称>.json`（`"entities": ["player"], "slots": ["head/hat"]`）把槽位授予玩家。

### 面向开发者 —— 怪物装备

`KeenMobEquipment` 在怪物刚生成后给它装备物品；区块重载或从存档读入的怪物不会被重复处理。

```java
KeenMobEquipment.register(
        KeenMobEquipment::isHumanoidMonster,          // 哪些怪物
        EquipmentSlot.HEAD,                           // 哪个槽位
        () -> new ItemStack(HAT.value()),             // 给什么
        () -> 0.05);                                  // 0..1 的概率，生成时读取
```

`isHumanoidMonster` 匹配原版的僵尸、骷髅、灾厄村民、猪灵与女巫。规则只会填入空槽位，不会覆盖原版生成逻辑或其他模组已放好的装备。

### 面向开发者 —— 生物头饰

`KeenHeadwear` 让任意生物头部槽位里的物品显示在该生物头上，无需逐个生物注册渲染器。已经带原版 `CustomHeadLayer` 的渲染器保持原版定位；其余生物渲染器按模型自动拟合：实现 `HeadedModel` 的模型沿用原版变换链，其余模型按 `head` 部件的包围盒拟合，没有 `head` 部件的模型（史莱姆、鱿鱼、恶魂等）回退到实体包围盒。常见情况无需任何调用。

```java
// 可选：在自动拟合基础上单独微调某个实体类型。
// 偏移以格为单位，位于头部局部坐标系（x 向右、y 向上、z 向前）；scale 为拟合尺寸的倍数；yaw 为角度。
KeenHeadwear.register(EntityType.COW, new HeadwearTuning(0.0F, 0.0F, 0.0F, 1.0F, 0.0F));
KeenHeadwear.clear(EntityType.COW);
```

### 面向开发者 —— 世界配方

KeenLib 提供五类数据包配方。把 JSON 放到 `data/<命名空间>/recipe/<名称>.json`，`"type"` 取以下之一：

| 类型 | 触发方式 |
|---|---|
| `keenlib:anvil_smashing` | 下落的铁砧砸到物品实体 |
| `keenlib:lightning` | 物品实体位于本次闪电的完整伤害盒内（水平半径，下方 3 格到上方 6 格） |
| `keenlib:fluid_crafting` | 物品实体位于单格源流体内（可配置等待时间） |
| `keenlib:fire_transmutation` | 物品实体位于火焰方块内或其紧邻小范围（可配置等待时间） |
| `keenlib:explosion_transmutation` | 爆炸波及物品实体 |

五类共用同一套物品转化模型：

```json
{
  "type": "keenlib:lightning",
  "inputs": [
    { "ingredient": "minecraft:iron_ingot", "count": 2 }
  ],
  "outputs": [
    { "item": "minecraft:gold_ingot", "count": 1, "chance": 0.75 }
  ],
  "byproducts": [
    { "item": "minecraft:iron_nugget", "count": 2, "chance": 0.5 }
  ],
  "chance": 0.9,
  "consume_on_failure": true,
  "protection": { "mode": "timed", "ticks": 200 }
}
```

- `inputs` 非空，每项为原版 Ingredient 加 `count`；按物品种类匹配，可从多个物品实体上扣除。一次事件（火焰/流体为一次方块 tick）会把范围内所有可匹配批次全部转化，产物会向上跳出。
- `outputs` 与 `byproducts` 各自独立按 `chance` 判定。流体输出（`{ "fluid": "minecraft:water", "chance": 1.0 }`）仅用于 `fluid_crafting`，会把该格源流体替换为产物流体；每个配方最多一个流体输出。
- `chance` 为配方成功率；失败时输入是否消耗由 `consume_on_failure` 决定（默认消耗）。
- `protection` 控制产物对雷击、火焰/岩浆与爆炸伤害的免疫：`none`、`infinite`、`until_picked_up` 或 `{"mode":"timed","ticks":N}`；雷霆、火焰、爆炸配方默认 `until_picked_up`，铁砧、流体默认 `none`；单个输出项可覆盖配方级设置。`infinite` 会标记物品堆叠，重新掉落仍有效；`until_picked_up` 只保护当前物品实体。雷霆/爆炸转化中涉及的原料在事件结算期间受保护，会被正常转化而不是炸毁/劈毁。
- 各类型专属字段：铁砧 `min_fall_distance`、`radius`；雷霆 `radius`；流体 `fluid`、`source_only`、`consume_fluid`、`duration`；火焰 `duration`；爆炸 `min_power`、`max_power`。`duration` 单位为 tick。
- 雷霆按原版闪电实际伤害盒匹配（水平 `max(radius, 3)`，雷击点下方 3 格到上方 6 格），凡是会被这次雷劈到的物品都会转化；火焰按火方块周围一小圈范围匹配，避免多原料因落点散在相邻格或先后入火而烧毁，但不会把输入物品本身设为防火。
- 流体配方的 `consume_fluid` 可写布尔值或 0..1 概率，仅在配方成功且没有流体输出时判定：`false`/`0` 不消耗流体方块，`true`/`1` 必定清空；若产物流体被掷中，则该格替换为产物流体。

`KeenRecipes.recipes(serverLevel, kind)` 返回某类已加载配方，`KeenRecipes.type(kind)` / `serializer(kind)` 暴露注册对象，`KeenRecipes.matches(recipe, stacks)` 用于检查物品输入。随仓库提供的 `examples/keenlib_recipe_test` 数据包含每类两个测试配方与测试指令。

### 链接

- GitHub：<https://github.com/Huziyang520/KeenLib>
- 问题反馈：<https://github.com/Huziyang520/KeenLib/issues>
- 备用反馈站：<https://issue.mengcai.online/>

### 许可证

本项目基于 [CC0 1.0 Universal](https://github.com/Huziyang520/KeenLib/blob/master/LICENSE) 发布。
